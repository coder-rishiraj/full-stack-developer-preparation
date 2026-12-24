---
problemId: cses-divisor-analysis
title: Divisor Analysis
source: cses
sourceUrl: https://cses.fi/problemset/task/2182
difficulty: hard
patterns: [mathematics, prime-factorization, modular-arithmetic, geometric-series, fast-exponentiation]
relatedLessons: [a1-java-syntax-competitive, a14-deriving-optimization, a1-time-complexity, a14-brute-force-first]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A large number N is given as a product of primes: each line has a prime x and its power k. For example, the lines `2 2` and `3 1` mean 2² · 3¹ = 12. Look at all divisors of N. Print three values: how many divisors there are, their sum, and their product. Each value is printed as its remainder after division by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `2`, then `2 2` and `3 1`
- Output: `6 28 1728`
- Why: N = 12 has the divisors 1, 2, 3, 4, 6, 12. These are 6 numbers, their sum is 28, and their product is 1728.

**Example 2** (an extra example)

- Input: `2`, then `2 2` and `3 2`
- Output: `9 91 10077696`
- Why: N = 36 has the divisors 1, 2, 3, 4, 6, 9, 12, 18, 36.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, where n is the number of lines with a prime.
- 2 ≤ x ≤ 10^6, and each x is a different prime.
- 1 ≤ k ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The three values have different difficulties: one is easy, one needs a formula, and one has a hidden trap.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the divisors of 12 = 2² · 3 in a table: one row without the 3, one row with it.
3. Find the count, the sum and the product of the table from the first row alone.
4. Think about k = 10^9. Which of your steps would take too long?
5. Test with 2^1, with a square such as 36, and with `5 500000002`, which must print `500000003 500000003 1000000006`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know the three values for a number M. Now multiply M by x^k, where x is a new prime. Every old divisor appears again, times 1, times x, times x², up to times x^k. What happens to the count, to the sum and to the product?

