---
problemId: cses-stick-lengths
title: Stick Lengths
source: cses
sourceUrl: https://cses.fi/problemset/task/1074
difficulty: easy
patterns: [sorting-searching, greedy, sorting]
relatedLessons: [a10-sorting-greedy, a10-local-vs-global, a2-sorting-based, a2-prefix-suffix, a3-quickselect]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You have n sticks with whole-number lengths. You want all of them to have the same length. Making a stick longer by x costs x, and making it shorter by x costs x too. You choose the common length. Find the smallest total cost.

**Example 1** (the CSES example)

- Input: `5` / `2 3 1 5 2`
- Output: `5`
- Why: bring every stick to length 2. The costs are 0, 1, 1, 3 and 0, together 5. Length 3 would cost 1 + 0 + 2 + 2 + 1 = 6.

**Example 2** (an extra example)

- Input: `6` / `7 1 31 4 9 2`
- Output: `40`
- Why: with length 4 the costs are 3, 3, 27, 0, 5 and 2, together 40. No other length is cheaper.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ p_i ≤ 10^9 for each stick.
- Input: n on the first line, then the n lengths. Output: one integer, the smallest total cost.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The program is short. The real task is to find the best common length and to be sure about it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. For Example 2, compute the cost for the lengths 3, 4, 5, 8 and 9 by hand.
3. Write down your first guess for a rule that finds the best length. Test it on `1 1 1 1 100`.
4. Go from one length to the next one and ask: which sticks become more expensive, and which become cheaper?
5. Only then write code, and test it with one stick and with very large lengths.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you have a common length and make it longer by 1. How does the total change? You do not need the lengths of the sticks for this, only two counts.

> [!HINT] Hint 2: the kind of tool you need
> The total goes down as long as more sticks are longer than the target than shorter. Where does this stop? Put the sticks in order of length, and the place is easy to see.

> [!HINT] Hint 3: almost the whole plan
> Sort the lengths and take the one in the middle, at index n / 2. Add up the distances of all sticks to it, in a 64-bit number. To prove it, pair the shortest stick with the longest one, the second shortest with the second longest, and so on.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `5` for Example 1 and `40` for Example 2
- [ ] It prints `99` for `1 1 1 1 100`
- [ ] I can explain why no other length is cheaper
- [ ] I can say what happens when n is even
- [ ] I know how large the total can become

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose one target length, and every stick pays its distance to that target. Is the target free, or must it be the length of one of the sticks?

**Interviewer:** It's free. Any length you like.

**Me:** Then let me try the first example: 2, 3, 1, 5, 2. The average is 13 / 5 = 2.6. With target 3 I pay 1, 0, 2, 2, 1. That's 6. With target 2 I pay 0, 1, 1, 3, 0. That's 5. So the target next to the average is not automatically the best one.

**Interviewer:** What does that tell you?

**Me:** That I should be careful with the average. The long stick pulls the average up, but it is only one stick. I want to look at how the cost changes when I move the target, before I trust a rule. Can the target be a fraction?

**Interviewer:** Would it help?

**Me:** I don't think so. Between two whole numbers no stick changes sides, so the cost moves in a straight line there, and one of the two ends is at least as good. The output is an integer, which fits.

**Interviewer:** Fine. What about the size of the numbers?

**Me:** 200,000 sticks, each up to 10^9 away from the target. The sum can reach about 10^14, so I need a `long`. And with n = 200,000 in one second, I can't compare every stick with every possible target.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n log n) is about 4 · 10^6 steps and fits. O(n²) is 4 · 10^10 and does not. |
| 1 ≤ p_i ≤ 10^9 | One length fits in an `int`. Trying every length in this range is impossible. The total cost can pass 2^31. |
| Longer and shorter cost the same per unit | The cost of a stick is its distance to the target. The rule depends on this symmetry. |
| Time limit 1 s, memory limit 512 MB | Read the input with a buffered reader, not with `Scanner`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The common length is my choice | Finding it is the whole problem. |
| All sticks must be kept | I cannot drop the one long stick that causes most of the cost. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A target with a fraction never helps | I argued it above, and the proof below covers all real targets. |
| The order of the sticks does not matter | The total is a sum over all sticks, so I may sort them. |

### Edge cases I will keep in mind

- n = 1: the stick already has the common length, cost 0.
- n = 2: every target between the two lengths costs the same.
- All lengths equal: cost 0.
- Many equal sticks and one far away, such as 1, 1, 1, 1, 100.
- The largest costs: half of the sticks at 1 and half at 10^9.

