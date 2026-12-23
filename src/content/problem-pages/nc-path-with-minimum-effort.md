---
problemId: nc-path-with-minimum-effort
title: Path with Minimum Effort
source: neetcode
sourceUrl: https://leetcode.com/problems/path-with-minimum-effort/
difficulty: medium
patterns: [advanced-graphs, shortest-path, binary-search-on-answer, union-find, heap]
relatedLessons: [a8-dijkstra, a3-binary-search-on-answer, a8-union-find, a7-priority-queues]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a table `heights`. Each number is the height of a piece of land. You start in the top left cell and want to walk to the bottom right cell. In each step you go up, down, left or right to a neighbouring cell.

A step is hard if the two heights are very different, no matter whether you go up or down. The **effort** of a route is its hardest step: the largest difference between two neighbouring cells of the route. Return the smallest effort that is possible.

**Example 1**

- Input: `heights = [[1, 2, 2], [3, 8, 2], [5, 3, 5]]`
- Output: `2`
- Why: the route 1, 3, 5, 3, 5 has only steps of size 2. The route 1, 2, 2, 2, 5 begins with easier steps, but its last one has size 3.

**Example 2**

- Input: `heights = [[1, 2, 1, 1, 1], [1, 2, 1, 2, 1], [1, 2, 1, 2, 1], [1, 2, 1, 2, 1], [1, 1, 1, 2, 1]]`
- Output: `0`
- Why: there is a route over cells of height 1 only. It is long, and a part of it goes up. The length does not matter.

**Example 3** (an extra example)

- Input: `heights = [[5, 10, 1], [2, 12, 1], [8, 8, 1]]`
- Output: `7`
- Why: the route 5, 2, 8, 8, 1 has the steps 3, 6, 0 and 7. All other routes contain a step of size 7 or more, too.

**What the problem statement guarantees**

- There are between 1 and 100 rows, and between 1 and 100 columns.
- Every height is between 1 and 1,000,000.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are several good solutions, and they come from very different ideas. Find one of them alone, and the others will be much more interesting.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 3, and write the difference on each border between two cells. There are twelve borders.
3. Find the best route by hand. What did you do to be sure that there is no better one?
4. Suppose somebody asks only: "Is there a route with effort at most 6?" How would you answer that?
5. Write the code, and test it with a single cell and with a single row.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If I tell you a limit, you can cross out all borders with a larger difference. Then the question is only whether you can still get to the goal. What happens to the answer when I raise the limit?

> [!HINT] Hint 2: the kind of tool you need
> You can search for the smallest limit that works. Or you can do it in one run: give each cell the smallest effort with which you can reach it, and always continue from the cell with the smallest effort.

> [!HINT] Hint 3: almost the whole plan
> Use a heap with entries (effort, row, column), smallest effort first, starting with (0, 0, 0). Take out the smallest entry. If it is the goal, its effort is the answer. Otherwise look at the neighbours: the effort to reach a neighbour is the larger one of the current effort and the new step. If that is smaller than the neighbour's best value so far, store it and put it into the heap.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `2`, `0` and `7` for the three examples
- [ ] A single cell gives 0
- [ ] My route may go up and to the left
- [ ] I combine steps with a maximum and not with a sum
- [ ] I can explain why it is right to continue from the cell with the smallest effort

## 3. Interview script: understand the problem (≈3 min)

**Me:** The effort of a route is not the sum of all differences, but only the largest one?

**Interviewer:** Yes. One hard step determines it.

**Me:** So ten steps of size 2 are better than one step of size 3.

**Interviewer:** Exactly.

**Me:** Then a long detour costs nothing, as long as its steps are small. And up or down makes no difference, because it's the absolute difference?

**Interviewer:** Right.

**Me:** May the route go left or up?

**Interviewer:** Yes, all four directions.

**Me:** That excludes the usual table that goes over the grid row by row. Let me write the differences between the cells of my example.

```text
heights with the size of each step between them

    5 --5-- 10 --9-- 1
    |        |       |
    3        2       0
    |        |       |
    2 --10- 12 -11-- 1
    |        |       |
    6        4       0
    |        |       |
    8 --0--- 8 --7-- 1
```

**Me:** The right column is cheap inside, but to get there I must pay 9, 11 or 7. Nothing is below 7. And the entry with 7 can be reached: 3 down, 6 down, 0, then 7. So the answer is 7.

**Interviewer:** How would you compare that with the route along the top?

