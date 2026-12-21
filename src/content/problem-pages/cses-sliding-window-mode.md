---
problemId: cses-sliding-window-mode
title: Sliding Window Mode
source: cses
sourceUrl: https://cses.fi/problemset/task/3224
difficulty: medium
patterns: [sliding-window, frequency-counting, ordered-set, coordinate-compression, segment-tree]
relatedLessons: [a2-sliding-window, a2-frequency-counting, a12-segment-trees, a2-hashing, a3-binary-search, a1-java-syntax-competitive, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n integers and a window size k. A frame covers k consecutive elements and moves one position to the right at a time, from the first k elements to the last k: n − k + 1 positions. For each position, report the **mode** of the frame: the value that occurs most often in it. If several values share the highest number of occurrences, report the **smallest** of them. Print the n − k + 1 answers on one line. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8 3` on the first line, `1 2 3 2 5 2 4 4` on the second
- Output: `1 2 2 2 2 4`
- Why: the windows are `[1 2 3]`, `[2 3 2]`, `[3 2 5]`, `[2 5 2]`, `[5 2 4]` and `[2 4 4]`. In the first, every value occurs once, so the tie goes to the smallest, 1. In `[3 2 5]` it is again a three-way tie, won by 2. In the last window 4 occurs twice and wins.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `2 2` / `5 3`
- Output: `3`
- Why: 5 and 3 occur once each. The tie goes to the smaller value, 3, even though 5 comes first.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5, so there is always at least one window.
- 1 ≤ x_i ≤ 10^9.
- Ties: "If there are several possible modes, choose the smallest of them."
- Input: n and k on the first line, then the n values. Output: n − k + 1 values.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Keeping counts as the window moves is the easy half. The hard half is answering "which value has the largest count, and the smallest such value" after a count has *dropped*. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes.
2. Write the slowest correct program, and check it on Example 2, where the tie rule matters.
3. Keep counts as the window slides. Then find an input where the current mode's count drops and another value must take over. What would you need to know at that moment?
4. Find a structure that answers "largest count, smallest value" in O(log n) or better after each change.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Each move changes exactly two counts, each by one. If you could keep all the (count, value) pairs in an order where the answer is always first, each move would be two updates to that ordered collection.

> [!HINT] Hint 2: the kind of tool you need
> An ordered set of pairs sorted by count descending, then value ascending, gives the answer as its first element; a change of count is "remove the old pair, insert the new one". Alternatively, rename the values to ranks 0..m−1 in increasing order, and use a structure over ranks that can return the leftmost position holding the maximum count.

> [!HINT] Hint 3: almost the whole plan
> Sort a copy of the values, deduplicate, and binary-search each value for its rank. Build a segment tree over the m ranks whose leaves are counts and whose inner nodes hold the maximum of their children. Adding or removing an element is a point update (+1 or −1) followed by recomputing the maxima up to the root. To answer, start at the root and go to the left child whenever its maximum equals the node's maximum, otherwise to the right: the leaf you reach is the smallest rank with the largest count.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `1 2 2 2 2 4` for Example 1 and `3` for Example 2
- [ ] On `3 2` / `1 1 2` it prints `1 1`: the mode keeps its title after its count falls to a tie
- [ ] I can say how my structure finds the new mode after the old mode's count decreases
- [ ] My worst case is O(n log n), and I can say which parts are only expected

## 3. Interview script: understand the problem (≈3 min)

Treat it as if an interviewer had posed it. The questions are about the tie rule, the window boundaries and the value range.

**Me:** For every window of k consecutive elements, I print its most frequent value. If several values tie for the most occurrences, I print the smallest value, not the one that appears first in the window?

**Interviewer:** The smallest value.

**Me:** So for `5 3`, k = 2, the answer is 3. And n − k + 1 answers on one line, separated by spaces.

**Interviewer:** Yes.

**Me:** Let me check the example. `1 2 3 2 5 2 4 4`, k = 3. `1 2 3`: all once, smallest is 1. `2 3 2`: 2 twice. `3 2 5`: all once, smallest 2. `2 5 2`: 2 twice. `5 2 4`: all once, smallest 2. `2 4 4`: 4 twice. So `1 2 2 2 2 4`, which matches.

**Interviewer:** Limits?

**Me:** n up to 2 · 10^5, values up to 10^9. Recounting each window is (n − k + 1) · k, up to 10^10: too slow. Values are too large to index an array, so I'll either use a map or rename them. The slide changes two counts per step; the hard part is that the largest count can go *down* when an element leaves, and then I need the next best quickly.

**Interviewer:** Overflow?

**Me:** Counts are at most k ≤ 2 · 10^5, so `int` is enough. If I pack a count and a value into one `long` I'll check the bit widths.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Recounting is up to about 10^10 steps at k = 10^5: too slow. O(n log n) is the target. There is always at least one window. |
| 1 ≤ x_i ≤ 10^9 | Too large to index an array; a map keyed by value, or renaming the values to ranks, is needed. Values fit in 30 bits, which matters if a value is packed into a `long`. |
| Ties go to the smallest value | Whatever structure ranks the candidates must order them by count first, then by value. Renaming must keep the value order (ranks in sorted order do). |
| Time limit 1 s | Fast input reading and one buffered output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "Smallest" means the smallest value, not the earliest position | Position plays no role: only counts and values. |
| One line of n − k + 1 numbers | Collect the answers in a `StringBuilder` and print once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens wherever they are. |
| A trailing space is accepted | The official expected output itself ends with a space; I separate answers by single spaces. |

### Edge cases I will keep in mind

- k = 1: each element is its own window's mode, so the output is the array.
- k = n: one window.
- All values different in a window: the smallest value wins.
- A tie at a count above 1 (`9 9 2 2` with k = 4: 2 wins).
- The mode's count falls and it is now tied or beaten (`3 2` / `1 1 2`: after the first 1 leaves, 1 and 2 tie and 1 still wins).
- All values equal.
- Values at 10^9.

## 4. Think out loud: from first idea to best solution

Each move adds one element and removes one, so two counts change by one. Keeping the counts is the easy part, as in [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]. The question is how to get "the largest count, then the smallest value" after each change. The ladder: recount every window; keep the counts in a hash map and every (count, value) pair in an ordered set; group values by count in buckets and track the top count; rename values to ranks and use a segment tree that finds the leftmost maximum.

### Alternative: recount every window

This rung is O(n · k): measured over 15 minutes without finishing at n = 2 · 10^5, k = 10^5, so it is not a numbered approach.

#### What I say out loud

> "For every window, count its values in a `HashMap`, then scan the map for the largest count, breaking ties by the smaller value. Correct by definition, but it's (n − k + 1) · k map updates, about 10^10 when k is half of n."

#### Intuition

This is the definition: count everything, then pick the winner with the tie rule. It is the reference the faster rungs are tested against, and the place to get the tie rule right once.

#### Algorithm

1. For each start s from 0 to n − k:
   1. Count a[s..s + k − 1] in a fresh map.
   2. Scan the entries: keep the value with the larger count, or with the smaller value when the counts are equal.
   3. Append the winner.
2. Print the answers.

#### Why it is correct

- **Only valid answers:** the winner has the largest count among the window's values (it is replaced whenever a larger count appears), and among those with that count it is the smallest (it is replaced whenever an equal count comes with a smaller value).
- **Cannot miss one:** every element is counted and every distinct value is compared; the map's iteration order does not matter, because the comparison decides by (count, value) alone.

#### Dry run

Example 1: `1 2 3 2 5 2 4 4`, k = 3 (counts as printed by the code).

| start | Window | Counts | Winner | Why |
|---|---|---|---|---|
| 0 | 1 2 3 | {1=1, 2=1, 3=1} | 1 | all tie at 1; 1 is smallest |
| 1 | 2 3 2 | {2=2, 3=1} | 2 | count 2 beats 1 |
| 2 | 3 2 5 | {2=1, 3=1, 5=1} | 2 | three-way tie |
| 3 | 2 5 2 | {2=2, 5=1} | 2 | count 2 |
| 4 | 5 2 4 | {2=1, 4=1, 5=1} | 2 | three-way tie |
| 5 | 2 4 4 | {2=1, 4=2} | 4 | count 2 |

Prints `1 2 2 2 2 4`.

#### Java code

```java title="Alternative: recount every window (O(n · k), too slow for large k)"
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

        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= n; start++) {
            out.append(modeByRecount(a, start, k)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** The most frequent value of a[start..start+k-1], the smallest on a tie, from scratch. */
    static int modeByRecount(int[] a, int start, int k) {
        Map<Integer, Integer> count = new HashMap<>();
        for (int i = start; i < start + k; i++) {
            count.merge(a[i], 1, Integer::sum);
        }
        int best = 0, bestCount = 0;
        for (Map.Entry<Integer, Integer> e : count.entrySet()) {
            int v = e.getKey(), c = e.getValue();
            if (c > bestCount || (c == bestCount && v < best)) {   // more copies, or a tie and smaller
                best = v;
                bestCount = c;
            }
        }
        return best;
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

**O((n − k + 1) · k) expected**, n being the array length and k the window size: n − k + 1 windows, each with k map updates (O(1) on average, assuming hash codes spread well) and a scan of at most k entries. Near k = n/2 that is about 10^10 operations at n = 2 · 10^5, far beyond a rough 10^8 per second. Measured (JDK 17 on an Apple Silicon Mac, whole program including JVM start-up, wall clock): 3.4 s at n = 2 · 10^5, k = 1,000, and over 15 minutes without finishing at k = 10^5. That k = 10^5 run was a single run with timeout 900 s, made while three other programs ran at the same time, so it is a rough figure.

#### Space complexity

**O(k) expected** for one window's map, beyond the input array.

#### The bridge to the next approach

> "Neighbouring windows share k − 1 elements, so I should slide the counts: one +1, one −1 per move. That part is easy. But then what? Scanning the map for the winner is still O(k) per window. Tracking only the current best doesn't work either: if the best's count drops, I don't know who is second. I need all the (count, value) pairs kept in the order of the tie rule, with cheap updates. A `TreeSet` of pairs sorted by count descending, then value ascending, has the answer as its `first()`. A count change is: remove the old pair, insert the new one. Both O(log k)."

### Approach 1: Hash map of counts and an ordered set of (count, value)

#### What I say out loud

> "I keep a `HashMap` from value to count, and a `TreeSet` with one entry per value in the window, ordered so that the first entry is the mode. To avoid a comparator over objects, I pack each pair into one `long`: the high bits hold `2^18 − count`, so a larger count gives a smaller key, and the low 30 bits hold the value, so on equal counts the smaller value comes first. Changing a count means removing the old key and adding the new one."

#### Intuition

The tie rule is a sort order: by count descending, then by value ascending. An ordered set that keeps every candidate in that order always has the answer at its front. Only two candidates change per move, so only two (remove, insert) pairs of operations are needed.

Packing works because both parts are bounded: counts are at most 2 · 10^5 < 2^18, values at most 10^9 < 2^30. The key `(2^18 − count) · 2^30 + value` is below 2^48, positive, and comparing keys compares (2^18 − count) first and value second.

#### Algorithm

1. `count`: value → copies in the window. `ranking`: a `TreeSet<Long>` of keys, one per value in the window.
2. `change(v, delta)`: let c be v's count (0 if absent). If c > 0, remove `key(v, c)`. Set c = c + delta. If c > 0, add `key(v, c)` and store c; otherwise remove v from `count`.
3. For i from 0 to n − 1: `change(a[i], +1)`; if i ≥ k, `change(a[i − k], −1)`; if i ≥ k − 1, append the value bits of `ranking.first()`.

#### Why it is correct

**Invariant:** after each `change`, `ranking` contains exactly one key per value present in the window, and that key encodes the value's current count.

- `change` removes the key with the old count (which is in the set by the invariant) and inserts the key with the new count, or none if the count reached 0. So the invariant holds after it.
- **The answer:** keys sort by (2^18 − count) and then by value, so the smallest key has the largest count, and among the values with that count, the smallest value. `first()` returns that key.

#### Dry run

Example 1: `1 2 3 2 5 2 4 4`, k = 3. The ranking is shown as (count, value) pairs in the set's order, as decoded from the keys by the code.

| i | Enters | Leaves | count after | ranking (first = answer) | Printed |
|---|---|---|---|---|---|
| 0 | 1 | none | {1=1} | (1,1) | no |
| 1 | 2 | none | {1=1, 2=1} | (1,1) (1,2) | no |
| 2 | 3 | none | {1=1, 2=1, 3=1} | (1,1) (1,2) (1,3) | `1` |
| 3 | 2 | 1 | {2=2, 3=1} | (2,2) (1,3) | `2` |
| 4 | 5 | 2 | {2=1, 3=1, 5=1} | (1,2) (1,3) (1,5) | `2` |
| 5 | 2 | 3 | {2=2, 5=1} | (2,2) (1,5) | `2` |
| 6 | 4 | 2 | {2=1, 4=1, 5=1} | (1,2) (1,4) (1,5) | `2` |
| 7 | 4 | 5 | {2=1, 4=2} | (2,4) (1,2) | `4` |

At i = 4 the old mode 2 drops from count 2 to 1; the set re-sorts it into a three-way tie that 2 still wins. At i = 7, 4 rises to count 2 and moves in front of 2. Prints `1 2 2 2 2 4`.

#### Java code

```java title="Approach 1: hash map of counts and an ordered set of packed (count, value) keys"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static final int VALUE_BITS = 30;                        // values <= 10^9 < 2^30
    static final long VALUE_MASK = (1L << VALUE_BITS) - 1;
    static final long COUNT_LIMIT = 1L << 18;                // counts <= 2 * 10^5 < 2^18

    static BufferedReader in;
    static StringTokenizer st;
    static Map<Integer, Integer> count;                      // value -> copies in the window
    static TreeSet<Long> ranking;                            // one key per value in the window

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        count = new HashMap<>(2 * k);
        ranking = new TreeSet<>();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            change(a[i], +1);                                // a[i] enters
            if (i >= k) change(a[i - k], -1);                // a[i - k] leaves
            if (i >= k - 1) out.append(ranking.first() & VALUE_MASK).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** Smaller keys rank first: more copies first, then the smaller value. */
    static long key(int value, int copies) {
        return ((COUNT_LIMIT - copies) << VALUE_BITS) | value;
    }

    static void change(int value, int delta) {
        int c = count.getOrDefault(value, 0);
        if (c > 0) ranking.remove(key(value, c));            // drop the outdated key
        c += delta;
        if (c > 0) {
            ranking.add(key(value, c));
            count.put(value, c);
        } else {
            count.remove(value);
        }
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

**O(n log k) expected**: n iterations, each with at most two `change` calls; each call does O(1) expected hash map work (assuming hash codes spread well) and at most one `remove` and one `add` on a `TreeSet` of at most k + 1 keys, O(log k) each in the worst case. The `TreeSet` part is deterministic; only the map is "expected". Measured: 0.14–0.23 s for the whole program at n = 2 · 10^5 (median of 3 runs, JDK 17) (k = 1, 10^5 and n; random values up to 10^9 or up to 100; all values different; 450 values repeating).

#### Space complexity

**O(k) expected**: at most k map entries and k set entries, each boxed.

#### The bridge to the next approach

> "The set keeps *all* k values sorted, but I only ever read the front. Counts change by one at a time, so the largest count changes by at most one per update: it rises by one when a value at the top count gains a copy, and falls by one when the last value at the top count loses one. So I can group values by count into buckets, keep a pointer to the top count, and need order only within the top bucket, to pick its smallest value. And to drop the hash map, I rename the values to ranks with one sort, so counts live in an `int[]`."

### Approach 2: Count buckets with a pointer to the top count

#### What I say out loud

> "Rename values to ranks 0..m − 1 in increasing order: a sorted, deduplicated copy and a binary search per value. `count[r]` is the number of copies of rank r. `bucket[c]` is the set of ranks with exactly c copies, which is a count of counts, kept as a `TreeSet` so I can read its smallest rank. `maxCount` is the largest c with a non-empty bucket. When a rank gains a copy, it moves from bucket c to c + 1, and if c + 1 > maxCount, maxCount becomes c + 1. When it loses one, it moves from c to c − 1, and if bucket c was the top bucket and is now empty, maxCount drops to c − 1. The answer is the smallest rank in `bucket[maxCount]`."

#### Intuition

The previous rung ordered all values. Here the ordering is split in two: the largest count is a single integer that moves by at most one per update, and the tie rule needs order only inside one bucket. Ranks follow the value order, so the smallest rank in the top bucket is the smallest value with the top count.

Why can maxCount fall by only one? A removal lowers one count from c to c − 1. If c was the top and that rank was the last one at c, the rank itself now sits at c − 1, so bucket c − 1 is non-empty and is the new top.

#### Algorithm

1. Rename: `sorted` = sorted copy of a with duplicates removed (m values); `id[i]` = rank of a[i] by binary search in `sorted[0..m−1]`.
2. `count = new int[m]`, buckets 0..k + 1 as empty `TreeSet<Integer>`, `maxCount = 0`.
3. `add(r)`: c = count[r]++; if c > 0, remove r from bucket c; add r to bucket c + 1; if c + 1 > maxCount, maxCount = c + 1.
4. `remove(r)`: c = count[r]−−; remove r from bucket c; if c > 1, add r to bucket c − 1; if c == maxCount and bucket c is empty, maxCount = c − 1.
5. For i from 0 to n − 1: `add(id[i])`; if i ≥ k, `remove(id[i − k])`; if i ≥ k − 1, append `sorted[bucket[maxCount].first()]`.

#### Why it is correct

**Invariant:** for every c ≥ 1, `bucket[c]` holds exactly the ranks whose count is c, and `maxCount` is the largest c with a non-empty bucket (0 if the window is empty).

- `add` and `remove` move one rank from bucket c to its new bucket, so the first half holds.
- **maxCount after `add`:** the only bucket that gains a rank is c + 1; the largest non-empty bucket is either the old one or c + 1.
- **maxCount after `remove`:** the only bucket that loses a rank is c. If c < maxCount, the top bucket is untouched. If c == maxCount and bucket c still has ranks, the top is unchanged. If it became empty, the rank that left it is now in bucket c − 1 (c − 1 ≥ 1), or the window became empty (c = 1, top 0); either way the new top is c − 1.
- **The answer:** `bucket[maxCount]` holds the ranks with the largest count; its smallest rank is the smallest such value, because ranks are in value order.

#### Dry run

Example 1: `1 2 3 2 5 2 4 4`, k = 3. `sorted` = [1, 2, 3, 4, 5], so `id` = [0, 1, 2, 1, 4, 1, 3, 3]. Buckets show ranks; only non-empty buckets are listed, as printed by the code.

| i | Enters (rank) | Leaves (rank) | count after | Buckets | maxCount | Printed |
|---|---|---|---|---|---|---|
| 0 | 1 (r0) | none | [1, 0, 0, 0, 0] | b1=[0] | 1 | no |
| 1 | 2 (r1) | none | [1, 1, 0, 0, 0] | b1=[0, 1] | 1 | no |
| 2 | 3 (r2) | none | [1, 1, 1, 0, 0] | b1=[0, 1, 2] | 1 | rank 0: `1` |
| 3 | 2 (r1) | 1 (r0) | [0, 2, 1, 0, 0] | b1=[2] b2=[1] | 2 | rank 1: `2` |
| 4 | 5 (r4) | 2 (r1) | [0, 1, 1, 0, 1] | b1=[1, 2, 4] | 1 | rank 1: `2` |
| 5 | 2 (r1) | 3 (r2) | [0, 2, 0, 0, 1] | b1=[4] b2=[1] | 2 | rank 1: `2` |
| 6 | 4 (r3) | 2 (r1) | [0, 1, 0, 1, 1] | b1=[1, 3, 4] | 1 | rank 1: `2` |
| 7 | 4 (r3) | 5 (r4) | [0, 1, 0, 2, 0] | b1=[1] b2=[3] | 2 | rank 3: `4` |

At i = 4, rank 1 leaves bucket 2, which becomes empty while it was the top: maxCount falls to 1. Prints `1 2 2 2 2 4`.

#### Java code

```java title="Approach 2: count buckets with a pointer to the top count"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] count;                                      // rank -> copies in the window
    static List<TreeSet<Integer>> bucket;                    // c -> ranks with exactly c copies
    static int maxCount;                                     // the largest c with a non-empty bucket

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // Coordinate compression: rank r stands for the value sorted[r], so smaller rank = smaller value.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);

        count = new int[m];
        bucket = new ArrayList<>();
        maxCount = 0;
        for (int c = 0; c <= k + 1; c++) bucket.add(new TreeSet<>());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            add(id[i]);                                      // a[i] enters
            if (i >= k) remove(id[i - k]);                   // a[i - k] leaves
            if (i >= k - 1) out.append(sorted[bucket.get(maxCount).first()]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static void add(int r) {
        int c = count[r]++;
        if (c > 0) bucket.get(c).remove(r);
        bucket.get(c + 1).add(r);
        if (c + 1 > maxCount) maxCount = c + 1;              // the top count rises by at most 1
    }

    static void remove(int r) {
        int c = count[r]--;
        bucket.get(c).remove(r);
        if (c > 1) bucket.get(c - 1).add(r);
        if (c == maxCount && bucket.get(c).isEmpty()) maxCount = c - 1;   // falls by at most 1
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

**O(n log n) in the worst case**: the renaming is a sort plus n binary searches, O(n log n); then each of the n iterations does a constant number of `TreeSet` operations, O(log k) each, and O(1) work on `maxCount`. Creating the k + 2 empty buckets is O(k). Measured: 0.14–0.23 s for the whole program at n = 2 · 10^5, the same inputs as Approach 1.

#### Space complexity

**O(n + k)**: the sorted copy, ranks and counts (`int` arrays), up to k + 2 `TreeSet` objects (mostly empty), and one boxed entry per rank in the window.

#### The bridge to the next approach

> "The buckets made the top count O(1), but the tie still needs a `TreeSet`, with boxing and pointer-chasing. Look at it from the ranks' side: I have an array `count[0..m−1]` and I want the leftmost position holding its maximum, under point updates of ±1. That is a textbook segment tree: each node stores the maximum of its range; an update fixes one leaf and the log m nodes above it; and from the root I can walk down, going left whenever the left child holds the maximum, to the leftmost leaf with that maximum. All of it in one `int[]`."

### Approach 3: Ranks and a segment tree that finds the leftmost maximum (recommended)

#### What I say out loud

> "Rename the values to ranks in increasing order. Build a segment tree over the m ranks: a leaf holds a rank's count, an inner node holds the maximum of its two children. Adding or removing an element changes one leaf by ±1 and recomputes the maxima on the path to the root. To answer, I start at the root, whose value is the largest count, and walk down: if the left child has the same maximum, the leftmost maximum is in the left half, so I go left; otherwise right. The leaf I reach is the smallest rank with the largest count, which is the smallest value with the largest count."

#### Intuition

A **segment tree** splits the positions 0..m − 1 into halves, quarters and so on, and stores a summary (here the maximum) for each piece. A change to one position touches only the pieces containing it, one per level, so log m of them.

"Leftmost position of the maximum" is exactly the tie rule once ranks follow value order. Going left whenever the left half contains the maximum guarantees the leftmost one: the left half covers smaller ranks, so if it contains a position with the maximum, the leftmost such position is there.

The tree is stored in an array: node 1 is the root, the children of node v are 2v and 2v + 1, and the leaves are positions `size..2·size − 1`, where `size` is m rounded up to a power of two. Extra leaves hold 0, which never wins because the window always has a count of at least 1 once it is full.

#### Algorithm

1. Rename the values to ranks as in Approach 2.
2. `size` = smallest power of two ≥ m; `tree = new int[2 · size]`, all zero.
3. `change(r, delta)`: `tree[size + r] += delta`; then for each ancestor v (v = (size + r)/2, then v/2, …, down to 1): `tree[v] = max(tree[2v], tree[2v + 1])`.
4. `leftmostMax()`: v = 1; while v < size: v = (tree[2v] == tree[v]) ? 2v : 2v + 1. Return v − size.
5. For i from 0 to n − 1: `change(id[i], +1)`; if i ≥ k, `change(id[i − k], −1)`; if i ≥ k − 1, append `sorted[leftmostMax()]`.

#### Why it is correct

**Invariant:** after each `change`, every leaf `tree[size + r]` is the count of rank r in the window, and every inner node is the maximum of the leaves below it.

- **Maintaining it:** a change alters one leaf; the only nodes whose range contains that leaf are its ancestors, and they are recomputed bottom-up, each from children that are already correct.
- **The descent finds the leftmost maximum:** at a node v whose range contains a leaf with value tree[v], if the left child's maximum equals tree[v], the left range contains such a leaf, and all its positions are smaller than the right range's, so the leftmost one is on the left. Otherwise the left child's maximum is smaller, so every leaf with value tree[v] is on the right. Each step keeps "the leftmost maximum leaf is below v", until v is a leaf.
- **It is the mode:** tree[1] is the largest count; the leftmost leaf with it is the smallest rank with that count, and ranks are in value order, so it is the smallest value with the largest count.

**The 30-second version to say to the interviewer:**

> "I rename values to ranks in sorted order, so 'smallest value' becomes 'leftmost position'. A max segment tree over the ranks holds the counts. Each move is two point updates of ±1. The mode is the leftmost leaf holding the root's maximum: from the root I go left whenever the left child also holds that maximum, because the left half has the smaller ranks. Every operation is O(log n), so the whole thing is O(n log n), deterministic, in one `int` array."

#### Dry run

Example 1: `1 2 3 2 5 2 4 4`, k = 3. Ranks as in Approach 2 (`sorted` = [1, 2, 3, 4, 5], `id` = [0, 1, 2, 1, 4, 1, 3, 3]); m = 5, so size = 8 and the leaves are `tree[8..15]` for ranks 0..7 (ranks 5..7 unused). The table shows the root, the two children of the root, and the leaves, as printed by the code.

| i | Enters (rank) | Leaves (rank) | Leaves 8..12 (ranks 0..4) | tree[1] | tree[2], tree[3] | Descent | Printed |
|---|---|---|---|---|---|---|---|
| 2 | 3 (r2) | none | 1 1 1 0 0 | 1 | 1, 0 | 1 → 2 → 4 → 8: rank 0 | `1` |
| 3 | 2 (r1) | 1 (r0) | 0 2 1 0 0 | 2 | 2, 0 | 1 → 2 → 4 → 9: rank 1 | `2` |
| 4 | 5 (r4) | 2 (r1) | 0 1 1 0 1 | 1 | 1, 1 | 1 → 2 → 4 → 9: rank 1 | `2` |
| 5 | 2 (r1) | 3 (r2) | 0 2 0 0 1 | 2 | 2, 1 | 1 → 2 → 4 → 9: rank 1 | `2` |
| 6 | 4 (r3) | 2 (r1) | 0 1 0 1 1 | 1 | 1, 1 | 1 → 2 → 4 → 9: rank 1 | `2` |
| 7 | 4 (r3) | 5 (r4) | 0 1 0 2 0 | 2 | 2, 0 | 1 → 2 → 5 → 11: rank 3 | `4` |

At i = 4 the root's maximum is 1 and both halves hold a 1; the descent prefers the left half, which has smaller ranks, and reaches rank 1 (value 2), not rank 4 (value 5). At i = 7, node 4 (ranks 0–1) holds 1 and node 5 (ranks 2–3) holds 2, so the descent goes right at node 2. Prints `1 2 2 2 2 4`.

#### Java code

```java title="Approach 3: ranks and a segment tree for the leftmost maximum (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int size;                                         // leaves, a power of two
    static int[] tree;                                       // tree[node] = largest count below node

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // Coordinate compression: rank r stands for the value sorted[r], so smaller rank = smaller value.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);

        size = 1;
        while (size < m) size *= 2;
        tree = new int[2 * size];                            // leaf size + r holds the count of rank r
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            change(id[i], +1);                               // a[i] enters
            if (i >= k) change(id[i - k], -1);               // a[i - k] leaves
            if (i >= k - 1) out.append(sorted[leftmostMax()]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static void change(int r, int delta) {
        int node = size + r;
        tree[node] += delta;
        for (node /= 2; node >= 1; node /= 2) {
            tree[node] = Math.max(tree[2 * node], tree[2 * node + 1]);
        }
    }

    /** The smallest rank whose count equals the overall maximum. */
    static int leftmostMax() {
        int node = 1;
        while (node < size) {
            node = tree[2 * node] == tree[node] ? 2 * node : 2 * node + 1;   // prefer the left half
        }
        return node - size;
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

**O(n log n) in the worst case**: the renaming is O(n log n) (a sort, for which the JDK's implementation note on `Arrays.sort(int[])` describes O(n log n) performance on all inputs, and n binary searches); then each of the n iterations does at most two updates and one descent, each walking one root-to-leaf path of log₂(size) ≤ 18 levels for m ≤ 2 · 10^5. Measured: 0.10–0.15 s for the whole program at n = 2 · 10^5, the same inputs as before.

#### Space complexity

**O(n)**: the sorted copy, the ranks, and a tree of 2 · size < 4m `int`s (at most 2^19 entries, 2 MB). No objects per element.

## 5. Comparison table

n is the array length, k the window size, m ≤ n the number of different values.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Recount every window | O((n − k + 1) · k) | O((n − k + 1) · k) for well-spread hashes; over 15 minutes without finishing at n = 2 · 10^5, k = 10^5 | O(k) |
| 1. Hash map + ordered set of keys | O(n log k) | O(n log k) for the set; the map is expected O(1) per operation (current Java tree buckets keep it near O(log k), not an API guarantee) | O(k), boxed |
| 2. Count buckets + top pointer | O(n log n) | O(n log n) | O(n + k), `TreeSet` buckets |
| 3. Ranks + segment tree | O(n log n) | O(n log n) | O(n) `int` arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Recount | Gets the tie rule right with no cleverness | Quadratic | As the baseline and the test reference |
| 1. Ordered set of keys | Short, the tie rule is a sort order, works on a stream | Boxing; the packing needs bit-width checks | A good interview answer when values arrive one at a time |
| 2. Count buckets | Shows why the top count moves by one; O(1) top count | More code, still a `TreeSet` per bucket for the tie | When only the top count is needed (no tie rule), buckets alone suffice and it becomes O(1) per move after renaming |
| 3. Segment tree | Deterministic, primitive arrays, the tie rule falls out of "leftmost" | Needs all values up front; a segment tree to write | The CSES submission, and whenever the input is known in advance |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It is deterministic, allocates no objects per element, and the tie rule is handled by the structure itself: renaming values in sorted order turns "smallest value" into "leftmost position", and the descent finds the leftmost maximum. The code is about fifteen lines beyond the renaming.

**In an interview,** Approach 1 is a strong answer if a segment tree feels like too much: it is short and the tie rule is one comparison order. Say that its map is "expected" and its set is O(log k) worst case. Approach 2 is worth describing in words, because the observation that the top count moves by at most one is what an interviewer often probes. All three numbered approaches run in 0.10–0.23 s at n = 2 · 10^5 (measured, whole program), so on CSES the choice is about robustness rather than passing.

**Is it optimal?** Every value must be read, so Ω(n) is a worst-case lower bound for any correct program. For programs that only compare values, take k = n: given the mode, one more O(n) pass counts its copies, and the count is 1 exactly when all n values are different. Deciding whether n values are all different has a well-known Ω(n log n) lower bound in the comparison (algebraic decision-tree) model, so a comparison-based mode program cannot beat O(n log n) either. Stop at Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "Renaming first: sort, deduplicate in place, and binary-search in `sorted[0..m)`. Ranks keep the value order, which the tie rule needs."

> "The tree: `size` is a power of two at least m, leaves at `size + r`. Update the leaf, then walk up recomputing maxima."

> "The descent compares the left child with the node itself: equal means the maximum is on the left, and left means smaller values."

> "Add before remove, and answer only from i = k − 1, when the window is full."

### Testing out loud

**Example 1** is the dry run above: `1 2 2 2 2 4`.

**Example 2, a tie with the larger value first (`2 2` / `5 3`):** ranks: 3 → 0, 5 → 1. After both enter, the leaves are 1, 1; the root is 1; the left child (rank 0) also holds 1, so the descent goes left: rank 0, value 3. Output `3`.

**The mode loses a copy (`3 2` / `1 1 2`):** after i = 1 the leaves are 2, 0 and the answer is 1. At i = 2 the 2 enters (leaves 2, 1) and a 1 leaves (leaves 1, 1): the root becomes 1, the left leaf holds it, the answer stays 1. Output `1 1`.

**k = n with a tie at count 2 (`5 5` / `4 4 9 9 1`):** ranks 1 → 0, 4 → 1, 9 → 2. Final leaves 1, 2, 2: the root is 2, and the leftmost 2 is rank 1, value 4. Output `4`.

**k = 1 (`5 1` / `4 4 9 4 1`):** after each step exactly one leaf holds 1, so the descent finds it: `4 4 9 4 1`, the array itself.

**n = 1 (`1 1` / `7`):** m = 1, size = 1, so the root is the leaf and the descent loop does not run: `7`.

**The mode changes value as counts change (`5 3` / `2 2 7 7 7`):** leaves (2s, 7s) go (2, 1), then (1, 2), then (0, 3): output `2 7 7`.

**Official tests:** every program on this page prints the official output on the one official CSES test stored with this site (n = 100, k = 10), on a real JVM. The tests for this page add n = 2 · 10^5 inputs (k = 1, 20, 50, 777, n/2 and n; all equal; all different; random values over ranges of 2, 5, 30, 100 and 10^9) and 2,000 random small inputs checked against a recount.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | The tie rule (smallest value), window count, value range |
| Ladder | 6 min | Recount → slide counts, and why a single "best" variable fails → ordered set of (count, value) → buckets and the ±1 top count → segment tree |
| Choose | 1 min | Set or segment tree; what is expected and what is guaranteed |
| Code | 10 min | Renaming, the tree's update and descent, the loop |
| Test | 5 min | Example 1, the tie `5 3`, the mode losing a copy `1 1 2`, k = 1, n = 1 |

If stuck, write the window's counts as a bar chart over the values in increasing order. The answer is the leftmost tallest bar. Then ask what structure finds the leftmost tallest bar after one bar grows or shrinks by one.

## 9. Interviewer challenges

### About the structure

#### Why not keep only the current mode in a variable and update it?

**What they are testing:** whether you see the asymmetry between adding and removing.

**How to reason:** what happens when the mode's own count goes down.

**What I say:** "Adding is fine: only the value that gained a copy can overtake the current mode, so one comparison suffices. Removing is the problem: if the mode loses a copy, some other value may now tie or beat it, and the variable doesn't know which. In `1 1 2` with k = 2, after the first 1 leaves, 1 and 2 are tied and I need to know that 1 still wins; in `2 2 7 7 7` with k = 3, after the first 2 leaves, 7 (two copies) takes over from 2 (one copy left). That needs the second-best at any moment, which is what the ordered structure provides."

**Nuance:** if elements were only ever added (a growing prefix), the single variable would be enough: O(1) per element.

#### Why not a priority queue?

**What they are testing:** knowledge of what a heap can and cannot delete.

**How to reason:** a count change makes the old (count, value) entry stale.

**What I say:** "A heap can't remove an arbitrary entry cheaply, so I'd push the new (count, value) on every change and leave the stale one in place. When reading the top, I'd pop entries whose count no longer matches the current count of their value. That works, in O(n log n), with up to 2n entries in the heap. The `TreeSet` does the same job with real removals and a bounded size."

**Nuance:** lazy deletion relies on being able to check staleness in O(1): here, by comparing the entry's count with `count[value]`.

#### Why does `maxCount` change by at most one per update in Approach 2?

**What they are testing:** the invariant behind the buckets.

**How to reason:** one count changes by one.

**What I say:** "An add raises one count from c to c + 1, so the top can only become c + 1, at most one above the old top. A removal lowers one count from c to c − 1; the top can only fall if that count was the top and was alone there, and then the same value is at c − 1, so the new top is exactly c − 1. No scan is ever needed."

**Nuance:** without the tie rule (any mode accepted), buckets of plain counters, no `TreeSet`, give O(1) per move after renaming: maintain `freqOfCount[c]` and `maxCount` only. The tie rule is what forces order inside a bucket.

### About the details

#### Why pack (count, value) into a `long`? Is the packing safe?

**What they are testing:** bit-level care.

**How to reason:** bound both fields and check the order.

**What I say:** "Counts are at most 2 · 10^5 < 2^18 and values at most 10^9 < 2^30. The key `(2^18 − count) << 30 | value` is below 2^48, so it's a positive `long`, and comparing keys compares `2^18 − count` first, which is larger count first, then value. The constant must be a `long`: with an `int`, the shift by 30 overflows."

**Nuance:** a `TreeSet<int[]>` with a comparator works too, at the cost of an object per entry and a lambda call per comparison.

## 10. Follow-up questions the interviewer might ask

**"Any mode is acceptable on a tie."**
Keep `count[r]`, `freqOfCount[c]` (how many ranks have count c) and `maxCount`; report any rank with count `maxCount` by keeping, for each count, a doubly linked list of ranks. O(1) per move after renaming; O(n log n) overall because of the sort, or O(n) expected with a hash map for renaming.

**"Report the count of the mode, not the value."**
`freqOfCount[c]` and `maxCount` alone: on add, maxCount = max(maxCount, c + 1); on remove, if `freqOfCount[maxCount]` becomes 0, maxCount−−. O(1) per move.

**"Arbitrary ranges instead of a sliding window."**
The windows no longer move by one, and answering arbitrary ranges online is much harder. Offline, Mo's algorithm sorts the q queries so that the two ends move about O((n + q)√n) steps in total, each step a ±1 count change handled by the same structure as here: O((n + q)√n log n) with the segment tree.

**"The k most frequent values of each window."**
Read the first k keys of the ordered set in Approach 1: O(log n + k) per window.

**"How many distinct values are in each window?"**
The same counts with a number that changes when a count crosses zero: [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Breaking ties by position.** The statement asks for the smallest value. On `2 2` / `5 3` the first value in the window is 5; the answer is 3.
- **Assuming the mode can only change when a new element arrives.** It changes when the mode itself loses a copy too.
- **Thinking a single "best" variable can be fixed after a removal without a scan.** Removal needs to know the second best (section 9).

### Implementation mistakes

> [!MISTAKE] Preferring the right half in the descent
> Writing `tree[2 * node + 1] == tree[node] ? 2 * node + 1 : 2 * node` finds the *rightmost* maximum, the largest value among the tied ones. Example 1 then prints `3 2 5 2 5 4` instead of `1 2 2 2 2 4`, and `2 2` / `5 3` prints `5` (both verified).

- **Not lowering `maxCount` when its bucket empties.** `bucket[maxCount].first()` on an empty set throws `NoSuchElementException`: Example 1 and `3 2` / `1 1 2` both crash (verified).
- **Forgetting to remove the outdated key before inserting the new one.** The set keeps stale (count, value) pairs with counts that are too high. Example 1 prints `1 2 2 2 2 2` instead of ending in `4` (verified): the stale (2, 2) from an earlier window still outranks (2, 4).
- **Renaming with a hash map in arrival order.** Ranks then no longer follow value order, and "leftmost" no longer means "smallest value".
- **Binary-searching the whole array after in-place deduplication.** The tail beyond m is not sorted; search `sorted[0..m)` only.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window with a frequency table, plus an ordered structure over the counts so that "the best by count, then by value" survives removals. When the tie rule is "smallest value", rename the values to ranks in sorted order and look for the leftmost maximum.

**Signals in the problem statement:**

- "Each window of k elements": slide with one +1 and one −1 per move.
- "Most frequent", with a tie rule on the value: an order on (count, value).
- Values up to 10^9 with n up to 2 · 10^5: rename to ranks.

**Related problems in this list:**

- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the same counts, with a summary that only needs zero crossings.
- [[cses-sliding-window-mex|Sliding Window Mex]]: the same counts, and the answer is the smallest value with count 0, found with a similar "leftmost" search.
- [[cses-sliding-window-median|Sliding Window Median]]: a window answer that also needs an order structure with removals.
- [[nc-top-k-frequent-elements|Top K Frequent Elements]]: ranking values by count, without the window.
- [[nc-maximum-frequency-stack|Maximum Frequency Stack]]: buckets by count with a pointer to the top count, the idea of Approach 2.

**Takeaway:** when a window answer is "the best value under some order" and elements also leave, a single best variable is not enough. Keep every candidate in a structure ordered by the rule (an ordered set, or a segment tree over ranks), so the next best is always at hand.

## 13. 60-second revision card

**Key insight:** rename values to ranks in sorted order, so "smallest value with the largest count" becomes "leftmost position holding the maximum" in an array of counts. A max segment tree answers that after each ±1 update.

**Invariant:** every leaf is a rank's count in the window; every inner node is the maximum of its children.

**Complexity:** O(n log n) time, O(n) space, deterministic.

**Code skeleton:**

```java title="Sliding Window Mode, ranks and a max segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int size;                                         // leaves, a power of two
    static int[] tree;                                       // tree[node] = largest count below node

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // Coordinate compression: rank r stands for the value sorted[r], so smaller rank = smaller value.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);

        size = 1;
        while (size < m) size *= 2;
        tree = new int[2 * size];                            // leaf size + r holds the count of rank r
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            change(id[i], +1);                               // a[i] enters
            if (i >= k) change(id[i - k], -1);               // a[i - k] leaves
            if (i >= k - 1) out.append(sorted[leftmostMax()]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static void change(int r, int delta) {
        int node = size + r;
        tree[node] += delta;
        for (node /= 2; node >= 1; node /= 2) {
            tree[node] = Math.max(tree[2 * node], tree[2 * node + 1]);
        }
    }

    /** The smallest rank whose count equals the overall maximum. */
    static int leftmostMax() {
        int node = 1;
        while (node < size) {
            node = tree[2 * node] == tree[node] ? 2 * node : 2 * node + 1;   // prefer the left half
        }
        return node - size;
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

- Ties go to the smallest value, not the first in the window.
- Go left when the left child equals the node.
- The mode can change on a removal; a single best variable cannot follow it.

**What to say in one breath:** "Each move is one +1 and one −1 on the counts. The answer is the largest count, smallest value on a tie, and it can change when the mode loses a copy, so I need every candidate ordered. I rename values to ranks in sorted order, keep counts in a max segment tree, and walk down from the root preferring the left child whenever it holds the maximum: that leaf is the smallest value with the largest count. O(n log n), no hashing, no objects."
