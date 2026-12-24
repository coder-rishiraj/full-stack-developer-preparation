---
problemId: cses-inversion-probability
title: Inversion Probability
source: cses
sourceUrl: https://cses.fi/problemset/task/1728
difficulty: hard
patterns: [mathematics, counting, combinatorics]
relatedLessons: [a1-time-complexity, a1-recursion, a2-frequency-counting, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get n numbers r_1, r_2, …, r_n. They describe a random array x: the value x_i is a random whole number from 1 to r_i, all equally likely.

An **inversion** is a pair of positions with the larger value first: a < b and x_a > x_b. For example, the array 3 1 2 has two inversions: (3, 1) and (3, 2).

How many inversions does the random array have on average? Print this number with six digits after the point.

**Example 1** (the CSES example)

```text
Input     Output
3         1.057143
5 2 7
```

There are 5 · 2 · 7 = 70 possible arrays. All of them together have 74 inversions. The average is 74 / 70 = 1.0571428…

**Example 2** (an extra example)

```text
Input     Output
2         0.250000
2 2
```

The possible arrays are 1 1, 1 2, 2 1 and 2 2. Only 2 1 has an inversion. The average is 1 / 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 1 ≤ r_i ≤ 100.
- The answer is rounded to six decimal places, "rounding half to even". (If a number lies exactly in the middle between two candidates, the one with the even last digit is taken.)
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The calculation itself is short. The last digit of the output is the real enemy, so test it with care.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Take the array of ranges `5 2`. List the 10 possible arrays and count those with an inversion.
3. Now take `5 2 7`. Do you need all 70 arrays, or can you work with smaller pieces?
4. Write a program for n = 100.
5. Compare with these outputs: `64 46` gives 0.632812, and `2 5 64` gives 0.139062.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The number of inversions is a number of pairs. Look at one pair of positions alone. Do the other positions matter for it?

> [!HINT] Hint 2: the kind of tool you need
> Linearity of expectation: the average number of inversions is the sum over all pairs of the probability that this pair is an inversion. The pairs influence each other, but that doesn't matter for a sum.

> [!HINT] Hint 3: almost the whole plan
> For ranges p (first) and q (second), count the pairs of values with u > v. If p ≤ q, the probability is (p − 1) / (2q). If p > q, it is (2p − q − 1) / (2p). Add these fractions exactly with `BigInteger`, not with `double`. At the end, compare twice the rest of the division with the bottom. If both are equal, choose the even last digit.

**Check yourself before revealing the walkthrough**

- [ ] `5 2 7` gives 1.057143
- [ ] One number gives 0.000000
- [ ] `64 46` gives 0.632812, and not 0.632813
- [ ] `2 5 64` gives 0.139062, and not 0.139063
- [ ] I can explain why the answer changes if the ranges are given in another order

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each position has its own range. The values are chosen independently, and each value from 1 to r_i has the same probability?

**Interviewer:** Yes.

**Me:** And equal values are not an inversion?

**Interviewer:** Right, the first one must be strictly larger.

**Me:** Let me take the ranges 5 and 2. There are 10 possible pairs of values. I mark the inversions.

```text
              second value
first value      1    2
     1           .    .
     2           X    .
     3           X    X
     4           X    X
     5           X    X            7 of 10 are inversions
```

**Me:** So this pair is an inversion with probability 7/10. With the ranges swapped, 2 first and then 5, only "2 before 1" works. That's 1/10. So the order of the input matters.

**Interviewer:** Yes. And three positions?

**Me:** For `5 2 7`, I could list 70 arrays. But an array has three pairs of positions. I think I can compute the three probabilities separately and add them. The pairs share positions, so they aren't independent. But for a sum of averages that's not needed.

**Interviewer:** Good. How do you print the result?

**Me:** That's the part that worries me. "Half to even" only matters if the exact answer ends in half a millionth. The ranges 64 and 46 give 81/128 = 0.6328125. That's exactly such a case. So I must not decide this with rounded numbers.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | There are at most 4950 pairs of positions. Looking at each pair is cheap. |
| r_i ≤ 100 | Up to 100^100 arrays, so listing is impossible. But one pair has at most 10,000 pairs of values. |
| Six decimals, half to even | Exact ties are common here. The sum must be exact. |
| Time limit 1 s | Big numbers with some hundred bits are no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All values of a range are equally likely, and the positions are independent | For one pair, all r_a · r_b pairs of values are equally likely. So I can count. |
| Equal values are no inversion | The comparison is strict. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rounding is meant for the exact value | The statement gives a rule for exact ties. Official tests such as `64 46` contain one. |
| "Expected number" is the average over all arrays | This is the usual meaning of the word. |

### Edge cases I will keep in mind

- One position, so no pair.
- All ranges are 1.
- Equal ranges.
- The same ranges in another order.
- An exact tie.
- A tie where a `double` sum lands on the wrong side.
- The largest input.

## 4. Think out loud: from first idea to best solution

> "Listing all arrays is the definition. By linearity, I can go pair by pair instead. For one pair, I count with a loop. Then I find a formula for this count, and its bottoms are so small that the exact sum gets easy too."

### Approach 1: List every array (too slow)

#### What I say out loud

> "I build all possible arrays with a recursion, count the inversions in each, and divide the total by the number of arrays."

#### Intuition

All arrays are equally likely. So the average is the total number of inversions divided by the number of arrays. That's the definition, written as a program.

#### Algorithm

1. `tryAll(i, x, r)`: if all positions have a value, return the number of inversions of x.
2. Else try the values 1 to r[i] at position i, and add up the results.
3. Divide by r_1 · r_2 · … · r_n and round exactly.

#### Why it is correct

Each array is built once. In a finished array, the two loops look at each pair of positions once.

#### Dry run

`5 2 7`, grouped by the first value. Each group has 14 arrays.

| First value | Inversions in its 14 arrays | Running total |
|---|---|---|
| 1 | 1 | 1 |
| 2 | 10 | 11 |
| 3 | 19 | 30 |
| 4 | 21 | 51 |
| 5 | 23 | 74 |

74 / 70 is 1,057,142 millionths, and there is a rest of 60. Twice the rest is 120, which is more than 70. So it is rounded up: `1.057143`.

#### Java code

```java title="Approach 1: list every array (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] r = new int[n];
        StringTokenizer line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) r[i] = Integer.parseInt(line.nextToken());

        BigInteger arrays = BigInteger.ONE;                 // how many arrays there are
        for (int x : r) arrays = arrays.multiply(BigInteger.valueOf(x));
        BigInteger inversions = BigInteger.valueOf(tryAll(0, new int[n], r));
        System.out.println(sixDecimals(inversions, arrays));
    }

    /** The number of inversions in all arrays that start with x[0], ..., x[i - 1], added up. */
    static long tryAll(int i, int[] x, int[] r) {
        if (i == r.length) return inversions(x);
        long total = 0;
        for (int value = 1; value <= r[i]; value++) {
            x[i] = value;
            total += tryAll(i + 1, x, r);
        }
        return total;
    }

    static int inversions(int[] x) {
        int count = 0;
        for (int b = 0; b < x.length; b++) {
            for (int a = 0; a < b; a++) if (x[a] > x[b]) count++;
        }
        return count;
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

The method `sixDecimals` is the same in all programs on this page. It computes the number of **millionths** and a rest. Twice the rest is compared with the bottom: larger means up, smaller means down, and equal is a **tie**, which goes to the even number. [[cses-dice-probability|Dice Probability]] explains this step by step.

#### Time complexity

**O(R · n²)**, where R is the product of all ranges. With ten positions and ranges of 5, that is 9.8 million arrays with 45 pairs each. For n = 100 it's impossible.

#### Space complexity

**O(n)** for the array and the recursion.

#### The bridge to the next approach

> "For each array, I count the pairs one by one. Take the pair of the first two positions. Whether it's an inversion doesn't depend on the third value. Still, I look at it again for each of the 7 third values. So I should turn the loops around: first choose the pair, then count its values."

### Approach 2: Go pair by pair

#### What I say out loud

> "The number of inversions is a sum with one 0 or 1 for each pair of positions. The average of a sum is the sum of the averages. So I need the probability of an inversion for each pair, and I add them."

#### Intuition

This is **linearity of expectation**. For each pair of positions, take a counter that is 1 if the pair is an inversion, and 0 if not. Its average is the probability of an inversion. [[cses-candy-lottery|Candy Lottery]] shows why averages may be added even if the counters depend on each other.

```mermaid title="Ranges 5 2 7: three pairs instead of 70 arrays"
flowchart TD
    A["74 inversions in 70 arrays"] --> B["positions 1, 2 (ranges 5, 2)"]
    A --> C["positions 1, 3 (ranges 5, 7)"]
    A --> D["positions 2, 3 (ranges 2, 7)"]
    B --> B1["7 of 10 pairs of values, each in 7 arrays: 49"]
    C --> C1["10 of 35 pairs of values, each in 2 arrays: 20"]
    D --> D1["1 of 14 pairs of values, each in 5 arrays: 5"]
```

Notice that 49 + 20 + 5 = 74. It's the same total as in Approach 1, sorted by pairs and not by arrays.

To count the good values of one pair, fix the first value u. The second value must be smaller, so it is one of 1, …, u − 1. But it's also at most r_b. So there are min(u − 1, r_b) choices.

#### Algorithm

1. Compute `arrays`, the product of all ranges.
2. For each pair of positions a < b: `good` is the sum of min(u − 1, r_b) for u = 1 to r_a.
3. The other positions can have any values. That gives `arrays / (r_a · r_b)` arrays for each good pair of values. Add `good` times this number to `inversions`.
4. Divide `inversions` by `arrays` and round exactly.

#### Why it is correct

Each inversion in some array belongs to one pair of positions. For this pair, it is counted once: with its own two values, and with the choice of the other values. So `inversions` is the total over all arrays. The division `arrays / (r_a · r_b)` has no rest, since both ranges are factors of the product.

All numbers are whole, so nothing is lost before the rounding.

#### Dry run

`5 2 7`, `arrays` = 70:

| Pair of ranges | min(u − 1, r_b) for u = 1, 2, … | `good` | Other arrays | `inversions` |
|---|---|---|---|---|
| 5, 2 | 0, 1, 2, 2, 2 | 7 | 7 | 49 |
| 5, 7 | 0, 1, 2, 3, 4 | 10 | 2 | 69 |
| 2, 7 | 0, 1 | 1 | 5 | 74 |

74 / 70 gives `1.057143`.

#### Java code

```java title="Approach 2: go pair by pair"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] r = new int[n];
        StringTokenizer line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) r[i] = Integer.parseInt(line.nextToken());

        BigInteger arrays = BigInteger.ONE;                 // how many arrays there are
        for (int x : r) arrays = arrays.multiply(BigInteger.valueOf(x));

        BigInteger inversions = BigInteger.ZERO;            // in all arrays together
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < b; a++) {
                int good = 0;                               // pairs of values with x_a > x_b
                for (int value = 1; value <= r[a]; value++) good += Math.min(value - 1, r[b]);
                BigInteger others = arrays.divide(BigInteger.valueOf(r[a] * r[b]));
                inversions = inversions.add(others.multiply(BigInteger.valueOf(good)));
            }
        }
        System.out.println(sixDecimals(inversions, arrays));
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

