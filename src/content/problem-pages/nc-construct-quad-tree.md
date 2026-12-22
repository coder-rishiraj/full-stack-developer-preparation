---
problemId: nc-construct-quad-tree
title: Construct Quad Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/construct-quad-tree/
difficulty: medium
patterns: [trees, recursion, divide-and-conquer, prefix-sum]
relatedLessons: [a1-recursion, a6-nary-trees, a6-dfs, a2-prefix-suffix, a2-matrix]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a square grid of n × n cells. Every cell holds 0 or 1. Turn the grid into a tree and return its root. The tree is called a **quad tree**, because a node has either four children or none.

Each node stands for a square part of the grid:

- If all cells of the square have the same value, the node is a **leaf**. `isLeaf` is true, `val` says whether the cells are 1, and all four children are `null`.
- If the square contains both values, `isLeaf` is false, and the node has four children for the four quarters of the square: `topLeft`, `topRight`, `bottomLeft`, `bottomRight`. Its `val` may be anything.

The root stands for the whole grid.

The judge prints a tree level by level. Every node is shown as `[isLeaf, val]`, with 1 for true and 0 for false. A missing child is shown as `null`.

**Example 1**

- Input: `grid = [[0, 1], [1, 0]]`
- Output: `[[0, 1], [1, 0], [1, 1], [1, 1], [1, 0]]`
- Why: the grid holds both values, so the root is not a leaf. Its four children are single cells with the values 0, 1, 1, 0.

**Example 2**

- Input: an 8 × 8 grid. The left half is all 1. The right half is 0, except for rows 2 and 3 (counted from 0), which are 1.
- Output: `[[0, 1], [1, 1], [0, 1], [1, 1], [1, 0], null, null, null, null, [1, 0], [1, 0], [1, 1], [1, 1]]`
- Why: the top left quarter is all 1, the bottom left is all 1, and the bottom right is all 0. Only the top right quarter is mixed. It splits into two quarters of 0 and two of 1.

**What the problem statement guarantees**

- The grid has n rows and n columns.
- n is a power of two: 1, 2, 4, 8, 16, 32 or 64.
- Every cell is 0 or 1.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The statement is longer than the solution. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw a 4 × 4 grid with a few 1s, and draw its tree by hand.
3. Write down which numbers describe one square of the grid.
4. Write the code and check it with your drawing.
5. Then ask: how often does my code look at the same cell?

> [!HINT] Hint 1: a small nudge
> The rule for a quarter of the grid is word for word the rule for the whole grid. What does your method need to know in order to work on a part of the grid?

> [!HINT] Hint 2: the kind of tool you need
> Use a method that receives a square as three numbers: the row and column of its top left corner, and its side length. It returns the node for that square and calls itself for the four quarters.

> [!HINT] Hint 3: almost the whole plan
> You do not have to look at a square to find out whether it is uniform. Build its four children first, down to single cells. If all four are leaves with the same value, the whole square has that value: return one leaf. Otherwise return a node with these four children.

**Check yourself before revealing the walkthrough**

- [ ] My tree for Example 1 has 5 nodes, and for Example 2 it has 9
- [ ] A grid of equal cells gives one single leaf
- [ ] My quarters are in the right order, also when a quarter is split again
- [ ] I can say how many cells my code reads for a 64 × 64 checkerboard

## 3. Interview script: understand the problem (≈3 min)

**Me:** I turn a square grid of 0s and 1s into a tree. A square with one value is a leaf. A mixed square gets four children, one per quarter. And the quarters follow the same rule again?

**Interviewer:** Yes, until every part has one value.

**Me:** Is the side length always a power of two? Otherwise I couldn't cut it into equal quarters all the way.

**Interviewer:** Always. At most 64.

**Me:** Then the smallest square is one cell, and one cell always has one value. So the splitting ends there at the latest. What do I put into `val` when a node isn't a leaf?

**Interviewer:** Anything. It isn't checked.

**Me:** Must the tree be as small as possible? I could split a uniform square anyway and still describe the same grid.

**Interviewer:** If a square has one value, it has to be a leaf.

**Me:** So there is one right tree for each grid, apart from `val` in the inner nodes. Let me draw a small one.

> The grid is
>
> `1 1 0 1`
>
> `1 1 1 1`
>
> `0 0 1 1`
>
> `0 0 1 1`