**Me:** The top route is 5, 9, 0, 0. Its sum is 14, and the sum of mine is 16. So by the sum the top route would win. By the hardest step mine wins, with 7 against 9. The two questions have different answers.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ rows, columns ≤ 100 | At most 10,000 cells and 19,800 borders between them. Trying all routes is impossible. |
| 1 ≤ height ≤ 10^6 | The answer is between 0 and 999,999. An `int` is enough, since nothing is added up. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The largest step counts, not the sum | I combine steps with `max`. |
| All four directions are allowed | A cell can be reached from below or from the right. I need a graph search. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A single cell has effort 0 | There is no step at all. The statement gives no example for it. |
| I don't change the input | None of my solutions needs to. |

### Edge cases I will keep in mind

- A single cell: `[[7]]` gives 0.
- Two cells with the largest difference: `[[1, 1000000]]` gives 999,999.
- A single row: `[[4, 9, 6, 6]]` gives 5. There is only one route.
- A single column: `[[4], [1], [3]]` gives 3.
- All cells equal: `[[5, 5], [5, 5]]` gives 0.
- 100 × 100 cells with a long corridor that winds through the whole grid.

## 4. Think out loud: from first idea to best solution

> "The cells are the nodes of a graph, and the step sizes are the weights of its edges. I could try all routes, but there are far too many. If I fix a limit, the problem becomes a yes-or-no search, and I can search for the best limit. Or I open the borders from the smallest to the largest. Or I use the idea of Dijkstra, if it works with a maximum. Let me go through them."

### Approach 1: Try every route (too slow)

#### What I say out loud

> "From each cell I go to all neighbours that are not on my current route. The effort from here to the goal is the larger one of the step and the effort from there. I take the smallest value over all neighbours. When I leave a cell, I free it again for other routes."

#### Intuition

A route never has to visit a cell twice, because cutting out the circle can't make its hardest step harder. So it's enough to try all routes without repeated cells. To do that, I mark a cell when I enter it, and I remove the mark when I go back. This is **backtracking**.

This is one branch of the search in Example 3. `#` marks the cells of the current route.

```text
 go down twice        right to (2,1)        up to the centre
 #  .  .              #  .  .               #  .  .
 #  .  .              #  .  .               #  #  .
 #  .  .              #  #  .               #  #  .
 steps 3, 6           steps 3, 6, 0         steps 3, 6, 0, 4

 when all ways from the centre are done: undo it, then go right
 #  .  .
 #  .  .
 #  #  #              goal, steps 3, 6, 0, 7: effort 7
```

Notice the undo step. The centre is free again when the walk goes right. Without that, later routes could never use it.

#### Algorithm

`walk(r, c)` returns the smallest effort from (r, c) to the goal, without the cells of the current route.

1. If (r, c) is the goal, return 0.
2. Mark (r, c).
3. For each neighbour that is inside the grid and not marked, compute the larger one of the step and `walk(neighbour)`. Keep the smallest result.
4. Remove the mark and return the result. If there was no way, it is infinity.

#### Why it is correct

The function tries every route without repeated cells exactly once, and it computes the hardest step of each. Some best route has no repeated cells. So the smallest value is the answer. A dead end returns infinity, and it is never chosen when another way exists.

#### Dry run

Example 3. These are the calls near the start. There are 51 calls and 12 complete routes in total.

| Call | Route before it | Best result | How it comes about |
|---|---|---|---|
| (0,0) | none | 7 | down: max(3, 7) = 7; right: max(5, 7) = 7 |
| (1,0) | (0,0) | 7 | down: max(6, 7) = 7; right: max(10, 7) = 10 |
| (2,0) | (0,0) (1,0) | 7 | right: 0, then 7 |
| (1,1) | (0,0) (1,0) | 7 | down: 4, then 7 |
| (0,1) | (0,0) | 7 | down: max(2, 7) = 7; right: max(9, 0) = 9 |
| (1,1) | (0,0) (0,1) | 7 | down: 4, then 7 |
| (0,2) | (0,0) (0,1) | 0 | down twice in the right column |

The cell (1,1) is computed twice, with different routes behind it. The two calls can't share a result, because different cells are blocked.

#### Java code

```java title="Approach 1: try every route (only for small grids)"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int minimumEffortPath(int[][] heights) {
        return walk(heights, new boolean[heights.length][heights[0].length], 0, 0);
    }

    /** The smallest possible largest step from (r, c) to the goal, without entering cells on the path. */
    private static int walk(int[][] h, boolean[][] onPath, int r, int c) {
        if (r == h.length - 1 && c == h[0].length - 1) return 0;
        onPath[r][c] = true;
        int best = Integer.MAX_VALUE;                       // no way found yet
        for (int[] s : STEPS) {
            int nr = r + s[0], nc = c + s[1];
            if (nr < 0 || nc < 0 || nr == h.length || nc == h[0].length || onPath[nr][nc]) continue;
            int step = Math.abs(h[nr][nc] - h[r][c]);
            best = Math.min(best, Math.max(step, walk(h, onPath, nr, nc)));
        }
        onPath[r][c] = false;                               // free the cell for other routes
        return best;
    }
}
```