## 4. Think out loud: from first idea to best solution

> "I start with the direct way: try every target length. Then I notice that only lengths that already exist can matter, which leaves n targets. After sorting, I can update the cost from one target to the next in constant time. And when I look at how it changes, I see where the minimum must be: in the middle of the sorted order. So one lookup is enough."

### Approach 1: Try every length in the range (too slow)

#### What I say out loud

> "The best target can't be shorter than the shortest stick or longer than the longest one, because then I could move it towards all the sticks at once. So I try every whole number in between and add up the distances. It's correct, but the range can have a billion values."

#### Intuition

For one fixed target there is nothing to decide. Each stick pays its distance to the target. So the problem has only one unknown, the target, and I can test all sensible values.

#### Algorithm

1. Find the smallest and the largest length.
2. For every target from the smallest to the largest: add up |length − target| over all sticks.
3. Print the smallest sum.

#### Why it is correct

- **Only valid answers:** each sum is the cost of a real plan.
- **Cannot miss one:** with a target below the shortest stick, every stick has to be shortened. Moving the target up to the shortest stick saves something on every stick. Above the longest stick the same holds in the other direction. Inside the range the loop tries every whole number.

#### Dry run

Example 1, `2 3 1 5 2`. The range is 1 to 5.

| target | Costs for 2, 3, 1, 5, 2 | Sum | best |
|---|---|---|---|
| 1 | 1 + 2 + 0 + 4 + 1 | 8 | 8 |
| 2 | 0 + 1 + 1 + 3 + 0 | 5 | 5 |
| 3 | 1 + 0 + 2 + 2 + 1 | 6 | 5 |
| 4 | 2 + 1 + 3 + 1 + 2 | 9 | 5 |
| 5 | 3 + 2 + 4 + 0 + 3 | 12 | 5 |

It prints `5`. The sums go down to one lowest point and then up again. They never go down a second time. That will be useful.

#### Java code

```java title="Approach 1: try every length in the range, O(n · R) (only for small ranges)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            p[i] = (int) in.nval;
        }
        int min = p[0], max = p[0];
        for (int length : p) {
            min = Math.min(min, length);
            max = Math.max(max, length);
        }
        long best = Long.MAX_VALUE;
        for (int target = min; target <= max; target++) {
            best = Math.min(best, costOfAnyTarget(p, target));
        }
        System.out.println(best);
    }

    /** What it costs to bring every stick to the target length. */
    static long costOfAnyTarget(int[] p, int target) {
        long cost = 0;
        for (int length : p) cost += Math.abs(length - target);
        return cost;
    }
}
```

#### Time complexity

**O(n · R)**, where R is the number of whole numbers from the shortest to the longest stick. Each target needs one pass over the n sticks. With n = 2 · 10^5 and R = 10^9 that is 2 · 10^14 steps. At a rough 10^8 simple steps per second this would take weeks.

#### Space complexity

**O(1)** auxiliary space besides the array with the input.

#### The bridge to the next approach

> "The range is the problem, not the sticks. Do I need targets such as 4, where no stick has that length? In the table, target 4 costs 9. Let me count: four sticks are shorter than 4 and one is longer. If I move the target down by 1, four sticks save 1 and one stick pays 1 more. So moving to 3 is better by 3. Between two neighbouring stick lengths these counts don't change. So one direction is always at least as good, all the way to the next stick. Targets between sticks are never needed."

### Approach 2: Try only the lengths that exist (too slow at the largest n)

#### What I say out loud

> "Some best target is the length of a stick. So I have at most n candidates, whatever the values are. For each one I add up all distances. That's n squared: fine for a few thousand sticks, too slow for 200,000."

#### Intuition

Take a target t that no stick has. Let L be the number of shorter sticks and R the number of longer ones. Moving t up by 1 costs L more and saves R. Moving it down by 1 costs R more and saves L.

- If R ≥ L, going up does not hurt.
- If L ≥ R, going down does not hurt.

One of the two is always true. While t moves through the gap between two sticks, L and R stay the same, so the same direction stays good until t reaches a stick.

#### Algorithm

1. For each stick, use its length as the target.
2. Add up the distances of all sticks to it.
3. Print the smallest sum.

#### Why it is correct

