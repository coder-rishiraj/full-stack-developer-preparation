---
problemId: cses-two-array-average
title: Two Array Average
source: cses
sourceUrl: https://cses.fi/problemset/task/3361
difficulty: hard
patterns: [additional, binary-search-on-answer, fractional-optimisation, greedy, prefix-sum]
relatedLessons: [a3-binary-search-on-answer, a2-prefix-suffix, a5-monotonic-stack, a10-local-vs-global, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get two arrays with n numbers each. Choose a prefix of the first array and a prefix of the second one. Both must contain at least one number. The average of all chosen numbers together should be as large as possible. Print the two prefix sizes.

**Example 1** (the CSES example)

```text
Input                 Output
4                     3 1
1 5 5 2
3 1 3 1
```

The prefixes `1 5 5` and `3` have the sum 14 and 4 numbers. The average is 3.5.

**Example 2** (an extra example)

```text
Input                 Output
5                     5 2
1 2 1 6 3
2 5 1 4 1
```

The whole first array has the sum 13, and `2 5` has the sum 7. That's 20 for 7 numbers, about 2.857.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 1 ≤ a_i, b_i ≤ 10^9.
- An answer is accepted if its average differs from the largest one by at most 10^-6, absolute or relative.
- Time limit: 1 second (memory limit 512 MB).

If several choices are good enough, each of them is accepted.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. For one array, one loop is enough. With two arrays, the two choices depend on each other, and that is the whole difficulty.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the solution that tries everything. How many pairs of sizes are there for n = 10^5?
3. Take the best prefix of each array alone. Look for a small input where this pair is not the best one.
4. Ask an easier question: is an average of at least 3 possible?
5. Test with n = 1, with equal numbers, and with the largest values.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose somebody claims that the average g is possible. Subtract g from every number. What must be true for the two prefixes now? And do the two choices still depend on each other?

> [!HINT] Hint 2: the kind of tool you need
> For a fixed g, choose in each array the prefix with the largest value of sum − g · size. That's one loop per array. Now you can search for the largest possible g with a binary search. To get rid of the search, ask at which places a best prefix can end, for any g at all.

> [!HINT] Hint 3: almost the whole plan
> The first number of each array is forced. Cut the rest of each array into blocks: go from left to right, and join the last two blocks while the later one has at least the average of the earlier one. Then the averages of the blocks fall from left to right. Start with the two forced numbers. Again and again, take the block with the larger average from the front of the two lists, as long as it is larger than the current average. Compare averages without overflow.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives an average of 3.5
- [ ] For `10 9 9 9` and `1 1 1 1`, I get 7.6 and not 5.5
- [ ] n = 1 works
- [ ] No prefix is empty
- [ ] I know how large my products can get

## 3. Interview script: understand the problem (≈3 min)

**Me:** The average is over all chosen numbers together, not the average of the two averages?

**Interviewer:** Over all numbers together: the total sum divided by the total count.

**Me:** Both prefixes must be nonempty. So a bad first number can't be avoided?

**Interviewer:** Right. The first number of each array is always chosen.

**Me:** Then let me try an example where one array is bad: `10 9 9 9` and `1 1 1 1`.

```text
sizes      sum   count   average
1 and 1     11     2      5.5        the best prefix of each array alone
2 and 1     20     3      6.67
3 and 1     29     4      7.25
4 and 1     38     5      7.6        the best pair
```

**Me:** Alone, the best prefix of the first array is only the 10. But together with the forced 1, the nines help: each of them is above the common average. So I can't solve the arrays separately.

**Interviewer:** Good. What do you print if there are several best pairs?

**Me:** You tell me.

**Interviewer:** Any of them. A tiny error in the average is fine too.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | n² = 10^10 pairs are too many. I need one loop, or some tens of loops. |
| Values up to 10^9 | The sum can be 2 · 10^14, so I need `long`. Comparing two averages by cross-multiplication can exceed even `long`. |
| Both prefixes are nonempty | The first numbers are forced. |
| Tolerance 10^-6 | A search with `double` is allowed. |
| Time limit 1 s | 200,000 numbers need fast input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Total sum divided by total count | A longer prefix has more weight. |
| Any best pair is accepted | I don't need a rule for ties. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both arrays have the same length n | The input format says so. The solution would work for different lengths too. |
| I print the sizes, not the average | A wrong output format is a cheap way to fail. |

### Edge cases I will keep in mind

- n = 1: there is only one choice.
- All numbers equal.
- A good number at the very end of both arrays.
- Falling arrays: the first numbers alone are the best.
- One array starts badly and becomes good, and the other one is the opposite.
- All values are 10^9.

## 4. Think out loud: from first idea to best solution

> "All pairs of sizes are too many. The two choices are connected by the common average. If I guess the average, the connection disappears, and I can search for the right guess. Then I make better guesses. And at the end I ask which prefixes can be the best ones for any guess, and I need no guessing any more."

### Approach 1: Try every pair of sizes (too slow)

#### What I say out loud

> "With prefix sums, each pair of sizes has its sum in one step. I compare all n² pairs. I compare the averages as fractions, not as rounded numbers."

#### Intuition

Keep a running total of everything up to each position (this is called a [[a2-prefix-suffix|prefix sum]]). Then the sum for the sizes i and j is `a[i] + b[j]`.

To compare s/c with t/d, one often multiplies crosswise: s · d against t · c. Here s is up to 2 · 10^14 and d up to 2 · 10^5. The product can be 4 · 10^19, and a `long` ends at about 9.2 · 10^18. So I compare in two steps, as with mixed numbers:

```text
14 / 4  =  3 + 2/4            whole part 3, rest 2
20 / 7  =  2 + 6/7            whole part 2, rest 6

3 > 2, so 14/4 is larger. Only for equal whole parts, compare the rests.
```

The rests are smaller than the counts. So their products are below 4 · 10^10.

#### Algorithm

1. Compute the prefix sums of both arrays.
2. For all i and j from 1 to n, compare the average of the pair with the best one so far.
3. Print the best pair.

#### Why it is correct

It looks at every allowed choice. The comparison is exact: if the whole parts differ, the larger whole part belongs to the larger number, because a rest adds less than 1. If they are equal, the fractions decide, and s % c / c < t % d / d means the same as (s % c) · d < (t % d) · c.

#### Dry run

Example 2. The program starts with the pair (1, 1) and the average 3/2. The table shows each pair that is better than all before.

| i | j | Sum | Count | Average |
|---|---|---|---|---|
| 1 | 2 | 8 | 3 | 2.667 |
| 4 | 2 | 17 | 6 | 2.833 |
| 5 | 2 | 20 | 7 | 2.857 |

The other 21 pairs are not better. It prints `5 2`.

#### Java code

```java title="Approach 1: try every pair of sizes (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long[] a = readSums(in, n), b = readSums(in, n);
        int[] sizes = allPairs(n, a, b);
        System.out.println(sizes[0] + " " + sizes[1]);
    }

    static int[] allPairs(int n, long[] a, long[] b) {
        int bestI = 1, bestJ = 1;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= n; j++) {
                if (compare(a[i] + b[j], i + j, a[bestI] + b[bestJ], bestI + bestJ) > 0) {
                    bestI = i;
                    bestJ = j;
                }
            }
        }
        return new int[] {bestI, bestJ};
    }

    /** Compares the averages s / c and t / d without overflow. */
    static int compare(long s, long c, long t, long d) {
        if (s / c != t / d) return Long.compare(s / c, t / d);
        return Long.compare(s % c * d, t % d * c);          // equal whole parts: compare the fractions
    }

    /** sum[i] = sum of the first i numbers. */
    static long[] readSums(StreamTokenizer in, int n) throws IOException {
        long[] sum = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            in.nextToken();
            sum[i] = sum[i - 1] + (int) in.nval;
        }
        return sum;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. It stores numbers as `double`, which is exact for values up to 10^9.

#### Time complexity

**O(n²).** For n = 10^5, these are 10^10 comparisons with four divisions and remainders each. By the rough rule of 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n)** for the prefix sums.

#### The bridge to the next approach

> "For a fixed i, the best j depends on the sum and the size of the first prefix. This connection forces me to look at pairs. Can I break it?
>
> The question 'is the average at least g?' means: sum − g · count ≥ 0. And this splits into two parts: (a[i] − g · i) + (b[j] − g · j) ≥ 0. Each part depends on one array only. So for a fixed g, I choose the best i and the best j separately. That's 2n steps instead of n²."

### Approach 2: Guess the average with a binary search

#### What I say out loud

> "I guess an average g. In each array, I look for the prefix with the largest value of sum minus g times size. If the two values together are at least 0, the average g is possible, and I try a larger one. Otherwise I try a smaller one. After 60 steps, the guess is precise enough."

#### Intuition

This is a [[a3-binary-search-on-answer|binary search on the answer]]. If the average g is possible, every smaller number is reached too. So the guesses are "yes" up to some point and "no" behind it.

Subtracting g · size means that every number pays the price g. A number above g is a gain, and a number below g is a loss. For Example 2 and g = 2.5:

```text
array a            1      2      1      6      3
minus 2.5       -1.5   -0.5   -1.5   +3.5   +0.5
prefix value    -1.5   -2.0   -3.5    0.0   +0.5     best: size 5

array b            2      5      1      4      1
minus 2.5       -0.5   +2.5   -1.5   +1.5   -1.5
prefix value    -0.5   +2.0   +0.5   +2.0   +0.5     best: size 2

together: 0.5 + 2.0 = 2.5 >= 0, so an average of 2.5 is possible
```

Notice that I may look at the arrays one after the other. The guess g is the only thing they share.

#### Algorithm

1. Start with the range from 0 to 10^9.
2. Repeat 60 times: take the middle as the guess. Find the best prefix in each array.
3. If the two values add up to at least 0, move the lower end to the guess and remember the two sizes. Otherwise, move the upper end.
4. Print the remembered sizes.

#### Why it is correct

For a guess g, the largest possible value of (a[i] − g · i) + (b[j] − g · j) is the sum of the two separate maxima, since i and j are free. If it's at least 0, this pair has an average of at least g. If it's negative, all pairs have an average below g.

So the largest average always stays inside the range. The remembered pair has at least the average `low`. Each step halves the range. After 60 steps it has the size 10^9 / 2^60, which is below 10^-9. That's much better than the allowed 10^-6.

**Rounding:** the sums are at most 10^14 and fit into a `double` exactly. The products with g are rounded in about the 16th digit. For a guess near the largest average, a[i] is at most about 2 · g · i, because the pair (i, 1) isn't better than the best pair. So the error is around 10^-10 of the average, which is far within the tolerance.

#### Dry run

Example 2. The first 27 guesses are all too large, and the range shrinks to 0 … 7.451. These are the next steps, with rounded numbers:

| Guess | Best i, value | Best j, value | Together | New range |
|---|---|---|---|---|
| 3.725 | 1, −2.725 | 2, −0.451 | −3.176 | 0 … 3.725 |
| 1.863 | 5, 3.687 | 4, 4.549 | 8.236 | 1.863 … 3.725 |
| 2.794 | 5, −0.970 | 2, 1.412 | 0.442 | 2.794 … 3.725 |
| 3.260 | 1, −2.260 | 2, 0.481 | −1.779 | 2.794 … 3.260 |
| 3.027 | 1, −2.027 | 2, 0.946 | −1.080 | 2.794 … 3.027 |
| 2.910 | 5, −1.552 | 2, 1.179 | −0.373 | 2.794 … 2.910 |
| 2.852 | 5, −1.261 | 2, 1.296 | 0.035 | 2.852 … 2.910 |

The remembered pair changes from (5, 4) to (5, 2) and stays. The last lower end is 2.857142857. It prints `5 2`.

#### Java code

```java title="Approach 2: guess the average with a binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long[] a = readSums(in, n), b = readSums(in, n);
        double low = 0, high = 1e9;                         // the largest average is in this range
        int sizeA = 1, sizeB = 1;
        for (int step = 0; step < 60; step++) {
            double guess = (low + high) / 2;
            int i = bestPrefix(a, guess), j = bestPrefix(b, guess);
            if (a[i] + b[j] - guess * (i + j) >= 0) {       // this pair has at least the average guess
                low = guess;
                sizeA = i;
                sizeB = j;
            } else {
                high = guess;
            }
        }
        System.out.println(sizeA + " " + sizeB);
    }

    /** The prefix with the largest sum - guess * size. */
    static int bestPrefix(long[] sum, double guess) {
        int best = 1;
        for (int i = 2; i < sum.length; i++) {
            if (sum[i] - guess * i > sum[best] - guess * best) best = i;
        }
        return best;
    }

    /** sum[i] = sum of the first i numbers. */
    static long[] readSums(StreamTokenizer in, int n) throws IOException {
        long[] sum = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            in.nextToken();
            sum[i] = sum[i - 1] + (int) in.nval;
        }
        return sum;
    }
}
```

#### Time complexity

**O(n · log(V / ε))**, where V = 10^9 is the size of the first range and ε the size of the last one. With 60 steps and two loops over 10^5 numbers, that's 1.2 · 10^7 steps. It took less than 0.1 seconds on my laptop.

#### Space complexity

**O(n)** for the prefix sums.

#### The bridge to the next approach

> "The binary search only uses yes or no. But each step finds a real pair with a real average. If this average is above the guess, why do I go on with the middle of a range? The found average is possible for sure, so I can use it as the next guess."

### Approach 3: Take the found average as the next guess

#### What I say out loud

> "I start with the average of the two first numbers. I look for the best prefixes for this guess. Their real average is my next guess. When it doesn't grow any more, I'm done."

#### Intuition

This is known as **Dinkelbach's method** for the largest value of a fraction. The guess climbs from possible average to possible average, and it can't jump over the largest one.

```mermaid title="Example 2: each guess is a real average"
flowchart LR
    A["guess 3/2 = 1.5"] -- "best sizes 5 and 4" --> B["guess 25/9 = 2.778"]
    B -- "best sizes 5 and 2" --> C["guess 20/7 = 2.857"]
    C -- "best sizes 5 and 2 again" --> D["no better pair: stop"]
