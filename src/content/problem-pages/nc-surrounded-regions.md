---
problemId: nc-surrounded-regions
title: Surrounded Regions
source: neetcode
sourceUrl: https://leetcode.com/problems/surrounded-regions/
difficulty: medium
patterns: [graphs, grid, flood-fill, bfs, dfs, boundary-search]
relatedLessons: [a8-connected-components, a8-multi-source-bfs, a8-bfs, a8-union-find]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a board of letters. Every cell is `'X'` or `'O'`. Cells with an O that lie directly above, below, left or right of each other form a region.

A region is **surrounded** if none of its cells lies on the edge of the board. Capture all surrounded regions: change every O in them to X. Regions with at least one cell on the edge stay as they are.

Change the board itself. The method returns nothing.

**Example 1**

- Input and board afterwards:

```text
X X X X         X X X X
X O O X         X X X X
X X O X         X X X X
X O X X         X O X X
```

- Why: the three O cells in the middle form one region, and none of them is on the edge. The O in the bottom row is on the edge, so it stays. It touches the other region only at a corner, so it does not belong to it.

**Example 2**

- Input: `board = [["X"]]`
- Board afterwards: `[["X"]]`
- Why: there is no O.

**What the problem statement guarantees**

- The board has 1 to 200 rows and 1 to 200 columns.
- Every cell is `'X'` or `'O'`.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The rule sounds simple, but it is about a whole region and not about a single cell. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw a 5 × 5 board with a region in the middle and one that has a long arm to the edge. Capture by hand.
3. Watch how you decide that a cell may stay.
4. Write a first version, then ask whether you can decide for many cells at once.

> [!HINT] Hint 1: a small nudge
> Look at one O in the middle of the board. Are its four neighbours enough to decide whether it is captured? What else do you have to know?

> [!HINT] Hint 2: the kind of tool you need
> It is hard to prove that a region is enclosed, because you must see all of it. The opposite is easier: a cell stays if you can walk from it to the edge over O cells. Where could you start to find all such cells together?

> [!HINT] Hint 3: almost the whole plan
> Go once around the edge. From every O there, visit all connected O cells and give them a third letter that means "safe". Afterwards, an O without this mark cannot be connected to the edge. Turn it into X, and turn the third letter back into O.

**Check yourself before revealing the walkthrough**

- [ ] My code gives the right board for Example 1
- [ ] An O that is not on the edge but connected with it stays
- [ ] Boards with one or two rows do not change at all
- [ ] After my method, the board contains only X and O

## 3. Interview script: understand the problem (≈3 min)

**Me:** I change every O that is enclosed by X. "Enclosed" is about the whole region: if one cell of the region is on the edge, the whole region stays?

**Interviewer:** Exactly.

**Me:** Are cells connected over corners?

**Interviewer:** No, only over sides.

**Me:** And you want the board changed in place. Does that forbid extra memory?

**Interviewer:** No. The result has to be in the same array. But I'd like to hear how much extra memory you use.

**Me:** Fine. While I work, may I write a third letter into the board, if it's gone at the end?

**Interviewer:** Yes. Nobody looks at the board before you return.

**Me:** Good, that may save a second array. I'll draw a board.

> `X X X X X`
>
> `X O O X X`
>
> `X X O X O`
>
> `X O X O O`
>
> `X O X X X`

**Me:** The region at the top left has three cells: (1, 1), (1, 2), (2, 2). None is on the edge, so it's captured. On the right there is a region with (2, 4), (3, 4) and (3, 3). The first two are on the edge. So (3, 3) stays too, although it isn't on the edge itself. At the bottom, (4, 1) is on the edge and saves (3, 1).

**Interviewer:** (2, 2) and (3, 3) touch at a corner.

**Me:** That doesn't count, so (3, 3) can't save (2, 2). What I notice: for the cells that stay, I looked for a connection to the edge. That is one kind of question I could ask from the other side.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 200 × 200 = 40,000 cells | One visit per cell is instant. A search per cell can reach about 10^9 steps. |
| One region may have 40,000 cells | A recursion may go 40,000 calls deep. |
| Only `'X'` and `'O'` | Any third letter is free to use as a mark. |
| The board is changed in place | The method returns nothing. Replacing the array by a new one would not reach the caller. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Corners do not connect | Four steps per cell. |
| Extra memory is allowed, less is better | I can start with an array of marks and improve later. |
| A temporary third letter is fine | The board can hold the marks itself, if I clean up. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only one thread uses the board | Otherwise somebody could see the third letter in between. |