#### Time complexity

**Exponential.** Let R be the number of rows and C the number of columns. After the first step, a cell has up to three new neighbours, so O(3^(R·C)) is an upper bound. The real number is smaller, but it also explodes. I counted it:

| Grid | Complete routes | Calls |
|---|---|---|
| 3 × 3 | 12 | 51 |
| 4 × 4 | 184 | 1,271 |
| 5 × 5 | 8,512 | 90,111 |
| 6 × 6 | 1,262,816 | 18,470,411 |

For 100 × 100 this never ends.

#### Space complexity

**O(R · C)** for the marks and for the recursion, which can be as deep as the longest route.

#### The bridge to the next approach

> "Most routes differ only in parts that don't matter. Only the hardest step counts. So let me turn the question around. Instead of 'which effort does this route have?', I ask 'is there any route with at most this effort?'. For that I don't need routes. I cross out the steps that are too hard, and check whether the goal is still connected to the start. That's one simple search."

### Approach 2: Binary search for the smallest limit

#### What I say out loud

> "I fix a limit. A breadth-first search uses only steps up to this limit, and it tells me whether I reach the goal. If it works with 7, it also works with 8. So the answers are 'no, no, no, yes, yes, yes', and I can use binary search for the first yes."

#### Intuition

With a higher limit, all old steps are still allowed, and some new ones come in. So a yes never turns into a no. In Example 3:

```text
limit:     0   1   2   3   4   5   6   7   8   9  10  11
goal?     no  no  no  no  no  no  no  yes yes yes yes yes
                                      ^ the answer
```

This is called **binary search on the answer**; see [[a3-binary-search-on-answer|Binary Search on the Answer]]. The upper end of the search is the difference between the highest and the lowest cell. No step can be larger than that.

#### Algorithm

1. `low = 0`, `high` = highest cell minus lowest cell.
2. While `low < high`:
   - `limit` is the middle, rounded down;
   - search from the start, using only steps of at most `limit`;
   - if the goal was reached, `high = limit`, otherwise `low = limit + 1`.
3. Return `low`.

#### Why it is correct

- The search visits exactly the cells that can be reached with steps of at most `limit`. So `canCross` answers the question correctly.
- The answer always stays between `low` and `high`. After a yes, `limit` could be the answer itself, so it stays in the range. After a no, the answer is larger.
- The range gets smaller in each round, since the middle is rounded down and is never equal to `high`.

#### Dry run

Example 3. The highest cell is 12, the lowest is 1, so `high = 11`.

| low | high | limit | Cells that were reached | Goal? | Next |
|---|---|---|---|---|---|
| 0 | 11 | 5 | left and middle column | no | low = 6 |
| 6 | 11 | 8 | all nine | yes | high = 8 |
| 6 | 8 | 7 | all nine | yes | high = 7 |
| 6 | 7 | 6 | left and middle column | no | low = 7 |
| 7 | 7 | | | | return `7` |

#### Java code

```java title="Approach 2: binary search for the smallest limit"
import java.util.ArrayDeque;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int minimumEffortPath(int[][] heights) {
        int lowest = heights[0][0], highest = heights[0][0];
        for (int[] row : heights) {
            for (int h : row) {
                lowest = Math.min(lowest, h);
                highest = Math.max(highest, h);
            }
        }
        int low = 0, high = highest - lowest;               // no step can be larger than high
        while (low < high) {
            int limit = (low + high) / 2;
            if (canCross(heights, limit)) high = limit;     // limit is enough, maybe less is too
            else low = limit + 1;
        }
        return low;
    }

    /** Is there a route whose steps are all at most limit? */
    private static boolean canCross(int[][] h, int limit) {
        int rows = h.length, cols = h[0].length;
        boolean[] seen = new boolean[rows * cols];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[0] = true;
        queue.add(0);
        while (!queue.isEmpty()) {
            int cell = queue.remove(), r = cell / cols, c = cell % cols;
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == rows || nc == cols || seen[nr * cols + nc]) continue;
                if (Math.abs(h[nr][nc] - h[r][c]) > limit) continue;
                seen[nr * cols + nc] = true;
                queue.add(nr * cols + nc);
            }
        }
        return seen[rows * cols - 1];
    }
}
```

#### Time complexity

**O(R · C · log H)**, where H is the difference between the highest and the lowest cell. Each search visits every cell at most once and looks at four neighbours. Because H is below 10^6, there are at most 20 searches. That makes at most 20 · 10,000 · 4 = 800,000 looks.

