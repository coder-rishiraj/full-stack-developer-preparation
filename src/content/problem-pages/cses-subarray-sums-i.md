---
problemId: cses-subarray-sums-i
title: Subarray Sums I
source: cses
sourceUrl: https://cses.fi/problemset/task/1660
difficulty: easy
patterns: [sorting-searching, sliding-window, two-pointers, prefix-sum, hashing]
relatedLessons: [a2-sliding-window, a2-two-pointers, a2-prefix-suffix, a2-hashing, a3-binary-search, a14-brute-force-first, a14-deriving-optimization, a1-java-syntax-competitive]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get an array of n **positive** integers and a target x. Count the subarrays whose sum is exactly x. A subarray is a contiguous, non-empty run of elements: `a[i], a[i+1], …, a[j]` for some i ≤ j. Two subarrays with the same values at different positions count separately. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `5 7` on the first line, `2 4 1 2 7` on the second
- Output: `3`
- Why: `2 4 1` (positions 1 to 3), `4 1 2` (positions 2 to 4) and `7` (position 5) each sum to 7. No other run does: for instance `1 2 7` sums to 10.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `4 2` / `1 1 1 1`
- Output: `3`
- Why: the runs `1 1` start at positions 1, 2 and 3. Equal values at different positions are different subarrays.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x, a_i ≤ 10^9. Every value is at least 1.
- Input: n and x on the first line, the n values on the second. Output: one integer.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The statement is short, but one word in it decides which tools work. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Write the slowest correct program, and estimate how many operations it does at n = 2 · 10^5.
3. Find a faster one. Then ask which word in the statement your faster program depends on, and what would break if that word were removed.
4. Work out the largest sum your program ever holds in a variable, and pick its type.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix the right end of a run. As you move its left end further left, what happens to the sum, given that every value is at least 1? How many left ends can give exactly x?

> [!HINT] Hint 2: the kind of tool you need
> Keep two indices, the left and right end of a window, and the sum between them. Both indices only move forward. Ask what to do when the sum is above x, and when it is equal.

> [!HINT] Hint 3: almost the whole plan
> Move the right end one step at a time and add the new value. While the sum is greater than x, subtract the leftmost value and move the left end right. Then, if the sum equals x, add one to the answer.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 3 for the example and 3 for `4 2` / `1 1 1 1`
- [ ] It prints 2 for `2 1000000000` / `1000000000 1000000000`, and I know the largest value each of my variables can hold
- [ ] I can say why it would give wrong answers if some values were negative
- [ ] I can say how many times each index enters and leaves my window

## 3. Interview script: understand the problem (≈1 min)

Treat it as if an interviewer had posed it. The questions are about what counts as a subarray, the sizes of the numbers, and the one guarantee everything rests on.

**Me:** I read n and x, then n values, and print how many contiguous runs sum to exactly x. Runs at different positions count separately even with the same values?

**Interviewer:** Yes, positions define a subarray.

**Me:** And the values are all positive, at least 1? No zeros, no negatives?

**Interviewer:** That's what the statement says: 1 ≤ a_i ≤ 10^9.

**Me:** Then for a fixed end, moving the start left only adds positive numbers, so the sum strictly grows. At most one start per end can give exactly x. That bounds the answer by n, and it hints at a window. Let me check the example by hand first.

**Me:** `2 4 1 2 7`, x = 7. Ending at position 3: 1, then 1 + 4 = 5, then 5 + 2 = 7. One. Ending at 4: 2, 3, 7: one more. Ending at 5: 7 alone. Ends 1 and 2 never reach 7 (2, then 4 or 6). Total 3.

**Interviewer:** Good. Limits?

**Me:** n up to 2 · 10^5 and values up to 10^9. A running total of a whole prefix can reach 2 · 10^14, far past the `int` range, so prefix sums are `long`. A window sum that never stays above x is at most x + 10^9 = 2 · 10^9 right after adding a value: that fits in an `int`, but only by about 7%, so I'll use `long` there too. All subarrays is about 2 · 10^10, too many for one second. I'll read with a `BufferedReader`, because `Scanner` is slow at 2 · 10^5 tokens.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | All n(n + 1)/2 ≈ 2 · 10^10 subarrays is far too many; O(n log n) or O(n) is needed. |
| 1 ≤ a_i | Every value is positive, so sums grow when a run is extended. That is what makes the window, the binary search, and the "at most one start per end" bound work. |
| a_i ≤ 10^9, x ≤ 10^9 | A prefix sum reaches 2 · 10^14 > 2^31 − 1: `long`. A window sum that is shrunk back to at most x stays at most 2 · 10^9, just inside an `int`. |
| Time limit 1 s | Fast input; one number of output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Subarrays are identified by positions, not values | Equal runs at different positions each count; no deduplication. |
| Values are positive, as stated | I may rely on sums growing with length; I say on the page where that would break. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tokens may be split over lines differently from the statement | My reader takes tokens wherever they are. |
| The answer is at most n | For each end at most one start works (sums strictly grow), so an `int` would hold it; I keep a `long` anyway, which costs nothing. |

