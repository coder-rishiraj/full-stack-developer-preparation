---
problemId: cses-sliding-window-distinct-values
title: Sliding Window Distinct Values
source: cses
sourceUrl: https://cses.fi/problemset/task/3222
difficulty: medium
patterns: [sliding-window, hashing, frequency-counting, sorting]
relatedLessons: [a2-sliding-window, a2-frequency-counting, a2-hashing, a2-sorting-based, a3-binary-search, c1-hashmap-internals]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get an array of n positive integers and a window length k. Picture a frame exactly k numbers wide laid over the start of the array and then pushed one step to the right at a time until it touches the end: it stops in n − k + 1 positions. For each position, report how many **different** values are inside the frame. This is a whole program: it reads standard input and writes standard output.

A real-life picture: a shop records the customer ID of every sale, and the manager asks, "for every run of k consecutive sales, how many different customers were involved?" A customer who bought three times in that run counts once.

**Example 1**

- Input: `7 3` on the first line, `1 2 1 3 2 2 1` on the second
- Output: `2 3 3 2 2`
- Why: the five windows are `1 2 1` (values 1 and 2: 2 different), `2 1 3` (3), `1 3 2` (3), `3 2 2` (2 and 3: 2) and `2 2 1` (2).

**Example 2**

- Input: `5 5` on the first line, `1000000000 3 1000000000 3 8` on the second
- Output: `3`
- Why: when k = n there is a single window, the whole array. It holds 10^9, 3 and 8: three different values, even though 10^9 and 3 appear twice each.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for every value.
- The first line has n and k, the second line the n values.
- The output is n − k + 1 numbers on one line, separated by spaces.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The first correct program takes five minutes; the interview is about making each window cost almost nothing instead of k steps.

**How to practise**

1. Set a timer for 20 minutes.
2. Write the slowest program you are sure is correct, and estimate its running time for n = 2 · 10^5 and k = 10^5.
3. Draw two neighbouring windows one above the other. Circle what changes between them.
4. Decide what you must remember about a window so that you can answer "how many different values?" without looking at all k of them again.
5. Check your program on k = 1, on k = n, and on an array where every value is the same.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two neighbouring windows share k − 1 values. Going from one to the next, exactly one value leaves on the left and one arrives on the right. How can one value leaving or arriving change the number of different values?

> [!HINT] Hint 2: the kind of tool you need
> Keep, for every value currently in the window, how many copies of it the window holds. When a value arrives and it had zero copies, the answer goes up by one. When a value leaves and it had one copy, the answer goes down by one. Any other change leaves the answer alone.

> [!HINT] Hint 3: almost the whole plan
> Use a map from value to copy count and a counter `distinct`. For each index `right` from 0 to n − 1: if `right ≥ k`, decrease the count of `x[right − k]` and, if it reaches 0, decrease `distinct`; then increase the count of `x[right]` and, if it was 0, increase `distinct`; if `right ≥ k − 1`, append `distinct` to the output. Values go up to 10^9, so a plain array indexed by value is too big: use a hash map, or first replace each value by its rank in the sorted list of distinct values.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2 3 3 2 2` for Example 1 and `3` for Example 2
- [ ] I can say exactly when the answer changes as the frame moves, and when it does not
- [ ] I know why an array of size 10^9 is not an option
- [ ] I print all n − k + 1 numbers with one write, not one `print` per number

## 3. Interview script: understand the problem (≈2 min)

I treat it as if an interviewer had posed it. The questions are about what a window is, what "different" means, and the output format.

**Me:** So a window is k *consecutive* positions, the first one starts at position 1, the last one ends at position n, and for each I print the number of different values in it, n − k + 1 numbers in order?

**Interviewer:** Yes, left to right, one line, separated by spaces.

**Me:** "Different" means equal values count once, wherever they are in the window? So `2 2 1` has 2 different values.

**Interviewer:** Right.

**Me:** k can be 1 and can be n? With k = 1 every answer is 1, and with k = n I print a single number.

**Interviewer:** Both are allowed.

**Me:** Let me do the example by hand. Array `1 2 1 3 2 2 1`, k = 3. Window 1: `1 2 1`, values {1, 2}: 2. Slide: the first 1 leaves, 3 arrives: `2 1 3`, {1, 2, 3}: 3. Slide: 2 leaves, 2 arrives: `1 3 2`, still 3. Slide: 1 leaves (its only copy, so 1 is gone), 2 arrives (2 was already there): `3 2 2`, {2, 3}: 2. Slide: 3 leaves (gone), 1 arrives (new): `2 2 1`, {1, 2}: 2. So `2 3 3 2 2`.

**Me:** Notice what happened at each slide: only two values moved, and the count changed only when a value's last copy left or a value with no copies arrived. That's the thing to exploit.

**Me:** Sizes: n up to 2 · 10^5, values up to 10^9. Values fit in an `int` (the limit is about 2.1 · 10^9). The answers are at most k, so they fit too. The output can be 2 · 10^5 numbers, so I'll build it in one `StringBuilder` and print it once, and read the input with a `BufferedReader`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Rebuilding each window costs n · k, up to 10^10 at k = n/2: too slow for 1 s. Aim for O(n) or O(n log n). |
| 1 ≤ x_i ≤ 10^9 | Values fit an `int`, but an array indexed directly by value would need 10^9 slots (4 GB): use a hash map or compress the values first. |
| Output: n − k + 1 numbers on one line | Up to 2 · 10^5 numbers: build one string and write it once. |
| Time limit 1 s | Fast input (`BufferedReader`), no per-number printing. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Windows are consecutive positions, reported left to right | One pass from left to right produces the answers in order. |
| Equal values count once | I need to know, per value, whether the window holds at least one copy: a count per value. |
| k = 1 and k = n are allowed | The loop must print its first answer once the first window is full, at index k − 1, and work when that is also the last index. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens until it has n of them, wherever the line breaks are. |
| A trailing space or newline in the output is accepted | CSES compares tokens; I print single spaces between numbers and one newline anyway. |

### Edge cases I will keep in mind

- n = 1 (so k = 1): one window, answer 1.
- k = 1: every window holds one value, every answer is 1.
- k = n: one window, the whole array.
- All values equal: every answer is 1.
- All values different: every answer is k.
- A value whose last copy leaves while another copy of it just arrived in the same slide (for example `3 3 3 7 7` with k = 3): the count must not drop to 0 in between and be reported wrong.
- Values at the limits, 1 and 10^9.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the length of the array, **k** the window length, and **D** the number of different values in the whole array (D ≤ n). Windows are numbered by their first index, `start`, from 0 to n − k (0-based); the window that **ends** at index `right` is x[right − k + 1 .. right]. All three approaches below compute the same thing; they differ in how much work one window costs.

The sliding itself looks like this on Example 1. The frame `[ ]` moves one step per answer:

```text
index:      0   1   2   3   4   5   6
value:      1   2   1   3   2   2   1

