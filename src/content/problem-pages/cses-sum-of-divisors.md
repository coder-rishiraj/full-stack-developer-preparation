---
problemId: cses-sum-of-divisors
title: Sum of Divisors
source: cses
sourceUrl: https://cses.fi/problemset/task/1082
difficulty: medium
patterns: [mathematics, counting-contributions, floor-blocks, modular-arithmetic]
relatedLessons: [a1-java-syntax-competitive, a1-time-complexity, a14-deriving-optimization, a14-brute-force-first]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

For a whole number i, let σ(i) be the sum of all its divisors. For example, 12 has the divisors 1, 2, 3, 4, 6, 12, so σ(12) = 28. You get one number n. Compute σ(1) + σ(2) + … + σ(n), and print the remainder of this sum when it is divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `5`
- Output: `21`
- Why: σ(1) = 1, σ(2) = 1 + 2 = 3, σ(3) = 1 + 3 = 4, σ(4) = 1 + 2 + 4 = 7, σ(5) = 1 + 5 = 6. The sum is 21.

**Example 2** (an extra example)

- Input: `10`
- Output: `87`
- Why: the values for 6 to 10 are 12, 8, 15, 13, 18. Together with 21 that makes 87.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^12.
- The answer is printed modulo 10^9 + 7.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Look at the limit first: n can be 10^12. Even a loop from 1 to n is far too long.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution, so that you can check later ideas.
3. Write the divisors of 1 to 10 in ten rows. How often does the number 2 appear in total? And the 3?
4. Write down n / d, rounded down, for n = 20 and all d from 1 to 20. Look at the list for a while.
5. Check with a calculator which of your products fit into a `long`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Don't ask which divisors a number has. Take one divisor d, and ask in how many of the numbers 1 to n it appears.

> [!HINT] Hint 2: the kind of tool you need
> The divisor d appears floor(n / d) times, so the answer is the sum of d · floor(n / d). For large d, the value floor(n / d) stays the same for many neighbours. Handle all d with the same value in one step.

> [!HINT] Hint 3: almost the whole plan
> Start with `first = 1`. Let `times = n / first`. The last d with the same value is `last = n / times`. Add `times · (first + … + last)`, and go on with `first = last + 1`. There are fewer than 2√n such blocks. The sum of a block is (first + last) · (last − first + 1) / 2. Halve the even one of the two factors first, and then take remainders, or the product is too large.

**Check yourself before revealing the walkthrough**

- [ ] n = 5 gives 21, and n = 10 gives 87
- [ ] n = 1 gives 1
- [ ] n = 10^12 gives 146462362
- [ ] I can say why there are at most about two million blocks
- [ ] I can say what goes wrong if I halve after the remainder

## 3. Interview script: understand the problem (≈4 min)

**Me:** For each number from 1 to n, I add up its divisors. Then I add up all these sums. The result is printed modulo 10^9 + 7?

**Interviewer:** Yes. **Modulo** means that you print the remainder.

**Me:** And n is a single number, but up to 10^12. So I can't even visit all numbers from 1 to n. By the rough rule of 10^8 steps per second, that would take almost three hours. The solution has to skip most of them.

**Interviewer:** Right. Where would you look for a pattern?

**Me:** I write the divisors for n = 10 in a table. A row is a divisor, a column is a number.

```text
number    1  2  3  4  5  6  7  8  9 10      how often    adds
d = 1     1  1  1  1  1  1  1  1  1  1         10          10
d = 2        2     2     2     2     2          5          10
d = 3           3        3        3             3           9
d = 4              4           4                2           8
d = 5                 5              5          2          10
d = 6                    6                      1           6
d = 7                       7                   1           7
d = 8                          8                1           8
d = 9                             9             1           9
d = 10                              10          1          10
sigma     1  3  4  7  6 12  8 15 13 18                sum  87
```

