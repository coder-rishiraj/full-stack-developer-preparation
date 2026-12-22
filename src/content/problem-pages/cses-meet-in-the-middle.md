---
problemId: cses-meet-in-the-middle
title: Meet in the Middle
source: cses
sourceUrl: https://cses.fi/problemset/task/1628
difficulty: medium
patterns: [advanced, meet-in-the-middle, two-pointers, sorting, hash-map, backtracking]
relatedLessons: [a9-subsets, a9-pruning, a2-two-pointers, a2-hashing, a13-bitmasking]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get n numbers and a target x. Count the ways to choose some of the numbers so that they add up to exactly x.

A way is a choice of positions. If a value occurs twice, taking the first copy and taking the second copy are two different ways.

**Example 1**

- Input: `4 5`, then `1 2 3 2`
- Output: `3`
- Why: 2 + 3 with the first 2, 3 + 2 with the second 2, and 1 + 2 + 2.

**Example 2** (an extra example)

- Input: `4 2`, then `1 1 1 1`
- Output: `6`
- Why: any two of the four positions work, and there are six pairs.

**What the problem statement guarantees**

- 1 ≤ n ≤ 40.
- 1 ≤ x ≤ 10^9.
- Each number is an integer from 1 to 10^9.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Compute how many choices there are for n = 20 and for n = 40. How long would it take to try them all?
3. Solve Example 1 by hand, but look at the first two numbers and at the last two numbers separately.
4. Write the program. Test it with many equal numbers.

> [!HINT] Hint 1: a small nudge
> 2^40 is far too many. But 2^20 is only about a million. Where could a problem of size 20 come from?

> [!HINT] Hint 2: the kind of tool you need
> Every choice consists of a part from the first 20 numbers and a part from the last 20. Write down all sums of each part. If the first part adds up to a, you know exactly which sum you need from the second part.

> [!HINT] Hint 3: almost the whole plan
> Sort both lists of sums. Put one pointer at the start of the first list and one at the end of the second. If the two sums together are too small, move the first pointer. If they are too large, move the second one. If they match, count how often each of the two values occurs in its list, and multiply the two counts.

**Check yourself before revealing the walkthrough**

- [ ] `1 1 1 1` with x = 2 gives 6, not 4 and not 3
- [ ] I know how large the answer can get for n = 40, and which type I need
- [ ] A target that is larger than the sum of all numbers gives 0
- [ ] I can say how much memory my lists need

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the subsets with sum x. If the array has two equal numbers, do I count subsets of values or of positions?

**Interviewer:** Positions. In `1 2 3 2` with x = 5, the answer is 3.

**Me:** So 2 + 3 counts twice, once for each 2, and 1 + 2 + 2 is the third way. Good. Each number can be used at most once?

**Interviewer:** Yes.

**Me:** All numbers are positive, and so is x? Then the empty subset never counts.

**Interviewer:** Right. Everything is between 1 and 10^9.

**Me:** And n?

**Interviewer:** Up to 40.

**Me:** 2^40 is about 10^12, so I can't try all subsets. A table over all sums up to x would have 10^9 entries, and I would update it 40 times. That's too much as well. So 40 is an unusual limit: too large for trying everything, but half of it isn't.

**Interviewer:** How large can the answer be?

**Me:** Let me take 40 ones and x = 20. Every choice of 20 positions works. That's 40 over 20, about 1.4 · 10^11. So the count needs a `long`. It also tells me something else: I can't find the solutions one by one. I have to count many of them at once.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 40 | 2^40 ≈ 1.1 · 10^12 subsets are too many. 2^20 ≈ 10^6 is fine. |
| 1 ≤ x ≤ 10^9 | A table with one entry per sum is too large and too slow. |
| 1 ≤ t_i ≤ 10^9 | All numbers are positive. The sum of 20 of them reaches 2 · 10^10, so sums need `long`. |
| Time limit 1 s, memory limit 512 MB | About 10^8 simple steps as a rough guide. A few million numbers in memory are no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal numbers at different positions count separately | I must not remove duplicates. Equal sums must be counted as often as they occur. |
| Each number is used at most once | It is a choice of positions, in or out. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The exact count is wanted, not a remainder after division | The statement doesn't mention a modulus. The largest answer, 137,846,528,820, fits in a `long`. |

### Edge cases I will keep in mind

- One number: `1 1` / `1` gives 1, and `1 3` / `5` gives 0.
- x is larger than the sum of all numbers: 0.
- x is the sum of all numbers: 1.
- Many equal numbers: `1 1 1 1` with x = 2 gives 6.
- 40 equal numbers and x is half of their sum: the largest answer.
- Large values: 40 times 10^9 with x = 10^9 gives 40.

## 4. Think out loud: from first idea to best solution

> "First the definition: try all subsets. That works for n a little above 20. Then a recursion that stops when a branch is hopeless. It helps on some inputs, but it still visits every solution one by one, and there can be 10^11. So I need to combine solutions in bulk. I split the numbers into two halves with a million subsets each. A hash map can match the two sides. Sorted lists with two pointers do it without hashing. And at the end I can even produce the lists in sorted order, so that nothing has to be sorted."

### Approach 1: Try all subsets (only for small n)

This rung makes 2^n rounds. For n = 40 that would take days.

#### What I say out loud

> "I count from 0 to 2^n − 1. The binary digits of each number say which positions are chosen. I add up those numbers and compare the sum with x. It's the definition as code, and I'll use it to test the faster versions."

