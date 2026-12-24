---
problemId: cses-counting-sequences
title: Counting Sequences
source: cses
sourceUrl: https://cses.fi/problemset/task/2228
difficulty: hard
patterns: [counting, inclusion-exclusion, combinatorics, dp]
relatedLessons: [a11-1d-dp, a11-2d-dp, a9-subsets, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You write down a sequence of n numbers. Each number is one of 1, 2, …, k, and you may use a number several times. The sequence is valid if every one of the k numbers appears at least once. Count the valid sequences and print the count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `6 4`
- Output: `1560`
- Why: there are 4^6 = 4096 sequences of six numbers from 1 to 4. In 1560 of them, all four numbers appear. The sequence `1 3 1 4 3 2` is one of these. The sequence `1 3 1 4 3 3` isn't, because the 2 is missing.

**Example 2** (an extra example)

- Input: `3 2`
- Output: `6`
- Why: there are 8 sequences of the numbers 1 and 2 with length 3. Only `1 1 1` and `2 2 2` miss a number.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^6. So the sequence is always long enough for all k numbers.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Small cases tell you a lot here.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve n = 3, k = 2 by writing down all 8 sequences.
3. Find the answers for k = 1 and for k = n without a program.
4. Solve k = 2 for every n with a short formula. Then try k = 3.
5. Test with both examples and with n = k = 10^6. The last answer is 641102369.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> "Every number appears" is hard to count directly. How many sequences are there in which the number 3 does *not* appear? And how many in which neither 3 nor 4 appears?

> [!HINT] Hint 2: the kind of tool you need
> Subtract the sequences that miss one number. Then a sequence that misses two numbers was subtracted twice, so it must be added back, and so on. This is inclusion-exclusion. Because all k numbers play the same role, groups of the same size give the same count.

> [!HINT] Hint 3: almost the whole plan
> Ban a group of i numbers. There are C(k, i) such groups, and (k − i)^n sequences that use only the other numbers. The answer is the sum over i of C(k, i) · (k − i)^n, with a plus for even i and a minus for odd i. Get the binomial coefficients from tables of factorials and their inverses, and the powers by repeated squaring.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1560, Example 2 gives 6
- [ ] k = 1 gives 1 for every n
- [ ] k = n gives n!, for example 24 for n = k = 4
- [ ] My result is never negative
- [ ] I can explain why a sequence that misses three numbers counts 0 in the end

## 3. Interview script: understand the problem (≈3 min)

**Me:** The order matters, so `1 1 2` and `1 2 1` are two sequences?

**Interviewer:** Yes. They are sequences, not collections.

**Me:** And k is never larger than n, so there's always at least one valid sequence. Let me look at the extreme cases. For k = 1, there's only `1 1 … 1`, so the answer is 1. For k = n, each number appears exactly once, so it's the number of orders, n!.

**Interviewer:** And k = 2?

**Me:** Then the only bad sequences are all ones and all twos. That's 2^n − 2. For n = 3 it's 6, as in the second example. For k = 3 it gets interesting. Let me try n = 4.

```text
all sequences with 1, 2, 3                      3^4 = 81
without the 1:  only 2 and 3                    2^4 = 16
without the 2:  only 1 and 3                    2^4 = 16
without the 3:  only 1 and 2                    2^4 = 16

81 - 48 = 33     but  1 1 1 1  misses the 2 and the 3, so it was
                 subtracted twice.  The same for 2 2 2 2 and 3 3 3 3.
33 + 3  = 36
```

**Me:** So 36. The bad sequences are easy to count, but they overlap.

**Interviewer:** That's the core of it. Think about a large k as well.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | One loop with some multiplications per step is fine. |
| k ≤ n | Up to 10^6 different numbers, so n · k can be 10^12. That's too much. |
| Every number at least once | The opposite, "some number is missing", is easier to count. |
| Modulo 10^9 + 7 | A prime. Dividing by factorials works with inverses. |
| Time limit 1 s | About 10^8 simple steps by a rough rule. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Order matters | I count sequences, with powers like k^n, and not collections. |
| A number may appear many times | Only the numbers 1 to k that are missing make a sequence bad. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| One line with n first and k second | Mixing them up would give a wrong answer without a crash. |
| The remainder must be between 0 and 10^9 + 6 | My formula has subtractions, so I must take care of the sign. |

### Edge cases I will keep in mind

- n = k = 1: the answer is 1.
- k = 1 with a longer sequence: the answer is 1.
- k = n: the answer is n!.
- k = 2: the answer is 2^n − 2.
- n = k = 10^6: the largest input.

## 4. Think out loud: from first idea to best solution

> "Listing all sequences is the definition. Then I notice that for the future only the number of different values matters, not which ones they are. That gives a table with n · k steps. It's still too slow for 10^6. So I turn the question around and count the sequences in which something is missing."

### Approach 1: List all sequences (too slow)

#### What I say out loud

> "I choose the elements one after the other. I remember which numbers have appeared. At the end I check if all k are there."

#### Intuition

Each place has k choices. So the choices form a tree. For Example 2 it has 8 leaves:

```mermaid title="n = 3, k = 2: each arrow adds a number, each leaf shows if both numbers appeared"
flowchart TD
    R["empty: 6"] -->|1| A["1: 3"]
    R -->|2| B["2: 3"]
    A -->|1| C["1 1: 1"]
    A -->|2| D["1 2: 2"]
    B -->|1| E["2 1: 2"]
    B -->|2| F["2 2: 1"]
    C -->|1| C1["111: 0"]
    C -->|2| C2["112: 1"]
    D -->|1| D1["121: 1"]
    D -->|2| D2["122: 1"]
    E -->|1| E1["211: 1"]
    E -->|2| E2["212: 1"]
    F -->|1| F1["221: 1"]
    F -->|2| F2["222: 0"]
```

The number behind the colon is how many valid sequences begin like this. Notice that `1 2` and `2 1` have the same value, 2. The same holds for `1 1` and `2 2`.

#### Algorithm

1. `extend(count, used)`: `count` elements are chosen, and `used` has one bit for each number that has appeared.
2. If `count` is n: return 1 if `used` has k bits, otherwise 0.
3. Otherwise add up the results for all k choices of the next element.

#### Why it is correct

Every sequence is one way from the top to a leaf, and each leaf checks the condition of the statement.

#### Dry run

Example 2. These are the calls that aren't leaves, in the order in which they finish.

| Sequence so far | Numbers used | Values of the two next calls | Returns |
|---|---|---|---|
| `1 1` | 1 | 0 + 1 | 1 |
| `1 2` | 1, 2 | 1 + 1 | 2 |
| `1` | 1 | 1 + 2 | 3 |
| `2 1` | 1, 2 | 1 + 1 | 2 |
| `2 2` | 2 | 1 + 0 | 1 |
| `2` | 2 | 2 + 1 | 3 |
| empty | none | 3 + 3 | **6** |

#### Java code

```java title="Approach 1: list all sequences (only for small n and k)"
import java.util.Scanner;

public class Main {
    static int n, k;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        n = in.nextInt();
        k = in.nextInt();
        System.out.println(extend(0, 0) % 1_000_000_007);
    }

    /** How many valid sequences begin with the count values chosen so far; used has a bit for each value in them. */
    static long extend(int count, int used) {
        if (count == n) return Integer.bitCount(used) == k ? 1 : 0;
        long total = 0;
        for (int v = 0; v < k; v++) total += extend(count + 1, used | (1 << v));
        return total;
    }
}
```

`1 << v` is the number that has only bit v. The operator `|` adds this bit to the set. `Integer.bitCount` counts the bits (see [[a13-bitmasking|Bitmasking]]).

#### Time complexity

**O(k^n)** for k ≥ 2. There are k^n leaves, and fewer than k^n calls above them. (For k = 1 there are n + 1 calls.) For Example 1, I counted 5461 calls. For n = k = 10 there would be more than 10^10.

#### Space complexity

**O(n)** for the recursion.

#### The bridge to the next approach

> "In the tree, `1 2` and `2 1` lead to the same number. So do `1 1` and `2 2`. It doesn't matter which numbers have appeared, only how many different ones. So I can put all beginnings with the same length and the same number of different values together."

### Approach 2: Count by the number of different values (too slow)

#### What I say out loud

> "Let `ways[j]` be the number of sequences of the current length with exactly j different values. I add one element. It's either one of the j old values, or one of the k − j new ones."

#### Intuition

Think of a counter that shows how many different numbers I've seen. For k = 4:

```mermaid title="k = 4: each circle is the number of different values so far"
flowchart LR
    S0((0)) -->|"4 new"| S1((1))
    S1 -->|"3 new"| S2((2))
    S2 -->|"2 new"| S3((3))
    S3 -->|"1 new"| S4((4))
    S1 -->|"1 old"| S1
    S2 -->|"2 old"| S2
    S3 -->|"3 old"| S3
    S4 -->|"4 old"| S4
```

Every element of the sequence is one arrow. The number on the arrow says how many values lead there. Notice that at each circle the numbers going out add up to 4. The answer counts all walks with n arrows from 0 to 4.

#### Algorithm

1. Start with the empty sequence: `ways[0] = 1`.
2. For each new element, and for j from k down to 1: `ways[j] = ways[j] * j + ways[j - 1] * (k - j + 1)`.
3. Set `ways[0] = 0`, since a sequence with at least one element has at least one value.
4. After n elements, print `ways[k]`.

#### Why it is correct

Remove the last element of a sequence with j different values. If its value also appears earlier, the shorter sequence has j different values, and there were j choices for the last element. Otherwise the shorter one has j − 1, and there were k − (j − 1) choices. These cases don't overlap and cover everything.

The loop goes downwards, because `ways[j - 1]` must still be the value for the shorter length.

#### Dry run

Example 1, n = 6, k = 4.

| Length | ways[1] | ways[2] | ways[3] | ways[4] |
|---|---|---|---|---|
| 1 | 4 | 0 | 0 | 0 |
| 2 | 4 | 12 | 0 | 0 |
| 3 | 4 | 36 | 24 | 0 |
| 4 | 4 | 84 | 144 | 24 |
| 5 | 4 | 180 | 600 | 240 |
| 6 | 4 | 372 | 2160 | **1560** |

For example, 1560 = 240 · 4 + 600 · 1. Each line adds up to 4^length, for the last one 4096.

For Example 2, the lines are `2 0`, `2 2` and `2 6`, so the answer is 6.

#### Java code

```java title="Approach 2: count by the number of different values (only for small n * k)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        System.out.println(countByDistinct(n, k));
    }

    static long countByDistinct(int n, int k) {
        long[] ways = new long[k + 1];                          // ways[j] = sequences with exactly j different values
        ways[0] = 1;                                            // the empty sequence
        for (int length = 1; length <= n; length++) {
            for (int j = k; j >= 1; j--) {                      // downwards: ways[j - 1] is still the old one
                ways[j] = (ways[j] * j + ways[j - 1] * (k - j + 1)) % MOD;
            }
            ways[0] = 0;                                        // a non-empty sequence uses at least one value
        }
        return ways[k];
    }
}
```

#### Time complexity

**O(n · k)**. For n = k = 10^6 that is 10^12 steps, hours by the rough rule of 10^8 steps per second.

#### Space complexity

**O(k)**: one line of the table.

#### The bridge to the next approach

> "The table counts the sequences with 1, 2, 3 different values too, for each length. I need only one number at the end. In section 3 I computed k = 3 with a few powers: all sequences, minus those without one number, plus those without two. No table was needed, only the powers 3^4, 2^4 and 1^4. Can I do this for any k?"

### Approach 3: Ban groups of numbers, add and subtract (recommended)

#### What I say out loud

> "I start with all k^n sequences. For each number I subtract the sequences without it. Sequences that miss two numbers are subtracted twice, so I add them back for each pair, and so on. The numbers all play the same role. So for each group size i I need one term: C(k, i) groups times (k − i)^n sequences."

#### Intuition

This is **inclusion-exclusion**. [[cses-prime-multiples|Prime Multiples]] explains it with divisibility. Here the bad properties are "1 is missing", "2 is missing", up to "k is missing".

Let me say precisely what I count. I choose a group of banned numbers. Then I count all sequences without any banned number. Other numbers may be missing too, I don't care. With i banned numbers, k − i are left for each of the n places. That's (k − i)^n sequences.

Why do the signs work? I look at single sequences for k = 4, and count how often each one appears in the sum.

```text
sequence       missing    banned 0   banned 1   banned 2   sum
1 3 1 4 3 2    nothing       +1                             1
1 3 1 4 3 3    2             +1         -1                  0
1 3 1 3 3 3    2, 4          +1         -2         +1       0
```

Notice the last line. The sequence is in the lists "without 2" and "without 4", and also in the list "without 2 and 4". Only the valid sequence is left with a 1.

**The number of groups.** There are 2^k groups, far too many to visit. But all groups of the same size give the same count. So k + 1 terms are enough, with the binomial coefficient C(k, i) as the number of groups.

#### Algorithm

1. Fill the tables `fact` and `inverse`, up to k. `inverse[i]` is the number that replaces a division by i! modulo p. See [[cses-binomial-coefficients|Binomial Coefficients]].
2. For `banned` from 0 to k − 1: compute the term C(k, banned) · (k − banned)^n.
3. Add it if `banned` is even. If it's odd, add `MOD - term` instead of subtracting.
4. Print the sum modulo p.

I can leave out `banned = k`: no number is left, so there are 0^n = 0 sequences.

#### Why it is correct

Take one sequence and let m be the count of numbers that are missing in it. It is counted for each banned group that contains only missing numbers.

- If m = 0, only the empty group fits. The sequence counts +1.
- If m ≥ 1, choose one missing number, say v. Put the groups in pairs: a group without v, and the same group with v added. Both fit. Their sizes differ by one, so one of them counts +1 and the other one −1. All pairs cancel, and the sequence counts 0.

So the sum is the number of valid sequences. The group of all k numbers never fits, because a sequence with n ≥ 1 elements can't miss everything.

**The 30-second version to say to the interviewer:**

> "Counting sequences without certain numbers is easy: if i numbers are banned, there are (k minus i) to the n. So I use inclusion-exclusion over the missing numbers. There are k choose i groups of size i, all with the same count, and the sign alternates. A sequence that misses something cancels out, because I can pair each banned group with and without one fixed missing number. That's k terms, each with one fast power, so about 27 million multiplications for n = k = 10^6."

#### Dry run

Example 1, n = 6, k = 4.

| banned | C(4, banned) | Numbers left | (4 − banned)^6 | Term | total |
|---|---|---|---|---|---|
| 0 | 1 | 4 | 4096 | + 4096 | 4096 |
| 1 | 4 | 3 | 729 | − 2916 | 1180 |
| 2 | 6 | 2 | 64 | + 384 | 1564 |
| 3 | 4 | 1 | 1 | − 4 | **1560** |

Example 2, n = 3, k = 2: 1 · 8 = 8, then 2 · 1 = 2 is subtracted. That leaves **6**.

#### Java code

```java title="Approach 3: ban groups of numbers, add and subtract (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        long[] fact = new long[k + 1], inverse = new long[k + 1];
        fact[0] = 1;
        for (int i = 1; i <= k; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[k] = power(fact[k], MOD - 2);
        for (int i = k; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        long total = 0;
        for (int banned = 0; banned < k; banned++) {
            long choices = fact[k] * inverse[banned] % MOD * inverse[k - banned] % MOD;
            long term = choices * power(k - banned, n) % MOD;   // sequences without the banned values
            total += banned % 2 == 0 ? term : MOD - term;
        }
        System.out.println(total % MOD);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(k log n)**. There are k terms with one fast power each. For n = 10^6, the fast power makes 20 squarings and 7 further multiplications (see [[cses-exponentiation|Exponentiation]]). So for k = 10^6 there are 27 million multiplications for the powers and about 5 million for the rest.

On my laptop, the whole program took about 0.12 seconds for n = k = 10^6 (four runs with JDK 17, including the start of the JVM).

#### Space complexity

**O(k)**: two tables of `long` values, 16 MB for k = 10^6.

#### The bridge to the next approach

> "This is what I hand in. The largest part of the work is a million fast powers with the same exponent. If I know 2^n and 3^n, then I also know 6^n, because it's their product. So only prime numbers need a real power."

### Alternative: Fast powers only for prime numbers

#### What I say out loud

> "The power of a product is the product of the powers. So I compute v^n with a fast power only if v is a prime. For all other numbers I multiply two known results. A sieve visits each number once and gives me the two factors."

#### Intuition

6^n = 2^n · 3^n, and 12^n = 2^n · 6^n. To use this, I need for each v one split into two smaller factors. The **linear sieve** finds it: each number that isn't a prime is reached exactly once, as its smallest prime times the rest. (The normal sieve is explained on [[cses-counting-divisors|Counting Divisors]].)

```text
k = 12
v = 2   prime, power by squaring      reaches 2·2 = 4
v = 3   prime, power by squaring      reaches 2·3 = 6,  3·3 = 9
v = 4   known                         reaches 2·4 = 8,  then stops
v = 5   prime, power by squaring      reaches 2·5 = 10
v = 6   known                         reaches 2·6 = 12, then stops
7, 11   primes; everything else is already known
```

Notice that v = 4 stops after the prime 2. The number 3 · 4 = 12 has the smallest prime 2, so it will be reached as 2 · 6.

#### Algorithm

1. Go through v = 2 to k. If `result[v]` is still 0, then v is a prime: compute its power and store v in the list of primes.
2. For each known prime p with p · v ≤ k: `result[p * v] = result[p] * result[v]`. Stop after the first p that divides v.
3. Use the table in the sum of Approach 3.

#### Why it is correct

Let c be a number that isn't a prime, p its smallest prime, and v = c / p. Then v < c, and no prime smaller than p divides v. So the loop for v doesn't stop before p, and it sets `result[c]`. A power of a number below 10^9 + 7 is never 0 modulo this prime. So the 0 safely means "not known yet", and it stays 0 exactly for primes.

#### Dry run

Example 1, n = 6, k = 4: the prime 2 gets 2^6 = 64. It reaches 4 and stores 64 · 64 = 4096. The prime 3 gets 729. The sum uses the same powers as before and prints **1560**.

#### Java code

```java title="Alternative: fast powers only for prime numbers"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        long[] powers = allPowers(k, n);
        long[] fact = new long[k + 1], inverse = new long[k + 1];
        fact[0] = 1;
        for (int i = 1; i <= k; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[k] = power(fact[k], MOD - 2);
        for (int i = k; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        long total = 0;
        for (int banned = 0; banned < k; banned++) {
            long term = fact[k] * inverse[banned] % MOD * inverse[k - banned] % MOD * powers[k - banned] % MOD;
            total += banned % 2 == 0 ? term : MOD - term;
        }
        System.out.println(total % MOD);
    }

    /** result[v] = v^n modulo MOD for v = 1..k. Only prime numbers need a fast power. */
    static long[] allPowers(int k, int n) {
        long[] result = new long[k + 1];                        // 0 = not known yet
        int[] prime = new int[k + 1];
        int primes = 0;
        result[1] = 1;
        for (int v = 2; v <= k; v++) {
            if (result[v] == 0) {                               // no smaller number has reached v: a prime
                prime[primes++] = v;
                result[v] = power(v, n);
            }
            for (int i = 0; i < primes && (long) prime[i] * v <= k; i++) {
                result[prime[i] * v] = result[prime[i]] * result[v] % MOD;
                if (v % prime[i] == 0) break;                   // prime[i] is the smallest prime of v
            }
        }
        return result;
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(k + π(k) · log n)**, where π(k) is the number of primes up to k. For k = 10^6 there are 78,498 primes. So there are about 2.1 million multiplications for the powers and fewer than one million products, instead of 27 million. As the number of primes is about k / ln k, this is O(k) as long as log n isn't much larger than log k. With k near n, the whole solution is linear.

On my laptop, the largest input took about 0.08 seconds instead of 0.12, measured in the same way. So there is little to gain here.

#### Space complexity

**O(k)**: two tables more, the powers and the primes.

## 5. Comparison table

n = length of the sequence, k = number of values, π(k) = number of primes up to k. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all sequences (too slow) | O(k^n) | O(k^n) | O(n) |
| 2. Number of different values (too slow) | O(n · k) | O(n · k) | O(k) |
| 3. Ban groups of numbers | O(k log n) | O(k log n) | O(k) |
| Alternative: powers from primes | O(k + π(k) log n) | O(k + π(k) log n) | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all sequences (too slow) | It is the definition | Ends at a few million sequences | To check the others |
| 2. Number of different values (too slow) | Only additions and multiplications, any modulus | 10^12 steps | If n · k is at most about 10^8, or if all k are needed |
| 3. Ban groups of numbers | One short loop | Signs, inverses | The answer |
| Alternative: powers from primes | Fewer multiplications | More code | If there are many more terms, or as an extra remark |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The formula has one line, and the proof takes half a minute.

**Is it optimal?** Not quite. The alternative saves the factor log n for most numbers. I don't know a much better way for a general k. For the limits here, both are far below one second.

**When another one is better in practice:** if the modulus isn't a prime, the inverses may not exist. Then Approach 2 is safe for small n · k. It also gives the results for all numbers of different values at once.

**Where to stop:** after Approach 3. Mention the prime idea in one sentence, and write it only if the interviewer asks for it.

## 7. Interview script: code it and test it

### What I say while coding

> "The tables go up to k, not to n, because the binomial coefficients are C(k, i)."

> "`banned` is the number of forbidden values. `k - banned` values are left, and each of the n places has that many choices. So the base is `k - banned` and the exponent is n."

> "For an odd number I add `MOD - term`. That keeps the sum positive."

> "`total` doesn't need a remainder in each step. It's at most 10^6 terms of 10^9, so 10^15."

### Testing out loud

**The normal case, `6 4`:** traced above. It prints `1560`. Correct.

**`1 1`:** one term, 1 · 1^1 = 1. It prints `1`. Correct.

**k = 1, `5 1`:** one term, 1 · 1^5 = 1. It prints `1`. Correct.

**k = n, `4 4`:** 256 − 324 + 96 − 4. After the second term the sum is negative, −68. The program holds 999999939, which is the same modulo p. At the end it prints `24`, which is 4!. Correct.

**k = 2, `4 2`:** 16 − 2 = `14`. Correct.

**The largest case, `1000000 1000000`:** it prints `641102369`. That must be 10^6! modulo p. My tests compute this factorial separately, and it agrees. It's also an official test.

**Official tests:** the site stores all 11 CSES tests, and Approach 3 and the alternative pass all of them. Approach 2 passes the eight with n up to 500. Approach 1 passes the seven smallest, up to `10 4`. I didn't run these two on the others. My own tests compare with a separate table up to n = 300, and with exact formulas for k = 1, 2, n − 2, n − 1 and n at n = 10^6.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order matters, k = 1, k = 2, k = n |
| Listing | 3 min | The tree for `3 2` |
| Different values | 6 min | Old or new value, n · k |
| Missing numbers | 9 min | k = 3 by hand, the formula, the proof |
| Code | 7 min | Tables, one loop, fast power |
| Test | 5 min | `6 4`, `4 4`, k = 1 |
| Challenges and follow-ups | 10 min | Signs, Stirling numbers, faster powers |
| Reserve | 2 min | |

**Where the time should go:** into k = 3 by hand. The three sequences that were subtracted twice show the whole principle.

**If you get stuck:**

1. Solve k = 2 and k = 3 with words: "all, minus those without …". Then write the general term.
2. If you aren't sure about the signs, test the formula with `3 2`. It must be 6.
3. If inclusion-exclusion doesn't come to you, offer the table with n · k steps. It is a correct solution for n up to about 10^4, and you can use it to test the formula.

## 9. Interviewer challenges

### About the formula

#### Why does a sequence that misses three numbers cancel out?

**What they are testing:** whether you can prove the alternating sum.

**How to reason:** look at the groups made from the three missing numbers.

**What I say:** "Say it misses 2, 5 and 7. It's counted for each banned group inside {2, 5, 7}, and there are eight of them. I pair each group without the 2 with the same group plus the 2. One of the two has an odd size, the other one an even size. So they cancel, and nothing is left. This needs at least one missing number. For a valid sequence, there's only the empty group, and it has no partner."

**Nuance:** in numbers it's 1 − 3 + 3 − 1 = 0. The pairing shows that this works for every count of missing numbers.

#### Why not place each number once and fill the rest freely?

**What they are testing:** a typical counting trap.

**How to reason:** try to find one sequence that is built in two ways.

**What I say:** "That idea chooses k places for the numbers 1 to k, in any order, and fills the other places with anything. It counts too much. For `1 1 2` with k = 2, the place for the required 1 can be the first or the second. So this sequence is built twice. For `3 2` the formula gives 3 · 2 · 2 = 12 instead of 6."

**Nuance:** for Example 1, that idea gives C(6, 4) · 4! · 4^2 = 5760, more than all 4096 sequences. A result above the total is a quick warning sign.

#### Is there a name for these numbers?

**What they are testing:** general knowledge, and the link to groups without names.

**How to reason:** each value stands for a group of places.

**What I say:** "A valid sequence puts the n places into k non-empty groups, one group per value. If the groups had no names, I'd have to divide by k!. The result is called a Stirling number of the second kind. So the answer here is k! times this Stirling number."

**Nuance:** functions that reach every value are also called surjective or onto. An interviewer may use this word for the same question.

### About the speed

#### A million fast powers in one second: is that safe?

**What they are testing:** whether you count operations before you worry.

**How to reason:** multiplications per power times the number of powers.

**What I say:** "The exponent is at most 10^6, which has 20 bits. So a power costs at most 20 squarings and up to 20 further multiplications. For n = 10^6 it's 27 together. A million of them are 27 million multiplications with a remainder. That fits."

**Nuance:** n = 10^6 isn't the worst case. The exponent 983,039 has 20 bits, and 19 of them are ones. With k = n that's about 38 million multiplications, the most for any legal input. This still fits.

## 10. Follow-up questions the interviewer might ask

**"Count the sequences with exactly j different values out of k."**
Choose which j values appear, then solve the original problem for them: C(k, j) · answer(n, j). O(k + j log n) time, O(k) space.

**"In how many ways can n different people form k groups without names?"**
Divide the answer by k!, by multiplying with `inverse[k]`. O(k log n) time, O(k) space.

**"Every value must appear at least twice."**
Look at the last element. If its value appears three or more times, remove the element: j · w[i − 1][j]. If it appears exactly twice, choose the place of its partner and remove both: j · (i − 1) · w[i − 2][j − 1]. O(n · k) time, O(k) space with three lines.

**"Give the answers for all k from 1 to n."**
Computing each one separately costs O(n² log n). Written with factorials, the sum is a product of two polynomials: one has the coefficients (−1)^i / i!, the other one has v^n / v!. A fast convolution gives all answers in O(n log n) time and O(n) space. [[cses-apples-and-bananas|Apples and Bananas]] explains the convolution. The modulus 10^9 + 7 needs extra care there.

**"What if n is up to 10^18, and k stays at 10^6?"**
Only the powers change: 60 squarings instead of 20. By Fermat's theorem, I could also reduce the exponent modulo p − 1 first. See [[cses-exponentiation-ii|Exponentiation II]]. O(k log n) time, O(k) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping after the first subtraction.** For `6 4` this gives 1180 instead of 1560 (verified). Example 2 still comes out right, because with two numbers nothing overlaps.
- **Placing each value once and filling the rest.** It counts many sequences several times: 12 instead of 6 for `3 2`.
- **Forgetting the number of groups.** Without C(k, i), `6 4` gives 3430 (verified).
- **Reading (k − i)^n as "exactly i numbers are missing".** It means that at least the banned ones are missing.

### Implementation mistakes

> [!MISTAKE] Subtracting without repairing the sign
> With `-term` and `%`, the program prints `-389564279` instead of 610435728 for `500 100` (verified). The small tests up to `10 4` all stay right, because their sums never leave the normal range.

- **Mixing up base and exponent.** `power(n, k - banned)` gives `624` for `6 4` (verified).
- **Filling the table of Approach 2 upwards.** Then `ways[j - 1]` already belongs to the new length. `3 2` gives `14`, more than all 8 sequences (verified).
- **Leaving `ways[0]` at 1.** Then new sequences start again at every length. `3 2` gives `8` instead of 6 (verified).
- **Using an `int` for the product of two remainders.** It needs up to 60 bits.

## 12. Pattern recognition

**The pattern:** "each one at least once" is counted through "these ones not at all", with alternating signs (inclusion-exclusion). If all things play the same role, one term per group size is enough.

**Signals in the problem statement:**

- "At least once", "every", "no one is left out".
- Counting with a banned group is a plain power or product.
- All items are interchangeable, so only the size of the group matters.

**Related problems in this list:**

- [[cses-prime-multiples|Prime Multiples]]: inclusion-exclusion where every group has its own count.
- [[cses-christmas-party|Christmas Party]]: nobody gets their own gift, also with alternating signs.
- [[cses-counting-permutations|Counting Permutations]]: inclusion-exclusion over forbidden neighbours.
- [[cses-binomial-coefficients|Binomial Coefficients]]: the tables used here.
- [[cses-exponentiation|Exponentiation]]: the fast power.
- [[cses-grid-completion|Grid Completion]]: the same signs in a harder setting.

**Takeaway:** if "all of them appear" is hard, ask how many objects avoid a fixed group. If that's easy, inclusion-exclusion does the rest.

## 13. 60-second revision card

**Key insight:** with i banned values there are (k − i)^n sequences, and C(k, i) such groups. Alternating signs remove every sequence that misses something.

**Invariant:** after the terms for 0 to i, every sequence that misses at most i values is counted correctly: 1 if it is valid, 0 if not.

**Complexity:** O(k log n) time, O(k) space.

**Code skeleton:**

```java title="Counting Sequences by inclusion-exclusion"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        long[] fact = new long[k + 1], inverse = new long[k + 1];
        fact[0] = 1;
        for (int i = 1; i <= k; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[k] = power(fact[k], MOD - 2);
        for (int i = k; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;
        long total = 0;
        for (int banned = 0; banned < k; banned++) {
            long term = fact[k] * inverse[banned] % MOD * inverse[k - banned] % MOD * power(k - banned, n) % MOD;
            total += banned % 2 == 0 ? term : MOD - term;
        }
        System.out.println(total % MOD);
    }

    static long power(long base, long e) {
        long result = 1;
        for (; e > 0; e >>= 1, base = base * base % MOD) if ((e & 1) == 1) result = result * base % MOD;
        return result;
    }
}
```

**Main traps:**

- Base `k - banned`, exponent n.
- Tables up to k.
- `MOD - term` for odd groups.
- k = 1 gives 1, k = n gives n!.

**What to say in one breath:** "The answer is the sum over i of minus one to the i, times k choose i, times k minus i to the n. I ban i values and count the sequences without them. A sequence that misses something cancels, since I can pair the groups with and without one missing value. That's k fast powers, about 27 million multiplications."