- **Only valid answers:** each candidate is a real target.
- **Cannot miss the best:** take any best target. If it is not the length of a stick, move it in the good direction until it is one. The cost did not go up, so this stick length is a best target too, and the loop tries it.

#### Dry run

Example 1, in input order:

| Stick used as target | Costs for 2, 3, 1, 5, 2 | Sum | best |
|---|---|---|---|
| 2 | 0 + 1 + 1 + 3 + 0 | 5 | 5 |
| 3 | 1 + 0 + 2 + 2 + 1 | 6 | 5 |
| 1 | 1 + 2 + 0 + 4 + 1 | 8 | 5 |
| 5 | 3 + 2 + 4 + 0 + 3 | 12 | 5 |
| 2 | 0 + 1 + 1 + 3 + 0 | 5 | 5 |

It prints `5`. Target 4 is gone, and the 2 is tried twice, which costs time but does no harm.

#### Java code

```java title="Approach 2: try every stick as the target, O(n²) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            p[i] = (int) in.nval;
        }
        long best = Long.MAX_VALUE;
        for (int target : p) {                           // only lengths that already exist
            best = Math.min(best, costOfStickTarget(p, target));
        }
        System.out.println(best);
    }

    /** What it costs to bring every stick to the target length. */
    static long costOfStickTarget(int[] p, int target) {
        long cost = 0;
        for (int length : p) cost += Math.abs(length - target);
        return cost;
    }
}
```

#### Time complexity

**O(n²)**: n targets with one pass over n sticks each. The values no longer matter. For n = 2 · 10^5 that is 4 · 10^10 steps, a rough 400 seconds. For n = 5,000 it is 2.5 · 10^7 and fast.

#### Space complexity

**O(1)** auxiliary space.

#### The bridge to the next approach

> "For each target I add up n distances from the beginning. But two neighbouring targets have nearly the same costs. What do I need to know to get the sum without a loop? If the sticks are sorted, everything left of the target is shorter and everything right of it is longer. Then the cost is (target · count − sum) on the left and (sum − target · count) on the right. The counts are indices, and the sums are running totals. So sorting plus one running sum makes each target O(1)."

### Approach 3: Sort, and get each cost from running sums

#### What I say out loud

> "I sort the lengths and walk from left to right. I keep the sum of everything left of me. The sum on the right is the total minus that. From these two sums and the two counts I get the cost of the current target in constant time. O(n log n) for the sort, the walk is linear."

#### Intuition

Let the sorted lengths be p[0] ≤ p[1] ≤ … and let p[i] be the target.

- There are i sticks before it. They must grow to p[i]. Together they need p[i] · i − (their sum).
- There are n − 1 − i sticks after it. They must shrink to p[i]. Together that is (their sum) − p[i] · (n − 1 − i).

A sum of everything before a position is called a **prefix sum**. The lesson [[a2-prefix-suffix|prefix and suffix sums]] uses it for many problems. Here one variable is enough, because I visit the positions in order.

#### Algorithm

1. Sort the lengths and compute their total.
2. Set `left` = 0. For each i: `right` = total − left − p[i].
3. `lengthen` = p[i] · i − left, `shorten` = right − p[i] · (n − 1 − i).
4. Keep the smallest `lengthen + shorten`. Then add p[i] to `left`.

#### Why it is correct

It tries the same targets as Approach 2, so it is enough that each cost is right. After sorting, no stick before position i is longer than p[i], and no stick after it is shorter. So the distances on the left are p[i] − p[j] and the distances on the right are p[j] − p[i]. The two formulas are the sums of these distances. Equal lengths have distance 0 on either side.

#### Dry run

Example 1, sorted: `1 2 2 3 5`, total 13.

| i | p[i] | left | right | lengthen | shorten | Cost | best |
|---|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 12 | 0 | 12 − 1·4 = 8 | 8 | 8 |
| 1 | 2 | 1 | 10 | 2·1 − 1 = 1 | 10 − 2·3 = 4 | 5 | 5 |
| 2 | 2 | 3 | 8 | 2·2 − 3 = 1 | 8 − 2·2 = 4 | 5 | 5 |
| 3 | 3 | 5 | 5 | 3·3 − 5 = 4 | 5 − 3·1 = 2 | 6 | 5 |
| 4 | 5 | 8 | 0 | 5·4 − 8 = 12 | 0 | 12 | 5 |

It prints `5`. The cost for Example 2 runs through 48, 44, 40, 40, 44, 132. In both examples the lowest cost is in the middle of the table.

