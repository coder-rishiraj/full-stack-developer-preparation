---
problemId: cses-one-bit-positions
title: One Bit Positions
source: cses
sourceUrl: https://cses.fi/problemset/task/2112
difficulty: hard
patterns: [advanced, fft, convolution, bitset, modular-arithmetic]
relatedLessons: [a13-and-or-xor, a13-powers-of-two, a2-array-string-traversal, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a string of n characters, each one 0 or 1. For every distance k from 1 to n − 1, count the pairs of positions that are exactly k apart and both hold a 1. Print these n − 1 numbers.

**Example 1** (the CSES example)

```text
Input            Output
1001011010       1 2 3 0 2 1 0 1 0
```

The ones are at the positions 0, 3, 5, 6 and 8, counted from 0. The distance 3 appears three times: 0 and 3, 3 and 6, 5 and 8. The distance 1 appears once: 5 and 6. No two ones are 4 apart.

**Example 2** (an extra example)

```text
Input            Output
1110             2 1 0
```

The ones are at 0, 1 and 2. Two pairs have the distance 1, one pair has the distance 2, and none has the distance 3.

**What the problem statement guarantees**

- 2 ≤ n ≤ 2 · 10^5.
- The string has only the characters 0 and 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a direct solution, one that uses how a computer stores bits, and one with a completely different view.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. How many pairs are there if all 200,000 characters are 1?
3. Write the string twice, one copy under the other, and move the lower copy by k. What do you count now?
4. How many of these comparisons can a computer do in one instruction?
5. Test with a string without any 1, and with a string longer than 64 characters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> For a fixed k, move a copy of the string by k and look for places where both copies have a 1. A `long` holds 64 characters. So one AND compares 64 places. How many steps are that for all k together?

> [!HINT] Hint 2: the kind of tool you need
> Treat the characters as numbers. For distance k you need the sum of s[i] · s[i − k] over all i. If the second copy is written from back to front, the indices add up to a fixed number. So all answers together are one product of polynomials, and an NTT or FFT calculates it in N log N steps.

> [!HINT] Hint 3: almost the whole plan
> Let r be the reversed string, r[n − 1 − j] = s[j]. Multiply s and r as polynomials with a size of at least 2n − 1. A pair i, j lands at place i + n − 1 − j, so the distance k is at place n − 1 + k. No answer is above n − 1, so one transform modulo 998244353 gives exact results.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `1 2 3 0 2 1 0 1 0`
- [ ] I print n − 1 numbers, starting with distance 1
- [ ] A string of only zeros gives only zeros
- [ ] I know at which place of the product the distance k is
- [ ] I can say how many word operations the solution with shifted copies needs

## 3. Interview script: understand the problem (≈3 min)

**Me:** I need the number of pairs for every distance, not for one given distance?

**Interviewer:** For every distance from 1 to n − 1.

**Me:** Is a pair counted once or twice? The statement says i − j = k with k at least 1, so i is the larger one.

**Interviewer:** Once, then.

**Me:** Let me do Example 1 by hand.

```text
position   0 1 2 3 4 5 6 7 8 9
string     1 0 0 1 0 1 1 0 1 0

ones at 0, 3, 5, 6, 8

3 - 0 = 3    5 - 0 = 5    6 - 0 = 6    8 - 0 = 8
5 - 3 = 2    6 - 3 = 3    8 - 3 = 5
6 - 5 = 1    8 - 5 = 3
8 - 6 = 2

distance   1 2 3 4 5 6 7 8 9
count      1 2 3 0 2 1 0 1 0
```

**Me:** That's right. With c ones there are c(c − 1)/2 pairs. If all characters are 1, that's 2 · 10^10.

**Interviewer:** So what's the difficulty?

**Me:** I may not touch each pair on its own. But a single answer is small. At distance k there are n − k pairs of positions, so no answer is above n − 1.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | About 2 · 10^10 pairs are too many. n²/128 ≈ 3 · 10^8 word operations are at the limit. |
| Only 0 and 1 | 64 characters fit into one `long`. And the product of two characters is 1 exactly if both are 1. |
| Time limit 1 s | N log N is the safe target. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All distances are asked | The answers can share work. |
| Each pair counts once | I use only the half of the product with i > j. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Distances without a pair are printed as 0 | The example shows it. |
| There are no spaces inside the string | "The only input line has a string". I trim the line to be safe. |

### Edge cases I will keep in mind

- The smallest length, n = 2, with `11` and with `10`.
- No 1 at all, or a single 1.
- All characters are 1.
- Only the first and the last character are 1.

## 4. Think out loud: from first idea to best solution

> "First I count pair by pair, that's quadratic. Then I use 64 bits at once, which makes it about 64 times faster and brings it close to the limit. For more, I need the view as a product: a list against itself, for every shift."

### Approach 1: Compare all pairs of ones (too slow)

#### What I say out loud

> "I collect the positions of the ones. For each pair I calculate the distance and add one to its counter."

#### Intuition

Zeros never matter, so I throw them away first. If the string has few ones, this is already fast.

#### Algorithm

1. Collect the positions of all ones, in increasing order.
2. For each position and each later one, do `ways[later - earlier]++`.
3. Print `ways[1]` to `ways[n - 1]`.

#### Why it is correct

Each pair of ones is visited once, with the larger position first in the subtraction. So it is counted at exactly its distance.

#### Dry run

Example 1, with the ones at 0, 3, 5, 6, 8.

| Earlier one | Distances to the later ones | `ways[1]` to `ways[9]` afterwards |
|---|---|---|
| 0 | 3, 5, 6, 8 | 0 0 1 0 1 1 0 1 0 |
| 3 | 2, 3, 5 | 0 1 2 0 2 1 0 1 0 |
| 5 | 1, 3 | 1 1 3 0 2 1 0 1 0 |
| 6 | 2 | 1 2 3 0 2 1 0 1 0 |
| 8 | none | 1 2 3 0 2 1 0 1 0 |

#### Java code

```java title="Approach 1: compare all pairs of ones (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] one = new int[n];                             // the positions of the one-bits
        int size = 0;
        for (int i = 0; i < n; i++) if (s.charAt(i) == '1') one[size++] = i;

        long[] ways = comparePairs(one, size, n);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k < n; k++) out.append(ways[k]).append(' ');
        System.out.println(out);
    }

    /** ways[k] = number of pairs with the distance k. */
    static long[] comparePairs(int[] one, int size, int n) {
        long[] ways = new long[n];
        for (int j = 0; j < size; j++) {
            for (int i = j + 1; i < size; i++) ways[one[i] - one[j]]++;
        }
        return ways;
    }
}
```

The whole input is one line, so `readLine` is enough. The answers are collected in one `StringBuilder`.

#### Time complexity

**O(n + c²)**, where c is the number of ones. For 200,000 ones there are 19,999,900,000 pairs. My laptop needed 9 seconds for that, measured once. All times on this page come from one laptop with JDK 17 and include the start of the JVM.

#### Space complexity

**O(n)** for the positions and the counters.

#### The bridge to the next approach

> "Each step handles one pair. But the characters are single bits, and the computer can work on 64 bits at once. So I'd like to turn it around: fix the distance, and compare many places in one step."

### Approach 2: Shift the bits and count (close to the limit)

#### What I say out loud

> "I store the string as bits in `long` values. For a distance k, I shift the whole row by k and combine it with the original by AND. A 1 is left where both have a 1. `Long.bitCount` counts them."

#### Intuition

Example 1 with k = 3. Position 0 is the lowest bit. Here I write position 0 on the left, as in the string.

```text
position             0 1 2 3 4 5 6 7 8 9
x                    1 0 0 1 0 1 1 0 1 0
x moved by 3         1 0 1 1 0 1 0 . . .     place j shows x at j + 3
AND                  1 0 0 1 0 1 0           3 ones: j = 0, 3, 5
```

Notice that the three ones are the pairs 0 and 3, 3 and 6, 5 and 8. One AND checks all of them together. Such a packed row of bits is called a **bitset**. The operators are explained in [[a13-and-or-xor|AND, OR, XOR]].

If the string is longer than 64, the moved row is put together from two neighbouring words:

```text
k = 64 * skip + shift

moved word w  =   upper part of word w + skip         >>> shift
                | lower part of word w + skip + 1     << (64 - shift)
```

#### Algorithm

1. Put position i into bit `i % 64` of word `i / 64`. Add one empty word at the end.
2. For each k from 1 to n − 1, split k into `skip = k / 64` and `shift = k % 64`.
3. For each word w with `w + skip` inside: build the moved word, AND it with `x[w]`, and add its number of ones.
4. If `shift` is 0, take word `w + skip` as it is.

#### Why it is correct

Bit j of the moved row is the bit j + k of x. For j + k ≥ n it is 0, because the unused bits are 0. So the AND has a 1 at j exactly if both j and j + k hold a 1.

The case `shift == 0` needs care: in Java, a shift by 64 is the same as a shift by 0, since only the lowest 6 bits of the distance are used. So `x << 64` would not give 0.

#### Dry run

Example 1 has one word. The bits are written with position 0 on the right, as Java prints them. x is `101101001`.

| k | x moved by k | AND | Count |
|---|---|---|---|
| 1 | 10110100 | 100000 | 1 |
| 2 | 1011010 | 1001000 | 2 |
| 3 | 101101 | 101001 | 3 |
| 4 | 10110 | 0 | 0 |
| 5 | 1011 | 1001 | 2 |
| 6 | 101 | 1 | 1 |
| 7 | 10 | 0 | 0 |
| 8 | 1 | 1 | 1 |
| 9 | 0 | 0 | 0 |

#### Java code

```java title="Approach 2: shift the bits and count (close to the limit)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int words = (n + 63) / 64;
        long[] x = new long[words + 1];                     // position i is bit i % 64 of word i / 64
        for (int i = 0; i < n; i++) if (s.charAt(i) == '1') x[i / 64] |= 1L << (i % 64);

        StringBuilder out = new StringBuilder();
        for (int k = 1; k < n; k++) out.append(overlap(x, words, k)).append(' ');
        System.out.println(out);
    }

    /** How many positions j have a one-bit at j and at j + k. */
    static int overlap(long[] x, int words, int k) {
        int skip = k / 64, shift = k % 64, count = 0;
        if (shift == 0) {
            for (int w = 0; w + skip < words; w++) count += Long.bitCount(x[w] & x[w + skip]);
            return count;
        }
        for (int w = 0; w + skip < words; w++) {
            long moved = x[w + skip] >>> shift | x[w + skip + 1] << (64 - shift);
            count += Long.bitCount(x[w] & moved);
        }
        return count;
    }
}
```

#### Time complexity

**O(n² / 64).** For n = 200,000 there are 3,125 words. The loop gets shorter as k grows, so all k together need about 3.1 · 10^8 word steps, each with two shifts, an OR, an AND and a bit count. On my laptop this took 0.73 to 1.11 seconds. It may pass a limit of 1 second or not. I'd not rely on it.

#### Space complexity

**O(n / 64)** words for the bits, 25 KB for the largest n.

#### The bridge to the next approach

> "Each k starts from zero again. But the rows for all k are the same string, only shifted. Written as numbers, the answer for k is the sum of s[i] · s[i − k]. The two indices have a fixed difference. If I reverse one copy, they have a fixed sum, and that is a product of polynomials. This gives all k at once."

### Approach 3: Multiply the string with its reverse (NTT) (recommended)

#### What I say out loud

> "I take the characters as coefficients. The product of the string and its reverse collects at each place all pairs with one fixed distance. No answer is larger than n − 1, so I multiply with a number-theoretic transform modulo 998244353, and the remainders are the answers."

#### Intuition

Let r be the reversed string: position j of the string is place n − 1 − j of r. A 1 at i and a 1 at j meet in the product at place i + (n − 1 − j) = (n − 1) + (i − j).

```text
Example 2:   a = 1 1 1 0        r = 0 1 1 1        n - 1 = 3

place of the product     0   1   2   3   4   5   6
distance i - j          -3  -2  -1   0   1   2   3
count                    0   1   2   3   2   1   0
                                     ^   |-------|
                          each 1 with     the output
                          itself
```

Notice the symmetry: each pair appears twice, once as i − j and once as j − i. The middle place counts every 1 with itself. I print only the right half.

This is [[cses-signal-processing|Signal Processing]] with the string as signal *and* as mask. Such a list against itself is called an **autocorrelation**.

**A short reminder of the transform.** [[cses-apples-and-bananas|Apples and Bananas]] builds it up from zero. A polynomial is fixed by its values at enough places, and values can be multiplied one by one. As places I take the powers of a number w with w^N = 1. They come in pairs x and −x, and A(±x) = E(x²) ± x · O(x²) with the even and the odd coefficients. That turns one problem into two of half the size, N log N in total. The way back uses 1/w and a division by N.

```mermaid title="Example 2 with N = 8, modulo 17"
flowchart TD
    S["string 1110"] --> A["a: 1 1 1 0 0 0 0 0"]
    S -->|reverse| R["r: 0 1 1 1 0 0 0 0"]
    A -->|transform| VA["3 6 13 3 1 5 4 7"]
    R -->|transform| VR["3 3 16 11 16 6 16 14"]
    VA --> P["products: 9 1 4 16 16 13 13 13"]
    VR --> P
    P -->|"transform back, times 1/8"| C["0 1 2 3 2 1 0 0"]
    C --> O["places 4 to 6: output 2 1 0"]
```

#### Algorithm

1. Take the smallest power of two N ≥ 2n − 1.
2. Put the characters as 0 and 1 into a, and in reversed order into r.
3. Transform both modulo p = 998244353, multiply place by place, transform back, multiply with 1/N.
4. For k = 1 to n − 1, print place n − 1 + k.

#### Why it is correct

**The place.** The product collects at place t the sum of a[i] · r[t − i]. For t = n − 1 + k, r[t − i] is the character at j = n − 1 − (t − i) = i − k. So it is the sum of s[i] · s[i − k], and such a term is 1 exactly if both characters are 1.

**Room.** The product has 2n − 1 ≤ N places, so nothing wraps around.

**The remainder is the answer.** At distance k there are only n − k positions for i. So the answer is at most 199,999, and even the middle place is at most 200,000. All are far below p.

**The transform.** p − 1 = 119 · 2^23, so N = 2^19 divides p − 1, and 3 is a generator. **Invariant:** after the round for `length`, each block holds the values of its small polynomial at the powers of the root for this length. The proofs are in [[cses-apples-and-bananas|Apples and Bananas]].

**The 30-second version to say to the interviewer:**

> "For distance k I need the sum of s[i] times s[i − k]. If I reverse one copy, the two indices add up to n − 1 + k, so all answers are coefficients of one polynomial product. I calculate it with a number-theoretic transform in N log N. Answers are below 200,000, so one prime is enough and the result is exact. The distances 1 to n − 1 are the right half of the product."

#### Dry run

Example 2, `1110`, modulo 17, so that the numbers stay small. All counts are at most 3. N is 8, and the root for 8 is 9.

| Step | a | r |
|---|---|---|
| Start order (bits reversed) | 1 0 1 0 1 0 0 0 | 0 0 1 0 1 0 1 0 |
| `length` 2 | 1 1 1 1 1 1 0 0 | 0 0 1 1 1 1 1 1 |
| `length` 4 | 2 14 0 5 1 1 1 1 | 1 13 16 4 2 14 0 5 |
| `length` 8 | 3 6 13 3 1 5 4 7 | 3 3 16 11 16 6 16 14 |

| Step | Values |
|---|---|
| Products modulo 17 | 9 1 4 16 16 13 13 13 |
| Way back, start order | 9 16 4 13 1 13 16 13 |
| `length` 2 | 8 10 0 8 14 5 12 3 |
| `length` 4 | 8 8 8 12 9 0 2 10 |
| `length` 8 | 0 8 16 7 16 8 0 0 |
| Times 1/8 = 15 | 0 1 2 3 2 1 0 0 |

With the real prime, the last step but one is 0 8 16 24 16 8 0 0, eight times the counts. Modulo 17, the 24 is a 7.

For Example 1, N is 32. The product begins with 0 1 0 1 2 0 3 2 1 **5** 1 2 3 0 2 1 0 1 0. The 5 at place 9 is the number of ones, and the nine numbers behind it are the output.

#### Java code

```java title="Approach 3: string times reversed string with a number-theoretic transform (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long P = 998_244_353;                      // 119 * 2^23 + 1, a prime
    static final long G = 3;                                // a generator: its powers are all remainders except 0

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int size = 1;
        while (size < 2 * n - 1) size *= 2;                 // room for the whole product
        long[] a = new long[size], r = new long[size];
        for (int i = 0; i < n; i++) {
            a[i] = s.charAt(i) - '0';
            r[n - 1 - i] = a[i];                            // the same list from back to front
        }

        long[] c = multiply(a, r);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k < n; k++) out.append(c[n - 1 + k]).append(' ');   // distance 0 is place n - 1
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
}
```

#### Time complexity

**O(N log N)** with N < 4n. For n = 200,000, N is 524,288 = 2^19. Three transforms with 19 rounds of 262,144 butterflies are about 15 million butterflies. On my laptop the program took 0.14 to 0.26 seconds. The time doesn't depend on the number of ones.

#### Space complexity

**O(N)**: two `long` lists with 4 MB each, and the powers of the root.

#### The bridge to the next approach

> "The two transforms are nearly the same work, because r is only the mirrored a. With complex numbers this becomes very short: the value of the mirrored list is the mirrored value, so the product is a squared length. Then I need one transform forward and one back."

### Alternative: FFT with double, squared lengths

#### What I say out loud

> "I transform the string once. For each value I take the square of its distance from 0. The way back gives the count for distance k directly at place k."

#### Intuition

The places of the FFT are points on the circle with radius 1. For such a point w, 1/w is the mirror image: the imaginary part changes its sign. The sum of all s[i] · s[j] · w^(i−j) is A(w) · A(1/w). As the coefficients are real numbers, A(1/w) is the mirror image of A(w). And (x + yi)(x − yi) = x² + y², the squared length.

#### Algorithm

1. Transform the string, with N ≥ 2n − 1.
2. Replace each value x + yi by x² + y².
3. Transform back, divide by N, round. Place k holds the distance k.

#### Why it is correct

The product A(w) · A(1/w) has a term w^(i−j) for each pair of ones. The way back collects the terms by exponent, with exponents counted modulo N. So place k holds the pairs with distance k, and place N − k those with distance −k. As N ≥ 2n − 1, N − k is at least n for k ≤ n − 1, so no place gets both.

Rounding: for the largest inputs I measured a distance of at most 1.5 · 10^-10 from a whole number. It only has to stay below 0.5. That's a measurement, not a proof.

#### Dry run

Example 2, N = 8.

| Place | Value of the string | x² + y² | After the way back | Divided by 8, rounded |
|---|---|---|---|---|
| 0 | 3 | 9 | 24 | 3 |
| 1 | 1.707 + 1.707i | 5.828 | 16 | 2 |
| 2 | 0 + 1i | 1 | 8 | 1 |
| 3 | 0.293 − 0.293i | 0.172 | 0 | 0 |
| 4 | 1 | 1 | 0 | 0 |
| 5 | 0.293 + 0.293i | 0.172 | 0 | 0 |
| 6 | 0 − 1i | 1 | 8 | 1 |
| 7 | 1.707 − 1.707i | 5.828 | 16 | 2 |

The values are shortened to three digits. Some of the zeros are really numbers like 8.9 · 10^-16. The output is places 1 to 3: 2 1 0.

#### Java code

```java title="Alternative: FFT with double and squared lengths"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int size = 1;
        while (size < 2 * n - 1) size *= 2;                 // otherwise distance k would mix with size - k
        double[] re = new double[size], im = new double[size];
        for (int i = 0; i < n; i++) re[i] = s.charAt(i) - '0';

        fourier(re, im, 1);
        for (int i = 0; i < size; i++) {                    // value times mirrored value = squared length
            re[i] = re[i] * re[i] + im[i] * im[i];
            im[i] = 0;
        }
        fourier(re, im, -1);                                // the way back, without the division by size
        StringBuilder out = new StringBuilder();
        for (int k = 1; k < n; k++) out.append(Math.round(re[k] / size)).append(' ');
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
}
```

#### Time complexity

**O(N log N)**, with two transforms. My laptop needed 0.13 to 0.14 seconds for the largest inputs.

#### Space complexity

**O(N)**: two `double` lists of length N and two of length N/2.

## 5. Comparison table

n = length of the string, c = number of ones, N = smallest power of two that is at least 2n − 1. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Pairs of ones | O(n + c²) | O(n²) | O(n) |
| 2. Shift the bits | O(n² / 64) | O(n² / 64) | O(n / 64) |
| 3. String times reverse, NTT | O(n log n) | O(n log n) | O(n) |
| Alternative: FFT with double | O(n log n) | O(n log n) | O(n) |

The input and the n − 1 answers are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Pairs of ones | Very short; fast if there are few ones | 2 · 10^10 pairs for all ones | Up to about 10,000 ones |
| 2. Shift the bits | Short, exact, almost no memory | At the time limit for n = 200,000 | n up to about 100,000, or if you forgot the transform |
| 3. String times reverse, NTT | Exact, fast for every input | You need the transform | The answer in an interview |
| Alternative: FFT with double | Two transforms, no index shift | Rounding | If rounding is accepted |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But mention Approach 2 first. It is a strong step: a few lines, 64 times fewer operations, and you can estimate that it lands right at the limit. This estimate is the reason to go on.

**Is it optimal?** In the worst case a correct program must read essentially all n characters and print n − 1 numbers. So O(n) is a lower bound, and the transform is a factor log n above it. I don't know a practical method without this factor.

**When another one is better in practice:** for few ones, take the pairs. For n up to some ten thousand, take the bits: less code and nothing to explain about primes.

**Where to stop:** after Approach 3. The saved transform of the alternative is a nice remark, not a goal.

## 7. Interview script: code it and test it

### What I say while coding

> "The size must hold 2n − 1 places, because distances go from −(n − 1) to n − 1."

> "I fill a and r in the same loop. The character minus '0' gives the number 0 or 1."

> "The transform works in place, on `long` values modulo 998244353. With 1/G it is the way back."

> "Distance 0 is at place n − 1. So I print from place n on, that's distance 1."

> "I don't print place n − 1. It counts every 1 with itself. But it is a nice test: it must be the number of ones."

### Testing out loud

**A normal case, Example 1:** N is 32. Place 9 holds 5, and there are five ones. Behind it are 1 2 3 0 2 1 0 1 0. Correct.

**The smallest length, `11`:** N is 4, the product is 1 2 1 0. The output is place 2: `1`. Correct.

**`10`:** the product is 0 1 0 0. The output is `0`. Correct.

**No 1, `00000`:** all values are 0. It prints `0 0 0 0`. Correct.

**A single 1, `00100`:** only place 4 = n − 1 holds a 1. It prints `0 0 0 0`. Correct.

**All ones, `11111`:** the product is 1 2 3 4 5 4 3 2 1, and it prints `4 3 2 1`. Correct: at distance k there are 5 − k pairs.

**Only the ends, `10001`:** the product is 1 0 0 0 2 0 0 0 1. It prints `0 0 0 1`. Correct: this checks the last place of the output.

**Official tests:** the site stores one CSES test for this problem, with 15 characters. All programs on this page pass it. As that is little, I compared all programs with a character by character count on every string up to length 9 and on random longer ones. For n = 200,000, I checked Approach 3 and the alternative with an equation at random places that the right answers must fulfil.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All distances, each pair once, largest answer |
| Pairs of ones | 4 min | 2 · 10^10 pairs in the worst case |
| Bits | 7 min | Shift, AND, count; the estimate of 3 · 10^8 |
| Product with the reverse | 7 min | The place n − 1 + k, the symmetric picture |
| Code | 13 min | Transform, multiply, main |
| Test | 5 min | `1110`, all ones, only the ends |
| Challenges | 5 min | Prime, size, saving a transform |
| Reserve | 1 min | |

**Where the time should go:** into the picture with the distances −3 to 3. The size, the shift of the index and the symmetry can all be read off from it.

**If you get stuck:**

1. Write the sum for one k: s[0]·s[k] + s[1]·s[k+1] + … The indices of each term have the same difference. That's the signal for reversing.
2. If the transform doesn't come back to you, write Approach 2. It is correct, and with luck fast enough.
3. If you are unsure about the place, take `11`. The product of 1 1 and 1 1 is 1 2 1. The middle is distance 0.

## 9. Interviewer challenges

### About the choice

#### The solution with bits has 3 · 10^8 steps. Isn't that fast enough?

**What they are testing:** whether you can judge a bound that is close to the limit.

**How to reason:** estimate the cost of one step, and ask what happens if n grows.

**What I say:** "One step is two shifts, an OR, an AND and a bit count. By the rough rule of 10^8 simple steps per second it's too slow. In practice such loops are faster than the rule. I measured 0.7 to 1.1 seconds on my laptop, so it's a gamble. And for n = 400,000 it is four times as much, while the transform only doubles."

**Nuance:** Java may use special processor instructions for `Long.bitCount`. That is behaviour of the implementation, so the time depends on the machine.

#### Can you save one of the two forward transforms?

**What they are testing:** whether you see the symmetry between a list and its reverse.

**How to reason:** what are the values of the mirrored polynomial?

**What I say:** "Yes. Without the shift by n − 1, the mirrored list has at the place w^j the value A(w^(−j)). That's the value of a at index N − j, so I already have it. I multiply `a[j]` with `a[(N - j) % N]`. After the way back, distance k is directly at place k."

**Nuance:** with complex numbers, this is the squared length from the alternative. It saves a third of the time, not a power of n.

### About details

#### What goes wrong if the size is only at least n?

**What they are testing:** the wrap-around.

**How to reason:** exponents count modulo N. Which two distances fall together?

**What I say:** "Distance k and distance k − N share a place. For the version with squared lengths and `1110`, the size would be 4. Then distance 1 also gets the pairs of distance 3 and the other way round. It prints `2 2 2` in place of `2 1 0`."

**Nuance:** Example 1 with size 16 has only one wrong number: `1 2 3 0 2 1 0 2 0` (verified). Distance 8 is counted twice, because 16 − 8 = 8. Errors of this kind are easy to miss.

## 10. Follow-up questions the interviewer might ask

**"Count pairs with a 1 at i and a 0 at i − k."**
Multiply the string with the reversed string of the zeros, 1 − s. O(n log n) time, O(n) space.

**"For each shift, in how many places does the string differ from itself?"**
At distance k there are n − k compared pairs. Subtract the pairs 1–1 and the pairs 0–0, which need a second product. O(n log n) time, O(n) space.

**"Only one distance k is asked."**
One loop over the string is enough: O(n) time, O(1) extra space.

**"Compare two different strings, for every shift."**
Use the second string reversed. That's [[cses-signal-processing|Signal Processing]] with values 0 and 1. O(N log N) time, O(N) space.

**"Count triples of ones with equal distances, i, i + k, i + 2k."**
The outer two add up to twice the middle one. So multiply the string with itself *without* a reversal. For each 1 at m, look at place 2m, subtract 1 for m with itself, and halve. O(n log n) time, O(n) space.

**"The string has 10^7 characters, but only 1,000 ones."**
Then take the pairs of ones: 499,500 pairs. O(n + c²) time, O(n) space for the output.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Multiplying the string with itself without reversing it.** Then i + j is counted and not i − j. Example 1 gives `1 4 1 2 2 0 1 0 0` (verified).
- **Thinking that a bitset makes a quadratic solution linear.** It divides by 64. For n = 200,000 that leaves 3 · 10^8 steps.
- **Taking the whole product as the answer.** The left half repeats the right half, and the middle counts each 1 with itself.

### Implementation mistakes

> [!MISTAKE] Printing from place k and not from place n − 1 + k
> Example 1 gives `1 0 1 2 0 3 2 1 5` (verified). The 5 at the end is distance 0, so the wrong half was printed, in the wrong direction.

- **A size of at least n only.** `1110` gives `2 2 2` in the version with squared lengths (verified).
- **Using the character codes.** Without `- '0'`, the values are 48 and 49. Example 1 starts with `21169` (verified).
- **Forgetting the bits from the next word.** For 70 ones, the bitset version starts with `68 66 64` and not with `69 68 67` (verified). Strings up to length 64 don't show the mistake.
- **`1 << (i % 64)` in place of `1L << (i % 64)`.** The `int` 1 is shifted by at most 31. For a string with ones only at 0 and 32, the pair is lost: all answers are 0 (verified).
- **Cutting off the digits in the `double` version.** With `(long)` in place of `Math.round`, `11111` gives `4 3 1 1` (verified). Example 1 is right by luck.
- **Forgetting to set the imaginary part to 0 after squaring.** Example 1 gives `1 2 4 0 3 2 0 2 0` (verified).

## 12. Pattern recognition

**The pattern:** count pairs by their difference, for all differences at once. Multiply a list of 0 and 1 with its own reverse.

**Signals in the problem statement:**

- "For every distance k" or "for every shift".
- A pair counts if both sides have a property, so a product of two 0/1 numbers fits.
- Positions up to some 10^5, so they can be exponents.
- n² divided by 64 is at the limit.

**Related problems in this list:**

- [[cses-apples-and-bananas|Apples and Bananas]]: the transform from zero, for sums and not for differences.
- [[cses-signal-processing|Signal Processing]]: two different lists, again with a reversal.
- [[cses-bit-substrings|Bit Substrings]]: the same product, but with counts of prefixes and larger answers.
- [[cses-counting-bits|Counting Bits]]: counting ones in many numbers.
- [[cses-corner-subgrid-count|Corner Subgrid Count]]: AND and `bitCount` on rows of bits, where they are fast enough.

**Takeaway:** pairs with a fixed difference are a product with the reversed list. The distance k is k places to the right of the middle.

## 13. 60-second revision card

**Key insight:** the answer for k is the sum of s[i] · s[i − k]. With one copy reversed, this is place n − 1 + k of a polynomial product.

**Invariant:** after the round for `length`, each block holds the values of its small polynomial at the powers of the root for this length.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="One Bit Positions with one product"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long P = 998_244_353, G = 3;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int size = 1;
        while (size < 2 * n - 1) size *= 2;
        long[] a = new long[size], r = new long[size];
        for (int i = 0; i < n; i++) a[i] = r[n - 1 - i] = s.charAt(i) - '0';
        transform(a, G);
        transform(r, G);
        for (int i = 0; i < size; i++) a[i] = a[i] * r[i] % P;
        transform(a, power(G, P - 2));                      // back: 1 / G instead of G
        long scale = power(size, P - 2);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k < n; k++) out.append(a[n - 1 + k] * scale % P).append(' ');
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
}
```

**Main traps:**

- Reverse one copy.
- Size at least 2n − 1.
- Distance k is at place n − 1 + k; place n − 1 is the number of ones.
- Characters to numbers: minus '0'.

**What to say in one breath:** "For each distance k I need the pairs of ones that are k apart. That's the sum of s[i] times s[i − k]. With one copy reversed, the indices add up, so all distances together are one polynomial product. The counts are below 200,000, so a transform modulo 998244353 is exact. The middle place is distance 0, and I print what is right of it."
