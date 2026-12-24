---
problemId: cses-gcd-subsets
title: GCD Subsets
source: cses
sourceUrl: https://cses.fi/problemset/task/3161
difficulty: hard
patterns: [additional, number-theory, counting, inclusion-exclusion, modular-arithmetic]
relatedLessons: [a9-subsets, a2-frequency-counting, a11-1d-dp, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n numbers, each between 1 and n. Choose some of the positions, at least one. The chosen numbers have a **greatest common divisor**: the largest number that divides all of them. For every k from 1 to n, count the choices whose greatest common divisor is exactly k. The counts can be huge, so print each one modulo 10^9 + 7, which means its remainder after a division by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input            Output
5                22 4 1 3 1
5 4 4 2 3
```

For k = 4, there are three choices: the first 4, the second 4, or both. For k = 2, there are four: the 2 alone, the 2 with the first 4, the 2 with the second 4, and all three. Only the 3 alone gives k = 3, and only the 5 alone gives k = 5. The other 22 choices have the greatest common divisor 1.

**Example 2** (an extra example)

```text
Input            Output
6                44 11 4 1 0 3
6 6 4 3 2 1
```

No number can be divided by 5, so the count for k = 5 is 0. The count for k = 3 is 4: the 3 alone, or the 3 together with one or both of the sixes.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. An array with 200,000 numbers has 2^200000 choices, so you can't list them. But the limit x_i ≤ n is a present.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write a program that lists all choices for small n. You need it later as a checker.
3. Take one fixed k. Which numbers can take part in a choice with the greatest common divisor k?
4. How many choices can you form from c numbers, if at least one must be taken?
5. Test with both examples, with equal numbers, and with n = 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> For k = 2 in Example 1, only the numbers 4, 4 and 2 are allowed. They have 7 non-empty choices. The right answer is 4. Which three choices are too many, and where have you seen the number 3 before?

> [!HINT] Hint 2: the kind of tool you need
> "All chosen numbers are multiples of k" is easy to count. "The greatest common divisor is exactly k" is what you need. The difference consists of the choices whose greatest common divisor is 2k, 3k, 4k, and so on. So solve the large k first.

> [!HINT] Hint 3: almost the whole plan
> Count how often each value occurs. Compute the powers of two modulo 10^9 + 7. For k from n down to 1: let c be the number of array entries that are multiples of k. Set answer[k] = 2^c − 1 − answer[2k] − answer[3k] − …. All loops over multiples together take about n · ln n steps. A difference of remainders can be negative, so add the modulus before you print it.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 22 4 1 3 1
- [ ] The five numbers of Example 1 add up to 31, which is 2^5 − 1
- [ ] Three times the number 2 gives 0 7 0
- [ ] No negative number is ever printed
- [ ] I can say why I go from large k to small k

## 3. Interview script: understand the problem (≈4 min)

**Me:** Example 1 contains the 4 twice. Are the choices {first 4} and {second 4} different?

**Interviewer:** Yes. You choose positions, not values.

**Me:** That matches the example: k = 4 has the count 3. And the empty choice doesn't count?

**Interviewer:** Right, it has no greatest common divisor here.

**Me:** Then all n counts together must be 2^n − 1, because every non-empty choice has exactly one greatest common divisor, and it is between 1 and n. For Example 1: 22 + 4 + 1 + 3 + 1 = 31. I'll use this as a test later.

**Interviewer:** With the modulus too?

**Me:** Yes, if I compare the remainders. Now let me do k = 2 by hand.

```text
array              5   4   4   2   3
multiples of 2         4   4   2            3 numbers, 7 choices

{4}  {4}  {4,4}                             divisor 4, not 2
{2}  {4,2}  {4,2}  {4,4,2}                  divisor 2
```

**Me:** So 7 − 3 = 4. The three choices that I have to remove are exactly those for k = 4. That looks like a plan.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 2^n choices can't be listed. n² = 4 · 10^10 is too much too. |
| x_i ≤ n | The greatest common divisor is at most n. One counter per value fits into memory. A loop over all multiples of all k has about 2.5 million steps. |
| Remainder modulo 10^9 + 7 | I calculate with remainders all the time. Subtracting needs care. |
| Time limit 1 s | About 10^8 simple steps as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal numbers at different positions are different | c numbers have 2^c choices, no matter whether some are equal. |
| The empty choice does not count | It is 2^c − 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A count of 0 is printed as 0 | In Example 2 this happens for k = 5. |
| All n answers are printed in one line, separated by spaces | The example shows it. |

### Edge cases I will keep in mind

- n = 1.
- All numbers equal and larger than 1: only one count is not 0.
- All numbers equal to 1.
- A k without any multiple in the array.
- A difference of remainders that becomes negative.

## 4. Think out loud: from first idea to best solution

> "Listing choices is hopeless for large n, but it's a good checker. Then I can ask what I really need to know about a choice. That's only its greatest common divisor. And finally I can fix the divisor first, and count the choices that belong to it."

### Approach 1: List all subsets (too slow)

#### What I say out loud

> "Each choice is a subset of the positions. I number them from 1 to 2^n − 1. Bit i of the number says whether position i is taken. For each subset I compute the gcd and count it."

#### Intuition

The binary form of a number is a list of yes and no ([[a9-subsets|Subsets]] shows this). For Example 1, the number 13 is 01101 in binary. Read from the right, this means: take the positions 0, 2 and 3, so 5, 4 and 2. Their **gcd**, the greatest common divisor, is 1.

Euclid's algorithm computes the gcd of two numbers: replace (a, b) by (b, a mod b) until b is 0. For more numbers, take them one after another: gcd(5, 4, 2) = gcd(gcd(5, 4), 2). Starting with 0 is right, because gcd(0, v) = v.

#### Algorithm

1. For subset = 1 to 2^n − 1: compute the gcd g of the numbers whose bit is 1.
2. Add 1 to `answer[g]`.
3. Print `answer[1]` to `answer[n]`.

#### Why it is correct

Each non-empty choice of positions belongs to exactly one number from 1 to 2^n − 1. Each one is counted once, at its own gcd.

#### Dry run

Example 1, positions 0 to 4 with the values 5, 4, 4, 2, 3. The 31 subsets, grouped by their gcd as the program found them:

| gcd | Subsets with this gcd | Count |
|---|---|---|
| 5 | 1: {5} | 1 |
| 4 | 2: {4}, 4: {4}, 6: {4, 4} | 3 |
| 3 | 16: {3} | 1 |
| 2 | 8: {2}, 10: {4, 2}, 12: {4, 2}, 14: {4, 4, 2} | 4 |
| 1 | the other 22, for example 3: {5, 4} and 24: {2, 3} | 22 |

#### Java code

```java title="Approach 1: list all subsets (only for small arrays)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        long[] answer = everySubset(x, n);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k] % MOD).append(' ');
        System.out.println(out);
    }

    /** answer[g] = non-empty subsets with gcd g. */
    static long[] everySubset(int[] x, int n) {
        long[] answer = new long[n + 1];
        for (long subset = 1; subset < 1L << n; subset++) {     // bit i says whether x[i] is taken
            int g = 0;
            for (int i = 0; i < n; i++) {
                if ((subset >> i & 1) == 1) g = gcd(g, x[i]);
            }
            answer[g]++;
        }
        return answer;
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);                  // gcd(0, v) = v
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · n · log n)** in the worst case: 2^n − 1 subsets, up to n numbers in each, and O(log n) remainders per gcd. For n = 20 these are about a million subsets. For n = 40 it is already about 10^12.