### Edge cases I will keep in mind

- One cell, X or O: it is on the edge, nothing changes.
- One row or one column, or a 2 × 2 board: every cell is on the edge.
- One O in the middle of a 3 × 3 board: captured.
- A region that reaches the edge only over a long arm.
- O cells around an X, all of them on the edge.
- O cells that touch the edge region only at a corner: captured.

## 4. Think out loud: from first idea to best solution

> "The rule for one cell: it stays if there is a way over O cells to the edge. So I could search such a way for every O. That repeats a lot. Next idea: visit each region once, note whether it touches the edge, and capture it if not. That is linear, but I need marks and a list of cells. Then I turn the question around and start at the edge. Everything I reach is safe, and all other O cells can go, without looking at regions at all."

### Approach 1: Search a way to the edge for every O (too slow)

#### What I say out loud

> "For each O, I start a search over connected O cells. If I reach a cell on the edge, this O stays. If the search ends without the edge, I write X. Then the next O."

#### Intuition

This asks the question of the statement for one cell at a time.

```text
X X X X X       start (1,1): visits (1,1) (1,2) (2,2), no edge: X
X O O X X       start (3,3): visits (3,3) (3,4), edge: stays
X X O X O
X O X O O
X O X X X
```

There is a trap to think about. The board changes while we work. When (1, 1) is already X, does the search from (1, 2) still give the right answer? Yes: the region can only become smaller, and a cell of an enclosed region never gets a way to the edge by losing neighbours. The proof below covers the other direction as well.

#### Algorithm

1. Go through all cells. For each O, run a BFS over O cells with fresh marks.
2. If a visited cell is on the edge, stop: the O stays.
3. If the queue runs empty, write X into the start cell.

#### Why it is correct

- **A cell with a way to the edge stays.** All cells on this way have a way to the edge themselves. By this argument, none of them is ever changed. So the way is still complete when we search it.
- **A cell without a way is captured.** Changing O to X removes ways and never creates one. So the search fails, whenever it takes place.

#### Dry run

The board from the interview.

| Start | Cells visited, in order | Result |
|---|---|---|
| (1, 1) | (1, 1), (1, 2), (2, 2) | no edge: write X |
| (1, 2) | (1, 2), (2, 2) | no edge: write X |
| (2, 2) | (2, 2) | no edge: write X |
| (2, 4) | (2, 4) | on the edge: stays |
| (3, 1) | (3, 1), (4, 1) | edge: stays |
| (3, 3) | (3, 3), (3, 4) | edge: stays |
| (3, 4) | (3, 4) | on the edge: stays |
| (4, 1) | (4, 1) | on the edge: stays |

The board afterwards: `XXXXX`, `XXXXX`, `XXXXO`, `XOXOO`, `XOXXX`.

#### Java code

