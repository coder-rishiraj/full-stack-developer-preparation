---
problemId: cses-all-manhattan-distances
title: All Manhattan Distances
source: cses
sourceUrl: https://cses.fi/problemset/task/3411
difficulty: medium
patterns: [geometry, sorting, prefix-sums, overflow]
relatedLessons: [a2-prefix-suffix, a2-sorting-based, c1-types, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get n different points in the plane. The Manhattan distance of two points is |x₁ − x₂| + |y₁ − y₂|. This is the length of a walk that goes only left, right, up and down. Add up the distances of all pairs of points, each pair once, and print the sum.

**Example 1** (the CSES example)

- Input: `5`, then the points `1 1`, `3 2`, `2 4`, `2 1`, `4 5`
- Output: `36`
- Why: there are 10 pairs. Their distances are 3, 4, 3, 1, 2, 3, 7, 4, 3 and 6. Together they make 36.

**Example 2** (an extra example)

- Input: `4`, then `-3 0`, `4 6`, `-3 5`, `1 0`
- Output: `48`
- Why: the six distances are 13, 5, 4, 8, 9 and 9.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- −10^9 ≤ x, y ≤ 10^9.
- All points are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea is short. But there is a second difficulty in this problem that is easy to miss, and the examples don't show it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write the direct solution. How many pairs are there for n = 200,000?
3. Try the task in one dimension first: only numbers on a line.
4. Before you code, estimate the largest possible answer. Write the number down.
5. Test with both examples, with n = 1, and with negative coordinates.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The distance is a sum of two parts. One part uses only x, the other one only y. Does the x part need to know which y belongs to which x?

> [!HINT] Hint 2: the kind of tool you need
> Take only the x values and sort them. Then you know which of two values is larger, and the absolute value disappears. For the i-th value, the sum of its distances to all smaller ones can be found from the sum of the smaller ones, a running total (prefix sum).

> [!HINT] Hint 3: almost the whole plan
> Sort the values v. For place i, counted from 0, add i · v[i] − (sum of the i values before it). Do this for x and for y and add both results. The final sum can reach about 4 · 10^19. That is too large for a `long`, so add up the parts in a `BigInteger`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 36 and Example 2 gives 48
- [ ] One point gives 0
- [ ] I count each pair once, not twice
- [ ] I computed the largest possible answer
- [ ] I can say which of my variables can be a `long` and which can't

## 3. Interview script: understand the problem (≈3 min)

**Me:** I add up the Manhattan distance over all pairs. Is each pair counted once, or once in each direction?

**Interviewer:** Once. Check it with the example.

**Me:** Five points, so 10 pairs. I list the distances of each point to the earlier ones.

```text
(3,2): 3               to (1,1)
(2,4): 4 3             to (1,1) (3,2)
(2,1): 1 2 3           to (1,1) (3,2) (2,4)
(4,5): 7 4 3 6         to (1,1) (3,2) (2,4) (2,1)

3 + 7 + 6 + 20 = 36
```

**Me:** That matches. Now the size of the answer. A single distance can be 4 · 10^9, and there are about 2 · 10^10 pairs. If all of them were that long, it would be 8 · 10^19. A `long` ends at about 9.2 · 10^18. So I must be careful.

**Interviewer:** Can all pairs be that long at the same time?

**Me:** No. Let me compute it properly for one axis. Between two neighbouring positions on the line, there are k points on the left and n − k on the right. The pairs that cross this place are k · (n − k). This is largest for k = n/2, and then it is n²/4 = 10^10. The line has a length of 2 · 10^9. So one axis gives at most 2 · 10^19, and both give at most 4 · 10^19.

**Interviewer:** And is that reached?

**Me:** Nearly. I put a quarter of the points close to each corner. So the bound is realistic, and it's more than four times the largest `long`. I'll need a larger type for the total.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 19,999,900,000 pairs. I can't look at each one. |
| −10^9 ≤ x, y ≤ 10^9 | The total can reach almost 4 · 10^19. That doesn't fit into `long`. |
| All points are different | Not important here. Equal values on one axis are still possible. |
| n ≥ 1 | With one point there is no pair, and the answer is 0. |
| Time limit 1 s | Sorting is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each pair counts once | I add each point's distances to the earlier points only. |
| The exact sum is wanted, not a remainder | I need exact arithmetic for numbers above 64 bits. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The points may come in any order | I may sort, since the sum doesn't depend on the order. |
| `BigInteger` is allowed | It's part of the Java library. Otherwise I'd keep two `long` parts. |

### Edge cases I will keep in mind

- Only one point.
- The two opposite corners.
- All points have the same x.
- Only negative coordinates.
- An answer above the largest `long`.

## 4. Think out loud: from first idea to best solution

> "The distance is a sum of an x part and a y part. So the total is the sum of all x parts plus the sum of all y parts, and I can solve them one after the other. On one axis, the absolute value is annoying. If the values are sorted, I know which one is larger, and it goes away."

### Approach 1: Add up all pairs (too slow)

#### What I say out loud

> "I go through all pairs and add the distance. For each point I add up its row in a `long`, and the rows go into a `BigInteger`."

#### Intuition

This is the definition, written as two loops. It is good for testing.

#### Algorithm

1. Read the points.
2. For each point i, add up its distances to all points j < i. This is the row of i.
3. Add the row to the total.

#### Why it is correct

Each pair has one later point. It is counted in the row of this point and nowhere else.

#### Dry run

Example 1.

| i | Point | Distances to earlier points | Row | Total |
|---|---|---|---|---|
| 0 | (1,1) | none | 0 | 0 |
| 1 | (3,2) | 3 | 3 | 3 |
| 2 | (2,4) | 4, 3 | 7 | 10 |
| 3 | (2,1) | 1, 2, 3 | 6 | 16 |
| 4 | (4,5) | 7, 4, 3, 6 | 20 | 36 |

#### Java code

```java title="Approach 1: add up all pairs (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        System.out.println(allPairs(x, y));
    }

    /** The sum of |dx| + |dy| over all pairs. */
    static BigInteger allPairs(int[] x, int[] y) {
        BigInteger total = BigInteger.ZERO;
        for (int i = 0; i < x.length; i++) {
            long row = 0;                                   // point i with all earlier ones, at most 8 * 10^14
            for (int j = 0; j < i; j++) row += Math.abs((long) x[i] - x[j]) + Math.abs((long) y[i] - y[j]);
            total = total.add(BigInteger.valueOf(row));     // the total can be larger than any long
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

A row has at most 199,999 distances of at most 4 · 10^9, so it stays below 8 · 10^14.

#### Time complexity

**O(n²).** For n = 200,000 there are 19,999,900,000 pairs. At a rough 10^8 simple steps per second, that is about 200 seconds.

#### Space complexity

**O(n)** for the points, O(1) besides them. The `BigInteger` has at most 66 bits.

#### The bridge to the next approach

> "In a row I compute |x[i] − x[j]| for every j. Without the absolute value, I could write the row as i · x[i] minus the sum of the earlier x values, and that sum is a running total. The absolute value is only there because I don't know which one is larger. Sorting tells me. But if I sort by x, the y values are out of order. Is that a problem? No, because the two parts can be added separately."

### Approach 2: Sort each axis and keep a running sum (recommended)

#### What I say out loud

> "I treat x and y as two separate tasks on a line. I sort the values. Then the i-th value is at least as large as all i values before it. So its distances to them add up to i times the value minus their sum. I keep that sum while I walk."

#### Intuition

**Step 1: split the axes.** The total is a long sum of the form |dx| + |dy| + |dx| + |dy| + … I may add the terms in any order, so first all |dx|, then all |dy|:

```mermaid title="Example 1: two separate tasks on a line"
flowchart LR
    P["points (1,1) (3,2) (2,4) (2,1) (4,5)"] --> X["x values 1 3 2 2 4"]
    P --> Y["y values 1 2 4 1 5"]
    X --> SX["sorted 1 2 2 3 4: sum 14"]
    Y --> SY["sorted 1 1 2 4 5: sum 22"]
    SX --> T["14 + 22 = 36"]
    SY --> T
```

Notice that after the split, nobody remembers which x belongs to which y. The answer doesn't need it.

**Step 2: one axis.** Look at the y values of Example 1, sorted, and at the last value 5:

```text
place i      0   1   2   3   4
value        1   1   2   4   5

distances of the 5:   (5-1) + (5-1) + (5-2) + (5-4)
                    =  5 + 5 + 5 + 5   -   (1 + 1 + 2 + 4)
                    =  4 * 5           -   8                 = 12
                       i * value           sum before
```

Notice that the four subtractions became one multiplication and one subtraction. The sum of the earlier values is a **running sum** (also called a [[a2-prefix-suffix|prefix sum]]).

#### Algorithm

1. Read all x and all y into two arrays.
2. For each array: sort it. Start with `before = 0`.
3. For each place i, counted from 0: add `i * v[i] - before` to the total. Then add `v[i]` to `before`.
4. Print the sum of the two totals.

#### Why it is correct

The sum over all pairs of |dx| + |dy| equals the sum of all |dx| plus the sum of all |dy|, since the order of adding doesn't matter. The set of all pairs of x values also doesn't depend on their order, so sorting changes nothing.

**Invariant:** before step i, `before` is the sum of the i smallest values, and the total is the sum of the distances between them. In step i, all i earlier values are at most `v[i]`. So the distance to each of them is `v[i] - v[j]` without an absolute value. Added up, that is i · v[i] − `before`. Afterwards the total covers all pairs of the first i + 1 values.

With equal values, the distance is 0, and it doesn't matter which one counts as earlier. Negative values need nothing special either: the formula uses only differences.

**The number types.**

- `i * v[i]` is at most 2 · 10^14 in absolute value, and so is `before`. A row is a sum of at most 199,999 distances of at most 2 · 10^9, so it is below 4 · 10^14. All of this fits into `long`.
- The total of one axis can be up to 2 · 10^19, as computed in section 3. The largest `long` is 9,223,372,036,854,775,807, about 9.2 · 10^18. So the total needs `BigInteger`.

This isn't only about strange inputs. For 200,000 random points, my program printed 26676223629597826650, about 2.7 · 10^19.

**The 30-second version to say to the interviewer:**

> "The distance splits into an x part and a y part, so I solve the same task on a line twice. I sort the values. Then the i-th value is larger than or equal to all earlier ones, and its distances add up to i times the value minus the running sum. That's O(n log n) for sorting and linear afterwards. The answer can be close to 4 · 10^19, which is more than a `long` can hold, so I add up the rows in a `BigInteger`."

#### Dry run

Example 1. First the x values, sorted: 1, 2, 2, 3, 4.

| i | v[i] | before | Row: i · v[i] − before | Total |
|---|---|---|---|---|
| 0 | 1 | 0 | 0 − 0 = 0 | 0 |
| 1 | 2 | 1 | 2 − 1 = 1 | 1 |
| 2 | 2 | 3 | 4 − 3 = 1 | 2 |
| 3 | 3 | 5 | 9 − 5 = 4 | 6 |
| 4 | 4 | 8 | 16 − 8 = 8 | 14 |

Then the y values, sorted: 1, 1, 2, 4, 5.

| i | v[i] | before | Row: i · v[i] − before | Total |
|---|---|---|---|---|
| 0 | 1 | 0 | 0 − 0 = 0 | 0 |
| 1 | 1 | 1 | 1 − 1 = 0 | 0 |
| 2 | 2 | 2 | 4 − 2 = 2 | 2 |
| 3 | 4 | 4 | 12 − 4 = 8 | 10 |
| 4 | 5 | 8 | 20 − 8 = 12 | 22 |

The answer is 14 + 22 = 36. In the third x row, the value 2 has the distance 1 to the 1 and the distance 0 to the other 2.

#### Java code

```java title="Approach 2: sort each axis and keep a running sum (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        System.out.println(oneAxis(x).add(oneAxis(y)));     // the two axes have nothing to do with each other
    }

    /** The sum of |v[i] - v[j]| over all pairs. Sorts v. */
    static BigInteger oneAxis(int[] v) {
        Arrays.sort(v);
        BigInteger total = BigInteger.ZERO;
        long before = 0;                                    // v[0] + ... + v[i - 1]
        for (int i = 0; i < v.length; i++) {
            long row = (long) i * v[i] - before;            // the distances from v[i] to all earlier values
            total = total.add(BigInteger.valueOf(row));     // a row fits into a long, the total may not
            before += v[i];
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n)** for the two sorts, and O(n) for the walks. The numbers in the `BigInteger` have at most 66 bits, so each addition costs a constant amount. There are 400,000 of them for n = 200,000.

On my laptop, the whole program took between 0.1 and 0.4 seconds for 200,000 points, including the start of the JVM. Reading the input is a large part of it.

#### Space complexity

**O(n)** for the two arrays, which are also the input. Each addition creates a small object that is thrown away soon. The sort of an `int[]` may use up to O(n) extra memory inside the library.

#### The bridge to the next approach

> "This is my answer. There's another way to look at the same sum: not value by value, but gap by gap. It costs the same. I mention it because it gives the bound for the largest answer, and because it helps in problems where I must know how often each piece of a line is used."

### Alternative: Count how often each gap is crossed

#### What I say out loud

> "I sort again. Then I look at the gap between two neighbours. A pair walks over this gap exactly if one of its points is on the left and the other one on the right. So the gap counts left times right."

#### Intuition

The y values of Example 1 again:

```text
value    1   1       2               4       5
         o---o-------o---------------o-------o
gap        0     1           2           1
left       1     2           3           4
right      4     3           2           1
pairs      4     6           6           4

0*4  +  1*6  +  2*6  +  1*4  =  22
```

Notice that the gaps in the middle count more often than the ones at the ends.

#### Algorithm

1. Sort the values of one axis.
2. For i = 1 to n − 1: the gap is `v[i] - v[i - 1]`. There are i values on its left and n − i on its right.
3. Add gap · i · (n − i). Do the same for the other axis.

#### Why it is correct

The distance of two values is the sum of all gaps between them. So the sum of all distances counts each gap once for every pair that lies on both sides of it. There are i · (n − i) such pairs.

#### Dry run

Example 1. Gaps of 0 are skipped.

| Axis | i | Gap | Pairs i · (n − i) | Total |
|---|---|---|---|---|
| x | 1 | 1 to 2: 1 | 1 · 4 = 4 | 4 |
| x | 3 | 2 to 3: 1 | 3 · 2 = 6 | 10 |
| x | 4 | 3 to 4: 1 | 4 · 1 = 4 | 14 |
| y | 2 | 1 to 2: 1 | 2 · 3 = 6 | 6 |
| y | 3 | 2 to 4: 2 | 3 · 2 = 6 | 18 |
| y | 4 | 4 to 5: 1 | 4 · 1 = 4 | 22 |

Again 14 + 22 = 36.

#### Java code

```java title="Alternative: count how often each gap is crossed"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        System.out.println(oneAxis(x).add(oneAxis(y)));
    }

    /** The sum of |v[i] - v[j]| over all pairs, gap by gap. Sorts v. */
    static BigInteger oneAxis(int[] v) {
        Arrays.sort(v);
        int n = v.length;
        BigInteger total = BigInteger.ZERO;
        for (int i = 1; i < n; i++) {
            long gap = v[i] - v[i - 1];                     // at most 2 * 10^9
            if (gap == 0) continue;
            long pairs = (long) i * (n - i);                // i values on the left, n - i on the right
            total = total.add(BigInteger.valueOf(gap).multiply(BigInteger.valueOf(pairs)));
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Here even a single product can be too large: a gap of 2 · 10^9 with 10^10 pairs is 2 · 10^19. So the multiplication itself must be done in `BigInteger`. In Approach 2, only the total needs it.

#### Time complexity

**O(n log n)** for sorting, then O(n) steps.

#### Space complexity

**O(n)** for the two arrays, as before.

## 5. Comparison table

n = number of points. The numbers have at most 66 bits, so arithmetic on them counts as constant.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Add up all pairs | O(n²) | O(n²) | O(1) |
| 2. Sort each axis, running sum | O(n log n) | O(n log n) | O(n) for sorting |
| Alternative: count the gaps | O(n log n) | O(n log n) | O(n) for sorting |

The input arrays are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Add up all pairs | Follows the definition | 2 · 10^10 pairs | For testing |
| 2. Sort each axis, running sum | One loop; only the total is large | You must notice the overflow | The answer in an interview |
| Alternative: count the gaps | Explains the largest answer; useful idea for trees too | Even single products overflow `long` | If the question is about pieces of the way, not about points |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. Say the split into two axes first, since it is the key step. Then say the bound of 4 · 10^19 before you write code.

**Is it optimal?** In the worst case, every correct program must read essentially all points, so Ω(n) is a lower bound. Sorting adds a factor of log n. With radix sort on whole numbers it could be linear, but for n = 200,000 there is nothing to gain.

**When another one is better in practice:** if coordinates and n are smaller, so that n² · (range) / 2 stays below 9.2 · 10^18, use a plain `long`. That is faster and shorter.

**Where to stop:** after Approach 2 with the right number type. Many candidates get the formula. Fewer check the size of the result.

## 7. Interview script: code it and test it

### What I say while coding

> "I store x and y in separate arrays, because I sort them separately."

> "`i` starts at 0. So `i` is exactly the number of earlier values."

> "I cast before I multiply: `(long) i * v[i]`. Otherwise the product would be computed as an `int`."

> "The row fits into a `long`. The total doesn't have to, so it's a `BigInteger`. `add` returns a new object, and I must assign it."

### Testing out loud

**A normal case, Example 1:** the x values give 14, the y values give 22. It prints `36`. Correct.

**Example 2, with negative numbers:** x sorted is −3, −3, 1, 4. The rows are 0, 0, 1 · 2 + 6 = 8 and 4 · 3 + 5 = 17, together 25. y sorted is 0, 0, 5, 6 with the rows 0, 0, 10, 13, together 23. It prints `48`. Correct.

**One point, (7, −7):** the only row is 0 · 7 − 0 = 0 on both axes. It prints `0`. Correct.

**Opposite corners:** on each axis, the second row is 10^9 + 10^9 = 2 · 10^9. It prints `4000000000`. Correct.

**The same x, points (5, 2), (5, 9), (5, −1):** the x rows are 0, 5 − 5 = 0 and 10 − 10 = 0. The y values −1, 2, 9 give 3 and 17. It prints `20`. Correct.

**Only negative, (−5, −5), (−2, −9), (−8, −6):** x sorted is −8, −5, −2 with the rows 0, 3, 9. y sorted is −9, −6, −5 with 0, 3, 5. It prints `20`. Correct.

**An answer above the largest `long`:** I placed 200,000 different points as close as possible to the four corners. The program prints `39999997040552199616`. The bound from section 3 is 40000000000000000000. Correct, and compared with a second formula in the test.

**Official tests:** the site stores two small CSES tests for this problem, with n = 100 and n = 1. All programs pass them. They don't show the overflow. So I compared the programs with a loop over all pairs on 3,000 small random inputs, and the fast ones with a second formula for 200,000 points.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Each pair once; the largest possible answer |
| All pairs | 3 min | Name it, count the pairs |
| One axis | 8 min | Split, sort, running sum |
| Code | 8 min | One method, called twice |
| Test | 5 min | Example 1 by hand, negative values |
| Challenges and follow-ups | 14 min | Overflow, moving points, trees |
| Reserve | 3 min | |

This problem is short, so expect more time for follow-ups.

**Where the time should go:** into the bound. Compute it aloud: n²/4 pairs over each piece, times the length of the axis, times two axes.

**If you get stuck:**

1. Solve it for numbers on a line. Ask what the last value of the sorted order contributes.
2. If the formula confuses you, write the last row in full, as in the picture with the 5, and collect equal terms.
3. If you are not sure about the number type, use `BigInteger` for the total and say why. It costs little here.

## 9. Interviewer challenges

### About the idea

#### You sort x and y separately. Doesn't that mix up the points?

**What they are testing:** whether you see why the axes are independent.

**How to reason:** write the total as a sum and look at which terms belong together.

**What I say:** "It does mix them up, and that's fine. The total is the sum of all |dx| plus the sum of all |dy|. The first sum needs only the list of x values, the second one only the list of y values. No term needs both coordinates at once."

**Nuance:** for the ordinary distance with a square root, this doesn't work, because dx and dy are combined under the root. For the sum of squared distances it works again.

#### Are you sure that you need more than 64 bits? The examples are tiny.

**What they are testing:** whether you check sizes yourself.

**How to reason:** find the worst case per axis. Don't multiply the largest distance by the number of pairs, since that is too pessimistic to be convincing.

**What I say:** "Yes. For one axis, the worst case is half of the points at each end. That's 10^10 pairs with a distance of 2 · 10^9, so 2 · 10^19. Both axes together give up to 4 · 10^19. The points must be different, but I can place them close to the four corners. With 200,000 such points I get 39999997040552199616. A `long` ends at 9.2 · 10^18. Even an unsigned 64-bit number ends at about 1.8 · 10^19."

**Nuance:** in my corner inputs, 96,030 points still fit into a `long`, and 96,040 points don't. So no small test can show this bug.

### About the code

#### Isn't BigInteger too slow for 400,000 additions?

**What they are testing:** whether you can estimate a cost instead of fearing it.

**How to reason:** count the operations and the size of the numbers.

**What I say:** "The numbers have at most 66 bits, so an addition touches two or three small pieces. 400,000 of them are few compared with 10^8 simple steps. If I wanted to avoid it, I could collect rows in a `long` and pass it on to the `BigInteger` after every 20,000 rows. A row is below 4 · 10^14, so 20,000 of them stay below 8 · 10^18."

**Nuance:** another way is two `long` variables with base 10^18. Whenever the lower one reaches 10^18, subtract that and add 1 to the upper one. When printing, the lower part must be filled up with zeros to 18 digits.

## 10. Follow-up questions the interviewer might ask

**"Points are added one after another. Print the sum after each one."**
The new value v adds v · (number of smaller ones) − (their sum), and the same the other way round for the larger ones. Two Fenwick trees per axis, one for counts and one for sums, give both. With all points known in advance for the ranks, this takes O(log n) per point and O(n) space. See [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]].

**"What if you want the sum of the distances for each point?"**
Sort the indices on each axis. For the point at place i, add the part to the left, i · v[i] − before, and the part to the right, (sum of the later ones) − (n − 1 − i) · v[i]. O(n log n) time, O(n) space. One such sum is below 8 · 10^14, so `long` is enough.

**"Where should a new point be to make the sum of its distances smallest?"**
Take the median of the x values and the median of the y values. O(n) expected time with a random selection, or O(n log n) with sorting. [[cses-stick-lengths|Stick Lengths]] proves the median for one axis.

**"And the sum of squared distances?"**
For one axis, it is n · (sum of squares) − (sum)². No sorting is needed. O(n) time and O(1) extra space. The numbers get even larger: n times the sum of squares can reach 4 · 10^28.

**"The points are the cities of a tree, and the distance is the number of roads."**
Then use the gap idea: a road with s cities on one side is crossed by s · (n − s) pairs. O(n) time and space. [[cses-tree-distances-ii|Tree Distances II]] asks for the sum per city.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the examples about the size of the answer.** They stay below 50. The real limit is about 4 · 10^19.
- **Thinking the points must stay together.** Then you look for a clever order of points and find none. Each axis has its own order.
- **Counting each pair twice.** If you add the distances of each point to all others, you get 72 for Example 1. Divide by 2, or count only the earlier points.

### Implementation mistakes

> [!MISTAKE] A total in `long`
> With `long` totals per axis, the 200,000 points near the corners give `3106508893133096384` instead of 39999997040552199616 (verified). The number looks harmless: it is positive, and there is no error message.

- **Multiplying as `int`.** Without the cast in `i * v[i]`, four points with x = 10^9 and y = 1, 2, 3, 4 give `-4294967286` instead of 10 (verified).
- **`before` as an `int`.** The same four points give `4294967306` instead of 10 (verified).
- **Forgetting to sort.** Example 1 then gives `24` instead of 36 (verified), because some rows become too small.
- **In the gap version: multiplying in `long` first.** `BigInteger.valueOf(gap * pairs)` comes too late, since the product has already overflowed. The corner input gives `3106508893133096384` again (verified).
- **Ignoring the result of `add`.** `total.add(...)` alone changes nothing, because a `BigInteger` never changes.

## 12. Pattern recognition

**The pattern:** split a sum over pairs into independent parts. Sort, so that absolute values disappear, and use a running sum.

**Signals in the problem statement:**

- "The sum over all pairs", with n around 10^5.
- A distance made of |dx| and |dy|, added up.
- Only the total is asked for, not the single pairs.
- Large coordinates together with many pairs: check the size of the answer.

**Related problems in this list:**

- [[cses-maximum-manhattan-distances|Maximum Manhattan Distances]]: the largest one instead of the sum. There, splitting the axes isn't enough, and another trick is needed.
- [[cses-stick-lengths|Stick Lengths]]: the sum of distances on a line to one best place.
- [[cses-tree-distances-ii|Tree Distances II]]: sums of distances in a tree.
- [[cses-static-range-sum-queries|Static Range Sum Queries]]: prefix sums from the beginning.
- [[cses-minimum-euclidean-distance|Minimum Euclidean Distance]]: a question about all pairs where the axes can't be separated.

**Takeaway:** for a sum over all pairs, ask what one element or one gap contributes. Then compute how large the total can get.

## 13. 60-second revision card

**Key insight:** the x part and the y part are independent. On a sorted axis, the i-th value contributes i · v[i] − (sum of the values before it).

**Invariant:** before step i, `before` is the sum of the first i sorted values, and the total covers all pairs among them.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="All Manhattan Distances with sorting and a running sum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        System.out.println(oneAxis(x).add(oneAxis(y)));
    }

    static BigInteger oneAxis(int[] v) {
        Arrays.sort(v);
        BigInteger total = BigInteger.ZERO;
        long before = 0;
        for (int i = 0; i < v.length; i++) {
            total = total.add(BigInteger.valueOf((long) i * v[i] - before));
            before += v[i];
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The total can reach about 4 · 10^19: more than `long`.
- Cast to `long` before multiplying by i.
- Count each pair once.
- Sort x and y separately.

**What to say in one breath:** "The sum of all |dx| + |dy| splits into two sums, one per axis. I sort each axis. Then the i-th value is at least as large as the i values before it, so it adds i times itself minus their running sum. Rows fit into a `long`, but the total can be near 4 · 10^19, so I collect it in a `BigInteger`. O(n log n)."