#### Space complexity

**O(n)** for the answers and the array.

#### The bridge to the next approach

> "Many subsets are the same for me. If a new number arrives, a subset with gcd 6 behaves like any other subset with gcd 6. So I don't need the subsets, only how many there are for each gcd. There are at most n different values."

### Approach 2: One counter per gcd, number by number (too slow)

#### What I say out loud

> "`ways[g]` is the number of non-empty subsets of the numbers so far whose gcd is g. A new number x can stay out, stand alone, or join any subset. If it joins a subset with gcd g, the new gcd is gcd(g, x)."

#### Intuition

This is **dynamic programming**: keep a small table that knows enough about everything before, and update it with each new number.

```text
table before x = 2:   gcd 1: 3    gcd 4: 3    gcd 5: 1

   without x          gcd 1: 3    gcd 4: 3    gcd 5: 1
   x joins            gcd 1 -> 1: +3    gcd 4 -> 2: +3    gcd 5 -> 1: +1
   x alone            gcd 2: +1

table after:          gcd 1: 7    gcd 2: 4    gcd 4: 3    gcd 5: 1
```

Notice that the sum goes from 7 to 15. Each new number doubles the number of subsets and adds one.

#### Algorithm

1. Start with an empty table.
2. For each number x, make a copy of the table. This is the part "without x".
3. Add 1 at x.
4. For each g with `ways[g]` > 0, add `ways[g]` at gcd(g, x) in the copy.
5. The copy is the new table. After the last number, print it.

