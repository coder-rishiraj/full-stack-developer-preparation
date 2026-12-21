---
problemId: cses-distinct-values-subarrays
title: Distinct Values Subarrays
source: cses
sourceUrl: https://cses.fi/problemset/task/3420
difficulty: medium
patterns: [sorting-searching, sliding-window, two-pointers, hashing]
relatedLessons: [a2-sliding-window, a2-hashing, a2-two-pointers, a2-sorting-based, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get an array of n integers. Count the **subarrays** (contiguous pieces of the array, at least one element long) in which no value appears twice, and print that count. Two subarrays at different positions count separately even if they hold the same values. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `4` on the first line, `1 2 1 3` on the second
- Output: `8`
- Why: the four single elements are all valid; of the pairs, `1 2`, `2 1` and `1 3` are valid; of the triples, only `2 1 3` (the other, `1 2 1`, repeats the 1); the whole array repeats the 1. That is 4 + 3 + 1 = 8. The statement lists them as [1] twice, [2], [3], [1,2], [1,3], [2,1] and [2,1,3].

**Example 2** (an extra example: the statement has only one)

- Input: `4` / `1 2 2 1`
- Output: `6`
- Why: the four single elements, plus `1 2` and `2 1`. Every longer subarray contains the two neighbouring 2s.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Input: n on the first line, the n values on the second. Output: one integer.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Finding *one* good subarray is not enough here: you must count all of them without counting any twice, and the count itself can be larger than you expect. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes.
2. Write the slowest correct program, and work out the largest possible answer at n = 2 · 10^5.
3. Group the subarrays by where they end. For a fixed end, which starts give a valid subarray?
4. Trace your final program on both examples and on `1 2 3 1 4`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a subarray has no repeated value, neither does any shorter subarray inside it. So for a fixed end position, the valid starts form one unbroken range that reaches the end itself. How many subarrays end there, then?

> [!HINT] Hint 2: the kind of tool you need
> Find, for every end position, the earliest start that still gives no repeat. That earliest start never moves backwards as the end moves right, so two positions moving forward through the array find all of them in one pass. A record of where each value was last seen tells you how far the start must move.

> [!HINT] Hint 3: almost the whole plan
> Keep `left`, the earliest valid start for the current end `right`. When the value at `right` was last seen at a position p ≥ left, set left to p + 1 (take the larger of left and p + 1, so an old position never pulls it back). The subarrays ending at `right` with no repeat are those starting at left, left + 1, …, right: add right − left + 1 to a total held in a 64-bit integer.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 8 for the CSES example and 6 for `1 2 2 1`
- [ ] It prints 13 for `1 2 3 1 4`, and n for n equal values
- [ ] I know the answer when all 2 · 10^5 values are different, and that it does not fit in an `int`
- [ ] I can explain why my program counts each valid subarray exactly once

## 3. Interview script: understand the problem (≈2 min)

Treat it as if an interviewer had posed it. The questions that matter are about what counts as a different subarray, how large the answer can be, and the value range.

**Me:** I count contiguous subarrays with all elements different. Two subarrays with the same contents at different positions are counted twice, like the two [1]s in the example?

**Interviewer:** Yes, a subarray is identified by its start and end.

**Me:** And the empty subarray doesn't count, since the example's 8 has only non-empty ones.

**Interviewer:** Right, non-empty.

**Me:** Limits: n up to 2 · 10^5, values from 1 to 10^9. If all values are different, every subarray counts: n(n + 1)/2 = 20,000,100,000. That's above 2^31 − 1 ≈ 2.1 · 10^9, so the count needs a `long`. There are that many subarrays, so I can't even list them one by one in time; I have to count them in groups.

**Interviewer:** How would you group them?

**Me:** By their right end, I think. Let me try the example by hand. `1 2 1 3`. Ending at position 1 (the first 1): only [1], 1. Ending at the 2: [2] and [1 2], 2. Ending at the second 1: [1] and [2 1], but not [1 2 1], so 2. Ending at the 3: [3], [1 3], [2 1 3], but not the whole array, so 3. Total 1 + 2 + 2 + 3 = 8. Each time, the valid subarrays ending somewhere are the shortest few, up to a limit.

**Interviewer:** Good. Anything about the values?

**Me:** Up to 10^9, so I can't index an array by value directly: that would be 4 GB. I'll use a hash map, or rename the values to 0..d−1 first.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Up to about 2 · 10^10 subarrays, so they must be counted in groups, not one at a time. O(n) or O(n log n) is the target. |
| 1 ≤ x_i ≤ 10^9 | No array indexed by value (4 GB); a hash map, or a rank among the distinct values. |
| Time limit 1 s | Fast input with `BufferedReader`; one number of output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A subarray is identified by its positions; equal contents at different positions count separately | Counting by (start, end) pairs is exactly right; no deduplication of contents. |
| Only non-empty subarrays | Every position contributes at least the one-element subarray ending there. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer can reach n(n + 1)/2 = 20,000,100,000, so it is printed from a `long` | Derived from the limits rather than stated; it decides the type of the counter. |
| The values may be split across lines differently from the statement | My reader takes tokens wherever they are. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- All values equal: only the n one-element subarrays count, so the answer is n.
- All values different: n(n + 1)/2, which overflows an `int` from about n = 65,536 on.
- A repeat whose earlier copy is already outside the window (`1 2 2 1`): the start must not move back.
- A repeat that must not reset everything (`1 2 3 1 4`): 13.
- Values at the limit, 10^9.

## 4. Think out loud: from first idea to best solution

Every rung counts the same thing, the (start, end) pairs whose subarray has no repeated value, and they differ in how much work they redo. The ladder: test every subarray separately; grow from every start and stop at the first repeat; slide one window with a set and count by right end; let the window's start jump using a map of last positions; replace the map by an array after renaming the values.

### Alternative: test every subarray separately

This rung is O(n³) in the worst case: about 3 s measured at n = 1,000, so it is not a numbered approach.

#### What I say out loud

> "The literal program: for every start i and every end j, put x[i..j] into a fresh set, and count the subarray if no value was already there. Correct by inspection, since it tests every subarray, but there are about n²/2 of them and each test reads up to the whole subarray."

#### Intuition

There are n(n + 1)/2 subarrays, and the answer is defined as how many of them pass a test. Testing each one is the definition turned into code, which makes it the reference for the faster programs.

#### Algorithm

1. `count = 0` (a `long`).
2. For every i from 0 to n − 1 and every j from i to n − 1: put x[i], …, x[j] into an empty set, stopping at the first value already there. If none was, `count++`.
3. Print `count`.

#### Why it is correct

- **Only valid subarrays are counted:** a subarray is counted only when all its values went into the set without meeting a copy.
- **None is missed, none counted twice:** each (i, j) pair is visited exactly once.

#### Dry run

Example 1: `1 2 1 3` (positions 0 to 3 in the code).

| Start i | Ends j that pass | Ends j that fail | Values read for this i | count |
|---|---|---|---|---|
| 0 | 0, 1 | 2, 3 | 9 | 2 |
| 1 | 1, 2, 3 | — | 6 | 5 |
| 2 | 2, 3 | — | 3 | 7 |
| 3 | 3 | — | 1 | 8 |

Prints 8. Row 0 shows the waste: j = 3 fails for the same reason as j = 2 (the second 1), and is tested from scratch anyway.

#### Java code

```java title="Alternative: test every subarray separately (O(n³), too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();
        System.out.println(countByCheckingEverySubarray(x));
    }

    /** Tries every subarray x[i..j] and counts those whose elements are all different. */
    static long countByCheckingEverySubarray(int[] x) {
        long count = 0;                                         // up to n(n+1)/2: needs a long
        for (int i = 0; i < x.length; i++) {
            for (int j = i; j < x.length; j++) {
                if (allDifferent(x, i, j)) count++;
            }
        }
        return count;
    }

    /** True when x[i..j] has no value twice; builds a fresh set every time. */
    static boolean allDifferent(int[] x, int i, int j) {
        Set<Integer> seen = new HashSet<>();
        for (int p = i; p <= j; p++) {
            if (!seen.add(x[p])) return false;                  // x[p] already appeared in x[i..p-1]
        }
        return true;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

Let n be the array length. There are n(n + 1)/2 subarrays, and testing x[i..j] reads up to j − i + 1 values. When all values differ, no test stops early, and the total is the sum of all subarray lengths, about n³/6: **O(n³) in the worst case**, each step a hash-set insertion that is O(1) on average if the hash codes spread well. At n = 2 · 10^5 that is about 1.3 · 10^15 steps, hopeless at a rough 10^8 simple operations per second. Measured (JDK 17, in-process, all values different, shared machine under load): 0.34 s at n = 500, 2.8 to 3.9 s at n = 1,000.

#### Space complexity

**O(n)** auxiliary: one set, holding at most one subarray.

#### The bridge to the next approach

> "Once x[i..j] has a repeat, every longer subarray from i has it too, so for each start the valid ends are a prefix. And the test for x[i..j+1] is the test for x[i..j] plus one value. One set per start, grown one value at a time, counts all the valid ends of i and stops at the first repeat."

### Alternative: grow from every start, stop at the first repeat

This rung is O(n²) in the worst case: 0.27 s at n = 5,000 but about 9 to 11 s at n = 20,000 (all values different), so it cannot finish n = 2 · 10^5 and is not a numbered approach.

#### What I say out loud

> "For each start i, I extend the end to the right with one set of the values seen since i, adding one to the count for every end that works. At the first value already in the set I stop, because every longer subarray from i repeats it too."

#### Intuition

For a fixed start, the valid ends are i, i + 1, …, up to just before the first repeat. Growing one set finds that first repeat, and every step before it is one valid subarray.

#### Algorithm

1. `count = 0` (a `long`).
2. For each start i: `seen` = an empty set. For j = i, i + 1, …: if x[j] is in `seen`, stop; otherwise add it and `count++`.
3. Print `count`.

#### Why it is correct

- **Only valid subarrays:** `count` grows for x[i..j] only after x[j] went into a set holding exactly x[i..j−1] without finding a copy.
- **None missed:** for start i, the loop stops at the first j where x[i..j] has a repeat, and every j after it also gives a repeat. So all valid ends of i are counted, each once.

#### Dry run

Example 1: `1 2 1 3`.

| Start i | Run grown from i | Stops because | Added | count |
|---|---|---|---|---|
| 0 | `1 2` | x[2] = 1 repeats | 2 | 2 |
| 1 | `2 1 3` | end of input | 3 | 5 |
| 2 | `1 3` | end of input | 2 | 7 |
| 3 | `3` | end of input | 1 | 8 |

Prints 8.

#### Java code

```java title="Alternative: grow from every start (O(n²), too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();
        System.out.println(countByExtendingEveryStart(x));
    }

    /** For each start i, grows x[i..j] with one set, counting each valid end, until the first repeat. */
    static long countByExtendingEveryStart(int[] x) {
        long count = 0;
        for (int i = 0; i < x.length; i++) {
            Set<Integer> seen = new HashSet<>();                // the values of x[i..j-1]
            for (int j = i; j < x.length; j++) {
                if (!seen.add(x[j])) break;                     // every longer subarray from i repeats x[j] too
                count++;                                        // x[i..j] is valid
            }
        }
        return count;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

Let L be the length of the longest repeat-free subarray. From each start the inner loop reads at most L + 1 values, so the total is at most n(L + 1) set operations: **O(n · L) expected**, assuming the hash codes spread well, and **O(n²)** in the worst case (all values different, where L = n). Note that this rung also counts one subarray per step, so it can never be faster than the answer itself, which can be 2 · 10^10. Measured (JDK 17, in-process, all values different, on a shared machine under heavy load, so the numbers are rough): 0.27 s at n = 5,000 and 9 to 11 s over three runs at n = 20,000; at n = 2 · 10^5 it would be roughly 100 times slower again (an extrapolation, not run).

#### Space complexity

**O(min(n, L))** auxiliary for the set.

#### The bridge to the next approach

> "Two kinds of waste. Start i + 1 re-reads x[i+1..j−1], which start i already proved repeat-free. And I count valid subarrays one at a time, while the answer can be 2 · 10^10. Group them the other way, by end: for each end right, the valid starts are left, left + 1, …, right for some earliest start left, so right − left + 1 subarrays end there, added in one step. And left only moves forward as right grows, so one window that slides does all of it."

### Approach 1: Sliding window with a set, counting by right end

#### What I say out loud

> "Two positions, left and right, and a set of the values in x[left..right−1], which has no repeat. For each new right, while its value is in the set, I remove x[left] and move left forward. Then I add x[right]. Now left is the earliest valid start for this right, so exactly right − left + 1 valid subarrays end here: I add that to a `long` total."

#### Intuition

Two facts carry the whole solution.

First, **for a fixed end, the valid starts are one block.** If x[a..right] has no repeat, then x[a+1..right] has none either. So the valid starts for `right` are every position from some earliest start `left` up to `right` itself: right − left + 1 of them.

Second, **the earliest start never moves backwards.** If x[a..right+1] has no repeat, then x[a..right] has none, so the earliest valid start for right + 1 is at least the one for right. One left pointer, moving only forward, tracks it (this is a **sliding window**, or two pointers; see [[a2-sliding-window|sliding window]]).

```text
x:      1  2  1  3
        0  1  2  3
           [left  right]        right = 3: earliest valid start is 1
                                valid subarrays ending at 3: [2 1 3], [1 3], [3]  ->  3 - 1 + 1 = 3
```

Counting by right end assigns every subarray to exactly one group, its own end, so nothing is counted twice.

#### Algorithm

1. `left = 0`, `count = 0` (a `long`), `window` = an empty set.
2. For each `right` from 0 to n − 1:
   1. While x[right] is in `window`: remove x[left], `left++`.
   2. Add x[right]; `count += right − left + 1`.
3. Print `count`.

#### Why it is correct

**Invariant:** after step 2.2, `window` holds exactly the values of x[left..right], they are all different, and left is the earliest start for which x[left..right] has no repeat.

- **It holds after each step:** before step 2.1, x[left..right−1] has no repeat. The only possible repeat with x[right] is its own earlier copy. The while loop removes values from the left until that copy is gone and stops there, so the new left is one past the copy. Starts at or before the copy contain x[right] twice; starts before the old left were already invalid for right − 1, and adding x[right] cannot fix them.
- **The count:** by the invariant and the first fact above, the valid subarrays ending at `right` are exactly those starting at left, …, right, so step 2.2 adds exactly their number. Every valid subarray has one end, so it is added once, at that end.

#### Dry run

Example 1: `1 2 1 3`.

| right | x[right] | Removed (left moves) | Window after | left | Added (right − left + 1) | count |
|---|---|---|---|---|---|---|
| 0 | 1 | — | {1} | 0 | 1 | 1 |
| 1 | 2 | — | {1, 2} | 0 | 2 | 3 |
| 2 | 1 | 1 (left 0→1) | {2, 1} | 1 | 2 | 5 |
| 3 | 3 | — | {2, 1, 3} | 1 | 3 | 8 |

Prints 8. The additions 1, 2, 2, 3 are the four groups from the hand count in section 3.

#### Java code

```java title="Approach 1: sliding window with a set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        Set<Integer> window = new HashSet<>(2 * n);             // the values of x[left..right-1]
        int left = 0;
        long count = 0;                                         // up to n(n+1)/2, about 2 * 10^10
        for (int right = 0; right < n; right++) {
            while (window.contains(x[right])) {                 // x[right] is already in the window:
                window.remove(x[left]);                         // drop values from the left until it is not
                left++;
            }
            window.add(x[right]);
            count += right - left + 1;                          // x[left..right], ..., x[right..right]
        }
        System.out.println(count);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n) expected.** `right` takes n values. `left` only increases and never passes `right`, so the while loop runs at most n times over the whole program, not per step. In total at most n additions, n removals and 2n `contains` checks, each O(1) on average if the hash codes spread well. Measured about 0.1 to 0.2 s for the whole program at n = 2 · 10^5 (JDK 17, wall time including JVM start-up, on a shared machine whose timings varied by up to 2×).

#### Space complexity

**O(min(n, d))** auxiliary, d being the number of distinct values: the set holds the window, with a boxed `Integer` per value.

#### The bridge to the next approach

> "When the 1 arrives at position 2, I walk left forward until the old 1 is gone. But I know where the old 1 is: position 0. If I store the last position of each value, left can jump to one past it directly. The stored position might be older than the window, as in `1 2 2 1`, where the old 1 at position 0 is already out by the time the last 1 arrives. So the jump is left = max(left, last + 1)."

### Approach 2: Last-seen positions in a hash map, with a jump (recommended)

#### What I say out loud

> "A map from value to the last position where it appeared. For each right: `put` returns the previous position, if any; left becomes the larger of left and that position plus one. Then right − left + 1 subarrays end here with no repeat, and I add that to a `long`. One map operation per element."

#### Intuition

The window logic is Approach 1's, but left no longer walks: the only value that can create a repeat is x[right], and the map knows where its previous copy is. If that copy is inside the window, the window must start just after it. If it is before left, it is already excluded.

```text
x:   1  2  2  1          right = 3 brings a 1; last[1] = 0, but left is already 2
     0  1  2  3          left = max(2, 0 + 1) = 2: the old 1 is outside the window
           [   ]         valid subarrays ending at 3: [2 1], [1]  ->  2
```

#### Algorithm

1. `last` = an empty map (value → last position), `left = 0`, `count = 0` (a `long`).
2. For each `right` from 0 to n − 1:
   1. `prev = last.put(x[right], right)`.
   2. If `prev != null`, `left = max(left, prev + 1)`.
   3. `count += right − left + 1`.
3. Print `count`.

#### Why it is correct

**Invariant:** after processing `right`, x[left..right] has no repeated value, and left is the earliest start with that property for this right.

- **No repeat:** before the step, x[left..right−1] has none. The only new repeat is x[right] with its previous position p. If p ≥ left, left becomes p + 1 and excludes it; if p < left it is already outside; older copies are before p.
- **Earliest:** the new left is the old left (the earliest for right − 1; an earlier start cannot become valid by adding an element) or p + 1 (any start at or before p contains x[right] twice).
- **Why the max:** left must never decrease, or a repeat excluded earlier would come back.
- **The count:** for each right, the valid starts are left..right (a valid subarray stays valid when shortened from the left), so right − left + 1 is exactly the number of valid subarrays ending at right, and each subarray is counted at its own end.

**The 30-second version to say to the interviewer:**

> "I count valid subarrays by their right end. For a fixed end, if a start works, every later start works too, so the valid ones are left to right, which is right − left + 1 subarrays. Left is the earliest valid start: a new element can only clash with its own last occurrence, which I keep in a map, so left jumps past it, with a max so it never moves back. One pass, O(n) expected, and the total goes in a long because it can reach about 2 · 10^10."

#### Dry run

Example 1: `1 2 1 3`.

| right | x[right] | prev | left = max(left, prev + 1) | Valid subarrays ending here | Added | count |
|---|---|---|---|---|---|---|
| 0 | 1 | — | 0 | `1` | 1 | 1 |
| 1 | 2 | — | 0 | `1 2`, `2` | 2 | 3 |
| 2 | 1 | 0 | max(0, 1) = 1 | `2 1`, `1` | 2 | 5 |
| 3 | 3 | — | 1 | `2 1 3`, `1 3`, `3` | 3 | 8 |

Prints 8. Example 2, `1 2 2 1`, shows the max at work:

| right | x[right] | prev | left = max(left, prev + 1) | Added | count |
|---|---|---|---|---|---|
| 0 | 1 | — | 0 | 1 | 1 |
| 1 | 2 | — | 0 | 2 | 3 |
| 2 | 2 | 1 | max(0, 2) = 2 | 1 | 4 |
| 3 | 1 | 0 | max(2, 1) = 2 | 2 | 6 |

Prints 6. At right = 3, `prev + 1` alone would move left back to 1 and add 3 (counting `2 2 1`), for a total of 7.

#### Java code

```java title="Approach 2: last-seen map with a jump (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        Map<Integer, Integer> last = new HashMap<>(2 * n);      // value -> last index where it appeared
        int left = 0;
        long count = 0;                                         // up to n(n+1)/2, about 2 * 10^10
        for (int right = 0; right < n; right++) {
            Integer prev = last.put(x[right], right);           // returns the previous index, or null
            if (prev != null) {
                left = Math.max(left, prev + 1);                // jump past it, but never move backwards
            }
            count += right - left + 1;                          // the valid subarrays ending at right
        }
        System.out.println(count);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n) expected**: n iterations, each one `put` and constant work, the `put` O(1) on average if the hash codes spread well. Measured about 0.15 s for the whole program at n = 2 · 10^5 (JDK 17, wall time including JVM start-up).

