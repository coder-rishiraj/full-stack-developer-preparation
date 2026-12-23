---
problemId: nc-swim-in-rising-water
title: Swim In Rising Water
source: neetcode
sourceUrl: https://leetcode.com/problems/swim-in-rising-water/
difficulty: hard
patterns: [advanced-graphs, shortest-path, heap, union-find, binary-search-on-answer]
relatedLessons: [a8-dijkstra, a8-union-find, a3-binary-search-on-answer, a7-priority-queues]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a square table `grid` with n rows and n columns. Each number is the elevation of a cell. It starts to rain, and at time t the water stands at height t everywhere. A cell is under water when its elevation is at most t.

You are in the top left cell and want to get to the bottom right cell. You can swim from a cell to a neighbour above, below, left or right, but only if **both** cells are under water. Swimming takes no time at all. Only waiting for the water takes time. Return the earliest time at which you can be in the bottom right cell.

**Example 1**

- Input: `grid = [[0, 2], [1, 3]]`
- Output: `3`
- Why: the goal itself has the elevation 3, so it is dry before time 3. At time 3 everything is under water.

**Example 2**

- Input: `grid = [[0, 1, 2, 3, 4], [24, 23, 22, 21, 5], [12, 13, 14, 15, 16], [11, 17, 18, 19, 20], [10, 9, 8, 7, 6]]`
- Output: `16`
- Why: the way along the top, down over 5 and 16, back to the left over 15, 14, 13, 12, down over 11, and along the bottom contains no cell above 16. And it can't be done with less: the second row is 24, 23, 22, 21, 5. Whoever wants to avoid the high cells must go down through 5, and below 5 lies 16.

**Example 3** (an extra example)

- Input: `grid = [[2, 7, 5], [4, 8, 1], [3, 6, 0]]`
- Output: `6`
- Why: at time 6, the cells 2, 4, 3, 6 and 0 are under water, and they form a way down the left side and along the bottom.

**What the problem statement guarantees**

- 1 ≤ n ≤ 50, and the grid is a square.
- Every elevation is at least 0 and less than n².
- All elevations are different.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The story sounds like a simulation with a clock. A large part of the work is to find out what the clock really measures.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 3. Colour the cells that are under water at time 3, then at time 4, then at time 6.
3. For one fixed way, say when you can arrive. Which number of the way decides it?
4. Write any correct solution first, and count its steps for n = 50. It may be better than you think.
5. Read the last two guarantees again. What do they tell you about the numbers in the grid?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Swimming is free. So for one way, all that counts is its highest cell. You are looking for the way whose highest cell is as low as possible. Do the start and the goal count as well?

> [!HINT] Hint 2: the kind of tool you need
> Imagine that you stand in the water and look at the dry cells around you. The lowest one floods first. You need a structure that always gives you the lowest cell on your shore.

> [!HINT] Hint 3: almost the whole plan
> Put the start cell into a heap that is ordered by elevation. Take out the lowest cell. The time is the largest elevation taken out so far. If the cell is the goal, return this time. Otherwise put all neighbours that you haven't seen into the heap, and mark them as seen.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `3`, `16` and `6` for the three examples
- [ ] It gives `3` for `[[3, 2], [0, 1]]`, where the start is the highest cell
- [ ] A grid with one cell gives 0
- [ ] I can say why a cell may be marked when I see it for the first time
- [ ] I can say which numbers appear in a grid with n = 3

## 3. Interview script: understand the problem (≈4 min)

**Me:** The water level is the same everywhere, and it's equal to the time. And I can swim any distance in no time?

**Interviewer:** Yes.

**Me:** Then a way costs only the waiting. If I know the way, I can wait at the start until its highest cell is under water, and swim it in one go. So the arrival time of a way is its highest elevation.

**Interviewer:** Do you count the start?

**Me:** Yes. Both cells of a move must be under water. If the start has elevation 3, I can't leave it before time 3. The goal counts for the same reason.

**Interviewer:** Good. What if the grid has only one cell?

**Me:** Elevations are less than n², so that cell is 0, and the answer is 0.

**Me:** One more thing. There are n² cells, all elevations are different, and they lie between 0 and n² − 1. So each of these numbers appears exactly once?

**Interviewer:** What does that give you?

**Me:** At each time from 0 to n² − 1, exactly one new cell floods. I may be able to use that later. Let me draw my example.

```text
time 3               time 4               time 6
 [2]  7   5           [2]  7   5           [2]  7  [5]
  4   8  (1)          [4]  8  (1)          [4]  8  [1]
 (3)  6  (0)          [3]  6  (0)          [3] [6] [0]

[ ] = I can swim there     ( ) = under water, but out of reach
```

**Me:** At time 3, three other cells are under water, but none of them touches my cell. At time 4, cell 4 floods, and it also connects me to 3. At time 6, cell 6 connects me to the lake around the goal.

**Interviewer:** Cell 3 is lower than cell 4. When do you get there?

