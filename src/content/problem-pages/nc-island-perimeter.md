---
problemId: nc-island-perimeter
title: Island Perimeter
source: neetcode
sourceUrl: https://leetcode.com/problems/island-perimeter/
difficulty: easy
patterns: [graphs, grid, counting]
relatedLessons: [a2-matrix, a8-connected-components, a8-graph-representation]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get a map as a grid of squares. A 1 is land, a 0 is water. Every square has sides of length 1. Land squares belong together when they share a side. Touching at a corner does not count.

There is exactly one island on the map, and there is no water inside it. Everything outside the map is water too.

Return the perimeter of the island: the length of its coast.

**Example 1**

- Input: `grid = [[0, 1, 0, 0], [1, 1, 1, 0], [0, 1, 0, 0], [1, 1, 0, 0]]`
- Output: `16`
- Why: walk once around the seven land squares and count the unit sides that you pass.

**Example 2**

- Input: `grid = [[1]]`
- Output: `4`
- Why: a single square has four sides, and behind each of them is water.

**Example 3**

- Input: `grid = [[1, 0]]`
- Output: `4`
- Why: the right side borders on the water square, the other three on the water outside the map.

**What the problem statement guarantees**

- The grid is a rectangle with 1 to 100 rows and 1 to 100 columns.
- Every value is 0 or 1.
- There is exactly one island, so there is at least one land square.
- The island has no lakes: all water is connected to the water around the island.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It looks like you have to follow the coast around the island. Find out whether you really do. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Draw two land squares next to each other, then three in an L shape. Write down each perimeter.
3. Write a program for any grid.
4. Run it by hand for an island that touches the edge of the map.

> [!HINT] Hint 1: a small nudge
> Do not walk along the coast. Look at one land square on its own. What does it contribute to the perimeter, and on what does that depend?

> [!HINT] Hint 2: the kind of tool you need
> A side belongs to the coast if there is water behind it. So two loops over the grid and a look at the four neighbours are enough. Beyond the edge of the map counts as water.

> [!HINT] Hint 3: almost the whole plan
> There is also a way with fewer looks. Pretend that every land square stands alone and has four sides. Then glue the squares together. How many sides disappear when two squares touch? Count each touching pair once, for example by looking only up and to the left.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 16 for Example 1 and 4 for a single square
- [ ] It never reads outside the grid
- [ ] It counts sides at the edge of the map
- [ ] I can say how many sides disappear for each pair of neighbours, and why

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get a grid with 1 for land and 0 for water, and I return the length of the coast. Does the edge of the map count as coast if there is land at the edge?

**Interviewer:** Yes. Outside the map there is water.

**Me:** Do two squares that touch only at a corner belong together?

**Interviewer:** No, only squares that share a side.

**Me:** And you guarantee one island without lakes. If there were a lake, would its shore count?

**Interviewer:** There are none, so it doesn't matter here. What would your solution do?

**Me:** I'll come back to that when I know my solution. Let me take a small island first.

> `1 1 0`
>
> `0 1 1`

**Me:** The top left square has water above, below and to the left: three sides. The one next to it has water above and to the right: two sides. The square below that one has two, and the last one has three. That's 10.

**Interviewer:** You didn't follow the coast.

**Me:** No. I went from square to square, and each time I asked which of its four sides has water behind it. I don't need the order of the sides, only their number.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 100 rows and 100 columns | At most 10,000 squares and 40,000 sides. Any solution with one pass is instant. |
| Values are 0 or 1 | One comparison tells land from water. |
| Exactly one island | I may add up the sides of all land. I do not have to find out which island a square belongs to. |
| No lakes | "Side with water behind it" is the same as "part of the outer coast". |
| Around the map is water | A side at the edge of the grid counts. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Land at the edge of the map has coast there | A neighbour outside the grid counts as water, and I must not read it from the array. |
| Corners do not connect | Each square has four neighbours, not eight. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The grid should not be changed | No approach needs to change it. |

### Edge cases I will keep in mind