**Me:** The whole grid is mixed, so the root has four children. Top left is all 1: a leaf. Top right has a 0: it's mixed, so it gets four children, the cells 0, 1, 1, 1. Bottom left is all 0, bottom right is all 1. That's 1 + 4 + 4 = 9 nodes.

**Interviewer:** Good. How would you decide whether a square is mixed?

**Me:** Looking at all its cells works. But then a cell is looked at again in each smaller square. I'll start with that and see whether I can avoid it.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n is a power of two, 1 ≤ n ≤ 64 | Every square can be cut into four equal quarters, down to single cells. There are at most 7 sizes: 64, 32, 16, 8, 4, 2, 1. |
| At most 64 × 64 = 4096 cells | Any sensible method is fast enough. The difference between the approaches is about ideas, not about passing. |
| Cells are 0 or 1 | The number of 1s tells whether a square is uniform: none, or all. |
| `val` of an inner node is free | I pick `true`. No code may depend on it. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A uniform square must be a leaf | I may not return a node with four equal leaves. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The grid should not be changed | The caller may still need it, and no approach needs to change it. |
| Every position in the tree gets its own node | Sharing one leaf object between several places would save memory, but it surprises anyone who changes a node later. |

### Edge cases I will keep in mind

- n = 1: the root itself is a leaf.
- All cells equal: one leaf, for every n.
- A checkerboard: every square above one cell is mixed, so the tree is as large as possible.
- One different cell in a corner: one long branch, and everything else is a leaf.

## 4. Think out loud: from first idea to best solution

> "The statement already describes the recursion. The first version follows it literally: count the 1s in the square, and split if they are mixed. That reads each cell once per level. I can answer the counting question in constant time with prefix sums. Or I turn the order around: build the children first, and look at them instead of at the cells. That needs no counting at all."

### Approach 1: Count the ones in every square

#### What I say out loud

> "My method gets a square: row, column, size. It counts the ones. If there are none, or if every cell is a one, it returns a leaf. Otherwise it calls itself for the four quarters. That's the definition as code. A cell gets counted again on every level."

#### Intuition

The three numbers `row`, `col`, `size` describe any square of the grid. With `half = size / 2`, the four quarters start here:

```text
               col            col + half
             +--------------+--------------+
row          |   topLeft    |   topRight   |
             +--------------+--------------+
row + half   |  bottomLeft  |  bottomRight |
             +--------------+--------------+
```

Moving right adds `half` to the column. Moving down adds `half` to the row. The offsets are added to the square's own corner, not to the corner of the grid.

This is **[[a1-recursion|recursion]]** with four calls instead of one or two.

#### Algorithm

1. `build(row, col, size)`: count the ones in the square.
2. If the count is 0 or `size · size`, return a leaf. Its `val` is true if there are ones.
3. Otherwise return an inner node whose children are `build` of the four quarters.
4. Start with the whole grid: `build(0, 0, n)`.

#### Why it is correct

- **Leaf or not:** the values are only 0 and 1. So "no ones" and "only ones" are exactly the uniform cases.
- **The children** cover the four quarters in the order that the statement asks for.
- **It ends:** each call halves the size. A square with one cell has 0 or 1 = 1 · 1 ones, so it is always a leaf and never gets split.

#### Dry run

The grid from the interview.

```text
1 1 | 0 1
1 1 | 1 1
----+----
0 0 | 1 1
0 0 | 1 1
```

| Square (row, col, size) | Ones | Cells | Result |
|---|---|---|---|
| (0, 0, 4) | 11 | 16 | mixed: split |
| (0, 0, 2) | 4 | 4 | leaf 1 |
| (0, 2, 2) | 3 | 4 | mixed: split |
| (0, 2, 1) | 0 | 1 | leaf 0 |
| (0, 3, 1) | 1 | 1 | leaf 1 |
| (1, 2, 1) | 1 | 1 | leaf 1 |
| (1, 3, 1) | 1 | 1 | leaf 1 |
| (2, 0, 2) | 0 | 4 | leaf 0 |
| (2, 2, 2) | 4 | 4 | leaf 1 |

The counts read 36 cells, although the grid has only 16. The tree has 9 nodes:

```mermaid title="The tree for the example grid"
flowchart TD
    R["root: mixed"] --> A["topLeft: 1"]
    R --> B["topRight: mixed"]
    R --> C["bottomLeft: 0"]
    R --> D["bottomRight: 1"]
    B --> E["topLeft: 0"]
    B --> F["topRight: 1"]
    B --> G["bottomLeft: 1"]
    B --> H["bottomRight: 1"]
```

