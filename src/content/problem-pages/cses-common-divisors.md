---
problemId: cses-common-divisors
title: Common Divisors
source: cses
sourceUrl: https://cses.fi/problemset/task/1081
difficulty: medium
patterns: [mathematics, harmonic-sum, counting-array, gcd]
relatedLessons: [a2-frequency-counting, a1-time-complexity, a14-deriving-optimization, a14-brute-force-first]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get n positive whole numbers. Choose two of them, at two different positions, so that their greatest common divisor is as large as possible. The greatest common divisor of two numbers is the largest whole number that divides both without a remainder. Print this largest value.

**Example 1** (the CSES example)

- Input: `5`, then `3 14 15 7 9`
- Output: `7`
- Why: 14 and 7 are both divisible by 7. The pair 15 and 9 only has 3. No pair has more than 7.

**Example 2** (an extra example)

- Input: `4`, then `12 18 25 30`
- Output: `6`
- Why: 6 divides 12, 18 and 30. The pair 25 and 30 has only 5.

**What the problem statement guarantees**

- 2 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow solution takes a few minutes to write. Then look closely at the two limits: there are many numbers, but each of them is rather small.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution and count the pairs for n = 200,000.
3. Forget the pairs for a moment. Suppose somebody claims that the answer is 6. How would you check this claim with a pencil?
4. Think about how long this check takes, for all claims together.
5. Test with two equal numbers, and with numbers that have nothing in common.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> There are 2 · 10^10 pairs, but the answer is a number between 1 and 10^6. So there are far fewer possible answers than pairs. Can you test one possible answer without looking at pairs?

> [!HINT] Hint 2: the kind of tool you need
> A number g is a common divisor of two numbers if at least two numbers of the array are multiples of g. Store in an array how often each value occurs. Then you can look at the places g, 2g, 3g, … only.

> [!HINT] Hint 3: almost the whole plan
> Fill `count[v]`. Go with g from the largest value down to 1. For each g, add up `count[g] + count[2g] + count[3g] + …`. The first g for which this reaches 2 is the answer. The total number of steps is at most M/1 + M/2 + … + M/M, about 14 million for M = 10^6.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 7, Example 2 gives 6
- [ ] `5 5` gives 5
- [ ] `8 9 25` gives 1
- [ ] `8 16` gives 8
- [ ] I can say why the sum of all walks is not 10^6 · 10^6

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose two positions and look at the greatest common divisor of the two numbers. If a number occurs twice, may I take both copies?

**Interviewer:** Yes. They stand at different positions.

**Me:** Then for `5 5` the answer is 5. And one number alone is never a pair, so 30 can't be the answer because of a single 30. Which two numbers it is doesn't matter?

**Interviewer:** Right, print only the value.

**Me:** Let me do Example 2 by hand. I list the divisors of each number.

```text
12:  1  2  3  4     6        12
18:  1  2  3        6  9           18
25:  1           5                       25
30:  1  2  3     5  6     10    15          30
```

**Me:** I look for the largest number that is in at least two lines. 30, 25, 18, 15, 12, 10 and 9 are each in only one line. The next one is 6, and it's in three lines. So I found the answer without computing any gcd of a pair.

**Interviewer:** That's an interesting way to look at it. Does it scale?

**Me:** The lists may be long to compute. But the question "which number is in two lines" has at most a million candidates. There are 2 · 10^10 pairs. So I'd rather go through the candidates.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | About 2 · 10^10 pairs. Looking at every pair is impossible. |
| x_i ≤ 10^6 | The answer is at most 10^6. An array indexed by value fits: 4 MB. |
| n ≥ 2 | There is always a pair, so there is always an answer. It is at least 1. |
| Time limit 1 s | About 10^8 simple steps, with fast input for 200,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal numbers at different positions are a pair | I must count how often a value occurs. A yes or no is not enough. |
| Only the value is printed | I don't have to remember the numbers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The array isn't sorted | The example isn't. My solution must not depend on the order. |
| I may use memory for all values up to 10^6 | The limit is 512 MB, and I need 4 MB. |

### Edge cases I will keep in mind

