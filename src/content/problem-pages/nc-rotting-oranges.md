---
problemId: nc-rotting-oranges
title: Rotting Oranges
source: neetcode
sourceUrl: https://leetcode.com/problems/rotting-oranges/
difficulty: medium
patterns: [graphs, bfs]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a5-queue, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a box of oranges as a grid. A cell holds `0` if it is empty, `1` for a fresh orange and `2` for a rotten one. In every minute, each fresh orange that has a rotten orange directly above, below, left or right of it becomes rotten too. Diagonal neighbours do not count. Return the number of minutes until no fresh orange is left. If some orange stays fresh forever, return `-1`.

**Example 1**

- Input: `grid = [[2, 1, 1], [1, 1, 0], [0, 1, 1]]`
- Output: `4`
- Why: the rot starts in the top left corner. The orange in the bottom right corner is four steps away from it, so it is the last one.

**Example 2**

- Input: `grid = [[2, 1, 1], [0, 1, 1], [1, 0, 1]]`
- Output: `-1`
- Why: the orange in the bottom left corner has empty cells above it and to its right. The rot cannot get there, because a diagonal step is not possible.

**Example 3**

- Input: `grid = [[0, 2]]`
- Output: `0`
- Why: there is no fresh orange at the beginning, so no time has to pass.

**What the problem statement guarantees**

- The grid has between 1 and 10 rows, and between 1 and 10 columns.
- Every cell is 0, 1 or 2.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. It is short enough to simulate on paper, and the simulation shows the main trap.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw the grid `[[2, 1, 1, 1], [1, 0, 0, 1], [1, 1, 2, 1]]`. There are two rotten oranges.
3. Play minute by minute. Write into each cell the minute in which its orange becomes rotten.
4. In every minute, which oranges can still infect a fresh one? Is it all rotten oranges, or only some?
5. Write the code, then trace it on your grid. The answer is `3`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> An orange that has been rotten for two minutes has nothing left to do. All its neighbours are rotten or empty. So which oranges matter in the next minute?

> [!HINT] Hint 2: the kind of tool you need
> Keep the oranges that became rotten in the last minute in a line. In the next minute, take exactly these out, and put the newly rotten ones at the end of the same line.

> [!HINT] Hint 3: almost the whole plan
> Go over the grid once. Put all rotten oranges into a queue and count the fresh ones. While fresh oranges are left and the queue is not empty: add one minute, remember how many oranges are in the queue, and take out that many. Each fresh neighbour becomes rotten, lowers the count and joins the queue. At the end, return the minutes if the count is 0, and −1 otherwise.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `4`, `-1` and `0` for the three examples
- [ ] It gives `3` for the grid with two rotten oranges
- [ ] An orange that rots in this minute infects nobody before the next minute
- [ ] I do not count one minute too many at the end
- [ ] I can say what happens to a grid with fresh oranges only

## 3. Interview script: understand the problem (≈2 min)

**Me:** In one minute, every rotten orange infects its fresh neighbours in the four directions, and all of that happens at the same time?

**Interviewer:** Yes, at the same time.

**Me:** So an orange that becomes rotten in this minute doesn't infect its own neighbours until the next one.

**Interviewer:** Exactly.

**Me:** Empty cells stop the rot?

**Interviewer:** Yes. It moves only from orange to orange.

**Me:** If there are no fresh oranges at the beginning, I return 0. What about a grid without any orange?

**Interviewer:** There is no fresh orange in it either.

**Me:** So also 0. And with fresh oranges but no rotten one, it's −1. May I change the grid?

**Interviewer:** That's fine.

**Me:** Then let me play one example with two rotten oranges. I write down in which minute each orange becomes rotten.

```text
the grid             minute in which each orange is rotten

2  1  1  1           0  1  2  3
1  .  .  1           1  .  .  2
1  1  2  1           2  1  0  1
```