#### Java code

```java title="Approach 1: count the ones in every square"
class Solution {
    public Node construct(int[][] grid) {
        return build(grid, 0, 0, grid.length);
    }

    /** The tree for the square with top-left corner (row, col) and the given side length. */
    private static Node build(int[][] grid, int row, int col, int size) {
        int ones = countOnes(grid, row, col, size);
        if (ones == 0 || ones == size * size) {
            return new Node(ones > 0, true);     // all cells equal: a leaf
        }
        int half = size / 2;
        return new Node(true, false,             // val does not matter here
                build(grid, row, col, half),
                build(grid, row, col + half, half),
                build(grid, row + half, col, half),
                build(grid, row + half, col + half, half));
    }

    private static int countOnes(int[][] grid, int row, int col, int size) {
        int ones = 0;
        for (int r = row; r < row + size; r++) {
            for (int c = col; c < col + size; c++) {
                ones += grid[r][c];
            }
        }
        return ones;
    }
}
```

#### Time complexity

**O(n² log n)** in the worst case. On each level, the squares together have at most n² cells, and there are log₂ n + 1 levels. A checkerboard reaches this: for n = 64, 7 levels · 4096 cells = 28,672 reads. If the whole grid has one value, there is one count of n² cells and nothing more.

#### Space complexity

**O(log n) auxiliary space**: at most log₂ n + 1 calls wait at the same time, 7 for n = 64. The tree is the output and is not counted. It has up to 5461 nodes for n = 64.

#### The bridge to the next approach

> "The large square counts all its cells. Then its quarters count the same cells again. The question is always the same: how many ones are in this square? For many questions of that kind about a grid that doesn't change, there is a known tool: prefix sums. I prepare one table, and then each question takes four lookups."

### Approach 2: Count with prefix sums

#### What I say out loud

> "I build a table once. `sum[r][c]` is the number of ones in the first r rows and the first c columns. The ones of any square are then four entries of the table, added and subtracted. The recursion stays the same. Only the counting becomes O(1)."

#### Intuition

A **prefix sum** in two dimensions counts everything above and to the left of a point. To get one square, take the large rectangle up to its bottom right corner. Subtract the part above it and the part to the left of it. The corner that lies in both was subtracted twice, so add it once.

```text
          col      col + size
     +-----+----------+
     |  D  |    B     |
row  +-----+----------+
     |  C  |  square  |
     +-----+----------+  row + size

square = (all four) − (D + B) − (D + C) + D
```

The page [[nc-range-sum-query-2d-immutable|Range Sum Query 2D]] explains this table in detail.

#### Algorithm

1. Build `sum` with n + 1 rows and columns, where row 0 and column 0 are zero.
2. `build(row, col, size)`: compute the ones with four lookups.
3. Continue as in Approach 1.

#### Why it is correct

The table gives the same count as the loops of Approach 1, by the picture above. Everything else is unchanged.

#### Dry run

The same grid. This is the finished table:

| | c = 0 | c = 1 | c = 2 | c = 3 | c = 4 |
|---|---|---|---|---|---|
| **r = 0** | 0 | 0 | 0 | 0 | 0 |
| **r = 1** | 0 | 1 | 2 | 2 | 3 |
| **r = 2** | 0 | 2 | 4 | 5 | 7 |
| **r = 3** | 0 | 2 | 4 | 6 | 9 |
| **r = 4** | 0 | 2 | 4 | 7 | 11 |

| Square (row, col, size) | Calculation | Ones | Result |
|---|---|---|---|
| (0, 0, 4) | 11 − 0 − 0 + 0 | 11 | split |
| (0, 0, 2) | 4 − 0 − 0 + 0 | 4 | leaf 1 |
| (0, 2, 2) | 7 − 0 − 4 + 0 | 3 | split |
| (0, 2, 1) | 2 − 0 − 2 + 0 | 0 | leaf 0 |
| (0, 3, 1) | 3 − 0 − 2 + 0 | 1 | leaf 1 |
| (1, 2, 1) | 5 − 2 − 4 + 2 | 1 | leaf 1 |
| (1, 3, 1) | 7 − 3 − 5 + 2 | 1 | leaf 1 |
| (2, 0, 2) | 4 − 4 − 0 + 0 | 0 | leaf 0 |
| (2, 2, 2) | 11 − 7 − 4 + 4 | 4 | leaf 1 |

