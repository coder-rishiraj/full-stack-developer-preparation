---
problemId: nc-max-area-of-island
title: Max Area of Island
source: neetcode
sourceUrl: https://leetcode.com/problems/max-area-of-island/
difficulty: medium
patterns: [graphs, grid, flood-fill, dfs, recursion]
relatedLessons: [a8-connected-components, a8-bfs, a1-recursion, a8-multi-source-bfs, a8-union-find]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a grid of 0s and 1s. A 1 is land, a 0 is water. Land cells that share a side belong to the same island. Cells that touch only at a corner do not belong together because of that. Everything outside the grid is water.

The area of an island is the number of its cells. Return the largest area. If there is no land, return 0.

**Example 1**

- Input:

```text
0 0 1 0 0 0 0 1 0 0 0 0 0
0 0 0 0 0 0 0 1 1 1 0 0 0
0 1 1 0 1 0 0 0 0 0 0 0 0
0 1 0 0 1 1 0 0 1 0 1 0 0
0 1 0 0 1 1 0 0 1 1 1 0 0
0 0 0 0 0 0 0 0 0 0 1 0 0
0 0 0 0 0 0 0 1 1 1 0 0 0
0 0 0 0 0 0 0 1 1 0 0 0 0
```

- Output: `6`
- Why: the island around row 4, columns 8 to 10 has six cells. It touches the island below it only at a corner. If corners counted, the two together would have 11.

**Example 2**

- Input: `grid = [[0, 0, 0, 0, 0, 0, 0, 0]]`
- Output: `0`
- Why: there is no land.

**What the problem statement guarantees**

- The grid is a rectangle with 1 to 50 rows and 1 to 50 columns.
- Every value is 0 or 1.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Counting one island by hand is easy. The work is to say precisely how you do it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw a small grid with two islands. Put your finger on one land cell and count its island.
3. Watch how you avoid counting a cell twice.
4. Write the code, and run it by hand for a block of 2 × 2 land cells.

> [!HINT] Hint 1: a small nudge
> Suppose someone gives you one land cell and asks for the size of its island. You may ask the four neighbours for help. What would you ask them, and what would go wrong if they asked you back?

> [!HINT] Hint 2: the kind of tool you need
> Write a method that returns a number: how many cells can be reached from here that nobody has counted yet. For water and for counted cells, the answer is 0. The method may call itself.

> [!HINT] Hint 3: almost the whole plan
> The method marks its cell first. Then it returns 1 plus the results for up, down, left and right. Call it from every cell of the grid with the same marks, and keep the largest result.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 6 for Example 1 and 0 for Example 2
- [ ] A 2 × 2 block of land gives 4, not more
- [ ] I can say when a cell is marked, and what happens if it is marked later
- [ ] I can say how deep my calls can get for a 50 × 50 grid of land

## 3. Interview script: understand the problem (≈2 min)

**Me:** I look for the largest group of 1s, where cells are connected over their sides. Not over corners?

**Interviewer:** Not over corners.

**Me:** And if there is no 1 at all, I return 0?

**Interviewer:** Yes.

**Me:** Do you want only the size, or also where the island is?

**Interviewer:** Only the size.

**Me:** May I write into the grid, for example to erase the cells that I've counted?

**Interviewer:** What are the consequences?

**Me:** It saves an array for the marks, but the caller gets back a grid without land. I'd rather keep the input as it is and use my own marks. The grid is at most 50 by 50, so that's 2500 booleans. Let me take a small example.

> `0 1 0 0`
>
> `1 1 0 1`
>
> `0 1 0 1`

**Me:** I start at the top, at the 1 in row 0. Below it is a cell with a neighbour on the left and one below. That's four cells: a T on its side. On the right there are two cells. The largest is 4.

**Interviewer:** How did you know when the first island was finished?

**Me:** When no counted cell had an uncounted land neighbour. So I need to remember what I've counted, otherwise the two neighbours send me back and forth.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ rows, cols ≤ 50 | At most 2500 cells. Even a slow solution passes, so the interviewer listens to the reasoning, not to the clock. |
| At most 2500 cells in one island | A recursion can become 2500 calls deep. That is worth a test. |
| Values are 0 or 1 | They are ints here, not characters. |
| Outside is water | A step over the edge finds nothing: 0 cells. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No land gives 0 | Start the maximum with 0. No special case is needed. |
| Only the size is wanted | The search returns one number. No list of cells is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The grid must stay unchanged | The interviewer left it open. A separate array of marks is the safe choice. |

