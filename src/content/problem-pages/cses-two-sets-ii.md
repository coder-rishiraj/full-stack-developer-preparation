---
problemId: cses-two-sets-ii
title: Two Sets II
source: cses
sourceUrl: https://cses.fi/problemset/task/1093
difficulty: medium
patterns: [dp, knapsack, subset-sum, counting, modular-arithmetic]
relatedLessons: [a11-knapsack, a11-memoization, a11-tabulation, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are given a number n. Split the numbers 1, 2, …, n into two sets, so that every number is in exactly one of them and both sets have the same sum. Count the different ways to do this, and print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `7`
- Output: `4`
- Why: {1, 3, 4, 6} and {2, 5, 7}; {1, 2, 5, 6} and {3, 4, 7}; {1, 2, 4, 7} and {3, 5, 6}; {1, 6, 7} and {2, 3, 4, 5}. Each of these sets has the sum 14.

**Example 2** (an extra example)

- Input: `5`
- Output: `0`
- Why: 1 + 2 + 3 + 4 + 5 = 15. Two equal whole numbers cannot add up to 15.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short, but there is a small trap in the counting and another one in the arithmetic.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Do n = 1, 2, 3 and 4 by hand. Then find out for which n the answer must be 0.
3. For n = 7, what sum must each of the two sets have? List all selections of the numbers 1 to 7 with this sum.
4. Compare the length of your list with the expected answer 4. Explain the difference.
5. Write a solution for n = 500. Check it with n = 7, 8 and 40.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know one of the two sets, you know the other one too. So you only have to count sets with a certain sum. Which sum?

> [!HINT] Hint 2: the kind of tool you need
> Count selections with a given sum, one number after the other. The order of the decisions does not matter, so remember for each sum how many selections reach it. And think about how often the same division is found.

> [!HINT] Hint 3: almost the whole plan
> If the total n(n + 1)/2 is odd, print 0. Otherwise let `half` be half of it. Agree that n is always in the second set. Then count the selections of 1, …, n − 1 with the sum `half`: `ways[0] = 1`, and for each number i, go through s from `half` down to i and add `ways[s - i]` to `ways[s]`, modulo 10^9 + 7. Print `ways[half]`.

**Check yourself before revealing the walkthrough**

- [ ] n = 7 gives 4, not 8
- [ ] n = 1, 2, 5 and 6 give 0
- [ ] n = 40 gives 915017346
- [ ] I can say why "divide the remainder by 2" is wrong

## 3. Interview script: understand the problem (≈4 min)

**Me:** I divide the numbers 1 to n into two sets with equal sums, and count the ways. Every number must be used?

**Interviewer:** Yes. Each number is in one of the two sets.

**Me:** Do the sets have names? Is "{1, 2} and {3}" a different way from "{3} and {1, 2}"?

**Interviewer:** What does the example say?

**Me:** For n = 7 it lists four solutions, and none of them appears a second time with the sets swapped. So the two sets have no names. Swapping them is the same division.

**Interviewer:** Right.

**Me:** Then I'll be careful with that. Let me look at the sum first. The numbers 1 to 7 add up to 28, so each set has the sum 14. I list all selections with the sum 14, and put each one next to what is left over.

```text
a selection with sum 14        what is left over (sum 14 too)
{1, 3, 4, 6}                   {2, 5, 7}
{1, 2, 5, 6}                   {3, 4, 7}
{3, 5, 6}                      {1, 2, 4, 7}
{2, 3, 4, 5}                   {1, 6, 7}
```

**Me:** So there are 8 selections with the sum 14, and they form 4 pairs. If I count selections, I get each division twice. I also see that in each row the 7 is on one side only.

**Interviewer:** And if the numbers add up to an odd total?

**Me:** Then the answer is 0. Two equal sums give an even total. How large does n get?

**Interviewer:** Up to 500. Print the result modulo 10^9 + 7.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500 | The total is at most 125,250, so each set has at most the sum 62,625. That can be an array index. |
| Print the answer modulo 10^9 + 7 | The count is huge: for n = 500 it has more than 140 digits. I reduce after each addition, and then I may not divide the remainder like a normal number. |
| Time limit 1 s | n times the half sum is about 31 million steps. That fits. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Swapping the two sets is not a new way | A plain count of selections must be halved, or I must avoid counting twice. |
| All numbers must be used | One set determines the other. I only need to choose one of them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If no division exists, I print 0 | The statement does not mention this case, but the count of nothing is 0. |
| The input is one number on one line | I read one line. |

### Edge cases I will keep in mind

- The smallest input: `1`. The total is 1, which is odd.
- Odd totals: `2`, `5`, `6`.
- The smallest input with a solution: `3`, with {1, 2} and {3}.
- The first n where the count is larger than the modulus: `39`.
- The largest input: `500`.

## 4. Think out loud: from first idea to best solution

> "One set determines the other. So I count the selections with half of the total. With a recursion that's exponential. Many partial selections have the same sum, so I store counts per sum. In a table with one row that's 31 million steps. Then there's the factor 2. I can divide at the end, which is a bit delicate with remainders. Or I decide at the beginning that n is in the second set, and then nothing is counted twice."

### Approach 1: Put each number into the first or the second set (too slow)

#### What I say out loud

> "I go through the numbers from n down to 1. Each one goes into the first set or into the second set. I keep track of how much the first set still needs to get to half of the total. In the end, if it needs exactly 0, I've found a division. Because every division is found twice, I halve the count."

#### Intuition

`count(i, left)` is the number of ways to choose some of the numbers 1 to i with the sum `left`. The number i is in this choice or it isn't.

For n = 4, the total is 10 and the half is 5. The picture shows all calls with i ≥ 1.

```mermaid title="n = 4: calls (i, left), with their results"
flowchart TD
    A["(4, 5) = 2"] -->|4 in second set| B["(3, 5) = 1"]
    A -->|4 in first set| C["(3, 1) = 1"]
    B -->|3 second| D["(2, 5) = 0"]
    B -->|3 first| E["(2, 2) = 1"]
    C -->|3 second| F["(2, 1) = 1"]
    D -->|2 second| G["(1, 5) = 0"]
    D -->|2 first| H["(1, 3) = 0"]
    E -->|2 second| I["(1, 2) = 0"]
    E -->|2 first| J["(1, 0) = 1"]
    F -->|2 second| K["(1, 1) = 1"]
```

Notice the two successful ends. The one at (1, 0) has the first set {3, 2}. The one at (1, 1) has the first set {4, 1}. These are the two halves of the same division, {1, 4} and {2, 3}. So 2 selections are 1 division.

#### Algorithm

1. Compute `total` = n(n + 1)/2. If it is odd, print 0.
2. `count(i, left)`: for i = 0, return 1 if `left` is 0, otherwise 0.
3. Otherwise return `count(i - 1, left)`, plus `count(i - 1, left - i)` if i ≤ `left`.
4. Print `count(n, total / 2) / 2`.

#### Why it is correct

- **Every selection is counted once:** a selection of 1 to n with the sum `half` corresponds to one list of decisions. It ends with `left` = 0.
- **A selection is a division:** what is left over has the sum `total` − `half` = `half`. So both sets are right.
- **Every division is counted exactly twice:** once with one set as "the first", and once with the other. The two sets are never the same, because each number is in only one of them. So no division is counted only once, and dividing by 2 is exact.

#### Dry run

n = 7, `half` = 14. The first decisions and their results:

| 7 is in | 6 is in | Call | Result | Selections of 1 to 7 |
|---|---|---|---|---|
| second set | second set | `count(5, 14)` | 1 | {2, 3, 4, 5} |
| second set | first set | `count(5, 8)` | 3 | {6, 5, 3}, {6, 5, 2, 1}, {6, 4, 3, 1} |
| first set | second set | `count(5, 7)` | 3 | {7, 5, 2}, {7, 4, 3}, {7, 4, 2, 1} |
| first set | first set | `count(5, 1)` | 1 | {7, 6, 1} |

The sum is 8. There are 149 calls. The program prints 8 / 2 = `4`.

#### Java code

```java title="Approach 1: first or second set (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int total = n * (n + 1) / 2;
        if (total % 2 == 1) {                               // two equal sums are impossible
            System.out.println(0);
            return;
        }
        System.out.println(count(n, total / 2) / 2);        // each division was found twice
    }

    /** In how many ways can some of the numbers 1..i have the sum `left`? */
    static long count(int i, int left) {
        if (i == 0) return left == 0 ? 1 : 0;               // everything decided: is the sum right?
        long ways = count(i - 1, left);                     // i goes to the second set
        if (i <= left) ways += count(i - 1, left - i);      // i goes to the first set
        return ways;
    }
}
```

#### Time complexity

**O(2^n).** Each call makes up to two more calls. I counted 1,094,013 calls for n = 20, 17,337,458 for n = 24 and 275,611,161 for n = 28. Four more numbers mean about 16 times as many calls. For n = 500 there is no hope.

#### Space complexity

**O(n)** for the call stack: at most n + 1 open calls.

#### The bridge to the next approach

> "A call has two numbers: i and left. For n = 500 these are at most 501 times 62,626 pairs, about 31 million. That's a lot less than 2^500. So the same pair must come up again and again. I store the result for each pair."

### Approach 2: Store the count for each pair (i, left)

#### What I say out loud

> "The result depends only on i and left. So I add a table. The counts get very large now, so I work modulo 10^9 + 7. And that changes the last line: I have a remainder of the doubled count, and I can't divide a remainder by 2 like a normal number. I multiply it by the inverse of 2 instead."

#### Intuition

The table is **[[a11-memoization|memoization]]**, as in [[cses-book-shop|Book Shop]]: the state is (numbers that are still open, sum that is still needed). There, the larger one of two results was taken. Here the two results are added, because we count.

The new part is the division by 2. Let `both` be the true count of selections, and `both / 2` the answer. We only know the remainder of `both`. For n = 39:

```text
true count of selections      3,025,553,180
true answer                   1,512,776,590
answer modulo 10^9 + 7          512,776,583     this must be printed

remainder of the selections      25,553,159
this remainder / 2               12,776,579     wrong, and 0.5 was cut off
```

The remainder of an even number can be odd, because three times an odd modulus was subtracted. So halving it makes no sense.

What does "divide by 2" mean for remainders? I look for a number that undoes a doubling. That is a number H for which 2 · H has the remainder 1. Such an H is called the **modular inverse** of 2. Here H = 500,000,004, because 2 · 500,000,004 = 1,000,000,008 = (10^9 + 7) + 1.

#### Algorithm

1. If `total` is odd, print 0.
2. Make a table with n + 1 rows and `half` + 1 columns, filled with −1.
3. `remember(i, left)` as before, with the table, and modulo 10^9 + 7.
4. Print `remember(n, half) * 500000004 % 1000000007`, computed as `long`.

#### Why it is correct

The counting is the one from Approach 1. Sums may be reduced at every step, since the remainder of a sum depends only on the remainders of its parts.

**The last step:** let a be the true answer. Then the count is 2a. Multiplied by H it is a · (2H). And 2H has the remainder 1, so the result has the same remainder as a.

#### Dry run

n = 7, `half` = 14. These are four of the pairs that are asked for a second time. "Taken" means: put into the first set.

| Pair (i, left) | First reached after taking | Reached again after taking | Stored result |
|---|---|---|---|
| (3, 3) | 6, 5 | 7, 4 | 2, for {3} and {1, 2} |
| (2, 5) | 5, 4 | 6, 3 | 0, since 1 + 2 is too small |
| (2, 2) | 5, 4, 3 | 7, 5 | 1, for {2} |
| (2, 1) | 6, 4, 3 | 7, 6 | 1, for {1} |

In the first line, 6 + 5 = 7 + 4 = 11. In both cases the numbers 1 to 3 must still give 3, so the second time the 2 is read from the table. In total there are 94 calls instead of 149. The result is 8, and 8 · 500,000,004 modulo 10^9 + 7 is `4`.

#### Java code

```java title="Approach 2: store the count for each pair (only for small tables)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int HALF_OF_ONE = 500_000_004;             // 2 * 500,000,004 = MOD + 1
    static final int UNKNOWN = -1;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int total = n * (n + 1) / 2;
        if (total % 2 == 1) {                               // two equal sums are impossible
            System.out.println(0);
            return;
        }
        int half = total / 2;
        int[][] memo = new int[n + 1][half + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        long both = remember(n, half, memo);                // each division counted twice
        System.out.println(both * HALF_OF_ONE % MOD);
    }

    /** The number of ways to make `left` with some of 1..i, modulo MOD. Works out each pair once. */
    static int remember(int i, int left, int[][] memo) {
        if (i == 0) return left == 0 ? 1 : 0;
        if (memo[i][left] != UNKNOWN) return memo[i][left];
        int ways = remember(i - 1, left, memo);
        if (i <= left) ways = (ways + remember(i - 1, left - i, memo)) % MOD;
        memo[i][left] = ways;
        return ways;
    }
}
```

#### Time complexity

**O(n · half) = O(n³)**, because `half` is about n²/4. Each pair is worked out once. For n = 500 I counted 52,525,056 calls.

#### Space complexity

**O(n · half)**: 501 · 62,626 `int` values, about 125 MB. The calls are at most 501 deep, which is harmless.

#### The bridge to the next approach

> "125 megabytes for one number is a lot. The results for i need only the results for i − 1. So one row is enough, if I fill it in the right direction. That's the same step as in the knapsack problem."

### Approach 3: One row of counts, halved at the end

#### What I say out loud

> "ways[s] is the number of selections of the numbers so far with the sum s. ways[0] is 1, for the empty selection. For a new number i, I add ways[s − i] to ways[s], from the right to the left. In the end ways[half] is the doubled answer, and I multiply by the inverse of 2."

#### Intuition

Each new number i copies the row, moves the copy i places to the right, and adds it. For n = 7:

```text
sum s       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14
start       1  .  .  .  .  .  .  .  .  .  .  .  .  .  .
after 1     1  1  .  .  .  .  .  .  .  .  .  .  .  .  .
after 2     1  1  1  1  .  .  .  .  .  .  .  .  .  .  .
after 3     1  1  1  2  1  1  1  .  .  .  .  .  .  .  .
after 4     1  1  1  2  2  2  2  2  1  1  1  .  .  .  .
after 5     1  1  1  2  2  3  3  3  3  3  3  2  2  1  1
after 6     1  1  1  2  2  3  4  4  4  5  5  5  5  4 [4]
after 7     1  1  1  2  2  3  4  5  5  6  7  7  8  8 [8]
```

Notice the first `2`, at s = 3 after the number 3: the selections {3} and {1, 2}. And notice the last column: 4 after the number 6, and 8 after the number 7. We will come back to this.

The loop over s runs downwards. Then `ways[s - i]` is still a count without i, so i is used at most once. The page [[cses-book-shop|Book Shop]] shows this with a picture of both directions.

#### Algorithm

1. If `total` is odd, print 0.
2. `ways[0] = 1`, all other places 0.
3. For i from 1 to n, for s from `half` down to i: add `ways[s - i]` to `ways[s]`, modulo 10^9 + 7.
4. Print `ways[half]` times the inverse of 2, modulo 10^9 + 7.

#### Why it is correct

**Invariant:** after the round for i, `ways[s]` is the number of selections of 1 to i with the sum s, modulo 10^9 + 7. A selection without i was counted before. A selection with i is a selection of 1 to i − 1 with the sum s − i, and `ways[s - i]` still has this old count, because the loop comes from the right. These two groups don't overlap.

**Why `ways[0]` is 1:** the selection {i} is an empty selection plus i. If the empty one counted 0, no selection would ever be counted.

The last step is explained in Approach 2.

#### Dry run

n = 7. The place `half` = 14 in each round:

| i | `ways[14]` before | `ways[14 - i]` | `ways[14]` after |
|---|---|---|---|
| 1 | 0 | `ways[13]` = 0 | 0 |
| 2 | 0 | `ways[12]` = 0 | 0 |
| 3 | 0 | `ways[11]` = 0 | 0 |
| 4 | 0 | `ways[10]` = 0 | 0 |
| 5 | 0 | `ways[9]` = 1 | 1 |
| 6 | 1 | `ways[8]` = 3 | 4 |
| 7 | 4 | `ways[7]` = 4 | 8 |

The doubled answer is 8. The program prints 8 · 500,000,004 mod 10^9 + 7 = `4`.

#### Java code

```java title="Approach 3: one row of counts, halved at the end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int HALF_OF_ONE = 500_000_004;             // 2 * 500,000,004 = MOD + 1

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int total = n * (n + 1) / 2;
        if (total % 2 == 1) {                               // two equal sums are impossible
            System.out.println(0);
            return;
        }
        int half = total / 2;
        int[] ways = new int[half + 1];                     // ways[s] = selections with sum s
        ways[0] = 1;                                        // the empty selection
        for (int i = 1; i <= n; i++) {
            for (int s = half; s >= i; s--) {               // downwards: i is used at most once
                ways[s] = (ways[s] + ways[s - i]) % MOD;
            }
        }
        System.out.println((long) ways[half] * HALF_OF_ONE % MOD);
    }
}
```

#### Time complexity

**O(n · half) = O(n³).** For n = 500 the inner loop has about 31 million steps in total. At a rough 10^8 simple steps per second, that is about a third of a second.

#### Space complexity

**O(half) = O(n²)**: 62,626 `int` values, about 250 KB.

#### The bridge to the next approach

> "The inverse of 2 is right, but I have to explain it. Can I avoid counting twice in the first place? A division was counted twice because either set could be 'the first'. So I need a rule that says which one I count. In my list by hand, the 7 was on one side only. That's the rule: I always count the set without n."

### Approach 4: Decide that n is in the second set (recommended)

#### What I say out loud

> "The number n is in exactly one of the two sets. I call that one the second set. So the first set has the sum half and uses only the numbers from 1 to n − 1. Each division has exactly one such first set. So I run the same loop, but only up to n − 1, and I print ways[half] directly. No division, no inverse."

#### Intuition

The two sets have no names. That gives a **symmetry**: swapping them changes nothing. If I give them names with a fixed rule, the symmetry is gone, and every division has one form only. A good rule uses something that exists in exactly one of the sets. The number n does.

```text
division                       set without 7       counted as
{1,3,4,6}  {2,5,7}             {1,3,4,6}           one selection of 1..6
{1,2,5,6}  {3,4,7}             {1,2,5,6}           one selection of 1..6
{1,2,4,7}  {3,5,6}             {3,5,6}             one selection of 1..6
{1,6,7}    {2,3,4,5}           {2,3,4,5}           one selection of 1..6
```

That is the 4 in the row "after 6" of the table above. The round for 7 only added the four selections with a 7, which are the other halves of the same divisions.

#### Algorithm

1. Compute `total`. If it is odd, print 0. Otherwise `half` = `total / 2`.
2. `ways[0] = 1`, all other places 0.
3. For i from 1 to **n − 1**, for s from `half` down to i: add `ways[s - i]` to `ways[s]`, modulo 10^9 + 7.
4. Print `ways[half]`.

#### Why it is correct

- **Odd total:** two equal whole numbers have an even sum. So there is no division, and 0 is right.
- **From a division to a selection:** take the set without n. It uses numbers from 1 to n − 1 and has the sum `half`. A division has exactly one set without n.
- **From a selection to a division:** take a selection of 1 to n − 1 with the sum `half`. All other numbers, n included, have the sum `total` − `half` = `half`. So this is a division, and its set without n is the selection we started with.
- So there are as many divisions as selections, and the loop counts the selections, as shown in Approach 3.

**The 25-second version to say to the interviewer:**

> "If the total is odd, the answer is 0. Otherwise each set has half of the total. One set determines the other. To count each division once, I always look at the set that doesn't contain n. So I count the selections of 1 to n − 1 with the sum half. That's a knapsack with counts: one row, one round per number, from right to left. For n = 500 that's about 31 million additions."

#### Dry run

n = 7, `half` = 14, the numbers 1 to 6. The array after each round, places 0 to 14:

| i | s runs over | `ways[0..14]` after |
|---|---|---|
| start | | `1 0 0 0 0 0 0 0 0 0 0 0 0 0 0` |
| 1 | 14 to 1 | `1 1 0 0 0 0 0 0 0 0 0 0 0 0 0` |
| 2 | 14 to 2 | `1 1 1 1 0 0 0 0 0 0 0 0 0 0 0` |
| 3 | 14 to 3 | `1 1 1 2 1 1 1 0 0 0 0 0 0 0 0` |
| 4 | 14 to 4 | `1 1 1 2 2 2 2 2 1 1 1 0 0 0 0` |
| 5 | 14 to 5 | `1 1 1 2 2 3 3 3 3 3 3 2 2 1 1` |
| 6 | 14 to 6 | `1 1 1 2 2 3 4 4 4 5 5 5 5 4 4` |

The program prints `ways[14]` = `4`.

#### Java code

```java title="Approach 4: decide that n is in the second set (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int total = n * (n + 1) / 2;
        if (total % 2 == 1) {                               // two equal sums are impossible
            System.out.println(0);
            return;
        }
        int half = total / 2;
        int[] ways = new int[half + 1];                     // ways[s] = selections with sum s
        ways[0] = 1;                                        // the empty selection
        for (int i = 1; i < n; i++) {                       // n itself always goes to the other set
            for (int s = half; s >= i; s--) {               // downwards: i is used at most once
                ways[s] = (ways[s] + ways[s - i]) % MOD;
            }
        }
        System.out.println(ways[half]);
    }
}
```

#### Time complexity

**O(n · half) = O(n³).** For n = 500 I counted 31,125,624 steps of the inner loop. Each one is an addition and a remainder.

#### Space complexity

**O(n²)**: one array with `half` + 1 values. That is 250 KB for n = 500.

## 5. Comparison table

n = the largest number, half = n(n + 1)/4, which is at most 62,625. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. First or second set | O(2^n) | O(2^n) | O(n) call stack |
| 2. Store each pair | O(n³) | O(n³) | O(n³), about 125 MB |
| 3. One row, halved at the end | O(n³) | O(n³) | O(n²), about 250 KB |
| 4. n is in the second set | O(n³) | O(n³) | O(n²), about 250 KB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. First or second set | Close to the statement; shows the factor 2 | Hopeless from about n = 30 | To start, and as a reference for tests |
| 2. Store each pair | Small change to Approach 1 | 125 MB; needs the inverse | If you think in recursions |
| 3. Halved at the end | Counts all selections, the direct way | The inverse of 2 must be explained | If the count of all selections is needed too, or to check Approach 4 |
| 4. n in the second set | No division, one round less | Needs the argument with the fixed number | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say that a plain count finds each division twice, and that fixing n on one side repairs it. If the interviewer asks for another way, explain the inverse.

**Is it optimal?** For n ≤ 500 it is more than good enough. The loop could be shortened, because after the round for i no sum above i(i + 1)/2 is possible. That saves a part of the steps, but does not change the order of growth.

**When another one is better in practice:** Approach 3, if you need the counts for all numbers anyway. The two agree, and that makes a good test.

**Where to stop:** after the tests with n = 7 and an odd total.

## 7. Interview script: code it and test it

### What I say while coding

> "`total` is n times n + 1 over 2, at most 125,250. No overflow."

> "First the odd case. Without this check, integer division would round `half` down, and I'd count something meaningless."

> "`ways[0]` is 1. The empty selection is the start of every other one."

> "The outer loop stops **before** n. I write a comment, since it looks like an off-by-one mistake."

> "Downwards from `half` to i, so that i isn't used twice."

> "Both summands are below 10^9 + 7, so the sum is at most 2,000,000,012. That fits in an `int`, and then I reduce."

### Testing out loud

**A normal case, n = 7:** the table above gives `ways[14]` = 4 after the number 6. It prints `4`. Correct.

**n = 1:** `total` = 1, odd. It prints `0`. Correct, since one number can't be split.

**n = 2, 5 and 6:** the totals are 3, 15 and 21, all odd. It prints `0`. Correct.

**n = 3:** `total` = 6, `half` = 3. After 1 the row is `1 1 0 0`, after 2 it is `1 1 1 1`. It prints `ways[3]` = `1`, for {1, 2} and {3}. Correct.

**n = 39, where the count is larger than the modulus:** the true answer is 1,512,776,590. Minus 1,000,000,007 that is 512,776,583, and this is printed. Correct.

**The largest input, n = 500:** it prints `71857061`. I can't check this by hand. Approaches 2 and 3 and an exact calculation with big integers give the same number.

**Official tests:** all 12 CSES tests stored with this site pass for all four approaches. But they are easy: the largest n with an answer other than 0 is 8. So I rely more on my own tests with big integers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Sets without names, odd total, n up to 500 |
| By hand | 4 min | n = 7: eight selections, four pairs |
| Recursion | 5 min | (i, left), cost, base case |
| The row of counts | 7 min | Meaning, direction |
| The factor 2 | 5 min | Fix n, or use the inverse |
| Code | 5 min | Two loops |
| Test | 4 min | n = 3, 5, 7 |
| Challenges and follow-ups | 9 min | Why not halve the remainder, other sets |
| Reserve | 2 min | |

**Where the time should go:** into the factor 2. The loop is standard. How you handle the double counting is what the interviewer can see here.

**If you get stuck:**

1. If your result is 8 for n = 7, write down the 8 selections. The pairs are visible at once.
2. If you forgot how to divide with remainders, look for a way that needs no division. Fixing one number is such a way.
3. If small results are right and larger ones look random, check the modulus. The first interesting n is 39.

## 9. Interviewer challenges

### About counting twice

#### Why is each division counted exactly twice? Could there be one that is counted only once?

**What they are testing:** whether the factor 2 is proved or guessed.

**How to reason:** a division would be counted once if swapping the sets gave the same selection. When can that happen?

**What I say:** "The two sets of a division are never equal, because each number is in only one of them, and there's at least one number. So 'the first set is A' and 'the first set is B' are two different selections. Both have the sum half, so both are counted. That's always exactly two."

**Nuance:** if the input were a list with equal numbers, one would have to say first what counts as different. Counting positions, the argument still holds. Counting by values, it fails: for the list 2, 2 the two sets look the same.

#### Why may you not divide the remainder by 2? The count is always even.

**What they are testing:** whether you understand arithmetic with remainders.

**How to reason:** the true count is even. Is its remainder even too?

**What I say:** "The count is even, but 10^9 + 7 is odd. Each time it is subtracted, the remainder changes between even and odd. For n = 39 the remainder is 25,553,159. Half of that isn't even a whole number, and integer division prints 12776579. The right answer is 512776583. What works is multiplying by 500,000,004, because 2 times this number is one more than the modulus."

**Nuance:** up to n = 36 the simple division gives right results, because the count is still smaller than the modulus. So small tests don't find the mistake. Another repair: compute modulo 2 · (10^9 + 7) with `long`. This modulus is even, so the remainder stays even, and half of it is the right remainder.

#### Why did you fix n, and not 1?

**What they are testing:** whether you know what makes the rule work.

**How to reason:** which property of n did the proof use?

**What I say:** "Only that n is in exactly one of the sets. That's true for each number. I could leave out 1 and count selections of 2 to n. The result is the same. I take n because then the change in the code is tiny: the loop stops one round earlier."

**Nuance:** "the larger set is the second one" would not work as a rule: a selection and its rest can have the same size, as with {1, 4} and {2, 3}.

### About the program

#### What happens if the loop over the sums runs upwards?

**What they are testing:** whether you know the reason for the direction.

**How to reason:** which numbers can `ways[s - i]` already contain?

**What I say:** "Then `ways[s - i]` may already use i, and i is used again. I'd count sums with repeated numbers, like 1 + 1 + 1 + … For n = 7 the program would print 90 instead of 4."

**Nuance:** 90 is the right answer to another question: in how many ways can 14 be written as a sum of numbers from 1 to 6, if repeats are allowed and the order does not count? That is what [[cses-coin-combinations-ii|Coin Combinations II]] asks.

## 10. Follow-up questions the interviewer might ask

**"Print one division instead of the count."**
No table is needed. Go from n down to 1 and put a number into the first set if it still fits under `half`. O(n) time and O(n) space. This is [[cses-two-sets|Two Sets]].

**"The input is an arbitrary list of positive numbers."**
The same loop works with the numbers of the list, and one position is fixed on one side. O(n · S) time and O(S) space, where S is half of the total. The numbers must be small enough for an array of this size. If the question is only whether a division exists, it is [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]].