**The worst case depends on the hash table.** `Integer.hashCode()` is the value itself, and `HashMap` picks a bucket from `h ^ (h >>> 16)` masked to the table size, so many different values can be made to share a few buckets; the tests for this page use 2 · 10^5 different values in only 105 buckets. A plain chained table would then cost O(n / 105) per operation. Current Java `HashMap` implementations (Java 8 onwards) turn a bucket of more than 8 entries into a balanced tree once the table is large enough, which for comparable keys such as `Integer` keeps an operation at about O(log n); that is implementation behaviour, not a guarantee of the API. Measured on that input, in-process: about 120 to 220 ms for the first runs, against 50 to 90 ms on random values. Slower, but far inside the limit.

#### Space complexity

**O(min(n, d)) expected** auxiliary: one map entry per distinct value seen, each a node plus a boxed key and value, tens of bytes per entry.

#### The bridge to the next approach

> "The algorithm is linear; only the map carries an 'expected' and boxes every value. An array of last positions would make each step plain indexing, but values go up to 10^9. So I rename them: sort a copy, drop duplicates, and replace each value by its index among the distinct values. Equal values get equal names, different values different names, and every name is below n."

### Approach 3: Rename the values to 0..d−1, then a last-seen array

#### What I say out loud

> "I compress the values first: sort a copy, deduplicate, binary-search each value's rank. Then an `int` array indexed by rank stores 'last position + 1', 0 meaning never seen, and the window is Approach 2's with `left = max(left, after[rank])`. No hashing, so the O(n log n) bound holds for every input."