window 0:  [1   2   1]                    {1, 2}     -> 2
window 1:      [2   1   3]                {1, 2, 3}  -> 3
window 2:          [1   3   2]            {1, 2, 3}  -> 3
window 3:              [3   2   2]        {2, 3}     -> 2
window 4:                  [2   2   1]    {1, 2}     -> 2
```

### Alternative: rebuild a set for every window

This rung is far too slow for the largest tests (O(n · k), up to 10^10 set insertions), so it is not a numbered approach. It is the definition turned into code, and the place to start.

#### What I say out loud

> "The literal version: for each of the n − k + 1 windows, put its k values into an empty hash set and print the set's size. A set keeps one copy of each value, so its size is the number of different values. That's k insertions per window, n · k in total: 10^10 when k is about n/2. Correct, but way over a second."

#### Intuition

"How many different values?" is exactly "how big is the set of these values?". Build the set, read its size.

#### Algorithm

1. For `start` from 0 to n − k:
   - empty the set;
   - add x[start], x[start + 1], …, x[start + k − 1];
   - append the set's size to the output.
2. Print the output once.

#### Why it is correct

- **Each answer is right:** a set stores every value it receives exactly once, so after adding the k values of the window its size is the number of different values among them.
- **Every window is answered, in order:** `start` takes every value from 0 to n − k, once each, increasing.

#### Dry run

Example 1, `7 3` / `1 2 1 3 2 2 1`. Each row is one window; the set is rebuilt from nothing.

| start | Values added | Set after the window | Size printed |
|---|---|---|---|
| 0 | 1, 2, 1 | {1, 2} | 2 |
| 1 | 2, 1, 3 | {1, 2, 3} | 3 |
| 2 | 1, 3, 2 | {1, 2, 3} | 3 |
| 3 | 3, 2, 2 | {2, 3} | 2 |
| 4 | 2, 2, 1 | {1, 2} | 2 |

Prints `2 3 3 2 2`.

#### Java code

```java title="Alternative: rebuild a set for every window (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] x = readNumbers(in, n);
        System.out.println(countByRebuildingSet(x, k));
    }

    /** For every window, throws all k values into a fresh set and reports its size. */
    static String countByRebuildingSet(int[] x, int k) {
        StringBuilder out = new StringBuilder();
        Set<Integer> seen = new HashSet<>();
        for (int start = 0; start + k <= x.length; start++) {
            seen.clear();                          // forget the previous window
            for (int i = start; i < start + k; i++) {
                seen.add(x[i]);                    // a repeated value is stored once
            }
            if (start > 0) {
                out.append(' ');
            }
            out.append(seen.size());
        }
        return out.toString();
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

The JavaScript programs on this page read all of standard input at once and parse the digits by hand, which is much faster than splitting lines for 2 · 10^5 numbers. Every value is at most 10^9, far below 2^53 − 1 (about 9 · 10^15, the largest integer a `Number` holds exactly), so plain `Number`s are exact here and no `BigInt` is needed.

```javascript title="Alternative: rebuild a set for every window (JavaScript)"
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
const x = numbers.slice(2, 2 + n);       // values up to 10^9: exact in a Number

const answers = [];
const seen = new Set();
for (let start = 0; start + k <= n; start++) {
  seen.clear();                          // forget the previous window
  for (let i = start; i < start + k; i++) {
    seen.add(x[i]);                      // a repeated value is stored once
  }
  answers.push(seen.size);
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**O(n · k) expected.** Line by line:

- The outer loop runs n − k + 1 times.
- `clear()` walks the set's internal table, which has grown to hold up to k values: O(k) per window.
- The inner loop does k insertions, each O(1) on average if the hash codes spread well: O(k) expected per window.
- So the total is (n − k + 1) · O(k). The worst case is k ≈ n/2: about n²/4 = 10^10 insertions at n = 2 · 10^5.

Measured on my machine (shared with other jobs, so times vary): 2.5 s in Java and 9.3 s in JavaScript already at n = 2 · 10^4 with k = 10^4 (10^8 insertions), and 4.0 s / 5.7 s at n = 2 · 10^5 with k = 1,000. At k = 10^5 it would take about 100 times longer.

#### Space complexity

**O(n)** for the array and the output, plus O(k) for the set.

#### The bridge to the next approach

> "Sorting each window and counting runs of equal values would avoid hashing, but it's worse: O(k log k) per window. The real waste is elsewhere. Window 1 and window 2 share k − 1 values and I throw all that work away. When the frame moves, exactly one value leaves and one arrives. If I keep the window's contents between slides, each slide should cost O(1). The question is what to keep so that one leave and one arrive tell me the new answer."

### Approach 1: Sliding window with a frequency map and a distinct counter

#### What I say out loud

> "A set isn't enough to support removal: if a value leaves, I can't tell whether another copy is still inside. So I keep a count per value, a frequency map, plus a counter `distinct` of values whose count is at least 1. When a value arrives with count 0, `distinct` goes up. When a value leaves and its count drops to 0, `distinct` goes down. Otherwise `distinct` doesn't change. Each slide is two map updates, O(1) expected, so O(n) expected overall."

#### Intuition

Think of a tally sheet next to the frame: one row per value, with a tick for each copy inside the frame. The number of rows with at least one tick is the answer. When the frame moves, you rub out one tick and add one tick. A row becomes non-empty only when its first tick is added, and empty only when its last tick is rubbed out, so the answer can only change at those two moments.

```mermaid title="One slide of the frame"
flowchart TD
    A["right = next index"] --> B{"right >= k ?"}
    B -- "yes" --> C["count[x[right-k]] -= 1"]
    C --> D{"count became 0 ?"}
    D -- "yes" --> E["distinct -= 1"]
    D -- "no" --> F["count[x[right]] += 1"]
    E --> F
    B -- "no" --> F
    F --> G{"count was 0 before ?"}
    G -- "yes" --> H["distinct += 1"]
    G -- "no" --> I{"right >= k-1 ?"}
    H --> I
    I -- "yes" --> J["print distinct"]
```

The order "leave first, then arrive" keeps the window at k values or fewer at every moment; arriving first would also work, since only the state after both updates is printed.

#### Algorithm

1. `count` = empty map from value to number of copies in the window; `distinct = 0`.
2. For `right` from 0 to n − 1:
   - if `right ≥ k`, the value `x[right − k]` leaves: decrease its count; if the count becomes 0, remove it from the map and decrease `distinct`;
   - the value `x[right]` arrives: if its count was 0, increase `distinct`; increase its count;
   - if `right ≥ k − 1`, a full window ends at `right`: append `distinct`.
3. Print the output once.

#### Why it is correct

- **Invariant:** after processing index `right`, the map holds, for every value v, the number of copies of v in x[max(0, right − k + 1) .. right], and `distinct` equals the number of values with a count of at least 1.
- **It holds at the start:** before any index, the window is empty, the map is empty and `distinct = 0`.
- **One step keeps it:** the step removes the index that falls out of the window (`right − k`, only once the window is full) and adds the new index `right`, so the map tracks the new window. `distinct` changes exactly when a count crosses between 0 and 1 in either direction, which is exactly when a value starts or stops being present. No other change can alter the set of present values.
- **So each printed number is right:** when `right ≥ k − 1` the tracked range is x[right − k + 1 .. right], a full window, and `distinct` is its number of different values.
- **Each window is printed once, in order:** `right` runs from k − 1 to n − 1, the ending indices of windows 0 to n − k.

The 20-second version: "I keep a count per value and the number of values with a nonzero count. Sliding the window decrements one count and increments one; the distinct count changes only when a count goes 1 → 0 or 0 → 1. Each slide is O(1) expected, so the whole thing is O(n) expected."

#### Dry run

Example 1, `7 3` / `1 2 1 3 2 2 1`. "Leaves" shows the value at index right − k.

```text
right = 3:     [1   2   1] 3   2   2   1
                -            +
               1 leaves (count 2 -> 1, still present), 3 arrives (count 0 -> 1, new)
               window now:  1 [2   1   3]  ...      distinct 2 -> 3
```

| right | Leaves | Arrives | count after the step | distinct | Printed |
|---|---|---|---|---|---|
| 0 | | 1 (new) | {1: 1} | 1 | |
| 1 | | 2 (new) | {1: 1, 2: 1} | 2 | |
| 2 | | 1 | {1: 2, 2: 1} | 2 | 2 |
| 3 | 1 (2 → 1) | 3 (new) | {1: 1, 2: 1, 3: 1} | 3 | 3 |
| 4 | 2 (1 → 0, gone) | 2 (new again) | {1: 1, 2: 1, 3: 1} | 3 | 3 |
| 5 | 1 (1 → 0, gone) | 2 | {2: 2, 3: 1} | 2 | 2 |
| 6 | 3 (1 → 0, gone) | 1 (new) | {1: 1, 2: 2} | 2 | 2 |

Prints `2 3 3 2 2`. Row 4 is the subtle one: the only 2 leaves and another 2 arrives in the same slide. Leaving first takes `distinct` down to 2 and arriving takes it back to 3, which is right. (I printed these states from the program to check the table.)

#### Java code

```java title="Approach 1: frequency map with a distinct counter (recommended)"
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

        Map<Integer, Integer> count = new HashMap<>(); // value -> copies inside the window
        int distinct = 0;                              // values with count >= 1
        StringBuilder out = new StringBuilder();
        for (int right = 0; right < n; right++) {
            // Once the window is full, its oldest value x[right - k] leaves first.
            if (right >= k) {
                int leaving = x[right - k];
                int copies = count.get(leaving);
                if (copies == 1) {
                    count.remove(leaving);             // its last copy is gone
                    distinct--;
                } else {
                    count.put(leaving, copies - 1);
                }
            }

            // Then x[right] enters: the window is x[right - k + 1 .. right] (or shorter at the start).
            int before = count.getOrDefault(x[right], 0);
            if (before == 0) {
                distinct++;                            // a value the window did not have
            }
            count.put(x[right], before + 1);

            if (right >= k - 1) {                      // a full window ends at right
                if (right > k - 1) {
                    out.append(' ');
                }
                out.append(distinct);
            }
        }
        System.out.println(out);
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

```javascript title="Approach 1: frequency map with a distinct counter (JavaScript)"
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
const x = numbers.slice(2, 2 + n);       // values up to 10^9: exact in a Number

const count = new Map();                 // value -> copies inside the window
let distinct = 0;                        // values with count >= 1
const answers = [];
for (let right = 0; right < n; right++) {
  // Once the window is full, its oldest value x[right - k] leaves first.
  if (right >= k) {
    const leaving = x[right - k];
    const copies = count.get(leaving);
    if (copies === 1) {
      count.delete(leaving);             // its last copy is gone
      distinct--;
    } else {
      count.set(leaving, copies - 1);
    }
  }

  // Then x[right] enters: the window is x[right - k + 1 .. right] (or shorter at the start).
  const before = count.get(x[right]) || 0;
  if (before === 0) distinct++;          // a value the window did not have
  count.set(x[right], before + 1);

  if (right >= k - 1) answers.push(distinct); // a full window ends at right
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**O(n) expected.** Line by line:

- Reading the input: O(n).
- The loop runs n times. Each iteration does at most one "leave" (a `get`, then a `put` or `remove`) and one "arrive" (a `getOrDefault` and a `put`): a constant number of map operations, each O(1) on average assuming the values' hash codes spread well over the map's buckets.
- Appending a number of at most 6 digits to the `StringBuilder`: O(1) amortized per window. The `StringBuilder` doubles its capacity when full, so all appends together cost O(total length).
- Total: O(n) expected.

What "expected" hides: a Java `Integer`'s hash code is the value itself, so an input author can choose values that share a few buckets. In a plain chained table that would make each operation O(k). Current Java `HashMap` implementations turn a crowded bucket into a balanced tree, which for comparable keys such as `Integer` keeps an operation at about O(log k). That is implementation behaviour, not a guarantee of the `Map` API (section 9 tries such an input). JavaScript's `Map` is also a hash table, with the same "on average" bound.

Measured on my machine (shared with other jobs, so times vary): 0.15–0.5 s for the whole Java program at n = 2 · 10^5, JVM start included, and 0.05–0.15 s for the JavaScript one, on random values, all-equal values, increasing values, and k from 2 to n.

#### Space complexity

**O(n + k) expected**: the input array (n `int`s), the output (n − k + 1 numbers), and a map that never holds more than k entries, because values whose count reaches 0 are removed. Each `HashMap` entry costs tens of bytes (a node, a boxed `Integer` key and a boxed count).

#### The bridge to the next approach

> "The map is only there because the values are up to 10^9, so I can't index an array by value. But there are at most n different values. If I sort a copy of the array and give each value its position in the sorted list of distinct values, its rank, every value becomes a number from 0 to D − 1, and the counts fit in a plain `int` array. That costs one sort, O(n log n), but then each slide is two array accesses with no hashing at all: a bound that doesn't depend on hash codes, and no boxing."

### Approach 2: Coordinate compression and a count array

#### What I say out loud

> "Same sliding window, different bookkeeping. First I compress the values: sort a copy, remove duplicates, and replace each x_i by its rank in that list, found by binary search. Now every value is an index from 0 to D − 1, so `count` is an `int[]` of size n. The window loop is the same as before, with `count[id]` instead of map calls. O(n log n) for the sort and the binary searches, then O(n) for the loop, with no assumption about the input."

#### Intuition

The problem only cares whether two values are **equal**, never how big they are. So any renaming that keeps equal values equal and different values different gives the same answers. Ranks in the sorted list of distinct values are such a renaming, and they are small enough to index an array. This renaming is called **coordinate compression**.

```text
values:          40     7      40     10^9   7      7      40
sorted, unique:  7      40     10^9
rank:            0      1      2

id[i]:           1      0      1      2      0      0      1
```

#### Algorithm

1. Compress:
   - `sorted` = copy of x, sorted increasingly;
   - keep the first copy of each value: `sorted[0 .. unique − 1]` are the D distinct values in increasing order;
   - `id[i]` = position of x[i] in `sorted[0 .. unique − 1]`, found by binary search.
2. `count = new int[n]` (D ≤ n), `distinct = 0`.
3. For `right` from 0 to n − 1:
   - if `right ≥ k`: decrease `count[id[right − k]]`; if it became 0, decrease `distinct`;
   - increase `count[id[right]]`; if it was 0 before, increase `distinct`;
   - if `right ≥ k − 1`, append `distinct`.
4. Print the output once.

#### Why it is correct

- **The renaming keeps equality:** binary search returns, for each x[i], the one position in the duplicate-free sorted list that holds x[i], so `id[i] = id[j]` exactly when `x[i] = x[j]`. The number of different values in any window is therefore the same before and after renaming.
- **Every lookup succeeds:** every x[i] is in the list, since the list was built from x.
- **The window loop is Approach 1 with an array instead of a map**, so its invariant and argument carry over unchanged: `count[r]` is the number of copies of the value of rank r in the tracked window, and `distinct` is the number of ranks with a nonzero count.

#### Dry run

`7 3` / `40 7 40 1000000000 7 7 40`: the same shape as Example 1 with large values, so the answers are again `2 3 3 2 2`. The ranks are 7 → 0, 40 → 1, 10^9 → 2, so `id = [1, 0, 1, 2, 0, 0, 1]`. The table shows the first three slots of `count` (the other four stay 0).

| right | id leaving | id arriving | count[0..2] after | distinct | Printed |
|---|---|---|---|---|---|
| 0 | | 1 (new) | [0, 1, 0] | 1 | |
| 1 | | 0 (new) | [1, 1, 0] | 2 | |
| 2 | | 1 | [1, 2, 0] | 2 | 2 |
| 3 | 1 (2 → 1) | 2 (new) | [1, 1, 1] | 3 | 3 |
| 4 | 0 (1 → 0) | 0 (0 → 1) | [1, 1, 1] | 3 | 3 |
| 5 | 1 (1 → 0) | 0 | [2, 0, 1] | 2 | 2 |
| 6 | 2 (1 → 0) | 1 (new) | [2, 1, 0] | 2 | 2 |

Prints `2 3 3 2 2`. On Example 1 itself the ranks are 1 → 0, 2 → 1, 3 → 2, and the table is the one of Approach 1 with values replaced by ranks.

#### Java code

```java title="Approach 2: coordinate compression and a count array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] x = readNumbers(in, n);

        int[] id = compress(x);                        // x[i] -> its rank among the distinct values
        int[] count = new int[n];                      // at most n distinct values, so n slots suffice
        int distinct = 0;
        StringBuilder out = new StringBuilder();
        for (int right = 0; right < n; right++) {
            if (right >= k && --count[id[right - k]] == 0) { // x[right - k] leaves; last copy?
                distinct--;
            }
            if (count[id[right]]++ == 0) {             // x[right] enters; was it absent?
                distinct++;
            }
            if (right >= k - 1) {
                if (right > k - 1) {
                    out.append(' ');
                }
                out.append(distinct);
            }
        }
        System.out.println(out);
    }

    /** Replaces each value by its position in the sorted list of distinct values (0, 1, 2, ...). */
    static int[] compress(int[] x) {
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        int unique = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[unique++] = sorted[i];          // keep the first copy of each value
            }
        }
        int[] id = new int[x.length];
        for (int i = 0; i < x.length; i++) {
            id[i] = Arrays.binarySearch(sorted, 0, unique, x[i]);
        }
        return id;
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