> [!HINT] Hint 2: the kind of tool you need
> The sum is multiplied by 1 + x + … + x^k. There is a formula for this geometric series, but it contains a division, so you need a modular inverse. The product needs very large powers. Use fast exponentiation. An exponent may be reduced modulo 10^9 + 6, not modulo 10^9 + 7 (Fermat's little theorem).

> [!HINT] Hint 3: almost the whole plan
> Keep `number`, `sum`, `product`, and the count of divisors a second time modulo 10^9 + 6, called `copies`. For a line x, k: `product` becomes product^(k+1) · x^(copies · k(k+1)/2). Then `sum` is multiplied by (x^(k+1) − 1) / (x − 1), and `number` and `copies` are multiplied by k + 1. The product must be updated before `copies` changes.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `6 28 1728`, Example 2 gives `9 91 10077696`
- [ ] A single prime with power 1 works
- [ ] `5 500000002` gives `500000003 500000003 1000000006`
- [ ] I can say why the exponent is reduced modulo 10^9 + 6
- [ ] I can say why "N to the power of half the count" needs care

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get N in pieces: primes with their powers. I print the number, the sum and the product of all divisors, each modulo 10^9 + 7. How large can N be?

**Interviewer:** The powers go up to 10^9, and there can be 10^5 lines.

**Me:** Then N itself is far too long to write down. For one line `2 1000000000`, N has about 300 million digits. So I can never build N. And it has 10^9 + 1 divisors, so I can't list them either.

**Interviewer:** Right. What can you do?

**Me:** I start small. For 12 = 2² · 3, I sort the divisors by how often they contain the 3.

```text
                      2^0    2^1    2^2      sum    product
without the 3          1      2      4        7        8
with one 3             3      6     12       21      216
                                            ----    -----
                                             28      1728
```

**Me:** The first row has the divisors of 4. The second row is the first row times 3. So the sum of the second row is 7 · 3 = 21. The product is 8 · 3 · 3 · 3 = 216, because each of the three numbers brings one 3. That looks like a way to grow the answer prime by prime.

**Interviewer:** Good. And the modulus?

**Me:** I may take remainders after additions and multiplications. Divisions are different, and so are exponents. I'll be careful with those two. One observation: there are only 78,498 primes up to 10^6, and each appears at most once. So n can't really reach 10^5.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| k ≤ 10^9 | No loop from 1 to k. Powers need fast exponentiation. |
| n ≤ 10^5, distinct primes x ≤ 10^6 | At most 78,498 lines are possible. Each line may cost some hundred steps. |
| Results modulo 10^9 + 7 | This number is a prime, p for short. That allows inverses and shorter exponents. |
| x ≤ 10^6 | x and x − 1 are smaller than p and not 0. So neither of them has the remainder 0. |
| Time limit 1 s | Fast input for up to 200,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| N is only given by its factorisation | I don't have to find primes. |
| The three remainders are printed separately, in the order number, sum, product | One line of output with three values. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The primes may come in any order | My solution must not depend on it. The result is the same in every order. |
| 10^9 + 7 is a prime number | This is a known fact, and I use it for inverses and exponents. |

### Edge cases I will keep in mind

- One prime with power 1: the divisors are 1 and x.
- All powers even, so N is a square, and the count of divisors is odd.
- The largest power k = 10^9, where k(k + 1)/2 is about 5 · 10^17.
- An exponent that matters modulo 10^9 + 6: `5 500000002`.
- Several primes with large powers, so that the count exceeds 10^9.

## 4. Think out loud: from first idea to best solution

> "I first list all divisors, prime by prime. Then I notice that I don't need the list: count, sum and product of the new rows follow from the old values. That removes the list, but a loop over the power remains. Two formulas replace this loop: the geometric series for the sum, and 0 + 1 + … + k for the product."

### Approach 1: List all divisors (too slow)

#### What I say out loud

> "I start with the list [1]. For each prime x with power k, I take the list k + 1 times: times 1, times x, times x², and so on. At the end I have all divisors, and I compute the three values from the list."

#### Intuition

A divisor chooses for each prime how often it's used, from 0 to k. This is explained on [[cses-counting-divisors|Counting Divisors]]. The list grows by one prime at a time:

```text
start          1
prime 2, k=2   1 | 2 | 4                  the list [1] times 1, 2, 4
prime 3, k=1   1  2  4 | 3  6  12         the list [1, 2, 4] times 1, 3
```

I store only remainders modulo p. The real divisors may be huge, but for the sum and the product the remainders are enough.

#### Algorithm

1. `divisors = [1]`.
2. For each line x, k: make a new list with k + 1 blocks. Block 0 is the old list. Each later block is the block before it, times x.
3. The number is the length of the list. Add up and multiply all entries modulo p.

#### Why it is correct

**Invariant:** after some lines, the list has one entry for each divisor of the product so far. A divisor of M · x^k, where x doesn't divide M, is a divisor of M times x^j with exactly one j from 0 to k. The blocks are these values of j.

#### Dry run

Example 1.

| Line | List after it | Length |
|---|---|---|
| start | 1 | 1 |
| 2 2 | 1, 2, 4 | 3 |
| 3 1 | 1, 2, 4, 3, 6, 12 | 6 |

The sum is 28 and the product 1728. It prints `6 28 1728`.

#### Java code

```java title="Approach 1: list all divisors (only for small numbers of divisors)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] divisors = {1};                              // the divisors of 1, later of the product so far
        for (int i = 0; i < n; i++) divisors = extend(divisors, read(in), read(in));

        long sum = 0, product = 1;
        for (long d : divisors) {
            sum = (sum + d) % MOD;
            product = product * d % MOD;
        }
        System.out.println(divisors.length % MOD + " " + sum + " " + product);
    }

    /** Every old divisor, multiplied by x^0, x^1, ..., x^k (modulo MOD). */
    static long[] extend(long[] old, int x, int k) {
        long[] all = new long[old.length * (k + 1)];
        for (int i = 0; i < all.length; i++) {
            all[i] = i < old.length ? old[i] : all[i - old.length] * x % MOD;
        }
        return all;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(D)**, where D is the number of divisors: the product of all (k + 1). The lists on the way are shorter, and each is at most half as long as the next one. So together they are at most 2D long. But for one line with k = 10^9, D is already 10^9 + 1. For 30 lines with k = 1, it's 2^30. And with 78,498 primes there is no hope.

#### Space complexity

**O(D)**. A list of 10^9 `long` values would need 8 GB.

#### The bridge to the next approach

> "At the end I only need three numbers, not the list. In my table for 12, I got the second row's sum and product from the first row, without looking at single divisors. So I don't store the list. I store its count, its sum and its product, and update these three."

### Approach 2: Keep three numbers, add row by row (too slow)

#### What I say out loud

> "I keep the number, the sum and the product of the divisors so far. For a new prime x, row j holds all old divisors times x^j. The row's sum is x times the sum of the row before. The row's product grows by x once for every divisor in the row. So I add k rows, one after the other."

#### Intuition

Let the old divisors have the count c, the sum S and the product P. The new prime x gives these rows:

```text
row    entries                sum          product
0      d1   d2   ...  dc      S            P
1      x*d1 x*d2 ... x*dc     S * x        P * x^c
2      ... times x^2          S * x^2      P * x^(2c)
...
k      ... times x^k          S * x^k      P * x^(kc)
```

From one row to the next, the sum is multiplied by x. The product is multiplied by x^c, since all c entries get a factor x. I call x^c the `step`.

**How do I compute x^c for a large c?** With **fast exponentiation**. x^10 is (x^5)², and x^5 is (x²)² · x. So squaring lets me halve the exponent, and I need about 30 rounds for an exponent of 10^9. The page [[cses-exponentiation|Exponentiation]] builds this up from zero, and so does [[nc-pow-x-n|Pow(x, n)]].

**The count c gets too large.** With many primes, c has thousands of digits. I need it only as an exponent, so I'd like a shorter exponent with the same result. **Fermat's little theorem** helps: if p is a prime and a is not a multiple of p, then a^(p−1) leaves the remainder 1. So powers repeat with the period p − 1. I may add or remove p − 1 from the exponent as often as I like. Therefore I keep the count a second time, modulo p − 1 = 10^9 + 6. I call it `copies`.

A small example with p = 7: the powers of 3 are 3, 2, 6, 4, 5, 1, and then again 3, 2, 6, … The period is 6, not 7. So 3^8 has the same remainder as 3^2, and 8 modulo 6 is 2. With 8 modulo 7 = 1, I'd get 3^1, which is wrong.

#### Algorithm

1. Start with N = 1: `number`, `sum`, `product` and `copies` are all 1.
2. For each line x, k: compute `step` = x^`copies`.
3. Start with row 0: `rowSum = sum`, `rowProduct = product`. For j = 1 to k: multiply `rowSum` by x and `rowProduct` by `step`. Add `rowSum` to `sum`, and multiply `product` by `rowProduct`.
4. Multiply `number` by k + 1 modulo p, and `copies` by k + 1 modulo p − 1.

#### Why it is correct

The rows together are the list of Approach 1. The sum of all rows is the sum of the row sums, and the same holds for products. The table above shows how a row follows from the one before. The base of `step` is a prime x ≤ 10^6, so it isn't a multiple of p, and Fermat's theorem allows the reduced exponent.

#### Dry run

Example 1.

| Line | Row | rowSum | rowProduct | sum | product |
|---|---|---|---|---|---|
| 2 2, step = 2^1 = 2 | 0 | 1 | 1 | 1 | 1 |
| | 1 | 2 | 2 | 3 | 2 |
| | 2 | 4 | 4 | 7 | 8 |
| 3 1, step = 3^3 = 27 | 0 | 7 | 8 | 7 | 8 |
| | 1 | 21 | 216 | 28 | 1728 |

After the first line, `number` and `copies` are 3. After the second line they are 6. It prints `6 28 1728`.

#### Java code

```java title="Approach 2: keep three numbers, add row by row (only for small exponents)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long number = 1, sum = 1, product = 1;              // of the divisors of 1
        long copies = 1;                                    // the number of divisors modulo MOD - 1
        for (int i = 0; i < n; i++) {
            int x = read(in), k = read(in);
            long[] grown = addRows(sum, product, x, k, power(x, copies));
            sum = grown[0];
            product = grown[1];
            number = number * (k + 1) % MOD;
            copies = copies * (k + 1) % (MOD - 1);
        }
        System.out.println(number + " " + sum + " " + product);
    }

    /** Row j holds the old divisors times x^j. Returns the sum and the product of the rows 0 to k. */
    static long[] addRows(long sum, long product, int x, int k, long step) {
        long rowSum = sum, rowProduct = product;            // row 0: the old divisors
        for (int j = 1; j <= k; j++) {
            rowSum = rowSum * x % MOD;                      // every divisor of the row grows by x
            rowProduct = rowProduct * step % MOD;           // so the product grows by x^copies
            sum = (sum + rowSum) % MOD;
            product = product * rowProduct % MOD;
        }
        return new long[] {sum, product};
    }

    /** base to the power of exponent, modulo MOD, with one squaring per binary digit of the exponent. */
    static long power(long base, long exponent) {
        long result = 1;
        base %= MOD;
        while (exponent > 0) {
            if (exponent % 2 == 1) result = result * base % MOD;
            base = base * base % MOD;
            exponent /= 2;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers quickly. All of them are at most 10^9, so its `double` values are exact.

#### Time complexity

**O(K + n log p)**, where K is the sum of all powers k. One power needs about 30 rounds. But K can be up to 78,498 · 10^9, almost 8 · 10^13. A single line with k = 10^9 already takes 10^9 rounds, too much for one second.

#### Space complexity

**O(1)**. The list is gone.

#### The bridge to the next approach

> "The loop over the rows does two regular things. The row sums are S, Sx, Sx², … up to Sx^k. That's S times a geometric series, and there is a formula. The row products are P, P·x^c, P·x^(2c), … If I multiply them all, I get P to the power k + 1, and x to the power c + 2c + … + kc. That's c times (1 + 2 + … + k). So both loops can go."

### Approach 3: Closed formulas for each prime (recommended)

#### What I say out loud

> "For each prime I update three values with formulas. The number gets the factor k + 1. The sum gets the factor 1 + x + … + x^k, which is (x^(k+1) − 1) / (x − 1). The product becomes P^(k+1) · x^(c · k(k+1)/2), where c is the number of divisors before this prime. Exponents are reduced modulo p − 1. The division becomes a multiplication by the inverse."

#### Intuition

**The sum.** Let G = 1 + x + x² + … + x^k. This is a **geometric series**. I multiply it by x and write it below:

```text
x * G =       x + x^2 + ... + x^k + x^(k+1)
    G =   1 + x + x^2 + ... + x^k
-------------------------------------------
x * G - G =  x^(k+1) - 1
```

Everything in the middle disappears. So G · (x − 1) = x^(k+1) − 1. For x = 2 and k = 2: 7 · 1 = 8 − 1.

**Dividing modulo p.** I know the remainder of x^(k+1) − 1, not the number itself. I can't divide a remainder by x − 1 in the usual way. Instead I multiply by the **inverse** of x − 1. That's the number whose product with x − 1 leaves the remainder 1. By Fermat, (x − 1)^(p−1) leaves the remainder 1. So (x − 1)^(p−2) is the inverse. It exists because x − 1 is between 1 and 999,999, so it isn't a multiple of p. More about inverses is on [[cses-binomial-coefficients|Binomial Coefficients]] and in the lesson [[a1-java-syntax-competitive|Java for competitive programming]].

**The product.** I multiply all k + 1 rows of the table:

```text
row 0      P
row 1      P * x^c
row 2      P * x^(2c)
...
row k      P * x^(kc)
           -----------------------------------
together   P^(k+1) * x^(c * (0 + 1 + ... + k))
```

And 0 + 1 + … + k = k(k + 1)/2. For 12 this is: P = 8, c = 3, k = 1, so 8² · 3^(3 · 1) = 64 · 27 = 1728.

This is how the state grows for Example 1:

```mermaid title="The state after each line of Example 1"
flowchart LR
    A["N = 1: count 1, sum 1, product 1"] -->|"2 with k = 2"| B["N = 4: count 3, sum 7, product 8"]
    B -->|"3 with k = 1"| C["N = 12: count 6, sum 28, product 1728"]
```

Notice that each step needs only the box before it. The product needs the count from that box, 3 and not 6.

#### Algorithm

1. Start with `number`, `sum`, `product` and `copies` = 1.
2. For each line x, k:
   - `series` = (x^(k+1) − 1) · (x − 1)^(p−2) modulo p.
   - `levels` = k(k + 1)/2 modulo p − 1.
   - `product` = `product`^(k+1) · x^(`levels` · `copies` modulo p − 1).
   - `sum` = `sum` · `series`, and `number` = `number` · (k + 1), both modulo p.
   - `copies` = `copies` · (k + 1) modulo p − 1. This comes last.
3. Print `number`, `sum` and `product`.

#### Why it is correct

**Invariant:** after some lines, `number`, `sum` and `product` are the three values for the product M of these prime powers, modulo p. And `copies` is the number of divisors of M modulo p − 1. For M = 1 the only divisor is 1, so all start values are 1.

**One step.** The divisors of M · x^k are the rows d · x^j, as in Approach 1. The table gives the three formulas for the true values. What is left is to check the remainders:

- The count and the sum use additions, multiplications and one inverse of a number that isn't a multiple of p.
- For the product, the exponent of x is c · k(k + 1)/2. The prime x isn't a multiple of p. So by Fermat the exponent may be reduced modulo p − 1. This allows me to use `copies` and `levels` instead of the true numbers.
- The exponent k + 1 of `product` is at most 10^9 + 1. It is used as it is.

**Sizes.** k(k + 1) is at most about 10^18, so it fits into a `long`, and half of it is about 5 · 10^17. After the reduction, `levels` and `copies` are both below 10^9 + 6, so their product is below about 10^18. All other products have two factors below 10^9 + 7.

**The 30-second version to say to the interviewer:**

> "I add one prime at a time. All old divisors come k + 1 times, multiplied by x to the 0, 1, up to k. So the count gets the factor k + 1, and the sum gets the geometric series. In the product, every copy brings the old product once, so it's P to the k + 1. And x comes in with 0 + 1 + … + k for each old divisor, so its exponent is the old count times k(k + 1)/2. Exponents are taken modulo p − 1, because powers repeat with that period."

#### Dry run

Example 1 (N = 12) and Example 2 (N = 36). All numbers are small, so no remainder is taken.

| Line | copies before | series | levels | product | number | sum |
|---|---|---|---|---|---|---|
| start | | | | 1 | 1 | 1 |
| 2 2 | 1 | 7 | 3 | 1³ · 2^(3 · 1) = 8 | 3 | 7 |
| 3 1 (Example 1) | 3 | 4 | 1 | 8² · 3^(1 · 3) = **1728** | **6** | **28** |
| 3 2 (Example 2) | 3 | 13 | 3 | 8³ · 3^(3 · 3) = 512 · 19683 = **10077696** | **9** | **91** |

The last two lines are alternatives. Both start from the line `2 2`.

#### Java code

```java title="Approach 3: closed formulas for each prime (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long number = 1, sum = 1, product = 1;              // of the divisors of 1
        long copies = 1;                                    // the number of divisors modulo MOD - 1
        for (int i = 0; i < n; i++) {
            long x = read(in), k = read(in);
            long series = (power(x, k + 1) - 1) * power(x - 1, MOD - 2) % MOD;    // 1 + x + ... + x^k
            long levels = k * (k + 1) / 2 % (MOD - 1);      // 0 + 1 + ... + k
            product = power(product, k + 1) * power(x, levels * copies % (MOD - 1)) % MOD;
            sum = sum * series % MOD;
            number = number * (k + 1) % MOD;
            copies = copies * (k + 1) % (MOD - 1);
        }
        System.out.println(number + " " + sum + " " + product);
    }

    /** base to the power of exponent, modulo MOD, with one squaring per binary digit of the exponent. */
    static long power(long base, long exponent) {
        long result = 1;
        base %= MOD;
        while (exponent > 0) {
            if (exponent % 2 == 1) result = result * base % MOD;
            base = base * base % MOD;
            exponent /= 2;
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

**O(n log p)**. Each line needs four calls of `power`. The exponents are below 2^30, so each call takes at most 30 rounds with at most two multiplications. For 78,498 lines, that's at most 78,498 · 4 · 60, about 1.9 · 10^7 multiplications with a remainder. This is below the rough 10^8 per second. On my laptop the largest input took about 0.1 seconds (JDK 17, three runs with the start of the JVM).

#### Space complexity

**O(1)**. The lines are processed while reading.

#### The bridge to the next approach

> "This is my solution. There is a famous shortcut for the product: the divisors form pairs with the product N, so the product of all is N to the power of half the count. It needs care when the count is odd. Let me show it, because interviewers often ask for it."

### Alternative: The product as N to the power of half the count

#### What I say out loud

> "Divisors come in pairs d and N / d. Each pair has the product N. If there are D divisors, there are D / 2 pairs, so the product is N^(D/2). If D is odd, N is a square, and I use its root instead: root^D."

#### Intuition

For N = 12 the pairs are 1 · 12, 2 · 6 and 3 · 4. Three pairs, so the product is 12³ = 1728.

For N = 36 there are nine divisors: 1 · 36, 2 · 18, 3 · 12, 4 · 9, and the 6 alone. The product is 36^4 · 6. Since 36 = 6², this is 6^8 · 6 = 6^9.

**When is D odd?** D is the product of all k + 1. It's odd exactly if all k are even. Then N is a square, and its root has the powers k / 2.

**The trap.** I know D only as a remainder modulo p − 1, and a remainder can't be halved safely. If D is really 2 · (p − 1), its remainder is 0, and half of it is 0. The true half is p − 1. Here both give the same power. But if D is p + 1, an even number, the remainder is 2, and half of it is 1. The true half is (p + 1) / 2, and this is a different exponent. So I must halve one of the factors k + 1 before I multiply them.

#### Algorithm

1. Compute `number` and `sum` as in Approach 3.
2. Compute N modulo p as `whole`, and the product of all x^(k/2) as `root`, with k / 2 rounded down.
3. Multiply all factors k + 1 into `exponent` modulo p − 1. Halve the first factor that is even.
4. If a factor was halved, the product is `whole`^`exponent`. Otherwise all k are even, and it's `root`^`exponent`.

#### Why it is correct

Multiply the product Q of all divisors by itself, and sort the second copy as N / d. Then Q · Q is the product of all d · (N / d), so it's N^D. If some k + 1 is even, then D / 2 is a whole number, and Q = N^(D/2), because both are positive. If all k are even, N = root², so N^D = (root^D)² and Q = root^D. Neither N nor its root is a multiple of p, so the exponents may be reduced modulo p − 1.

#### Dry run

| Input | Factors k + 1 | Halved | whole | root | exponent | product |
|---|---|---|---|---|---|---|
| Example 1: 2², 3¹ | 3, 2 | the 2 becomes 1 | 12 | not used | 3 · 1 = 3 | 12³ = **1728** |
| Example 2: 2², 3² | 3, 3 | none | 36 | 6 | 3 · 3 = 9 | 6^9 = **10077696** |

#### Java code

```java title="Alternative: the product as N to the power of half the count"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long number = 1, sum = 1;
        long whole = 1, root = 1;                           // the given number, and its root if it is a square
        long exponent = 1;                                  // modulo MOD - 1
        boolean halved = false;
        for (int i = 0; i < n; i++) {
            long x = read(in), k = read(in);
            number = number * (k + 1) % MOD;
            sum = sum * ((power(x, k + 1) - 1) * power(x - 1, MOD - 2) % MOD) % MOD;
            whole = whole * power(x, k) % MOD;
            root = root * power(x, k / 2) % MOD;            // only used if every k is even
            long factor = k + 1;
            if (!halved && factor % 2 == 0) {               // halve the first even factor, once
                factor /= 2;
                halved = true;
            }
            exponent = exponent * factor % (MOD - 1);
        }
        long product = power(halved ? whole : root, exponent);
        System.out.println(number + " " + sum + " " + product);
    }

    /** base to the power of exponent, modulo MOD, with one squaring per binary digit of the exponent. */
    static long power(long base, long exponent) {
        long result = 1;
        base %= MOD;
        while (exponent > 0) {
            if (exponent % 2 == 1) result = result * base % MOD;
            base = base * base % MOD;
            exponent /= 2;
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

**O(n log p)**: again four powers per line, and one at the end.

#### Space complexity

**O(1)**.

## 5. Comparison table

n = number of lines, D = number of divisors, K = the sum of all powers k, p = 10^9 + 7. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all divisors | O(D) | O(D) | O(D) |
| 2. Row by row | O(K + n log p) | O(K + n log p) | O(1) |
| 3. Closed formulas | O(n log p) | O(n log p) | O(1) |
| Alternative: N^(D/2) | O(n log p) | O(n log p) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all divisors | Easy to believe; gives the divisors | Memory and time explode | If the divisors themselves are needed, and there are few |
| 2. Row by row | No inverse, no formulas | A loop up to k | If all powers are small |
| 3. Closed formulas | One rule per value, no special cases | Two different moduli | The answer in an interview |
| Alternative: N^(D/2) | A short argument for the product | The odd case and the halving | If you know the pair argument and handle squares |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw the two rows for 12 and read off the three update rules. All of them come from the same picture.

**Is it optimal?** A program must read essentially all n lines, so O(n) is a lower bound. The factor log p comes from the powers and is about 30. Nobody will ask you to remove it.

**When another one is better in practice:** if the task asked only for the product, the alternative has less to explain. For the count alone, one multiplication per line is enough.

**Where to stop:** after Approach 3. Mention the pair argument as a check: for 12, 12³ is 1728.

## 7. Interview script: code it and test it

### What I say while coding

> "I need the count twice. `number` is modulo p, because it's printed. `copies` is modulo p − 1, because it's used as an exponent."

> "The order of the updates matters. The product uses the count of the old divisors, so `copies` is updated at the end."

> "x and k are `long`, so that k · (k + 1) is computed as `long`. With `int` it would overflow."

> "I halve k(k + 1) before I take the remainder. One of two neighbours is even, so this is exact."

> "`power(x, k + 1) - 1` can't be negative: x isn't a multiple of p, so the power is at least 1."

### Testing out loud

**A normal case, 12:** after `2 2` the state is 3, 7, 8. For `3 1`, the series is 4, and the product is 64 · 27 = 1728. It prints `6 28 1728`. With the lines swapped, the result is the same. Correct.

**One prime with power 1, `2 1`:** the divisors are 1 and 2. The series is 3, `levels` is 1, and the product is 1 · 2 = 2. It prints `2 3 2`. For `999983 1` it prints `2 999984 999983`. Correct.

**A square, 36:** `9 91 10077696`, traced above. No special case was needed. Correct.

**The largest power, `2 1000000000`:** k(k + 1)/2 is 500,000,000,500,000,000. Its remainder modulo p − 1 is 500,000,018. The program prints `1000000001 281250001 32768`. My second formula and the reference with big numbers agree.

**An exponent that matters, `5 500000002`:** the product is 5 to the power of 500,000,002 · 500,000,003 / 2. Modulo p − 1 this is 500,000,003, exactly half of p − 1. The result is 1,000,000,006, which stands for −1. The program prints `500000003 500000003 1000000006`, as in the official test. A program that reduces the exponent modulo p fails here.

**Large powers of several primes, `2 1000000000`, `3 1000000000`, `5 1`:** the count is above 10^18. It prints `72 505401241 533371000`. The alternative gives the same.

**Official tests:** the site stores five CSES tests for this problem. Approach 3 and the alternative pass all of them. Approach 2 passes four; I stopped it after 4 seconds at the one with powers up to 965,067,804. Approach 1 passes the two smallest and can't build the lists of the others. I also compared the programs with a plain search for divisors for every N up to 400, and with other formulas for all 78,498 primes at once.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | N can't be built; three remainders |
| Rows for 12 | 6 min | Count, sum, product of a row |
| Sum formula | 5 min | Geometric series, inverse |
| Product formula | 8 min | Exponent c · k(k+1)/2, modulo p − 1 |
| Code | 8 min | `power`, four updates in the right order |
| Test | 5 min | 12, 36, one prime |
| Challenges and follow-ups | 7 min | Why p − 1, pairs, squares |
| Reserve | 2 min | |

**Where the time should go:** into the product. The count and the sum are standard, and most mistakes happen in the exponent.

**If you get stuck:**

1. Go back to the table for 12. Every formula can be read from two rows.
2. If you forgot the formula of the series, write G and x · G below each other and subtract.
3. If you aren't sure about the modulus of exponents, test with p = 7 and the powers of 3.
4. If the product doesn't work out, present the count and the sum first. They are two thirds of the output.

## 9. Interviewer challenges

### About the exponents

#### Why do you reduce exponents modulo p − 1 and not modulo p?

**What they are testing:** whether you understand Fermat's theorem or only remember a rule.

**How to reason:** ask after how many steps the powers of a number repeat.

**What I say:** "For a prime p and a number a that isn't a multiple of p, a to the p − 1 leaves the remainder 1. So after p − 1 steps the powers start again. An exponent e can be written as q · (p − 1) + r, and the first part contributes only ones. So r is enough. With modulo p, `5 500000002` prints 433373144 as the product, and the right answer is 1000000006."

**Nuance:** small tests don't show this mistake. Both examples stay right, because their exponents are far below p. And the theorem needs that a isn't a multiple of p. Here a is a prime up to 10^6, so that holds.

#### Why do you keep the count twice?

**What they are testing:** whether you mix up the two roles of a number.

**How to reason:** from a remainder modulo p, you can't get the remainder modulo p − 1.

**What I say:** "The count is printed modulo p, and it's used as an exponent modulo p − 1. If I know only the remainder modulo p, the true count is lost. So I carry both from the start. When I used `number` as the exponent for the lines 2^1000000000, 3^1000000000 and 5, the product was 677070465 instead of 533371000."

**Nuance:** as long as the true count is below 10^9 + 6, both are equal. That's why this mistake, too, survives small tests.

### About the formulas

#### Isn't the product N to the power of D / 2? Why don't you use that?

**What they are testing:** whether you see the odd case and the problem of halving.

**How to reason:** test it with a square. Then ask how to halve a number of which you know only a remainder.

**What I say:** "It's true, but D can be odd. For 36, D is 9, and rounding it down to 4 gives 36^4 = 1,679,616 instead of 10,077,696. The square root of N repairs this. And I must halve a factor of D before I take remainders. So there are two cases to handle. My update rule has no cases."

**Nuance:** the pair argument is a good check of the result, and some interviewers prefer it. So know both.

#### What if x − 1 were a multiple of p?

**What they are testing:** when an inverse exists.

**How to reason:** x − 1 would have the remainder 0, and 0 has no inverse.

**What I say:** "Here it can't happen, because x is at most a million. In general, x would leave the remainder 1. Then every power of x is 1, and the series is k + 1. So that would be a special case."

**Nuance:** the series can also be computed without any inverse, by halving: a sum of 2m terms is the sum of m terms times (1 + x^m). It costs O(log k) too, and it works for every modulus. My tests use it as the reference.

## 10. Follow-up questions the interviewer might ask

**"What if you get N itself, up to 10^12, and not its factorisation?"**
Factorise it first with trial division up to 10^6, as on [[cses-counting-divisors|Counting Divisors]]. Then use the same formulas. O(√N) time, O(1) space.

**"Give the sum of the squares of the divisors."**
Replace x by x² in the series: 1 + x² + x^4 + … + x^(2k). Its value is (x^(2k+2) − 1) / (x² − 1). O(n log p) time, O(1) space. Check that x² − 1 = (x − 1)(x + 1) isn't a multiple of p. That's true, since both factors are smaller than p.

**"Count only the divisors that are squares."**
The power j of each prime must be even, so there are floor(k / 2) + 1 choices per prime. Multiply them. O(n) time, O(1) space.

**"The same prime can appear in several lines."**
Then add up the powers of equal primes first, in an array of 10^6 + 1 `long` values. The powers can then exceed 10^9 a lot. So k(k + 1)/2 may overflow, and k + 1 can be a multiple of p. Halve the even factor first, reduce exponents modulo p − 1 and the count modulo p. O(n log p + M) time and O(M) space with M = 10^6.

**"After each line, print the three values for the product so far."**
Approach 3 already has them after each line. Print them inside the loop. The alternative would need one more power per line. O(n log p) time, O(1) space besides the output.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to compute N.** Its remainder modulo p is not enough to find divisors, and N itself has millions of digits.
- **Using N^(D/2) for a square without care.** For 36, half of 9 is rounded down.
- **Reducing an exponent modulo p.** The examples stay right. `5 500000002` gives `433373144` instead of `1000000006` (verified).
- **Dividing remainders.** The division by x − 1 must be a multiplication by the inverse.

### Implementation mistakes

> [!MISTAKE] Updating the count before the product
> If `copies` is multiplied by k + 1 first, Example 1 prints `6 28 191102976` instead of `6 28 1728` (verified). The exponent of x must use the number of the old divisors.

- **Forgetting that the old product is repeated.** Without the power k + 1, Example 1 gives the product 216 instead of 1728 (verified).
- **`k` instead of `k(k + 1)/2`.** Example 1 gives 432 (verified).
- **`x^k − 1` in the series.** Example 1 then gives the sum 3 instead of 28 (verified).
- **Using `number` as exponent.** For 2^1000000000, 3^1000000000 and 5^1, the product is wrong (verified).
- **`int` for k when computing k(k + 1).** For k = 10^9 the result needs about 60 bits.

## 12. Pattern recognition

**The pattern:** build a number prime by prime. Many values about its divisors follow from the old values and one factor per prime.

**Signals in the problem statement:**

- The input is a prime factorisation, or can be turned into one.
- The question is about all divisors: how many, their sum, their product.
- Powers up to 10^9 and a prime modulus: fast exponentiation, inverses, and exponents modulo p − 1.

**Related problems in this list:**

- [[cses-counting-divisors|Counting Divisors]]: the count for many small numbers, and how to factorise.
- [[cses-sum-of-divisors|Sum of Divisors]]: the sum of the divisors for all numbers up to n.
- [[cses-exponentiation|Exponentiation]]: fast powers modulo a prime.
- [[cses-exponentiation-ii|Exponentiation II]]: a power in the exponent, with the same reduction modulo p − 1.
- [[cses-counting-lcm-arrays|Counting LCM Arrays]]: also treats every prime on its own and multiplies.
- [[nc-pow-x-n|Pow(x, n)]]: fast exponentiation from the beginning.

**Takeaway:** add one prime at a time and look at the rows. If a count is used as an exponent, carry it modulo p − 1.

## 13. 60-second revision card

**Key insight:** a new prime x with power k repeats all old divisors k + 1 times, multiplied by x^0 to x^k.

**Invariant:** after each line, the three values belong to the product of all lines so far, and `copies` is the count modulo p − 1.

**Complexity:** O(n log p) time, O(1) space.

**Code skeleton:**

```java title="Divisor Analysis, prime by prime"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        long number = 1, sum = 1, product = 1, copies = 1;
        for (int n = read(in); n > 0; n--) {
            long x = read(in), k = read(in);
            product = power(product, k + 1) * power(x, k * (k + 1) / 2 % (MOD - 1) * copies % (MOD - 1)) % MOD;
            sum = sum * (power(x, k + 1) - 1) % MOD * power(x - 1, MOD - 2) % MOD;
            number = number * (k + 1) % MOD;
            copies = copies * (k + 1) % (MOD - 1);
        }
        System.out.println(number + " " + sum + " " + product);
    }

    static long power(long base, long exponent) {
        long result = 1;
        for (; exponent > 0; exponent /= 2, base = base * base % MOD) {
            if (exponent % 2 == 1) result = result * base % MOD;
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

- Exponents modulo 10^9 + 6, everything else modulo 10^9 + 7.
- Update the product before the count.
- Divide by x − 1 with an inverse.
- k(k + 1)/2 as `long`, halved before the remainder.

**What to say in one breath:** "Each new prime copies all old divisors k + 1 times, times x to the j. So the count gets k + 1, the sum gets the geometric series, and the product becomes P to the k + 1 times x to the old count times k(k + 1)/2. I use fast powers and an inverse, and I keep the count modulo p − 1 as well, because it's an exponent."
