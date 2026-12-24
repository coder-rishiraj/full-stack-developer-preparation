---
problemId: cses-counting-coprime-pairs
title: Counting Coprime Pairs
source: cses
sourceUrl: https://cses.fi/problemset/task/2417
difficulty: hard
patterns: [mathematics, number-theory, inclusion-exclusion, moebius-function, counting]
relatedLessons: [a2-frequency-counting, a1-time-complexity, a14-deriving-optimization, a13-bitmasking]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a list of n positive integers. Two numbers are called **coprime** if their greatest common divisor is 1, so if no whole number larger than 1 divides both. Count the pairs of list entries that are coprime. A pair consists of two different places in the list, and the order inside a pair does not matter.

**Example 1** (the CSES example)

```text
Input                       Output
8                           19
5 4 20 1 16 17 5 15
```

Eight entries form 8 · 7 / 2 = 28 pairs. Nine of them have a common divisor above 1. Three pairs lie inside 4, 20, 16, and six pairs lie inside 5, 20, 5, 15. That leaves 19.

**Example 2** (an extra example)

```text
Input                       Output
5                           4
6 12 10 15 7
```

The 7 shares no divisor above 1 with any of the other four numbers. Every other pair has a common divisor: for example 2 for 6 and 10, or 5 for 10 and 15.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 1 ≤ x_i ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution is short. The difficulty is that there can be five billion pairs, so you can't look at each of them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Count the pairs for n = 100,000.
3. Look at the second limit: no number is larger than 10^6. What could you store because of that?
4. Pick one fixed number, for example 6. How quickly can you count the pairs in which 6 divides both numbers?
5. Test with both examples, with equal numbers, and with a list of ones.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> "The greatest common divisor is exactly 1" is hard to count directly. "d divides both numbers" is easy: count how many numbers d divides, and take all pairs of them. How are the two questions connected?

> [!HINT] Hint 2: the kind of tool you need
> Take all pairs. Remove the pairs in which 2 divides both, then those for 3, then those for 5, and so on. Now a pair such as 6 and 12 was removed twice. Repair this with 6. This is inclusion-exclusion, and it gives each d a fixed weight: +1, −1 or 0.

> [!HINT] Hint 3: almost the whole plan
> Count how often each value occurs. For each d from 1 to 10^6, add up the counts of d, 2d, 3d, …; call the sum c. Then c(c − 1)/2 pairs have d as a common divisor. Multiply by the weight of d and add up everything. The weights follow from one rule: weight(1) = 1, and for each number above 1, the weights of all its divisors add up to 0. If you don't like weights, go from large d to small d and compute the pairs whose greatest common divisor is exactly d.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 19, Example 2 gives 4
- [ ] 100,000 ones give 4999950000
- [ ] Three fives give 0
- [ ] I can say why 6 is added and not removed
- [ ] I can say how many steps the sum over all multiples needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** A pair is two places in the list. So if 5 occurs twice, these are two different entries?

**Interviewer:** Yes. The two fives form a pair, and so does each five with every other number.

**Me:** Are two fives coprime?

**Interviewer:** What do you think?

**Me:** Their greatest common divisor is 5, so no. But 1 is coprime with everything, also with another 1. Let me do Example 2 by hand. I write down the greatest common divisor of each pair.

```text
        12   10   15    7
  6      6    2    3    1
 12           2    3    1
 10                5    1
 15                     1
```

**Me:** Four entries are 1, so the answer is 4. Now I look at the number 2. It divides 6, 12 and 10, so three pairs have 2 as a common divisor. In the table these are the entries 6, 2 and 2. I got this from one count, without looking at the pairs.

**Interviewer:** And why does that help you?

**Me:** I'm not sure yet. I want the pairs without any common divisor. Maybe I can remove the others group by group. The pair 6 and 12 is in the group of 2 and in the group of 3, so I must watch out for double counting.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | Up to 4,999,950,000 pairs. Looking at each one is too slow, and the answer needs `long`. |
| x_i ≤ 10^6 | I can keep one counter per value. A loop over all multiples of all numbers up to 10^6 has about 14 million steps. |
| x_i ≥ 1 | No zeros. The greatest common divisor is always at least 1. |
| Time limit 1 s | About 10^8 simple steps as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal numbers at different places are different entries | I count entries, not different values. |
| The order inside a pair does not matter | c entries form c(c − 1)/2 pairs, not c². |

### My assumptions

| Assumption | Why I state it |
|---|---|
| With n = 1 the answer is 0 | There is no pair. The formula gives 1 · 0 / 2 = 0, so no special case is needed. |
| The whole list is known before I answer | I want to count the values first. An alternative below works without this. |