#### Java code

```java title="Approach 3: sort, then one running sum (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            p[i] = (int) in.nval;
        }
        Arrays.sort(p);
        long total = 0;
        for (int length : p) total += length;

        long best = Long.MAX_VALUE;
        long left = 0;                                   // sum of p[0..i-1]
        for (int i = 0; i < n; i++) {
            long right = total - left - p[i];            // sum of p[i+1..n-1]
            long lengthen = (long) p[i] * i - left;
            long shorten = right - (long) p[i] * (n - 1 - i);
            best = Math.min(best, lengthen + shorten);
            left += p[i];
        }
        System.out.println(best);
    }
}
```

The casts matter. `p[i] * i` would be computed as an `int` and can overflow, even though the result is stored in a `long`.

#### Time complexity

**O(n log n)** for the sort, then O(n) for one pass with a fixed number of operations per stick. For n = 2 · 10^5 the sort needs about 200,000 · 18 ≈ 4 · 10^6 comparisons. That is far below the limit.

#### Space complexity

**O(1)** for the pass, plus what the sort uses. For an `int` array, Java sorts mostly in place, with a small stack. That is how the current implementation works, not a promise of the API.

#### The bridge to the next approach

> "This is fast enough. But the table shows more than I asked for: the lowest cost is always in the middle. Can I see why? When the target steps from one stick to the next, the sticks behind me pay more and the sticks in front of me pay less. At the beginning nearly all sticks are in front, so moving right is good. It stops being good when as many sticks are behind me as in front. That's the middle position. If I can prove this, I don't need to compute the other costs at all."

### Approach 4: Take the middle stick (recommended)

#### What I say out loud

> "I sort and take the element at index n / 2, the median. Then one pass adds up the distances. To prove it, I pair the sticks from outside in. Each pair costs at least its own difference, for any target. A target between the two costs exactly that. The middle element lies between the two sticks of every pair, so it reaches the lower bound for all pairs at once."

#### Intuition

The middle element of a sorted list is called the **median**. Here are three rules that sound reasonable. I ran all of them.

| Rule for the target | `2 3 1 5 2` | `7 1 31 4 9 2` | `1 1 1 1 100` |
|---|---|---|---|
| The average, rounded down | 5 | 44 (wrong) | 156 (wrong) |
| Half-way between shortest and longest | 6 (wrong) | 72 (wrong) | 246 (wrong) |
| The median | 5 | 40 | 99 |

Notice that the average passes the first example. A long stick pulls the average towards itself, and then all the other sticks pay for that. The median asks only how many sticks are on each side, not how far away they are.

#### Algorithm

1. Sort the lengths.
2. Take `median = p[n / 2]`.
3. Add up |length − median| and print the sum.

This is Example 2 after sorting, with the pairs drawn from outside in:

```text
sorted      1     2     4     7     9    31
pair 1      1 ------------------------- 31     needs at least 30
pair 2            2 ----------- 9              needs at least  7
pair 3                  4 --- 7                needs at least  3
                                               together       40
```

Notice that the pairs lie inside each other. A target from 4 to 7 is inside the innermost pair, so it is inside all of them.

#### Why it is correct

This is a proof with a lower bound: first show that nobody can pay less, then show that the median pays exactly that.

**One pair.** Take two sticks a ≤ b and any target t.

- If t is between them, a pays t − a and b pays b − t. Together that is b − a, and it does not matter where t is.
- If t is outside, one of the two alone pays at least b − a, and the other pays something too. The sum is more than b − a.

So a pair never costs less than b − a.

**All pairs.** Pair the shortest with the longest, the second shortest with the second longest, and so on. Every target pays at least the sum of all these differences. For Example 2 that is 30 + 7 + 3 = 40.

**The median reaches it.** For even n, the innermost pair consists of the two middle sticks. Every target between them lies inside all pairs, so it pays exactly the lower bound. This includes both middle sticks. For odd n, one stick is left over in the middle. If it is the target, it pays 0 and it still lies inside all pairs. In both cases p[n / 2] costs exactly the lower bound, so nothing is cheaper.

This is also the full answer to "what about even n?": every target between the two middle sticks is best, and I may take either of them.

**The 25-second version:** "I pair the shortest stick with the longest, the second shortest with the second longest, and so on. For any target, a pair pays at least the difference of its two lengths, and exactly that if the target is between them. The median is between the two sticks of every pair. So it reaches the lower bound of all pairs at the same time, and no target can be better."

