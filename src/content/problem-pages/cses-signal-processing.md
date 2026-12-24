---
problemId: cses-signal-processing
title: Signal Processing
source: cses
sourceUrl: https://cses.fi/problemset/task/2113
difficulty: hard
patterns: [advanced, fft, convolution, divide-and-conquer, modular-arithmetic]
relatedLessons: [a2-array-string-traversal, a2-sliding-window, a1-time-complexity, a1-recursion, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a signal of n numbers and a mask of m numbers. The mask slides over the signal from left to right. At first, only its last number lies over the first number of the signal. At the end, only its first number lies over the last number of the signal. At each stop, multiply every mask number with the signal number under it, and add up these products. Parts of the mask that stick out count nothing. Print the sums for all n + m − 1 stops.

**Example 1** (the CSES example)

```text
Input            Output
5 3              3 11 13 10 16 9 4
1 3 2 1 4
1 2 3
```

At the first stop, the 3 of the mask lies over the 1 of the signal: 1 · 3 = 3. At the second stop, 2 and 3 lie over 1 and 3: 1 · 2 + 3 · 3 = 11. At the last stop, the 1 of the mask lies over the 4: 4 · 1 = 4.

**Example 2** (an extra example, the mask is longer than the signal)

```text
Input            Output
2 3              6 35 52 5
2 5
1 10 3
```

The sums are 2 · 3 = 6, then 2 · 10 + 5 · 3 = 35, then 2 · 1 + 5 · 10 = 52, and 5 · 1 = 5.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- All numbers of the signal and the mask are between 1 and 100.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution trains your handling of borders. The fast one needs one change of view.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. Which mask places lie over the signal at stop s?
3. Count its multiplications for n = m = 200,000.
4. Take two fixed numbers, one from the signal and one from the mask. At which stop do they meet? Write this as a formula.
5. Test with a mask that is longer than the signal, and with a mask that reads differently from the back.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Signal place i and mask place j meet at exactly one stop. In the formula for this stop, i has a plus and j has a minus. What could you do to the mask so that both have a plus?

> [!HINT] Hint 2: the kind of tool you need
> Write the mask from back to front. Then stop s collects all products with i + j = s. These are the coefficients of a product of two polynomials. A number-theoretic transform (NTT) or an FFT multiplies them in N log N steps.

> [!HINT] Hint 3: almost the whole plan
> The largest possible sum is 200,000 · 100 · 100 = 2 · 10^9. If you calculate modulo a prime above that, the remainder is the answer. The prime 2013265921 = 15 · 2^27 + 1 with the generator 31 fits, and products of two remainders stay inside `long`. Reverse the mask, fill both lists with zeros up to a power of two of at least n + m − 1, transform both, multiply place by place, transform back. The first n + m − 1 numbers are the output, in order.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `3 11 13 10 16 9 4`
- [ ] A mask longer than the signal works
- [ ] I print exactly n + m − 1 numbers
- [ ] I can say at which stop signal place i meets mask place j
- [ ] I know the largest possible sum, and why my modulus is large enough

## 3. Interview script: understand the problem (≈3 min)

**Me:** The mask starts with only its last number on the signal, and it ends with only its first number on it?

**Interviewer:** Yes. There are n + m − 1 positions.

**Me:** Let me draw Example 1, to be sure about the direction.

```text
signal            1   3   2   1   4

stop 0    1   2   3                          1*3             =  3
stop 1        1   2   3                      1*2 + 3*3       = 11
stop 2            1   2   3                  1*1 + 3*2 + 2*3 = 13
stop 3                1   2   3              3*1 + 2*2 + 1*3 = 10
stop 4                    1   2   3          2*1 + 1*2 + 4*3 = 16
stop 5                        1   2   3      1*1 + 4*2       =  9
stop 6                            1   2   3  4*1             =  4
```

**Me:** That matches the output. The mask is moved, but never turned around?

**Interviewer:** Right.

**Me:** Can the mask be longer than the signal?

**Interviewer:** Yes. n and m are independent.

**Me:** Then at some stops the mask sticks out on both sides. The largest sum has 200,000 products of 100 · 100, so 2 · 10^9. That's below 2^31, but only a little.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | Each signal number meets each mask number once. That's up to 4 · 10^10 products, too many. |
| 1 ≤ a_i, b_i ≤ 100 | A sum is at most min(n, m) · 10^4 ≤ 2 · 10^9. This decides which modulus is large enough. |
| Time limit 1 s | I need something close to N log N. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The mask is not turned around | The order of the mask matters. The fast solution has to reverse it on purpose. |
| Parts outside the signal count nothing | It is the same as a signal with zeros on both sides. |
| m may be larger than n | The borders of the loop need both a `max` and a `min`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The sums must be exact | All input numbers are whole, so I expect whole results. |
| The output is one line | The example shows it. |

### Edge cases I will keep in mind

- One signal number and one mask number.
- A mask of length 1.
- A mask that is longer than the signal.
- All numbers are 100.

## 4. Think out loud: from first idea to best solution

> "The direct way multiplies every signal number with every mask number, 4 · 10^10 products. But the pairs are grouped in a regular way: the stop depends only on i − j. If I reverse the mask, it depends on i + j, and that is a product of polynomials. Then I can use a fast multiplication."

### Approach 1: Slide the mask (too slow)

#### What I say out loud

> "For each stop, I work out where the first mask number lies. Then I loop over the part of the mask that is above the signal."

#### Intuition

This follows the picture row by row. Let stops and places count from 0. At stop s, the last mask number lies over signal place s. So the first one lies over place `left = s - (m - 1)`, which can be negative.

#### Algorithm

1. For each stop s from 0 to n + m − 2, set `left = s - (m - 1)`.
2. Mask place j lies over signal place `left + j`. This is inside the signal for j from `max(0, -left)` up to, but not including, `min(m, n - left)`.
3. Add up `a[left + j] * b[j]` for these j.

#### Why it is correct

The condition 0 ≤ left + j < n is the same as −left ≤ j < n − left. Together with 0 ≤ j < m, this gives exactly the borders of the loop. So every overlapping pair is used, and no other.

#### Dry run

Example 1.

| s | `left` | j from, to | Products | `c[s]` |
|---|---|---|---|---|
| 0 | −2 | 2, 3 | 1 · 3 | 3 |
| 1 | −1 | 1, 3 | 1 · 2, 3 · 3 | 11 |
| 2 | 0 | 0, 3 | 1 · 1, 3 · 2, 2 · 3 | 13 |
| 3 | 1 | 0, 3 | 3 · 1, 2 · 2, 1 · 3 | 10 |
| 4 | 2 | 0, 3 | 2 · 1, 1 · 2, 4 · 3 | 16 |
| 5 | 3 | 0, 2 | 1 · 1, 4 · 2 | 9 |
| 6 | 4 | 0, 1 | 4 · 1 | 4 |

"To" is not included. There are 15 = 5 · 3 products: every pair once.

#### Java code

```java title="Approach 1: slide the mask (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[n], b = new int[m];
        for (int i = 0; i < n; i++) a[i] = read(in);
        for (int j = 0; j < m; j++) b[j] = read(in);

        long[] c = slide(a, b);
        StringBuilder out = new StringBuilder();
        for (long sum : c) out.append(sum).append(' ');
        System.out.println(out);
    }

    /** c[s] = the sum of the products when the last mask value lies over a[s]. */
    static long[] slide(int[] a, int[] b) {
        int n = a.length, m = b.length;
        long[] c = new long[n + m - 1];
        for (int s = 0; s < c.length; s++) {
            int left = s - (m - 1);                         // where the first mask value lies, may be negative
            int from = Math.max(0, -left), to = Math.min(m, n - left);
            for (int j = from; j < to; j++) c[s] += a[left + j] * b[j];
        }
        return c;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads up to 400,002 numbers quickly, and all answers go into one `StringBuilder`.

#### Time complexity

**O(n · m).** Each signal number meets each mask number at one stop. For the largest input that is 4 · 10^10 products. My laptop needed 28 seconds, measured once. All times on this page come from one laptop with JDK 17 and include the start of the JVM.

#### Space complexity

**O(1)** besides the input and the n + m − 1 answers.

#### The bridge to the next approach

> "The loop has no wasted products: each one belongs to an answer. So I can't skip any, I have to calculate groups of them together. Signal place i and mask place j meet at stop i − j + (m − 1). If I number the mask from the back, r = m − 1 − j, then the stop is i + r. That's how exponents add up when I multiply polynomials."

### Approach 2: Reverse the mask, multiply with Karatsuba

#### What I say out loud

> "I write the mask backwards. Then the answer for stop s is the sum of all products with i + r = s. This is a product of two lists, a convolution. For that, Karatsuba needs three products of half size where the direct way needs four."

#### Intuition

```text
signal  a = 1 3 2 1 4        mask  1 2 3   reversed  r = 3 2 1

             r0 = 3   r1 = 2   r2 = 1
  a0 = 1        3        2        1
  a1 = 3        9        6        3          fields with the same i + r
  a2 = 2        6        4        2          lie on one diagonal
  a3 = 1        3        2        1
  a4 = 4       12        8        4

diagonal 0:  3            diagonal 1:  9 + 2 = 11
diagonal 2:  6 + 6 + 1 = 13            ...           diagonal 6:  4
```

Notice that diagonal s is exactly the sum for stop s. No shift of the index is needed, because the first stop is where the *last* mask number meets the first signal number, and this is place 0 of both lists.

Without the reversal, the sum over pairs with a fixed difference is called a **correlation**. With it, the sum over pairs with a fixed total is a **convolution**. The product of two lists by three half-size products is explained in [[cses-apples-and-bananas|Apples and Bananas]].

#### Algorithm

1. Fill both lists with zeros up to a common power of two. Store mask number j at place m − 1 − j.
2. Multiply the lists: for length 64 or less with two loops, else with `low`, `high` and `all` from three calls of half the length. The middle part is `all - low - high`.
3. Print the first n + m − 1 numbers.

#### Why it is correct

Signal place i and mask place j meet at stop s = i − j + m − 1. The mask number j is stored at r = m − 1 − j, so s = i + r. The product of the lists collects at place s exactly the pairs with i + r = s.

The product with three calls is right because (L + H)(L' + H') − LL' − HH' is the sum of the mixed products. The sums of halves never grow above the sum of a whole list, 2 · 10^7. So every number in between is at most 4 · 10^14, far inside `long`.

#### Dry run

Example 1, with `SMALL` = 4 so that one split is visible. The length is 8.

| Part | Lists | Product |
|---|---|---|
| `low` | 1 3 2 1 and 3 2 1 0 | 3 11 13 10 4 1 0 0 |
| `high` | 4 0 0 0 and 0 0 0 0 | all 0 |
| `all` | 5 3 2 1 and 3 2 1 0 | 15 19 17 10 4 1 0 0 |
| `all - low - high`, added from place 4 | | 12 8 4 0 0 0 0 0 |

At place 4, the 4 from `low` and the 12 meet: 16. Place 5 gets 1 + 8 = 9, and place 6 gets 0 + 4. The result is 3 11 13 10 16 9 4.

#### Java code

```java title="Approach 2: reversed mask and Karatsuba (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SMALL = 64;                            // from here on, the double loop is faster

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int size = 1;
        while (size < Math.max(n, m)) size *= 2;
        long[] a = new long[size], r = new long[size];
        for (int i = 0; i < n; i++) a[i] = read(in);
        for (int j = 0; j < m; j++) r[m - 1 - j] = read(in);    // the mask from back to front

        long[] c = karatsuba(a, r);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n + m - 1; s++) out.append(c[s]).append(' ');
        System.out.println(out);
    }

    /** The product of two lists with the same length, a power of two. The result has twice this length. */
    static long[] karatsuba(long[] a, long[] b) {
        int size = a.length, half = size / 2;
        long[] c = new long[2 * size];
        if (size <= SMALL) {
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) c[i + j] += a[i] * b[j];
            }
            return c;
        }
        long[] low = karatsuba(Arrays.copyOf(a, half), Arrays.copyOf(b, half));
        long[] high = karatsuba(Arrays.copyOfRange(a, half, size), Arrays.copyOfRange(b, half, size));
        long[] sumA = new long[half], sumB = new long[half];
        for (int i = 0; i < half; i++) {
            sumA[i] = a[i] + a[half + i];
            sumB[i] = b[i] + b[half + i];
        }
        long[] all = karatsuba(sumA, sumB);                 // low + both mixed products + high
        for (int i = 0; i < size; i++) {
            c[i] += low[i];
            c[half + i] += all[i] - low[i] - high[i];
            c[size + i] += high[i];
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

**O(K^1.59)** with K = max(n, m), as log₂ 3 ≈ 1.585. For 200,000 numbers the length is 262,144. This gives 531,441 small products of 4,096 multiplications each, about 2.2 · 10^9. On my laptop this took 1.17 to 1.32 seconds, which is above the limit of 1 second.

#### Space complexity

**O(K)**: the lists of one path of the recursion get half as long on each level.

#### The bridge to the next approach

> "The view as a product is right, only the multiplication isn't fast enough. The fastest one that I know goes through values at roots of unity. And here I may be lucky: all answers are at most 2 · 10^9. If I find a prime slightly above that, one transform modulo this prime gives the exact answer."

### Approach 3: Reverse the mask, multiply with one NTT (recommended)

#### What I say out loud

> "I calculate modulo the prime 2013265921. It is larger than every possible answer, so the remainder is the answer. I transform the signal and the reversed mask, multiply the values place by place, and transform back. That's N log N."

#### Intuition

**A short reminder of the transform.** [[cses-apples-and-bananas|Apples and Bananas]] builds it up from zero. In short:

- A polynomial with at most N coefficients is fixed by its values at N places. For values, a product is one multiplication per place.
- As places, take the powers of a number w with w^N = 1. They come in pairs x and −x. With even and odd coefficients, A(x) = E(x²) + x · O(x²) and A(−x) = E(x²) − x · O(x²). So one problem becomes two of half the size.
- The way back is the same with 1/w, and then a division by N.

Modulo a prime p, such a w exists for every N that divides p − 1. This version is called the **number-theoretic transform (NTT)**.

**The choice of the prime.** I have three wishes:

```text
1.  p > 2 000 000 000         the answer must be readable from its remainder
2.  p * p < 9.2 * 10^18       two remainders multiplied must fit a long
3.  p - 1 divisible by 2^19   the size N for n + m - 1 = 399 999 is 524 288

p = 2 013 265 921 = 15 * 2^27 + 1       p * p = 4.05 * 10^18
```

Notice that wish 1 excludes the popular prime 998244353. In Apples and Bananas the answers go up to 4 · 10^10, so no prime meets both wish 1 and wish 2, and two primes are needed. Here one is enough.

#### Algorithm

1. Take the smallest power of two N ≥ n + m − 1.
2. Store the signal at places 0 to n − 1, and mask number j at place m − 1 − j. The rest is 0.
3. Transform both lists, multiply place by place, transform back with 1/g, and multiply with 1/N.
4. Print the first n + m − 1 numbers.

The picture shows the way of Example 1. To keep the numbers small, it uses the prime 17 with g = 3. That's allowed for this example, because all answers are at most 16.

```mermaid title="Example 1 with N = 8, modulo 17"
flowchart TD
    A["signal: 1 3 2 1 4 0 0 0"] -->|transform| VA["values: 11 14 12 8 3 15 11 2"]
    M["mask: 1 2 3"] -->|"reverse, fill up"| R["3 2 1 0 0 0 0 0"]
    R -->|transform| VR["values: 6 0 11 3 2 15 10 11"]
    VA --> P["products: 15 0 13 7 6 4 8 5"]
    VR --> P
    P -->|"transform with 1/g, times 1/8"| C["3 11 13 10 16 9 4 0"]
```

#### Why it is correct

**The product.** As in Approach 2, stop s collects exactly the pairs with i + r = s. The product has n + m − 1 ≤ N places, so nothing wraps around at the end of the list.

**The transform.** N divides p − 1 = 15 · 2^27, and the powers of 31 give every remainder except 0 (checked with a program). So w = 31^((p−1)/N) repeats after exactly N steps. **Invariant:** after the round for `length`, each block holds the values of its own small polynomial at the powers of the root for this length. The proof of this and of the way back is in [[cses-apples-and-bananas|Apples and Bananas]].

**The remainder is the answer.** At most min(n, m) ≤ 200,000 pairs overlap, and each product is at most 10,000. So each sum is between 0 and 2,000,000,000, which is less than p. Two different numbers in this range have different remainders.

**No overflow.** All stored numbers are below p, so a product is below 4.06 · 10^18. A `long` goes up to 9.22 · 10^18.

**The 30-second version to say to the interviewer:**

> "Signal place i meets mask place j at stop i − j + m − 1. If I store the mask backwards, the stop is the sum of the two indices, so the answers are the coefficients of a polynomial product. I calculate it with a number-theoretic transform in N log N. The sums are at most 2 · 10^9, and my prime is larger, so the remainders are the exact answers."

#### Dry run

Example 1 with N = 8, again modulo 17, so that you can check each step. The root for 8 is 9, and 9 · 2 = 18 = 1, so 1/9 = 2.

| Step | Signal | Reversed mask |
|---|---|---|
| Start order (bits reversed) | 1 4 2 0 3 0 1 0 | 3 0 1 0 2 0 0 0 |
| `length` 2 | 5 14 2 2 3 3 1 1 | 3 3 1 1 2 2 0 0 |
| `length` 4 | 7 6 3 5 4 16 2 7 | 4 16 2 7 2 2 2 2 |
| `length` 8 | 11 14 12 8 3 15 11 2 | 6 0 11 3 2 15 10 11 |

The first pair of the signal is 1 and 4: 1 + 4 = 5 and 1 − 4 = −3 = 14. The first value, 11, is the sum of the signal, since the place is x = 1.

| Step | Values |
|---|---|
| Products modulo 17 | 15 0 13 7 6 4 8 5 |
| Way back, start order | 15 6 13 8 0 4 7 5 |
| `length` 2 | 4 9 4 5 4 13 12 2 |
| `length` 4 | 8 12 0 6 16 4 9 5 |
| `length` 8 | 7 3 2 12 9 4 15 0 |
| Times 1/8 = 15 | 3 11 13 10 16 9 4 0 |

With the real prime, the values are large numbers like 392567175. The last step but one is then 24 88 104 80 128 72 32 0, which is 8 times the answer.

#### Java code

```java title="Approach 3: reversed mask and one number-theoretic transform (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 2_013_265_921;                    // 15 * 2^27 + 1, a prime above 2 * 10^9
    static final long G = 31;                               // a generator: its powers are all remainders except 0

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int size = 1;
        while (size < n + m - 1) size *= 2;                 // room for the whole product
        long[] a = new long[size], r = new long[size];
        for (int i = 0; i < n; i++) a[i] = read(in);
        for (int j = 0; j < m; j++) r[m - 1 - j] = read(in);    // the mask from back to front

        long[] c = multiply(a, r);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n + m - 1; s++) out.append(c[s]).append(' ');
        System.out.println(out);
    }

    /** The product of x and y modulo P. Their length is a power of two with room for it. Both are overwritten. */
    static long[] multiply(long[] x, long[] y) {
        int size = x.length;
        transform(x, G);
        transform(y, G);
        for (int i = 0; i < size; i++) x[i] = x[i] * y[i] % P;
        transform(x, power(G, P - 2));                      // the same with 1 / G: the way back
        long scale = power(size, P - 2);                    // 1 / size
        for (int i = 0; i < size; i++) x[i] = x[i] * scale % P;
        return x;
    }

    /** Replaces the coefficients in x by the values at the powers of root = g^((P - 1) / size). */
    static void transform(long[] x, long g) {
        int size = x.length;
        for (int i = 1, j = 0; i < size; i++) {             // j is i with its bits in reversed order
            int bit = size / 2;
            for (; (j & bit) != 0; bit /= 2) j ^= bit;
            j |= bit;
            if (i < j) {
                long t = x[i];
                x[i] = x[j];
                x[j] = t;
            }
        }
        for (int length = 2; length <= size; length *= 2) {
            int half = length / 2;
            long root = power(g, (P - 1) / length);
            long[] w = new long[half];                      // the first half of the powers of root
            w[0] = 1;
            for (int j = 1; j < half; j++) w[j] = w[j - 1] * root % P;
            for (int start = 0; start < size; start += length) {
                for (int j = 0; j < half; j++) {
                    long even = x[start + j], odd = x[start + half + j] * w[j] % P;
                    long sum = even + odd, gap = even - odd;
                    x[start + j] = sum >= P ? sum - P : sum;
                    x[start + half + j] = gap < 0 ? gap + P : gap;
                }
            }
        }
    }

    static long power(long base, long exponent) {
        long result = 1;
        for (; exponent > 0; exponent /= 2) {
            if (exponent % 2 == 1) result = result * base % P;
            base = base * base % P;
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

**O(N log N)** with N < 2(n + m). For the largest input N = 524,288 = 2^19. Three transforms with 19 rounds of 262,144 butterflies are about 15 million butterflies, each with one product and one remainder. On my laptop the program took 0.17 to 0.25 seconds.

#### Space complexity

**O(N)**: two `long` lists with 4 MB each, and the powers of the root.

#### The bridge to the next approach

> "This is exact and needs only one prime. If the values were larger, or not whole numbers, no single prime would do. Then complex numbers with `double` are the usual tool, as real signal processing does it."

### Alternative: FFT with double

#### What I say out loud

> "The roots of unity are points on the circle, calculated with cosine and sine. I put the signal into the real part and the reversed mask into the imaginary part. Then one transform, squaring and one way back are enough."

#### Intuition

For Z = A + i · R, the square is A² − R² + 2i · A · R. The imaginary part of the result is twice the product that I need. The results are only nearly whole, so I round them.

#### Algorithm

1. Put the signal into `re` and the reversed mask into `im`.
2. Transform, square each value, transform back.
3. Divide the imaginary part by N and by 2, and round.

#### Why it is correct

With exact numbers, the proof is the same as for the NTT. With `double` there is a rounding error in each step. For the largest inputs I measured how far the results are from whole numbers: at most 3.9 · 10^-7 for random values, and 1.6 · 10^-6 if all values are 100. Rounding needs an error below 0.5. That is a large distance, but a measurement and not a proof.

#### Dry run

Example 1. The real parts are 1 3 2 1 4 0 0 0, the imaginary parts 3 2 1 0 0 0 0 0. After the way back and the divisions, the program gets:

| s | Before rounding | Printed |
|---|---|---|
| 0 | 3.000000000000001 | 3 |
| 1 to 5 | 11.0, 13.0, 10.0, 16.0, 9.0 | 11 13 10 16 9 |
| 6 | 3.999999999999999 | 4 |

The last row shows why cutting off the digits would be wrong: it would give 3.

#### Java code

```java title="Alternative: FFT with double and rounding"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int size = 1;
        while (size < n + m - 1) size *= 2;
        double[] re = new double[size], im = new double[size];
        for (int i = 0; i < n; i++) re[i] = read(in);           // the signal in the real part
        for (int j = 0; j < m; j++) im[m - 1 - j] = read(in);   // the mask, back to front, in the other part

        fourier(re, im, 1);
        for (int i = 0; i < size; i++) {                    // square each value
            double r = re[i];
            re[i] = r * r - im[i] * im[i];
            im[i] = 2 * r * im[i];
        }
        fourier(re, im, -1);                                // the way back, without the division by size
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n + m - 1; s++) out.append(Math.round(im[s] / size / 2)).append(' ');
        System.out.println(out);
    }

    /** The values of the polynomial re + i * im at the size-th roots of unity; sign -1 takes 1 / root. */
    static void fourier(double[] re, double[] im, int sign) {
        int size = re.length;
        for (int i = 1, j = 0; i < size; i++) {             // j is i with its bits in reversed order
            int bit = size / 2;
            for (; (j & bit) != 0; bit /= 2) j ^= bit;
            j |= bit;
            if (i < j) {
                double t = re[i];
                re[i] = re[j];
                re[j] = t;
                t = im[i];
                im[i] = im[j];
                im[j] = t;
            }
        }
        double[] cos = new double[size / 2], sin = new double[size / 2];
        for (int j = 0; j < size / 2; j++) {                // each root on its own: no error adds up
            cos[j] = Math.cos(2 * Math.PI * j / size);
            sin[j] = sign * Math.sin(2 * Math.PI * j / size);
        }
        for (int length = 2; length <= size; length *= 2) {
            int half = length / 2, step = size / length;
            for (int start = 0; start < size; start += length) {
                for (int j = 0; j < half; j++) {
                    int p = start + j, q = p + half;
                    double c = cos[j * step], s = sin[j * step];
                    double oddRe = re[q] * c - im[q] * s, oddIm = re[q] * s + im[q] * c;
                    re[q] = re[p] - oddRe;
                    im[q] = im[p] - oddIm;
                    re[p] += oddRe;
                    im[p] += oddIm;
                }
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(N log N)**, with two transforms. My laptop needed 0.12 to 0.17 seconds for the largest inputs.

#### Space complexity

**O(N)**: two `double` lists of length N and two of length N/2.

## 5. Comparison table

n = length of the signal, m = length of the mask, K = max(n, m), N = smallest power of two that is at least n + m − 1. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Slide the mask | O(n · m) | O(n · m) | O(1) |
| 2. Karatsuba | O(K^1.59) | O(K^1.59) | O(K) |
| 3. One NTT | O(N log N) | O(N log N) | O(N) |
| Alternative: FFT with double | O(N log N) | O(N log N) | O(N) |

The input and the n + m − 1 answers are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Slide the mask | Easy to check, no extra memory | 4 · 10^10 products | If one of the two lists is short, up to some hundred numbers |
| 2. Karatsuba | Exact, no number theory | Too slow at the limit; wastes time if one list is short | Middle sizes |
| 3. One NTT | Exact, provably, with one prime | You must know a prime with its generator | Whole numbers with a small bound, as here |
| Alternative: FFT with double | Fast, works for any real numbers | Rounding | Measured data, or an interviewer who accepts rounding |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The sentence that matters most is "reverse the mask, then the stop is the sum of the indices". Say it before you talk about any transform.

**Is it optimal?** A correct program must read essentially all n + m numbers and print n + m − 1 sums, so O(n + m) is a lower bound. The NTT is a factor log N above it. I don't know a practical method without this factor.

**When another one is better in practice:** for a short mask, for example 50 numbers, sliding needs only 50 · n products, and that is as fast as the transform. For audio or images with real numbers, people use an FFT library.

**Where to stop:** after Approach 3. Mention that `double` works too, and what you would have to check.

## 7. Interview script: code it and test it

### What I say while coding

> "The size is a power of two of at least n + m − 1, the number of stops."

> "I store the mask while reading: number j goes to place m − 1 − j. So the reversal costs no extra loop."

> "I write down the bound next to the prime: at most 2 · 10^9, and P is 2013265921."

> "`even + odd` can be up to 4 · 10^9. That doesn't fit into an `int`, so everything is `long`."

> "The way back uses the same function with 1/G, and then I multiply with 1/size."

> "The product already starts with the first stop. I print the places 0 to n + m − 2."

### Testing out loud

**A normal case, Example 1:** the lists are 1 3 2 1 4 and 3 2 1, the size is 8. The result is 3 11 13 10 16 9 4, and a 0 that I don't print. Correct.

**One and one, signal `7`, mask `9`:** the size is 1, and the transform does nothing. It prints `63`. Correct.

**A mask of length 1, signal `4 6 5`, mask `2`:** there are 3 stops, the size is 4. It prints `8 12 10`. Correct.

**A mask longer than the signal, signal `3`, mask `1 2 5`:** the reversed mask is 5 2 1. It prints `15 6 3`: the last mask number comes first. Correct. Example 2 also prints `6 35 52 5`.

**All numbers 100, two and two:** it prints `10000 20000 10000`. With n = m = 200,000, the largest sum is 2000000000, still below the prime. Correct.

**Official tests:** the site stores two CSES tests, with 6 and 4, and 5 and 8 numbers. All programs on this page pass them. They are tiny, so I also compared all programs with the definition on random inputs. For the largest sizes I tested Approach 3 and the alternative like this: at random places, the output as a polynomial must have the product of the values of the two inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Direction, borders, number of stops, largest sum |
| Direct solution | 5 min | Borders of the overlap, 4 · 10^10 products |
| Reversal | 5 min | i − j becomes i + r, the diagonals |
| Transform | 8 min | Values, pairs x and −x, the choice of the prime |
| Code | 13 min | Transform, multiply, main |
| Test | 4 min | Example 1, a long mask |
| Challenges | 5 min | Prime, short masks, rounding |
| Reserve | 1 min | |

**Where the time should go:** into the formula for the stop, and into the reason for the prime.

**If you get stuck:**

1. If the fast idea doesn't come, write the full table of products on paper, as in Approach 2. Look at which fields belong together.
2. If you don't remember a large prime, take 998244353 and say when it is wrong: for sums from 998,244,353 on. A second prime repairs it.
3. If the transform itself fails, offer Karatsuba. It needs only one idea and is close to the limit.

## 9. Interviewer challenges

### About the idea and the prime

#### Why do you reverse the mask? Isn't multiplying the lists enough?

**What they are testing:** whether you can tell a correlation from a convolution.

**How to reason:** compare the index at which a pair lands with the stop at which it meets.

**What I say:** "A product of lists puts the pair (i, j) at place i + j. But signal place i and mask place j meet at stop i − j + m − 1. With the mask stored at m − 1 − j, both are the same. Without the reversal, Example 1 gives `1 5 11 14 12 11 12`, which belongs to the mask 3 2 1."

**Nuance:** if the mask reads the same from both sides, the mistake is invisible. So I never test with such a mask only.

#### Most people use 998244353. Why don't you?

**What they are testing:** whether you know what the modulus must achieve.

**How to reason:** the result is known only modulo p. When is this enough?

**What I say:** "The largest sum is 2 · 10^9, more than twice 998244353. If all values are 100, the middle sum would be printed as 3511294 and not as 2000000000. My prime is above 2 · 10^9, and a product of two remainders still fits into a `long`."

**Nuance:** the generator belongs to the prime. 3 is right for 998244353, but not for 2013265921. With 3, Example 1 gives `11 12 9 10 12 8 4` (verified).

### About other inputs

#### The mask has only 20 numbers, but the signal has 200,000. What do you do?

**What they are testing:** whether you choose by numbers, not by fame.

**How to reason:** count the steps of both ways.

**What I say:** "Sliding needs 4 million products. The transform has about 15 million butterflies for the size 2^19, or half of it if n + m − 1 fits into 2^18, as here. So I'd slide. In general I'd compare min(n, m) with a few dozen."

**Nuance:** for a mask of middle length, cut the signal into blocks of about the mask's length. Transform each block, and add the overlapping ends. That is O(n log m).

#### How would you handle negative numbers?

**What they are testing:** whether you understand remainders.

**How to reason:** what does the remainder p − 5 mean?

**What I say:** "I store a negative number v as v + P. The result is right modulo P. If all true answers are between −P/2 and P/2, I read a remainder above P/2 as a negative number. So the prime must be larger than twice the largest absolute sum. With values from −100 to 100 that's 4 · 10^9, so this prime is too small, and I'd use two primes."

**Nuance:** the version with `double` works for negative numbers without a change.

## 10. Follow-up questions the interviewer might ask

**"Print only the stops at which the whole mask lies on the signal."**
Print only the places m − 1 to n − 1 of the product, if m ≤ n. O(N log N) time, O(N) space.

**"The signal arrives as an endless stream, the mask is fixed."**
Collect blocks of about m numbers. Transform the mask once, each block once, and add the end of one block's result to the start of the next. O(log m) per number on average, O(m) space.

**"Find all places where a pattern with wildcards matches a text."**
Give letters numbers and wildcards 0. Then the sum of p_j · t_i · (p_j − t_i)² over the pattern is 0 exactly at a match, because no term is negative. Written out, this is three products like the one here. O(N log N) time, O(N) space. Without wildcards, [[cses-string-matching|String Matching]] is simpler.

**"Signal and mask are images."**
Transform all rows and then all columns, and multiply the values. O(N log N) for N pixels in the enlarged image, O(N) space.

**"What if the values go up to 10^6?"**
Sums can reach 2 · 10^17. Use two primes and combine the remainders as in [[cses-apples-and-bananas|Apples and Bananas]]. The product of its two primes is 4.7 · 10^17, so it is enough. O(N log N) time, O(N) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the reversal.** Example 1 gives `1 5 11 14 12 11 12` (verified). With `100 100` and `100 100` the output is right by luck (verified).
- **Taking a modulus below the largest answer.** With 998244353 and all values 100, the sum 2000000000 becomes `3511294` (verified). All small tests are right.
- **Thinking that the direct loop is only O(n) per mask position with a small constant.** For m = 200,000, it is 4 · 10^10 products in total.

### Implementation mistakes

> [!MISTAKE] A size that has room for the signal only
> With `size < n` as the condition, signal `1 3 2 1` and mask `1 2` get the size 4, but there are 5 stops. The last sum is added to the first place: the list is `3 7 7 4` and not `2 7 7 4 1` (verified).

- **Ignoring that the mask can stick out to the left.** Without `Math.max(0, -left)`, the sliding version stops with an `ArrayIndexOutOfBoundsException` for the index −2 (verified).
- **`int` for the sum in the butterfly.** `even + odd` can be up to 4 · 10^9. Example 1 then prints nonsense such as `686482081` as the first number (verified).
- **Going back with G instead of 1/G.** Example 1 gives `3 0 4 9 16 10 13` (verified): the first number is right, and the others come from the end of the list.
- **Forgetting the factor 1/N.** Example 1 gives `24 88 104 80 128 72 32` (verified), 8 times too large.

## 12. Pattern recognition

**The pattern:** a sum of products for every shift of one list against another. Reverse one list, and it is a product of polynomials.

**Signals in the problem statement:**

- "For each position of the mask", "for each shift", "for each distance".
- The value for one shift is a sum of `a[i] * b[i - shift]`.
- Both lists are long, so shift times length is too much.
- The sums have a known bound, which tells you the prime.

**Related problems in this list:**

- [[cses-apples-and-bananas|Apples and Bananas]]: the transform from zero, without a reversal, but with larger answers.
- [[cses-one-bit-positions|One Bit Positions]]: the signal and the mask are the same list.
- [[cses-bit-substrings|Bit Substrings]]: differences between prefix counts, again a list against itself.
- [[cses-string-matching|String Matching]]: a pattern slides over a text, but only full matches are asked.
- [[nc-multiply-strings|Multiply Strings]]: the same table of products, with diagonals and carrying.

**Takeaway:** write down where a pair (i, j) lands. If it is i + j, multiply. If it is i − j, reverse one list and multiply.

## 13. 60-second revision card

**Key insight:** signal place i meets mask place j at stop i − j + m − 1. With the mask stored backwards, the stop is the sum of the places.

**Invariant:** after the round for `length`, each block holds the values of its small polynomial at the powers of the root for this length.

**Complexity:** O(N log N) time and O(N) space, with N the power of two from n + m − 1 on.

**Code skeleton:**

```java title="Signal Processing with one number-theoretic transform"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 2_013_265_921, G = 31;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), size = 1;
        while (size < n + m - 1) size *= 2;
        long[] a = new long[size], r = new long[size];
        for (int i = 0; i < n; i++) a[i] = read(in);
        for (int j = 0; j < m; j++) r[m - 1 - j] = read(in);
        transform(a, G);
        transform(r, G);
        for (int i = 0; i < size; i++) a[i] = a[i] * r[i] % P;
        transform(a, power(G, P - 2));                      // back: 1 / G instead of G
        long scale = power(size, P - 2);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n + m - 1; s++) out.append(a[s] * scale % P).append(' ');
        System.out.println(out);
    }

    static void transform(long[] x, long g) {
        int size = x.length;
        for (int i = 1, j = 0; i < size; i++) {             // reversed bits
            int bit = size / 2;
            for (; (j & bit) != 0; bit /= 2) j ^= bit;
            j |= bit;
            if (i < j) {
                long t = x[i];
                x[i] = x[j];
                x[j] = t;
            }
        }
        for (int half = 1; half < size; half *= 2) {
            long root = power(g, (P - 1) / (2 * half)), w = 1;
            for (int j = 0; j < half; j++, w = w * root % P) {
                for (int i = j; i < size; i += 2 * half) {
                    long even = x[i], odd = x[i + half] * w % P;
                    x[i] = (even + odd) % P;
                    x[i + half] = (even - odd + P) % P;
                }
            }
        }
    }

    static long power(long base, long exponent) {
        long result = 1;
        for (; exponent > 0; exponent /= 2) {
            if (exponent % 2 == 1) result = result * base % P;
            base = base * base % P;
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

- Reverse the mask, not the signal.
- Room for n + m − 1 numbers.
- The prime must be above 2 · 10^9, and the generator must belong to it.
- Way back with 1/G and 1/N.

**What to say in one breath:** "Each signal number meets each mask number at one stop, and the stop depends on the difference of their indices. I reverse the mask, so it depends on the sum, and the answers are the coefficients of a polynomial product. The sums are at most 2 billion, so one transform modulo the prime 2013265921 gives them exactly, in N log N."