**O(n² · (r + d))**, where r is the largest range and d is the length of `arrays`, at most 665 bits. For n = r = 100 there are 4950 pairs. The inner loop makes 495,000 steps, and there are a few operations with big numbers per pair. That's far below one second.

A double loop over both values would also be possible: 4950 · 10,000 = 50 million steps.

#### Space complexity

**O(n + d)**: the ranges and a few big numbers.

#### The bridge to the next approach

> "The sums 0 + 1 + 2 + 2 + 2 follow a pattern: they grow and then stay at r_b. I know a formula for 1 + 2 + … + m. So the inner loop can go. And maybe the fractions get simpler too."

### Approach 3: A formula per pair, and one counter per bottom (recommended)

#### What I say out loud

> "For ranges p and q there are two cases. If p ≤ q, the probability is (p − 1) / (2q). If p > q, it's (2p − q − 1) / (2p). In both cases, the bottom is twice the larger range. So there are only 100 different bottoms. I add up the tops per bottom in normal numbers, and combine the 100 fractions at the end."

#### Intuition

Draw all pairs of values as a rectangle. The inversions are the cells below the diagonal.

```text
p = 5, q = 2 (p > q)             p = 2, q = 5 (p <= q)

        v = 1  2                         v = 1  2  3  4  5
u = 1       .  .                 u = 1       .  .  .  .  .
u = 2       X  .                 u = 2       X  .  .  .  .
u = 3       X  X
u = 4       X  X                 a triangle with p - 1 rows:
u = 5       X  X                 0 + 1 + ... + (p - 1)

all p * q cells without the part 1 + 2 + ... + q
```