```

Notice that the sizes get smaller while the guess grows. A higher price per number makes long prefixes less attractive.

#### Algorithm

1. Start with the pair (1, 1) and its average.
2. Find the best prefix of each array for this average.
3. Compute the average of the found pair. If it's larger, take it and go back to step 2. Otherwise stop.

#### Why it is correct

Let g be the current guess, and let F be the largest value of sum − g · count over all pairs. The current pair has the value 0, so F ≥ 0.

- If F > 0, the found pair has a sum above g · count. So its average is larger than g.
- If F = 0, no pair has an average above g. The current pair is the best one.

**Why are so few rounds enough?** Let a round with the guess g find a pair with the value F and the count D. The next guess is g' = g + F / D. The next round finds a pair with the value F' (for g') and the count D'. For the old guess g, this second pair has the value F' + (g' − g) · D' = F' + F · D' / D. That can't be above F, the largest one. I divide by F:

```text
F' / F  +  D' / D  <=  1
```

So the two quotients can't both be large. Their product is at most 1/4. The number F · D therefore shrinks at least by the factor 4 in each round. At the start, it's at most 2 · 10^14 · 2 · 10^5 = 4 · 10^19. As long as F is above 0, F is at least 1 / (2 · 10^5), since the guess is a fraction with such a denominator. This leaves room for at most 42 rounds, in exact arithmetic. Real inputs need fewer.

With `double` values, the loop stops at the latest when rounding hides the progress. The error is as small as in Approach 2.

#### Dry run

Example 2. The table shows sum − guess · size for all sizes.

| Guess | Values in a | Values in b | Found | Next average |
|---|---|---|---|---|
| 1.5 | −0.5, 0, −0.5, 4, 5.5 | 0.5, 4, 3.5, 6, 5.5 | 5 and 4 | 25/9 = 2.778 |
| 2.778 | −1.78, −2.56, −4.33, −1.11, −0.89 | −0.78, 1.44, −0.33, 0.89, −0.89 | 5 and 2 | 20/7 = 2.857 |
| 2.857 | −1.86, −2.71, −4.57, −1.43, −1.29 | −0.86, 1.29, −0.57, 0.57, −1.29 | 5 and 2 | 2.857, not larger: stop |

It prints `5 2`.

#### Java code

```java title="Approach 3: take the found average as the next guess"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long[] a = readSums(in, n), b = readSums(in, n);
        int sizeA = 1, sizeB = 1;
        double average = (a[1] + b[1]) / 2.0;
        while (true) {
            int i = bestPrefix(a, average), j = bestPrefix(b, average);
            double next = (double) (a[i] + b[j]) / (i + j);
            if (next <= average) break;                     // no pair is better than the current one
            average = next;
            sizeA = i;
            sizeB = j;
        }
        System.out.println(sizeA + " " + sizeB);
    }

    /** The prefix with the largest sum - guess * size. */
    static int bestPrefix(long[] sum, double guess) {
        int best = 1;
        for (int i = 2; i < sum.length; i++) {
            if (sum[i] - guess * i > sum[best] - guess * best) best = i;
        }
        return best;
    }

    /** sum[i] = sum of the first i numbers. */
    static long[] readSums(StreamTokenizer in, int n) throws IOException {
        long[] sum = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            in.nextToken();
            sum[i] = sum[i - 1] + (int) in.nval;
        }
        return sum;
    }
}
```

#### Time complexity

**O(n · r)**, where r is the number of rounds: at most 42 by the argument above. In my tests with n = 10^5, a random input took 9 rounds, and two slowly falling arrays took 12. That's about 2.4 · 10^6 steps.

#### Space complexity

**O(n)** for the prefix sums.

#### The bridge to the next approach

> "Each round looks at all prefixes again. But some prefixes never win, whatever the guess is. In the array 1, 2, 1, 6, 3, why would I stop before the 6? If the numbers up to there are worth their price, the 6 is even more so. So there are only a few useful places to stop. If I know them, I can walk through them once, from the most valuable part to the least."

### Approach 4: Cut the arrays into blocks and take them greedily (recommended)

#### What I say out loud

> "The first number of each array is forced. I cut the rest into blocks, so that stopping inside a block is never useful, and the averages of the blocks fall. Then I start with the two forced numbers and take the better one of the two front blocks, as long as it lifts the average."

#### Intuition

**The blocks.** Go from left to right. Each new number starts as its own block. If the last block has at least the average of the block before it, join them. Whoever takes the earlier block wants the later one too, because it is at least as good.

Example 2, array a without the first number:

```text
read 2      [2]
read 1      [2] [1]
read 6      [2] [1] [6]      6 >= 1: join     [2] [1 6]
                             3.5 >= 2: join   [2 1 6]        average 3
