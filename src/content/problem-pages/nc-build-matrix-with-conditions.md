---
problemId: nc-build-matrix-with-conditions
title: Build Matrix With Conditions
source: neetcode
sourceUrl: https://leetcode.com/problems/build-a-matrix-with-conditions/
difficulty: hard
patterns: [advanced-graphs, topological-sort]
relatedLessons: [a8-topological-sorting, a8-cycle-detection, a8-graph-representation, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have a square table with k rows and k columns, and the numbers 1 to k. Put each number into exactly one cell. All other cells get a 0. There are two lists of conditions:

- A row condition `[a, b]` says that a must stand in a row above the row of b.
- A column condition `[a, b]` says that a must stand in a column to the left of the column of b.

Return any table that meets all conditions. If there is none, return an empty table.

**Example 1**

- Input: `k = 3`, `rowConditions = [[1, 2], [3, 2]]`, `colConditions = [[2, 1], [3, 2]]`
- Output, for example: `[[3, 0, 0], [0, 0, 1], [0, 2, 0]]`
- Why: 1 and 3 stand above 2. From left to right the numbers are 3, 2, 1, as the column conditions want.

**Example 2**

- Input: `k = 3`, `rowConditions = [[1, 2], [2, 3], [3, 1], [2, 3]]`, `colConditions = [[2, 1]]`
- Output: `[]`
- Why: 1 above 2, 2 above 3 and 3 above 1 cannot all be true.

**What the problem statement guarantees**

- 2 ≤ k ≤ 400.
- Each of the two lists has between 1 and 10^4 conditions.
- The two numbers of a condition are different, and both are between 1 and k.
- If several tables are right, you can return any of them.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. It is marked as hard. The hard part is one observation, and after that you can use a method that you may already know.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve Example 1 on paper. Write down which conditions you looked at when you chose a row, and which when you chose a column.
3. Find a second valid table for Example 1.
4. Explain Example 2 without a table: which conditions contradict each other?
5. Look closely at the first list in Example 2. Something in it can break a careless program.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Does the column of a number matter for any row condition? If you know all the rows, what do you know about the columns?

> [!HINT] Hint 2: the kind of tool you need
> Look only at the rows. There are k numbers and k rows, so give every number a row of its own. Then the row conditions say "a before b" about one single line of numbers. How do you find an order that obeys such rules?

> [!HINT] Hint 3: almost the whole plan
> Do a topological sort with the row conditions. The place of a number in this order is its row. Do a second, separate one with the column conditions, and it gives the columns. If one of the two sorts finds a cycle, return an empty table. Otherwise write each number x into the cell (row of x, column of x).

**Check yourself before revealing the walkthrough**

- [ ] My answer for Example 1 meets all four conditions, although it may differ from the one shown
- [ ] I return an empty table if only the column conditions contradict each other
- [ ] A condition that is given twice does not break my program
- [ ] A number without any condition is in my table
- [ ] I can say why no two numbers land in the same cell

## 3. Interview script: understand the problem (≈4 min)

**Me:** I place the numbers 1 to k in a k by k table, one cell each. Row conditions say who is above whom, column conditions who is left of whom. Does "above" mean directly above?

**Interviewer:** No, any row further up. It has to be a different row.

**Me:** Can two numbers share a row, if no condition speaks against it?

**Interviewer:** That's allowed.

**Me:** But I don't have to use it. There are k rows for k numbers, so I can always give each number its own row. Can the same condition appear twice?

**Interviewer:** Yes. Look at the second example.

**Me:** I see it, `[2, 3]` is there twice. And if there's no solution, I return an array with zero rows, not a table full of zeros?

**Interviewer:** Right.

**Me:** Let me do Example 1 by hand. For the rows I look only at `1 above 2` and `3 above 2`. So 1 and 3 come first, in either order, and 2 is last. For the columns I look only at `2 left of 1` and `3 left of 2`. So it's 3, 2, 1. I never needed the columns for the rows, or the other way round.

```text
rows from the row conditions          columns from the column conditions
1 above 2, 3 above 2                  2 left of 1, 3 left of 2

row 0:  1                             column:   0   1   2
row 1:  3                             number:   3   2   1
row 2:  2

both together:
             col 0  col 1  col 2
      row 0    .      .      1
      row 1    3      .      .
      row 2    .      2      .
```

**Me:** The table in the example has 3 in the first row and 1 in the second. Mine has them the other way round, and both are fine.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ k ≤ 400 | The table has up to 160,000 cells. Filling it costs k² steps in any case. |
| 1 to 10^4 conditions per list | Even k rounds over all conditions are only 4 · 10^6 steps. |
| A condition never compares a number with itself | No special case for `[3, 3]`, which could never be met. |
| Any valid table | I can choose the easiest one: one number per row and one per column. |
| Empty table if impossible | I have to notice contradictions, in both lists. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "Above" means any row further up | A condition compares two row numbers. |
| Two numbers may share a row | Allowed, but never necessary. |
| The same condition can be listed twice | I must treat the copies consistently when I count. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may not change the two input lists | They belong to the caller. I only read them. |
| The empty table is `new int[0][0]` | That is an array without rows. It is not `null`. |

### Edge cases I will keep in mind

- The smallest table: `k = 2`, `[[1, 2]]`, `[[1, 2]]`.
- Opposite wishes for rows and columns: `k = 2`, `[[1, 2]]`, `[[2, 1]]`. This is possible.
- A contradiction only in the columns: `k = 2`, `[[1, 2]]`, `[[1, 2], [2, 1]]`.
- The same condition twice: `k = 2`, `[[1, 2], [1, 2]]`, `[[1, 2]]`.
- Numbers without any condition in one of the lists: `k = 4`, `[[4, 3]]`, `[[2, 1]]`.

## 4. Think out loud: from first idea to best solution

> "I could try all ways to fill the table. That explodes at k = 5. Then I notice that a row condition doesn't care about columns. So I have two small, separate problems instead of one large one. Each of them is: put k numbers in a line so that all rules 'a before b' hold. That I can do by always taking a number that nobody has to precede."

### Approach 1: Try all cells (too slow)

#### What I say out loud

> "I put 1 into any free cell, then 2 into any free cell, and so on. When all numbers are placed, I check all conditions. If one fails, I take back the last number and try its next cell."

#### Intuition

This is **backtracking**: decide, go on, undo, decide differently. The picture shows the first decisions for Example 1.

```mermaid title="The first branches for Example 1; r and c are row and column"
flowchart TD
    A["empty table"] --> B["1 at r0 c0"]
    A --> C["1 at r0 c1"]
    A --> D["1 at r0 c2"]
    A --> E["six more cells"]
    B --> F["2 at r0 c1"]
    F --> G["3 at r0 c2: conditions fail"]
    F --> H["3 at r1 c0: conditions fail"]
    D --> I["2 at r1 c1"]
    I --> J["3 at r0 c0: all hold"]
```

There are 9 cells for the first number, 8 for the second and 7 for the third.

#### Algorithm

1. `put(x)`: if all numbers are placed, check the conditions.
2. Otherwise try each free cell for x: write it, remember its row and column, call `put(x + 1)`.
3. If that fails, clear the cell and try the next one.

#### Why it is correct

- **Only valid tables:** every complete table is checked against all conditions.
- **Misses none:** every way to give the numbers different cells is tried. If all fail, there is no solution.

#### Dry run

Example 1. The first complete tables, and the one that works:

| Complete table | 1 at | 2 at | 3 at | Result |
|---|---|---|---|---|
| no. 1 | r0 c0 | r0 c1 | r0 c2 | 1 is not above 2 |
| no. 2 | r0 c0 | r0 c1 | r1 c0 | 1 is not above 2 |
| … | | | | undo, try the next cell |
| no. 134 | r0 c2 | r1 c1 | r0 c0 | all four conditions hold |

It returns `[[3, 0, 1], [0, 2, 0], [0, 0, 0]]`. Here 1 and 3 share a row and the last row is empty. That is allowed. For Example 2 all 504 tables fail, and it returns `[]`.

#### Java code

```java title="Approach 1: try all cells (only for small k)"
class Solution {
    public int[][] buildMatrix(int k, int[][] rowConditions, int[][] colConditions) {
        int[][] matrix = new int[k][k];
        int[] row = new int[k + 1], col = new int[k + 1];   // where each number stands
        return put(1, matrix, row, col, rowConditions, colConditions) ? matrix : new int[0][0];
    }

    /** Tries every free cell for number x, then goes on with x + 1. True if all conditions hold. */
    private boolean put(int x, int[][] matrix, int[] row, int[] col, int[][] rows, int[][] cols) {
        int k = matrix.length;
        if (x > k) return holds(row, rows) && holds(col, cols);
        for (int r = 0; r < k; r++) {
            for (int c = 0; c < k; c++) {
                if (matrix[r][c] != 0) continue;
                matrix[r][c] = x;
                row[x] = r;
                col[x] = c;
                if (put(x + 1, matrix, row, col, rows, cols)) return true;
                matrix[r][c] = 0;                           // undo
            }
        }
        return false;
    }

    /** Is place[first] smaller than place[second] for every condition [first, second]? */
    private boolean holds(int[] place, int[][] conditions) {
        for (int[] c : conditions) if (place[c[0]] >= place[c[1]]) return false;
        return true;
    }
}
```

#### Time complexity

**O(k² · (k² − 1) · … · (k² − k + 1) · (r + c))** for r row conditions and c column conditions. When no solution exists, all complete tables are tested. I counted 504 for k = 3, 43,680 for k = 4 and 6,375,600 for k = 5. For k = 400 the number is beyond anything a computer can do.

#### Space complexity

**O(k)** besides the table that is returned: two arrays and k nested calls.

#### The bridge to the next approach

> "Look at a failed table, no. 1. Number 1 is not above 2. The search now moves number 3 around, but that can never repair it. Worse, it changes rows and columns together. A row condition compares only rows. So let me decide all rows first, then all columns. They can't disturb each other.
>
> And if I give every number its own row, choosing rows means putting the numbers in a line. Do I lose solutions by that? No. If a table with shared rows exists, I can sort the numbers by row and put those that share a row one below the other. Every 'above' stays 'above'."

### Approach 2: Two lines, filled by looking for a free number

#### What I say out loud

> "I solve the same small task twice: put 1 to k in a line so that all conditions 'a before b' hold. For each place I go through the conditions and mark every number that still has to wait for somebody. Then I take a number without a mark. If there's none, the conditions contradict each other."

#### Intuition

Imagine k people who want to go through a door one by one. Some say: "I only go after this person." Each time the door is free, ask who has nobody left to wait for. Let that person go. If everybody is waiting for somebody, they will wait forever.

A line that respects all rules of the form "a before b" is called a **[[a8-topological-sorting|topological order]]**.

#### Algorithm

1. `places(k, conditions)`: for each place p from 0 to k − 1, go through all conditions `[a, b]`. If a is not placed yet, mark b as blocked.
2. Take the smallest number that is neither placed nor blocked, and give it the place p. If there is none, return `null`.
3. Call it for the row conditions and for the column conditions. If one result is `null`, return an empty table.
4. Write each x into the cell (row place of x, column place of x).

#### Why it is correct

- **All conditions hold:** b gets a place only when no condition `[a, b]` with an unplaced a is left. So a was placed earlier and has the smaller place.
- **No cell is used twice:** all row places are different, and so are all column places.
- **`null` is right:** if every remaining number waits for another remaining number, go from each one to one that it waits for. Since there are finitely many numbers, one of them repeats: a cycle, such as "1 before 2, 2 before 3, 3 before 1". No line can meet these conditions, and neither can the rows of a table, because the row numbers would have to grow around the cycle and return to the start.

#### Dry run

Example 1.

| Task | Place | Blocked, because of | Taken |
|---|---|---|---|
| rows | 0 | 2, because of 1 and 3 | 1 |
| rows | 1 | 2, because of 3 | 3 |
| rows | 2 | nobody | 2 |
| columns | 0 | 1 because of 2, 2 because of 3 | 3 |
| columns | 1 | 1, because of 2 | 2 |
| columns | 2 | nobody | 1 |

Rows: 1 → 0, 3 → 1, 2 → 2. Columns: 3 → 0, 2 → 1, 1 → 2. The table is `[[0, 0, 1], [3, 0, 0], [0, 2, 0]]`. These six rounds replace 134 tested tables.

#### Java code

```java title="Approach 2: look for a free number, place by place"
class Solution {
    public int[][] buildMatrix(int k, int[][] rowConditions, int[][] colConditions) {
        int[] row = places(k, rowConditions);
        int[] col = places(k, colConditions);
        if (row == null || col == null) return new int[0][0];
        int[][] matrix = new int[k][k];
        for (int x = 1; x <= k; x++) matrix[row[x]][col[x]] = x;
        return matrix;
    }

    /** A place from 0 to k - 1 for every number that respects all conditions, or null. */
    private int[] places(int k, int[][] conditions) {
        int[] place = new int[k + 1];
        boolean[] placed = new boolean[k + 1];
        for (int p = 0; p < k; p++) {
            boolean[] blocked = new boolean[k + 1];         // has to wait for a number not placed yet
            for (int[] c : conditions) if (!placed[c[0]]) blocked[c[1]] = true;
            int x = 1;
            while (x <= k && (placed[x] || blocked[x])) x++;
            if (x > k) return null;                         // everyone waits for someone: a cycle
            place[x] = p;
            placed[x] = true;
        }
        return place;
    }
}
```

#### Time complexity

**O(k · (k + r + c))**. There are k places, and for each one all conditions of a list and up to k numbers are looked at. For the largest input that is 400 · 10,400 for each list, so about 8 · 10^6 steps together. At a rough 10^8 steps per second, this is fast enough. The remaining k² steps for the table are part of the formula.

#### Space complexity

**O(k)** besides the result: a few arrays of length k + 1.

#### The bridge to the next approach

> "This would pass. But I go through all 10,000 conditions for every single place, and most of them haven't changed. When I place a number, only the conditions that start with it are settled. So I keep a count for every number: how many conditions still hold it back. When I place x, I lower the counts of the numbers that wait for x. When a count reaches 0, that number is free."

### Approach 3: Two topological sorts with counters (recommended)

#### What I say out loud

> "I do the same with bookkeeping. For every number I store who waits for it, and how many conditions it is waiting for itself. All numbers with 0 go into a queue. I take one out, give it the next place, and lower the counts of those behind it. Who reaches 0 joins the queue. If fewer than k numbers come out, there's a cycle. I do this once for rows and once for columns."

#### Intuition

The conditions form a directed graph: an arrow from a to b for each condition `[a, b]`. The two lists give two separate graphs on the same numbers.

```mermaid title="Example 1: two separate graphs"
flowchart LR
    subgraph R["row conditions"]
        R1["1"] --> R2["2"]
        R3["3"] --> R2
    end
    subgraph C["column conditions"]
        C3["3"] --> C2["2"]
        C2 --> C1["1"]
    end
```

Notice that 1 comes before 2 on the left side and after 2 on the right side. That is no contradiction. If you put both lists into one graph, you would see a cycle where there is none.

The method with counters and a queue is called **Kahn's algorithm**.

#### Algorithm

1. `places(k, conditions)`: for each `[a, b]`, add b to the list of a, and add 1 to `waiting[b]`.
2. Put all x with `waiting[x] = 0` into the queue `free`.
3. Take x out, give it the next place. For each y in the list of x: lower `waiting[y]`; if it is 0, add y to `free`.
4. If all k numbers got a place, return the places, otherwise `null`.
5. Call it twice and fill the table as in Approach 2.

#### Why it is correct

- **Invariant:** `waiting[y]` is the number of conditions `[x, y]` in the list, copies included, whose x is not placed yet.
- **A placed number has all its predecessors before it.** It entered the queue when this count was 0.
- **Copies cancel out.** A condition that is listed twice adds y twice to the list of x and 2 to the count. When x is placed, the loop meets y twice and subtracts 2.
- **Fewer than k places means a contradiction.** Each number that is left over waits for another one that is left over, so there is a cycle, as in Approach 2.
- **Two separate sorts are enough.** The row of a number is used only in row conditions, the column only in column conditions. A valid table exists exactly if both sorts succeed.

**The 20-second version to say to the interviewer:**

> "Row conditions speak only about rows, column conditions only about columns, so I solve them separately. With k rows for k numbers I can give each number its own row, so the rows are a topological order of the row conditions. The same for the columns. All rows are different, so no two numbers share a cell. If one of the graphs has a cycle, the table is impossible, and the sort notices it because not all numbers come out."

#### Dry run

Example 1.

| Task | Taken | Place | Counts after, for 1, 2, 3 | Queue after |
|---|---|---|---|---|
| rows, start | | | 0, 2, 0 | 1, 3 |
| rows | 1 | 0 | 0, 1, 0 | 3 |
| rows | 3 | 1 | 0, 0, 0 | 2 |
| rows | 2 | 2 | 0, 0, 0 | empty |
| columns, start | | | 1, 1, 0 | 3 |
| columns | 3 | 0 | 1, 0, 0 | 2 |
| columns | 2 | 1 | 0, 0, 0 | 1 |
| columns | 1 | 2 | 0, 0, 0 | empty |

Now 1 goes to row 0, column 2. Then 2 goes to row 2, column 1, and 3 to row 1, column 0. The result is `[[0, 0, 1], [3, 0, 0], [0, 2, 0]]`.

#### Java code

```java title="Approach 3: two topological sorts (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[][] buildMatrix(int k, int[][] rowConditions, int[][] colConditions) {
        int[] row = places(k, rowConditions);
        int[] col = places(k, colConditions);
        if (row == null || col == null) return new int[0][0];
        int[][] matrix = new int[k][k];
        for (int x = 1; x <= k; x++) matrix[row[x]][col[x]] = x;
        return matrix;
    }

    /** A place from 0 to k - 1 for every number that respects all conditions, or null. */
    private int[] places(int k, int[][] conditions) {
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= k; i++) next.add(new ArrayList<>());
        int[] waiting = new int[k + 1];                     // conditions [?, x] that are still open
        for (int[] c : conditions) {
            next.get(c[0]).add(c[1]);
            waiting[c[1]]++;                                // a repeated condition counts twice, in both
        }
        ArrayDeque<Integer> free = new ArrayDeque<>();
        for (int x = 1; x <= k; x++) if (waiting[x] == 0) free.add(x);
        int[] place = new int[k + 1];
        int used = 0;
        while (!free.isEmpty()) {
            int x = free.remove();
            place[x] = used++;
            for (int y : next.get(x)) if (--waiting[y] == 0) free.add(y);
        }
        return used == k ? place : null;                    // less than k: the rest is held by a cycle
    }
}
```

#### Time complexity

**O(k² + r + c)** for r row conditions and c column conditions. In each sort every number enters the queue at most once, and every condition is used once when it is stored and at most once when it is removed. Creating the table costs k² steps. For the largest input that is 160,000 cells and 20,000 conditions.

#### Space complexity

**O(k + r + c)** besides the result, which has k² cells: the lists have one entry per condition, and the arrays and the queue have up to k + 1.

## 5. Comparison table

k = size of the table, r and c = number of row and column conditions. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all cells | depends on the first solution | about k^(2k) · (r + c), hopeless from k = 6 | O(k) |
| 2. Look for a free number | O(k · (k + r + c)) | O(k · (k + r + c)) | O(k) |
| 3. Two topological sorts | O(k² + r + c) | O(k² + r + c) | O(k + r + c) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all cells | Needs no idea | Only for k up to about 4 | As a reference for tests |
| 2. Look for a free number | Short; no graph; copies do no harm at all | Reads all conditions k times | If k is small, or to have something that works quickly |
| 3. Two topological sorts | Each condition is used once | Needs lists and careful counting | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the separation of rows and columns first, because that is the real solution. The sort is standard.

**Is it optimal?** Yes, up to a constant factor. The result has k² cells, and in the worst case every condition must be read, because one more condition can make the table impossible.

**When another one is better in practice:** for these limits, Approach 2 does about 8 million steps. In a small internal tool, I would accept it. It has less code and fewer places for a mistake with copies.

**Where to stop:** when the helper method works for one list. Do not try to handle both lists in one pass.

## 7. Interview script: code it and test it

### What I say while coding

> "One helper, `places`, called twice. It returns the place of each number, not the order itself. For the table I need to ask 'where is x?', so an array that is indexed by the number is what I want."

> "If the helper returns null, there's a contradiction. I check both results before I use one of them."

> "I don't remove duplicates. The same condition goes twice into the list and twice into the count, so it comes out even."

> "`used` counts the places given. At the end it has to be k."

> "The table is filled with zeros by Java, so I only write k cells."

### Testing out loud

**Example 1 (normal case):** the row order is 1, 3, 2, the column order 3, 2, 1. Returns `[[0, 0, 1], [3, 0, 0], [0, 2, 0]]`. 1 and 3 are above 2, 2 is left of 1, 3 is left of 2. Correct.

**Example 2 (a cycle):** the counts for the rows are 1, 1 and 2. Nobody is free, `used` stays 0, the helper returns null. Returns `[]`. Correct.

**The smallest table:** `k = 2`, `[[1, 2]]`, `[[1, 2]]`. Both orders are 1, 2. Returns `[[1, 0], [0, 2]]`. Correct.

**Opposite wishes:** `k = 2`, `[[1, 2]]`, `[[2, 1]]`. Rows 1, 2 and columns 2, 1. Returns `[[0, 1], [2, 0]]`. 1 is above 2, and 2 is left of 1. Correct.

**A contradiction only in the columns:** `k = 2`, `[[1, 2]]`, `[[1, 2], [2, 1]]`. The rows are fine. In the columns both counts are 1, so nobody is free. Returns `[]`. Correct.

**The same condition twice:** `k = 2`, `[[1, 2], [1, 2]]`, `[[1, 2]]`. The count of 2 is 2. Taking 1 lowers it twice. Returns `[[1, 0], [0, 2]]`. Correct.

**Numbers without conditions:** `k = 4`, `[[4, 3]]`, `[[2, 1]]`. The row order is 1, 2, 4, 3, the column order 2, 3, 4, 1. Returns `[[0, 0, 0, 1], [2, 0, 0, 0], [0, 0, 4, 0], [0, 3, 0, 0]]`. All four numbers are there, 4 is above 3, and 2 is left of 1. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | "Above" is not "directly above", empty result, copies |
| Naive idea | 3 min | All cells, 504 tables for k = 3 |
| Rows and columns apart | 6 min | Why they are independent, why one number per row is enough |
| One line of numbers | 5 min | Free numbers, cycles |
| Code | 11 min | The helper, then the table |
| Trace | 5 min | Example 1, a copy, a cycle in the columns |
| Challenges and follow-ups | 11 min | |

**Where the time should go:** into the two arguments of the third row. An interviewer who hears "two topological sorts" will ask why that is allowed.

**If you get stuck:**

1. Forget the columns. Solve the problem with row conditions only.
2. Then forget the table. You have k numbers, one line, and rules "a before b".
3. If you do not remember the counting method, write Approach 2. It is correct and fast enough for these limits.

## 9. Interviewer challenges

### About the idea

#### Why may you treat rows and columns separately?

**What they are testing:** the central step of the solution.

**How to reason:** ask which facts a condition uses, and whether the choice for rows limits the choice for columns.

**What I say:** "A row condition compares two row numbers and nothing else. A column condition compares two column numbers. The only connection is that two numbers must not share a cell. If all my rows are different, that can't happen, whatever the columns are. So any row solution fits together with any column solution."

**Nuance:** if a condition mixed the two, for example "1 is above 2 or left of 2", the separation would be gone, and the problem would become much harder.

#### Could you lose solutions by giving each number its own row?

**What they are testing:** whether you justify a simplification.

**How to reason:** start with any valid table, and turn it into one of my form.

**What I say:** "No. Take any valid table and list its numbers row by row from top to bottom. Numbers from the same row come in any order. If a was in a higher row than b, then a is before b in the list. So the list meets all row conditions, and there's room for it, because there are k rows. If a solution exists, one of my form exists too."

**Nuance:** with fewer rows than numbers this argument fails. Then the length of the longest chain decides.

### About the details

#### The second example has a condition twice. What could go wrong?

**What they are testing:** whether your counts and your lists agree.

**How to reason:** there are two places where a condition is recorded: the count of b and the list of a. A copy has to be in both or in neither.

**What I say:** "If I removed the copy from the list but still counted it, b would wait for two and be released only once. It would never become free, and I'd return an empty table for a solvable input. With `[[1, 2], [1, 2]]` and k = 2 that really happens. In my code each copy goes into both, so it's consistent."

**Nuance:** a set of pairs would work too, if the count goes up only when the pair is new. [[nc-alien-dictionary|Alien Dictionary]] does it like that, because its rules are stored in a table.

#### How would you test a method with many right answers?

**What they are testing:** testing beyond "expected equals actual".

**How to reason:** list the properties of a right answer and check each.

**What I say:** "I'd write a checker. The table has k rows and k columns, each number occurs once, and every condition holds. If the method returns an empty table, I need to know that there's really no solution. For that I compute with a slow second method whether some number has to come before itself."

**Nuance:** the tests for this page work like that.

## 10. Follow-up questions the interviewer might ask

**"Use as few rows as possible."**
Now numbers may share a row. The row of a number is the length of the longest chain of conditions that ends in it, starting with 0. The number of rows is the longest chain. Compute it in topological order, as in [[cses-longest-flight-route|Longest Flight Route]]: O(k + r) time. But numbers in the same row need different columns, which the column order gives you, because all its places are different.

**"Which conditions are to blame if there is no solution?"**
Take any number that was left over. Go from it to a left-over number that it waits for, and on from there. After at most k steps a number repeats, and the numbers in between form a cycle. O(k + r) time and space.

**"Is the answer unique?"**
In the form with one number per row and column, it is unique if each of the two queues never holds more than one number. Then there was never a choice. O(k² + r + c).

**"Return the smallest table in some order, for example with small numbers in the upper rows."**
First agree on what "smallest" means. If the row order has to be alphabetically smallest, use a min-heap instead of the queue: O(k log k + r). "Number 1 as high as possible, then number 2" is a different question, see [[cses-course-schedule-ii|Course Schedule II]].

**"A third dimension: conditions for the depth as well."**
A third independent sort. The time grows by one more O(k + number of conditions), apart from the size of the output.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **One graph for both lists.** In Example 1 the row list has 1 before 2, and the column list has 2 before 1. In one graph that is a cycle, and the program returns `[]` although a table exists (verified).
- **Using the row order for the columns too.** Example 1 then gives `[[1, 0, 0], [0, 3, 0], [0, 0, 2]]`, where 2 is not left of 1 (verified).
- **Expecting exactly the table of the example.** Any table that meets the conditions is accepted.

### Implementation mistakes

> [!MISTAKE] Counting a copy that is not in the list
> With `if (!next.get(a).contains(b)) next.get(a).add(b);` and `waiting[b]++` outside the `if`, `k = 2` with `[[1, 2], [1, 2]]` and `[[1, 2]]` returns `[]` instead of `[[1, 0], [0, 2]]` (verified).

- **Checking only the rows for a contradiction.** If the columns have a cycle, the helper returns `null`, and the first access throws a `NullPointerException` (verified with the edge case above).
- **Mixing up "the order" and "the places".** The order says which number is at place 0. For the table you need the place of number x. For the order 1, 3, 2 the two look the same, so test with an order such as 2, 3, 1.
- **Swapping row and column when writing the cell.** Example 1 then gives `[[0, 3, 0], [0, 0, 2], [1, 0, 0]]`, where 1 is below 2 (verified).
- **Forgetting numbers without conditions.** They must be in the queue from the start.

## 12. Pattern recognition

**The pattern:** a problem in two dimensions that falls apart into two independent problems in one dimension. Each one asks for a topological order.

**Signals in the problem statement:**

- Two separate lists of conditions, and each speaks about one direction only.
- "Strictly above", "strictly left of": rules of the form "a before b".
- "Return any", and a special answer if the conditions contradict each other.
- As much room (k rows) as there are things to place (k numbers).

**Related problems in this list:**

- [[nc-course-schedule-ii|Course Schedule II]]: one topological order, with an empty answer for a cycle.
- [[cses-course-schedule|Course Schedule]]: the same as a complete program for large inputs.
- [[nc-alien-dictionary|Alien Dictionary]]: the rules are hidden in a sorted list.
- [[cses-acyclic-graph-edges|Acyclic Graph Edges]]: the order can be chosen freely.
- [[nc-n-queens|N-Queens]]: one piece per row as well, but there rows and columns can't be separated from the diagonals.

**Takeaway:** before you search for a hard algorithm, ask which parts of the answer do not influence each other.

## 13. 60-second revision card

**Key insight:** row conditions and column conditions never influence each other. Sort the numbers topologically once for the rows and once for the columns.

**Invariant:** `waiting[y]` counts the conditions, copies included, whose first number has no place yet. A number gets a place only when its count is 0.

**Complexity:** O(k² + r + c) time, O(k + r + c) auxiliary space.

**Code skeleton:**

```java title="Build Matrix With Conditions with two topological sorts"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[][] buildMatrix(int k, int[][] rowConditions, int[][] colConditions) {
        int[] row = places(k, rowConditions);
        int[] col = places(k, colConditions);
        if (row == null || col == null) return new int[0][0];
        int[][] matrix = new int[k][k];
        for (int x = 1; x <= k; x++) matrix[row[x]][col[x]] = x;
        return matrix;
    }

    private int[] places(int k, int[][] conditions) {
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= k; i++) next.add(new ArrayList<>());
        int[] waiting = new int[k + 1];
        for (int[] c : conditions) {
            next.get(c[0]).add(c[1]);
            waiting[c[1]]++;
        }
        ArrayDeque<Integer> free = new ArrayDeque<>();
        for (int x = 1; x <= k; x++) if (waiting[x] == 0) free.add(x);
        int[] place = new int[k + 1];
        int used = 0;
        while (!free.isEmpty()) {
            int x = free.remove();
            place[x] = used++;
            for (int y : next.get(x)) if (--waiting[y] == 0) free.add(y);
        }
        return used == k ? place : null;
    }
}
```

**Main traps:**

- Two graphs, not one.
- Copies of a condition go into the list and into the count.
- A cycle in either list gives an empty table.
- The table needs places by number, not the order.

**What to say in one breath:** "Rows and columns are independent, and with k rows each number can have its own. So the rows are a topological order of the row conditions and the columns one of the column conditions. I count for every number how many conditions hold it back, release it at zero, and return an empty table if one of the sorts gets stuck. O(k² plus the number of conditions)."