#### Dry run

Example 1, sorted `1 2 2 3 5`, `median = p[2] = 2`:

| length | Distance to 2 | cost | What happened |
|---|---|---|---|
| 1 | 1 | 1 | lengthen by 1 |
| 2 | 0 | 1 | already right |
| 2 | 0 | 1 | already right |
| 3 | 1 | 2 | shorten by 1 |
| 5 | 3 | 5 | shorten by 3 |

It prints `5`. The pairs are (1, 5) with 4 and (2, 3) with 1. Their sum is 5 as well.

#### Java code

```java title="Approach 4: the median after sorting (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            p[i] = (int) in.nval;
        }
        Arrays.sort(p);
        int median = p[n / 2];                           // for even n: the upper of the two middle ones
        long cost = 0;
        for (int length : p) cost += Math.abs(length - median);
        System.out.println(cost);
    }
}
```

`StreamTokenizer` reads the numbers without creating a string for each one. It stores them as `double`, which is exact for whole numbers of this size.

#### Time complexity

**O(n log n)** for the sort and O(n) for the sum, so O(n log n) in total. In numbers this is the same as Approach 3: a few million steps for n = 2 · 10^5, a rough few hundredths of a second plus the input.

#### Space complexity

**O(1)** besides the input array and the small stack of the sort.

#### The bridge to the next approach

> "Now the sort is the expensive part, and I use very little of it. I need one element, the one at index n / 2. The exact order of all the others is wasted work. There is a method that finds one position without sorting everything. It takes linear time on average, so I can mention it as an option."

### Alternative: Find the median without a full sort (quickselect)

#### What I say out loud

> "Quickselect splits the array around a random pivot into smaller, equal and larger values. The index n / 2 lies in one of the three zones. If it lies in the equal zone, the pivot is the answer. Otherwise I continue in that one zone and forget the others. Expected linear time, quadratic in the worst case."

#### Intuition

After splitting around a pivot, all smaller values are left of it and all larger values are right of it. So I know which sorted positions belong to the pivot, although neither side is sorted. The position I want is in one part. A sort would have to continue in both parts. I need only one. The lesson [[a3-quickselect|quickselect]] explains the method in detail.

#### Algorithm

1. Pick a random element of the current part `lo..hi` as the pivot.
2. Rearrange the part into three zones: smaller, equal, larger.
3. If k = n / 2 is in the left zone, continue there. If it is in the right zone, continue there. Otherwise return the pivot.
4. Add up the distances to the returned value.

#### Why it is correct

**Invariant:** the element that belongs at sorted position k is always inside `lo..hi`. Everything left of `lo` is not larger, and everything right of `hi` is not smaller. Splitting puts the values equal to the pivot at exactly the positions they have in sorted order, `less..more`. So if k is one of these positions, the pivot is the right value. If not, k tells which side holds it. Each round removes at least the pivot, so the loop ends. With the median found, the proof of Approach 4 applies.

#### Dry run

Example 2, `7 1 31 4 9 2`, k = 3. The pivots are random in the program. For this table I fixed the pivot to the last element of the part.

| Round | Part | Pivot | Array after splitting | Equal zone | Decision |
|---|---|---|---|---|---|
| 1 | 0..5 | 2 | 1, 2, 4, 9, 31, 7 | index 1 | 3 is to the right: continue in 2..5 |
| 2 | 2..5 | 7 | 1, 2, 4, 7, 31, 9 | index 3 | 3 is in the zone: return 7 |

The median is 7, and the cost is `40`. The left part `1 2` was never looked at again.

#### Java code

```java title="Alternative: quickselect, O(n) expected"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Random;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            p[i] = (int) in.nval;
        }
        int median = select(p, n / 2);
        long cost = 0;
        for (int length : p) cost += Math.abs(length - median);
        System.out.println(cost);
    }

    /** The value that would stand at index k if the array were sorted. Reorders the array. */
    static int select(int[] a, int k) {
        Random random = new Random();
        int lo = 0, hi = a.length - 1;
        while (lo < hi) {
            int pivot = a[lo + random.nextInt(hi - lo + 1)];
            int less = lo, i = lo, more = hi;            // three zones: < pivot, == pivot, > pivot
            while (i <= more) {
                if (a[i] < pivot) swap(a, less++, i++);
                else if (a[i] > pivot) swap(a, i, more--);
                else i++;
            }
            if (k < less) hi = less - 1;
            else if (k > more) lo = more + 1;
            else return pivot;                           // k lies in the zone of equal values
        }
        return a[k];
    }

    static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
```