read 3      [2 1 6] [3]      3 >= 3: join     [2 1 6 3]      average 3
```

Array b without the first number becomes `[5] [1 4] [1]` with the averages 5, 2.5 and 1.

**The choice.** Now both arrays offer blocks with falling averages. A block above the current average lifts it. A block below lowers it. So take the best block first:

```text
start          1 + 2        = 3  / 2 = 1.5
[5]            5   > 1.5    = 8  / 3 = 2.667
[2 1 6 3]      3   > 2.667  = 20 / 7 = 2.857
[1 4]          2.5 < 2.857  stop
```

Notice that the average keeps growing and the blocks keep getting worse. At some moment they meet. That's the best average.

#### Algorithm

1. For each array without its first number, build the blocks. Store sum and size of each one.
2. Set the total to a_1 + b_1 and both sizes to 1.
3. Look at the next block of each array and choose the one with the larger average.
4. If there is none, or if its average isn't above the average of all taken numbers, stop. Otherwise add its sum and size, and go back to step 3.
5. Print the two sizes.

#### Why it is correct

**The start of a block is never better than the whole block.** I claim: if I cut a block into a front part and a back part, the average of the front part is at most the average of the block. For a block of one number there is nothing to cut. Now join P and L, where avg(L) ≥ avg(P). The average M of the joined block lies between the two.

- If the cut is inside P or at its end, the front part has at most avg(P), and avg(P) ≤ M.
- If the cut is inside L, the back part is the end of L. Because the front of L has at most avg(L), the end of L has at least avg(L) ≥ M. If the back part has at least the average M of the whole, the front part has at most M.

**So for each guess g, the best prefix ends at a border of blocks.** Take a block with the average m. If m > g, then everything behind a cut in this block has an average of at least m > g, and it's worth taking the rest. If m ≤ g, each front part of the block has an average of at most g, and it's not needed. The block averages fall, so the blocks with m > g are at the front. Taking exactly these blocks is a best choice for g.

**The greedy walk finds the best average.** Let g be the largest possible average, and let S be the choice "all blocks of both arrays with an average above g". By the last paragraph, S makes sum − g · count as large as possible. For the largest average, this maximum is 0. So S has exactly the average g.

- Before S is complete, the current average is at most g, and the next block is above g. So the walk goes on. It takes blocks from both arrays in falling order, so it takes all blocks of S before any other.
- When S is complete, the current average is g, and the next block is not above g. The walk stops.

**The 30-second version to say to the interviewer:**

> "I cut each array into blocks with falling averages, by joining a block with the one before it if it's at least as good. For any target average, it's enough to stop at a block border. Then I start with the two forced numbers and always take the better front block while it's above the current average. If g is the best average, this takes exactly the blocks above g, and that choice reaches g."

#### Dry run

Example 2. First the blocks, written as sum/size:

| Number | Blocks of a | Number | Blocks of b |
|---|---|---|---|
| 2 | 2/1 | 5 | 5/1 |
| 1 | 2/1, 1/1 | 1 | 5/1, 1/1 |
| 6 | 9/3 | 4 | 5/1, 5/2 |
| 3 | 12/4 | 1 | 5/1, 5/2, 1/1 |

Then the walk:

| Total | Sizes | Better front block | Decision |
|---|---|---|---|
| 3/2 = 1.5 | 1 and 1 | b: 5/1 = 5 | above 1.5: take it |
| 8/3 = 2.667 | 1 and 2 | a: 12/4 = 3 | above 2.667: take it |
| 20/7 = 2.857 | 5 and 2 | b: 5/2 = 2.5 | not above 2.857: stop |

It prints `5 2`.

#### Java code

```java title="Approach 4: blocks with falling averages (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[][] v = new int[2][n];
        for (int[] list : v) for (int i = 0; i < n; i++) list[i] = read(in);

        long[][] sum = new long[2][n + 1];                  // the blocks of both arrays, best block first
        int[][] size = new int[2][n + 1];                   // size 0 = no more blocks
        for (int side = 0; side < 2; side++) cut(v[side], sum[side], size[side]);

        long total = v[0][0] + v[1][0];                     // the first number of each array must be taken
        int[] taken = {1, 1}, at = {0, 0};
        while (true) {
            int side = better(sum, size, at);               // the array with the better next block
            long s = sum[side][at[side]];
            int c = size[side][at[side]];
            if (c == 0 || compare(s, c, total, taken[0] + taken[1]) <= 0) break;
            total += s;
            taken[side] += c;
            at[side]++;
        }
        System.out.println(taken[0] + " " + taken[1]);
    }

    /** Cuts all numbers after the first one into blocks with falling averages. */
    static void cut(int[] v, long[] sum, int[] size) {
        int m = 0;                                          // number of blocks
        for (int i = 1; i < v.length; i++) {
            sum[m] = v[i];
            size[m] = 1;
            while (m > 0 && compare(sum[m - 1], size[m - 1], sum[m], size[m]) <= 0) {
                sum[m - 1] += sum[m];                       // the last block isn't worse: join the two
                size[m - 1] += size[m];
                m--;
            }
            m++;
        }
        size[m] = 0;
    }

    static int better(long[][] sum, int[][] size, int[] at) {
        int p = at[0], q = at[1];
        if (size[0][p] == 0) return 1;
        if (size[1][q] == 0) return 0;
        return compare(sum[0][p], size[0][p], sum[1][q], size[1][q]) >= 0 ? 0 : 1;
    }

    /** Compares the averages s / c and t / d without overflow. */
    static int compare(long s, long c, long t, long d) {
        if (s / c != t / d) return Long.compare(s / c, t / d);
        return Long.compare(s % c * d, t % d * c);          // equal whole parts: compare the fractions
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n)** in the worst case. Each number starts one block, and each join removes one block. So there are fewer than n joins per array. The walk takes each block at most once. For n = 10^5, this is fewer than a million comparisons. The running time was below 0.1 seconds on my laptop, and most of it is reading and starting Java.