#### Intuition

The window only asks one question of its lookup structure: "where did this value last appear?" Any renaming that keeps equality answers it equally well. Renaming to ranks among the distinct values (this is **coordinate compression**; the [[a2-sorting-based|sorting-based techniques]] lesson shows it) shrinks the key range from 10^9 to at most n, which fits an array.

```text
x:                1  2  1  3
distinct sorted:  1  2  3
rank:             0  1  0  2
```

#### Algorithm

1. Read the values into `x`.
2. `sorted` = a sorted copy of `x`, deduplicated in place, giving d values.
3. `id[i]` = the position of x[i] among `sorted[0..d−1]`, by binary search.
4. `after` = an `int` array of size n, all 0. `left = 0`, `count = 0` (a `long`).
5. For each right: `left = max(left, after[id[right]])`; `after[id[right]] = right + 1`; `count += right − left + 1`.
6. Print `count`.

#### Why it is correct

- **The renaming keeps equality:** each distinct value has exactly one position in the deduplicated sorted list, so two positions get the same rank exactly when they hold the same value.
- **The "+ 1" encoding:** `after[r]` is 0 until rank r is seen, then its last position + 1, which is Approach 2's `prev + 1`. As left ≥ 0, `max(left, 0)` leaves left alone for a new value.
- Everything else is Approach 2's invariant and counting argument.