**Me:** Also at time 4. Cell 3 floods at time 3, but the only way to it leads over 4 or over 6. So being under water isn't enough. I also need a connection.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 50 | At most 2,500 cells. Even a search per time step is possible. |
| 0 ≤ elevation < n² | The answer is between 0 and 2,499. |
| All elevations are different | Together with the line above: every number from 0 to n² − 1 appears exactly once. The elevations are already an order of the cells. |
| The grid is a square | One n for rows and columns. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Swimming takes no time | Only the highest cell of a way matters, not its length. |
| The start and the goal must be under water, too | The answer is at least the larger one of the two elevations. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The clock starts at 0 | The statement counts the water level from 0. |
| I don't change the grid | None of my solutions needs to. |

### Edge cases I will keep in mind

- One cell: `[[0]]` gives 0.
- The start is the highest cell: `[[3, 2], [0, 1]]` gives 3.
- The goal is the highest cell: `[[0, 1], [2, 3]]` gives 3.
- The answer is neither the start nor the goal: `[[0, 3], [2, 1]]` gives 2.
- A low cell behind a higher one: `[[0, 1, 8], [2, 6, 7], [5, 3, 4]]` gives 5. After 5, the cells 3 and 4 need no waiting.
- n = 50, with a winding channel, or with the elevations in rising order.

## 4. Think out loud: from first idea to best solution

> "I can play the clock: at each time, search whether the goal can be reached. That repeats a lot, but the grid is small. Then I can jump to the right time with binary search. Then I can stop repeating at all: I stay in the water, and always enter the lowest cell on the shore. And at the end I use the fact that the elevations are the numbers from 0 to n² − 1."

### Approach 1: Wait one step, then search again

#### What I say out loud

> "At time 0 I check with a breadth-first search whether I can get to the goal over cells with elevation at most 0. If not, I add 1 to the time and check again. The first time it works is the answer."

#### Intuition

This is the statement, played with a clock. For one moment, the question is simple: the cells under water are open, all others are walls. Is there a way from corner to corner? A search like the one in [[nc-number-of-islands|Number of Islands]] answers it.

These are the cells that the search visits in Example 3, shown by their elevation:

```text
time 0, 1     the start is dry, no search
time 2, 3     2
time 4, 5     2, 4, 3
time 6        2, 4, 3, 6, 0, 1, 5      the goal is in the list
```

Notice that the set never loses a cell. Each search repeats all the work of the one before.

#### Algorithm

1. `time = 0`.
2. `canSwim(level)`: if the start is above the level, the answer is no. Otherwise search from the start over all cells with an elevation of at most `level`. Was the goal visited?
3. While `canSwim(time)` is no, add 1 to `time`. Return `time`.

#### Why it is correct

For a fixed time, the search visits exactly the cells that I can swim to at this time. So the test is right for every single time. The loop returns the first time with a yes, and it has checked all earlier ones. It ends at the latest at n² − 1, when all cells are under water.

#### Dry run

Example 3.

| time | Start under water? | Cells reached (elevations) | Goal (0) reached? |
|---|---|---|---|
| 0 | no | none | no |
| 1 | no | none | no |
| 2 | yes | 2 | no |
| 3 | yes | 2 | no |
| 4 | yes | 2, 3, 4 | no |
| 5 | yes | 2, 3, 4 | no |
| 6 | yes | 0, 1, 2, 3, 4, 5, 6 | yes, return `6` |

#### Java code

```java title="Approach 1: wait one step, then search again"
import java.util.ArrayDeque;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int swimInWater(int[][] grid) {
        int time = 0;
        while (!canSwim(grid, time)) time++;                // wait, then start again
        return time;
    }

    /** Can I get from corner to corner when only cells up to the given level are under water? */
    private static boolean canSwim(int[][] grid, int level) {
        int n = grid.length;
        if (grid[0][0] > level) return false;               // the start cell needs water too
        boolean[] seen = new boolean[n * n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[0] = true;
        queue.add(0);
        while (!queue.isEmpty()) {
            int cell = queue.remove(), r = cell / n, c = cell % n;
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == n || nc == n) continue;
                if (seen[nr * n + nc] || grid[nr][nc] > level) continue;
                seen[nr * n + nc] = true;
                queue.add(nr * n + nc);
            }
        }
        return seen[n * n - 1];
    }
}
```

#### Time complexity

**O(n⁴)**. There are up to n² different times, and each search visits up to n² cells with four neighbours each.

For n = 50 that is at most 2,500 · 2,500 = 6.25 million visited cells, with 25 million looks at neighbours. By the rough guide of 10^8 simple steps per second, that is a fraction of a second. So this solution is slow in theory, but fast enough here. When the elevations rise row by row, I counted 2,500 searches with 3,126,250 visited cells.

#### Space complexity

**O(n²)** for the marks and the queue.

#### The bridge to the next approach

> "Between time 4 and time 5 nothing changed for me, and still I searched again. I don't need every time. When the goal can be reached at some time, it can also be reached at every later time, because the water never goes down. So the answers are first no and then always yes. I can look for the border with binary search."

### Approach 2: Binary search for the time