One trap specific to JavaScript: `Array.prototype.sort()` without a comparator compares values **as text**, so `[9, 10]` sorts to `[10, 9]`. An `Int32Array` sorts numerically, and every value (at most 10^9) fits in a 32-bit signed integer, whose limit is 2^31 − 1 ≈ 2.1 · 10^9.

```javascript title="Approach 2: coordinate compression and a count array (JavaScript)"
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

// Replaces each value by its position in the sorted list of distinct values (0, 1, 2, ...).
function compress(x) {
  // Int32Array.sort compares numerically (a plain Array.sort would compare as text).
  const sorted = Int32Array.from(x).sort();
  let unique = 0;
  for (let i = 0; i < sorted.length; i++) {
    if (i === 0 || sorted[i] !== sorted[i - 1]) sorted[unique++] = sorted[i];
  }
  const id = new Int32Array(x.length);
  for (let i = 0; i < x.length; i++) {
    let lo = 0;
    let hi = unique - 1;
    while (lo < hi) {                    // first position whose value is >= x[i]
      const mid = (lo + hi) >> 1;
      if (sorted[mid] < x[i]) lo = mid + 1;
      else hi = mid;
    }
    id[i] = lo;
  }
  return id;
}

const numbers = readNumbers();
const n = numbers[0];
const k = numbers[1];
const x = numbers.slice(2, 2 + n);       // values up to 10^9 < 2^31: fit an Int32Array

const id = compress(x);
const count = new Int32Array(n);         // at most n distinct values
let distinct = 0;
const answers = [];
for (let right = 0; right < n; right++) {
  if (right >= k && --count[id[right - k]] === 0) distinct--; // x[right - k] leaves; last copy?
  if (count[id[right]]++ === 0) distinct++;               // x[right] enters; was it absent?
  if (right >= k - 1) answers.push(distinct);
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**O(n log n) in the worst case**, with no assumption about the input. Line by line:

- `x.clone()` and the duplicate-removing pass: O(n).
- `Arrays.sort(int[])`: O(n log n). For this method the JDK documentation's implementation note describes a dual-pivot quicksort that offers O(n log n) performance "on all data sets"; that describes the current implementation rather than a contract, but no input is known to make it quadratic. (For JavaScript's typed-array `sort`, the language specification fixes neither the algorithm nor its cost; here it sorted 2 · 10^5 values in about 20 ms.)
- n binary searches over at most n values: O(n log n), at most about 18 comparisons each for n = 2 · 10^5.
- The window loop: n iterations of O(1) array work, so O(n), plus O(n) for the output.
- Total: O(n log n) for compression plus O(n) for the slides.

Measured: 0.13–0.7 s for the whole Java program and 0.06–0.26 s for JavaScript at n = 2 · 10^5, mostly close to Approach 1, because the JVM's start-up and the input parsing take much of the time. Two inputs separate them. With k = 2 and 2 · 10^5 different values, Approach 2 was slower (0.44–0.69 s against 0.32–0.39 s in Java), since the sort and the binary searches are then its main cost. On the hash-colliding input of section 9 it was faster (0.33–0.53 s against 0.64–0.95 s).

#### Space complexity

**O(n)**: the sorted copy, the `id` array and the `count` array are n `int`s each (4 bytes per entry, about 0.8 MB each at n = 2 · 10^5), plus the output.

## 5. Comparison table

n is the length of the array, k the window length.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Rebuild a set per window | O(n · k) | O(n · k) for well-spread hashes; 10^10 steps at k ≈ n/2 | O(k) |
| (Sort each window, count runs) | O(n · k log k) | O(n · k log k) | O(k) |
| 1. Frequency map + distinct counter | O(n), if hash codes spread well | O(n · k) for chained buckets; about O(n log k) with current Java tree buckets for `Integer` keys (not an API guarantee) | O(k) map entries, tens of bytes each |
| 2. Coordinate compression + count array | O(n log n) | O(n log n) per the JDK implementation note | O(n) `int`s |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Rebuild a set | The definition; nothing to get wrong | Quadratic when k is around n/2 | To state the baseline; as a test oracle |
| (Sort each window) | No hashing | Slower than rebuilding a set | Never; mentioned only to rule it out |
| 1. Frequency map | One pass, the standard interview answer, works on a stream | Expected bound only; boxing in Java | The interview answer |
| 2. Compression + array | No hash assumptions, primitive arrays, fast inner loop | Needs the whole array first (to sort), one more step to explain | Adversarial input, judges with anti-hash tests, or when you want a guaranteed bound |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 1, the frequency map with a distinct counter. It is the answer interviewers expect for "distinct elements in every window", it is a dozen lines, and it shows the key idea: the answer changes only when a count crosses 0. Say "O(n) expected" and what that assumes.

**When the other one is better:** Approach 2 when the input may be built against hash tables (contest judges with hacking phases) or when you want a bound with no assumption. It also generalises well: once values are ranks, the same `int` array works for later problems on the same data, such as [[cses-sliding-window-mode|Sliding Window Mode]]. Its one limitation: it needs every value before the first answer, so it does not work on an endless stream, where Approach 1 does.

**Is it optimal?** In the worst case a correct algorithm must look at essentially every element, since changing a single value can change the answer of every window that contains it, and it must print n − k + 1 numbers. So Ω(n) is a lower bound, and Approach 1 matches it in expectation. Stop here; the remaining risks are the order of the counter updates and the output speed, not the algorithm.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` maps a value to its copies in the window. I remove a value from the map when its count hits 0, so the map never grows beyond k entries. I could then even use `count.size()` as the answer, but the explicit `distinct` counter is the version that also works with an array."