#### Dry run

Example 1: distinct sorted values `1 2 3`, ranks `0 1 0 2`.

| right | x[right] | rank | after[rank] before | left | Added | count | after (ranks 0..2) after the step |
|---|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | 1 | 1 | [1, 0, 0] |
| 1 | 2 | 1 | 0 | 0 | 2 | 3 | [1, 2, 0] |
| 2 | 1 | 0 | 1 | 1 | 2 | 5 | [3, 2, 0] |
| 3 | 3 | 2 | 0 | 1 | 3 | 8 | [3, 2, 4] |

Prints 8, with the same lefts as Approach 2.

#### Java code

```java title="Approach 3: coordinate compression and a last-seen array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        int[] id = compress(x);                                 // id[i] in 0..d-1, equal values get equal ids
        int[] after = new int[n];                               // after[v] = 1 + last index of value v, 0 if unseen
        int left = 0;
        long count = 0;                                         // up to n(n+1)/2, about 2 * 10^10
        for (int right = 0; right < n; right++) {
            left = Math.max(left, after[id[right]]);            // jump past the previous copy, never backwards
            after[id[right]] = right + 1;
            count += right - left + 1;                          // the valid subarrays ending at right
        }
        System.out.println(count);
    }

    /** Replaces each value by its rank among the distinct values (coordinate compression). */
    static int[] compress(int[] x) {
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        int d = 0;                                              // remove duplicates in place
        for (int i = 0; i < sorted.length; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[d++] = sorted[i];
        }
        int[] id = new int[x.length];
        for (int i = 0; i < x.length; i++) {
            id[i] = Arrays.binarySearch(sorted, 0, d, x[i]);    // the value's position among the distinct ones
        }
        return id;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n) in the worst case**, with no assumption about the input: the sort, then n binary searches over at most n values, then an O(n) pass of array indexing. For `Arrays.sort(int[])` the JDK documentation's implementation note (Java 17) describes a dual-pivot quicksort that "offers O(n log(n)) performance on all data sets"; that describes the implementation, not a contract.

**Measured:** about 0.2 s for the whole program at n = 2 · 10^5 (JDK 17, wall time including JVM start-up), and in-process about 40 to 165 ms for the first runs on random, all-different and 105-bucket inputs alike. At this n it is **not faster** than the hash map: the sort and binary searches cost about what the hashing saves. What it buys is a bound that holds for every input, 4 bytes per entry instead of a map node, and an array that the counting variants (counts per value instead of last positions) can reuse.

#### Space complexity

**O(n)** auxiliary: the sorted copy, the rank array and `after`, three `int[n]`, about 2.4 MB at n = 2 · 10^5.

## 5. Comparison table

n is the array length, L the longest repeat-free subarray, d the number of distinct values.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Test every subarray | O(n² · min(n, L)) | O(n³) when all values differ; about 3 s at n = 1,000 | O(min(n, L)) |
| Alt. Grow from every start | O(n · L) | O(n²) when all values differ; about 10 s at n = 20,000 | O(min(n, L)) |
| 1. Window with a set | O(n) | O(n) while hash operations stay O(1); about O(n log n) with crowded buckets under current Java's tree buckets (implementation behaviour) | O(min(n, d)), boxed |
| 2. Last-seen map, jump | O(n) | as Approach 1 | O(min(n, d)), boxed |
| 3. Compression + array | O(n log n) | O(n log n), no assumption on the input | O(n) `int` arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Test every subarray | The definition, as code | Cubic | Baseline and test oracle |
| Alt. Grow from every start | Simple | Counts one subarray per step, so never faster than the answer | The stepping stone to counting by end |
| 1. Window with a set | Easy invariant, no stale-position trap | Two set operations per element; left walks | If the max in Approach 2 feels risky |
| 2. Last-seen map, jump | One map operation per element; short | Expected bound only; the `max` trap | The interview answer |
| 3. Compression + array | Guaranteed bound; no boxing; arrays reusable for count-based variants | More code and a sort; not faster at this n | When the bound must not depend on hashing |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2, with the count in a `long`. It is one pass and passes the CSES limits with a wide margin. Say "O(n) expected" and what the expectation assumes.

**When Approach 3 is better:** when the interviewer asks for a bound that holds on every input, or the judge is known for anti-hash tests. It is also the natural base for [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]], where the window keeps a count per value and an `int[]` of counts beats a map of boxed counters. At n = 2 · 10^5 I measured no speed advantage, so do not claim one.

**Is it optimal?** In the worst case a correct algorithm must read essentially every value (an unread value could repeat one inside many subarrays), so there is an Ω(n) worst-case lower bound, which Approach 2 meets in expectation. The answer is n(n + 1)/2 exactly when all values are different, so this problem contains element distinctness, for which a classical Ω(n log n) lower bound is known for comparison-based algorithms; Approach 3 is therefore optimal among algorithms that only compare values. Note that counting one subarray at a time (the second rung) can never be fast, because the answer itself reaches 2 · 10^10: the step that matters is counting a whole group with one addition.

**Where to stop:** the window, the count by right end, the `long`, and a sentence about hashing. Faster readers or a hand-written hash table are not worth interview time at this n.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` is a `long`: with 2 · 10^5 different values the answer is 20,000,100,000."