**Me:** The task adds up the columns. But I may as well add up the rows, it's the same table. A row is easy: the 3 appears in every third column, so three times. And look at the last five rows: all of them have exactly one entry. If I could handle these five rows in one step, that would help a lot.

**Interviewer:** Follow that thought.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^12 | No loop over all numbers, no array over them. √n is 10^6, so about √n steps are fine. |
| Print modulo 10^9 + 7 | The true sum has 24 digits for n = 10^12, so it doesn't fit into a `long`. I must take remainders on the way. |
| Time limit 1 s | A few million steps with some divisions each are possible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the remainder is printed | I may reduce after each addition and each multiplication. |
| There is one n per input | No preparation for many questions is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Division of whole numbers rounds down | I write floor(n / d) for it. In Java, `n / d` does this for positive numbers. |
| 1 and the number itself are divisors | The statement's example for 12 shows it. |

### Edge cases I will keep in mind

- n = 1.
- n = 2 and n = 3, where the blocks are tiny.
- A perfect square, such as n = 16.
- n = 10^12, where products overflow.
- An answer whose true value is larger than the modulus, such as n = 40000.

## 4. Think out loud: from first idea to best solution

> "The direct way adds up the columns of my table, which means finding divisors. Adding up rows needs no divisors at all, only n / d for each d. That's one loop over d, still too long for 10^12. But n / d takes few different values. So I handle all rows with equal length together."

### Approach 1: Find the divisors of every number (too slow)

#### What I say out loud

> "I follow the definition. For each i, I test all d up to i and add up the divisors. I use it to check the later solutions."

#### Intuition

This is the table, column by column. For each column, I have to find out which entries exist.

#### Algorithm

1. For i = 1 to n: compute σ(i) by testing d = 1 to i.
2. Add σ(i) to the total and take the remainder.

#### Why it is correct

It is the definition, step by step. Taking the remainder after each addition doesn't change the final remainder, because a multiple of the modulus that is dropped would only add a multiple of the modulus later.

#### Dry run

Example 1, n = 5.

| i | Divisors | σ(i) | total |
|---|---|---|---|
| 1 | 1 | 1 | 1 |
| 2 | 1, 2 | 3 | 4 |
| 3 | 1, 3 | 4 | 8 |
| 4 | 1, 2, 4 | 7 | 15 |
| 5 | 1, 5 | 6 | **21** |

#### Java code

```java title="Approach 1: find the divisors of every number (only for small n)"
import java.util.Scanner;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        long total = 0;
        for (long i = 1; i <= n; i++) total = (total + sigma(i)) % MOD;
        System.out.println(total);
    }

    /** The sum of the divisors of i. */
    static long sigma(long i) {
        long sum = 0;
        for (long d = 1; d <= i; d++) {
            if (i % d == 0) sum += d;
        }
        return sum;
    }
}
```

Here `Scanner` is fine, because there is only one number to read. The number is a `long`, since 10^12 doesn't fit into an `int`.

#### Time complexity

**O(n²)**: 1 + 2 + … + n tests. For n = 10^6 this is already 5 · 10^11. A search up to the square root, as in [[cses-counting-divisors|Counting Divisors]], would lower it to O(n · √n). For n = 10^12 that would still be about 10^18.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "All the work goes into finding divisors. For i = 5, I test 2, 3 and 4 for nothing. In the table by rows, there is nothing to search: the 3 appears in 3, 6, 9. I even know how often without looking. It's n divided by 3, rounded down."

### Approach 2: Ask each divisor how often it appears (too slow)

#### What I say out loud

> "The divisor d appears in d, 2d, 3d, and so on, up to n. These are n / d numbers, rounded down. Each time it adds d. So d adds d · floor(n / d) in total. I sum this over all d from 1 to n."

#### Intuition

This is called **counting contributions**: instead of asking what each number receives, I ask what each divisor gives. Both ways add up the same table.

#### Algorithm