#### What I say out loud

> "I keep the search from before. But I ask it for the middle of a range. If the answer is yes, the earliest time is here or earlier. If it's no, it's later."

#### Intuition

This is **binary search on the answer**; see [[a3-binary-search-on-answer|Binary Search on the Answer]]. It needs only that a yes stays a yes when the time grows.

The range can start higher than 0. Before the start and the goal are both under water, the answer is no for sure. So the lower end is the larger one of these two elevations. The upper end is n² − 1, where everything is under water.

#### Algorithm

1. `low` = larger one of start and goal, `high = n² − 1`.
2. While `low < high`: take the middle, rounded down. If the goal can be reached at that time, `high = middle`, otherwise `low = middle + 1`.
3. Return `low`.

#### Why it is correct

**Invariant:** the answer is in the range from `low` to `high`. It holds at the start. After a yes, no later time than `middle` can be the first one. After a no, all times up to `middle` are excluded. The range shrinks in every round, and the last number left is the answer.

#### Dry run

Example 3. The start is 2, the goal is 0, and n² − 1 = 8.

| low | high | middle | Cells reached (elevations) | Goal? | Next |
|---|---|---|---|---|---|
| 2 | 8 | 5 | 2, 3, 4 | no | low = 6 |
| 6 | 8 | 7 | all except 8 | yes | high = 7 |
| 6 | 7 | 6 | 0, 1, 2, 3, 4, 5, 6 | yes | high = 6 |
| 6 | 6 | | | | return `6` |

#### Java code

```java title="Approach 2: binary search for the time"
import java.util.ArrayDeque;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int swimInWater(int[][] grid) {
        int n = grid.length;
        int low = Math.max(grid[0][0], grid[n - 1][n - 1]); // both ends must be under water
        int high = n * n - 1;                               // now everything is under water
        while (low < high) {
            int middle = (low + high) / 2;
            if (canSwim(grid, middle)) high = middle;       // early enough, maybe earlier works
            else low = middle + 1;
        }
        return low;
    }

    /** Can I get from corner to corner when only cells up to the given level are under water? */
    private static boolean canSwim(int[][] grid, int level) {
        int n = grid.length;
        if (grid[0][0] > level) return false;               // the start cell needs water too
        boolean[] seen = new boolean[n * n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[0] = true;
        queue.add(0);
        while (!queue.isEmpty()) {
            int cell = queue.remove(), r = cell / n, c = cell % n;
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == n || nc == n) continue;
                if (seen[nr * n + nc] || grid[nr][nc] > level) continue;
                seen[nr * n + nc] = true;
                queue.add(nr * n + nc);
            }
        }
        return seen[n * n - 1];
    }
}
```

#### Time complexity

**O(n² log n)**. There are at most log₂(n²) + 1 searches, that is at most 12 for n = 50, and each one costs O(n²). On three random grids with n = 50 I counted 8 to 11 searches with 9,683 to 18,646 visited cells.

#### Space complexity

**O(n²)** for the marks and the queue.

#### The bridge to the next approach

> "Twelve searches instead of 2,500. But each one still starts from the beginning. In reality I'd never swim back to the start. I'd stay in the water, look at the dry cells around me, and wait for the lowest one. It floods first. So I need to remember my shore, and I need its lowest cell. That's a heap."

### Approach 3: Always enter the lowest cell on the shore (recommended)

#### What I say out loud

> "The heap contains the cells next to my area, ordered by elevation. I take out the lowest one. If it's still dry, I wait until it floods. If it's already under water, I enter at once. So the time is the maximum of all elevations that I've taken out. Then I add its new neighbours. When the goal comes out, the time is the answer."

#### Intuition

This is **Dijkstra's algorithm** for a cost that is a maximum; the lesson is [[a8-dijkstra|Dijkstra]]. [[nc-path-with-minimum-effort|Path with Minimum Effort]] has the same kind of cost. But here there is a difference that makes the code shorter:

| | Path with Minimum Effort | This problem |
|---|---|---|
| What has a cost? | the step between two cells | the cell itself |
| Cost of entering a cell | depends on where I come from | always its own elevation |
| Does the start count? | no, effort 0 | yes, its elevation |
| Can a cell get a better value later? | yes | no |

The last line is the important one. In the other problem, a cell can first be found over a hard step and later over an easy one. So it needs a stored value, and the heap can contain outdated entries. Here a cell costs its elevation, no matter from which side I enter. The first discovery is as good as any later one. So I mark a cell when I see it, and it enters the heap **once**.

The next picture shows the shore in Example 3. `[ ]` is my area, `*` marks a cell in the heap.

```text
time 2               time 4               time 4               time 6
 [2]  7*  5           [2]  7*  5           [2]  7*  5           [2]  7*  5
  4*  8   1           [4]  8*  1           [4]  8*  1           [4]  8*  1
  3   6   0            3*  6   0           [3]  6*  0           [3] [6]  0*

heap: 4, 7           heap: 3, 7, 8        heap: 6, 7, 8        heap: 0, 7, 8
```