> "The window ending at `right` is full once `right ≥ k − 1`; that's when I start printing. Before that I'm only filling the first window."

> "The leaving value is `x[right − k]`, not `x[right − k + 1]`: the new window starts at `right − k + 1`, so the one just before it leaves."

> "Output: one `StringBuilder`, a space before every number except the first, one `println` at the end. Printing 2 · 10^5 numbers one call at a time is much slower."

### Testing out loud

I run the recommended Java program and the JavaScript one on each case; both printed exactly the outputs below.

| Input | Printed | What it checks |
|---|---|---|
| `7 3` / `1 2 1 3 2 2 1` | `2 3 3 2 2` | Example 1, the dry run |
| `5 5` / `1000000000 3 1000000000 3 8` | `3` | k = n, values at the limit |
| `1 1` / `5` | `1` | n = 1 |
| `4 1` / `9 9 9 9` | `1 1 1 1` | k = 1 |
| `4 4` / `1 2 3 4` | `4` | all different |
| `5 3` / `3 3 3 7 7` | `1 2 2` | a value's last copy leaves |
| `6 2` / `1 1000000000 1 1000000000 1 1000000000` | `2 2 2 2 2` | both value limits |

**Walking through `5 3` / `3 3 3 7 7` out loud:** first window `3 3 3`, count {3: 3}, distinct 1. Slide: a 3 leaves (3 → 2, still present), 7 arrives (new): 2. Slide: a 3 leaves (2 → 1), 7 arrives (1 → 2): 2. Output `1 2 2`.