- One single land square: 4.
- Land at the edge of the map, as in Example 3.
- One row or one column: `[[1, 1, 1]]` gives 8.
- A full block: `[[1, 1], [1, 1]]` gives 8.
- A U shape: water between two arms counts from both sides.

## 4. Think out loud: from first idea to best solution

> "It's called a graph problem, and my first thought is to walk through the island. But the statement says that there is only one island. So 'all land' and 'this island' are the same thing, and two loops over the grid find all of it. For each land square I check its four sides. After that I look for a way that needs fewer checks."

### Approach 1: Look at the four sides of every land square

#### What I say out loud

> "For each land square, I look up, down, left and right. If there is water or the end of the grid, that side is coast, and I add 1. I put the check for the edge into a small method, so that outside is treated as water."

#### Intuition

The coast is made of unit sides. Each of them belongs to exactly one land square: the one on its land side. So count them at the land squares.

```text
        3 sides   2 sides

          +---+---+
          | A   B |            A: up, down, left
          +---+   +---+        B: up, right
              | C   D |        C: down, left
              +---+---+        D: up, down, right

              2 sides   3 sides          3 + 2 + 2 + 3 = 10
```

Notice the missing line between A and B. Neither of them counts it, because there is land behind it.

#### Algorithm

1. Go through all squares. Skip water.
2. For each land square, look at the four neighbours.
3. If the neighbour is outside the grid or water, add 1 to the perimeter.

#### Why it is correct

- **Every counted side is coast:** it has land on one side and water on the other.
- **Every piece of coast is counted once:** it separates one land square from water. Only that land square counts it. The water square is skipped.
- **Only the outer coast:** there are no lakes, so all water belongs to the outside.

#### Dry run

`grid = [[1, 1, 0], [0, 1, 1]]`. The directions are tried in the order up, down, left, right.

| Square | Up | Down | Left | Right | Perimeter |
|---|---|---|---|---|---|
| (0, 0) | outside: +1 | water: +1 | outside: +1 | land | 3 |
| (0, 1) | outside: +1 | land | land | water: +1 | 5 |
| (0, 2) | water, skipped | | | | 5 |
| (1, 0) | water, skipped | | | | 5 |
| (1, 1) | land | outside: +1 | water: +1 | land | 7 |
| (1, 2) | water: +1 | outside: +1 | land | outside: +1 | 10 |

#### Java code

```java title="Approach 1: look at the four sides of every land square"
class Solution {
    private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public int islandPerimeter(int[][] grid) {
        int perimeter = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == 0) {
                    continue;                    // water has no sides to count
                }
                for (int[] side : SIDES) {
                    if (!isLand(grid, r + side[0], c + side[1])) {
                        perimeter++;             // behind this side is water
                    }
                }
            }
        }
        return perimeter;
    }

    /** Cells outside the grid count as water. */
    private static boolean isLand(int[][] grid, int r, int c) {
        return r >= 0 && r < grid.length && c >= 0 && c < grid[0].length && grid[r][c] == 1;
    }
}
```

#### Time complexity

**O(rows · cols)**: every square is visited once, with four checks at most. For 100 × 100 that is at most 40,000 checks. By the rough guide of 10^8 simple operations per second, that takes far less than a hundredth of a second.

#### Space complexity

**O(1)**: one counter. The table of directions has a fixed size.

#### The bridge to the next approach

> "This is already linear, so there is nothing to gain in the big O. But look at the line between two land squares. I check it twice, once from each side, and both times the result is 'don't count'. What if I ask how the perimeter changes when two squares are put next to each other? Two single squares have 8 sides. Side by side they have 6. So each touching pair costs exactly 2."

### Approach 2: Four sides per square, minus two per shared border (recommended)

#### What I say out loud

> "I count two things in one pass: the land squares, and the borders between two land squares. The perimeter is 4 times the first minus 2 times the second. To count each border once, I look only up and to the left."

#### Intuition

Cut the island into single squares. Each has 4 sides. Now push them together. At each place where two squares touch, one side of the left square and one side of the right square disappear.