### Edge cases I will keep in mind

- One number.
- Only ones: every pair counts, and the answer is larger than an `int`.
- Equal numbers above 1: no pair counts.
- All numbers even.
- Coprime numbers that both contain squares, such as 4 and 9.
- Values at the limit, such as 1,000,000 and the prime 999,983.

## 4. Think out loud: from first idea to best solution

> "The direct way asks each pair for its greatest common divisor. The bottleneck is the number of pairs. A question about one divisor d is much cheaper: I count the multiples of d, and the pairs follow from a formula. So I'd like to express 'coprime' by such questions."

### Approach 1: Compute the gcd of every pair (too slow)

#### What I say out loud

> "Two loops go through all pairs. For each pair I compute the greatest common divisor with Euclid's algorithm. If it is 1, I count the pair."

#### Intuition

The **greatest common divisor**, short **gcd**, is the largest number that divides both. Euclid's algorithm finds it quickly. If d divides a and b, then d also divides the remainder a mod b, because the remainder is a minus some copies of b. In the same way, a common divisor of b and a mod b also divides a. So the pair (a, b) can be replaced by (b, a mod b) without changing the gcd. The numbers shrink until one of them is 0. Then the other one is the gcd.

```text
gcd(15, 7):   15 mod 7 = 1      ->  (7, 1)
               7 mod 1 = 0      ->  (1, 0)     gcd = 1
```

#### Algorithm

1. Read all numbers.
2. For every i and every j > i, compute gcd(x[i], x[j]).
3. If it is 1, add 1 to the answer.

#### Why it is correct

The loops visit each pair of places once, because j is always larger than i. For each pair the program checks the definition itself.

#### Dry run

Example 2, one row per number on the left side of the pair.

| x[i] | gcd with the numbers behind it | Coprime | Count so far |
|---|---|---|---|
| 6 | 12: 6, 10: 2, 15: 3, 7: 1 | only 7 | 1 |
| 12 | 10: 2, 15: 3, 7: 1 | only 7 | 2 |
| 10 | 15: 5, 7: 1 | only 7 | 3 |
| 15 | 7: 1 | only 7 | 4 |
| 7 | nothing is behind it | | 4 |

#### Java code

```java title="Approach 1: the gcd of every pair (only for small lists)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        long pairs = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (gcd(x[i], x[j]) == 1) pairs++;
            }
        }
        System.out.println(pairs);
    }

    /** The greatest common divisor, by Euclid's algorithm. */
    static int gcd(int a, int b) {
        while (b != 0) {
            int rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`.

#### Time complexity

**O(n² · log V)** in the worst case, where V = 10^6 is the largest value. There are n(n − 1)/2 pairs. One gcd takes at most 29 remainders for numbers up to 10^6. The worst pair consists of two neighbours in the Fibonacci numbers, 514,229 and 832,040; I counted the 29 by running the loop.

For n = 100,000 these are 5 · 10^9 pairs. Even with one step per pair, that is about 50 seconds at a rough 10^8 steps per second.

#### Space complexity

**O(1)** besides the list.

#### The bridge to the next approach

> "The five billion pairs are the problem, so I must count pairs without visiting them. For a fixed d I can do this: if d divides c numbers, then d is a common divisor of c(c − 1)/2 pairs. The numbers are at most 10^6, so I can store how often each value occurs, and find c by looking at d, 2d, 3d and so on. What's missing is the step from 'd is a common divisor' to 'd is the greatest one'."

### Approach 2: Count the pairs with gcd exactly d, from large to small

#### What I say out loud

> "Let pairs(d) be the number of pairs in which d divides both. Their gcd is d, 2d, 3d, or another multiple of d. If I already know how many pairs have the gcd 2d, 3d and so on, I subtract them. What's left has the gcd d exactly. So I go from the largest d down to 1. The answer is the entry for d = 1."

#### Intuition

All pairs with the common divisor d can be sorted by their gcd. The gcd must be a multiple of d.

```text
Example 2, d = 2:   2 divides 6, 12, 10      -> 3 pairs

   gcd 2:  (6,10) (12,10)
   gcd 4:  none
   gcd 6:  (6,12)                            2 = 3 - 0 - 1
   ...
```

The pairs for gcd 6 were counted before, since 6 is larger than 2. The order from large to small makes sure that everything I subtract is final.

#### Algorithm

1. Let `count[v]` be the number of list entries with the value v.
2. For d = 10^6 down to 1:
   - add up `count[d]`, `count[2d]`, `count[3d]`, …; this is `multiples`
   - add up `exact[2d]`, `exact[3d]`, …; this is `larger`
   - set `exact[d] = multiples * (multiples - 1) / 2 - larger`
