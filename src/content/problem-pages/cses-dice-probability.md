---
problemId: cses-dice-probability
title: Dice Probability
source: cses
sourceUrl: https://cses.fi/problemset/task/1725
difficulty: medium
patterns: [mathematics, dynamic-programming, counting]
relatedLessons: [a11-1d-dp, a11-memoization, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You throw a dice n times. Each throw shows a number from 1 to 6. Add up all n numbers. How likely is it that the sum is at least a and at most b? Print this probability with six digits after the point.

A probability is a number from 0 (it never happens) to 1 (it always happens).

**Example 1** (the CSES example)

```text
Input      Output
2 9 10     0.194444
```

Two throws have 6 · 6 = 36 possible results, such as "first 4, then 5". Seven of them have the sum 9 or 10: 3+6, 4+5, 5+4, 6+3, 4+6, 5+5, 6+4. So the probability is 7 / 36 = 0.19444…

**Example 2** (an extra example)

```text
Input      Output
1 2 2      0.166667
```

There is one throw, and it must show a 2. That is one result of six: 1 / 6 = 0.16666… The seventh digit is a 6, so the sixth digit is rounded up to 7.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 1 ≤ a ≤ b ≤ 6n.
- The answer is rounded to six decimal places, "rounding half to even". (If a number lies exactly in the middle between two candidates, the one with the even last digit is taken.)
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need no formula from a statistics book. Counting is enough.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down how many of the 36 results of two throws have the sum 2, 3, …, 12.
3. Use that list to find the numbers for three throws. Don't write down all 216 results.
4. Write the program. Which numbers become very large?
5. Test with both examples, with a range that contains every sum, and with n = 100.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The sum 9 after three throws can come from different sums after two throws. If the last throw is a 4, what was the sum before it?

> [!HINT] Hint 2: the kind of tool you need
> You don't need to remember the single throws, only the sum so far. Keep a table with one entry per sum. It is filled again after each throw. This is dynamic programming.

> [!HINT] Hint 3: almost the whole plan
> Let `chance[s]` be the probability that the sum so far is s. At the start, `chance[0]` is 1. For each throw, make a new table: every old sum s gives a sixth of its probability to s + 1, s + 2, …, s + 6. After n throws, add up `chance[a]` to `chance[b]`. Then round to six digits, and don't forget the zeros at the front of the decimals.

**Check yourself before revealing the walkthrough**

- [ ] `2 9 10` gives 0.194444
- [ ] `1 2 2` gives 0.166667, and not 0.166666
- [ ] `3 3 3` gives 0.004630, with all its zeros
- [ ] `8 2 48` gives 1.000000
- [ ] I can say why the probabilities for the different sums may be added
- [ ] I can say why one throw divides by 6

## 3. Interview script: understand the problem (≈3 min)

**Me:** I throw a dice n times and look at the sum. Is it a fair dice, so that all six sides are equally likely?

**Interviewer:** Yes. And a throw doesn't influence the next one.

**Me:** Then all sequences of n throws are equally likely. I can count: the sequences with a good sum, divided by all sequences. Let me do that for two throws.

```text
              second throw
first throw   1   2   3   4   5   6
     1        2   3   4   5   6   7
     2        3   4   5   6   7   8
     3        4   5   6   7   8  [9]
     4        5   6   7   8  [9] [10]
     5        6   7   8  [9] [10] 11
     6        7   8  [9] [10] 11  12
```

**Me:** Seven marked cells of 36. That's 0.19444. I also see that the sums are *not* equally likely: 7 appears six times, and 12 only once.

**Interviewer:** Right. What about n = 100?

**Me:** 6^100 sequences is a number with 78 digits. I can't list them, and I can't store that number in a `long`. But there are at most 600 different sums. So I'd rather count per sum.

**Interviewer:** And the output format?

**Me:** Exactly six decimals, also for 1.000000. And the statement says how to round when a number lies exactly in the middle. I'll come back to that when I print.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | 6^n outcomes can't be listed. But there are at most 600 sums, so a table is tiny. |
| 1 ≤ a ≤ b ≤ 6n | The range is never empty and never goes past the largest sum. But a and b may be smaller than n, the smallest possible sum. |
| Six decimals, half to even | I need a rounding step that I understand. |
| Time limit 1 s | A few hundred thousand steps are no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every side has probability 1/6 | All sequences of n throws are equally likely, so counting works. |
| The throws don't influence each other | I may multiply the probabilities of the throws. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| "Between a and b" includes a and b | Example 1 shows it: both 9 and 10 are counted. |
| The answer may be 0.000000 | For example if b is smaller than n. The program needs no special case for it. |

### Edge cases I will keep in mind

- One throw.
- A range that starts below the smallest possible sum.
- A range that no sum can reach.
- A range with every sum: the answer is 1.
- A very small probability, with zeros after the point.
- The largest n.
- A result that is very close to the middle between two outputs.

## 4. Think out loud: from first idea to best solution

> "First I'd try every sequence and count the good ones. That's right but far too slow. Then I notice that only the sum so far matters, so I count sequences per sum in a table. The counts get huge, but I only need a fraction. So I store probabilities instead of counts."

This page is the first one about probability in this list, so here are the three rules that we need. The next page, [[cses-candy-lottery|Candy Lottery]], builds on them and adds the idea of an *expected value*.

**Rule 1: count, if all results are equally likely.** An **outcome** is one complete result of the experiment, here a sequence of n throws. If all outcomes are equally likely, then

probability = number of good outcomes / number of all outcomes.

**Rule 2: "or" means add, if the two things can't both happen.** One outcome has only one sum. It can't be 9 and 10 at the same time. So P(9 or 10) = P(9) + P(10) = 4/36 + 3/36. We write P(…) for "the probability that …". For things that can happen together, adding would count some outcomes twice.

**Rule 3: "and" means multiply, if the two things are independent.** Two things are **independent** if knowing one tells you nothing about the other. The second throw doesn't know what the first one was. So "first a 4 and then a 5" has the probability 1/6 · 1/6 = 1/36. In the table above it is one cell of 36. But "the first throw is a 6" and "the sum is 12" are not independent: after a 6, the sum 12 is more likely than before.

### Approach 1: Try every sequence of throws (too slow)

#### What I say out loud

> "I go through all sequences with a recursion, one level for each throw. At the end of a sequence, I look whether the sum is in the range. Then I divide the good ones by 6^n."

#### Intuition

This is Rule 1 written as a program. Each call fixes one throw and hands the sum on.

```mermaid title="The calls for n = 2, a = 9, b = 10 (the last level is shortened)"
flowchart TD
    A["2 throws left, sum 0"] -->|"1 or 2"| B["sum 1 or 2"]
    A -->|3| C["sum 3"]
    A -->|4| D["sum 4"]
    A -->|5| E["sum 5"]
    A -->|6| F["sum 6"]
    B --> B1["0 good"]
    C -->|6| C1["1 good"]
    D -->|"5, 6"| D1["2 good"]
    E -->|"4, 5"| E1["2 good"]
    F -->|"3, 4"| F1["2 good"]
```

Notice that the call only needs to know two things: how many throws are left, and the sum so far. It doesn't matter *which* throws gave that sum. We will use this soon.

#### Algorithm

1. `tryAll(left, sum)`: if no throw is left, return 1 if a ≤ sum ≤ b, otherwise 0.
2. Else try the six faces and add up the results.
3. Divide by 6^n and print six decimals.

#### Why it is correct

Each sequence of n throws is one path from the first call to a last call, and no two paths are the same. So the recursion returns the number of good sequences. All 6^n sequences are equally likely, so Rule 1 gives the probability.

#### Dry run

Example 1, `2 9 10`:

| First throw | Second throws that give 9 or 10 | Good | Running total |
|---|---|---|---|
| 1 | none, the sum is at most 7 | 0 | 0 |
| 2 | none, the sum is at most 8 | 0 | 0 |
| 3 | 6 | 1 | 1 |
| 4 | 5, 6 | 2 | 3 |
| 5 | 4, 5 | 2 | 5 |
| 6 | 3, 4 | 2 | 7 |

The program makes 1 + 6 + 36 = 43 calls. The result is 7 / 36, printed as `0.194444`.

#### Java code

```java title="Approach 1: try every sequence (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer in = new StringTokenizer(new BufferedReader(new InputStreamReader(System.in)).readLine());
        int n = Integer.parseInt(in.nextToken());
        int a = Integer.parseInt(in.nextToken());
        int b = Integer.parseInt(in.nextToken());

        long good = tryAll(n, 0, a, b), all = 1;
        for (int i = 0; i < n; i++) all *= 6;               // 6 * 6 * ... * 6 outcomes
        System.out.println(sixDecimals((double) good / all));
    }

    /** The number of ways to finish with a sum from a to b, with this many throws left. */
    static long tryAll(int left, int sum, int a, int b) {
        if (left == 0) return a <= sum && sum <= b ? 1 : 0;
        long good = 0;
        for (int face = 1; face <= 6; face++) good += tryAll(left - 1, sum + face, a, b);
        return good;
    }

    /** The value with six decimals. */
    static String sixDecimals(double value) {
        long units = (long) (value * 1_000_000 + 0.5);      // the nearest number of millionths
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

The last method turns the number into text. `value * 1_000_000` is the number of **millionths**. Adding 0.5 and cutting off the decimals gives the nearest whole number. The part after the point needs six digits, also if it starts with zeros. So I add 1,000,000 and drop the leading 1: 4630 becomes 1004630, and then `004630`. In Approach 2 and 3 I will look at the word "nearest" more carefully.

#### Time complexity

**O(6^n)**. Each of the 6^n sequences ends in its own call. For n = 10 that is 60 million sequences, about a second at a rough 10^8 steps per second. For n = 100 it's hopeless.

#### Space complexity

**O(n)** for the recursion: one open call per throw.

#### The bridge to the next approach

> "After two throws there are 36 sequences but only 11 different sums. Six of the sequences have the sum 7, and for all six the rest of the work is the same. So I should not walk on from each sequence. I should walk on from each sum, and remember how many sequences have it."

### Approach 2: Count the sequences for each sum

#### What I say out loud

> "Let `ways[s]` be the number of sequences so far with the sum s. For one more throw: if the new sum is s and the last face was f, the sum before was s − f. So the new count is `ways[s-1]` + … + `ways[s-6]`. The counts have up to 78 digits, so I take `BigInteger`."

#### Intuition

This is **dynamic programming**: solve small questions first, store the answers, and build the larger ones from them. [[cses-dice-combinations|Dice Combinations]] explains it from the beginning. There, the number of throws was free. Here it is fixed, so I make one table per throw.

```text
sum            0   1   2   3   4   5   6   7   8   9  10  11  12
0 throws       1
1 throw            1   1   1   1   1   1
2 throws               1   2   3   4   5   6   5   4   3   2   1

sum 9 after two throws: the sum before was 8, 7, 6, 5, 4 or 3
                            0 + 0 + 1 + 1 + 1 + 1  =  4
```

Notice the shape. The middle sums have many sequences, the outer ones have few. For three throws, the row is `1 3 6 10 15 21 25 27 27 25 21 15 10 6 3 1`.

#### Algorithm

1. `ways[0] = 1`, all others 0: before the first throw, there is one empty sequence.
2. Do this n times: build a new table with `next[s] = ways[s-1] + … + ways[s-6]`, where indices below 0 are left out.
3. Add up `ways[a]` to `ways[b]`, and divide by 6^n.
4. Round exactly, with whole numbers.

#### Why it is correct

**Invariant:** after t throws, `ways[s]` is the number of sequences of t throws with the sum s. This is true for t = 0. A sequence of t + 1 throws has exactly one last face f, and the throws before it are a sequence with the sum s − f. So the six groups (one for each f) contain every sequence once.

**The rounding.** The answer is a fraction, top / bottom. I compute top · 10^6 divided by bottom. The whole part is the number of full millionths, and there is a rest. Compare twice the rest with the bottom:

- smaller: the rest is less than half a millionth, so round down;
- larger: round up;
- equal: this is a **tie**. "Half to even" says: take the even one. So go up only if the number of millionths is odd.

There is no inexact step in this.

#### Dry run

Example 1, `2 9 10`:

| After | Table (only entries that are not 0) |
|---|---|
| 0 throws | sum 0: 1 |
| 1 throw | sums 1 to 6: 1 each |
| 2 throws | sums 2 to 12: 1, 2, 3, 4, 5, 6, 5, 4, 3, 2, 1 |

`ways[9] + ways[10]` = 4 + 3 = 7. The fraction is 7 / 36. In whole numbers, 7,000,000 / 36 is 194,444 with the rest 16. Twice the rest is 32, less than 36, so it is rounded down: `0.194444`.

#### Java code

```java title="Approach 2: count the sequences for each sum"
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
        int a = Integer.parseInt(in.nextToken());
        int b = Integer.parseInt(in.nextToken());

        BigInteger[] ways = new BigInteger[6 * n + 1];      // ways[s] = outcomes with the sum s
        Arrays.fill(ways, BigInteger.ZERO);
        ways[0] = BigInteger.ONE;                           // no throw yet: the sum is 0
        for (int thrown = 1; thrown <= n; thrown++) {
            BigInteger[] next = new BigInteger[6 * n + 1];
            for (int sum = 0; sum <= 6 * n; sum++) {
                next[sum] = BigInteger.ZERO;
                for (int face = 1; face <= 6 && face <= sum; face++) {
                    next[sum] = next[sum].add(ways[sum - face]);
                }
            }
            ways = next;
        }

        BigInteger good = BigInteger.ZERO;
        for (int sum = a; sum <= b; sum++) good = good.add(ways[sum]);
        System.out.println(sixDecimals(good, BigInteger.valueOf(6).pow(n)));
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

**O(n² · d)** steps, where d is the length of the numbers. There are n rounds, up to 6n + 1 sums, and at most 6 additions for each. For n = 100 that is at most 100 · 601 · 6 = 360,600 additions. A number has at most 259 bits, so one addition handles about nine blocks of 32 bits. This is far below one second.

#### Space complexity

**O(n · d)**: two tables with at most 601 numbers.

#### The bridge to the next approach

> "This is exact and fast enough. But I carry numbers with 78 digits, and at the end I need only six decimals. If I divide by 6 after each throw instead of dividing by 6^n at the end, the numbers stay between 0 and 1. Then a `double` can hold them."

### Approach 3: Keep the probability of each sum (recommended)

#### What I say out loud

> "Let `chance[s]` be the probability that the sum so far is s. With one more throw, each sum s goes to s + 1, …, s + 6, and each of these gets a sixth of its probability. After n throws I add up the range from a to b."

#### Intuition

Imagine one litre of water in the cell "sum 0". Each throw pours the water of every cell into the next six cells, in equal parts. No water is lost, so there is always one litre in total.

```text
sum         0     1     2     3     4     5     6     7
start       1
                 1/6   1/6   1/6   1/6   1/6   1/6
second throw, only from the cell "sum 1", which holds 1/6:
                       1/36  1/36  1/36  1/36  1/36  1/36
```

Notice what the two rules do here. "The sum is 1 *and* the next face is 4" is a multiplication by 1/6, because the throws are independent. "The new sum is 5" can happen in several ways that exclude each other (1 and then 4, 2 and then 3, …), so their parts are added in one cell.

#### Algorithm

1. `chance[0] = 1`.
2. For each throw: start with an empty table `next`. For each sum s and each face f, add `chance[s] / 6` to `next[s + f]`.
3. Add up `chance[a]` to `chance[b]`.
4. Round to millionths and print with six decimals.

#### Why it is correct

**Invariant:** after t throws, `chance[s]` is the probability of the sum s. At the start, the sum is 0 for sure. For the next throw, the sum becomes s + f if the sum was s (probability `chance[s]`) and the face is f (probability 1/6). Independent, so multiply. Different pairs (s, f) exclude each other, so add. At the end, different sums exclude each other too, so I may add over the range.

**Is a `double` exact enough?** This question matters, because the output is compared digit by digit. A `double` has about 16 correct digits, so tiny errors remain. They can only change the output if the true value lies extremely close to the middle between two millionths. I checked this problem completely: there are 6,105,450 possible inputs, and I compared the program with exact fractions on all of them.

- No input is an exact tie. So the rule "half to even" is never needed, and `+ 0.5` is safe.
- The input closest to a middle is `91 244 359`. Its true value is 0.9941634999992, which is 8 · 10^-13 away from the middle.
- The error of the `double` was about 10^-15 at most in a sample of the inputs. That is hundreds of times smaller.
- All 6,105,450 outputs are right.

In short, for the interviewer: "Each cell is the probability of one sum. The throw is independent of the past, so I multiply by a sixth. The ways into a cell exclude each other, so I add."

#### Dry run

Example 1, `2 9 10`. The values are rounded to six digits here.

| After | sum 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 throw | .166667 | .166667 | .166667 | .166667 | .166667 | .166667 | 0 | 0 | 0 | 0 | 0 | 0 |
| 2 throws | 0 | .027778 | .055556 | .083333 | .111111 | .138889 | .166667 | .138889 | .111111 | .083333 | .055556 | .027778 |

| Step | Value | What happens |
|---|---|---|
| add sum 9 | 0.1111111111111111 | four cells poured a sixth into it |
| add sum 10 | 0.19444444444444442 | the true value is 0.19444…, the last digit is a rounding error |
| in millionths | 194444.4444444444 | plus 0.5, cut off: 194444 |
| print | `0.194444` | |

#### Java code

```java title="Approach 3: keep the probability of each sum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer in = new StringTokenizer(new BufferedReader(new InputStreamReader(System.in)).readLine());
        int n = Integer.parseInt(in.nextToken());
        int a = Integer.parseInt(in.nextToken());
        int b = Integer.parseInt(in.nextToken());

        double[] chance = new double[6 * n + 1];            // chance[s] = probability of the sum s
        chance[0] = 1;                                      // no throw yet: the sum is surely 0
        for (int thrown = 1; thrown <= n; thrown++) {
            double[] next = new double[6 * n + 1];
            for (int sum = 0; sum <= 6 * (thrown - 1); sum++) {
                for (int face = 1; face <= 6; face++) next[sum + face] += chance[sum] / 6;
            }
            chance = next;
        }

        double answer = 0;
        for (int sum = a; sum <= b; sum++) answer += chance[sum];
        System.out.println(sixDecimals(answer));
    }

    /** The value with six decimals. No input of this problem has a tie, so "half goes up" is safe. */
    static String sixDecimals(double value) {
        long units = (long) (value * 1_000_000 + 0.5);      // the nearest number of millionths
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

I don't use `String.format("%.6f", value)`. It would work for this problem, but it depends on the language settings of the computer. With German settings, it prints `0,194444` with a comma. You would have to pass `Locale.ROOT`.

#### Time complexity

**O(n²)**. In round t there are 6(t − 1) + 1 old sums, and each gives to 6 cells. For n = 100 this is 178,800 additions in total.

#### Space complexity

**O(n)**: two tables with 6n + 1 numbers.

## 5. Comparison table

n = number of throws, d = the length of the counts (at most 259 bits). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every sequence | O(6^n) | O(6^n) | O(n) |
| 2. Count per sum | O(n² · d) | O(n² · d) | O(n · d) |
| 3. Probability per sum | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every sequence | Follows the definition | Stops at about n = 10 | To check the others |
| 2. Count per sum | Exact, with exact rounding | Big numbers | If the answer must be exact, or ties are possible |
| 3. Probability per sum | Short and fast, small numbers | Has tiny errors, so the rounding needs an argument | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has one table, two loops and one plain sentence for each rule of probability.

**Is it optimal?** For this size, yes in practice: 178,800 steps. With a running sum of six cells, you could save the factor 6, but nobody would notice. In theory, faster methods exist for much larger n, because the table after n throws is the n-th power of a polynomial.

**When another one is better in practice:** if someone needs an exact fraction, take Approach 2. It is also the safe choice if you are not sure about the rounding. "I can switch to `BigInteger` if you want exact results" is a good sentence.

**Where to stop:** after Approach 3 and a short word about rounding. Don't search for a closed formula. There is one, with binomial coefficients, but its terms are huge and have alternating signs, which is bad for a `double`.

## 7. Interview script: code it and test it

### What I say while coding

> "`chance[s]` is the probability that the sum so far is s. Before the first throw, the sum is 0, so `chance[0]` is 1."

> "For each throw I need a new table. If I wrote into the same one, water that has moved already would be moved again."

> "I only go up to `6 * (thrown - 1)`, the largest sum so far. So `sum + face` never leaves the array."

> "At the end I add a range. Then I count in millionths, and I take care of the leading zeros."

### Testing out loud

**A normal case, `2 9 10`:** the sums 9 and 10 have 0.111111 and 0.083333. Together that is 194444.44 millionths. It prints `0.194444`. Correct.

**One throw, `1 2 2`:** `chance[2]` is one sixth, 166666.67 millionths. With the half added and the rest cut off, this is 166667. It prints `0.166667`. Correct.

**The range starts below the smallest sum, `2 1 4`:** `chance[1]` is 0 after two throws. The sums 2, 3, 4 have 1 + 2 + 3 = 6 of 36 results. It prints `0.166667`. Correct.

**No sum fits, `2 1 1`:** only `chance[1]` is added, and it is 0. It prints `0.000000`. Correct.

**Every sum, `8 2 48`:** the `double` is 0.9999999999999999, not 1. That is 999999.9999999999 millionths. After rounding it prints `1.000000`. Correct.

**A small probability, `3 3 3`:** only 1+1+1 works, one of 216 results. That is 4629.63 millionths, so 4630. It prints `0.004630`. Correct.

**The largest n, `100 1 600`:** the `double` is 1.0000000000000002, a little too much. It prints `1.000000`. And `100 340 360`, a range around the middle, prints `0.460818`. I can't check that by hand, but the exact program prints the same.

**Very close to the middle, `91 244 359`:** the millionths are 994163.4999992, so it must be rounded down. It prints `0.994163`. Correct.

**Official tests:** the site stores 12 CSES tests for this problem. Approaches 2 and 3 pass all of them. Approach 1 passes 11, and I skipped the one with n = 15, because 6^15 is 470 billion.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Fair dice, independent throws, a and b included, output format |
| Two throws by hand | 4 min | The table with 36 cells, 7 of them good |
| From sequences to sums | 7 min | Why only the sum matters, what the table means |
| Code | 10 min | Two tables, the range, the printing |
| Test | 6 min | One throw, every sum, leading zeros |
| Rounding | 5 min | What a tie is, why a `double` is enough |
| Challenges and follow-ups | 7 min | Different dice, exact answers |
| Reserve | 2 min | |

**Where the time should go:** into one sentence that says what `chance[s]` means. The code follows from it.

**If you get stuck:**

1. Take n = 2 and write the row of 11 counts. Then make the row for n = 3 from it, by hand. You will do the step of the program.
2. If fractions confuse you, count first and divide at the end. That is Approach 2.
3. If the output is slightly wrong, print the plain `double` next to it. Then you see whether the calculation or the rounding is wrong.

## 9. Interviewer challenges

### About the probabilities and their digits

#### Why may you add the probabilities of the sums, but multiply the probabilities of the throws?

**What they are testing:** whether you know when each rule is allowed.

**How to reason:** ask whether the two things can happen in the same outcome, and whether one tells you something about the other.

**What I say:** "One experiment has one sum. So 'the sum is 9' and 'the sum is 10' never happen together, and no outcome is counted twice when I add. Throws are different: a first and a second throw happen both. They are independent, so among the sixth of cases where the first throw is a 4, again a sixth has a 5 next. That's a sixth of a sixth."

**Nuance:** if the throws influenced each other, for example cards drawn without putting them back, the factor would depend on the past. Then the state would have to contain more than the sum.

#### You add thousands of rounded numbers. How do you know the sixth digit is right?

**What they are testing:** whether you think about floating point errors with numbers and not with hope.

**How to reason:** compare the size of the error with the distance to the next rounding border.

**What I say:** "All numbers are positive, so I only add and never subtract nearly equal numbers. Each step has a relative error of about 10^-16, and there are a few hundred steps in a row, so the error stays far below 10^-12. It could only matter if the true value were that close to the middle of two outputs. To be sure for every input, I'd count with `BigInteger` and round the exact fraction."

**Nuance:** I compared both programs on all 6,105,450 inputs, and they agree. This is a fact about this problem, not about doubles. On the page [[cses-inversion-probability|Inversion Probability]], the same trust in `double` gives wrong outputs.

#### What does "rounding half to even" mean, and why would anyone do that?

**What they are testing:** whether you read the statement.

**How to reason:** ask what happens to a number exactly in the middle.

**What I say:** "If a number is exactly between two candidates, I take the one whose last digit is even. So 0.0000005 becomes 0.000000, and 0.0000015 becomes 0.000002. If you always round the middle up, long sums of rounded numbers become a little too large. With 'half to even', the errors go up and down about equally often."

**Nuance:** the rule is only about exact ties. In this problem there are none: the probability is a whole number divided by 6^n, and I checked that it never ends exactly at half a millionth.

### About the table

#### Can you do it with one array?

**What they are testing:** whether you understand the order of updates.

**How to reason:** which old values does a cell need, and are they still there?

**What I say:** "Yes, with the pulling form. A new cell s needs the old cells s − 1 to s − 6, which are all to the left. So I go from the largest sum down to 0 and compute `chance[s]` as a sixth of those six. Cell 0 becomes 0. The cells on the left are still old at that moment."

**Nuance:** upwards, or with the pushing form in one array, the same throw is used several times. With that bug, `2 1 12` prints `5.043253` as a "probability" (verified).

## 10. Follow-up questions the interviewer might ask

**"The dice is not fair. Side f has probability p_f."**
Replace `/ 6` by `* p[f]`. Counting sequences doesn't work any more, because they are not equally likely. The table with probabilities still works. O(n²) time, O(n) space.

**"Answer 100,000 questions about a and b for the same n."**
Fill the table once and store its prefix sums, so `P(sum ≤ s)` for each s. Each question is then one subtraction. O(n² + q) time, O(n) space. For very small probabilities, a difference of two numbers near 1 loses digits.

**"n is 10^6, and a small error is allowed."**
Use the normal distribution, the bell curve. The sum has the mean 3.5n and the variance 35n/12. O(1) per question. But the result is an approximation, and I would not promise six digits.

**"What is the average sum?"**
3.5 · n. One throw has the average 3.5, and averages may be added. This is called linearity of expectation, and [[cses-candy-lottery|Candy Lottery]] explains it. O(1).

**"How many throws do I need until the sum is at least a, on average?"**
Let E(s) be the average number of further throws from the sum s. It is 0 for s ≥ a. Otherwise it is 1 + (E(s+1) + … + E(s+6)) / 6. Fill it from a − 1 down to 0. O(a) time, and only six values are needed at a time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating all sums as equally likely.** Two throws have 11 different sums, and two of them are 9 and 10. But 2 / 11 = 0.181818 is wrong. The *sequences* are equally likely, not the sums.
- **Forgetting that order counts.** "4 and 5" and "5 and 4" are two of the 36 results. If you count them once, you must not divide by 36.
- **Multiplying where you have to add.** P(9) · P(10) would be the probability that one pair of throws gives 9 and another pair gives 10.

### Implementation mistakes

> [!MISTAKE] Writing into the table you are reading from
> With only one array and the pushing loop, water that has moved is moved again in the same throw. `2 9 10` prints `0.698060` instead of `0.194444` (verified). For one throw it is still right, so test with two.

- **Forgetting `chance[0] = 1`.** Then every cell stays 0, and `2 9 10` prints `0.000000` (verified).
- **Using `sum < b`.** `2 9 10` prints `0.111111`, and `1 2 2` prints `0.000000` (verified).
- **Losing the zeros after the point.** If you print the whole part, a point and the rest, `3 3 3` becomes `0.4630` (verified).
- **Cutting off instead of rounding.** Then `1 2 2` prints `0.166666`, and `8 2 48` prints `0.999999` (verified).
- **Counting in `long`.** 6^24 still fits, but 6^25 doesn't. For `25 25 75`, the count divided by the overflowed power is −0.2698 instead of 0.0803 (verified). For n = 100 the power overflows to exactly 0.
- **Dividing whole numbers.** In Java, `7 / 36` is 0. One side must be a `double`.

## 12. Pattern recognition

**The pattern:** a random process runs step by step, and the future only depends on a small state. Keep a table with the probability of each state, and push it through one step at a time.

**Signals in the problem statement:**

- "What is the probability that …" after n random steps.
- The steps are independent of each other.
- There are very many outcomes, but few different states (here: the sums).
- The answer is a decimal number.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: the same step with counts, for any number of throws.
- [[cses-throwing-dice|Throwing Dice]]: the counts again, for a very large sum.
- [[cses-candy-lottery|Candy Lottery]]: from the probability to the average result.
- [[cses-moving-robots|Moving Robots]]: the same table of probabilities, on a chessboard.
- [[cses-coin-combinations-i|Coin Combinations I]]: ordered ways to reach a sum with given coins.

**Takeaway:** don't follow single outcomes. Follow how the probability moves between the states.

## 13. 60-second revision card

**Key insight:** only the sum so far matters. Each throw spreads the probability of a sum equally over the next six sums.

**Invariant:** after t throws, `chance[s]` is the probability that the sum is s, and all cells together have the sum 1.

**Complexity:** O(n²) time, O(n) space.

**Code skeleton:**

```java title="Dice Probability with one table per throw"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), a = in.nextInt(), b = in.nextInt();
        double[] chance = {1};                              // before the first throw, the sum is 0
        for (int thrown = 1; thrown <= n; thrown++) {
            double[] next = new double[6 * thrown + 1];
            for (int sum = 0; sum < chance.length; sum++) {
                for (int face = 1; face <= 6; face++) next[sum + face] += chance[sum] / 6;
            }
            chance = next;
        }
        double answer = 0;
        for (int sum = a; sum <= b; sum++) answer += chance[sum];
        long units = (long) (answer * 1_000_000 + 0.5);     // no ties are possible here
        System.out.println(units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1));
    }
}
```

**Main traps:**

- Use a new table for each throw.
- `chance[0]` is 1 at the start.
- a and b both belong to the range.
- Print six decimals, with leading zeros.

**What to say in one breath:** "I keep the probability of each sum. At the start, the sum 0 has probability 1. Each throw gives a sixth of every cell to the next six cells: multiply because the throws are independent, add because the ways exclude each other. At the end I add the cells from a to b and round to millionths. That's about 180,000 additions for 100 throws."