> "`last.put` returns the previous position of this value, or null, so one call does the lookup and the update."

> "left = max(left, prev + 1): an occurrence older than the window must not pull left back."

> "Then right − left + 1 subarrays end at right with no repeat: they start at left, left + 1, …, right."

### Testing out loud

**Example 1, `1 2 1 3`:** additions 1, 2, 2, 3: prints 8.

**Example 2, `1 2 2 1`:** at right = 2, prev = 1, left = 2, add 1; at right = 3, prev = 0 but left stays max(2, 1) = 2, add 2. Additions 1, 2, 1, 2: prints 6.

**n = 1, `7`:** one addition of 1: prints 1.

**All equal, `5 5 5`:** left becomes 1, then 2; additions 1, 1, 1: prints 3, that is n.

**All different, `4 8 15 16`:** left stays 0; additions 1, 2, 3, 4: prints 10 = 4 · 5 / 2. At n = 2 · 10^5 the same pattern gives 20,000,100,000.

**A repeat that must not reset, `1 2 3 1 4`:** at right = 3, prev = 0, left = 1, add 3; at right = 4, add 4. Additions 1, 2, 3, 3, 4: prints 13.

**Values at the limit, `1000000000 1 1000000000`:** at right = 2, prev = 0, left = 1, add 2. Additions 1, 2, 2: prints 5.

