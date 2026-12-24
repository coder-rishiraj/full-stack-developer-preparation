---
problemId: cses-prime-multiples
title: Prime Multiples
source: cses
sourceUrl: https://cses.fi/problemset/task/2185
difficulty: medium
patterns: [mathematics, inclusion-exclusion, bitmask, recursion]
relatedLessons: [a13-bitmasking, a1-recursion, a9-subsets, a9-pruning, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a whole number n and k different prime numbers. Count how many of the numbers 1, 2, …, n are divisible by at least one of these primes. A prime is a number greater than 1 that is divisible only by 1 and itself.

**Example 1** (the CSES example)

- Input: `20 2`, then `2 5`
- Output: `12`
- Why: these are 2, 4, 5, 6, 8, 10, 12, 14, 15, 16, 18, 20. The numbers 10 and 20 are divisible by both primes, but they count only once.

**Example 2** (an extra example)

- Input: `30 3`, then `2 3 5`
- Output: `22`
- Why: only 1, 7, 11, 13, 17, 19, 23 and 29 are not divisible by any of the three. That leaves 30 − 8 = 22.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^18.
- 1 ≤ k ≤ 20.
- 2 ≤ a_i ≤ n for each prime a_i, and the primes are distinct.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Compare the two limits: n is gigantic, but k is tiny.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve n = 20 with the primes 2 and 5 on paper, without listing the numbers.
3. Do the same for n = 30 with 2, 3 and 5. Check your result by listing.
4. Think about which products of primes you need, and how large they can get.
5. Test with n = 10^18 and the first 20 primes. The answer is 872202319624080142.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The multiples of 2 up to n are easy to count: n / 2, rounded down. The same for 5. If you add both counts, which numbers did you count too often, and how many of them are there?

> [!HINT] Hint 2: the kind of tool you need
> Add the counts for single primes, subtract the counts for all pairs, add the counts for all triples, and so on. This is called inclusion-exclusion. With 20 primes there are about a million groups. The numbers divisible by all primes of a group are the multiples of their product.

> [!HINT] Hint 3: almost the whole plan
> Count each number only at its largest prime from the list. For the prime p with q = n / p, there are q multiples. Take away those that also have a larger prime of the list. These are p · t with t ≤ q, where t has a larger prime. So it's the same question again, with q instead of n and only the later primes. This is a short recursion. It stops when q is 0.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 12, Example 2 gives 22
- [ ] n = 7 with 5, 7, 3 gives 4
- [ ] One prime that equals n gives 1
- [ ] The product of my primes never overflows
- [ ] I can explain why a number with three of the primes is counted exactly once

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the numbers from 1 to n that have at least one of the given primes as a divisor. A number with several of them counts once?

**Interviewer:** Once. In the example, 10 is in the list only once.

**Me:** n goes up to 10^18. So I can't look at the numbers, I have to calculate. The multiples of one prime p are p, 2p, 3p, and so on, so there are n / p of them, rounded down. Let me do Example 1 with that.

```text
multiples of 2 up to 20:   2  4  6  8 10 12 14 16 18 20      10 numbers
multiples of 5 up to 20:         5    10       15    20       4 numbers
in both lists:                        10             20       2 numbers

10 + 4 = 14, but 10 and 20 were counted twice:  14 - 2 = 12
```

**Me:** The numbers in both lists are the multiples of 2 · 5 = 10. There are 20 / 10 = 2. So the overlap can be calculated too. Is it important that the given numbers are primes?

**Interviewer:** What do you think?

**Me:** I used it right now. "Divisible by 2 and by 5" means "divisible by 10" because they are different primes. With 4 and 6 that would be wrong: 12 is divisible by both, but not by 24. Are the primes sorted?

**Interviewer:** Don't rely on it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^18 | No loop over the numbers. It fits into a `long`, whose limit is about 9.2 · 10^18. But a product of two such numbers doesn't. |
| k ≤ 20 | There are 2^20 = 1,048,576 groups of primes. Going through all groups is possible. |
| Distinct primes | Divisible by several of them means divisible by their product. |
| a_i ≤ n | Each prime has at least one multiple, so the answer is at least 1. |
| Time limit 1 s | About a million groups with some steps each. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A number with several primes counts once | Adding up the multiples isn't enough. |
| The primes come in any order | If my program needs an order, it must sort. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may trust that the numbers are primes | The statement guarantees it. Testing numbers near 10^18 for being prime would be a problem of its own. |
| The number 1 is never counted | No prime divides 1. |

### Edge cases I will keep in mind

- One prime that is equal to n: only one number counts.
- The smallest input, n = 2 with the prime 2.
- Primes in unsorted order.
- Primes so large that no product of two is ≤ n.
- n = 10^18 with the first 20 primes, where most groups matter.

## 4. Think out loud: from first idea to best solution

> "Testing each number is the definition, but n is far too large. The multiples of a single prime can be calculated. The problem is only the overlap. Inclusion-exclusion corrects it group by group. After that I look for a way to give every number one fixed place, so that nothing has to be corrected."

### Approach 1: Test every number (too slow)

#### What I say out loud

> "For each number from 1 to n, I try the primes. As soon as one divides the number, I count it and go on."

#### Intuition

This is the statement as a program. It counts nothing twice, because it asks once per number.

#### Algorithm

1. For each number from 1 to n: test the primes one after the other.
2. If one of them divides the number, add 1 and stop testing.

#### Why it is correct

It checks the condition of the statement for every number in the range.

#### Dry run

Example 1, n = 20, primes 2 and 5.

| Numbers | Test with 2 | Test with 5 | total after them |
|---|---|---|---|
| 1 | no | no | 0 |
| 2 | yes | not needed | 1 |
| 3 | no | no | 1 |
| 4 | yes | not needed | 2 |
| 5 | no | yes | 3 |
| 6 to 10 | yes for 6, 8, 10 | no for 7 and 9 | 6 |
| 11 to 15 | yes for 12, 14 | yes for 15 | 9 |
| 16 to 20 | yes for 16, 18, 20 | no for 17 and 19 | **12** |

#### Java code

```java title="Approach 1: test every number (only for small n)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        long n = in.nextLong();
        int k = in.nextInt();
        long[] prime = new long[k];
        for (int i = 0; i < k; i++) prime[i] = in.nextLong();

        long total = 0;
        for (long number = 1; number <= n; number++) {
            if (hasDivisor(number, prime)) total++;
        }
        System.out.println(total);
    }

    static boolean hasDivisor(long number, long[] prime) {
        for (long p : prime) {
            if (number % p == 0) return true;
        }
        return false;
    }
}
```

`Scanner` is good enough here, because there are at most 22 numbers to read.

#### Time complexity

**O(n · k)**. For n = 10^18, even one step per number would take centuries at a rough 10^8 steps per second.

#### Space complexity

**O(k)** for the primes.

#### The bridge to the next approach

> "The loop finds out what I already know: every second number is a multiple of 2. The count of multiples is one division. If I add these counts for all primes, numbers with two primes are counted twice. So I have to correct for the overlap. For two primes, I subtract the multiples of the product. What happens with three?"

### Approach 2: Add and subtract groups of primes

#### What I say out loud

> "I go through all non-empty groups of primes. For a group, I count the numbers divisible by all primes of the group. That's n divided by the product. Groups with an odd number of primes are added, groups with an even number are subtracted. I number the groups by the bits of an integer."

#### Intuition

**Three primes.** Take n = 30 with 2, 3 and 5. I add the single counts: 15 + 10 + 6 = 31. That's more than 30, so something was counted too often. The number 6 has two of the primes and was counted twice. The number 30 has all three and was counted three times.

Now I subtract the pairs. The multiples of 6 are 5 numbers, of 10 they are 3, of 15 they are 2. That gives 31 − 10 = 21. Let me check single numbers:

```text
number   primes in it   singles    pairs     triple   counted
4        2                +1                             1
6        2, 3             +2         -1                  1
30       2, 3, 5          +3         -3        +1        1
```

Notice the 30. After the pairs, it is counted 3 − 3 = 0 times, so it's missing. Therefore the triple must be added again: 21 + 1 = 22. This method is called **inclusion-exclusion**: include the single ones, exclude the pairs, include the triples, and so on.

**All groups.** I need a way to go through all groups of up to 20 primes. I write a group as a number in binary, and bit i says if prime i is in the group. This is called a **bitmask** (see [[a13-bitmasking|Bitmasking]]). For three primes, the numbers 1 to 7 are all non-empty groups:

```text
group   bits    primes     product   30 / product   sign   total
1       001     2             2           15          +       15
2       010     3             3           10          +       25
3       011     2, 3          6            5          -       20
4       100     5             5            6          +       26
5       101     2, 5         10            3          -       23
6       110     3, 5         15            2          -       21
7       111     2, 3, 5      30            1          +       22
```

In Java, `1 << i` is the number that has only bit i. The test `(group & (1 << i)) != 0` asks if bit i is set in the group. And `Integer.bitCount(group)` is the number of ones.

**The product can be too large.** The first 20 primes multiplied together are far beyond the limit of a `long`. If the product is larger than n, there is no multiple up to n, so the group adds 0. I must notice this before I multiply. The condition `product * p > n` can be written without a product: `product > n / p`.

#### Algorithm

1. For each `group` from 1 to 2^k − 1:
2. Multiply the primes whose bit is set. If the product would be larger than n, the group has 0 multiples.
3. Otherwise it has `n / product` multiples. Add them if the group has an odd number of primes, and subtract them otherwise.

#### Why it is correct

**One group.** A number is divisible by several distinct primes exactly if it's divisible by their product, because its prime factorisation must contain each of them. (Factorisation is explained on [[cses-counting-divisors|Counting Divisors]].) So the group counts the multiples of the product up to n.

**The sum.** Look at one number m, and let j be how many of the given primes divide it. The number m is counted in every group that uses only these j primes.

- If j = 0, no group counts m. It adds 0.
- If j ≥ 1, choose one of its primes, say p. Put the groups in pairs: a group without p, and the same group with p added. One of the two is odd and the other one is even, so they cancel each other. This includes the empty group, whose partner is {p}. But the empty group isn't in my sum. So exactly one thing is left over: the group {p} alone, with the sign plus. So m is counted once.

**The guard.** `product > n / p` with a rounded-down division means: product is not among the numbers t with t · p ≤ n. So product · p > n. No overflow can happen, because I multiply only if the result is at most n.

#### Dry run

Example 1, n = 20, primes 2 and 5.

| group | bits | Primes | Product | n / product | total |
|---|---|---|---|---|---|
| 1 | 01 | 2 | 2 | 10 | 10 |
| 2 | 10 | 5 | 5 | 4 | 14 |
| 3 | 11 | 2, 5 | 10 | 2, subtract | **12** |

The seven groups of Example 2 are in the table above.

#### Java code

```java title="Approach 2: add and subtract groups of primes"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        long n = in.nextLong();
        int k = in.nextInt();
        long[] prime = new long[k];
        for (int i = 0; i < k; i++) prime[i] = in.nextLong();

        long total = 0;
        for (int group = 1; group < 1 << k; group++) {      // every non-empty group of primes
            long multiples = multiplesOfAll(group, prime, n);
            if (Integer.bitCount(group) % 2 == 1) total += multiples;
            else total -= multiples;
        }
        System.out.println(total);
    }

    /** How many of 1..n are divisible by every prime of the group. */
    static long multiplesOfAll(int group, long[] prime, long n) {
        long product = 1;
        for (int i = 0; i < prime.length; i++) {
            if ((group & (1 << i)) == 0) continue;          // prime i is not in the group
            if (product > n / prime[i]) return 0;           // product * prime[i] would be larger than n
            product *= prime[i];
        }
        return n / product;
    }
}
```

#### Time complexity

**O(2^k · k)**. For k = 20 there are 1,048,575 groups, and each one looks at 20 bits. That's 21 million bit tests. For the first 20 primes and n = 10^18, I counted 10,461,203 divisions `n / prime[i]`. So this approach fits into the limit.

**Can `total` overflow?** For n = 10^18 and the first 20 primes, I recorded all values on the way. They stayed between 0 and 884,461,145,518,106,645, so there was no overflow. In general it wouldn't matter. If a `long` runs over its limit, Java keeps the last 64 bits, and later additions and subtractions stay right in these bits. The final result is between 1 and 10^18, so it fits and comes out right.

#### Space complexity

**O(k)** for the primes. The group is one `int`.

#### The bridge to the next approach

> "This works. But two things bother me. Each group multiplies its product from the beginning, although {2, 3, 5} is {2, 3} and one more prime. And if 2 · 3 · 71 were already larger than n, I'd still build all bigger groups that contain these three. A recursion could extend a group by one prime at a time, and stop when the product is too large. And maybe I can even get rid of the signs: if every number had one fixed prime at which it's counted, nothing would be counted twice."

### Approach 3: Count each number at its largest prime (recommended)

#### What I say out loud

> "I sort the primes. Every number that counts has a largest prime from the list. I count it there. For the prime p, there are n / p multiples. From these, I take away the ones that also have a later prime. Such a number is p · t, with t up to n / p, and the later prime must divide t. So that's the same question, with n / p instead of n and only the later primes. That's a recursion."

#### Intuition

Let me sort the 22 numbers of Example 2 by their largest prime from the list:

```text
largest prime 2:   2  4  8 14 16 22 26 28          8 numbers
largest prime 3:   3  6  9 12 18 21 24 27          8 numbers
largest prime 5:   5 10 15 20 25 30                6 numbers
                                             sum  22
```

Notice that each number stands in one line only. So I can add the lines without a correction.

How do I get the 8 for the prime 2? There are 15 multiples of 2. I take away those with a 3 or a 5. Write a multiple of 2 as 2 · t, with t from 1 to 15. Then 2 · t is divisible by 3 or 5 exactly if t is. So I need: how many of the numbers 1 to 15 are divisible by 3 or 5? It's the original question, only smaller. The answer is 7 (these are 3, 5, 6, 9, 10, 12, 15), and 15 − 7 = 8.

So I define one function: `count(n, from)` is how many of the numbers 1 to n are divisible by at least one of the primes from position `from` on. These are the calls for Example 2:

```mermaid title="count(30, all primes): each arrow is one prime, each box says what it returns"
flowchart TD
    A["n = 30, primes 2 3 5: returns 22"] -->|"p = 2: 15 multiples"| B["n = 15, primes 3 5: returns 7"]
    A -->|"p = 3: 10 multiples"| C["n = 10, prime 5: returns 2"]
    A -->|"p = 5: 6 multiples"| D["n = 6, no primes: returns 0"]
    B -->|"p = 3: 5 multiples"| E["n = 5, prime 5: returns 1"]
    B -->|"p = 5: 3 multiples"| F["n = 3, no primes: returns 0"]
    C -->|"p = 5: 2 multiples"| G["n = 2, no primes: returns 0"]
    E -->|"p = 5: 1 multiple"| H["n = 1, no primes: returns 0"]
```

Read a box like this: it adds "multiples minus returned value" for each of its arrows. The top box computes (15 − 7) + (10 − 2) + (6 − 0) = 22. Notice that there is no arrow for a prime that doesn't fit any more. Whole branches are missing then.

Each box except the first belongs to one group of primes, the ones on its way from the top. So this is inclusion-exclusion again, but the minus signs are inside the recursion.

#### Algorithm

1. Read the primes and sort them.
2. `count(n, from)`: start with `total = 0`. For each i from `from` on:
   - `multiples = n / prime[i]`. If this is 0, stop the loop, because all later primes are larger.
   - Add `multiples - count(multiples, i + 1)`.
3. Print `count(n, 0)`.

#### Why it is correct

I show that `count(n, from)` returns what it promises. There are at most k primes, and each call uses fewer primes than the one before. So I may assume that the inner calls are right.

- **Each number is counted at exactly one prime.** Take a number m ≤ n that is divisible by at least one prime from position `from` on. Among the primes that divide it, one has the largest position, say i.
- **At this prime it's counted.** The number m is one of the `multiples` multiples of `prime[i]`. It isn't taken away, because no later prime divides it.
- **At all other primes it isn't.** If `prime[h]` divides m and h < i, then m = `prime[h]` · t with t ≤ n / `prime[h]`. The prime at position i divides m, but it's a different prime than `prime[h]`, so it must divide t. So t is one of the numbers that the inner call counts, and m is taken away.
- **Nothing else is taken away.** If a later prime divides t, it also divides m.

If the loop is left early, the remaining primes have no multiple up to n.

**No overflow anywhere.** Each term `multiples - count(…)` is the size of a real set of numbers, so it's never negative. These sets don't overlap, so `total` is never larger than n. And there is no multiplication at all.

**The 30-second version to say to the interviewer:**

> "I count each number at its largest prime from the list. For a prime p there are n over p multiples, p times t. I don't want those that also have a larger prime from the list. The larger prime must divide t, so it's the same question for t up to n over p, with only the larger primes. So the function calls itself, and it stops as soon as the quotient is 0. Everything is a division or a subtraction, so nothing can overflow."

#### Dry run

Example 1, `count(20, 0)` with the primes 2 and 5.

| Call | Prime | multiples | Inner call returns | total of this call |
|---|---|---|---|---|
| count(20, 0) | 2 | 10 | wait for count(10, 1) | |
| count(10, 1) | 5 | 2 | count(2, 2) = 0, no primes left | 2 |
| count(20, 0) | 2 | 10 | 2 | 10 − 2 = 8 |
| count(20, 0) | 5 | 4 | count(4, 2) = 0, no primes left | 8 + 4 = **12** |

The 8 are the even numbers without a 5: 2, 4, 6, 8, 12, 14, 16, 18. The 4 are 5, 10, 15 and 20.

Now unsorted primes, n = 7 with `5 7 3`. After sorting they are 3, 5, 7.

| Call | Prime | multiples | Inner call returns | total of this call |
|---|---|---|---|---|
| count(7, 0) | 3 | 2 | count(2, 1) = 0, because 2 / 5 = 0 stops its loop | 2 |
| count(7, 0) | 5 | 1 | count(1, 2) = 0, because 1 / 7 = 0 stops its loop | 3 |
| count(7, 0) | 7 | 1 | count(1, 3) = 0, no primes left | **4** |

The four numbers are 3, 5, 6 and 7.

#### Java code

```java title="Approach 3: count each number at its largest prime (recommended)"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        long n = in.nextLong();
        int k = in.nextInt();
        long[] prime = new long[k];
        for (int i = 0; i < k; i++) prime[i] = in.nextLong();
        Arrays.sort(prime);                                 // so that the loop below can stop early
        System.out.println(count(n, 0, prime));
    }

    /** How many of 1..n are divisible by at least one of prime[from], prime[from + 1], ... */
    static long count(long n, int from, long[] prime) {
        long total = 0;
        for (int i = from; i < prime.length; i++) {
            long multiples = n / prime[i];
            if (multiples == 0) break;                      // the later primes are larger still
            total += multiples - count(multiples, i + 1, prime);    // prime[i] is the last one that divides
        }
        return total;
    }
}
```

#### Time complexity

**O(2^k)** in the worst case. There is one call for each group of primes whose product is at most n, and one for the empty group. For the first 20 primes and n = 10^18, I counted 972,906 calls. That's nearly all of the 2^20 groups, because small primes have small products. Each call makes one division per inner call, and at most one more that ends the loop. So it's fewer than 2 million divisions instead of the 10 million before.

If the primes are large, it is much faster. With 20 primes near 10^18, no product fits, and there are 21 calls.

#### Space complexity

**O(k)** for the primes and the recursion. The recursion goes one level deeper for each prime of a group. The first 15 primes have the product 614,889,782,588,491,410, and with the 16th it's more than 10^18. So there are at most 16 calls on top of each other. There is no danger for the stack.

## 5. Comparison table

n = upper end of the range, k = number of primes (at most 20), G = the number of groups whose product is at most n (G < 2^k). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every number | O(n · k) | O(n · k) | O(k) |
| 2. Groups as bitmasks | O(2^k · k) | O(2^k · k) | O(k) |
| 3. Count at the largest prime | O(k log k + G) | O(2^k) | O(k) |

The k log k of Approach 3 is the sorting. For 20 primes it plays no role.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every number | It is the definition | Impossible for large n | To check the others |
| 2. Groups as bitmasks | The well-known formula, one loop | Signs and an overflow guard; always 2^k rounds | If you know the formula and want no recursion |
| 3. Count at the largest prime | No signs, no products, skips hopeless groups | The recursion needs an explanation | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But say the word inclusion-exclusion, and explain it with the two circles for 2 and 5. An interviewer expects it. If you feel safer with the formula, Approach 2 is a full answer as well. It passes the limits.

**Is it optimal?** I don't know a method that is fast for every input of this kind. For 20 primes there is no need for one. Both solutions are exponential in k, and that's fine because k is at most 20.

**When another one is better in practice:** if n is at most some 10^7 and there are many primes, mark all multiples in an array, like in a sieve. The time then hardly depends on k.

**Where to stop:** after Approach 3. It's a function with five lines.

## 7. Interview script: code it and test it

### What I say while coding

> "All values are `long`, also the primes, since they can be as large as n."

> "I write the promise of the function as a comment: how many of 1 to n are divisible by at least one of the primes from this position on."

> "I sort the primes. The result would be the same in any order, but then I couldn't leave the loop at the first quotient 0. I'd have to use `continue`."

> "The inner call gets `multiples` and `i + 1`: the smaller range and only the later primes."

> "There is no base case in a separate line. If no primes are left, or if none fits, the loop does nothing and returns 0."

### Testing out loud

**A normal case, n = 20 with 2 and 5:** 2 has 10 multiples, 2 of them with a 5, so 8. Then 5 adds 4. It prints `12`. Correct.

**The smallest input, n = 2 with 2:** there is one multiple. The inner call `count(1, 1)` has no primes left and returns 0. It prints `1`. Correct.

**One prime equal to n, 999999999999999989:** 1 multiple, inner call 0. It prints `1`. Correct.

**Unsorted primes, n = 7 with 5, 7, 3:** traced above, it prints `4`. Correct.

**Primes without a small product, n = 10^18 with 999999937 and 1000000007:** the first one has 1,000,000,063 multiples. In the inner call, 1,000,000,063 / 1,000,000,007 is 1. So the product still fits, by a small margin. The program returns 1000000063 − 1 + 999999993 = `2000000055`. If the quotient were 0, the loop would stop. Correct.

**The largest case, n = 10^18 with the first 20 primes:** it prints `872202319624080142`, the same as the official test.

**Official tests:** the site stores all six CSES tests for this problem. Approaches 2 and 3 pass all of them. Approach 1 passes the one with n = 3000 and is hopeless for the others. I also compared the programs with an array of marked multiples for random small n, and with big whole numbers for large n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | At least one, count once, limits |
| Two primes by hand | 4 min | n / p, the overlap, why primes matter |
| Inclusion-exclusion | 8 min | Three primes, the number 30, the pairing proof |
| Largest prime | 7 min | The three lines for n = 30, the recursion |
| Code | 6 min | Sorting, the function |
| Test | 5 min | Examples, one prime, unsorted |
| Challenges and follow-ups | 10 min | Overflow, numbers that aren't primes |
| Reserve | 2 min | |

**Where the time should go:** into the question why nothing is counted twice. It decides whether the solution is believed.

**If you get stuck:**

1. Take n = 30 and the primes 2, 3, 5. Count how often the 6 and the 30 are counted. The signs follow from it.
2. If the recursion gets confusing, write the bitmask version. It's longer, but each step is mechanical.
3. If you aren't sure about the overflow, replace each product by divisions: n / a / b instead of n / (a · b).

## 9. Interviewer challenges

### About correctness

#### Why is a number with five of the primes counted exactly once in the formula?

**What they are testing:** whether you can prove inclusion-exclusion, not only recite it.

**How to reason:** look at one number and find pairs of groups that cancel.

**What I say:** "The number is counted by all groups made from its five primes. I choose one of these primes, p. Each group without p has a partner, the same group with p. Their sizes differ by one, so one is added and the other one is subtracted, and they cancel. Only the group {p} has no partner in my sum, because its partner is the empty group, and I don't count that. So plus one is left."

**Nuance:** it can also be shown with binomial coefficients: 5 − 10 + 10 − 5 + 1 = 1. The pairing explains why this works for every number of primes.

#### What if the given numbers aren't primes?

**What they are testing:** whether you know where you used the word prime.

**How to reason:** which numbers are divisible by both 4 and 6?

**What I say:** "Then the product must be replaced by the least common multiple. For 4 and 6 that's 12, not 24. With the bitmask solution, I'd compute lcm(a, b) = a / gcd(a, b) · b step by step, again with a check against n before I multiply. My recursion uses that a later prime must divide t. That fails for 4 and 6, so I'd use the version with groups."

**Nuance:** it's enough that the numbers have no common divisor in pairs, for example 4, 9 and 25. Then the product is right, and the recursion too.

### About the arithmetic

#### In Approach 2, how do you know that the product doesn't overflow?

**What they are testing:** whether you check before the damage is done.

**How to reason:** a check after the multiplication is too late, because the wrong result may look small.

**What I say:** "I test `product > n / p` before I multiply. If it's true, the real product would be larger than n, and the group has no multiple. If it's false, the product is at most n, so it fits. Without this test, the program printed 872202319624079358 for the first 20 primes. The right answer ends in 80142. The difference is small, and that makes it dangerous: the result looks plausible."

**Nuance:** in Approach 3 the question doesn't come up. Dividing n by a and then by b gives the same as dividing by a · b, also with rounding: the multiples of b among 1 to n / a are exactly the t · b with t · a · b ≤ n.

#### Is the recursion really faster if nearly all groups fit?

**What they are testing:** honesty about the worst case.

**How to reason:** compare calls, and the work per group.

**What I say:** "In the number of groups, hardly. For the first 20 primes I counted 972,906 calls, compared with 1,048,575 groups. The gain is the work per group. The bitmask loop looks at 20 bits and divides about ten times. The recursion reuses the quotient of the smaller group, so it's one or two divisions."

**Nuance:** both fit into one second. The better reasons for the recursion are that it needs no signs and no products.

## 10. Follow-up questions the interviewer might ask

**"Count the numbers that are not divisible by any of the primes."**
That's n minus the answer. O(2^k) time, O(k) space. If the primes are all prime factors of a number m, this counts the numbers up to n that have no common factor with m.

**"Count in a range from l to r instead of 1 to n."**
The answer is count(r) − count(l − 1). For l = 1 the second part is 0. O(2^k) time, O(k) space.

**"Count the numbers that are divisible by exactly one of the primes."**
Use the groups with other weights: a group with s primes gets the weight s, with a plus for odd s and a minus for even s. For two primes that's A + B − 2 · AB. O(2^k · k) time, O(k) space.

**"What if there are 100 primes, but n is at most 10^7?"**
Then 2^k is impossible, but an array over the numbers isn't. Mark the multiples of each prime. The time is n multiplied by the sum of all 1 / p, plus O(n) for counting. The space is O(n).

**"Find the smallest n such that m numbers are divisible by one of the primes."**
The count never goes down when n grows. So binary search over n works, with one call of the solution per step. For values up to 10^18 that's about 60 calls: O(60 · 2^k) time, so a smaller k is needed for one second.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding the single counts and stopping.** Example 1 then gives 14 instead of 12.
- **Stopping after the pairs.** For n = 30 with 2, 3, 5, this gives 21 instead of 22 (verified). The number 30 is missing.
- **Using n / a + n / b − n / (a + b).** The overlap belongs to the product, not to the sum.
- **Using the product for numbers that aren't primes.** For 4 and 6, the 12 would be counted twice.

### Implementation mistakes

> [!MISTAKE] Multiplying first and comparing afterwards
> Without the test before the multiplication, Approach 2 prints `872202319624079358` instead of `872202319624080142` for the first 20 primes and n = 10^18 (verified). Small tests stay right.

- **Leaving the loop early without sorting.** For n = 20 with `2 11 3`, the program prints 17 instead of 14 (verified). In one call it stops at 11 and never sees the 3.
- **`i` instead of `i + 1` in the inner call.** Then the prime itself is taken away again. Example 1 gives 9 instead of 12 (verified).
- **Passing n instead of `multiples`.** Example 1 gives 10 instead of 12 (verified).
- **`int` for the primes.** They can be as large as 10^18.
- **Turning the sign around.** Odd groups are added, even groups are subtracted.

## 12. Pattern recognition

**The pattern:** count a union of sets whose overlaps are easy to count. Either correct with signs over all groups (inclusion-exclusion), or give each element one fixed place.

**Signals in the problem statement:**

- "At least one of" several conditions.
- The number of conditions is at most about 20, but the range is huge.
- It's easy to count how many elements satisfy several conditions at once.

**Related problems in this list:**

- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: inclusion-exclusion over the primes of each number.
- [[cses-sum-of-divisors|Sum of Divisors]]: counts multiples with n / d for every d.
- [[cses-forest-queries|Forest Queries]]: inclusion-exclusion with rectangles instead of primes.
- [[cses-and-subset-count|And Subset Count]]: signs over groups of bits, done for all groups at once.
- [[cses-counting-divisors|Counting Divisors]]: how to get the primes of a number.
- [[cses-apple-division|Apple Division]]: goes through all groups of at most 20 things.

**Takeaway:** when you count "at least one", ask how an element with several properties is counted. Repair it with signs, or count each element only at its last property.

## 13. 60-second revision card

**Key insight:** count each number at its largest prime from the list. The numbers to take away are the same question for n / p and the later primes.

**Invariant:** `count(n, from)` is the number of values in 1 to n with at least one of the primes from position `from` on.

**Complexity:** O(2^k) time in the worst case, about a million calls for k = 20. O(k) space.

**Code skeleton:**

```java title="Prime Multiples, counted at the largest prime"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        long n = in.nextLong();
        long[] prime = new long[in.nextInt()];
        for (int i = 0; i < prime.length; i++) prime[i] = in.nextLong();
        Arrays.sort(prime);
        System.out.println(count(n, 0, prime));
    }

    static long count(long n, int from, long[] prime) {
        long total = 0;
        for (int i = from; i < prime.length && prime[i] <= n; i++) {
            total += n / prime[i] - count(n / prime[i], i + 1, prime);
        }
        return total;
    }
}
```

**Main traps:**

- With products: test `product > n / p` before multiplying.
- Sort before you leave the loop early.
- The inner call gets the quotient and `i + 1`.
- `long` for everything.

**What to say in one breath:** "One prime p has n over p multiples. To count nothing twice, I count each number at its largest listed prime. So from the multiples of p, I take away those with a later prime. Written as p times t, that's the same question for t up to n over p. The recursion is inclusion-exclusion with the signs hidden, about a million calls, and only divisions."