**Me:** The largest number is 3, so the answer is 3. The orange in the top right corner is the last. The left source needs three steps to it, and the lower one also three. Each number is the distance to the *nearest* rotten orange.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ rows, columns ≤ 10 | At most 100 cells. Every reasonable solution is fast enough, so clean and correct code matters most. |
| Cells are 0, 1 or 2 | Other numbers are free. I could use them as marks. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All oranges infect at the same time | The state at the beginning of a minute decides. New ones must wait. |
| No fresh orange at the beginning gives 0 | The loop must not count a minute when nothing is left to do. |
| The grid may be changed | I can mark a rotten orange in the grid and need no second table. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each row has the same length | The statement gives one number of columns for all rows. |

### Edge cases I will keep in mind

- No fresh orange: `[[0, 2]]`, and the empty cell `[[0]]`.
- Fresh oranges but no rotten one: `[[1]]`.
- A fresh orange behind empty cells: Example 2.
- Two sources from both sides: `[[2, 1, 1, 1, 2]]`, which takes 2 minutes and not 4.

## 4. Think out loud: from first idea to best solution

> "The statement describes a simulation, so I can write it down as it is: look at the whole grid once per minute. That's correct if I separate the old state from the new one. It looks again and again at oranges that have nothing left to do. If I remember which oranges are new, each orange is handled once."

### Approach 1: Simulate the whole grid minute by minute

#### What I say out loud

> "I keep the grid of the current minute and make a copy for the next one. For every fresh orange in the current grid, I check whether a neighbour is rotten. If so, it's rotten in the copy. Then the copy becomes the current grid. I stop when nothing is fresh, or when a minute changes nothing."

#### Intuition

The copy is the important part. All changes of one minute must be decided from the *same* picture. If I write into the grid while I read it, an orange that rots now infects the next one in the same pass:

```text
first row 2 1 1 1, one pass from left to right

with a copy:       2 1 1 1   ->   2 2 1 1      one step per minute
without a copy:    2 1 1 1   ->   2 2 2 2      the rot runs through the row
```

#### Algorithm

1. `now` is the given grid, `minutes = 0`.
2. Copy `now` to `next`. For each fresh orange in `now`, count it, and set it to 2 in `next` if it has a rotten neighbour in `now`.
3. If there was no fresh orange, return `minutes`.
4. If nothing changed, return −1.
5. Continue with `next` and one more minute.

#### Why it is correct

- `now` is the exact state after `minutes` minutes. This is true at the beginning. And `next` follows from `now` by the rule of the statement, applied to all cells at the same time.
- So the first minute without a fresh orange is the answer.
- If a minute changes nothing, the next one starts from the same state and changes nothing either. The fresh oranges stay fresh forever, and −1 is right.
- It ends, because every other minute makes at least one orange rotten.

#### Dry run

`grid = [[2, 1, 1, 1], [1, 0, 0, 1], [1, 1, 2, 1]]`

| minutes | Fresh in `now` | Becomes rotten | `next` |
|---|---|---|---|
| 0 | 8 | (0,1), (1,0), (2,1), (2,3) | `[2,2,1,1] [2,0,0,1] [1,2,2,2]` |
| 1 | 4 | (0,2), (1,3), (2,0) | `[2,2,2,1] [2,0,0,2] [2,2,2,2]` |
| 2 | 1 | (0,3) | `[2,2,2,2] [2,0,0,2] [2,2,2,2]` |
| 3 | 0 | none | return `3` |

#### Java code