```text
apart                       together

+---+   +---+               +---+---+
|   |   |   |               |       |
+---+   +---+               +---+---+

4 + 4 = 8 sides             8 - 2 = 6 sides
```

The next question is how to count each touching pair only once. Every shared border has two squares: one is above or to the left, the other one is below or to the right. Let the second one count it. It is also the one that the loops reach later.

#### Algorithm

1. Go through the squares row by row. Skip water.
2. Add 1 to `land`.
3. If the square above is land, add 1 to `shared`. If the square to the left is land, add 1 to `shared`.
4. Return `4 · land − 2 · shared`.

#### Why it is correct

- All land squares together have 4 · land sides.
- A side is not coast exactly when there is land behind it. Then it is part of a shared border.
- Each shared border consists of two sides, one from each square. So 2 · shared sides are not coast, and all others are.
- **Each border is counted once:** a horizontal border is counted by its lower square, a vertical border by its right square, and by nobody else.

**Invariant:** after each square, `4 · land − 2 · shared` is the perimeter of all land read so far, as if the rest of the map were water.

**The 20-second version to say to the interviewer:**

> "Every land square starts with four sides. Whenever two land squares touch, both lose one side, so I subtract 2 per touching pair. I count each pair once by looking only up and to the left. One pass, O(rows times columns) time, constant memory."

#### Dry run

The same grid.

| Square | Above | Left | land | shared | 4 · land − 2 · shared |
|---|---|---|---|---|---|
| (0, 0) | outside | outside | 1 | 0 | 4 |
| (0, 1) | outside | land | 2 | 1 | 6 |
| (1, 1) | land | water | 3 | 2 | 8 |
| (1, 2) | water | land | 4 | 3 | 10 |

The result is 10, as before. The last column shows the invariant: a single square has 4, two in a row have 6, and so on.

#### Java code

```java title="Approach 2: four sides per square, minus two per shared border (recommended)"
class Solution {
    public int islandPerimeter(int[][] grid) {
        int land = 0;                            // land cells seen so far
        int shared = 0;                          // borders between two land cells, each counted once
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == 0) {
                    continue;
                }
                land++;
                if (r > 0 && grid[r - 1][c] == 1) {
                    shared++;                    // border with the cell above
                }
                if (c > 0 && grid[r][c - 1] == 1) {
                    shared++;                    // border with the cell to the left
                }
            }
        }
        return 4 * land - 2 * shared;            // a shared border removes one side from both cells
    }
}
```

#### Time complexity

**O(rows · cols)**: one pass with at most two neighbour checks per square, 20,000 for the largest map. It is the same bound as before, with half the checks.

#### Space complexity

**O(1)**: two counters.

#### The bridge to the alternative

> "Both solutions add up all land on the map. That is only right because there is exactly one island. If you give me a map with several islands and ask for the coast of one of them, I have to know which squares belong to it. Then I do need a walk through the island."

### Alternative: Flood the island and count the steps that leave it

This is more code than the problem needs. It is the tool for a map with several islands.

#### What I say out loud

> "I start at one land square and visit all land that is connected to it, with a queue. Whenever a step would leave the island, into water or off the map, I add 1. Other islands are never touched."

#### Intuition

A **flood fill** starts at one square and spreads to all connected squares, like water that is poured onto a flat floor. With a queue it is a **breadth-first search**, or BFS. (See [[a8-connected-components|Connected Components]].)

From each square, we try four steps. A step has three possible results:

| The step leads to | What to do |
|---|---|
| water or outside | the step crosses the coast: add 1 |
| land that is new | mark it and put it into the queue |
| land that is marked | nothing |

#### Algorithm

1. Find the first land square. Mark it and put it into the queue.
2. Take a square from the queue and try the four steps as in the table.
3. When the queue is empty, return the counter.

#### Why it is correct

The queue receives every square that is connected to the start, and each one once, because it is marked on entry. For each of them, the four sides are checked as in Approach 1. So the counter is the number of coast sides of this one island.

