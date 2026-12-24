---
problemId: cses-permutation-inversions
title: Permutation Inversions
source: cses
sourceUrl: https://cses.fi/problemset/task/2229
difficulty: medium
patterns: [counting, dynamic-programming, prefix-sums, combinatorics, inclusion-exclusion]
relatedLessons: [a11-1d-dp, a11-2d-dp, a2-prefix-suffix, a9-permutations, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

Take the numbers 1 to n in some order. Two numbers are in the wrong order if the larger one stands before the smaller one. Such a pair is called an inversion. You get n and k. Count the orders that have exactly k inversions, and print the count modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
4 3       6
```

The six orders are 1 4 3 2, 2 3 4 1, 2 4 1 3, 3 1 4 2, 3 2 1 4 and 4 1 2 3. In 2 4 1 3, for example, the wrong pairs are (2, 1), (4, 1) and (4, 3).

**Example 2** (an extra example)

```text
Input     Output
5 4       20
```

**What the problem statement guarantees**

- 1 ≤ n ≤ 500.
- 0 ≤ k ≤ n(n − 1) / 2. This is the number of all pairs.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct slow solution comes quickly. A second one is much better and still too slow. The step from the second to the third is the interesting part.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. List all orders of 1, 2, 3 with their numbers of wrong pairs. Then make all orders of 1 to 4 from them.
3. Write down a rule that gives the counts for n from the counts for n − 1.
4. Count the steps of your rule for n = 500 and k in the middle, about 62,000. Which additions do you repeat?
5. Test with both examples, with k = 0, with the largest k, and with n = 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take an order of 1 to n − 1 and put the number n into it. How many new wrong pairs appear, if n stands at the end? If one number is behind it? Can each value be reached, and in how many ways?

> [!HINT] Hint 2: the kind of tool you need
> Use dynamic programming: `ways[j]` is the number of orders of 1 to i with j inversions. The value for i is a sum of up to i neighbouring values for i − 1. Sums of neighbours can be computed fast with prefix sums.

> [!HINT] Hint 3: almost the whole plan
> Keep one row, starting with `ways[0] = 1`. For each i from 2 to n: first turn the row into its prefix sums, from left to right. Then subtract `ways[j - i]` from `ways[j]`, from right to left. What is left is the sum of the last i old values. Reading an order backwards turns k inversions into n(n − 1)/2 − k, so you may use the smaller of the two.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 6, Example 2 gives 20
- [ ] `4 0` and `4 6` give 1
- [ ] `1 0` gives 1
- [ ] I can say why the number n creates 0 to n − 1 new wrong pairs, each in one way
- [ ] I can say in which direction each inner loop must run

## 3. Interview script: understand the problem (≈3 min)

**Me:** An inversion is a pair in the wrong order, and the two numbers don't have to be neighbours?

**Interviewer:** Right. Any two places count.

**Me:** Let me do n = 3 by hand.

```text
order        1 2 3    1 3 2    2 1 3    2 3 1    3 1 2    3 2 1
inversions     0        1        1        2        2        3
```

**Me:** So for n = 3 the counts are 1, 2, 2, 1 for k = 0, 1, 2, 3. They add up to 3! = 6. And they read the same from both sides.

**Interviewer:** Is that an accident?

**Me:** I don't think so. If I read an order backwards, each correct pair becomes wrong, and each wrong pair becomes correct. So k inversions become 3 − k. For n numbers it is n(n − 1)/2 − k.

**Interviewer:** Good. Now what is the difficulty with n = 500?

**Me:** 500! orders can't be listed. And k goes up to 124,750, so there are many different counts. I need a rule from n − 1 to n, and it must be cheap.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 500 | n! is hopeless, but a loop over all n is fine. |
| k ≤ n(n − 1)/2 ≤ 124,750 | A table with n · k = 6.2 · 10^7 steps is possible. One more factor of 500 is not. |
| Answer modulo 10^9 + 7 | The counts are huge. All sums and differences must stay reduced. |
| Time limit 1 s | The inner loops should be simple. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The pairs need not be neighbours | A number creates an inversion with every smaller number behind it. |
| k is never larger than the number of pairs | There is always at least one such order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only one pair n, k is given per run | I need only one number of the last row. So I can use the smaller of the two mirrored values of k. |
| The memory limit is no problem | One row of 124,751 numbers is less than 1 MB. |

### Edge cases I will keep in mind

- n = 1, k = 0.
- k = 0: only the sorted order.
- The largest k: only the falling order.
- k = 1 and the largest k minus 1.
- k smaller than n, and k much larger than n.

## 4. Think out loud: from first idea to best solution

> "Listing all orders fails at about n = 11. But I can build the orders of 1 to n from those of 1 to n − 1 by putting in the largest number. It creates 0 to n − 1 new inversions, each in one way. That gives a table where each entry is a sum of n neighbours. These sums overlap, so prefix sums make each one cost two steps."

### Approach 1: List all orders (too slow)

#### What I say out loud

> "I build every order and count its wrong pairs with two loops. That's the definition, so I trust it for small n."

#### Intuition

It's the plain list of all [[a9-permutations|permutations]]. For n = 4 there are 24. The tree that the program walks through has one level per place.

#### Algorithm

1. Fill the places from left to right. At each place, try every number that isn't used yet.
2. When all places are filled, count the pairs with the larger number first.
3. If the count is k, add 1 to the result.

#### Why it is correct

Each order is one way through the tree, so it's looked at once. The two loops check every pair of places once.

#### Dry run

`4 3`. The 24 orders and their numbers of inversions:

| First number | Orders with their inversions | With exactly 3 |
|---|---|---|
| 1 | 1234: 0, 1243: 1, 1324: 1, 1342: 2, 1423: 2, 1432: 3 | 1432 |
| 2 | 2134: 1, 2143: 2, 2314: 2, 2341: 3, 2413: 3, 2431: 4 | 2341, 2413 |
| 3 | 3124: 2, 3142: 3, 3214: 3, 3241: 4, 3412: 4, 3421: 5 | 3142, 3214 |
| 4 | 4123: 3, 4132: 4, 4213: 4, 4231: 5, 4312: 5, 4321: 6 | 4123 |

The result is 1 + 2 + 2 + 1 = 6.

#### Java code

```java title="Approach 1: list all orders (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), k = Integer.parseInt(line.nextToken());
        System.out.println(count(new int[n], 0, new boolean[n + 1], k));
    }

    /** Fills place i and all later places in every way; counts the permutations with k inversions. */
    static int count(int[] p, int i, boolean[] used, int k) {
        if (i == p.length) {
            return inversions(p) == k ? 1 : 0;
        }
        int found = 0;
        for (int x = 1; x <= p.length; x++) {
            if (used[x]) continue;
            used[x] = true;
            p[i] = x;
            found += count(p, i + 1, used, k);
            used[x] = false;
        }
        return found;
    }

    /** The number of pairs in the wrong order. */
    static int inversions(int[] p) {
        int wrong = 0;
        for (int i = 0; i < p.length; i++) {
            for (int j = i + 1; j < p.length; j++) if (p[i] > p[j]) wrong++;
        }
        return wrong;
    }
}
```

#### Time complexity

**O(n! · n²)**. For n = 10 that is 3.6 million orders with 45 pairs each. For n = 13 there are already 6 · 10^9 orders.

#### Space complexity

**O(n)** for the current order, the marks and the recursion of depth n.

#### The bridge to the next approach

> "Look at the row with the first number 4. The rest runs through the orders of 1, 2, 3, and the 4 adds 3 inversions to each. If the 4 stands at another place, it adds fewer. So the orders of 1 to 4 are the orders of 1 to 3 with a 4 put in. I only need to know how many orders of 1 to 3 have 0, 1, 2 or 3 inversions, not which ones."

### Approach 2: Put in the largest number (too slow)

#### What I say out loud

> "`ways[j]` is the number of orders of 1 to i − 1 with j inversions. Now I put the number i somewhere. It is larger than all others. So it makes a wrong pair with each number behind it, and none with the numbers before it. Behind it can be 0 to i − 1 numbers. So the new count for j is the sum of the old counts for j, j − 1, …, j − (i − 1)."

#### Intuition

I put 4 into the order 2 3 1, which has 2 inversions:

```text
2 3 1 [4]      0 numbers behind      2 + 0 = 2 inversions
2 3 [4] 1      1 number behind       2 + 1 = 3
2 [4] 3 1      2 numbers behind      2 + 2 = 4
[4] 2 3 1      3 numbers behind      2 + 3 = 5
```

Notice that the old pairs stay as they are. Their order does not change when a number is put in between. This is [[a11-1d-dp|dynamic programming]] over the number of inversions: many orders with the same j are handled as one group.

The arrows show which old counts go into the new count for i = 4 and j = 3:

```mermaid title="ways for i = 4 and j = 3 comes from four old counts"
flowchart LR
    A["i = 3, j = 3: 1 order"] -->|"4 at the end"| R["i = 4, j = 3: 6 orders"]
    B["i = 3, j = 2: 2 orders"] -->|"1 behind"| R
    C["i = 3, j = 1: 2 orders"] -->|"2 behind"| R
    D["i = 3, j = 0: 1 order"] -->|"3 behind"| R