```java title="Approach 1: search a way to the edge for every O (only for small boards)"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public void solve(char[][] board) {
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (board[r][c] == 'O' && !reachesEdge(board, r, c)) {
                    board[r][c] = 'X';
                }
            }
        }
    }

    /** Walks over O cells from (startRow, startCol). True as soon as one of them is on the edge. */
    private static boolean reachesEdge(char[][] board, int startRow, int startCol) {
        int rows = board.length, cols = board[0].length;
        boolean[][] seen = new boolean[rows][cols];
        Queue<int[]> queue = new ArrayDeque<>();
        seen[startRow][startCol] = true;
        queue.add(new int[] {startRow, startCol});
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            if (cell[0] == 0 || cell[0] == rows - 1 || cell[1] == 0 || cell[1] == cols - 1) {
                return true;
            }
            for (int[] step : STEPS) {           // not on the edge, so all four neighbours exist
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (board[r][c] == 'O' && !seen[r][c]) {
                    seen[r][c] = true;
                    queue.add(new int[] {r, c});
                }
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(N²)** for N = rows · cols: up to N searches with up to N visits each.

The worst case is one large region inside a frame of X. The first search visits all k cells of it and captures one, the next visits k − 1, and so on. That is k(k + 1) / 2 visits. On a 50 × 50 board, k is 2304, and I counted 2,655,360 visits. On a 200 × 200 board, k is 39,204, which gives about 770 million visits with four neighbours each. By the rough guide of 10^8 simple operations per second, that takes many seconds.

#### Space complexity

**O(N)**: the marks and the queue of one search.

#### The bridge to the next approach

> "The first search visited the complete region and found no edge. At this moment I know the answer for all of its cells, not only for the start. But I write one X and forget the rest. So I should handle the region as a whole: collect its cells, note whether one is on the edge, and then decide once."

### Approach 2: Handle each region once

#### What I say out loud

> "One shared array of marks. At each new O, I collect the whole region in a list. On the way, I note if any cell is on the edge. When the region is complete and the note says no, I go through the list and write X."

#### Intuition

This is the usual way to visit connected areas, called **flood fill**. (See [[a8-connected-components|Connected Components]].) The question per region is yes or no: does it touch the edge?

| Region | Cells | Touches the edge | Action |
|---|---|---|---|
| 1 | (1, 1), (1, 2), (2, 2) | no | capture |
| 2 | (2, 4), (3, 4), (3, 3) | yes | keep |
| 3 | (3, 1), (4, 1) | yes | keep |

The list has two jobs. It is the queue of the search: an index moves through it while new cells are added at the end. And it remembers the cells for the capture.

It is important to **finish the region even if the edge was found**. Otherwise some of its cells stay without a mark. They look like a new region later, one that may not touch the edge any more.

#### Algorithm

1. For each O without a mark, start a new list with this cell.
2. Go through the list by index. For each cell, look at the four neighbours. If one is outside the board, the region is on the edge. If one is an O without a mark, mark it and append it.
3. After the last cell: if the region is not on the edge, write X into all cells of the list.

#### Why it is correct

The list contains exactly the cells of one region, by the usual argument for a flood fill. A cell is on the edge exactly when one of its four neighbours is outside. All four neighbours of every cell are checked, so `onEdge` is right for the whole region. The capture starts only after the region is complete.

#### Dry run

The board from the interview.

| Start | List at the end | onEdge | Action |
|---|---|---|---|
| (1, 1) | (1, 1), (1, 2), (2, 2) | false | write three X |
| (2, 4) | (2, 4), (3, 4), (3, 3) | true: right of (2, 4) is outside | none |
| (3, 1) | (3, 1), (4, 1) | true: below (4, 1) is outside | none |

All other O cells are marked when the loops reach them.

#### Java code

```java title="Approach 2: handle each region once"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public void solve(char[][] board) {
        boolean[][] seen = new boolean[board.length][board[0].length];
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (board[r][c] == 'O' && !seen[r][c]) {
                    handleRegion(board, seen, r, c);
                }
            }
        }
    }

    /** Collects the whole region of (startRow, startCol), then captures it if no cell is on the edge. */
    private static void handleRegion(char[][] board, boolean[][] seen, int startRow, int startCol) {
        int rows = board.length, cols = board[0].length;
        List<int[]> region = new ArrayList<>();  // the cells found so far; also the queue
        boolean onEdge = false;
        seen[startRow][startCol] = true;
        region.add(new int[] {startRow, startCol});
        for (int next = 0; next < region.size(); next++) {
            int[] cell = region.get(next);
            for (int[] step : STEPS) {
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (r < 0 || r == rows || c < 0 || c == cols) {
                    onEdge = true;               // a step left the board, so this cell is on the edge
                } else if (board[r][c] == 'O' && !seen[r][c]) {
                    seen[r][c] = true;
                    region.add(new int[] {r, c});
                }
            }
        }
        if (!onEdge) {
            for (int[] cell : region) {
                board[cell[0]][cell[1]] = 'X';
            }
        }
    }
}
```

#### Time complexity

**O(N)**. Each cell enters a list at most once, checks four neighbours, and is overwritten at most once.

#### Space complexity

**O(N)**: the marks, and the list of the current region.

#### The bridge to the next approach

> "This is linear. But I collect every region, only to find out for many of them that they stay. And I can't decide anything before a region is complete. Look at it from the edge. A cell stays exactly if it's connected with an O on the edge. So if I start at the edge and spread from there, I find all cells that stay, and nothing else. For all other O cells I don't need to know their region. And the third letter in the board can be the mark, so the array and the list disappear."

### Approach 3: Mark from the edge, with recursion (only for small boards)

#### What I say out loud

> "I go around the edge. From every O there, I walk to all connected O cells and write an S for safe. Then I go over the board once: S becomes O again, and everything else becomes X."

#### Intuition

There are two kinds of O: those with a way to the edge and those without. The first kind is easy to find by starting at the edge. What is left must be the second kind.

```text
the board         after marking       after the last pass