### Edge cases I will keep in mind

- n = 1: the answer is 1 if a_1 = x, else 0.
- Every value larger than x: no subarray, answer 0.
- Total of the whole array below x: answer 0.
- All values 1 and x = 1: every single element, answer n.
- x = 10^9 and every value 10^9: answer n. The window sum hits its maximum, 2 · 10^9, and every prefix sum from P(3) = 3 · 10^9 onwards overflows an `int`.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the array length, and **P(j)** is the sum of the first j values, with P(0) = 0, so the sum of `a[i..j-1]` is P(j) − P(i). The ladder: sum every subarray from scratch; use prefix sums so each sum is one subtraction; count matching prefix sums in a hash map; notice that positivity makes the prefix sums sorted and binary-search instead; and finally walk a window with two pointers.

### Alternative: every subarray, summed from scratch

This rung is O(n³). It cannot finish at n = 2 · 10^5 (about 10^15 additions), so it is not a numbered approach.

#### What I say out loud

> "Try every start i and every end j ≥ i, add up `a[i..j]` with a third loop, and count the ones equal to x. Correct by inspection, since it checks every subarray, but it's cubic."

#### Intuition

There are n(n + 1)/2 subarrays. Summing each one and comparing leaves nothing to prove.

#### Algorithm

1. `count = 0`.
2. For i from 0 to n − 1, for j from i to n − 1: `sum = a[i] + … + a[j]` (a loop over k); if `sum == x`, `count++`.
3. Print `count`.

#### Why it is correct

- **Only valid subarrays are counted:** a subarray is counted only after its sum is compared with x.
- **None is missed or counted twice:** each pair i ≤ j is visited exactly once, and pairs and subarrays correspond one to one.

#### Dry run

Example 1: `2 4 1 2 7`, x = 7. One row per start; the sums for each end j, a star when the sum is 7.

| i | Sums for j = i, i + 1, … | Matches | count after |
|---|---|---|---|
| 0 | 2, 6, **7**\*, 9, 16 | j = 2 | 1 |
| 1 | 4, 5, **7**\*, 14 | j = 3 | 2 |
| 2 | 1, 3, 10 | none | 2 |
| 3 | 2, 9 | none | 2 |
| 4 | **7**\* | j = 4 | 3 |

Prints 3.

#### Java code