**Official tests:** the site stores 1 official CSES test for this problem (n = 100); all six programs on this page (the five rungs and the revision card) print the expected output on it, checked on a real JVM. Because that is so little, the tests for this page add the n = 2 · 10^5 cases: all different (the `long` boundary), all equal, random values, values from a small range, a repeat at the two ends, two copies of the same distinct values, and values built to share a few `HashMap` buckets, all checked against an independent oracle.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Positions vs contents, non-empty, size of the answer (`long`), value range |
| Ladder | 4 min | Every subarray → grow from every start → count by right end with a window → jump |
| Code | 4 min | Fast input, the map, the max, the `long` addition |
| Test | 3 min | Example 1, `1 2 2 1`, all different (overflow), all equal |
| Discuss | 2 min | Expected vs guaranteed; compression |

The time should go into the counting argument: why right − left + 1, and why nothing is counted twice. If stuck, solve the "longest" version first ([[cses-playlist|Playlist]]), then ask what else the window knows at each step.

## 9. Interviewer challenges

### About the counting

#### Why does adding right − left + 1 count every valid subarray exactly once?

**What they are testing:** whether the count is understood or memorised.

**How to reason:** partition the subarrays by their right end.

**What I say:** "Every subarray has exactly one right end, so grouping by right end puts each in one group. In the group for `right`, a valid subarray stays valid when I drop elements from its left, so the valid starts are a block ending at right, from the earliest valid start left. That block has right − left + 1 starts. Summing over all right counts each valid subarray once."