**"The two sets have names, say red and blue."**
Then swapping them is a new way. Count all selections of 1 to n with the sum `half`, and don't halve. O(n³) time and O(n²) space.

**"Many different n are asked."**
Compute the rows once for the largest n, with an array of 62,626 places. Before the round for the number n, the row contains the selections of 1 to n − 1. So read `ways[n(n + 1)/4]` at this moment and store it as the answer for n. O(n³) time in total for all n, and O(1) per question after that.

**"The sums may differ by at most d."**
Fix n on one side and add up `ways[s]` over all sums s of the set without n for which |`total` − 2s| ≤ d. The array must have places for sums a little above one half. O(n · (half + d)) time and O(half + d) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting that the sets have no names.** With all numbers up to n and no halving, n = 7 gives `8` (verified).
- **Doing both repairs.** Fixing n **and** halving gives 2 for n = 7. One is enough.
- **Trusting small tests.** Halving the remainder is right for every n up to 36, and wrong for n = 39.
- **Searching for a formula.** The number of selections with a given sum has no short formula that I know. The table is the way.

### Implementation mistakes

> [!MISTAKE] Not checking for an odd total
> Without the check, `half` is rounded down. For n = 5 the program prints `2` instead of 0, and for n = 6 it prints `3` (verified). These numbers look believable, so the mistake is easy to miss.