```

#### Algorithm

1. For i = 1: `ways[0] = 1`, all other entries are 0.
2. For i = 2 to n: `next[j]` = the sum of `ways[j - behind]` for `behind` = 0 to i − 1, as long as j − behind ≥ 0.
3. Print `ways[k]`.

#### Why it is correct

If I remove the number i from an order of 1 to i, I get one order of 1 to i − 1, and I know how many numbers were behind i. The other way round, each order of 1 to i − 1 together with a number `behind` from 0 to i − 1 gives one order of 1 to i. So every order is built exactly once. Its inversions are the old ones plus `behind`.

#### Dry run

`4 3`:

| i | `ways[0]` | `ways[1]` | `ways[2]` | `ways[3]` | How the last one was made |
|---|---|---|---|---|---|
| 1 | 1 | 0 | 0 | 0 | |
| 2 | 1 | 1 | 0 | 0 | 0 + 0 |
| 3 | 1 | 2 | 2 | 1 | 0 + 0 + 1 |
| 4 | 1 | 3 | 5 | 6 | 1 + 2 + 2 + 1 |

`5 4`, the last two rows:

| i | `ways[0]` to `ways[4]` | How the last one was made |
|---|---|---|
| 4 | 1, 3, 5, 6, 5 | 0 + 1 + 2 + 2 |
| 5 | 1, 4, 9, 15, 20 | 5 + 6 + 5 + 3 + 1 |

#### Java code

```java title="Approach 2: put in the largest number (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), k = Integer.parseInt(line.nextToken());
        long[] ways = new long[k + 1];                      // ways[j] = permutations of 1..i with j inversions
        ways[0] = 1;                                        // i = 1: one permutation, no inversion
        for (int i = 2; i <= n; i++) {
            ways = insert(ways, i);
        }
        System.out.println(ways[k]);
    }

    /** The number i goes into the permutations of 1..i-1 with 0 to i-1 smaller numbers behind it. */
    static long[] insert(long[] ways, int i) {
        long[] next = new long[ways.length];
        for (int j = 0; j < ways.length; j++) {
            for (int behind = 0; behind < i && behind <= j; behind++) next[j] += ways[j - behind];
            next[j] %= MOD;
        }
        return next;
    }
}
```

An entry adds up at most 500 values below 10^9 + 7, so about 5 · 10^11. A `long` holds that, and one remainder per entry is enough.

#### Time complexity

**O(n² · k)**: n rows, k + 1 entries per row, and up to n additions per entry. For n = 500 and k = 62,375 I counted 7.8 · 10^9 additions with the formula of the loops. On my laptop that took more than 4 seconds. The largest k is twice as slow.

#### Space complexity

**O(k)**: two rows with k + 1 numbers.

#### The bridge to the next approach

> "Look at two neighbouring entries of the new row. For i = 4, entry 3 adds up the old places 0 to 3, and entry 4 the old places 1 to 4. Three of the four numbers are the same. So I compute nearly the same sum again and again. A sum of neighbours is the difference of two prefix sums. Then each entry costs two steps, no matter how large i is."

### Approach 3: Prefix sums in one row (recommended)

#### What I say out loud

> "In each round I first turn the row into its prefix sums. Then entry j is the sum of all old entries 0 to j. I only want the last i of them. So I subtract the prefix sum at j − i. Both steps work in the same row, if I choose the directions with care. And I use the mirrored k if it's smaller."

#### Intuition

**A sum of i neighbours** is the difference of two prefix sums. (See [[a2-prefix-suffix|prefix sums]].)

```text
old places     0  1  2 ... j-i | j-i+1 ... j
sum[j]         [------------------------------]
sum[j-i]       [---------------]
                                [ what I want ]     the last i places