**Nuance:** the same grouping counts subarrays for any condition that survives shrinking: sum at most s with non-negative values, at most k distinct values, and so on.

#### Could you count by start instead of by end?

**What they are testing:** flexibility, and an independent check.

**How to reason:** for a start i, the valid ends run from i up to just before the nearest position where some value of the suffix repeats.

**What I say:** "Yes. For each position, find the next position with the same value. Scanning from the right, the furthest end reachable from start i is one before the minimum of those next positions over i, i + 1, …; add that distance for each i. It's the same O(n) expected with a map, or O(n log n) with a sort. I'd still present the window because it's one pass and matches the longest-run problem. The tests for this page use this version as their oracle."

**Nuance:** an independent second method is the best way to test a counting solution, since the counts are too large to check by hand.

#### Why a `long`?

**What they are testing:** overflow awareness from the limits.

**How to reason:** the largest possible answer.

**What I say:** "All values different gives n(n + 1)/2 = 20,000,100,000 at n = 2 · 10^5, about ten times `Integer.MAX_VALUE`. With an `int` counter that input prints −1474736480 (I checked). The per-step addition right − left + 1 is at most n, so it's fine as an `int`; only the total needs 64 bits."

**Nuance:** in Java, `count += right - left + 1` with a `long` count widens the `int` expression before adding, so it is safe; the danger is only in the counter's type.

### About hashing

#### You said O(n) expected. What could make it slower?

**What they are testing:** what "expected" hides.

**How to reason:** who chooses the input, and what happens when keys share buckets.

**What I say:** "Map operations are O(1) on average only if the hash codes spread. `Integer` hashes to itself, so values can be chosen to collide; the tests here use 2 · 10^5 values in 105 buckets. Current Java turns crowded buckets into trees, so it stays around log n per operation and I measured it still far inside the limit, but that's implementation behaviour. For a guarantee, I compress the values with a sort and use an `int` array: O(n log n) on every input."

**Nuance:** contest sites with hacking phases are known for anti-hash tests; CSES tests are fixed. The measured gap at this n is small, so the argument for compression is robustness, not speed.

## 10. Follow-up questions the interviewer might ask

**"Find the longest such subarray instead of counting them."**
Keep the maximum of right − left + 1 instead of the sum: [[cses-playlist|Playlist]]. Same O(n) expected time.