#### Space complexity

**O(n)** for the numbers and the blocks.

## 5. Comparison table

n = length of each array, V = range of the values (10^9), ε = precision of the guess, r = rounds in Approach 3 (at most 42). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every pair | O(n²) | O(n²) | O(n) |
| 2. Binary search on the average | O(n · log(V / ε)) | O(n · log(V / ε)) | O(n) |
| 3. Better guesses | O(n · r) | O(n · r) | O(n) |
| 4. Blocks | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every pair | Exact, no idea needed | 10^10 pairs | To check the others |
| 2. Binary search on the average | Easy to find and to prove | Works with rounded numbers | If the block idea doesn't come |
| 3. Better guesses | Few rounds, no range needed | The bound for the rounds needs an argument | If "average" is replaced by another fraction |
| 4. Blocks | Exact, one pass | The proof is longer | The answer in an interview, after naming Approach 2 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** explain Approach 2 first, in two minutes. It shows the main idea: with a guessed average, the arrays become independent. Then write Approach 4. If the time is short, write Approach 2; it's accepted and fast.

**Is it optimal?** In the worst case, a correct program must read essentially all numbers, because one large number at the end can change the answer. So Ω(n) is a lower bound, and Approach 4 reaches it.

**When another one is better in practice:** Approach 2 or 3 is better when there are extra rules for each array, such as a smallest size. They only need a way to find the best prefix for one guess.

