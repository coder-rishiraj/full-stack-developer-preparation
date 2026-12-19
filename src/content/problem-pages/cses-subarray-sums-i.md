---
problemId: cses-subarray-sums-i
title: Subarray Sums I
source: cses
sourceUrl: https://cses.fi/problemset/task/1660
difficulty: easy
patterns: [sorting-searching, sliding-window, two-pointers, prefix-sum, hashing]
relatedLessons: [a2-sliding-window, a2-two-pointers, a2-prefix-suffix, a3-binary-search, a2-hashing, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a list of n positive whole numbers and a target x. Count how many **subarrays** (runs of neighbouring elements, at least one element long) add up to exactly x. Two runs at different positions count separately even if they hold the same numbers. This is a whole program: it reads standard input and writes standard output.

A picture to keep in mind: a row of houses along a street, each with a number of people living in it. You want to know how many stretches of consecutive houses hold exactly x people in total.

**Example 1**

- Input: `6 8` on the first line, `3 1 4 1 2 5` on the second
- Output: `3`
- Why: `3 1 4` (positions 1 to 3), `1 4 1 2` (positions 2 to 5) and `1 2 5` (positions 4 to 6) each add up to 8. No other run does: for instance `4 1 2` is 7 and `4 1 2 5` is 12.

**Example 2**

- Input: `4 5` / `5 5 5 5`
- Output: `4`
- Why: each single `5` is a run with sum 5, and every longer run is at least 10. The four runs sit at different positions, so all four count.

**Example 3**

- Input: `3 10` / `1 2 3`
- Output: `0`
- Why: the whole array adds up to only 6, so no run reaches 10.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x ≤ 10^9 and 1 ≤ a_i ≤ 10^9: every value is a **positive** whole number, and so is the target.
- The first line has n and x, the second line the n values.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Writing a correct program is quick; the interview is about getting from that first program to a fast one, and about saying *why* the fast one is allowed. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes.
2. Write the slowest program you are sure is correct, then estimate how many steps it takes at n = 2 · 10^5.
3. Look at the guarantee "every value is positive" and ask what it tells you about the sum of a run as the run gets longer or shorter.
4. Before choosing types, work out the largest sum a run can have.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix where a run ends. As you move its start to the left, one element at a time, what happens to its sum? Can more than one start give exactly x?

> [!HINT] Hint 2: the kind of tool you need
> Keep a run that you change at both ends: add the next element on the right, and while the sum is too big, remove elements from the left. Because every value is positive, an element you remove from the left would only make the sum bigger if you ever put it back, so you never need to.

> [!HINT] Hint 3: almost the whole plan
> Two indices `left` and `right`, both starting at 0, and `sum` = total of the elements from `left` to `right`. For each `right`: add `a[right]` to `sum`; while `sum > x`, subtract `a[left]` and move `left` one step right; then, if `sum == x`, count one. Use a 64-bit type for anything that can hold a large sum. Each index only ever moves forward, so the whole loop is linear.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 3, 4 and 0 for the three examples
- [ ] I can say why, for a fixed end, at most one start gives sum exactly x
- [ ] I know the largest possible sum of a run, and whether it fits in a 32-bit `int`
- [ ] I can give an input with a negative number on which my fast idea would be wrong

## 3. Interview script: understand the problem (≈2 min)

I treat it as if an interviewer had posed it. The questions are about what a subarray is, the signs of the values, and the sizes involved.

**Me:** So I count the pairs of positions l ≤ r with a_l + a_{l+1} + … + a_r = x and print that count. A subarray is contiguous and non-empty?

**Interviewer:** Yes. Consecutive elements, at least one.

**Me:** And two runs at different positions with the same values, like the four separate `5`s in `5 5 5 5`, count separately?

**Interviewer:** Yes, they are different positions.

**Me:** Every value is at least 1, and x is at least 1. That's the most important fact in the statement: if I make a run longer, its sum goes strictly up; if I make it shorter, strictly down. I expect to use that.

**Interviewer:** Go on.

**Me:** Let me do the first example by hand: `3 1 4 1 2 5` with x = 8. Starting at the 3: 3, 4, 8, so `3 1 4` is one, and after that the sum can only grow, so I stop. Starting at the first 1: 1, 5, 6, 8: `1 4 1 2`. Starting at the 4: 4, 5, 7, 12, past 8, stop. Starting at the second 1: 1, 3, 8: `1 2 5`. Starting at the 2: 2, 7, end of array. At the 5: 5. Three runs.

**Me:** Sizes: a run can hold all 2 · 10^5 values of 10^9 each, so a sum can reach 2 · 10^14. That is far past the 32-bit `int` limit of about 2.1 · 10^9, so sums go in a `long`. The count itself is small: for a fixed start, the sums of longer and longer runs strictly increase, so at most one of them equals x. That means at most one run per start and an answer of at most n = 2 · 10^5, which fits an `int`. I'll read input with a `BufferedReader`, because 2 · 10^5 numbers through `Scanner` is slow.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Looking at every (start, end) pair is n(n + 1)/2 ≈ 2 · 10^10 steps: too slow for 1 s. Aim for O(n) or O(n log n). |
| 1 ≤ a_i ≤ 10^9 | Strictly positive values: a run's sum grows when it gets longer. That is what makes a sliding window and a binary search on running totals valid. Sums reach 2 · 10^14: `long`. |
| 1 ≤ x ≤ 10^9 | x is positive, so the empty run (sum 0) can never be a match. x fits in an `int`, but I compare it with `long` sums, so I store it as a `long`. |
| Time limit 1 s, memory 512 MB | Fast input. O(n) extra memory is fine; O(1) extra is possible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Subarrays are contiguous and non-empty | I count pairs (l, r) with l ≤ r, nothing else. |
| Equal runs at different positions count separately | The answer counts positions, not distinct contents. |
| Output is one integer | One `println`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens until it has n of them, wherever the line breaks are. |

### Edge cases I will keep in mind

- n = 1: the answer is 1 if a_1 = x, else 0 (the value can be smaller or bigger than x).
- x larger than the sum of the whole array: answer 0, and a program that "extends until the sum reaches x" scans to the end from every start.
- Every element equal to x: every single element is a match, the largest possible answer, n.
- Equal neighbours such as `2 2 2 2` with x = 4: overlapping matches (positions 1–2, 2–3, 3–4).
- Values and x at 10^9, n = 2 · 10^5: the largest sums, 2 · 10^14.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the length of the array, positions are 0-based in code, and **P(j)** is the sum of the first j elements, a **prefix sum** (or running total), with P(0) = 0. The run from position i to position j − 1 has sum P(j) − P(i). The [[a2-prefix-suffix|prefix sums lesson]] covers this idea from scratch.

Here is the first example with its prefix sums written under it. I will use this picture in every approach.

```text
index i     :   0   1   2   3   4   5
a[i]        :   3   1   4   1   2   5
P(j), j=0..6:  0   3   4   8   9  11  16
               ^ P(0) = 0, the "empty" total before anything is added
```

Because every value is positive, the bottom row strictly increases. Hold on to that; three of the five ideas below depend on it.

### Alternative: every subarray, summed from scratch

This rung is far too slow for the largest tests (1.3 s measured at only n = 2,000), so it is not a numbered approach. It is the definition turned into code, and the honest place to start.

#### What I say out loud

> "The literal version: pick a start l, pick an end r, add up a[l..r] and compare with x. Three nested loops. It is the definition, so it's correct, but it adds the same elements again and again: about n³/6 additions, around 10^15 at the limit."

#### Intuition

There are n(n + 1)/2 runs. Look at each one, add it up, and test it.

#### Algorithm

1. `count = 0`.
2. For each start l and each end r ≥ l: `sum = 0`; for k from l to r, `sum += a[k]`; if `sum == x`, `count++`.
3. Print `count`.

#### Why it is correct

- **It counts only valid runs:** a run is counted only after its exact sum (in `long`, so no overflow) equals x.
- **It misses none:** the two outer loops visit every pair l ≤ r, which is every non-empty contiguous run, exactly once.

#### Dry run

Input `6 8` / `3 1 4 1 2 5`. Each row is one start l; the sums are those of a[l..r] for r = l, l + 1, …, each one recomputed from scratch by the innermost loop.

| l | Sums for r = l, l + 1, … | Equal to 8 at | count after |
|---|---|---|---|
| 0 | 3, 4, 8, 9, 11, 16 | r = 2 | 1 |
| 1 | 1, 5, 6, 8, 13 | r = 4 | 2 |
| 2 | 4, 5, 7, 12 | none | 2 |
| 3 | 1, 3, 8 | r = 5 | 3 |
| 4 | 2, 7 | none | 3 |
| 5 | 5 | none | 3 |

Prints `3`. Notice the rows keep going after the sum has passed 8 (row 0 goes on to 16): this version does not use positivity at all.

#### Java code

```java title="Alternative: every subarray from scratch (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        int[] a = readNumbers(in, n);
        System.out.println(countByTripleLoop(a, x));
    }

    /** Tries every subarray a[l..r] and adds up its elements from scratch. */
    static int countByTripleLoop(int[] a, long x) {
        int count = 0;                             // at most n matches (see section 3), so int is enough
        for (int l = 0; l < a.length; l++) {
            for (int r = l; r < a.length; r++) {
                long sum = 0;                      // long: a sum can reach 2 * 10^14
                for (int k = l; k <= r; k++) {
                    sum += a[k];
                }
                if (sum == x) {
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

The values are read with one `readFileSync` call and one `split`, which takes a few milliseconds for 2 · 10^5 numbers. A JavaScript `Number` stores whole numbers exactly up to 2^53 − 1 ≈ 9.0 · 10^15, and no sum here exceeds 2 · 10^14, so plain numbers are safe and `BigInt` is not needed.

```javascript title="Alternative: every subarray from scratch (too slow at n = 2 · 10^5)"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const x = input[1];
const a = input.slice(2, 2 + n);  // the n values, all positive

// Tries every subarray a[l..r] and adds up its elements from scratch.
function countByTripleLoop(a, x) {
  let count = 0;
  for (let l = 0; l < a.length; l++) {
    for (let r = l; r < a.length; r++) {
      let sum = 0;  // at most 2e14, exact in a Number (below 2^53)
      for (let k = l; k <= r; k++) {
        sum += a[k];
      }
      if (sum === x) {
        count++;
      }
    }
  }
  return count;
}

process.stdout.write(countByTripleLoop(a, x) + '\n');
```

#### Time complexity

**O(n³)**. Line by line: the l loop runs n times; for each l the r loop runs n − l times; for each (l, r) the k loop runs r − l + 1 times. Adding up r − l + 1 over all pairs gives n(n + 1)(n + 2)/6, about 1.3 · 10^15 at n = 2 · 10^5. Measured on my machine: 1.3 s (Java) and 1.9 s (JavaScript) already at n = 2,000, and the cost grows with n³.

#### Space complexity

**O(1)** beyond the input array: three loop indices, `sum` and `count`.

#### The bridge to the next approach

> "Two kinds of waste. For a fixed start, the sum of a[l..r + 1] is the sum of a[l..r] plus one element, so recomputing from l is pointless. And once a run from l passes x, every longer run from l is bigger still, because the values are positive. Keep a running sum and stop early."

### Alternative: every start, with a running sum that stops early

Too slow for the worst tests (11.9 s measured at n = 2 · 10^5), so not a numbered approach, but it is the natural second step and the first one that uses positivity.

#### What I say out loud

> "For each start I extend the end one element at a time, keeping the running sum. If it equals x, that's a match. As soon as the sum reaches x, I stop: longer runs from this start only get bigger. That is much better on typical inputs, but if x is bigger than most sums, every start still scans to the end of the array."

#### Intuition

The sums of a[l..l], a[l..l + 1], a[l..l + 2], … differ by one element each, and they strictly increase. So walk them in order and quit when they reach x.

#### Algorithm

1. `count = 0`.
2. For each start l: `sum = 0`; for r from l to n − 1: `sum += a[r]`; if `sum == x`, `count++`; if `sum >= x`, stop this start.
3. Print `count`.

#### Why it is correct

- **Invariant:** when the inner loop tests `sum`, it equals a[l] + … + a[r]: it starts at 0 and gains exactly a[r] at step r.
- **Stopping loses nothing:** once `sum >= x`, every longer run from l has sum > x, because each extra element adds at least 1. So none of them can be a match.
- Every run that is examined is tested with its exact sum, as in the triple loop.

#### Dry run

The same input. Each row is one start l. "Stops at" is the last r the inner loop looks at.

| l | Running sums | Stops at | Why it stops | count after |
|---|---|---|---|---|
| 0 | 3, 4, 8 | r = 2 | reached 8 (match) | 1 |
| 1 | 1, 5, 6, 8 | r = 4 | reached 8 (match) | 2 |
| 2 | 4, 5, 7, 12 | r = 5 | passed 8 | 2 |
| 3 | 1, 3, 8 | r = 5 | reached 8 (match) | 3 |
| 4 | 2, 7 | r = 5 | end of array | 3 |
| 5 | 5 | r = 5 | end of array | 3 |

Prints `3`, after 17 additions instead of the 21 runs (and 56 additions) of the triple loop.

#### Java code

```java title="Alternative: running sum per start with an early stop (too slow in the worst case)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        int[] a = readNumbers(in, n);
        System.out.println(countByRunningSum(a, x));
    }

    /** Fixes each start l, extends the end r one step at a time, and stops once the sum passes x. */
    static int countByRunningSum(int[] a, long x) {
        int count = 0;
        for (int l = 0; l < a.length; l++) {
            long sum = 0;                          // sum of a[l..r]
            for (int r = l; r < a.length; r++) {
                sum += a[r];
                if (sum == x) {
                    count++;
                }
                if (sum >= x) {
                    break;                         // values are positive: the sum only grows from here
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

```javascript title="Alternative: running sum per start with an early stop (too slow in the worst case)"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const x = input[1];
const a = input.slice(2, 2 + n);  // the n values, all positive

// Fixes each start l, extends the end r, and stops once the sum reaches x.
function countByRunningSum(a, x) {
  let count = 0;
  for (let l = 0; l < a.length; l++) {
    let sum = 0;  // sum of a[l..r]
    for (let r = l; r < a.length; r++) {
      sum += a[r];
      if (sum === x) {
        count++;
      }
      if (sum >= x) {
        break;  // values are positive: the sum only grows from here
      }
    }
  }
  return count;
}

process.stdout.write(countByRunningSum(a, x) + '\n');
```

#### Time complexity

**O(n · min(n, x)) in the worst case, which is O(n²) here.** The l loop runs n times. For start l, the inner loop stops at the end of the array (at most n − l steps) or when the sum reaches x; since each element adds at least 1, that happens within x steps. With x up to 10^9 and n up to 2 · 10^5, the bound is n(n + 1)/2 ≈ 2 · 10^10 additions, reached when x is larger than most run sums: 2 · 10^5 ones with x = 10^9. Measured on that input: 11.9 s (Java) and 57 s (JavaScript), against a 1 s limit. On random values from 1 to 10 with x = 50, each start stops after about 10 elements and the program takes 0.3 s: fast on easy inputs, slow on the bad one.

#### Space complexity

**O(1)** beyond the input array.

#### The bridge to the next approach

> "For a start l, I'm walking forward to find the end where the running sum hits exactly x. Written with prefix sums: I want an index j > l with P(j) = P(l) + x. And the prefix sums strictly increase, so they're sorted. I don't need to walk to that index; I can binary search for it."

### Approach 1: Prefix sums and binary search

#### What I say out loud

> "I build the prefix-sum array P(0..n). The run from l to j − 1 sums to x exactly when P(j) = P(l) + x. Since every value is positive, P is strictly increasing, so it is a sorted array with no repeats, and for each start I can binary search for P(l) + x. If it's there, that's exactly one match; if not, none. n searches of O(log n) each: O(n log n)."

#### Intuition

The prefix sums turn "a run adds up to x" into "two entries of P differ by x". Sorted order turns "find the entry P(l) + x" into a binary search instead of a walk. The [[a3-binary-search|binary search lesson]] explains why a sorted array lets each comparison throw away half of the candidates.

```text
P(j):   0    3    4    8    9   11   16
        ^l=0           ^ found 0 + 8 = 8 at j = 3  -> run a[0..2] = 3 1 4

for l = 2: look for P(2) + 8 = 12
P(j):   0    3    4    8    9   11   16
                                11 < 12 < 16  -> not present, no run starts at index 2
```

#### Algorithm

1. Read n, x and the array. Build `prefix[0..n]` in `long`: `prefix[0] = 0`, `prefix[j + 1] = prefix[j] + a[j]`.
2. `count = 0`. For each start i from 0 to n − 1: binary search `prefix[i + 1..n]` for `prefix[i] + x`; if found, `count++`.
3. Print `count`.

#### Why it is correct

- **Every run is one pair of prefix sums.** The run a[i..j − 1] (0-based, i < j) has sum `prefix[j] − prefix[i]`, so it is a match exactly when `prefix[j] = prefix[i] + x`.
- **The search range is sorted.** `prefix[j + 1] − prefix[j] = a[j] ≥ 1`, so `prefix` is strictly increasing, which is what binary search needs.
- **At most one match per start, and the search finds it.** In a strictly increasing array each value appears at most once, so either exactly one j has `prefix[j] = prefix[i] + x` (and binary search finds it) or none does.
- **It misses nothing:** every start i is tried, and every possible end j > i is inside the searched range.

#### Dry run

Input `6 8` / `3 1 4 1 2 5`, prefix = `0 3 4 8 9 11 16`.

| i | prefix[i] | wanted = prefix[i] + 8 | Searched range prefix[i+1..6] | Found at j | Run | count |
|---|---|---|---|---|---|---|
| 0 | 0 | 8 | 3 4 8 9 11 16 | 3 | a[0..2] = 3 1 4 | 1 |
| 1 | 3 | 11 | 4 8 9 11 16 | 5 | a[1..4] = 1 4 1 2 | 2 |
| 2 | 4 | 12 | 8 9 11 16 | no | | 2 |
| 3 | 8 | 16 | 9 11 16 | 6 | a[3..5] = 1 2 5 | 3 |
| 4 | 9 | 17 | 11 16 | no | | 3 |
| 5 | 11 | 19 | 16 | no | | 3 |

Prints `3`.

#### Java code

`Arrays.binarySearch(array, from, to, key)` searches the half-open range `[from, to)` and returns a non-negative index when the key is present.

```java title="Approach 1: prefix sums and binary search"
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
        long x = Long.parseLong(st.nextToken());
        int[] a = readNumbers(in, n);
        System.out.println(countWithBinarySearch(a, x));
    }

    /** For each start i, binary-searches the strictly increasing prefix sums for prefix[i] + x. */
    static int countWithBinarySearch(int[] a, long x) {
        int n = a.length;
        long[] prefix = new long[n + 1];           // prefix[j] = a[0] + ... + a[j-1]
        for (int j = 0; j < n; j++) {
            prefix[j + 1] = prefix[j] + a[j];
        }
        int count = 0;
        for (int i = 0; i < n; i++) {
            long wanted = prefix[i] + x;           // a subarray starting at i ends where the prefix hits this
            // Search only the ends after i: prefix[i+1..n] is sorted because every value is positive.
            if (Arrays.binarySearch(prefix, i + 1, n + 1, wanted) >= 0) {
                count++;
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

JavaScript has no built-in binary search on arrays, so `containsSorted` writes the standard "first entry that is at least the value" loop. The prefix sums go in a `Float64Array`: every entry is a whole number below 2^53, so it is stored exactly.

```javascript title="Approach 1: prefix sums and binary search"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const x = input[1];
const a = input.slice(2, 2 + n);  // the n values, all positive

// Returns true if sorted[from..to-1] contains value (binary search for the first entry >= value).
function containsSorted(sorted, from, to, value) {
  let lo = from;
  let hi = to;
  while (lo < hi) {
    const mid = (lo + hi) >>> 1;  // lo + hi < 2^32, so the unsigned shift is safe
    if (sorted[mid] < value) lo = mid + 1;
    else hi = mid;
  }
  return lo < to && sorted[lo] === value;
}

// For each start i, binary-searches the strictly increasing prefix sums for prefix[i] + x.
function countWithBinarySearch(a, x) {
  const n = a.length;
  const prefix = new Float64Array(n + 1);  // prefix[j] = a[0] + ... + a[j-1], exact below 2^53
  for (let j = 0; j < n; j++) {
    prefix[j + 1] = prefix[j] + a[j];
  }
  let count = 0;
  for (let i = 0; i < n; i++) {
    // Only ends after i: prefix[i+1..n] is sorted because every value is positive.
    if (containsSorted(prefix, i + 1, n + 1, prefix[i] + x)) {
      count++;
    }
  }
  return count;
}

process.stdout.write(countWithBinarySearch(a, x) + '\n');
```

#### Time complexity

**O(n log n)**, line by line:

- Building `prefix`: one loop of n additions, O(n).
- The i loop runs n times, and each binary search over at most n entries takes at most about log₂(n) + 1 ≈ 18 comparisons at n = 2 · 10^5. That is O(n log n), about 3.6 · 10^6 comparisons.

Measured for the whole program at n = 2 · 10^5 (JVM or Node start included): 0.14–0.19 s in Java, 0.10–0.16 s in JavaScript.

#### Space complexity

**O(n)** for the prefix array of n + 1 `long`s (1.6 MB at the limit); O(1) besides.

#### The bridge to the next approach

> "Binary search gives O(n log n) and depends on the prefix sums being sorted. Another way to find 'is P(l) + x among the prefix sums' is a hash map, which doesn't care about order at all. That's the general tool for 'subarray sum equals x', and it works even with negative numbers. Let me see what it costs here."

### Approach 2: Prefix sums and a hash map of counts

#### What I say out loud

> "One pass, keeping the running total. For each end position, the runs that end there with sum x are the earlier prefix sums equal to (current total − x). I keep a hash map from prefix value to how many times I've seen it, seeded with {0: 1} for the empty prefix. Each step is O(1) on average, so O(n) expected. This version never uses positivity, which is why it is the answer to the harder variant with negative numbers."

#### Intuition

It is the same pair-counting as Approach 1, read from the other side: fix the end j and ask how many earlier i have `P(i) = P(j) − x`. A hash map answers "how many times have I seen this value?" without sorting. This is the [[nc-two-sum|Two Sum]] lookup applied to prefix sums; [[cses-subarray-sums-ii|Subarray Sums II]] uses exactly this approach because its values can be negative. The [[a2-hashing|hashing lesson]] explains why lookups are fast on average.

#### Algorithm

1. `seen = {0: 1}`, `prefix = 0`, `count = 0`.
2. For each value v in order: `prefix += v`; `count += seen.get(prefix − x)` (0 if absent); then `seen[prefix]++`.
3. Print `count`.

#### Why it is correct

- **Invariant:** before processing element j, `prefix` = P(j) and `seen[v]` is the number of i ≤ j with P(i) = v. It holds at the start, when only P(0) = 0 exists.
- After `prefix += v`, `prefix` = P(j + 1), and the lookup counts the i ≤ j with P(i) = P(j + 1) − x: exactly the starts of runs a[i..j] with sum x. Recording P(j + 1) afterwards restores the invariant.
- **{0: 1} is what lets runs starting at position 0 count:** their "earlier prefix" is the empty one.
- With positive values the prefix sums are all different, so every count in the map is 1 and each lookup finds 0 or 1. A hash set would do; the map of counts is kept because it is the version that also works with negatives and zeros.

#### Dry run

Input `6 8` / `3 1 4 1 2 5`.

| Value | prefix | Look up prefix − 8 | Found | count | Added to the map |
|---|---|---|---|---|---|
| start | 0 | | | 0 | {0: 1} |
| 3 | 3 | −5 | 0 | 0 | 3 |
| 1 | 4 | −4 | 0 | 0 | 4 |
| 4 | 8 | 0 | 1 | 1 | 8 |
| 1 | 9 | 1 | 0 | 1 | 9 |
| 2 | 11 | 3 | 1 | 2 | 11 |
| 5 | 16 | 8 | 1 | 3 | 16 |

Prints `3`. The three hits are the runs that start after prefixes 0, 3 and 8: `3 1 4`, `1 4 1 2`, `1 2 5`.

#### Java code

```java title="Approach 2: prefix sums and a hash map of counts"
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
        long x = Long.parseLong(st.nextToken());
        int[] a = readNumbers(in, n);
        System.out.println(countWithHashMap(a, x));
    }

    /** One pass: for each end, counts earlier prefix sums equal to (current prefix - x). */
    static int countWithHashMap(int[] a, long x) {
        Map<Long, Integer> seen = new HashMap<>(2 * (a.length + 1)); // prefix value -> how many so far
        seen.put(0L, 1);                           // the empty prefix, before a[0]
        long prefix = 0;
        int count = 0;
        for (int value : a) {
            prefix += value;
            count += seen.getOrDefault(prefix - x, 0); // subarrays ending here with sum x
            seen.merge(prefix, 1, Integer::sum);   // record this prefix after the lookup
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

```javascript title="Approach 2: prefix sums and a hash map of counts"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const x = input[1];
const a = input.slice(2, 2 + n);  // the n values, all positive

// One pass: for each end, counts earlier prefix sums equal to (current prefix - x).
function countWithHashMap(a, x) {
  const seen = new Map();  // prefix value -> how many prefixes so far had it
  seen.set(0, 1);          // the empty prefix, before a[0]
  let prefix = 0;
  let count = 0;
  for (const value of a) {
    prefix += value;
    count += seen.get(prefix - x) || 0;             // subarrays ending here with sum x
    seen.set(prefix, (seen.get(prefix) || 0) + 1);  // record after the lookup
  }
  return count;
}

process.stdout.write(countWithHashMap(a, x) + '\n');
```

#### Time complexity

**O(n) expected**, assuming the hash codes of the prefix values spread well over the buckets. Line by line: the loop runs n times; each iteration does one addition, one `getOrDefault` and one `merge`, each O(1) on average. The input chooses the prefix sums, so a test designed against `Long.hashCode` can crowd buckets; current Java `HashMap` implementations turn a crowded bucket into a balanced tree, which keeps an operation near O(log n) for `Long` keys, but that is implementation behaviour, not a guarantee of the `Map` interface. Measured at n = 2 · 10^5: 0.18–0.46 s in Java (boxing 2 · 10^5 `Long` keys is the main cost) and 0.10–0.19 s in JavaScript.

#### Space complexity

**O(n) expected**: up to n + 1 map entries, each a boxed `Long`, a boxed `Integer` and a map node (tens of bytes each in Java).

#### The bridge to the next approach

> "Both prefix-sum approaches spend O(n) memory and don't really exploit the guarantee that values are positive. If I go back to the running-sum version: for a fixed end, the sum shrinks as the start moves right. And when the end moves right, a start that was already too far left stays too far left. So I can keep one window and move both ends forward only. That's a sliding window: O(n), O(1) extra memory, no hashing."

### Approach 3: Variable-size sliding window with two pointers (recommended)

#### What I say out loud

> "I keep a window a[left..right] and its sum. I move `right` forward one step at a time, adding the new element. While the sum is bigger than x, I remove a[left] and move `left` forward. After that, the window is the longest run ending at `right` whose sum is at most x, and the only run ending at `right` that could sum to exactly x. If its sum is x, count one. Each index only moves forward, so it's O(n) total, with O(1) extra memory."

#### Intuition

Think of a caterpillar crawling along the array. Its head (`right`) eats one element per step; whenever its body holds more than x, its tail (`left`) lets elements go until it fits again. Positivity is what makes this safe: letting go of an element from the tail can only make the body smaller, and the head can only make it bigger. The [[a2-sliding-window|sliding window lesson]] builds this idea step by step, and its section on monotonicity is exactly the argument below.

```text
right = 3 (the second 1 arrives), x = 8

   index:   0   1   2   3   4   5
   a    :   3   1   4   1   2   5
            [-----------]              sum 3+1+4+1 = 9 > 8: too big
                [-------]              drop the 3 (left 0 -> 1): sum 6 <= 8, stop shrinking
            ^ left leaves here, never comes back
```

```mermaid title="One step of the window loop"
flowchart TD
    A["right++ : sum += a[right]"] --> B{"sum > x ?"}
    B -- yes --> C["sum -= a[left]; left++"]
    C --> B
    B -- no --> D{"sum == x ?"}
    D -- yes --> E["count++"]
    D -- no --> F{"more elements?"}
    E --> F
    F -- yes --> A
    F -- no --> G(["print count"])
```

#### Algorithm

1. `left = 0`, `sum = 0`, `count = 0`.
2. For `right` from 0 to n − 1:
   - `sum += a[right]`;
   - while `sum > x`: `sum -= a[left]`, `left++`;
   - if `sum == x`: `count++`.
3. Print `count`.

#### Why it is correct

Write S(l, r) for the sum of a[l..r]. Positivity gives two facts:

1. **For a fixed end r, S(l, r) strictly decreases as l moves right**, since moving the start drops a positive element.
2. **For a fixed start l, S(l, r) strictly increases as r moves right**, since moving the end adds a positive element.

**Invariant:** after the `while` loop for a given `right`, `left` is the smallest start whose window sum is at most x, that is, the smallest l with S(l, right) ≤ x (or right + 1 if even a[right] alone is bigger than x).

- **Why the shrinking stops at the right place:** the loop removes elements only while the sum is above x, so it stops at the first start where the sum is at most x.
- **Why `left` never has to move back (fact 2):** a start l that was removed had S(l, r) > x for some earlier end r. For the later end r' > r, S(l, r') > S(l, r) > x, so l is still too far left. Nothing removed ever becomes useful again.
- **Why only one candidate per end (fact 1):** every start l < left has S(l, right) > x. Every start l > left has S(l, right) < S(left, right) ≤ x, so strictly below x. The only start that can give exactly x is `left` itself, and the `if` checks it.
- **The loop always stops:** x ≥ 1, and an empty window (left = right + 1) has sum 0 ≤ x.

So each end contributes exactly the number of matching runs ending there (0 or 1), and adding over all ends counts every match once.

**Why positivity is essential.** Take `7 -2 3` with x = 5 (a negative value, which this problem does not allow). The run `7 -2` sums to 5. The window adds 7, sees 7 > 5, and drops the 7 at once. It had no way to know that the next element, −2, would bring the sum back down to 5. It prints `0` instead of `1` (I ran it). Fact 2 fails: adding an element made the sum smaller.

```text
x = 5        index:  0    1    2
             a    :  7   -2    3
right = 0:          [7]               sum 7 > 5 -> drop 7, left = 1
right = 1:               [-2]         sum -2
right = 2:               [-2   3]     sum 1
the match [7 -2] (sum 5) was thrown away at right = 0  -> prints 0, correct answer 1
```

Zeros would break fact 1 instead: in `0 5` with x = 5, both `0 5` and `5` end at the same position with sum 5, but the window counts at most one run per end and prints `1` instead of `2` (I ran it). The statement promises a_i ≥ 1, so neither problem arises here; with negative values, use Approach 2.

The 20-second version: "Values are positive, so for a fixed end the sum falls as the start moves right, and for a fixed start it rises as the end moves right. So I keep the window as the longest one ending at `right` with sum at most x: add on the right, drop from the left while it's too big. Dropped starts can never come back, and only the current `left` can give exactly x. Each pointer moves at most n times: O(n), O(1) memory."

#### Dry run

Input `6 8` / `3 1 4 1 2 5`. "Sum after adding" is before any shrinking.

| right | a[right] | Sum after adding | Dropped from the left | left | Window | Sum | count |
|---|---|---|---|---|---|---|---|
| 0 | 3 | 3 | | 0 | 3 | 3 | 0 |
| 1 | 1 | 4 | | 0 | 3 1 | 4 | 0 |
| 2 | 4 | 8 | | 0 | 3 1 4 | 8 | 1 |
| 3 | 1 | 9 | 3 | 1 | 1 4 1 | 6 | 1 |
| 4 | 2 | 8 | | 1 | 1 4 1 2 | 8 | 2 |
| 5 | 5 | 13 | 1, 4 | 3 | 1 2 5 | 8 | 3 |

Prints `3`. In total `left` moved 3 times and `right` 6 times.

#### Java code

```java title="Approach 3: variable-size sliding window (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        int[] a = readNumbers(in, n);
        System.out.println(countWithWindow(a, x));
    }

    /** Two pointers: a window a[left..right] whose sum is kept at most x. */
    static int countWithWindow(int[] a, long x) {
        long windowSum = 0;                        // sum of a[left..right]
        int left = 0;
        int count = 0;
        for (int right = 0; right < a.length; right++) {
            windowSum += a[right];                 // a[right] enters on the right
            while (windowSum > x) {                // too big: drop elements from the left
                windowSum -= a[left];
                left++;
            }
            if (windowSum == x) {                  // the only start for this end that can work
                count++;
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

```javascript title="Approach 3: variable-size sliding window (recommended)"
const input = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = input[0];
const x = input[1];
const a = input.slice(2, 2 + n);  // the n values, all positive

// Two pointers: a window a[left..right] whose sum is kept at most x.
function countWithWindow(a, x) {
  let windowSum = 0;  // sum of a[left..right]
  let left = 0;
  let count = 0;
  for (let right = 0; right < a.length; right++) {
    windowSum += a[right];        // a[right] enters on the right
    while (windowSum > x) {       // too big: drop elements from the left
      windowSum -= a[left];
      left++;
    }
    if (windowSum === x) {        // the only start for this end that can work
      count++;
    }
  }
  return count;
}

process.stdout.write(countWithWindow(a, x) + '\n');
```

#### Time complexity

**O(n)**, worst case, with no assumptions. The `while` inside the `for` looks quadratic, so count pointer moves instead of loop iterations:

- `right` moves from 0 to n − 1: n steps, each O(1) (one addition, one comparison, maybe one increment).
- Every execution of the `while` body moves `left` one step forward, and `left` never moves back and never passes `right + 1 ≤ n`. So over the **whole run** the `while` body executes at most n times, not n times per `right`.
- Total: at most 2n pointer moves of O(1) work, so O(n). This way of bounding the total instead of the worst single step is called **amortized analysis**.

Measured for the whole program at n = 2 · 10^5: 0.15–0.21 s in Java (mostly JVM start and input reading) and 0.06–0.10 s in JavaScript.

#### Space complexity

**O(1)** beyond the input array: `left`, `right`, `sum`, `count`. The window needs a[left] again when it shrinks, so the values between `left` and `right` must be available; keeping the whole input array is the simplest way.

## 5. Comparison table

n is the length of the array and x the target.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every subarray from scratch | O(n³) | O(n³), 1.3 s already at n = 2,000 | O(1) |
| Alt. Running sum per start, early stop | O(n · min(n, x)) | O(n²), 11.9 s at n = 2 · 10^5 | O(1) |
| 1. Prefix sums + binary search | O(n log n) | O(n log n) | O(n) |
| 2. Prefix sums + hash map | O(n), if hash codes spread well | O(n²) for chained buckets; about O(n log n) with current Java tree buckets (not an API guarantee) | O(n) |
| 3. Sliding window | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. From scratch | Easiest to write; the definition itself, a perfect test oracle | Cubic | To state the baseline, and to check other code on tiny inputs |
| Alt. Running sum | Easy; uses positivity to stop early; fast on friendly inputs | Quadratic when x exceeds most sums | n up to a few thousand |
| 1. Binary search | Deterministic O(n log n); shows that the prefix sums are sorted | More code (a hand-written search in JavaScript), extra array, needs positivity | When you think in prefix sums first, or must answer several targets on one array |
| 2. Hash map | Short; works for any integers, negatives included | O(n) memory, expected bound only, boxing in Java | The variant with negatives, [[cses-subarray-sums-ii\|Subarray Sums II]] |
| 3. Sliding window | Ten lines; O(n) worst case, O(1) memory, no hashing | Only valid for positive values | This problem: the interview answer and the CSES submission |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, the sliding window. It is the shortest of the fast programs, it is O(n) in the worst case with O(1) extra memory, and it uses exactly the guarantee the problem gives. Say out loud that it relies on positive values.

**When another one is better:** if the interviewer then allows negative values or zeros, switch to Approach 2 at once; that is the whole point of the follow-up. Approach 1 is worth mentioning as the bridge, and it wins if you must answer many different targets x on the same array without rescanning: build P once, then each (start, target) question is a binary search.

**Is it optimal?** Changing any single value can change the answer, so in the worst case a correct algorithm must look at essentially every element: an Ω(n) lower bound, which the window meets. Stop here. The remaining risks are a `while` written as `if`, and an `int` where a sum can pass 2^31 − 1.

## 7. Interview script: code it and test it

### What I say while coding

> "`windowSum` is a `long`. In this window it actually never exceeds x + 10^9 = 2 · 10^9, which squeezes under the `int` limit of 2,147,483,647, but that margin is too thin to rely on and `long` costs nothing."

> "`count` is an `int`: at most one match per end position, so at most n = 2 · 10^5."

> "It's a `while`, not an `if`: one new element can force several old ones out. At index 5 of the example, the 5 arrives and both the 1 and the 4 have to leave."

> "I don't need a `left <= right` guard in the `while`: an empty window has sum 0, and x is at least 1."

### Testing out loud

**Example 1, `6 8` / `3 1 4 1 2 5`:** the dry-run table: matches at right = 2, 4 and 5, so 3.

**Every element equals x, `4 5` / `5 5 5 5`:** each new 5 makes the sum 10, the old 5 leaves, the sum is 5: one match per end, 4.

**x bigger than everything, `3 10` / `1 2 3`:** the sum climbs to 6 and never shrinks or matches: 0.

**n = 1:** `1 5` / `5` gives 1; `1 5` / `4` gives 0 (the sum stays below x); `1 5` / `6` gives 0 (the window empties itself, sum 0).

**Largest sums:** 2 · 10^5 values of 10^9 with x = 10^9: each new value pushes the previous one out, every element is a match, 200000. The prefix-sum approaches reach 2 · 10^14 here; with an `int` prefix in Approach 2, the official test with twenty values of 2^28 and x = 2^29 prints `20` instead of `19` (I ran it).

These are the exact outputs of the recommended Java and JavaScript programs, both run on every input below:

| Input | Expected | Java printed | JavaScript printed |
|---|---|---|---|
| `6 8` / `3 1 4 1 2 5` | 3 | 3 | 3 |
| `4 5` / `5 5 5 5` | 4 | 4 | 4 |
| `3 10` / `1 2 3` | 0 | 0 | 0 |
| `1 5` / `5` | 1 | 1 | 1 |
| `1 5` / `6` | 0 | 0 | 0 |
| `4 4` / `2 2 2 2` | 3 | 3 | 3 |
| `5 3` / `9 9 3 9 9` | 1 | 1 | 1 |
| `3 1000000000` / `1 1 1` | 0 | 0 | 0 |
| Official: `100 50`, a hundred 1s | 51 | 51 | 51 |
| Official: `100 61`, random values 1 to 10 | 19 | 19 | 19 |
| Official: `20 536870912`, twenty values of 2^28 | 19 | 19 | 19 |
| Official: `5 1` / `10 9 1 1 2` | 2 | 2 | 2 |
| n = 2 · 10^5, all 1, x = 1 | 200000 | 200000 | 200000 |
| n = 2 · 10^5, all 10^9, x = 10^9 | 200000 | 200000 | 200000 |
| n = 2 · 10^5, all 1, x = 10^5 | 100001 | 100001 | 100001 |
| n = 2 · 10^5, all 1, x = 10^9 | 0 | 0 | 0 |

**Official tests and more:** all five programs on this page print the expected answer on the 6 official CSES tests stored with this site (n up to 100), on a real JVM and on Node. The page's test file adds 1,500 random small inputs checked against an independent triple loop and n = 2 · 10^5 inputs for the fast approaches (each well under the time limit); the JavaScript versions were run on 325 inputs, official ones included, and printed the same as the Java versions on every one.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Contiguous, non-empty, values positive, sizes (sum up to 2 · 10^14, answer at most n) |
| Ladder | 5 min | Triple loop, running sum with early stop, prefix sums (sorted, so binary search), then the window |
| Argue | 2 min | The two monotone facts; why `left` never moves back; the negative counterexample |
| Code | 5 min | Fast input, `long` sum, `while` not `if` |
| Test | 3 min | Example, all equal to x, x too large, n = 1 |

Where the time should go: the argument for the window, not the code, which is ten lines. If you are stuck, write the prefix sums under the array and notice that they only go up.

## 9. Interviewer challenges

### About correctness

#### Why can `left` only move forward? What if an element you dropped was needed later?

**What they are testing:** whether you can justify the window, not just recite it.

**How to reason:** an element is dropped only when every window starting at it, up to the current end, is already too big. Ask what happens to that start when the end moves further right.

**What I say:** "I drop a[l] only when the window from l to the current right already sums to more than x. Every later window from l contains that one plus more positive elements, so it's bigger still. A dropped start can never give exactly x again, so moving back would only waste time."

**Nuance:** this is the "growing a too-big window keeps it too big" condition from the [[a2-sliding-window|sliding window lesson]]. It is a property of the values (positive), not of the code.

#### Would your solution work if some values were negative?

**What they are testing:** whether you know the precondition of your own algorithm.

**How to reason:** find the step of the argument that uses positivity, then build an input that breaks it.

**What I say:** "No. With `7 -2 3` and x = 5 the window drops the 7 because 7 > 5, but `7 -2` sums to 5. It prints 0 instead of 1. With negatives I'd use prefix sums and a hash map of counts, O(n) expected; that's [[cses-subarray-sums-ii|Subarray Sums II]]."

**Nuance:** zeros alone break it too, differently: the window stays monotone, but one end can have several matching starts (`0 5` with x = 5), so counting one per end undercounts. In "at most x" counting problems the window instead adds `right − left + 1` per end (exercise 1 below).

### About complexity

#### There's a `while` inside a `for`. Why is that O(n) and not O(n²)?

**What they are testing:** amortized analysis.

**How to reason:** bound the total number of times each pointer moves over the whole run.

**What I say:** "Each pass of the `while` body moves `left` forward one step, and `left` never moves back or past `right + 1`, so it moves at most n times in total. `right` moves n times. That's at most 2n constant-time steps. One `right` step can trigger many `left` steps, but they're paid for once each."

**Nuance:** the running-sum alternative also has two loops and really is quadratic, because its start resets the end each time. The window never resets either pointer.

#### Can any of your variables overflow?

**What they are testing:** bounds computed from the constraints rather than guessed.

**How to reason:** find the largest value each variable can hold.

**What I say:** "Before shrinking, the window sum is at most x plus one new element, 2 · 10^9, just under `Integer.MAX_VALUE` = 2,147,483,647. I use `long` anyway. In the prefix-sum versions the totals reach 2 · 10^14, which definitely needs `long`. The count is at most n."

**Nuance:** I checked: an `int` window sum passes every test of this page, while an `int` prefix in the hash map version prints 20 instead of 19 on an official test. The margin in the window version is a property of these exact limits, so `long` is the safe habit.

## 10. Follow-up questions the interviewer might ask

**"Values can be negative (or zero)."**
The window is no longer valid. Use prefix sums with a hash map of counts: O(n) expected, O(n) space. That is [[cses-subarray-sums-ii|Subarray Sums II]]; with sorting instead of hashing, O(n log n) guaranteed.

**"Count runs with sum at most x" (or between lo and hi).**
Same window, but every start from `left` to `right` works for each end: add `right − left + 1`; the count can reach n(n + 1)/2, so it needs a `long`. A range is atMost(hi) − atMost(lo − 1). O(n) (exercises 1 and 2 below).

**"Values are non-negative (zeros allowed). Count runs with sum exactly x."**
exactly(x) = atMost(x) − atMost(x − 1), using the "at most" window twice, still O(n) and O(1) memory (exercise 3 below).

**"Find the shortest (or longest) run with sum exactly x."**
The same window: whenever the window sum equals x, compare `right − left + 1` with the best so far. O(n). For "shortest with sum at least x", see [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]].

**"The numbers arrive as a stream and you can't store them all."**
The window only needs the elements between `left` and `right`, so keep them in a queue: memory is the longest window, not n. Each element still enters and leaves once: O(1) amortized per element.

**"Answer many targets x on the same array."**
Read the array once; then each target costs one O(n) window pass (or O(n log n) with Approach 1 on prefix sums built once). For q targets that is O(q · n), with O(1) extra memory for the window. If the targets are known in advance and q is large, ask how large: the work per target is the bottleneck, not the input reading.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the window without checking the values' signs.** It is correct here only because every a_i ≥ 1. On `7 -2 3` with x = 5 it prints 0 instead of 1 (verified).
- **Thinking the brute force with an early stop is "fast enough".** It is quick on random inputs and 11.9 s on 2 · 10^5 ones with x = 10^9 (measured).
- **Calling the hash map version "O(n)" without "expected".** Its bound depends on well-spread hash codes, and the input chooses the keys.

### Implementation mistakes

> [!MISTAKE] Shrinking with `if` instead of `while`
> One step of `left` is not always enough. On Example 1, when the 5 arrives the sum is 13 and both the 1 and the 4 must leave; with `if` only the 1 leaves, the sum stays 12, and the program prints `2` instead of `3` (verified).

- **An `int` prefix sum** in Approach 1 or 2. Twenty values of 2^28 with x = 2^29 (an official test) print `20` instead of `19` in the hash map version (verified).
- **Forgetting the {0: 1} seed** in Approach 2. Runs that start at position 0 are lost: Example 1 prints `2` instead of `3` (verified).
- **Searching the wrong range in Approach 1.** Searching all of `prefix` happens to work, because `prefix[i] + x > prefix[i]` can only be found to the right of i, but searching only `prefix[0..i]` finds nothing. Be deliberate about the range.
- **Reading with `Scanner`.** Much slower per number than `BufferedReader` with `StringTokenizer`; at 2 · 10^5 numbers it eats a large part of the time limit.

## 12. Pattern recognition

**The pattern:** a variable-size sliding window (two pointers moving in the same direction), valid because the condition is monotone: with positive values, a window that is too big stays too big when it grows, and a window that fits still fits when it shrinks.

**Signals in the problem statement:**

- "subarray" or "contiguous" together with a **sum** condition;
- **all values positive** (or non-negative), which is the precondition to check every time;
- n around 10^5 to 10^6, which rules out looking at every pair.

When the values can be negative, the same words point instead to prefix sums with a hash map.

**Related problems in this list:**

- [[cses-subarray-sums-ii|Subarray Sums II]]: negatives allowed, so the window fails and prefix sums with a hash map take over.
- [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]]: positive values again, shortest window with sum at least a target.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: the same window, but the condition is "at most k distinct values" and each end adds `right − left + 1`.
- [[nc-subarray-sum-equals-k|Subarray Sum Equals K]]: the any-sign version as a LeetCode method.
- [[cses-subarray-divisibility|Subarray Divisibility]]: prefix sums compared by remainder instead of difference.

**Takeaway:** before sliding a window, check the monotone condition. With positive values a subarray sum only grows when the window grows, so each pointer moves forward only and the whole count is O(n).

### Practice exercises

**Exercise 1 (easy): count runs with a small enough sum.** All values are positive. Count the runs whose sum is at most a limit L. For `2 1 3` with L = 3 the answer is 4: `2`, `1`, `3` and `2 1`.

> [!HINT] Hint
> Use the same window, kept at sum at most L. When it is as long as it can be for the current end, every shorter window ending there also fits. How many is that?

Solution: for each `right`, after shrinking, the windows a[left..right], a[left + 1..right], …, a[right..right] all have sum at most L (they are parts of a window that fits, and values are positive), and every window starting before `left` is too big. So add `right − left + 1`. The total can reach n(n + 1)/2, so it is a `long`. O(n) time, O(1) space.

```java title="Exercise 1: runs with sum at most a limit"
/** Number of subarrays of a (all values >= 1) whose sum is at most limit. */
static long countSumAtMost(int[] a, long limit) {
    long windowSum = 0;
    int left = 0;
    long count = 0;                            // up to n(n+1)/2: long
    for (int right = 0; right < a.length; right++) {
        windowSum += a[right];
        while (windowSum > limit) {            // shrink until the window fits again (may empty it)
            windowSum -= a[left];
            left++;
        }
        count += right - left + 1;             // a[left..right], a[left+1..right], ..., a[right..right]
    }
    return count;
}
```

**Exercise 2 (medium): count runs with a sum in a range.** All values are positive. Count the runs whose sum lies between `low` and `high` inclusive (1 ≤ low ≤ high). For Example 1's array `3 1 4 1 2 5` with the range 5 to 8, the answer is 9.

> [!HINT] Hint
> "Between low and high" is "at most high" minus "at most low − 1". Can you count those two with exercise 1?

Solution: every run with sum at most `high` either has sum at most `low − 1` or lies in the range, never both. So the answer is `countSumAtMost(high) − countSumAtMost(low − 1)`, reusing the method from exercise 1: two windows, O(n) time, O(1) space.

```java title="Exercise 2: runs with sum in a range"
/** Number of subarrays of a (all values >= 1) whose sum lies in [low, high], with 1 <= low <= high. */
static long countSumBetween(int[] a, long low, long high) {
    return countSumAtMost(a, high) - countSumAtMost(a, low - 1);
}
```

**Exercise 3 (hard): exactly x with zeros allowed.** Values are non-negative, so zeros may appear, and x ≥ 0. Count runs with sum exactly x in O(n) time and O(1) extra memory. For `0 2 0 0 2` with x = 2 the answer is 9.

> [!HINT] Hint
> With zeros, one end can have several matching starts, so the window cannot count "0 or 1" per end any more. But the "at most" window still works with zeros. Count with it twice.

Solution: with non-negative values, growing a window never lowers its sum, so the "at most" window is still valid (it may keep zeros inside without harm). Runs with sum exactly x are the runs with sum at most x minus those with sum at most x − 1; for x = 0 the second count is 0. Two windows: O(n) time, O(1) space. This is the same subtraction trick as "exactly k distinct values" in [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]].

```java title="Exercise 3: sum exactly x with zeros allowed"
/** Number of subarrays of a (all values >= 0, zeros allowed) whose sum is exactly x (x >= 0). */
static long countSumExactly(int[] a, long x) {
    return atMost(a, x) - (x == 0 ? 0 : atMost(a, x - 1));
}

/** Subarrays with sum <= limit; works for values >= 0 because a window's sum never drops when it grows. */
static long atMost(int[] a, long limit) {
    long windowSum = 0;
    int left = 0;
    long count = 0;
    for (int right = 0; right < a.length; right++) {
        windowSum += a[right];
        while (windowSum > limit) {
            windowSum -= a[left];
            left++;
        }
        count += right - left + 1;
    }
    return count;
}
```

All three solutions were checked against a brute force on 20,000 random arrays each.

## 13. 60-second revision card

**Key insight:** all values positive, so for a fixed end the run sum falls as the start moves right, and for a fixed start it rises as the end moves right. One window, both pointers forward only.

**Invariant:** after shrinking, `left` is the smallest start with window sum ≤ x; only that start can give exactly x.

**Complexity:** O(n) time (each pointer moves at most n times), O(1) extra space. Alternatives: prefix sums + binary search O(n log n); prefix sums + hash map O(n) expected (works with negatives).

**Code skeleton:**

```java title="Subarray Sums I, sliding window"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        int[] a = new int[n];
        st = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
        }
        long sum = 0;
        int left = 0;
        int count = 0;
        for (int right = 0; right < n; right++) {
            sum += a[right];
            while (sum > x) sum -= a[left++];
            if (sum == x) count++;
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- `while`, not `if`, when shrinking.
- `long` for sums (prefix sums reach 2 · 10^14).
- The window needs positive values; with negatives, switch to prefix sums + hash map.

**What to say in one breath:** "Values are positive, so I keep a window whose sum is at most x: add on the right, drop from the left while it's too big. Dropped starts can never match again, and only the current window can equal x for this end. Each pointer moves forward at most n times: O(n) time, O(1) space, `long` sums."