#### Space complexity

**O(R · C)** for the marks and the queue.

#### The bridge to the next approach

> "This is already a good solution. But the searches repeat each other: with limit 7, I walk again over all cells that I saw with limit 5. And I test limits like 8 that are not the size of a step on any useful route. What if I raise the limit slowly, step size by step size, and keep what is connected? Then I need no search, only the information which cells belong together."

### Approach 3: Open the borders from the smallest to the largest

#### What I say out loud

> "I collect all borders between neighbouring cells, and sort them by their difference. I start with all borders closed and open them one after the other. As soon as start and goal are in the same group, the border I opened last is the answer. Union-find keeps the groups."

#### Intuition

Opening a border merges the groups of its two cells. A group is a set of cells that can reach each other with the borders opened so far. **Union-find** answers "same group?" and merges two groups in almost constant time; see [[a8-union-find|Union-Find]] and [[cses-road-construction|Road Construction]].

```text
Example 3 after some borders were opened (same letter = same group)

 up to 0        up to 4        up to 6        up to 7
 a  b  c        a  b  c        a  a  c        a  a  a
 d  e  c        a  b  c        a  a  c        a  a  a
 g  g  c        b  b  c        a  a  c        a  a  a
```

Notice the right column. It is one group from the beginning, but it is separated from the rest until the border with difference 7 opens.

#### Algorithm

1. Give each cell the number `r * cols + c`. Create one entry (difference, cell, neighbour) for each border to the right and to the bottom.
2. Sort the entries by their difference.
3. For each entry: if its cells are in different groups, merge them. If start and goal are then in the same group, return the difference.
4. If there are no borders at all, the grid is a single cell: return 0.

#### Why it is correct

- When start and goal are joined for the first time, by a border with difference d, there is a route over opened borders. All of these have a difference of at most d. So an effort of d is possible.
- Before this moment they were not joined, although all borders with a smaller difference were already open. So every route needs a border with a difference of at least d.
- Borders with an equal difference can come in any order. The result is their common value.

#### Dry run

Example 3. The cells have the numbers 0 to 8, row by row. The start is 0 and the goal is 8.

| Difference | Border | What happens | Groups with more than one cell |
|---|---|---|---|
| 0 | 2–5 | merge | {2, 5} |
| 0 | 5–8 | merge | {2, 5, 8} |
| 0 | 6–7 | merge | {2, 5, 8} {6, 7} |
| 2 | 1–4 | merge | {2, 5, 8} {6, 7} {1, 4} |
| 3 | 0–3 | merge | {2, 5, 8} {6, 7} {1, 4} {0, 3} |
| 4 | 4–7 | merge | {2, 5, 8} {1, 4, 6, 7} {0, 3} |
| 5 | 0–1 | merge | {2, 5, 8} {0, 1, 3, 4, 6, 7} |
| 6 | 3–6 | same group, skip | unchanged |
| 7 | 7–8 | merge: 0 and 8 are together | return `7` |

The borders with 9, 10 and 11 were never opened.

#### Java code

```java title="Approach 3: open the borders from the smallest to the largest"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int minimumEffortPath(int[][] heights) {
        int rows = heights.length, cols = heights[0].length;
        List<int[]> steps = new ArrayList<>();              // {size of the step, cell, neighbour}
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int cell = r * cols + c;
                if (c + 1 < cols) steps.add(new int[] {Math.abs(heights[r][c] - heights[r][c + 1]), cell, cell + 1});
                if (r + 1 < rows) steps.add(new int[] {Math.abs(heights[r][c] - heights[r + 1][c]), cell, cell + cols});
            }
        }
        steps.sort((x, y) -> Integer.compare(x[0], y[0]));  // the flattest steps first

        int[] parent = new int[rows * cols], size = new int[rows * cols];
        for (int cell = 0; cell < parent.length; cell++) {
            parent[cell] = cell;
            size[cell] = 1;
        }
        for (int[] s : steps) {
            int a = find(parent, s[1]), b = find(parent, s[2]);
            if (a == b) continue;
            if (size[a] < size[b]) {
                int t = a;
                a = b;
                b = t;
            }
            parent[b] = a;                                  // the smaller tree goes below the larger one
            size[a] += size[b];
            if (find(parent, 0) == find(parent, parent.length - 1)) return s[0];
        }
        return 0;                                           // a single cell: there are no steps
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }
}
```

#### Time complexity

**O(R · C · log(R · C))**. There are R · (C − 1) + C · (R − 1) borders, at most 19,800. Sorting them costs O(R · C · log(R · C)), and this is the largest part. The union-find operations are almost constant, as an average over all calls (amortised).