**Case p ≤ q.** Row u has u − 1 marks. The sum 0 + 1 + … + (p − 1) is p(p − 1)/2. Divide by the p · q cells:

p(p − 1) / (2pq) = **(p − 1) / (2q)**.

**Case p > q.** Now it's easier to look at the columns. For a fixed second value v, the first value must be v + 1, …, p. These are p − v choices. The sum over v = 1 to q is pq − q(q + 1)/2. Divide by pq:

1 − (q + 1) / (2p) = **(2p − q − 1) / (2p)**.

Notice that one range cancels each time. The bottom that stays is 2 · max(p, q), at most 200. In Approach 2, the bottom was the product of all ranges.

#### Algorithm

1. For each pair of positions: let m be the larger of the two ranges. Add p − 1 or 2p − q − 1 to `tops[m]`.
2. The answer is the sum of `tops[m] / (2m)` over all m. Leave the 2 for the end. Start with top = 0 and bottom = 1. For each m with `tops[m] > 0`:
   new top = top · m + bottom · `tops[m]`, new bottom = bottom · m.
3. Multiply the bottom by 2 and round exactly, half to even.

#### Why it is correct

- **Linearity:** as in Approach 2, the answer is the sum of the probabilities of the pairs.
- **The formula:** derived above by counting cells. Check p = q: the first case gives (p − 1) / (2p). This fits, because (p − 1)/p is the probability that the values differ, and then each order is equally likely.
- **Adding per bottom:** fractions with the same bottom are added by adding the tops. That's exact, and the numbers are small: at most 4950 pairs with a top of at most 198.
- **Combining:** top/bottom + t/m = (top · m + bottom · t) / (bottom · m). That is the rule for adding fractions, with whole numbers only.