#### Dry run

The same grid. The start is (0, 0).

| Taken out | Steps that leave the island | Perimeter | Queue afterwards |
|---|---|---|---|
| (0, 0) | up, down, left | 3 | (0, 1) |
| (0, 1) | up, right | 5 | (1, 1) |
| (1, 1) | down, left | 7 | (1, 2) |
| (1, 2) | up, down, right | 10 | empty |

#### Java code

```java title="Alternative: flood the island and count the steps that leave it"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public int islandPerimeter(int[][] grid) {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == 1) {
                    return perimeterFrom(grid, r, c);   // the only island: one flood is enough
                }
            }
        }
        return 0;                                // cannot happen here: there is exactly one island
    }

    /** The perimeter of the island that contains (startRow, startCol). Other islands are ignored. */
    private static int perimeterFrom(int[][] grid, int startRow, int startCol) {
        int rows = grid.length, cols = grid[0].length;
        boolean[][] seen = new boolean[rows][cols];
        Queue<int[]> queue = new ArrayDeque<>();
        seen[startRow][startCol] = true;
        queue.add(new int[] {startRow, startCol});
        int perimeter = 0;
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            for (int[] side : SIDES) {
                int r = cell[0] + side[0], c = cell[1] + side[1];
                if (r < 0 || r == rows || c < 0 || c == cols || grid[r][c] == 0) {
                    perimeter++;                 // this step leaves the island
                } else if (!seen[r][c]) {
                    seen[r][c] = true;           // mark when it enters the queue
                    queue.add(new int[] {r, c});
                }
            }
        }
        return perimeter;
    }
}
```

#### Time complexity

**O(rows · cols)**: finding the start takes at most one pass, and each square of the island enters the queue once.

#### Space complexity

**O(rows · cols)** for the marks, plus the queue.

## 5. Comparison table

rows and cols are the sizes of the grid. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look at the four sides | O(rows · cols) | O(rows · cols) | O(1) |
| 2. Four per square, minus two per border | O(rows · cols) | O(rows · cols) | O(1) |
| Alt. Flood the island | O(rows · cols) | O(rows · cols) | O(rows · cols) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look at the four sides | Follows the definition; nothing to prove | Four checks per square, needs a method for "outside" | If you want the version that explains itself |
| 2. Four per square, minus two per border | Short; two checks per square | Needs the argument for the factor 2 | The answer |
| Alt. Flood the island | Can measure one of several islands | Marks, queue, more code, more memory | Several islands, or when you search the island anyway |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is a loop with two conditions and one formula, and explaining the formula shows that you understood the picture. Approach 1 is equally fast in the big O and equally good. Choose the one you can explain without hesitation.

**Is it optimal?** Yes. In the worst case, an algorithm has to look at essentially every square, because a square at the coast may or may not be land. The memory is constant.

**No graph search is needed.** This problem is listed under graphs, and many people start with a recursive walk. With one island, two loops find the same squares. A recursive walk also uses the call stack: for an island with 10,000 squares it can be 10,000 calls deep.

**When to stop:** after Approach 2 and two tests. If there is time, say what changes with several islands.

## 7. Interview script: code it and test it

### What I say while coding

> "Two counters: `land` and `shared`."

> "Two loops. If the square is water, continue."

> "Otherwise land goes up by one. Then I look up. First the check that there is a row above, then the value. The order matters: for row 0, the second part must not be evaluated."

> "The same to the left. I don't look down or right, because the squares there will look back at me."

> "At the end, 4 times land minus 2 times shared."

### Testing out loud

**Normal case:** `[[1, 1, 0], [0, 1, 1]]`. 4 land squares, 3 shared borders. 16 − 6 = 10. Correct.

**Example 1:** 7 land squares. Borders: (1, 1) has land above and to the left, (1, 2) has land to the left, (2, 1) has land above, (3, 1) has land above and to the left. That's 6. 28 − 12 = 16. Correct.

**One square:** `[[1]]`. 4 · 1 − 0 = 4. Correct.

