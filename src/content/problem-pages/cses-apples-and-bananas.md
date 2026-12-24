---
problemId: cses-apples-and-bananas
title: Apples and Bananas
source: cses
sourceUrl: https://cses.fi/problemset/task/2111
difficulty: hard
patterns: [advanced, fft, convolution, divide-and-conquer, modular-arithmetic]
relatedLessons: [a2-frequency-counting, a1-recursion, a1-time-complexity, a13-powers-of-two, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

There are n apples and m bananas. Each fruit has a whole number between 1 and k as its weight. You pick one apple and one banana and add their weights. For every possible total from 2 to 2k, print how many pairs have this total. Two fruits with the same weight are still two different fruits.

**Example 1** (the CSES example)

```text
Input            Output
5 3 4            0 0 1 2 1 2 4 2 0
5 2 5
4 3 2 3
```

The first line is k, n, m. The numbers in the output belong to the totals 2, 3, …, 10. The total 8 has four pairs: there are two apples of weight 5 and two bananas of weight 3, and each apple can go with each banana.

**Example 2** (an extra example)

```text
Input            Output
2 3 7            3 10 8
2 1 2
1 2 2 1 2 1 2
```

One apple has weight 1 and two have weight 2. Three bananas have weight 1 and four have weight 2. The total 2 needs 1 + 1: that is 1 · 3 = 3 pairs. The total 3 is 1 + 2 or 2 + 1: 1 · 4 + 2 · 3 = 10 pairs. The total 4 has 2 · 4 = 8 pairs.

**What the problem statement guarantees**

- 1 ≤ k, n, m ≤ 2 · 10^5.
- All weights are between 1 and k.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The first two solutions are short. The fast one rests on an idea that few people find alone, so don't worry if you need the hints.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. Write the direct solution. How many pairs are there for n = m = 200,000?
3. Do the fruits themselves matter, or only something about the weights?
4. Do Example 2 on paper. Then calculate 21 · 43 in the way you learned at school. What do the two calculations have in common?
5. Test with k = 1, and with many fruits of one weight.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Count the apples of each weight, and the bananas of each weight. Then the total w gets one product for each way to split w into two weights. Where have you seen "multiply everything with everything, and add up what lands in the same column"?

> [!HINT] Hint 2: the kind of tool you need
> The counts are the coefficients of two polynomials, and the answer is their product. A polynomial can also be stored by its values at enough places. In this form, a product costs one multiplication per place. The tool that changes between the two forms quickly is the Fast Fourier Transform (FFT). With remainders instead of complex numbers it is called NTT.

> [!HINT] Hint 3: almost the whole plan
> Take a power of two N ≥ 2k − 1, a prime p for which N divides p − 1, and a number w whose powers repeat after exactly N steps. Split a polynomial into its even and odd coefficients. The values at w^j and at −w^j then come from the same two smaller values. Do this for both lists, multiply the values, and go back with 1/w and a division by N. An answer can be 4 · 10^10, so do it for two primes and combine the remainders.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `0 0 1 2 1 2 4 2 0`
- [ ] The output has 2k − 1 numbers, also those that are 0
- [ ] 40,000 apples and 40,000 bananas of weight 1 give 1600000000
- [ ] I know the largest possible answer, and which type can hold it
- [ ] I can say why my answers are exact

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose one apple and one banana. If two apples have the same weight, do they count as two choices?

**Interviewer:** Yes. You choose fruits, not weights.

**Me:** And I print a number for every total from 2 to 2k, even if no pair has it?

**Interviewer:** Yes, 0 in that case.

**Me:** Then only the number of fruits per weight matters. Let me do Example 2 with counts.

```text
weight          1   2
apples          1   2
bananas         3   4

              total 2   total 3   total 4
1 apple  of 1   1*3       1*4
2 apples of 2             2*3       2*4
                ---       ---       ---
                 3        10         8
```

**Me:** This looks like multiplying 21 by 43 on paper, one row per digit, each row shifted by one. Only without carrying.

**Interviewer:** Keep that thought. How large can an answer be?

**Me:** All 200,000 apples could have the same weight, and all bananas too. Then one total has 4 · 10^10 pairs. That's more than an `int` holds. And it means that I can't count the pairs one by one.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | n · m can be 4 · 10^10. Looking at every pair is too slow, and an answer can be as large as that, so it needs `long`. |
| k ≤ 2 · 10^5 | k² can also be 4 · 10^10. Counting per weight alone doesn't save me. An array of size 2k is no problem. |
| Weights from 1 to k | The weight can be an index. No sorting or hashing is needed. |
| Time limit 1 s | I need something close to k log k. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal weights are different fruits | I multiply the counts. |
| Totals without a pair are printed as 0 | The output always has 2k − 1 numbers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers can be printed on one line with spaces | The example shows it. |
| The answers must be exact | An answer that is wrong by one is wrong. This matters if I use `double`. |

### Edge cases I will keep in mind

- k = 1: there is only one total.
- One apple and one banana.
- All fruits have the largest weight k.
- All fruits have weight 1.
- An answer above the range of `int`.

## 4. Think out loud: from first idea to best solution

> "All pairs are 4 · 10^10. Counting per weight turns the task into a product of two lists, but the product still costs k². So the real question is how to multiply two long lists quickly. I know that large numbers can be multiplied with fewer than n² digit products. First I'll look at that, and then at the idea of storing a polynomial by its values."

### Approach 1: Look at every pair (too slow)

#### What I say out loud

> "Two loops: each apple with each banana. I add one to the counter of their total."

#### Intuition

This is the statement, written as code. It's useful as a checker for small inputs.

#### Algorithm

1. Read all weights.
2. For each apple a and each banana b, do `ways[a + b]++`.
3. Print `ways[2]` to `ways[2k]`.

#### Why it is correct

Each pair of an apple and a banana is visited once, and it raises exactly the counter of its total.

#### Dry run

Example 1. The bananas are 4, 3, 2, 3.

| Apple | Totals | `ways[2]` to `ways[10]` afterwards |
|---|---|---|
| 5 | 9, 8, 7, 8 | 0 0 0 0 0 1 2 1 0 |
| 2 | 6, 5, 4, 5 | 0 0 1 2 1 1 2 1 0 |
| 5 | 9, 8, 7, 8 | 0 0 1 2 1 2 4 2 0 |

The first and the last row do the same work, because the two apples have the same weight.

#### Java code

```java title="Approach 1: look at every pair (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int k = read(in), n = read(in), m = read(in);
        int[] apple = new int[n], banana = new int[m];
        for (int i = 0; i < n; i++) apple[i] = read(in);
        for (int j = 0; j < m; j++) banana[j] = read(in);

        long[] ways = tryAllPairs(apple, banana, k);
        StringBuilder out = new StringBuilder();
        for (int w = 2; w <= 2 * k; w++) out.append(ways[w]).append(' ');
        System.out.println(out);
    }

    /** ways[w] = number of pairs with total weight w. */
    static long[] tryAllPairs(int[] apple, int[] banana, int k) {
        long[] ways = new long[2 * k + 1];
        for (int a : apple) {
            for (int b : banana) ways[a + b]++;
        }
        return ways;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the up to 400,003 numbers much faster than `Scanner`. All answers go into one `StringBuilder`.

#### Time complexity

**O(n · m + k).** The largest input has 4 · 10^10 pairs. By the rough rule of 10^8 simple steps per second, that is minutes. My laptop needed 36 seconds once. All times on this page come from one laptop with JDK 17, including the start of the JVM.

#### Space complexity

**O(n + m)** for the weights, and O(k) for the answers.

#### The bridge to the next approach

> "Two apples of weight 5 make exactly the same totals. I repeat the inner loop for nothing. If I know that there are two of them, I can add 2 at once."

### Approach 2: Count per weight, then multiply the lists directly (too slow)

#### What I say out loud

> "`a[i]` is the number of apples of one weight, `b[j]` the number of bananas of another. Together they give `a[i] * b[j]` pairs with one total. So I go over pairs of weights, not pairs of fruits."

#### Intuition

From here on, index i stands for the weight i + 1. Then the lists start at 0, and place s of the result is the total s + 2. In Example 2, a = [1, 2] and b = [3, 4], and the result is [3, 10, 8].

The operation "multiply every `a[i]` with every `b[j]` and add the product at place i + j" is called a **convolution**. It is the same as multiplying two **polynomials**, which are sums of powers of x with a number in front of each:

```text
(1 + 2x) * (3 + 4x)  =  3 + (4 + 6)x + 8x^2  =  3 + 10x + 8x^2
```

The x is only a marker for the place. x^i · x^j = x^(i+j) says: weights add up. The numbers in front, the **coefficients**, are the counts.

#### Algorithm

1. Fill `a` and `b` with the counts per weight.
2. For each i with `a[i] > 0` and each j, add `a[i] * b[j]` to `c[i + j]`.
3. Print all 2k − 1 numbers of c.

#### Why it is correct

Each pair of fruits has one pair of weights. For fixed weights i + 1 and j + 1 there are `a[i] * b[j]` pairs of fruits, all with the total i + j + 2. The loops visit each pair of weights once.

#### Dry run

Example 1: a = [0, 1, 0, 0, 2], b = [0, 1, 2, 1, 0].

| i | `a[i]` | What is added | c afterwards |
|---|---|---|---|
| 0, 2, 3 | 0 | nothing, skipped | |
| 1 | 1 | 1 · b, shifted by 1 | 0 0 1 2 1 0 0 0 0 |
| 4 | 2 | 2 · b, shifted by 4 | 0 0 1 2 1 2 4 2 0 |

#### Java code

```java title="Approach 2: count per weight, multiply the lists directly (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int k = read(in), n = read(in), m = read(in);
        long[] a = new long[k], b = new long[k];            // place i counts the weight i + 1
        for (int i = 0; i < n; i++) a[read(in) - 1]++;
        for (int j = 0; j < m; j++) b[read(in) - 1]++;

        long[] c = multiplyDirectly(a, b);
        StringBuilder out = new StringBuilder();
        for (long ways : c) out.append(ways).append(' ');   // place s is the total weight s + 2
        System.out.println(out);
    }

    /** c[s] = sum of a[i] * b[j] over all i + j = s. */
    static long[] multiplyDirectly(long[] a, long[] b) {
        long[] c = new long[a.length + b.length - 1];
        for (int i = 0; i < a.length; i++) {
            if (a[i] == 0) continue;                        // no apple has this weight
            for (int j = 0; j < b.length; j++) c[i + j] += a[i] * b[j];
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

**O(n + m + d · k)**, where d ≤ min(n, k) is the number of different apple weights. If the apples have few different weights, this is fast. For 200,000 random apples with k = 200,000, about 126,000 weights occur. In the worst case all of them do, which gives 4 · 10^10 products. My laptop needed 11 seconds for the random input.

#### Space complexity

**O(k)** for the two lists and the product.

#### The bridge to the next approach

> "The task is now clean: multiply two lists of length k. The schoolbook way needs k² products. For large numbers there is a trick with three products of half the size where you'd expect four. Let me try that first."

### Approach 3: Three products of half size (Karatsuba)

#### What I say out loud

> "I cut both lists into a low and a high half. Naively, that gives four smaller products. But I only need the sum of the two mixed ones. I get this sum from one product of (low + high) with (low + high), by subtracting the two products that I already have."

#### Intuition

Write a = L + x^h · H and b = L' + x^h · H', where h is half of the length.

```text
                 L'             H'
        +---------------+---------------+
   L    |  low = L*L'   |     L*H'      |     all = (L + H) * (L' + H')
        +---------------+---------------+         = the whole square
   H    |     H*L'      |  high = H*H'  |
        +---------------+---------------+     L*H' + H*L' = all - low - high

a * b = low  +  x^h * (all - low - high)  +  x^2h * high
```

Notice that the two mixed fields belong to the same shift h. I never need them apart. So one product for the whole square is enough, and I subtract the two corners. This is **Karatsuba's algorithm**. The same trick appears for decimal numbers in [[nc-multiply-strings|Multiply Strings]].

#### Algorithm

1. Fill up both lists with zeros to a power of two.
2. If the length is at most 64, use the double loop.
3. Else compute `low`, `high` and `all` by recursion.
4. Add `low` at place 0, `all - low - high` at place h, and `high` at place 2h.

#### Why it is correct

By induction on the length: short lists use the direct product, and for longer ones the formula above is only the law (L + H)(L' + H') = LL' + LH' + HL' + HH', solved for the middle.

**No number overflows.** The sum of all entries of a is n, and adding the halves doesn't change this sum. So on every level, a list from the apples has the sum at most n, one from the bananas at most m, and each entry of a product is at most n · m ≤ 4 · 10^10.

#### Dry run

The page's code doesn't split lists of length 64 or less. To see a split, I ran it with `SMALL` = 1 on Example 2, and with `SMALL` = 4 on Example 1.

| Input | `low` | `high` | Sums | `all` | all − low − high | Result |
|---|---|---|---|---|---|---|
| [1, 2] · [3, 4] | 3 | 8 | 3 and 7 | 21 | 10 | 3 10 8 |
| [0 1 0 0 2 0 0 0] · [0 1 2 1 0 0 0 0] | 0 0 1 2 1 0 0 0 | all 0 | [2 1 0 0] and [0 1 2 1] | 0 2 5 4 1 0 0 0 | 0 2 4 2 0 0 0 0 | 0 0 1 2 1 2 4 2 0 … |

In the second row, the middle part is added from place 4 on.

#### Java code

```java title="Approach 3: three products of half size, Karatsuba (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SMALL = 64;                            // from here on, the double loop is faster

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int k = read(in), n = read(in), m = read(in);
        int size = 1;
        while (size < k) size *= 2;                         // a power of two can be halved again and again
        long[] a = new long[size], b = new long[size];      // place i counts the weight i + 1
        for (int i = 0; i < n; i++) a[read(in) - 1]++;
        for (int j = 0; j < m; j++) b[read(in) - 1]++;

        long[] c = karatsuba(a, b);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s <= 2 * k - 2; s++) out.append(c[s]).append(' ');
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

**O(n + m + k^1.59).** Each level has three calls of half the size, so doubling k costs three times as much, and log₂ 3 ≈ 1.585. For k = 200,000 the length is 262,144 = 2^18. After 12 levels there are 3^12 = 531,441 products of size 64, each with 4,096 multiplications: about 2.2 · 10^9 in total. That is 30 times less than the direct product of this length, but it still took 1.15 to 1.32 seconds on my laptop. Too slow for a limit of 1 second.

#### Space complexity

**O(k).** The lists on one path of the recursion get half as long with each level, so their sum is a constant times k. The depth is 12.

#### The bridge to the next approach

> "I'm still multiplying coefficients with coefficients, only fewer of them. Is there a form in which a product is cheap? Yes: values. If I know A(5) = 11 and B(5) = 23, then the product polynomial has the value 253 at 5, with one multiplication. The question is how to get from coefficients to values and back without paying k² for that."

### Approach 4: Multiply values at special places (NTT, two primes) (recommended)

#### What I say out loud

> "A polynomial with N coefficients is fixed by its values at N different places. So I calculate the values of both polynomials, multiply them place by place, and go back to coefficients. The places are my choice. I take powers of a number w that repeat after N steps, with N a power of two. Then the places come in pairs x and −x, and a half-size problem answers both. That gives N log N. I calculate with remainders modulo a prime, so everything is exact."

#### Intuition

**Step 1: values in place of coefficients.** There is only one polynomial with at most N coefficients through N given points. So this detour loses nothing, if N is at least the length of the product.

```text
coefficients a, b  --- direct product, k^2 --->  coefficients c
      |                                                ^
      | values at N places                             | back
      v                                                |
values A(x), B(x)  --- N multiplications ------>  values C(x)
```

**Step 2: pairs x and −x.** Sort the coefficients into even and odd places. For A = a0 + a1·x + a2·x² + a3·x³:

```text
A(x)  =  (a0 + a2*x^2)  +  x * (a1 + a3*x^2)  =  E(x^2) + x * O(x^2)
A(-x) =  (a0 + a2*x^2)  -  x * (a1 + a3*x^2)  =  E(x^2) - x * O(x^2)
```

Both lines need the same two values, E(x²) and O(x²). E and O have half as many coefficients, and there are half as many different squares x². So one problem of size N becomes two of size N/2 plus N steps. That's the recursion of [[a3-merge-sort|merge sort]], with N log N in total.

**Step 3: the squares must come in pairs again.** This has to work on every level. I need N places so that their squares are N/2 places with the same property. Such places are the powers of a number w with w^N = 1 whose N powers are all different. It is called an **N-th root of unity**. Its second half is the negative of the first half: w^(N/2) is not 1, but its square is 1, so it is −1. And the squares are the powers of w², which is a root for N/2.

**Step 4: where does such a w come from?** No real number except 1 and −1 has this property. Complex numbers have it, that's the alternative below. Remainders modulo a prime have it too. Take p = 17 and N = 4:

```text
powers of 4 modulo 17:   4^0 = 1   4^1 = 4   4^2 = 16   4^3 = 64 = 13
                                              (= -1)     (= -4)
then it repeats:         4^4 = 256 = 1
```

So w = 4 gives the places 1, 4, −1, −4. Remainders are explained in [[cses-exponentiation|Exponentiation]].

**Step 5: Example 2 by hand, modulo 17.** The list a is 1, 2, 0, 0. The two zeros make room for the product. First the coefficients are sorted into even places (1, 0) and odd places (2, 0). Then each step combines an "even" value e and an "odd" value o: it writes e + w^j · o and e − w^j · o.

```mermaid title="The values of 1 + 2x at the places 1, 4, 16, 13, modulo 17"
flowchart LR
    A0["a0 = 1"] --> E["E = 1, 1"]
    A2["a2 = 0"] --> E
    A1["a1 = 2"] --> O["O = 2, 2"]
    A3["a3 = 0"] --> O
    E --> V0["1 + 1 · 2 = 3 = A(1)"]
    O --> V0
    E --> V1["1 + 4 · 2 = 9 = A(4)"]
    O --> V1
    E --> V2["1 − 1 · 2 = −1 = 16 = A(16)"]
    O --> V2
    E --> V3["1 − 4 · 2 = −7 = 10 = A(13)"]
    O --> V3
```

Notice that A(1) and A(16) use the same product 1 · 2, and A(4) and A(13) the same product 4 · 2. This crossing of two inputs into two outputs is called a **butterfly**. You can check the results directly: 1 + 2 · 4 = 9, and 1 + 2 · 13 = 27 = 10.

```text
place x           1     4    16    13
A(x) = 1 + 2x     3     9    16    10
B(x) = 3 + 4x     7     2    16     4
A(x) * B(x)       4     1     1     6      21, 18, 256, 40 modulo 17
```

**Step 6: the way back.** It is the same calculation with 1/w in place of w, followed by a division by N. Here 1/4 = 13, because 4 · 13 = 52 = 1. The values 4, 1, 1, 6 become 12, 6, 15, 0. Dividing by 4 means multiplying by 13: 156, 78, 195, 0, which is 3, 10, 8, 0 modulo 17. These are the coefficients 3, 10, 8.

**Step 7: a prime that is large enough.** Modulo 17 I can't tell 3 from 20. An answer can be 4 · 10^10. But a product of two remainders must fit into a `long`, so p should be below about 3 · 10^9. I use two primes, 998244353 = 119 · 2^23 + 1 and 469762049 = 7 · 2^26 + 1. Both have roots for every power of two that I need. The two remainders together fix a number up to 4.6 · 10^17.

#### Algorithm

1. Count the weights into `a` and `b`, with a power of two N ≥ 2k − 1 as the length.
2. For each of the two primes p:
   1. **Transform** `a` and `b`: bring the coefficients into the order of the last recursion level. Then combine blocks of length 2, 4, 8, …, N with butterflies.
   2. Multiply the values place by place.
   3. Transform with 1/g in place of g, and multiply with 1/N.
3. For each place, combine the remainders: with r1 modulo p1 and r2 modulo p2, take t = (r2 − r1) / p1 modulo p2. The answer is r1 + p1 · t.

**The order at the start.** Splitting into even and odd, again and again, sorts the places by their binary digits from the back:

```mermaid title="Splitting 8 places into even and odd positions"
flowchart TD
    R["0 1 2 3 4 5 6 7"] --> E["even: 0 2 4 6"]
    R --> O["odd: 1 3 5 7"]
    E --> EE["0 4"]
    E --> EO["2 6"]
    O --> OE["1 5"]
    O --> OO["3 7"]
```

The bottom row is 0, 4, 2, 6, 1, 5, 3, 7. In binary: 000, 100, 010, 110, 001, 101, 011, 111. Read each from right to left, and you get 0 to 7 in order. So place i swaps with the place whose bits are reversed. After that, the recursion can be written as a loop from small blocks to large ones.

**The loop for `j`** in the code adds 1 with the bits reversed: it turns the 1 bits at the *left* end into 0 and sets the next 0 bit.

#### Why it is correct

**The root.** For both primes, the powers of g = 3 give all remainders from 1 to p − 1 before they repeat (I checked this with a program). As N divides p − 1, w = g^((p−1)/N) repeats after exactly N steps.

**The transform.** By induction on the block length. **Invariant:** after the round for `length`, each block holds the values of its own small polynomial at the powers of the root for this length. A block of length 1 holds a constant, which is its own value. The butterfly is the formula from step 2, with x = w^j for the first half and −x = w^(j + length/2) for the second.

**The way back.** Let C_j be the value of c at w^j. The way back computes, for place s, the sum of C_j · w^(−js) over all j. Put in C_j = sum of c_i · w^(ij). Then c_i is multiplied by the sum of w^(j(i−s)) over all j.

- For i = s, all N terms are 1, so the sum is N.
- For i ≠ s, let r = w^(i−s). It isn't 1. The sum S = 1 + r + … + r^(N−1) doesn't change when it is multiplied by r, because r^N = 1. So S · (r − 1) = 0, and S must be 0.

What remains is N · c_s, and the division by N gives c_s.

**Enough room.** Since w^N = 1, place N would be the same as place 0. The product has 2k − 1 ≤ N places, so nothing wraps around.

**The two remainders.** The number r1 + p1 · t has the remainder r1 modulo p1. Modulo p2 it is r1 + (r2 − r1) = r2. It lies between 0 and p1 · p2 − 1. The true answer has the same two remainders and is in the same range. Their difference is divisible by both primes, so by p1 · p2 ≈ 4.7 · 10^17. In this range, only the difference 0 is possible. This is the **Chinese remainder theorem**. So the result is exact, for every input.

**The 30-second version to say to the interviewer:**

> "The answer is the product of two polynomials of counts. I evaluate both at the powers of a root of unity modulo a prime. Because these powers come in pairs plus and minus, each evaluation splits into two of half the size, so it's N log N. I multiply the values and go back with the inverse root. An answer can be 4 · 10^10, more than one prime, so I do it with two primes and combine the remainders. All calculations are on whole numbers, so the result is exact."

#### Dry run

**Example 2 with the real primes.** The size is 4, and the start order is a0, a2, a1, a3. The numbers are large, but the steps are those from the picture. These are the values for p1 = 998244353, where w = 911660635.

| Step | List a | List b |
|---|---|---|
| Start order | 1, 0, 2, 0 | 3, 0, 4, 0 |
| `length` 2 | 1, 1, 2, 2 | 3, 3, 4, 4 |
| `length` 4 | 3, 825076918, 998244352, 173167437 | 7, 651909484, 998244352, 346334875 |

| Step | Values |
|---|---|
| Products | 21, 132407168, 1, 865837175 |
| Way back, `length` 2 | 22, 20, 998244343, 264814346 |
| Way back, `length` 4 | 12, 40, 32, 0 |
| Times 1/4 = 748683265 | 3, 10, 8, 0 |

Notice 998244352, which is −1: that's 1 + 2 · (−1). And 12, 40, 32 are four times the answer. The second prime also gives 3, 10, 8, 0.

**The combination of the two remainders:**

| Input | r1 | r2 | (r2 − r1) modulo p2 | t | Answer |
|---|---|---|---|---|---|
| Example 1, total 8 | 4 | 4 | 0 | 0 | 4 |
| 40,000 apples and 40,000 bananas of weight 1 | 601755647 | 190713853 | 58720255 | 1 | 1600000000 |
| 200,000 and 200,000 of weight 200,000 | 70225880 | 70225835 | 469762004 | 40 | 40000000000 |

If the answer is smaller than both primes, both remainders are the answer itself, and t is 0. t tells how often p1 fits into the answer.

#### Java code

```java title="Approach 4: number-theoretic transform with two primes (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P1 = 998_244_353, P2 = 469_762_049;   // 119 * 2^23 + 1 and 7 * 2^26 + 1, both prime
    static final long G = 3;                                // a generator for both primes

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int k = read(in), n = read(in), m = read(in);
        int size = 1;
        while (size < 2 * k - 1) size *= 2;                 // room for the whole product
        long[] a = new long[size], b = new long[size];      // place i counts the weight i + 1
        for (int i = 0; i < n; i++) a[read(in) - 1]++;
        for (int j = 0; j < m; j++) b[read(in) - 1]++;

        long[] r1 = multiply(a, b, P1), r2 = multiply(a, b, P2);
        long inverse = power(P1, P2 - 2, P2);               // 1 / P1 modulo P2
        StringBuilder out = new StringBuilder();
        for (int s = 0; s <= 2 * k - 2; s++) {
            long gap = ((r2[s] - r1[s]) % P2 + P2) % P2;
            long t = gap * inverse % P2;
            out.append(r1[s] + P1 * t).append(' ');         // the only number below P1 * P2 with both remainders
        }
        System.out.println(out);
    }

    /** The product of a and b modulo p. Their length is a power of two with room for the whole product. */
    static long[] multiply(long[] a, long[] b, long p) {
        int size = a.length;
        long[] x = a.clone(), y = b.clone();
        transform(x, G, p);
        transform(y, G, p);
        for (int i = 0; i < size; i++) x[i] = x[i] * y[i] % p;
        transform(x, power(G, p - 2, p), p);                // the same with 1 / G: the way back
        long scale = power(size, p - 2, p);                 // 1 / size
        for (int i = 0; i < size; i++) x[i] = x[i] * scale % p;
        return x;
    }

    /** Replaces the coefficients in x by the values at the powers of root = g^((p - 1) / size). */
    static void transform(long[] x, long g, long p) {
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
            long root = power(g, (p - 1) / length, p);
            long[] w = new long[half];                      // the first half of the powers of root
            w[0] = 1;
            for (int j = 1; j < half; j++) w[j] = w[j - 1] * root % p;
            for (int start = 0; start < size; start += length) {
                for (int j = 0; j < half; j++) {
                    long even = x[start + j], odd = x[start + half + j] * w[j] % p;
                    long sum = even + odd, gap = even - odd;
                    x[start + j] = sum >= p ? sum - p : sum;
                    x[start + half + j] = gap < 0 ? gap + p : gap;
                }
            }
        }
    }

    static long power(long base, long exponent, long p) {
        long result = 1;
        base %= p;
        for (; exponent > 0; exponent /= 2) {
            if (exponent % 2 == 1) result = result * base % p;
            base = base * base % p;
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

**O(n + m + N log N)** with N < 4k. For k = 200,000, N is 524,288 = 2^19. One transform has 19 rounds with 262,144 butterflies each, so about 5 million. There are six transforms, so 30 million butterflies, each with one multiplication and one remainder. On my laptop the whole program took 0.32 to 0.37 seconds for a random input of the largest size.

#### Space complexity

**O(N)**: a handful of `long` lists of length N, 4 MB each.

#### The bridge to the next approach

> "This is exact and fast enough. The price is a second prime and the combination at the end. If I'm allowed to use `double`, complex numbers have roots of unity for every N, and one pass is enough. Then I have to think about rounding."

### Alternative: FFT with double

#### What I say out loud

> "The same transform works with complex numbers. The N-th roots of unity are N points on a circle, at equal distances. The results come out as `double` values very close to whole numbers, and I round them."

#### Intuition

A complex number is a pair (real part, imaginary part), written r + s·i, with i² = −1. The number cos α + i · sin α lies on the circle with radius 1. Multiplying two such numbers adds their angles. So the point at 1/N of the full circle comes back to 1 after N steps:

```text
             i  = w^1
             |
   w^2 = -1 -+- 1 = w^0          the places for N = 4
             |
            -i  = w^3
```

**A trick to save a transform.** Put the apples into the real part and the bananas into the imaginary part: Z = A + i·B. Then Z² = A² − B² + 2i · A · B. So one transform, squaring, and one way back give 2 · A · B in the imaginary part.

#### Algorithm

1. Count the apples in `re` and the bananas in `im`.
2. Transform, square each value, transform back.
3. Divide the imaginary part by N and by 2, and round to the nearest whole number.

#### Why it is correct

The proof for the root and for the way back uses only w^N = 1 and that smaller powers are not 1. So with exact numbers, the result would be exact.

With `double`, each step has a relative error of about 10^-16. The known error estimates for the FFT say that the error grows with log N and with the size of the *lists*, not with the number of terms. I don't prove this here. I measured it: for 200,000 fruits of one weight on both sides, the largest distance from a whole number was 3.8 · 10^-6. For random weights it was 1.5 · 10^-10. Rounding is right as long as the error is below 0.5, so there is a lot of room. But this is a measurement on some inputs and not a proof.

#### Dry run

Example 2, size 4.

| Step | Real parts | Imaginary parts |
|---|---|---|
| Counts | 1, 2, 0, 0 | 3, 4, 0, 0 |
| Values | 3, −3, −1, 5 | 7, 5, −1, 0.9999999999999996 |
| Squares | −40, −16, 0, 24 | 42, −30, 2, 9.999999999999996 |
| Way back | −32, −80, −48, 0 | 23.999999999999996, 80, 64, 0 |
| Divided by 4 and by 2, rounded | | 3, 10, 8, 0 |

The value 23.999999999999996 shows why I must round, and not cut off the digits.

#### Java code

```java title="Alternative: FFT with double and rounding"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int k = read(in), n = read(in), m = read(in);
        int size = 1;
        while (size < 2 * k - 1) size *= 2;
        double[] re = new double[size], im = new double[size];  // apples in the real part, bananas in the other
        for (int i = 0; i < n; i++) re[read(in) - 1]++;
        for (int j = 0; j < m; j++) im[read(in) - 1]++;

        fourier(re, im, 1);
        for (int i = 0; i < size; i++) {                    // square each value
            double r = re[i];
            re[i] = r * r - im[i] * im[i];
            im[i] = 2 * r * im[i];
        }
        fourier(re, im, -1);                                // the way back, without the division by size
        StringBuilder out = new StringBuilder();
        for (int s = 0; s <= 2 * k - 2; s++) out.append(Math.round(im[s] / size / 2)).append(' ');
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

**O(n + m + N log N).** There are two transforms instead of six, and no remainder operation. My laptop needed 0.12 to 0.13 seconds for the largest inputs.

#### Space complexity

**O(N)**: two lists of length N and two of length N/2.

## 5. Comparison table

n = apples, m = bananas, k = largest weight, d = number of different apple weights, N = smallest power of two that is at least 2k − 1. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every pair | O(n · m + k) | O(n · m + k) | O(n + m) |
| 2. Count per weight | O(n + m + d · k) | O(n + m + k²) | O(k) |
| 3. Karatsuba | O(n + m + k^1.59) | O(n + m + k^1.59) | O(k) |
| 4. NTT with two primes | O(n + m + k log k) | O(n + m + k log k) | O(k) |
| Alternative: FFT with double | O(n + m + k log k) | O(n + m + k log k) | O(k) |

The 2k − 1 answers are not counted as auxiliary space.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every pair | A few lines, good as a checker | 4 · 10^10 steps | Very few fruits |
| 2. Count per weight | Short, exact, fast for few different weights | k² products | k up to about 10,000, or few different weights |
| 3. Karatsuba | No number theory, exact | About a second at the limit | Middle sizes, or if you forgot the FFT |
| 4. NTT with two primes | Exact, provably; all in `long` | Needs special primes and a combination step | Whole numbers that must be exact |
| Alternative: FFT with double | Shortest fast code, fastest here | Rounding; needs an error argument | If the answers are small compared to 10^15, or the data are not whole numbers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Name the pair loop and the counting in one minute. Then say the key sentence: "the answer is a product of two polynomials". Most of the points are in the explanation of the transform.

**Is it optimal?** In the worst case a correct program must read essentially all weights and print 2k − 1 numbers. So O(n + m + k) is a lower bound. The transform is a factor log k above that. For an interview there is nothing to gain below N log N.

**When another one is better in practice:** the version with `double` is shorter and faster. I'd take it if the interviewer accepts a measured error. In a real project I'd use a tested library.

**Where to stop:** after one fast version. If time is short, write it with one prime, say that answers from 998244353 on would be wrong, and explain the second prime in words.

## 7. Interview script: code it and test it

### What I say while coding

> "Index i means weight i + 1. So place s of the product is the total s + 2, and I print the places 0 to 2k − 2 in order."

> "The size is a power of two with room for the whole product, not only for one list."

> "The transform gets g as a parameter. With 1/g it is the way back. So I need only one function."

> "Each round has blocks of `length`. I take the even value, and the odd value times w^j. Their sum goes to the first half, their difference to the second."

> "Both remainders are below 2^30, so each product fits into a `long`. After a sum or a difference, one correction by p is enough."

> "For the combination, `r2 - r1` can be negative, and in Java `%` keeps the sign. So I add p2 and take the remainder again."

### Testing out loud

**A normal case, Example 1:** the size is 16, because 2k − 1 = 9. Both primes give 0, 0, 1, 2, 1, 2, 4, 2, 0. All t are 0. Correct.

**k = 1, three apples and two bananas:** 2k − 1 = 1, so the size is 1. The transform has no round to do. The product is 3 · 2 = 6, and 1/1 = 1. It prints `6`. Correct.

**One apple of weight 4, one banana of weight 1, k = 4:** the size is 8, a has its 1 at place 3 and b at place 0. The product has its 1 at place 3, the total 5. It prints `0 0 0 1 0 0 0`. Correct.

**One apple and one banana, k = 1:** it prints `1`. Correct.

**All fruits of weight k = 3, two apples and three bananas:** both lists have their entry at place 2, the product at place 4. It prints `0 0 0 0 6`. The size is 8 and place 4 is inside. Correct.

**All fruits of weight 1, two apples and three bananas, k = 3:** it prints `6 0 0 0 0`. Correct.

**A large answer, 40,000 and 40,000 of weight 1, k = 2:** the remainders are 601755647 and 190713853, t is 1. It prints `1600000000 0 0`. For 200,000 and 200,000, t is 40, and the answer is 40000000000. Correct.

**Official tests:** the site stores two CSES tests for this problem, with k = 10 and k = 1000. All programs on this page pass both. I also compared all programs with the pair loop on random inputs. For the largest sizes, I checked the results of Approach 4 and the alternative as polynomials: at random places, the value of the output must be the product of the values of the inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Fruits, not weights; all totals; largest answer |
| Slow solutions | 4 min | All pairs, counts per weight |
| Polynomials | 5 min | Product of polynomials, values, pairs x and −x |
| Roots of unity | 8 min | Example with N = 4, the way back |
| Code | 14 min | Transform first, then multiply, then the combination |
| Test | 5 min | Example 2, k = 1, a large answer |
| Challenges | 5 min | Exactness, size, primes |
| Reserve | 1 min | |

**Where the time should go:** into the formula A(±x) = E(x²) ± x · O(x²). The whole transform follows from it.

**If you get stuck:**

1. Write Approach 2 completely. It is correct and shows the structure.
2. If you forget the loops of the transform, write it recursively: split into even and odd, two calls, one loop of butterflies. It has the same complexity.
3. If you can't remember a prime with its root, use complex numbers, or offer Karatsuba. It needs no number theory at all.

## 9. Interviewer challenges

### About exactness

#### Why don't you use one larger prime?

**What they are testing:** whether you know where the limits come from.

**How to reason:** the prime must be larger than the largest answer. And the product of two remainders must fit into the type.

**What I say:** "The prime would have to be above 4 · 10^10. Then a product of two remainders can be 1.6 · 10^21, and a `long` ends at 9.2 · 10^18. I'd need multiplications with 128 bits. Two primes below 2^30 avoid that, and they are easy to combine."

**Nuance:** if the largest answer is below about 3 · 10^9, one well-chosen prime is enough. [[cses-signal-processing|Signal Processing]] is such a case.

#### Your version with double is shorter. When would it fail?

**What they are testing:** whether you can judge rounding errors.

**How to reason:** a `double` has about 16 digits. An error of 0.5 is fatal. What makes the error larger?

**What I say:** "The error grows with the size of the input lists. Here the counts on each side add up to 200,000 only, and I measured errors around 10^-6. If the lists held 200,000 numbers up to 10^9, answers would be around 10^23. A `double` can't even store them exactly. Then I'd split the numbers or use several primes."

**Nuance:** how the roots are computed matters. If I get each root by multiplying the previous one by w, errors add up. I tried that with 200,000 fruits of one weight: it printed 40000000007 (verified). With `Math.cos` and `Math.sin` for each root, the answer is right.

### About the transform

#### What happens if the size is only k rounded up, not 2k − 1?

**What they are testing:** whether you understand what the transform really computes.

**How to reason:** with w^N = 1, x^N and x^0 have the same value at all places.

**What I say:** "The transform can't tell place N from place 0. So the end of the product is added to its beginning. For one apple and one banana of weight 2 with k = 2, the total 4 would land at place 0. The program would print `1 0` and claim that the total 2 has one pair."

**Nuance:** this wrap-around is called a cyclic convolution.

#### Why must the size be a power of two?

**What they are testing:** the connection between the idea and the code.

**How to reason:** what does each level of the recursion do with the size?

**What I say:** "Each level needs pairs x and −x, so an even number of places. After halving, it must be even again. That works down to 1 only for powers of two. Zeros at the end of a list don't change the polynomial, so I can fill up."

**Nuance:** there are transforms for other sizes, for example by splitting into three parts. For contests and interviews, filling up is easier.

## 10. Follow-up questions the interviewer might ask

**"Count pairs of two different apples."**
Multiply the list of apples with itself. This counts ordered pairs, and also each apple with itself. Subtract 1 at 2w for each apple of weight w, then halve. O(k log k) time, O(k) space.

**"Choose an apple, a banana and a cherry."**
Multiply three lists of values place by place, with a size of at least 3k − 2. An answer can reach 8 · 10^15, still below p1 · p2. O(k log k) time, O(k) space.

**"Which totals are possible? I don't need the number."**
Without counts, a set of bits is enough: for each weight of an apple, shift the bananas and combine with OR. O(d · k / 64) time and O(k) space. That is up to 6 · 10^8 word steps here, so the transform is safer.

**"The weights go up to 10^9, but there are only 5,000 fruits of each kind."**
Then the pairs are only 25 million. Count the totals by sorting them, or in a hash map. O(n · m log(n · m)) time with sorting, O(n · m) space. The transform doesn't help, because its size depends on the weight.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Believing that counting per weight is enough.** It helps if there are few different weights. With k = 200,000 there can be 4 · 10^10 pairs of weights.
- **Using one prime without checking the largest answer.** With only the first prime, Example 1 is right, but 40,000 and 40,000 fruits of weight 1 give `601755647` instead of `1600000000` (verified).
- **Thinking that any prime works.** N must divide p − 1. For 10^9 + 7, p − 1 is 2 · 500000003, so there are no roots for N = 4.

### Implementation mistakes

> [!MISTAKE] Rounding by cutting off
> With `(long)` in place of `Math.round`, the FFT version prints `2 10 8` for Example 2 (verified), because the first value is 23.999999999999996 / 8. Example 1 still looks right by luck.

- **A size with room for one list only.** For `2 1 1`, `2`, `2`, the pair of weight 4 appears at the total 2 (verified).
- **Forgetting the division by N.** Example 1 prints `0 0 16 32 16 32 64 32 0` (verified): everything is 16 times too large.
- **Going back with g instead of 1/g.** The coefficients come out in reversed order, from the end of the list of 16. The first nine numbers of Example 1 are all `0` (verified).
- **Leaving out `if (i < j)`.** Then each pair is swapped twice, and nothing has moved. The answers are large nonsense numbers (verified).
- **A negative remainder in the combination.** Without `+ P2`, the case with 40,000 fruits prints `-468937311067959297` (verified).
- **`int` counters.** With `int`, 200,000 apples and 200,000 bananas of weight 1 give `1345294336` instead of `40000000000` (verified).

## 12. Pattern recognition

**The pattern:** "for every sum s, how many pairs have this sum" is a convolution. Write the counts as polynomials and multiply them with the FFT or NTT.

**Signals in the problem statement:**

- An answer is asked for *every* sum, or for every difference or shift.
- Values or positions are up to some 10^5, so they can be indices.
- The direct formula is a sum of `a[i] * b[s - i]`.
- n² is too slow, and nothing about order or neighbours helps.

**Related problems in this list:**

- [[cses-signal-processing|Signal Processing]]: a sum of products for every shift. One list is reversed.
- [[cses-one-bit-positions|One Bit Positions]]: a list with itself, for every distance.
- [[cses-bit-substrings|Bit Substrings]]: first find the right counts, then multiply.
- [[cses-sum-of-two-values|Sum of Two Values]]: one fixed sum only, so a hash map is enough.
- [[nc-multiply-strings|Multiply Strings]]: the same product, with carrying.
- [[cses-exponentiation|Exponentiation]]: remainders and fast powers, used here for the roots.

**Takeaway:** if one answer costs a sum over i of `a[i] * b[s - i]`, and all s are asked, don't compute the sums one by one. Change to values, multiply, and change back.

## 13. 60-second revision card

**Key insight:** the counts per weight are two polynomials, and the answers are the coefficients of their product. Values at roots of unity can be multiplied one by one, and A(±x) = E(x²) ± x · O(x²) makes the change of form fast.

**Invariant:** after the round for `length`, each block holds the values of its small polynomial at the powers of the root for this length.

**Complexity:** O(n + m + k log k) time, O(k) space.

**Code skeleton:**

```java title="Apples and Bananas with two primes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P1 = 998_244_353, P2 = 469_762_049;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int k = read(in), n = read(in), m = read(in), size = 1;
        while (size < 2 * k - 1) size *= 2;
        long[] a = new long[size], b = new long[size];
        while (n-- > 0) a[read(in) - 1]++;
        while (m-- > 0) b[read(in) - 1]++;
        long[] r1 = multiply(a, b, P1), r2 = multiply(a, b, P2);
        long inverse = power(P1, P2 - 2, P2);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s <= 2 * k - 2; s++) {
            long t = ((r2[s] - r1[s]) % P2 + P2) % P2 * inverse % P2;
            out.append(r1[s] + P1 * t).append(' ');
        }
        System.out.println(out);
    }

    static long[] multiply(long[] a, long[] b, long p) {
        long[] x = a.clone(), y = b.clone();
        transform(x, 3, p);
        transform(y, 3, p);
        for (int i = 0; i < x.length; i++) x[i] = x[i] * y[i] % p;
        transform(x, power(3, p - 2, p), p);                // back: 1 / 3 instead of 3
        long scale = power(x.length, p - 2, p);
        for (int i = 0; i < x.length; i++) x[i] = x[i] * scale % p;
        return x;
    }

    static void transform(long[] x, long g, long p) {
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
            long root = power(g, (p - 1) / (2 * half), p), w = 1;
            for (int j = 0; j < half; j++, w = w * root % p) {
                for (int i = j; i < size; i += 2 * half) {
                    long even = x[i], odd = x[i + half] * w % p;
                    x[i] = (even + odd) % p;
                    x[i + half] = (even - odd + p) % p;
                }
            }
        }
    }

    static long power(long base, long exponent, long p) {
        long result = 1;
        for (base %= p; exponent > 0; exponent /= 2) {
            if (exponent % 2 == 1) result = result * base % p;
            base = base * base % p;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The skeleton is the program of Approach 4 in a shorter form. It has the loop over j outside the loop over the blocks, so it needs no list of powers.

**Main traps:**

- Size at least 2k − 1, a power of two.
- Way back: 1/g, then times 1/N.
- Answers up to 4 · 10^10: two primes, or `double` with `Math.round`.
- Add p2 before the last remainder in the combination.

**What to say in one breath:** "I count apples and bananas per weight. The number of pairs per total is the product of the two count polynomials. I evaluate both at the powers of a root of unity modulo a prime, where even and odd coefficients give two values at once, so N log N. I multiply the values and transform back with the inverse root. The answers can be 4 · 10^10, so I do it for two primes and combine the remainders."
