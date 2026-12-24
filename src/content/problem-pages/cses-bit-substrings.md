---
problemId: cses-bit-substrings
title: Bit Substrings
source: cses
sourceUrl: https://cses.fi/problemset/task/2115
difficulty: hard
patterns: [additional, prefix-sums, fft, convolution, modular-arithmetic]
relatedLessons: [a2-prefix-suffix, a2-frequency-counting, a2-array-string-traversal, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 55
---

## 1. Problem restatement

You get a string of n characters, each one 0 or 1. A substring is a non-empty part of the string without gaps. For every k from 0 to n, count the substrings that contain exactly k ones. Substrings at different positions count separately, even if they look the same.

**Example 1** (the CSES example)

```text
Input            Output
101              1 4 1 0
```

There are six substrings. `0` has no 1. The four substrings `1`, `10`, `01` and `1` have one 1. The whole string `101` has two. No substring has three.

**Example 2** (an extra example)

```text
Input            Output
01001            4 9 2 0 0 0
```

Four substrings have only zeros: the first `0`, the two single zeros in the middle, and `00`. Two substrings contain both ones: `1001` and `01001`. The other nine of the 15 substrings have one 1.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- The string has only the characters 0 and 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The solution has two steps. The first one is a trick that you may know from other problems about substrings.

**How to practise**

1. Set a timer for 55 minutes and talk out loud.
2. Write the direct solution. How many substrings does a string of 200,000 characters have?
3. Solve the task for one fixed k first. What do you have to store while you walk through the string?
4. Now all k are asked. Which numbers of your solution stay the same for every k?
5. Test with a string of zeros, a string of ones, and one character.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A substring is the difference of two prefixes. If one prefix has 7 ones and a shorter one has 4, the part between them has 3. So you only need to know how many prefixes have 0 ones, 1 one, 2 ones, and so on. Don't forget the empty prefix.

> [!HINT] Hint 2: the kind of tool you need
> Let c[j] be the number of prefixes with j ones. For k ≥ 1, the answer is the sum of c[j] · c[j + k] over all j. That is the list c against itself, shifted by k. All these sums together are one product of polynomials: c and the reversed c. Use an NTT or FFT.

> [!HINT] Hint 3: almost the whole plan
> Handle k = 0 on its own: the sum of c[j] · (c[j] − 1)/2. For the others, multiply c with its reverse, with a size of at least 2z + 1, where z is the number of ones. The answer for k is at place z + k. It can be as large as 10^10, so one 32-bit prime is not enough. Multiply modulo two primes and combine the remainders.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `1 4 1 0`, Example 2 gives `4 9 2 0 0 0`
- [ ] The output has n + 1 numbers, and their sum is n(n + 1)/2
- [ ] 200,000 zeros give 20000100000 for k = 0
- [ ] I can say why k = 0 has its own formula
- [ ] I know the largest answer for k ≥ 1

## 3. Interview script: understand the problem (≈4 min)

**Me:** If the same text appears twice, like the two single ones in `101`, it counts twice?

**Interviewer:** Yes. You count positions, not different texts.

**Me:** And the empty substring doesn't count. I print n + 1 numbers, for k from 0 to n?

**Interviewer:** Right.

**Me:** Let me do Example 2 by hand, but with prefixes. I write down the number of ones after each character, starting with 0 for nothing.

```text
string              0   1   0   0   1
ones so far     0   0   1   1   1   2
cut number      0   1   2   3   4   5
```

**Me:** A substring lies between two cuts, and its number of ones is the difference of the two numbers. The cuts with 0 ones are two, with 1 one there are three, with 2 ones there is one. For k = 2, I need one cut with 0 and one with 2: 2 · 1 = 2. For k = 1: 2 · 3 + 3 · 1 = 9.

**Interviewer:** And k = 0?

**Me:** Two different cuts with the same number: 1 pair from the two zeros, 3 pairs from the three ones. That's 4. All three match the output.

**Interviewer:** Good. How large can the answers get?

**Me:** All answers together are n(n + 1)/2, about 2 · 10^10. A string of zeros has all of that at k = 0. So I need `long`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | There are up to 20,000,100,000 substrings. I can't look at each one. |
| Only 0 and 1 | The number of ones never falls from cut to cut, and it grows by at most 1. |
| Time limit 1 s | I need something close to n log n. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal substrings at different positions count separately | I count pairs of cuts. |
| Empty substrings don't count | For k = 0, a cut may not be paired with itself. |
| All k from 0 to n are printed | More ones than the string has: print 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line has only the string | I trim it to be safe against spaces at the end. |

### Edge cases I will keep in mind

- One character, `0` or `1`.
- Only zeros.
- Only ones.
- A single 1.
- An answer that is larger than a 32-bit prime.

## 4. Think out loud: from first idea to best solution

> "Looking at all substrings is quadratic. With counts of prefixes, the task becomes a sum of products, and for few ones that is already fast. For many ones it's quadratic again. But the sums have the form 'a list against itself, shifted by k', and that is a polynomial product."

### Approach 1: Extend every substring (too slow)

#### What I say out loud

> "I fix the start and move the end to the right. I keep a running count of the ones, and add one to the counter of this number."

#### Intuition

Counting the ones of each substring from scratch would even be cubic. The running count avoids that: one more character changes the count by its value.

#### Algorithm

1. For each start, set `ones` to 0.
2. For each end from the start to the last character, add the character to `ones` and do `answer[ones]++`.

#### Why it is correct

Each substring has one start and one end, so it is visited once. At this moment, `ones` is the number of ones from the start to the end.

#### Dry run

Example 2, `01001`.

| Start | `ones` for each end | `answer` afterwards |
|---|---|---|
| 0 | 0, 1, 1, 1, 2 | 1 3 1 0 0 0 |
| 1 | 1, 1, 1, 2 | 1 6 2 0 0 0 |
| 2 | 0, 0, 1 | 3 7 2 0 0 0 |
| 3 | 0, 1 | 4 8 2 0 0 0 |
| 4 | 1 | 4 9 2 0 0 0 |

#### Java code

```java title="Approach 1: extend every substring (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        StringBuilder out = new StringBuilder();
        for (long ways : extendAll(s, n)) out.append(ways).append(' ');
        System.out.println(out);
    }

    /** answer[k] = number of substrings with k ones, found by looking at every substring. */
    static long[] extendAll(String s, int n) {
        long[] answer = new long[n + 1];
        for (int start = 0; start < n; start++) {
            int ones = 0;
            for (int end = start; end < n; end++) {
                ones += s.charAt(end) - '0';
                answer[ones]++;
            }
        }
        return answer;
    }
}
```

#### Time complexity

**O(n²).** For n = 200,000 there are 20,000,100,000 substrings. My laptop needed 13 to 16 seconds, measured once per input. All times on this page come from one laptop with JDK 17 and include the start of the JVM.

#### Space complexity

**O(1)** besides the input and the n + 1 answers.

#### The bridge to the next approach

> "For each start, I count through the same characters again. In my example I needed only one number per cut: the ones so far. The number of ones in a substring is the difference of two of them. And many cuts share the same number, so I can handle them as a group."

### Approach 2: Group the prefixes by their number of ones (too slow for many ones)

#### What I say out loud

> "`c[j]` is the number of prefixes with j ones, the empty prefix included. A substring with k ones is a pair of prefixes with j and j + k ones. That's `c[j] * c[j + k]` pairs for each j."

#### Intuition

The number of ones up to a position is a [[a2-prefix-suffix|prefix sum]]. It never goes down. So the prefixes with the same number lie side by side, and each 1 starts a new group.

```text
string       0   1   0   0   1
cut      0   1   2   3   4   5
ones    [0   0] [1   1   1] [2]
         c0 = 2    c1 = 3   c2 = 1

k = 0:  two cuts of one group          1 + 3 + 0     = 4
k = 1:  groups next to each other      2*3 + 3*1     = 9
k = 2:  groups two apart               2*1           = 2
```

Notice that for k ≥ 1 the cut in the later group is always the right end. So each pair of cuts is exactly one substring.

#### Algorithm

1. Set `c[0] = 1` for the empty prefix. Walk through the string and count the ones. After each character do `c[ones]++`.
2. For k = 0, add up `c[j] * (c[j] - 1) / 2`.
3. For k ≥ 1, add up `c[j] * c[j + k]` for all j with j + k at most the number of ones.

#### Why it is correct

The substring from cut l to cut r, with l < r, has (ones at r) − (ones at l) ones. For k = 0, both cuts are in one group. A group of size s has s(s − 1)/2 pairs of different cuts. For k ≥ 1, one cut is in group j and the other in group j + k. As the numbers never fall, the cut from group j lies on the left, so l < r is automatic. Each product counts all choices for its two groups.

#### Dry run

Example 2: c = 2 3 1, with 2 ones, and `answer[0]` = 1 + 3 + 0 = 4.

| j | k | Product | `answer` afterwards |
|---|---|---|---|
| 0 | 1 | 2 · 3 = 6 | 4 6 0 |
| 0 | 2 | 2 · 1 = 2 | 4 6 2 |
| 1 | 1 | 3 · 1 = 3 | 4 9 2 |

#### Java code

```java title="Approach 2: group the prefixes by their number of ones (only for small inputs or few ones)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        long[] c = new long[n + 1];                         // c[j] = number of prefixes with j ones
        int ones = 0;
        c[0] = 1;                                           // the empty prefix
        for (int i = 0; i < n; i++) {
            if (s.charAt(i) == '1') ones++;
            c[ones]++;
        }

        long[] answer = new long[n + 1];                    // stays 0 for more ones than the string has
        for (int j = 0; j <= ones; j++) answer[0] += c[j] * (c[j] - 1) / 2;
        pairGroups(c, ones, answer);
        StringBuilder out = new StringBuilder();
        for (long ways : answer) out.append(ways).append(' ');
        System.out.println(out);
    }

    /** Adds c[j] * c[j + k] to answer[k] for all k from 1 on. */
    static void pairGroups(long[] c, int ones, long[] answer) {
        for (int j = 0; j <= ones; j++) {
            for (int k = 1; j + k <= ones; k++) answer[k] += c[j] * c[j + k];
        }
    }
}
```

#### Time complexity

**O(n + z²)**, where z is the number of ones. For few ones this is very fast. With one 1 among 200,000 characters, the program took 0.11 seconds. With 200,000 ones there are 2 · 10^10 products, and my laptop needed 16 seconds.

#### Space complexity

**O(n)** for the groups.

#### The bridge to the next approach

> "The groups are right, and k = 0 is done in linear time. What's left is: for every k, the sum of c[j] · c[j + k]. The two indices have a fixed difference. If I store one copy in reversed order, they have a fixed sum, and all k together are one product of polynomials."

### Approach 3: Multiply the groups with their reverse (NTT, two primes) (recommended)

#### What I say out loud

> "I multiply the list c with its reverse. The place z + k collects all pairs of groups that are k apart. An answer can be 10^10, so I calculate modulo two primes and combine the two remainders to the exact number."

#### Intuition

With z ones there are the groups 0 to z. In the reversed list r, group j is at place z − j. A pair of groups j + k and j lands at place (j + k) + (z − j) = z + k. Example 2 with z = 2:

```text
c = 2 3 1        r = 1 3 2

               1    3    2   = r
         2     2    6    4
         3     3    9    6         fields on one diagonal belong
         1     1    3    2         to the same place of the product

place          0    1    2    3    4
sum            2    9   14    9    2
k             -2   -1    0    1    2
```

Notice two things. The right half, 9 and 2, holds the answers for k = 1 and 2. The middle, 14, is *not* the answer for k = 0: it is 4 + 9 + 1, where each cut is also paired with itself and each pair is counted in both orders. That's why k = 0 has its own formula. It can even be a test: (14 − 6)/2 = 4, with n + 1 = 6 cuts.

The same trick with a reversed copy is the heart of [[cses-one-bit-positions|One Bit Positions]].

**A short reminder of the transform.** [[cses-apples-and-bananas|Apples and Bananas]] explains it from zero. A polynomial is fixed by its values at enough places, and values can be multiplied one by one. As places I take the powers of a number w with w^N = 1. They come in pairs x and −x, and A(±x) = E(x²) ± x · O(x²) with the even and odd coefficients. So one problem becomes two of half the size, and the total is N log N. The way back uses 1/w and a division by N.

**How large is an answer?** For k ≥ 1, let me colour the groups. Take j, j + k, j + 2k, … as a chain, and colour it alternately red and blue. Each product joins a red and a blue group. So the answer is at most (red cuts) · (blue cuts), and with n + 1 = 200,001 cuts this is at most 100,000 · 100,001 = 10,000,100,000. A string with 99,999 zeros, a 1, and 100,000 zeros reaches it. A prime of this size would make products too large for `long`. So I take two primes below 2^30.

```mermaid title="From the string to the answers, Example 2"
flowchart TD
    S["string 01001"] --> C["groups c = 2 3 1"]
    C -->|"pairs inside a group"| Z["k = 0: 1 + 3 + 0 = 4"]
    C -->|reverse| R["r = 1 3 2"]
    C --> M1["c · r modulo 998244353"]
    R --> M1
    C --> M2["c · r modulo 469762049"]
    R --> M2
    M1 --> T["combine: 2 9 14 9 2"]
    M2 --> T
    T -->|"places z + 1 to z + z"| O["k = 1, 2: 9 and 2"]
```

#### Algorithm

1. Build the groups c and the number of ones z. Calculate `answer[0]`.
2. Take the smallest power of two N ≥ 2z + 1. Fill a with c, and r with the reversed c.
3. Multiply a and r modulo p1 and modulo p2 with the number-theoretic transform.
4. For k = 1 to z, take the remainders r1 and r2 at place z + k. Calculate t = (r2 − r1)/p1 modulo p2. The answer is r1 + p1 · t.
5. For k > z, the answer is 0.

#### Why it is correct

**The formula.** Approach 2 shows that the answer for k ≥ 1 is the sum of c[j] · c[j + k]. In the product, place z + k collects a[i] · r[z + k − i]. With i = j + k, the second factor is r[z − j] = c[j]. So it is the same sum.

**Room.** The product has 2z + 1 ≤ N places, so nothing wraps around.

**The transform.** Both primes, 119 · 2^23 + 1 and 7 · 2^26 + 1, have the generator 3, and N ≤ 2^19 divides p − 1. **Invariant:** after the round for `length`, each block holds the values of its small polynomial at the powers of the root for this length. The proofs are in [[cses-apples-and-bananas|Apples and Bananas]].

**Exact.** r1 + p1 · t has the right remainder for both primes and lies between 0 and p1 · p2 ≈ 4.7 · 10^17. The true answer does too. Two numbers in this range with the same two remainders are equal, because their difference is divisible by p1 · p2.

**The 30-second version to say to the interviewer:**

> "A substring is a pair of prefixes, and its number of ones is the difference. I count the prefixes per number of ones. For k = 0, I need two different prefixes of one group. For k from 1 on, I need the sum of c[j] times c[j + k]. That's the product of c with its reverse, at place z + k. An answer can be 10^10, so I multiply with a transform modulo two primes and combine the remainders. The result is exact, in n log n."

#### Dry run

Example 2, with N = 8. To keep the numbers small, I ran the code with 17 as the first prime. The root for 8 is then 9.

| Step | a | r |
|---|---|---|
| Start order (bits reversed) | 2 0 1 0 3 0 0 0 | 1 0 2 0 3 0 0 0 |
| `length` 2 | 2 2 1 1 3 3 0 0 | 1 1 2 2 3 3 0 0 |
| `length` 4 | 3 15 1 6 3 3 3 3 | 3 10 16 9 3 3 3 3 |
| `length` 8 | 6 8 6 0 0 5 13 12 | 6 3 4 3 0 0 11 15 |

| Step | Values |
|---|---|
| Products modulo 17 | 2 7 7 0 0 0 7 10 |
| Way back, start order | 2 0 7 7 7 0 0 10 |
| `length` 2 | 2 2 14 0 7 7 10 7 |
| `length` 4 | 16 2 5 2 0 1 14 13 |
| `length` 8 | 16 4 10 4 16 0 0 0 |
| Times 1/8 = 15 | 2 9 14 9 2 0 0 0 |

The first value of a, 6, is the number of cuts. The answers are at the places 3 and 4: 9 and 2.

**The combination, with the real primes:**

| Input | k | r1 | r2 | (r2 − r1) modulo p2 | t | Answer |
|---|---|---|---|---|---|---|
| `101` | 1 | 4 | 4 | 0 | 0 | 4 |
| `101` | 2 | 1 | 1 | 0 | 0 | 1 |
| 99,999 zeros, a 1, 100,000 zeros | 1 | 17656470 | 135096971 | 117440501 | 10 | 10000100000 |

In the last row, the first prime fits ten times into the answer.

#### Java code

```java title="Approach 3: groups times reversed groups, number-theoretic transform with two primes (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long P1 = 998_244_353, P2 = 469_762_049;   // 119 * 2^23 + 1 and 7 * 2^26 + 1, both prime
    static final long G = 3;                                // a generator for both primes

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        long[] c = new long[n + 1];                         // c[j] = number of prefixes with j ones
        int ones = 0;
        c[0] = 1;                                           // the empty prefix
        for (int i = 0; i < n; i++) {
            if (s.charAt(i) == '1') ones++;
            c[ones]++;
        }

        long[] answer = new long[n + 1];                    // stays 0 for more ones than the string has
        for (int j = 0; j <= ones; j++) answer[0] += c[j] * (c[j] - 1) / 2;

        int size = 1;
        while (size < 2 * ones + 1) size *= 2;              // room for the whole product
        long[] a = new long[size], r = new long[size];
        for (int j = 0; j <= ones; j++) {
            a[j] = c[j];
            r[ones - j] = c[j];                             // the same list from back to front
        }
        long[] r1 = multiply(a, r, P1), r2 = multiply(a, r, P2);
        long inverse = power(P1, P2 - 2, P2);               // 1 / P1 modulo P2
        for (int k = 1; k <= ones; k++) {
            int place = ones + k;                           // a[j + k] and r[ones - j] meet here
            long gap = ((r2[place] - r1[place]) % P2 + P2) % P2;
            answer[k] = r1[place] + P1 * (gap * inverse % P2);  // the only number below P1 * P2 that fits
        }
        StringBuilder out = new StringBuilder();
        for (long ways : answer) out.append(ways).append(' ');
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
}
```

#### Time complexity

**O(n + N log N)** with N ≤ 4z, for z ≥ 1. For 200,000 ones, N is 524,288 = 2^19, and six transforms make about 30 million butterflies. On my laptop this took about 0.2 seconds. For a random string, z is about n/2, and N is half as large. Of three runs, two took 0.14 seconds and one 0.70; the laptop was not idle.

#### Space complexity

**O(n + z)**: the groups, and a few `long` lists of length N, 4 MB each at the most.

#### The bridge to the next approach

> "Everything is exact. The part with two primes is only there because of answers up to 10^10. With `double`, there is no modulus at all. A `double` holds whole numbers up to 9 · 10^15 exactly, so the size is no problem, only the rounding."

### Alternative: FFT with double, squared lengths

#### What I say out loud

> "I transform c once with complex roots, replace each value by its squared length, and transform back. The answer for k is then at place k, and I round it."

#### Intuition

This is the alternative from [[cses-one-bit-positions|One Bit Positions]]. For a place w on the circle, the reversed list has the mirrored value: x − yi in place of x + yi. The product of both is x² + y². So the second transform isn't needed, and there is no shift by z.

#### Algorithm

1. Build the groups and `answer[0]` as before.
2. Transform c with N ≥ 2z + 1. Replace each value by x² + y².
3. Transform back, divide by N, round. Place k is the answer for k ≥ 1.

#### Why it is correct

The squared length is the sum of c[i] · c[j] · w^(i−j) over all i and j. The way back collects the terms by i − j, modulo N. As N ≥ 2z + 1, the differences −z to z all have their own place.

The rounding error grows with the size of the list. The numbers in c add up to only n + 1. For large inputs I measured distances from whole numbers of at most 10^-6: 9.5 · 10^-7 for 1,000 ones between two long rows of zeros, and 1.5 · 10^-10 for ones only. The limit for rounding is 0.5. This is a measurement, not a proof.

#### Dry run

Example 2, N = 8.

| Place | Squared length | After the way back | Divided by 8 |
|---|---|---|---|
| 0 | 36 | 112 | 14 |
| 1 | 26.728 | 72 | 9 |
| 2 | 10 | 16 | 2 |
| 3 | 1.272 | 0 | 0 |
| 4 | 0 | 0 | 0 |
| 5 | 1.272 | 0 | 0 |
| 6 | 10 | 16 | 2 |
| 7 | 26.728 | 72 | 9 |

The squared lengths are shortened to three digits. The places 1 and 2 give 9 and 2. The places 7 and 6 are the mirrored differences −1 and −2.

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
        long[] c = new long[n + 1];                         // c[j] = number of prefixes with j ones
        int ones = 0;
        c[0] = 1;                                           // the empty prefix
        for (int i = 0; i < n; i++) {
            if (s.charAt(i) == '1') ones++;
            c[ones]++;
        }

        long[] answer = new long[n + 1];                    // stays 0 for more ones than the string has
        for (int j = 0; j <= ones; j++) answer[0] += c[j] * (c[j] - 1) / 2;

        int size = 1;
        while (size < 2 * ones + 1) size *= 2;              // otherwise difference k would mix with size - k
        double[] re = new double[size], im = new double[size];
        for (int j = 0; j <= ones; j++) re[j] = c[j];
        fourier(re, im, 1);
        for (int i = 0; i < size; i++) {                    // value times mirrored value = squared length
            re[i] = re[i] * re[i] + im[i] * im[i];
            im[i] = 0;
        }
        fourier(re, im, -1);                                // the way back, without the division by size
        for (int k = 1; k <= ones; k++) answer[k] = Math.round(re[k] / size);
        StringBuilder out = new StringBuilder();
        for (long ways : answer) out.append(ways).append(' ');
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

**O(n + N log N)**, with two transforms. My laptop needed 0.09 to 0.15 seconds for n = 200,000.

#### Space complexity

**O(n + z)**: two `double` lists of length N and two of length N/2.

## 5. Comparison table

n = length of the string, z = number of ones. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Extend every substring | O(n²) | O(n²) | O(1) |
| 2. Group the prefixes | O(n + z²) | O(n²) | O(n) |
| 3. Groups times reverse, NTT | O(n + z log z) | O(n log n) | O(n) |
| Alternative: FFT with double | O(n + z log z) | O(n log n) | O(n) |

The input and the n + 1 answers are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Extend every substring | Short, no idea needed, good as a checker | 2 · 10^10 steps | n up to about 10,000 |
| 2. Group the prefixes | Short and exact; fast for few ones | Quadratic in the number of ones | At most about 10,000 ones, or only a few values of k |
| 3. Groups times reverse, NTT | Exact, fast for every string | Transform and combination of remainders | The answer in an interview |
| Alternative: FFT with double | Less code, one pass | Rounding | If a measured error is accepted |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has two independent parts. The groups of prefixes are worth most of the points, so explain them completely with Approach 2. Then the sum over j with a fixed difference leads to the product.

**Is it optimal?** In the worst case a correct program must read essentially all n characters and print n + 1 numbers, so O(n) is a lower bound. The transform is a factor log n above it, and I don't know a practical way to avoid this factor.

**When another one is better in practice:** if there are few ones, Approach 2 is faster and much shorter. If only one k is asked, no product is needed, see the follow-ups.

**Where to stop:** after Approach 3. If time gets short, finish Approach 2 and describe the product in words.

## 7. Interview script: code it and test it

### What I say while coding

> "`c[0]` starts with 1, because the empty prefix is a cut too. It has no ones."

> "I calculate `answer[0]` directly. `c[j] * (c[j] - 1)` can be 4 · 10^10, so c is a `long` list."

> "The size depends on the number of ones, not on n. The product has 2 · ones + 1 places."

> "Group j goes to place j of a and to place ones − j of r."

> "The answer for k is at place ones + k. I combine the two remainders there. I add P2 before the second remainder, because the difference can be negative."

> "The other places of `answer` stay 0. Those are the k above the number of ones."

### Testing out loud

**A normal case, Example 1:** c is 1 2 1. `answer[0]` is 0 + 1 + 0 = 1. The size is 8, and the places 3 and 4 hold 4 and 1. It prints `1 4 1 0`. Correct.

**One character, `0`:** c is 2, with no ones. `answer[0]` is 1. The size is 1 and the loop over k doesn't start. It prints `1 0`. Correct.

**One character, `1`:** c is 1 1. `answer[0]` is 0, and place 2 holds 1. It prints `0 1`. Correct.

**Only zeros, `0000`:** there is one group of 5 cuts, 5 · 4/2 = 10. It prints `10 0 0 0 0`. Correct.

**Only ones, `1111`:** five groups with one cut each. It prints `0 4 3 2 1`. Correct: there are 5 − k substrings of length k.

**A single 1, `0010`:** c is 3 2. `answer[0]` is 3 + 1 = 4, and `answer[1]` is 3 · 2 = 6. It prints `4 6 0 0 0`. Correct.

**A large answer, 99,999 zeros, a 1, 100,000 zeros:** the remainders are 17656470 and 135096971. The output starts with `10000000000 10000100000`. Their sum is 20,000,100,000 = n(n + 1)/2. Correct.

**Official tests:** the site stores three CSES tests, with 13 to 18 characters. All programs on this page pass them. I also compared all programs with a direct count on every string up to length 9 and on random longer ones. For n = 200,000, I checked Approach 3 and the alternative with the sum of all answers, with a separate count for k = 0, and with an equation at random places.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Positions count, n + 1 numbers, largest answer |
| Direct solution | 3 min | Running count, 2 · 10^10 substrings |
| Prefix groups | 8 min | Cuts, c[j], the two formulas |
| Product | 6 min | Reverse, place z + k, largest answer, primes |
| Code | 14 min | Groups first, then transform and combination |
| Test | 5 min | `101`, only zeros, a large answer |
| Challenges | 5 min | k = 0, two primes |
| Reserve | 1 min | |

**Where the time should go:** into the groups of cuts. The transform is a tool that you can explain in a few sentences.

**If you get stuck:**

1. Ask how you would solve it for one k. The usual answer is "for each end, how many starts have k ones less". That's c.
2. If the product doesn't come, write Approach 2 and test it. Then look at the indices of c[j] · c[j + k].
3. If you forget how to combine two primes, use `double`, or split c into a high and a low part. Say what you'd do for an exact version.

## 9. Interviewer challenges

### About the counting

#### Why do you treat k = 0 separately? The product has a middle place too.

**What they are testing:** whether you know what the product counts.

**How to reason:** list the pairs that land in the middle.

**What I say:** "The middle collects c[j] · c[j]. This pairs each cut with itself, which is an empty substring, and it counts each other pair in both orders. For k ≥ 1 that can't happen: the two cuts are in different groups, and the lower group is always on the left. So only k = 0 needs the correction: the middle minus n + 1, divided by 2."

**Nuance:** with `c[j] * c[j]` for k = 0, `101` gives `6 4 1 0` (verified). The sum of the output is then larger than the number of substrings, and this is an easy test.

#### Does it work for numbers other than 0 and 1?

**What they are testing:** which property of the input you use.

**How to reason:** two properties are used: the sums are small enough to be indices, and they never fall.

**What I say:** "With whole numbers from 0 up, the prefix sums still never fall. So it works, as long as the total sum is some 10^5 or 10^6, because the size of the product depends on it. With negative numbers the order is lost. Then a pair of groups contains substrings in both directions, and I couldn't tell k from −k."

**Nuance:** with zeros and negative numbers, one can split the array in halves and count the pairs across the middle. That adds another factor log n.

### About exact results

#### Could you use one prime here?

**What they are testing:** whether you check the range of the answers.

**How to reason:** find the largest answer for k ≥ 1.

**What I say:** "No. One 1 between two rows of 100,000 zeros gives 10,000,100,000 for k = 1. With only the first prime, the program would print 17656470. And a single prime above 10^10 would make products of 10^20, too large for a `long`."

**Nuance:** for a string of ones, all answers are below n and one prime would do. So tests with many ones don't show the mistake.

#### Six transforms, isn't that a lot?

**What they are testing:** whether you know where work can be saved, and if it's worth it.

**How to reason:** which of the lists carry new information?

**What I say:** "The reversed list has the mirrored values of c, so I could reuse the first transform. That makes four in total. Six transforms of size 2^19 are 30 million butterflies, and it took 0.2 seconds. I'd keep the simple version."

**Nuance:** the alternative needs two, because it has no second prime.

## 10. Follow-up questions the interviewer might ask

**"Only one value of k is asked."**
Walk through the string with the counts c so far. For each end with `ones`, add c[ones − k]. O(n) time and O(n) space. [[cses-subarray-sums-ii|Subarray Sums II]] does the same with a hash map.

**"How many substrings have at most k ones?"**
For one k, use a sliding window: for each end, the furthest start with at most k ones. O(n) time, O(1) space. For all k, add up the answers of this page.

**"Count the substrings with an even number of ones."**
Only two groups are needed, even and odd cuts. For group sizes e and o, the answer is e(e − 1)/2 + o(o − 1)/2. O(n) time, O(1) space.

**"The number of ones must be divisible by d."**
Group the cuts by their number of ones modulo d, and count pairs inside the groups. O(n + d) time, O(d) space. That is [[cses-subarray-divisibility|Subarray Divisibility]].

**"Count substrings with as many ones as zeros."**
Count a 0 as −1. Then the sum must be 0. Two cuts with equal sums are needed, so groups are enough again. O(n) time, O(n) space.

**"The answers are asked modulo 998244353."**
Then one prime is enough, and there is no combination. The k = 0 formula can stay in `long`, with a remainder at the end. O(n log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the empty prefix.** With `c[0] = 0` at the start, `101` gives `1 2 0 0` (verified). All substrings that begin at the first character are missing.
- **Using the product for k = 0 as well.** `101` gives `6 4 1 0` (verified).
- **Believing that grouping makes it linear.** With many ones, almost every group has one cut, and there are 2 · 10^10 pairs of groups.
- **One prime.** The large case prints `17656470` for k = 1 instead of `10000100000` (verified).

### Implementation mistakes

> [!MISTAKE] `int` for the counts
> 100,000 zeros have 5,000,050,000 substrings. With `int` counters, the direct solution prints `705082704` (verified).

- **Reading place k and not place ones + k.** `01001` gives `4 9 14 0 0 0` (verified). The 9 is right by luck, because the product is symmetric.
- **Shifting by n and not by the number of ones.** The program reads outside of the product. For `010010000`, it stops with an `ArrayIndexOutOfBoundsException` (verified).
- **A size of `ones + 1` only.** In the version with `double`, `0101010` has the size 4. It gives `4 16 16 16` and not `4 12 8 4` (verified), because k and k − 4 share a place.
- **Printing only ones + 1 numbers.** The output needs n + 1 numbers, with zeros at the end.

## 12. Pattern recognition

**The pattern:** turn substrings into pairs of prefixes, count the prefixes by value, and get all differences at once from a product with the reversed list.

**Signals in the problem statement:**

- "Count the substrings with exactly k …", for every k.
- The quantity of a substring is a difference of two prefix values.
- The prefix values are small whole numbers, so they can be indices.
- The answer for one k would be easy in O(n).

**Related problems in this list:**

- [[cses-one-bit-positions|One Bit Positions]]: the same product with the reverse, for a list of 0 and 1.
- [[cses-apples-and-bananas|Apples and Bananas]]: the transform and the two primes from zero.
- [[cses-signal-processing|Signal Processing]]: two different lists and one well-chosen prime.
- [[cses-subarray-sums-ii|Subarray Sums II]]: one fixed sum, with prefix sums and a hash map.
- [[cses-subarray-divisibility|Subarray Divisibility]]: pairs of prefixes in the same group.

**Takeaway:** first find the right list to count, here the prefixes by their ones. Then ask how two entries of this list combine. A fixed difference means: multiply with the reverse.

## 13. 60-second revision card

**Key insight:** with c[j] prefixes that have j ones, the answer for k ≥ 1 is the sum of c[j] · c[j + k]. That is place z + k of c times reversed c. For k = 0, it is the sum of c[j] · (c[j] − 1)/2.

**Invariant:** after reading i characters, c counts the i + 1 prefixes up to there by their number of ones.

**Complexity:** O(n + z log z) time, O(n) space.

**Code skeleton:**

```java title="Bit Substrings with prefix groups and two primes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long P1 = 998_244_353, P2 = 469_762_049;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        long[] c = new long[n + 1], answer = new long[n + 1];
        int ones = 0, size = 1;
        c[0] = 1;
        for (int i = 0; i < n; i++) c[ones += s.charAt(i) - '0']++;
        while (size < 2 * ones + 1) size *= 2;
        long[] a = new long[size], r = new long[size];
        for (int j = 0; j <= ones; j++) {
            answer[0] += c[j] * (c[j] - 1) / 2;
            a[j] = r[ones - j] = c[j];
        }
        long[] r1 = multiply(a, r, P1), r2 = multiply(a, r, P2);
        long inverse = power(P1, P2 - 2, P2);
        for (int k = 1; k <= ones; k++) {
            long x = r1[ones + k], y = r2[ones + k];
            answer[k] = x + P1 * (((y - x) % P2 + P2) % P2 * inverse % P2);
        }
        StringBuilder out = new StringBuilder();
        for (long ways : answer) out.append(ways).append(' ');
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
}
```

**Main traps:**

- `c[0]` starts with 1.
- k = 0 has its own formula.
- The place is ones + k, and the size at least 2 · ones + 1.
- Answers up to 10^10: two primes, or `double` with rounding.

**What to say in one breath:** "A substring is a pair of prefixes, and its ones are the difference. I count prefixes by their number of ones. For k = 0, I take pairs inside a group. For k from 1 on, I need the sum of c[j] times c[j + k], which is the product of c with its reverse. I calculate it with a number-theoretic transform modulo two primes, because an answer can be 10 billion, and combine the remainders. n log n in total."