#### Intuition

Each position is in or out, so a subset is a row of n binary digits. Such a number is called a **bitmask**. (See [[a13-bitmasking|Bitmasking]].)

#### Algorithm

1. For each `mask` from 0 to 2^n − 1: add up `t[i]` for all i whose bit is 1.
2. If the sum is x, add 1 to `ways`.

#### Why it is correct

Every subset of the positions belongs to exactly one mask. So each way is checked once and counted once.

#### Dry run

`n = 4`, `x = 5`, `t = [1, 2, 3, 2]`. Bit 0 (on the right) belongs to the first number. Of the 16 masks, these are the ones from 5 to 12:

| `mask` | Bits | Chosen | Sum | `ways` |
|---|---|---|---|---|
| 5 | 0101 | 1, 3 | 4 | 0 |
| 6 | 0110 | 2, 3 | 5 | 1 |
| 7 | 0111 | 1, 2, 3 | 6 | 1 |
| 8 | 1000 | 2 | 2 | 1 |
| 9 | 1001 | 1, 2 | 3 | 1 |
| 10 | 1010 | 2, 2 | 4 | 1 |
| 11 | 1011 | 1, 2, 2 | 5 | 2 |
| 12 | 1100 | 3, 2 | 5 | 3 |

The masks 0 to 4 have sums of at most 3, and the masks 13 to 15 have sums of 6, 7 and 8. It prints `3`.

#### Java code

```java title="Approach 1: try all subsets (only for small n)"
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
        st = new StringTokenizer(in.readLine());
        long[] t = new long[n];
        for (int i = 0; i < n; i++) {
            t[i] = Long.parseLong(st.nextToken());
        }
        System.out.println(countMasks(t, x));
    }

    static long countMasks(long[] t, long x) {
        int n = t.length;
        long ways = 0;
        for (long mask = 0; mask < (1L << n); mask++) {   // 1L: n can be larger than 31
            long sum = 0;
            for (int i = 0; i < n; i++) {
                if ((mask >> i & 1) == 1) {
                    sum += t[i];
                }
            }
            if (sum == x) {
                ways++;
            }
        }
        return ways;
    }
}
```

#### Time complexity

**O(n · 2^n)**. For n = 20 that is about 21 million checks. For n = 40 it is about 4.4 · 10^13. By the rough guide of 10^8 simple operations per second, that takes about five days.

#### Space complexity

**O(n)** for the numbers.

#### The bridge to the next approach

> "Most masks are hopeless from the start. If the chosen numbers already exceed x, adding more can't help, because all numbers are positive. And if everything that's left is not enough to reach x, I can stop too. A mask loop can't use that. If I decide number by number, I can leave a branch as soon as it's hopeless."

### Approach 2: Search and cut hopeless branches (only for small answers)

#### What I say out loud

> "I decide the numbers one after another and carry the rest that is still needed. If the rest is 0, I've found one way. If it's negative, or larger than everything that's left, I stop. I take large numbers first, because then the rest shrinks quickly. It can be much faster than 2^n. But it finds the ways one by one, and there may be 10^11."

#### Intuition

Leaving a branch because it cannot lead to a solution is called **pruning**. (See [[a9-pruning|Pruning]].)

For the example, sorted `1 2 2 3`, the search takes or skips the largest number that is left:

```mermaid title="The calls for 1 2 2 3 and x = 5. Left branch: take, right branch: skip"
flowchart TD
    A["1 2 2 3, need 5"] --> B["1 2 2, need 2"]
    A --> C["1 2 2, need 5"]
    B --> D["need 0: found"]
    B --> E["1 2, need 2"]
    E --> F["need 0: found"]
    E --> G["1, need 2: cut"]
    C --> H["1 2, need 3"]
    C --> I["1 2, need 5: cut"]
    H --> J["1, need 1"]
    H --> K["1, need 3: cut"]
    J --> L["need 0: found"]
    J --> M["none, need 1: cut"]
```

13 calls, and three of them are finds. All four cuts have the same reason: what is left is not enough. Notice that each way has its own box "found". Nothing is counted in bulk.

#### Algorithm

1. Sort the numbers. Compute `prefix[i]`, the sum of the i smallest ones.
2. `countPruned(i, rest)`: the i smallest numbers are still undecided.
   - If `rest` is 0, return 1.
   - If `rest` is negative, or `prefix[i]` is smaller than `rest`, return 0.
   - Otherwise return the ways with number i − 1 taken plus the ways with it skipped.

#### Why it is correct

- **Rest 0:** all numbers are positive. So the only way to add nothing is to choose none of the others: exactly one way.
- **The cuts lose nothing:** a negative rest can only become smaller. And if all remaining numbers together are less than the rest, no choice of them reaches it.
- **Otherwise** the largest remaining number is in or out. The two groups of ways do not overlap, so the counts are added.

#### Dry run

The same input. One row per call, in the order of the calls.

| Call | Numbers left | `rest` | What happens |
|---|---|---|---|
| 1 | 1 2 2 3 | 5 | take 3 |
| 2 | 1 2 2 | 2 | take 2 |
| 3 | 1 2 | 0 | found, 1 way |
| 4 | 1 2 | 2 | back in call 2, 2 skipped. Take 2 |
| 5 | 1 | 0 | found, 1 way |
| 6 | 1 | 2 | only 1 left: cut |
| 7 | 1 2 2 | 5 | back in call 1, 3 skipped. Take 2 |
| 8 | 1 2 | 3 | take 2 |
| 9 | 1 | 1 | take 1 |
| 10 | none | 0 | found, 1 way |
| 11 | none | 1 | only 0 left: cut |
| 12 | 1 | 3 | only 1 left: cut |
| 13 | 1 2 | 5 | only 3 left: cut |