#### Time complexity

**O(n) expected** and **O(n²) in the worst case**. A random pivot often removes a good part of the range, so the work shrinks quickly: n, then a fraction of n, and so on. In five runs on 200,000 random lengths the splitting loop took between 346,114 and 602,701 steps, about 1.7 to 3 times n. The worst case needs a bad pivot again and again. If every pivot were the smallest remaining value, the rounds would take n, n − 1, … down to about n / 2 steps, roughly 3n² / 8 together. With random pivots no fixed input causes this every time, but the linear bound remains an expectation. The three zones matter as well: with many equal lengths, all of them are finished in one round.

#### Space complexity

**O(1)** auxiliary space. It reorders the input array.

## 5. Comparison table

n is the number of sticks, R the number of whole numbers from the shortest to the longest length.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every length in the range | O(n · R) | O(n · R) | O(1) |
| 2. Every stick as the target | O(n²) | O(n²) | O(1) |
| 3. Sort and running sums | O(n log n) | O(n log n), if the sort guarantees it | O(1) plus the sort |
| 4. Sort and take the median | O(n log n) | O(n log n), if the sort guarantees it | O(1) plus the sort |
| Alternative: quickselect | O(n) | O(n²) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every length | Needs no idea at all | Depends on the values, up to 10^9 | As a checker on small inputs |
| 2. Every stick | Independent of the values | Quadratic | A few thousand sticks |
| 3. Running sums | Gives the cost of every stick as target; needs no proof about the middle | More formulas, easy to overflow | When you need all the costs, or cannot prove the median |
| 4. Median | Three lines after the input, short proof | You must know why it works | The answer to give |
| Quickselect | Linear on average | More code, bad worst case | Very large n, or when asked to beat the sort |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is short, it is fast enough, and the proof fits into half a minute.

**Is it optimal?** The cost is the minimum, that is proved. The time is not the best possible, because quickselect is linear on average. In the worst case an algorithm has to look at essentially every stick, so nothing beats O(n). For 200,000 sticks the sort is a few million steps, so there is little to gain.

**When another is better in practice:** Approach 3, if someone wants to see how much each possible target costs. Quickselect, if there are many millions of sticks in memory.

**Where to stop:** at the median. I name quickselect in one sentence and write it only if asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all lengths into an `int` array. They go up to 10^9 and fit."

> "`p[n / 2]` is the middle element for odd n and the upper of the two middle ones for even n. Both middle ones are fine."

> "Each distance fits in an `int`, because both lengths are between 1 and 10^9. The sum does not, so `cost` is a `long`."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `5`.

**Example 2 (even n):** sorted `1 2 4 7 9 31`, `median = p[3] = 7`.

| length | 1 | 2 | 4 | 7 | 9 | 31 |
|---|---|---|---|---|---|---|
| Distance | 6 | 5 | 3 | 0 | 2 | 24 |
| cost | 6 | 11 | 14 | 14 | 16 | 40 |

It prints `40`. With the other middle stick, 4, I got 40 in section 1 as well.

**n = 1:** `1` / `7`. The median is p[0] = 7, the distance is 0. It prints `0`.

**n = 2:** `2` / `4 9`. The median is p[1] = 9. The distances are 5 and 0. It prints `5`, the difference of the two.

**All equal:** `4` / `6 6 6 6`. The median is 6 and all distances are 0. It prints `0`.

**One far away:** `5` / `1 1 1 1 100`. The median is 1. Four distances are 0 and one is 99. It prints `99`.

**Largest costs:** `6` / `1 1000000000 1 1000000000 1 1000000000`. The median is p[3] = 1000000000. The three short sticks pay 999999999 each. It prints `2999999997`, which is above the `int` limit.

**Official tests:** the site stores 8 of the 12 official tests, all with at most 10 sticks. Approaches 2, 3, 4 and quickselect pass all of them. I did not run Approach 1 on Test 3, because its lengths spread over more than 700 million values.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The target is free, one example by hand, size of the sum |
| First ideas | 5 min | Every target, then only stick lengths |
| Find the rule | 7 min | How the cost changes when the target moves by 1 |
| Prove it | 6 min | Pairs from outside in |
| Code | 5 min | Fast input, sort, one loop |
| Test | 5 min | Both examples, n = 1, even n, large values |
| Follow-ups | 10 min | Quickselect, different costs, a stream of sticks |
| Reserve | 4 min | |