```java title="Alternative: every subarray from scratch (O(n³), too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        long x = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();
        System.out.println(countFromScratch(a, x));
    }

    /** Number of subarrays a[i..j] whose sum is x, each summed with its own loop. */
    static long countFromScratch(int[] a, long x) {
        long count = 0;
        for (int i = 0; i < a.length; i++) {
            for (int j = i; j < a.length; j++) {
                long sum = 0;                                    // up to 2 * 10^14: needs a long
                for (int k = i; k <= j; k++) {
                    sum += a[k];
                }
                if (sum == x) {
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

**O(n³) in every case**: the innermost loop runs j − i + 1 times for each of the n(n + 1)/2 pairs, about n³/6 additions in total. At n = 2 · 10^5 that is about 1.3 · 10^15: hopeless. Measured 0.8 s for the whole program at n = 2,000 (wall clock, OpenJDK 17); each tenfold increase in n multiplies that by about a thousand.

#### Space complexity

**O(1)** beyond the input array.

#### The bridge to the next approach

> "Most of the work is re-adding the same values: the sum of `a[i..j]` and the sum of `a[i..j+1]` share everything but one element. If I precompute the running total of everything to the left of each position, any subarray's sum becomes one subtraction."

### Alternative: prefix sums, every pair of boundaries

This rung is O(n²): about 2 · 10^10 subtractions at n = 2 · 10^5, far over the time limit, so it is not a numbered approach.

#### What I say out loud

> "Keep a running total of everything to the left: this is called a prefix sum. P(0) = 0 and P(j) = P(j − 1) + a[j − 1]. The sum of `a[i..j-1]` is P(j) − P(i). Now every subarray costs one subtraction, so checking all of them is n² / 2 steps instead of n³ / 6."

#### Intuition

A subarray is fixed by two boundaries, i before its first element and j after its last. The [[a2-prefix-suffix|prefix sum]] at each boundary is computed once, in one pass, and every subarray sum is the difference of two of them. The third loop disappears.

#### Algorithm

1. Build `prefix[0..n]`: `prefix[0] = 0`, `prefix[j] = prefix[j−1] + a[j−1]`, in `long`.
2. For every pair 0 ≤ i < j ≤ n: if `prefix[j] − prefix[i] == x`, `count++`.
3. Print `count`.

#### Why it is correct

- **The identity:** P(j) is the sum of `a[0..j-1]`, P(i) the sum of `a[0..i-1]`; their difference is the sum of `a[i..j-1]`.
- **One to one:** pairs of boundaries i < j correspond exactly to non-empty subarrays `a[i..j-1]`, so the loop checks every subarray once.

#### Dry run

Example 1: prefix = `[0, 2, 6, 7, 9, 16]`. For each right boundary j, the differences P(j) − P(i) for i = 0, 1, …, j − 1.

| j | P(j) | Differences P(j) − P(i), i = 0.. | Matches | count after |
|---|---|---|---|---|
| 1 | 2 | 2 | none | 0 |
| 2 | 6 | 6, 4 | none | 0 |
| 3 | 7 | **7**\*, 5, 1 | i = 0: `a[0..2]` | 1 |
| 4 | 9 | 9, **7**\*, 3, 2 | i = 1: `a[1..3]` | 2 |
| 5 | 16 | 16, 14, 10, 9, **7**\* | i = 4: `a[4..4]` | 3 |

Prints 3. Notice that each row has at most one star, and the differences in a row strictly decrease. Both facts come from positivity, and the next rungs use them.

#### Java code

```java title="Alternative: prefix sums over every pair (O(n²), too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        long x = nextInt();
        long[] prefix = new long[n + 1];                         // prefix[j] = a[0] + ... + a[j-1]
        for (int j = 1; j <= n; j++) prefix[j] = prefix[j - 1] + nextInt();
        System.out.println(countByPrefixPairs(prefix, x));
    }

    /** Number of boundary pairs i < j with prefix[j] - prefix[i] == x. */
    static long countByPrefixPairs(long[] prefix, long x) {
        long count = 0;
        for (int j = 1; j < prefix.length; j++) {
            for (int i = 0; i < j; i++) {
                if (prefix[j] - prefix[i] == x) {                // the sum of a[i..j-1]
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

**O(n²) in every case**: one O(n) pass for the prefix sums, then n(n + 1)/2 pairs at O(1) each. At n = 2 · 10^5 that is 2 · 10^10 comparisons: about 200 seconds at a rough 10^8 simple operations per second, and measured 15.8 s for the whole program at n = 2 · 10^5 (one run, wall clock, OpenJDK 17).

#### Space complexity

**O(n)** for the `long` prefix array.

#### The bridge to the next approach

> "For a fixed right boundary j, I'm scanning all earlier boundaries for the ones with P(i) = P(j) − x. That's a lookup for one specific value. If, while walking j from left to right, I keep a hash map from each prefix sum seen so far to how many times I've seen it, the inner loop becomes one lookup."

### Approach 1: Running prefix sum with a hash map of counts

#### What I say out loud

> "Walk left to right with a running prefix sum. Before the walk, record that the prefix sum 0 has been seen once: that's the empty prefix, the boundary before the first element. At each position, the subarrays ending here with sum x are exactly the earlier boundaries whose prefix sum is current − x, so I add the map's count for current − x, then record the current prefix sum. This is the general method; it doesn't even need positive values."

#### Intuition

The previous rung asked, for each j, "how many i < j have P(i) = P(j) − x?" A [[a2-hashing|hash map]] from prefix-sum value to the number of boundaries with that value answers it in one lookup, provided the map holds exactly the boundaries before j. Inserting P(j) only after the lookup keeps it that way.

#### Algorithm

1. `seen = {0: 1}`, `prefix = 0`, `count = 0`.
2. For each value v in order: `prefix += v`; `count += seen.getOrDefault(prefix − x, 0)`; then `seen[prefix]++`.
3. Print `count`.

#### Why it is correct

- **The map holds exactly the earlier boundaries:** when position j − 1 is processed (so the running sum is P(j)), the map contains P(0), …, P(j − 1) with their multiplicities, because each P is inserted after its own lookup.
- **The lookup counts exactly the subarrays ending at j − 1:** a subarray `a[i..j-1]` has sum x if and only if P(i) = P(j) − x, and the map's count for that value is the number of such i < j.
- **Every subarray is counted once:** each subarray has one last element, and is counted at that step only.

**Why positivity makes this heavier than it needs to be.** With every value at least 1, the prefix sums strictly increase: P(0) < P(1) < … < P(n). So every count in the map is 1, and the map is really a set of distinct values. More than that, the values arrive already sorted. A structure that exploits sorted order needs no hashing at all, which is where the next rung goes. The map earns its keep only when values can be zero or negative: that is [[cses-subarray-sums-ii|Subarray Sums II]], where this approach is the recommended one.

#### Dry run

Example 1: `2 4 1 2 7`, x = 7.

| i | a[i] | prefix after | Looks up prefix − 7 | Found count | count | Map after |
|---|---|---|---|---|---|---|
| 0 | 2 | 2 | −5 | – | 0 | {0: 1, 2: 1} |
| 1 | 4 | 6 | −1 | – | 0 | {0: 1, 2: 1, 6: 1} |
| 2 | 1 | 7 | 0 | 1 (the empty prefix: `a[0..2]`) | 1 | {0: 1, 2: 1, 6: 1, 7: 1} |
| 3 | 2 | 9 | 2 | 1 (`a[1..3]`) | 2 | {…, 9: 1} |
| 4 | 7 | 16 | 9 | 1 (`a[4..4]`) | 3 | {…, 16: 1} |

Prints 3. Every count in the map is 1, as positivity promises.

#### Java code

```java title="Approach 1: prefix sum + hash map of counts"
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
        long x = nextInt();

        Map<Long, Integer> seen = new HashMap<>(2 * n + 2);     // prefix sum -> how many boundaries have it
        seen.put(0L, 1);                                         // the empty prefix, before the first value
        long prefix = 0;                                         // up to 2 * 10^14: needs a long
        long count = 0;
        for (int i = 0; i < n; i++) {
            prefix += nextInt();
            count += seen.getOrDefault(prefix - x, 0);           // subarrays ending at i with sum x
            seen.merge(prefix, 1, Integer::sum);                 // insert after the lookup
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

**O(n) expected**, assuming the hash codes of the `Long` keys spread well over the buckets: n lookups and n insertions at O(1) each on average. If many keys shared a bucket, a plain chained table would degrade towards O(n) per operation; current Java `HashMap` implementations turn a crowded bucket into a balanced tree, which for comparable keys such as `Long` keeps an operation at about O(log n). That is implementation behaviour, not a guarantee of the `HashMap` API. Measured about 0.1 s for the whole program at n = 2 · 10^5 (best of 3 runs, wall clock including JVM start-up, OpenJDK 17).

#### Space complexity

**O(n) expected**: up to n + 1 entries, each a map node with a boxed `Long` and `Integer`, several tens of bytes per entry.

#### The bridge to the next approach

> "Positivity made every count 1 and handed me the prefix sums in increasing order. Searching a sorted array for one value is a binary search: deterministic, no boxing, no hashing assumption. I store the prefix sums in a `long[]` and, for each j, binary-search P(j) − x among P(0..j−1)."

### Approach 2: Sorted prefix sums and binary search

#### What I say out loud

> "Because every value is at least 1, the prefix sums are strictly increasing, so the prefix array is already sorted and has no repeats. For each right boundary j, at most one earlier boundary has P(i) = P(j) − x, and a binary search over `prefix[0..j-1]` finds it or proves it's absent. n binary searches: O(n log n), with no hashing."

#### Intuition

The hash map was a way to find "the earlier boundary with prefix sum P(j) − x". Sorted, duplicate-free data answers the same question with a [[a3-binary-search|binary search]], and positivity gives us that sorted order for free. No sort is needed.

#### Algorithm

1. Build `prefix[0..n]` as before.
2. For j from 1 to n: if `Arrays.binarySearch(prefix, 0, j, prefix[j] − x) ≥ 0`, `count++`.
3. Print `count`.

#### Why it is correct

- **The array is sorted with distinct values:** P(j) = P(j − 1) + a[j − 1] > P(j − 1) since a[j − 1] ≥ 1. So `binarySearch` is allowed (it requires a sorted range), and a found index is the only boundary with that value.
- **Each j counts exactly its subarrays:** `a[i..j-1]` sums to x if and only if P(i) = P(j) − x with i < j. Searching `prefix[0..j-1]` (the range `[0, j)`) looks at exactly the boundaries i < j. Since values are distinct there is at most one, and the search finds it if it exists.
- **Negative targets are harmless:** P(j) − x can be negative; every prefix sum is at least 0, so the search returns a negative "not found" index.

#### Dry run

Example 1: prefix = `[0, 2, 6, 7, 9, 16]`.

| j | P(j) | need = P(j) − 7 | Search in prefix[0..j−1] | Found at | count |
|---|---|---|---|---|---|
| 1 | 2 | −5 | [0] | – (returns −1) | 0 |
| 2 | 6 | −1 | [0, 2] | – (returns −1) | 0 |
| 3 | 7 | 0 | [0, 2, 6] | i = 0: `a[0..2]` | 1 |
| 4 | 9 | 2 | [0, 2, 6, 7] | i = 1: `a[1..3]` | 2 |
| 5 | 16 | 9 | [0, 2, 6, 7, 9] | i = 4: `a[4..4]` | 3 |

Prints 3.

#### Java code

```java title="Approach 2: sorted prefix sums + binary search"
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
        long x = nextInt();
        long[] prefix = new long[n + 1];                         // strictly increasing: every a_i >= 1
        for (int j = 1; j <= n; j++) prefix[j] = prefix[j - 1] + nextInt();

        long count = 0;
        for (int j = 1; j <= n; j++) {
            // At most one earlier boundary i < j has prefix[i] == prefix[j] - x.
            if (Arrays.binarySearch(prefix, 0, j, prefix[j] - x) >= 0) {
                count++;
            }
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

**O(n log n) in every case**: O(n) for the prefix sums, then n binary searches over at most n + 1 entries, O(log n) each. About 2 · 10^5 × 18 ≈ 3.6 · 10^6 steps. Measured about 0.1 s for the whole program at n = 2 · 10^5 (best of 3, wall clock, OpenJDK 17), the same as the hash map at this size.

#### Space complexity

**O(n)** for the `long[]` prefix array, 8 bytes per boundary.

#### The bridge to the next approach

> "Look at where the matches were found: i = 0, then 1, then 4. As j grows, P(j) − x grows, so the boundary I'm searching for only moves right. A search target that only moves right doesn't need a binary search: a second pointer that only moves forward will do. And if both pointers only move forward, I don't need the prefix array either; I can keep the sum between them."

### Approach 3: Two-pointer window (recommended)

#### What I say out loud

> "Two indices, left and right, and the sum of the window `a[left..right]`. I move right forward one step at a time and add the new value. While the sum is greater than x, I subtract `a[left]` and move left forward. After that the window is the longest one ending at right whose sum is at most x; if its sum is exactly x, that's the one subarray ending at right I'm counting. Each index enters once and leaves at most once: O(n) time, O(1) extra space."

#### Intuition

Fix the right end r. Because all values are positive, the sum of `a[l..r]` strictly decreases as l moves right. So among all starts, the sums are sorted, and at most one start gives exactly x. Call L(r) the first start whose window sum is at most x. Then:

```text
values      2   4   1   2   7          x = 7
            ^           ^
          left        right = 3       sum(0..3) = 9 > 7: drop the 2
                ^       ^
              left    right           sum(1..3) = 7 = x: count it
```

When r moves one step right, every window gains a positive value, so starts that were too far left (sum above x) are still too far left. L(r) never moves back. One left pointer that only moves forward visits every start at most once in total. This is the variable-size [[a2-sliding-window|sliding window]], and it works because of [[a2-two-pointers|two pointers]] moving in the same direction.

#### Algorithm

1. `left = 0`, `sum = 0` (a `long`), `count = 0`.
2. For each `right` from 0 to n − 1:
   1. `sum += a[right]`.
   2. While `sum > x`: `sum -= a[left]`, `left++`.
   3. If `sum == x`, `count++`.
3. Print `count`.

#### Why it is correct

Write S(l, r) for the sum of `a[l..r]`. Because every value is at least 1, for a fixed r, S(l, r) strictly decreases as l increases, and for a fixed l, S(l, r) strictly increases as r increases.

**Invariant: after step 2 at right end r, `sum` = S(left, r), `sum` ≤ x, and every start l < `left` has S(l, r) > x.**

- **It holds after the inner loop.** The loop only stops when `sum` ≤ x. Each start it dropped had a window sum above x at the moment it was dropped, for the current r.
- **Dropped starts stay useless.** If S(l, r) > x, then S(l, r') > S(l, r) > x for every later r' > r, since extending adds positive values. So a start dropped at an earlier right end still has a sum above x now, and the claim "every start before `left` is above x" carries over from one r to the next.
- **The loop never runs past `right`.** When `left` = right + 1 the window is empty with sum 0 < x (x ≥ 1), so the loop stops at the latest there.
- **Counting:** the subarrays ending at r with sum x have exactly one possible start, since the sums S(l, r) are strictly decreasing in l. Every start before `left` has sum above x, every start after `left` has a sum strictly smaller than S(left, r) ≤ x. So the only candidate is `left` itself, and the check `sum == x` counts it exactly when it qualifies.

Summing over all right ends counts each qualifying subarray once, at its last element.

**Where this breaks without positivity.** With a negative value, dropping the left element can raise the sum, and "too big now" no longer means "too big forever". Take `3 1` / `2 -1 2` (outside this problem's constraints): `2 -1` sums to 1, and so does `-1 2`, so the answer is 2. The window adds 2 (sum 2 > 1) and drops it (sum 0), adds −1 (sum −1), adds 2 (sum 1 = x, count 1), and prints 1. It never counts `a[0..1]`, because start 0 was dropped for being too big before the −1 arrived to bring its sum back down. That problem is [[cses-subarray-sums-ii|Subarray Sums II]], solved with Approach 1.

**The 25-second version to say to the interviewer:**

> "All values are positive, so for a fixed right end, the sum shrinks as the left end moves right, and at most one left end gives exactly x. I grow the window on the right; while the sum is above x, I drop from the left, which is safe because a start that is already too big stays too big when the window grows. Then I count the window if its sum is x. Each index enters and leaves once: O(n)."

#### Dry run

Example 1: `2 4 1 2 7`, x = 7.

| right | add | sum after adding | Dropped while sum > 7 | left after | sum after | sum == 7? | count |
|---|---|---|---|---|---|---|---|
| 0 | 2 | 2 | – | 0 | 2 | no | 0 |
| 1 | 4 | 6 | – | 0 | 6 | no | 0 |
| 2 | 1 | 7 | – | 0 | 7 | yes: `a[0..2]` | 1 |
| 3 | 2 | 9 | a[0] = 2 | 1 | 7 | yes: `a[1..3]` | 2 |
| 4 | 7 | 14 | a[1] = 4, a[2] = 1, a[3] = 2 | 4 | 7 | yes: `a[4..4]` | 3 |

Prints 3. At right = 4 the loop drops three values in a row, which is why it is a `while` and not an `if`.

#### Java code

```java title="Approach 3: two-pointer window (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        long x = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        int left = 0;
        long sum = 0;                    // sum of a[left..right]; at most x + 10^9 = 2 * 10^9
        long count = 0;
        for (int right = 0; right < n; right++) {
            sum += a[right];
            while (sum > x) {            // a start that is too big now stays too big later
                sum -= a[left];
                left++;
            }
            if (sum == x) {
                count++;                 // the only start for this right end that can work
            }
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

**O(n) in every case.** `right` takes n values. `left` only increases and never exceeds n, so the body of the `while` runs at most n times over the whole program, not per step: amortized O(1) per element. About 4 · 10^5 pointer moves at n = 2 · 10^5. Reading the input dominates. Measured under 0.1 s for the whole program at n = 2 · 10^5 (best of 3, wall clock including JVM start-up, OpenJDK 17).

#### Space complexity

**O(1) auxiliary space** beyond the input array: two indices, a sum and a count. Reading the values on the fly, the array could go too, but `left` needs to re-read old values, so it stays.

## 5. Comparison table

n is the array length.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every subarray from scratch | O(n³) | O(n³) | O(1) |
| Alt. Prefix sums, every pair | O(n²) | O(n²) | O(n) |
| 1. Prefix sum + hash map | O(n), if hash codes spread well | O(n²) for chained buckets; about O(n log n) with current Java tree buckets (not an API guarantee) | O(n), boxed entries |
| 2. Prefix sums + binary search | O(n log n) | O(n log n) | O(n) `long[]` |
| 3. Two-pointer window | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. From scratch | Nothing to get wrong | Cubic | Only as the baseline |
| Alt. Prefix pairs | Introduces the identity every later rung uses | Quadratic | As the step that explains prefix sums |
| 1. Hash map | Works with zero and negative values too; one pass | Expected bound only; boxing; ignores the positivity it was given | When values may be negative, as in Subarray Sums II |
| 2. Binary search | Deterministic, uses positivity, short | An extra log factor and an O(n) array | When the prefix array already exists, or for "at least x" variants |
| 3. Window | O(n), O(1) memory, no hashing, shortest code | Wrong as soon as a value can be ≤ 0 | The CSES submission and the interview answer |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, the window. It is linear in every case, needs no extra array and no hashing, and is about ten lines. Say out loud that it depends on positivity, and show that you know the fallback (Approach 1) for arrays with negatives.

**When another is better:** if the interviewer changes the problem to allow zero or negative values, switch to the hash map of prefix sums; the window and the binary search both rely on strictly increasing prefix sums. With zeros allowed but no negatives, the window can still be made to work, but it needs care with runs of zeros (section 10).

**Is it optimal?** In the worst case a correct algorithm must look at essentially every value, since any unread value could complete or break a subarray with sum x, so there is an Ω(n) worst-case lower bound. The window meets it. Stop there; at n = 2 · 10^5 the program's time is mostly reading input.

## 7. Interview script: code it and test it

### What I say while coding

> "`sum` is a `long`. After the inner loop it's at most x, and right after adding it's at most x + 10^9 = 2 · 10^9. That would just fit in an `int`, but a `long` removes the question, and it matters as soon as the limits change."

> "`while (sum > x)`, strictly greater: if the sum equals x, I want to count this window, not shrink it."

> "The loop can't run off the end: an empty window has sum 0 and x is at least 1."

> "I count after the shrinking, once per right end, because at most one start can work."

### Testing out loud

**Example 1** (the dry run above): 3.

**`4 2` / `1 1 1 1`:** right 0: sum 1. Right 1: sum 2, count 1. Right 2: sum 3 > 2, drop a[0], sum 2, count 2. Right 3: same, count 3. Prints 3.

**n = 1:** `1 5` / `5`: sum 5 = x, prints 1. `1 5` / `3`: prints 0.

**Every value larger than x:** `3 2` / `5 6 7`: each value is added and dropped at once (sum 0), never equal: prints 0.

**Total below x:** `3 100` / `1 2 3`: the sum reaches 6 and never shrinks or matches: prints 0.

**All ones, x = 1:** every element alone is a window: prints n.

**Overflow boundary:** `2 1000000000` / `1000000000 1000000000`. Right 0: sum 10^9 = x, count 1. Right 1: sum 2 · 10^9, the largest a window sum ever gets; drop the first, sum 10^9, count 2. Prints 2.

**Official tests:** every program on this page gives the official output on the 6 CSES tests stored with this site (all small, n ≤ 100), checked on a real JVM. The page's tests add n = 2 · 10^5 inputs for the fast approaches.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 1 min | Positive values, positions count separately, `long` sums |
| Ladder | 3 min | From scratch → prefix pairs → hash map → binary search → window, with costs |
| Choose | 1 min | The window, and say it depends on positivity |
| Code | 3 min | The loop, `while (sum > x)`, the count |
| Test | 3 min | Example, all ones, a value above x, values of 10^9 |

If stuck, fix a right end, write the sums for each start in a row, and ask what positivity says about that row.

## 9. Interviewer challenges

### About correctness

#### Why can you throw away the left element for good when the sum is too big?

**What they are testing:** the invariant, said precisely.

**How to reason:** what happens to that start's sum when the right end moves further?

**What I say:** "If `a[left..right]` already sums to more than x, then `a[left..r']` for any later r' adds more positive values, so it's still more than x. That start can never again give exactly x, so dropping it loses nothing."

**Nuance:** this is the step that fails with negative values: a later negative value could pull the sum back down to x.

#### There's a `while` inside a `for`. Why isn't it O(n²)?

**What they are testing:** amortized analysis.

**How to reason:** count the total moves of `left`, not the moves per iteration.

**What I say:** "`left` only increases and stops at n, so across the whole run the `while` body executes at most n times. Together with n steps of `right` that's at most 2n pointer moves."

**Nuance:** a single iteration can move `left` many times (three times at right = 4 in the dry run), but that is paid for by earlier iterations that moved it zero times.

### About the design

#### Why not the hash map of prefix sums? It's the standard technique.

**What they are testing:** whether you use the constraints you're given.

**How to reason:** what does positivity give that the map doesn't use?

**What I say:** "The map is correct here and is what I'd use with negatives. But positivity makes the prefix sums strictly increasing, so every count is 1 and the map stores a sorted set. The window uses the same fact more directly: O(n) guaranteed, no boxing, no hashing assumption, O(1) extra memory."

**Nuance:** on judges that include inputs designed to collide in hash tables, a deterministic solution also removes a risk; CSES tests are fixed, so here it is mainly about speed and memory.

#### Could the answer overflow?

**What they are testing:** bounding the output.

**How to reason:** how many qualifying subarrays can end at one position?

**What I say:** "At most one per right end, because the sums for different starts are all different. So the answer is at most n = 2 · 10^5 and fits in an `int`. The prefix sums are what need a `long`: they reach 2 · 10^14. The window sum stays at most 2 · 10^9, which fits in an `int` with little room to spare."

**Nuance:** in [[cses-subarray-sums-ii|Subarray Sums II]], where zeros are allowed, n zeros with x = 0 make every one of the n(n + 1)/2 ≈ 2 · 10^10 subarrays count, so there the count itself needs a `long`.

## 10. Follow-up questions the interviewer might ask

**"Values may be negative."**
The window and the binary search break. Use the prefix-sum hash map (Approach 1): O(n) expected. That is [[cses-subarray-sums-ii|Subarray Sums II]] and [[nc-subarray-sum-equals-k|Subarray Sum Equals K]].

**"Values may be zero, but not negative."**
Sums are now only non-decreasing, so several starts can give x for one right end (`0 0 3`, x = 3 has three). The window still works if, after shrinking past values above x, you count how many starts in a row give x; simpler is the hash map. O(n) either way (expected for the map).

**"Count subarrays with sum at most x."**
Same window: after shrinking, every start from `left` to `right` works, so add `right − left + 1`. O(n). The count can reach n(n + 1)/2 ≈ 2 · 10^10, so it needs a `long`.

**"Find the shortest subarray with sum at least x."**
The shrinking window that records the length while the sum is at least x: [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]]. O(n).

**"Count subarrays whose sum is divisible by n."**
Remainders of prefix sums, counted in an array: [[cses-subarray-divisibility|Subarray Divisibility]]. O(n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the window when values can be negative.** It drops starts that a later negative value would have made valid again. On `3 1` / `2 -1 2` it prints 1 instead of 2 (verified).
- **Thinking the prefix-sum hash map is required.** It is correct, but it ignores positivity and brings hashing and boxing for nothing.
- **Forgetting the empty prefix in the hash map.** Without `seen.put(0L, 1)`, subarrays that start at position 1 are never counted: the example prints 2 instead of 3 (verified).

### Implementation mistakes

> [!MISTAKE] `int` prefix sums
> A prefix sum reaches 2 · 10^14, far past `Integer.MAX_VALUE` = 2,147,483,647. In Approach 2 with an `int[]` prefix array, the sums wrap around to negative numbers, the array is no longer sorted, and the binary search returns nonsense: the second official test (100 values of 10^9, x = 10^9) prints 27 instead of 100 (verified). Prefix sums are `long`. The window sum, by contrast, never exceeds x + 10^9 = 2 · 10^9 and would fit in an `int`, but only just.

- **`if (sum > x)` instead of `while`.** One drop is not always enough: the example prints 2 instead of 3, because at right = 4 the sum 14 needs three drops (verified).
- **`while (sum >= x)`.** Shrinks the matching window before counting it: the example prints 0 (verified).
- **Reading with `Scanner`.** Much slower per token than `BufferedReader` with `StringTokenizer` at 2 · 10^5 numbers.

## 12. Pattern recognition

**The pattern:** a variable-size sliding window over positive values. Positivity makes window sums monotone in both ends, so "too big" is permanent for a start, and each pointer moves only forward.

**Signals in the problem statement:**

- "Subarray" (contiguous) and a condition on its sum.
- All values positive (here, "positive integers", 1 ≤ a_i).
- A target that only has to be compared with: equal, at most, at least.

**Related problems in this list:**

- [[cses-subarray-sums-ii|Subarray Sums II]]: the same count with negative values allowed, where only the prefix-sum hash map works.
- [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]]: the same window, minimising a length.
- [[cses-subarray-divisibility|Subarray Divisibility]]: prefix sums counted by remainder.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: a counting window where the condition is the number of distinct values.
- [[nc-subarray-sum-equals-k|Subarray Sum Equals K]]: the LeetCode version with negatives.

**Takeaway:** before reaching for prefix sums and a hash map, check the sign of the values. Positive values make sums monotone, and monotone sums mean a two-pointer window in O(n) and O(1) space.

## 13. 60-second revision card

**Key insight:** with positive values, a start whose window already sums above x stays above x forever, and at most one start per right end gives exactly x.

**Invariant:** after shrinking, `sum` = sum of `a[left..right]` ≤ x, and every start before `left` has a sum above x.

**Complexity:** O(n) time, O(1) extra space. Prefix + hash map is O(n) expected; prefix + binary search O(n log n).

**Code skeleton:**

```java title="Subarray Sums I, two-pointer window"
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
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) a[i] = Integer.parseInt(st.nextToken());
        int left = 0;
        long sum = 0, count = 0;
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

- `long` for prefix sums (2 · 10^14); the window sum peaks at 2 · 10^9, so keep it `long` as well and stop worrying.
- `while`, not `if`; `>`, not `>=`.
- Only for positive values: with negatives, use the prefix-sum hash map.

**What to say in one breath:** "All values are positive, so for a fixed right end the sum falls as the left end moves right and at most one start gives x. I grow the window on the right, drop from the left while the sum is above x, which is safe because a start that is too big stays too big, and count the window when the sum equals x. Each index enters and leaves once: O(n) time, O(1) space."