It prints `3`.

#### Java code

```java title="Approach 2: search and cut hopeless branches (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static long[] t;                             // sorted, smallest first
    static long[] prefix;                        // prefix[i] = t[0] + ... + t[i-1]

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        st = new StringTokenizer(in.readLine());
        t = new long[n];
        for (int i = 0; i < n; i++) {
            t[i] = Long.parseLong(st.nextToken());
        }
        Arrays.sort(t);
        prefix = new long[n + 1];
        for (int i = 0; i < n; i++) {
            prefix[i + 1] = prefix[i] + t[i];
        }
        System.out.println(countPruned(n, x));
    }

    /** In how many ways can a subset of the i smallest numbers have the sum "rest"? */
    static long countPruned(int i, long rest) {
        if (rest == 0) {
            return 1;                            // all numbers are positive: add nothing more
        }
        if (rest < 0 || prefix[i] < rest) {
            return 0;                            // too much already, or not enough left
        }
        return countPruned(i - 1, rest - t[i - 1])   // take the largest number that is left
                + countPruned(i - 1, rest);          // skip it
    }
}
```

#### Time complexity

**O(2^n) in the worst case.** The cuts give no better guarantee, and there is a simple reason: each way ends in a call of its own. So the number of calls is at least the answer. For 40 equal numbers and x = half of their sum, the answer is 137,846,528,820.

The input decides everything. In my runs, one array of 40 random numbers up to 10^9 with x = 10^9 needed 12,429 calls. Another one, with random numbers from 20 to 60 million and an answer of only 3403, was not finished after 400 million calls.

#### Space complexity

**O(n)**: the numbers, the prefix sums, and at most n + 1 nested calls.

#### The bridge to the next approach

> "The search gets to the same situation again and again. Think of the last 20 numbers: for every choice in the first 20, it asks 'in how many ways can the last 20 give the rest?'. There are 2^20 possible choices in front, but only 2^20 subsets behind. So I could compute all sums of one half once, store how often each occurs, and answer each question with one lookup."

### Approach 3: Two halves and a hash map

#### What I say out loud

> "I cut the array in the middle. For the first half I compute all 2^20 subset sums and count them in a hash map: sum to number of subsets. Then I go through all sums b of the second half and look up x − b. The stored count tells me how many partners this subset has. I add them all at once. That's about a million insertions and a million lookups."

#### Intuition

Every subset is a part from the first half plus a part from the second half. Both parts are chosen independently.

```mermaid title="Two halves for 1 2 3 2 and x = 5"
flowchart LR
    T["1 2 3 2"] --> L["first half: 1 2"]
    T --> R["second half: 3 2"]
    L --> LS["sums 0, 1, 2, 3"]
    R --> RS["sums 0, 3, 2, 5"]
    LS --> M["pairs with a + b = 5"]
    RS --> M
    M --> W["3 ways"]
```

The two lists have 4 entries each, although there are 16 subsets. For n = 40 it is two lists of about a million entries, although there are 10^12 subsets. This method is called **meet in the middle**.

How do you list all sums of a half? Start with 0. For each number, write down all sums again with the number added:

```text
start        0
number 1     0  1
number 2     0  1 | 2  3         the new part is the old part + 2
```

#### Algorithm

1. Compute the list of all subset sums of the first half. Count each sum that is at most x in a map.
2. For each subset sum b of the second half: look up `x − b` and add its count to `ways`.
3. Print `ways`.

#### Why it is correct

- **Every way is counted once:** a way splits into one subset of the first half with sum a and one of the second half with sum b, where a + b = x. When the loop reaches the second subset, the first one is among those counted under x − b.
- **Nothing else is counted:** the lookup only returns subsets whose sum completes b to x.
- **Sums above x may be left out,** because b is never negative.

#### Dry run

`x = 5`, halves `[1, 2]` and `[3, 2]`. The map holds `0 → 1, 1 → 1, 2 → 1, 3 → 1`.

| b | Needed: x − b | Count in the map | `ways` |
|---|---|---|---|
| 0 | 5 | none | 0 |
| 3 | 2 | 1 | 1 |
| 2 | 3 | 1 | 2 |
| 5 | 0 | 1 | 3 |

It prints `3`. For `1 1 1 1` and x = 2, the map is `0 → 1, 1 → 2, 2 → 1`. The sums b are 0, 1, 1, 2 and find 1, 2, 2 and 1 partners: 6 ways.

#### Java code

```java title="Approach 3: two halves and a hash map"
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
        st = new StringTokenizer(in.readLine());
        long[] t = new long[n];
        for (int i = 0; i < n; i++) {
            t[i] = Long.parseLong(st.nextToken());
        }
        Map<Long, Integer> count = new HashMap<>();   // sum of the first half -> how many subsets have it
        for (long a : sums(t, 0, n / 2)) {
            if (a <= x) {                        // a larger sum can never be part of x
                count.merge(a, 1, Integer::sum);
            }
        }
        long ways = 0;                           // up to about 1.4 * 10^11
        for (long b : sums(t, n / 2, n)) {
            Integer partners = count.get(x - b);
            if (partners != null) {
                ways += partners;
            }
        }
        System.out.println(ways);
    }

    /** The sums of all subsets of t[from..to-1], one entry per subset. */
    static long[] sums(long[] t, int from, int to) {
        long[] s = new long[1 << (to - from)];   // s[0] = 0: the empty subset
        int size = 1;
        for (int i = from; i < to; i++) {
            for (int k = 0; k < size; k++) {
                s[size + k] = s[k] + t[i];       // every old subset once more, now with t[i]
            }
            size *= 2;
        }
        return s;
    }
}
```