```java title="Approach 1: simulate the whole grid minute by minute"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int orangesRotting(int[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        int[][] now = grid;
        for (int minutes = 0; ; minutes++) {
            int[][] next = new int[rows][];                  // the grid one minute later
            for (int r = 0; r < rows; r++) next[r] = now[r].clone();
            int fresh = 0;
            boolean changed = false;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    if (now[r][c] != 1) continue;
                    fresh++;
                    if (hasRottenNeighbour(now, r, c)) {
                        next[r][c] = 2;
                        changed = true;
                    }
                }
            }
            if (fresh == 0) return minutes;
            if (!changed) return -1;                         // fresh oranges are left, and nothing moves
            now = next;
        }
    }

    private static boolean hasRottenNeighbour(int[][] now, int r, int c) {
        for (int[] step : STEPS) {
            int nr = r + step[0], nc = c + step[1];
            if (nr >= 0 && nr < now.length && nc >= 0 && nc < now[0].length && now[nr][nc] == 2) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O((m · n)²)** in the worst case. Each pass looks at all m · n cells, and there can be about as many minutes as oranges if they lie along one long path. On a 10 × 10 grid with a path like a snake, the answer was 54. That took 55 passes, so 5,500 cells. For this limit it is fast enough.

#### Space complexity

**O(m · n)** for the copy. The given grid is not changed.

#### The bridge to the next approach

> "In minute 2 of the example, one single orange changes, and I look at 12 cells to find it. Which cells could change at all? Only neighbours of oranges that became rotten in the minute before. Older rotten oranges have infected all their neighbours already.
>
> So I keep a list of the new ones. In each minute, I handle this list and create the next. Then every orange is in a list once, and the copy isn't needed either: the list says who's allowed to infect in this minute."

### Approach 2: Breadth-first search from all rotten oranges (recommended)

#### What I say out loud

> "All oranges that are rotten at the beginning go into a queue. That's minute 0. In each minute, I take out exactly the oranges that are in the queue at its start. Their fresh neighbours become rotten and join the queue for the next minute. I count the fresh oranges, so I know when I'm done, and whether some are left over."

#### Intuition

One rotten orange spreads in rings. The oranges at distance 1 rot in minute 1, those at distance 2 in minute 2. A search in rings is called **[[a8-bfs|breadth-first search]]** (BFS), and the [[a5-queue|queue]] holds the current ring.

With several rotten oranges, all rings grow at the same time. It is as if there were one extra place in front, connected to every source. This is **[[a8-multi-source-bfs|multi-source BFS]]**, and the only change is that the queue starts with several entries.

```mermaid title="Who infects whom in the dry-run example"
flowchart LR
    S["start"] --> A["(0,0): 0"]
    S --> B["(2,2): 0"]
    A --> C["(1,0): 1"]
    A --> D["(0,1): 1"]
    B --> E["(2,1): 1"]
    B --> F["(2,3): 1"]
    C --> G["(2,0): 2"]
    D --> H["(0,2): 2"]
    F --> I["(1,3): 2"]
    H --> J["(0,3): 3"]
