---
problemId: cses-counting-lcm-arrays
title: Counting LCM Arrays
source: cses
sourceUrl: https://cses.fi/problemset/task/3169
difficulty: hard
patterns: [additional, number-theory, counting, dp, matrix-exponentiation]
relatedLessons: [a11-1d-dp, a11-state-machine-dp, a13-powers-of-two, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get two numbers n and k. Count the arrays of n positive integers in which every two neighbours have the **least common multiple** k. The least common multiple of two numbers, short **lcm**, is the smallest positive number that both of them divide. The count can be huge, so print it modulo 10^9 + 7, which means its remainder after a division by 10^9 + 7. There are up to 1,000 such questions.

**Example 1** (the CSES example)

```text
Input        Output
3
3 4          11
4 6          64
1337 42      602746233
```

For n = 3 and k = 4, the eleven arrays are `1 4 1`, `1 4 2`, `1 4 4`, `2 4 1`, `2 4 2`, `2 4 4`, `4 1 4`, `4 2 4`, `4 4 1`, `4 4 2` and `4 4 4`. The array `2 2 4` is not one of them, because the lcm of 2 and 2 is 2.

**Example 2** (an extra example)

```text
Input        Output
4
3 12         55
2 7          3
5 2          13
6 4          85
```

For n = 2 and k = 7, the three arrays are `1 7`, `7 1` and `7 7`.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000, where t is the number of questions.
- 2 ≤ n ≤ 10^9.
- 1 ≤ k ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This problem has two separate difficulties, one in k and one in n. You can look at them one after the other.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write a program that builds all arrays for small n and k. You need it as a checker.
3. Find the counts for k = 2, k = 3 and k = 6 with n = 4. What do you notice?
4. Then take k = 4 or k = 8. What must be true for every two neighbours?
5. Only at the end think about n = 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Write each number as a product of primes. For the lcm, take the larger exponent of each prime. What the prime 2 does in the array has no influence on what the prime 3 does. So what can you do with the counts for the single primes?

> [!HINT] Hint 2: the kind of tool you need
> For one prime with the exponent e in k, you need arrays of exponents from 0 to e in which every two neighbours contain an e. Build them from left to right. You only need to know whether the last exponent is e or smaller. These are two counters, and each step changes them in the same way. For n = 10^9 you need to apply the same step very often. Think of powers.

> [!HINT] Hint 3: almost the whole plan
> Factorise k. For each prime with exponent e, start with full = 1 and low = e. One more place gives full' = full + low and low' = e · full. Write this step as a 2 × 2 matrix and apply its power n − 1 by repeated squaring. The count for this prime is full + low. Multiply the counts of all primes modulo 10^9 + 7. Don't forget a large prime that is left at the end of the factorisation.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 11, 64 and 602746233
- [ ] k = 1 gives 1 for every n
- [ ] n = 2 and k = 4 give 5
- [ ] I can say why the counts of different primes are multiplied
- [ ] I can say how many steps n = 10^9 needs

## 3. Interview script: understand the problem (≈5 min)

**Me:** Only neighbours matter? The first and the third number may have any lcm?

**Interviewer:** Yes. In `1 4 1`, the lcm of the two ones is 1, and that's fine.

**Me:** Then every number must divide k, because it divides an lcm that is equal to k. So the numbers are not unlimited, although the statement only says "positive". For k = 4 they are 1, 2 and 4. Let me see which neighbours are allowed.

```text
lcm     1   2   4
  1     1   2   4
  2     2   2   4
  4     4   4   4        allowed: every pair that contains the 4
```

**Me:** For k = 4, one of two neighbours must be a 4. Is that always so, one of them must be k itself?

**Interviewer:** Try k = 6.

**Me:** The lcm of 2 and 3 is 6, and neither of them is 6. So no. With one prime the larger exponent wins. With two primes, one neighbour can bring the 2 and the other one the 3.

**Interviewer:** Good. What does that tell you?

**Me:** I should look at each prime alone. I also see that n goes up to 10^9 and there are 1,000 questions. So I can't even walk along one array.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^9 | A loop over the places is too slow. I need about log₂ n steps, so about 30. |
| k ≤ 10^9 | I can factorise k with divisors up to 31,622, the root of 10^9. |
| t ≤ 1000 | 1000 · 31,622 is about 32 million divisions. That's acceptable. |
| Modulus 10^9 + 7 | Products of two remainders are below about 10^18 and need `long`. |
| n ≥ 2 | There is always at least one pair of neighbours. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only neighbours are checked | When I build an array from left to right, only the last number matters. |
| The order counts: `1 7` and `7 1` are two arrays | No division by symmetries is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The questions are independent | I answer them one by one and print one line for each. |
| Large primes in k are possible | For example 999,999,937. The factorisation must handle a rest that is a prime. |

### Edge cases I will keep in mind

- k = 1: only the array of ones.
- n = 2, the shortest array.
- k is a prime, also a very large one.
- k is a high power of one prime, such as 2^29.
- k has many different primes.
- n = 10^9.

## 4. Think out loud: from first idea to best solution

> "I have two problems. The numbers can be any divisors of k, and there can be more than a thousand of them. And the array can have a billion places. I start with small inputs, and then I remove one difficulty at a time."

### Approach 1: Build every array (too slow)

#### What I say out loud

> "I choose the first number among the divisors of k. Then I try each divisor as the next number, and go on only if the lcm with the last number is k. When n numbers are placed, I have found one array."

#### Intuition

This is **backtracking**: extend a partial array step by step, and stop at once if two neighbours don't fit. The function `extend(last, left, k)` promises: "I return the number of ways to add `left` more numbers behind the number `last`." To keep the promise, it tries each next number and asks itself the same question with one number less.

```mermaid title="All arrays that start with 4, for n = 3 and k = 4"
flowchart TD
    R["4 _ _"] --> A["4 1 _"]
    R --> B["4 2 _"]
    R --> C["4 4 _"]
    A --> A4["4 1 4"]
    B --> B4["4 2 4"]
    C --> C1["4 4 1"]
    C --> C2["4 4 2"]
    C --> C4["4 4 4"]
```

Notice that `4 1 _` and `4 2 _` have only one continuation. Behind a 1 or a 2, only the 4 is possible.

#### Algorithm

1. For each divisor `first` of k, add `extend(first, n - 1, k)`.
2. `extend(last, left, k)`: if `left` is 0, return 1.
3. Otherwise, for each divisor `next` with lcm(last, next) = k, add `extend(next, left - 1, k)`.

The lcm is a / gcd(a, b) · b. The **greatest common divisor** comes from Euclid's algorithm.

#### Why it is correct

Every number of a valid array divides k, so trying the divisors is enough. Each array is reached by exactly one row of choices. The check at each step covers each pair of neighbours once.

#### Dry run

n = 3, k = 4.

| First number | Allowed second | Allowed third | Arrays |
|---|---|---|---|
| 1 | 4 | behind 4: 1, 2, 4 | 3 |
| 2 | 4 | behind 4: 1, 2, 4 | 3 |
| 4 | 1, 2, 4 | behind 1: 4; behind 2: 4; behind 4: 1, 2, 4 | 1 + 1 + 3 = 5 |

Together 11. The function was called 19 times. For n = 4 and k = 6 it was called 102 times and found 64 arrays.

#### Java code

```java title="Approach 1: build every array (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in), k = read(in);
            long arrays = 0;
            for (int first = 1; first <= k; first++) {
                if (k % first == 0) arrays += extend(first, n - 1, k);
            }
            out.append(arrays % MOD).append('\n');
        }
        System.out.print(out);
    }

    /** In how many ways can left more numbers follow the number last? */
    static long extend(int last, int left, int k) {
        if (left == 0) return 1;
        long arrays = 0;
        for (int next = 1; next <= k; next++) {
            if (k % next == 0 && lcm(last, next) == k) arrays += extend(next, left - 1, k);
        }
        return arrays;
    }

    static long lcm(int a, int b) {
        return (long) a / gcd(a, b) * b;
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

**O(A · n · k · log k)** in the worst case, where A is the number of valid arrays. Each array is built separately, with at most n calls, and each call tries the numbers up to k. A grows exponentially with n: for k = 2, it is 13 for n = 5, and each further place multiplies it by about 1.6.

#### Space complexity

**O(n)** for the calls that are waiting. The recursion is n calls deep.

#### The bridge to the next approach

> "Look at the first two rows of the dry run. Behind the 4, both times the same thing happens. The function is asked the same question again and again. What it needs to know is only the last number. So I should count the arrays per last number, and not build them."

### Approach 2: One counter per last number (too slow)

#### What I say out loud

> "`ways[i]` is the number of arrays so far that end with the i-th divisor of k. To add one place, I go through all pairs of divisors. If their lcm is k, the arrays that end with the first one can be extended by the second one."

#### Intuition

This is **dynamic programming**: the last number is all I need to know about an array, so I store only counters.

```text
k = 4            ends with 1   ends with 2   ends with 4   sum
length 1               1             1             1         3
length 2               1             1             3         5
length 3               3             3             5        11
```

An array that ends with 1 must have had a 4 before. So its counter is the old counter of 4. An array that ends with 4 can have had anything before. So its counter is the old sum. Notice that the columns for 1 and 2 are always equal. I'll come back to this.

#### Algorithm

1. Find all divisors of k by trying up to its root.
2. For length 1, each counter is 1.
3. For each further place: for all pairs (i, j) with lcm = k, add `ways[i]` to `next[j]`. Reduce modulo 10^9 + 7.
4. The answer is the sum of all counters.

#### Why it is correct

**Invariant:** `ways[i]` is the number of valid arrays of the current length that end with `divisor[i]`. A valid array of length + 1 is a valid array of the current length and one more number that fits to the last one. The step counts each of these combinations once.

#### Dry run

n = 4, k = 6. The program finds the divisors in the order 1, 6, 2, 3.

| Length | Ends with 1 | Ends with 6 | Ends with 2 | Ends with 3 | Sum |
|---|---|---|---|---|---|
| 1 | 1 | 1 | 1 | 1 | 4 |
| 2 | 1 | 4 | 2 | 2 | 9 |
| 3 | 4 | 9 | 6 | 6 | 25 |
| 4 | 9 | 25 | 15 | 15 | 64 |

A 2 can stand behind a 3 or a 6: 2 + 4 = 6 for length 3.

#### Java code

```java title="Approach 2: one counter per last number (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in), k = read(in);
            out.append(table(n, k)).append('\n');
        }
        System.out.print(out);
    }

    static long table(int n, int k) {
        int[] divisor = divisors(k);
        int size = divisor.length;
        long[] ways = new long[size];                       // ways[i] = arrays so far that end with divisor[i]
        java.util.Arrays.fill(ways, 1);
        for (int length = 2; length <= n; length++) {
            long[] next = new long[size];
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) {
                    if (lcm(divisor[i], divisor[j]) == k) next[j] += ways[i];
                }
            }
            for (int j = 0; j < size; j++) next[j] %= MOD;
            ways = next;
        }
        long sum = 0;
        for (long w : ways) sum += w;
        return sum % MOD;
    }

    static int[] divisors(int k) {
        int[] found = new int[1344];                        // no number up to 10^9 has more divisors
        int size = 0;
        for (int d = 1; (long) d * d <= k; d++) {
            if (k % d != 0) continue;
            found[size++] = d;
            if (d != k / d) found[size++] = k / d;
        }
        return java.util.Arrays.copyOf(found, size);
    }

    static long lcm(int a, int b) {
        return (long) a / gcd(a, b) * b;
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

**O(√k + n · D² · log k)** per question, where D is the number of divisors of k. The largest D for k up to 10^9 is 1,344 (a known value, reached by 735,134,400). Then one single place needs 1.8 million pairs. And n can be 10^9.

#### Space complexity

**O(D)** for the counters.

#### The bridge to the next approach

> "Look at the sums for k = 6: 4, 9, 25, 64. These are the squares of 2, 3, 5 and 8. And 6 has two primes. So the primes 2 and 3 seem to count separately, and the counts are multiplied. If that's true, I only need the case of one prime. There, the table for k = 4 has shown that all numbers smaller than 4 behave in the same way."

### Approach 3: Each prime alone, with two counters (too slow)

#### What I say out loud

> "In the lcm, each prime gets the larger one of the two exponents. So the condition splits into one condition per prime. For a prime with exponent e in k, one of two neighbours must have the full exponent e. I count the arrays of exponents with two counters: the last one is full, or it is lower. Then I multiply the counts of all primes."

#### Intuition

**Splitting by primes.** Take k = 12 = 2² · 3 and the array 4, 6, 4.

```text
array                 4      6      4
exponent of 2         2      1      2      each pair contains a 2
exponent of 3         0      1      0      each pair contains a 1
```

The two lines have nothing to do with each other. If I take any correct line for the prime 2 and any correct line for the prime 3, I get a correct array. So the number of arrays is the product: 11 lines for the prime 2 and 5 lines for the prime 3 give 55 arrays.

**Two kinds of exponents.** For one prime, the exponents go from 0 to e. I call e **full** and the values 0 to e − 1 **low**. There are e low values, and they all behave in the same way: the neighbour of a low one must be full.

```mermaid title="Adding one place to an exponent line: the numbers say how many choices there are"
flowchart LR
    F["full: last exponent is e"] -- "1 way: e again" --> F
    F -- "e ways: any of 0 to e − 1" --> L["low: last exponent is below e"]
    L -- "1 way: must be e" --> F
```

Notice that no arrow goes from low to low. That is the whole condition.

#### Algorithm

1. Factorise k: try p = 2, 3, 4, … while p · p ≤ the rest. Divide p out as often as possible and count e. If the rest is above 1 at the end, it is one more prime with e = 1.
2. For each prime, start with length 1: `full = 1`, `low = e`.
3. For each further place: `full' = full + low` and `low' = full · e`.
4. The count of this prime is `full + low`.
5. Multiply the counts of all primes modulo 10^9 + 7.

#### Why it is correct

**The split.** Every number in a valid array divides k, so it contains only primes of k, with exponents from 0 to e. A number is fixed by its exponents. So an array of numbers is the same as one line of exponents for each prime. The lcm of two numbers has, for each prime, the larger of the two exponents. It is k exactly if this maximum is e for every prime. So an array is valid exactly if each of its lines is valid. The lines can be chosen independently, and therefore the counts are multiplied.

**The two counters.** **Invariant:** `full` and `low` are the numbers of valid lines of the current length whose last exponent is e, or below e. A full exponent can follow any line, which gives `full + low`. A low exponent can follow only a full one, and there are e different low values.

**k = 1** has no primes. The product is 1, and that is the array of ones.

#### Dry run

Example 2, first question: n = 3, k = 12 = 2² · 3.

| Prime | e | Length | `full` | `low` | Sum |
|---|---|---|---|---|---|
| 2 | 2 | 1 | 1 | 2 | 3 |
| 2 | 2 | 2 | 1 + 2 = 3 | 1 · 2 = 2 | 5 |
| 2 | 2 | 3 | 3 + 2 = 5 | 3 · 2 = 6 | 11 |
| 3 | 1 | 1 | 1 | 1 | 2 |
| 3 | 1 | 2 | 1 + 1 = 2 | 1 · 1 = 1 | 3 |
| 3 | 1 | 3 | 2 + 1 = 3 | 2 · 1 = 2 | 5 |

The answer is 11 · 5 = 55. Compare the lines for e = 2 with the table for k = 4 above: `full` is the counter of the 4, and `low` is the counters of 1 and 2 together.

#### Java code

```java title="Approach 3: two counters per prime (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in), k = read(in);
            out.append(count(n, k)).append('\n');
        }
        System.out.print(out);
    }

    static long count(int n, int k) {
        long product = 1;
        int rest = k;
        for (int p = 2; p * p <= rest; p++) {               // p is at most 31,623, so p * p fits into an int
            int e = 0;
            while (rest % p == 0) {
                rest /= p;
                e++;
            }
            if (e > 0) product = product * stepByStep(n, e) % MOD;
        }
        if (rest > 1) product = product * stepByStep(n, 1) % MOD;   // one large prime is left
        return product;
    }

    /** Arrays of n exponents from 0 to e in which every two neighbours contain an e. */
    static long stepByStep(int n, int e) {
        long full = 1, low = e;                             // length 1: the last exponent is e, or one of 0..e-1
        for (int length = 2; length <= n; length++) {
            long nextFull = (full + low) % MOD;
            low = full * e % MOD;                           // a low exponent only follows a full one
            full = nextFull;
        }
        return (full + low) % MOD;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(√k + w · n)** per question, where w is the number of different primes of k. A number up to 10^9 has at most 9 different primes, since the product of the first ten is above 6 · 10^9. The factorisation tries at most 31,622 divisors. But the walk along the array has n − 1 steps per prime, up to 10^9 of them. For 1,000 questions with 9 primes each, that would be 9 · 10^12 steps, about a day at a rough 10^8 steps per second.

#### Space complexity

**O(1)** per question.

#### The bridge to the next approach

> "The part with k is solved. What's left is the loop over n. In each round it does exactly the same: it makes a new pair of counters from the old one, with fixed factors. If I can combine two rounds into one, then I can combine two double rounds into four, and so on. After 30 such doublings I have passed 10^9."

### Approach 4: The step as a matrix, with repeated squaring (recommended)

#### What I say out loud

> "One step is a small table of four factors, a 2 × 2 matrix. Doing the step twice is again such a table. So I compute the tables for 1, 2, 4, 8, … places, and apply those that add up to n − 1. That's about 30 rounds per prime."

#### Intuition

**One step as a table of factors.** Every step has the form

```text
full' = a · full + b · low            one step:   a = 1   b = 1
low'  = c · full + d · low                        c = e   d = 0
```

Such a table of four numbers is called a **matrix**.

**Two steps at once.** Put the formulas into each other. After two steps, the new `full` is again some factor times `full` plus some factor times `low`:

```text
full'' = a · full' + b · low'
       = a · (a·full + b·low)  +  b · (c·full + d·low)
       = (a·a + b·c) · full    +  (a·b + b·d) · low

new a = a·a + b·c          new b = b · (a + d)
new c = c · (a + d)        new d = d·d + b·c
```

These four lines are the square of the matrix. For e = 2 the table (1, 1, 2, 0) becomes (3, 1, 2, 2). Try it: from full = 1 and low = 2, two steps give 3 · 1 + 1 · 2 = 5 and 2 · 1 + 2 · 2 = 6. These are the values for length 3 in the table above.

**Which powers do I need?** Write n − 1 in binary. For n = 6 there are 5 steps, and 5 = 4 + 1. So I apply the table for 1 step and the table for 4 steps. The page [[nc-pow-x-n|Pow(x, n)]] shows the same idea with numbers, and [[nc-n-th-tribonacci-number|N-th Tribonacci Number]] with a matrix.

```text
n = 6, 5 steps = 101 in binary, e = 2

steps left   table for   (a, b, c, d)     used?   full   low
     5        1 step     (1, 1, 2, 0)     yes       3      2
     2        2 steps    (3, 1, 2, 2)     no        3      2
     1        4 steps    (11, 5, 10, 6)   yes      43     42
```

Notice that the pair moves only when the last bit is 1. The table is squared in every row.

#### Algorithm

1. Factorise k as in Approach 3.
2. For each prime with exponent e:
   - Set `full = 1`, `low = e` and the table to (1, 1, e, 0).
   - For `steps = n - 1`, halving each time until it is 0: if `steps` is odd, apply the table to (full, low). Then square the table.
   - The count is `full + low`.
3. Multiply the counts modulo 10^9 + 7.

#### Why it is correct

The factorisation and the two counters are the same as in Approach 3.

**Invariant of the loop:** the table describes 2^r steps in round r, and (full, low) are the counters after as many steps as the bits handled so far say. In the beginning the table is one step, and no step is done. Squaring combines two equal groups of steps, so 2^r becomes 2^(r+1). If the current bit of n − 1 is 1, these steps belong to the total, and they are applied. After the last bit, exactly n − 1 steps are done.

The order in which the groups are applied doesn't matter, because every group consists of copies of the same step.

**No overflow.** All stored values are below 10^9 + 7. A sum of two products is below 2.1 · 10^18, and `long` goes up to about 9.2 · 10^18.

**The 30-second version to say to the interviewer:**

> "Every number divides k, and in an lcm each prime takes the larger exponent. So the primes are independent, and I multiply their counts. For one prime with exponent e, one of two neighbours must have the full exponent. I count lines that end full or low. A full one can follow anything, a low one follows only a full one, in e ways. That's a fixed step, so I write it as a 2 × 2 matrix and raise it to the power n − 1 by squaring. That takes about 30 rounds."

#### Dry run

n = 6, k = 4: the picture above. The result is 43 + 42 = 85.

n = 4, k = 6 = 2 · 3, so e = 1 for both primes. There are 3 steps, 11 in binary.

| `steps` | Table (a, b, c, d) | Odd? | `full` | `low` |
|---|---|---|---|---|
| start | | | 1 | 1 |
| 3 | (1, 1, 1, 0) | yes | 1 + 1 = 2 | 1 |
| 1 | (2, 1, 1, 1) | yes | 2 · 2 + 1 · 1 = 5 | 1 · 2 + 1 · 1 = 3 |

One prime gives 5 + 3 = 8. The prime 3 is the rest of the factorisation and gives 8 as well. The answer is 64.

#### Java code

```java title="Approach 4: matrix power per prime (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in), k = read(in);
            out.append(count(n, k)).append('\n');
        }
        System.out.print(out);
    }

    static long count(int n, int k) {
        long product = 1;
        int rest = k;
        for (int p = 2; p * p <= rest; p++) {               // p is at most 31,623, so p * p fits into an int
            int e = 0;
            while (rest % p == 0) {
                rest /= p;
                e++;
            }
            if (e > 0) product = product * arrays(n, e) % MOD;
        }
        if (rest > 1) product = product * arrays(n, 1) % MOD;   // one large prime is left
        return product;
    }

    /** Arrays of n exponents from 0 to e in which every two neighbours contain an e. */
    static long arrays(int n, int e) {
        long full = 1, low = e;                             // length 1
        long a = 1, b = 1, c = e, d = 0;                    // one step: full' = a*full + b*low, low' = c*full + d*low
        for (int steps = n - 1; steps > 0; steps /= 2) {
            if (steps % 2 == 1) {                           // this power of two belongs to n - 1: apply it
                long nextFull = (a * full + b * low) % MOD;
                low = (c * full + d * low) % MOD;
                full = nextFull;
            }
            long bc = b * c % MOD, trace = (a + d) % MOD;   // square the step: twice as many places at once
            a = (a * a + bc) % MOD;
            d = (d * d + bc) % MOD;
            b = b * trace % MOD;
            c = c * trace % MOD;
        }
        return (full + low) % MOD;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(√k + w · log n)** per question.

- The factorisation tries at most 31,622 divisors. For 1,000 questions with large primes that is about 32 million divisions.
- For n = 10^9, n − 1 has 30 bits. So there are 30 rounds per prime, with at most a dozen multiplications each. With at most 9 primes and 1,000 questions, that is fewer than 270,000 rounds.

So the factorisation is the larger part. By the rough rule of 10^8 simple steps per second, all of it fits into one second.

#### Space complexity

**O(1)** per question: two counters and four factors.

## 5. Comparison table

All costs are per question. n = length of the array, D = number of divisors of k (at most 1,344), w = number of different primes of k (at most 9), A = number of valid arrays. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every array | O(A · n · k · log k) | O(A · n · k · log k) | O(n) |
| 2. One counter per last number | O(√k + n · D² · log k) | O(√k + n · D² · log k) | O(D) |
| 3. Two counters per prime | O(√k + w · n) | O(√k + w · n) | O(1) |
| 4. Matrix power per prime | O(√k + w · log n) | O(√k + w · log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every array | Shows the arrays themselves | Exponential | As a checker, or to print small cases |
| 2. One counter per last number | Works for any rule about neighbours | D² pairs per place | If the rule doesn't split by primes |
| 3. Two counters per prime | Short and easy to test | Walks along the whole array | If n is at most about 10^6 and there are few questions |
| 4. Matrix power per prime | About 30 rounds per prime | The square of the matrix must be right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. But get there through Approach 3, and say so. The split by primes is the main idea of this problem. The matrix is a standard tool that you add at the end.

**Is it optimal?** I don't claim that. The factorisation with 31,622 divisors is the largest part, and it can be made faster. With the 3,401 primes up to 31,623 from a sieve, it takes about a tenth of the divisions. For these limits, it is not needed.

**When another one is better in practice:** for small n, the loop of Approach 3 is shorter and has nothing that can go wrong. It is also the best way to test the matrix version.

**Where to stop:** after Approach 4. Mention the list of primes in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` does the factorisation and multiplies. `arrays(n, e)` solves the problem for one prime. So I can test them separately."

> "In the factorisation I don't check whether p is a prime. If p divides the rest, it must be one, because all smaller primes are already divided out."

> "At the end, a rest above 1 is a prime. If I forget it, k = 7 gives 1."

> "Now the power. First I write the step on paper: full gets full plus low, low gets e times full. The table is 1, 1, e, 0."

> "I need a temporary variable for the new `full`, because the formula for `low` still uses the old one. The same is true for a, b, c and d. So I compute b · c and a + d before I change anything."

### Testing out loud

**A normal case, Example 1:** for `3 4`, the table for two steps is (3, 1, 2, 2). It gives 5 and 6, together 11. For `4 6`, it is 8 · 8 = 64. For `1337 42`, each of the three primes gives 893664480, and the product is `602746233`. Correct.

**k = 1, for n = 2 and n = 10^9:** the loop over p doesn't start, and the rest is 1. It prints `1`. Correct.

**The shortest array, `2 4`:** one step from (1, 2) gives full = 3 and low = 2. It prints `5`. These are 1 4, 2 4, 4 1, 4 2 and 4 4. Correct.

**A prime, `2 7`:** the loop stops at p = 3, and the rest is 7. It prints `3`. Correct.

**A high power, `2 536870912`, which is 2^29:** one prime with e = 29. One step from (1, 29) gives 30 and 29. It prints `59`. For n = 2 the count must be 2e + 1: both full, or one full and the other one low. Correct.

**Many primes, `2 735134400`:** the exponents are 6, 3, 2, 1, 1, 1, 1. The count is 13 · 7 · 5 · 3 · 3 · 3 · 3 = `36855`. Correct.

**The largest n with a large prime, `1000000000 999999937`:** it prints `8`. That looks strange, so I check it. For e = 1, the counts 2, 3, 5, 8, 13 are Fibonacci numbers. With F(1) = F(2) = 1, the count for n is F(n + 2). A separate program with doubling formulas for Fibonacci numbers also gives 8 as the remainder. So it is right, and the small number is a coincidence of this modulus.

**Official tests:** the site stores seven CSES tests for this problem, most of them with 1,000 questions, large n and large k. Approach 4 passes all of them. Approach 3 passes the two with small n, and I didn't run it on the others. Approaches 1 and 2 pass the one with small numbers. I also compared all approaches with a separate count for all k up to 30 and small n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Only neighbours, all numbers divide k, the case k = 6 |
| Build and count per last number | 6 min | Table for k = 4, what must be known |
| Split by primes | 9 min | Exponent lines, product, proof |
| Two counters | 4 min | full and low, the step |
| Matrix power | 7 min | Two steps at once, bits of n − 1 |
| Code | 7 min | Factorisation, power |
| Test and challenges | 7 min | k = 1, primes, 3 4 and 4 6 |

**Where the time should go:** into the split by primes. If you have it, the rest is a small counting problem.

**If you get stuck:**

1. Compute the counts for k = 2, 3 and 6 with your checker. 8, 8 and 64 for n = 4 show the product.
2. If the case k = 8 looks new, write down which pairs of 0, 1, 2, 3 have the maximum 3.
3. If the matrix confuses you, write Approach 3 first. It is a correct program for small n. Then say: "This step is always the same, so I can use fast powers."

## 9. Interviewer challenges

### About the split

#### Why may you multiply the counts of the primes?

**What they are testing:** whether you can prove independence and not only guess it from numbers.

**How to reason:** show that arrays and combinations of exponent lines match one to one.

**What I say:** "A divisor of k is fixed by its exponents, one for each prime of k. So an array is the same thing as one line of exponents per prime. The lcm is k exactly if in each line the maximum of the two neighbours is the full exponent. This condition never mentions two different primes. So any valid line for 2 can be combined with any valid line for 3, and each combination gives a different array."

**Nuance:** it depends on the condition. If the rule were "the sum of two neighbours is k", the primes would not be independent.

#### Could you use this for the gcd instead of the lcm?

**What they are testing:** whether you see what carries the solution.

**How to reason:** the gcd takes the smaller exponent. What changes?

**What I say:** "If every two neighbours must have the gcd k, then each number is a multiple of k, and there are infinitely many. So I need an upper limit, for example that all numbers divide a number m. For each prime, the exponents go from the one in k to the one in m, and one of two neighbours must have the smallest. That's the same two counters, with the number of larger values instead of e."

**Nuance:** without an upper limit there are infinitely many arrays, for example k, k · x, k with any x.

### About the calculation

#### Can you do it without matrices?

**What they are testing:** whether you understand the idea of doubling, or only a formula.

**How to reason:** cut the array into two parts. When do two valid parts fit together?

**What I say:** "Yes. Let T(n) be the number of valid lines and L(n) those that end with a low exponent. Take a line of length p and one of length q. Together they are valid unless the end of the first and the start of the second are both low. Read backwards, a line that starts low is one that ends low, so there are L(q) of them. So T(p + q) = T(p) · T(q) − L(p) · L(q). With p = q I can double the length."

**Nuance:** L(n) is e · T(n − 2) for n ≥ 2, with T(0) = 1. So you must carry a few neighbouring values along when you double. The matrix does this bookkeeping for you.

#### Where could an overflow happen?

**What they are testing:** whether you know the size of your intermediate values.

**How to reason:** look at the largest sum before each remainder.

**What I say:** "The largest expression is a sum of two products of remainders, about 2 · 10^18. A `long` holds up to 9.2 · 10^18. In the factorisation, p · p is at most 31,623², which is 1,000,014,129 and fits into an `int`."

**Nuance:** if I left out the remainder of one factor of the table, the next square would be wrong. I tried it for a: `3 4` still gives 11, but `1337 42` gives a wrong number.

## 10. Follow-up questions the interviewer might ask

**"The array is a circle: the last and the first number are neighbours too."**
Count the lines by their first exponent as well. The number of closed lines is the sum of the diagonal of the matrix power, a + d for n steps. For each prime O(log n), O(1) space. For n = 2 this counts the same pair twice as a condition, which changes nothing.

**"Every three neighbours must have the lcm k."**
Then the state must say how long ago the last full exponent was: at the last place, or one place before that, or two places. It is a 3 × 3 matrix. O(√k + w · log n) per question with a larger constant.

**"There are 10^5 questions, but k is at most 10^6."**
Precompute the smallest prime factor of every number up to 10^6 with a sieve ([[cses-counting-divisors|Counting Divisors]]). Then a factorisation takes at most 19 divisions. O(M log log M) once with M = 10^6, then O(log k + w · log n) per question, O(M) space.

**"All questions have the same n."**
Then the count per prime depends only on e, and e is at most 29. Compute these 29 values once with O(log n) each. After that, a question is only a factorisation. O(1) extra space.

**"Print one random valid array, each with the same chance."**
Compute the counters of Approach 3 for all lengths and choose the exponents from the last place backwards, with chances according to the counters. This needs exact counts, not remainders, so big numbers. O(w · n) steps, for moderate n.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that one of two neighbours must be k itself.** For k = 6 the pair 2, 3 is valid. The rule holds only for one prime.
- **Treating all primes with exponent 1.** Then `3 4` gives 5 instead of 11 (verified). `4 6` is still right, so test with a square.
- **Allowing two low exponents next to each other.** With `low = (full + low) * e`, Example 1 gives `27`, `256` and `708473317` (verified). That counts all exponent lines: 3 · 3 · 3 = 27.
- **Doing n steps instead of n − 1.** The start values already describe length 1. With n steps, Example 1 gives `21`, `169` and `991552435` (verified).

### Implementation mistakes

> [!MISTAKE] Forgetting the prime that is left
> If the rest after the factorisation is ignored, `4 6` gives `8` instead of 64, and `1337 42` gives `223217021` (verified). The first question `3 4` is still right, because 4 has no large prime left.

- **Overwriting `full` before `low` is computed.** Example 1 gives `19`, `196` and `517338276` (verified).
- **Counting e + 1 low values.** The exponents 0 to e − 1 are e values. With e + 1, Example 1 starts with `19` and `441` (verified).
- **A missing remainder.** Without `% MOD` for a, `1337 42` gives `701381472` (verified).
- **In Approach 2: computing the lcm as `a * b / gcd` in `int`.** The product can be up to 10^18. For n = 2 and k = 10^9, the program prints `8` instead of 361 (verified). Divide first and use `long`.

## 12. Pattern recognition

**The pattern:** a condition about lcm or gcd splits into one condition per prime exponent. Then count with a few states, and use a matrix power if the length is huge.

**Signals in the problem statement:**

- An lcm or gcd must be equal to a given number.
- Only neighbours are linked, so the last element is enough as a state.
- The length goes up to 10^9, but the number of states is tiny.
- The answer is asked modulo a prime.

**Related problems in this list:**

- [[cses-gcd-subsets|GCD Subsets]]: counting with a given gcd, by divisors instead of primes.
- [[cses-counting-divisors|Counting Divisors]]: factorisation, and another product over the primes.
- [[cses-divisor-analysis|Divisor Analysis]]: more formulas that are built prime by prime.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: the case e = 1 is exactly this sequence, with the same matrix.
- [[cses-counting-towers|Counting Towers]]: two counters for the state at the end, and a matrix for very long inputs.

**Takeaway:** look at one prime at a time. A difficult rule about numbers becomes a simple rule about exponents.

## 13. 60-second revision card

**Key insight:** the primes of k are independent. For one prime with exponent e, one of two neighbours must have the exponent e.

**Invariant:** `full` and `low` count the valid exponent lines that end with e, or with one of the e smaller values. One more place: full' = full + low, low' = e · full.

**Complexity:** O(√k + w · log n) per question with w ≤ 9 primes, O(1) space.

**Code skeleton:**

```java title="Counting LCM Arrays with a matrix power per prime"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in), k = read(in);
            long product = 1;
            for (int p = 2; p * p <= k; p++) {
                int e = 0;
                for (; k % p == 0; k /= p) e++;
                product = product * arrays(n, e) % MOD;     // e = 0 gives 1
            }
            if (k > 1) product = product * arrays(n, 1) % MOD;
            out.append(product).append('\n');
        }
        System.out.print(out);
    }

    static long arrays(int n, int e) {
        if (e == 0) return 1;
        long full = 1, low = e, a = 1, b = 1, c = e, d = 0;
        for (int steps = n - 1; steps > 0; steps /= 2) {
            if (steps % 2 == 1) {
                long next = (a * full + b * low) % MOD;
                low = (c * full + d * low) % MOD;
                full = next;
            }
            long bc = b * c % MOD, sum = (a + d) % MOD;
            a = (a * a + bc) % MOD;
            d = (d * d + bc) % MOD;
            b = b * sum % MOD;
            c = c * sum % MOD;
        }
        return (full + low) % MOD;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The prime that is left after the factorisation.
- n − 1 steps, not n.
- Keep the old `full` until `low` is computed.
- k = 1 gives 1.

**What to say in one breath:** "All numbers divide k, and the lcm takes the larger exponent of each prime. So I solve each prime alone and multiply. In a line of exponents, one of two neighbours must be full. I count the lines that end full or low. The step is full plus low, and e times full. For a billion places I square this step as a 2 × 2 matrix, about 30 times."