- Two equal numbers, also `1 1`.
- No common divisor except 1.
- One number divides the other: `8 16`.
- The largest value twice: `1000000 1000000`.
- 1 together with a large number.

## 4. Think out loud: from first idea to best solution

> "First I compute the gcd of every pair, that's the definition. Then I turn it around: I write down for each divisor how many numbers have it. Finding the divisors of each number is still a search. So I turn it around once more: for each possible divisor I visit its multiples, and there is no search left."

### Approach 1: The gcd of every pair (too slow)

#### What I say out loud

> "Two loops give me all pairs. For each pair I compute the greatest common divisor with Euclid's algorithm and keep the largest."

#### Intuition

The **greatest common divisor**, or gcd, can be found quickly without testing divisors. If a number divides both a and b, it also divides what is left when b is taken out of a as often as possible. This rest is `a % b`. So a and b have the same common divisors as b and `a % b`. I replace the pair until the second number is 0. This is **Euclid's algorithm**.

```text
gcd(14, 9):   14 % 9 = 5      (14, 9) -> (9, 5)
               9 % 5 = 4      (9, 5)  -> (5, 4)
               5 % 4 = 1      (5, 4)  -> (4, 1)
               4 % 1 = 0      (4, 1)  -> (1, 0)     the gcd is 1
```

Notice how fast the numbers shrink. After two steps, the larger one is less than half of what it was.

#### Algorithm

1. Start with `best = 1`, because 1 divides everything.
2. For each pair i < j, compute the gcd and keep the maximum.

#### Why it is correct

All pairs are tested. Euclid's algorithm doesn't change the set of common divisors in any step. At the end the pair is (g, 0). Everything divides 0, so the largest common divisor is g.

#### Dry run

Example 1, `3 14 15 7 9`.

| Number | Compared with | gcds | best after it |
|---|---|---|---|
| 3 | 14, 15, 7, 9 | 1, 3, 1, 3 | 3 |
| 14 | 15, 7, 9 | 1, 7, 1 | 7 |
| 15 | 7, 9 | 1, 3 | 7 |
| 7 | 9 | 1 | 7 |

Ten pairs for five numbers. Most of them give 1 and tell me nothing.

#### Java code

```java title="Approach 1: the gcd of every pair (only for small n)"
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
        System.out.println(allPairs(x));
    }

    static int allPairs(int[] x) {
        int best = 1;                                       // 1 divides everything
        for (int i = 0; i < x.length; i++) {
            for (int j = i + 1; j < x.length; j++) best = Math.max(best, gcd(x[i], x[j]));
        }
        return best;
    }

    /** Euclid: a and b have the same common divisors as b and a % b. */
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

`StreamTokenizer` reads number after number, and it's much faster than `Scanner`. The numbers are at most 10^6, so its `double` values are exact.

#### Time complexity

**O(n² · log M)**, where M is the largest value. There are n(n − 1)/2 pairs, about 2 · 10^10 for n = 200,000. Each needs up to O(log M) steps of Euclid. Even with one step per pair, this takes minutes by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(n)** for the array.

#### The bridge to the next approach

> "I computed 1 and 3 again and again, for different pairs. The pair isn't what matters. In my hand calculation I looked for a number that is in two lists of divisors. So I count for each d in how many lists it is."

### Approach 2: Count the owners of each divisor (risky)

#### What I say out loud

> "For each number I find all its divisors, in pairs up to the square root. For each divisor d, I add 1 to `owners[d]`. At the end I go down from a million and take the first d with at least two owners."

#### Intuition

A common divisor of two numbers is a number that both of them own. The picture shows Example 1 without the divisor 1, which everybody owns.

```mermaid title="Numbers of Example 1 (left) and their divisors above 1 (right)"
flowchart LR
    N3["number 3"] --> D3(("3"))
    N15["number 15"] --> D3
    N15 --> D5(("5"))
    N15 --> D15(("15"))
    N9["number 9"] --> D3
    N9 --> D9(("9"))
    N7["number 7"] --> D7(("7"))
    N14["number 14"] --> D7
    N14 --> D2(("2"))
    N14 --> D14(("14"))