```

**In one row.** Step 1 goes from left to right: `ways[j] += ways[j - 1]`. The left neighbour is already a prefix sum, so the entry becomes one too.

Step 2 goes from right to left: `ways[j] -= ways[j - i]`. The entry at j − i must still be a prefix sum. Going from the right, it hasn't been changed yet. Going from the left, it would already be a difference.

```text
i = 4, for 5 4           place 0   1   2   3   4
old row (i = 3)                1   2   2   1   0
after step 1                   1   3   5   6   6      sums of all
after step 2                   1   3   5   6   5      6 - 1 at place 4
```

Notice that only place 4 changed in step 2. The first i places have at most i old places in their sums, so there is nothing to subtract.

**Two savings.** The order read backwards has n(n − 1)/2 − k inversions. So both values of k have the same answer, and I take the smaller one. It's at most 62,375. And orders of 1 to i have at most i(i − 1)/2 inversions, so for small i, I stop at that place (`top`).

#### Algorithm

1. Replace k by the smaller one of k and n(n − 1)/2 − k.
2. `ways[0] = 1`.
3. For i = 2 to n, with `top` = the smaller one of k and i(i − 1)/2:
   - for j = 1 to `top`: `ways[j] += ways[j - 1]`,
   - for j = `top` down to i: `ways[j] -= ways[j - i]`.
4. Print `ways[k]`.

After each addition subtract the modulus if needed, and after each subtraction add it if needed.

#### Why it is correct

**The rule** is the one from Approach 2. The new entry j is the sum of the old entries j − i + 1 to j.

**Step 1** makes each entry the sum of the old entries 0 to j. **Step 2** removes the old entries 0 to j − i. What is left are the last i ones. For j < i nothing has to be removed.

**The limit `top`.** Places above `top` are either impossible for i numbers, so they are 0, or larger than k. No entry ever needs a place to its right, so I may ignore them.

**The mirror.** Reading backwards turns each order into another one, and doing it twice gives the first one back. So the orders with k inversions and those with n(n − 1)/2 − k inversions form pairs. The two counts are equal.

**The remainders.** Two numbers below 10^9 + 7 have a sum below 2 · 10^9 + 14, which fits into an `int`. A difference lies between −(10^9 + 6) and 10^9 + 6. So one correction is enough each time.

**The 30-second version to say to the interviewer:**

> "I build the orders by putting in the largest number. With i numbers, it can have 0 to i − 1 numbers behind it, and that's the number of new inversions. So the count for j is the sum of i neighbouring old counts. I get these sums as differences of prefix sums, in one row: first from left to right adding, then from right to left subtracting. By symmetry I need only half of the possible k. That's about n times k steps, some thirty million."

#### Dry run

`4 3`: the largest number of pairs is 6, and 6 − 3 = 3, so k stays 3.

| i | `top` | After adding | After subtracting |
|---|---|---|---|
| start | | | 1, 0, 0, 0 |
| 2 | 1 | 1, 1, 0, 0 | 1, 1, 0, 0 |
| 3 | 3 | 1, 2, 2, 2 | 1, 2, 2, 1 |
| 4 | 3 | 1, 3, 5, 6 | 1, 3, 5, 6 |

For i = 3, place 3 loses `ways[0]` = 1. For i = 4, the places 0 to 3 have nothing to subtract. The answer is `ways[3]` = 6.

`5 4`: 10 − 4 = 6, so k stays 4.

| i | `top` | After adding | After subtracting |
|---|---|---|---|
| 2 | 1 | 1, 1, 0, 0, 0 | 1, 1, 0, 0, 0 |
| 3 | 3 | 1, 2, 2, 2, 0 | 1, 2, 2, 1, 0 |
| 4 | 4 | 1, 3, 5, 6, 6 | 1, 3, 5, 6, 5 |
| 5 | 4 | 1, 4, 9, 15, 20 | 1, 4, 9, 15, 20 |

The answer is 20.

#### Java code

```java title="Approach 3: prefix sums in one row (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), k = Integer.parseInt(line.nextToken());
        k = Math.min(k, n * (n - 1) / 2 - k);               // reading backwards swaps j and all - j
        int[] ways = new int[k + 1];                        // ways[j] = permutations of 1..i with j inversions
        ways[0] = 1;                                        // i = 1
        for (int i = 2; i <= n; i++) {
            int top = Math.min(k, i * (i - 1) / 2);         // more inversions are impossible or not needed
            for (int j = 1; j <= top; j++) {                // now ways[j] = sum of the places 0..j
                ways[j] += ways[j - 1];
                if (ways[j] >= MOD) ways[j] -= MOD;
            }
            for (int j = top; j >= i; j--) {                // now only the last i places of that sum
                ways[j] -= ways[j - i];
                if (ways[j] < 0) ways[j] += MOD;
            }
        }
        System.out.println(ways[k]);
    }
}
```

#### Time complexity

**O(n · k)**, with k at most 62,375 after the mirror. The two inner loops have at most `top` steps each. For n = 500 and k = 62,375 they make 32.9 million steps together. By the rough rule of 10^8 simple steps per second, that's about a third of a second. On my laptop the program took about 0.17 seconds, with the start of the JVM.

#### Space complexity

**O(k)**: one `int` row with at most 62,376 places, about 0.25 MB.

#### The bridge to the next approach

> "This solves the task. The cost is n times k. If n were 100,000 and k too, that would be 10^10 steps. Then I'd need a way that doesn't walk through all n rows. The rows say: each number brings a value from 0 to i − 1, and the values add up to k. Without the upper limits, this is a known count. So maybe I can count without limits and repair the mistake."

### Alternative: Count without limits, then correct

#### What I say out loud

> "Each number i chooses how many smaller numbers stand behind it: 0 to i − 1. The sum of these choices is k. Without the upper limits, that's sharing k equal things among n numbers, and there is a formula. Then I use inclusion-exclusion over the numbers that break their limit. Different numbers have different limits, so only few of them can break it at the same time."

#### Intuition

Let d_i be the number of smaller numbers behind i. Each row d_1, …, d_n with 0 ≤ d_i ≤ i − 1 belongs to one order, and the inversions are the sum of the d_i. I need the rows with the sum k.

**Without upper limits** there are C(k + n − 1, k) rows. That is the count from [[cses-distributing-apples|Distributing Apples]]: k apples for n children.

**Broken limits.** Number i breaks its limit if d_i ≥ i. If I demand this for i, I can take i away from d_i at once, and share k − i without limits. For a set of numbers that must all break their limits, I share k minus the sum of the set.

**Inclusion-exclusion** adds the sets of even size and subtracts the sets of odd size. [[cses-prime-multiples|Prime Multiples]] shows why each wrong row then counts 0. For `4 3`:

```text
set of broken limits      left to share        rows
none                      3                    + C(6, 3) = + 20
{1}                       2                    - C(5, 2) = - 10
{2}                       1                    - C(4, 1) = -  4
{3}                       0                    - C(3, 0) = -  1
{1, 2}                    0                    + C(3, 0) = +  1
                                                 sum     =    6