### Edge cases I will keep in mind

- No land: 0.
- One cell of land: 1.
- Only land: rows · cols, up to 2500, with the deepest recursion.
- Two cells that touch at a corner: the area is 1, not 2.
- A block of 2 × 2: there are two ways to reach the last cell. It must be counted once.

## 4. Think out loud: from first idea to best solution

> "I need one tool: the size of the island at a given cell. I write that as a recursion. The first version calls it for every land cell with fresh marks, so it measures the same island again and again. With one shared array of marks, each island is measured once. Finally, I replace the call stack by my own stack, for grids that are much larger."

### Approach 1: Measure the island again from every land cell

#### What I say out loud

> "I write a method that returns the number of land cells reachable from a cell. Then I call it for every land cell and take the maximum. Each call starts with empty marks. The cells of one island all give the same result, so this is wasteful, but it's correct."

#### Intuition

Ask a land cell: how many cells are in your island? It answers: "Me, that's 1, plus whatever my four neighbours can reach." Each neighbour answers in the same way. This is **[[a1-recursion|recursion]]**: the method calls itself for a neighbouring cell.

There is one danger. My neighbour would ask me back, I would ask the neighbour again, and so on without end. So a cell puts up its hand before it asks anybody. Whoever comes to a cell with a raised hand gets the answer 0. The raised hands are the array `seen`.

**What the method promises:** `area(r, c)` returns the number of land cells that can be reached from (r, c) without stepping on cells that are already seen. It also marks all of them.

#### Algorithm

1. For each land cell, create an empty array `seen` and call `area`.
2. `area(r, c)`: if the cell is outside, water, or seen, return 0.
3. Mark the cell. Return 1 + `area` of up, down, left and right.
4. Return the largest result.

#### Why it is correct

- **No cell counts twice:** a cell adds 1 only when it gets marked, and that happens once per search.
- **No cell is missed:** suppose a cell of the island was not marked. Walk from the start to this cell inside the island. The first unmarked cell on the walk has a marked cell before it. But a marked cell calls `area` for all its neighbours. So this cell would have been marked. That is a contradiction.
- **The maximum:** every island has at least one cell, and we start from all of them.

#### Dry run

The grid from the interview. There are six land cells.

| Start | Cells found | Result | Best |
|---|---|---|---|
| (0, 1) | (0, 1), (1, 1), (2, 1), (1, 0) | 4 | 4 |
| (1, 0) | the same four | 4 | 4 |
| (1, 1) | the same four | 4 | 4 |
| (1, 3) | (1, 3), (2, 3) | 2 | 4 |
| (2, 1) | the same four as in the first row | 4 | 4 |
| (2, 3) | (2, 3), (1, 3) | 2 | 4 |

The large island was measured four times, the small one twice: 4 · 4 + 2 · 2 = 20 marked cells for 6 cells of land.

#### Java code

```java title="Approach 1: measure the island again from every land cell"
class Solution {
    public int maxAreaOfIsland(int[][] grid) {
        int best = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == 1) {
                    boolean[][] seen = new boolean[grid.length][grid[0].length];   // fresh for every start
                    best = Math.max(best, area(grid, seen, r, c));
                }
            }
        }
        return best;
    }

    /** The number of land cells that can be reached from (r, c) and are not seen yet. */
    private static int area(int[][] grid, boolean[][] seen, int r, int c) {
        if (r < 0 || r == grid.length || c < 0 || c == grid[0].length
                || grid[r][c] == 0 || seen[r][c]) {
            return 0;
        }
        seen[r][c] = true;
        return 1 + area(grid, seen, r - 1, c)
                + area(grid, seen, r + 1, c)
                + area(grid, seen, r, c - 1)
                + area(grid, seen, r, c + 1);
    }
}
```

#### Time complexity

**O(N²)** for N = rows · cols. There are up to N starts. Each creates marks for N cells and visits up to N cells, with four calls each. For a 50 × 50 grid of land, I counted 25,002,500 calls. By the rough guide of 10^8 simple operations per second, that is still well under a second. So it passes here, but for 500 × 500 it would be 10,000 times as much.

