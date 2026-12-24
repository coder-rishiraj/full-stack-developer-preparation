---
problemId: cses-binomial-coefficients
title: Binomial Coefficients
source: cses
sourceUrl: https://cses.fi/problemset/task/1079
difficulty: medium
patterns: [mathematics, combinatorics, number-theory, precomputation]
relatedLessons: [a11-2d-dp, a9-combinations, a13-powers-of-two, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have a different things and want to choose b of them. The order of choosing does not matter. The number of ways is called a binomial coefficient, "a choose b". You get n pairs a and b. For each pair, print this number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

The statement gives a formula: a! / (b! · (a − b)!). Here a! means 1 · 2 · 3 · … · a, and 0! is 1.

**Example 1** (the CSES example)

```text
Input     Output
3
5 3       10
8 1       8
9 5       126
```

For `5 3`: 5! = 120, 3! = 6 and 2! = 2. And 120 / (6 · 2) = 10.

**Example 2** (an extra example)

```text
Input     Output
4
0 0       1
7 7       1
33 16     166803103
34 17     333606206
```

There is one way to choose nothing from nothing, and one way to choose all 7 of 7. 33 choose 16 is 1166803110. That is larger than 10^9 + 7, so the remainder 166803103 is printed. 34 choose 17 is 2333606220, with the remainder 333606206.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 0 ≤ b ≤ a ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The formula is given, so the task looks finished. Try to find out where it breaks.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Find a slow solution that uses only additions. Count its steps and its memory.
3. Take the formula with small numbers, but work modulo 7: 5 choose 3 should be 10, so 3 modulo 7. Where do you get into trouble?
4. Think about which work is shared by all 100,000 questions.
5. Test with both examples, and with b = 0 and b = a.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> All questions use factorials of numbers up to 10^6. How long does it take to compute all of these factorials once? Then only the division is left.

> [!HINT] Hint 2: the kind of tool you need
> You can't divide remainders like normal numbers. But you can multiply by a number that undoes a multiplication. It is called the modular inverse. For a prime p, the inverse of x is x^(p − 2) modulo p, if x is not a multiple of p.

> [!HINT] Hint 3: almost the whole plan
> Fill `fact[i]` = i! modulo p for all i up to the largest a. Compute the inverse of the last factorial with one fast power. Then fill `inverse[i]`, the inverse of i!, from the top down: `inverse[i - 1] = inverse[i] * i`. Each answer is `fact[a] * inverse[b] * inverse[a - b]`, with a remainder after each multiplication.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 10, 8, 126
- [ ] `0 0` gives 1
- [ ] `34 17` gives 333606206
- [ ] I can say why a normal division is wrong for `34 17`
- [ ] I can say how many multiplications one question costs

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the ways to choose b out of a things, and I print the count modulo 10^9 + 7. The formula is given with factorials. Can b be larger than a?

**Interviewer:** No, b is between 0 and a.

**Me:** Good. Let me check the formula by hand with 5 and 3. The choices of 3 out of A, B, C, D, E are ABC, ABD, ABE, ACD, ACE, ADE, BCD, BCE, BDE, CDE. That's 10, and 120 / 12 = 10.

**Interviewer:** So what is the difficulty?

**Me:** Two things. 10^6! has more than five million digits, so I need remainders. And then there's a division. Let me test whether I may divide remainders. I take modulus 7 and the numbers from above.

```text
exact                 120 / 12 = 10          10 modulo 7 = 3
with remainders       120 -> 1,  12 -> 5     1 / 5 = 0 in Java
```

**Me:** That gives 0 instead of 3. So multiplication and addition work with remainders, but division doesn't. I need a replacement for it.

**Interviewer:** Right. Is there something else you notice in the limits?

**Me:** 100,000 questions, but all with numbers up to a million. So preparing something for all numbers up to a million is worth it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| a ≤ 10^6 | A table with one entry per number is fine. A table with one entry per pair is not. |
| a ≤ 10^6 is smaller than 10^9 + 7 | No factorial that I need is a multiple of 10^9 + 7. That will make the division possible. |
| n ≤ 10^5 | A question may cost a few hundred steps, but not a million. |
| 0 ≤ b ≤ a | Every question has a positive answer before the remainder is taken. |
| Time limit 1 s | Fast input for 200,001 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| b is never larger than a | I need no case with the answer 0, and `a - b` is a valid index. |
| 0! is 1 | `0 0`, `a 0` and `a a` need no special treatment. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 10^9 + 7 is a prime | The replacement for the division depends on it. It's a well-known prime. |
| I may read all questions before answering | Then I can make the tables only as large as the largest a. Tables for 10^6 would be fine too. |

### Edge cases I will keep in mind

- a = 0, so b = 0 as well.
- b = 0 and b = a.
- An answer that is larger than 10^9 + 7 before the remainder is taken.
- The largest a, with b in the middle.
- b = 1 with the largest a.

## 4. Think out loud: from first idea to best solution

> "There is a way with additions only, Pascal's triangle, but it needs a cell for every pair. The formula needs only 2b factors for a question, if I can divide modulo a prime. Fermat's theorem gives me that. Then I see that all questions use the same factorials, so I store them. At the end, one division is left per question, and I can prepare these too."

### Approach 1: Pascal's triangle (too slow)

#### What I say out loud

> "To choose k out of r things, I look at the last thing. Either I take it, and choose k − 1 from the others. Or I leave it, and choose k from the others. So each number is the sum of two numbers for r − 1. I fill a table row by row. No division at all, but half a trillion cells."

#### Intuition

This table is called **Pascal's triangle**. It is a small case of [[a11-2d-dp|dynamic programming]].

```text
r = 0    1
r = 1    1   1
r = 2    1   2   1
r = 3    1   3   3   1
r = 4    1   4  [6] [4]  1          6 + 4
r = 5    1   5  10 [10]  5   1       = 10, "5 choose 3"
k =      0   1   2   3   4   5
```

Notice the marked cells. The 3 things out of 5 contain the fifth thing or not. With it, there are "4 choose 2" = 6 ways for the rest. Without it, there are "4 choose 3" = 4 ways.

#### Algorithm

1. Read all questions and find the largest a.
2. For each row r from 0 to that number: the first and the last cell are 1. Every other cell is `c[r-1][k-1] + c[r-1][k]`, modulo 10^9 + 7.
3. For each question, print `c[a][b]`.

#### Why it is correct

Every choice of k things either contains the last thing or doesn't, and never both. So the two counts add up without a gap and without counting twice. The borders are 1, since there is one way to choose nothing and one way to choose everything. A sum of two remainders may be reduced, as shown on the page [[cses-exponentiation|Exponentiation]].

#### Dry run

Example 1. The largest a is 9, so the program fills the rows 0 to 9.

| Row r | Cells |
|---|---|
| 0 | 1 |
| 1 | 1, 1 |
| 2 | 1, 2, 1 |
| 3 | 1, 3, 3, 1 |
| 4 | 1, 4, 6, 4, 1 |
| 5 | 1, 5, 10, **10**, 5, 1 |
| 6 | 1, 6, 15, 20, 15, 6, 1 |
| 7 | 1, 7, 21, 35, 35, 21, 7, 1 |
| 8 | 1, **8**, 28, 56, 70, 56, 28, 8, 1 |
| 9 | 1, 9, 36, 84, 126, **126**, 84, 36, 9, 1 |

The three bold cells are the answers 10, 8 and 126. The other 52 cells were only needed on the way, or not at all.

#### Java code

```java title="Approach 1: Pascal's triangle (only for small a)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), largest = 0;
        int[] a = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = read(in);
            b[i] = read(in);
            largest = Math.max(largest, a[i]);
        }
        int[][] c = triangle(largest);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) out.append(c[a[i]][b[i]]).append('\n');
        System.out.print(out);
    }

    /** Pascal's triangle: c[r][k] = number of ways to choose k of r things, modulo MOD. */
    static int[][] triangle(int largest) {
        int[][] c = new int[largest + 1][];
        for (int r = 0; r <= largest; r++) {
            c[r] = new int[r + 1];                          // row r has the places 0..r
            c[r][0] = 1;
            c[r][r] = 1;
            for (int k = 1; k < r; k++) c[r][k] = (int) (((long) c[r - 1][k - 1] + c[r - 1][k]) % MOD);
        }
        return c;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(A² + n)**, where A is the largest a. The triangle has (A + 1)(A + 2) / 2 cells, one addition each. For A = 10^6 that is about 5 · 10^11 cells. At a rough 10^8 simple steps per second, this takes more than an hour.

#### Space complexity

**O(A²)**. 5 · 10^11 `int` values are 2 · 10^12 bytes, so 2 TB. The limit is 512 MB. Memory fails before time does.

#### The bridge to the next approach

> "For one question I fill a whole triangle. The formula needs only a few factors: 9 choose 5 is (6 · 7 · 8 · 9) / (1 · 2 · 3 · 4). Both products are easy to compute with remainders. What stops me is the one division at the end. So I should find out what dividing means for remainders."

### Approach 2: One product per question (too slow)

#### What I say out loud

> "I cancel (a − b)! in the formula. Then b factors are above the fraction bar and b factors below. I multiply both products modulo p. For the division I use the modular inverse, the number that undoes a multiplication. By Fermat's theorem, that's x^(p − 2)."

#### Intuition

**Cancelling.** Choosing 5 of 9 things is the same as leaving out 4. So I may take k = the smaller one of b and a − b.

```text
9!            1·2·3·4·5 · 6·7·8·9        6 · 7 · 8 · 9        3024
-------   =   --------------------   =   -------------   =   ------  = 126
5! · 4!       1·2·3·4·5 · 1·2·3·4        1 · 2 · 3 · 4         24
```

**Dividing modulo a prime.** Dividing by 24 means: find the number that gives 3024 when multiplied by 24. With normal numbers, I can multiply by 1/24, because 24 · 1/24 = 1. Among remainders there are no fractions. But there may be a whole number y for which 24 · y has the remainder 1. Such a y is called the **modular inverse** of 24. With modulus 7, every number except 0 has one:

```text
x                      1    2    3    4    5    6
inverse of x           1    4    5    2    3    6
x · inverse            1    8   15    8   15   36
remainder modulo 7     1    1    1    1    1    1
```

Back to the example from the interview: 120 / 12 modulo 7 is 1 / 5. The inverse of 5 is 3, and 1 · 3 = 3. That is the right remainder of 10.

**How to find the inverse.** [[cses-exponentiation-ii|Exponentiation II]] proves Fermat's little theorem: for a prime p, and x not a multiple of p, x^(p − 1) has the remainder 1. I split off one factor:

```text
x · x^(p-2)  =  x^(p-1)   ->   1       modulo p
```

So x^(p − 2) is the inverse of x. With the fast power from [[cses-exponentiation|Exponentiation]], this takes 45 multiplications for p = 10^9 + 7. For x = 24 the inverse is 41666667. Check: 24 · 41666667 = 1000000008 = p + 1.

#### Algorithm

1. k = min(b, a − b).
2. `above` = the product of a − k + 1, …, a. `below` = the product of 1, …, k. Take remainders after each multiplication.
3. Print `above * power(below, p - 2)`, modulo p.

#### Why it is correct

Let C be the exact answer. Then C · k! = (a − k + 1) · … · a, with whole numbers. So C · `below` and `above` have the same remainder. Now I multiply both sides by the inverse of `below`. On the left, `below` times its inverse has the remainder 1, and C is left. On the right is what the program prints.

The inverse exists: k is smaller than the prime p, so k! has only factors smaller than p, and p doesn't divide it.

#### Dry run

`9 5`, so k = min(5, 4) = 4.

| i | Factor above | `above` | `below` |
|---|---|---|---|
| start | | 1 | 1 |
| 1 | 6 | 6 | 1 |
| 2 | 7 | 42 | 2 |
| 3 | 8 | 336 | 6 |
| 4 | 9 | 3024 | 24 |

Then the inverse of 24 is 41666667, and 3024 · 41666667 has the remainder 126.

`5 3` has k = 2: `above` goes 4, 20 and `below` goes 1, 2. The inverse of 2 is 500000004, and the answer is 10.

#### Java code

```java title="Approach 2: one product per question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int a = read(in), b = read(in);
            out.append(product(a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** a over b modulo MOD: multiply above and below the fraction bar, then divide once. */
    static long product(int a, int b) {
        int k = Math.min(b, a - b);                         // choosing b or leaving out b: take the shorter one
        long above = 1, below = 1;
        for (int i = 1; i <= k; i++) {
            above = above * (a - k + i) % MOD;
            below = below * i % MOD;
        }
        return above * power(below, MOD - 2) % MOD;         // power(x, MOD - 2) is the inverse of x
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1, square = base;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            e >>= 1;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k + log p)** for one question with k = min(b, a − b), and **O(n · (A + log p))** in total. The worst question is a = 10^6 and b = 500,000, with 10^6 multiplications. 10^5 such questions need 10^11 multiplications. That is about a quarter of an hour by the rough rule. For a single question, this approach is very good.

#### Space complexity

**O(1)** besides the output text.

#### The bridge to the next approach

> "Two questions with large numbers multiply nearly the same factors again. The product 1 · 2 · … · k is a factorial, and it's the beginning of every larger factorial. So I compute all factorials once and store them. Then each question only looks up three of them."

### Approach 3: Table of factorials, one inverse per question

#### What I say out loud

> "I store i! modulo p for all i up to the largest a. That's one multiplication per entry. For a question I look up a!, b! and (a − b)!, multiply the last two, and use one inverse. So about 47 multiplications per question."

#### Intuition

Each factorial is the previous one times one more factor. This is the idea of [[a2-prefix-suffix|prefix sums]], with products.

```text
i          0    1    2    3    4     5     6      7       8        9
fact[i]    1    1    2    6   24   120   720   5040   40320   362880
              ·1   ·2   ·3   ·4   ·5    ·6     ·7      ·8       ·9
```

A question picks three entries. For `9 5` these are the places 9, 5 and 4.

#### Algorithm

1. Read all questions. A = the largest a.
2. `fact[0] = 1`, and `fact[i] = fact[i - 1] * i % MOD` for i = 1 to A.
3. For each question: `below = fact[b] * fact[a - b] % MOD`. Print `fact[a] * power(below, p - 2) % MOD`.

#### Why it is correct

`fact[i]` is the remainder of i!, since each step multiplies by i. The exact answer C satisfies C · b! · (a − b)! = a!. Multiplying by the inverse of b! · (a − b)! leaves C, as in Approach 2. The inverse exists, because all factors are at most 10^6 and so smaller than the prime p.

#### Dry run

Example 1, with the table from above.

| Question | `fact[a]` | `fact[b]` · `fact[a - b]` | Inverse of that | Output |
|---|---|---|---|---|
| `5 3` | 120 | 6 · 2 = 12 | 83333334 | 10 |
| `8 1` | 40320 | 1 · 5040 = 5040 | 900198419 | 8 |
| `9 5` | 362880 | 120 · 24 = 2880 | 825347228 | 126 |

#### Java code

```java title="Approach 3: table of factorials, one inverse per question"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), largest = 0;
        int[] a = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = read(in);
            b[i] = read(in);
            largest = Math.max(largest, a[i]);
        }
        long[] fact = new long[largest + 1];                // fact[i] = i! modulo MOD
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            long below = fact[b[i]] * fact[a[i] - b[i]] % MOD;
            out.append(fact[a[i]] * power(below, MOD - 2) % MOD).append('\n');
        }
        System.out.print(out);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1, square = base;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            e >>= 1;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(A + n log p).** The table needs A multiplications. A question needs 1 for `below`, 45 for the inverse, and 1 for the result. With A = 10^6 and n = 10^5 that is 10^6 + 4.7 · 10^6 = 5.7 · 10^6 multiplications with a remainder. That is fast enough.

#### Space complexity

**O(A + n)**: about 8 MB for the `long` table, and the stored questions.

#### The bridge to the next approach

> "This would pass. But most of the time now goes into inverses, 45 multiplications each. The numbers that I invert are always factorials, and there are only A + 1 of them. Can I prepare their inverses as well? One fast power per entry would be 45 million multiplications. But neighbouring factorials differ by one factor, and so do their inverses."

### Approach 4: Factorials and their inverses (recommended)

#### What I say out loud

> "I store the inverse of every factorial too. I compute only the last one with a fast power. The others follow going down: the inverse of (i − 1)! is the inverse of i! times i. Then a question is three lookups and two multiplications."

#### Intuition

Think of fractions first. 1/4! is 1/24, and 1/3! is 1/6. To get from 1/24 to 1/6, multiply by 4. In general:

```text
   1            1                     1
--------  =  ------- · i,   since   ------------- · i   is   1/(i-1)!
 (i-1)!        i!                   (i-1)! · i
```

The same holds for modular inverses. So I walk up once and down once:

```mermaid title="Up with factorials, one fast power, down with the inverses (largest a = 5)"
flowchart LR
    F0["0! = 1"] -->|"·1"| F1["1! = 1"] -->|"·2"| F2["2! = 2"]
    F2 -->|"·3"| F3["3! = 6"] -->|"·4"| F4["4! = 24"] -->|"·5"| F5["5! = 120"]
    F5 ==>|"power p − 2"| I5["inverse of 120"]
    I5 -->|"·5"| I4["inverse of 24"] -->|"·4"| I3["inverse of 6"]
    I3 -->|"·3"| I2["inverse of 2"] -->|"·2"| I1["1"] -->|"·1"| I0["1"]
```

Notice that there is only one thick arrow. All other arrows are single multiplications. Going down with the factor i, the last factor of i! is removed again.

#### Algorithm

1. Read all questions. A = the largest a.
2. Fill `fact[0]` to `fact[A]` as before.
3. `inverse[A] = power(fact[A], p - 2)`.
4. For i = A down to 1: `inverse[i - 1] = inverse[i] * i % MOD`.
5. For each question, print `fact[a] * inverse[b] % MOD * inverse[a - b] % MOD`.

#### Why it is correct

**The table of inverses.** Invariant: when the loop reaches i, `inverse[i] · i!` has the remainder 1. For i = A this is Fermat's theorem; A is smaller than p, so p doesn't divide A!. For the step down:

```text
inverse[i-1] · (i-1)!  =  inverse[i] · i · (i-1)!  =  inverse[i] · i!   ->  1
```

So `inverse[i - 1]` is the inverse of (i − 1)!.

**The answer.** The exact answer C satisfies C · b! · (a − b)! = a!. I multiply both sides by `inverse[b]` and `inverse[a - b]`. On the left only C is left, on the right is the value that the program prints. Both have the same remainder, and the printed one is between 0 and p − 1.

**There is only one inverse.** If y and z are both inverses of x, then y = y · (x · z) = (y · x) · z = z, modulo p. So it doesn't matter how I found it.

**The 30-second version to say to the interviewer:**

> "a choose b is a! over b! times (a − b)!. I work modulo a prime, so instead of dividing I multiply by the inverse, which is x to the power p − 2 by Fermat's theorem. I store all factorials up to the largest a, and all their inverses. The inverses need only one fast power for the largest factorial. Going down, I multiply by i to cancel the last factor. Every question is then two multiplications."

#### Dry run

Example 1. The largest a is 9.

| i | `fact[i]` | `inverse[i]` |
|---|---|---|
| 0 | 1 | 1 |
| 1 | 1 | 1 |
| 2 | 2 | 500000004 |
| 3 | 6 | 166666668 |
| 4 | 24 | 41666667 |
| 5 | 120 | 808333339 |
| 6 | 720 | 301388891 |
| 7 | 5040 | 900198419 |
| 8 | 40320 | 487524805 |
| 9 | 362880 | 831947206 |

The column `fact` is filled from top to bottom. The column `inverse` starts at the bottom with the fast power and is filled upwards. For example, 808333339 · 5 has the remainder 41666667.

| Question | `fact[a]` | `inverse[b]` | `half` | `inverse[a - b]` | Output |
|---|---|---|---|---|---|
| `5 3` | 120 | 166666668 | 20 | 500000004 | 10 |
| `8 1` | 40320 | 1 | 40320 | 900198419 | 8 |
| `9 5` | 362880 | 808333339 | 3024 | 41666667 | 126 |

`half` is a! / b!. For `5 3` that is 4 · 5 = 20, and for `9 5` it is 6 · 7 · 8 · 9 = 3024, the product from Approach 2.

#### Java code

```java title="Approach 4: factorials and their inverses (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), largest = 0;
        int[] a = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = read(in);
            b[i] = read(in);
            largest = Math.max(largest, a[i]);
        }
        long[] fact = new long[largest + 1];                // fact[i] = i! modulo MOD
        long[] inverse = new long[largest + 1];             // inverse[i] = the inverse of i!
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[largest] = power(fact[largest], MOD - 2);   // the only division
        for (int i = largest; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            long half = fact[a[i]] * inverse[b[i]] % MOD;
            out.append(half * inverse[a[i] - b[i]] % MOD).append('\n');
        }
        System.out.print(out);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1, square = base;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            e >>= 1;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(A + log p + n).** Two loops with A multiplications each, one fast power with 45, and two multiplications per question. For the largest input that is 2 · 10^6 + 45 + 2 · 10^5 ≈ 2.2 · 10^6 multiplications with a remainder. By the rough rule of 10^8 steps per second, that is a few hundredths of a second.

#### Space complexity

**O(A + n)**: two `long` tables, about 16 MB together, and the stored questions.

## 5. Comparison table

n = number of questions, A = the largest a, p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Pascal's triangle (too slow) | O(A² + n) | O(A² + n) | O(A²) |
| 2. One product per question (too slow) | O(sum of min(b, a − b) + n log p) | O(n · (A + log p)) | O(1) |
| 3. Factorials, one inverse per question | O(A + n log p) | O(A + n log p) | O(A + n) |
| 4. Factorials and their inverses | O(A + log p + n) | O(A + log p + n) | O(A + n) |

The output text is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Pascal's triangle (too slow) | Only additions, so it works for every modulus | 2 TB for a = 10^6 | If a is at most a few thousand |
| 2. One product per question (too slow) | No table | Up to 10^6 multiplications per question | For a single question, also with a huge a and a small b |
| 3. Factorials, one inverse per question | One table, easy to explain | 47 multiplications per question | If you want the shortest safe way; it passes here |
| 4. Factorials and their inverses | Two multiplications per question | A second table | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Approach 3 is a good place to stop on the way: it is fast enough for these limits, and you can say so.

**Is it optimal?** All n questions have to be read, so O(n) is a lower bound. The preparation of 10^6 entries costs about as much as reading the input. I don't know of a reason to look for anything better here.

**When another one is better in practice:** if the modulus is not a prime, or if a is small, take Pascal's triangle. If there is only one question, take Approach 2.

**Where to stop:** after Approach 4. Don't start with special cases for b = 0 or b = a. The tables handle them.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all questions first, so that the tables get the right size. Fixed tables for a million would be as good."

> "`fact[0]` is 1. If I forget that, everything is 0."

> "The exponent is `MOD - 2`. This is the only fast power in the program."

> "The second loop runs downwards. It reads `inverse[i]` and writes `inverse[i - 1]`."

> "There are three factors, so I take the remainder after each multiplication. Three remainders multiplied don't fit in a `long`."

### Testing out loud

**A normal case, `9 5`:** 362880 times the inverse of 120 gives 3024. Times the inverse of 24 gives 126. Correct.

**a = 0, `0 0`:** both tables have one entry. `fact[0]` = 1, and the inverse of 1 is 1. The downward loop doesn't run. It prints 1. Correct.

**b = 0, `7 0`:** 5040 · 1 = 5040, times the inverse of 7!, which is 900198419, gives 1. Correct.

**b = a, `7 7`:** 5040 · 900198419 has the remainder 1. Times `inverse[0]` = 1 gives 1. Correct.

**An answer above p, `34 17`:** `fact[34]` is 943272305, already a remainder. `half` is 635727291, and the output is 333606206. That is 2333606220 − 2 · 1000000007. Correct.

**The largest a, `1000000 500000`:** it prints 996692777. I can't check that by hand. My tests compute it a second way, from its prime factors, and get the same.

**b = 1 with the largest a, `1000000 1`:** it prints 1000000. Correct.

**Official tests:** the site stores 6 of the 11 CSES tests. Five have 100 questions with a up to 1000, and one is `1 0`. All programs on this page pass them. My own tests add 100,000 questions with a up to 10^6 for Approaches 3 and 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Meaning, range of b, 0! |
| Pascal's triangle | 4 min | The rule, 5 · 10^11 cells |
| Division | 8 min | Why remainders can't be divided, the inverse, Fermat |
| Tables | 6 min | Factorials up, inverses down |
| Code | 7 min | Two tables, one power, the answers |
| Test | 5 min | `9 5`, `0 0`, `7 7`, a value above p |
| Follow-ups | 10 min | Other moduli, small primes, counting problems |
| Reserve | 2 min | |

**Where the time should go:** into the inverse. If the interviewer understands why x^(p − 2) replaces a division, the rest follows quickly.

**If you get stuck:**

1. Use modulus 7 and write down the inverses by trying. Then you see what you are looking for.
2. If you forget the downward trick, compute one inverse per question. That is Approach 3, and it passes.
3. If you forget Fermat's theorem, say what you need: a number y with x · y ≡ 1. Then offer Pascal's triangle as a correct solution for small a.

## 9. Interviewer challenges

### About dividing and the tables

#### Why can't you divide the remainders with `/`?

**What they are testing:** whether you know which operations survive the modulus.

**How to reason:** find a small case where it fails.

**What I say:** "Because the remainder of a! is no longer a multiple of b! · (a − b)!. As long as a! is smaller than p, nothing has been cut off, and `/` works. That's up to 12!. From 13! on it breaks. I tried it: with `/`, `12 5` still prints 792, but `13 1` prints 0 instead of 13."

**Nuance:** all three official example lines have a ≤ 9. So this bug passes the example.

#### When does an inverse not exist?

**What they are testing:** the conditions of the method.

**How to reason:** look for an x where x · y can never have the remainder 1.

**What I say:** "If x and the modulus have a common divisor larger than 1. Modulo 10, the products of 2 are always even, so they never end in 1. With a prime modulus, only the multiples of p have no inverse. Here all factors are at most 10^6 and p is about 10^9, so no factorial is a multiple of p."

**Nuance:** if a could reach p, a! would have the remainder 0 and the formula would give 0 / 0. Then another method is needed, see section 10.

#### Why do you fill the inverses from the top down?

**What they are testing:** whether you see what each direction costs.

**How to reason:** compare what you must know for a step up and for a step down.

**What I say:** "A step up would be the inverse of i! = the inverse of (i − 1)! times the inverse of i. For that I need the inverse of i, which is a new problem in each step. A step down multiplies by i itself, which I know. So one fast power at the top is enough."

**Nuance:** there is also a way up. For i from 2 on, the inverse of i can be computed from a smaller one: `inv[i] = (MOD - MOD / i) * inv[MOD % i] % MOD`. This works because MOD = q · i + r gives i · q ≡ −r. It needs a third table here, so I don't use it.

#### Is the size of the tables a problem?

**What they are testing:** a feeling for memory.

**How to reason:** entries times bytes.

**What I say:** "Two tables with a million `long` values are 16 MB. The limit is 512 MB. With `int` tables it would be 8 MB, since remainders fit in an `int`. Then I must cast to `long` before multiplying."

**Nuance:** without the cast, the products overflow. With two `int` tables and no cast, I got 717174966 instead of 10 for the single question `5 3`.

## 10. Follow-up questions the interviewer might ask

**"What if the modulus is a small prime, and a can be larger than it?"**
Use Lucas' theorem. Write a and b in base p, and multiply the binomial coefficients of the digits. If a digit of b is larger than the digit of a, the answer is 0. I state it here without a proof. O(p) for the tables and O(log a / log p) per question, O(p) space.

**"What if the modulus is not a prime?"**
For small a, use Pascal's triangle: O(A²) time, and O(A) space if you sort the questions by a and keep one row. For large a, compute the exponent of each prime in the answer, by counting how often it divides a!, b! and (a − b)!. Then multiply the prime powers. O(A log log A) for the primes once, then about O(A / log A) primes per question. No division modulo anything is needed. My tests use this as a second method.

**"Can you find an inverse without Fermat's theorem?"**
Yes, with the extended Euclidean algorithm. It finds whole numbers y and z with x · y + m · z = 1. Then y is the inverse of x modulo m. It works for every modulus m that has no common divisor with x. O(log m) time, O(1) space.

**"In how many ways can you order a word with repeated letters?"**
The number of orders is n! divided by the factorial of each letter's count. With the two tables: one lookup and one multiplication per different letter. O(n) time and space. That is [[cses-creating-strings-ii|Creating Strings II]].

**"In how many ways can you give m apples to n children?"**
Draw the apples as stars and put n − 1 bars between them. Every row of m stars and n − 1 bars is one way. So the answer is (m + n − 1) choose m. O(m + n) time and space for the tables. That is [[cses-distributing-apples|Distributing Apples]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Dividing remainders.** `fact[a] / below` prints the right answers for Example 1, but `1` for `34 17` and `0` for `13 1` (verified).
- **Building Pascal's triangle because the example is small.** For a = 10^6 it needs 2 TB.
- **Using x^(p − 1) as the inverse.** That power is always 1. The inverse has the exponent p − 2. With `MOD - 1`, the single question `5 3` prints `144000` (verified). That is 120 · 1200, so the wrong factors stay in the answer.
- **Not asking whether p divides a factorial.** Here it can't. With a small prime modulus, the same program would be wrong.

### Implementation mistakes

> [!MISTAKE] Three factors, one remainder
> Without the `% MOD` after the first product, `5 3` prints `-582343998` instead of 10 (verified). `8 1` is still right, because its second factor is 1.

- **Forgetting `inverse[a - b]`.** `5 3` prints `20`, and `9 5` prints `3024` (verified). This is the number of *ordered* choices.
- **Forgetting `fact[0] = 1`.** Every answer is `0` (verified).
- **Shifting the factor in the downward loop.** With `inverse[i] * (i - 1)`, `5 3` gives `800000008` (verified). The last step also multiplies by 0, so `inverse[0]` is 0, and `1 0` gives 0 (verified).
- **`int` tables without a cast.** Example 1 prints `410135922 522848649 -998102393` instead of 10, 8, 126 (verified).

## 12. Pattern recognition

**The pattern:** prepare factorials and inverse factorials once, and answer each counting question with a few multiplications.

**Signals in the problem statement:**

- "In how many ways", with a formula that contains factorials.
- A prime modulus and a division.
- Many questions, but all numbers below about 10^6 or 10^7.

**Related problems in this list:**

- [[cses-exponentiation|Exponentiation]]: the fast power behind the inverse.
- [[cses-exponentiation-ii|Exponentiation II]]: Fermat's little theorem with its proof.
- [[cses-creating-strings-ii|Creating Strings II]]: one factorial divided by several others.
- [[cses-distributing-apples|Distributing Apples]]: turn the question into one binomial coefficient.
- [[cses-bracket-sequences-i|Bracket Sequences I]]: a formula with a binomial coefficient and one more division.
- [[nc-unique-paths|Unique Paths]]: a small binomial coefficient, exact and without a modulus.

**Takeaway:** modulo a prime, "divide by x" means "multiply by x^(p − 2)". And if you divide by factorials, one such power is enough for all of them.

## 13. 60-second revision card

**Key insight:** a choose b = a! · inverse(b!) · inverse((a − b)!) modulo p. All inverses follow from the inverse of the largest factorial.

**Invariant:** `inverse[i] · i!` has the remainder 1; one step down multiplies by i.

**Complexity:** O(A) for the tables, O(1) per question, O(A) space.

**Code skeleton:**

```java title="Binomial coefficients with fixed tables"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007, MAX = 1_000_000;

    public static void main(String[] args) throws IOException {
        long[] fact = new long[MAX + 1], inverse = new long[MAX + 1];
        fact[0] = 1;
        for (int i = 1; i <= MAX; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[MAX] = power(fact[MAX], MOD - 2);
        for (int i = MAX; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int n = read(in); n > 0; n--) {
            int a = read(in), b = read(in);
            out.append(fact[a] * inverse[b] % MOD * inverse[a - b] % MOD).append('\n');
        }
        System.out.print(out);
    }

    static long power(long square, int e) {
        long result = 1;
        for (; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- No `/` on remainders.
- The exponent is p − 2.
- `fact[0] = 1`.
- A remainder after each of the two multiplications.

**What to say in one breath:** "The formula divides factorials, and I can't divide remainders. But p is a prime, so x to the power p − 2 undoes a multiplication by x. I store all factorials up to a million, compute one inverse for the largest, and multiply by i on the way down to get all the others. Then each question is two multiplications."