- **The loop over the sums runs upwards.** n = 7 gives `90` (verified).
- **Forgetting the modulus.** n = 36 is still right. n = 40 gives `-1379949936`, an overflow of `int` (verified).
- **Forgetting `ways[0] = 1`.** Everything stays 0 (verified for n = 7).
- **Multiplying by the inverse in `int`.** The product of two numbers around 10^9 needs a `long`.

## 12. Pattern recognition

**The pattern:** counting selections with a given sum, a 0/1 knapsack with "+" instead of "max". See [[a11-knapsack|Knapsack]]. The second pattern is **breaking a symmetry**: if every solution shows up twice, add a rule that only one of the two forms fulfils.

**Signals in the problem statement:**

- "Count the ways to divide into two sets" with a condition on the sums.
- The numbers are small enough that all sums fit in an array.
- "Modulo 10^9 + 7", together with a factor that must be divided out.
- The two groups have no names.

**Related problems in this list:**

- [[cses-book-shop|Book Shop]]: the basic form of the loop, with a maximum. It explains the direction.
- [[cses-money-sums|Money Sums]]: only asks which sums are possible.
- [[cses-two-sets|Two Sets]]: build one division instead of counting all.
- [[nc-target-sum|Target Sum]]: counts plus and minus signs. It becomes the same count of selections.
- [[nc-last-stone-weight-ii|Last Stone Weight II]]: two groups with sums as close as possible.