#### Why it is correct

**Invariant:** after i numbers, `ways[g]` is the number of non-empty subsets of the first i positions with gcd g, modulo 10^9 + 7. A subset of the first i + 1 positions either doesn't contain the new one, or contains only the new one, or consists of the new one and an old non-empty subset. The three cases exclude each other, and each is counted once.

The copy matters: reading and writing the same table could use the new number twice.

#### Dry run

Example 1.

| New number x | `ways[1]` | `ways[2]` | `ways[3]` | `ways[4]` | `ways[5]` | Why |
|---|---|---|---|---|---|---|
| 5 | 0 | 0 | 0 | 0 | 1 | 5 alone |
| 4 | 1 | 0 | 0 | 1 | 1 | 4 alone; 4 with 5 gives 1 |
| 4 | 3 | 0 | 0 | 3 | 1 | alone or with the first 4 gives 4; two new subsets with gcd 1 |
| 2 | 7 | 4 | 0 | 3 | 1 | the picture above |
| 3 | 22 | 4 | 1 | 3 | 1 | 3 with anything here gives 1: 7 + 15 = 22 |

#### Java code

```java title="Approach 2: one counter per gcd (only for small arrays)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] ways = new int[n + 1];                        // ways[g] = non-empty subsets so far with gcd g
        for (int i = 0; i < n; i++) ways = join(ways, read(in));

        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(ways[k]).append(' ');
        System.out.println(out);
    }

    /** The new table after the number x has arrived. */
    static int[] join(int[] ways, int x) {
        int[] next = ways.clone();                          // subsets without x
        next[x] = (next[x] + 1) % MOD;                      // x alone
        for (int g = 1; g < ways.length; g++) {
            if (ways[g] == 0) continue;
            int h = gcd(g, x);
            next[h] = (next[h] + ways[g]) % MOD;            // x joins a subset with gcd g
        }
        return next;
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² · log n)** in the worst case. For each of the n numbers, the program looks at n places of the table and computes up to n gcds. For the array 1, 2, …, 2000 I counted 1,999,000 gcds, so n(n − 1)/2. For n = 200,000 this would be 2 · 10^10 gcds.

#### Space complexity

**O(n)**: the table and its copy.

#### The bridge to the next approach

> "The table is small, but I update all of it for each number. The order of the numbers doesn't matter for the answer, so handling them one by one is wasted work. Let me fix the divisor k instead. Then I need no single subset: the multiples of k are c numbers, and they have 2^c − 1 non-empty subsets. In all of them, k is a common divisor. Now I have to get from 'common divisor' to 'greatest common divisor'."

### Approach 3: Count multiples, from large k to small k (recommended)

#### What I say out loud

> "If all chosen numbers are multiples of k, their gcd is k, 2k, 3k or another multiple of k. I count all these subsets with 2^c − 1. Then I subtract the answers for 2k, 3k and so on. They are known already if I go from the largest k to the smallest."

#### Intuition

Let c be the number of entries that are multiples of k. A subset has k as a common divisor exactly if all its elements are among these c entries.

```text
Example 2:  6 6 4 3 2 1

k = 2:  multiples 6, 6, 4, 2          2^4 - 1 = 15 subsets

   sorted by their gcd:
     gcd 6   3 subsets      known: answer[6]
     gcd 4   1 subset       known: answer[4]
     gcd 2   the rest       15 - 3 - 1 = 11
```

This is the same idea as Approach 2 of [[cses-counting-coprime-pairs|Counting Coprime Pairs]]. There, c numbers have c(c − 1)/2 pairs. Here they have 2^c − 1 subsets.

```mermaid title="Which answers are subtracted for which k, for n = 6"
flowchart TD
    K6["k = 6"] --> K3["k = 3"]
    K6 --> K2["k = 2"]
    K4["k = 4"] --> K2
    K6 --> K1["k = 1"]
    K5["k = 5"] --> K1
    K4 --> K1
    K3 --> K1
    K2 --> K1