#### Java code

```java title="Approach 2: count with prefix sums"
class Solution {
    public Node construct(int[][] grid) {
        int n = grid.length;
        int[][] sum = new int[n + 1][n + 1];     // sum[r][c]: ones in the first r rows and c columns
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                sum[r + 1][c + 1] = grid[r][c] + sum[r][c + 1] + sum[r + 1][c] - sum[r][c];
            }
        }
        return build(sum, 0, 0, n);
    }

    /** The tree for the square with top-left corner (row, col) and the given side length. */
    private static Node build(int[][] sum, int row, int col, int size) {
        int ones = sum[row + size][col + size] - sum[row][col + size]
                - sum[row + size][col] + sum[row][col];
        if (ones == 0 || ones == size * size) {
            return new Node(ones > 0, true);     // all cells equal: a leaf
        }
        int half = size / 2;
        return new Node(true, false,             // val does not matter here
                build(sum, row, col, half),
                build(sum, row, col + half, half),
                build(sum, row + half, col, half),
                build(sum, row + half, col + half, half));
    }
}
```

#### Time complexity

**O(n²)**: the table takes n² steps. Then each node of the tree costs O(1), and there are at most about 4/3 · n² nodes: n² single cells, a quarter of that one level higher, and so on.

For n = 64 the gain is small. A checkerboard needs 4096 steps for the table and 5461 questions with four lookups each. That is about the same amount of work as the 28,672 reads before. Only for much larger grids does the difference show.

#### Space complexity

**O(n²) auxiliary space** for the table, plus O(log n) on the call stack.

#### The bridge to the next approach

> "The time is optimal now, but I pay with a second grid. And I still ask about each square from the outside, before I split it. What if I ask afterwards? When the four children are finished, they already know everything about their quarters. If all four are leaves with the same value, the whole square has that value. So I need no count and no table."

### Approach 3: Build the children first, then merge (recommended)

#### What I say out loud

> "I go down to single cells. A single cell is a leaf. On the way back up, I look at the four finished children. If all four are leaves and have the same value, I throw them away and return one leaf for the whole square. Otherwise I return a node with these four children. Every cell is read once."

#### Intuition

Approach 1 works from the top: look first, then split. This one works from the bottom: split first, then look at the results. The four children answer the question "is this square uniform?" in constant time.

```text
top right quarter         top left quarter

0 1    four leaves        1 1    four leaves
1 1    0, 1, 1, 1         1 1    1, 1, 1, 1

not all equal:            all equal:
keep them under           return one leaf
an inner node             with value 1
```

Both conditions are needed: "all are leaves" and "all have the same value". An inner node has a `val` too, but it says nothing about its cells.

Solving the children first and then combining their answers is also how many tree problems work, such as the height of a tree. (See [[a6-dfs|Depth-First Search]].)

#### Algorithm

1. `build(row, col, size)`: if `size` is 1, return a leaf with the value of the cell.
2. Build the four quarters.
3. If all four are leaves and their values are equal, return one of them. It is a leaf with the right value, so it can stand for the whole square.
4. Otherwise return an inner node with the four children.

#### Why it is correct

The claim: `build` returns the right tree for its square. By induction on the size.

- **Size 1:** one cell is uniform, so a leaf is right.
- **Uniform square:** all four quarters are uniform with the same value. By assumption, their trees are leaves with that value. So step 3 returns one leaf.
- **Mixed square:** then step 3 must not apply. If all four children were leaves with the same value, all cells would have that value, and the square would not be mixed. So step 4 returns an inner node, with the right trees as children.

**The 20-second version to say to the interviewer:**

> "Each call returns the correct tree for its square. A single cell is a leaf. For a larger square I build the four quarters. The square is uniform exactly when all four are leaves with the same value. Then I return one leaf, otherwise a node with the four children. Each cell is read once, so it's O(n²) time, and only the call stack as extra memory."

#### Dry run

The same grid. The rows are in the order in which the calls with size above 1 finish.