**Takeaway:** first ask what is counted twice. A rule that avoids the double count is often easier than a division afterwards.

## 13. 60-second revision card

**Key insight:** each set has the sum n(n + 1)/4. Count only the set that does not contain n.

**Invariant:** after the round for i, `ways[s]` is the number of selections of 1 to i with the sum s.

**Complexity:** O(n³) time, about 31 million steps for n = 500. O(n²) space.

**Code skeleton:**

```java title="Two Sets II with one row"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int total = n * (n + 1) / 2, half = total / 2;
        int[] ways = new int[half + 1];
        ways[0] = 1;
        for (int i = 1; i < n; i++) {
            for (int s = half; s >= i; s--) ways[s] = (ways[s] + ways[s - i]) % 1_000_000_007;
        }
        System.out.println(total % 2 == 1 ? 0 : ways[half]);
    }
}
```

**Main traps:**

- An odd total gives 0.
- Only the numbers up to n − 1, or halve with the inverse 500,000,004. Not both.
- Never halve a remainder.
- The sums run downwards.

**What to say in one breath:** "The total must be even, and each set gets half of it. One set determines the other, so I count selections with this sum. I always count the set without n, so nothing is counted twice. That's one array, one round for each number from 1 to n − 1, from right to left, modulo 10^9 + 7."