#### Space complexity

**O(R · C)** for the list of borders and the two arrays.

#### The bridge to the next approach

> "Here I look at the whole map before I start. I sorted borders that are far away from any good route, and I built groups that nobody needs. Can I start at the first cell and look only at what I reach? I would always continue with the cell that I can reach with the smallest effort. That sounds like Dijkstra. But Dijkstra adds up lengths, and I have a maximum. So I must check whether its argument still holds."

### Approach 4: Dijkstra with the hardest step (recommended)

#### What I say out loud

> "Each cell gets the smallest effort with which I know a route to it. The start has 0. A heap gives me the cell with the smallest effort. From there, the effort to a neighbour is the maximum of my effort and the step. If that's better than what the neighbour had, I store it and add it to the heap. When the goal comes out of the heap, its effort is the answer."

#### Intuition

Dijkstra's algorithm finishes the open place with the smallest value. [[cses-shortest-routes-i|Shortest Routes I]] derives it for sums, and the lesson is [[a8-dijkstra|Dijkstra]].

What does the proof really need? Only one fact: **a longer route is never cheaper than its beginning.** With sums this is true if no length is negative. With a maximum it is always true: `max(e, step)` is at least e. One more step can keep the effort or raise it, but never lower it.

```text
steps of the route:      3    6    0    7

sum after each step:     3    9    9   16     never goes down
maximum so far:          3    6    6    7     never goes down
```

So I may replace "plus" by "max" in one line, and the algorithm stays correct.

#### Algorithm

1. `effort[0][0] = 0`, all other cells have infinity. The heap contains (0, start).
2. Take out the entry with the smallest effort e, for the cell (r, c).
   - If it is the goal, return e.
   - If e is larger than `effort[r][c]`, the entry is outdated. Skip it.
   - For each neighbour: `through = max(e, step)`. If this is smaller than the neighbour's value, store it and add an entry.

#### Why it is correct

**Claim:** when a cell u comes out with a valid entry e, no route to u has a smaller effort.

Take any route from the start to u. The start is finished and u is not. So the route has a first unfinished cell y, and the cell x before it is finished.

1. When x was finished, y got a value of at most max(effort of x, step from x to y). The part of the route up to y needs at least this much, because the effort of x was already the smallest possible.
2. The whole route up to u needs at least as much as its beginning up to y. A maximum can't get smaller when more steps are added.
3. The value of y is at least e, because the heap returned the smallest one.

So every route to u needs at least e. Applied to the goal, this gives the answer.

**Lazy deletion.** When a cell gets a better value, its old entry stays in the heap. It comes out later, is larger than the stored value, and is skipped. Entries with equal effort may come out in any order. The proof allows each of them, so the result is the same.

**Invariant:** efforts come out of the heap in non-decreasing order, and each cell that came out with a valid entry has its final effort.

**The 30-second version to say to the interviewer:**

> "It's Dijkstra with max instead of plus. I always finish the open cell with the smallest effort. Any other route to it leaves the finished area through an open cell whose effort is at least as large, and further steps can't make a maximum smaller. So the value is final. When the goal comes out of the heap, I return its effort."

#### Dry run

Example 3. An entry is written as effort (row, column).

| Taken out | Valid? | Better values | Heap afterwards |
|---|---|---|---|
| 0 (0,0) | yes | (1,0) = 3, (0,1) = 5 | 3 (1,0), 5 (0,1) |
| 3 (1,0) | yes | (2,0) = 6, (1,1) = 10 | 5 (0,1), 6 (2,0), 10 (1,1) |
| 5 (0,1) | yes | (1,1) = 5, (0,2) = 9 | 5 (1,1), 6 (2,0), 9 (0,2), 10 (1,1) |
| 5 (1,1) | yes | (2,1) = 5, (1,2) = 11 | 5 (2,1), 6 (2,0), 9 (0,2), 10 (1,1), 11 (1,2) |
| 5 (2,1) | yes | (2,0) = 5, (2,2) = 7 | 5 (2,0), 6 (2,0), 7 (2,2), 9 (0,2), 10 (1,1), 11 (1,2) |
| 5 (2,0) | yes | none | 6 (2,0), 7 (2,2), 9 (0,2), 10 (1,1), 11 (1,2) |
| 6 (2,0) | no, 6 > 5 | skip | 7 (2,2), 9 (0,2), 10 (1,1), 11 (1,2) |
| 7 (2,2) | goal | | return `7` |

The cell (2,0) is interesting. Straight down it costs 6. The way through (0,1), (1,1) and (2,1) is longer, but its hardest step is only 5.