```

Each orange has one arrow pointing to it. (0,3) could also be infected by (1,3) in the same minute, but (0,2) was earlier in the queue.

#### Algorithm

1. Go over the grid once: add rotten oranges to the queue, count fresh ones.
2. While `fresh > 0` and the queue is not empty: add 1 to `minutes`, and remember the size of the queue in `left`.
3. Take out `left` oranges. Each fresh neighbour is set to 2, lowers `fresh` and joins the queue.
4. Return `minutes` if `fresh` is 0, otherwise −1.

#### Why it is correct

- **Invariant:** at the start of each round, the queue holds exactly the oranges that became rotten in minute `minutes`, and the grid shows the state after that minute. At the beginning, these are the sources.
- **One round is one minute:** a fresh orange rots now if it has a rotten neighbour. This neighbour must be from the last minute. If it were older, it would have infected this orange before. So it is enough to look at the queue. And because `left` is fixed before the round, no new orange spreads too early.
- **The end:** if `fresh` gets 0, the last orange became rotten in this minute, so `minutes` is the answer. If the queue gets empty first, nobody can infect anyone any more, and the rest stays fresh.

**The 20-second version to say to the interviewer:**

> "An orange rots at the time of its distance to the nearest rotten one. So I start one breadth-first search from all rotten oranges at once, and one round of the queue is one minute. I mark an orange when it enters the queue, so each one is handled once. A counter of fresh oranges tells me when to stop, and whether the answer is −1. That's linear in the number of cells."

#### Dry run

The same grid. The code tries up, down, left, right.

| minutes | Fresh after it | Queue after it |
|---|---|---|
| 0 (start) | 8 | (0,0), (2,2) |
| 1 | 4 | (1,0), (0,1), (2,1), (2,3) |
| 2 | 1 | (2,0), (0,2), (1,3) |
| 3 | 0 | (0,3) |

`fresh` is 0, so the loop ends, although (0,3) is still in the queue. The method returns `3`. In each row of the table, the queue is one ring of the picture in section 3.

#### Java code

```java title="Approach 2: breadth-first search from all rotten oranges (recommended)"
import java.util.ArrayDeque;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int orangesRotting(int[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        ArrayDeque<int[]> queue = new ArrayDeque<>();        // oranges that have not spread yet
        int fresh = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == 2) queue.add(new int[] {r, c});
                if (grid[r][c] == 1) fresh++;
            }
        }
        int minutes = 0;
        while (fresh > 0 && !queue.isEmpty()) {
            minutes++;
            for (int left = queue.size(); left > 0; left--) {   // only the oranges of the last minute
                int[] cell = queue.remove();
                for (int[] step : STEPS) {
                    int r = cell[0] + step[0], c = cell[1] + step[1];
                    if (r < 0 || r == rows || c < 0 || c == cols || grid[r][c] != 1) continue;
                    grid[r][c] = 2;                          // rotten now, so nobody adds it again
                    fresh--;
                    queue.add(new int[] {r, c});
                }
            }
        }
        return fresh == 0 ? minutes : -1;
    }
}
```

#### Time complexity

**O(m · n)**: one pass to find the sources, and then every orange enters the queue at most once and looks at four neighbours. For 100 cells that is at most 400 looks.

#### Space complexity

**O(m · n)** for the queue. If all oranges are rotten at the beginning, all of them are in it. The method changes the given grid. If that is not allowed, copy it first, which is also O(m · n).

#### The bridge to the next approach

> "That's linear, and I'd stop here. If you ask me for constant extra memory, I need another place for the information 'this one is new'. The queue holds it now. But a cell is an `int`, and only the values 0, 1 and 2 are used. So I can write the minute into the grid itself."

### Alternative: write the minute into the grid

This is useful when the interviewer asks for O(1) extra memory and the grid may be changed. It costs time.

#### What I say out loud

> "I go back to scanning the grid once per minute, but without a copy. An orange that rots in minute t gets the number t + 2. In each pass, only oranges with the number of the last minute spread. New ones get a larger number, so they're ignored until the next pass."

#### Intuition

The in-place version of Approach 1 failed because old and new rotten oranges both looked like a 2. Different numbers separate them again.

```text
start           stamp 2 spreads    stamp 3 spreads    stamp 4 spreads

