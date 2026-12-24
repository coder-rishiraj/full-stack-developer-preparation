---
problemId: cses-nearest-campsites-i
title: Nearest Campsites I
source: cses
sourceUrl: https://cses.fi/problemset/task/3306
difficulty: hard
patterns: [additional, geometry, sweep-line, fenwick-tree, coordinate-reflection]
relatedLessons: [a12-fenwick, a2-sorting-based, a3-lower-upper-bounds, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A campground is a grid of squares. Some squares hold a **reserved** campsite, some hold a **free** one. The distance between two squares (x₁, y₁) and (x₂, y₂) is |x₁ − x₂| + |y₁ − y₂|. Every free campsite has a nearest reserved campsite. Find the free campsite for which this nearest distance is largest, and print that distance.

**Example 1** (the CSES example)

```text
  7  .  .  .  R  .  .  .        R = reserved, F = free
  6  .  R  .  .  .  .  .
  5  .  .  .  .  .  .  F        reserved: (1,1) (5,2) (2,6) (4,7)
  4  .  .  .  .  .  .  .        free:     (1,3) (7,5)
  3  F  .  .  .  .  .  .
  2  .  .  .  .  R  .  .
  1  R  .  .  .  .  .  .
  y  1  2  3  4  5  6  7  x
```

- Input: `4 2`, then the reserved ones `1 1`, `5 2`, `2 6`, `4 7`, then the free ones `1 3`, `7 5`
- Output: `5`
- Why: (1, 3) has a reserved neighbour at distance 2. For (7, 5), the nearest ones are (5, 2) and (4, 7), both at distance 5. The larger of 2 and 5 is 5.

**Example 2** (an extra example)

- Input: `1 4`, then the reserved one `5 5`, then the free ones `3 4`, `6 7`, `4 9`, `8 3`
- Output: `5`
- Why: the distances to (5, 5) are 3, 3, 5 and 5.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^5, where n is the number of reserved campsites and m the number of free ones.
- 1 ≤ x, y ≤ 10^6.
- Each square holds at most one campsite.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow solution is short. The hard part is the absolute values: they hide which parts of the distance belong to which campsite.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = m = 100,000.
3. Look at one free campsite. Assume that all reserved ones lie to its lower left. Which one is the nearest?
4. Then think about how to get rid of the assumption.
5. Test with both examples, and with campsites that share the same x or the same y.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If the reserved campsite (a, b) is to the lower left of the free one (x, y), the distance is (x + y) − (a + b). There is no absolute value left. What do you want to know about the reserved campsites?

> [!HINT] Hint 2: the kind of tool you need
> You want the largest a + b among all reserved campsites with a ≤ x and b ≤ y. Handle all campsites in the order of x. Then the condition a ≤ x is always true for those you have already seen. For b ≤ y, use a Fenwick tree over y that stores maxima instead of sums.

> [!HINT] Hint 3: almost the whole plan
> Do four rounds. In each round, sort all campsites by x, reserved ones before free ones if x is equal. For a reserved one, put a + b into the tree at place b. For a free one, ask for the maximum of the places 1 to y and compute x + y minus that. Between the rounds, mirror the x axis or the y axis, so that each of the four corners is once the lower left. Each free campsite keeps its smallest result. The answer is the largest of these.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give 5
- [ ] A reserved campsite in the same column or row is found
- [ ] The corners (1, 1) and (10^6, 10^6) give 1999998
- [ ] I know what my program does if a corner has no reserved campsite
- [ ] I take a minimum for each free campsite and then one maximum

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each free campsite I look for the nearest reserved one. And from these distances I print the largest?

**Interviewer:** Yes. It's the free campsite that is the most private.

**Me:** So first a minimum, then a maximum. Let me do Example 1 by hand.

```text
free     to (1,1)  to (5,2)  to (2,6)  to (4,7)     nearest
(1,3)       2         5         4         7            2
(7,5)      10         5         6         5            5

answer: max(2, 5) = 5
```

**Me:** Do I walk around occupied squares, or is it only the formula?

**Interviewer:** Only the formula. Nothing blocks the way.

**Me:** Then I could think of a wave that starts at all reserved campsites at once and floods the grid. But the grid has 10^6 times 10^6 squares, so that's 10^12. No.

**Interviewer:** Right. The number of campsites is much smaller than the grid.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^5 | n · m = 10^10 pairs are too many. I need about log n steps per campsite. |
| 1 ≤ x, y ≤ 10^6 | An array with one place per coordinate is fine. A grid with 10^12 squares isn't. |
| n ≥ 1 | Every free campsite has a nearest reserved one. |
| Each square holds at most one campsite | The nearest distance is at least 1. |
| Time limit 1 s | Up to 400,002 numbers, so I read them with a fast reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The distance is the formula, nothing blocks the way | It's a question about coordinates, not about paths. |
| All campsites are known at the start | I may handle them in any order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Campsites may share a column or a row | Then "to the left" and "to the right" are both true, and I must not lose this case. |
| I print only the distance | I don't have to remember which campsite gave it. |

### Edge cases I will keep in mind

- One reserved and one free campsite next to each other.
- Opposite corners of the grid, for both diagonals.
- All campsites in one column.
- All campsites in one row.
- One reserved campsite with free ones in all four directions.

The largest possible distance is 2 · (10^6 − 1) = 1,999,998, so `int` is enough.

## 4. Think out loud: from first idea to best solution

> "Comparing everything with everything is too slow. Sorting by x lets me stop early, but there is a bad case. The real problem is the absolute value. If I know the direction of the partner, the distance splits into my part and their part. Then I need only the best 'their part', and a data structure can keep it."

### Approach 1: Compare each free campsite with all reserved ones (too slow)

#### What I say out loud

> "For each free campsite, I go through all reserved ones and keep the smallest distance. Then I take the largest of these results."

#### Intuition

This follows the text of the problem.

#### Algorithm

1. Read the reserved campsites.
2. For each free one, compute all n distances and keep the smallest.
3. Print the largest of these m values.

#### Why it is correct

For each free campsite, every reserved one is checked, so the minimum is right. The answer is defined as the maximum of these minima.

#### Dry run

Example 1.

| Free | Distances in input order | Nearest | Answer so far |
|---|---|---|---|
| (1,3) | 2, 5, 4, 7 | 2 | 2 |
| (7,5) | 10, 5, 6, 5 | 5 | 5 |

#### Java code

```java title="Approach 1: compare with all reserved campsites (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] x = new int[n], y = new int[n];               // the reserved campsites
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        int answer = 0;
        for (int k = 0; k < m; k++) answer = Math.max(answer, nearest(x, y, read(in), read(in)));
        System.out.println(answer);
    }

    /** The distance from the free campsite (fx, fy) to the nearest reserved one. */
    static int nearest(int[] x, int[] y, int fx, int fy) {
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < x.length; i++) best = Math.min(best, Math.abs(x[i] - fx) + Math.abs(y[i] - fy));
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m).** For the largest input that is 10^10 distances, about 100 seconds by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(n)** for the reserved campsites. The free ones are not stored.

#### The bridge to the next approach

> "Most reserved campsites are far away. If one differs by 1,000 in x and I already know a distance of 5, I don't have to look at it. So I sort by x and start with the nearest x. There is a second saving that is special for this problem: I want only the largest result. If a free campsite has a partner that is as near as my current answer, it can't raise the answer, and I can drop it at once."

### Approach 2: Look outwards from the free campsite and stop early (too slow in the worst case)

#### What I say out loud

> "The reserved campsites are sorted by x. For a free one, I start at its x and go to both sides, always to the side with the smaller gap. I stop when the gap in x alone is too large, or when the campsite can't improve the answer anymore."

#### Intuition

```text
reserved, by x:     (1,1)      (2,6)      (4,7)      (5,2)
gap to (7,5):         6          5          3          2
                                            ^          ^
                                          second     first

(5,2): distance 5.  (4,7): distance 5.  Next gap is 5, not below 5: stop.
```

Notice that (2, 6) and (1, 1) are never looked at.

#### Algorithm

1. Sort the reserved campsites by x.
2. For each free one, find the place where its x would be inserted, by [[a3-lower-upper-bounds|binary search]].
3. Move outwards with two indices. In each step take the side with the smaller gap in x.
4. Stop if this gap is at least the best distance, or if the best distance is at most the current answer.

#### Why it is correct

The distance is at least the gap in x. The gaps grow while the indices move outwards. So after the first stop, nobody that is left can be nearer.

After the second stop, the true nearest distance is at most `best`, which is at most the current answer. So this free campsite doesn't change the maximum. The method then returns a value that may be larger than the true distance, but never larger than the answer.

#### Dry run

Example 1. "Enough" is the answer so far.

| Free | Enough | Looks at | Gap in x | Distance | Best |
|---|---|---|---|---|---|
| (1,3) | 0 | (1,1) | 0 | 2 | 2 |
| (1,3) | 0 | (2,6) | 1 | 4 | 2 |
| (7,5) | 2 | (5,2) | 2 | 5 | 5 |
| (7,5) | 2 | (4,7) | 3 | 5 | 5 |

For (1, 3), the next gap is 3, which is at least 2. For (7, 5), the next gap is 5. The results are 2 and 5, so the answer is 5.

#### Java code

```java title="Approach 2: look outwards and stop early (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[] site = new long[n];                          // x in the upper half, y in the lower half
        for (int i = 0; i < n; i++) site[i] = (long) read(in) << 32 | read(in);
        Arrays.sort(site);
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = (int) (site[i] >> 32);
            y[i] = (int) site[i];
        }
        int answer = 0;
        for (int k = 0; k < m; k++) {
            int fx = read(in), fy = read(in);
            int start = Arrays.binarySearch(site, (long) fx << 32);     // y = 0 does not occur, so it is not found
            answer = Math.max(answer, lookOutwards(x, y, fx, fy, -start - 1, answer));
        }
        System.out.println(answer);
    }

    /** The distance to the nearest reserved campsite, or some value up to enough if there is one that near. */
    static int lookOutwards(int[] x, int[] y, int fx, int fy, int start, int enough) {
        int best = Integer.MAX_VALUE;
        int left = start - 1, right = start;                // the next reserved campsite on each side
        while (best > enough) {
            int gapLeft = left >= 0 ? fx - x[left] : Integer.MAX_VALUE;
            int gapRight = right < x.length ? x[right] - fx : Integer.MAX_VALUE;
            if (Math.min(gapLeft, gapRight) >= best) break; // all others are too far away in x alone
            int i = gapLeft <= gapRight ? left-- : right++;
            best = Math.min(best, Math.abs(x[i] - fx) + Math.abs(y[i] - fy));
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + n · m)** in the worst case. For random campsites it is quick: with n = m = 100,000 I counted 6,543,067 looks, about 65 per free campsite.

But there is an input on which neither stop helps. Put the reserved campsites on a falling line, far to the right, so that each one further to the right is one step nearer. And give the free ones in an order in which their distances grow. For n = m = 1,000 I counted 1,000,000 looks, and for 10,000 it was 100,000,000. That is exactly n · m, so 10^10 for the largest input.

#### Space complexity

**O(n)** for the sorted campsites.

#### The bridge to the next approach

> "In the bad case, all reserved ones are to the upper right of all the free ones, and I search again and again for the same best partner. For a fixed direction, the distance is a sum of two parts: one part belongs to the free campsite, the other one to the reserved one. So the best partner doesn't depend on my exact position, only on who lies in that direction. That's what I should store."

### Approach 3: Four directions, a sweep and a Fenwick tree of maxima (recommended)

#### What I say out loud

> "I look at one direction at a time, first the lower left. There the distance is x + y of the free campsite minus x + y of the reserved one. So I want the largest x + y among the reserved ones that are to the lower left. I handle all campsites from left to right, so x is no longer a question. For y, I ask a Fenwick tree for the maximum over the places 1 to y. The other three directions are the same task after mirroring the grid."

#### Intuition

**Step 1: one direction.** Suppose that the reserved campsite (a, b) has a ≤ x and b ≤ y. Then both differences are known to be non-negative:

```text
distance = (x - a) + (y - b) = (x + y) - (a + b)
                                own part  partner's score
```

The own part is fixed. So the nearest partner in this direction is the one with the **largest score a + b**.

**Step 2: the sweep.** Two conditions are left, a ≤ x and b ≤ y. I imagine a vertical line that moves from left to right, and I handle a campsite when the line reaches it. This is called a **sweep**. When a free campsite is reached, all reserved ones with a ≤ x have been seen, and no others. So the first condition is done by the order.

**Step 3: the tree.** For the second condition, I think of an array over y. At place b it holds the largest score seen so far. I need the maximum of the places 1 to y, and the entries change all the time. A [[a12-fenwick|Fenwick tree]] does both in about 20 steps. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains it from the beginning. The short version: cell p covers the last `p & -p` places up to p. A question at y visits y, then jumps to the left over the covered block, and so on. A change at b visits b, then the next larger block that contains it, and so on. Here a cell holds the largest value of its block instead of the sum.

This is the tree in Example 1 after all four reserved campsites were seen:

```text
place y        1     2     3     4     5     6     7
score at y     2     7     -     -     -     8    11

cell 1        [2]
cell 2        [----7]
cell 3                    [-]
cell 4        [----------------7]
cell 5                                [-]
cell 6                                [----8]
cell 7                                          [11]
```

For the free campsite (7, 5), I ask for the places 1 to 5: cell 5 is empty, and cell 4 says 7. So the distance is 12 − 7 = 5, from (5, 2). The larger scores 8 and 11 belong to campsites that are above, and the question doesn't touch them.

For sums, a range is the difference of two prefixes. With maxima, that doesn't work. Here it isn't needed, because the question always starts at place 1. It also helps that the entries only grow.

**Step 4: the other directions.** If I mirror the x axis, then what was to the lower right is now to the lower left. So I run the same method four times and mirror one axis between the runs:

```mermaid title="Four runs of the same sweep, one mirrored axis between them"
flowchart LR
    A["run 1: finds partners to the lower left"] -->|mirror x| B["run 2: lower right"]
    B -->|mirror y| C["run 3: upper right"]
    C -->|mirror x| D["run 4: upper left"]
```

Notice that one mirror step is enough each time. The directions are named as in the original grid.

#### Algorithm

1. Read all campsites. The reserved ones have the numbers 0 to n − 1, the free ones follow. Let `side` be the largest coordinate.
2. Set `dist` to a large number `FAR` for all.
3. Repeat four times: do the sweep. Then replace x by `side + 1 - x` after the runs 1 and 3, and y by `side + 1 - y` after the runs 2 and 4.
4. The sweep: sort all campsites by x. For equal x, the reserved ones come first. Start with an empty tree, filled with −`FAR`.
   - Reserved: put x + y into the tree at place y.
   - Free: ask for the maximum of the places 1 to y. Improve `dist` with x + y minus this maximum.
5. Print the largest `dist` of the free campsites.

#### Why it is correct

**One run.** When a free campsite (x, y) is handled, the tree contains exactly the reserved ones with a ≤ x: those with a smaller x came earlier, and so did those with the same x. The question covers the places 1 to y, so it finds the largest a + b with a ≤ x and b ≤ y. For these, (x + y) − (a + b) is the true distance, and the largest score gives the smallest distance. So the run finds the nearest reserved campsite of the lower left quarter, including its borders.

**All four runs.** Mirroring an axis changes no distance, since |x₁ − x₂| stays the same. Each reserved campsite is in at least one of the four quarters around the free one. If it shares x or y, it is in two of them, and then it is counted twice, which doesn't matter for a minimum. So `dist` ends with the smallest distance over all reserved campsites.

**An empty quarter.** Then the maximum is −10,000,000, and x + y minus this is more than 10,000,000. No real distance is that large, so the minimum ignores it. As n ≥ 1, at least one quarter is not empty.

**The 30-second version to say to the interviewer:**

> "For partners to the lower left, the distance is my x + y minus theirs. So I want the largest x + y among those with smaller or equal x and y. I sweep by x, so the x condition holds by itself. A Fenwick tree over y gives the prefix maximum. For the other three directions I mirror the grid and run the same code. Each free campsite keeps its minimum, and the answer is the maximum of them. That's O((n + m) log) in total."

#### Dry run

Example 1, `side` = 7. R means reserved and F free. A dash means that nothing was found.

**Run 1, the original grid:**

| Campsite | x + y | What happens | dist of (1,3), (7,5) |
|---|---|---|---|
| R (1,1) | 2 | score 2 at place 1 | –, – |
| F (1,3) | 4 | places 1 to 3: 2, so 4 − 2 = 2 | 2, – |
| R (2,6) | 8 | score 8 at place 6 | 2, – |
| R (4,7) | 11 | score 11 at place 7 | 2, – |
| R (5,2) | 7 | score 7 at place 2 | 2, – |
| F (7,5) | 12 | places 1 to 5: 7, so 12 − 7 = 5 | 2, 5 |

**Run 2, x mirrored** (x becomes 8 − x). The free campsites are now (7, 3) and (1, 5):

| Campsite | x + y | What happens | dist |
|---|---|---|---|
| F (1,5) | 6 | nothing in the tree yet | 2, 5 |
| R (3,2) | 5 | score 5 at place 2 | 2, 5 |
| R (4,7) | 11 | score 11 at place 7 | 2, 5 |
| R (6,6) | 12 | score 12 at place 6 | 2, 5 |
| R (7,1) | 8 | score 8 at place 1 | 2, 5 |
| F (7,3) | 10 | places 1 to 3: 8, so 10 − 8 = 2 | 2, 5 |

**Runs 3 and 4, only the free campsites:**

| Run | Campsite now | Originally | Largest score | Result |
|---|---|---|---|---|
| 3 | F (1,3) | (7,5) | nothing | no change |
| 3 | F (7,5) | (1,3) | 8, from (2,6) | 12 − 8 = 4, no change |
| 4 | F (1,5) | (1,3) | nothing | no change |
| 4 | F (7,3) | (7,5) | 5, from (4,7) | 10 − 5 = 5, no change |

The answer is max(2, 5) = 5. The free campsite (1, 3) found (1, 1) in run 1 and again in run 2, because both have x = 1.

#### Java code

```java title="Approach 3: four directions, sweep and Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 10_000_000;                      // more than any real distance

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] x = new int[n + m], y = new int[n + m];       // first the n reserved campsites, then the m free ones
        int side = 0;                                       // the largest coordinate
        for (int i = 0; i < n + m; i++) {
            x[i] = read(in);
            y[i] = read(in);
            side = Math.max(side, Math.max(x[i], y[i]));
        }
        int[] dist = new int[n + m];                        // for the free ones: nearest reserved one so far
        Arrays.fill(dist, FAR);
        for (int pass = 0; pass < 4; pass++) {
            sweep(x, y, n, side, dist);
            mirror(pass % 2 == 0 ? x : y, side);            // the next pass sees another corner as "lower left"
        }
        int answer = 0;
        for (int i = n; i < n + m; i++) answer = Math.max(answer, dist[i]);
        System.out.println(answer);
    }

    /** Improves dist with the reserved campsites that are not to the right of and not above the free one. */
    static void sweep(int[] x, int[] y, int n, int side, int[] dist) {
        long[] order = new long[x.length];                  // sorted by x; for equal x the reserved ones first
        for (int i = 0; i < x.length; i++) order[i] = (2L * x[i] + (i < n ? 0 : 1)) << 32 | i;
        Arrays.sort(order);
        int[] tree = new int[side + 1];                     // Fenwick tree over y: the largest x + y of a block
        Arrays.fill(tree, -FAR);
        for (long o : order) {
            int i = (int) o, sum = x[i] + y[i];
            if (i < n) {
                for (int p = y[i]; p <= side; p += p & -p) tree[p] = Math.max(tree[p], sum);
            } else {
                int largest = -FAR;
                for (int p = y[i]; p > 0; p -= p & -p) largest = Math.max(largest, tree[p]);
                dist[i] = Math.min(dist[i], sum - largest);
            }
        }
    }

    /** Turns the axis around: 1 becomes side, side becomes 1. */
    static void mirror(int[] v, int side) {
        for (int i = 0; i < v.length; i++) v[i] = side + 1 - v[i];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The sort key holds 2x for a reserved campsite and 2x + 1 for a free one in the upper half, and the number of the campsite in the lower half. So one plain sort of a `long[]` gives the right order, including the ties.

#### Time complexity

**O((n + m) · (log(n + m) + log S))**, where S is the largest coordinate. Each of the four runs sorts n + m keys and does one tree operation per campsite, with at most 20 steps for S = 10^6. Filling a new tree costs O(S) per run.

For 100,000 random campsites of each kind, I counted 7,991,404 steps in the trees. On my laptop the program took about 0.2 seconds for this input, including the start of the JVM. It was not slower on the inputs that are bad for Approach 2.

#### Space complexity

**O(n + m + S)**: the coordinates, the sort keys and one tree with up to 10^6 + 1 `int` values, about 4 MB. Each run creates a new tree and new keys, and the old ones can be collected.

## 5. Comparison table

n = reserved campsites, m = free campsites, S = largest coordinate, N = n + m.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare with all | O(n · m) | O(n · m) | O(1) |
| 2. Look outwards, stop early | O(n log n + m log n + looks); few looks for evenly spread campsites | O(n log n + n · m) | O(n) |
| 3. Four directions, sweep, Fenwick tree | O(N · (log N + log S) + S) | O(N · (log N + log S) + S) | O(N + S) |

The coordinates of the input are not counted. "Expected" means evenly spread campsites here, and that is not promised.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare with all | Two loops | 10^10 distances | For testing, or for small inputs |
| 2. Look outwards, stop early | Fast on random data; uses that only the maximum is asked | An unlucky input makes it quadratic | If the data is known to be spread out |
| 3. Four directions, sweep, Fenwick tree | Safe for every input; one method used four times | Needs the idea with the quarters | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Begin with one direction and an assumption: "Suppose all partners are to the lower left." It is easier to explain one quarter first and mirroring second.

**Is it optimal?** Reading the input is Ω(n + m) in the worst case. The solution adds a logarithm for sorting and for the tree. I don't know a simpler method without it, and for this size there is nothing to gain.

**When another one is better in practice:** if coordinates were up to 1,000, I'd flood the grid from all reserved campsites at once, a [[a8-multi-source-bfs|breadth-first search with many starts]]. That takes one step per square and needs no geometry.

**Where to stop:** after Approach 3. Four sorts instead of one is a waste that you may mention. [[cses-nearest-campsites-ii|Nearest Campsites II]] shows a version with one sort.

## 7. Interview script: code it and test it

### What I say while coding

> "I write one method for the lower left quarter and call it four times. I don't write four versions with different signs, because that's where I'd make mistakes."

> "For the same x, the reserved campsites come first. Otherwise a partner in the same column would be missed."

> "An empty quarter gives −10 million. I don't take `Integer.MIN_VALUE`, since subtracting it would overflow."

> "`side` is the largest coordinate. The mirror is `side + 1 - v`, so 1 becomes `side`. All values stay at least 1, and the Fenwick tree needs that."

> "At the end it's a maximum over the free campsites only. The reserved ones still hold `FAR`."

### Testing out loud

**A normal case, Example 1:** run 1 gives 2 and 5, and the other runs find nothing better. It prints `5`. Correct.

**Neighbours, reserved (3, 3) and free (3, 4):** `side` is 4. Run 1 asks for the places 1 to 4 and finds 6, so 7 − 6 = 1. It prints `1`. Correct.

**Opposite corners, reserved (1, 1), free (10^6, 10^6):** run 1 gives 2,000,000 − 2 = 1,999,998. The other runs find nothing. It prints `1999998`. Correct.

**The other diagonal, reserved (1, 10^6), free (10^6, 1):** the runs 1 to 3 find nothing, and `dist` stays 10,000,000. In run 4, the free one is at (10^6, 10^6) and the reserved one at (1, 1). It prints `1999998`. Correct.

**One column, reserved (4, 2), (4, 9), free (4, 5), (4, 1), (4, 10):** run 1 gives 3 for the first and 1 for the last. The second one has nobody below. Run 3 has y mirrored and gives 1 for it. The results are 3, 1, 1. It prints `3`. Correct.

**One row, reserved (2, 6), (9, 6), free (5, 6), (1, 6):** run 1 gives 11 − 8 = 3 for the first. The second one gets 1 in run 2. It prints `3`. Correct.

**All four directions, Example 2:** run 1 gives 3 for (6, 7). Run 2 gives 5 for (4, 9). Run 3 gives 3 for (3, 4). Run 4 gives 5 for (8, 3). Each run finds exactly one. It prints `5`. Correct.

**Official tests:** all programs on this page pass the 6 CSES tests stored with this site. The largest has 100 campsites of each kind. I also compared the programs with all pairs on 1,500 small random inputs. Approach 3 ran on inputs with about 100,000 campsites of each kind: random, a full grid, and three inputs built against early stops.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Minimum first, then maximum; the grid is too large to flood |
| Slow ways | 5 min | All pairs; sorting by x and its bad case |
| One quarter | 8 min | Score a + b, the largest one wins |
| Sweep and tree | 7 min | x by order, y by prefix maximum |
| Mirroring | 3 min | Four runs, order of the mirror steps |
| Code | 11 min | `sweep`, `mirror`, the sort key |
| Test | 4 min | Same column, an empty quarter |
| Challenges and follow-ups | 3 min | Ties, start value |
| Reserve | 1 min | |

**Where the time should go:** into the single quarter. If you can explain why the largest score wins, the rest is technique.

**If you get stuck:**

1. Assume that all reserved campsites are to the lower left. Solve only that.
2. If the Fenwick tree with maxima feels unsafe, use a segment tree. It answers the same question with more code.
3. If mirroring confuses you, draw one reserved and one free campsite and mirror them by hand. Check that their distance stays the same.

## 9. Interviewer challenges

### About the idea

#### Why do you need the condition b ≤ y? Couldn't you take the largest score of all campsites to the left?

**What they are testing:** whether you know when the formula without absolute values is true.

**How to reason:** see what the formula gives if the partner is above.

**What I say:** "If the partner is above, then y − b is negative, and the formula gives a value that is smaller than the real distance. Look at Example 1 and the free campsite (7, 5). The reserved one (4, 7) has the score 11. The formula says 12 − 11 = 1, but the distance is 5. A value that is too small would win the minimum. So for a nearest partner, I need the exact quarter."

**Nuance:** for the farthest partner it's different. There, wrong signs give values that are too small, and a maximum ignores them. That's why [[cses-maximum-manhattan-distances|Maximum Manhattan Distances]] needs no tree at all.

#### Can a Fenwick tree really handle maxima? A maximum can't be undone.

**What they are testing:** whether you know the limits of the structure.

**How to reason:** list what is needed. Changes: raise a value. Questions: from place 1 to y.

**What I say:** "In general it can't, but here both conditions are right. Every question starts at place 1, so I never subtract. And I only add campsites during a sweep, so values never go down. If I had to remove one, a cell couldn't tell me the second-largest value of its block. Then I'd take a segment tree."

**Nuance:** between two runs, everything must be removed. I do that by starting with a new tree.

### About the details

#### What happens with campsites in the same column?

**What they are testing:** care with ties.

**How to reason:** follow one pair with equal x through all four runs.

**What I say:** "If a reserved and a free one share x, they also share it after mirroring. So in every run they are tied. If the free one came first, it would miss its partner in all four runs. That's why the reserved ones come first, by the last bit of the upper half of the sort key."

**Nuance:** the examples don't show this mistake. I tried it: Example 1 still gives 5. For one reserved campsite (3, 3) and one free (3, 4), the program prints `10000000`.

## 10. Follow-up questions the interviewer might ask

**"Print the distance for each free campsite."**
`dist` already holds them. The order of the output needs some care. [[cses-nearest-campsites-ii|Nearest Campsites II]] is that problem. Same time and space.

**"What if coordinates go up to 10^9?"**
Replace each y by its rank among all y values. The tree then has at most n + m places. The scores still use the real coordinates. O((n + m) log(n + m)) time and O(n + m) space.

**"Could you solve it with a guess for the answer?"**
Yes, with [[a3-binary-search-on-answer|binary search on the answer]]. For a distance D, ask if every free campsite has a reserved one within D. With u = x + y and v = x − y, this asks for a point in a square. A sweep over u with a sorted structure over v checks this in O((n + m) log(n + m)). About 21 checks are needed, so it's slower than the four runs. O(n + m) space.

**"What if there are obstacles?"**
Then the formula no longer gives the distance. On a grid of limited size, start a breadth-first search from all reserved campsites at once. O(number of squares) time and space. [[nc-walls-and-gates|Walls and Gates]] is like this.

**"Reserved campsites are added while you answer questions."**
Without knowing the future, the sweep isn't possible. If all events are known in advance, split them by time (divide and conquer over the events) and run the sweep inside. O(N log² N) time for N events, O(N + S) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Mixing up minimum and maximum.** The nearest is a minimum, the final answer a maximum. With a minimum at the end, Example 1 gives `2` (verified).
- **Checking only two directions.** With only the first two runs, partners above are missed. Reserved (4, 2), (4, 9) with free (4, 5), (4, 1), (4, 10) gives `10000000` instead of 3 (verified). Example 1 still gives 5.
- **Leaving out the condition on y.** The formula then gives values that are too small. See the first challenge.
- **Taking the reserved campsite with the nearest x.** If Approach 2 stops after its first look, the same column example gives `8` instead of 3 (verified).

### Implementation mistakes

> [!MISTAKE] Free campsites before reserved ones at the same x
> With the opposite order in the sort key, one reserved campsite (3, 3) and one free (3, 4) give `10000000` instead of 1 (verified). Example 1 doesn't show it.

- **Starting the tree with 0.** Then an empty quarter looks like a reserved campsite at (0, 0). Example 1 gives `4` instead of 5 (verified).
- **Starting with `Integer.MIN_VALUE`.** Subtracting it overflows to a negative distance, and Example 1 gives `0` (verified).
- **Mirroring with `side - v`.** The largest coordinate becomes 0. A change at place 0 of a Fenwick tree never ends, since `0 & -0` is 0. My program had to be stopped for Example 1 (verified).
- **Keeping the old tree.** Each run needs an empty tree, because the scores of the earlier run belong to other coordinates.

## 12. Pattern recognition

**The pattern:** split a distance with absolute values into directions. In each direction, a partner has a score of its own. Handle one condition by the order of a sweep and the other one by a structure for prefix maxima.

**Signals in the problem statement:**

- "Nearest" together with |dx| + |dy|.
- Two groups of points, and all are known at the start.
- Conditions of the form "a ≤ x and b ≤ y" with a largest or smallest value.
- Huge coordinates but only about 10^5 points.

**Related problems in this list:**

- [[cses-nearest-campsites-ii|Nearest Campsites II]]: an answer for each free campsite, with one sort and two sweeps.
- [[cses-maximum-manhattan-distances|Maximum Manhattan Distances]]: the farthest pair, where four numbers are enough.
- [[cses-pizzeria-queries|Pizzeria Queries]]: the same split for one dimension, with prices that change.
- [[cses-nested-ranges-count|Nested Ranges Count]]: two conditions, one by sorting and one by a Fenwick tree.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree from the beginning.
- [[nc-walls-and-gates|Walls and Gates]]: nearest distances on a small grid with walls.

**Takeaway:** first assume one direction. Then the absolute values disappear, and mirroring gives you the other directions for free.

## 13. 60-second revision card

**Key insight:** for partners to the lower left, the distance is (x + y) − (a + b). So the largest a + b wins. Mirror the grid for the other three directions.

**Invariant:** during a sweep, the tree holds, for each prefix of y, the largest a + b of all reserved campsites with a ≤ the current x.

**Complexity:** O((n + m) · (log(n + m) + log S) + S) time, O(n + m + S) space, with S = 10^6.

**Code skeleton:**

```java title="Nearest Campsites I with four sweeps"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 10_000_000;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), all = n + read(in), side = 0;
        int[][] c = new int[2][all];                        // c[0] = x, c[1] = y; reserved ones first
        for (int i = 0; i < all; i++) {
            c[0][i] = read(in);
            c[1][i] = read(in);
            side = Math.max(side, Math.max(c[0][i], c[1][i]));
        }
        int[] dist = new int[all];
        Arrays.fill(dist, FAR);
        for (int pass = 0; pass < 4; pass++) {
            long[] order = new long[all];
            for (int i = 0; i < all; i++) order[i] = (2L * c[0][i] + (i < n ? 0 : 1)) << 32 | i;
            Arrays.sort(order);
            int[] tree = new int[side + 1];
            Arrays.fill(tree, -FAR);
            for (long o : order) {
                int i = (int) o, y = c[1][i], sum = c[0][i] + y, largest = -FAR;
                if (i < n) for (int p = y; p <= side; p += p & -p) tree[p] = Math.max(tree[p], sum);
                else {
                    for (int p = y; p > 0; p -= p & -p) largest = Math.max(largest, tree[p]);
                    dist[i] = Math.min(dist[i], sum - largest);
                }
            }
            int[] v = c[pass % 2];                          // mirror x, y, x, y
            for (int i = 0; i < all; i++) v[i] = side + 1 - v[i];
        }
        int answer = 0;
        for (int i = n; i < all; i++) answer = Math.max(answer, dist[i]);
        System.out.println(answer);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Reserved before free at the same x.
- The start value must be far below all scores, but must not overflow.
- Mirror with `side + 1 - v`.
- A new tree for each run; minimum per campsite, maximum at the end.

**What to say in one breath:** "Take only partners to the lower left. Then the distance is my x + y minus theirs, so I want the largest x + y in that quarter. I sweep by x and ask a Fenwick tree over y for a prefix maximum. I mirror x, then y, then x, and run the same sweep each time. Each free campsite keeps its minimum. The answer is the largest one."