In short, for the interviewer: "The expected number is the sum of the probabilities of all pairs. For one pair, I count cells in a rectangle, and the bottom is twice the larger range. I collect the tops for each bottom, add the fractions exactly, and round once."

**Why not `double`?** Because of the ties. I tested this with exact fractions:

- Two positions: of all 10,000 inputs, 63 are exact ties.
- Three positions: of all 1,000,000 inputs, 1984 are ties. For 485 of them, the sum in `double` lies on the wrong side, so correct rounding of the stored value gives a wrong last digit.

The example with the smallest ranges is `2 5 64`. The exact answer is 0.1390625, and the even digit is below: 0.139062. But the `double` sum is 0.13906250000000000555…, a tiny bit too large. It gets rounded to 0.139063.

#### Dry run

`5 2 7`:

| Pair of ranges | Case | Added to |
|---|---|---|
| 5, 2 | p > q: 2 · 5 − 2 − 1 = 7 | `tops[5]` = 7 |
| 5, 7 | p ≤ q: 5 − 1 = 4 | `tops[7]` = 4 |
| 2, 7 | p ≤ q: 2 − 1 = 1 | `tops[7]` = 5 |

| m | `tops[m]` | top | bottom |
|---|---|---|---|
| start | | 0 | 1 |
| 5 | 7 | 0 · 5 + 1 · 7 = 7 | 5 |
| 7 | 5 | 7 · 7 + 5 · 5 = 74 | 35 |