The count in the map is at most 2^20 and fits in an `Integer`. The total `ways` does not.

#### Time complexity

**O(2^(n/2)) expected**: each half has at most 2^20 = 1,048,576 sums. Making them takes one addition each. Then there is one map operation per sum, O(1) on average if hash codes spread well.

If many sums landed in the same bucket, it would be slower. Current OpenJDK versions turn a crowded bucket into a balanced tree, which keeps a lookup at about O(log n) for `Long` keys. That gives O(n · 2^(n/2)). But it is behaviour of this implementation and not a promise of `HashMap`. With linked lists only, it could be O(2^n).

#### Space complexity

**O(2^(n/2))**. The two arrays of sums take 8 MB each. The map is larger: with a million different sums it took about 69 MB of heap in my measurement (OpenJDK 17). Every entry is an object, and its key is another one. That is under the limit of 512 MB.

#### The bridge to the next approach

> "The idea is right, and this would probably pass. What I don't like is the map: a million entries spread over memory, boxed keys, and a running time that depends on hashing. I ask it a million questions, but the questions are not in a random order if I choose the order. If I go through one half from small to large, then the partner x − a goes from large to small. So with both lists sorted, I never search. I only walk."

### Approach 4: Two halves, sorted, with two pointers (recommended)

#### What I say out loud

> "I compute the sums of both halves into two `long` arrays and sort them. One pointer starts at the smallest sum on the left, the other at the largest sum on the right. If the total is too small, I move the left one up. If it's too large, I move the right one down. If it's equal to x, there may be many equal sums on both sides. I count both runs and multiply."

#### Intuition

This is the [[a2-two-pointers|two-pointer]] walk of [[cses-sum-of-two-values|Sum of Two Values]], with sums of subsets in place of single numbers.

The new part is equal sums. Take `1 1 1 1` with x = 2:

```text
left    0  [1  1]  2          i moves to the right
right   0  [1  1]  2          j moves to the left

0 + 2 = 2    1 copy  of 0,  1 copy  of 2     1 * 1 = 1
1 + 1 = 2    2 copies of 1,  2 copies of 1   2 * 2 = 4
2 + 0 = 2    1 copy  of 2,  1 copy  of 0     1 * 1 = 1
                                             together 6
```

Each of the two 1s on the left goes with each of the two 1s on the right. That is why the lengths of the two runs are multiplied. For 40 ones, one run can be 184,756 long. A program that counts pairs one at a time would be lost here.

#### Algorithm

1. `left` = all subset sums of the first half, `right` = all of the second half. Sort both.
2. `i = 0`, `j` = last index of `right`, `ways = 0`.
3. While both pointers are inside their arrays, look at `sum = left[i] + right[j]`:
   - smaller than x: move i up;
   - larger than x: move j down;
   - equal: count how often `left[i]` and `right[j]` occur, moving both pointers past their runs. Add the product to `ways`.
4. Print `ways`.

#### Why it is correct

**Invariant:** every pair that is not counted yet and has the sum x uses only entries from i upwards on the left and from j downwards on the right.

- **Sum too small:** `right[j]` is the largest right sum still in play. If it is not enough for `left[i]`, no other one is. So `left[i]` can go.
- **Sum too large:** `left[i]` is the smallest left sum still in play. If it is too much for `right[j]`, every other one is too. So `right[j]` can go.
- **Sum equal:** let a and b be the two values. A pair with left value a needs the right value b, and the other way round. So all pairs that use one of these entries are the count of a times the count of b. After adding them, both runs can go.

When one side is empty, no pair is left. Each entry stands for one subset of its half, so each pair is one way.

**The 20-second version to say to the interviewer:**

> "Every subset is one part from each half. I list the sums of both halves, a million each, and sort them. Then I walk with two pointers from opposite ends. Too small means that the left sum has no partner left, too large means that the right one has none. On a match I multiply the numbers of equal sums on both sides. It's n times 2^(n/2) for the sorting, a few tens of millions of steps, and 16 megabytes."

#### Dry run

`x = 5`. `left = [0, 1, 2, 3]`, `right = [0, 2, 3, 5]`.

| i | j | left[i] + right[j] | Decision | `ways` |
|---|---|---|---|---|
| 0 | 3 | 0 + 5 = 5 | match: 1 · 1, both move | 1 |
| 1 | 2 | 1 + 3 = 4 | too small: i up | 1 |
| 2 | 2 | 2 + 3 = 5 | match: 1 · 1, both move | 2 |
| 3 | 1 | 3 + 2 = 5 | match: 1 · 1, both move | 3 |

Now i = 4 is outside. It prints `3`. And `1 1 1 1` with x = 2, where `left = right = [0, 1, 1, 2]`:

| i | j | left[i] + right[j] | Decision | `ways` |
|---|---|---|---|---|
| 0 | 3 | 0 + 2 = 2 | match: 1 · 1, i to 1, j to 2 | 1 |
| 1 | 2 | 1 + 1 = 2 | match: 2 · 2, i to 3, j to 0 | 5 |
| 3 | 0 | 2 + 0 = 2 | match: 1 · 1, both move out | 6 |

#### Java code

```java title="Approach 4: two halves, sorted, with two pointers (recommended)"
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
        st = new StringTokenizer(in.readLine());
        long[] t = new long[n];
        for (int i = 0; i < n; i++) {
            t[i] = Long.parseLong(st.nextToken());
        }
        long[] left = sums(t, 0, n / 2);
        long[] right = sums(t, n / 2, n);
        Arrays.sort(left);
        Arrays.sort(right);

        long ways = 0;                           // up to about 1.4 * 10^11
        int i = 0, j = right.length - 1;
        while (i < left.length && j >= 0) {
            long sum = left[i] + right[j];
            if (sum < x) {
                i++;                             // left[i] is too small for every right sum still there
            } else if (sum > x) {
                j--;                             // right[j] is too large for every left sum still there
            } else {
                long a = left[i], b = right[j];
                long countA = 0, countB = 0;     // how often a and b occur
                while (i < left.length && left[i] == a) {
                    i++;
                    countA++;
                }
                while (j >= 0 && right[j] == b) {
                    j--;
                    countB++;
                }
                ways += countA * countB;         // each copy of a goes with each copy of b
            }
        }
        System.out.println(ways);
    }

    /** The sums of all subsets of t[from..to-1], one entry per subset. */
    static long[] sums(long[] t, int from, int to) {
        long[] s = new long[1 << (to - from)];   // s[0] = 0: the empty subset
        int size = 1;
        for (int i = from; i < to; i++) {
            for (int k = 0; k < size; k++) {
                s[size + k] = s[k] + t[i];       // every old subset once more, now with t[i]
            }
            size *= 2;
        }
        return s;
    }
}
```

#### Time complexity

**O(n · 2^(n/2))**. Let m = 2^20 be the number of sums per half for n = 40.

- Listing the sums: one addition per entry, about 2m.
- Sorting: O(m log m) per half, and log₂ m is n/2 = 20. That is about 20 million comparisons for each half.
- The walk: every step moves at least one pointer forward, and none goes back. So at most 2m pointer moves, about 2 million.

By the rough guide of 10^8 simple operations per second, that is well under a second.

`Arrays.sort` on a primitive array is a variant of quicksort, and quicksort can be slow on inputs made to hurt it. The source of OpenJDK 17 changes to heap sort if the recursion gets too deep, which keeps O(m log m). That is implementation behaviour. Approach 5 does not need the sort at all.

#### Space complexity

**O(2^(n/2))**: two arrays with 2^20 `long`s, 8 MB each. The sort may use some extra memory of at most that order.

#### The bridge to the next approach

> "Almost all of the time goes into sorting. But look at how the lists grow. For each number I write down the old sums, and then the old sums with the number added. If the old list is sorted, both parts are sorted. And two sorted lists can be merged in one pass. So the list can stay sorted while it grows, and I never have to sort."

### Approach 5: Build the sums in sorted order by merging

#### What I say out loud

> "I keep the list of sums sorted all the time. For a new number v there are two sorted lists: the sums without v, and the same sums plus v. I merge them like in merge sort. The list doubles each time, so all merges together cost about twice the final length. That removes the log factor."

#### Intuition

```text
second half [3, 2]

start                    0

number 3    without      0
            with 3       3
            merged       0  3

number 2    without      0  3
            with 2       2  5
            merged       0  2  3  5
```

The line "with" is the line "without", moved up by the same amount. So it is sorted as well. Merging is the step from [[a3-merge-sort|Merge Sort]]: compare the two fronts and take the smaller one.

#### Algorithm

1. `s = [0]`.
2. For each number v of the half: merge `s` and `s + v` into a new list of twice the length. Both are read from `s`, with two indices `without` and `with`.
3. Do this for both halves. Then walk with two pointers as in Approach 4.

#### Why it is correct

**Invariant:** after k numbers, `s` holds the sums of all 2^k subsets of these numbers, smallest first.

- A subset of the first k + 1 numbers contains the new one or not. The two lists cover both cases.
- Merging two sorted lists gives a sorted list with all entries of both.
- **No index runs out of the array.** v is positive, so the largest sum in the list "with" is larger than all sums "without". So "without" is always used up first. While `without` is inside, `with` is inside too.

The walk is the same as before and needs only that the lists are sorted.

#### Dry run

`1 2 3 2` with x = 5.

| Half | Number | List without it | List with it | Merged |
|---|---|---|---|---|
| first | 1 | 0 | 1 | 0, 1 |
| first | 2 | 0, 1 | 2, 3 | 0, 1, 2, 3 |
| second | 3 | 0 | 3 | 0, 3 |
| second | 2 | 0, 3 | 2, 5 | 0, 2, 3, 5 |

These are the same sorted lists as in Approach 4. The walk takes the same four steps and prints `3`.

#### Java code