1. For d = 1 to n: add `d * (n / d)` to the total, and take the remainder.

#### Why it is correct

The answer is the sum of all pairs "d divides i" with i ≤ n, where each pair adds d. For a fixed d, the possible i are the multiples of d up to n. They are d · 1, d · 2, …, d · floor(n / d). So there are floor(n / d) pairs. No d above n has a multiple in the range.

#### Dry run

Example 1, n = 5.

| d | n / d | d · (n / d) | total | Numbers that contain d |
|---|---|---|---|---|
| 1 | 5 | 5 | 5 | 1, 2, 3, 4, 5 |
| 2 | 2 | 4 | 9 | 2, 4 |
| 3 | 1 | 3 | 12 | 3 |
| 4 | 1 | 4 | 16 | 4 |
| 5 | 1 | 5 | **21** | 5 |

#### Java code

```java title="Approach 2: ask each divisor how often it appears (only for small n)"
import java.util.Scanner;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        System.out.println(eachDivisor(n));
    }

    /** d is a divisor of n / d of the numbers 1..n, so it adds d * (n / d). */
    static long eachDivisor(long n) {
        long total = 0;
        for (long d = 1; d <= n; d++) total = (total + d * (n / d)) % MOD;    // d * (n / d) <= n
        return total;
    }
}
```

The product `d * (n / d)` is at most n, because `n / d` is rounded down. So it can't overflow.

#### Time complexity

**O(n)**: one division and one multiplication per d. For n = 10^6 that's nothing. For n = 10^12 it's 10^12 steps, and by the rough rule almost three hours.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "Now I look at the column `n / d`. For n = 5 it's 5, 2, 1, 1, 1. For n = 10 it's 10, 5, 3, 2, 2, 1, 1, 1, 1, 1. The second half is always 1. The sixth part before it is always 2. So I multiply neighbours by the same number, again and again. I can take the number out: 1 · (6 + 7 + 8 + 9 + 10). And a sum of neighbours has a formula. I need to know two things: where does such a block end, and how many blocks are there?"

### Approach 3: Take equal quotients in one step (recommended)

#### What I say out loud

> "I go through d in blocks with the same value of n / d. If a block starts at `first` and the value is `times`, the block ends at `n / times`. The sum of the block is `times` multiplied by first + … + last, and this has a formula. There are fewer than two million blocks for n = 10^12."

#### Intuition

Here is floor(n / d) for n = 20:

```text
d          1   2   3   4   5   6   7   8   9  10  11 12 13 ... 19 20
n / d     20  10   6   5   4   3   2   2   2   2   1  1  1 ...  1  1
block     [1] [2] [3] [4] [5] [6] [7 ........ 10] [11 ........... 20]
```

Twenty divisors, but only eight blocks. For small d, each d has its own value. For large d, many share one. Notice that the last block contains half of all d.

**Where does a block end?** Let `times` be the value for `first`. A number d belongs to the block as long as d fits `times` times into n, so d · `times` ≤ n. The largest such d is n / `times`, rounded down. For n = 20 and `first` = 7: `times` is 2, and the end is 20 / 2 = 10.

**How many blocks are there?** I cut at √n. The numbers d ≤ √n give at most √n different values. For d > √n, the value n / d is smaller than √n, so there are fewer than √n possible values. Together that's at most 2√n. For n = 10^12 I counted 1,999,999 blocks.

**The sum of a block.** For first + … + last, I pair the first with the last number, the second with the second last, and so on. Each pair has the same sum. So the total is

(first + last) · (last − first + 1) / 2.

For 7 + 8 + 9 + 10 it's 17 · 4 / 2 = 34.

**The trap of the size.** For n = 10^12, the last block goes from 500,000,000,001 to 10^12. Then first + last is about 1.5 · 10^12, and the count is 5 · 10^11. The product is about 7.5 · 10^23, and a `long` ends at about 9.2 · 10^18. So I take the remainder of both factors before I multiply. But then I can't divide by 2 afterwards, because the remainder of an even number can be odd. For example, 12 is even. Modulo 7 its remainder is 5, and "5 / 2" makes no sense as a remainder. So I divide by 2 first, while I still have the true numbers. One of the two factors is always even:

```text
first ... last    first + last    count    halve this one    result
 7 ... 10              17           4        4 -> 2          17 * 2 = 34
 6 ... 10              16           5       16 -> 8           8 * 5 = 40
 3 ... 3                6           1        6 -> 3           3 * 1 = 3
```

#### Algorithm

1. `first = 1`, `total = 0`.
2. While `first <= n`: set `times = n / first` and `last = n / times`.
3. Compute first + … + last modulo 10^9 + 7: halve the even factor, take both remainders, multiply, take the remainder.
4. Multiply by `times` modulo 10^9 + 7, and add it to `total`.
5. Set `first = last + 1`.

#### Why it is correct

**A block is exactly the set of d with the same quotient.** Let `times` = floor(n / first) and `last` = floor(n / times).

- `first` is inside: `first` · `times` ≤ n, so `first` ≤ `last`. This also means that the loop always moves on.
- For d from `first` to `last`: d · `times` ≤ `last` · `times` ≤ n, so floor(n / d) is at least `times`. And since d ≥ `first`, it is at most `times`. So it's equal.
- For d = `last` + 1: d · `times` > n, so the quotient is smaller than `times`.

**Invariant:** before each round, `total` is the sum of d · floor(n / d) for all d < `first`, modulo 10^9 + 7. A round adds this for all d from `first` to `last`. The last block has `times` = 1 and ends at n. Then all d from 1 to n are included, and this is the sum from Approach 2.

**Halving.** Let s = first + last and c = last − first + 1. Then s + c = 2 · last + 1, an odd number. So exactly one of them is even, and it can be halved without a remainder.

**The 30-second version to say to the interviewer:**

> "Each divisor d appears in floor of n over d numbers, so the answer is the sum of d times that. The quotient takes fewer than two times root n different values: small d are few, and for large d the quotient itself is small. So I jump from block to block. A block with quotient t ends at n over t. Inside a block, I multiply t by the sum of neighbours from first to last. I halve the even factor before I take remainders, because the product would overflow, and because a remainder can't be halved."

#### Dry run

Example 1, n = 5, and Example 2, n = 10:

| n | first | times | last | first + … + last | total |
|---|---|---|---|---|---|
| 5 | 1 | 5 | 1 | 1 | 5 |
| 5 | 2 | 2 | 2 | 2 | 9 |
| 5 | 3 | 1 | 5 | 8 · 3 / 2 = 12 | **21** |
| 10 | 1 | 10 | 1 | 1 | 10 |
| 10 | 2 | 5 | 2 | 2 | 20 |
| 10 | 3 | 3 | 3 | 3 | 29 |
| 10 | 4 | 2 | 5 | 9 · 2 / 2 = 9 | 47 |
| 10 | 6 | 1 | 10 | 16 · 5 / 2 = 40 | **87** |

For n = 5, the last block replaces the three steps d = 3, 4, 5 of Approach 2.

#### Java code

```java title="Approach 3: take equal quotients in one step (recommended)"
import java.util.Scanner;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        long total = 0;
        for (long first = 1; first <= n; ) {
            long times = n / first;                         // the same for all d from first to last
            long last = n / times;
            total = (total + times % MOD * sumOfRange(first, last)) % MOD;
            first = last + 1;
        }
        System.out.println(total);
    }

    /** first + (first + 1) + ... + last, modulo MOD. */
    static long sumOfRange(long first, long last) {
        long ends = first + last, count = last - first + 1;
        if (ends % 2 == 0) ends /= 2;                       // exactly one of the two is even
        else count /= 2;
        return ends % MOD * (count % MOD) % MOD;
    }
}
```