X X X X X         X X X X X           X X X X X
X O O X X         X O O X X           X X X X X
X X O X O         X X O X S           X X X X O
X O X O O         X S X S S           X O X O O
X O X X X         X S X X X           X O X X X
```

In the middle picture, every O that is still an O is enclosed. No region had to be examined for that.

The steps of the walk are tried in the order up, down, left, right. The numbers show when each cell gets its S:

```text
. . . . .         1  (2,4)   start on the right edge
. o o . .         2  (3,4)   down from 1
. . o . 1         3  (3,3)   left from 2
. 5 . 3 2         4  (4,1)   start on the bottom edge
. 4 . . .         5  (3,1)   up from 4
```

The cells with a small o are never visited by the walk.

#### Algorithm

1. Call `keep` for every cell of the left and right column, and for every cell of the top and bottom row.
2. `keep(r, c)`: return if the cell is outside or not an O. Otherwise write S and call `keep` for the four neighbours.
3. Go over the board. Write O where an S is, and X everywhere else.

#### Why it is correct

- **Every S has a way to the edge:** a walk starts on the edge and moves only from O to neighbouring O. So S cells must stay O.
- **Every cell with a way to the edge gets an S:** follow the way from the edge cell. The edge cell gets an S. Each S cell calls `keep` for its neighbours, so the next cell on the way gets an S too, and so on.
- **The remaining O cells** have no way to the edge, so their regions are surrounded.
- **The last pass** decides each cell from its own letter: S becomes O, O becomes X, X stays X.

#### Dry run

The board from the interview. Calls that start on an X return at once and are left out.

| Edge cell | Calls that write an S, in order | Rows of the board afterwards |
|---|---|---|
| (2, 4), right edge | (2, 4), (3, 4), (3, 3) | `XXXXX` `XOOXX` `XXOXS` `XOXSS` `XOXXX` |
| (3, 4), right edge | none, it is an S already | the same |
| (4, 1), bottom edge | (4, 1), (3, 1) | `XXXXX` `XOOXX` `XXOXS` `XSXSS` `XSXXX` |
| last pass | | `XXXXX` `XXXXX` `XXXXO` `XOXOO` `XOXXX` |

The deepest point has three open calls: (2, 4), (3, 4), (3, 3).

#### Java code

```java title="Approach 3: mark from the edge, with recursion (only for small boards)"
class Solution {
    public void solve(char[][] board) {
        int rows = board.length, cols = board[0].length;
        for (int r = 0; r < rows; r++) {         // left and right edge
            keep(board, r, 0);
            keep(board, r, cols - 1);
        }
        for (int c = 0; c < cols; c++) {         // top and bottom edge
            keep(board, 0, c);
            keep(board, rows - 1, c);
        }
        for (char[] row : board) {
            for (int c = 0; c < cols; c++) {
                row[c] = row[c] == 'S' ? 'O' : 'X';   // safe cells come back, all others are X
            }
        }
    }