| Square (row, col, size) | Children (leaf value, or "mixed") | Returns |
|---|---|---|
| (0, 0, 2) | 1, 1, 1, 1 | leaf 1 |
| (0, 2, 2) | 0, 1, 1, 1 | node with 4 children |
| (2, 0, 2) | 0, 0, 0, 0 | leaf 0 |
| (2, 2, 2) | 1, 1, 1, 1 | leaf 1 |
| (0, 0, 4) | 1, mixed, 0, 1 | node with 4 children |

All 16 cells were read once. The code created 18 nodes: 16 leaves and 2 inner nodes. 9 of them are in the tree. The other 9 were left out in the three merges.

#### Java code

```java title="Approach 3: build the children first, then merge (recommended)"
class Solution {
    public Node construct(int[][] grid) {
        return build(grid, 0, 0, grid.length);
    }

    /** The tree for the square with top-left corner (row, col) and the given side length. */
    private static Node build(int[][] grid, int row, int col, int size) {
        if (size == 1) {
            return new Node(grid[row][col] == 1, true);   // one cell is always a leaf
        }
        int half = size / 2;
        Node topLeft = build(grid, row, col, half);
        Node topRight = build(grid, row, col + half, half);
        Node bottomLeft = build(grid, row + half, col, half);
        Node bottomRight = build(grid, row + half, col + half, half);
        if (topLeft.isLeaf && topRight.isLeaf && bottomLeft.isLeaf && bottomRight.isLeaf
                && topLeft.val == topRight.val && topLeft.val == bottomLeft.val
                && topLeft.val == bottomRight.val) {
            return topLeft;                      // four equal leaves: one leaf stands for all of them
        }
        return new Node(true, false, topLeft, topRight, bottomLeft, bottomRight);   // val does not matter
    }
}
```

#### Time complexity

**O(n²) in every case.** The calls go down to every single cell, so there are n² + n²/4 + … + 1 calls, less than 4/3 · n². For n = 64 that is 5461 calls. Each does a constant number of steps.

#### Space complexity

**O(log n) auxiliary space** for the call stack, at most 7 calls for n = 64. At any moment, at most three finished children wait on each level, besides the nodes that belong to the final tree. The nodes left out in merges become garbage, which Java cleans up.

## 5. Comparison table