2  1  1  1      2  3  1  1         2  3  4  1         2  3  4  5
1  .  .  1      3  .  .  1         3  .  .  4         3  .  .  4
1  1  2  1      1  3  2  3         4  3  2  3         4  3  2  3
```

#### Algorithm

1. `stamp = 2`.
2. Go over the grid. Every fresh neighbour of a cell with the value `stamp` gets `stamp + 1`.
3. If something changed, add 1 to `stamp` and repeat.
4. If a 1 is left, return −1. Otherwise return `stamp - 2`.

#### Why it is correct

After the pass with the number `stamp`, the cells with `stamp + 1` are exactly the oranges that rot in minute `stamp − 1`. This is the content of the queue in Approach 2. A new number is larger than the number that is spreading, so it is not used in the same pass. The first pass without a change means that the largest number in the grid is `stamp`, which stands for minute `stamp − 2`.

#### Dry run

The same grid.

| stamp | Newly written | Changed? |
|---|---|---|
| 2 | four cells get 3 | yes |
| 3 | three cells get 4 | yes |
| 4 | (0,3) gets 5 | yes |
| 5 | none | no, stop |

No 1 is left. The method returns 5 − 2 = `3`.

#### Java code

```java title="Alternative: write the minute into the grid"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int orangesRotting(int[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        int stamp = 2;                           // an orange that rots in minute t gets the number t + 2
        while (spread(grid, stamp)) stamp++;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == 1) return -1;
            }
        }
        return stamp - 2;
    }

    /** Lets the oranges with this number spread. True if at least one fresh orange was reached. */
    private static boolean spread(int[][] grid, int stamp) {
        boolean changed = false;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] != stamp) continue;           // rotten for longer, or rotten only now
                for (int[] step : STEPS) {
                    int nr = r + step[0], nc = c + step[1];
                    if (nr < 0 || nr == grid.length || nc < 0 || nc == grid[0].length) continue;
                    if (grid[nr][nc] == 1) {
                        grid[nr][nc] = stamp + 1;
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }
}
```

#### Time complexity

**O((m · n)²)** in the worst case, as in Approach 1: one full pass per minute, and one more at the end.

#### Space complexity

**O(1)** extra memory. The given grid is changed, and it holds numbers larger than 2 afterwards.

## 5. Comparison table

m = rows, n = columns. No approach depends on chance or on hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Simulate minute by minute | O(m · n) per minute | O((m · n)²) | O(m · n) |
| 2. BFS from all rotten oranges | O(m · n) | O(m · n) | O(m · n) |
| Alternative: minute in the grid | O(m · n) per minute | O((m · n)²) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Simulate minute by minute | Follows the statement; keeps the input | Looks at finished cells again; needs a copy | As a start, and to test the others |
| 2. BFS from all rotten oranges | Each orange is handled once | Needs a queue; changes the grid | The answer |
| Alternative: minute in the grid | No extra memory | Slower for long paths; leaves other numbers in the grid | If O(1) extra memory is required |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2.

**Is it optimal?** For time, yes. Every cell has to be read at least once, because a single fresh orange in a corner can change the answer to −1.

**When another one is better in practice:** for a 10 × 10 grid, all three are fast. The alternative is the one to give if the interviewer limits the memory.

**Where to stop:** after Approach 2. Do not spend time on saving memory for 100 cells unless you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "One pass for two things: the sources go into the queue, and I count the fresh oranges."

> "The loop needs both conditions. `fresh > 0` stops me before I count a minute in which nothing happens. The queue check stops me when the rest can't be reached."

> "I take the size of the queue once, at the beginning of the minute. The queue grows while I work, and the new ones belong to the next minute."

> "I set the cell to 2 before I add it to the queue. Otherwise two neighbours could both add it, and the counter would be wrong."

### Testing out loud

**Example 1 (normal case):** 6 fresh oranges, one source. After the four minutes there are 4, 2, 1 and 0 left. Returns `4`. Correct.

**Example 2, one orange is cut off:** the count goes 6, 5, 3, 2, 1. In the fifth minute the last orange in the queue finds nothing. The queue is empty and `fresh` is still 1. Returns `-1`. Correct.

**Example 3, nothing is fresh:** `fresh` is 0, the loop never starts. Returns `0`. Correct. The empty cell `[[0]]` goes the same way.

**No source, `[[1]]`:** the queue is empty, the loop never starts, and `fresh` is 1. Returns `-1`. Correct.

**Two sources, `[[2, 1, 1, 1, 2]]`:** minute 1 reaches the second and the fourth cell, minute 2 the middle. Both sources' neighbours try to infect it. The first one sets it to 2, the second one finds a 2 and does nothing. Returns `2`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Same time, no diagonals, when 0 and when −1 |
| Play an example | 3 min | Two sources, minute per cell |
| Simulation and its waste | 4 min | The copy, and why old oranges do not matter |
| Code the search | 8 min | Count, queue, rounds, result |
| Trace | 5 min | Two sources, one unreachable orange, nothing fresh |
| Challenges and follow-ups | 20 min | Memory, other rules, a very large grid |
| Reserve | 3 min | |

**Where the time should go:** into the meaning of one round. Say in a sentence what the queue holds at the beginning of a minute. Then the borders of the loop follow from it.

**If you get stuck:**

1. Write the simulation with a copy. It is correct for these limits, and you can improve it.
2. If the answer is one too large, look at the last round. Is there still a fresh orange when you add the minute?
3. If the answer is too small, check whether new oranges spread in the same minute.

## 9. Interviewer challenges

### About the idea

#### Why do you put all rotten oranges into the queue at the start? You could run one search per rotten orange.

**What they are testing:** whether you understand the search from many sources.

**How to reason:** say what one search per source would compute, and what is needed.

**What I say:** "One search per source gives me the distance to each source, and I'd have to keep the smallest one per cell. That's correct, but it costs O(m · n) per source, and there can be m · n sources. If all start together, the first one that reaches an orange is the nearest. That's one search in total."

**Nuance:** if you use only one of the sources and forget the others, the example with two sources gives 5 instead of 3.

#### Would depth-first search work?

**What they are testing:** whether you connect time with distance.

**How to reason:** depth-first search follows one path to its end. When it reaches an orange, it may have taken a detour.

**What I say:** "Not with a plain visited mark, because the first visit may come over a long way. I could store the best minute per cell, and go on whenever I find a smaller one. That's correct, but cells are visited several times. Breadth-first search gives the smallest minute at the first visit."

**Nuance:** if the question was only *whether* all oranges rot, depth-first search would be equally good.

#### How large can the answer get?

**What they are testing:** whether you can find the worst case yourself, without a formula at hand.

**How to reason:** each minute makes at least one orange rotten. So look for a grid in which it is exactly one per minute.

**What I say:** "With one source and k fresh oranges, the answer is at most k, because in every minute at least one orange must rot. That happens if the oranges lie along one long path. I can build such a path with rows that are connected at alternating ends:"

```text
2  1  1  1  1        0   1   2   3   4
.  .  .  .  1        .   .   .   .   5
1  1  1  1  1       10   9   8   7   6
1  .  .  .  .       11   .   .   .   .
1  1  1  1  1       12  13  14  15  16
```

"Here there are 16 fresh oranges and the answer is 16. For a 10 by 10 grid, the same drawing gives 54. A full 10 by 10 grid with one source in a corner needs only 18 minutes, since the rot can take the direct way."

**Nuance:** this is the case where the simulation is slow, because it looks at the whole grid to find one orange per minute. In a full grid with a few sources, the simulation needs few passes and is not much worse than the search.

### About the details

#### What goes wrong without the counter of fresh oranges?

**What they are testing:** whether you know why the loop ends where it ends.

**How to reason:** run the loop until the queue is empty, and look at the last round.

**What I say:** "The last oranges in the queue get a round of their own, in which nothing happens. So the minutes are one too many: 5 instead of 4 for the first example. I'd have to subtract one, but not if there was no rotten orange at all. And I'd need a second pass over the grid to look for fresh ones. The counter handles both."

**Nuance:** another way is to store the minute with each orange in the queue, and return the minute of the last one taken out.

#### Can you do it without changing the grid?

**What they are testing:** whether you noticed the side effect.

**How to reason:** the grid is used as a visited mark. Move this mark somewhere else.

**What I say:** "Yes. I copy the grid first, or use a `boolean` table for the oranges that are rotten by now. It's O(m · n) memory, which the queue may need anyway."

**Nuance:** in real code, I would write in the comment of the method that it changes its argument, or avoid it.

## 10. Follow-up questions the interviewer might ask

**"The rot also spreads diagonally."**
Use eight directions instead of four. Nothing else changes. O(m · n) time and space.

**"Return the minute for every orange."**
Write `minutes` into a second table when an orange enters the queue. Oranges that are never reached keep −1. O(m · n). [[nc-walls-and-gates|Walls And Gates]] is this question.

**"Which orange can I remove so that the rot takes longest?"**
Try each orange and run the search again: O((m · n)²) time. For 100 cells that is about 10,000 cell visits. For large grids it needs a better idea.

**"Some oranges resist: they need k minutes next to a rotten one."**
Now the steps have different lengths, so rounds are not enough. If the time counts from the first rotten neighbour, use [[a8-dijkstra|Dijkstra's algorithm]] with a priority queue: O(m · n · log(m · n)).

**"After how many minutes is half of the fruit rotten?"**
Compute the target count first. In the search, stop at the end of the first round in which the number of rotten oranges reaches it. If the queue runs empty before that, return −1. O(m · n) time and space.

**"The grid does not fit into memory."**
If one minute at a time is fine, stream the grid row by row. For the new state of a row you need the old state of the row above, the row itself and the row below. So three rows are enough, at the cost of one pass over the file per minute.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

> [!MISTAKE] Letting new oranges spread in the same minute
> If you scan the grid and write the 2 into the same grid, an orange that rots now infects the cells that come later in the same pass. The example with two sources returns `1` instead of `3`, and Example 1 returns `1` instead of `4` (verified). Use a copy, a queue with rounds, or different numbers per minute.

- **Starting from one rotten orange only.** The example with two sources then returns `5` instead of `3` (verified).
- **Forgetting the oranges that stay fresh.** Without the check at the end, Example 2 returns `5` instead of `-1` (verified).

### Implementation mistakes

- **Counting one minute too many.** With `while (!queue.isEmpty())` alone, Example 1 returns `5` instead of `4`, and Example 3 returns `1` instead of `0` (verified).
- **Using `queue.size()` as the limit of a counting loop.** In `for (int i = 0; i < queue.size(); i++)` the size changes while oranges are removed and added. `[[0, 1, 0], [2, 2, 0]]` returns `2` instead of `1` (verified). The first example still gives the right result by luck. Read the size once.
- **Marking an orange when it leaves the queue.** Two neighbours can add the same orange, and `fresh` is lowered twice. The example with two sources then returns `2` instead of `3`, and Example 1 returns `-1` instead of `4` (verified).
- **In the version with stamps, testing for "2 or larger" instead of the current stamp.** That brings the first mistake back: the result is `1` instead of `3` (verified).

## 12. Pattern recognition

**The pattern:** something spreads from several places at the same speed, and you ask when it has reached everything. One breadth-first search with all sources in the queue, and one round per unit of time.

**Signals in the problem statement:**

- "Every minute", "each day", "at the same time".
- Several starting places of the same kind.
- A grid with neighbours in four directions.
- "Until everything is …", with a special answer if that never happens.

**Related problems in this list:**

- [[nc-walls-and-gates|Walls And Gates]]: the same search, but each cell wants its own number.
- [[cses-monsters|Monsters]]: several monsters spread, and a player must be faster than they are.
- [[nc-open-the-lock|Open The Lock]]: rounds of the queue count turns of a lock.
- [[cses-labyrinth|Labyrinth]]: one source, and the way must be printed.
- [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]]: searches that start from a whole border.

**Takeaway:** if things happen at the same time, handle them in rounds, and fix who belongs to a round before it starts.

## 13. 60-second revision card

**Key insight:** an orange rots in the minute that equals its distance to the nearest rotten orange. One breadth-first search from all of them finds these distances.

**Invariant:** at the start of a round, the queue holds exactly the oranges that became rotten in the last minute.

**Complexity:** O(m · n) time and space.

**Code skeleton:**

```java title="Rotting Oranges with rounds" fragment="public int orangesRotting(int[][] grid)"
int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
ArrayDeque<int[]> queue = new ArrayDeque<>();
int fresh = 0, minutes = 0;
for (int r = 0; r < grid.length; r++) {
    for (int c = 0; c < grid[0].length; c++) {
        if (grid[r][c] == 2) queue.add(new int[] {r, c});
        if (grid[r][c] == 1) fresh++;
    }
}
while (fresh > 0 && !queue.isEmpty()) {                  // stop when nothing fresh is left
    minutes++;
    for (int left = queue.size(); left > 0; left--) {    // one minute = one ring
        int[] cell = queue.remove();
        for (int[] step : steps) {
            int r = cell[0] + step[0], c = cell[1] + step[1];
            if (r < 0 || r == grid.length || c < 0 || c == grid[0].length || grid[r][c] != 1) continue;
            grid[r][c] = 2;
            fresh--;
            queue.add(new int[] {r, c});
        }
    }
}
return fresh == 0 ? minutes : -1;
```

**Main traps:**

- New oranges wait until the next minute.
- `fresh > 0` in the loop condition, or you count one minute too many.
- `fresh > 0` after the loop means −1.
- Mark an orange when it enters the queue.

**What to say in one breath:** "I put all rotten oranges into a queue and count the fresh ones. Each round of the queue is one minute: I take out the oranges of the last minute, and their fresh neighbours become rotten and join the queue. When no fresh orange is left, I return the minutes. If the queue runs empty before that, some orange can't be reached, and I return minus one."