    /** Marks every O that can be reached from (r, c) as safe. */
    private static void keep(char[][] board, int r, int c) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length || board[r][c] != 'O') {
            return;
        }
        board[r][c] = 'S';
        keep(board, r - 1, c);
        keep(board, r + 1, c);
        keep(board, r, c - 1);
        keep(board, r, c + 1);
    }
}
```

#### Time complexity

**O(N)**. Each O gets an S at most once and makes four calls then. The edge adds 2 · (rows + cols) calls, and the last pass takes N steps.

#### Space complexity

**O(N) on the call stack** in the worst case, and no arrays. On a board that is all O, the walk goes down one column and up the next, so the depth is the number of cells.

I tried such boards with OpenJDK 17 and default settings on my laptop. 150 × 150 worked. 200 × 200, the largest size in this problem, ended with a `StackOverflowError`. The limit is different on other machines and with other settings.

#### The bridge to the next approach

> "The plan is as good as it gets: one walk from the edge, one pass over the board, marks inside the board. Only the call stack is a risk. So the waiting cells go into a queue. The method `keep` stays almost the same: it checks, writes the S, and puts the cell into the queue instead of calling itself."

### Approach 4: Mark from the edge, with a queue (recommended)

#### What I say out loud

> "First all O cells on the edge get an S and go into the queue. Then I take cells out and offer their four neighbours to the same method. Everything that is an O gets an S and goes in. When the queue is empty, one pass cleans up."

#### Intuition

All edge cells start together, so this is a **multi-source BFS**. (See [[a8-multi-source-bfs|Multi-Source BFS]].) You can imagine water that comes in from all open places on the edge and spreads over the O cells. What stays dry is captured.

```text
queue at the start                 after (3,4)        after (4,1)

(2,4) (3,4) (4,1)                  (4,1) (3,3)        (3,3) (3,1)

