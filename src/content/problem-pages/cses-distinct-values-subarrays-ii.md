---
problemId: cses-distinct-values-subarrays-ii
title: Distinct Values Subarrays II
source: cses
sourceUrl: https://cses.fi/problemset/task/2428
difficulty: medium
patterns: [sorting-searching, sliding-window, two-pointers, hashing, frequency-counting]
relatedLessons: [a2-sliding-window, a2-two-pointers, a2-frequency-counting, a2-hashing, a3-binary-search, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of n whole numbers and a limit k. Count how many **subarrays** (runs of neighbouring elements, at least one element long) contain **at most k different values**. Runs at different positions count separately. This is a whole program: it reads standard input and writes standard output.

A picture to keep in mind: a shelf of jars in a row, each with a label such as "jam" or "honey". You want to know how many stretches of neighbouring jars show at most k different labels, so that they fit in a box with k compartments.

**Example 1**

- Input: `6 2` on the first line, `4 7 4 1 1 7` on the second
- Output: `14`
- Why: the array has 6 · 7 / 2 = 21 runs. Seven of them contain three different values (4, 7 and 1): `4 7 4 1`, `7 4 1`, `4 7 4 1 1`, `7 4 1 1`, `4 7 4 1 1 7`, `7 4 1 1 7` and `4 1 1 7`. The other 14 have one or two different values, for example `4 7 4` (values 4 and 7) and `1 1` (only 1).

**Example 2**

- Input: `4 1` / `5 5 5 5`
- Output: `10`
- Why: every run holds only the value 5, so all 4 · 5 / 2 = 10 runs count.

**Example 3**

- Input: `3 3` / `1 2 3`
- Output: `6`
- Why: no run can hold more than 3 different values, so all 6 runs count.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 (the values; they can repeat).
- The first line has n and k, the second line the n values.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. A correct program is short; the interview is about counting all the runs without visiting them one by one, and about why that counting is allowed. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes.
2. Write the slowest program you are sure is correct and estimate its running time at n = 2 · 10^5.
3. Ask: if a run has at most k different values, what about a shorter run inside it? And a longer run around it?
4. Work out the largest possible answer before choosing a type for it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix where a run ends. As its start moves to the left, the number of different values can only stay the same or grow. So the good starts for that end form one unbroken block. Where does the block begin and end?

> [!HINT] Hint 2: the kind of tool you need
> Keep a run whose both ends only move to the right: add the next value on the right, and while the run has more than k different values, remove values from the left. You need to know, in constant time, how many different values are inside: keep a count for each value and a counter of how many values have a count above zero.

> [!HINT] Hint 3: almost the whole plan
> For each `right`: add one copy of `a[right]` (if its count goes from 0 to 1, `distinct++`); while `distinct > k`, remove one copy of `a[left]` (if its count drops to 0, `distinct--`) and move `left` forward. Now every start from `left` to `right` is good for this end, so add `right − left + 1` to the answer. The answer can exceed 2 · 10^10, so use a 64-bit type.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 14, 10 and 6 for the three examples
- [ ] I can say why the good starts for one end form a single block that ends at the end itself
- [ ] I know the largest possible answer and that it does not fit in a 32-bit `int`
- [ ] I can say why "exactly k different values" is harder than "at most k"

## 3. Interview script: understand the problem (≈2 min)

I treat it as if an interviewer had posed it. The questions are about what a subarray is, what "different values" means, and the sizes.

**Me:** I count pairs of positions l ≤ r such that the run from l to r contains at most k different values, and print the count. Contiguous and non-empty?

**Interviewer:** Yes.

**Me:** "Different values" means the size of the set of values in the run? So `4 7 4` has 2, not 3?

**Interviewer:** Right, repeats count once.

**Me:** And k is between 1 and n, values between 1 and 10^9. The values are large, so I can't index an array by value directly; I'll need a hash map or to rename the values to small numbers first.

**Interviewer:** Either is fine.

**Me:** Let me do the first example by hand, `4 7 4 1 1 7` with k = 2, start by start. From the first 4: `4`, `4 7`, `4 7 4` are fine, and adding the 1 makes three values; every longer run from this start still has those three, so 3 runs. From the 7: `7`, `7 4`, then the 1 breaks it: 2 runs. From the second 4: `4`, `4 1`, `4 1 1`, then the 7: 3 runs. From the first 1: `1`, `1 1`, `1 1 7`, end: 3. Then 2 and 1 for the last two starts. 3 + 2 + 3 + 3 + 2 + 1 = 14.

**Me:** Sizes: with k = n every run counts, so the answer can be n(n + 1)/2 = 20,000,100,000 at n = 2 · 10^5. That's about 9 times the `int` limit, so the answer is a `long`. I'll read with a `BufferedReader`; `Scanner` is slow for 2 · 10^5 numbers.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | n(n + 1)/2 ≈ 2 · 10^10 runs: I cannot look at them one by one. Aim for O(n) or O(n log n). The answer can be that big: `long`. |
| 1 ≤ x_i ≤ 10^9 | Too big to index a counting array directly: a hash map, or rename the values to 0..m − 1 first (m = number of different values). |
| k ≥ 1 | Every single element is a good run on its own, so the window never has to become empty. |
| Time limit 1 s, memory 512 MB | Fast input; O(n) extra memory is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Subarrays are contiguous and non-empty | I count pairs (l, r) with l ≤ r. |
| Repeated values count once | The state I track is "how many values have at least one copy inside", not the run's length. |
| Output is one integer | One `println`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens until it has n, wherever the line breaks are. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- k = n (or k at least the number of different values): every run counts, the answer is n(n + 1)/2, the largest possible.
- All values equal: every run has one value, so again n(n + 1)/2 for any k.
- All values different with k = 1: only the n single elements count.
- Values near 10^9 and a mix of large and small values: no array indexed by the raw value.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the length of the array, positions are 0-based in code, **k** is the limit, **m** is the number of different values in the whole array (m ≤ n), and **D(l, r)** is the number of different values in the run a[l..r].

Two facts about D drive everything. Both come from one observation: a shorter run inside a longer one cannot contain a value the longer one does not have.

1. **Growing a run never lowers D.** If a[l..r] already has more than k different values, so does every run that contains it.
2. **Shrinking a run never raises D.** If a[l..r] has at most k, so does every run inside it.

### Alternative: every start, growing a set until it has too many values

Too slow for the largest tests (145 s measured at n = 2 · 10^5), so not a numbered approach. It is the natural first program and the one that reveals the structure.

#### What I say out loud

> "The most literal version would take every run and count its different values from scratch: O(n³). Better: fix the start, extend the end one value at a time, and keep a set of the values seen. While the set has at most k values, count the run. As soon as it gets k + 1, stop: every longer run from this start contains those k + 1 values too. Still quadratic in the worst case, for example when every run is good."

#### Intuition

For a fixed start, the runs a[l..l], a[l..l + 1], … have D growing step by step (fact 1). So the good runs from l are a prefix of that list: walk it until it turns bad.

#### Algorithm

1. `count = 0`.
2. For each start l: empty set `values`; for r from l to n − 1: add a[r] to `values`; if its size exceeds k, stop this start; otherwise `count++`.
3. Print `count`.

#### Why it is correct

- **Invariant:** when the size test runs, `values` is exactly the set of values in a[l..r], so its size is D(l, r).
- **Counted runs are good:** a run is counted only right after its D was found to be at most k.
- **Stopping loses nothing:** once D(l, r) > k, every longer run from l has D > k too (fact 1).

#### Dry run

Input `6 2` / `4 7 4 1 1 7`. Each row is one start l. "Farthest good end" is the last r that was counted.

| l | Values added, with the set size | Stops because | Farthest good end | Runs counted | count |
|---|---|---|---|---|---|
| 0 | 4 (1), 7 (2), 4 (2), 1 (3) | 3 values | 2 | 3 | 3 |
| 1 | 7 (1), 4 (2), 1 (3) | 3 values | 2 | 2 | 5 |
| 2 | 4 (1), 1 (2), 1 (2), 7 (3) | 3 values | 4 | 3 | 8 |
| 3 | 1 (1), 1 (1), 7 (2) | end of array | 5 | 3 | 11 |
| 4 | 1 (1), 7 (2) | end of array | 5 | 2 | 13 |
| 5 | 7 (1) | end of array | 5 | 1 | 14 |

Prints `14`. Look at the "Farthest good end" column: 2, 2, 4, 5, 5, 5. It **never goes down** as the start moves right. That is fact 2 in action, and it is what the next approach exploits.

#### Java code

```java title="Alternative: growing a set from every start (too slow at n = 2 · 10^5)"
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
        int[] a = readNumbers(in, n);
        System.out.println(countByGrowingSets(a, k));
    }

    /** For each start l, grows the end r with a set of the values seen, until a (k+1)-th value appears. */
    static long countByGrowingSets(int[] a, int k) {
        long count = 0;                            // up to n(n+1)/2 = 2 * 10^10: long
        for (int l = 0; l < a.length; l++) {
            Set<Integer> values = new HashSet<>(); // distinct values of a[l..r]
            for (int r = l; r < a.length; r++) {
                values.add(a[r]);
                if (values.size() > k) {
                    break;                         // every longer subarray from l has this value too
                }
                count++;                           // a[l..r] has at most k distinct values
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

All values are read with one `readFileSync` and one `split`. The answer can reach 2 · 10^10; a JavaScript `Number` holds whole numbers exactly up to 2^53 − 1 ≈ 9.0 · 10^15, so plain numbers are exact here and `BigInt` is not needed.

```javascript title="Alternative: growing a set from every start (too slow at n = 2 · 10^5)"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const k = input[1];
const a = input.slice(2, 2 + n);

// For each start l, grows the end r with a set of the values seen, until a (k+1)-th value appears.
function countByGrowingSets(a, k) {
  let count = 0;  // at most n(n+1)/2 = 2e10: exact in a Number (below 2^53)
  for (let l = 0; l < a.length; l++) {
    const values = new Set();  // distinct values of a[l..r]
    for (let r = l; r < a.length; r++) {
      values.add(a[r]);
      if (values.size > k) {
        break;  // every longer subarray from l contains this value too
      }
      count++;  // a[l..r] has at most k distinct values
    }
  }
  return count;
}

process.stdout.write(countByGrowingSets(a, k) + '\n');
```

#### Time complexity

**O(n²) in the worst case** (expected, since each set operation is O(1) on average if hash codes spread well). Line by line: the l loop runs n times; for each l the r loop runs until the (k + 1)-th different value appears or the array ends; each step is one set insertion. When every run is good (k = n, or all values equal) every start scans to the end: n(n + 1)/2 ≈ 2 · 10^10 insertions. Measured: 145 s (Java) at n = 2 · 10^5 with all values equal and k = 1; with all values different and k = n it did not finish in 150 s. At n = 2 · 10^4, all different, k = n: 4.9 s (Java) and 13.2 s (JavaScript).

#### Space complexity

**O(min(k, m))** for the set: it never holds more than k + 1 values, and never more than m.

#### The bridge to the next approach

> "The farthest good end only moves forward as the start moves forward. So when I move from start l to l + 1, I'm throwing away a set that already describes a[l + 1..f(l)], which I know is good, and rebuilding it from scratch. Instead I could keep one window and only ever move both ends forward. To make that work I need to remove a value from the left, which a plain set can't do when there are duplicates: I need a count per value."

**A rung I considered and skipped: binary search for each start.** Since the farthest good end f(l) grows with l, and for a fixed l "D(l, r) ≤ k" is true and then false as r grows, I could binary search for f(l). But each probe asks "how many different values are in a[l..mid]?", and answering that for an arbitrary range quickly needs an advanced structure (a Fenwick tree over last occurrences, or a persistent segment tree). That is more machinery than the window, for a slower result, so I go straight to the window. (Section 9 comes back to it.)

### Approach 1: Sliding window with a hash map of counts

#### What I say out loud

> "Two pointers, `left` and `right`, both moving only forward. A hash map stores how many copies of each value are inside the window, and `distinct` counts the values with a positive count. For each `right` I add a[right]; while `distinct` is over k, I remove a[left] and move `left`. Then the window is the longest good run ending at `right`, and every run ending at `right` that starts at `left` or later is good, so I add `right − left + 1`. Each pointer moves at most n times: O(n) expected."

#### Intuition

For a fixed end, the good starts form one block that reaches the end itself (fact 2: shrinking from the left keeps a run good). The window finds the left edge of that block, and the block's length is the number of good runs ending there. Counting per end, instead of listing runs, is what turns a 2 · 10^10 answer into an O(n) computation. The [[a2-sliding-window|sliding window lesson]] calls this "counting subarrays" and the [[a2-frequency-counting|frequency counting lesson]] covers the count-per-value map.

```text
right = 3 (the 1 arrives), k = 2

   index:   0   1   2   3   4   5
   a    :   4   7   4   1   1   7
            [-------------]            values {4, 7, 1}: 3 > k, shrink
                [---------]            drop 4: the window still has a 4 (count 2 -> 1), still 3 values
                    [-----]            drop 7: its count 1 -> 0, now {4, 1}: 2 values, stop
   good runs ending at 3:  "4 1" and "1"  ->  right - left + 1 = 3 - 2 + 1 = 2
```

```mermaid title="One step of the counting window"
flowchart TD
    A["right++ : freq[a[right]]++"] --> B{"count went 0 to 1?"}
    B -- yes --> C["distinct++"]
    B -- no --> D{"distinct > k ?"}
    C --> D
    D -- yes --> E["freq[a[left]]--; if it hit 0, distinct--; left++"]
    E --> D
    D -- no --> F["answer += right - left + 1"]
    F --> G{"more elements?"}
    G -- yes --> A
    G -- no --> H(["print answer"])
```

#### Algorithm

1. `freq` = empty hash map, `distinct = 0`, `left = 0`, `count = 0` (a `long`).
2. For `right` from 0 to n − 1:
   - `freq[a[right]]++`; if it became 1, `distinct++`;
   - while `distinct > k`: `freq[a[left]]--`; if it became 0, remove the key and `distinct--`; `left++`;
   - `count += right − left + 1`.
3. Print `count`.

#### Why it is correct

**Invariant:** after the `while` loop for a given `right`, `freq` holds the copies of each value in a[left..right], `distinct` = D(left, right) ≤ k, and `left` is the smallest start l with D(l, right) ≤ k.

- **The counters are right:** each value enters once (at `right`) and leaves once (at `left`), and `distinct` changes exactly when a count crosses between 0 and 1.
- **`left` is the smallest good start:** the loop stops at the first start where D ≤ k. Starts it skipped earlier stay bad: a start l was dropped only because D(l, r) > k for some earlier end r, and the later window a[l..right] contains a[l..r], so D(l, right) > k as well (fact 1).
- **Every start from `left` to `right` is good:** each such run lies inside a[left..right], so its D is at most k (fact 2). Starts before `left` are bad. So exactly `right − left + 1` good runs end at `right`.
- **Each good run is counted once,** at its own end.
- **The window never needs to be empty:** a single element has D = 1 ≤ k, so `left ≤ right` after shrinking.

The 20-second version: "For a fixed end, the good starts are a block ending at the end, because shrinking a run can't add values. The window keeps the longest good run ending at `right`, with a count per value and a distinct counter; a start that goes bad stays bad, so `left` only moves forward. Each end adds `right − left + 1`. Both pointers move at most n times: O(n) expected with a hash map, and the answer is a `long`."

#### Dry run

Input `6 2` / `4 7 4 1 1 7`. Counts are shown as value:count after the step.

| right | a[right] | Dropped from the left | left | Window | Counts | distinct | Added | count |
|---|---|---|---|---|---|---|---|---|
| 0 | 4 | | 0 | 4 | 4:1 | 1 | 1 | 1 |
| 1 | 7 | | 0 | 4 7 | 4:1, 7:1 | 2 | 2 | 3 |
| 2 | 4 | | 0 | 4 7 4 | 4:2, 7:1 | 2 | 3 | 6 |
| 3 | 1 | 4, 7 | 2 | 4 1 | 4:1, 1:1 | 2 | 2 | 8 |
| 4 | 1 | | 2 | 4 1 1 | 4:1, 1:2 | 2 | 3 | 11 |
| 5 | 7 | 4 | 3 | 1 1 7 | 1:2, 7:1 | 2 | 3 | 14 |

Prints `14`. At right = 3 the first drop (the 4) does not reduce `distinct`, because another 4 is still inside; only dropping the 7 does. That is why the shrinking is a `while` and why counts, not a set, are needed.

#### Java code

```java title="Approach 1: sliding window with a hash map of counts"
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
        int[] a = readNumbers(in, n);
        System.out.println(countWithHashMapWindow(a, k));
    }

    /** Sliding window a[left..right] with at most k distinct values; counts per right end. */
    static long countWithHashMapWindow(int[] a, int k) {
        Map<Integer, Integer> freq = new HashMap<>(); // value -> copies inside the window
        int distinct = 0;                          // number of keys with a positive count
        int left = 0;
        long count = 0;
        for (int right = 0; right < a.length; right++) {
            int added = freq.merge(a[right], 1, Integer::sum);
            if (added == 1) {
                distinct++;                        // a value the window did not have
            }
            while (distinct > k) {                 // too many values: drop from the left
                int leftValue = a[left];
                int remaining = freq.merge(leftValue, -1, Integer::sum);
                if (remaining == 0) {
                    freq.remove(leftValue);       // its last copy left the window
                    distinct--;
                }
                left++;
            }
            count += right - left + 1;             // starts left..right all work for this end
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

```javascript title="Approach 1: sliding window with a hash map of counts"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const k = input[1];
const a = input.slice(2, 2 + n);

// Sliding window a[left..right] with at most k distinct values; counts per right end.
function countWithMapWindow(a, k) {
  const freq = new Map();  // value -> copies inside the window
  let distinct = 0;        // number of values with a positive count
  let left = 0;
  let count = 0;           // at most 2e10: exact in a Number
  for (let right = 0; right < a.length; right++) {
    const added = (freq.get(a[right]) || 0) + 1;
    freq.set(a[right], added);
    if (added === 1) {
      distinct++;  // a value the window did not have
    }
    while (distinct > k) {  // too many values: drop from the left
      const leftValue = a[left];
      const remaining = freq.get(leftValue) - 1;
      if (remaining === 0) {
        freq.delete(leftValue);  // its last copy left the window
        distinct--;
      } else {
        freq.set(leftValue, remaining);
      }
      left++;
    }
    count += right - left + 1;  // starts left..right all work for this end
  }
  return count;
}

process.stdout.write(countWithMapWindow(a, k) + '\n');
```

#### Time complexity

**O(n) expected**, assuming the values' hash codes spread well. Line by line:

- The `for` loop moves `right` n times; each step does one map update and one addition.
- Each execution of the `while` body moves `left` forward once; `left` never moves back and never passes `right`, so over the **whole run** the body executes at most n times, not n times per `right`. This bound on the total is called **amortized analysis**.
- So there are at most 2n map operations, O(1) each on average: O(n) expected.

If an input made many values share a bucket, each map operation could cost more; current Java `HashMap` implementations turn a crowded bucket into a balanced tree, which keeps it near O(log n) for `Integer` keys, but that is implementation behaviour, not an API guarantee. Measured for the whole program at n = 2 · 10^5: 0.17–0.31 s in Java and 0.09–0.22 s in JavaScript.

#### Space complexity

**O(min(k, m)) expected** for the map: keys are removed when their count hits 0, so it holds at most k + 1 values at any moment. Plus the input array.

#### The bridge to the next approach

> "The only thing the hash map does is give each value a slot for its count. If I rename the values to 0, 1, …, m − 1 first, a plain `int` array does the same job: no hashing, no boxing, and no assumption about hash codes. Renaming costs a sort, O(n log n), once."

### Approach 2: Coordinate compression and a counting array (recommended)

#### What I say out loud

> "I sort a copy of the values and remove duplicates. Then each value's position in that sorted list, found by binary search, is its new name: a number from 0 to m − 1. This is called coordinate compression. Now the window's counts live in an `int[m]`. The window loop is the same as before. O(n log n) for the renaming, O(n) for the window, and nothing depends on hashing."

#### Intuition

The window only asks whether two positions hold the same value; it never needs the values themselves. Renaming them to small numbers keeps equality and makes them usable as array indexes. Binary search over the sorted distinct values does the renaming ([[a3-binary-search|binary search lesson]]).

```text
values      :  4  7  4  1  1  7
sorted, deduplicated:  [1, 4, 7]    -> 1 is name 0, 4 is name 1, 7 is name 2
renamed (id):  1  2  1  0  0  2

the window then counts names in freq[0..2] instead of a hash map
```

#### Algorithm

1. Copy the array, sort it, and keep each value once: `sorted[0..m − 1]`.
2. For each i: `id[i]` = index of a[i] in `sorted[0..m − 1]` (binary search).
3. Run Approach 1's window on `id`, with `freq = new int[m]`:
   - `if (freq[id[right]]++ == 0) distinct++`;
   - `while (distinct > k) { if (--freq[id[left]] == 0) distinct--; left++; }`;
   - `count += right − left + 1`.
4. Print `count`.

#### Why it is correct

- **Renaming keeps exactly what the window needs:** two positions get the same name if and only if they hold the same value (the deduplicated list holds each value once, and binary search returns its one position). D(l, r) is therefore the same for `a` and `id`.
- **Every lookup succeeds:** every a[i] is in `sorted`, so `binarySearch` returns its index (never a negative "not found" code).
- **The window is Approach 1's, with an array instead of a map.** A name whose count is 0 simply stays in the array with 0; `distinct` is maintained by the 0 ↔ 1 crossings, so nothing needs removing.

#### Dry run

Input `6 2` / `4 7 4 1 1 7`, `sorted` = `1 4 7` (m = 3), `id` = `1 2 1 0 0 2`. `freq` is shown as [freq[0], freq[1], freq[2]], the counts of the values 1, 4 and 7.

| right | id[right] (value) | Dropped (ids) | left | freq | distinct | Added | count |
|---|---|---|---|---|---|---|---|
| 0 | 1 (4) | | 0 | [0, 1, 0] | 1 | 1 | 1 |
| 1 | 2 (7) | | 0 | [0, 1, 1] | 2 | 2 | 3 |
| 2 | 1 (4) | | 0 | [0, 2, 1] | 2 | 3 | 6 |
| 3 | 0 (1) | 1, 2 | 2 | [1, 1, 0] | 2 | 2 | 8 |
| 4 | 0 (1) | | 2 | [2, 1, 0] | 2 | 3 | 11 |
| 5 | 2 (7) | 1 | 3 | [2, 0, 1] | 2 | 3 | 14 |

Prints `14`, the same steps as Approach 1.

#### Java code

```java title="Approach 2: coordinate compression and a counting array (recommended)"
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
        int[] a = readNumbers(in, n);
        System.out.println(countWithCompressedWindow(a, k));
    }

    /** Replaces each value by its rank among the distinct values, then runs the window on an int[] counter. */
    static long countWithCompressedWindow(int[] a, int k) {
        int n = a.length;
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;                                 // number of distinct values
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[m++] = sorted[i];           // keep each value once, in increasing order
            }
        }
        int[] id = new int[n];                     // id[i] = rank of a[i], in 0..m-1
        for (int i = 0; i < n; i++) {
            id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);
        }

        int[] freq = new int[m];                   // freq[v] = copies of value v inside the window
        int distinct = 0;
        int left = 0;
        long count = 0;                            // up to n(n+1)/2 = 2 * 10^10: long
        for (int right = 0; right < n; right++) {
            if (freq[id[right]]++ == 0) {
                distinct++;                        // the window gains a new value
            }
            while (distinct > k) {
                if (--freq[id[left]] == 0) {
                    distinct--;                    // the last copy of that value left
                }
                left++;
            }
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

The copy goes in an `Int32Array`: every value is at most 10^9 < 2^31 − 1, so it fits, and a typed array's `sort()` compares numbers numerically (a plain array's `sort()` without a comparator would compare them as text, putting 10 before 9).

```javascript title="Approach 2: coordinate compression and a counting array (recommended)"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const k = input[1];
const a = input.slice(2, 2 + n);

// Index of value in sorted[0..m-1], which must contain it (binary search).
function rankOf(sorted, m, value) {
  let lo = 0;
  let hi = m - 1;
  while (lo < hi) {
    const mid = (lo + hi) >>> 1;
    if (sorted[mid] < value) lo = mid + 1;
    else hi = mid;
  }
  return lo;
}

// Replaces each value by its rank among the distinct values, then runs the window on a counter array.
function countWithCompressedWindow(a, k) {
  const n = a.length;
  const sorted = Int32Array.from(a).sort();  // typed arrays sort numerically; values fit in 32 bits
  let m = 0;                                 // number of distinct values
  for (let i = 0; i < n; i++) {
    if (i === 0 || sorted[i] !== sorted[i - 1]) {
      sorted[m++] = sorted[i];
    }
  }
  const id = new Int32Array(n);              // id[i] = rank of a[i], in 0..m-1
  for (let i = 0; i < n; i++) {
    id[i] = rankOf(sorted, m, a[i]);
  }

  const freq = new Int32Array(m);            // copies of each rank inside the window
  let distinct = 0;
  let left = 0;
  let count = 0;
  for (let right = 0; right < n; right++) {
    if (freq[id[right]]++ === 0) {
      distinct++;                            // the window gains a new value
    }
    while (distinct > k) {
      if (--freq[id[left]] === 0) {
        distinct--;                          // the last copy of that value left
      }
      left++;
    }
    count += right - left + 1;
  }
  return count;
}

process.stdout.write(countWithCompressedWindow(a, k) + '\n');
```

#### Time complexity

**O(n log n) in the worst case**, with no assumption about the input. Line by line:

- Copy and sort: O(n log n). For `Arrays.sort(int[])` the JDK documentation's implementation note describes a dual-pivot quicksort offering O(n log n) on all data sets; that describes the current implementation, not a contract. The JavaScript specification does not fix the sorting algorithm; it took milliseconds here.
- Deduplicate: one pass, O(n).
- Renaming: n binary searches over m ≤ n entries, O(n log m).
- Window: at most 2n pointer moves of O(1) array work, O(n), by the same amortized argument as Approach 1.

Measured for the whole program at n = 2 · 10^5: 0.17–0.35 s in Java and 0.11–0.21 s in JavaScript, about the same as the hash map; the log factor is cheap at this size.

#### Space complexity

**O(n)**: the sorted copy, the `id` array and `freq` (m ≤ n entries). That is more than Approach 1's O(min(k, m)) map, but in plain `int` arrays (about 2.4 MB at the limit).

## 5. Comparison table

n is the length of the array, k the limit, m the number of different values.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Growing a set from every start | O(n²) | O(n²), 145 s at n = 2 · 10^5 | O(min(k, m)) |
| 1. Window with a hash map | O(n), if hash codes spread well | Above O(n) if hash codes collide; about O(n log n) with current Java tree buckets (not an API guarantee) | O(min(k, m)) |
| 2. Compression + counting array | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Growing sets | Easiest to write; shows the "farthest good end only grows" pattern | Quadratic | As the baseline, and as a test oracle for small n |
| 1. Hash map window | Short and easy to code; one pass; memory only for the window's values | Expected bound only; boxing in Java | The interview answer, and when values arrive as a stream |
| 2. Compression + array | No hashing assumption; plain arrays, predictable speed | Two more steps of code (sort, rename); needs all values up front | The CSES submission, adversarial inputs, or when asked for a worst-case bound |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2, the window over compressed values. It has a worst-case bound with no hashing assumption, uses only `int` arrays, and runs well under the time limit.

**In the interview itself,** writing Approach 1 first is equally good and a little shorter: say "O(n) expected" and mention compression as the way to remove the hashing assumption. The part that earns the credit is the same in both: the per-end count `right − left + 1` and the argument for why `left` never moves back.

**Is it optimal?** In the worst case a correct algorithm has to look at essentially every element (changing one value can change the answer), so Ω(n) is a lower bound. Approach 1 meets it in expectation; Approach 2 adds a log factor for the sort, which is cheap here. Stop here: the remaining risks are the `int` answer and the shrinking loop, not the algorithm.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` is a `long`: with k = n every one of the 20,000,100,000 runs counts. With an `int` that input prints −1474736480."

> "The shrinking is a `while`: dropping one copy of a value doesn't always reduce `distinct`, because another copy may still be inside."

> "I add `right − left + 1`, not 1: I'm counting every good run that ends here, not the windows."

> "`distinct` changes only when a count crosses between 0 and 1. In the hash map version I also remove keys whose count drops to 0, so the map stays small."

### Testing out loud

**Example 1, `6 2` / `4 7 4 1 1 7`:** the dry-run table, 1 + 2 + 3 + 2 + 3 + 3 = 14.

**All equal, `4 1` / `5 5 5 5`:** `distinct` stays 1, nothing is dropped, the added amounts are 1, 2, 3, 4: total 10.

**k = n, `3 3` / `1 2 3`:** nothing is ever dropped, 1 + 2 + 3 = 6.

**All different, k = 1, `4 1` / `1 2 3 4`:** every new value pushes the old one out, each end adds 1: total 4.

**n = 1:** one run with one value, k ≥ 1, answer 1.

These are the exact outputs of the recommended Java and JavaScript programs, both run on every input below:

| Input | Expected | Java printed | JavaScript printed |
|---|---|---|---|
| `6 2` / `4 7 4 1 1 7` | 14 | 14 | 14 |
| `4 1` / `5 5 5 5` | 10 | 10 | 10 |
| `3 3` / `1 2 3` | 6 | 6 | 6 |
| `1 1` / `1000000000` | 1 | 1 | 1 |
| `4 1` / `1 2 3 4` | 4 | 4 | 4 |
| `4 2` / `1 2 3 4` | 7 | 7 | 7 |
| `5 1` / `3 3 8 8 8` | 9 | 9 | 9 |
| Official: `5 2` / `1 2 3 1 1` | 10 | 10 | 10 |
| Official: `100 3`, values 1 to 4 | 641 | 641 | 641 |
| n = 2 · 10^5, all different, k = n | 20000100000 | 20000100000 | 20000100000 |
| n = 2 · 10^5, all equal, k = 1 | 20000100000 | 20000100000 | 20000100000 |
| n = 2 · 10^5, all different, k = 1 | 200000 | 200000 | 200000 |
| n = 2 · 10^5, all different, k = 1000 | 199500500 | 199500500 | 199500500 |

**Official tests and more:** all three programs on this page print the expected answer on the 2 official CSES tests stored with this site, on a real JVM and on Node. The page's test file adds 1,500 random small inputs checked against an independent brute force, and n = 2 · 10^5 inputs checked against an independent method without a window (a Fenwick tree over last occurrences). The JavaScript versions were run on 318 inputs, official ones included, and printed the same as the Java versions on every one.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Contiguous, repeats count once, value range, answer up to 2 · 10^10 |
| Ladder | 5 min | Growing sets per start; notice the farthest good end only moves forward |
| Argue | 3 min | Good starts form a block ending at `right`; why `left` never moves back |
| Code | 6 min | Counts per value, `distinct`, `while` shrink, `right − left + 1`, `long` |
| Test | 4 min | Example, all equal, all different with k = 1, k = n |

Where the time should go: the counting argument. If you are stuck, run the growing-sets version on the example by hand and write down the farthest good end for each start.

## 9. Interviewer challenges

### About correctness

#### Why can you add `right − left + 1` for each `right`?

**What they are testing:** that you count runs, not windows, and can justify it.

**How to reason:** for a fixed end, which starts give a good run?

**What I say:** "After shrinking, a[left..right] has at most k different values. Any run ending at `right` that starts later is inside it, so it has at most k too. Any run starting before `left` was shown to have more than k. So the good runs ending at `right` are exactly those starting at left, left + 1, …, right: `right − left + 1` of them. Each good run is counted once, at its own end."

**Nuance:** this works for conditions that stay true when a run shrinks ("at most"). It does not work for "exactly k", which can break when a run shrinks.

#### Then how would you count runs with exactly k different values?

**What they are testing:** the subtraction trick.

**How to reason:** a run with exactly k values is one with at most k that does not have at most k − 1.

**What I say:** "exactly(k) = atMost(k) − atMost(k − 1). Runs with fewer than k values are counted by both and cancel. Two passes of the same window, still O(n) expected. On the example with k = 2 that is 14 − 7 = 7."

**Nuance:** a single window can't do it directly: a window with exactly k values can lose one value when it shrinks, so the set of good starts for an end is no longer a block that reaches the end.

#### Could you binary search the farthest good end for each start instead?

**What they are testing:** whether you can tell a real alternative from a complicated detour.

**How to reason:** binary search needs a monotone yes/no question and a fast way to answer each probe.

**What I say:** "The question 'is D(l, mid) ≤ k?' is monotone in mid, so binary search would find the farthest end. But each probe needs the number of different values in an arbitrary range, which takes something like a Fenwick tree over last occurrences or a persistent segment tree. That adds at least a log factor and a lot of code, while the window gets O(n) because the farthest end also only grows with l."

**Nuance:** the Fenwick idea does give a correct solution on its own (sweep `right`, keep a mark at the last occurrence of each value, and find the smallest good start from the marks), and this page's tests use it as an independent check. It is a good second opinion, not a better answer.

### About complexity

#### There's a `while` inside a `for`. Why is that linear?

**What they are testing:** amortized analysis.

**How to reason:** count how often `left` moves over the whole run.

**What I say:** "Each pass of the `while` body moves `left` forward by one, and `left` never goes back or past `right`. So across the entire run it moves at most n times. Together with n moves of `right`, that's at most 2n O(1) steps."

**Nuance:** the growing-sets alternative also has two nested loops and really is quadratic, because it restarts the end for every start. The window never restarts either pointer.

#### Your hash map is O(1) per operation. Always?

**What they are testing:** expected versus worst case.

**How to reason:** who chooses the keys? The input does.

**What I say:** "O(1) on average, assuming the values hash evenly, so O(n) expected. An adversary who knows the hash function can make values collide. Java's `HashMap` currently turns crowded buckets into trees, which limits the damage to about log n per operation for `Integer` keys, but that's implementation behaviour. If I want a guarantee, I compress the values with a sort and use an `int` array: O(n log n) worst case."

**Nuance:** compression needs all values in advance; for a stream, the hash map (or a balanced tree map, O(log k) per operation) is the option.

## 10. Follow-up questions the interviewer might ask

**"Count runs with exactly k different values."**
atMost(k) − atMost(k − 1), two windows: O(n) expected (exercise 2 below).

**"Count runs with at least k different values."**
All runs minus atMost(k − 1): n(n + 1)/2 − atMost(k − 1). O(n) expected.

**"Find the longest run with at most k different values."**
The same window; record `right − left + 1` as a maximum instead of adding it (exercise 1 below). That is the "longest substring with at most k distinct characters" interview classic.

**"No value may appear more than t times in the run."**
Same window, different condition: shrink while the count of the value just added exceeds t. Shrinking keeps it valid, so `right − left + 1` still counts. O(n) expected. With t = 1 this is [[cses-distinct-values-subarrays|Distinct Values Subarrays]].

**"The values arrive as a stream."**
The hash map window works online, but it must remember the values between `left` and `right` to remove them later (a queue), so memory is the longest good window, not O(1). Compression is not possible without all values.

**"Many queries, each with its own k, on the same array."**
Compress once (O(n log n)), then O(n) per query with the array window. If the queries were ranges of the array instead of values of k, the problem becomes much harder (offline sweeps with a Fenwick tree).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting windows instead of runs.** Adding 1 per `right` counts only the longest good run for each end: Example 1 would give 6 instead of 14.
- **Trying "exactly k" with one window.** It is not monotone; use atMost(k) − atMost(k − 1).
- **Calling the hash map version "O(n)" without "expected".**
- **Assuming the answer fits in an `int`.** It can reach 20,000,100,000.

### Implementation mistakes

> [!MISTAKE] Shrinking with `if` instead of `while`
> Removing one copy of a value does not always reduce `distinct`. On Example 1, when the 1 arrives the 4 and then the 7 must both leave; with `if` only the 4 leaves, the window `7 4 1` still has three values, and the program prints `15` instead of `14` (verified).

- **Using the map's size as `distinct` without removing keys at count 0.** The size never shrinks, the `while` loop runs `left` past the end of the array, and the Java program crashes with `ArrayIndexOutOfBoundsException` on Example 1 (verified). Either remove the key or keep a separate counter.
- **`count += right − left`** (missing the + 1): Example 1 prints `8` instead of `14` (verified).
- **An `int` answer.** With 2 · 10^5 different values and k = n it prints `-1474736480` instead of `20000100000` (verified).
- **Sorting values in JavaScript with a plain array's `sort()`** and no comparator: it compares as text, so the compressed order (and the binary search on it) is wrong for multi-digit values. Use a typed array or `sort((p, q) => p - q)`.

## 12. Pattern recognition

**The pattern:** a variable-size sliding window that **counts** valid subarrays: keep the longest valid window ending at each `right`, and add its length. It applies whenever the condition is "at most" something that cannot get worse when a run shrinks.

**Signals in the problem statement:**

- "count the subarrays" with an **at most** condition (at most k distinct values, sum at most x with positive values, at most t copies of each value);
- n around 10^5 or more and an answer that can be about n²/2, so the runs cannot be listed;
- "exactly k" in the statement: reach for atMost(k) − atMost(k − 1).

**Related problems in this list:**

- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: the same counting window with "no value repeated".
- [[cses-playlist|Playlist]]: the longest run with no repeated value: a maximum instead of a sum of window lengths.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the same as Playlist, on a string.
- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the same counts and `distinct` counter, but on windows of fixed size.
- [[cses-subarray-sums-i|Subarray Sums I]]: a variable window on sums of positive values.
- [[nc-minimum-window-substring|Minimum Window Substring]]: a "shortest valid" window with counts per character.

**Takeaway:** to count subarrays satisfying an "at most" condition, keep the longest valid window ending at each position and add its length. Anything "exactly" is a difference of two "at most" counts.

### Practice exercises

**Exercise 1 (easy): the longest run with at most k different values.** Return its length. For Example 1's array `4 7 4 1 1 7` with k = 2 the answer is 3 (`4 7 4`, `4 1 1` or `1 1 7`).

> [!HINT] Hint
> Use the same window. For each `right`, the window is the longest good run ending there. Keep the best length seen.

Solution: identical window; instead of adding `right − left + 1`, take its maximum. This version uses the map's size as the distinct count, so keys must be removed when their count reaches 0. O(n) expected time, O(min(k, m)) space.

```java title="Exercise 1: longest run with at most k different values"
/** Length of the longest subarray with at most k distinct values (k >= 1). */
static int longestWithAtMostK(int[] a, int k) {
    Map<Integer, Integer> freq = new HashMap<>();
    int left = 0;
    int best = 0;
    for (int right = 0; right < a.length; right++) {
        freq.merge(a[right], 1, Integer::sum);
        while (freq.size() > k) {              // the map holds only values with a positive count
            if (freq.merge(a[left], -1, Integer::sum) == 0) {
                freq.remove(a[left]);
            }
            left++;
        }
        best = Math.max(best, right - left + 1); // the longest valid window ending at right
    }
    return best;
}
```

**Exercise 2 (medium): runs with exactly k different values.** For `4 7 4 1 1 7` with k = 2 the answer is 7.

> [!HINT] Hint
> A run with exactly k values is counted by "at most k" and not by "at most k − 1".

Solution: atMost(k) − atMost(k − 1). For k = 1 the second call is atMost(0), where the window empties itself at every step (`left = right + 1`) and adds 0, so it returns 0. O(n) expected time.

```java title="Exercise 2: runs with exactly k different values"
/** Number of subarrays with exactly k distinct values (k >= 1). */
static long countExactlyK(int[] a, int k) {
    return countAtMostK(a, k) - countAtMostK(a, k - 1);
}

/** Number of subarrays with at most k distinct values; 0 when k = 0. */
static long countAtMostK(int[] a, int k) {
    Map<Integer, Integer> freq = new HashMap<>();
    int left = 0;
    long count = 0;
    for (int right = 0; right < a.length; right++) {
        freq.merge(a[right], 1, Integer::sum);
        while (freq.size() > k) {
            if (freq.merge(a[left], -1, Integer::sum) == 0) {
                freq.remove(a[left]);
            }
            left++;
        }
        count += right - left + 1;             // 0 when the window is empty (left = right + 1)
    }
    return count;
}
```

**Exercise 3 (hard): the shortest run containing every value of the array.** Let m be the number of different values in the whole array; find the length of the shortest run that contains all m of them. For `2 1 2 3 1 3 2` the answer is 3 (`2 3 1` or `1 3 2`).

> [!HINT] Hint
> This condition gets *better* when a run grows, the opposite of the main problem. So shrink while the window is still valid, recording its length each time.

Solution: for each `right`, add a[right]; then, while the window holds all m values, record its length and drop a[left]. A run that contains all values keeps containing them when it grows, so a start dropped this way could only give longer answers later. O(n) expected time, O(m) space.

```java title="Exercise 3: shortest run containing every value"
/** Length of the shortest subarray that contains every value of the array at least once. */
static int shortestWithAllValues(int[] a) {
    Set<Integer> all = new HashSet<>();
    for (int v : a) all.add(v);
    int need = all.size();                     // distinct values the window must hold
    Map<Integer, Integer> freq = new HashMap<>();
    int left = 0;
    int best = a.length;                       // the whole array always works
    for (int right = 0; right < a.length; right++) {
        freq.merge(a[right], 1, Integer::sum);
        while (freq.size() == need) {          // valid: record it, then try a shorter one
            best = Math.min(best, right - left + 1);
            if (freq.merge(a[left], -1, Integer::sum) == 0) {
                freq.remove(a[left]);
            }
            left++;
        }
    }
    return best;
}
```

All three solutions were checked against a brute force on 20,000 random arrays each.

## 13. 60-second revision card

**Key insight:** shrinking a run can't add values, so for each end the good starts are a block ending at that end. Keep the longest good window ending at `right` and add its length.

**Invariant:** after shrinking, `distinct` = number of values in a[left..right] ≤ k, and `left` is the smallest good start for `right`.

**Complexity:** O(n) expected with a hash map; O(n log n) worst case with coordinate compression and an `int` array. Answer up to n(n + 1)/2: `long`.

**Code skeleton:**

```java title="Distinct Values Subarrays II, counting window"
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
        int[] a = new int[n];
        st = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
        }
        Map<Integer, Integer> freq = new HashMap<>();
        int distinct = 0;
        int left = 0;
        long count = 0;
        for (int right = 0; right < n; right++) {
            if (freq.merge(a[right], 1, Integer::sum) == 1) distinct++;
            while (distinct > k) {
                if (freq.merge(a[left], -1, Integer::sum) == 0) distinct--;
                left++;
            }
            count += right - left + 1;
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- `while`, not `if`, when shrinking; `distinct` changes only at 0 ↔ 1.
- Add `right − left + 1`, not 1.
- `long` answer (up to 20,000,100,000).
- "Exactly k" needs atMost(k) − atMost(k − 1).

**What to say in one breath:** "Shrinking a run can't add values, so for each end the good starts form a block. I keep the longest good window ending at `right` with a count per value and a distinct counter, shrink from the left while there are more than k values, and add `right − left + 1`. Each pointer moves at most n times: O(n) expected, or O(n log n) worst case if I compress the values and count in an array. The answer is a `long`."