#### Java code

```java title="Approach 4: Dijkstra with the hardest step (recommended)"
import java.util.Arrays;
import java.util.PriorityQueue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int minimumEffortPath(int[][] heights) {
        int rows = heights.length, cols = heights[0].length;
        int[][] effort = new int[rows][cols];               // smallest effort found so far
        for (int[] row : effort) Arrays.fill(row, Integer.MAX_VALUE);
        effort[0][0] = 0;
        // Entries are {effort, row, column}. The smallest effort comes out first.
        PriorityQueue<int[]> heap = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
        heap.add(new int[] {0, 0, 0});
        while (true) {                                      // the goal can always be reached
            int[] entry = heap.poll();
            int e = entry[0], r = entry[1], c = entry[2];
            if (r == rows - 1 && c == cols - 1) return e;
            if (e > effort[r][c]) continue;                 // outdated: a better way came later
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == rows || nc == cols) continue;
                int step = Math.abs(heights[nr][nc] - heights[r][c]);
                int through = Math.max(e, step);            // the largest step, not the sum
                if (through < effort[nr][nc]) {
                    effort[nr][nc] = through;
                    heap.add(new int[] {through, nr, nc});
                }
            }
        }
    }
}
```

#### Time complexity

**O(R · C · log(R · C))**. Each cell is handled once, with four looks. So at most 4 · R · C entries enter the heap, up to 40,000, and each costs O(log(R · C)).

In practice there are fewer. For random 100 × 100 grids with heights up to 10^6, I counted between 11,888 and 15,155 entries in three runs.

#### Space complexity

**O(R · C)** for the efforts and the heap.

## 5. Comparison table

R = number of rows, C = number of columns (each at most 100), H = highest minus lowest cell (below 10^6). Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every route | Exponential | Exponential, at most O(3^(R·C)) | O(R · C) |
| 2. Binary search for the limit | O(R · C · log H) | O(R · C · log H) | O(R · C) |
| 3. Open the borders in order | O(R · C · log(R · C)) | O(R · C · log(R · C)) | O(R · C) |
| 4. Dijkstra with max | O(R · C · log(R · C)) | O(R · C · log(R · C)) | O(R · C) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every route | Follows the definition | Hopeless from about 7 × 7 cells | To test the others |
| 2. Binary search for the limit | Two simple parts; a plain search | Repeats the search; needs whole numbers or a chosen precision | You are safest with BFS and binary search |
| 3. Open the borders in order | No search; the proof is short | Sorts all borders; needs union-find | Many questions about different pairs of cells |
| 4. Dijkstra with max | One run; stops at the goal; visits only what it needs | You must justify the maximum | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is short, and it shows that you understand Dijkstra's algorithm and don't only repeat it. The key sentence is: "One more step can't make the maximum smaller."

**Approach 2 is an equally good answer** if you feel safer with it. The code has two independent parts that are easy to test. Mention the other one.

**Is it optimal?** In the worst case a correct algorithm must look at essentially all cells, so Ω(R · C) is a lower bound. The heap adds a logarithm. A better bound exists in theory: compare with the median border, keep the useful half, and repeat, which gives linear time for this kind of "smallest maximum" question. Nobody expects it, and with 10,000 cells it would not be noticed.

**When to stop:** after one of the solutions with a logarithm. All three do less than a few million steps here.

## 7. Interview script: code it and test it

### What I say while coding

> "`effort` starts with infinity everywhere, except for the start. I never add to it. I only take a maximum, so nothing can overflow."

> "The heap contains arrays with effort, row and column, and it compares the effort only."

> "I return when the goal comes **out** of the heap. When it goes in, a better route may still be missing."

> "Then the check for outdated entries, and after that the loop over the four neighbours."

> "This is the line that differs from the normal version: `Math.max(e, step)` instead of `e + step`."

> "The outer loop has no condition. The grid is connected, so the goal always comes out."

### Testing out loud

**Normal case:** Example 1. The start gives (0,1) = 1 and (1,0) = 2. From (0,1): (0,2) = 1, (1,1) = 6. From (0,2): (1,2) = 1. From (1,2): the goal gets 3. Now the smallest entry is 2, the cell (1,0). It gives (2,0) = 2, then (2,1) = 2, and then the goal gets 2. The goal comes out with 2, before its old entry with 3. Correct.

**A single cell:** the first entry is the goal. Returns `0`. Correct.

**Two cells with the largest difference:** `[[1, 1000000]]`. The step is 999,999. Returns `999999`. Correct.

**A single row:** `[[4, 9, 6, 6]]`. The efforts are 0, 5, 5, 5. Returns `5`. Correct.