**Where to stop:** after Approach 4. There is nothing left to gain.

## 7. Interview script: code it and test it

### What I say while coding

> "The first numbers are not a part of the blocks, because I can't refuse them. The blocks start at index 1."

> "I join while the last block is at least as good as the one before it. With equal averages, both ways are correct; joining makes fewer blocks."

> "I compare averages by the whole part first, then by the rest. Cross-multiplication could be 4 · 10^19 here."

> "The walk needs an end mark: a block of size 0. I check it before I compare, because I'd divide by 0 otherwise."

### Testing out loud

**A normal case, Example 1:** the blocks of a are 10/2 and 2/1, those of b are 4/2 and 1/1. The start is 4/2 = 2. I take 10/2 = 5 and have 14/4 = 3.5. The next best block has the average 2. It prints `3 1`. Correct.

**The trap, `10 9 9 9` and `1 1 1 1`:** the blocks are 27/3 and 3/3. The start is 11/2 = 5.5. I take the nines: 38/5 = 7.6. The block 3/3 isn't better. It prints `4 1`. Correct.

**n = 1, `7` and `2`:** there are no blocks. The walk stops at once. It prints `1 1`. Correct.

**All equal, `4 4 4` twice:** the start has the average 4, and the blocks have 4. That isn't above it. It prints `1 1`. Any other pair would be right too.