```

An arrow from 6 to 3 means: the answer for 6 is needed for the answer for 3. Notice that all arrows go from a larger k to a smaller one. So the order n, n − 1, …, 1 always works.

**Remainders and minus.** The real count is never negative. But I only store remainders, and there the order can turn around. Here is a small case: 29 times the number 30, and once the number 15.

```text
k = 30:  2^29 - 1 = 536870911
k = 15:  2^30 - 1 = 1073741823, its remainder is 73741816
         73741816 - 536870911 = -463129095      negative!
         -463129095 + 1000000007 = 536870912    right
```

In Java, `%` keeps the minus sign, so I add the modulus before the last `%`.

#### Algorithm

1. Let `count[v]` be the number of entries with value v.
2. Compute `power[c]` = 2^c modulo 10^9 + 7 for c = 0 to n, by doubling.
3. For k = n down to 1:
   - `multiples` = `count[k]` + `count[2k]` + `count[3k]` + …
   - `larger` = `answer[2k]` + `answer[3k]` + …
   - `answer[k]` = `power[multiples]` − 1 − `larger`, as a remainder between 0 and 10^9 + 6
4. Print all answers.

#### Why it is correct

**Invariant:** when the loop has finished k, `answer[m]` is right for every m ≥ k.

- A non-empty subset has the common divisor k exactly if it consists of multiples of k. There are 2^c − 1 of them.
- Every common divisor divides the greatest one. So the gcd of such a subset is a multiple of k: k, 2k, 3k, …, at most n.
- Each subset has one gcd. So the 2^c − 1 subsets split into groups, one for each multiple of k. The groups for 2k, 3k, … are known. What's left is the group for k.

**The remainder is right.** `power[multiples] - 1` is at least 0, because a power of two is never a multiple of the odd prime 10^9 + 7. `larger % MOD` is at most 10^9 + 6. So the difference is larger than −(10^9 + 7), and adding the modulus once is enough.

**No overflow.** `larger` adds up fewer than 200,000 remainders, each below about 10^9. That is below 2 · 10^14 and fits into `long`.

**The 30-second version to say to the interviewer:**

> "For a fixed k, I count the entries that are multiples of k. If there are c, then 2^c − 1 subsets have k as a common divisor. Their greatest common divisor is k or a larger multiple of k. I go from large k to small k, so the answers for the larger multiples are known, and I subtract them. What's left has the gcd k exactly. Walking over all multiples of all k is a harmonic sum, n log n. And I add the modulus after subtracting, because remainders can turn negative."

#### Dry run

Example 1.

| k | Entries that are multiples of k | 2^c − 1 | `larger` | `answer[k]` |
|---|---|---|---|---|
| 5 | 5 → c = 1 | 1 | 0 | 1 |
| 4 | 4, 4 → c = 2 | 3 | 0 | 3 |
| 3 | 3 → c = 1 | 1 | 0 | 1 |
| 2 | 4, 4, 2 → c = 3 | 7 | 3 | 4 |
| 1 | all → c = 5 | 31 | 4 + 1 + 3 + 1 = 9 | 22 |

Example 2:

| k | Entries that are multiples of k | 2^c − 1 | `larger` | `answer[k]` |
|---|---|---|---|---|
| 6 | 6, 6 → c = 2 | 3 | 0 | 3 |
| 5 | none → c = 0 | 0 | 0 | 0 |
| 4 | 4 → c = 1 | 1 | 0 | 1 |
| 3 | 6, 6, 3 → c = 3 | 7 | 3 | 4 |
| 2 | 6, 6, 4, 2 → c = 4 | 15 | 1 + 3 = 4 | 11 |
| 1 | all → c = 6 | 63 | 11 + 4 + 1 + 0 + 3 = 19 | 44 |

#### Java code

```java title="Approach 3: count multiples, from large k to small k (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] count = new int[n + 1];                       // count[v] = how often v is in the array
        for (int i = 0; i < n; i++) count[read(in)]++;

        long[] power = new long[n + 1];                     // power[c] = 2^c modulo MOD
        power[0] = 1;
        for (int c = 1; c <= n; c++) power[c] = power[c - 1] * 2 % MOD;

        long[] answer = new long[n + 1];                    // answer[k] = subsets with gcd exactly k
        for (int k = n; k >= 1; k--) {
            int multiples = 0;
            long larger = 0;
            for (int m = k; m <= n; m += k) {
                multiples += count[m];
                larger += answer[m];                        // answer[k] itself is still 0 here
            }
            answer[k] = (power[multiples] - 1 - larger % MOD + MOD) % MOD;
        }

        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

