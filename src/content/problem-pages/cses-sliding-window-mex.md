---
problemId: cses-sliding-window-mex
title: Sliding Window Mex
source: cses
sourceUrl: https://cses.fi/problemset/task/3219
difficulty: medium
patterns: [sliding-window, frequency-counting, ordered-set, bit-manipulation]
relatedLessons: [a2-sliding-window, a2-frequency-counting, a2-hashing, a13-bitmasking, a12-segment-trees, a1-java-syntax-competitive, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n non-negative integers and a window size k. A frame covers k consecutive elements and moves one position to the right at a time, from the first k elements to the last k: n − k + 1 positions. For each position, report the **mex** of the frame: the smallest non-negative integer that does not appear in it. Print the n − k + 1 answers on one line. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8 3` on the first line, `1 2 1 0 5 1 1 0` on the second
- Output: `0 3 2 2 0 2`
- Why: the windows are `[1 2 1]`, `[2 1 0]`, `[1 0 5]`, `[0 5 1]`, `[5 1 1]` and `[1 1 0]`. The first has no 0, so its mex is 0. The second contains 0, 1 and 2, so the smallest missing number is 3. The third contains 0 and 1 but not 2: mex 2.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `3 3` / `0 1 2`
- Output: `3`
- Why: one window holding 0, 1 and 2. The mex is 3, the largest a window of 3 elements can have.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5, so there is always at least one window.
- 0 ≤ x_i ≤ 10^9.
- The mex is the smallest non-negative integer that does not appear; the statement's example: the mex of [3, 1, 4, 3, 0, 5] is 2.
- Input: n and k on the first line, then the n values. Output: n − k + 1 values.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Keeping track of which values are in the window is the easy part. The mex can jump up and down by a lot in one move, and finding it again quickly is the real problem. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes.
2. Write the slowest correct program and estimate its cost at n = 2 · 10^5, k = 10^5.
3. Answer this before coding anything fast: how large can the mex of k values be? Which values can you therefore ignore?
4. As the window slides, the set of *missing* small values changes by at most one element per removal and one per insertion. Find a structure that returns the smallest element of a changing set quickly.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A window has k elements, so it contains at most k different values. Can 0, 1, …, k all be present at once? What does that say about the largest possible answer, and about values larger than k?

> [!HINT] Hint 2: the kind of tool you need
> Only the values 0..k matter. Keep a count for each of them (an array of size k + 1), and keep the set of values in 0..k whose count is 0. The answer is the smallest element of that set, so you need a set that supports insert, delete and "smallest element".

> [!HINT] Hint 3: almost the whole plan
> Put 0..k in a `TreeSet` of missing values. When a value v ≤ k enters and its count goes from 0 to 1, remove v from the set; when one leaves and its count goes from 1 to 0, add it back. Ignore values above k entirely. After each full window, print `first()` of the set. The set is never empty, because k elements cannot cover k + 1 values.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `0 3 2 2 0 2` for Example 1 and `3` for Example 2
- [ ] It handles values up to 10^9 without allocating an array that large
- [ ] I can explain why my answer never exceeds k
- [ ] I know an input on which "move a pointer up and down" takes O(n · k) steps

## 3. Interview script: understand the problem (≈3 min)

Treat it as if an interviewer had posed it. The questions are about what the mex counts, the value range, and the output.

**Me:** For each window of k consecutive elements I print the smallest non-negative integer that isn't in it. So if a window has no 0, the answer is 0, whatever else it has?

**Interviewer:** Yes.

**Me:** And values can be 0 up to 10^9. Repeats are allowed, I assume, since nothing rules them out.

**Interviewer:** They are.

**Me:** Let me check the example: `1 2 1 0 5 1 1 0`, k = 3. `1 2 1`: no 0, mex 0. `2 1 0`: 0, 1, 2 are present, mex 3. `1 0 5`: 0 and 1, no 2: mex 2. `0 5 1`: also 2. `5 1 1`: no 0: 0. `1 1 0`: 0 and 1: 2. So `0 3 2 2 0 2`, which matches.

**Interviewer:** Good. Limits?

**Me:** n up to 2 · 10^5. Recomputing each window is about k work, so up to 10^10 at k = 10^5: too slow. But one thing helps a lot: a window has only k elements, so it can't contain all of 0, 1, …, k, which are k + 1 numbers. The mex is at most k. So any value above k can never matter, and I only need counts for 0..k, an array of size k + 1. No renaming needed.

**Interviewer:** Nice. Overflow?

**Me:** None: values fit in an `int`, and I never add them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Recomputing each window is up to about 10^10 steps: too slow. There is always at least one window. |
| 0 ≤ x_i ≤ 10^9 | Values cannot index an array directly, but only 0..k can affect a mex, so an array of k + 1 counts is enough. 0 is a valid value. |
| Time limit 1 s | Fast input reading and one buffered output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Values may repeat | Presence must be tracked with counts, not a yes/no flag, so that removing one copy does not hide another. |
| One line of n − k + 1 numbers | Collect the answers in a `StringBuilder` and print once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens wherever they are. |
| A trailing space is accepted | The official expected output ends with a space; I separate answers by single spaces. |

### Edge cases I will keep in mind

- The window has no 0: the answer is 0.
- The window holds exactly 0..k − 1: the answer is k, the maximum (Example 2).
- k = 1: the answer is 1 if the element is 0, else 0.
- Values above k, including 10^9: they never matter.
- All values equal to 0: every answer is 1.
- A small value leaves while another copy stays, or comes back in the same move.
- The mex falls sharply in one move (`0 1 0 5`, k = 2: from 2 to 1 when the 1 leaves).

## 4. Think out loud: from first idea to best solution

Each move adds one element and removes one. Presence is a count per value, as in [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]; the answer is the smallest value whose count is 0. The ladder: recompute each window; keep counts and walk a mex pointer up and down; keep the set of missing values in a `TreeSet`; notice that only values 0..k matter and drop the hash map; replace the `TreeSet` with a tree of 64-bit words.

### Alternative: recompute every window

This rung is O(n · k): measured 466 s at n = 2 · 10^5, k = 10^5, so it is not a numbered approach.

#### What I say out loud

> "For each window, put its values in a `HashSet`, then count up from 0 until I find a number that isn't in the set. That's the definition. The count-up stops by k at the latest, because k values can't cover 0..k. It's O(k) per window, so O(n · k) in total."

#### Intuition

The definition, turned into code. It is also where the key bound shows up: the count-up loop can never pass k, since a window of k elements cannot contain k + 1 different numbers.

#### Algorithm

1. For each start s from 0 to n − k: put a[s..s + k − 1] in a set; `mex = 0`; while the set contains `mex`, `mex++`; append `mex`.
2. Print the answers.

#### Why it is correct

- **Only valid answers:** the loop stops at a value missing from the set, and every smaller value was found in it, so the result is the smallest missing non-negative integer.
- **Termination:** the set holds at most k values, so among 0..k at least one is missing: the loop runs at most k + 1 times.

#### Dry run

Example 1: `1 2 1 0 5 1 1 0`, k = 3 (sets as printed by the code).

| start | Window | Set | Count-up | mex |
|---|---|---|---|---|
| 0 | 1 2 1 | [1, 2] | 0 is missing | 0 |
| 1 | 2 1 0 | [0, 1, 2] | 0, 1, 2 present; 3 missing | 3 |
| 2 | 1 0 5 | [0, 1, 5] | 0, 1 present; 2 missing | 2 |
| 3 | 0 5 1 | [0, 1, 5] | 2 missing | 2 |
| 4 | 5 1 1 | [1, 5] | 0 missing | 0 |
| 5 | 1 1 0 | [0, 1] | 2 missing | 2 |

Prints `0 3 2 2 0 2`.

#### Java code

```java title="Alternative: recompute every window (O(n · k), too slow for large k)"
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
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= n; start++) {
            out.append(mexByRecount(a, start, k)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** The smallest non-negative integer missing from a[start..start+k-1], from scratch. */
    static int mexByRecount(int[] a, int start, int k) {
        Set<Integer> present = new HashSet<>();
        for (int i = start; i < start + k; i++) present.add(a[i]);
        int mex = 0;
        while (present.contains(mex)) mex++;                 // at most k steps: k values fill 0..k-1
        return mex;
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

**O((n − k + 1) · k) expected**, n being the array length and k the window size: each of the n − k + 1 windows does k set insertions and at most k + 1 lookups, each O(1) on average assuming hash codes spread well. Near k = n/2 that is about 10^10 operations at n = 2 · 10^5. Measured (JDK 17 on an Apple Silicon Mac, whole program including JVM start-up, wall clock): 2.1 s at n = 2 · 10^5, k = 1,000, and 466 s at k = 10^5. That k = 10^5 run was a single run with made while three other programs ran at the same time, so it is a rough figure.

#### Space complexity

**O(k) expected** for one window's set, beyond the input array.

#### The bridge to the next approach

> "Neighbouring windows share k − 1 elements, so I'll slide counts instead: +1 for the element entering, −1 for the one leaving. A value is present when its count is positive. Now the mex: I keep it in a variable with the invariant 'every value below mex is present'. When a value below mex loses its last copy, the mex drops to that value. After each move, I climb: while mex is present, mex++. That looks cheap. Let me see if it really is."

### Alternative: slide counts and walk a mex pointer

This rung is fast on random inputs but O(n · k) on inputs built against it: measured 4.1 s at n = 2 · 10^5, k = 10^5 on such an input, so it is not a numbered approach.

#### What I say out loud

> "A `HashMap` of counts. A variable `mex` with the invariant: every value below `mex` is in the window. When a value leaves for good and it's below `mex`, it's now the smallest missing value, so `mex` becomes it. Then, after both updates, I climb while `mex` is present. Correct, and on random inputs the climbs are short. The worry is an input where `mex` keeps falling low and climbing high again."

#### Intuition

Removing a value can only open one hole, and if that hole is below the current mex it is the new mex. Adding values can only fill holes, so the mex can only go up from there, which the climb handles. The trouble is that the climb is not bounded by a constant: after a fall to a small value, the next move may refill it and send the climb all the way up again.

#### Algorithm

1. `count`: value → copies in the window. `mex = 0`.
2. For i from 0 to n − 1:
   1. Increment the count of a[i].
   2. If i ≥ k: decrement the count of `old = a[i − k]`; if it reached 0, remove the key, and if `old < mex`, set `mex = old`.
   3. `mex = climb(count, mex)`: while `mex` is a key, `mex++`.
   4. If i ≥ k − 1, append `mex`.

#### Why it is correct

**Invariant:** after step 2.3, every value below `mex` is in the window and `mex` is not, so `mex` is the mex.

- **After an addition:** values only become present, so every value below `mex` is still present.
- **After a removal:** if the value that disappeared is below `mex`, it is now missing and every value below it is still present, so it is the new mex candidate with the invariant's first half intact; if it is ≥ `mex`, nothing below `mex` changed.
- **The climb** restores the second half: it moves `mex` up past present values to the first missing one.

#### Dry run

Example 1, k = 3 (map and pointer as printed by the code; "before climb" is after the removal step).

| i | Enters | Leaves | count after | mex before climb | mex after climb |
|---|---|---|---|---|---|
| 2 | 1 | none | {1=2, 2=1} | 0 | 0 (0 missing) |
| 3 | 0 | 1 (one copy stays) | {0=1, 1=1, 2=1} | 0 | 3 (climbs past 0, 1, 2) |
| 4 | 5 | 2 (last copy, 2 < 3) | {0=1, 1=1, 5=1} | 2 | 2 |
| 5 | 1 | 1 | {0=1, 1=1, 5=1} | 2 | 2 |
| 6 | 1 | 0 (last copy, 0 < 2) | {1=2, 5=1} | 0 | 0 |
| 7 | 0 | 5 | {0=1, 1=2} | 0 | 2 (climbs past 0, 1) |

Prints `0 3 2 2 0 2`.

**The bad case.** Take k = 4 and the blocks `0 J 1 J` and `J 0 J 1` in turn, where J is a large value. The code's own trace on `0 9 1 9 9 0 9 1 0 9 1 9 9 0 9 1` shows the pointer at 2, falling to 0 (i = 4), climbing to 2 (i = 5), falling to 1 (i = 6), climbing to 2 (i = 7), and the same again at i = 12..15. With k = 2t the same blocks use the small values 0..t − 1, and the pointer falls to 0, 1, 2, … and climbs back to t each time: about k/4 steps per move on average over half of the moves. At n = 2 · 10^5 and k = 10^5 that is about 1.25 · 10^9 climbing steps (counted by a simulation of this loop).

#### Java code

```java title="Alternative: slide counts and walk a mex pointer (O(n · k) on bad inputs)"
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
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        Map<Integer, Integer> count = new HashMap<>(2 * k);  // value -> copies in the window
        int mex = 0;                                         // every value below mex is present
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            count.merge(a[i], 1, Integer::sum);              // a[i] enters
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                int c = count.get(old);
                if (c == 1) {
                    count.remove(old);
                    if (old < mex) mex = old;                // a hole opened below mex
                } else {
                    count.put(old, c - 1);
                }
            }
            mex = climb(count, mex);
            if (i >= k - 1) out.append(mex).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** Moves mex up past every value that is present: the first missing value at or above it. */
    static int climb(Map<Integer, Integer> count, int mex) {
        while (count.containsKey(mex)) mex++;
        return mex;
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

**O(n · k) expected in the worst case**: every climb step is a hash lookup, O(1) on average assuming hash codes spread well, and the adversarial input above forces about n · k / 16 of them. On random inputs the climbs are short and the whole program took 0.08–0.12 s at n = 2 · 10^5; on the adversarial input with k = 10^5 it took 4.1 s (JDK 17, whole program).

#### Space complexity

**O(k) expected**: at most k keys in the map.

#### The bridge to the next approach

> "The pointer forgets where the other holes are. When the mex falls to 0 and 0 comes back, it has to re-discover that 1..t − 1 are present, one lookup at a time. I'd rather keep the *missing* values themselves in a structure that hands me the smallest one. Which values could be the mex? Only 0..k. So I put 0..k in a `TreeSet` of missing values: a value leaves the set when its count goes 0 → 1 and comes back when it goes 1 → 0. The answer is `first()`, O(log k)."

### Approach 1: Hash map of counts and a TreeSet of missing values

#### What I say out loud

> "Counts in a `HashMap`. A `TreeSet` holds the values in 0..k that are currently missing; it starts as all of 0..k. When a value's count goes from 0 to 1, I remove it from the set; when it goes from 1 to 0, I add it back, but only if it is at most k. The mex is the set's first element. The set is never empty: k elements can't cover k + 1 values."

#### Intuition

The mex is "the smallest missing value". Keep the missing values, not the present ones, in a structure that knows its smallest element. Values above k are never the answer (the answer is at most k), so the set only needs to range over 0..k, which keeps it small and never empty.

#### Algorithm

1. `count`: value → copies. `missing` = {0, 1, …, k}.
2. For i from 0 to n − 1:
   1. `v = a[i]`; increment its count; if it became 1, remove v from `missing` (no effect if v > k).
   2. If i ≥ k: `old = a[i − k]`; decrement its count; if it became 0, remove the key, and if `old ≤ k`, add `old` to `missing`.
   3. If i ≥ k − 1, append `missing.first()`.

#### Why it is correct

**Invariant:** after step 2.2, `missing` is exactly the set of values in 0..k that do not occur in the window.

- A value's presence changes only when its count crosses 0, and those are exactly the moments the set is updated, for values in 0..k.
- **The answer:** the mex is at most k (a full window has k elements, which cannot include all k + 1 values 0..k), so the mex is in 0..k; it is the smallest value in 0..k missing from the window, which is `missing.first()`. The set is non-empty for the same reason.

#### Dry run

Example 1, k = 3. `missing` starts as [0, 1, 2, 3] (states as printed by the code).

| i | Enters | Leaves | count after | missing after | Printed |
|---|---|---|---|---|---|
| 0 | 1 | none | {1=1} | [0, 2, 3] | no |
| 1 | 2 | none | {1=1, 2=1} | [0, 3] | no |
| 2 | 1 | none | {1=2, 2=1} | [0, 3] | `0` |
| 3 | 0 | 1 (one copy stays) | {0=1, 1=1, 2=1} | [3] | `3` |
| 4 | 5 | 2 (last copy) | {0=1, 1=1, 5=1} | [2, 3] | `2` |
| 5 | 1 | 1 | {0=1, 1=1, 5=1} | [2, 3] | `2` |
| 6 | 1 | 0 (last copy) | {1=2, 5=1} | [0, 2, 3] | `0` |
| 7 | 0 | 5 (last copy, but 5 > 3: not added) | {0=1, 1=2} | [2, 3] | `2` |

Prints `0 3 2 2 0 2`.

#### Java code

```java title="Approach 1: hash map of counts and a TreeSet of missing values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        Map<Integer, Integer> count = new HashMap<>(2 * k);  // value -> copies in the window
        TreeSet<Integer> missing = new TreeSet<>();          // values in 0..k absent from the window
        for (int v = 0; v <= k; v++) missing.add(v);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int v = a[i];                                    // v enters
            if (count.merge(v, 1, Integer::sum) == 1) missing.remove(v);
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                int c = count.get(old);
                if (c == 1) {
                    count.remove(old);
                    if (old <= k) missing.add(old);          // only 0..k can ever be the mex
                } else {
                    count.put(old, c - 1);
                }
            }
            if (i >= k - 1) out.append(missing.first()).append(' ');
        }
        System.out.println(out.toString().trim());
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

**O(n log k) expected**: n iterations, each with O(1) expected hash map work (assuming hash codes spread well) and at most two `TreeSet` operations on at most k + 1 elements, O(log k) each; building the initial set is O(k log k). Measured: 0.11–0.16 s for the whole program at n = 2 · 10^5 (median of 3 runs, JDK 17), including the adversarial input above.

#### Space complexity

**O(k) expected**: at most k map entries and k + 1 set entries, all boxed.

#### The bridge to the next approach

> "The map still holds counts for values above k, which I never use. If I skip them entirely, the only counts I need are for 0..k, and an `int[k + 1]` holds them: no hashing, no boxing for the counts, and no expected-time caveat. The `TreeSet` stays."

### Approach 2: Count array over 0..k and a TreeSet of missing values (recommended)

#### What I say out loud

> "The mex of k values is at most k, so values above k can't matter: I skip them. For 0..k I keep an `int[k + 1]` of counts and a `TreeSet` of the values with count 0. A count going 0 → 1 removes the value from the set, 1 → 0 puts it back. The answer is `first()`."

#### Intuition

Two facts do all the work. First, the answer is at most k, so values above k are invisible: skipping them changes no answer, and the counts fit in a small array, with no hashing and no renaming. Second, the answer is the smallest missing value, so a set of missing values ordered by value has it at the front.

#### Algorithm

1. `count = new int[k + 1]`; `missing` = {0, 1, …, k}.
2. For i from 0 to n − 1:
   1. `v = a[i]`: if v ≤ k and `count[v]++ == 0`, remove v from `missing`.
   2. If i ≥ k: `old = a[i − k]`: if old ≤ k and `--count[old] == 0`, add old to `missing`.
   3. If i ≥ k − 1, append `missing.first()`.

#### Why it is correct

**Invariant:** after step 2.2, for every v in 0..k, `count[v]` is the number of copies of v in the window, and `missing` is exactly the set of v in 0..k with `count[v] == 0`.

- **Maintaining it:** values above k are not tracked, and nothing about 0..k depends on them. For v ≤ k, the count changes by one at a time and the set is updated exactly when the count crosses 0. A leaving value ≤ k entered k steps earlier, so its count is at least 1 before the decrement.
- **The answer:** a full window of k elements covers at most k of the k + 1 values 0..k, so `missing` is non-empty and the mex, being the smallest missing non-negative integer, is at most k. It is therefore the smallest element of `missing`.

**The 30-second version to say to the interviewer:**

> "k elements can't contain all of 0..k, so the mex is at most k and bigger values never matter. I keep counts for 0..k in an array, and a `TreeSet` of the values in 0..k that are currently missing. A value enters the set when its count drops to 0 and leaves it when its count rises from 0. The mex is the smallest element of the set. Each move is two O(log k) updates: O(n log k), deterministic."

#### Dry run

Example 1, k = 3. Counts for 0..3; `missing` starts as [0, 1, 2, 3] (states as printed by the code).

| i | Enters | Leaves | count[0..3] after | missing after | Printed | Why |
|---|---|---|---|---|---|---|
| 0 | 1 | none | [0, 1, 0, 0] | [0, 2, 3] | no | count[1] 0 → 1: 1 leaves the set |
| 1 | 2 | none | [0, 1, 1, 0] | [0, 3] | no | count[2] 0 → 1 |
| 2 | 1 | none | [0, 2, 1, 0] | [0, 3] | `0` | count[1] 1 → 2: no change |
| 3 | 0 | 1 | [1, 1, 1, 0] | [3] | `3` | 0 arrives; one 1 stays |
| 4 | 5 | 2 | [1, 1, 0, 0] | [2, 3] | `2` | 5 > 3 is skipped; count[2] 1 → 0 |
| 5 | 1 | 1 | [1, 1, 0, 0] | [2, 3] | `2` | count[1] 1 → 2 → 1 |
| 6 | 1 | 0 | [0, 2, 0, 0] | [0, 2, 3] | `0` | count[0] 1 → 0 |
| 7 | 0 | 5 | [1, 2, 0, 0] | [2, 3] | `2` | 0 returns; the leaving 5 is skipped |

Prints `0 3 2 2 0 2`.

#### Java code

```java title="Approach 2: count array over 0..k and a TreeSet of missing values (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // The mex of k values is at most k, so a value above k never matters: skip it.
        int[] count = new int[k + 1];                        // v -> copies in the window, for v <= k
        TreeSet<Integer> missing = new TreeSet<>();          // values in 0..k with count 0
        for (int v = 0; v <= k; v++) missing.add(v);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int v = a[i];                                    // v enters
            if (v <= k && count[v]++ == 0) missing.remove(v);
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                if (old <= k && --count[old] == 0) missing.add(old);
            }
            if (i >= k - 1) out.append(missing.first()).append(' ');
        }
        System.out.println(out.toString().trim());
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

**O(n log k) in the worst case** (plus O(k log k) to fill the set): each of the n iterations does O(1) array work and at most two `TreeSet` operations on at most k + 1 elements, each O(log k) (the `TreeSet` documentation guarantees log(n) time for add and remove; `first()` walks one root-to-leaf path of the red-black tree). Measured: 0.10–0.14 s for the whole program at n = 2 · 10^5 (random values in 0..k, values near 10^9, k = 1, 1,000, 10^5 and n, and the adversarial input above).

#### Space complexity

**O(k)**: the `int[k + 1]` of counts and a `TreeSet` of at most k + 1 boxed values.

#### The bridge to the next approach

> "The `TreeSet` is a general-purpose ordered set over a universe I know exactly: the integers 0..k. Over a small, known universe, a bit set is the natural set: bit v is 1 when v is missing. Finding the smallest 1 bit in one 64-bit word is one instruction, `Long.numberOfTrailingZeros`. To avoid scanning k/64 words, I add a summary level: one bit per word, set when that word is non-zero, and a summary of the summary, until one word remains. For k ≤ 2 · 10^5 that's three levels, so every operation touches at most three words."

### Approach 3: A three-level bit set of missing values

#### What I say out loud

> "Same counts. The set of missing values is a tree of 64-bit words: level 0 has one bit per value in 0..k, level 1 one bit per level-0 word that is non-zero, level 2 one bit per level-1 word. Setting a bit may make a word non-zero, so I set its bit one level up, and stop as soon as a word was already non-zero. Clearing may empty a word, so I clear its bit above, and stop when a word stays non-zero. To find the smallest missing value, I start at the single top word and follow the lowest set bit down: three `numberOfTrailingZeros` calls."

#### Intuition

A **bit set** stores a set of small integers as bits of `long` words: value v lives in word v / 64, at bit v % 64. `Long.numberOfTrailingZeros(w)` returns the position of the lowest 1 bit of w, so the smallest element of a single word is one call.

The summary levels turn "find the first non-zero word" into the same question one level up, on 64 times fewer words. Each level has the same shape, so insert, delete and find-first each touch one word per level: about log₆₄(k + 1) words, which is 3 for k ≤ 2 · 10^5 (64³ = 262,144).

#### Algorithm

1. `count = new int[k + 1]`. Build the levels: level 0 has ⌈(k + 1)/64⌉ words, each next level ⌈previous/64⌉ words, until a level has one word. Set every value 0..k as missing.
2. `set(v)`: at each level, word w = v / 64; remember whether it was zero; set bit v % 64; if it was not zero, stop (the levels above already show it); else continue with v = w at the next level.
3. `clear(v)`: at each level, word w = v / 64; clear bit v % 64; if the word is still non-zero, stop; else continue with v = w.
4. `first()`: v = 0; from the top level down: v = 64 · v + numberOfTrailingZeros(level[j][v]).
5. The slide is Approach 2's, with `clear(v)` for "remove from missing", `set(old)` for "add to missing" and `first()` for the answer.

#### Why it is correct

**Invariant:** bit v of level 0 is 1 exactly when v in 0..k is missing from the window; for every higher level j + 1, bit w of level j + 1 is 1 exactly when word w of level j is non-zero.

- **`set`** makes bit v 1. If its word was already non-zero, the upper levels already have the right bit, so stopping is safe. Otherwise the word became non-zero and the bit above must become 1: the same operation one level up.
- **`clear`** makes bit v 0. If the word is still non-zero, nothing above changes; if it became zero, the bit above must become 0: the same operation one level up.
- **`first`** starts at the top word, which is non-zero because at least one value is missing. At each level, its lowest set bit names the first non-zero word of the level below (by the invariant), and that word's lowest set bit is the smallest element in it. Level 0's lowest set bit in the first non-zero word is the smallest missing value.

#### Dry run

Example 1, k = 3: the universe 0..3 fits in one word, so there is one level, and `first()` is one `numberOfTrailingZeros`. The bits are shown with value 0 on the right, as printed by the code.

| i | Enters | Leaves | count[0..3] after | Level-0 word (bits 3..0) | first() | Printed |
|---|---|---|---|---|---|---|
| 0 | 1 | none | [0, 1, 0, 0] | 1101 | 0 | no |
| 1 | 2 | none | [0, 1, 1, 0] | 1001 | 0 | no |
| 2 | 1 | none | [0, 2, 1, 0] | 1001 | 0 | `0` |
| 3 | 0 | 1 | [1, 1, 1, 0] | 1000 | 3 | `3` |
| 4 | 5 | 2 | [1, 1, 0, 0] | 1100 | 2 | `2` |
| 5 | 1 | 1 | [1, 1, 0, 0] | 1100 | 2 | `2` |
| 6 | 1 | 0 | [0, 2, 0, 0] | 1101 | 0 | `0` |
| 7 | 0 | 5 | [1, 2, 0, 0] | 1100 | 2 | `2` |

Prints `0 3 2 2 0 2`. With k = 10^5 there would be three levels: 1,563 words, then 25, then 1; finding the mex reads one word per level.

#### Java code

```java title="Approach 3: count array and a three-level bit set of missing values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static long[][] level;   // level[0] has bit v set iff v is missing; level[j+1] bit w iff level[j][w] != 0

    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        int[] count = new int[k + 1];                        // v -> copies in the window, for v <= k
        buildMissingSet(k + 1);                              // 0..k all missing at the start
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int v = a[i];                                    // v enters
            if (v <= k && count[v]++ == 0) clear(v);
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                if (old <= k && --count[old] == 0) set(old);
            }
            if (i >= k - 1) out.append(first()).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** Levels of 64-bit words until one word covers everything; every bit 0..size-1 set. */
    static void buildMissingSet(int size) {
        int levels = 1;
        for (int s = size; s > 64; s = (s + 63) / 64) levels++;
        level = new long[levels][];
        int s = size;
        for (int j = 0; j < levels; j++) {
            level[j] = new long[(s + 63) / 64];
            s = (s + 63) / 64;
        }
        for (int v = 0; v < size; v++) set(v);
    }

    static void set(int v) {
        for (int j = 0; j < level.length; j++) {
            int w = v >>> 6;
            boolean wasEmpty = level[j][w] == 0;
            level[j][w] |= 1L << (v & 63);
            if (!wasEmpty) return;                           // the levels above already know
            v = w;
        }
    }

    static void clear(int v) {
        for (int j = 0; j < level.length; j++) {
            int w = v >>> 6;
            level[j][w] &= ~(1L << (v & 63));
            if (level[j][w] != 0) return;                    // the word is still non-empty
            v = w;
        }
    }

    /** The smallest set bit: follow the lowest non-empty word from the top level down. */
    static int first() {
        int v = 0;
        for (int j = level.length - 1; j >= 0; j--) {
            v = (v << 6) + Long.numberOfTrailingZeros(level[j][v]);
        }
        return v;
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

**O(n · log₆₄ k) in the worst case**, which is at most 3 word operations per update for k ≤ 2 · 10^5: each of the n iterations does at most one `clear`, one `set` and one `first`, each touching at most one word per level. Building the levels and marking 0..k missing is O(k) word operations (each `set` stops early once its word is non-zero). Measured: 0.08–0.10 s for the whole program at n = 2 · 10^5 on the same inputs as before, where reading the input is most of the time.

#### Space complexity

**O(k)**: the counts, plus about (k + 1)/64 words for level 0 and fewer above: about 25 KB at k = 2 · 10^5.

## 5. Comparison table

n is the array length and k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Recompute every window | O((n − k + 1) · k) | O((n − k + 1) · k) for well-spread hashes; 466 s at n = 2 · 10^5, k = 10^5 | O(k) |
| Alt. Counts and a walking pointer | O(n) on random inputs (observed, not proved) | O(n · k): about n · k / 16 steps on the blocks input; 4.1 s at k = 10^5 | O(k) |
| 1. Hash map + TreeSet of missing | O(n log k) | O(n log k) for the set; the map is expected O(1) per operation | O(k), boxed |
| 2. Count array + TreeSet of missing | O(n log k) | O(n log k) | O(k) |
| 3. Count array + three-level bit set | O(n) for k ≤ 2 · 10^5 (3 levels) | O(n log₆₄ k) | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Recompute | The definition; shows the mex ≤ k bound | Quadratic | Baseline and test reference |
| Alt. Walking pointer | Short, fast on typical inputs | Quadratic on built inputs | Never on a judge; good to recognise as a trap |
| 1. Hash map + TreeSet | Doesn't need the "values above k" insight for the counts | Expected bound; boxing | When you haven't noticed the bound yet |
| 2. Count array + TreeSet | Deterministic, short, standard library only | Boxed set entries, log k per update | The interview answer and a comfortable CSES submission |
| 3. Bit set | Fastest, a few words of memory, no objects | More code and bit manipulation to get right | When the set operations dominate, or with much larger n |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2. The insight that carries the problem is "the mex of k values is at most k", which makes values above k irrelevant and the counts an array. After that, a `TreeSet` of missing values is the shortest correct way to get the smallest one, with a worst-case bound, and it runs in 0.10–0.14 s at the largest size (measured, whole program).

**When another is better:** the bit set (Approach 3) does the same with no objects and three word operations per update; it is worth knowing and wins when the set operations dominate, but at n = 2 · 10^5 its whole-program time (0.08–0.10 s) is close to Approach 2's because reading input dominates. The walking pointer is the trap to name: correct, quick on random data, quadratic on the blocks input.

**Is it optimal?** Any correct program must read every value that could be at most k, which in the worst case is all of them: Ω(n). Approach 3 does O(1) word operations per element for this problem's limits, so it matches that bound up to the log₆₄ k ≤ 3 factor. Stop there.

## 7. Interview script: code it and test it

### What I say while coding

> "First the bound: mex ≤ k, so I allocate `count` of size k + 1 and skip any value above k, both when it enters and when it leaves."

> "The missing set starts with 0..k, all k + 1 of them. With only 0..k − 1, a window holding exactly 0..k − 1 would empty the set."

> "Add, then remove, then read `first()`, from i = k − 1."

### Testing out loud

**Example 1** is the dry run above: `0 3 2 2 0 2`.

**Example 2, the largest possible mex (`3 3` / `0 1 2`):** the set goes [1, 2, 3], [2, 3], [3]; the answer is 3 = k. This is why the set must include k.

**Values above k (`5 3` / `1000000000 0 1 1000000000 2`):** both 10^9s are skipped when they enter and when they leave. Windows `10^9 0 1` → 2, `0 1 10^9` → 2, `1 10^9 2` → the 0 has left, so 0.

**The mex falls (`4 2` / `0 1 0 5`):** `0 1` → 2; `1 0` → 2; at i = 3 the 1 leaves (count 1 → 0, back in the set) and 5 is skipped: `0 5` → 1. Output `2 2 1`.

**n = 1:** `1 1` / `0` gives 1; `1 1` / `5` gives 0, since 5 > k = 1 is skipped and the set stays [0, 1].

**k = 1 (`4 1` / `0 3 0 1`):** `1 0 1 0`: 1 when the element is 0, otherwise 0.

**Official tests:** every program on this page prints the official output on the one official CSES test stored with this site (n = 100, k = 5), on a real JVM. The tests for this page add n = 2 · 10^5 inputs (k = 1, 50, 1,000, n/2 and n; values near 10^9; a cyclic input whose windows each miss one value; the blocks input that defeats the walking pointer) and 2,000 random small inputs checked against a recount.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Definition of mex, 0 allowed, repeats, output |
| Key bound | 2 min | mex ≤ k, so only 0..k matter |
| Ladder | 5 min | Recompute → walking pointer and why it can be quadratic → TreeSet of missing values → count array → bit set |
| Code | 7 min | Counts, the set of missing values, the loop |
| Test | 5 min | Example 1, `0 1 2` with k = 3, values above k, the mex falling |

If stuck, ask "how big can the answer be?" before anything else. Once the answer is known to be at most k, the problem becomes "the smallest element of a set of at most k + 1 small integers, under insertions and deletions".

## 9. Interviewer challenges

### About the bound

#### Why is the mex of a window at most k?

**What they are testing:** the pigeonhole argument.

**How to reason:** count the values 0..k.

**What I say:** "0..k is k + 1 different values. The window has k elements, so at most k different values; at least one of 0..k is missing, and the mex is at most that value, so at most k. It equals k exactly when the window holds 0..k − 1, each once."

**Nuance:** this is what makes values above k irrelevant and lets the counts live in an array of k + 1 entries without renaming.

#### Why does the missing set start with k + 1 values and not k?

**What they are testing:** the boundary case of the bound.

**How to reason:** a window holding 0..k − 1.

**What I say:** "If the set covers only 0..k − 1, a window holding exactly 0..k − 1 empties it and `first()` throws. With k + 1 values it can never be empty. On Example 1 the window `2 1 0` is exactly that case, and the program with 0..k − 1 crashes there with `NoSuchElementException`."

**Nuance:** Example 2 (`0 1 2`, k = 3) is the smallest test that catches it.

### About the walking pointer

#### Your pointer version passed my random tests. Why not use it?

**What they are testing:** whether you can find the adversarial input for an amortised-looking loop.

**How to reason:** a climb is long when the mex falls to a small value and then that value comes back while everything above it is present.

**What I say:** "Each fall is free, but each climb walks over present values one by one, and nothing bounds the total. With k = 2t, the blocks `0 J 1 J … (t−1) J` and `J 0 J 1 … J (t−1)` in turn make the mex fall to 0, 1, 2, … and climb back to t after each: about n · k / 16 lookups, 1.25 · 10^9 at n = 2 · 10^5, k = 10^5. The program took 4.1 s on that input. The `TreeSet` remembers where all the holes are, so it never re-walks."

**Nuance:** a pointer *is* fine when values only get added (a growing prefix): the mex only rises, so the total climb is at most the final mex.

### About the structures

#### Why a bit set rather than a segment tree?

**What they are testing:** whether you can compare structures for "first missing value".

**How to reason:** both answer "leftmost position with count 0"; compare depth and constant factors.

**What I say:** "A min segment tree over counts 0..k works: descend to the leftmost leaf with count 0, O(log k), about 17 levels for k = 10^5. The 64-ary bit set has only 3 levels and each step is one word operation, so it does less work. Both are deterministic and both avoid the `TreeSet`'s objects."

**Nuance:** a square-root split (blocks of about √k values with a count of missing values per block) is another option, O(√k) per query, simpler but slower.

## 10. Follow-up questions the interviewer might ask

**"Arbitrary ranges [l, r] instead of a sliding window."**
Offline, sort queries by r and keep, for each value, its last position in a segment tree indexed by value; the mex of [l, r] is the smallest value whose last position is before l. O((n + q) log n).

**"Updates: a value of the array changes, and the window stays fixed."**
The same counts and missing set: the change is one removal and one addition if the position is inside the window. O(log k) each.

**"Report the k-th smallest missing value."**
In the bit set, keep a population count per word and per summary word and descend by counts; or use a Fenwick tree over 0..k with a binary-lifting search: O(log k) per query.

**"Values can be negative."**
The mex ignores negatives (it is the smallest *non-negative* missing integer), so skip them as you skip values above k.

**"Report the number of distinct values as well."**
The same counts with a number that changes when a count crosses zero: [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]] (there all values are tracked, so renaming is needed).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Tracking only values up to the current mex, or assuming the mex only grows.** It falls whenever a value below it loses its last copy.
- **Believing the walking pointer is amortised O(1).** Falls are free but climbs are not bounded; the blocks input makes it quadratic (section 9).
- **Forgetting that 0 is a valid value.** A window without 0 has mex 0, whatever else it contains.