X X X X X                          X X X X X          X X X X X
X O O X X                          X O O X X          X O O X X
X X O X S                          X X O X S          X X O X S
X O X O S                          X O X S S          X S X S S
X S X X X                          X S X X X          X S X X X
```

The method `keep` is the only place that writes an S and the only place that adds to the queue. So both always happen together.

#### Algorithm

1. `keep(r, c)`: if the cell is inside and an O, write S and add it to the queue.
2. Call `keep` for all cells on the four edges.
3. While the queue is not empty: take a cell out and call `keep` for its four neighbours.
4. Last pass: S becomes O, everything else becomes X.

#### Why it is correct

**Invariant:** a cell is an S exactly when it has entered the queue, and every S has a way over O cells of the original board to the edge.

When the queue is empty, all neighbours of all S cells have been offered to `keep`. So no O is next to an S any more. An O with a way to the edge would have such a place somewhere on its way: the way ends at an edge cell, which is an S. So the remaining O cells have no way to the edge, and they are the ones to capture.

**The 20-second version to say to the interviewer:**

> "An O survives exactly if it's connected with an O on the edge. So I start a BFS from all O cells on the edge and mark everything I reach with an S. After that, each O that is left is surrounded. One pass turns O into X and S back into O. Every cell is handled a constant number of times, and the only extra memory is the queue."

#### Dry run

The board from the interview.

| Step | Queue afterwards | What happened |
|---|---|---|
| edges | (2, 4), (3, 4), (4, 1) | the three O cells on the edge get an S |
| take (2, 4) | (3, 4), (4, 1) | up and left are X, down is an S, right is outside |
| take (3, 4) | (4, 1), (3, 3) | left is an O: (3, 3) gets an S |
| take (4, 1) | (3, 3), (3, 1) | up is an O: (3, 1) gets an S |
| take (3, 3) | (3, 1) | nothing new: (2, 3) and (3, 2) are X |
| take (3, 1) | empty | nothing new |
| last pass | | (1, 1), (1, 2), (2, 2) become X, five S become O |

#### Java code

```java title="Approach 4: mark from the edge, with a queue (recommended)"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public void solve(char[][] board) {
        int rows = board.length, cols = board[0].length;
        Queue<int[]> queue = new ArrayDeque<>();
        for (int r = 0; r < rows; r++) {         // left and right edge
            keep(board, queue, r, 0);
            keep(board, queue, r, cols - 1);
        }
        for (int c = 0; c < cols; c++) {         // top and bottom edge
            keep(board, queue, 0, c);
            keep(board, queue, rows - 1, c);
        }
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            for (int[] step : STEPS) {
                keep(board, queue, cell[0] + step[0], cell[1] + step[1]);
            }
        }
        for (char[] row : board) {
            for (int c = 0; c < cols; c++) {
                row[c] = row[c] == 'S' ? 'O' : 'X';   // safe cells come back, all others are X
            }
        }
    }

    /** If (r, c) is an O, marks it as safe and puts it into the queue. */
    private static void keep(char[][] board, Queue<int[]> queue, int r, int c) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length || board[r][c] != 'O') {
            return;
        }
        board[r][c] = 'S';
        queue.add(new int[] {r, c});
    }
}
```

#### Time complexity

**O(N)** for N = rows · cols. Going around the edge takes 2 · (rows + cols) calls. Each cell enters the queue at most once and offers four neighbours. The last pass takes N steps. For 40,000 cells that is about 200,000 steps.

#### Space complexity

**O(N)** as a safe bound for the queue. There is no array of marks. On a 200 × 200 board that is all O, at most 795 cells were waiting after a step of the loop. Before the first step, all 796 edge cells are in the queue.

## 5. Comparison table

N = rows · cols. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search a way for every O | O(N²) | O(N²) | O(N) |
| 2. Handle each region once | O(N) | O(N) | O(N) |
| 3. Mark from the edge, recursion | O(N) | O(N) | O(N) on the call stack |
| 4. Mark from the edge, queue | O(N) | O(N) | O(N) for the queue |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search a way for every O | Follows the question for one cell | Finds the same answer again for each cell of a region | As the baseline |
| 2. Handle each region once | Linear; the regions are known, so they can be counted or measured | Marks and a list; must finish a region before deciding | If the task also asks something about each region |
| 3. Mark from the edge, recursion | Shortest code, no arrays | 40,000 nested calls on an open board | Small boards |
| 4. Mark from the edge, queue | Linear and safe; visits no surrounded region | A third letter in the board while it runs | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If you write the recursion of Approach 3 first, that is fine. Mention that 200 × 200 cells may be too deep, and offer the queue.

**Is it optimal?** Yes, in time. In the worst case, an algorithm must look at essentially every cell, because one X or O can open or close the way to the edge.

**When Approach 2 is better:** if you need facts about the regions, for example how many were captured or how large the largest one was. The search from the edge never sees the captured regions as units.

**When to stop:** after Approach 4 and its trace. The queue can be replaced by an array of ints, but that does not change anything important.

## 7. Interview script: code it and test it

### What I say while coding

> "The helper `keep` gets the board, the queue and a position. It checks the bounds first, then whether it's an O. If so, it writes an S and adds the cell."

> "I call it for the first and last column in one loop and for the first and last row in another. The corners are offered twice. The second time they are an S, so nothing happens."

> "The BFS is short now: take a cell, offer the four neighbours to `keep`."

> "In the last pass I decide by the letter: S becomes O, everything else becomes X. I do it in one step per cell. If I did it in two passes, the order would matter."

> "The method returns nothing. The board is changed."

### Testing out loud

**Normal case:** the board from the interview. The edges give (2, 4), (3, 4) and (4, 1). They reach (3, 3) and (3, 1). The three cells at the top left become X. Correct.

**One cell:** `[["O"]]`. It is on the edge, gets an S, and becomes O again. For `[["X"]]` nothing happens. Correct.

**One row:** `[["X", "O", "X"]]`. The O is in the top row, which is also the bottom row. It stays. A column behaves the same way. Correct.

**2 × 2 of O:** all four cells are on the edge and stay. Correct.

**One O in the middle:** `XXX`, `XOX`, `XXX`. No O on the edge, so the queue is empty from the start. The last pass writes X. Correct.

**Long arm:** in the board from the interview, (3, 1) is not on the edge but reaches it over (4, 1). It stays. Correct.

**A ring of O around an X:** `OOO`, `OXO`, `OOO`. All O cells are on the edge and stay. The X stays an X. Correct.

**Corner contact:** `OXX`, `XOX`, `XXO`. (0, 0) and (2, 2) are on the edge. (1, 1) touches both only at corners. It has no O next to it and becomes X. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Region or cell, corners, in place, third letter |
| Example by hand | 3 min | One enclosed region, one with an arm to the edge |
| Slow solution | 2 min | A search per O, O(N²) |
| Improve | 5 min | Per region, then from the edge |
| Code | 8 min | `keep`, edges, BFS, last pass |
| Trace | 5 min | Arm to the edge, corner contact, one row |
| Challenges and follow-ups | the rest, about 19 min | Why from the edge, order of the last pass, memory |

**Where the time should go:** into the change of direction. Write down both sentences: "captured: no way to the edge" and "safe: a way to the edge". The second one tells you where to start.

**If you get stuck:**

1. Solve the question for one cell: is there a way to the edge? You then have Approach 1.
2. If you start by looking at the four neighbours of a cell only, test two O cells next to each other in the middle. The check fails, and you see why the region matters.
3. If you do not see the start from the edge, write Approach 2. It has the same time complexity.
4. If you are afraid to mix up the letters, use a `boolean[][] safe` instead of the S. That costs O(N) memory and is easy to explain.

## 9. Interviewer challenges

### About the approach

#### Why start from the edge? You could check each region instead.

**What they are testing:** whether you can compare two linear solutions by more than their big O.

**How to reason:** what must be known before the first decision in each version?

**What I say:** "Checking regions works, and it's also linear. But there I can only decide when a region is complete, so I need marks and a list of its cells. From the edge, each cell that I reach is decided at once: it's safe. All cells I don't reach are decided too, without a visit. So the marks can live in the board and no list is needed."

**Nuance:** in the region version, stopping the search at the first edge cell is a real bug. On the board `XOX`, `XOX`, `XXX`, a recursive version that stops early marks only (0, 1). Later (1, 1) looks like a region of its own without contact to the edge, and it is captured.

#### Is it enough to check the four neighbours of a cell?

**What they are testing:** whether you see that the condition is not local.

**How to reason:** find two boards that look the same around one cell but have different answers.

**What I say:** "No. Two O cells next to each other in the middle of X cells are surrounded together. But each has an O as a neighbour, so a check of the neighbours would let both live. The answer depends on the whole region, and a region can stretch over the whole board."

**Nuance:** repeating such a local check does not help either, because neither of the two cells ever has four X neighbours.

### About the code

#### Why does the last pass handle both letters at once?

**What they are testing:** whether you think about the order of overwriting.

**How to reason:** imagine two separate passes, and swap them.

**What I say:** "If I first turn all S into O, I can't tell them from the captured ones any more, and the next pass would turn everything into X. In the board from the example, no O would survive. With two passes, the order must be O to X first, then S to O. With one decision per cell, there's no order to get wrong."

**Nuance:** the same problem appears whenever two values are swapped or renamed in place. A temporary third value solves it.

#### You write an S into the caller's board. Is that acceptable?

**What they are testing:** awareness of side effects.

**How to reason:** who could see the board in between? What if the program fails in the middle?

**What I say:** "The board must be changed anyway, and I asked. No S is left when I return. But if another thread reads the board in the meantime, it would see a letter that shouldn't exist. In that case I'd use a separate boolean array and write only the final letters."

**Nuance:** the third letter must be one that cannot occur in the input. Here the statement guarantees only X and O.

## 10. Follow-up questions the interviewer might ask

**"Return how many regions were captured, and the size of the largest."**
Use Approach 2. Count the regions with `onEdge == false` and keep the longest list. O(N) time and space.

**"Cells may become O or X over time, and I keep asking whether a cell is surrounded."**
If cells only change from X to O, use [[a8-union-find|union-find]] with one extra element for "the edge". Join every O on the edge with it, and join neighbouring O cells. A cell is surrounded if it is not in the group of the edge. Almost constant time per operation, averaged over all operations, and O(N) memory. If cells can also change back to X, groups may split, and union-find does not support that. The simple way is to run the marking again: O(N) per change.

**"Regions are connected over corners as well."**
Add four steps. For `OXX`, `XOX`, `XXO`, the middle cell would then stay. O(N).

**"What is the smallest number of X cells to change, so that a given region reaches the edge?"**
Now it is a shortest path: stepping on an O costs 0, on an X costs 1. A BFS with a double-ended queue (0-1 BFS), started from all cells of the region, finds it in O(N).

**"Each cell has a height. Which cells can drain to the edge?"**
The same idea of starting at the edge, with a condition for each step. That is [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]]. O(N).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Deciding by the four neighbours.** The board `XXXX`, `XOOX`, `XXXX` stays unchanged, but both O cells must be captured.
- **Keeping only the O cells that are on the edge themselves.** On the interview board, (3, 1) and (3, 3) are then lost. They are connected with the edge over other cells.
- **Letting corners connect.** In Example 1, the O in the bottom row would save the whole region in the middle.
- **Starting only at two of the four edges.** With the top row and the left column alone, the interview board loses all its O cells.

### Implementation mistakes

> [!MISTAKE] Turning the safe cells back too early
> If one pass turns S into O and a second pass turns O into X, the whole board becomes X. The information "safe" is destroyed before it is used.

- **Forgetting to turn S back.** The board of Example 1 then has an S in the bottom row.
- **Stopping a region search at the first edge cell.** See section 9.
- **Assigning a new array to the parameter.** `board = result` changes only the local variable. The caller sees no difference. Write into the cells.
- **Using the digit `'0'` instead of the letter `'O'`.** They look alike. The comparison is never true for the letters on the board, so the last pass turns everything into X.
- **Marking after the queue instead of before.** A cell must become an S when it is added, otherwise it is added several times.

## 12. Pattern recognition

**The pattern:** mark what is connected with the border, then treat the rest. It is a flood fill that starts at the edge and finds the opposite of what is asked.

**Signals in the problem statement:**

- "Surrounded", "enclosed", "cannot escape", "not connected with the border".
- Proving the property needs the whole region, but the opposite can be shown by one path.
- The change is made in place, and the cells have only a few possible values.

**Related problems in this list:**

- [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]]: two searches from the edges, with a condition on the heights.
- [[nc-number-of-islands|Number of Islands]]: the plain flood fill, started at every new region.
- [[nc-max-area-of-island|Max Area of Island]]: one result per region, like Approach 2 here.
- [[nc-walls-and-gates|Walls and Gates]]: starts from all gates at once and writes into the board.
- [[nc-set-matrix-zeroes|Set Matrix Zeroes]]: another in-place change where writing too early destroys information.

**Takeaway:** if a property is hard to prove for a cell, look for the cells that do not have it. They may all start at the same place.

## 13. 60-second revision card

**Key insight:** an O survives exactly when it is connected with an O on the edge. Mark from the edge, then capture the rest.

**Invariant:** every S has a way over O cells to the edge. When the queue is empty, no O is next to an S.

**Complexity:** O(rows · cols) time. The queue is the only extra memory.

**Code skeleton:**

```java title="Surrounded Regions, compact"
import java.util.*;

