---
problemId: cses-distinct-values-splits
title: Distinct Values Splits
source: cses
sourceUrl: https://cses.fi/problemset/task/3190
difficulty: medium
patterns: [additional, dynamic-programming, two-pointers, prefix-sums, hashing]
relatedLessons: [a11-1d-dp, a11-memoization, a2-prefix-suffix, a2-sliding-window, a2-hashing, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get an array of n integers. Cut it into contiguous segments, so that every element belongs to exactly one segment. A segment is allowed only if all its values are different. In how many ways can you cut the whole array into allowed segments? Print the number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4`, then `1 2 1 3`
- Output: `6`
- Why: these are the six ways. The segment `1 2 1` is never allowed, because it has two ones.

```text
[1] [2] [1] [3]
[1] [2] [1 3]
[1] [2 1] [3]
[1] [2 1 3]
[1 2] [1] [3]
[1 2] [1 3]
```

**Example 2** (an extra example)

- Input: `6`, then `2 5 2 2 7 5`
- Output: `12`
- Why: there must be a cut between the two neighbouring 2s. The left part `2 5 2` can be cut in 3 ways, and the right part `2 7 5` in 4 ways. That makes 3 · 4 = 12.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for each value.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct slow solution is not hard. The challenge is to make each step cheap.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. List all ways for `1 2 3` and for `1 2 1 3` by hand.
3. Write a slow solution, and count its steps for n = 200,000 different values.
4. Ask which numbers your solution adds up at each step, and which of them it also added up one step before.
5. Test with all values equal and with all values different.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the last segment only. If you know where it starts, what is left to count? The part before it is a smaller problem of the same kind.

> [!HINT] Hint 2: the kind of tool you need
> Store, for each length i, the number of ways to cut the first i values. For the next length, the last segment can start anywhere from some earliest place up to the end. So you add up a range of stored numbers without a gap. You know a tool that gives the sum of a range in one step.

> [!HINT] Hint 3: almost the whole plan
> Go from left to right. Keep `left`: the last segment may start right after place `left`, but not earlier. If the value at place i was seen before at place p, then `left` becomes the larger of `left` and p. The number of ways for i is the sum of the ways for left, left + 1, …, i − 1. Keep running totals of the ways, so that this sum is one subtraction. Add the modulus if the difference is negative. The empty beginning counts as one way.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 6 and Example 2 gives 12
- [ ] Equal values give 1
- [ ] Five different values give 16
- [ ] `1 2 2 1` gives 4
- [ ] The values 1 to 40, written twice, don't give a negative number

## 3. Interview script: understand the problem (≈3 min)

**Me:** The segments cover the whole array, in order, and I choose only where to cut. So with n elements there are n − 1 places for a cut, and without any rule there would be 2^(n − 1) ways?

**Interviewer:** Right. And the rule is that no segment contains a value twice.

**Me:** May the same value be in two different segments?

**Interviewer:** Yes. Look at the first way of the example: `[1]` is there twice.

**Me:** Then let me do `1 2 1 3` by the last segment. It can be `[3]`, `[1 3]` or `[2 1 3]`. `[1 2 1 3]` is not allowed.

```text
last segment     what is left     ways for the rest
[3]              1 2 1            3
[1 3]            1 2              2
[2 1 3]          1                1
                                 --
                                  6
```

**Interviewer:** Good. Is there always at least one way?

**Me:** Yes, n segments with one element each. So the answer is at least 1 before taking the remainder.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There can be 2^199999 ways, so I can't list them. Also n² = 4 · 10^10 is too much. |
| 1 ≤ x_i ≤ 10^9 | Too large for an array with one place per value. I need a hash map or sorting. |
| Answer modulo 10^9 + 7 | I take the remainder after each addition. After a subtraction, I must repair negative numbers. |
| Time limit 1 s | Each element should cost only a few steps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Segments are contiguous and cover everything | A way is a choice of cuts. |
| A value may be repeated in different segments | Only the inside of a segment matters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two ways are different if they cut at different places | `1 1 1` has only one way, and I count by places, not by contents. |
| The empty array has one way: no segment at all | It never appears as an input. But I need this value to start my table. |

### Edge cases I will keep in mind

- One value: `8`.
- All equal: `5 5 5 5`.
- All different: `1 2 3 4 5`.
- An old copy that is already cut off: `1 2 2 1`.
- Large values: `1000000000 1`.
- A subtraction that gets negative because of the modulus: 1 to 40, twice.
- The largest n.

## 4. Think out loud: from first idea to best solution

> "I try the first segment and let recursion do the rest. That lists all ways. But the rest depends only on where it starts, so the same questions come again. I store the answers in a table. Then each entry is a sum over a range of older entries, and the range is a window that moves to the right. With running totals, the sum is one subtraction."

### Approach 1: Try every first segment (too slow)

#### What I say out loud

> "The first segment starts at the beginning. I try all its allowed ends. For each of them, I count the ways for the rest, with the same function."

#### Intuition

`ways(from)` is the number of ways to cut the part of the array that starts at index `from`. In this code, indices start at 0. The first segment grows until a value would be there twice.

```mermaid title="All calls for 1 2 1 3: ways(from)"
flowchart TD
    A["ways(0) = 6"] -->|"[1]"| B["ways(1) = 4"]
    A -->|"[1 2]"| C["ways(2) = 2"]
    B -->|"[2]"| D["ways(2) = 2"]
    B -->|"[2 1]"| E["ways(3) = 1"]
    B -->|"[2 1 3]"| F["ways(4) = 1"]
    D -->|"[1]"| G["ways(3) = 1"]
    D -->|"[1 3]"| H["ways(4) = 1"]
    G -->|"[3]"| I["ways(4) = 1"]
    E -->|"[3]"| J["ways(4) = 1"]
    C -->|"[1]"| K["ways(3) = 1"]
    C -->|"[1 3]"| L["ways(4) = 1"]
    K -->|"[3]"| M["ways(4) = 1"]
```

Each path from the top to a box `ways(4)` is one way to cut. There are six such boxes. Notice that the call `ways(2)` is there twice, with the same calls below it.

#### Algorithm

1. `ways(n)` = 1: nothing is left, so one way is complete.
2. `ways(from)`: for `end` = `from`, `from + 1`, …: stop if x[end] is already in the segment. Otherwise add `ways(end + 1)`.
3. Print `ways(0)`.

#### Why it is correct

Every way has exactly one first segment, and this segment is allowed. The rest is a way to cut the remaining part. So the sum over all allowed first segments counts each way once. If x[end] repeats a value, all longer segments also contain this repetition. So the loop may stop.

#### Dry run

Example 1, `1 2 1 3`. The rows are the finished calls, in the order in which they finish the first time.

| Call | First segments that are tried | Result |
|---|---|---|
| `ways(4)` | none, nothing is left | 1 |
| `ways(3)` | `[3]` | 1 |
| `ways(2)` | `[1]`, `[1 3]` | 1 + 1 = 2 |
| `ways(1)` | `[2]`, `[2 1]`, `[2 1 3]` | 2 + 1 + 1 = 4 |
| `ways(0)` | `[1]`, `[1 2]`, then 1 repeats | 4 + 2 = 6 |

There were 13 calls for these five different questions.

#### Java code

```java title="Approach 1: try every first segment (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        System.out.println(ways(x, 0));
    }

    /** The number of ways to split x[from..n-1]. */
    static int ways(int[] x, int from) {
        if (from == x.length) return 1;                     // nothing left: one finished split
        Set<Integer> segment = new HashSet<>();
        int total = 0;
        for (int end = from; end < x.length; end++) {
            if (!segment.add(x[end])) break;                // x[end] would be in the segment twice
            total = (total + ways(x, end + 1)) % MOD;
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n)** calls in the worst case. If all n values are different, I counted 64 calls for n = 6, 4,096 for n = 12 and 1,048,576 for n = 20. Each call does at least a constant amount of work, and the calls and their segments grow together: every step of a loop, except the last one, starts a new call.

#### Space complexity

**O(n)**. The recursion is up to n + 1 calls deep. Each open call has its own set, but a deeper call starts behind the segment of the call above it. So the open sets hold different places of the array, at most n together.

#### The bridge to the next approach

> "`ways(2)` was worked out twice. The result depends only on `from`, not on how I came there. There are only n + 1 different questions. So I store each answer. This is dynamic programming. And if I store the answers in a table anyway, I can fill it with a loop, without a deep recursion."

### Approach 2: A table over the length (too slow)

#### What I say out loud

> "ways[i] is the number of ways to cut the first i values. I look at the last segment now. It ends at place i. I let it grow to the left as long as its values are different. If it starts after place j, the part before it has ways[j] ways."

#### Intuition

This is the same idea as before, seen from the other end. I use beginnings of the array instead of ends, because then I can fill the table from left to right while I read. If tables like this are new to you, begin with [[cses-dice-combinations|Dice Combinations]].

From here on, places are counted from 1. So ways[i] belongs to the places 1 to i. This is the step for i = 6 in Example 2:

```text
place        1   2   3   4   5   6
x            2   5   2   2   7   5

ways[0..5]   1   1   2   3   3   6
                         ^   ^   ^
                       j = 3 j = 4 j = 5

last segment [5]         j = 5     ways 6
             [7 5]       j = 4     ways 3
             [2 7 5]     j = 3     ways 3
             [2 2 7 5]   not allowed
                                   ways[6] = 12
```

#### Algorithm

1. `ways[0] = 1`: the empty beginning can be cut in one way, with no segment.
2. For i = 1 to n: start with an empty set. For j = i − 1, i − 2, …, 0: the value at place j + 1 joins the last segment. If it is already there, stop. Otherwise add `ways[j]` to `ways[i]`.
3. Print `ways[n]`.

#### Why it is correct

**What an entry means:** ways[i] is the number of allowed ways to cut the first i values.

Every way for the first i values has exactly one last segment, with the places j + 1 to i for some j. The part before it is any allowed way for the first j values. So the total is the sum of ways[j] over all j for which the last segment is allowed. If the segment from j + 1 has a repetition, every longer one has it too. So the loop may stop there. All entries that are read are already complete, because j < i.

#### Dry run

Example 2, `2 5 2 2 7 5`.

| i | Values of j that are used | The loop stops because | `ways[i]` |
|---|---|---|---|
| 1 | 0 | start of the array | 1 |
| 2 | 1, 0 | start of the array | 1 + 1 = 2 |
| 3 | 2, 1 | the 2 at place 1 repeats | 2 + 1 = 3 |
| 4 | 3 | the 2 at place 3 repeats | 3 |
| 5 | 4, 3 | the 2 at place 3 repeats | 3 + 3 = 6 |
| 6 | 5, 4, 3 | the 2 at place 3 repeats | 6 + 3 + 3 = 12 |

It prints 12.

#### Java code

```java title="Approach 2: a table over the length (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        System.out.println(fillTable(x));
    }

    static int fillTable(int[] x) {
        int n = x.length;
        int[] ways = new int[n + 1];                        // ways[i] = splits of the first i values
        ways[0] = 1;
        for (int i = 1; i <= n; i++) {
            Set<Integer> segment = new HashSet<>();
            for (int j = i - 1; j >= 0; j--) {              // the last segment has the places j + 1..i
                if (!segment.add(x[j])) break;              // place j + 1 is x[j]
                ways[i] = (ways[i] + ways[j]) % MOD;
            }
        }
        return ways[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The sum of two remainders is at most 2,000,000,012, which is still below the limit of `int`, 2,147,483,647.

#### Time complexity

**O(n · L) expected**, where L is the length of the longest allowed segment, and assuming that the hash codes spread well. If all values are different, L = n and there are n(n + 1)/2 steps. For n = 10,000 the program took between 1.1 and 2.2 seconds on my laptop. For n = 200,000 it has 400 times as many steps.

#### Space complexity

**O(n)** for the table and the set.

#### The bridge to the next approach

> "Look at the used values of j: 5, 4, 3 for i = 6, and 4, 3 for i = 5. It is always a range without a gap, from i − 1 down to some smallest j. From one step to the next, only the ends of the range change. So I need two things: the smallest j without a loop, and the sum of a range without a loop. The first one comes from the last place of each value. The second one is what prefix sums are for."

### Approach 3: Prefix sums over a moving window (recommended)

#### What I say out loud

> "I keep `left`, the smallest allowed j. If the value at place i was last seen at place p, the last segment must start after p, so left becomes the maximum of left and p. Then ways[i] is the sum of ways[left] to ways[i − 1]. I store running totals of the ways, so this sum is one subtraction, modulo 10^9 + 7."

#### Intuition

**The window.** The last segment has the places j + 1 to i. It is allowed if no value repeats, and a longer segment can only be worse. So all j from some `left` to i − 1 are allowed. When i moves one place to the right, a new repetition can come only from the new value. Its nearest copy is at place p. So j must be at least p. And the old limit still holds.

```text
Example 2          1   2   3   4   5   6
x                  2   5   2   2   7   5
p (copy before)    -   -   1   3   -   2
left               0   0   1   3   3   3
```

Look at i = 6. The last 5 was at place 2, but `left` stays 3, because of the two 2s at the places 3 and 4. That's why I take the maximum.

This moving range is a **sliding window** (see [[a2-sliding-window|Sliding Window]]), the same one as in [[cses-distinct-values-subarrays|Distinct Values Subarrays]]. There, each allowed start counts 1. Here, it counts the ways for everything before it.

**The sum.** Let before[i] = ways[0] + … + ways[i − 1]. These running totals are called **prefix sums**. The sum over a range is the difference of two totals:

```text
ways               1    1    2    3    3    6
index j            0    1    2    3    4    5
before[6]        [------------------------------]      = 16
before[3]        [-------------]                       =  4
ways[6]                         [---------------]      = 12
```

So the step for i = 6 needs two reads and one subtraction. The array `ways` itself is no longer needed.

#### Algorithm

1. `before[0] = 0`, `before[1] = 1` (this is ways[0] = 1), `left = 0`, and an empty map `last`.
2. For i = 1 to n: read x. If x was seen before at place p, set `left = max(left, p)`. Store i as the last place of x.
3. `ways = before[i] - before[left]`, modulo 10^9 + 7. Then `before[i + 1] = before[i] + ways`, also modulo.
4. Print the last `ways`.

#### Why it is correct

**Invariant for `left`:** after step i, the segment j + 1..i has no repetition exactly for left ≤ j < i.

- Before step 1 nothing has to be shown. Assume that it's true for i − 1.
- The segment j + 1..i is allowed exactly if j + 1..i − 1 is allowed (or empty), and x_i is not in it. The first part means j ≥ old `left`. The second part means that the nearest copy p is not in it, so j ≥ p. Both together are j ≥ max(old `left`, p).

**The sum is right.** By Approach 2, ways[i] is the sum of ways[j] over the allowed j. These are left, …, i − 1. In before[i] − before[left], exactly these terms are left over.

**The modulus.** Remainders may be added and subtracted, and the result has the right remainder. But the difference of two remainders can be negative, since `before[i]` may have been reduced and `before[left]` not. Adding 10^9 + 7 before `%` repairs that.

**The 30-second version to say to the interviewer:**

> "ways[i] counts the cuts of the first i values. The last segment can start after any place j from left to i − 1, where left is the furthest place that would bring a repetition. The new value moves left to its previous place, if that is further right. So ways[i] is the sum of a range of older entries. With prefix sums, that's one subtraction. One pass, a hash map for the last places, and care for negative remainders."

#### Dry run

Example 2, `2 5 2 2 7 5`.

| i | x | p | `left` | `before[i] - before[left]` | `ways` | `before[i + 1]` |
|---|---|---|---|---|---|---|
| 1 | 2 | none | 0 | 1 − 0 | 1 | 2 |
| 2 | 5 | none | 0 | 2 − 0 | 2 | 4 |
| 3 | 2 | 1 | 1 | 4 − 1 | 3 | 7 |
| 4 | 2 | 3 | 3 | 7 − 4 | 3 | 10 |
| 5 | 7 | none | 3 | 10 − 4 | 6 | 16 |
| 6 | 5 | 2 | 3 | 16 − 4 | 12 | 28 |

Example 1, `1 2 1 3`:

| i | x | p | `left` | `before[i] - before[left]` | `ways` | `before[i + 1]` |
|---|---|---|---|---|---|---|
| 1 | 1 | none | 0 | 1 − 0 | 1 | 2 |
| 2 | 2 | none | 0 | 2 − 0 | 2 | 4 |
| 3 | 1 | 1 | 1 | 4 − 1 | 3 | 7 |
| 4 | 3 | none | 1 | 7 − 1 | 6 | 13 |

The programs print 12 and 6.

#### Java code

```java title="Approach 3: prefix sums over a moving window (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Map<Integer, Integer> last = new HashMap<>(2 * n);  // value -> place where it was seen last
        int[] before = new int[n + 2];                      // before[i] = ways[0] + ... + ways[i - 1]
        before[1] = 1;                                      // ways[0] = 1
        int left = 0;                                       // the last segment may start at left + 1, not earlier
        int ways = 1;
        for (int i = 1; i <= n; i++) {
            Integer p = last.put(read(in), i);
            if (p != null) left = Math.max(left, p);
            ways = (before[i] - before[left] + MOD) % MOD;  // ways[left] + ... + ways[i - 1]
            before[i + 1] = (before[i] + ways) % MOD;
        }
        System.out.println(ways);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`last.put(x, i)` stores the new place and returns the old one, or `null` if x is new.

#### Time complexity

**O(n) expected**, assuming that the hash codes spread well. Each element costs one map operation and a few additions. For n = 200,000 random values the program took about 0.16 seconds on my laptop, with the start of the JVM.

In the worst case, many values fall into one bucket of the map. Today's Java turns such a bucket into a balanced tree. Then an operation costs about O(log n). That is how `HashMap` is implemented, not a promise.

#### Space complexity

**O(n)** for `before` and the map.

#### The bridge to the next approach

> "One thing depends on chance here: the hash map. If the interviewer wants a guarantee, I replace the values by their ranks in sorted order. Then the last places fit into an array. And since the window only moves to the right, I can also keep its sum as one running number."

### Alternative: Ranks and one running sum

#### What I say out loud

> "I sort a copy of the values. The rank of a value is its position in the sorted copy. So the last places are an array. The window sum gets the newest entry added, and entries that fall out on the left are subtracted."

#### Intuition

A value up to 10^9 is too large as an array index, but there are at most n different values. Replacing each value by its position in the sorted array is called **coordinate compression**. Equal values must get the same number, and that's all that I need here.

```text
sorted copy of Example 2     2  2  2  5  5  7
index                        0  1  2  3  4  5
Arrays.binarySearch finds          2     4  5
```

The search may find any of several equal entries. But it does the same steps each time for the same value, so equal values always get the same index.

This version is useful if a worst-case guarantee is wanted, or if the map is too large.

#### Algorithm

1. Read x, and sort a copy.
2. `ways[0] = 1`, `window = 1`, `left = 0`, `last` full of zeros.
3. For i = 1 to n: find the rank of the value. While `left < last[rank]`: subtract `ways[left]` from `window` and increase `left`. Store `last[rank] = i`.
4. `ways[i] = window`. Then add `ways[i]` to `window`.
5. Print `ways[n]`.

#### Why it is correct

`left` moves to the same place as in Approach 3. If `last[rank]` is not larger than `left`, the loop doesn't run, and this is the maximum. **Invariant:** when `ways[i]` is set, `window` = ways[left] + … + ways[i − 1]. Entries leave it exactly when `left` passes them, and each new entry is added once.

#### Dry run

Example 2. `window` is shown after the new entry was added.

| i | rank | `left` | `ways[i]` | `window` |
|---|---|---|---|---|
| 1 | 2 | 0 | 1 | 2 |
| 2 | 4 | 0 | 2 | 4 |
| 3 | 2 | 1 | 3 | 6 |
| 4 | 2 | 3 | 3 | 6 |
| 5 | 5 | 3 | 6 | 12 |
| 6 | 4 | 3 | 12 | 24 |

#### Java code

```java title="Alternative: ranks and one running sum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        int[] last = new int[n];                            // last[r] = place of the value with rank r, 0 = none
        int[] ways = new int[n + 1];
        ways[0] = 1;
        int left = 0;
        int window = 1;                                     // ways[left] + ... + ways[i - 1]
        for (int i = 1; i <= n; i++) {
            int rank = Arrays.binarySearch(sorted, x[i - 1]);           // equal values get the same rank
            for (; left < last[rank]; left++) window = (window - ways[left] + MOD) % MOD;
            last[rank] = i;
            ways[i] = window;
            window = (window + ways[i]) % MOD;
        }
        System.out.println(ways[n]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n)** for sorting and for n binary searches. The window part is O(n): `left` only grows, so all rounds of the inner loop together are at most n. For n = 200,000 random values it took about 0.2 seconds on my laptop.

#### Space complexity

**O(n)** for the sorted copy, `last` and `ways`.

## 5. Comparison table

n is the length of the array, and L the length of the longest segment without a repetition. "Expected" assumes that hash codes spread well. The worst case uses the tree buckets of today's `HashMap`, which is an implementation detail.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every first segment | O(2^n) | O(2^n · log n) | O(n) |
| 2. Table over the length | O(n · L) | O(n² log n) | O(n) |
| 3. Prefix sums, moving window | O(n) | O(n log n) | O(n) |
| Alternative: ranks, running sum | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every first segment | Follows the definition | Doubles with each new value | To test other programs, n up to about 15 |
| 2. Table over the length | Easy to explain; shows the window | Quadratic if values rarely repeat | If segments are short by the rules |
| 3. Prefix sums, moving window | One pass, few lines | Negative remainders, border of the window | The answer in an interview |
| Alternative: ranks, running sum | No hashing | Needs all values first; sorting | If a guarantee is asked |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 2 first, with the meaning of ways[i]. The step to Approach 3 is then one sentence: "the used entries are a range, and its left end only moves to the right."

**Is it optimal?** One changed value can change the answer. So in the worst case, essentially all n values must be read, and O(n) is the best possible order.

**When another one is better in practice:** if the input may be chosen against hash maps, take the ranks. If segments may have at most, say, 20 elements, Approach 2 is as good and shorter.

**Where to stop:** after Approach 3. The array `before` can't be dropped easily, because `left` may point far back.

## 7. Interview script: code it and test it

### What I say while coding

> "`before` has n + 2 places. before[i] is the sum of the ways for all lengths smaller than i, so before[1] is ways[0] = 1."

> "`left` can only grow, so I take the maximum. A copy that is already cut off must not pull it back."

> "I add the modulus before `%`. In Java, the remainder of a negative number is negative or zero."

> "The numbers in `before` are below 10^9 + 7. A difference plus the modulus, or a sum of two of them, stays below 2^31. So `int` works."

### Testing out loud

**A normal case, Example 1:** `left` is 0, 0, 1, 1. `ways` is 1, 2, 3, 6. It prints `6`. Correct.

**One value, `8`:** 1 − 0 = 1. It prints `1`. Correct.

**All equal, `5 5 5 5`:** `left` is 0, 1, 2, 3, always i − 1. So there is one choice each time, and `ways` stays 1. It prints `1`. Correct.

**All different, `1 2 3 4 5`:** `left` stays 0. `ways` is 1, 2, 4, 8, 16. It prints `16`. Correct: 2^4, since every cut is free.

**An old copy that is cut off, `1 2 2 1`:** at i = 3, `left` becomes 2. At i = 4, the last 1 is at place 1, and `left` stays 2. `ways` is 1, 2, 2, 4. It prints `4`. Correct: `[1 2]` or `[1] [2]`, and then `[2 1]` or `[2] [1]`.

**Large values, `1000000000 1`:** it prints `2`. Correct.

**A negative difference, 1 to 40 twice:** it prints `254214756`. Without the added modulus, the program prints `-745785251`. These two differ by 10^9 + 7. Correct.

**The largest input:** for the values 1 to 200,000 it prints `87947641`. That is 2^199999 modulo 10^9 + 7, which I computed separately. For 200,000 equal values it prints `1`.

**Official tests:** the site stores two CSES tests for this problem, with n = 4 and n = 10. All programs on this page pass them. I also compared them with a separate program that tries every set of cuts, on random arrays with up to 12 values. For longer arrays I compared with a plain table.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Segments cover all, values may repeat in different segments |
| Recursion | 5 min | First segment, repeated questions |
| Table | 7 min | Meaning of ways[i], last segment, O(n²) |
| Window and prefix sums | 9 min | `left` with the maximum, one subtraction |
| Code | 6 min | One loop |
| Test | 6 min | `1 2 2 1`, equal, different, negative remainder |
| Challenges and follow-ups | 7 min | Hashing, other rules for segments |
| Reserve | 2 min | |

**Where the time should go:** into the exact meaning of `before[i]` and `left`. Most mistakes here are off by one.

**If you get stuck:**

1. Write the table for `1 2 1 3` by hand, and mark which older entries each new entry uses.
2. If the prefix sums confuse you, keep one running sum of the window as in the alternative. Add on the right, subtract on the left.
3. If the borders confuse you, say in words: "j is the number of elements before the last segment". Then j ≥ p follows.

## 9. Interviewer challenges

### About the idea

#### Why does the last segment give every way exactly once?

**What they are testing:** whether you can justify a counting formula.

**How to reason:** show that every way belongs to exactly one term of the sum, and that each term counts only valid ways.

**What I say:** "Each way to cut the first i values has one last segment, so it has one j. For this j, the cuts before are a valid way for the first j values. The other way round, a valid way for j values plus an allowed last segment is a valid way for i values. So there's a one-to-one match between the ways and the pairs that I add up."

**Nuance:** this needs ways[0] = 1. It stands for the case that the last segment is the whole beginning.

#### Why is the maximum needed for left?

**What they are testing:** whether you see that two different values can set the limit.

**How to reason:** find an input where the previous copy of the new value lies before `left`.

**What I say:** "Take 1 2 2 1. At the second 2, left becomes 2. The last 1 has its copy at place 1. Without the maximum, left would go back to 1, and the segment 2 2 1 would be counted. That gives 5 instead of 4."

**Nuance:** Example 1 doesn't show this bug. Without the maximum it still prints 6.

### About the code

#### When can the difference of the prefix sums be negative?

**What they are testing:** whether you understand the modulus, or only add it by habit.

**How to reason:** the true sums only grow. But the stored numbers are remainders.

**What I say:** "before[i] is really larger than before[left]. But after taking remainders, before[i] may have passed 10^9 + 7 and started again from a small number. If `left` is 0, it can't happen, because before[0] is 0. So a test with only different values doesn't find the bug. I need long runs of different values and then a repetition."

**Nuance:** if I left the negative number in the table, some later results would still have the right remainder, but with the wrong sign. The printed answer must be between 0 and 10^9 + 6.

#### What if someone attacks the hash map?

**What they are testing:** the difference between expected and guaranteed time.

**How to reason:** separate the map from the rest of the algorithm. Everything else is deterministic.

**What I say:** "The map only finds the previous equal value. I can sort the values and use ranks instead. That is O(n log n) without any assumption about hash codes. In Java, crowded buckets become trees, so I'm not very worried. But that's an implementation detail."

**Nuance:** the ranks need all values before the first step. The version with the map can work on a stream.

## 10. Follow-up questions the interviewer might ask

**"What is the smallest number of segments?"**
Make each segment as long as possible, and cut when a value repeats. This greedy choice is right, because ending a segment later never hurts the rest. O(n) expected time, O(n) space.

**"How many ways are there with exactly k segments?"**
Use one table per number of segments: ways[s][i] is the sum of ways[s − 1][j] over the same window. The window doesn't depend on s. O(n · k) time, and O(n) space if you keep only two rows.

**"A segment may have at most L elements."**
Then also j ≥ i − L. So `left = max(left, p, i - L)`. Still O(n) expected time and O(n) space.

**"A segment may contain each value up to two times."**
The window idea still works, because a longer segment is only worse. For each value, remember its last two places, and use the older one as p. O(n) expected time, O(n) space.

**"Count the segments without a repetition, not the ways to cut."**
Then each allowed start counts 1, so step i adds i − left. O(n) expected time, O(n) space. See [[cses-distinct-values-subarrays|Distinct Values Subarrays]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting allowed segments instead of ways.** Adding i − left in each step answers a different question.
- **Going back with `left`.** Without the maximum, `1 2 2 1` gives 5 instead of 4, and Example 2 gives 14 instead of 12 (verified).
- **Skipping a repeated value instead of stopping.** In Approach 2 with `continue` instead of `break`, Example 2 gives 15 (verified). A longer segment can't become valid again.

### Implementation mistakes

> [!MISTAKE] Forgetting that a difference of remainders can be negative
> With `(before[i] - before[left]) % MOD`, the values 1 to 40, written twice, give `-745785251` instead of `254214756` (verified). All small examples look right.

- **Forgetting the empty beginning.** With `before[1] = 0`, every answer is 0 (verified for both examples).
- **A border that is wrong by one.** With `p - 1` instead of p, Example 1 gives 8 instead of 6 (verified): the segment may contain the old copy.
- **No modulus at all.** For the values 1 to 33 the program prints `0` instead of `294967268` (verified). 2^32 is 0 in `int` arithmetic.
- **Recursion for large n.** A recursion with stored answers is as deep as n. With 200,000 values that can overflow the stack. The loop has no such problem.

## 12. Pattern recognition

**The pattern:** a table over beginnings of the array, where each entry is the sum of a window of older entries. The window only moves to the right, so prefix sums make each step O(1).

**Signals in the problem statement:**

- "In how many ways can you cut the array into segments".
- A segment is judged on its own, without the others.
- If a segment is allowed, all shorter ones inside it are allowed too.
- The answer is asked modulo a prime, and n is about 10^5.

**Related problems in this list:**

- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: the same window, but it counts segments.
- [[cses-distinct-values-sum|Distinct Values Sum]]: the last place of each value, used for a sum over all subarrays.
- [[cses-dice-combinations|Dice Combinations]]: each entry is the sum of the last six entries.
- [[nc-decode-ways|Decode Ways]]: ways to cut a text into numbers.
- [[nc-word-break|Word Break]]: asks whether a cut into allowed words exists.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: lists all cuts, with a different rule for the segments.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the same moving left border.

**Takeaway:** for "in how many ways can I cut", look at the last segment. If its possible starts form a range, prefix sums remove the inner loop.

## 13. 60-second revision card

**Key insight:** ways[i] is the sum of ways[j] for all j from `left` to i − 1, where `left` is the smallest j that keeps the last segment free of repetitions.

**Invariant:** after step i, the segment j + 1..i has no repetition exactly for left ≤ j < i, and before[i + 1] = ways[0] + … + ways[i], modulo 10^9 + 7.

**Complexity:** O(n) expected time, O(n) space.

**Code skeleton:**

```java title="Distinct Values Splits with prefix sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Map<Integer, Integer> last = new HashMap<>(2 * n);
        int[] before = new int[n + 2];
        before[1] = 1;
        int left = 0, ways = 1;
        for (int i = 1; i <= n; i++) {
            Integer p = last.put(read(in), i);
            if (p != null) left = Math.max(left, p);
            ways = (before[i] - before[left] + MOD) % MOD;
            before[i + 1] = (before[i] + ways) % MOD;
        }
        System.out.println(ways);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `left` needs the maximum.
- Add the modulus after the subtraction.
- ways[0] = 1.
- Test `1 2 2 1`.

**What to say in one breath:** "I count the ways for the first i values by the last segment. It may start after any place from left to i − 1, and left jumps to the previous copy of the new value, but never back. So each count is the sum of a window of older counts. With prefix sums that's one subtraction modulo 10^9 + 7, and I repair negative results."