3. Print `exact[1]`.

#### Why it is correct

**Invariant:** when the loop has finished d, `exact[m]` is the number of pairs with gcd m for every m ≥ d.

- d divides both numbers of a pair exactly if both are among the `multiples` counted for d. So the formula counts all pairs with the common divisor d.
- A common divisor always divides the greatest common divisor. So the gcd of such a pair is a multiple of d: d, 2d, 3d, …
- Each pair has only one gcd. Subtracting the pairs with gcd 2d, 3d, … leaves exactly the pairs with gcd d, and none is subtracted twice.

#### Dry run

Example 2. The table shows every d that divides at least two of the numbers. For all other d there is no pair, and `exact[d]` is 0.

| d | Multiples of d in the list | Pairs with common divisor d | `larger` | `exact[d]` |
|---|---|---|---|---|
| 6 | 6, 12 | 1 | 0 | 1 |
| 5 | 10, 15 | 1 | 0 | 1 |
| 3 | 6, 12, 15 | 3 | 1 (from 6) | 2 |
| 2 | 6, 12, 10 | 3 | 1 (from 6) | 2 |
| 1 | all five | 10 | 6 | 4 |

The five values 4, 2, 2, 1, 1 add up to 10. Each pair is in one of the groups. Compare them with the table in section 3.

#### Java code

```java title="Approach 2: pairs with gcd exactly d, from large to small"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MAX = 1_000_000;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] count = new int[MAX + 1];                     // count[v] = how often v is in the list
        for (int i = 0; i < n; i++) count[read(in)]++;

        long[] exact = new long[MAX + 1];                   // exact[d] = pairs whose gcd is exactly d
        for (int d = MAX; d >= 1; d--) {
            long multiples = 0, larger = 0;
            for (int m = d; m <= MAX; m += d) {
                multiples += count[m];
                larger += exact[m];                         // exact[d] itself is still 0 here
            }
            exact[d] = multiples * (multiples - 1) / 2 - larger;
        }
        System.out.println(exact[1]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + M log M)** with M = 10^6. The inner loop runs M/d times. The sum M/1 + M/2 + M/3 + … + M/M is about M · ln M, because 1 + 1/2 + 1/3 + … + 1/M grows like the natural logarithm. This is called a **harmonic sum**; [[cses-common-divisors|Common Divisors]] explains it. For M = 10^6 the exact number is 13,970,034 steps. That is far below the rough 10^8 per second.

#### Space complexity

**O(M)**: one `int` array and one `long` array with a million places, about 12 MB.

#### The bridge to the next approach

> "This is fast enough, and I could hand it in. But look at what happens to pairs(6). It is subtracted inside the entry for 3, inside the entry for 2, and inside the entry for 1. All these subtractions have the same structure for every list. They depend only on d. So in the end, pairs(6) goes into the answer with some fixed factor. If I knew the factor of each d, I would need no second array and no fixed order."

### Approach 3: One fixed weight per divisor, the Möbius function (recommended)

#### What I say out loud

> "The answer is the sum over all d of weight(d) times pairs(d). I need weights so that a coprime pair counts once, and every other pair counts zero in total. A pair with gcd g is counted in pairs(d) for all divisors d of g. So the weights of all divisors of g must add up to 1 for g = 1, and to 0 for every g above 1. This rule already tells me all the weights, one after another."

#### Intuition

**Start with removing.** Take all 10 pairs of Example 2. Remove the pairs for 2, for 3 and for 5: 10 − 3 − 3 − 1 = 3. But the answer is 4. The pair (6, 12) was removed twice, for 2 and for 3. So the pairs for 6 must be added again: 3 + 1 = 4. This is called **inclusion-exclusion**, and [[cses-prime-multiples|Prime Multiples]] teaches it.

**Now let the rule do the work.** I need numbers w(1), w(2), … such that

```text
sum of w(d) over all divisors d of g   =   1 if g = 1
                                           0 if g > 1

