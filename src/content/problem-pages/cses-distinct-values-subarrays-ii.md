---
problemId: cses-distinct-values-subarrays-ii
title: Distinct Values Subarrays II
source: cses
sourceUrl: https://cses.fi/problemset/task/2428
difficulty: medium
patterns: [sorting-searching, sliding-window, two-pointers, frequency-counting, hashing]
relatedLessons: [a2-sliding-window, a2-two-pointers, a2-frequency-counting, a2-hashing, a2-sorting-based, a3-binary-search, a14-brute-force-first, a1-java-syntax-competitive]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get an array of n integers and a number k. Count the subarrays that contain **at most k different values**. A subarray is a contiguous, non-empty run of elements `a[i..j]`; subarrays at different positions count separately even when they hold the same values. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `5 2` on the first line, `1 2 3 1 1` on the second
- Output: `10`
- Why: there are 15 subarrays. The ones with three different values are `1 2 3`, `1 2 3 1`, `1 2 3 1 1`, `2 3 1` and `2 3 1 1`: 5 of them. The other 10 have at most two.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `4 1` / `1 1 2 2`
- Output: `6`
- Why: with one value allowed, only runs of equal values count: three inside `1 1` (each 1 alone, and both) and three inside `2 2`.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Input: n and k on the first line, the n values on the second. Output: one integer.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The answer is a count of subarrays, and there can be very many of them. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes.
2. Write the slowest correct program, and estimate its cost at n = 2 · 10^5.
3. Find a faster program. Ask yourself: if a run of values is allowed, which shorter runs are also allowed?
4. Work out the largest possible answer and choose its type.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix the right end of a run. As you move its left end further left, can the number of different values go down? So which left ends are allowed?

> [!HINT] Hint 2: the kind of tool you need
> For each right end, the allowed left ends form one contiguous block that ends at the right end. Its left boundary only moves forward as the right end moves forward. Keep it with a second index, and keep a count of how many times each value occurs between the two indices.

> [!HINT] Hint 3: almost the whole plan
> Move the right end one step at a time and add its value to the counts; if that value's count went from 0 to 1, one more distinct value is inside. While there are more than k distinct values, remove the leftmost value (if its count drops to 0, one fewer distinct) and move the left end right. Then every left end from the left index to the right end is allowed: add `right − left + 1`. The values go up to 10^9, so either hash them or replace them by their rank in sorted order. The total needs a `long`.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 10 for the example and 6 for `4 1` / `1 1 2 2`
- [ ] For k = n = 2 · 10^5 it prints 20000100000
- [ ] I can say how many times each index enters and leaves my window
- [ ] I can say how I count occurrences of values up to 10^9, and what that costs

## 3. Interview script: understand the problem (≈2 min)

Treat it as if an interviewer had posed it. The questions are about what "distinct" counts, the size of the answer, and the value range.

**Me:** I count contiguous runs `a[i..j]` whose number of different values is at most k. "At most", so a run with fewer than k different values counts too?

**Interviewer:** Yes, at most k.

**Me:** And runs are identified by position: `1 1` at two different places counts twice?

**Interviewer:** Yes.

**Me:** Let me do the example by hand. `1 2 3 1 1`, k = 2. I'll go by right end. Ending at position 1: `1`, one run. Ending at 2: `2`, `1 2`: two. Ending at 3: `3`, `2 3` are fine, `1 2 3` has three values: two. Ending at 4: `1`, `3 1`; `2 3 1` has three: two. Ending at 5: `1`, `1 1`, `3 1 1`; `2 3 1 1` has three: three. 1 + 2 + 2 + 2 + 3 = 10.

**Interviewer:** Right.

**Me:** I notice something: for each right end, the allowed runs were the shortest ones, up to some length. Adding elements on the left can only add values, never remove them. So the allowed starts are a block ending at the right end. That's a window. Limits?

**Interviewer:** n up to 2 · 10^5, values up to 10^9, 1 ≤ k ≤ n.