```

Notice that only the sum of a set matters, and whether its size is even. A set of m different numbers has the sum 1 + 2 + … + m or more. So for k ≤ 62,375, a set has at most 352 numbers.

**Counting the sets.** Let `now[s]` be the number of sets of m different numbers from 1 to n with the sum s. Take 1 away from every number in the set. If the smallest was at least 2, there are still m numbers, now with the sum s − m. If the smallest was 1, it disappears, and m − 1 numbers with the sum s − m are left. So `now[s] = now[s - m] + last[s - m]`. Going the other way, I add 1 to all numbers, so the largest could become n + 1. These sets are too many: without the n + 1 there are m − 1 numbers with the sum s − (n + 1). So I subtract `last[s - n - 1]`.

#### Algorithm

1. Take the smaller mirrored k.
2. For m = 1, 2, … while 1 + … + m ≤ k and m ≤ n: compute `now` from `last`. Add it to `result` if m is even, subtract it if m is odd. The empty set counts 1 for the sum 0.
3. For j = 0 to k: `free` = C(j + n − 1, j), from the one before by `· (j + n - 1) / j`. Add `free · result[k - j]` to the answer.

The division by j uses the modular inverse from [[cses-binomial-coefficients|Binomial Coefficients]].

#### Why it is correct

**The rows d_i and the orders.** Approach 2 builds an order by choosing for i = 1, 2, …, n how many numbers are behind i at that moment. All of them are smaller than i, and the larger ones that come later don't change this count. So each row belongs to exactly one order.

**The correction.** A row that breaks no limit is counted once, by the empty set. A row that breaks b ≥ 1 limits is counted by every subset of these b numbers, with alternating signs. A set with b ≥ 1 elements has as many subsets of even size as of odd size, so the sum is 0.

**The sets.** Each set with m numbers from 1 to n is described by the step "take 1 away from all numbers" in one way. The subtraction removes exactly the sets that contain n + 1: before adding 1, all numbers were at most n, so only n + 1 itself can be too large.

#### Dry run

`4 3`, first the sets:

| m | `now[0]` to `now[3]` | Sets | Sign |
|---|---|---|---|
| 0 | 1, 0, 0, 0 | the empty set | + |
| 1 | 0, 1, 1, 1 | {1}, {2}, {3} | − |
| 2 | 0, 0, 0, 1 | {1, 2} | + |

So `result` = 1, −1, −1, −1 + 1 = 0. (The program holds −1 as 1000000006.) Then the sum:

| j | `free` | `result[3 - j]` | Product | `answer` |
|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 |
| 1 | 4 | −1 | −4 | −4 |
| 2 | 10 | −1 | −10 | −14 |
| 3 | 20 | 1 | 20 | 6 |

#### Java code

```java title="Alternative: count without limits, then correct"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), k = Integer.parseInt(line.nextToken());
        k = Math.min(k, n * (n - 1) / 2 - k);
        long[] sets = signedSets(n, k);

        // free = number of ways to write j as a sum of n digits without upper limits = j + n - 1 over j
        long free = 1, answer = 0;
        for (int j = 0; j <= k; j++) {
            if (j > 0) free = free * (j + n - 1) % MOD * power(j, MOD - 2) % MOD;
            answer = (answer + free * sets[k - j]) % MOD;
        }
        System.out.println(answer);
    }

    /** result[s] = sets of different numbers from 1..n with the sum s: even sizes minus odd sizes. */
    static long[] signedSets(int n, int k) {
        long[] result = new long[k + 1];
        int[] last = new int[k + 1];                        // last[s] = sets of m - 1 numbers with the sum s
        last[0] = 1;
        result[0] = 1;
        for (int m = 1; m <= n && m * (m + 1) / 2 <= k; m++) {
            int[] now = new int[k + 1];
            for (int s = m; s <= k; s++) {
                long sum = (long) now[s - m] + last[s - m]; // take 1 off every number; a 1 disappears
                if (s >= n + 1) sum += MOD - last[s - n - 1];   // the largest number was n + 1: not allowed
                now[s] = (int) (sum % MOD);
                result[s] += m % 2 == 0 ? now[s] : MOD - now[s];
            }
            last = now;
        }
        for (int s = 0; s <= k; s++) result[s] %= MOD;
        return result;
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base % MOD; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(k · √k + k · log p)** with p = 10^9 + 7. There are at most √(2k) rows with k + 1 entries, and one fast power for each j. For k = 62,375 that is 352 rows, so 22 million entries. That's about the same as Approach 3. The gain comes with large n, since n doesn't appear in the bound.

#### Space complexity

**O(k)**: three rows with k + 1 numbers.

## 5. Comparison table

n and k are the input numbers, K = the smaller one of k and n(n − 1)/2 − k, p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all orders (too slow) | O(n! · n²) | O(n! · n²) | O(n) |
| 2. Put in the largest number (too slow) | O(n² · k) | O(n² · k) | O(k) |
| 3. Prefix sums in one row | O(n · K) | O(n · K) | O(K) |
| Alternative: count without limits | O(K · √K + K log p) | O(K · √K + K log p) | O(K) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all orders (too slow) | The definition | Ends at about n = 10 | To check the others |
| 2. Put in the largest number (too slow) | Shows the rule directly | 7.8 · 10^9 additions for the middle k | As the step before Approach 3 |
| 3. Prefix sums in one row | Two short loops, one array | n is a factor in the time | The answer |
| Alternative: count without limits | n is no factor any more | Two ideas to prove, needs an inverse | If n is very large and k is about 10^5 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the rule with Approach 2 and a picture of the inserted number, then remove the repeated sums.

**Is it optimal?** I can't give a matching lower bound: the input has only two numbers. The alternative is better for large n. For the given limits, both do a few ten million simple steps, and Approach 3 is much easier to prove.

**When another one is better in practice:** if all answers for a fixed n are asked, run Approach 3 up to the middle and read off the whole last row. If n is large, take the alternative.

**Where to stop:** after Approach 3. Mention in one sentence that the upper limits can be handled with inclusion-exclusion.

## 7. Interview script: code it and test it

### What I say while coding

> "First the mirror: `k = min(k, n(n-1)/2 - k)`. The array then has at most 62,376 places."

> "`ways[0] = 1` is the row for i = 1. So my loop starts with i = 2."

> "The first inner loop goes up, because it needs the finished prefix sum on its left. The second goes down, because it needs a prefix sum that is not yet changed."

> "I don't use `%` in the inner loops. One comparison is enough, since both values are already remainders."

> "After a subtraction the value may be negative. Then I add the modulus."

### Testing out loud

**A normal case, `4 3`:** for i = 2 the row is 1, 1. For i = 3 the sums are 1, 2, 2, 2, and place 3 loses 1: the row 1, 2, 2, 1 from my example by hand. For i = 4 the sums are 1, 3, 5, 6. It prints 6. Correct.

**n = 1, `1 0`:** the largest number of pairs is 0. The loop doesn't start, and `ways[0]` = 1 is printed. Correct.

**k = 0, `4 0`:** `top` is 0 in every round, so nothing changes. It prints 1, for the sorted order. Correct.

**The largest k, `4 6`:** the mirror makes it 0. It prints 1, for the falling order. Correct.

**One less than the largest k, `5 9`:** the mirror makes it 1. `ways[1]` grows by 1 in each round: 1, 2, 3, 4. It prints 4. That's right, because an order with one inversion swaps one of the 4 neighbouring pairs of the sorted order.

**k smaller than n, `5 4`:** in the last round nothing is subtracted, since j never reaches 5. It prints 20. Correct.

**k much larger than n, `7 10`:** here the second loop meets places that it has changed before, if it runs in the wrong direction. The program prints 573.

**Official tests:** the site stores 12 of the 16 CSES tests, up to n = 500 with k = 124,750. Approach 3 and the alternative pass all of them. Approach 1 ran on the eight tests with n up to 10, and Approach 2 on eleven. I left out k = 124,750 there, as it would need about 1.6 · 10^10 additions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | What an inversion is, the counts for n = 3 |
| Listing | 2 min | Name it and say why it ends early |
| Rule | 9 min | Put in the largest number, prove "each order once" |
| Prefix sums | 9 min | The overlapping sums, one row, the directions |
| Code | 7 min | Two loops with corrections |
| Test | 5 min | `4 3` by hand, both ends of k |
| Challenges and follow-ups | 8 min | Directions, large n |
| Reserve | 2 min | |

**Where the time should go:** into the rule. The prefix sums are a standard step after it.

**If you get stuck:**

1. Write the orders of 1, 2, 3 and put a 4 into each of them.
2. If the one-row version confuses you, use two arrays: one for the prefix sums and one for the new row. It has the same number of steps.
3. If you are unsure about an index, check the row for i = 3. It must be 1, 2, 2, 1.

## 9. Interviewer challenges

### About the idea

#### Why do you put in the largest number and not any other?

**What they are testing:** whether you see what makes the rule so simple.

**How to reason:** how many new inversions does a number create at a given place? Does it depend on the order that is already there?

**What I say:** "The largest number makes a wrong pair with every number behind it, whatever these numbers are. So the new inversions depend only on the place. A number in the middle would make wrong pairs with smaller ones behind it and larger ones before it. Then I would have to know more about the old order."

**Nuance:** the smallest number works as well: it makes a wrong pair with every number before it. And adding a last place works too: the last number can be the largest, the second largest and so on.

#### How do you know that each inner loop runs in the right direction?

**What they are testing:** whether you can reason about an array that is changed while it is read.

**How to reason:** for each loop, ask whether the entry that is read should be old or new.

**What I say:** "In the first loop I read `ways[j - 1]` and want it to be a finished sum, so it must be done before. That means upwards. In the second loop I read `ways[j - i]` and want the plain prefix sum, so it must not be changed yet. That means downwards."

**Nuance:** the second mistake is easy to miss. With the wrong direction, all small examples are right, because an entry is read after a change only if j is at least 2i. The first example where I saw a wrong output is `7 10`: it gives 574 instead of 573 (verified).

### About the costs

#### Can you make it faster than n · k?

**What they are testing:** whether you can look at the problem in another way.

**How to reason:** each round is a product with 1 + x + … + x^(i−1). What do all rounds together look like?

**What I say:** "Each number i brings 0 to i − 1. Without the upper limits there is a formula with one binomial coefficient. The limits can be corrected with inclusion-exclusion over sets of different numbers. A set with the sum at most k has fewer than √(2k) numbers. That leads to about k times √k steps, without the factor n."

**Nuance:** for these limits it's no real gain: 22 million entries instead of 33 million steps. I'd only write it if n were much larger.

## 10. Follow-up questions the interviewer might ask

**"What if n and k can both be up to 10^5?"**
Use the alternative. It needs about 446 rows with 10^5 entries, so 4.5 · 10^7 steps, and O(k) space.

**"Many questions with different n and k, all n ≤ 500."**
Keep all rows up to the middle, or sort the questions by n and answer them while the row is built. The second way needs one pass of O(n · k) for all questions together, plus sorting, and O(k) space besides the answers.

**"What is the average number of inversions?"**
Reading backwards pairs each order with one that has n(n − 1)/2 − k inversions. So the average is n(n − 1)/4. O(1) time and space.

**"Count the inversions of one given order."**
That's another task: merge sort or a Fenwick tree, O(n log n) time and O(n) space. The lesson [[a3-merge-sort|Merge sort]] shows it.

**"Give me one order with exactly k inversions."**
Go from the largest number to the smallest. Put a number in front of all numbers that are left if k still allows it, and otherwise as far to the front as k allows. O(n) time with some care, O(n) space. This is [[cses-inverse-inversions|Inverse Inversions]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **One place too many.** The number i can have 0 to i − 1 numbers behind it, not 0 to i. With i included, Approach 2 gives 9 instead of 6 for `4 3` (verified).
- **Counting only neighbouring pairs.** 2 3 1 has two inversions, although only one neighbouring pair is wrong.
- **Believing that n = 500 makes n · n · k possible.** That is 1.5 · 10^10 for the middle k as a rough bound, and still 7.8 · 10^9 when counted exactly.

### Implementation mistakes

> [!MISTAKE] Running the prefix loop downwards
> Then `ways[j - 1]` is still an old value, and the row gets sums of two neighbours only. `4 3` gives 0 instead of 6 (verified).

- **Subtracting in the wrong direction.** `7 10` gives 574 instead of 573 (verified). Smaller examples look right.
- **No correction after the subtraction.** The values become negative or run out of range. `123 123` prints -64443391 instead of 85465268 (verified).
- **Off by one in the subtraction.** With `ways[j - i - 1]`, `4 3` gives 7 (verified).
- **A `top` that is one round late.** With (i − 1)(i − 2)/2 as the limit, `4 3` gives 2 (verified).

## 12. Pattern recognition

**The pattern:** build objects by putting in the largest element, and count by the value that this step adds. If the new count is a sum over a window of old counts, use prefix sums.

**Signals in the problem statement:**

- "Count the permutations with exactly k …".
- The amount that a new element adds depends only on its place.
- n is a few hundred, and n · k is barely within reach.
- The rule adds up neighbouring entries of the row before.

**Related problems in this list:**

- [[cses-counting-permutations|Counting Permutations]]: also puts in the largest number, but must remember bad neighbours.
- [[cses-collecting-numbers-distribution|Collecting Numbers Distribution]]: the same way of building, with another quantity to count.
- [[cses-permutation-order|Permutation Order]]: the numbers "how many smaller ones are behind" as digits.
- [[cses-inverse-inversions|Inverse Inversions]]: builds one order with k inversions.
- [[cses-distributing-apples|Distributing Apples]]: the count without upper limits.
- [[cses-sliding-window-inversions|Sliding Window Inversions]]: counts the inversions of given arrays.

**Takeaway:** ask what the largest element adds. If the answer depends only on its place, you have a rule from n − 1 to n.

## 13. 60-second revision card

**Key insight:** the number i adds 0 to i − 1 inversions, each in one way. So the new count for j is the sum of the last i old counts up to j.

**Invariant:** after round i, `ways[j]` is the number of orders of 1 to i with j inversions, for all j up to `top`.

**Complexity:** O(n · k) time, O(k) space.

**Code skeleton:**

```java title="Permutation Inversions with prefix sums in one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        final int mod = 1_000_000_007;
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), k = Integer.parseInt(line.nextToken());
        k = Math.min(k, n * (n - 1) / 2 - k);
        int[] ways = new int[k + 1];
        ways[0] = 1;
        for (int i = 2; i <= n; i++) {
            for (int j = 1; j <= k; j++) ways[j] = (ways[j] + ways[j - 1]) % mod;
            for (int j = k; j >= i; j--) ways[j] = (ways[j] - ways[j - i] + mod) % mod;
        }
        System.out.println(ways[k]);
    }
}
```

**Main traps:**

- Add upwards, subtract downwards.
- Subtract place j − i.
- Correct negative values.
- Use the mirrored k, if it's smaller.

**What to say in one breath:** "I put the largest number i into the orders of 1 to i − 1. The numbers behind it are the new inversions, 0 to i − 1. So each new count is a sum of i neighbours. Prefix sums give it in two steps: add from left to right, subtract place j − i from right to left. By symmetry I use the smaller k."