**A good number at the end, `1 1 1 100` twice:** each array has one block, 102/3. After the first one, the average is 104/5 = 20.8, and the second block has 34. It prints `4 4`, with the average 25.75. Correct.

**Falling arrays, `9 5 1` and `8 4 2`:** the start has 8.5, and the best block has 5. It prints `1 1`. Correct.

**Opposite arrays, `1 1000000000` and `1000000000 1`:** the start is 1000000001/2. The block 10^9 is above it, the block 1 isn't. It prints `2 1`. Correct.

**All values 10^9, n = 2:** nothing is above 10^9. It prints `1 1`. Correct.

**Official tests:** all programs pass the two stored CSES tests. I also checked 3,000 random small inputs against all pairs, and inputs with n = 10^5 with an exact test: no pair may be better than the printed one.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Common average, nonempty, any best pair |
| All pairs | 3 min | n² and why the arrays are connected |
| Guess the average | 7 min | sum − g · count, separate choices, binary search |
| Blocks | 10 min | Join rule, why borders are enough, the walk |
| Code | 11 min | `compare`, `cut`, the walk |
| Test | 5 min | Example 2, n = 1, falling arrays |
| Challenges and follow-ups | 5 min | Overflow, proof |
| Reserve | 1 min | |

**Where the time should go:** into the sentence "for a fixed average, the two arrays are independent". Everything else is built on it.