Notice the step from the second to the third picture. Cell 3 is lower than the water, so I enter it without waiting, and the time stays 4.

#### Algorithm

1. Put the start into the heap and mark it as seen. `time = 0`.
2. Take out the cell with the lowest elevation. Set `time` to the larger one of `time` and this elevation.
3. If it is the goal, return `time`.
4. Mark all unseen neighbours as seen and put them into the heap. Go to step 2.

#### Why it is correct

**No earlier time is possible.** Look at the moment when `time` rises to t, because the cell with elevation t is taken out. All cells on the shore have an elevation of at least t, since t was the lowest one. My area is surrounded by the shore. So every way from the start to a cell outside of the area must cross a shore cell, and that needs at least time t. The goal is not in my area yet. So it can't be reached before t.

**The returned time is possible.** Every cell of my area was entered from a neighbour in the area. So there is a way inside the area from the start to the goal. All its cells have an elevation of at most `time`. At this time I can swim it.

**Marking at the discovery is allowed.** A cell is in the heap with its own elevation. If I found it again from another side, I would add the same number again.

All elevations are different, so the lowest cell is always unique. The order in the heap leaves no choice.

**Invariant:** `time` is the earliest time at which all cells of my area can be reached, and every seen cell outside of the area is in the heap.

**The 30-second version to say to the interviewer:**

> "I grow the area that I can swim in. The heap holds the dry or unvisited cells around it. To get any further, I have to cross one of them, so I need at least the lowest one. I enter it, and the time becomes the maximum of the old time and its elevation. A cell costs the same from every side, so it enters the heap once. When the goal comes out, the time is the answer."

#### Dry run

Example 3. Cells are named by their elevation.

| Taken out | time | New on the shore | Heap afterwards | What happened |
|---|---|---|---|---|
| 2 | 2 | 4, 7 | 4, 7 | Waited until the start was under water |
| 4 | 4 | 3, 8 | 3, 7, 8 | Waited from 2 to 4 |
| 3 | 4 | 6 | 6, 7, 8 | Under water already, no waiting |
| 6 | 6 | 0 | 0, 7, 8 | Waited from 4 to 6 |
| 0 | 6 | | 7, 8 | The goal: return `6` |

The cells 1 and 5 were never seen, and 7 and 8 were never entered.

#### Java code

```java title="Approach 3: always enter the lowest cell on the shore (recommended)"
import java.util.PriorityQueue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int swimInWater(int[][] grid) {
        int n = grid.length;
        boolean[][] seen = new boolean[n][n];               // in the heap now or before
        // Cells on the shore as {elevation, row, column}. The lowest one comes out first.
        PriorityQueue<int[]> shore = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
        shore.add(new int[] {grid[0][0], 0, 0});
        seen[0][0] = true;
        int time = 0;
        while (true) {                                      // the goal is always found
            int[] cell = shore.poll();
            int r = cell[1], c = cell[2];
            time = Math.max(time, cell[0]);                 // wait only if the cell is still dry
            if (r == n - 1 && c == n - 1) return time;
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == n || nc == n || seen[nr][nc]) continue;
                seen[nr][nc] = true;
                shore.add(new int[] {grid[nr][nc], nr, nc});
            }
        }
    }
}
```

#### Time complexity

**O(n² log n)**. Each of the n² cells enters the heap at most once and leaves it at most once. One operation costs O(log(n²)) = O(2 · log n) = O(log n). For each cell there are four looks at neighbours.

For n = 50 that is at most 2,500 cells with about 11 steps each time. On random grids the heap never had more than 886 elements in three runs.

#### Space complexity

**O(n²)** for the marks and the heap.

#### The bridge to the next approach

> "The heap sorts elevations. But the elevations are the numbers from 0 to n² − 1, and each appears once. They're already a sorted list, if I turn the grid around: at time t, which cell floods? With that table, I know the order of all cells without comparing anything. So I can let the whole grid flood in this order, and only watch when start and goal get connected."

### Approach 4: Flood all cells in order, with union-find

#### What I say out loud

> "At each time, exactly one cell floods. I connect it with its neighbours that are already under water. Union-find keeps the groups of connected water cells. After each cell I ask whether start and goal are in the same group. The first time it's true is the answer."

#### Intuition

First I build the inverse table: `cellAt[t]` is the cell with elevation t. This replaces sorting. If the elevations were large numbers with gaps, I'd have to sort the cells instead.

Then I use **union-find**; see [[a8-union-find|Union-Find]] and [[cses-road-construction|Road Construction]]. In Example 3, the lakes grow like this:

```text
time 0     {0}
time 1     {0, 1}
time 2     {0, 1}  {2}
time 3     {0, 1}  {2}  {3}
time 4     {0, 1}  {2, 3, 4}          4 connects 2 and 3
time 5     {0, 1, 5}  {2, 3, 4}
time 6     {0, 1, 2, 3, 4, 5, 6}      6 connects both lakes
```

Notice the difference to Approach 3. There I followed my own area only. Here lakes appear everywhere, also around the goal, and at the end two lakes meet.