**Me:** Then with k = n every run counts: n(n + 1)/2 ≈ 2 · 10^10, past the `int` range, so the answer is a `long`. Values up to 10^9 can't index an array directly, so I'll need either a hash map or to replace each value by its rank. And I'll read with a `BufferedReader`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | All n(n + 1)/2 ≈ 2 · 10^10 subarrays one by one is far too slow; O(n) or O(n log n) is needed. |
| 1 ≤ k ≤ n | k = n allows every subarray: the answer reaches n(n + 1)/2 = 20,000,100,000 > 2^31 − 1, so `long`. k ≥ 1, so every single element always counts. |
| 1 ≤ x_i ≤ 10^9 | Too large to index a counting array directly: hash the values, or compress them to ranks 0..m − 1 first. |
| Time limit 1 s | Fast input; one number of output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "At most k", not "exactly k" | Allowed starts for a right end form one block, so a single window suffices. "Exactly k" would be the difference of two such counts (section 10). |
| Subarrays are identified by positions | Each allowed (start, end) pair counts once; no deduplication of equal runs. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tokens may be split over lines differently from the statement | My reader takes tokens wherever they are. |
| Only equality of values matters, not their size | So replacing each value by its rank in sorted order changes nothing, which is what makes compression valid. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- k = n (or k at least the number of different values): every subarray counts, n(n + 1)/2.
- k = 1: only runs of equal values count; all values different gives exactly n.
- All values equal: every subarray has one value, so n(n + 1)/2 for any k.
- Values at the limits, 1 and 10^9: compression or hashing must treat them like any others.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the array length, **k** the allowed number of different values, **m** the number of different values in the whole array (m ≤ n), and **D(i, j)** the number of different values in `a[i..j]`. The ladder: count every subarray from scratch; grow from each start and stop at the first value too many; turn that into a window whose left end only moves forward, with counts in a hash map; then replace the hash map with an array by compressing the values.

### Alternative: every subarray, distinct values counted from scratch

This rung is O(n³). It cannot finish at n = 2 · 10^5, so it is not a numbered approach.

#### What I say out loud

> "Every start i, every end j, put `a[i..j]` into a fresh hash set, and count the subarray if the set has at most k elements. Correct by inspection, since it checks every subarray, but it's n³/6 insertions."

#### Intuition

There are n(n + 1)/2 subarrays, and a set built from one of them has exactly its distinct values. Nothing to prove.

#### Algorithm

1. `count = 0`.
2. For i from 0 to n − 1, for j from i to n − 1: build a set of `a[i..j]`; if its size is at most k, `count++`.
3. Print `count`.

#### Why it is correct

- **Only valid subarrays are counted:** a set holds each value once, so its size is D(i, j), and the subarray is counted only when that is at most k.
- **None is missed or counted twice:** every pair i ≤ j is visited exactly once.

#### Dry run

Example 1: `1 2 3 1 1`, k = 2. One row per start; D(i, j) for each end, "ok" when at most 2.

| i | D(i, j) for j = i, i + 1, … | Counted | count after |
|---|---|---|---|
| 0 | 1 ok, 2 ok, 3, 3, 3 | 2 | 2 |
| 1 | 1 ok, 2 ok, 3, 3 | 2 | 4 |
| 2 | 1 ok, 2 ok, 2 ok | 3 | 7 |
| 3 | 1 ok, 1 ok | 2 | 9 |
| 4 | 1 ok | 1 | 10 |

Prints 10.

#### Java code