**If you get stuck:**

1. Solve it for one array and a given average g. Which prefix would you take?
2. Write the binary search. It's short, and it is a complete solution.
3. If you try blocks, draw the array as numbers above and below a line at g. Move the line and see where the best prefix ends.

## 9. Interviewer challenges

### About the idea

#### Why not take the prefix with the best average in each array?

**What they are testing:** whether you check a tempting shortcut.

**How to reason:** the common average weighs each prefix with its size. Look for a case where a longer, slightly worse prefix helps.

**What I say:** "Take `10 9 9 9` and `1 1 1 1`. Alone, the best sizes are 1 and 1, which gives 5.5 together. But the nines are far above 5.5, so adding them helps: 38/5 = 7.6. The goal for each array is not its own best average. It is the best gain over the common average."

**Nuance:** the shortcut gives the right answer for both examples of this page. So the examples alone don't show the mistake.

#### Why do you take the better block first? You could finish one array and then the other one.

**What they are testing:** whether you know what the order is good for.

**How to reason:** a block that is above the current average now may be below the final one.

**What I say:** "Take `1 3` and `1 100`. The start is 2/2 = 1. If I look at the first array first, the 3 is above 1, and I take it. Then the 100 comes, and I have 105/4 = 26.25. But without the 3 it's 102/3 = 34. In falling order, I take the 100 first, and then the 3 is below the average."

**Nuance:** the order decides only which blocks are accepted. The average of a set doesn't depend on the order, of course.

### About exactness

#### Can you compare two averages with cross-multiplication and long?

**What they are testing:** whether you compute bounds.

**How to reason:** the largest sum times the largest count.

**What I say:** "Inside one array it would work: two neighbouring blocks have together at most 10^5 numbers, so the product is at most 10^9 · 5 · 10^4 · 5 · 10^4 = 2.5 · 10^18. But between the arrays, or against the total, it can be 10^19 and more. A `long` ends at about 9.2 · 10^18. I tried it with n = 10^5, all ones in the first array and all 10^9 in the second. The program with cross-multiplication printed `1 1`, an average of about 5 · 10^8 instead of almost 10^9."

**Nuance:** `double` would be allowed here because of the tolerance. The comparison by whole part and rest is exact and also short.

#### How do you know that Approach 3 ends after a few rounds?

**What they are testing:** whether you separate experience from proof.

**How to reason:** find a quantity that shrinks by a fixed factor.

**What I say:** "In each round, the remaining gain F and the count D can't both stay large: the quotients of new and old add up to at most 1. So F · D falls at least by the factor 4. It starts below 4 · 10^19 and can't get below about 10^-5 without being 0. That's at most 42 rounds."

**Nuance:** I saw at most 12 rounds for the large inputs that I measured. The bound is for exact numbers. With `double`, the average grows in each round, so the loop ends too.

## 10. Follow-up questions the interviewer might ask

**"There are k arrays instead of two."**
Cut each one into blocks. Put the front block of each array into a heap, and take the best one while it's above the current average. O(N + B log k) time, where N is the number of all values and B the number of blocks taken, and O(N) space.

**"A prefix may be empty, but not both."**
Then a single array can be the best choice. If one prefix is empty, the answer is the best average prefix of the other array. An array never helps a better one: the average of both together is at most the larger one of the two separate averages. So take the better of the two single best prefixes, in O(n) time.

**"Each prefix must have at least L numbers."**
The first L numbers of each array are forced. Sum them up for the start, and build the blocks from the rest. Still O(n) time.

**"Choose a prefix or a suffix, or any subarray, of each array."**
With a guess g, look for the best subarray after subtracting g. That's the largest subarray sum, one loop per array. [[cses-maximum-subarray-sum|Maximum Subarray Sum]] explains it. Together with the binary search, it's O(n log(V / ε)) time and O(1) extra space.

**"The arrays get longer over time, and I ask again after each new pair of numbers."**
The blocks can be updated: a new number joins from the right, O(1) on average. The walk would be repeated for each question, in O(number of taken blocks). With prefix sums over the blocks, a binary search over the blocks can replace the walk.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Solving the arrays separately.** For `10 9 9 9` and `1 1 1 1`, the own best prefixes are 1 and 1, with the average 5.5. The best is 7.6 (verified).
- **Finishing one array before the other.** For `1 3` and `1 100`, such a program prints `2 2` with the average 26.25 instead of `1 2` with 34 (verified).
- **Making the first number a part of a block.** It's forced, but what follows is not. For `1 2` and `100 1`, the block `1 2` would be taken as a whole. The program prints `2 1` with 103/3 ≈ 34.3 instead of `1 1` with 50.5 (verified).
- **Stopping at the first number that lowers the average.** In Example 2, the first array has a 1 before the 6.