#### Space complexity

**O(N)**: the marks of one search, and up to N open calls. The marks of earlier searches are garbage, which Java cleans up.

#### The bridge to the next approach

> "In the table, the first island appears four times. After the first measurement, I know the size, and I know all its cells: they are the ones marked in `seen`. But then I throw the marks away. If I keep them, the other three starts find a marked cell and get 0 at once. So I move one line: `seen` is created before the loops."

### Approach 2: Keep the marks, measure each island once (recommended)

#### What I say out loud

> "The method stays the same. But all calls share one array of marks. The first cell of an island in reading order measures all of it. The other cells of this island are marked by then and return 0, which can't hurt a maximum."

#### Intuition

This way of visiting an area is a **flood fill**, and the order is a **depth-first search**, or DFS: go deeper first, and return only when a cell has nothing new around it. (See [[a8-connected-components|Connected Components]].)

Here are the calls for the first island. Only calls that find new land are shown. The number on an arrow is what comes back.

```mermaid title="The calls that find land, starting at (0, 1)"
flowchart TD
    A["area(0, 1): 1 + 3 = 4"] -->|"down: 3"| B["area(1, 1): 1 + 1 + 1 = 3"]
    B -->|"down: 1"| C["area(2, 1): 1"]
    B -->|"left: 1"| D["area(1, 0): 1"]
```

Read it from the bottom. The two last cells return 1 each. The cell (1, 1) adds itself and returns 3. The start adds itself and returns 4. All other calls lead to water, off the grid, or to a marked cell, and return 0.

For example, (1, 1) also calls up, to (0, 1). That is where it came from. The cell is marked, so the answer is 0. Without the mark, the two would call each other forever.

#### Algorithm

1. Create `seen` once, for the whole grid.
2. Call `area` for every cell in reading order, and keep the maximum. It returns 0 for water and for marked cells, so no check is needed before the call.
3. `area` works as in Approach 1.

#### Why it is correct

**Invariant:** between two calls from the main loop, each island is either completely marked or not marked at all.

At the beginning nothing is marked. A call for unmarked land marks its complete island, by the argument in Approach 1. The marks from earlier calls belong to other islands and cannot be in the way, since the islands do not touch. So each island is measured once, at its first cell, and the result is its full size.

**The 20-second version to say to the interviewer:**

> "The method marks its cell and returns one plus the results of the four neighbours. Water, the outside and marked cells return 0. So it returns the size of the island. The marks are shared, so each island is measured once, and the maximum of the results is the answer. Each cell is marked once and makes four calls: linear time."

#### Dry run

The same grid. The rows show the calls for land cells.

| Call from the loop | Marked before? | New cells, in order | Returns | Best |
|---|---|---|---|---|
| (0, 1) | no | (0, 1), (1, 1), (2, 1), (1, 0) | 4 | 4 |
| (1, 0) | yes | | 0 | 4 |
| (1, 1) | yes | | 0 | 4 |
| (1, 3) | no | (1, 3), (2, 3) | 2 | 4 |
| (2, 1) | yes | | 0 | 4 |
| (2, 3) | yes | | 0 | 4 |

Now 6 cells are marked in total instead of 20. The whole run makes 36 calls: 12 from the loop, one per cell of the grid, and 4 for each of the 6 land cells.

The first row in detail:

| Step | Event | Open calls | Result so far |
|---|---|---|---|
| 1 | enter (0, 1); up is outside | (0, 1) | 1 |
| 2 | down: enter (1, 1); its up is marked | (0, 1), (1, 1) | 1 for (1, 1) |
| 3 | down: enter (2, 1); nothing new around it | (0, 1), (1, 1), (2, 1) | 1 for (2, 1) |
| 4 | (2, 1) returns 1 | (0, 1), (1, 1) | 2 for (1, 1) |
| 5 | left: enter (1, 0); nothing new around it | (0, 1), (1, 1), (1, 0) | 1 for (1, 0) |
| 6 | (1, 0) returns 1; right is water | (0, 1), (1, 1) | 3 for (1, 1) |
| 7 | (1, 1) returns 3; left and right are water | (0, 1) | 4 for (0, 1) |
| 8 | (0, 1) returns 4 | none | |