**Land at the edge:** `[[1, 0]]`. One land square, no borders: 4. The edge needs no special case, because we only subtract where there is land. Correct.

**One row:** `[[1, 1, 1]]`. 3 squares, 2 borders. 12 − 4 = 8. The same as a column. Correct.

**Full block:** `[[1, 1], [1, 1]]`. The last square has land above and to the left. 4 squares, 4 borders. 16 − 8 = 8. Correct.

**U shape:** `[[1, 0, 1], [1, 1, 1]]`. 5 squares, 4 borders. 20 − 8 = 12. A full 2 × 3 block has 10. The notch adds 2, namely its left and its right side. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Edge of the map, corners, one island |
| Example by hand | 2 min | Four squares, sides per square |
| First solution | 2 min | In words: four checks per land square |
| Improve | 2 min | Two squares side by side: 8 becomes 6 |
| Code | 4 min | Two loops, two conditions, one formula |
| Trace | 3 min | The example, one square, a block |
| Challenges and follow-ups | the rest, about 30 min | Lakes, several islands, or a second problem |

**Where the time should go:** this is a warm-up. The follow-ups about lakes and several islands are where a real search is needed, so leave time for them.

**If you get stuck:**

1. If you are planning how to walk around the coast, stop. Draw one square and ask what it contributes.
2. Compute the perimeter for 1, 2 and 3 squares in a row: 4, 6, 8. Ask why it grows by 2.
3. If you are not sure about the formula, code Approach 1. It has the same complexity.

## 9. Interviewer challenges

### About correctness

#### Why do you subtract 2 and not 1?

**What they are testing:** whether you derived the formula or guessed it.

**How to reason:** look at two squares that touch, and count the sides before and after.

**What I say:** "The border between two land squares is made of two sides: the right side of one and the left side of the other. Both were counted in the 4 per square, and neither is coast. So each border costs 2. I count each border once, because only the lower or the right one of the two squares counts it."

**Nuance:** if you look in all four directions, each border is found twice. Then the factor must be 1. Mixing the two versions is a common mistake. With four directions and the factor 2, `[[1, 1], [1, 1]]` gives 0.

#### Where do you use that there is only one island and that it has no lakes?

**What they are testing:** whether you can connect the guarantees of the statement with your code.

**How to reason:** take each guarantee away and see what the code returns.

**What I say:** "With several islands, my code returns the sum of all their perimeters, because it adds up all land. With a lake, it also counts the shore of the lake. For a ring of 8 squares around one water square it returns 16: 12 for the outside and 4 for the lake. So the guarantees make sure that this sum is what you want."

**Nuance:** whether the shore of a lake belongs to the perimeter is a question of definition. In geometry it usually does. Ask, if the guarantee is missing.

### About the code

#### What happens in row 0 and column 0?

**What they are testing:** care with array bounds.

**How to reason:** follow the condition from left to right. Java stops evaluating `&&` as soon as the left part is false.

**What I say:** "For row 0, `r > 0` is false, so `grid[r - 1][c]` is never read. There is also nothing to count: outside is water, so no side is lost. If I leave the check out or put it second, the program stops with an `ArrayIndexOutOfBoundsException` for index −1."

**Nuance:** some people avoid the checks by adding a frame of water around the grid. That works, but it needs a copy of the grid.

## 10. Follow-up questions the interviewer might ask

**"There may be lakes, and only the outer coast counts."**
Flood the water instead of the land. Imagine a frame of water around the map and start outside. Each time a step from this outer water hits land, add 1. Lakes are never reached, so their shores are not counted. O(rows · cols) time and space. [[nc-surrounded-regions|Surrounded Regions]] uses the same idea of starting at the edge.

**"There are several islands. Return the largest perimeter."**
Use the flood from the alternative with one shared array of marks. Start a flood at each land square that is not marked yet, and keep the largest result. O(rows · cols) time, since each square is flooded once. [[nc-max-area-of-island|Max Area of Island]] does this with the area.