With the 2, the fraction is 74 / 70. That is 1,057,142 millionths, rest 60, and twice 60 is more than 70. It prints `1.057143`.

#### Java code

```java title="Approach 3: a formula per pair, and one counter per bottom"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.StringTokenizer;

public class Main {
    static final int MAX = 100;                             // the largest possible range

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] r = new int[n];
        StringTokenizer line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) r[i] = Integer.parseInt(line.nextToken());

        long[] tops = new long[MAX + 1];                    // the answer is the sum of tops[m] / (2m)
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < b; a++) {
                if (r[a] <= r[b]) tops[r[b]] += r[a] - 1;
                else tops[r[a]] += 2 * r[a] - r[b] - 1;
            }
        }

        BigInteger top = BigInteger.ZERO, bottom = BigInteger.ONE;  // the sum of tops[m] / m so far
        for (int m = 1; m <= MAX; m++) {
            if (tops[m] == 0) continue;                     // no pair, or nothing to add
            top = top.multiply(BigInteger.valueOf(m)).add(bottom.multiply(BigInteger.valueOf(tops[m])));
            bottom = bottom.multiply(BigInteger.valueOf(m));
        }
        System.out.println(sixDecimals(top, bottom.shiftLeft(1)));  // the 2 in tops[m] / (2m)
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

**O(n² + r · d)** with r = 100 and d = the length of the bottom. There are at most 4950 pairs with a few steps each, and then at most 100 rounds with big numbers. The bottom is at most 100! (the product of 1 to 100), which has 525 bits, and the factor 2.

#### Space complexity

**O(n + r + d)**: the ranges, 101 counters and a few big numbers.

## 5. Comparison table

n = number of positions, r = largest range, R = product of all ranges, d = length of the largest number (at most 665 bits). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every array | O(R · n²) | O(R · n²) | O(n) |
| 2. Pair by pair | O(n² · (r + d)) | O(n² · (r + d)) | O(d) |
| 3. Formula and counters | O(n² + r · d) | O(n² + r · d) | O(r + d) |

The n ranges of the input are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every array | It is the definition | Only tiny inputs | To check the others |
| 2. Pair by pair | No formula to derive, exact | A loop per pair, a big division per pair | If you don't trust your formula |
| 3. Formula and counters | Few steps, small bottoms, exact | Two cases that are easy to swap | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you are short of time, give Approach 2. It is also exact and fast enough, and you need no formula. The big step is the same in both: one pair at a time.

**Is it optimal?** For n ≤ 100, there is nothing to gain. For a large n, you don't have to look at all pairs: count how often each range occurred before. That is in the follow-ups.

**When another one is better in practice:** in a normal program, nobody needs the sixth decimal of an average to be rounded by a special rule. There, a `double` and Approach 3 without big numbers is right: about ten lines. Say this, and then say why this problem is different.

**Where to stop:** after the exact rounding. Don't try to repair the `double` with a small tolerance. On Candy Lottery, that could be checked for all 10,000 inputs. Here there are far too many inputs, and I have no proof that it always works.

## 7. Interview script: code it and test it

### What I say while coding

> "`tops[m]` collects the tops of all fractions with the bottom 2m. These are small numbers, a `long` is more than enough."

> "The pair is ordered: r[a] comes first. If the first range is not larger, I add r[a] − 1. Otherwise I add 2 · r[a] − r[b] − 1."

> "Now I add up to 100 fractions. I don't look for the smallest common bottom. I multiply the bottoms. The number has 525 bits at most, that's fine."

> "The rounding is the last step and the only one. Twice the rest against the bottom: larger is up, equal is up only for an odd number."

### Testing out loud

**A normal case, `5 2 7`:** the counters are 7 at 5 and 5 at 7. The fraction is 74 / 70. It prints `1.057143`. Correct.

**The same ranges in another order, `7 5 2`:** the pairs give 14 − 5 − 1 = 8, 14 − 2 − 1 = 11 and 10 − 2 − 1 = 7. So `tops[7]` is 19 and `tops[5]` is 7. The fraction is 144 / 70. It prints `2.057143`. That's larger, as it should be, since the large ranges come first.

**One position, `100`:** there is no pair, and the fraction is 0 / 2. It prints `0.000000`. Correct.

**All ranges 1, `1 1 1`:** each pair adds 0. The counter stays 0 and is skipped. It prints `0.000000`. Correct.

**Equal ranges, `2 2`:** the first case adds 1 to `tops[2]`. The fraction is 1 / 4. It prints `0.250000`. Correct.

**A tie, `64 46`:** 128 − 46 − 1 = 81, so 81 / 128. That is 632,812 millionths with the rest 64. Twice 64 is 128: a tie. 632,812 is even, so it stays. It prints `0.632812`. Correct.

**A tie that a `double` gets wrong, `2 5 64`:** `tops[5]` = 1, `tops[64]` = 1 + 4 = 5. The fraction is 89 / 640, which is 139,062 millionths with the rest 320. A tie, and even. It prints `0.139062`. Correct.

**The largest input, 100 times the range 100:** each of the 4950 pairs adds 99. The fraction is 490,050 / 200. It prints `2450.250000`. By hand: 4950 · 0.495 = 2450.25. Correct.

**Official tests:** the site stores 12 CSES tests for this problem. Approaches 2 and 3 pass all of them. Approach 1 passes 11, and I skipped the one with the ranges 79 99 37 66 94. Three of the tests are ties: `64 46`, `5 38 64 95` and `64 64 75`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Independent positions, strict comparison, rounding |
| Small example | 4 min | The rectangle for 5 and 2 |
| Pair by pair | 6 min | Linearity, and why dependence is no problem |
| Formula | 7 min | Two cases, check with p = q |
| Code | 10 min | Counters, adding fractions, exact rounding |
| Test | 6 min | Another order, a tie |
| Challenges and follow-ups | 6 min | `double`, large n |
| Reserve | 2 min | |

**Where the time should go:** first into the sentence "one pair at a time". After that, into the output. The formula is only school mathematics.

**If you get stuck:**

1. Take two positions only. If you can solve two, you can solve all, because the answer is a sum over pairs.
2. If the formula fails, keep the loop with min(u − 1, r_b). It is fast enough.
3. If your last digit is wrong, print the rest of the division. Look whether twice the rest is equal to the bottom.

## 9. Interviewer challenges

### About the pairs

#### Two pairs can share a position. Aren't you ignoring that?

**What they are testing:** whether you can defend linearity.

**How to reason:** go back to the table of all arrays.

**What I say:** "They do depend on each other. If the first value is very large, it's probably in an inversion with both others. But I only compute an average of a sum. In the list of all 70 arrays, I can count the inversions array by array, or pair by pair: 49 + 20 + 5. Both give 74. The dependence doesn't change the total."

**Nuance:** it would matter for other questions, such as "What is the probability of no inversion at all?" There, I couldn't multiply the probabilities of the pairs.

### About the exact sum

#### Why is a `double` not good enough? It has 16 digits.

**What they are testing:** whether you know when a tiny error is visible.

**How to reason:** ask how far the true value can be from the point where the rounding changes.

**What I say:** "Normally, 16 digits are plenty. But at a tie, the true value lies exactly on the border between two outputs. There, any error, however small, can choose the wrong side. For `2 5 64`, the true value is 0.1390625, and the sum in `double` is larger by about 5 · 10^-18. That's enough to print a 3 instead of a 2."

**Nuance:** fractions like 1/10 have no exact form in binary, but 5/128 has one. So `64 46` is stored exactly, and then only the rounding rule matters. Java's `String.format("%.6f", …)` rounds half up and prints 0.632813 for it, which is wrong too.

#### How big do your numbers get? Is `BigInteger` slow here?

**What they are testing:** whether you can estimate big number arithmetic.

**How to reason:** look at the largest possible product of the bottoms.

**What I say:** "The bottom is a product of different numbers up to 100. At most that's 100 factorial, with 525 bits, about 17 blocks of 32 bits. I multiply these numbers by small ones about 300 times. So it's a few thousand small steps. The loop over the pairs is of the same size."

**Nuance:** if you added the fractions of all 4950 pairs one after the other without cancelling, the bottom would be a product of 4950 numbers, with up to about 38,000 bits. That's why I collect equal bottoms first.

### About the formula

#### Can you check the formula quickly?

**What they are testing:** how you find your own mistakes.

**How to reason:** use cases where you know the answer without a formula.

**What I say:** "If q = 1, the first value must be at least 2, so the probability is (p − 1) / p. My second case gives (2p − 2) / (2p), the same. If p = 1, there's never an inversion, and the first case gives 0. And for p = q, both cases give (p − 1) / (2p). So they fit together at the border."

**Nuance:** the last check also shows that it doesn't matter whether the comparison in the code is ≤ or <.

## 10. Follow-up questions the interviewer might ask

**"n is 10^6, and the ranges are still at most 100."**
Keep an array `seen`, where `seen[p]` is the number of earlier positions with the range p. For each new range q, go through the 100 possible p and add `seen[p]` times the top to the right counter. O(n · r) time, O(r) extra space. The counters reach at most about 10^14, which fits into `long`.

**"The array is a random permutation of 1 to n."**
Each pair is an inversion with probability 1/2, because both orders are equally likely. So the answer is n(n − 1) / 4. O(1). The values are not independent there, and linearity doesn't care.

**"The value at position i is chosen from l_i to r_i."**
Count for each first value u how many second values are smaller: u − l_b, but at least 0 and at most the size of the range. O(n² · r), as in Approach 2. The bottom of a pair is the product of the two sizes.

**"Print the exact fraction."**
Top and bottom are there already. Divide both by their greatest common divisor. The additional cost is one gcd of two numbers with some hundred bits.

**"How many inversions does a given, fixed array have?"**
That's a different problem, without chance. Count with a merge sort or a Fenwick tree in O(n log n) time and O(n) space. [[cses-sliding-window-inversions|Sliding Window Inversions]] uses the same counting.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using 1/2 for every pair.** That would be right for different values in a random order. Here, equal values are possible, and the ranges differ. For `5 2 7` it would give 1.5.
- **Avoiding the sum over pairs because they share positions.** Linearity holds without independence.
- **Counting equal values as inversions.** `5 2 7` gives `1.542857`, and `1 1` gives `1.000000` instead of 0 (verified).
- **Thinking that ties are too rare to matter.** 3 of the 12 official tests stored in this app are ties.

### Implementation mistakes

> [!MISTAKE] Adding with `double` and hoping for the best
> All small examples are right, and then `2 5 64` gives 0.139063 instead of 0.139062 (verified: the stored sum, rounded half to even with `BigDecimal`). Of all inputs with three positions, 485 fail in this way.

- **Rounding half up.** `64 46` prints `0.632813`, and `5 38 64 95` prints `0.920313` (verified). The right last digit is 2 in both cases.
- **Using one formula for both cases.** With (p − 1) / (2q) for all pairs, `5 2 7` prints `1.357143` (verified). The loop without the `min` has the same bug.
- **Swapping the two ranges.** Then you count the pairs with the smaller value first. `5 2 7` prints `1.457143` (verified).
- **Forgetting the 2 in the bottom.** The answer doubles: `2.114286` (verified).
- **Losing the zeros after the point.** 17,045 millionths are 0.017045, not 0.17045.

## 12. Pattern recognition

**The pattern:** the expected number of pairs with a property is the sum of the probabilities of all pairs. For one pair, everything else can be ignored.

**Signals in the problem statement:**

- "Expected number of inversions", or of any other kind of pair.
- The elements are random and independent, but not equal in their ranges.
- Small limits together with an exact rounding rule: a hint to compute with exact fractions.

**Related problems in this list:**

- [[cses-candy-lottery|Candy Lottery]]: expected values and linearity from the beginning, with six ties.
- [[cses-dice-probability|Dice Probability]]: the rules for probabilities. There, `double` is safe.
- [[cses-moving-robots|Moving Robots]]: linearity over squares instead of pairs.
- [[cses-permutation-inversions|Permutation Inversions]]: counting arrays with an exact number of inversions.
- [[cses-sliding-window-inversions|Sliding Window Inversions]]: counting inversions in given arrays.

**Takeaway:** split the average into single pairs. And when a statement gives a rule for ties, look for ties.

## 13. 60-second revision card

**Key insight:** the answer is the sum over all pairs of P(x_a > x_b). For ranges p and q, it is (p − 1) / (2q) if p ≤ q, and (2p − q − 1) / (2p) if p > q.

**Invariant:** while the fractions are combined, top / (2 · bottom) is the exact sum over all pairs whose larger range has been handled.

**Complexity:** O(n²) for the pairs, then at most 100 steps with numbers of about 530 bits. O(n + 100) small numbers of space.

**Code skeleton:**

```java title="Inversion Probability with exact fractions"
import java.math.BigInteger;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        int[] r = new int[n];
        long[] tops = new long[101];                        // the answer is the sum of tops[m] / (2m)
        for (int b = 0; b < n; b++) {
            r[b] = in.nextInt();
            for (int a = 0; a < b; a++) {
                if (r[a] <= r[b]) tops[r[b]] += r[a] - 1;
                else tops[r[a]] += 2 * r[a] - r[b] - 1;
            }
        }
        BigInteger top = BigInteger.ZERO, bottom = BigInteger.ONE;
        for (int m = 1; m <= 100; m++) {
            if (tops[m] == 0) continue;
            top = top.multiply(BigInteger.valueOf(m)).add(bottom.multiply(BigInteger.valueOf(tops[m])));
            bottom = bottom.multiply(BigInteger.valueOf(m));
        }
        bottom = bottom.shiftLeft(1);
        BigInteger[] parts = top.multiply(BigInteger.valueOf(1_000_000)).divideAndRemainder(bottom);
        long units = parts[0].longValue();
        int half = parts[1].shiftLeft(1).compareTo(bottom);
        if (half > 0 || half == 0 && units % 2 == 1) units++;   // half to even
        System.out.println(units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1));
    }
}
```

**Main traps:**

- The order of the two ranges matters.
- Equal values are no inversion.
- Ties happen: no `double`, no rounding half up.
- Print six decimals, with zeros.

**What to say in one breath:** "By linearity, I add the probability of an inversion over all pairs of positions. For one pair, I count the cells of a rectangle where the first value is larger. The fraction has twice the larger range as its bottom. I collect the tops per bottom, add these at most 100 fractions exactly with `BigInteger`, and round half to even by comparing twice the rest with the bottom."