The code takes a few minutes. Put the saved time into the proof, because "why not the average?" will come.

**When stuck on the rule:** write down the costs of all targets for a small example, as in Approach 1. Then look at the differences between neighbours. They are the counts on the two sides.

**When stuck on the proof:** start with two sticks only. Then add a pair outside of them.

**If you cannot prove the median:** give Approach 3. It has the same time complexity and does not depend on the claim.

## 9. Interviewer challenges

### About the idea

#### Why the median and not the average?

**What they are testing:** whether you know what each of the two minimizes.

**How to reason:** look at what one stick contributes when the target moves by 1. For distances it is always 1, however far away the stick is.

**What I say:** "If I move the target up by 1, each shorter stick costs 1 more and each longer one costs 1 less. Only the counts matter, not the distances. So the balance point is where the counts are equal, and that's the median. The average balances the distances themselves. For 1, 1, 1, 1, 100 the average is 20, and four sticks pay 19 each to help one stick. That costs 156 and the median costs 99."

**Nuance:** the average is the right answer to another question. It minimizes the sum of the squared distances.

#### For even n there are two middle sticks. Which one do you take, and why is that fine?

**What they are testing:** whether the boundary case is understood or only lucky.

**How to reason:** use the innermost pair.

**What I say:** "Either one. The two middle sticks form the innermost pair, and any target between them lies inside every pair. So all of these targets cost the same. In Example 2, every target from 4 to 7 costs 40. My code takes the upper one because `n / 2` is the shorter expression."

**Nuance:** the target is not unique, but the cost is. If the problem asked for the target, I would ask which one they want.

#### Can you show that the cost has only one valley, without the pairs?

**What they are testing:** a second view of the same fact.

**How to reason:** follow the change of the cost from left to right.

**What I say:** "Going up by 1 changes the cost by (sticks at or below the target) minus (sticks above it). When the target grows, the first count can only grow and the second can only shrink. So the change starts negative and only goes up. Once it is not negative any more, the cost never falls again. So there is one valley, and it is where the two counts meet."

**Nuance:** a function with this property is called convex. It also means that a ternary search over the target would work, in O(n log R). It's slower to explain and has traps on flat parts, so I prefer the median.

### About the code

#### Where can this program overflow?

**What they are testing:** whether you check each expression and not only the result.

**How to reason:** go through length, distance, sum and product.

**What I say:** "A length and a distance fit in an `int`. The sum can be about 10^5 times 10^9, so 10^14, and needs a `long`. In the version with running sums there is a second place: `p[i] * i` multiplies two `int` values before it is stored. I cast first."

**Nuance:** for six sticks of 1 and 10^9, both mistakes print `-1294967299`. The small examples find neither of them.

#### The sort is most of the work. Do you need it?

**What they are testing:** whether you know what the sort gives you, and quickselect.

**How to reason:** list what is used of the sorted order.

**What I say:** "I use one element of it. Quickselect finds that element in expected linear time. Its worst case is quadratic, so I pick the pivot at random. For 200,000 numbers the sort is fast enough, and it's one line. I'd switch only for a much larger n."

**Nuance:** `Arrays.sort` on an `int` array is a quicksort variant in current JDKs. Recent versions fall back to heapsort when the splits go badly. That is an implementation detail, not a guarantee of the API.

## 10. Follow-up questions the interviewer might ask

**"Making a stick longer costs a per unit, and making it shorter costs b per unit."**
The balance changes: moving the target up by 1 costs a for each shorter stick and saves b for each longer one. The best target is the stick at sorted position ⌈b · n / (a + b)⌉, counted from 1. With a = b this is the median again. O(n log n) time, O(1) extra space besides the sort. I checked this formula against a brute force on small random inputs.

**"Each stick has its own price per unit."**
Then sticks count with their price. Sort by length and walk until the prices so far reach half of the total price. That stick is the best target, the weighted median. O(n log n) time, O(n) space for the pairs.

**"The cost is the square of the change."**
Now the average minimizes the sum. For whole-number targets, test the two whole numbers next to the average. O(n) time, O(1) space, with care for overflow: one square can be 10^18.

**"Sticks can only be shortened."**
The target must be at most the shortest stick, so it is the shortest stick. The cost is the total minus n times the minimum. O(n) time, O(1) space.