The marks stay when a call returns. Nothing is undone.

#### Java code

```java title="Approach 2: keep the marks, measure each island once (recommended)"
class Solution {
    public int maxAreaOfIsland(int[][] grid) {
        boolean[][] seen = new boolean[grid.length][grid[0].length];   // one for all islands
        int best = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                best = Math.max(best, area(grid, seen, r, c));
            }
        }
        return best;
    }

    /** The number of land cells that can be reached from (r, c) and are not seen yet. */
    private static int area(int[][] grid, boolean[][] seen, int r, int c) {
        if (r < 0 || r == grid.length || c < 0 || c == grid[0].length
                || grid[r][c] == 0 || seen[r][c]) {
            return 0;
        }
        seen[r][c] = true;                       // before the four calls, or two cells call each other forever
        int size = 1;                            // this cell
        size += area(grid, seen, r - 1, c);
        size += area(grid, seen, r + 1, c);
        size += area(grid, seen, r, c - 1);
        size += area(grid, seen, r, c + 1);
        return size;
    }
}
```

#### Time complexity

**O(N)** for N = rows · cols. The loop makes N calls. Each land cell is marked once and makes 4 calls. So there are at most 5N calls with a constant amount of work each, 12,500 for the largest grid. Compare that with 25 million before.

#### Space complexity

**O(N)**: one boolean per cell, plus the call stack. The stack can hold one call per cell of an island. On a 50 × 50 grid of land, the walk goes down one column and up the next without ever returning, so 2500 calls are open at the same time. That worked without trouble with the default settings of OpenJDK 17 on my laptop. There, 100 × 100 still worked too, and 150 × 150 ended with a `StackOverflowError`. The limit is different on other machines.

#### The bridge to the next approach

> "For 50 by 50 this is what I'd submit. But the depth grows with the size of an island, not with the side length. If you tell me that the grid has 1000 rows and columns, the call stack is too small. What is on the call stack? Only cells whose neighbours are not finished yet. I can store those cells myself, in an array. Then the size is counted in a loop instead of being returned."

### Approach 3: Use your own stack

#### What I say out loud

> "The same search without recursion. I have an array as a stack of cells. I put the start on it. Then I repeat: take the top cell, add 1 to the size, and put its new land neighbours on the stack. When the stack is empty, the size is final."

#### Intuition

The recursion adds up on the way back. A loop has no way back, so it counts on the way: every cell that is taken off the stack is one cell of area.

A cell is marked when it goes **onto** the stack. Between going on and coming off, other cells may look at it, and they must see that it is already planned.

```text
2 x 2 block, all land             stack (top on the right)

A B     take A: size 1            C  B
C D     take B: size 2            C  D
        take D: size 3            C
        take C: size 4            empty

D is next to B and next to C. B put it on the stack and marked it.
When C is taken, D is marked, so C does not add it again.
```

To store one number per cell instead of two, the cell (r, c) becomes `r * cols + c`. The way back is `/ cols` and `% cols`.

#### Algorithm

1. For each land cell that is not seen: mark it, put it on the stack, set `size` to 0.
2. While the stack is not empty: take the top cell, add 1 to `size`. Mark each new land neighbour and put it on the stack.
3. Update the maximum with `size`.

#### Why it is correct

A cell goes onto the stack exactly once, since it is marked at that moment. So it comes off once and is counted once. Every cell of the island gets there, because each cell that comes off puts all its unmarked land neighbours on. And only land neighbours are added, so the search never leaves the island.

#### Dry run

The same grid with 4 columns. Cells are shown as numbers, r · 4 + c.

| Taken off | size | Put on | Stack afterwards (top on the right) |
|---|---|---|---|
| start at (0, 1) | 0 | 1 | 1 |
| 1 = (0, 1) | 1 | 5 | 5 |
| 5 = (1, 1) | 2 | 9, 4 | 9, 4 |
| 4 = (1, 0) | 3 | none | 9 |
| 9 = (2, 1) | 4 | none | empty: best = 4 |
| start at (1, 3) | 0 | 7 | 7 |
| 7 = (1, 3) | 1 | 11 | 11 |
| 11 = (2, 3) | 2 | none | empty: best stays 4 |

