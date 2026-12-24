---
problemId: cses-candy-lottery
title: Candy Lottery
source: cses
sourceUrl: https://cses.fi/problemset/task/1727
difficulty: medium
patterns: [mathematics, dynamic-programming, counting]
relatedLessons: [a11-1d-dp, a2-prefix-suffix, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n children. Each child gets a random number of candies from 1 to k, all equally likely, and no child's number depends on another's. Look at the child with the most candies and write that number down. If this game is played very many times, what is the average of the numbers you wrote down? Print it with six digits after the point.

**Example 1** (the CSES example)

```text
Input     Output
2 3       2.444444
```

Two children, 1 to 3 candies each. There are 9 equally likely results. The largest number is 1 in one of them, 2 in three of them, and 3 in five of them. The average is (1 · 1 + 3 · 2 + 5 · 3) / 9 = 22 / 9 = 2.44444…

**Example 2** (an extra example)

```text
Input     Output
1 2       1.500000
```

One child gets 1 or 2 candies. The average is (1 + 2) / 2 = 1.5.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 1 ≤ k ≤ 100.
- The answer is rounded to six decimal places, "rounding half to even". (If a number lies exactly in the middle between two candidates, the one with the even last digit is taken.)
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Small tables on paper help a lot.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the 3 by 3 table for two children and write the larger number into each cell. Compute the average.
3. Draw the same table with k = 4. How do the numbers 1, 3, 5, … appear?
4. Find a way that works for 100 children.
5. Look at your output for `2 64` and `7 10` very carefully. The last digit is easy to get wrong.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> "The largest number is exactly 5" is hard to describe with many children. "Nobody has more than 5" is easy. What is its probability?

> [!HINT] Hint 2: the kind of tool you need
> A number like 3 is 1 + 1 + 1: one point for "at least 1", one for "at least 2" and one for "at least 3". So the average of the largest number is a sum of probabilities. This uses a rule called linearity of expectation.

> [!HINT] Hint 3: almost the whole plan
> The largest number is at least x unless all children have at most x − 1. That has the probability ((x − 1) / k)^n. So the answer is the sum of 1 − ((x − 1) / k)^n for x = 1 to k. Some answers end exactly on half a millionth. To round them correctly, compute the sum as one fraction with `BigInteger`, and compare twice the rest with the bottom.

**Check yourself before revealing the walkthrough**

- [ ] `2 3` gives 2.444444
- [ ] `1 100` gives 50.500000
- [ ] `100 1` gives 1.000000
- [ ] `2 64` gives 43.164062, and not 43.164063
- [ ] `7 10` gives 9.191958, and not 9.191957
- [ ] I can say in one sentence what "expected" means

## 3. Interview script: understand the problem (≈3 min)

**Me:** What does "expected maximum" mean here? Is it the most likely one?

**Interviewer:** What do you think?

**Me:** I think it's the average over all possible results. If all results are equally likely, I add up the maximum of every result and divide by the number of results. For n = 2 and k = 3, I'd make a table.

```text
                 second child
first child      1    2    3
     1           1    2    3
     2           2    2    3
     3           3    3    3

adds up to  1 · 1 + 3 · 2 + 5 · 3 = 22,   22 / 9 = 2.444444
```

**Interviewer:** Correct. The most likely maximum is 3, but the expected one is 2.44.

**Me:** So the expected value doesn't have to be a possible result. Nobody gets 2.44 candies.

**Interviewer:** Right. And what is the answer for a single child?

**Me:** (1 + k) / 2. With more children, it moves closer to k. It can't be computed from averages alone: two children have the average 2 each, but the expected maximum is 2.44.

**Interviewer:** Good. One more thing: look at how the output is rounded.

**Me:** "Half to even". That matters only if an answer ends exactly on half a millionth. The bottom of my fraction is k^n. For k = 2 and n = 7, that's 128, and 1/128 is 0.0078125, which has exactly seven decimals. So ties do exist here!

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, k ≤ 100 | k^n results can be 100^100, a number with 201 digits. Listing them is impossible. A few thousand steps are nothing. |
| Six decimals, half to even | Exact ties happen, so the rounding must be exact. |
| Time limit 1 s | Exact arithmetic with big numbers is affordable. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "Expected" means the average over all equally likely results | I can check small cases by listing. |
| The children are independent | The probabilities of the children may be multiplied. |
| Every number from 1 to k has the same probability 1/k | Counting results is enough. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rounding is meant for the exact value, not for a rounded `double` | The statement says "rounding half to even", and official test 15, `7 10`, has the answer for the exact value. |
| Several children may share the largest number | Then this number is the maximum, and it counts once. |

### Edge cases I will keep in mind

- One child: the plain average.
- k = 1: everybody gets one candy.
- An answer exactly in the middle, where the even digit is below.
- An answer exactly in the middle, where the even digit is above.
- The largest input.

## 4. Think out loud: from first idea to best solution

> "Listing all results is the definition. Then I add one child after the other and count the results per maximum. Then I find that 'at least x' has a short formula, and the answer is a sum of k such terms."

Two ideas are new on this page. The rules for probabilities (when to add, when to multiply) are explained on [[cses-dice-probability|Dice Probability]].

**The expected value.** Take every possible result, multiply its number by its probability, and add up. This is the **expected value**, written E. It is a weighted average. For one fair dice: (1 + 2 + 3 + 4 + 5 + 6) / 6 = 3.5. If you repeat the experiment very often, the average of the results gets close to E.

**Linearity of expectation.** This long name means: *the expected value of a sum is the sum of the expected values*. Suppose each result has two numbers, X and Y. The average of X + Y over all results is

(X₁ + Y₁ + X₂ + Y₂ + …) / count = (X₁ + X₂ + …) / count + (Y₁ + Y₂ + …) / count.

That is only a different order of adding. So E(X + Y) = E(X) + E(Y). We never asked whether X and Y influence each other. **Linearity does not need independence.** That is why it is so useful.

**Counters that are 0 or 1.** Let X be 1 if something happens, and 0 if not. Then E(X) = 1 · P(it happens) + 0 · P(it doesn't) = P(it happens). So an average of a complicated number can often be split into many yes/no questions, and each question is only a probability.

### Approach 1: List every result (too slow)

#### What I say out loud

> "I go through all k^n results, add up the maximum of each, and divide by k^n."

#### Intuition

This is the table from above for any number of children. The recursion fixes one child per level and hands on the largest number so far.

#### Algorithm

1. `tryAll(left, max)`: if no child is left, return `max`.
2. Else go through the candies 1 to k of the next child, with the new maximum, and add up the results.
3. Divide the total by k^n and round.

#### Why it is correct

Each path of the recursion is one result, and every result appears once. All results are equally likely, so the average is the total divided by their number.

#### Dry run

`2 3`:

| First child | Maximum for the second child = 1, 2, 3 | Added | Running total |
|---|---|---|---|
| 1 | 1, 2, 3 | 6 | 6 |
| 2 | 2, 2, 3 | 7 | 13 |
| 3 | 3, 3, 3 | 9 | 22 |

22 / 9: in whole numbers, 22,000,000 / 9 is 2,444,444 with the rest 4. Twice 4 is less than 9, so it is rounded down: `2.444444`.

#### Java code

```java title="Approach 1: list every result (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer in = new StringTokenizer(new BufferedReader(new InputStreamReader(System.in)).readLine());
        int n = Integer.parseInt(in.nextToken());
        int k = Integer.parseInt(in.nextToken());

        BigInteger outcomes = BigInteger.valueOf(k).pow(n);
        System.out.println(sixDecimals(BigInteger.valueOf(tryAll(n, 0, k)), outcomes));
    }

    /** The sum of the final maximum over all outcomes, with this many children left. */
    static long tryAll(int left, int max, int k) {
        if (left == 0) return max;
        long total = 0;
        for (int candies = 1; candies <= k; candies++) total += tryAll(left - 1, Math.max(max, candies), k);
        return total;
    }

    /** top / bottom with six decimals, computed exactly; a tie goes to the even last digit. */
    static String sixDecimals(BigInteger top, BigInteger bottom) {
        BigInteger[] parts = top.multiply(BigInteger.valueOf(1_000_000)).divideAndRemainder(bottom);
        long units = parts[0].longValue();                  // whole millionths
        int half = parts[1].shiftLeft(1).compareTo(bottom); // twice the rest against the bottom
        if (half > 0 || half == 0 && units % 2 == 1) units++;
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

The method `sixDecimals` is used by all exact programs on this page. It computes the number of **millionths** and the rest. If twice the rest is larger than the bottom, it rounds up. If both are equal, this is a **tie**, and it goes up only if the number of millionths is odd. That is "half to even". The last line adds 1,000,000 and drops the leading 1, so that zeros after the point are kept.

#### Time complexity

**O(k^n)**. For `5 10` that is 100,000 results. For `10 100` it would be 10^20.

#### Space complexity

**O(n)** for the recursion.

#### The bridge to the next approach

> "After some children, the only thing that matters is the largest number so far. There are only k different values for it. So I count how many results have each maximum, instead of walking through them."

### Approach 2: Add one child at a time

#### What I say out loud

> "Let `ways[m]` be the number of results so far whose maximum is m. A new child leaves the maximum at m if it gets 1 to m candies: m possibilities. Or the maximum was smaller, and the new child gets exactly m: one possibility."

#### Intuition

```text
new maximum is 3:
   old maximum 3   and the new child gets 1, 2 or 3   -> 3 * ways[3]
   old maximum 1 or 2   and the new child gets 3      -> ways[1] + ways[2]

maximum        1    2    3
1 child        1    1    1
2 children     1    3    5
```

Notice the 1, 3, 5. They are 1² − 0², 2² − 1² and 3² − 2². This is not an accident, and Approach 3 will explain it.

#### Algorithm

1. `ways[0] = 1`: without children, there is one empty result, and its maximum counts as 0.
2. For each child, go through m = 0 to k. Keep `smaller`, the sum of the old counts below m. Set `ways[m] = ways[m] · m + smaller`.
3. The total is the sum of m · `ways[m]`. Divide by k^n and round exactly.

#### Why it is correct

**Invariant:** after c children, `ways[m]` is the number of results of c children with the maximum m. For one more child, the old maximum was either m or smaller. It can't have been larger. The two cases exclude each other and count all possibilities, as in the picture. For m = 0, the factor 0 makes the count 0, because every child gets at least one candy.

The old value of `ways[m]` is read before it is overwritten, and only old values are added to `smaller`. So one array is enough.

#### Dry run

`2 3`:

| Child | m | Old count | `smaller` | New count |
|---|---|---|---|---|
| 1 | 0 | 1 | 0 | 1 · 0 + 0 = 0 |
| 1 | 1 | 0 | 1 | 0 · 1 + 1 = 1 |
| 1 | 2 | 0 | 1 | 0 · 2 + 1 = 1 |
| 1 | 3 | 0 | 1 | 0 · 3 + 1 = 1 |
| 2 | 0 | 0 | 0 | 0 |
| 2 | 1 | 1 | 0 | 1 · 1 + 0 = 1 |
| 2 | 2 | 1 | 1 | 1 · 2 + 1 = 3 |
| 2 | 3 | 1 | 2 | 1 · 3 + 2 = 5 |

The total is 1 · 1 + 2 · 3 + 3 · 5 = 22, divided by 9. It prints `2.444444`.

#### Java code

```java title="Approach 2: add one child at a time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer in = new StringTokenizer(new BufferedReader(new InputStreamReader(System.in)).readLine());
        int n = Integer.parseInt(in.nextToken());
        int k = Integer.parseInt(in.nextToken());

        BigInteger[] ways = new BigInteger[k + 1];          // ways[m] = outcomes whose maximum is m
        Arrays.fill(ways, BigInteger.ZERO);
        ways[0] = BigInteger.ONE;                           // no child yet: the maximum counts as 0
        for (int child = 1; child <= n; child++) {
            BigInteger smaller = BigInteger.ZERO;           // old ways[0] + ... + ways[m - 1]
            for (int m = 0; m <= k; m++) {
                BigInteger old = ways[m];
                ways[m] = old.multiply(BigInteger.valueOf(m)).add(smaller);
                smaller = smaller.add(old);
            }
        }

        BigInteger total = BigInteger.ZERO;
        for (int m = 1; m <= k; m++) total = total.add(ways[m].multiply(BigInteger.valueOf(m)));
        System.out.println(sixDecimals(total, BigInteger.valueOf(k).pow(n)));
    }

    /** top / bottom with six decimals, computed exactly; a tie goes to the even last digit. */
    static String sixDecimals(BigInteger top, BigInteger bottom) {
        BigInteger[] parts = top.multiply(BigInteger.valueOf(1_000_000)).divideAndRemainder(bottom);
        long units = parts[0].longValue();                  // whole millionths
        int half = parts[1].shiftLeft(1).compareTo(bottom); // twice the rest against the bottom
        if (half > 0 || half == 0 && units % 2 == 1) units++;
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

#### Time complexity

**O(n · k · d)**, where d is the length of the counts. For n = k = 100 there are 10,100 rounds of the inner loop, each with one multiplication and two additions on numbers of at most 665 bits.

#### Space complexity

**O(k · d)**: k + 1 big numbers.

#### The bridge to the next approach

> "It's fast enough. But the table showed 1, 3, 5, the differences of square numbers. So there must be a direct way to the counts, without adding the children one by one."

### Approach 3: Ask "at least x?" for every x (recommended)

#### What I say out loud

> "The maximum is the number of x for which it is at least x. By linearity, the expected maximum is the sum of the probabilities P(maximum ≥ x). The opposite is that all children have at most x − 1. They are independent, so that's ((x − 1) / k)^n."

#### Intuition

Think of the maximum as a tower of blocks. A maximum of 3 has the blocks 1, 2 and 3. Instead of adding the towers, I add the layers.

```text
the nine results for n = 2, k = 3, sorted by their maximum

block 3                      #  #  #  #  #        5 of 9
block 2          #  #  #     #  #  #  #  #        8 of 9
block 1     #    #  #  #     #  #  #  #  #        9 of 9
maximum     1    2  2  2     3  3  3  3  3

towers:  1 + 2+2+2 + 3+3+3+3+3 = 22        layers:  5 + 8 + 9 = 22
```

Notice that both ways count the same blocks. Layer x contains a block for each result with a maximum of at least x.

Why is "at least x" better than "exactly x"? For the maximum to be below x, *every* child must be below x. That is an "and" over independent children, so the probabilities are multiplied. For "exactly x", at least one child must have x and no child may have more. This is harder to say directly.

```mermaid title="From the average to k powers"
flowchart TD
    A["E(maximum)"] -->|"split into yes/no questions"| B["P(max at least 1) + ... + P(max at least k)"]
    B -->|"look at the opposite"| C["P(max at least x) = 1 - P(all children below x)"]
    C -->|"independent children: multiply"| D["1 - ((x - 1) / k)^n"]
```

#### Algorithm

1. `outcomes = k^n`.
2. For x = 1 to k: `(x - 1)^n` results have only numbers below x. So `outcomes - (x - 1)^n` results have a maximum of at least x. Add this to `total`.
3. The answer is `total / outcomes`. Round it with whole numbers, half to even.

#### Why it is correct

- **The split:** let Xₓ be 1 if the maximum is at least x, and 0 otherwise. A maximum of M has Xₓ = 1 for x = 1, …, M. So the sum of all Xₓ is M. By linearity, E(M) is the sum of the E(Xₓ), and E(Xₓ) = P(M ≥ x).
- **Each part:** each child is below x in x − 1 of k cases. So all n children are below x in (x − 1)^n of the k^n results.
- **The Xₓ are not independent.** If the maximum is at least 3, then it is also at least 2. Linearity doesn't care.
- **The rounding** is exact, because only whole numbers are used.

The same result in another way: exactly m is the maximum in m^n − (m − 1)^n results. These are the 1, 3, 5 from Approach 2. Multiply by m and add up, and you get the same total.

In short, for the interviewer: "The maximum is a sum of k yes/no questions, 'is it at least x?'. By linearity I add their probabilities. Each is one minus the probability that all children are below x, which is a power because they are independent."

#### Dry run

`2 3`, `outcomes` = 9:

| x | Below x: (x − 1)² | At least x | `total` |
|---|---|---|---|
| 1 | 0 | 9 | 9 |
| 2 | 1 | 8 | 17 |
| 3 | 4 | 5 | 22 |

22 / 9 = 2,444,444 millionths, rest 4, and twice 4 is 8 < 9. It prints `2.444444`. The three numbers 9, 8, 5 are the layers of the picture.

#### Java code

```java title="Approach 3: ask for at least x, for every x"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer in = new StringTokenizer(new BufferedReader(new InputStreamReader(System.in)).readLine());
        int n = Integer.parseInt(in.nextToken());
        int k = Integer.parseInt(in.nextToken());

        BigInteger outcomes = BigInteger.valueOf(k).pow(n);
        BigInteger total = BigInteger.ZERO;                 // sum of the maximum over all outcomes
        for (int x = 1; x <= k; x++) {
            BigInteger below = BigInteger.valueOf(x - 1).pow(n);    // everybody has less than x
            total = total.add(outcomes.subtract(below));            // somebody has at least x
        }
        System.out.println(sixDecimals(total, outcomes));
    }

    /** top / bottom with six decimals, computed exactly; a tie goes to the even last digit. */
    static String sixDecimals(BigInteger top, BigInteger bottom) {
        BigInteger[] parts = top.multiply(BigInteger.valueOf(1_000_000)).divideAndRemainder(bottom);
        long units = parts[0].longValue();                  // whole millionths
        int half = parts[1].shiftLeft(1).compareTo(bottom); // twice the rest against the bottom
        if (half > 0 || half == 0 && units % 2 == 1) units++;
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

#### Time complexity

**O(k) powers.** One power of a number up to 100 with the exponent 100 needs about log₂ n rounds of squaring, on numbers of at most 665 bits. In total that is about a hundred powers, so far below one second.

#### Space complexity

**O(d)**, where d is the length of k^n: a few big numbers.

#### The bridge to the alternative

> "This is exact. But what if the language has no big numbers? Then I need `double`, and I must handle the ties with care."

### Alternative: `double` with a check for ties

#### What I say out loud

> "The formula is the same with `double`. The danger is only at the ties: a true value of exactly half a millionth can come out a tiny bit too large or too small. So I treat 'almost exactly half' as a tie."

#### Intuition

There are 10,000 possible inputs. I looked at all of them with exact fractions. Six are ties:

| Input | Exact value | Correct output | Direction |
|---|---|---|---|
| `2 64` | 43.1640625 | 43.164062 | down to the even 2 |
| `3 32` | 24.4921875 | 24.492188 | up to the even 8 |
| `4 4` | 3.6171875 | 3.617188 | up |
| `4 20` | 16.4833375 | 16.483338 | up |
| `7 2` | 1.9921875 | 1.992188 | up |
| `7 10` | 9.1919575 | 9.191958 | up |

For `7 10`, the sum in `double` is 9.19195749999999914…, slightly too small. If you hand this number to a method that rounds the stored value correctly, you get 9.191957, which is wrong.

```text
millionths        ...957.0          ...957.5          ...958.0
                      |                 |                 |
exact value                             x   tie: go to the even 958
stored double                          x    looks like "round down"
```

Notice how small the step to the wrong side is: less than 10^-14.

#### Algorithm

1. Add up 1 − ((x − 1) / k)^n in `double`, with a loop for the power.
2. Multiply by 10^6. Split the result into the whole part and the rest.
3. If the rest is within 10^-6 of 0.5, treat it as a tie and take the even number. Otherwise round to the nearest one.

#### Why it is correct

The border 10^-6 must be larger than the errors and smaller than the distance of all other values. I measured both over all 10,000 inputs, in millionths. The error is at most 7.5 · 10^-8. The closest value that is not a tie belongs to `33 62`, and it is 3.1 · 10^-5 away from the middle. The border lies between the two. This is a proof by checking all inputs, not a general rule.

#### Dry run

`7 10`, the case that goes wrong without care:

| x | All children below x | `expected` |
|---|---|---|
| 1 | 0.0000000 | 1.0000000 |
| 2 | 0.0000001 | 1.9999999 |
| 3 | 0.0000128 | 2.9999871 |
| 4 | 0.0002187 | 3.9997684 |
| 5 | 0.0016384 | 4.9981300 |
| 6 | 0.0078125 | 5.9903175 |
| 7 | 0.0279936 | 6.9623239 |
| 8 | 0.0823543 | 7.8799696 |
| 9 | 0.2097152 | 8.6702544 |
| 10 | 0.4782969 | 9.1919575 |

In millionths that is 9191957 with the rest 0.5. This is a tie, and 9191957 is odd, so it goes up: `9.191958`.

#### Java code

```java title="Alternative: double with a check for ties"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer in = new StringTokenizer(new BufferedReader(new InputStreamReader(System.in)).readLine());
        int n = Integer.parseInt(in.nextToken());
        int k = Integer.parseInt(in.nextToken());

        double expected = 0;
        for (int x = 1; x <= k; x++) {
            double below = 1;                               // P(everybody has less than x)
            for (int child = 1; child <= n; child++) below *= (x - 1) / (double) k;
            expected += 1 - below;
        }
        System.out.println(sixDecimals(expected));
    }

    /** The value with six decimals; a rest within a millionth of one half counts as a tie. */
    static String sixDecimals(double value) {
        double scaled = value * 1_000_000;
        long units = (long) scaled;                         // whole millionths
        double rest = scaled - units;
        boolean tie = Math.abs(rest - 0.5) < 1e-6;
        if (tie ? units % 2 == 1 : rest > 0.5) units++;
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

#### Time complexity

**O(n · k)**: at most 10,000 multiplications.

#### Space complexity

**O(1)**.

## 5. Comparison table

n = number of children, k = largest number of candies, d = length of the number k^n (at most 665 bits). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List every result | O(k^n) | O(k^n) | O(n) |
| 2. One child at a time | O(n · k · d) | O(n · k · d) | O(k · d) |
| 3. "At least x?" | O(k) powers of big numbers | O(k) powers of big numbers | O(d) |
| Alternative: `double` | O(n · k) | O(n · k) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List every result | It is the definition | Only tiny inputs | To check the others |
| 2. One child at a time | Needs no idea about "at least"; also works if the children have different ranges, with a small change | More code, more steps | If you don't find the formula |
| 3. "At least x?" | Short, exact, easy to prove | Needs `BigInteger` | The answer in an interview |
| Alternative: `double` | Fast, works in any language | The rounding rests on a check of all inputs | If there are no big numbers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The main loop has two lines. The idea, a maximum as a sum of yes/no questions, is what the interviewer wants to hear.

**Is it optimal?** It needs k powers. I don't know a formula without this sum. For k ≤ 100 there is nothing to gain.

**When another one is better in practice:** in most real programs, an error of 10^-9 doesn't matter, and a `double` with normal rounding is the right choice. Exact ties are a special demand of this problem. Say so, and offer both.

**Where to stop:** after the exact version. If the interviewer accepts an error of 10^-6, write the `double` version without the check for ties, in four lines.

## 7. Interview script: code it and test it

### What I say while coding

> "I count results instead of using fractions. All of them together are k to the n."

> "For each x, the results where everybody is below x are (x − 1) to the n. The rest have a maximum of at least x."

> "For x = 1 the power is 0, so the first term is all results. That's right, since everybody has at least one candy."

> "Now the rounding. I multiply by a million first and divide then. I get the whole millionths and a rest. Twice the rest against the bottom tells me below, above or exactly half."

### Testing out loud

**A normal case, `2 3`:** the terms are 9, 8, 5, together 22. 22 / 9 is 2,444,444 millionths, rest 4. It prints `2.444444`. Correct.

**One child, `1 100`:** the terms are 100, 99, …, 1, together 5050. 5050 / 100 has no rest. It prints `50.500000`. Correct.

**One candy, `100 1`:** there is one result, and one term: 1 − 0 = 1. It prints `1.000000`. Correct.

**A tie with the even digit below, `2 64`:** the total is 176,800 and there are 4096 results. That is 43,164,062 millionths with the rest 2048. Twice 2048 is 4096: a tie. 43,164,062 is even, so it stays. It prints `43.164062`. Correct.

**A tie with the even digit above, `7 2`:** 255 / 128 is 1,992,187 millionths with the rest 64. Twice 64 is 128: a tie. 1,992,187 is odd, so it goes up. It prints `1.992188`. Correct.

**The tie that a `double` misses, `7 10`:** 91,919,575 / 10,000,000 is 9,191,957 with the rest 5,000,000. Tie, odd, up. It prints `9.191958`. Correct.

**The largest input, `100 100`:** it prints `99.427886`. The exact value starts with 99.4278859336. It's plausible: with 100 children, the maximum is nearly always close to 100.

**Official tests:** the site stores 12 CSES tests for this problem. Approaches 2, 3 and the alternative pass all of them. Approach 1 passes 10. I skipped `10 6` and `10 9` there. The tests contain `7 2` and `7 10`, two of the six ties.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What "expected" means, independence, the rounding rule |
| Small table | 4 min | n = 2, k = 3, the counts 1, 3, 5 |
| Slow ways | 5 min | All results, one child at a time |
| The idea | 8 min | Towers and layers, "all below x" |
| Code | 9 min | Loop, exact rounding |
| Test | 5 min | One child, one candy, a tie |
| Challenges and follow-ups | 8 min | Linearity, `double` |
| Reserve | 2 min | |

**Where the time should go:** into the step from "exactly" to "at least". After that, the formula is one line.

**If you get stuck:**

1. Write the counts for k = 3 and k = 4 with two children: 1, 3, 5, 7. Compare them with square numbers.
2. If "exactly x" is confusing, ask for "at most x". It needs only one power. Then subtract neighbours.
3. If the formula doesn't come, write Approach 2. It is a normal table and fast enough.

## 9. Interviewer challenges

### About expected values

#### Your yes/no questions depend on each other. Why may you add their expected values?

**What they are testing:** whether you know that linearity needs no independence.

**How to reason:** go back to the average over all results.

**What I say:** "An expected value is a sum over all results, divided by their number. If I have two numbers per result, I can add them result by result, or first all of the one kind and then all of the other. The total is the same. It doesn't matter whether they are related. I do need independence in another place: when I multiply the probabilities of the children."

**Nuance:** for products, it's different. E(X · Y) = E(X) · E(Y) is guaranteed if X and Y are independent, but it can be wrong if they aren't.

#### Why is the expected maximum not the maximum of the expected values?

**What they are testing:** whether you mix up two orders of operations.

**How to reason:** take two children and k = 3.

**What I say:** "Each child has the expected value 2, so the maximum of these is 2. But the maximum profits from the luck of either child. It is 3 already if one of them has a 3, which happens in 5 of 9 results. The expected maximum is 2.44. Linearity is a rule about sums, and the maximum isn't a sum."

**Nuance:** I can still use linearity after I have written the maximum as a sum of yes/no questions. That is the trick of this page.

### About the last digit

#### Would `String.format("%.6f", value)` be right here?

**What they are testing:** whether you know what your library does with ties.

**How to reason:** find the rule of the method, and test it with a tie.

**What I say:** "No. Java's documentation says that this format rounds half up. For `2 64` the value is exactly 43.1640625. Java prints 43.164063, but half to even is 43.164062. So I round it myself."

**Nuance:** on all 10,000 inputs, this is the only one where the format gave a wrong output on my laptop. One wrong input is enough to fail. In C, `printf` usually rounds the stored value half to even. Then `2 64` is right, but `7 10` is wrong, because the stored value is below the middle.

#### Is the exact computation too slow?

**What they are testing:** whether you estimate before you decide.

**How to reason:** count the operations and the size of the numbers.

**What I say:** "There are at most 100 powers. Each number has at most 665 bits, that's 21 blocks of 32 bits. Even a slow multiplication of two such numbers needs a few hundred steps. A power needs fewer than ten multiplications. In total that is under a million small steps, about a hundredth of a second."

**Nuance:** for n = k = 10^6 it would be different. Then the numbers would have 20 million bits, and only `double` is realistic.

## 10. Follow-up questions the interviewer might ask

**"What is the expected minimum?"**
The minimum is at least x if all children have at least x, and that is ((k − x + 1) / k)^n. Add this for x = 1 to k. By symmetry, it equals k + 1 minus the expected maximum. O(k) powers, O(1) numbers.

**"Child i gets a number from 1 to r_i, with different r_i."**
P(all below x) is now a product of min(1, (x − 1) / r_i) over all children. Then add up as before. O(n · max r) time, O(1) space.

**"What is the expected total number of candies?"**
n · (k + 1) / 2, by linearity. The children don't even have to be independent. O(1).

**"What is the expected number of different values?"**
One yes/no question per value: does anybody have the value v? It is 1 − ((k − 1) / k)^n, the same for all v. So the answer is k · (1 − ((k − 1) / k)^n). One power, O(1) space.

**"What is the expected second largest number?"**
It is at least x if at least two children have at least x. The opposite is: nobody, or exactly one. With q = (x − 1) / k that is qⁿ + n · (1 − q) · qⁿ⁻¹. For n ≥ 2, add one minus this over all x. O(k) powers.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the maximum of the averages.** That gives (k + 1) / 2 for any number of children. For `2 3` it is 2 instead of 2.44.
- **Using P(maximum ≤ x) as if it were P(maximum = x).** The sum of x · (x / k)^n counts results several times. For `2 3` it gives `4.000000`, more than k (verified).
- **Believing that ties can't happen.** A tie has exactly seven decimals and ends in 5. So after cancelling, the bottom of the fraction is 2^7, perhaps times some fives. With k = 2, 4, 10, 20, 32 and 64, one input each hits this.
- **Thinking that linearity needs independence.** Then you would not dare to use the short solution.

### Implementation mistakes

> [!MISTAKE] Rounding the middle always up
> With "half or more goes up", `2 64` prints `43.164063` instead of `43.164062` (verified). The other five ties are still right, because there the even digit is above. So the example and most tests don't show this bug.

- **Rounding the middle always down.** Then `7 2` prints `1.992187` instead of `1.992188` (verified).
- **Trusting the stored `double`.** For `7 10`, the plain sum rounds to 9.191957 if the method looks at the stored value (verified with `BigDecimal` and `HALF_EVEN`).
- **Using x instead of x − 1 in the power.** The sum loses 1. `2 3` prints `1.444444`, and `1 1` prints `0.000000` (verified).
- **Computing k^n in `long`.** 100^10 is 10^20, which is above the limit of about 9.2 · 10^18.
- **In Approach 2: adding the new count to `smaller`.** The count for 0 becomes 0 before it is added, so everything stays 0. `2 3` prints `0.000000` (verified).
- **In Approach 2: forgetting `ways[0] = 1`.** Again everything is 0 (verified).

## 12. Pattern recognition

**The pattern:** the expected value of a whole number X ≥ 0 is P(X ≥ 1) + P(X ≥ 2) + …. More generally: split a number into yes/no questions and add their probabilities.

**Signals in the problem statement:**

- "Expected" or "average" together with a maximum or a minimum.
- Many independent random numbers, so "all of them are below x" is a power.
- "How many … on average": one yes/no question per object.
- Counting "at most x" is easy, but "exactly x" is not.

**Related problems in this list:**

- [[cses-dice-probability|Dice Probability]]: the rules for adding and multiplying, and a table of probabilities.
- [[cses-moving-robots|Moving Robots]]: linearity with one question per square of a chessboard.
- [[cses-inversion-probability|Inversion Probability]]: linearity with one question per pair, and many more ties.
- [[cses-counting-sequences|Counting Sequences]]: counting with "all values are allowed" minus "one is missing".

**Takeaway:** if "exactly" is hard, ask "at least" or "at most". And an expected value of a sum can always be split.

## 13. 60-second revision card

**Key insight:** E(maximum) = the sum over x of P(maximum ≥ x), and P(maximum ≥ x) = 1 − ((x − 1) / k)^n.

**Invariant:** after the step for x, `total` is the number of blocks in the layers 1 to x, over all k^n results.

**Complexity:** O(k) powers of big numbers, a few big numbers of space.

**Code skeleton:**

```java title="Candy Lottery with exact rounding"
import java.math.BigInteger;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        BigInteger outcomes = BigInteger.valueOf(k).pow(n), total = BigInteger.ZERO;
        for (int x = 1; x <= k; x++) {                      // outcomes with a maximum of at least x
            total = total.add(outcomes.subtract(BigInteger.valueOf(x - 1).pow(n)));
        }
        BigInteger[] parts = total.multiply(BigInteger.valueOf(1_000_000)).divideAndRemainder(outcomes);
        long units = parts[0].longValue();
        int half = parts[1].shiftLeft(1).compareTo(outcomes);
        if (half > 0 || half == 0 && units % 2 == 1) units++;   // half to even
        System.out.println(units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1));
    }
}
```

**Main traps:**

- The power is (x − 1)^n, not x^n.
- Ties exist: `2 64` goes down, `7 10` goes up.
- A `double` can lie on the wrong side of a tie.
- Print six decimals, with zeros.

**What to say in one breath:** "The expected maximum is the sum of the probabilities that the maximum is at least x, for x from 1 to k. That's linearity of expectation. The maximum is below x if all n independent children are below x, so I subtract (x − 1)^n from k^n. I add these counts exactly, divide by k^n once, and round half to even with the rest of the division."