g = 1:   w(1)                       = 1     so w(1) =  1
g = 2:   w(1) + w(2)                = 0     so w(2) = -1
g = 3:   w(1) + w(3)                = 0     so w(3) = -1
g = 4:   w(1) + w(2) + w(4)         = 0     so w(4) =  0
g = 6:   w(1) + w(2) + w(3) + w(6)  = 0     so w(6) =  1
```

In each line, only one weight is new. So there is exactly one solution. These weights are called the **Möbius function**, usually written μ(d).

Notice w(4) = 0. A pair with gcd 4 was already removed by 2, and only once, because 2 is its only prime. So nothing has to be repaired.

**The pattern behind it.** The weights can also be read off from the prime factors:

| Form of d | w(d) | Examples |
|---|---|---|
| 1 | 1 | 1 |
| a product of k different primes | −1 for odd k, 1 for even k | w(5) = −1, w(6) = 1, w(30) = −1 |
| some prime occurs at least twice | 0 | w(4), w(9), w(12) |

Why does this fit the rule? Let g have r different primes, with r ≥ 1. Only the divisors without a repeated prime have a weight. There is one for each choice of primes. The prime 2, for example, is either in it or not. Put the choices into couples that differ only in one fixed prime. The two weights in each couple are 1 and −1, and they cancel. So the sum is 0.

```mermaid title="The divisors of g = 30 with their weights: each arrow multiplies by one more prime"
flowchart TD
    A["1: weight +1"] --> B["2: weight −1"]
    A --> C["3: weight −1"]
    A --> D["5: weight −1"]
    B --> E["6: weight +1"]
    B --> F["10: weight +1"]
    C --> E
    C --> G["15: weight +1"]
    D --> F
    D --> G
    E --> H["30: weight −1"]
    F --> H
    G --> H
```

Notice that the sign flips with each arrow. The four weights +1 and the four weights −1 add up to 0. So a pair with gcd 30 is counted in eight groups and still adds nothing to the answer.

#### Algorithm

The code finds the weights with the rule itself. Each d subtracts its weight from all its larger multiples. When the loop arrives at m, all smaller divisors of m have done this, so `weight[m]` is minus the sum of their weights. That is what the rule asks for.

1. Let `count[v]` be the number of entries with value v. Set `weight[1] = 1` and all other weights to 0.
2. For d = 1 to 10^6:
   - If `weight[d]` is 0, go on with the next d.
   - Walk over the multiples 2d, 3d, …. Add their counts to `multiples`, and subtract `weight[d]` from their weights.
   - Add `weight[d] * multiples * (multiples - 1) / 2` to the answer.
3. Print the answer.

One walk over the multiples does both jobs.

```text
weights for the numbers 1 to 12, after the step for d

number   1   2   3   4   5   6   7   8   9  10  11  12
d = 1    1  -1  -1  -1  -1  -1  -1  -1  -1  -1  -1  -1
d = 2    1  -1  -1   0  -1   0  -1   0  -1   0  -1   0
d = 3    1  -1  -1   0  -1   1  -1   0   0   0  -1   1
d = 5    1  -1  -1   0  -1   1  -1   0   0   1  -1   1
d = 6    1  -1  -1   0  -1   1  -1   0   0   1  -1   0
```

Look at 12. It goes −1, 0, 1, 0: the numbers 1, 2, 3 and 6 each did their part. The number 4 is skipped, because its weight is 0. The steps for d = 7 to 12 change nothing in this range.

#### Why it is correct

**The weights.** When the loop reaches m, `weight[m]` is 0 minus the weights of all smaller divisors of m. So the weights of all divisors of m, including m itself, add up to 0. For m = 1 the start value is 1. Skipping a d with weight 0 changes nothing, since it would subtract 0.

**The sum.** Take any pair with gcd g. It is counted in pairs(d) exactly if d divides both numbers, and this means exactly that d divides g. So in total the pair contributes the sum of the weights of all divisors of g. That is 1 if g = 1, and 0 otherwise. Therefore the total is the number of coprime pairs.

**The 30-second version to say to the interviewer:**

> "For each d, I count the numbers that d divides. If there are c of them, d is a common divisor of c(c − 1)/2 pairs. A pair with gcd g appears in this count for every divisor of g. I multiply each count by a weight, chosen so that the weights of the divisors of g add up to 1 for g = 1 and to 0 for all other g. Then only coprime pairs survive, and each one counts once. The weights are the Möbius function: plus or minus one by the number of primes, and zero if a prime repeats."

#### Dry run

Example 2. For the d that are not in the table, d divides at most one number, or the weight is 0.

| d | `weight[d]` | `multiples` | Pairs | Added | `pairs` afterwards |
|---|---|---|---|---|---|
| 1 | 1 | 5 | 10 | +10 | 10 |
| 2 | −1 | 3 (6, 12, 10) | 3 | −3 | 7 |
| 3 | −1 | 3 (6, 12, 15) | 3 | −3 | 4 |
| 5 | −1 | 2 (10, 15) | 1 | −1 | 3 |
| 6 | 1 | 2 (6, 12) | 1 | +1 | 4 |

And Example 1:

| d | `weight[d]` | `multiples` | Pairs | Added | `pairs` afterwards |
|---|---|---|---|---|---|
| 1 | 1 | 8 | 28 | +28 | 28 |
| 2 | −1 | 3 (4, 20, 16) | 3 | −3 | 25 |
| 5 | −1 | 4 (5, 20, 5, 15) | 6 | −6 | 19 |

The number 4 also divides three entries here. Its weight is 0, so it is skipped. That is right, because its three pairs were already removed for d = 2.

#### Java code

```java title="Approach 3: one weight per divisor, the Möbius function (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MAX = 1_000_000;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] count = new int[MAX + 1];                     // count[v] = how often v is in the list
        for (int i = 0; i < n; i++) count[read(in)]++;

        int[] weight = new int[MAX + 1];                    // the Moebius function
        weight[1] = 1;
        long pairs = 0;
        for (int d = 1; d <= MAX; d++) {
            if (weight[d] == 0) continue;                   // d has a square inside: nothing to add
            long multiples = count[d];
            for (int m = 2 * d; m <= MAX; m += d) {
                multiples += count[m];
                weight[m] -= weight[d];                     // the weights of all divisors of m add up to 0
            }
            pairs += weight[d] * (multiples * (multiples - 1) / 2);
        }
        System.out.println(pairs);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + M log M)** with M = 10^6. It is the same harmonic sum as before, but numbers with weight 0 are skipped. 607,926 of the numbers up to 10^6 have a weight other than 0. For them the program visits 9,185,685 multiples in total, instead of 13,970,034.