#### Algorithm

1. Fill `cellAt`. Every cell is a group of its own.
2. For `time` from 0 to n² − 1:
   - let `cell` be the cell that floods now;
   - merge it with each neighbour whose elevation is smaller than `time`;
   - if start and goal are in the same group, return `time`.

#### Why it is correct

**Invariant:** after the step for time t, two cells under water are in the same group exactly when I can swim from one to the other at time t. The new cell t is the only change. It opens the moves between itself and its neighbours under water, and these are the ones that I merge.

A dry cell is alone in its group. So if start and goal are in the same group, and they are different cells, both are under water. If n = 1, start and goal are the same cell. The loop returns at time 0, and 0 is the elevation of this cell. So this case is right, too.

#### Dry run

Example 3. Cells are named by their elevation.

| time | Neighbours under water | Groups under water | Start (2) and goal (0) together? |
|---|---|---|---|
| 0 | none | {0} | no |
| 1 | 0 | {0, 1} | no |
| 2 | none | {0, 1} {2} | no |
| 3 | none | {0, 1} {2} {3} | no |
| 4 | 2, 3 | {0, 1} {2, 3, 4} | no |
| 5 | 1 | {0, 1, 5} {2, 3, 4} | no |
| 6 | 3, 0 | {0, 1, 2, 3, 4, 5, 6} | yes, return `6` |

#### Java code

```java title="Approach 4: flood all cells in order, with union-find"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int swimInWater(int[][] grid) {
        int n = grid.length, cells = n * n;
        int[] cellAt = new int[cells];                      // cellAt[t]: the cell that floods at time t
        for (int cell = 0; cell < cells; cell++) cellAt[grid[cell / n][cell % n]] = cell;

        int[] parent = new int[cells], size = new int[cells];
        for (int cell = 0; cell < cells; cell++) {
            parent[cell] = cell;
            size[cell] = 1;
        }
        for (int time = 0; time < cells; time++) {
            int cell = cellAt[time], r = cell / n, c = cell % n;
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == n || nc == n) continue;
                if (grid[nr][nc] < time) union(parent, size, cell, nr * n + nc);
            }
            if (find(parent, 0) == find(parent, cells - 1)) return time;
        }
        throw new IllegalStateException("not reachable: at time n * n - 1 all cells are joined");
    }

    private static void union(int[] parent, int[] size, int x, int y) {
        int a = find(parent, x), b = find(parent, y);
        if (a == b) return;
        if (size[a] < size[b]) {
            int t = a;
            a = b;
            b = t;
        }
        parent[b] = a;                                      // the smaller tree goes below the larger one
        size[a] += size[b];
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

**O(n² · α(n²))**. Here α is the inverse Ackermann function, which is at most 4 for every input that fits into a computer. Each cell has at most four merges and one question for start and goal. That makes at most 10 calls of `find` per cell. With union by size and path halving they cost almost constant time each, as an average over all calls.

There is no sorting and no heap. That works only because the elevations are a permutation of 0 to n² − 1.

#### Space complexity

**O(n²)**: three arrays with n² numbers.

#### The bridge to the next approach

> "This is almost linear. But I build lakes that I may never swim in, and I need union-find to manage them. Only one lake matters: mine. Approach 3 follows only this lake, but it pays for the heap. Can I combine the two: only my lake, and the order from the table?"

### Approach 5: Follow my own lake in flood order (linear time)

#### What I say out loud

> "The clock runs from the elevation of the start. At each time, one cell floods. If it's on my shore, I enter it. From there I enter all lower cells that I can reach, because they're under water already. Higher ones become part of the shore, and they wait for their own time. Each cell is entered once."

#### Intuition

The heap in Approach 3 answers "which shore cell is the lowest?". With the table `cellAt`, the clock answers it: the next time t for which `cellAt[t]` lies on my shore. I don't need to search for it. I go through the times one by one, and there are only n² of them.

When I enter a cell, its neighbours fall into two kinds:

```text
Example 3, time 4: entering cell 4

    7   is higher than 4   ->  shore, already seen, waits for time 7
    8   is higher than 4   ->  shore, waits for time 8
    3   is lower than 4    ->  under water: enter now, on the stack