**"Sticks arrive one by one, and I want the cost after each."**
Keep the shorter half in a max-heap and the longer half in a min-heap, plus the sum of each half. The median is at the top of a heap, and the cost follows from the two sums as in Approach 3. O(log n) per stick, O(n) space. See [[nc-find-median-from-data-stream|Find Median from Data Stream]].

**"The cost for every window of k sticks."**
The same two halves, but sticks also leave. That is [[cses-sliding-window-cost|Sliding Window Cost]]: O(n log k) time with two ordered sets, O(k) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the average.** Rounded down, it gives the right `5` for Example 1, but `44` instead of `40` for Example 2 (verified). Rounded to the nearest number, it gives `6` for Example 1 (verified).
- **Using the middle between the shortest and the longest stick.** Example 2 becomes `72` (verified). This rule looks at two sticks and ignores the rest.
- **Using the most frequent length.** For `1 1 5 6 7` the length 1 costs 15, and the median 5 costs 11.
- **Believing that even n needs the average of the two middle sticks.** It works, but it is not needed. Either stick has the same cost.
- **Stating the median without a reason.** The interviewer will ask. The pairs are a short answer.

### Implementation mistakes

> [!MISTAKE] The total in an `int`
> With `int cost`, the input `1 1000000000 1 1000000000 1 1000000000` prints `-1294967299` instead of `2999999997` (verified). Both small examples still pass.

- **Forgetting to sort.** `p[n / 2]` of the unsorted Example 1 is the length 1, and the program prints `8` (verified). For Example 2 it happens to hit the length 4 and prints the right `40`. One correct sample proves nothing here.
- **Multiplying in `int`.** In Approach 3, `p[i] * i` without the cast also prints `-1294967299` for the large input (verified).
- **Trying all targets up to 10^9 and stopping early "because it is fast on the sample".** The sample has five targets, a real test can have a billion.
- **Reading 200,000 numbers with `Scanner`.** It is much slower than a buffered reader, and the limit is one second.

## 12. Pattern recognition

**The pattern:** choose one point that is close to all others. If the cost is the sum of distances, the point is the median. Sorting finds it, and pairs from outside in prove it.

**Signals in the problem statement:**

- "Make all values equal", "find a meeting point", "move everything to one place".
- The cost is the absolute difference, the same in both directions.
- The values are huge, but there are not many of them.
- The order of the input plays no role.

**Related problems in this list:**

- [[cses-sliding-window-cost|Sliding Window Cost]]: the same question for every window of k values.
- [[cses-sliding-window-median|Sliding Window Median]] and [[nc-find-median-from-data-stream|Find Median from Data Stream]]: keeping the median while values come and go.
- [[cses-tasks-and-deadlines|Tasks and Deadlines]]: another greedy answer that is one sort and one loop, with a different proof.
- [[cses-ferris-wheel|Ferris Wheel]]: sorting and pairing the smallest with the largest, this time as the algorithm itself.

**Takeaway:** when each unit of distance costs the same, count the items on both sides and ignore how far away they are. The balance point is the median.

## 13. 60-second revision card

**Key insight:** a pair of sticks a ≤ b costs at least b − a, and exactly that for every target between them. The median is between the two sticks of every pair from outside in.

**Invariant (moving the target):** going up by 1 adds the number of sticks at or below the target and saves the number of sticks above it. The cost falls until the two counts meet.

**Complexity:** O(n log n) time for the sort, O(1) auxiliary space besides it. Quickselect: O(n) expected.

**Code skeleton:**

```java title="Stick Lengths: the median"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int[] p = new int[(int) in.nval];
        for (int i = 0; i < p.length; i++) {
            in.nextToken();
            p[i] = (int) in.nval;
        }
        Arrays.sort(p);
        long cost = 0;
        for (int length : p) cost += Math.abs(length - p[p.length / 2]);
        System.out.println(cost);
    }
}
```

**Main traps:**

- The median, not the average.
- Sort before taking index n / 2.
- The total needs a `long`.
- Even n: both middle sticks are right.

**What to say in one breath:** "Every stick pays its distance to the target. I pair the sticks from outside in: a pair pays at least its difference, and exactly that when the target is between the two. The median is inside every pair, so it is optimal. Sort, take the middle one, add up the distances in a `long`. O(n log n) for the sort, or expected O(n) with quickselect."