#### Time complexity

**O(√n)**: fewer than 2√n blocks, and each one costs two long divisions by `first` and `times`, a few remainders and two multiplications. For n = 10^12 that's 1,999,999 blocks. Even with 20 operations per block, it's 4 · 10^7, below the rough 10^8 per second. On my laptop the program needed less than 0.1 seconds (JDK 17, three runs with the start of the JVM).

#### Space complexity

**O(1)**: a handful of variables.

#### The bridge to the next approach

> "That's what I'd hand in. There is one more way to see it, with the same order of growth. The table is symmetric: if d · e ≤ n, then one of the two is at most √n. With that, one loop to √n is enough, and I never compute the end of a block."

### Alternative: One loop to √n over pairs

#### What I say out loud

> "The answer is the sum of d over all pairs (d, e) with d · e ≤ n. In each pair, d or e is at most √n. So I count the pairs with a small d first, and then the pairs with a large d. Those have a small e."

#### Intuition

Write a number as i = d · e. Then d is the divisor, and e says which multiple of d it is. All pairs with d · e ≤ n lie under a curve. This is n = 10, with √n rounded down to 3. Each place shows what the pair adds, so d:

```text
          e = 1  2  3 | 4  5  6  7  8  9 10
d = 1         1  1  1 | 1  1  1  1  1  1  1     row d = i:
d = 2         2  2  2 | 2  2                    d * (n / d)
d = 3         3  3  3 |
          ------------+----------------------
d = 4         4  4    |
d = 5         5  5    |                         column e = i:
d = 6         6       |                         4 + 5 + ... + n / e
...           ...     |
d = 10       10       |
```

Notice that the lower right part is empty. If both d and e were at least 4, the product would be at least 16. So the rows 1 to 3 and the lower columns 1 to 3 contain everything, and nothing twice. This cut is known as the **hyperbola method**, after the shape of the curve.

#### Algorithm

1. Let `root` be √n, rounded down. Correct it if `Math.sqrt` is off by one.
2. For i = 1 to `root`, with `partner = n / i`: add `i * partner` for the row d = i. Then add (`root` + 1) + … + `partner` for the column e = i.
3. Take remainders as in Approach 3.

#### Why it is correct

A pair with d ≤ `root` is counted in the row of d, for each e up to n / d. A pair with d > `root` has e < `root` + 1, because otherwise d · e ≥ (`root` + 1)², and that's larger than n. So it is counted in the column of its e, where d goes from `root` + 1 to n / e. Each pair is in exactly one of the two groups.

The sum in a column can be empty, if `partner` equals `root`. Then the count is 0, and the formula gives 0.

#### Dry run

Example 2, n = 10, `root` = 3.

| i | partner | Row: i · partner | Column: 4 + … + partner | total |
|---|---|---|---|---|
| 1 | 10 | 10 | 4 + … + 10 = 49 | 59 |
| 2 | 5 | 10 | 4 + 5 = 9 | 78 |
| 3 | 3 | 9 | empty, 0 | **87** |

#### Java code

```java title="Alternative: one loop to √n over pairs"
import java.util.Scanner;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        long root = (long) Math.sqrt(n);
        while (root * root > n) root--;                     // correct a possible rounding of sqrt
        while ((root + 1) * (root + 1) <= n) root++;

        long total = 0;
        for (long i = 1; i <= root; i++) {
            long partner = n / i;                           // at least root
            total += i * partner % MOD;                     // pairs with d = i
            total += sumOfRange(root + 1, partner);         // pairs with e = i and d > root
            total %= MOD;
        }
        System.out.println(total);
    }

    /** first + ... + last, modulo MOD; 0 if last = first - 1. */
    static long sumOfRange(long first, long last) {
        long ends = first + last, count = last - first + 1;
        if (ends % 2 == 0) ends /= 2;
        else count /= 2;
        return ends % MOD * (count % MOD) % MOD;
    }
}
```