**A single column:** `[[4], [1], [3]]`. The efforts are 0, 3, 3. Returns `3`. Correct.

**All cells equal:** all steps are 0. Returns `0`. Correct.

**A long corridor:** a 100 × 100 grid with walls of height 1,000,000 and a winding corridor of height 1. The route goes left and right through all rows. Returns `0`. A solution that only goes right and down would fail here.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Largest step and not the sum, four directions, single cell |
| Example by hand | 3 min | The borders with their differences |
| First ideas | 6 min | All routes; a limit and a search |
| Dijkstra with max | 7 min | Why the argument still holds |
| Code | 8 min | Heap, outdated entries, neighbours |
| Trace | 5 min | Example 3 with the outdated entry |
| Challenges and follow-ups | the rest, about 13 min | Comparison with binary search and union-find |

**Where the time should go:** into the reason why a maximum works. Then the code is the same as for shortest distances.

**If you get stuck:**

1. Ask the easier question: "can I do it with effort at most x?" It leads directly to Approach 2.
2. If your result is too large, print `effort` as a grid and compare it with the hand-written one.
3. If you are not sure about Dijkstra with max, say so, and write the binary search. A correct solution that you can defend is better.

## 9. Interviewer challenges

### About the idea

#### Dijkstra adds up distances. Why may you use a maximum?

**What they are testing:** whether you know what the algorithm really needs.

**How to reason:** go through the proof and mark every place where the sum is used.

**What I say:** "The proof uses the sum in one place: the rest of a route doesn't make it cheaper. For a sum, that needs non-negative lengths. For a maximum, it's always true, because `max(e, step)` is never below e. There's a second, quieter condition: a better way to a cell must not become worse when both continue in the same way. If e1 ≤ e2, then `max(e1, step) ≤ max(e2, step)`. That holds, too."

**Nuance:** not every rule works. If the cost were the average step size, a further easy step could lower it. Then the smallest open value would not be final.

#### Why can't you use a table and go row by row, as for the minimum path sum?

**What they are testing:** whether you check the direction of the dependencies.

**How to reason:** ask from which sides a cell can be reached.

**What I say:** "In that problem you can only go right and down, so a cell depends on two finished neighbours. Here a good route may go up or left. Then a cell depends on cells that come later in the table, and there's no fixed order. Dijkstra finds the right order while it runs."

**Nuance:** with only right and down, Example 2 gives 1 instead of 0. Compare [[nc-minimum-path-sum|Minimum Path Sum]].

### About the details

#### Why do you return when the goal leaves the heap, and not when it is found?

**What they are testing:** whether you know when a value is final.

**How to reason:** find a small grid in which the first route to the goal is not the best.

**What I say:** "Take `[[3, 5], [4, 7]]`. The cell with 4 comes out first, because its step is only 1. From there the goal costs 3. But the other way, over 5, costs 2 and 2. The goal goes into the heap with 3, then with 2, and it comes out with 2. If I returned at the first discovery, I'd return 3."

**Nuance:** the same grid shows why a cell must not be marked as visited when it enters the heap. That version also returns 3.

#### What do binary search and union-find offer that your solution doesn't?

**What they are testing:** whether you can compare solutions fairly.

**How to reason:** change the question a little and see which solution survives.

**What I say:** "Binary search needs only a yes-or-no test. That test can become more complicated, for example with a limit on the number of steps, which a plain breadth-first search can count. Union-find looks at the whole map. So after one sorting it can answer the question for many pairs of cells. Dijkstra is the best one for a single start, because it stops early."

**Nuance:** the running times are close on this input. The choice depends on what may change later.

## 10. Follow-up questions the interviewer might ask

**"Return the route, and not only its effort."**
Store for each cell the cell that gave it its last improvement. Follow these links back from the goal, and reverse. O(R · C) more space, the same time.

**"Among all routes with the smallest effort, return the length of the shortest one."**
First compute the smallest effort e. Then run a breadth-first search that uses only steps of at most e. It counts the steps. O(R · C · log(R · C)) time in total, O(R · C) space.

**"There are q questions, each with its own start and goal."**
Sort the borders once and build the groups as in Approach 3. Use union by size without path compression, and note at each link the difference at which it was made. Then the answer for two cells is the largest note on the way between them in this tree, with O(log(R · C)) steps per question. Total: O((R · C + q) · log(R · C)) time and O(R · C) space.

**"The effort is the sum of all differences."**
Replace `max` by plus. The algorithm and its bounds stay the same, O(R · C · log(R · C)). The sum is below 10^10, since a route has fewer than 10,000 steps of less than 10^6. The best route is much cheaper, because a direct route has only 198 steps, so its sum is below 2 · 10^8. An `int` is still enough for the best values.