**Official test:** all three programs on this page print the expected output on the official CSES test stored with this site (n = 100, k = 10). The test file adds 1,500 random small inputs checked against an independent TreeSet-per-window reference, and, for the two fast approaches, inputs at n = 2 · 10^5 (all equal, all different, few and many distinct values, k from 1 to n, and hash-colliding values) checked against a TreeMap-based reference.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Window definition, "different", output format, value range |
| Brute force | 2 min | A set per window, O(n · k), and why it is too slow |
| Derive | 3 min | One leaves, one arrives; counts per value; when `distinct` changes |
| Code | 6 min | Fast input, the loop with leave and arrive, one output string |
| Test | 4 min | Example, k = 1, k = n, all equal, a value leaving and returning |
| Robustness | 2 min | Expected vs worst case; compression as the deterministic version |

If stuck, write two neighbouring windows one above the other and cross out what they share.

## 9. Interviewer challenges

### About correctness

#### Why do you need counts? Wouldn't a set be enough if you add and remove as you slide?

**What they are testing:** whether you see why removal needs multiplicities.

**How to reason:** when a value leaves, the question is whether *another* copy is still inside. A set cannot answer that.

**What I say:** "With a set, removing the leaving value would forget it even if a second copy is still in the window. In `1 2 1 3`, k = 3, the first 1 leaves but the other 1 stays: a set would drop 1 and report 2 instead of 3. The count tells me to remove the value only when its last copy goes."