#### Time complexity

**O(√n)**: exactly `root` rounds, so 10^6 for n = 10^12. That's half as many as there are blocks, and there is only one division by a changing number in each round.

#### Space complexity

**O(1)**.

## 5. Comparison table

n is the given number. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Divisors of every number | O(n²) | O(n²) | O(1) |
| 2. Each divisor's contribution | O(n) | O(n) | O(1) |
| 3. Blocks of equal quotients | O(√n) | O(√n) | O(1) |
| Alternative: pairs up to √n | O(√n) | O(√n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Divisors of every number | It is the definition | Useless above some 10^4 | To check the others |
| 2. Each divisor's contribution | One line, no overflow | 10^12 steps at the limit | For n up to about 10^8 |
| 3. Blocks of equal quotients | Short; works for many sums with n / d | The end of a block must be right | The answer in an interview |
| Alternative: pairs up to √n | Half the rounds, no block ends | Needs an exact whole square root; easy to count pairs twice | If you like the picture better |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw the table for n = 10, turn from columns to rows, and point at the equal rows. The step to blocks then comes naturally.

**Is it optimal?** It's not the fastest known method. There are algorithms for such divisor sums that need about n^(1/3) steps, up to logarithmic factors. They are much harder, and nobody expects them. Here there is no lower bound from reading the input, since the input is one number.

**When another one is better in practice:** if n is at most some millions and all intermediate sums are needed, fill a table: each d adds itself to all its multiples. That's O(n log n) time and O(n) space, the harmonic sum from [[cses-common-divisors|Common Divisors]].

**Where to stop:** after Approach 3. Two million blocks are far inside the limit.

## 7. Interview script: code it and test it

### What I say while coding

> "n is a `long`, and so are `first`, `last` and `times`."

> "`last = n / times` is the largest number that still fits `times` times into n. The loop has no `first++`. It jumps to `last + 1`."

> "The sum of a range gets its own method, because there are three things to take care of: halve first, then two remainders, then the product."

> "After taking remainders, every factor is below about 10^9. So each product is below about 10^18, and that fits into a `long`. I never multiply three factors without a remainder in between."

### Testing out loud

**A normal case, n = 5:** the blocks are 1, 2 and 3 to 5. They add 5, 4 and 12. It prints `21`. Correct.

**n = 1:** `times` is 1, `last` is 1. The block adds 1 · 1. Then `first` is 2, and the loop ends. It prints `1`. Correct.

**n = 2 and n = 3:** for 2, the blocks are 1 and 2, with 2 + 2 = 4. That's σ(1) + σ(2) = 1 + 3. For 3, the blocks are 1 and 2 to 3, with 3 + 5 = 8. Correct.

**A square, n = 16:** the blocks start at 1, 2, 3, 4, 5, 6 and 9. They add 16, 16, 15, 16, 15, 42 and 100. It prints `220`. The seven blocks are one less than 2 · 4, because the quotient of 4 is 4 itself. My slow program gives 220 too.

**A true sum above the modulus, n = 40000:** the sum is 1,315,981,693. It prints `315981686`, which is 10^9 + 7 less. Correct.

**The largest input, n = 10^12:** it prints `146462362`. A separate program with whole numbers of any size gives the same.

**Official tests:** the site stores twelve CSES tests for this problem, with n up to 994,689. Approaches 2, 3 and the alternative pass all of them. Approach 1 passes the eight with small n. For the other four I stopped it after 4 seconds each. For larger n, I compared Approach 3 and the alternative with another formula and big whole numbers, for random n up to 10^9 and for values near 10^12.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | What is summed, one n, the modulus |
| Table by hand | 5 min | n = 10, columns and rows |
| Contribution formula | 4 min | d · floor(n / d), O(n) |
| Blocks | 9 min | End of a block, number of blocks |
| Sum modulo p | 5 min | Overflow, halve first |
| Code | 6 min | Loop and `sumOfRange` |
| Test | 5 min | n = 1, 5, 10 |
| Challenges and follow-ups | 6 min | Other sums with n / d |
| Reserve | 2 min | |

**Where the time should go:** into the end of a block and into the arithmetic. The rest of the program is short.

**If you get stuck:**

1. Draw the table for n = 10 and add up the rows. This leads to Approach 2.
2. If you don't see the blocks, write the quotients in one line: 10, 5, 3, 2, 2, 1, 1, 1, 1, 1.
3. If you're not sure where a block ends, ask: "Up to which d does d · t still fit into n?" If all else fails, find the end by binary search. This costs a factor of about 40, but it's correct.

## 9. Interviewer challenges

### About the idea

#### Why are there only about 2√n different quotients?

**What they are testing:** whether you can prove the running time.

**How to reason:** split d at √n. On one side count the d, on the other side count the values.

**What I say:** "Up to root n there are only root n different d, so at most that many quotients. For d above root n, the quotient is below root n. So there are fewer than root n possible values for it. Together it's at most two times root n, so about two million for 10^12."

**Nuance:** the two halves use different arguments. Counting d on both sides would give n, and counting values on both sides would give n too.

#### How do you know that the block ends exactly at n / times?

**What they are testing:** care with rounding.

**How to reason:** say what it means that the quotient is at least t: d · t ≤ n. Solve for d.

**What I say:** "The quotient of d is at least t exactly if d times t is at most n. The largest such d is n over t, rounded down. For all d in my block, the quotient is at least t by this, and at most t because d isn't smaller than `first`. The next d gives d times t above n, so its quotient is smaller."

**Nuance:** this also shows why the loop can't hang: `first` itself satisfies `first` · t ≤ n, so `last` is at least `first`.

### About the arithmetic

#### Why don't you compute (first + last) · count / 2 and take the remainder once?

**What they are testing:** whether you check sizes, and whether you know that a remainder can't be halved.

**How to reason:** put in the last block for large n.

**What I say:** "For n = 10^10, the last block has the factors 15,000,000,001 and 5,000,000,000. Their product is 7.5 · 10^19, more than a `long` can hold. It wraps around, and my test program printed −73685049 instead of 673346968. If I take the remainders first and halve at the end, it's wrong too: for n = 100,000 that gives 724740781 instead of 224740779. So I halve the even factor first."

**Nuance:** there is another correct way: multiply by 500,000,004 at the end. This number is the **inverse** of 2 modulo 10^9 + 7, because 2 · 500,000,004 leaves the remainder 1. The lesson [[a1-java-syntax-competitive|Java for competitive programming]] explains inverses.

#### Is the remainder of `times` needed as well?

**What they are testing:** whether you can bound a product instead of guessing.

**How to reason:** when is `times` large? Then the block is short.

**What I say:** "I reduce it, because then I don't have to think: both factors are below 10^9 + 7. But here one can show that it isn't necessary. For `first` up to 10^6, the block sum is small, and `times` multiplied by it is at most n for a block with one number. For larger `first`, `times` is at most 10^6, and the reduced sum is about 10^9, so the product is at most 10^15. I removed the remainder in a test, and the result for 10^12 was still right."

**Nuance:** in an interview, the extra `% MOD` is cheaper than this argument.

## 10. Follow-up questions the interviewer might ask

**"Compute the sum of the numbers of divisors instead."**
Each d gives 1 per multiple, so the sum is floor(n / 1) + … + floor(n / n). The same blocks work, with the count of a block instead of its sum. O(√n) time, O(1) space.

**"Compute σ(a) + … + σ(b)."**
Let S(n) be the answer of this task. The result is S(b) − S(a − 1). If it's negative after the remainders, add 10^9 + 7. O(√b) time, O(1) space.

**"Answer 10^5 questions with n up to 10^6."**
Fill a table with σ(i): each d adds d to all its multiples. Then build the running total. O(M log M) once for M = 10^6, and O(1) per question. The space is O(M).

**"Add up the squares of the divisors."**
The blocks stay the same. Only the sum of a block changes: 1² + … + m² is m(m + 1)(2m + 1) / 6, and a block is a difference of two such values. Divide by 2 and by 3 before taking remainders, or use the inverse of 6. O(√n) time, O(1) space.

**"Add up n mod d for all d from 1 to n."**
n mod d is n − d · floor(n / d). So the result is n · n minus the answer of this task. O(√n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for a faster way to get σ(i).** Even one step per i is too much for 10^12. The order of the sum must change.
- **Thinking that √n is enough without the second half.** Adding d · floor(n / d) only for d ≤ √n leaves out the large divisors.
- **Counting the pairs with d and e both small twice.** This happens easily in the alternative.

### Implementation mistakes

> [!MISTAKE] Halving after the remainder
> `ends % MOD * (count % MOD) % MOD / 2` is right for n = 5. For n = 100000 it gives `724740781` instead of `224740779` (verified). Small tests don't find this bug.

- **Multiplying the full factors.** `ends * count / 2 % MOD` gives `543626586` instead of `146462362` for n = 10^12 (verified). For n = 10^9 it's still right, so test the largest n.
- **`first++` instead of `first = last + 1`.** For n = 5 it gives 35 instead of 21 (verified), because parts of blocks are added again.
- **`last = n / times - 1`.** For n = 5, `last` becomes 0 in the first round, so `first` stays 1 and the loop never ends (verified).
- **`int` for n.** 10^12 doesn't fit, and `nextInt` throws an exception.

## 12. Pattern recognition

**The pattern:** swap the order of a double sum, so that each divisor reports its contribution. Then group the divisors by equal quotients floor(n / d).

**Signals in the problem statement:**

- A sum over all numbers from 1 to n, where each term is itself a sum over divisors.
- n is up to 10^12, so √n is 10^6.
- The expression n / d, rounded down, appears.

**Related problems in this list:**

- [[cses-counting-divisors|Counting Divisors]]: divisors of single numbers, with a table up to 10^6.
- [[cses-common-divisors|Common Divisors]]: every g visits its multiples, the same change of view.
- [[cses-divisor-analysis|Divisor Analysis]]: the sum of the divisors of one huge number.
- [[cses-prime-multiples|Prime Multiples]]: counts multiples up to n with n / p, too.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: counts per divisor instead of per pair.

**Takeaway:** if a sum over numbers is too long, ask what each divisor contributes. And if floor(n / d) appears, there are only about 2√n different values.

## 13. 60-second revision card

**Key insight:** the answer is the sum of d · floor(n / d). All d with the same quotient t form one block, and it ends at n / t.

**Invariant:** before each round, `total` contains all d below `first`.

**Complexity:** O(√n) time, about 2 · 10^6 blocks for n = 10^12. O(1) space.

**Code skeleton:**

```java title="Sum of Divisors with blocks of equal quotients"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong(), mod = 1_000_000_007, total = 0;
        for (long first = 1, last; first <= n; first = last + 1) {
            long times = n / first;
            last = n / times;
            long ends = first + last, count = last - first + 1;
            if (ends % 2 == 0) ends /= 2;
            else count /= 2;
            total = (total + ends % mod * (count % mod) % mod * (times % mod)) % mod;
        }
        System.out.println(total);
    }
}
```

**Main traps:**

- Halve the even factor before any remainder.
- Take the remainder of both factors before multiplying.
- Jump to `last + 1`.
- `long` everywhere.

**What to say in one breath:** "Every d appears in n over d numbers, so I sum d times n over d. For large d, this quotient repeats, so I go block by block: a block with quotient t ends at n over t. That's under two root n blocks. In each block I add t times the sum of first to last, with the halving done before the remainder."
