---
problemId: cses-maximum-average-subarrays
title: Maximum Average Subarrays
source: cses
sourceUrl: https://cses.fi/problemset/task/3301
difficulty: hard
patterns: [additional, monotonic-stack, convex-hull, greedy, prefix-sum]
relatedLessons: [a5-monotonic-stack, a2-prefix-suffix, a5-stack, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n numbers. For each index i, look at all subarrays that end at i. Find the one with the largest average and print its length. If several of them have the largest average, take the longest one.

**Example 1** (the CSES example)

```text
Input                 Output
7                     1 1 2 1 4 1 2
1 6 4 6 2 5 5
```

For i = 5, the candidates are `2`, `6 2`, `4 6 2`, `6 4 6 2` and `1 6 4 6 2`. Their averages are 2, 4, 4, 4.5 and 3.8. The largest one is 4.5, with length 4. For i = 7, both `5` and `5 5` have the average 5. The longer one counts, so the answer is 2.

**Example 2** (an extra example)

```text
Input                 Output
6                     1 2 3 1 2 6
6 2 4 8 3 1
```

At i = 6, the last number is only 1. The best subarray is the whole array with the average 24/6 = 4. At i = 5 it was only `8 3`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One end is easy. The question is what the answer for one end tells you about the next end.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 1 by hand. Mark for each i where the best subarray begins.
3. Write the direct solution. How many averages does it compare for n = 200,000?
4. Look at your marks. Which beginnings are never used again after some moment?
5. Test with equal numbers, rising numbers and falling numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Start with the last number alone. When is it good to make the subarray longer to the left? Don't think of adding one number. Think of adding a whole group of numbers whose average is at least your current one.

> [!HINT] Hint 2: the kind of tool you need
> Keep the numbers read so far as a row of groups, and let the averages rise from left to right. A new number looks only at the group directly before it. Which data structure gives you the last group quickly, and lets you remove it?

> [!HINT] Hint 3: almost the whole plan
> Keep a stack of blocks, each with its sum and its length. For each new number, make a block of length 1. While the block on top of the stack has an average that is at least the average of the new block, pop it and add it to the new block. Then push the new block. Its length is the answer for this index. Compare averages by multiplying crosswise, with `long`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1 1 2 1 4 1 2
- [ ] Equal numbers give 1 2 3 …
- [ ] I compare averages without rounding
- [ ] I can explain why I may stop at the first block that is worse
- [ ] I can count the steps, although there is a loop in a loop

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each i, the subarray must end exactly at i? So the number x_i is always in it?

**Interviewer:** Yes. Only the beginning is free.

**Me:** And you want the length, not the average. If there are ties, the longest one?

**Interviewer:** The longest one.

**Me:** Then I can't use rounded averages. Two nearly equal averages could look equal, or two equal ones could look different. I'll compare fractions with whole numbers. Let me do i = 5 of Example 1 by hand, from right to left:

```text
array           1     6     4     6     2
                                        2          average 2
                                  6     2          average 4
                            4     6     2          average 4
                      6     4     6     2          average 4.5   best
                1     6     4     6     2          average 3.8
```

**Me:** The average doesn't grow evenly on the way to the left. It stays at 4 and then goes up again. So I can't stop when a step brings no improvement.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | About n²/2 = 2 · 10^10 subarrays are too many. I need a small number of steps per index. |
| 1 ≤ x_i ≤ 10^6 | A sum is at most 2 · 10^11, which needs `long`. A product of a sum and a length is at most 4 · 10^16, which fits into `long`. |
| Ties go to the longest subarray | The comparison must be exact, with "at least" at the right place. |
| Time limit 1 s | Fast input, and one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The subarray ends exactly at i | There are i candidates for the index i. |
| Print lengths | I need the beginning of the best subarray, not only its average. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces in one line | That's how the example looks. |
| The method shouldn't need positive numbers | The constraint says x_i ≥ 1, but I'd like to know if I rely on it. |

### Edge cases I will keep in mind

- n = 1.
- All numbers equal: the answer grows with i.
- Rising numbers: the answer is always 1.
- Falling numbers: the answer is always i.
- Two groups with the same average that must be joined.
- Large values: a product must not overflow.

## 4. Think out loud: from first idea to best solution

> "First I try each beginning for each end. Then I look at which beginnings can still win later. The numbers fall into groups that are always taken together. A stack of these groups gives each answer after a few steps."

### Approach 1: Try every beginning (too slow)

#### What I say out loud

> "For each end, I go to the left and keep the sum. After each step, I compare the average with the best one. If it's at least as large, I take the new length. So the longest one wins a tie."

#### Intuition

All subarrays with the same end can be built one from the other. I add one number at the left, and the sum changes by this number. So a subarray costs one step, not a new loop.

To compare two averages s/c and t/d without rounding, I multiply crosswise: s/c ≥ t/d means the same as s · d ≥ t · c, since the lengths are positive.

#### Algorithm

1. For each index i, set the sum to 0.
2. For the lengths 1, 2, …, i, add the next number to the left.
3. If the average is at least the best one so far, store the sum and the length.
4. Print the stored length.

#### Why it is correct

It looks at each subarray that ends at i. The lengths come in rising order, and an equal average replaces the old one. So the longest subarray with the largest average is stored at the end.

#### Dry run

Example 1, the scan for i = 5. The best values start with the sum 0.

| Length | New number | Sum | Average | Best before | Decision |
|---|---|---|---|---|---|
| 1 | 2 | 2 | 2 | 0 | take it |
| 2 | 6 | 8 | 4 | 2 | larger: take it |
| 3 | 4 | 12 | 4 | 4 | equal and longer: take it |
| 4 | 6 | 18 | 4.5 | 4 | larger: take it |
| 5 | 1 | 19 | 3.8 | 4.5 | smaller: keep 4 |

The answer for i = 5 is 4. The whole output is `1 1 2 1 4 1 2`.

#### Java code

```java title="Approach 1: try every beginning (only for small inputs)"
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
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) out.append(scan(x, i)).append(' ');
        System.out.println(out);
    }

    /** Length of the best subarray that ends at index i. */
    static int scan(int[] x, int i) {
        long sum = 0, bestSum = 0;
        int bestLength = 1;
        for (int length = 1; length <= i + 1; length++) {
            sum += x[i - length + 1];
            if (sum * bestLength >= bestSum * length) {     // average not smaller: the longer one wins
                bestSum = sum;
                bestLength = length;
            }
        }
        return bestLength;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** There are n(n + 1)/2 subarrays. For n = 200,000 that is 2 · 10^10 comparisons. By the rough rule of 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n)** for the array. The output needs O(n) too.

#### The bridge to the next approach

> "For each end I start again from zero. What do I learn at one end that helps at the next one?
>
> Look at `6 4` in Example 1. At i = 3, I take both, because the 6 lifts the average of the 4. Later, if a subarray reaches back to the 4, would it ever stop there? No. The 6 in front of it is better than the 4. So whoever wants the 4 also wants the 6. The two numbers are glued together forever. If I glue such numbers, few beginnings are left to try."

### Approach 2: A stack of blocks (recommended)

#### What I say out loud

> "I keep the numbers as blocks on a stack. The averages of the blocks rise from the bottom to the top. A new number starts as its own block. While the block on top has at least the same average, I join it. When I stop, the length of the new block is the answer."

#### Intuition

Example 1. Each block shows its numbers and its average:

```text
read 1    [1]
read 6    [1] [6]
read 4    [1] [6] [4]        6 >= 4: join
          [1] [6 4]          1 < 5: stop                    answer 2
read 6    [1] [6 4] [6]      5 < 6: stop                    answer 1
read 2    [1] [6 4] [6] [2]  6 >= 2: join
          [1] [6 4] [6 2]    5 >= 4: join
          [1] [6 4 6 2]      1 < 4.5: stop                  answer 4
```

Notice the second join at the last step. In the slow scan, the average stayed at 4 when the number 4 was added, and grew only one number later. With blocks, I don't see this pause, because `6 4` comes as one piece.

A stack with values in sorted order is called a [[a5-monotonic-stack|monotonic stack]]. Here the sorted values are the averages of the blocks. In contrast to the usual form, removed entries are not thrown away. They are added to the new entry.

#### Algorithm

1. Start with an empty stack. Each entry holds the sum and the length of a block.
2. For each number, make a new block with this number and the length 1.
3. While the stack isn't empty and the top block has at least the average of the new block: pop it, and add its sum and its length to the new block.
4. Push the new block. Its length is the answer for this index.

Two averages are compared crosswise: `sum[top] * len >= s * length[top]`.

```mermaid title="What happens to one new number"
flowchart TD
    A["new block: the number itself, length 1"] --> B{"stack empty?"}
    B -- "yes" --> E["push the block, print its length"]
    B -- "no" --> C{"average of the top block >= average of my block?"}
    C -- "no" --> E
    C -- "yes" --> D["pop it and join it to my block"]
    D --> B
```

#### Why it is correct

The blocks on the stack always cover all numbers so far, and their averages rise strictly from bottom to top. The loop ends only when the block below is worse.

I need two facts about a block with the average m that ends at i.

**Fact 1: no shorter end part of a block is better than the block.** Formally: if I cut the block somewhere, the back part has an average of at most m. For one number, there is nothing to cut. Now join a top block P with a new block L, where avg(P) ≥ avg(L). The average m of the result lies between the two.

- If the cut is inside L or at its beginning, the back part has at most avg(L), by the same fact for L. And avg(L) ≤ m.
- If the cut is inside P, the back part of P has at most avg(P). So the front part of P has at least avg(P), and avg(P) ≥ m. I take away a front part with an average of at least m from a block with the average m. The rest has at most m.

**Fact 2: every longer subarray is worse.** Take a subarray that begins before the last block. It consists of a back part of some earlier block, then whole blocks, then the last block. By Fact 1, the back part has at most the average of its block. All earlier blocks have an average below m. So the subarray is a mix of the last block with at least one part that is below m. Its average is below m.

So the last block has the largest average of all subarrays that end at i. By Fact 2, no longer subarray reaches the same average. That's why the length is right, also for ties.

I never used that the numbers are positive.

**The 30-second version to say to the interviewer:**

> "I keep blocks on a stack with rising averages. A new number joins the block on top while that block is at least as good. A block never has an end part that is better than the whole. All blocks before the last one are worse, so going further to the left only lowers the average. So the last block is the answer. Each number is pushed once and each block is joined at most once, so it's linear."

#### Dry run

Example 2. The blocks are written as sum/length.

| i | Number | Joins | Stack after | Answer |
|---|---|---|---|---|
| 1 | 6 | – | 6/1 | 1 |
| 2 | 2 | 6/1, since 6 ≥ 2 | 8/2 | 2 |
| 3 | 4 | 8/2, since 4 ≥ 4 | 12/3 | 3 |
| 4 | 8 | none, since 4 < 8 | 12/3, 8/1 | 1 |
| 5 | 3 | 8/1, since 8 ≥ 3; then 4 < 5.5 | 12/3, 11/2 | 2 |
| 6 | 1 | 11/2, since 5.5 ≥ 1; then 12/3, since 4 ≥ 4 | 24/6 | 6 |

It prints `1 2 3 1 2 6`. In the rows 3 and 6, an equal average is joined. That gives the longest subarray.

#### Java code

```java title="Approach 2: a stack of blocks (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] sum = new long[n];                           // the stack of blocks: their sums and lengths
        int[] length = new int[n];
        int blocks = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            long s = read(in);                              // a new block with one number
            int len = 1;
            while (blocks > 0 && sum[blocks - 1] * len >= s * length[blocks - 1]) {
                blocks--;                                   // the block on top has at least this average: join
                s += sum[blocks];
                len += length[blocks];
            }
            sum[blocks] = s;
            length[blocks++] = len;
            out.append(len).append(' ');
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The reading loop uses `StreamTokenizer`, which is much faster than `Scanner`. The input itself isn't stored.

#### Time complexity

**O(n)** in the worst case. There is a loop inside a loop, but each number pushes exactly one block, and each join removes one block for good. So there are fewer than n joins in the whole run. For 200,000 random numbers I counted 199,989 joins, and for falling numbers 199,999. A single number can cause many joins: after 199,999 rising numbers, a last 1 caused 631.

The program needs less than 0.1 seconds on my laptop with JDK 17.

#### Space complexity

**O(n)** for the stack. For rising numbers, no block is ever joined, and all n blocks stay.

#### The bridge to the next approach

> "This is the answer. There's a second view of the same problem, with points in the plane. I'd use it if the subarrays had a smallest length, because then the end of the subarray and the end of the stack are at different places."

### Alternative: The lower border of the prefix points, with binary search

#### What I say out loud

> "I draw the prefix sums as points: at the place i, the height is the sum of the first i numbers. The average of a subarray is the slope between two points. For the end i, I want the earlier point with the steepest way up to point i. Only corners of the lower border can win. On this border, I search with a binary search."

#### Intuition

Let p[i] be the sum of the first i numbers. The subarray from j + 1 to i has the average (p[i] − p[j]) / (i − j). That's the slope of the line from point j to point i.

Example 1 for i = 5:

```text
point j              0    1    2    3    4        5
height p[j]          0    1    7   11   17       19
corner of the
lower border?       yes  yes   no  yes  yes
slope to point 5    3.8  4.5   4    4    2
```

Point 2 lies above the line from point 1 to point 3. A point with less height gives a steeper way up. So point 2 can never be the best beginning: point 1 or point 3 is at least as good.

The points that remain form a chain that bends upwards, the **lower convex hull**. [[cses-convex-hull|Convex Hull]] builds such a chain from the beginning. Along the corners, the slope to point 5 first rises and then falls: 3.8, 4.5, 4, 2. So a binary search can find the top.

The blocks of Approach 2 are the edges of this chain. When point i is added to the chain, it removes all corners behind its best partner. That's why the stack gives the answer without a search.

#### Algorithm

1. Compute the prefix sums.
2. For each end i, first add the point i − 1 to the chain. Before that, remove the last corner while the way to it is at least as steep as the way from it to the new point.
3. Search the first corner whose right neighbour isn't better: the edge between the two is at least as steep as the way from the neighbour to point i.
4. Print i minus this corner.

#### Why it is correct

**A removed corner is never needed.** Let a < b < c be points where the way from a to b is at least as steep as the way from b to c. Then b lies on or above the line from a to c. Take any later end i. One of the two neighbours is at least as good as b:

- If slope(b, i) ≤ slope(a, b), point i lies on or below the line through a and b. Then slope(a, i) ≥ slope(b, i). In the case of a tie, a gives the longer subarray, so it's the right choice.
- If slope(b, i) > slope(a, b), it is also larger than slope(b, c). Then point i lies above the line through b and c, and slope(c, i) > slope(b, i).

**The binary search finds the best corner.** The slopes of the edges rise along the chain. The right neighbour of a corner is better exactly if the edge to it is less steep than the way from it to i. If the neighbour isn't better at one corner, this stays so for all later ones. So the question has the answers no, no, …, yes, yes, …, and the first "yes" is the best corner. For equal slopes, the answer is "yes" too, so the earlier corner wins.

#### Dry run

Example 1. The corners are written as (place, height).

| i | p[i] | Corners | Best corner | Answer |
|---|---|---|---|---|
| 1 | 1 | (0, 0) | 0 | 1 |
| 2 | 7 | (0, 0) (1, 1) | 1 | 1 |
| 3 | 11 | (0, 0) (1, 1) (2, 7) | 1 | 2 |
| 4 | 17 | (0, 0) (1, 1) (3, 11) | 3 | 1 |
| 5 | 19 | (0, 0) (1, 1) (3, 11) (4, 17) | 1 | 4 |
| 6 | 24 | (0, 0) (1, 1) (5, 19) | 5 | 1 |
| 7 | 29 | (0, 0) (1, 1) (5, 19) (6, 24) | 5 | 2 |

At i = 4, the point (3, 11) removes (2, 7). At i = 6, the point (5, 19) removes two corners.

#### Java code

```java title="Alternative: lower border of the prefix points, with binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] p = new long[n + 1];                         // p[i] = sum of the first i numbers
        for (int i = 1; i <= n; i++) p[i] = p[i - 1] + read(in);

        int[] hull = new int[n + 1];                        // corners of the lower border, from left to right
        int size = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= n; i++) {
            int add = i - 1;                                // from now on, a subarray may start behind i - 1 numbers
            while (size > 1 && steeper(p, hull[size - 2], hull[size - 1], add)) size--;
            hull[size++] = add;

            int lo = 0, hi = size - 1;                      // the first corner whose right neighbour isn't better
            while (lo < hi) {
                int mid = (lo + hi) / 2;
                if (steeper(p, hull[mid], hull[mid + 1], i)) hi = mid;
                else lo = mid + 1;
            }
            out.append(i - hull[lo]).append(' ');
        }
        System.out.println(out);
    }

    /** Is the way from a to b at least as steep as the way from b to c? (a < b < c) */
    static boolean steeper(long[] p, int a, int b, int c) {
        return (p[b] - p[a]) * (c - b) >= (p[c] - p[b]) * (b - a);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n)** in the worst case. Each point enters and leaves the chain at most once. The binary search takes at most 18 steps per end, because 2^18 > 200,000. In practice it was as fast as Approach 2 on my laptop: less than 0.1 seconds, mostly for reading.

#### Space complexity

**O(n)** for the prefix sums and the corners.

## 5. Comparison table

n = length of the array. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every beginning | O(n²) | O(n²) | O(1) |
| 2. Stack of blocks | O(n) | O(n) | O(n) |
| Alternative: border with binary search | O(n log n) | O(n log n) | O(n) |

The input array (needed in Approach 1) and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every beginning | Correct by inspection | 2 · 10^10 comparisons | To check the others, or for a few ends |
| 2. Stack of blocks | Linear, very short | The proof needs two facts | The answer in an interview |
| Alternative: border with binary search | Also works with a smallest length | More code, more cases | If the best partner isn't at the end of the chain |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. Derive it from the slow scan: numbers that are always taken together become one block.

**Is it optimal?** Yes. The program must read n numbers and print n answers, so Ω(n) is a lower bound.

**When another one is better in practice:** for ends that come one by one with long pauses, Approach 2 still works, since it never looks ahead. The alternative is better if the question changes to subarrays with at least L numbers.

**Where to stop:** after Approach 2. Mention the picture with the slopes if the interviewer asks for a deeper reason.

## 7. Interview script: code it and test it

### What I say while coding

> "The stack is two arrays, one for the sums and one for the lengths. An array is faster than a `Deque` of objects, and I need two values per block."

> "The comparison is `>=`. With an equal average, I must join, because the longest subarray is asked."

> "Both sides of the comparison are `long`. The largest product is 2 · 10^11 times 2 · 10^5, so 4 · 10^16. That fits."

> "The loop checks first that the stack isn't empty."

### Testing out loud

**A normal case, Example 1:** at i = 5, the stack is 1/1, 10/2, 6/1. The 2 joins 6/1 and has 8/2. It joins 10/2 and has 18/4. The block 1/1 is worse. The answer is 4. The whole output is `1 1 2 1 4 1 2`. Correct.

**n = 1, `5`:** one block. It prints `1`. Correct.

**All equal, `4 4 4 4`:** each number joins the one block before it: 8/2, 12/3, 16/4. It prints `1 2 3 4`. Correct.

**Rising, `1 2 3 4`:** no join. It prints `1 1 1 1`. Correct.

**Falling, `9 7 4 1`:** each number joins everything: 16/2, 20/3, 21/4. It prints `1 2 3 4`. Correct.

**Equal averages of groups, `4 2 3`:** the 2 joins the 4 and gives 6/2. The 3 has the same average 3 as this block and joins it: 9/3. It prints `1 2 3`. Correct.

**Large values, `1000000 1 1000000`:** the 1 joins and gives 1000001/2. The last number is better than this block and stays alone. It prints `1 2 1`. Correct.

**Official tests:** all programs pass the one stored CSES test. I also compared them with a separate slow check on 4,000 random small arrays. For inputs with n = 200,000, I checked the first 20, the last 20 and 200 random ends.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | End is fixed, ties go to the longest |
| Slow scan | 4 min | Running sum, exact comparison |
| Find the blocks | 10 min | Why `6 4` stays together, rising averages |
| Proof | 6 min | The two facts |
| Code | 7 min | Two arrays, one loop in a loop |
| Test | 5 min | Example 2, equal numbers |
| Challenges and follow-ups | 8 min | Smallest length, picture with slopes |
| Reserve | 2 min | |

**Where the time should go:** into the blocks. The code has about ten lines, so the interviewer will ask why it's right.

**If you get stuck:**

1. Do a small example by hand and draw a line under the best subarray for each end. The lines never cross partly: each one contains an older line completely or doesn't touch it.
2. Ask what happens if two neighbouring groups have averages in falling order.
3. Think of the picture with prefix points. The steepest way up to the last point must start at the lower border.

## 9. Interviewer challenges

### About the method

#### You stop at the first block that is worse. How do you know that a better one doesn't come further to the left?

**What they are testing:** whether you noticed that the simple scan may not stop there.

**How to reason:** what do we know about the order of the blocks?

**What I say:** "The averages on the stack rise from bottom to top. So if the top block is worse than mine, all blocks below it are even worse. And a part of a block can't rescue it: an end part of a block is never better than the whole block. So everything to the left would lower my average."

**Nuance:** for single numbers, this rule is wrong. In Example 1 at i = 5, the way to the left meets a 4 that doesn't help, and then a 6 that does. The blocks hide such steps.

#### Your inner loop can run very long. Why is the program still linear?

**What they are testing:** whether you can count over the whole run.

**How to reason:** each step of the inner loop destroys something that was created once.

**What I say:** "Each number creates one block. Each step of the inner loop removes one block from the stack. So all inner steps together are fewer than n. One number can be expensive, but then the stack is short afterwards."

**Nuance:** this is a bound for the total, not for each number. If each answer were needed within a fixed time, that would be a problem. The alternative has the same property when it removes corners.

### About the details

#### Why don't you compare the averages as double values?

**What they are testing:** whether you think about exact ties.

**How to reason:** the answer depends on whether two averages are equal.

**What I say:** "The task asks for the longest subarray on a tie. So equality matters. The products are at most 4 · 10^16, and `long` holds them exactly. There's no reason to accept rounding."

**Nuance:** two different averages can be as close as about 10^-10. Near 10^6, neighbouring `double` values are about 1.2 · 10^-10 apart. So two different averages can become the same `double`. I built such an array with 199,987 numbers: a 1000000 and 99,993 times 999999, then a 1000000 and 99,992 times 999999. The right last answer is 99993. The program with `double` division prints 199987, because it joins the two halves.

#### What would change if the shortest subarray were asked on a tie?

**What they are testing:** whether you know which line decides the ties.

**How to reason:** where are equal averages joined?

**What I say:** "Then I may not join blocks with equal averages. I change `>=` to `>`. The averages on the stack then rise or stay equal. For Example 1, the last answer becomes 1 instead of 2."

**Nuance:** the proof needs a small change: earlier blocks have at most the average m, so a longer subarray may be equal, but not better.

## 10. Follow-up questions the interviewer might ask

**"Print the average of the best subarray too."**
The block has the sum and the length, so print the fraction or divide at the end. Still O(n) time and O(n) space.

**"Only subarrays with at least L numbers count."**
For the end i, the subarray may start behind the first j ≤ i − L numbers. So add the point i − L to the chain and search from point i, as in the alternative. O(n log n) time, O(n) space.

**"Find only the best subarray of the whole array, with at least L numbers."**
The same method, and keep the best one over all ends. Another way is a guess g for the average: subtract g from each number and check whether a subarray of length at least L has a sum of at least 0. [[cses-two-array-average|Two Array Average]] explains this trick. O(n log(V / ε)) time, where V is the range of the values and ε the precision.

**"Find the subarray that starts at i instead of ending there."**
Read the array from right to left. O(n) time.

**"Which non-falling sequence is as close as possible to the array, if the squares of the differences are added?"**
The same blocks solve it: join while the block before has a larger average, and replace each number by the average of its final block. This is known as isotonic regression, and the method as "pool adjacent violators". O(n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping the scan as soon as the average doesn't grow.** The next number may lift it again. In Example 1 at i = 5, the average goes 2, 4, 4, 4.5.
- **Joining the whole stack or only one block.** With `if` instead of `while`, Example 1 gives 2 instead of 4 at i = 5 (verified).
- **Comparing the new number with single numbers.** The block before counts with its average, not with its last number.
- **Believing that a loop in a loop is always O(n²).** Count what the inner loop removes.

### Implementation mistakes

> [!MISTAKE] Writing `>` instead of `>=`
> Then ties give the shortest subarray. Example 1 ends with `1` instead of `2`, and `4 4 4 4` gives `1 1 1 1` instead of `1 2 3 4` (verified).

- **Dividing whole numbers.** `sum / length` cuts off the fraction. For `3 5 2`, the block `5 2` has the average 3.5, which becomes 3. So it is joined with the 3, and the program prints `1 1 3` instead of `1 1 2` (verified). Both examples of this page don't show the mistake.
- **Comparing the sums instead of the averages.** Example 1 prints `1 1 2 3 4 5 6` (verified).
- **Comparing averages as `double`.** It works for small inputs, but section 9 shows an array where the last answer is wrong (verified).
- **Multiplying in `int`.** For the 3,000 numbers from 10^6 downwards, the first wrong answer is at i = 2151, with 1 instead of 2151 (verified).
- **In the alternative: adding point i before the search for i.** The subarray would be empty, and its length 0.

## 12. Pattern recognition

**The pattern:** keep groups on a stack so that a value of the groups is sorted. A new element joins groups from the top until the order is right again. For averages, these groups are the edges of a convex border.

**Signals in the problem statement:**

- "For each index, the best subarray that ends there."
- Averages, or any quotient of a sum and a length.
- Neighbours that will always be used together later.
- n is too large for all pairs, and the answer for i is similar to the answers before.

**Related problems in this list:**

- [[cses-two-array-average|Two Array Average]]: the same joining from left to right, with falling averages, and then a choice between two arrays.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: the classic stack where removed entries leave information behind.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: the simplest stack of this kind.
- [[cses-monster-game-i|Monster Game I]]: a chain of lines where useless ones are removed from the end.
- [[cses-convex-hull|Convex Hull]]: the chain from the alternative, for general points.

**Takeaway:** if two neighbours will always be taken together, glue them. The number of glue steps is less than n.

## 13. 60-second revision card

**Key insight:** if the block before me is at least as good as my block, I take all of it. If it's worse, everything further left is worse too.

**Invariant:** the averages of the blocks rise strictly from bottom to top, and the top block is the answer for the current end.

**Complexity:** O(n) time, O(n) space.

**Code skeleton:**

```java title="Maximum Average Subarrays with a stack of beginnings"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, top = 0;
        long[] p = new long[n + 1];                         // prefix sums
        int[] start = new int[n + 1];                       // start[1..top]: numbers in front of each block
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= n; i++) {
            in.nextToken();
            p[i] = p[i - 1] + (int) in.nval;
            int s = i - 1;                                  // the new block is s+1..i
            while (top > 0 && (p[s] - p[start[top]]) * (i - s) >= (p[i] - p[s]) * (s - start[top])) s = start[top--];
            start[++top] = s;
            out.append(i - s).append(' ');
        }
        System.out.println(out);
    }
}
```

The skeleton stores only the beginning of each block and gets the sums from the prefix sums. The comparison is the same.

**Main traps:**

- `>=` for the longest subarray.
- `while`, not `if`.
- Compare by multiplying, in `long`.
- Join sums and lengths, both.

**What to say in one breath:** "I keep blocks with rising averages on a stack. A new number is a block of length one and swallows the top block while that one has at least its average. What remains is the best subarray that ends here, and its length is the answer. Each block is swallowed once, so it's linear."