All answers go into one `StringBuilder`, because printing 200,000 numbers one by one is slow.

#### Time complexity

**O(n log n).** The inner loop has n/k steps, rounded down. The sum n/1 + n/2 + n/3 + … + n/n is about n · ln n, a **harmonic sum** ([[cses-common-divisors|Common Divisors]] explains it). For n = 200,000 there are exactly 2,472,113 steps. By the rough rule of 10^8 simple steps per second, that is a few hundredths of a second.

#### Space complexity

**O(n)**: `count`, `power` and `answer`, about 4 MB for n = 200,000.

#### The bridge to the next approach

> "This is what I'd hand in. For my own interest: each k collects from all its multiples, one by one. Take k = 1 and k = 2. The number 12 is added to the count of 1 directly, although it is already part of the count of 2. If I handle one prime after the other, these partial sums can be reused."

### Alternative: One prime at a time

#### What I say out loud

> "I want the sum over all multiples of k. First I add along the factor 2: each i takes over the value of 2i. Then along the factor 3, then 5, and so on. After all primes, each place has the sum over all its multiples. The way back is the same with minus, in the opposite direction."

#### Intuition

Every multiple of k is k times some primes. So I can reach it in steps, one prime at a time.

```text
Example 2, number of entries that are multiples of k

k                    1    2    3    4    5    6
start (the counts)   1    1    1    1    0    2
after prime 2        3    2    3    1    0    2      3 took over the 6
after prime 3        6    4    3    1    0    2      1 took over the 3
after prime 5        6    4    3    1    0    2
```

Look at k = 1 in the last step: it adds the value of 3, which already contains the sixes. The value of 1 contains the 2 and the 4 at this moment, but not the 6. So nothing is counted twice.

Going back removes the larger multiples again. That turns "all multiples of k" into "exactly k".

#### Algorithm

1. Let `f[v]` be the count of the value v. Find the primes with a sieve.
2. For each prime p, and for i from n/p **down** to 1: `f[i] += f[i * p]`.
3. Replace each `f[k]` by 2^`f[k]` − 1.
4. For each prime p, and for i from 1 **up** to n/p: `f[i] -= f[i * p]`, modulo 10^9 + 7.
5. Print `f[1]` to `f[n]`.

#### Why it is correct

**Up.** **Invariant:** after the primes up to p, `f[k]` is the sum of the counts of all k · m, where m has only prime factors up to p. For the next prime q, the new sum needs m with any number of factors q: k · m, k · q · m, k · q² · m, and so on. Going down, `f[k * q]` has already been updated when k is reached. So it contains all terms with at least one factor q, and the old `f[k]` contains those without.

**Down.** Step 4 undoes one update of the same kind. If g(i) = h(i) + g(i · p) for all i, then h(i) = g(i) − g(i · p). The value `f[i * p]` must be the one from before the change, so i goes up: i is changed before i · p. After all primes, the function whose sum over multiples is 2^c − 1 is left. By Approach 3, this is the number of subsets with gcd exactly k. The order of the primes doesn't matter, since the steps for different primes don't disturb each other.

#### Dry run

Example 2, second half. The first half is the picture above.

| Step | k = 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| 2^f − 1 | 63 | 15 | 7 | 1 | 0 | 3 |
| back along 2 | 63 − 15 = 48 | 15 − 1 = 14 | 7 − 3 = 4 | 1 | 0 | 3 |
| back along 3 | 48 − 4 = 44 | 14 − 3 = 11 | 4 | 1 | 0 | 3 |
| back along 5 | 44 − 0 = 44 | 11 | 4 | 1 | 0 | 3 |

#### Java code