```java title="Approach 5: build the sums in sorted order by merging"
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
        st = new StringTokenizer(in.readLine());
        long[] t = new long[n];
        for (int i = 0; i < n; i++) {
            t[i] = Long.parseLong(st.nextToken());
        }
        long[] left = sortedSums(t, 0, n / 2);
        long[] right = sortedSums(t, n / 2, n);

        long ways = 0;                           // up to about 1.4 * 10^11
        int i = 0, j = right.length - 1;
        while (i < left.length && j >= 0) {
            long sum = left[i] + right[j];
            if (sum < x) {
                i++;                             // left[i] is too small for every right sum still there
            } else if (sum > x) {
                j--;                             // right[j] is too large for every left sum still there
            } else {
                long a = left[i], b = right[j];
                long countA = 0, countB = 0;     // how often a and b occur
                while (i < left.length && left[i] == a) {
                    i++;
                    countA++;
                }
                while (j >= 0 && right[j] == b) {
                    j--;
                    countB++;
                }
                ways += countA * countB;         // each copy of a goes with each copy of b
            }
        }
        System.out.println(ways);
    }

    /** The sums of all subsets of t[from..to-1], smallest first. */
    static long[] sortedSums(long[] t, int from, int to) {
        long[] s = {0};                          // the empty subset
        for (int i = from; i < to; i++) {
            long[] merged = new long[2 * s.length];
            int without = 0, with = 0;           // next entry of s, and next entry of s shifted by t[i]
            for (int k = 0; k < merged.length; k++) {
                if (without < s.length && s[without] <= s[with] + t[i]) {
                    merged[k] = s[without++];
                } else {
                    merged[k] = s[with++] + t[i];
                }
            }
            s = merged;
        }
        return s;
    }
}
```

#### Time complexity

**O(2^(n/2))** in the worst case. The merges for one half write 2 + 4 + … + 2^20 < 2^21 entries. For both halves with n = 40 I counted 4,194,300 writes. The walk adds at most 2 million pointer moves. Nothing here depends on hashing or on a sorting algorithm.

#### Space complexity

**O(2^(n/2))**: the two final lists with 8 MB each. During the last merge, the old list of half that size exists too.

## 5. Comparison table

n = number of values. The answer A is the number of ways.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all subsets | O(n · 2^n) | O(n · 2^n) | O(n) |
| 2. Search and cut hopeless branches | depends on the input, at least A calls | O(2^n) | O(n) |
| 3. Two halves and a hash map | O(2^(n/2)) | O(2^n) if all keys collide in list buckets | O(2^(n/2)) |
| 4. Two halves, sorted, two pointers | O(n · 2^(n/2)) | O(n · 2^(n/2)), with a sort that guarantees O(m log m) | O(2^(n/2)) |
| 5. Two halves, built by merging | O(2^(n/2)) | O(2^(n/2)) | O(2^(n/2)) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all subsets | Correct by definition | Hopeless for n far above 20 | To test the others |
| 2. Search and cut hopeless branches | Almost no memory; fast if few branches survive | Finds ways one by one; no useful guarantee | If you must list the ways and there are few |
| 3. Two halves and a hash map | Shortest version of the good idea; no pointer logic | About 69 MB for the map; depends on hashing | If you want the least code |
| 4. Two halves, sorted, two pointers | Compact arrays; a clear bound | Runs of equal sums need care | The answer |
| 5. Two halves, built by merging | Best bound, no sort | The merge is one more place for index mistakes | If the interviewer asks to remove the log factor |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It shows the main idea, it uses plain arrays, and you can argue about every step. If two pointers with equal runs make you nervous, Approach 3 is a good answer too.

**Is it optimal?** Approach 5 is better by a factor of about n. For the approach with two halves that is the end: the lists themselves have 2^(n/2) entries. I don't know a practical method with a better worst case for n = 40 and values this large. For the question whether such a subset exists at all, methods with a slightly smaller exponent are a topic of research, and no interviewer expects them.

**When another one is better:** if x is small, for example at most 10^5, a table over all sums is easier and works for thousands of numbers. The follow-ups show it.

**When to stop:** after Approach 4 is traced with equal numbers. Mention the merge in two sentences. It is a nice improvement, not a needed one.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n, x and the numbers. Everything is `long`: a half can add up to 2 · 10^10."

> "`sums` makes all subset sums of a range. The array has 2^length entries, and entry 0 is the empty subset. For each number I copy the filled part behind itself, with the number added."

> "I call it for the first n / 2 numbers and for the rest, and sort both."

> "Now the walk. Too small: i up. Too large: j down. Equal: I remember the two values first, because the pointers are about to move. Then I count the run on each side."

> "The counters are `long`. For 40 equal numbers a run is 184,756 long on both sides. The product is about 3.4 · 10^10, too large for an `int`."

### Testing out loud

**Normal case:** `1 2 3 2` with x = 5. Lists `0 1 2 3` and `0 2 3 5`. Matches 0 + 5, 2 + 3, 3 + 2. It prints `3`. Correct.

**One number:** `1` with x = 1. n / 2 is 0, so the first half is empty and its list is `[0]`. The second list is `[0, 1]`. 0 + 1 is a match: `1`. With the number 5 and x = 3: 0 + 5 is too large, 0 + 0 is too small, i leaves the array: `0`. Correct.

**Target too large:** `1 2 3 2` with x = 100. Even 0 + 5, 1 + 5, 2 + 5 and 3 + 5 are too small, so i runs to the end: `0`. Correct.

**Target is the whole sum:** x = 8. Only 3 + 5 matches, the last entry of both lists: `1`. Correct.

**Equal numbers:** `1 1 1 1` with x = 2. The products are 1, 4 and 1: `6`. Correct.