### Implementation mistakes

> [!MISTAKE] Starting the missing set with 0..k − 1
> The set must hold all k + 1 values 0..k. With 0..k − 1, a window holding exactly 0..k − 1 empties it, and `first()` throws `NoSuchElementException`: Example 1 crashes at the window `2 1 0`, and so does `3 3` / `0 1 2` (both verified).

- **Indexing the count array by a value above k.** Without the `v <= k` test, Example 1 throws `ArrayIndexOutOfBoundsException: Index 5 out of bounds for length 4` (verified). Allocating counts up to 10^9 instead needs 4 GB.
- **Not lowering the walking pointer when a value below it disappears.** The pointer stays too high: Example 1 prints `0 3 3 3 3 3` instead of `0 3 2 2 0 2` (verified).
- **Applying the `v <= k` test on entry but not on exit**, or the reverse. Both sides must skip the same values, or counts go negative or out of range.
- **Reading with `Scanner` or printing each answer separately.** Both are much slower per item at 2 · 10^5 items than a `BufferedReader` and one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window with a frequency table, plus an ordered set of the values whose count is zero. Bound the answer first (here mex ≤ k), which shrinks the universe of values to track to 0..k.

**Signals in the problem statement:**

- "Smallest non-negative integer that does not appear": the answer lives in a small universe, 0..k.
- "Each window of k elements": slide with one +1 and one −1.
- Values up to 10^9, much larger than k: most of them cannot matter.