```java title="Alternative: every subarray, a fresh set each time (O(n³), too slow at n = 2 · 10^5)"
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
        System.out.println(countFromScratch(a, k));
    }

    /** Number of subarrays a[i..j] with at most k distinct values, each checked with its own set. */
    static long countFromScratch(int[] a, int k) {
        long count = 0;                                          // up to n(n+1)/2 = 2 * 10^10: a long
        for (int i = 0; i < a.length; i++) {
            for (int j = i; j < a.length; j++) {
                Set<Integer> distinct = new HashSet<>();
                for (int t = i; t <= j; t++) {
                    distinct.add(a[t]);
                }
                if (distinct.size() <= k) {
                    count++;
                }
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

**O(n³) expected**, assuming the hash codes spread well: about n³/6 set insertions at O(1) each on average. At n = 2 · 10^5 that is about 1.3 · 10^15: hopeless. Measured 0.35 s for the whole program at n = 500 and 15 s at n = 2,000, both with k = n (wall clock, OpenJDK 17).

#### Space complexity

**O(n) expected** for one set at a time, which can hold up to n values.

#### The bridge to the next approach

> "The set for `a[i..j+1]` is the set for `a[i..j]` plus one value, so rebuilding it is waste: I can grow one set per start. And once a start's set has more than k values, extending further only adds values, so every longer subarray from that start fails too. I can stop there."

### Alternative: grow from each start, stop at the first value too many

This rung is O(n²) when k is large (with k = n it never stops early), about 2 · 10^10 steps at n = 2 · 10^5, so it is not a numbered approach.

#### What I say out loud

> "For each start i, extend the end one step at a time, adding each value to one growing set. The number of distinct values only goes up as the subarray grows, so the moment it exceeds k, every longer subarray from i fails too. If the first failing end is j, the ends i through j − 1 work: that's j − i subarrays from this start."

#### Intuition

D(i, j) never decreases as j grows, because extending a subarray adds values and removes none. This is called **monotonicity**: once the condition fails it stays failed. So the good ends for a start i form a block `i, i+1, …, R(i) − 1`, and counting them is one subtraction once R(i) is found.

#### Algorithm

1. `count = 0`.
2. For each start i: an empty set; `j = i`. While `j < n`: add `a[j]` to the set; if its size exceeds k, stop; else `j++`. Then `count += j − i`.
3. Print `count`.

#### Why it is correct

- **The good ends are a block:** if D(i, j) > k then D(i, j') ≥ D(i, j) > k for every j' > j, since `a[i..j']` contains `a[i..j]`. So the ends that work are exactly i, …, j − 1, where j is the first end that fails (or n if none fails).
- **The loop finds that j:** it stops at the first end whose value pushes the set above k, or at n.
- **Each subarray is counted once:** it is counted only from its own start.

#### Dry run

Example 1: `1 2 3 1 1`, k = 2.

| Start i | Set when the loop stops | First failing end j | Adds j − i | count |
|---|---|---|---|---|
| 0 | {1, 2, 3}: too many at j = 2 | 2 | 2 | 2 |
| 1 | {1, 2, 3}: too many at j = 3 | 3 | 2 | 4 |
| 2 | {1, 3}: reached the end | 5 | 3 | 7 |
| 3 | {1}: reached the end | 5 | 2 | 9 |
| 4 | {1}: reached the end | 5 | 1 | 10 |

Prints 10.

#### Java code

```java title="Alternative: grow from each start (O(n²), too slow at n = 2 · 10^5)"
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
        System.out.println(countPerStart(a, k));
    }

    /** For each start, extend until the (k+1)-th distinct value; the ends before it all work. */
    static long countPerStart(int[] a, int k) {
        long count = 0;
        for (int i = 0; i < a.length; i++) {
            Set<Integer> distinct = new HashSet<>();
            int j = i;
            while (j < a.length) {
                distinct.add(a[j]);
                if (distinct.size() > k) {
                    break;                                       // a[i..j] and every longer one fail
                }
                j++;
            }
            count += j - i;                                      // ends i..j-1 all work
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

**O(n²) expected in the worst case**, assuming the hash codes spread well. Each start costs as many set insertions as the length of its good block plus one, so the total is about the answer plus n. That is small when k is small and the values vary, but with k = n (or all values equal) every start runs to the end: n(n + 1)/2 ≈ 2 · 10^10 insertions. Measured 2.8 s for the whole program at n = 20,000 with k = n, and at n = 2 · 10^5 with k = n it had not finished after 500 s, when it was stopped (wall clock, OpenJDK 17).

#### Space complexity

**O(min(n, k + 1)) expected** for the set, which stops growing one past k.

#### The bridge to the next approach

> "Look at the stopping points in the dry run: 2, 3, 5, 5, 5. They never go backwards. That's not luck: if `a[i..j−1]` has at most k values, then the shorter `a[i+1..j−1]` does too, so the next start can begin where this one stopped. If the end only moves forward, I shouldn't restart it at every start. I keep one window, move its right end forward, and move its left end forward only when the window has too many values. To know when a value leaves the window entirely, I need how many times each value occurs inside it, not just whether it does: a map from value to count."

### Approach 1: Sliding window with a hash map of counts

#### What I say out loud

> "Two indices, left and right, and a hash map from value to how many times it occurs in `a[left..right]`, plus the number of distinct values inside. I move right forward and add its value: if its count goes from 0 to 1, distinct goes up. While distinct is above k, I remove `a[left]` and move left forward: if its count drops to 0, distinct goes down. Then every start from left to right works with this right end, so I add `right − left + 1`. Both pointers only move forward: O(n) expected."

#### Intuition

The previous rung counted by start; this one counts by end, which is the same total. For a right end r, the allowed starts are a block `L(r), …, r`, because cutting elements off the left can only remove values. And L(r) never moves backwards, because a window that is too varied stays too varied when it grows on the right. So one left index, moved only forward, tracks L(r) for every r. This is the counting form of the [[a2-sliding-window|sliding window]]: each step adds the number of good windows ending here, not just one.

```text
values   1   2   3   1   1        k = 2
             L       r            window 2 3 1 has 3 values: too many
                 L   r            drop the 2: window 3 1, two values
                                  starts L..r = 2 of them: add 2
```

The counts make removal possible. A set cannot say whether removing one 1 removes the last 1; a [[a2-frequency-counting|frequency count]] can.

#### Algorithm

1. `freq = empty map`, `distinct = 0`, `left = 0`, `count = 0` (a `long`).
2. For each `right` from 0 to n − 1:
   1. `freq[a[right]]++`; if it became 1, `distinct++`.
   2. While `distinct > k`: `freq[a[left]]--`; if it became 0, remove the key and `distinct--`; `left++`.
   3. `count += right − left + 1`.
3. Print `count`.

#### Why it is correct

**The window shape.** D(l, r) does not increase when l moves right (fewer elements) and does not decrease when r moves right (more elements). So for a fixed r, the allowed starts are a block ending at r, `L(r), …, r` (never empty: one element has one value and k ≥ 1). And L(r + 1) ≥ L(r): if D(l, r) > k then D(l, r + 1) ≥ D(l, r) > k.

**Invariant: after step 2 at right end r, `freq` holds the count of each value in `a[left..right]`, `distinct` is D(left, r) ≤ k, and every start before `left` has D(start, r) > k.**

- **The counts stay exact:** each step adds exactly the element that enters and subtracts exactly the element that leaves, and `distinct` changes exactly when a count crosses between 0 and 1.
- **Dropped starts stay bad:** a start dropped at an earlier right end had too many values then, and by monotonicity still does now.
- **The loop stops at L(r):** it stops at the first start where the window has at most k values, and by the block shape every later start up to r is also allowed. It can never pass `right`, since a single element has one value.
- **Counting:** the allowed starts for r are exactly `left, …, right`, so adding `right − left + 1` counts every subarray ending at r once. Summing over all r counts every subarray once, by its last element.

#### Dry run

Example 1: `1 2 3 1 1`, k = 2.

| right | a[right] | Dropped while distinct > 2 | left | distinct | freq after | adds | count |
|---|---|---|---|---|---|---|---|
| 0 | 1 | – | 0 | 1 | {1: 1} | 1 | 1 |
| 1 | 2 | – | 0 | 2 | {1: 1, 2: 1} | 2 | 3 |
| 2 | 3 | a[0] = 1 (count 0: distinct 2) | 1 | 2 | {2: 1, 3: 1} | 2 | 5 |
| 3 | 1 | a[1] = 2 (count 0: distinct 2) | 2 | 2 | {1: 1, 3: 1} | 2 | 7 |
| 4 | 1 | – | 2 | 2 | {1: 2, 3: 1} | 3 | 10 |

Prints 10. At right = 4 the 1 is already inside, so its count goes from 1 to 2 and `distinct` does not change.

#### Java code

```java title="Approach 1: sliding window with a HashMap of counts"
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

        Map<Integer, Integer> freq = new HashMap<>();            // value -> occurrences in a[left..right]
        int distinct = 0;                                        // number of keys in freq
        int left = 0;
        long count = 0;                                          // up to n(n+1)/2 = 2 * 10^10: a long
        for (int right = 0; right < n; right++) {
            if (freq.merge(a[right], 1, Integer::sum) == 1) {
                distinct++;                                      // a value new to the window
            }
            while (distinct > k) {
                int c = freq.merge(a[left], -1, Integer::sum);
                if (c == 0) {
                    freq.remove(a[left]);
                    distinct--;                                  // its last copy left the window
                }
                left++;
            }
            count += right - left + 1;                           // starts left..right all work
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

**O(n) expected**, assuming the hash codes of the `Integer` keys spread well over the buckets. `right` takes n values; `left` only increases and never passes `right`, so the `while` body runs at most n times over the whole program. That is at most 2n map updates at O(1) each on average. If many keys shared a bucket, current Java `HashMap` implementations turn the bucket into a balanced tree, about O(log n) per operation for comparable keys such as `Integer`; that is implementation behaviour, not an API guarantee. Measured about 0.13 s for the whole program at n = 2 · 10^5, both with k = n and with random values (best of 3, wall clock including JVM start-up, OpenJDK 17).

#### Space complexity

**O(min(n, k + 1)) expected**: the map holds the values of the window, at most k + 1 different ones at any moment, each a node with a boxed key and count.

#### The bridge to the next approach

> "The algorithm is done; what's left is the counting structure. A hash map boxes every value and has only an expected bound. Only equality matters here, so I can rename the values: sort a copy, drop duplicates, and replace each value by its position in that sorted list. Then the values are 0..m − 1 and a plain `int[]` of counts replaces the map. That costs one sort, O(n log n), but it's deterministic and every update is an array access."

### Approach 2: Compress the values, then the window with an array of counts (recommended)

#### What I say out loud

> "First I compress: copy the array, sort it, keep one copy of each value, and replace every value by its index in that sorted list, found by binary search. Equal values get equal indices and different values different ones, which is all the window looks at. Then the same window as before, with `int[] cnt` of size m instead of the map. O(n log n) for the compression, O(n) for the window, all on primitive arrays."

#### Intuition

The window only ever asks "is this the same value as that one?". Any renaming that keeps equal values equal and different values different gives the same answer. Ranking the values in sorted order, called **coordinate compression**, is such a renaming, and it turns values up to 10^9 into indices below n, small enough for an array. A [[a3-binary-search|binary search]] in the sorted list of distinct values finds each rank.

```text
values        1000000000   7   7   42
sorted, unique         [7, 42, 1000000000]
ranks                2      0   0   1
```

#### Algorithm

1. `sorted = copy of a`; sort it; keep one copy of each value: `sorted[0..m−1]`.
2. For each i, `id[i] = binarySearch(sorted, 0, m, a[i])`.
3. Run Approach 1 with `cnt = new int[m]` in place of the map: `if (cnt[id[right]]++ == 0) distinct++`; while `distinct > k`: `if (--cnt[id[left]] == 0) distinct--`, `left++`; `count += right − left + 1`.
4. Print `count`.

#### Why it is correct

- **The renaming is faithful:** `sorted[0..m−1]` is strictly increasing, so each value occurs there once and the binary search finds its unique index. Two equal values get the same index; two different values get different ones. So D(l, r) computed on `id` equals D(l, r) on `a`, for every subarray.
- **The window is unchanged:** it is Approach 1 with `cnt[v]` standing for `freq[v]` (a count of 0 means "not in the map"), so the same invariant and the same counting argument apply.

#### Dry run

Example 1: `1 2 3 1 1`, k = 2. Sorted unique values `[1, 2, 3]`, so `id = [0, 1, 2, 0, 0]`.

| right | id[right] | Dropped while distinct > 2 | left | distinct | cnt after | adds | count |
|---|---|---|---|---|---|---|---|
| 0 | 0 | – | 0 | 1 | [1, 0, 0] | 1 | 1 |
| 1 | 1 | – | 0 | 2 | [1, 1, 0] | 2 | 3 |
| 2 | 2 | id 0 (count 0: distinct 2) | 1 | 2 | [0, 1, 1] | 2 | 5 |
| 3 | 0 | id 1 (count 0: distinct 2) | 2 | 2 | [1, 0, 1] | 2 | 7 |
| 4 | 0 | – | 2 | 2 | [2, 0, 1] | 3 | 10 |

Prints 10, with the same window positions as Approach 1.

#### Java code

```java title="Approach 2: coordinate compression + array of counts (recommended)"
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
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // Coordinate compression: replace each value by its rank among the distinct values.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[m++] = sorted[i];                         // sorted[0..m-1]: distinct, increasing
            }
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);

        int[] cnt = new int[m];                                  // occurrences of each rank in the window
        int distinct = 0;
        int left = 0;
        long count = 0;                                          // up to n(n+1)/2 = 2 * 10^10: a long
        for (int right = 0; right < n; right++) {
            if (cnt[id[right]]++ == 0) {
                distinct++;                                      // a value new to the window
            }
            while (distinct > k) {
                if (--cnt[id[left]] == 0) {
                    distinct--;                                  // its last copy left the window
                }
                left++;
            }
            count += right - left + 1;                           // starts left..right all work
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

**O(n log n) in the worst case**: the sort, then n binary searches over at most n values, then the O(n) window (at most 2n pointer moves, each O(1)). For `Arrays.sort(int[])` the JDK documentation's implementation note (Java 17) describes a dual-pivot quicksort that "offers O(n log(n)) performance on all data sets"; that describes the implementation, not a contract. Measured 0.12 to 0.20 s for the whole program at n = 2 · 10^5 (best of 3, wall clock including JVM start-up, OpenJDK 17). At this size it is no faster than the hash map in this measurement; both are dominated by JVM start-up and reading the input.

#### Space complexity

**O(n)**: the sorted copy, the `id` array and `cnt` (size m ≤ n), all primitive `int[]`, about 12 bytes per element.

## 5. Comparison table

n is the array length, k the allowed number of distinct values, m the number of distinct values in the array.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every subarray, fresh set | O(n³), if hash codes spread well | O(n³) with current Java tree buckets, worse with plain chaining | O(n) |
| Alt. Grow from each start | O(answer + n), which is O(n²) for large k | O(n²) expected when k = n | O(min(n, k + 1)) |
| 1. Window + `HashMap` | O(n), if hash codes spread well | About O(n log n) with current Java tree buckets for `Integer` keys (not an API guarantee) | O(min(n, k + 1)), boxed entries |
| 2. Compression + window + `int[]` | O(n log n) | O(n log n) per the JDK implementation note | O(n) primitive arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Fresh set | Nothing to get wrong | Cubic | Only as the baseline |
| Alt. Grow from each start | Introduces the monotonicity that the window uses | Quadratic when k is large | As the step that reveals the window |
| 1. `HashMap` window | O(n) expected, one pass, works on a stream of values | Boxing; expected bound only | Interviews, where it is the expected answer; streaming input |
| 2. Compressed window | Deterministic bound, primitive arrays, no boxing | Needs all values up front; a sort and a few more lines | The CSES submission; any judge with possibly adversarial tests |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2 for the CSES submission, explained as Approach 1 plus compression. In an interview, present Approach 1 first: the window is the idea being tested, and the map is the shortest way to count values. Then say that the counting structure can be an array after compressing the values, which removes boxing and the hashing assumption at the cost of one sort.

**When another is better:** if the values arrive one at a time (a stream) or the array cannot be sorted first, Approach 1 is the one that works. If the values were already small (say at most 10^6), skip the compression and index `cnt` by the value directly: O(n) worst case.

**Is it optimal?** In the worst case a correct algorithm must read essentially every value, since any unread value could change how many different values some subarray has, so there is an Ω(n) worst-case lower bound. Approach 1 meets it in expectation, and Approach 2 is within a log factor with a deterministic bound. Both run far under the limit at n = 2 · 10^5; stop there.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` is a `long`: with k = n every one of the n(n + 1)/2 ≈ 2 · 10^10 subarrays counts."

> "I update `distinct` only when a count crosses between 0 and 1. That's why I need counts, not a set."

> "`while (distinct > k)`, not `if`: removing the leftmost element might not remove its value, if another copy is still inside."

> "After shrinking, every start from `left` to `right` works, so I add `right − left + 1`, including the single element."

### Testing out loud

**Example 1** (the dry runs above): 10.

**`4 1` / `1 1 2 2`:** right 0: +1. Right 1: +2 (window `1 1`). Right 2: the 2 makes two values; drop a[0], still two values (a 1 remains); drop a[1], now one: left = 2, +1. Right 3: +2. Total 6. The second drop is what the `while` is for.

**n = 1:** one element, one value: prints 1.

**k = n:** the window never shrinks; it adds 1 + 2 + … + n = n(n + 1)/2. For n = 2 · 10^5 that is 20000100000.

**k = 1, all values different:** every new value pushes the window to two values and the previous one is dropped: +1 per step, n in total.

**All values equal:** one value whatever the window, so n(n + 1)/2 for any k.

**Official tests:** every program on this page gives the official output on the 2 CSES tests stored with this site (n ≤ 100), checked on a real JVM. The page's tests add n = 2 · 10^5 inputs for the fast approaches: k = n, k = 1, all values equal, values at 1 and 10^9, and random values checked against an independent reference; small random inputs are checked against a brute force.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | "At most", positions count separately, the answer's size, the value range |
| Ladder | 4 min | Fresh set → grow per start → window with counts → compression, with costs |
| Choose | 1 min | Window with a map, then say how compression replaces it |
| Code | 5 min | The window, the 0 ↔ 1 crossings, `right − left + 1` |
| Test | 3 min | Example, `1 1 2 2` with k = 1, k = n and the `long` |

If stuck, fix a right end, write D(start, right) for every start, and ask in which direction it changes.

## 9. Interviewer challenges

### About correctness

#### Why do you add `right − left + 1` and not 1?

**What they are testing:** whether you understand what the window represents in a counting problem.

**How to reason:** which subarrays end at `right` and are allowed?

**What I say:** "The window `a[left..right]` is the longest allowed subarray ending at `right`. Every shorter one ending there is a sub-run of it, so it has at most as many values. That's `right − left + 1` subarrays, one per start, and each subarray is counted exactly once, at its last element."

**Nuance:** in [[cses-subarray-sums-i|Subarray Sums I]] the same window adds at most 1 per step, because there the condition is "equal to x", which only one start can meet; here it is "at most k", which a whole block of starts meets.

#### Why do you need counts? A set of the values in the window would be smaller.

**What they are testing:** what removal requires.

**How to reason:** when the left element leaves, is its value still in the window?

**What I say:** "A set can't answer that: the window `1 3 1` minus its first 1 still contains a 1. The count tells me whether this was the last copy, which is exactly when `distinct` goes down."

**Nuance:** an alternative is to remember, for each value, its last position in the window; counts are simpler.

### About complexity

#### There's a `while` inside a `for`. Why is it linear?

**What they are testing:** amortized analysis.

**How to reason:** count the total moves of `left`.

**What I say:** "`left` only increases and never passes `right`, so over the whole run the `while` body executes at most n times. With n steps of `right`, that's at most 2n updates of the counts."

**Nuance:** this is O(n) expected with the hash map and O(n) worst case for the window itself in the array version, where the sort before it is the O(n log n) part.

#### Why compress instead of using the `HashMap`?

**What they are testing:** awareness of hashing assumptions and Java's boxing costs.

**How to reason:** what does each structure assume, and what does it cost per operation?

**What I say:** "The `HashMap` is O(1) per operation only on average, assuming hash codes spread well, and `Integer`'s hash code is the value itself, so inputs can be built to collide; current Java falls back to tree buckets, so it degrades to about log n rather than n, but that's implementation behaviour. It also boxes every value. Compression costs one sort and makes every update a plain array access, with a guaranteed bound."

**Nuance:** at n = 2 · 10^5 both are fast (measured locally: 0.12 to 0.20 s for the compressed version and about 0.13 s for the hash map, whole program, best of 3). The difference matters more on judges known for anti-hash tests, and when the window runs many times.

## 10. Follow-up questions the interviewer might ask

**"Count subarrays with exactly k distinct values."**
Exactly k = (at most k) − (at most k − 1). Run the window twice: O(n) expected with a map, O(n log n) with compression. Counting "exactly" directly with one window does not work, because the allowed starts for "exactly k" are not a block ending at the right end.

**"Find the longest subarray with at most k distinct values."**
The same window; record `right − left + 1` as a maximum instead of adding it. With k = 2 this is LeetCode's "Fruit Into Baskets"; with the condition "all values distinct" it is [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]].

**"Count subarrays whose values are all distinct."**
The window shrinks while the new value's count is above 1: that is [[cses-distinct-values-subarrays|Distinct Values Subarrays]], solved the same way, with the same `right − left + 1` count.

**"Report the number of distinct values in every window of fixed length k."**
A fixed-size window with the same counts: [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]. O(n log n) with compression.

**"Answer many queries: how many distinct values in a[l..r]?"**
The window no longer applies, since queries jump around. Sort the queries by right end and use a Fenwick tree over last occurrences: [[cses-distinct-values-queries|Distinct Values Queries]], O((n + q) log n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting one subarray per step.** Adding 1 instead of `right − left + 1` counts only the longest allowed subarray at each end: the example prints 5 instead of 10 (verified).
- **Trying to count "exactly k" with one window.** The allowed starts are not a block; use the difference of two "at most" counts.
- **Assuming the answer fits in an `int`.** With k = n it is n(n + 1)/2.

### Implementation mistakes

> [!MISTAKE] An `int` answer
> With n = k = 2 · 10^5 the answer is 20,000,100,000, about 9 times `Integer.MAX_VALUE`. An `int` count wraps around and prints −1474736480 (verified). Keep `count` in a `long`.

- **`if (distinct > k)` instead of `while`.** One removal may not remove a value, if another copy is still in the window: `4 1` / `1 1 2 2` prints 7 instead of 6 (verified).
- **Adding `right − left` instead of `right − left + 1`.** Forgets the subarray that starts at `left`: the example prints 5 instead of 10 (verified), the same as counting one per step here by coincidence.
- **Using `freq.size()` as the number of distinct values without removing keys whose count dropped to 0.** Keys whose count reached 0 stay in the map, so its size never goes down, and the `while` keeps moving `left` until it runs off the end of the array: the example throws `ArrayIndexOutOfBoundsException` (verified). Remove the key when its count reaches 0, or keep a separate `distinct` counter as the code does.
- **Compressing without removing duplicates and then binary-searching.** `Arrays.binarySearch` on a range with repeats can return the index of any of the equal copies, so equal values may get different ids. Deduplicate first, as the code does.

## 12. Pattern recognition

**The pattern:** a counting sliding window. The condition ("at most k distinct values") is monotone: if a window satisfies it, so does every window inside it. So for each right end, the good starts form a block, its left boundary only moves forward, and each step adds the size of that block.

**Signals in the problem statement:**

- "Number of subarrays" with a condition that stays true when the subarray shrinks.
- "At most k" of something: distinct values, odd numbers, a sum bound with positive values.
- Values too large to index directly: compress them or hash them.

**Related problems in this list:**

- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: the same counting window with "all values distinct".
- [[cses-subarray-sums-i|Subarray Sums I]]: a window over positive values that counts exact sums.
- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the same counts over windows of fixed length.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the window maximising a length instead of counting.
- [[cses-playlist|Playlist]]: the longest run of distinct values, the same window again.

**Takeaway:** when a condition survives shrinking a subarray, count subarrays with a window that adds `right − left + 1` per step, and keep counts of values to know when one really leaves the window. For large values, compress them into an array instead of hashing.

## 13. 60-second revision card

**Key insight:** fewer elements never means more distinct values, so for each right end the allowed starts are a block `left..right`, and `left` only moves forward.

**Invariant:** after shrinking, the window `a[left..right]` has at most k distinct values, every start before `left` has more than k, and `cnt` holds the exact counts of the window.

**Complexity:** O(n log n) time with compression (the window itself is O(n)), O(n) space. With a `HashMap`, O(n) expected.

**Code skeleton:**

```java title="Distinct Values Subarrays II, compressed counting window"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        int[] a = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) a[i] = Integer.parseInt(st.nextToken());
        int[] s = a.clone();
        Arrays.sort(s);
        int m = 0;
        for (int i = 0; i < n; i++) if (i == 0 || s[i] != s[i - 1]) s[m++] = s[i];
        int[] cnt = new int[m];
        int distinct = 0, left = 0;
        long count = 0;
        for (int right = 0; right < n; right++) {
            if (cnt[Arrays.binarySearch(s, 0, m, a[right])]++ == 0) distinct++;
            while (distinct > k) {
                if (--cnt[Arrays.binarySearch(s, 0, m, a[left++])] == 0) distinct--;
            }
            count += right - left + 1;
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- `long` answer: up to n(n + 1)/2 ≈ 2 · 10^10.
- `while`, not `if`; change `distinct` only when a count crosses 0 ↔ 1.
- Add `right − left + 1`, not 1.
- Deduplicate before binary-searching for ranks.

**What to say in one breath:** "Removing elements never adds distinct values, so for each right end the allowed starts are a block that ends there, and its left edge only moves forward. I keep a window with a count per value and the number of distinct values; I add the right element, drop from the left while there are more than k values, and add `right − left + 1`. Each index enters and leaves once. Values go up to 10^9, so I compress them to ranks with a sort and use an `int` array of counts: O(n log n), or O(n) expected with a hash map."