**Largest answer:** 40 ones, x = 20. Each half has the sums 0 to 20, and the sum k occurs "20 over k" times. The walk finds 21 matches. The largest one is 10 + 10 with 184,756 · 184,756. Together: `137846528820`, which is 40 over 20. Correct.

**Large values:** 40 times 10^9, x = 10^9. The right pointer comes down from 2 · 10^10. Then 0 + 10^9 gives 1 · 20, and 10^9 + 0 gives 20 · 1: `40`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Positions or values, size of n, size of the answer |
| Rule out the direct ways | 3–4 min | 2^40, a table with 10^9 entries, pruning |
| Two halves | 5 min | A picture with two lists of sums |
| Choose how to match | 3 min | Hash map or two pointers |
| Code | 8–10 min | `sums`, the sort, the walk with runs |
| Trace | 5–6 min | The example, then `1 1 1 1` |
| Challenges and follow-ups | the rest, about 14 min | Memory, equal runs, n = 50, merging |

**Where the time should go:** the step from 2^40 to twice 2^20. Say why it works: the two parts are independent, and once a is known, b is known. After that, the run counting is what most often goes wrong, so trace it.

**If you get stuck:**

1. Compute 2^40 and 2^20 and write both numbers down. The limit n ≤ 40 is a hint by itself.
2. Solve the example with a line drawn through the middle of the array.
3. If two pointers get confusing, use the hash map. It is the same idea with less index work.
4. If your count is too small on equal numbers, you count each match once, and not once per pair.

## 9. Interviewer challenges

### About correctness

#### On a match, why do you count runs? Why not move both pointers by one?

**What they are testing:** whether you handle equal sums, the main trap of this solution.

**How to reason:** take two equal sums on each side. How many pairs are there, and how many steps would you make?

**What I say:** "If a occurs three times on the left and b twice on the right, there are six pairs. Moving both pointers by one finds only two of them. So I count both runs and multiply. For `1 1 1 1` and x = 2 I get 1 + 4 + 1 = 6. With single steps I'd get 4."

**Nuance:** you could also loop over all pairs of the two runs. That is correct but too slow: for 40 ones and x = 20 it means 1.4 · 10^11 steps.

#### Does your solution need positive numbers?

**What they are testing:** whether you know which step uses which guarantee.

**How to reason:** go through the steps: listing sums, sorting, walking. Ask each one about a negative number.

**What I say:** "The two halves, the sort and the walk work with any numbers. The pruned search does not: it stops when the rest is 0 or negative, and that's only right for positive numbers. In the hash map version, I drop sums above x. That also needs positive numbers."

**Nuance:** the merging version needs a small change. For a negative number, the list "with" is used up first, so the code needs the missing bounds check. With negative numbers I would also ask whether x can be 0, and whether the empty subset counts then.

### About complexity

#### Why split in the middle and not somewhere else?

**What they are testing:** whether you can balance two costs.

**How to reason:** with k numbers on the left, the cost is about 2^k + 2^(n−k).

**What I say:** "The larger half decides. With 10 and 30 numbers, one side would have a billion sums. With 20 and 20, both have a million. So the middle is best for time."

**Nuance:** memory can be a reason to split unevenly. With a hash map, only one side has to be stored. The other side can be produced one sum at a time. A smaller stored side saves memory and costs time.

#### Why not dynamic programming over the sum?

**What they are testing:** whether you compare techniques by the limits.

**How to reason:** a table has one entry per sum from 0 to x, and each number goes through it once.

**What I say:** "The table would have 10^9 entries of 8 bytes, 8 gigabytes, and I'd update it 40 times: 4 · 10^10 steps. The cost grows with x. The two halves cost 2^(n/2), whatever the values are. Here x is huge and n is small, so the halves win."

**Nuance:** a map that holds only the reachable sums does not help in general. With random large numbers almost all subsets have different sums, so the map grows towards 2^40 entries, apart from sums above x.

#### Is the hash map version faster than sorting? It has the better bound.

**What they are testing:** whether you know that big-O is not a stopwatch.

**How to reason:** compare what one step costs. A map operation creates objects and jumps through memory. A sort step works on neighbouring numbers in an array.

**What I say:** "In expected big-O it saves the log factor of the sort, which is 20 here. But each map operation may allocate an entry and a boxed key, and it reads memory in random places. The sort works on a flat array. I would measure before I claim anything. Both should fit in the limit."

**Nuance:** if many sums are equal, the map stays small and is fast. For 40 ones it holds 21 entries. The bad case for the map is a million different sums.

## 10. Follow-up questions the interviewer might ask

**"How many subsets have a sum of at most x?"**
The same two sorted lists. For each `left[i]`, from small to large, move j down until the sum is at most x, and add j + 1. No runs are needed. O(n · 2^(n/2)) time, O(2^(n/2)) memory.

**"Find the subset sum that is closest to x."**
Walk with the same two pointers and keep the smallest difference seen. That is what [[cses-apple-division|Apple Division]] needs for larger n, with x = half of the total. Same time and memory.

**"x is at most 10^5, but there are 1000 numbers."**
Use a table `ways[s]`, and for each number go through s from x down to the number: `ways[s] += ways[s − number]`. O(n · x) time and O(x) memory. The counts can become huge, so ask for a modulus. See [[nc-target-sum|Target Sum]].

**"n = 50, and memory is short."**
Each half has 2^25 sums, about 33 million. As `long` arrays that is 512 MB for both. You can split into four parts and produce the sums of each half in order with a priority queue, which holds only 2^(n/4) entries at a time. O(n · 2^(n/2)) time, O(2^(n/4)) memory.