**"Count subarrays with at most k distinct values."**
The jump no longer works, because removing one occurrence of a value may not lower the number of distinct values. Keep a count per value and the number of values with a non-zero count; after adding x[right], move left forward while that number exceeds k, then add right − left + 1. O(n) expected with a map, or O(n log n) with compression and an array. That is [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]].

**"Count subarrays with exactly k distinct values."**
atMost(k) − atMost(k − 1), each computed by the window above: O(n) expected.

**"Each value may appear at most twice."**
Counts per value again; shrink while the incoming value's count exceeds 2. Same complexity, same right − left + 1 counting.

**"Answer many queries: how many repeat-free subarrays lie inside positions [a, b]?"**
Precompute left(r), the earliest valid start for each end r, which never decreases. For a query, ends r with left(r) ≥ a contribute r − left(r) + 1, the others r − a + 1; find the switch point with a binary search on left(r) (it never decreases) and use prefix sums of r − left(r) + 1 for the second part and an arithmetic series for the first: O(n) expected precomputation, then O(log n) per query.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting the subarrays of each maximal window.** Adding L(L + 1)/2 for every maximal repeat-free window counts the overlap twice: on the example the maximal windows `1 2` and `2 1 3` give 3 + 6 = 9 instead of 8, because `[2]` is in both (verified).
- **Counting one subarray at a time.** Any method that spends a step per valid subarray is at least as slow as the answer, which reaches 2 · 10^10.
- **Calling the hash map "O(n)" with no qualifier.** It is O(n) expected.

### Implementation mistakes

> [!MISTAKE] An `int` counter
> With all 2 · 10^5 values different, the answer is 20,000,100,000, and an `int` counter prints −1474736480 (verified). The small examples all pass, so this bug survives every test except the largest.

- **`left = prev + 1` without the max.** On `1 2 2 1`, left moves back from 2 to 1 at the last element and the program prints 7 instead of 6 (verified from the dry-run trace: it adds 3 instead of 2). The CSES example does not catch it.
- **Adding right − left.** That forgets the subarray that starts at `left`; the CSES example prints 4 instead of 8 (verified).
- **An array indexed by the raw value.** Values up to 10^9 need a 4 GB `int` array; compress first.
- **Reading with `Scanner`.** Much slower per token than a `BufferedReader` with a `StringTokenizer` at 2 · 10^5 numbers.

## 12. Pattern recognition

**The pattern:** counting subarrays that satisfy a condition which survives shrinking, with a variable-size sliding window. For each right end, the valid starts are the block left..right, so the window adds right − left + 1, and the total is a sum over right ends.

**Signals in the problem statement:**

- "Count the number of subarrays where …" with a condition on the elements inside.
- If a subarray satisfies it, so does every shorter subarray inside it.
- The answer can be quadratic in n, so it must be counted in groups, and stored in a 64-bit integer.

**Related problems in this list:**

- [[cses-playlist|Playlist]]: the same window, keeping the maximum length instead of the sum.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: at most k distinct values; counts per value instead of last positions.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the longest-window version on a string.
- [[cses-subarray-sums-i|Subarray Sums I]]: a window over positive values, counting the windows with an exact sum.
- [[cses-subarray-sums-ii|Subarray Sums II]]: with negative values the window no longer works, and prefix sums with a hash map take over.

**Takeaway:** to count subarrays with a shrink-safe property, count them by right end: the earliest valid start moves only forward, and each end adds right − left + 1. Use a `long`.

## 13. 60-second revision card

**Key insight:** for a fixed end, the valid starts are a block ending at that end; its first position (left) never moves back, and a new element can only clash with its own last occurrence.

**Invariant:** after each step, left is the earliest start with x[left..right] repeat-free, and the total holds the number of valid subarrays ending at or before right.

**Complexity:** O(n) expected time with a hash map, O(n log n) guaranteed with compression and an array; O(d) or O(n) extra space; the answer needs a `long`.

**Code skeleton:**

```java title="Distinct Values Subarrays: count by right end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        Map<Integer, Integer> last = new HashMap<>();            // value -> last index
        int left = 0;
        long count = 0;                                          // long: up to about 2 * 10^10
        for (int right = 0; right < n; right++) {
            in.nextToken();                                      // values <= 10^9 are exact as a double
            Integer prev = last.put((int) in.nval, right);
            if (prev != null) left = Math.max(left, prev + 1);   // never backwards
            count += right - left + 1;                           // subarrays ending at right
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- An `int` counter (all different at n = 2 · 10^5 prints −1474736480).
- `left = prev + 1` without the max (`1 2 2 1` gives 7).
- Adding right − left instead of right − left + 1.
- Adding L(L + 1)/2 per maximal window (double counts overlaps).

**What to say in one breath:** "Count valid subarrays by their right end. If a subarray has no repeat, neither does any suffix of it, so for each right the valid starts are left to right: add right − left + 1. Left jumps past the previous occurrence of the new value, kept in a map, with a max so it never moves back. One pass, O(n) expected, the total in a long; compress and use an array if the bound must hold for every input."