n = side length of the grid, so there are n² cells. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count the ones in every square | O(n² log n) | O(n² log n) | O(log n) |
| 2. Count with prefix sums | O(n²) | O(n²) | O(n²) |
| 3. Build the children first, then merge | O(n²) | O(n²) | O(log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count the ones in every square | Follows the statement word for word; makes no node in vain | Reads a cell once per level | As the first version; with n ≤ 64 it is fast enough |
| 2. Count with prefix sums | O(1) per square; one table serves many questions | A second grid in memory; signs and indices are easy to mix up | If the table is needed anyway |
| 3. Build the children first, then merge | Reads each cell once; needs no counting | Always goes down to single cells, also in a uniform grid | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is the shortest one that is optimal, and it shows that you can let a recursion return something useful.

**Is it optimal?** Yes. In the worst case, every algorithm must look at every cell: changing one cell of a uniform grid changes the tree. So O(n²) time is needed. The extra memory is only the call stack.

**When Approach 1 is good enough:** with n ≤ 64, always. If you stop counting at the first difference, you also avoid most of the repeated reads. Say that you know its bound, and then improve it.

**When to stop:** after Approach 3 is traced for a mixed and for a uniform grid. Avoiding the short-lived leaves is not worth more code.

## 7. Interview script: code it and test it

### What I say while coding

> "The public method calls a helper with the whole grid: row 0, column 0, size n."

> "Base case: size 1. The cell's value decides `val`, and `isLeaf` is true."

> "Then `half`, and four calls. I name the results after the four quarters, so I can't mix up the order. Top right adds `half` to the column. Bottom left adds `half` to the row."

> "Now the check. First that all four are leaves, then that their values are equal. The first part matters, because the `val` of an inner node means nothing."

> "If it holds, I return `topLeft`, which is already the leaf I need. Otherwise a new node with the four children."

If the long condition bothers you, move it into a small method `sameLeaves(a, b, c, d)`. That reads better and changes nothing.

### Testing out loud

**Normal case:** the 4 × 4 grid from the dry run. Top left merges to 1, top right stays split, bottom left merges to 0, bottom right merges to 1. The root has one inner child, so it is not merged. 9 nodes. Correct.

**One cell, n = 1:** `[[1]]`. Size is 1, so it returns a leaf with `val` true. The output is `[[1, 1]]`. Correct.

**All equal:** `[[1, 1], [1, 1]]`. Four leaves with value 1, so one leaf is returned: `[[1, 1]]`. For larger uniform grids the same happens again on each level. Correct.

**Checkerboard:** `[[0, 1], [1, 0]]`, Example 1. The leaves are 0, 1, 1, 0, not equal. The root gets four children: 5 nodes. On a 4 × 4 checkerboard, each quarter is an inner node. The root's children are not leaves, so nothing merges: 21 nodes. Correct.

**One different cell:** a 4 × 4 grid of 0s with a 1 in the bottom right corner. Three quarters merge to 0. The last one has the leaves 0, 0, 0, 1 and stays split. The root stays split too. 9 nodes. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3–4 min | Leaf rule, `val` of inner nodes, power of two |
| Draw an example | 3 min | A 4 × 4 grid and its tree |
| First version in words | 3 min | Count and split, O(n² log n) |
| Improve | 4–5 min | Prefix sums in one sentence, then the merge |
| Code | 6–7 min | Helper with row, column and size |
| Trace | 5 min | Mixed, uniform, one cell |
| Challenges and follow-ups | the rest, about 15 min | Number of nodes, early exit, operations on two trees |

**Where the time should go:** reading the statement together with the interviewer. It is long, and the node has two fields that are easy to confuse. A drawing of a 4 × 4 grid clears that up quickly.

**If you get stuck:**

1. Forget the tree for a moment. Write a method that says whether a square is uniform.
2. Describe a square with three numbers. If you find yourself copying parts of the grid, stop: the numbers are enough.
3. Write the four quarters into a drawing with their corners before you code them.
4. If the merge does not come to you, finish Approach 1. It is correct and fast enough for these limits.

## 9. Interviewer challenges

### About correctness

#### Why do you check `isLeaf`? Isn't it enough that the four values are equal?

**What they are testing:** whether you know what `val` means in an inner node.

**How to reason:** find a grid where the four children are inner nodes.

**What I say:** "The `val` of an inner node is arbitrary. My code always sets it to `true`. On a 4 × 4 checkerboard, all four quarters are inner nodes, so all four values are equal. Without the check I would merge them and return the first quarter as the answer for the whole grid: 5 nodes instead of 21."

**Nuance:** Example 1, Example 2 and the grid of my dry run all come out right without the check. So this bug survives the usual tests. Test a 4 × 4 checkerboard.

#### Is the tree unique?

**What they are testing:** whether you read the rules closely.

**How to reason:** go through the decisions. Is there a choice anywhere?

**What I say:** "The shape is. A uniform square must be a leaf, a mixed one must be split, and the quarters are fixed. The only freedom is `val` in the inner nodes. So a test should compare the shape and the leaves, and ignore `val` elsewhere."

**Nuance:** without the rule that uniform squares must be leaves, many trees would describe the same grid.

### About complexity

#### How many nodes can the tree have?

**What they are testing:** whether you can add up a geometric series.

**How to reason:** count the nodes per level: 1, 4, 16, … up to n².

**What I say:** "On a checkerboard, every square is split down to single cells. That gives n² leaves, a quarter of that above them, and so on. The sum is (4n² − 1) / 3, so about one third more than the leaves. For n = 64 that's 5461 nodes."

**Nuance:** in that case the tree needs far more memory than the grid, since each node has two flags and four references. A quad tree pays off only for grids with large uniform areas.

#### Can Approach 1 stop counting early? Does that change the bound?

**What they are testing:** whether you can tell an improvement in practice from a better bound that you can prove.

**How to reason:** as soon as a square contains two different values, it is mixed.

**What I say:** "Yes. I compare each cell with the first one and stop at the first difference. On a checkerboard that takes two reads per mixed square. The simple bound of n² per level still holds, but I'd expect much less in practice. The merge gives me O(n²) without having to argue about where the differences are."

**Nuance:** the early exit does not help a uniform square: all its cells must be read. But such a square is a leaf, so its cells are not read again further down.

## 10. Follow-up questions the interviewer might ask

**"Combine two quad trees with OR."**
Walk through both trees together. If one node is a leaf with 1, the result is a leaf with 1. If one is a leaf with 0, the result is the other subtree. Otherwise combine the four pairs of children, and merge them if they are four equal leaves. O(a + b) time for trees with a and b nodes, and O(log n) stack.

**"What is the value of cell (r, c)?"**
Start at the root. While the node is not a leaf, go to the child whose quarter contains the cell, and halve the size. O(log n) time, O(1) memory.

**"One cell changes. Update the tree."**
Walk down to the cell. If you meet a leaf that is larger than one cell, split it into four leaves first. Change the value, and on the way back merge four equal leaves. O(log n) time and memory.

**"The side length is not a power of two."**
Fill the grid up to the next power of two with a value that marks "outside". The side less than doubles, so the time stays O(n²). Or allow quarters of unequal size, and handle empty ones.

**"The cells have colours instead of 0 and 1."**
Approach 3 only compares values, so it works with any type that can be tested for equality. Counting ones, as in Approaches 1 and 2, would no longer be enough. O(n²) time, O(log n) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Copying the quarters into new arrays.** It works, but it copies n² cells per level. Three numbers describe a square.
- **Giving `val` of an inner node a meaning.** It is free, so no decision may depend on it.
- **Forgetting that a uniform square must be a leaf.** A version that always splits down to single cells describes the right grid with the wrong tree.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Merging without the leaf check
> If only the four values are compared, a 4 × 4 checkerboard gives a tree with 5 nodes instead of 21. Example 1 and Example 2 still come out right.

> [!MISTAKE] Comparing the count with `size` instead of `size · size`
> For `[[0, 1], [1, 0]]` there are 2 ones, and the size is 2. The code returns one leaf with value 1.

- **Leaving out the merge:** `[[1, 1], [1, 1]]` gives five nodes instead of one leaf.
- **Exchanging top right and bottom left:** Example 2 gives `[[0, 1], [1, 1], [1, 1], [0, 1], [1, 0], …]`, where the split quarter is in the wrong place. Example 1 hides the mistake, because its grid is symmetric.
- **Using `half` as the corner** instead of `row + half`: right for the whole grid, wrong inside a quarter. For a 4 × 4 grid of 0s with a 1 in the bottom right corner, the 1 disappears from the tree.
- **Setting `isLeaf` to true for inner nodes:** the judge then sees a leaf that has children.

## 12. Pattern recognition

**The pattern:** divide and conquer on a square. Split into four quarters, solve them, and combine the four answers in constant time.

**Signals in the problem statement:**

- A definition that uses itself: "do the same for each quarter".
- A side length that is a power of two.
- A question about a whole area that can be answered from the answers for its parts.

**Related problems in this list:**

- [[nc-range-sum-query-2d-immutable|Range Sum Query 2D]]: the prefix sums of Approach 2.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the smallest example of "children first, then combine".
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: the same step from asking again at every level to returning the answer upwards.
- [[nc-pow-x-n|Pow(x, n)]]: divide and conquer with one part instead of four.

**Takeaway:** if a recursion asks a question about its whole input before each split, check whether the children's results already contain the answer. Asking after the split is often free.

## 13. 60-second revision card

**Key insight:** a square is uniform exactly when its four quarters are leaves with the same value. So build the children first and look at them, not at the cells.

**Invariant:** every call returns the correct tree for its square.

**Complexity:** O(n²) time for n² cells, O(log n) call stack. Counting in every square costs O(n² log n).

**Code skeleton:**

```java title="Quad tree: children first, then merge"
class Solution {
    public Node construct(int[][] grid) {
        return build(grid, 0, 0, grid.length);
    }

    static Node build(int[][] g, int r, int c, int size) {
        if (size == 1) return new Node(g[r][c] == 1, true);
        int h = size / 2;
        Node a = build(g, r, c, h), b = build(g, r, c + h, h);
        Node d = build(g, r + h, c, h), e = build(g, r + h, c + h, h);
        boolean leaves = a.isLeaf && b.isLeaf && d.isLeaf && e.isLeaf;
        if (leaves && a.val == b.val && a.val == d.val && a.val == e.val) return a;
        return new Node(true, false, a, b, d, e);
    }
}
```

**Main traps:**

- Check `isLeaf` of all four children before you compare the values.
- The order is top left, top right, bottom left, bottom right.
- Add `half` to the square's own row and column.
- One cell is always a leaf.

**What to say in one breath:** "A square is given by row, column and size. One cell is a leaf. For a larger square I build the four quarters first. If all four are leaves with the same value, I return one of them, otherwise a new node with the four as children. Every cell is read once: O(n²) time, and the recursion is only log n deep."