```

I look for the largest circle with at least two arrows. The circles 15, 14 and 9 have one arrow. The circle 7 has two, so 7 is the answer. Notice that the 3 has even three arrows. That doesn't help it: the number of owners must only reach two, and then the size counts.

#### Algorithm

1. For each number x: for d = 1, 2, … while d · d ≤ x: if d divides x, add 1 to `owners[d]`, and add 1 to `owners[x / d]` if this is a different number.
2. Go with g from 10^6 downwards until `owners[g] >= 2`.

Why the search may stop at the square root is explained on [[cses-counting-divisors|Counting Divisors]]: divisors come in pairs with the product x, and one of the two is at most √x.

#### Why it is correct

`owners[d]` is the number of positions whose value is divisible by d. If it's at least 2, then two positions have d as a common divisor, so their gcd is at least d. If it's less than 2, no pair can have the gcd d. So the largest d with two owners is the largest gcd. The loop ends at 1 at the latest, because all n ≥ 2 numbers own the 1.

#### Dry run

Example 1.

| Number | Divisors found | Owners that are now at least 2 |
|---|---|---|
| 3 | 1, 3 | none |
| 14 | 1, 14, 2, 7 | 1 |
| 15 | 1, 15, 3, 5 | 1, 3 |
| 7 | 1, 7 | 1, 3, 7 |
| 9 | 1, 9, 3 | 1, 3, 7 |

For 9, the 3 is found with 3 · 3 = 9, so it's counted once and not twice. At the end, `owners` is 5 for 1, 3 for 3, 2 for 7, and 1 for 2, 5, 9, 14, 15. Going down from the top, 7 is the first with two owners.

#### Java code

```java title="Approach 2: count the owners of each divisor"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] owners = new int[1_000_001];                  // owners[d] = how many numbers d divides
        for (int i = 0; i < n; i++) countDivisorsOf(read(in), owners);

        int g = 1_000_000;
        while (owners[g] < 2) g--;                          // stops at 1 at the latest, because n >= 2
        System.out.println(g);
    }

    /** Adds 1 to owners[d] for every divisor d of value. */
    static void countDivisorsOf(int value, int[] owners) {
        for (int d = 1; d * d <= value; d++) {
            if (value % d != 0) continue;
            owners[d]++;
            if (d * d < value) owners[value / d]++;         // the partner, unless it is d itself
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · √M + M).** For 200,000 numbers near 10^6 that's 200,000 · 1,000 = 2 · 10^8 divisions.

By the rough rule this is about two seconds, above the limit. The steps are very simple, though. On my laptop the program needed about 0.2 seconds for 199,999 times 999983 and one 1000000 (JDK 17, three runs with the start of the JVM). So it may pass on a fast judge. I would not rely on it.

#### Space complexity

**O(M)** for the counters, 4 MB.

#### The bridge to the next approach

> "Almost all of these divisions fail. A number up to a million has at most 240 divisors, and on average about 14, but I test up to 1,000 candidates. Searching for divisors is expensive. Walking over multiples is cheap: I know where they are. So for each d, I don't ask who tells me that d is a divisor. I go to d, 2d, 3d and look whether somebody is there."

### Approach 3: For each candidate, walk over its multiples (recommended)

#### What I say out loud

> "I store how often each value occurs. Then I try the answer from large to small. For a candidate g, I look only at the places g, 2g, 3g, and so on, and add up the counts. As soon as I have two numbers, g divides both. Since I came from above, it's the largest one. All walks together are a harmonic sum, about 14 million steps."

#### Intuition

A number is divisible by g exactly if it's a multiple of g. So I put the numbers on a line and jump over it in steps of g. This is Example 1, with a mark for every number that exists:

```text
value    1  2  3  4  5  6  7  8  9 10 11 12 13 14 15
exists         x           x     x              x  x

g = 15                                             1        found 1
g = 14                                          1           found 1
g = 13..10  nothing                                         found 0
g = 9                            1                          found 1
g = 8                         0                             found 0
g = 7                      1                    2           found 2: stop
```

Notice that the large candidates have only one place to look at. The walk gets longer when g gets smaller.

**Why are all walks together so short?** For M = 10^6, the walk of g has M / g places. So for g = 10^6 it's one step, for g = 1000 it's 1,000 steps, and only for g = 1 it's a million. The sum is

M/1 + M/2 + M/3 + … + M/M = M · (1 + 1/2 + 1/3 + … + 1/M).

The part in the brackets is called the **harmonic sum**. To see that it is small, I group the fractions:

```text
1                                        = 1
1/2 + 1/3                                <= 2 * 1/2 = 1
1/4 + 1/5 + 1/6 + 1/7                    <= 4 * 1/4 = 1
1/8 + 1/9 + ... + 1/15                   <= 8 * 1/8 = 1
...
```

In each group, I replaced every fraction by the largest one of the group. So each group adds at most 1. The groups double in length, so up to M = 10^6 there are only 20 of them. So the sum is at most 20, not a million. The exact value is close to the natural logarithm of M plus 0.58, that is about 14.4. That gives M log M steps. Remember this sum. It appears whenever you "visit all multiples of every number".

#### Algorithm

1. Count in `count[v]` how often each value v occurs, and find the largest value `max`.
2. For g = `max`, `max - 1`, …: add up `count[g] + count[2g] + …` up to `max`. Stop the walk when the sum reaches 2.
3. Print the first g whose walk reaches 2.

#### Why it is correct

- **The printed g is possible.** The walk found two positions with multiples of g. So g divides both numbers, and their gcd is a multiple of g. Could the gcd be larger than g, say h? Then both numbers are multiples of h, and the walk of h would have found them. But h came earlier, and its walk failed. So the gcd of these two is exactly g.
- **Nothing larger is possible.** If some pair had a gcd h > g, both numbers would be multiples of h, and the walk of h would have reached 2. It didn't.
- **It ends.** For g = 1 the walk passes all values, and there are at least two numbers.

**The 30-second version to say to the interviewer:**

> "A gcd of g means that two numbers are multiples of g. So I count the values in an array, and for each g from the largest down, I look at g, 2g, 3g and so on. The first g with two hits is the answer. If the gcd of these two hits were larger than g, I'd have stopped earlier. The walks have the lengths M over g. Their sum is M times the harmonic sum, about 14 million for a million."

#### Dry run

Example 1, `max` = 15.

| g | Places visited | found | Decision |
|---|---|---|---|
| 15 | 15 | 1 | go on |
| 14 | 14 | 1 | go on |
| 13, 12, 11, 10 | only g itself | 0 | go on |
| 9 | 9 | 1 | go on |
| 8 | 8 | 0 | go on |
| 7 | 7, 14 | 1, 2 | two numbers: the answer is **7** |

Example 2, `12 18 25 30`, `max` = 30. For g from 30 to 16, there is one place each, and `found` is at most 1. After that:

| g | Places visited | found | Decision |
|---|---|---|---|
| 15 | 15, 30 | 0, 1 | go on |
| 14, 13 | g, 2g | 0, 0 | go on |
| 12 | 12, 24 | 1, 1 | go on |
| 11 | 11, 22 | 0, 0 | go on |
| 10 | 10, 20, 30 | 0, 0, 1 | go on |
| 9 | 9, 18, 27 | 0, 1, 1 | go on |
| 8, 7 | up to 24 and 28 | 0 | go on |
| 6 | 6, 12, 18 | 0, 1, 2 | the answer is **6**; the walk stops before 24 and 30 |

#### Java code

```java title="Approach 3: for each candidate, walk over its multiples (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), max = 1;
        int[] count = new int[1_000_001];                   // count[v] = how often v is in the array
        for (int i = 0; i < n; i++) {
            int value = read(in);
            count[value]++;
            max = Math.max(max, value);
        }

        int g = max;
        while (!dividesTwo(g, count, max)) g--;             // stops at 1 at the latest, because n >= 2
        System.out.println(g);
    }

    /** True if at least two numbers of the array are multiples of g. */
    static boolean dividesTwo(int g, int[] count, int max) {
        int found = 0;
        for (int multiple = g; multiple <= max; multiple += g) {
            found += count[multiple];
            if (found >= 2) return true;
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + M log M)** in the worst case, where M is the largest value. Reading and counting is O(n). The walks take at most M/1 + M/2 + … + M/M steps. For M = 10^6 this sum is 13,970,034 with rounded-down fractions.

When is it nearly that bad? When the answer is 1. I took the number 1 and all 78,498 primes below 10^6. No two of them have a common divisor above 1, and the walks took 12,969,724 steps. That's well below the rough 10^8 per second.

Large answers are found early. If some value near 10^6 occurs twice, the program stops after a few steps.

#### Space complexity

**O(M)**: 1,000,001 counters of type `int`, 4 MB. The numbers themselves don't have to be stored.

## 5. Comparison table

n = how many numbers, M = the largest value (at most 10^6). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. gcd of every pair | O(n² · log M) | O(n² · log M) | O(n) |
| 2. Owners of each divisor | O(n · √M + M) | O(n · √M + M) | O(M) |
| 3. Walk over multiples | O(n + M log M), less for a large answer | O(n + M log M) | O(M) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. gcd of every pair | No limit on the values; knows the pair | 2 · 10^10 pairs | If n is at most some thousand and the values are huge |
| 2. Owners of each divisor | Easy to explain; numbers can arrive one by one | 2 · 10^8 divisions | As a step on the way, or for a stream of numbers |
| 3. Walk over multiples | No divisions; about 14 million steps | Needs an array over all values | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say in one sentence that there are 2 · 10^10 pairs but only 10^6 possible answers. That is the reason to go through the answers.

**Is it optimal?** In the worst case a program must read essentially all n numbers. So there is a lower bound of n. The rest, M log M, is small here. With sums over prime multiples only, one can get down to M log log M, but this needs all counts first and a sieve. I'd mention it only if asked.

**When another one is better in practice:** if the values go up to 10^18 and n is some thousand, compute the gcds of all pairs. If the numbers arrive one by one and I must always know the current answer, Approach 2 with a quick factorisation is better.

**Where to stop:** after Approach 3. The program is about ten lines long.

## 7. Interview script: code it and test it

### What I say while coding

> "The index of the array is the value, and the entry says how often it occurs. A boolean array would lose equal numbers."

> "I start at the largest value that exists, because no gcd can be larger than that."

> "The walk starts at g itself, not at 2g. If the array contains 8 and 16, the 8 is one of the two multiples of 8."

> "The walk may stop when it has found two. Three owners are no better than two."

> "I don't need a special case for the answer 1. The walk for g = 1 visits every value, and there are at least two numbers."

### Testing out loud

**A normal case, Example 1:** the candidates 15 to 8 find at most one number. For 7, I find 7 and 14. It prints `7`. Correct.

**Two equal numbers, `1 1`:** `max` is 1. The walk of 1 adds `count[1]` = 2 and stops in the first step. It prints `1`. For `1000000 1000000`, g = 1000000 is the first candidate and succeeds. Correct.

**Nothing in common, `8 9 25`:** the walks from 25 to 2 find at most one number each. For g = 1, the walk finds 8 and then 9. It prints `1`. Correct.

**One divides the other, `8 16`:** g = 16 finds one number. The candidates 15 to 9 find nothing. g = 8 finds 8 and 16. It prints `8`. Correct.

**1 with a large number, `1 1000000`:** every walk except the last one finds only the 1000000 or nothing. It prints `1`, after all 13,970,034 steps. Correct.

**Official tests:** the site stores nine small CSES tests for this problem, with up to 100 numbers. All programs on this page pass them. I also ran Approaches 2 and 3 with 200,000 numbers: random ones, all equal, all different, and all primes. Approach 1 got only inputs with up to 3,000 numbers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Equal numbers, only the value, limits |
| All pairs | 4 min | Euclid in two sentences, 2 · 10^10 pairs |
| Turn the question around | 6 min | Divisors with two owners, on Example 2 |
| Multiples and harmonic sum | 8 min | The picture of the walks, the grouping |
| Code | 6 min | Counting, loop from above |
| Test | 5 min | Example, equal numbers, answer 1 |
| Challenges and follow-ups | 10 min | Proof that g is exact, larger k, the pair itself |
| Reserve | 3 min | |

**Where the time should go:** into the two arguments, why the first hit is the exact gcd, and why the walks are short.

**If you get stuck:**

1. Write the lists of divisors for a small example, as I did for `12 18 25 30`. The word "two lines" leads to counting.
2. If counting divisors is too slow, ask: "What is easy to list, divisors or multiples?"
3. If you can't recall the harmonic sum, add up a few terms: 1,000,000 + 500,000 + 333,333 + 250,000. The steps get small quickly.

## 9. Interviewer challenges

### About correctness

#### You only know that g divides two numbers. Why is it their greatest common divisor?

**What they are testing:** whether you see the gap between "a common divisor" and "the greatest one".

**How to reason:** suppose the real gcd is larger, and ask what an earlier walk would have found.

**What I say:** "If both numbers had a common divisor h larger than g, then both would be multiples of h. The walk of h came before the walk of g, and it would have found the same two numbers. Then I'd have stopped there. So there is no such h."

**Nuance:** this needs the order from large to small. If I went upwards, I'd have to keep the last success and could not stop early. A failure in between means nothing: in Example 2, 4 divides only one number, but 5 and 6 divide two or more.

#### Can you use binary search on g?

**What they are testing:** whether you check the condition before you use a method.

**How to reason:** binary search needs a property that switches only once.

**What I say:** "No. For `12 18 25 30`, 3 works, 4 doesn't, 5 works, and 6 works. So success doesn't switch only once. I have to try all candidates, or at least I can't skip half of them."

**Nuance:** if g works, then all divisors of g work too. So success goes down to divisors, but not to all smaller numbers.

### About the costs

#### Two nested loops up to a million. How can this be fast?

**What they are testing:** the harmonic sum.

**How to reason:** count the steps of the inner loop for each g, and add them up.

**What I say:** "The inner loop jumps by g, so it has M over g steps. For half of all g, from 500,001 on, it's one single step. I group the sum 1 + 1/2 + 1/3 + … into groups of 1, 2, 4, 8 terms. Each group is at most 1, and there are 20 groups up to a million. So it's at most 20 million steps, and in fact about 14 million."

**Nuance:** the jumps are over an array of 4 MB, and long jumps may leave the processor's cache. So a step can cost more than in a loop over neighbours. For 14 million steps this isn't a problem.

#### What changes if the values go up to 10^9?

**What they are testing:** whether you know what your solution depends on.

**How to reason:** both the memory and the walks grow with M, not with n.

**What I say:** "Then an array over all values is 4 GB, and the walks would be about 2 · 10^10 steps. So this solution is out. I'd factorise each number with the primes up to 31,623 and count the divisors in a hash map. That's up to 3,401 tests per number, and a number up to 10^9 has at most 1,344 divisors. For 200,000 numbers this is slow, so I'd ask how large n is in that version."

**Nuance:** the limits M = 10^6 and n = 2 · 10^5 are the signal for this solution. With other limits it would be another problem.

## 10. Follow-up questions the interviewer might ask

**"Print the two numbers as well."**
When the walk of g has reached 2, walk over the multiples of g once more and collect the first two that exist. If `count[v] >= 2`, take v twice. For positions, store the last two positions of each value. The time stays O(n + M log M), the space O(M).

**"Find the largest divisor that k numbers have in common."**
Replace 2 by k in the check. If the walk of g reaches k, then g divides k numbers, and their gcd is exactly g by the same argument. O(n + M log M) time and O(M) space.

**"How many pairs have the gcd 1?"**
Count for each g how many numbers are multiples of g. That's the full walk, without stopping. From these counts, the number of pairs with an exact gcd follows by subtracting from large to small. O(M log M) time, O(M) space. See [[cses-counting-coprime-pairs|Counting Coprime Pairs]].

**"Numbers are added one by one. Give the best gcd after each one."**
The answer can only grow. Keep `owners[d]`. For a new number, list its divisors and take the largest one that now has two owners. With a table of smallest prime factors from [[cses-counting-divisors|Counting Divisors]], this costs at most 240 steps per number. The space is O(M).

**"What about the smallest gcd of a pair?"**
Now a large divisor is no help. The exact number of pairs is needed for each g, from g = 1 upwards. Compute these numbers as for the coprime pairs, and take the first g with at least one pair. O(M log M) time, O(M) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Testing only neighbours in sorted order.** For `6 7 12`, the neighbours have the gcd 1 and 1. The answer is 6, from the first and the last number.
- **Taking the two largest numbers.** In Example 1 these are 15 and 14, with the gcd 1.
- **Stopping at the first failure while going upwards.** For `12 18 25 30`, this stops before 4 and prints 3 instead of 6 (verified).
- **Judging the nested loops by their borders.** M · M would be 10^12. The real sum is about 1.4 · 10^7.

### Implementation mistakes

> [!MISTAKE] Remembering only whether a value exists
> With `count[value] = 1` instead of `count[value]++`, the input `4 5 5 6` gives 2 instead of 5 (verified). Example 1 is still right, so test with equal numbers.

- **Starting the walk at 2g.** `8 16` gives 4 instead of 8, and Example 1 gives 3 instead of 7 (verified). The number g itself is a multiple of g.
- **`multiple < max` instead of `<=`.** The largest value is never seen. For `8 16` no walk finds two numbers, g becomes 0, and then the program never ends, because it jumps in steps of 0 (verified). Example 1 still gives 7.
- **Counting the root of a square twice in Approach 2.** Without the check, `4 9` gives 3 instead of 1, and `9 25` gives 5 (verified). One number then owns its root twice.
- **An array that is one place too short.** The value 1000000 needs the index 1000000, so the length is 1000001.

## 12. Pattern recognition

**The pattern:** instead of searching the divisors of each number, let every possible divisor walk over its multiples. The total is a harmonic sum, O(M log M).

**Signals in the problem statement:**

- Many numbers, but the values are at most about 10^6.
- The question is about common divisors, multiples or gcds.
- There are far fewer possible answers than pairs.

**Related problems in this list:**

- [[cses-counting-divisors|Counting Divisors]]: the same walk counts the divisors of every number.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: counts multiples of each g and subtracts what is counted too often.
- [[cses-gcd-subsets|GCD Subsets]]: the same counts, but for subsets instead of pairs.
- [[cses-sum-of-divisors|Sum of Divisors]]: adds up over multiples when the range is too long to walk.
- [[nc-greatest-common-divisor-of-strings|Greatest Common Divisor of Strings]]: Euclid's algorithm in a different setting.
- [[nc-gcd-traversal|Greatest Common Divisor Traversal]]: connects numbers that share a prime.

**Takeaway:** if there are too many pairs, go through the possible answers. Checking a divisor means visiting its multiples, and all these visits together are cheap.

## 13. 60-second revision card

**Key insight:** g is a common divisor of a pair exactly if at least two numbers are multiples of g. Try g from large to small.

**Invariant:** when the loop comes to g, no larger number divides two numbers of the array.

**Complexity:** O(n + M log M) time because of the harmonic sum, O(M) space.

**Code skeleton:**

```java title="Common Divisors with walks over multiples"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), max = 1_000_000;
        int[] count = new int[max + 1];
        for (int i = 0; i < n; i++) count[read(in)]++;
        for (int g = max; g >= 1; g--) {
            int found = 0;
            for (int multiple = g; multiple <= max; multiple += g) found += count[multiple];
            if (found >= 2) {
                System.out.println(g);
                return;
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Count equal numbers; a yes or no is not enough.
- Start the walk at g, and include the largest value.
- Go downwards, so that the first hit is the answer.
- Array length 1000001.

**What to say in one breath:** "There are 2 · 10^10 pairs but only a million possible answers. So for each g, from the top, I look at g, 2g, 3g and count how many numbers are there. The first g with two is the answer, because a larger common divisor would have been found before. The walks have M over g steps, in total about 14 million."