#### Space complexity

**O(M)**: two `int` arrays with a million places, about 8 MB.

#### The bridge to the next approach

> "For this task I'm done. One assumption is left: I must know the whole list before I start. If the numbers arrive one by one and I must know the count after each of them, a loop over a million divisors per number is too slow. But one number has only a few divisors with a weight."

### Alternative: Per number, with its own prime factors

#### What I say out loud

> "For each new number x, I count how many earlier numbers are coprime with it. Only the divisors of x with a weight other than 0 matter. These are the products of different primes of x. A number up to a million has at most 7 different primes, so there are at most 128 products."

#### Intuition

`seen[d]` stores how many earlier numbers d divides. For x = 10 the products are 1, 2, 5 and 10. The earlier numbers that are coprime with 10 are: all, minus the multiples of 2, minus the multiples of 5, plus the multiples of 10.

```text
earlier numbers: 6 12          new number: 10
   seen[1] = 2    seen[2] = 2    seen[5] = 0    seen[10] = 0
   2 - 2 - 0 + 0 = 0           nothing is coprime with 10 so far
```

Afterwards, the new number is entered at the same four places.

#### Algorithm

1. Compute the smallest prime factor of every number up to 10^6 with a sieve ([[cses-counting-divisors|Counting Divisors]] explains it).
2. For each x, divide out its primes one after another. Keep a list of products. Each new prime p doubles the list: every product so far is also taken times −p. The sign shows the weight.
3. Add `seen[d]` for the positive products and subtract it for the negative ones.
4. Then add 1 to `seen[d]` for all these products.

#### Why it is correct

An earlier number y is counted in `seen[d]` if d divides y. Here d runs over the divisors of x with a weight. So y is counted for the common divisors of x and y with a weight, and these are the divisors of gcd(x, y). By the rule of Approach 3, their weights add up to 1 if the gcd is 1, and to 0 otherwise. Each pair is counted once, when its later number arrives.

#### Dry run

Example 2.

| x | Products with sign | `seen` of them before | Coprime earlier numbers | Total |
|---|---|---|---|---|
| 6 | 1, −2, −3, 6 | 0, 0, 0, 0 | 0 | 0 |
| 12 | 1, −2, −3, 6 | 1, 1, 1, 1 | 1 − 1 − 1 + 1 = 0 | 0 |
| 10 | 1, −2, −5, 10 | 2, 2, 0, 0 | 2 − 2 − 0 + 0 = 0 | 0 |
| 15 | 1, −3, −5, 15 | 3, 2, 1, 0 | 3 − 2 − 1 + 0 = 0 | 0 |
| 7 | 1, −7 | 4, 0 | 4 − 0 = 4 | 4 |

#### Java code