**Related problems in this list:**

- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the same counts; the answer is the number of non-zero counts.
- [[cses-sliding-window-mode|Sliding Window Mode]]: the same counts; the answer is the leftmost maximum count.
- [[nc-first-missing-positive|First Missing Positive]]: the mex idea on a whole array, with the same "the answer is at most n + 1" bound.
- [[cses-missing-number|Missing Number]]: exactly one value of 1..n is missing.
- [[cses-mex-grid-construction|MEX Grid Construction]]: the mex in a construction problem.

**Takeaway:** before choosing a structure, bound the answer. "The mex of k values is at most k" turns values up to 10^9 into an array of k + 1 counts, and the question becomes "the smallest element of a set of small integers under insertions and deletions".

## 13. 60-second revision card

**Key insight:** k elements cannot contain all of 0..k, so the mex is at most k and values above k never matter. Keep counts for 0..k and the set of values in 0..k with count 0; the mex is its smallest element.

**Invariant:** `missing` is exactly the set of values in 0..k absent from the window; it is never empty.

**Complexity:** O(n log k) time with a `TreeSet`, O(k) space; O(n log₆₄ k) with a three-level bit set.

**Code skeleton:**

```java title="Sliding Window Mex, count array and a TreeSet of missing values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // The mex of k values is at most k, so a value above k never matters: skip it.
        int[] count = new int[k + 1];                        // v -> copies in the window, for v <= k
        TreeSet<Integer> missing = new TreeSet<>();          // values in 0..k with count 0
        for (int v = 0; v <= k; v++) missing.add(v);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int v = a[i];                                    // v enters
            if (v <= k && count[v]++ == 0) missing.remove(v);
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                if (old <= k && --count[old] == 0) missing.add(old);
            }
            if (i >= k - 1) out.append(missing.first()).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- The missing set starts with 0..k, all k + 1 values.
- Skip values above k on entry and on exit.
- A walking pointer is quadratic on built inputs.

**What to say in one breath:** "The mex of k values is at most k, so I only track 0..k: an array of counts and a `TreeSet` of the values currently missing. A value leaves the set when its count rises from 0 and comes back when it falls to 0. The answer is the set's first element. Two O(log k) updates per move, O(n log k) in total, deterministic; a three-level bit set does the same in three word operations."