The recursion visited (2, 1) before (1, 0). The stack returns the newest cell first, so the order is different. The size is the same.

#### Java code

```java title="Approach 3: use your own stack"
class Solution {
    private static final int[] DR = {-1, 1, 0, 0};   // up, down, left, right
    private static final int[] DC = {0, 0, -1, 1};

    public int maxAreaOfIsland(int[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        boolean[][] seen = new boolean[rows][cols];
        int[] stack = new int[rows * cols];      // cells as r * cols + c; each one enters at most once
        int best = 0;
        for (int startRow = 0; startRow < rows; startRow++) {
            for (int startCol = 0; startCol < cols; startCol++) {
                if (grid[startRow][startCol] == 0 || seen[startRow][startCol]) {
                    continue;
                }
                int size = 0;                    // cells taken off the stack for this island
                int top = 0;                     // number of cells on the stack
                seen[startRow][startCol] = true;
                stack[top++] = startRow * cols + startCol;
                while (top > 0) {
                    int cell = stack[--top];
                    size++;
                    int r = cell / cols, c = cell % cols;
                    for (int d = 0; d < 4; d++) {
                        int nr = r + DR[d], nc = c + DC[d];
                        if (nr < 0 || nr == rows || nc < 0 || nc == cols
                                || grid[nr][nc] == 0 || seen[nr][nc]) {
                            continue;
                        }
                        seen[nr][nc] = true;     // mark when it goes onto the stack
                        stack[top++] = nr * cols + nc;
                    }
                }
                best = Math.max(best, size);
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(N)**: the loops look at each cell once, and each land cell comes off the stack once and checks four neighbours.

#### Space complexity

**O(N)**: the marks, and an array with one place per cell. Both are on the heap, so the depth of the call stack does not matter. On a 50 × 50 grid of land, at most 1226 cells were waiting at the same time.

## 5. Comparison table

N = rows · cols, the number of cells. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Measure again from every land cell | O(N²) | O(N²) | O(N), partly on the call stack |
| 2. Keep the marks (recursion) | O(N) | O(N) | O(N), partly on the call stack |
| 3. Your own stack | O(N) | O(N) | O(N) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Measure again from every land cell | The search is independent of everything else | Measures an island once per cell | As the first step of the derivation |
| 2. Keep the marks (recursion) | Short; the returned number is the answer | Depth up to the size of an island | The answer for grids of this size |
| 3. Your own stack | Safe for huge islands | More code, cells as numbers | Large grids, or when the interviewer asks about the depth |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The grid has at most 2500 cells, so the recursion is deep but harmless, and the code is short enough to be written without errors. Say the depth yourself, before you are asked.

**Is it optimal?** Yes, in time. In the worst case, every algorithm must look at essentially all cells, because an unread cell could connect two islands. For the memory, you can drop the marks by erasing land in the grid, but the call stack or the waiting list remains.

**When Approach 3 is better:** as soon as an island can have tens of thousands of cells. [[cses-counting-rooms|Counting Rooms]] has a million, and there the recursion fails.

**When to stop:** after Approach 2 with its trace. Describe the stack version in two sentences, and write it only if you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "`seen` is created once, outside of the loops. That's the line that makes it linear."

> "The loops call `area` for every cell. I don't check for land first, because the method returns 0 for water anyway."

> "In `area`, the first condition collects all reasons to stop: outside, water, seen. The bounds come first, because Java evaluates from left to right, and the array must not be read outside."

> "Then I mark the cell. This must happen before the four calls."

> "Then I start with 1 for this cell and add the four results. And I return the sum."

### Testing out loud

**Normal case:** the grid from the interview. (0, 1) returns 4, (1, 3) returns 2, all other calls from the loop return 0. The answer is 4. Correct.

**No land:** `[[0, 0]]`. Every call returns 0, `best` stays 0. Correct.

**One cell:** `[[1]]`. The cell is marked. All four calls are outside and return 0. It returns 1. Correct.

**Only land:** `[[1, 1, 1], [1, 1, 1]]`. The first call marks all six cells and returns 6. For 50 × 50 it returns 2500. Correct.

**Corner contact:** `[[1, 0], [0, 1]]`. From (0, 0), the neighbours are outside or water: 1. From (1, 1) the same: 1. The answer is 1. Correct.

**Block 2 × 2:** `[[1, 1], [1, 1]]`. (0, 0) goes down to (1, 0), that goes right to (1, 1), that goes up to (0, 1). There, everything is marked or outside: it returns 1. Then 2, 3 and 4 on the way back. When (0, 0) tries right, (0, 1) is marked and returns 0. The answer is 4. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Corners, no land, may the grid change |
| Example by hand | 2 min | Two islands, one with a branch |
| The method and its promise | 4 min | "Returns the number of new cells from here" |
| Improve | 2 min | One shared array of marks |
| Code | 6 min | The loops and the method |
| Trace | 5 min | Example, 2 × 2 block, corner |
| Challenges and follow-ups | the rest, about 20 min | Depth, own stack, one flip from 0 to 1 |

**Where the time should go:** into one sentence: what does the method return? If that is clear, the code follows. If it is vague, people start to mix returned values with a global counter and count twice.

**If you get stuck:**

1. Forget the maximum. Write the method for one island and test it on one cell, then on two.
2. If the sum confuses you, use a field `size` that every marked cell increases by 1. It is less elegant but correct. Reset it before each island.
3. If you get an endless recursion, look for the line that marks the cell. It must come before the calls.

## 9. Interviewer challenges

### About correctness

#### What if you mark a cell after the four calls instead of before?

**What they are testing:** whether you know what the marks are for.

**How to reason:** take two neighbouring land cells and follow the calls.

**What I say:** "Then the two cells call each other forever. The first asks the second, the second isn't told that the first is busy, so it asks back. The program stops with a `StackOverflowError`, for any island with at least two cells. An island with a single cell still works, so a bad test would not notice."

**Nuance:** in the version with your own stack, late marking does not run forever, but it counts cells twice. If cells are marked when they come off, the block of 2 × 2 gives 5 instead of 4.

#### Do you have to remove the marks when a call returns, as in backtracking?

**What they are testing:** whether you can tell a search for an area from a search for a path.

**How to reason:** ask whom a cell belongs to. To one path, or to the whole search?

**What I say:** "No. A cell belongs to its island for good. If I removed the mark, a cell could be counted again over another way. For the 2 by 2 block, I'd get 7 instead of 4. In a problem like Word Search, the marks belong to the current path and must be removed. Here they stay."

**Nuance:** this is a common mix-up, because both programs look almost the same. The lesson [[a9-grid-search|Grid Search]] compares them.

### About complexity

#### Your method makes four calls per cell. Isn't that 4 to the power of the depth?

**What they are testing:** whether you count work per cell or per level of the recursion.

**How to reason:** how many calls get past the first condition?

**What I say:** "Only a call that finds unmarked land goes on, and it marks the cell. So there are at most N calls that go on, and each makes four more. That's 4N calls plus N from the loop: 12,500 for the largest grid. The marks cut off everything else."

**Nuance:** without the shared marks but with marks per path, it would indeed be exponential.

#### How deep can the recursion get?

**What they are testing:** whether you know the cost of recursion that the big O of the time does not show.

**How to reason:** look for an island on which the walk never has to go back.

**What I say:** "As deep as the island is large. On a grid that is all land, my order goes down one column and up the next, and all calls stay open. That's 2500 here, which I tested. For grids with 1000 rows and columns, I'd use my own stack."

**Nuance:** the shape matters, not only the size. On an island shaped like a plus sign, the depth is only the length of the first arm plus that of another, because calls return at the end of each arm.

## 10. Follow-up questions the interviewer might ask

**"You may turn one 0 into a 1. What is the largest island then?"**
Give each island a number, write it into its cells, and store the size per number. Then for each water cell, add 1 and the sizes of the *different* islands around it. The same island may touch the cell on two sides, so collect the numbers first and count each one once. O(N) time and space. This is "Making A Large Island".

**"Return the cells of the largest island, not only the size."**
Collect the cells in a list during the search. Keep the list if it is longer than the best one. O(N) time and space.

**"Land is added one cell at a time. After each step, tell me the largest area."**
Searching again would cost O(N) per step. Use [[a8-union-find|union-find]] with sizes: the new cell is a group of size 1 and is merged with the groups of its land neighbours. The maximum can only grow, and only at the new group. That is almost constant time per step, averaged over all steps, and O(N) memory. The page [[nc-number-of-islands|Number of Islands]] shows the code.

**"How many different shapes of islands are there?"**
Record the shape during the search, for example the positions relative to the first cell in reading order. Put the shapes into a hash set. O(N) expected time, assuming hash codes spread well, and O(N) space.

**"The islands may be connected over corners too."**
Add four more steps. The complexity stays O(N) with eight checks per cell. For Example 1, the answer becomes 11.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the maximum of the four directions instead of the sum.** That measures the longest chain of calls. For the grid of the interview it returns 3 instead of 4. For a straight line and even for a 2 × 2 block it is right by luck.
- **Counting connected 1s per row or per column.** An island can turn and branch.
- **Including corners.** Example 1 then gives 11.
- **Thinking that the first island found is the largest.** All islands must be measured.

### Implementation mistakes

> [!MISTAKE] Marking a cell too late
> If the mark comes after the recursive calls, or is missing, `[[1, 1]]` ends with a `StackOverflowError`. In the version with a stack, marking at the moment of removal gives 5 for the 2 × 2 block.

- **Creating `seen` inside the loop.** The result is right, but every island is measured once per cell. That is Approach 1.
- **Using a field for the size and not resetting it.** Then the result is the total amount of land.
- **Forgetting the 1 for the cell itself.** Every call returns a sum of zeros, and the answer is always 0.
- **Dividing by the number of rows** when a cell is stored as `r * cols + c`. On a square grid, the bug stays hidden.
- **Comparing with `'1'`.** The values are ints here. `grid[r][c] == '1'` compares with 49 and is never true. In [[nc-number-of-islands|Number of Islands]] it is the other way round.

## 12. Pattern recognition

**The pattern:** measure something for every connected area. An outer loop finds the areas, a flood fill returns the measurement, and the loop combines the results.

**Signals in the problem statement:**

- A grid, and cells that belong together when they share a side.
- "Largest", "smallest", "total" of something per group.
- The measurement is a sum over the cells, so partial results can be added.

**Related problems in this list:**

- [[nc-number-of-islands|Number of Islands]]: the same loop, but it counts how often a search starts.
- [[cses-counting-rooms|Counting Rooms]]: the same count on a map with a million cells.
- [[nc-island-perimeter|Island Perimeter]]: one island only, and a measurement that needs no search.
- [[nc-surrounded-regions|Surrounded Regions]]: per area, a yes-or-no question instead of a size.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: also a recursion that returns a number per call and combines the results of its neighbours.

**Takeaway:** say what one call returns, mark before you call, and share the marks.

## 13. 60-second revision card

**Key insight:** size of the unseen area from here = 1 + the results of the four neighbours, and 0 for water, the outside and seen cells.

**Invariant:** between two calls from the main loop, every island is either completely marked or not at all.

**Complexity:** O(N) time and O(N) space for N cells. The recursion can be as deep as the largest island.

**Code skeleton:**

```java title="Max Area of Island, compact"
class Solution {
    public int maxAreaOfIsland(int[][] grid) {
        boolean[][] seen = new boolean[grid.length][grid[0].length];
        int best = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                best = Math.max(best, area(grid, seen, r, c));
            }
        }
        return best;
    }

    private static int area(int[][] g, boolean[][] seen, int r, int c) {
        if (r < 0 || r == g.length || c < 0 || c == g[0].length) return 0;
        if (g[r][c] == 0 || seen[r][c]) return 0;
        seen[r][c] = true;                               // mark before the calls
        return 1 + area(g, seen, r - 1, c) + area(g, seen, r + 1, c)
                + area(g, seen, r, c - 1) + area(g, seen, r, c + 1);
    }
}
```

**Main traps:**

- Mark first, then call.
- One `seen` for the whole grid.
- Add the four results, do not take their maximum.
- Marks stay. This is not backtracking.
- For large grids, use your own stack.

**What to say in one breath:** "The method marks its cell and returns one plus the four neighbours' results. Water, outside and marked cells give 0. I call it for every cell with shared marks and keep the maximum. Every cell is marked once, so it's linear. The depth is at most the size of an island, 2500 here."