**"Print all the subsets."**
Store the mask of each subset next to its sum, and on a match combine all pairs of the two runs. O(n · 2^(n/2) + n · A) time for A ways, and O(2^(n/2)) memory besides the output. Ask first how large A can be.

**"The array stays the same, and many targets x arrive."**
Build and sort the two lists once. Then each target costs one walk: O(2^(n/2)) per query, about 2 million pointer moves for n = 40. The memory stays O(2^(n/2)).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the pruned search.** It is fast on many random inputs, and hopeless if there are 10^11 ways, because it visits each one.
- **Removing duplicate sums.** Two different subsets with the same sum are two ways. With a set in place of counts, `1 1 1 1` and x = 2 gives 4 and not 6.
- **Thinking that 2^20 times two halves means 2^40 pairs to check.** You never go through all pairs. For each a, only one b fits.
- **Overlooking the size of the answer.** n = 40 looks small, but the count reaches 137,846,528,820.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] An `int` for the count
> For 40 ones and x = 20, the program prints `407575348`. The right answer is 137846528820. It also prints that number if `ways` is a `long` but the two run counters are `int`, because then the product overflows before it is added.

> [!MISTAKE] Moving by one after a match
> `ways++; i++; j--;` gives `4` for `1 1 1 1` and x = 2. The example from the statement has no equal sums within a half, so it still prints 3.

> [!MISTAKE] `int` for the sums
> Five numbers of 10^9 and x = 705032704: the right answer is 0. With `int` sums, 5 · 10^9 wraps around to exactly 705032704, and the program prints `1`.

- **`1 << n` with n = 40 in Approach 1:** Java shifts an `int` by only 40 − 32 = 8 places. So the loop makes 256 rounds, and 40 ones with x = 1 give `8` and not 40. Write `1L << n`.
- **Forgetting to sort:** the example then gives `2`. The second list is `0 3 2 5` before sorting.
- **Adding `count.get(x - b)` without a null check:** a missing sum ends the program with a `NullPointerException`.
- **Cutting with `<=` in Approach 2:** if all remaining numbers together are exactly the rest, that is a way. With `prefix[i] <= rest`, `1 2 3 2` and x = 8 gives `0` and not 1.

## 12. Pattern recognition

**The pattern:** meet in the middle. Split the input into two halves, list all results of each half, and match the two lists with sorting or hashing.

**Signals in the problem statement:**

- n is around 30 to 40: too large for 2^n, but 2^(n/2) is about a million.
- The question is about subsets, and the values are too large for a table over sums.
- A result for the whole is a simple combination of the results for two parts, such as a sum.
- Once one part is known, you know exactly what the other part must be.

**Related problems in this list:**

- [[cses-apple-division|Apple Division]]: subset sums for n ≤ 20, where trying all of them is enough.
- [[cses-sum-of-two-values|Sum of Two Values]]: the matching step on its own.
- [[cses-sum-of-four-values|Sum of Four Values]]: pairs are matched with pairs, the same idea with two numbers per half.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: subset sums with small values, solved with a table.
- [[nc-subsets|Subsets]]: how to list all subsets of one half.

**Takeaway:** if 2^n is too much but 2^(n/2) is fine, split the input. List both halves, and let sorting or hashing find the partners.

## 13. 60-second revision card

**Key insight:** a subset is a part from the left half plus a part from the right half. If the left part has the sum a, the right part must have x − a.

**Invariant:** all pairs that are not counted yet lie at i or later in `left`, and at j or earlier in `right`.

**Complexity:** O(n · 2^(n/2)) time with sorting, O(2^(n/2)) with merging. O(2^(n/2)) memory, 16 MB for n = 40.

**Code skeleton:**

```java title="Meet in the Middle: two sorted lists of sums"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        long x = in.nextLong(), ways = 0;
        long[] t = new long[n];
        for (int i = 0; i < n; i++) t[i] = in.nextLong();
        long[] a = sums(t, 0, n / 2), b = sums(t, n / 2, n);
        Arrays.sort(a);
        Arrays.sort(b);
        for (int i = 0, j = b.length - 1; i < a.length && j >= 0; ) {
            if (a[i] + b[j] < x) i++;
            else if (a[i] + b[j] > x) j--;
            else {
                long u = a[i], v = b[j], cu = 0, cv = 0;
                while (i < a.length && a[i] == u) { i++; cu++; }
                while (j >= 0 && b[j] == v) { j--; cv++; }
                ways += cu * cv;
            }
        }
        System.out.println(ways);
    }

    static long[] sums(long[] t, int from, int to) {
        long[] s = new long[1 << (to - from)];
        for (int i = from, size = 1; i < to; i++, size *= 2)
            for (int k = 0; k < size; k++) s[size + k] = s[k] + t[i];
        return s;
    }
}
```

**Main traps:**

- Multiply the lengths of the two runs.
- `long` for sums, run lengths and the count.
- For n = 1 the left half is empty, and its list is `[0]`.
- Pruning alone does not help if there are many ways.

**What to say in one breath:** "2^40 subsets are too many, but each half has only about a million. I list the subset sums of both halves, sort them, and walk with two pointers from opposite ends. Too small moves the left pointer, too large moves the right one. On a match I multiply how often the two sums occur. That's O(n · 2^(n/2)) time and 16 megabytes, and the count needs a long."