```java title="Alternative: per number, with its own prime factors"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MAX = 1_000_000;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int[] smallest = new int[MAX + 1];                  // smallest[v] = smallest prime factor of v
        for (int p = 2; p <= MAX; p++) {
            if (smallest[p] != 0) continue;                 // not a prime
            for (int m = p; m <= MAX; m += p) if (smallest[m] == 0) smallest[m] = p;
        }

        int[] seen = new int[MAX + 1];                      // seen[d] = earlier numbers that d divides (d without squares)
        int[] divisor = new int[128];                       // at most 7 different primes, so 2^7 products
        int n = read(in);
        long pairs = 0;
        for (int i = 0; i < n; i++) {
            int rest = read(in), size = 1;
            divisor[0] = 1;
            while (rest > 1) {
                int p = smallest[rest];
                while (rest % p == 0) rest /= p;
                for (int k = 0; k < size; k++) divisor[size + k] = -divisor[k] * p;     // the sign flips with each prime
                size *= 2;
            }
            for (int k = 0; k < size; k++) {
                int d = Math.abs(divisor[k]);
                pairs += divisor[k] > 0 ? seen[d] : -seen[d];
                seen[d]++;                                  // from now on this number is an earlier one
            }
        }
        System.out.println(pairs);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(M log log M + n · 2^w)**, where w ≤ 7 is the largest number of different primes of one x. The product of the first seven primes is 510,510, and the eighth prime 19 would lead above 10^6. The sieve visits 2,853,708 multiples of primes. The second part is at most 100,000 · 128 = 12.8 million products, each used twice.

#### Space complexity

**O(M)**: two `int` arrays, about 8 MB.

## 5. Comparison table

n = length of the list, M = V = 10^6 = the largest possible value, w = number of different primes in one value (at most 7). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. gcd of every pair | O(n² · log V) | O(n² · log V) | O(1) |
| 2. Exact gcd, from large to small | O(n + M log M) | O(n + M log M) | O(M) |
| 3. One weight per divisor | O(n + M log M) | O(n + M log M) | O(M) |
| Alternative: per number | O(M log log M + n · 2^w) | O(M log log M + n · 2^w) | O(M) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. gcd of every pair | A few lines, no limit on the values | 5 · 10^9 pairs | If n is at most some thousand, or as a checker |
| 2. Exact gcd, from large to small | Needs no number theory; gives the count for every gcd | Second array, fixed order | If you need the pairs for all gcd values, or if you forget the weights |
| 3. One weight per divisor | One pass, short code, little memory | You must be able to explain the weights | The answer in an interview |
| Alternative: per number | Works while numbers arrive, and with removals | More code, needs a table of prime factors | If the list changes |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Derive the weights from the rule "the weights of all divisors add up to 0". Then you don't need to remember a formula, and the code follows the derivation line by line.

Approach 2 has the same order of growth and is a full solution too. If the weights feel unsafe, give Approach 2. It is better to explain it well than to recite the Möbius function.

**Is it optimal?** In the worst case, any correct program must look at essentially all n numbers. So Ω(n) is a lower bound. The part M log M comes from the range of values, and here it is about 9 million steps. There is a faster way to sum over multiples, prime by prime, with O(M log log M) steps; [[cses-gcd-subsets|GCD Subsets]] shows it. For this input it changes nothing that anyone would notice.

**When another one is better in practice:** for a short list, Approach 1 doesn't need a table with a million places. For a changing list, take the alternative.

**Where to stop:** after Approach 3. Mention the alternative in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "First I count the values. From now on, the list itself is not needed."

> "The outer loop goes upwards. That's important for the weights: when I arrive at d, all smaller divisors of d have already pushed their weight."

> "The inner loop starts at 2d. The number d itself is handled before, so that its weight isn't changed while I use it."

> "`multiples` is a `long`. With 100,000 ones, `multiples * (multiples - 1)` is about 10^10."

> "I add up signed values, so the sum may go up and down. How large can it get? One pair is counted for at most 128 divisors with a weight. So the sum stays below 128 · 5 · 10^9, which is far inside `long`."

### Testing out loud

**A normal case, Example 2:** 10, then 7, 4, 3 after removing 2, 3 and 5, and 4 after adding 6. It prints `4`. Correct.

**One number, `7`:** `multiples` is 1 for d = 1 and d = 7. Both times 1 · 0 / 2 = 0. It prints `0`. Correct.

**Only ones, `1 1 1 1`:** only d = 1 has multiples. 4 · 3 / 2 = 6. It prints `6`. With 100,000 ones it prints `4999950000`. Correct.

**Equal numbers, `5 5 5`:** d = 1 adds 3, d = 5 removes 3. It prints `0`. Correct.

**All even, `2 4 6 8`:** d = 1 adds 6, d = 2 removes 6. The other d divide at most one number, except 4, which divides 4 and 8. Its weight is 0. It prints `0`. Correct.

**Numbers with squares, `4 9`:** d = 1 adds 1. No other d divides both. It prints `1`. Correct.

**Values at the limit, `1000000 999983 999983`:** d = 1 adds 3. For d = 999,983 the first multiple is d itself with the count 2, and 2d is out of range. The weight of this prime is −1, so 1 is removed. It prints `2`. Correct: 10^6 is coprime with both copies of the prime.

**Official tests:** the site stores two small CSES tests for this problem, both with n = 100. All programs on this page pass them. As that is little, I also compared all programs with a separate count on random lists. Approaches 2 and 3 and the alternative also ran with n = 100,000 on lists whose answer is known from another calculation.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Pairs of places, equal numbers, the size of the answer |
| Direct solution | 3 min | Euclid, 5 · 10^9 pairs |
| Counting for one d | 5 min | Multiples, c(c − 1)/2, harmonic sum |
| From common to greatest | 12 min | Double counting of 6, the rule for the weights |
| Code | 6 min | One double loop |
| Test | 5 min | Both examples, ones, equal numbers |
| Challenges and follow-ups | 8 min | Proof, squares, changing list |
| Reserve | 2 min | |

**Where the time should go:** into the step from "common divisor" to "greatest common divisor". The code is ten lines.

**If you get stuck:**

1. Write the gcd table of a small example, as in section 3. Mark all pairs with the common divisor 2 and all with 3. The double marks show what must be repaired.
2. If the signs confuse you, forget them. Ask for "the gcd is exactly d" and go from large to small. That is Approach 2.
3. If you can't find the harmonic sum, still write the loop over multiples. You can work out its cost afterwards.

## 9. Interviewer challenges

### About the idea

#### Why is the weight of 4 zero? Pairs with the common divisor 4 are not coprime either.

**What they are testing:** whether you know what is counted where.

**How to reason:** take one pair with gcd 4 and list the groups in which it was counted.

**What I say:** "A pair such as 4 and 20 is in the group of 1, with +1, and in the group of 2, with −1. That's already 0. If I also removed it for 4, it would count −1. It's not the task of 4 to remove pairs, because 2 has done that."

**Nuance:** you can see the damage in Example 1. If 4 had the weight −1, the three pairs of 4, 20 and 16 would be removed a second time, and the program would print 16 instead of 19 (I ran it).

#### Isn't it enough to remove the pairs for each prime?

**What they are testing:** whether you see the double counting.

**How to reason:** look for a pair with two different common primes.

**What I say:** "No. The pair 6 and 12 has the common primes 2 and 3, so it would be removed twice. With primes only, Example 2 gives 3 instead of 4. The products of two primes add these pairs again. Then the pairs with three common primes are added too often, and so on. The weights handle all levels at once."

**Nuance:** Example 1 gives the right answer with primes only, since no pair there has two common primes. So test with an example like the second one.

#### How do you know that the double loop is fast? It looks like M².

**What they are testing:** whether you can add up a loop with changing length.

**How to reason:** write down the length of the inner loop for d = 1, 2, 3, ….

**What I say:** "For d the inner loop has M/d steps. So the total is M times 1 + 1/2 + 1/3 + … + 1/M. For the terms from 1/2 to 1/M, group them: 1/2 and 1/3 are at most 1/2 each, so together at most 1. The next four are at most 1/4 each, again at most 1. The next eight are at most 1/8 each. So each group adds at most 1, and there are about 20 groups up to a million. The total is at most 20 million steps. Counted exactly, it's about 14 million."

**Nuance:** half of all d, those above M/2, have only one step. The cost sits in the small d.

### About the choice

#### Approach 2 needs no weights. Why don't you give that one?

**What they are testing:** whether you can judge two good solutions fairly.

**How to reason:** same order of growth. Compare what each one gives and what it needs.

**What I say:** "Both are fine. Approach 2 computes the number of pairs for every gcd, but I only need the entry for 1. The weights don't depend on the list. So if you give me ten lists, I compute them once. And the same weights solve other tasks of this kind. If you ask me next for the pairs with gcd 2, 3, and so on, I switch to Approach 2."

**Nuance:** the two are closely related. If you insert the subtractions of Approach 2 into each other, you get the sum of Approach 3.

## 10. Follow-up questions the interviewer might ask

**"Count the pairs with gcd exactly k."**
Divide all multiples of k by k and drop the other numbers. Then count coprime pairs. Or read `exact[k]` in Approach 2. O(n + M log M) time, O(M) space.

**"Count coprime triples."**
Replace c(c − 1)/2 by c(c − 1)(c − 2)/6. A triple with gcd g is counted for the divisors of g, so the same weights work. This counts triples whose common gcd is 1; two of the three may still share a divisor. O(n + M log M) time. The result needs care: 10^5 numbers have about 1.7 · 10^14 triples, which still fits into `long`.

**"The list changes: numbers are added and removed, and I want the count each time."**
Use the alternative. A removal subtracts 1 from `seen[d]` first and then subtracts the coprime partners. At most 128 products per change, O(M) space.

**"The values go up to 10^18, but n is only 2,000."**
Then no table fits. There are about 2 million pairs, and Euclid takes fewer than 100 steps for each. So Approach 1 with `long` is right: O(n² log V) time, O(1) space.

**"How many subsets have the gcd 1?"**
Replace the number of pairs by the number of non-empty subsets, 2^c − 1, and calculate modulo a prime. [[cses-gcd-subsets|GCD Subsets]] does this for every gcd at once. O(M log M) time, O(M) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Removing for primes only.** Example 2 gives 3 instead of 4 (verified). Pairs with two common primes are removed twice.
- **Treating the pairs with common divisor d as pairs with gcd d.** In Approach 2 without the subtraction, `exact[1]` is the number of all pairs: 28 for Example 1 and 10 for Example 2 (verified).
- **Going upwards in Approach 2.** Then the values to be subtracted are still 0, and the output is again 28 and 10 (verified). Approach 2 must go down, Approach 3 must go up.
- **Counting different values instead of entries.** Example 1 contains the 5 twice, and both count.

### Implementation mistakes

> [!MISTAKE] `int` for the number of multiples
> 100,000 ones print `704982704` instead of 4999950000 (verified). The product 100,000 · 99,999 doesn't fit into an `int`. Both examples still look right.

- **An `int` answer.** It gives the same `704982704` (verified), even if the product is computed correctly.
- **Starting the inner loop at d.** Then `weight[d]` becomes 0 before it is used, and the program prints `0` for both examples (verified).
- **`weight[m] = -weight[d]` instead of subtracting.** Example 1 prints `22` instead of 19 (verified). Example 2 is right by luck.
- **Forgetting the division by 2.** The examples give 38 and 8 (verified), since each pair is counted in both orders.
- **In the alternative: entering the number before counting.** Then a number can form a pair with itself. Example 1 prints `20`, because of the 1 (verified).
- **In the alternative: not dividing out repeated primes.** For 4 the list of products would be 1, −2, −2, 4. Example 1 gives 17 and Example 2 gives 3 (verified).

## 12. Pattern recognition

**The pattern:** "exactly" is hard, "divisible by d" is easy. Count for every d the objects in which d divides everything. Then combine these counts, either with weights or by subtracting from large to small.

**Signals in the problem statement:**

- "Coprime", "gcd is 1", "gcd is k".
- Values up to about 10^6, while the number of pairs is far too large.
- The count for a fixed divisor is a small formula.

**Related problems in this list:**

- [[cses-common-divisors|Common Divisors]]: the same loop over multiples, for the largest gcd of a pair.
- [[cses-prime-multiples|Prime Multiples]]: inclusion-exclusion for up to 20 given primes.
- [[cses-gcd-subsets|GCD Subsets]]: subsets instead of pairs, and every gcd is asked.
- [[cses-counting-divisors|Counting Divisors]]: prime factors and the sieve used in the alternative.
- [[nc-gcd-traversal|Greatest Common Divisor Traversal]]: numbers connected by common primes.

**Takeaway:** if a pair is counted once for every divisor of its gcd, weights that add up to zero make all pairs disappear except the coprime ones.

## 13. 60-second revision card

**Key insight:** d is a common divisor of c(c − 1)/2 pairs, where c is the number of multiples of d. Weighted with the Möbius function, only coprime pairs survive.

**Invariant:** when the loop arrives at d, `weight[d]` is minus the sum of the weights of all smaller divisors of d (and 1 for d = 1).

**Complexity:** O(n + M log M) time with M = 10^6, O(M) space.

**Code skeleton:**

```java title="Counting Coprime Pairs with the Möbius function"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int max = 1_000_000, n = read(in);
        int[] count = new int[max + 1], mu = new int[max + 1];
        for (int i = 0; i < n; i++) count[read(in)]++;
        mu[1] = 1;
        long pairs = 0;
        for (int d = 1; d <= max; d++) {
            if (mu[d] == 0) continue;
            long c = count[d];
            for (int m = 2 * d; m <= max; m += d) {
                c += count[m];
                mu[m] -= mu[d];
            }
            pairs += mu[d] * (c * (c - 1) / 2);
        }
        System.out.println(pairs);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `long` for the count and for the answer.
- The inner loop starts at 2d, the outer loop goes upwards.
- Weight 0 for numbers with a repeated prime.
- Pairs of places, so equal numbers count separately.

**What to say in one breath:** "Five billion pairs are too many, so I count per divisor. If d divides c numbers, it is a common divisor of c(c − 1)/2 pairs. A pair with gcd g is counted once for every divisor of g. So I use weights that add up to 0 over the divisors of every g above 1. Each d pushes minus its weight to its multiples. The walk over all multiples is a harmonic sum, about 9 million steps."