```

The second kind is necessary. The time 3 is over, and the clock will not call cell 3 again.

#### Algorithm

1. Fill `cellAt`. Mark the start as seen. The clock starts with the elevation of the start.
2. At each time: if `cellAt[time]` was seen, put it on the stack.
3. While the stack is not empty, take a cell.
   - If it is the goal, return `time`.
   - For each unseen neighbour: mark it as seen. If it is lower than `time`, put it on the stack.
4. Add 1 to the time, and go to step 2.

#### Why it is correct

**Invariant:** when the stack is empty at time t, I have entered exactly the cells that I can swim to at time t, and all their neighbours are seen.

A cell under water next to my area is entered in one of two ways. If it was already under water when I saw it, it went onto the stack at once. If it was dry, it was marked, and it went onto the stack at the time of its elevation. So no cell is missed. And no cell is entered too early, since a cell enters the stack only when its elevation is at most `time`.

The goal is entered at the first time at which it can be reached. That is the answer.

#### Dry run

Example 3. Cells are named by their elevation.

| time | On my shore? | Entered | Newly seen |
|---|---|---|---|
| 2 | yes, the start | 2 | 4 and 7 wait |
| 3 | no, cell 3 is not seen yet | none | |
| 4 | yes | 4, then 3 | 3 is entered at once, 8 waits; then 6 waits |
| 5 | no, cell 5 is not seen | none | |
| 6 | yes | 6, then 0 | 0 is entered at once and is the goal: return `6` |

#### Java code

```java title="Approach 5: follow my own lake in flood order (linear time)"
import java.util.ArrayDeque;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int swimInWater(int[][] grid) {
        int n = grid.length, cells = n * n;
        int[] cellAt = new int[cells];                      // cellAt[t]: the cell that floods at time t
        for (int cell = 0; cell < cells; cell++) cellAt[grid[cell / n][cell % n]] = cell;

        boolean[] seen = new boolean[cells];                // on the shore or already entered
        ArrayDeque<Integer> enter = new ArrayDeque<>();     // cells under water, not yet handled
        seen[0] = true;
        for (int time = grid[0][0]; ; time++) {
            if (seen[cellAt[time]]) enter.push(cellAt[time]);   // this shore cell floods now
            while (!enter.isEmpty()) {
                int cell = enter.pop(), r = cell / n, c = cell % n;
                if (cell == cells - 1) return time;
                for (int[] s : STEPS) {
                    int nr = r + s[0], nc = c + s[1];
                    if (nr < 0 || nc < 0 || nr == n || nc == n || seen[nr * n + nc]) continue;
                    seen[nr * n + nc] = true;               // higher cells wait for their time
                    if (grid[nr][nc] < time) enter.push(nr * n + nc);
                }
            }
        }
    }
}
```

#### Time complexity

**O(n²)**. The table takes n² steps. The clock makes at most n² steps. Each cell is entered at most once, with four looks at neighbours. For n = 50 that is at most 2,500 cells and 10,000 looks.

This is linear in the size of the input. In the worst case a correct algorithm must look at essentially all cells, so the order of growth can't be improved.

#### Space complexity

**O(n²)** for the table, the marks and the stack.

## 5. Comparison table

n = number of rows and of columns (at most 50), so there are n² cells. Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Wait one step, then search again | O(n⁴) | O(n⁴), at most 6.25 million cells | O(n²) |
| 2. Binary search for the time | O(n² log n) | O(n² log n) | O(n²) |
| 3. Lowest cell on the shore | O(n² log n) | O(n² log n) | O(n²) |
| 4. Flood in order, union-find | O(n² · α(n²)) | O(n² · α(n²)) | O(n²) |
| 5. Follow my own lake | O(n²) | O(n²) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Wait one step, then search again | Follows the statement; fast enough for n = 50 | Repeats every search | As the first correct solution |
| 2. Binary search for the time | A small change to Approach 1 | Still repeats up to 12 searches | You have written Approach 1 and want it faster |
| 3. Lowest cell on the shore | Short; works for any elevations, also with equal ones | A heap with a logarithm | The answer |
| 4. Flood in order, union-find | No heap; can also answer for other pairs of cells | Needs union-find; needs sorting without the special numbers | Many questions on one grid |
| 5. Follow my own lake | Linear time | Works only because the elevations are 0 to n² − 1 | The interviewer asks for the best bound |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The picture of the shore explains it in two sentences, the code is short, and it doesn't depend on special numbers in the grid.

**Is it optimal?** Not completely. Approach 5 is linear. The difference is a factor of about 11 for n = 50 in the heap operations, and nobody will notice it with 2,500 cells. Mention that the elevations are a permutation, and that this makes the heap unnecessary. Write Approach 5 only if you are asked to.

**When another one is better in practice:** if the same grid gets many questions with different starts and goals, use the order of Approach 4. It treats the whole grid once.

**When to stop:** after Approach 3, with one sentence about the linear version. Use the rest of the time for the correctness argument.

## 7. Interview script: code it and test it

### What I say while coding

> "`seen` means: this cell is in the heap, or it was there before. I set it when I add the cell. That's allowed here, because a cell costs the same from each side."

> "The heap entries are elevation, row and column. I compare the elevations."

> "I don't initialise the time with the elevation of the start. The start goes through the heap like every other cell, and the maximum does the rest."

> "The line with `Math.max` comes before the check for the goal. The goal can be the highest cell of the whole way."

> "There's no condition in the outer loop. The grid is connected, so the goal will come out."

### Testing out loud

**Normal case:** Example 1. Cell 0 comes out, time 0. It adds 1 and 2. Cell 1 comes out, time 1, and adds 3. Cell 2 comes out, time 2, and has nothing new. Cell 3 comes out, time 3: the goal. Returns `3`. Correct.

**One cell:** `[[0]]`. It comes out with time 0 and is the goal. Returns `0`. Correct.

**The start is the highest cell:** `[[3, 2], [0, 1]]`. Cell 3 comes out first, time 3. Then 0 and 1 come out, and the time stays 3. Returns `3`. Correct.

**The goal is the highest cell:** `[[0, 1], [2, 3]]`. Cells 0, 1, 2 and 3 come out in this order. Returns `3`. Correct.

**Neither start nor goal decides:** `[[0, 3], [2, 1]]`. Cell 0 adds 3 and 2. Cell 2 comes out, time 2, and adds 1. Cell 1 is the goal, time 2. Returns `2`. Correct.

**A low cell behind a higher one:** `[[0, 1, 8], [2, 6, 7], [5, 3, 4]]`. Cells 0, 1, 2 and 5 come out, time 5. Then 3 and 4 come out without waiting. Returns `5`. Correct.

**The largest inputs:** n = 50 with the elevations in rising order returns `2499`. In a winding channel, the cells of the channel come out one after the other.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both cells under water, swimming is free, the start counts |
| What a way costs | 3 min | Its highest cell |
| First solution and its cost | 5 min | Search per time, n⁴ = 6.25 million |
| Binary search in one sentence | 2 min | A yes stays a yes |
| The shore and the heap | 7 min | Why the lowest shore cell comes next |
| Code | 8 min | Heap, `seen`, maximum |
| Trace | 4 min | Example 3, and the start as the highest cell |
| Challenges and follow-ups | the rest, about 12 min | Marking early, the linear version |

**Where the time should go:** into two arguments: a way costs its highest cell, and every way out of my area crosses the shore. Everything else follows from them.

**If you get stuck:**

1. Write Approach 1. With n = 50 it is a complete solution. Say its cost, and then improve it.
2. If the clock confuses you, forget it. Look for the way whose highest cell is the lowest.
3. If your answer is too small, check whether you return the elevation of the goal instead of the maximum.

## 9. Interviewer challenges

### About the idea

#### Why may you mark a cell when you see it? In Dijkstra's algorithm, that's a mistake.

**What they are testing:** whether you apply a rule, or know its reason.

**How to reason:** ask whether a second discovery could give a better value.

**What I say:** "Normally the value of a cell depends on the way I came. A later way can be better, so an early mark is a mistake. Here, entering a cell costs its own elevation, from every side. A second discovery would put the same number into the heap. So the first one is enough. Each cell is in the heap at most once, and there are no outdated entries."

**Nuance:** in Path with Minimum Effort the same shortcut is wrong, because there the step has the cost. `[[3, 5], [4, 7]]` read as heights gives 3 instead of 2 with early marks.

#### How do you know that waiting for the lowest shore cell is never a mistake?

**What they are testing:** the correctness of the greedy choice.

**How to reason:** describe what any other plan would have to do.

**What I say:** "The goal is outside of my area. Every way to it has to leave the area, and the first cell outside is a shore cell. The lowest shore cell is the cheapest exit. So before its time, no plan gets out at all. Entering it doesn't take anything away from me: all other shore cells are still there. So the choice can't be wrong."

**Nuance:** the choice may be useless. The lowest cell can lead into a dead end. But it costs nothing, because I would have to wait at least this long for any other exit as well.

### About the details

#### Can the time be lower than the elevation of the start?

**What they are testing:** whether you read "both squares" in the statement.

**How to reason:** take a grid in which the start is the highest cell.

**What I say:** "No. In `[[3, 2], [0, 1]]`, the neighbours of the start are under water early, but I sit on a cell of height 3. I can swim only when both cells are under water. So the answer is 3. In my code, the start is the first cell in the heap, so the time begins with its elevation."

**Nuance:** a search per time that forgets this check returns 1 for this grid.

#### Can you do it without the logarithm?

**What they are testing:** whether you use all guarantees of the statement.

**How to reason:** ask what the heap is for, and whether the order is already known.

**What I say:** "Yes. There are n² different elevations between 0 and n² − 1, so each number appears exactly once. I build a table from time to cell. Then a clock replaces the heap: at time t, I check whether the cell of time t is on my shore. If yes, I enter it, together with all lower cells behind it. Every cell is entered once, so it's O(n²)."

**Nuance:** if the elevations could be equal, the table would need a list per time. That still works when the numbers are small. With elevations up to 10^9 it doesn't, and the heap is the better tool.

## 10. Follow-up questions the interviewer might ask

**"Return the way, and not only the time."**
Store for each cell the neighbour from which it was seen first. Follow these links back from the goal, and reverse the list. All cells on it were taken out of the heap, so none is above the answer. O(n²) more space, the same time.

**"The elevations are not different, and they go up to 10^9."**
Approach 3 works without a change. Equal cells can come out in any order, and the maximum is the same. O(n² log n) time and O(n²) space. Approach 2 needs about 30 searches then.

**"There are q questions with different starts and goals."**
Build the groups as in Approach 4, with union by size and without path halving. Note at each link the time when it was made. The answer for two cells is the largest time on the way between them in this tree. The depth is at most log₂(n²). Total: O((n² + q) · log n) time and O(n²) space.

**"Swimming from cell to cell takes one unit of time."**
Then the arrival at a neighbour is `max(time + 1, elevations of both cells)`. While I'm on my way, the water keeps rising. Waiting is never worth more than arriving early, so Dijkstra's algorithm works with these arrival times: O(n² log n) time and O(n²) space. The length of the way matters now.

**"You may start in any cell of the first row, and the goal is any cell of the last row."**
Put all cells of the first row into the heap at the beginning, and stop at the first cell of the last row that comes out. The bounds stay the same: O(n² log n) time and O(n²) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting steps.** Swimming takes no time. The long way in Example 2 is the best one.
- **Forgetting the start or the goal.** Both must be under water. The answer is at least the larger one of the two.
- **Mixing it up with Path with Minimum Effort.** With the differences between neighbours, Example 1 gives 2 instead of 3, and Example 3 gives 4 instead of 6.
- **Believing that the times come out of the heap in rising order.** The elevations can go down: 4 and then 3 in Example 3. Only the maximum rises.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Returning the elevation of the last cell
> Without the maximum, Example 3 returns `0`, because the goal has the elevation 0. `[[3, 2], [0, 1]]` returns `1`.

> [!MISTAKE] Not checking the start in Approach 1
> If the search begins without a look at the start cell, `[[3, 2], [0, 1]]` returns `1` instead of `3`. Example 3 still gives `6`, so the examples don't show it.

> [!MISTAKE] Stopping when the goal is seen
> The goal still has to flood. In Example 1 it is seen at time 1, and the program returns `1` instead of `3`.

> [!MISTAKE] Merging with dry neighbours in Approach 4
> Without the check `grid[nr][nc] < time`, Example 3 returns `3` instead of `6`.

- **Not entering lower cells at once in Approach 5.** Their time is over, so the clock never calls them again. In Example 3, cell 3 is skipped, and the program runs out of the table with an `ArrayIndexOutOfBoundsException`.
- **Starting the binary search with `high = n * n`.** It is not wrong, but no cell has this elevation. The last possible time is n² − 1.
- **Marking a cell when it is taken out.** The result stays right, but the same cell can enter the heap up to four times.

## 12. Pattern recognition

**The pattern:** a way costs its worst cell, and you look for the way with the best worst cell (a **minimax** path). Grow an area from the start, always over the cheapest cell on its border.

**Signals in the problem statement:**

- A level or a threshold rises, and it opens more and more places.
- Moving is free. Only the threshold matters.
- "The earliest time at which two places are connected."
- All values are different and lie between 0 and the number of cells: a hint that sorting is not needed.

**Related problems in this list:**

- [[nc-path-with-minimum-effort|Path with Minimum Effort]]: the steps have the cost and not the cells, so a cell can get a better value later.
- [[cses-shortest-routes-i|Shortest Routes I]]: the costs are added instead of compared.
- [[cses-road-construction|Road Construction]]: connections appear one after the other, and union-find watches the groups.
- [[nc-rotting-oranges|Rotting Oranges]]: something spreads over a grid, one step per minute.
- [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]]: also a search from a border over elevations.

**Takeaway:** when only the highest cell counts, stay in the water and always enter the lowest cell on your shore.

## 13. 60-second revision card

**Key insight:** the arrival time of a way is its highest cell, including start and goal. To get out of my area, I have to cross the shore, so the lowest shore cell comes next.

**Invariant:** `time` is the largest elevation taken out so far, and all cells next to my area are in the heap.

**Complexity:** O(n² log n) time with a heap, O(n²) with a table from time to cell. O(n²) space.

**Code skeleton:**

```java title="Swim in Rising Water: the core" fragment="public int swimInWater(int[][] grid)"
int n = grid.length, time = 0;
boolean[][] seen = new boolean[n][n];
PriorityQueue<int[]> shore = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
shore.add(new int[] {grid[0][0], 0, 0});
seen[0][0] = true;
while (!shore.isEmpty()) {
    int[] cell = shore.poll();
    int r = cell[1], c = cell[2];
    time = Math.max(time, cell[0]);
    if (r == n - 1 && c == n - 1) return time;
    for (int[] s : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
        int nr = r + s[0], nc = c + s[1];
        if (nr < 0 || nc < 0 || nr == n || nc == n || seen[nr][nc]) continue;
        seen[nr][nc] = true;
        shore.add(new int[] {grid[nr][nc], nr, nc});
    }
}
// never happens: the goal is always reached
return -1;
```

**Main traps:**

- The start counts.
- Return the maximum, not the elevation of the goal.
- The goal must come out of the heap. To see it is not enough.
- Early marks are right here, but not in Path with Minimum Effort.

**What to say in one breath:** "Swimming is free, so a way costs its highest cell. I grow my area from the start. The heap holds the cells around it, and I always enter the lowest one, because every way out crosses this shore. The time is the largest elevation so far. A cell costs the same from each side, so I mark it when I see it. When the goal comes out, I return the time."