**"The heights are decimal numbers."**
Approaches 3 and 4 work without a change, because they only compare. The binary search needs either a chosen precision or a sorted list of the differences that occur. The bounds stay the same with the sorted list.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding up the steps.** This solves another problem. Example 3 then gives 14, and Example 1 gives 4.
- **Always taking the smallest next step.** In Example 3, this walks 5, 2, 8, 8 and then prefers the step with 4 to the centre over the step with 7 to the goal. A single walk can't take back a decision.
- **Going only right and down.** Example 2 then gives 1 instead of 0.
- **Taking the difference between the highest and the lowest cell of the route.** The effort is about neighbours only. A long slope with small steps has a small effort, no matter how high it goes.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Marking a cell when it enters the heap
> If a cell keeps its first value, Example 1 gives `3` instead of `2`. The goal is found first from above, with a step of 3.

> [!MISTAKE] Storing only the last step
> With `through = step` instead of the maximum, `[[2, 5, 3]]` returns `2`. The only route has the steps 3 and 2, so the answer is `3`.

> [!MISTAKE] Returning at the first discovery of the goal
> `[[3, 5], [4, 7]]` gives `3` instead of `2`.

- **`low = limit` after a no.** If `high` is `low + 1`, the middle is `low` again, and the loop never ends. Use `low = limit + 1`.
- **Numbering cells with `r * rows + c`.** On a grid that isn't square, two cells can get the same number. Use the number of columns.
- **Forgetting the single cell in Approach 3.** There are no borders, so the loop never returns. The line `return 0` after it is needed.

## 12. Pattern recognition

**The pattern:** the cost of a route is its worst part, and you look for the route with the smallest worst part. This is called a **minimax** or **bottleneck** path.

**Signals in the problem statement:**

- "Minimise the maximum …" along a route.
- A longer route is fine if its steps are easy.
- With a fixed limit, the question becomes "is it connected?".
- A higher limit never hurts, so the answers are monotonic.

**Related problems in this list:**

- [[nc-swim-in-rising-water|Swim in Rising Water]]: also a smallest maximum, but the cells have the cost, and not the steps between them.
- [[cses-shortest-routes-i|Shortest Routes I]]: Dijkstra with sums, with the full derivation.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: binary search on the answer with another test.
- [[nc-min-cost-to-connect-points|Min Cost to Connect All Points]]: connections opened from the cheapest to the most expensive one.
- [[cses-road-reparation|Road Reparation]]: the same order of opening, with a sum as the result.

**Takeaway:** Dijkstra works for every cost that can't get smaller when the route gets longer. A sum of non-negative numbers is one such cost, and a maximum is another.

## 13. 60-second revision card

**Key insight:** the effort of a route is a maximum, and a maximum never goes down when a step is added. So the open cell with the smallest effort is final.

**Invariant:** entries leave the heap with non-decreasing efforts, and a cell that left with a valid entry has its final effort.

**Complexity:** O(R · C · log(R · C)) time, O(R · C) space.

**Code skeleton:**

```java title="Path with Minimum Effort: the core" fragment="public int minimumEffortPath(int[][] heights)"
int rows = heights.length, cols = heights[0].length;
int[][] effort = new int[rows][cols];
for (int[] row : effort) Arrays.fill(row, Integer.MAX_VALUE);
effort[0][0] = 0;
PriorityQueue<int[]> heap = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
heap.add(new int[] {0, 0, 0});
while (!heap.isEmpty()) {
    int[] t = heap.poll();
    int e = t[0], r = t[1], c = t[2];
    if (r == rows - 1 && c == cols - 1) return e;
    if (e > effort[r][c]) continue;
    for (int[] s : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
        int nr = r + s[0], nc = c + s[1];
        if (nr < 0 || nc < 0 || nr == rows || nc == cols) continue;
        int through = Math.max(e, Math.abs(heights[nr][nc] - heights[r][c]));
        if (through < effort[nr][nc]) {
            effort[nr][nc] = through;
            heap.add(new int[] {through, nr, nc});
        }
    }
}
// never happens: the goal is always reached
return -1;
```

**Main traps:**

- `max(e, step)`, not `e + step`, and not `step` alone.
- Improve a cell as long as it isn't finished. Don't mark it at the first discovery.
- Return when the goal comes out of the heap.
- Four directions.

**What to say in one breath:** "The effort of a route is its largest step, and one more step can't lower a maximum. So Dijkstra works with max instead of plus: I finish the open cell with the smallest effort, improve its neighbours, skip outdated entries, and return when the goal comes out. Binary search on the limit or union-find over sorted steps would also work."