```java title="Alternative: one prime at a time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] f = new int[n + 1];                           // first: how often each value is in the array
        for (int i = 0; i < n; i++) f[read(in)]++;

        boolean[] crossed = new boolean[n + 1];             // the sieve of the primes up to n
        for (int p = 2; p <= n; p++) {
            if (crossed[p]) continue;
            for (int m = 2 * p; m <= n; m += p) crossed[m] = true;
            for (int i = n / p; i >= 1; i--) f[i] += f[i * p];
        }                                                   // now f[k] = how many numbers are multiples of k

        int[] power = new int[n + 1];
        power[0] = 1;
        for (int c = 1; c <= n; c++) power[c] = power[c - 1] * 2 % MOD;
        for (int k = 1; k <= n; k++) f[k] = (power[f[k]] - 1 + MOD) % MOD;
                                                            // now f[k] = subsets of these multiples
        for (int p = 2; p <= n; p++) {
            if (crossed[p]) continue;
            for (int i = 1; i <= n / p; i++) {
                f[i] -= f[i * p];
                if (f[i] < 0) f[i] += MOD;
            }
        }                                                   // now f[k] = subsets with gcd exactly k

        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(f[k]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log log n).** For a prime p, each of the two passes has n/p steps. The sum of n/p over all primes grows like n · log log n, which is known from the sieve. For n = 200,000 one pass over all primes has 544,996 steps, and the sieve crosses out 527,012 times. That is about 1.6 million steps together, against 2.5 million in Approach 3. So the gain is small.

#### Space complexity

**O(n)**: two `int` arrays and one `boolean` array, about 1.8 MB.

## 5. Comparison table

n = length of the array, and also the largest possible value. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all subsets | O(2^n · n · log n) | O(2^n · n · log n) | O(n) |
| 2. One counter per gcd | O(n² · log n) | O(n² · log n) | O(n) |
| 3. Count multiples, large to small | O(n log n) | O(n log n) | O(n) |
| Alternative: one prime at a time | O(n log log n) | O(n log log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all subsets | The definition as code | Only for about 20 numbers | As a checker for small inputs |
| 2. One counter per gcd | Works while numbers arrive; no limit on the values if the table is a hash map | n² steps here | Few numbers, or few different gcds |
| 3. Count multiples, large to small | One double loop, easy to prove | Needs values up to about 10^6 or 10^7 | The answer in an interview |
| Alternative: one prime at a time | Fewest steps, computes in place | Directions of the loops are easy to mix up | Very large n, or if you know the technique well |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Do k = 2 of the example by hand: 7 subsets, minus the 3 of k = 4. The rest follows from this picture.

**Is it optimal?** Any correct program must read essentially all n numbers and print n answers, so Ω(n) is a lower bound. Approach 3 is a factor of about 12 above it, and the alternative is a little closer. For n = 200,000 the reading and printing will take a large part of the time anyway.

**When another one is better in practice:** if the values are large, such as 10^18, but there are only a few numbers, take Approach 2 with a hash map from gcd to count. The gcds of subsets are then divisors of the numbers, and there are often few of them.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "The values are at most n, so `count` has n + 1 places."

> "I compute all powers of two first, by doubling. Then each k needs only one lookup."

> "The loop over k goes down. I write the inner loop from m = k on. `answer[k]` is still 0 at this moment, so adding it to `larger` does no harm."

> "`larger` is a `long`, and I reduce it only once, after the loop."

> "Now the subtraction: power minus 1 minus larger. This can be negative, so I add the modulus before the last remainder."

### Testing out loud

**A normal case, Example 1:** 1, 3, 1 for k = 5, 4, 3. Then 7 − 3 = 4 for k = 2, and 31 − 9 = 22 for k = 1. It prints `22 4 1 3 1`. Correct.

**n = 1 with the number 1:** `power[1]` − 1 = 1. It prints `1`. Correct.

**All equal and larger than 1, `2 2 2`:** k = 3 has no multiples: 1 − 1 = 0. k = 2 has three: 7. k = 1 has three multiples too, and 7 − 7 = 0. It prints `0 7 0`. Correct.

**Only ones, `1 1 1`:** k = 3 and k = 2 have no multiples, k = 1 gives 7. It prints `7 0 0`. Correct.

**A k without multiples, Example 2:** for k = 5, `power[0]` − 1 is 0. The count is `0`. Correct.

**A negative difference, 29 times 30 and once 15:** for k = 15 the difference is −463129095, and the program prints 536870912 at this place. I can check it: a subset with gcd 15 must contain the 15, and the other 29 numbers are free. That's 2^29 = 536870912. Correct.

**A test for all inputs:** the sum of all answers must have the same remainder as 2^n − 1.

**Official tests:** the site stores three CSES tests for this problem, with n = 5, 10 and 1,000. Approaches 2 and 3 and the alternative pass all three. Approach 1 passes the first two; it can't finish n = 1,000. For n = 200,000 I used arrays whose answer is known, and the test with the sum.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Positions, no empty choice, sum 2^n − 1 |
| All subsets | 3 min | Bits, 2^n |
| Counter per gcd | 6 min | What must be known about a subset |
| Fix the divisor | 9 min | 2^c − 1, subtract larger multiples, the order |
| Code | 7 min | Powers, double loop, minus with remainders |
| Test | 6 min | Example 1, equal numbers, the sum |
| Challenges and follow-ups | 8 min | Harmonic sum, large values |
| Reserve | 2 min | |

**Where the time should go:** into the change of view, from "go through subsets" to "go through divisors".

**If you get stuck:**

1. Take one small k and write down all subsets of its multiples. Mark those with a larger gcd.
2. If the counting by divisors doesn't come, present Approach 2. It is correct, and the invariant shows that you can count without listing.
3. If a printed number is negative, look at the subtraction first.

## 9. Interviewer challenges

### About the idea

#### Why can't a subset be subtracted twice, for example for 2k and for 4k?

**What they are testing:** whether you distinguish "divisor" from "greatest divisor".

**How to reason:** what exactly does `answer[2k]` contain?

**What I say:** "`answer[2k]` contains only subsets whose gcd is exactly 2k. A subset with gcd 4k is in `answer[4k]` and nowhere else. So the groups that I subtract have no subset in common. If I subtracted 2^c − 1 for 2k and for 4k, then I would subtract some subsets twice."

**Nuance:** with those counts, you'd need a repair with signs. That is inclusion-exclusion with the Möbius function, as on the page [[cses-counting-coprime-pairs|Counting Coprime Pairs]].

#### What do you do if I ask only for k = 1?

**What they are testing:** whether you see which part of the work is needed.

**How to reason:** `answer[1]` needs all other answers in this method. Is there a direct way?

**What I say:** "I can multiply each 2^c − 1 by the Möbius weight of its divisor: +1, −1 or 0. The weights are chosen so that only subsets with gcd 1 survive. That's one sum over all d, without a second array of answers. The time is still n log n, because I need the number of multiples for each d."

**Nuance:** for a fixed k, the same works with the multiples of k only, so with about n/k values of d.

### About the calculation

#### You take remainders and subtract. How can you be sure that the result is right?

**What they are testing:** whether calculating modulo p is more than a habit for you.

**How to reason:** adding, subtracting and multiplying work with remainders. Comparing sizes doesn't.

**What I say:** "The true count is a whole number: 2^c − 1 minus some other whole numbers. Remainders can be added and subtracted before or after reducing, the final remainder is the same. Only the representation can be off by one modulus. That's why I add 10^9 + 7 before the last `%`. The result is between 0 and 10^9 + 6."

**Nuance:** what I can't do with remainders is to say which of two counts is larger. In the example with 30 and 15, the remainder for the larger count is the smaller number.

#### Is there a faster way than the double loop?

**What they are testing:** whether you know the cost of your own code before you optimise.

**How to reason:** count the steps, then compare with reading and printing.

**What I say:** "The double loop has 2.47 million steps for n = 200,000. If I add along one prime after the other, I get about 1.6 million. In theory it's n log log n instead of n log n. Here I'd keep the double loop, because it's easier to read, and the input alone has 200,000 numbers to parse."

**Nuance:** the technique with primes is worth knowing for n around 10^7, where the double loop also suffers from jumping through memory.

## 10. Follow-up questions the interviewer might ask

**"Count subsets of exactly s elements for each gcd."**
Replace 2^c − 1 by the number of ways to choose s from c, computed with factorials ([[cses-binomial-coefficients|Binomial Coefficients]]). O(n log n) time, O(n) space. For s = 2 and k = 1 you get the coprime pairs.

**"Equal choices of values should count only once."**
Then each value counts once, no matter how often it occurs. Set `count[v]` to 1 if v occurs. The rest stays the same. O(n log n) time, O(n) space.

**"Return the sum of the gcds of all subsets."**
Add up k · `answer[k]` modulo 10^9 + 7. O(n log n) time, O(n) space.

**"The values go up to 10^18, with n up to 50."**
Use Approach 2 with a hash map from gcd to count. O(n · D · log V) expected time, where D is the largest number of different gcds that occur. In the worst case D can be large, so I'd ask about the values.

**"Count by the least common multiple instead."**
Turn everything around: a subset has an lcm that divides k exactly if all its elements divide k. Count the divisors of k in the array, take 2^c − 1, and subtract the answers for the smaller divisors of k, from small k to large k. This works for all k up to a limit M in O(M log M) time and O(M) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Not subtracting the larger multiples.** Example 1 gives `31 7 1 3 1` instead of `22 4 1 3 1` (verified). These are the subsets in which k is any common divisor.
- **Going from small k to large k.** Then the values to be subtracted are still 0, and the output is the same wrong line (verified).
- **Counting values instead of positions.** If each value counts once, Example 1 gives `10 2 1 1 1` (verified).
- **Forgetting that the empty set must go.** Without the −1, Example 1 gives `20 4 2 4 2` (verified). The error also spreads through the subtractions.

### Implementation mistakes

> [!MISTAKE] Printing a negative remainder
> Without adding the modulus, both examples still look right, because the numbers are small. With 29 times the number 30 and once the 15, the program prints `-463129095` for k = 15 instead of 536870912 (verified).

- **`(1 << multiples) - 1` instead of a table of powers.** For 40 times the number 40, the last answer is `255` (verified). An `int` shift uses only the last five bits of the distance, so `1 << 40` is `1 << 8`.
- **In Approach 2: no copy of the table.** Example 1 gives `44 8 2 6 2` (verified), because new subsets are used again with the same number.
- **In the alternative: the wrong direction on the way back.** Example 1 gives 25 instead of 22 for k = 1 (verified).
- **In the alternative: the wrong direction on the way up.** Example 1 gives `1000000005` for k = 1 (verified). The counts are too small, because a 4 is not passed on from 2 to 1 any more.

## 12. Pattern recognition

**The pattern:** "exactly k" is hard, "divisible by k" is easy. Count for each k everything that is divisible, then subtract the exact answers of the larger multiples.

**Signals in the problem statement:**

- A gcd of many objects, and an answer for each k.
- The values are at most n or 10^6, so loops over multiples are possible.
- Subsets are counted, and a formula such as 2^c − 1 is known for a free choice.
- A modulus for the output.

**Related problems in this list:**

- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: pairs instead of subsets, and the same subtraction explained with weights.
- [[cses-common-divisors|Common Divisors]]: the loop over multiples and its cost.
- [[cses-prime-multiples|Prime Multiples]]: inclusion-exclusion with given primes.
- [[cses-sos-bit-problem|SOS Bit Problem]]: the same idea as the alternative, with bits instead of primes.
- [[cses-counting-lcm-arrays|Counting LCM Arrays]]: the other side, least common multiples, split by primes.

**Takeaway:** fix the divisor first. Then a question about 2^n subsets becomes a question about how many numbers are multiples of k.

## 13. 60-second revision card

**Key insight:** if c entries are multiples of k, then 2^c − 1 subsets have the common divisor k. Those with a larger gcd are the answers for 2k, 3k, ….

**Invariant:** after the step for k, `answer[m]` is exact for all m ≥ k.

**Complexity:** O(n log n) time (2,472,113 steps for n = 200,000), O(n) space.

**Code skeleton:**

```java title="GCD Subsets by counting multiples"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), mod = 1_000_000_007;
        int[] count = new int[n + 1];
        for (int i = 0; i < n; i++) count[read(in)]++;
        long[] power = new long[n + 1], answer = new long[n + 1];
        power[0] = 1;
        for (int c = 1; c <= n; c++) power[c] = power[c - 1] * 2 % mod;
        for (int k = n; k >= 1; k--) {
            int c = 0;
            long larger = 0;
            for (int m = k; m <= n; m += k) {
                c += count[m];
                larger += answer[m];
            }
            answer[k] = (power[c] - 1 - larger % mod + mod) % mod;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- k goes from n down to 1.
- Minus 1 for the empty set.
- Add the modulus after subtracting.
- Powers of two from a table, not with a shift.

**What to say in one breath:** "For each k, I count the c entries that are multiples of k. They have 2^c − 1 non-empty subsets, and each of them has the gcd k, 2k, 3k and so on. I go from large k to small k and subtract the known answers. What's left has the gcd k exactly. All loops together are a harmonic sum, n log n. After the subtraction I add the modulus, so that no remainder is negative."