**Nuance:** a set does work if, before removing, you check whether the leaving value appears elsewhere in the new window, but that check costs O(k) and brings back the slow version.

#### What if a value leaves and the same value arrives in one slide?

**What they are testing:** care with the order of updates.

**How to reason:** both updates change the same count; follow them one at a time.

**What I say:** "Its count goes down by one and up by one. If it was the only copy, leaving takes `distinct` down and arriving takes it back up, so the answer is unchanged, which is right because the window still holds that value. Example 1 at `right = 4` does exactly this. If I arrived first and then left, the count would go 1 → 2 → 1 and `distinct` wouldn't move at all; either order gives the same printed answer."

**Nuance:** the bug to avoid is computing the answer between the two updates; I only print after both.

### About complexity and robustness

#### You said O(n). Can an input make the hash map slow?

**What they are testing:** the difference between expected and worst-case bounds, and how Java's `HashMap` behaves.

**How to reason:** who chooses the keys? The values are the keys, and the input author chooses them.

**What I say:** "It's O(n) expected, assuming the values hash evenly. An `Integer`'s hash code is the value itself, and `HashMap` picks a bucket from the low bits after mixing in the high 16 bits, so I can choose values that land in the same few buckets. I built 50,000 different values up to 10^9, each appearing 4 times in a shuffled array of 2 · 10^5, that all fall into the same 4 of the map's 2^16 buckets; with k = 50,000 the window holds up to 34,329 of them at once. Current Java turns crowded buckets into trees, so the program still ran, in 0.64–0.95 s against 0.33–0.53 s for the compression version, on a machine shared with other jobs. That's implementation behaviour, not a promise. If I need a guarantee, I compress the values and count in an array: O(n log n) with no hashing."