class Solution {
    public void solve(char[][] board) {
        int rows = board.length, cols = board[0].length;
        Queue<int[]> queue = new ArrayDeque<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (r == 0 || r == rows - 1 || c == 0 || c == cols - 1) keep(board, queue, r, c);
            }
        }
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            keep(board, queue, cell[0] - 1, cell[1]);
            keep(board, queue, cell[0] + 1, cell[1]);
            keep(board, queue, cell[0], cell[1] - 1);
            keep(board, queue, cell[0], cell[1] + 1);
        }
        for (char[] row : board) {
            for (int c = 0; c < cols; c++) row[c] = row[c] == 'S' ? 'O' : 'X';
        }
    }

    private static void keep(char[][] b, Queue<int[]> queue, int r, int c) {
        if (r < 0 || r == b.length || c < 0 || c == b[0].length || b[r][c] != 'O') return;
        b[r][c] = 'S';                                   // safe: connected with the edge
        queue.add(new int[] {r, c});
    }
}
```

**Main traps:**

- The region decides, not the single cell.
- All four edges.
- One decision per cell in the last pass, so no information is lost.
- No S may be left at the end.

**What to say in one breath:** "I don't look for surrounded regions, I look for safe cells. From every O on the edge, I mark all connected O cells with an S. Then one pass: S becomes O, everything else becomes X. Linear time, and the marks are in the board itself."