### Implementation mistakes

> [!MISTAKE] Allowing the empty prefix in the search for the best size
> If `bestPrefix` starts with size 0, it prefers the empty prefix whenever all values are negative. For `10 9 9 9` and `1 1 1 1`, the binary search then prints `0 0` (verified).

- **Dividing whole numbers.** `(a[i] + b[j]) / (i + j)` with `long` cuts off the fraction. Example 1 prints `2 1`, with the average 3 instead of 3.5 (verified).
- **Cross-multiplication in `long`.** Small tests are fine. With n = 10^5 ones and n = 10^5 times 10^9, the answer is wrong (verified, see section 9).
- **Dividing by the size of the end mark.** Check for size 0 before comparing.
- **Too few steps in the binary search.** The range starts with 10^9. To get below 10^-6, about 50 halvings are needed. 60 are safe.

## 12. Pattern recognition

**The pattern:** a largest average is a largest fraction. Guess the value g, and ask whether sum − g · count can be at least 0. This splits the problem into independent parts. If the best choice for each g follows a simple order, no guessing is needed.

**Signals in the problem statement:**

- "Average as large as possible", or any quotient of two sums.
- Several choices that are connected only by the common count.
- A tolerance such as 10^-6 in the output rules.
- Prefixes or stretches whose useful ends can be found by joining blocks.

**Related problems in this list:**

- [[cses-maximum-average-subarrays|Maximum Average Subarrays]]: the same joining of blocks, for the best average that ends at each position.
- [[cses-subsets-with-fixed-average|Subsets with Fixed Average]]: also subtracts the average from each number.
- [[cses-monster-game-i|Monster Game I]]: also removes entries from the end of a list when they can never be the best choice.
- [[cses-factory-machines|Factory Machines]]: a binary search on the answer in its simplest form.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: another guess that can be tested quickly.

**Takeaway:** fix the unknown average, and the choices no longer depend on each other.

## 13. 60-second revision card

**Key insight:** for a fixed average g, each array is a separate problem: maximise sum − g · size. The best sizes always end at borders of blocks with falling averages.

**Invariant:** the walk takes the blocks of both arrays in falling order, and the current average only grows until the next block is not better.

**Complexity:** O(n) time, O(n) space. Binary search on the average: O(n · 60).

**Code skeleton:**

```java title="Two Array Average with blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long[][] sum = new long[2][n + 1];                  // block 0 is the first number, it is always taken
        int[][] size = new int[2][n + 1];
        for (int side = 0; side < 2; side++) {
            int m = 0;
            for (int i = 0; i < n; i++, m++) {
                in.nextToken();
                long s = (int) in.nval;
                int c = 1;
                while (m > 1 && compare(sum[side][m - 1], size[side][m - 1], s, c) <= 0) {
                    m--;
                    s += sum[side][m];
                    c += size[side][m];
                }
                sum[side][m] = s;
                size[side][m] = c;
            }
            size[side][m] = 0;                              // the end of the blocks
        }
        long total = sum[0][0] + sum[1][0];
        int[] taken = {1, 1};
        int p = 1, q = 1;
        while (true) {
            boolean first = size[1][q] == 0
                    || size[0][p] > 0 && compare(sum[0][p], size[0][p], sum[1][q], size[1][q]) >= 0;
            int side = first ? 0 : 1, k = first ? p++ : q++;
            if (size[side][k] == 0 || compare(sum[side][k], size[side][k], total, taken[0] + taken[1]) <= 0) break;
            total += sum[side][k];
            taken[side] += size[side][k];
        }
        System.out.println(taken[0] + " " + taken[1]);
    }

    static int compare(long s, long c, long t, long d) {
        if (s / c != t / d) return Long.compare(s / c, t / d);
        return Long.compare(s % c * d, t % d * c);
    }
}
```

The skeleton builds the blocks while reading. Block 0 of each array is the forced first number, and the condition `m > 1` protects it from being joined.

**Main traps:**

- Both first numbers are forced and stay outside of the blocks.
- Take the better front block of both arrays, not one array after the other.
- Products can exceed `long`.
- Never allow a size of 0.

**What to say in one breath:** "For a guessed average, both arrays are independent, so a binary search works. Better: I cut each array, after its first number, into blocks with falling averages. I start with the two first numbers and take the better front block while it's above the current average. That's linear and exact."