**Nuance:** CSES's tests are fixed, but judges with hacking phases see anti-hash tests aimed at unseeded tables, C++ `unordered_map` in particular. The standard defences are compression (sorting) or hashing with a random seed and a strong mixing function.

#### Why not an array indexed by the value?

**What they are testing:** whether you check memory before reaching for an array.

**How to reason:** an array indexed by value needs one slot per possible value.

**What I say:** "Values go up to 10^9, so the array would need 10^9 + 1 `int`s, 4 GB. With a 512 MB heap, `new int[1_000_000_001]` throws `OutOfMemoryError` (I tried it). There are at most n = 2 · 10^5 *different* values, though, so after compression an array of n `int`s is enough."

**Nuance:** when the statement bounds the values by something small (say x_i ≤ 10^6), the direct array is the simplest and fastest choice.

## 10. Follow-up questions the interviewer might ask

**"The values arrive as an endless stream; print the answer after each new value once k have arrived."**
Approach 1 works as is, but it must remember the last k values to know which one leaves: keep them in a circular buffer of size k. Memory O(k), O(1) expected per value. Compression is not possible, since future values are unknown.

**"Many queries: how many different values in x[l..r], for arbitrary l and r?"**
Windows no longer move one step at a time. Offline (all queries known), sort them by r and keep, for each value, only its last occurrence marked in a Fenwick tree; a query counts marks in [l, r]: O((n + q) log n). That is [[cses-distinct-values-queries|Distinct Values Queries]].

**"Instead of a fixed k, find the number of subarrays with at most k different values."**
A variable-size window: for each right end, move the left end forward while the window has more than k different values, and add the window's length to the answer. O(n) expected. That is [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]].

**"Report the most frequent value in each window instead of the number of different ones."**
The counts are the same, but "which value has the largest count" is not decided by one count crossing 0: you need an ordered structure over (count, value). That is [[cses-sliding-window-mode|Sliding Window Mode]].

**"Memory is tight: you can't afford a map entry per value."**
If approximate answers are acceptable, sketches such as HyperLogLog estimate distinct counts in a few kilobytes, but the classic ones do not support removal, so sliding windows need specialised variants. For exact answers, O(k) memory is needed in the worst case, since the window's values are all different.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using a set without counts.** Removing a leaving value forgets copies still in the window (section 9).
- **Calling the hash map version "O(n)" without "expected".** The input chooses the keys.
- **Reaching for an array indexed by value.** 10^9 slots do not fit; compress first.
- **Thinking the window needs to be re-scanned when `distinct` might change.** It changes only when a count crosses between 0 and 1, which is decided by that one count.

### Implementation mistakes

> [!MISTAKE] Removing the wrong element, or starting to remove one step late
> Removing only when `right > k` instead of `right >= k` lets the first leaving value stay, so one window holds k + 1 values: Example 1 prints `2 3 3 3 2` instead of `2 3 3 2 2` (verified). The value that leaves when the window ends at `right` is `x[right − k]`.

- **Setting a count to 0 but keeping the key, then printing `count.size()`.** The map then also counts absent values: Example 1 prints `2 3 3 3 3` instead of `2 3 3 2 2` (verified). Either remove keys at 0 or keep the explicit counter.
- **JavaScript: sorting numbers with a plain `Array.prototype.sort()`.** It compares as text, so compression breaks: `3 2` / `9 10 9` prints `1 1` instead of `2 2` (verified). Use a typed array or `sort((a, b) => a - b)`.
- **Printing each number with its own `System.out.print`.** Correct, but much slower than one `StringBuilder` for 2 · 10^5 numbers.
- **Reading with `Scanner`.** Much slower per token than `BufferedReader` with `StringTokenizer`.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window whose state is a **frequency table** (a count per value) plus a summary that changes only when a count crosses a threshold. Each slide is one decrement and one increment, so each window costs O(1) instead of O(k). The site's lesson [[a2-sliding-window|Sliding Window]] covers fixed windows and the "richer state" version used here, and [[a2-frequency-counting|Frequency Counting]] covers count tables.

**Signals in the problem statement:**

- "for each window of size k" (or "every k consecutive elements").
- A question about the multiset of values in the window: how many different, does any repeat, is it an anagram of something.
- n up to 10^5–10^6, so O(n · k) is too slow.
- Large values with a small number of different ones: a hash map, or coordinate compression into an array.

**Related problems in this list:**

- [[cses-sliding-window-mode|Sliding Window Mode]]: the same counts, but the answer is the most frequent value, which needs an ordered structure.
- [[nc-contains-duplicate-ii|Contains Duplicate II]]: "does any window of size k + 1 contain a repeat?", the same sliding counts with a yes/no answer.
- [[nc-permutation-in-string|Permutation in String]]: a fixed window whose count table is compared with a target table.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: the window's length is no longer fixed; it shrinks while there are too many different values.
- [[cses-distinct-values-queries|Distinct Values Queries]]: arbitrary ranges instead of a sliding window, answered offline with a Fenwick tree.
- [[cses-sliding-window-sum|Sliding Window Sum]]: the simplest fixed window, where the state is a single running sum.