**"Squares turn from water to land one at a time. Report the perimeter after each step."**
Keep the number. A new land square adds 4 and takes away 2 for each of its four neighbours that is land already. O(1) per step. Here you must look in all four directions, because the neighbours below and to the right may have been there before.

**"What is the largest perimeter for k land squares that form one island?"**
Connecting k squares needs at least k − 1 shared borders. So the perimeter is at most 4k − 2(k − 1) = 2k + 2. A straight line reaches it. That is a calculation in O(1).

**"The grid is too large for memory and arrives row by row."**
Approach 2 only looks at the current and the previous row. Keep two rows: O(cols) memory, the same time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to follow the coast.** You need a direction, turning rules and a stopping condition. The number of sides does not need any order.
- **Starting with a recursive search by reflex.** It works, but it adds marks and a deep call stack to a problem that two loops solve.
- **Forgetting the edge of the map.** If only neighbours with the value 0 are counted, `[[1]]` gives 0 instead of 4, and Example 1 gives 11 instead of 16.
- **Counting water squares next to land.** A water square in the notch of a U shape touches land on more than one side. The coast consists of sides, not of squares.

### Implementation mistakes

> [!MISTAKE] Subtracting each shared border only once
> With `4 * land - shared`, the grid `[[1, 1, 0], [0, 1, 1]]` gives 13 instead of 10, and Example 1 gives 22 instead of 16. A quick check: every perimeter on a grid is an even number, because 4 · land and 2 · shared are both even. So 13 cannot be right.

- **Looking in all four directions with the factor 2.** Each border is then subtracted twice. `[[1, 1], [1, 1]]` gives 0.
- **Reading the value before checking the bounds.** `grid[r - 1][c] == 1 && r > 0` fails in the first row with index −1.
- **Using `grid.length` for the columns.** It works for square grids only. The columns are `grid[0].length`.

## 12. Pattern recognition

**The pattern:** a value for the whole shape is the sum of small local contributions. Give each piece to exactly one cell, and count it there.

**Signals in the problem statement:**

- "Perimeter", "number of borders", "number of touching pairs" on a grid.
- The guarantee that there is one island, so nobody has to separate shapes.
- A cell and its direct neighbours are enough to decide what counts.

**Related problems in this list:**

- [[nc-max-area-of-island|Max Area of Island]]: several islands, so now a search per island is needed.
- [[nc-number-of-islands|Number of Islands]]: which squares belong together is the whole question there.
- [[cses-counting-rooms|Counting Rooms]]: the same with a large map and whole-program input.
- [[nc-surrounded-regions|Surrounded Regions]]: tells outside from inside by starting at the edge.
- [[nc-find-the-town-judge|Find the Town Judge]]: another problem from the graph chapter that only needs counting.

**Takeaway:** ask what one cell contributes before you plan a walk through all of them.

## 13. 60-second revision card

**Key insight:** 4 sides per land square, and every border between two land squares removes 2.

**Invariant:** `4 · land − 2 · shared` is the perimeter of the land read so far.

**Complexity:** O(rows · cols) time, O(1) space.

**Code skeleton:**

```java title="Island Perimeter in one pass" fragment="public int islandPerimeter(int[][] grid)"
int land = 0, shared = 0;
for (int r = 0; r < grid.length; r++) {
    for (int c = 0; c < grid[0].length; c++) {
        if (grid[r][c] == 0) continue;
        land++;
        if (r > 0 && grid[r - 1][c] == 1) shared++;      // above
        if (c > 0 && grid[r][c - 1] == 1) shared++;      // left
    }
}
return 4 * land - 2 * shared;
```

**Main traps:**

- Two directions with factor 2, or four directions with factor 1. Never mix them.
- Check the bounds before you read the neighbour.
- The edge of the map is coast.
- Several islands or lakes change the meaning of the result.

**What to say in one breath:** "Each land square brings four sides. Each pair of touching squares hides two of them. I count squares and pairs in one pass, looking only up and left, and return 4 times land minus 2 times pairs."