**Takeaway:** when a window slides, ask what one leaving and one arriving value can change. If the answer depends only on whether counts are zero, a count table and a counter make every slide O(1).

### Practice exercises

Each exercise uses the same sliding count table. The solutions are static methods (no `Main` class), tested against brute force on 3,000 random inputs.

**Easy: windows with no repeat.** Given an array and k, count the windows of size k in which all k values are different. For `4 1 4 2 3 2` and k = 3 the answer is 2 (`1 4 2` and `4 2 3`).

> [!HINT] Hint
> A window has no repeat exactly when its number of different values equals k.

```java title="Practice (easy): windows of size k with no repeated value"
static int countAllDifferent(int[] x, int k) {
    Map<Integer, Integer> count = new HashMap<>();
    int distinct = 0;
    int windows = 0;
    for (int right = 0; right < x.length; right++) {
        if (right >= k && count.merge(x[right - k], -1, Integer::sum) == 0) {
            distinct--;                                  // the last copy of the oldest value left
        }
        if (count.merge(x[right], 1, Integer::sum) == 1) {
            distinct++;                                  // a value the window did not have
        }
        if (right >= k - 1 && distinct == k) {
            windows++;                                   // k values, k different ones
        }
    }
    return windows;
}
```

**Medium: values seen exactly once.** For each window of size k, print how many values occur in it exactly once. For `4 1 4 2 3 2` and k = 3 the answer is `1 3 3 1`.

> [!HINT] Hint
> Keep a counter `singles` of values whose count is exactly 1. A count change affects it only when the count moves to or from 1: going 0 → 1 or 2 → 1 adds one single, going 1 → 0 or 1 → 2 removes one.

```java title="Practice (medium): values that occur exactly once in each window"
static int[] singlesPerWindow(int[] x, int k) {
    Map<Integer, Integer> count = new HashMap<>();
    int singles = 0;                                     // values with count exactly 1
    int[] answer = new int[x.length - k + 1];
    for (int right = 0; right < x.length; right++) {
        if (right >= k) {
            singles += change(count, x[right - k], -1); // the oldest value leaves
        }
        singles += change(count, x[right], +1);         // the newest enters
        if (right >= k - 1) {
            answer[right - k + 1] = singles;
        }
    }
    return answer;
}

/** Applies the change and returns how the number of "exactly once" values moved (-1, 0 or +1). */
static int change(Map<Integer, Integer> count, int value, int delta) {
    int before = count.getOrDefault(value, 0);
    int after = before + delta;
    count.put(value, after);
    return (after == 1 ? 1 : 0) - (before == 1 ? 1 : 0);
}
```

**Hard: subarrays with exactly d different values.** Count the subarrays of any length that contain exactly d different values. For `1 2 1 3` and d = 2 the answer is 4 (`1 2`, `1 2 1`, `2 1`, `1 3`).

> [!HINT] Hint
> "Exactly d" is hard to slide directly, but "at most d" is easy: for each right end, the valid left ends form one interval that only moves right. Then exactly(d) = atMost(d) − atMost(d − 1).

```java title="Practice (hard): subarrays with exactly d different values"
static long countExactlyDistinct(int[] x, int d) {
    return atMostDistinct(x, d) - atMostDistinct(x, d - 1);
}

/** Subarrays with at most limit distinct values: for each right end, the longest valid window. */
static long atMostDistinct(int[] x, int limit) {
    if (limit <= 0) {
        return 0;
    }
    Map<Integer, Integer> count = new HashMap<>();
    int distinct = 0;
    long total = 0;
    int left = 0;
    for (int right = 0; right < x.length; right++) {
        if (count.merge(x[right], 1, Integer::sum) == 1) {
            distinct++;
        }
        while (distinct > limit) {                       // shrink until valid again
            if (count.merge(x[left], -1, Integer::sum) == 0) {
                distinct--;
            }
            left++;
        }
        total += right - left + 1;                       // x[left..right], x[left+1..right], ...
    }
    return total;
}
```

## 13. 60-second revision card

**Key insight:** sliding the window changes one count down and one count up; the number of different values changes only when a count goes 1 → 0 or 0 → 1.

**Invariant:** after index `right`, `count[v]` is the number of copies of v in x[right − k + 1 .. right] (or the prefix, before the first window is full), and `distinct` is the number of v with `count[v] > 0`.

**Complexity:** O(n) expected time, O(k) extra space with a hash map; O(n log n) guaranteed with coordinate compression and an `int` array.

**Code skeleton:**

```java title="Sliding Window Distinct Values, frequency map"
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
        int[] x = new int[n];
        st = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
            x[i] = Integer.parseInt(st.nextToken());
        }
        Map<Integer, Integer> count = new HashMap<>();
        int distinct = 0;
        StringBuilder out = new StringBuilder();
        for (int right = 0; right < n; right++) {
            if (right >= k && count.merge(x[right - k], -1, Integer::sum) == 0) {
                count.remove(x[right - k]);
                distinct--;
            }
            if (count.merge(x[right], 1, Integer::sum) == 1) distinct++;
            if (right >= k - 1) out.append(right > k - 1 ? " " : "").append(distinct);
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- The leaving value is `x[right − k]`; start printing at `right = k − 1`.
- A set is not enough: removal needs counts.
- Values up to 10^9: no direct array; hash map or compression.
- One `StringBuilder` for the output.

**What to say in one breath:** "I slide a window of size k, keeping a count per value and the number of values with a nonzero count; each slide decrements the leaving value's count and increments the arriving one's, and the distinct count changes only when a count crosses zero. O(n) expected with a hash map, or O(n log n) guaranteed if I compress the values and count in an array."
