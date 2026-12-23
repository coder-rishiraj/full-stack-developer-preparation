---
problemId: cses-counting-tilings
title: Counting Tilings
source: cses
sourceUrl: https://cses.fi/problemset/task/2181
difficulty: hard
patterns: [dp, bitmask-dp, profile-dp, counting, bit-manipulation]
relatedLessons: [a11-bitmask-dp, a13-bitmasking, a11-grid-dp, a11-state-machine-dp, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You have a grid with n rows and m columns, and as many tiles as you like. Each tile covers two cells that touch at a side, so it lies (two cells next to each other) or it stands (two cells on top of each other). In how many ways can you cover the whole grid, without gaps and without overlap? Print the number modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4 7`
- Output: `781`

**Example 2** (an extra example)

- Input: `3 2`
- Output: `3`
- Why: these are the three ways. Equal letters are one tile.

```text
A A      A A      A B
B B      B C      A B
C C      B C      C C
```

**What the problem statement guarantees**

- 1 ≤ n ≤ 10.
- 1 ≤ m ≤ 1000.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that a covering exists. With an odd number of cells there is none, and the answer is 0.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A pencil and squared paper help more than a keyboard in the first ten minutes.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Find all coverings of a grid with 2 rows and 3 columns, and then of 2 rows and 4 columns.
3. Cover the grid column by column, from left to right. After you have finished some columns, draw the border of the covered part. When is the border not straight?
4. Which of the two limits is small? What could it be used for?
5. Write a solution that can handle 10 rows and 1000 columns, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fill the cells in a fixed order. Suppose that everything up to some place is covered. Two different coverings of this part can have the same border. What do they have in common from here on?

> [!HINT] Hint 2: the kind of tool you need
> The border is described by one yes/no fact per row: is the next cell of this row already covered by a tile that sticks out? With 10 rows there are only 1024 borders. Keep one count for each border, and write a border as a whole number with one bit per row.

> [!HINT] Hint 3: almost the whole plan
> Go through the cells column by column, and from top to bottom in each column. For each border there are few cases. If the cell is covered already, clear its bit. If it is free, put a lying tile: set its bit, because the cell to the right is covered now. Or put a standing tile, if the cell below exists and is free: set the bit of the row below. Add the count to the new border each time. After the last cell, the answer is the count of the border without any covered cell.

**Check yourself before revealing the walkthrough**

- [ ] 3 rows and 2 columns give 3
- [ ] 4 rows and 7 columns give 781
- [ ] 1 row and 1 column give 0
- [ ] 10 rows and 1 column give 1
- [ ] 10 rows and 1000 columns give 789797918, within a second

## 3. Interview script: understand the problem (≈4 min)

**Me:** I cover a grid with tiles of two cells. May I turn the tiles?

**Interviewer:** Yes. They can lie or stand.

**Me:** Must every cell be covered?

**Interviewer:** Yes, each cell by exactly one tile.

**Me:** If one covering is the mirror image of another one, are they the same?

**Interviewer:** No. Count them separately.

**Me:** So with 3 rows and 2 columns there are three coverings, although two of them are mirror images. With 3 × 3 there are 9 cells, and tiles cover 2 cells each. So it's impossible, and the answer is 0?

**Interviewer:** Yes, print 0.

**Me:** Let me see how one column depends on the one before. I take 3 rows and look at the first column only.

```text
three lying tiles     lying, standing      standing, lying
A >                   A >                  A
B >                   B                    A
C >                   B                    B >

">" = the tile sticks into the next column
```

**Me:** After the first column, the second one isn't always empty. Some of its cells are covered by tiles that stick out of the first column. In the first picture all three are covered, in the second only the top one, in the third only the bottom one. What I put into the second column depends only on this picture.

**Interviewer:** And on nothing else?

**Me:** A tile has length 2. So a tile that starts in column 1 reaches column 2 at most, never column 3. So no, nothing else. That's the point where I'll start. There are at most 10 rows, so at most 2^10 = 1024 such pictures.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10 | One yes/no fact per row gives at most 1024 pictures. This is the number that makes a table possible. |
| 1 ≤ m ≤ 1000 | A loop over all columns is fine. A table over pictures of a whole row would have 2^1000 entries. |
| Tiles are 1 × 2 and 2 × 1 | A tile reaches at most one column further. |
| Print the number modulo 10^9 + 7 | I reduce after each addition. |
| Time limit 1 s | 1000 columns times all pairs of pictures is about 10^9 steps. That's risky, so I look for something better. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Mirrored and turned coverings are different | I count every covering, without looking for symmetry. |
| If no covering exists, the answer is 0 | I need no special text for the impossible case. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The first number is the number of rows, the second one the number of columns | The count is the same for the turned grid. But my table needs the side that is at most 10. |
| Rows and columns are counted from 0 in the code | Row 0 is the top row, and it belongs to bit 0. |

### Edge cases I will keep in mind

- One cell: `1 1`. The answer is 0.
- One row: `1 2` has the answer 1.
- One column: `10 1` has the answer 1, five standing tiles.
- An odd number of cells: `9 999`. The answer is 0.
- The largest input: `10 1000`. The answer is 789797918.

## 4. Think out loud: from first idea to best solution

> "I can fill the first free cell in every possible way and go on. That finds each covering once, but there are far too many. Then I use what I saw in the first column: only the cells that stick out matter. So I count per picture of a column. First I test every pair of pictures. Then I list only the pairs that fit. And at the end I make the steps as small as possible: one cell at a time, with a border that has a step in it."

### Approach 1: Fill the first free cell (too slow)

#### What I say out loud

> "I go down each column, one column after the other. The first cell that isn't covered must be covered by some tile. Everything before it is covered, so the tile goes to the right or down. I try both, and count one when all cells are covered."

#### Intuition

There are at most two choices per free cell. Here is the search for 3 rows and 2 columns. The numbers show the row and the column of the cell which is being filled.

```mermaid title="All choices for 3 rows and 2 columns"
flowchart TD
    S["empty grid"] -->|"cell 0,0: lie"| A["top row done"]
    S -->|"cell 0,0: stand"| B["rows 0 and 1 of column 0 done"]
    A -->|"cell 1,0: lie"| C["two rows done"]
    A -->|"cell 1,0: stand"| D["column 0 done"]
    C -->|"cell 2,0: lie"| E["complete: 1"]
    D -->|"cell 1,1: stand"| F["complete: 1"]
    B -->|"cell 2,0: lie"| G["column 0 and bottom row done"]
    G -->|"cell 0,1: stand"| H["complete: 1"]
```

Notice that there is no arrow for a standing tile in the bottom row, and none for a lying tile in the last column. These tiles would leave the grid.

#### Algorithm

1. Number the cells column by column, from top to bottom.
2. `fill(cell)`: after the last cell, return 1.
3. If the cell is covered already, go to the next one.
4. If there's a column to the right, cover this cell and the one to the right, call `fill` for the next cell, and take the tile away again.
5. If the cell below exists and is free, do the same with a standing tile.
6. Return the sum of both results.

#### Why it is correct

- **Nothing is missing:** in any covering, the first free cell belongs to some tile. All cells before it are covered. So its partner is the cell to the right or the cell below, and both are tried.
- **Nothing is counted twice:** the two choices cover the cell in different ways, so they lead to different coverings.
- **The cell to the right is always free.** Only a lying tile that starts in the same row of the current column can cover it, and this cell is only being filled now. So the code needs no check there.

#### Dry run

3 rows and 2 columns. "Lie r,c" means a lying tile that starts in row r and column c.

| Tiles so far | Next free cell | What happens | Count |
|---|---|---|---|
| lie 0,0 | 1,0 | | 0 |
| lie 0,0; lie 1,0 | 2,0 | standing is impossible in the last row | 0 |
| lie 0,0; lie 1,0; lie 2,0 | none | complete | 1 |
| lie 0,0 | 1,0 | **undo** two tiles, now try standing | 1 |
| lie 0,0; stand 1,0 | 1,1 | cell 0,1 is covered; lying is impossible in the last column | 1 |
| lie 0,0; stand 1,0; stand 1,1 | none | complete | 2 |
| stand 0,0 | 2,0 | **undo** all, cell 1,0 is covered by the standing tile | 2 |
| stand 0,0; lie 2,0 | 0,1 | | 2 |
| stand 0,0; lie 2,0; stand 0,1 | none | complete | 3 |

There are 18 calls, including those for cells that are covered already. The program prints `3`.

#### Java code

```java title="Approach 1: fill the first free cell (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static int n;
    static int m;
    static boolean[][] covered;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        n = Integer.parseInt(line.nextToken());             // rows
        m = Integer.parseInt(line.nextToken());             // columns

        covered = new boolean[n][m];
        System.out.println(fill(0));
    }

    /** The number of ways to finish; the cells before number `cell` are covered. Cells go down each column. */
    static int fill(int cell) {
        if (cell == n * m) return 1;                        // everything is covered: one tiling
        int row = cell % n, col = cell / n;
        if (covered[row][col]) return fill(cell + 1);
        int ways = 0;
        if (col + 1 < m) {                                  // a tile that lies: this cell and the one to the right
            covered[row][col + 1] = true;
            ways += fill(cell + 1);
            covered[row][col + 1] = false;                  // undo
        }
        if (row + 1 < n && !covered[row + 1][col]) {        // a tile that stands: this cell and the one below
            covered[row + 1][col] = true;
            ways = (ways + fill(cell + 1)) % MOD;
            covered[row + 1][col] = false;                  // undo
        }
        return ways;
    }
}
```

#### Time complexity

**Exponential in the number of cells.** Each covering is found one by one. A covering has n · m / 2 tiles, and for each tile there are at most two choices, so there are at most 2^(n·m/2) of them.

I counted 7,238 calls for the 781 coverings of 4 × 7. For 8 × 8 there are 12,988,816 coverings and 180,871,113 calls. The official test with 7 rows and 50 columns was not finished after 8 seconds.

#### Space complexity

**O(n · m)** for the grid, and the same for the open calls, because there is one call per cell.

#### The bridge to the next approach

> "After the first column of a large grid, many beginnings have the same picture of covered cells in the next column. The rest of the grid can then be filled in the same number of ways, but I count it again for each beginning. So I should count beginnings per picture. How many pictures are there? Each row is covered or not: 2^n."

### Approach 2: Try every pair of column pictures (risky for 10 rows)

#### What I say out loud

> "ways[picture] is the number of ways to fill all columns so far, so that exactly the cells of this picture stick into the next column. To fill one column, I have a picture of what is covered already, and a picture of what will stick out. For each pair I ask: does it fit? If yes, I add the count."

#### Intuition

Counting per picture is **dynamic programming**; the [[cses-dice-combinations|Dice Combinations]] page explains it from the beginning. The state here is a set of rows. I write it as a number with one bit per row, a **bitmask**. In this page's pictures, the top row is on the left:

```text
picture    rows 0 1 2      as a number
100        top row             1
010        middle row          2
001        bottom row          4
101        top and bottom      1 + 4 = 5
```

Four expressions are needed:

| Java | In words |
|---|---|
| `1 << row` | the picture with only this row |
| `(mask & (1 << row)) != 0` | is this row covered? |
| `mask \| (1 << row)` | the picture with this row covered too |
| `mask ^ (1 << row)` | flips this row; if it was covered, it's free now |

When do two pictures fit? Look at the cells of one column. A cell is in one of three situations:

- It is **covered** already, by a tile from the column before.
- A lying tile starts in it and sticks **out** to the next column.
- It belongs to a **standing** tile.

```text
5 rows, one column
covered   1 0 0 0 0
out       0 0 0 1 0
together  1 0 0 1 0
free        ^ ^   ^
            |     one free cell alone: impossible
            two free cells together: one standing tile
```

Notice two rules. A cell can't be covered and out at the same time. And the free cells must form groups of even size, because standing tiles fill them in pairs. Inside such a group there is only one way to place them. So each fitting pair stands for exactly one way to fill the column.

#### Algorithm

1. For each picture, test once whether all groups of free rows have an even size.
2. Start with `ways[no row covered] = 1`.
3. For each column, make a new table. For each pair (covered, out): if they have no common row and the groups in `covered | out` are even, add `ways[covered]` to `after[out]`.
4. After the last column, print `ways[no row covered]`.

#### Why it is correct

**Invariant:** after c columns, `ways[p]` is the number of ways to cover the first c columns completely, with exactly the rows of p sticking into column c + 1.

It holds for c = 0: an empty grid, nothing sticks out, one way. Each way for c + 1 columns has one picture `covered` before its last column and one picture `out` after it. For a fitting pair, the tiles in the column are fixed. So the number of ways is the sum over all fitting pictures `covered`.

At the end, nothing may stick out, because there is no further column.

#### Dry run

3 rows and 2 columns. Pictures are written from top to bottom.

| Column | `covered` | Ways | Fitting `out` | New table |
|---|---|---|---|---|
| start | | | | 000: 1 |
| 0 | 000 | 1 | 100, 001, 111 | 100: 1, 001: 1, 111: 1 |
| 1 | 100 | 1 | 000, 011 | 000: 1, 011: 1 |
| 1 | 001 | 1 | 000, 110 | 000: 2, 011: 1, 110: 1 |
| 1 | 111 | 1 | 000 | 000: 3, 011: 1, 110: 1 |

The program tests 8 · 8 = 64 pairs for each column, and 12 of them fit. It prints the entry for 000: `3`.

#### Java code

```java title="Approach 2: try every pair of column pictures (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());         // rows
        int m = Integer.parseInt(line.nextToken());         // columns
        System.out.println(testPairs(n, m));
    }

    static int testPairs(int n, int m) {
        int size = 1 << n;                                  // number of pictures of one column
        boolean[] evenGaps = new boolean[size];
        for (int mask = 0; mask < size; mask++) evenGaps[mask] = gapsAreEven(mask, n);

        int[] ways = new int[size];                         // ways[covered], for the column that comes next
        ways[0] = 1;                                        // nothing sticks into the first column
        for (int col = 0; col < m; col++) {
            int[] after = new int[size];
            for (int covered = 0; covered < size; covered++) {
                for (int out = 0; out < size; out++) {      // out = rows whose tile sticks into the next column
                    if ((covered & out) != 0 || !evenGaps[covered | out]) continue;
                    after[out] = (after[out] + ways[covered]) % MOD;
                }
            }
            ways = after;
        }
        return ways[0];                                     // nothing may stick out of the last column
    }

    /** True if every run of free rows (0 digits) has an even length, so that standing tiles fill it. */
    static boolean gapsAreEven(int mask, int n) {
        int free = 0;
        for (int row = 0; row < n; row++) {
            if ((mask & (1 << row)) == 0) {
                free++;
            } else {
                if (free % 2 == 1) return false;
                free = 0;
            }
        }
        return free % 2 == 0;
    }
}
```

#### Time complexity

**O(m · 4^n).** There are 2^n · 2^n pairs for each column. For n = 10 and m = 1000 the program tests 1,048,576,000 pairs, and only 5,741,000 of them fit.

By the rough rule of 10^8 steps per second, that's about 10 seconds. The steps are very short, though. On my laptop the whole program took about half a second for this input (JDK 17, one run, measured with `time`). So it may pass, but I wouldn't plan an answer that depends on the machine.

#### Space complexity

**O(2^n)**: two tables with 1024 numbers and the test results for each picture.

#### The bridge to the next approach

> "Of 1,048,576 pairs, 5,741 fit. That's about half a percent. And I test the same pairs again in each of the 1000 columns. The answer to 'does this pair fit?' never changes. So I can find the fitting pairs once, before the first column, and then use only the list."

### Approach 3: List the pairs that fit

#### What I say out loud

> "For each picture of covered cells I make a list of all pictures that can stick out. I build the list by filling one column from top to bottom, the same way as in my first approach, but for one column only. Then each column of the grid is one pass over the lists."

#### Intuition

For 3 rows there are only 12 pairs. Starting from the empty picture, two of the eight pictures (010 and 101) can't be reached at all. The others are connected like this:

```mermaid title="3 rows: from the picture before a column to the picture after it"
flowchart LR
    A["000"] --> B["111"]
    A --> C["100"]
    A --> D["001"]
    B --> A
    C --> A
    C --> E["011"]
    D --> A
    D --> F["110"]
    E --> C
    F --> D
```

Notice that a covering of m columns is a walk with m steps that starts and ends in 000. For m = 2 there are three such walks: through 111, through 100 and through 001. This is the answer 3. And you can see why an odd number of columns gives 0 here: each arrow goes from an even number of covered rows to an odd number, or back.

#### Algorithm

1. For each picture `covered`, call `collect` from row 0 down:
   - a covered row: go to the next row;
   - a free row: place a lying tile, so set this row in `out`, and go to the next row;
   - a free row with a free row below: place a standing tile, and go two rows down.
2. At the bottom, add `out` to the list of `covered`.
3. Start with one way for the empty picture. For each column, go through the lists and add `ways[covered]` to `after[out]`.
4. Print the count for the empty picture.

#### Why it is correct

`collect` is Approach 1 for a single column. It places each possible set of tiles exactly once. Different tiles give different pictures `out`: if two ways differ first in some row, one has a lying tile there, which sets the row in `out`, and the other one has a standing tile, which doesn't. So no picture appears twice in a list. The rest is the invariant of Approach 2.

#### Dry run

3 rows and 2 columns. First the lists, in the order in which the program builds them:

| `covered` | Pictures that can stick out |
|---|---|
| 000 | 111, 100, 001 |
| 100 | 011, 000 |
| 010 | 101 |
| 110 | 001 |
| 001 | 110, 000 |
| 101 | 010 |
| 011 | 100 |
| 111 | 000 |

Then the columns:

| After column | 000 | 100 | 001 | 111 | 011 | 110 |
|---|---|---|---|---|---|---|
| start | 1 | 0 | 0 | 0 | 0 | 0 |
| 0 | 0 | 1 | 1 | 1 | 0 | 0 |
| 1 | 3 | 0 | 0 | 0 | 1 | 1 |

It prints `3`. The entries 011 and 110 are beginnings of coverings for a wider grid. They don't count here, because a tile would stick out.

#### Java code

```java title="Approach 3: list the pairs that fit"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());         // rows
        int m = Integer.parseInt(line.nextToken());         // columns

        int size = 1 << n;                                  // number of pictures of one column
        List<List<Integer>> next = new ArrayList<>();       // next.get(covered) = all pictures `out` that fit
        for (int covered = 0; covered < size; covered++) {
            List<Integer> outs = new ArrayList<>();
            collect(0, n, covered, 0, outs);
            next.add(outs);
        }

        int[] ways = new int[size];                         // ways[covered], for the column that comes next
        ways[0] = 1;                                        // nothing sticks into the first column
        for (int col = 0; col < m; col++) {
            int[] after = new int[size];
            for (int covered = 0; covered < size; covered++) {
                if (ways[covered] == 0) continue;
                for (int out : next.get(covered)) after[out] = (after[out] + ways[covered]) % MOD;
            }
            ways = after;
        }
        System.out.println(ways[0]);                        // nothing may stick out of the last column
    }

    /** Fills one column from `row` down and adds each possible picture `out` of the next column. */
    static void collect(int row, int n, int covered, int out, List<Integer> outs) {
        if (row == n) {
            outs.add(out);
            return;
        }
        if ((covered & (1 << row)) != 0) {                  // this cell is covered already
            collect(row + 1, n, covered, out, outs);
            return;
        }
        collect(row + 1, n, covered, out | (1 << row), outs); // a lying tile sticks out
        if (row + 1 < n && (covered & (1 << (row + 1))) == 0) {
            collect(row + 2, n, covered, out, outs);        // a standing tile fills two rows
        }
    }
}
```

#### Time complexity

**O(m · L)**, where L is the number of fitting pairs, plus the time for building the lists.

How large is L? Let L(n) be the number for n rows. The top row is covered, or it holds a lying tile, or a standing tile fills the top two rows. So L(n) = 2 · L(n − 1) + L(n − 2), with L(0) = 1 and L(1) = 2. This gives 5, 12, 29, 70, 169, 408, 985, 2378 and L(10) = 5,741. In general it grows like 2.414^n, where 2.414 is 1 + √2.

For the largest input that's at most 5,741,000 additions. Building the lists took 29,365 calls of `collect`. Both are far below the limit.

#### Space complexity

**O(L + 2^n)** for the lists and the two tables. The recursion of `collect` is at most n calls deep.

#### The bridge to the next approach

> "This is fast enough for n = 10. What I don't like is the size of one step: a whole column at once. That's why I need the lists, a recursion, and an argument about which pictures fit. If I fill only one cell per step, there are at most two choices, and I need no list. The price is that the border is not straight in the middle of a column. Let me see if I can describe it."

### Approach 4: Move the border cell by cell (recommended)

#### What I say out loud

> "I go through the grid cell by cell, down each column. Between the filled part and the rest there's a border. For each row I need to know one thing: is the first cell behind the border already covered? For the rows above the current cell, this is the cell in the next column. For the current row and the rows below, it's the cell in this column. So it's still one bit per row."

#### Intuition

Here is the border in the middle of a column, with 4 rows. Rows 0 and 1 of column 2 are done, and row 2 is next.

```text
          col 0   col 1   col 2   col 3
row 0       #       #       #   |  [a]
row 1       #       #       #   |  [b]
                            +---+
row 2       #       #   |  [c]      .       <- this cell is next
row 3       #       #   |  [d]      .

#  done       [ ]  first cell behind the border       .  not of interest yet
state: is a covered?  b?  c?  d?
```

Such a border with a step is called a **broken profile**. The state has 4 bits, one for each of a, b, c and d. Everything behind these cells is free, because a tile has length 2 and can't reach further.

Now fill cell c. After that, the first cell behind the border in row 2 is the cell to the right of c. So bit 2 gets a new meaning, and all other bits keep theirs. There are three cases:

```text
bits of row 2 and row 3 (c, d)

c is covered already           c, d = 1, d   ->  0, d
c is free, lying tile          c, d = 0, d   ->  1, d    right cell covered
c is free, d is free,
           standing tile       c, d = 0, 0   ->  0, 1    d is covered now
```

Notice the first case. The bit changes from 1 to 0. The 1 was about c, and the 0 is about the cell to the right of c, which nobody has touched.

As a flow for one cell and one border:

```mermaid title="One border with its count, at one cell"
flowchart TD
    A{"Is the bit of this row 1?"} -->|yes| B["set the bit to 0"]
    A -->|no| C["lying tile: set the bit to 1"]
    A -->|no| D{"Is there a row below, and is its bit 0?"}
    D -->|yes| E["standing tile: set the bit of the row below to 1"]
    D -->|no| F["no second choice"]
    B --> G["add the count to the new border"]
    C --> G
    E --> G
```

#### Algorithm

1. `ways[0] = 1`: before the first cell, nothing is covered.
2. For each column, and in it for each row from top to bottom, make a new table `after`.
3. For each border `mask` with a count that isn't 0:
   - if the bit of the row is 1, add the count to the border with this bit cleared;
   - otherwise add it to the border with this bit set (lying tile), and, if the row below exists and its bit is 0, to the border with the bit of the row below set (standing tile).
4. Replace `ways` by `after`.
5. After the last cell, print `ways[0]`.

#### Why it is correct

**Invariant:** before a cell is processed, `ways[mask]` is the number of ways to cover all earlier cells, so that exactly the cells marked in `mask` are covered behind the border.

- **Start:** no tile is placed, so only `mask` 0 is possible, in one way.
- **One step:** the cell must be covered in the end. If a tile covers it already, nothing is placed. If not, all cells before it are full, so the tile goes right or down. These are the choices of Approach 1. Each choice changes the marks as shown above.
- **Nothing is counted twice:** from the tiles in the new situation, you can see which choice was made last, so each way has exactly one way before it.
- **End:** after the last cell, the bits describe cells in a column that doesn't exist. So all of them must be 0.

There's no special rule for the last column. A lying tile there sticks out of the grid. Its bit stays 1, so it never reaches `ways[0]`.

**In 30 seconds:** "I fill the grid cell by cell. Everything before the current cell is full. The future depends only on which of the first cells behind the border are covered, one per row, and that's a number with n bits. A covered cell needs nothing. A free cell gets a lying tile, which covers the cell to the right, or a standing tile, which covers the cell below. I add up the counts per border. At the end nothing may stick out."

#### Dry run

3 rows and 2 columns. Each line shows all borders with a count that isn't 0, after the cell was processed. The bits are written from top to bottom.

| Cell (row, column) | Borders and counts afterwards | What happened |
|---|---|---|
| start | 000: 1 | |
| 0, 0 | 100: 1, 010: 1 | lying tile, or standing tile that covers row 1 |
| 1, 0 | 000: 1, 110: 1, 101: 1 | from 010: covered, bit cleared. From 100: lying gives 110, standing gives 101 |
| 2, 0 | 100: 1, 001: 1, 111: 1 | from 101: cleared. From 000 and 110: only lying, there's no row below |
| 0, 1 | 000: 1, 101: 1, 011: 2 | from 100 and 111: cleared. From 001: lying gives 101, standing gives 011 |
| 1, 1 | 010: 1, 001: 3, 111: 1 | from 011: cleared, 2 ways. From 000: lying gives 010, standing gives 001. From 101: lying gives 111 |
| 2, 1 | 000: 3, 110: 1, 011: 1 | from 001 and 111: cleared. From 010: lying |

Look at the row "0, 1": two different borders lead to 011, so their counts are added. The program prints the count of 000: `3`. After the last row of each column, the table is the same as in Approach 3.

#### Java code

```java title="Approach 4: move the border cell by cell"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());         // rows
        int m = Integer.parseInt(line.nextToken());         // columns

        int size = 1 << n;                                  // number of borders
        int[] ways = new int[size];                         // bit r = 1: row r is covered at the border
        ways[0] = 1;                                        // an empty grid: nothing is covered
        for (int col = 0; col < m; col++) {
            for (int row = 0; row < n; row++) {
                int here = 1 << row, below = 1 << (row + 1);
                int[] after = new int[size];
                for (int mask = 0; mask < size; mask++) {
                    int count = ways[mask];
                    if (count == 0) continue;
                    if ((mask & here) != 0) {               // the cell is covered already
                        add(after, mask ^ here, count);
                        continue;
                    }
                    add(after, mask | here, count);         // a lying tile covers the cell to the right
                    if (row + 1 < n && (mask & below) == 0) {
                        add(after, mask | below, count);    // a standing tile covers the cell below
                    }
                }
                ways = after;
            }
        }
        System.out.println(ways[0]);                        // nothing may stick out of the grid
    }

    static void add(int[] table, int mask, int count) {
        table[mask] = (table[mask] + count) % MOD;
    }
}
```

#### Time complexity

**O(n · m · 2^n).** There are n · m cells, and for each one the loop goes over 2^n borders with at most two additions. For the largest input that's 10 · 1000 · 1024 = 10,240,000 rounds. Many borders have the count 0 and are skipped: I counted 3,145,332 additions. At a rough 10^8 steps per second, this takes a small part of the limit.

An honest comparison: for n = 10, the lists of Approach 3 have 5,741 entries per column, and here there are 10 · 1024 = 10,240 rounds per column. So Approach 3 is not slower. The new approach wins for larger n, since 2.414^n grows faster than n · 2^n:

| n | Fitting pairs (Approach 3) | n · 2^n (Approach 4) |
|---|---|---|
| 10 | 5,741 | 10,240 |
| 15 | 470,832 | 491,520 |
| 16 | 1,136,689 | 1,048,576 |
| 20 | 38,613,965 | 20,971,520 |

I recommend it because it's easier to write without mistakes: there are three small cases, and no lists.

#### Space complexity

**O(2^n)**: two tables with at most 1024 numbers at the same time. There is no recursion. The program makes a new table per cell. The old ones are cleaned up by Java; two tables that swap their roles would work too.

## 5. Comparison table

n = the number of rows (at most 10), m = the number of columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Fill the first free cell | exponential in n · m | exponential in n · m | O(n · m) |
| 2. Try every pair of column pictures | O(m · 4^n) | O(m · 4^n) | O(2^n) |
| 3. List the pairs that fit | O(m · 2.414^n) | O(m · 2.414^n) | O(2.414^n) |
| 4. Move the border cell by cell | O(n · m · 2^n) | O(n · m · 2^n) | O(2^n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Fill the first free cell | Close to the problem; can print the coverings | Far too slow | Small grids, and as a reference for tests |
| 2. Try every pair of column pictures | The rule for fitting is short | A billion tests for the largest input | n up to about 7, or as a first correct table |
| 3. List the pairs that fit | Few steps; the lists can be reused for many m | A recursion and lists; you must argue about whole columns | If all columns have the same shape, and for very large m |
| 4. Move the border cell by cell | Three small cases; best growth in n; blocked cells are easy | The meaning of a bit changes in the middle of a column | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Draw the border with its step first, and say what each bit means. If you feel safer with whole columns, give Approach 3. It is also correct and fast here.

**Is it optimal?** For these limits it doesn't matter: ten million rounds are few. In theory there are faster ways. For a grid without holes there's even a closed formula, a product of cosines, found by Kasteleyn and by Temperley and Fisher. It is about exact real numbers, so it doesn't fit directly to a remainder modulo 10^9 + 7. Nobody expects you to know it.

**When another one is better in practice:** if there are many questions with the same n, fill the table once up to the largest m, and store the count of the empty border after each column. Each question is then O(1).

**Where to stop:** after Approach 4. Say that the small side must be the one with the bits, and that this is already true, since n ≤ 10.

## 7. Interview script: code it and test it

### What I say while coding

> "`ways[mask]`: all cells before the current one are covered, and bit r says whether the first cell behind the border in row r is covered."

> "`here` is the bit of the current row, `below` the bit of the next one."

> "I make a new table for each cell. If I added into the same table, a count could be used twice in one step."

> "If the cell is covered, I clear its bit, because from now on the bit is about the cell to the right."

> "For the standing tile I check two things: there's a row below, and its cell is free."

> "Both numbers in the addition are below 10^9 + 7. So the sum is at most 2,000,000,012, and that fits into an `int`."

### Testing out loud

**A normal case, `3 2`:** the table from above ends with 000: 3. It prints `3`. I can see the three coverings in the drawing. Correct.

**One cell, `1 1`:** the only choice is a lying tile, because there's no row below. The border is then 1, and `ways[0]` is 0. It prints `0`. Correct.

**One row, `1 2`:** the first cell gets a lying tile, border 1. The second cell is covered, so the bit is cleared: border 0 with count 1. It prints `1`. Correct.

**One column, `10 1`:** each lying tile leaves a 1 that nobody clears, because there's no second column. So only standing tiles reach the border 0, in one way. It prints `1`. Correct.

**An odd number of cells, `9 999`:** each tile covers two cells, so there's no covering. The program needs no extra test. It prints `0`. Correct.

**The CSES example, `4 7`:** it prints `781`. Too much for my hand, but the slow program from Approach 1 counts the same number.

**The largest input, `10 1000`:** it prints `789797918`. Approaches 2 and 3 print the same number, and so does an independent method in my tests, which uses a determinant.

**Official tests:** Approaches 2, 3 and 4 pass all 12 CSES tests stored with this site. Approach 1 passes the eight small ones. It did not finish the other four, which have 7 to 9 rows and 50 to 1000 columns, in 8 seconds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Turned tiles, mirrored coverings, odd number of cells |
| By hand | 5 min | 3 × 2, and what sticks out of the first column |
| First idea | 4 min | Fill the first free cell, too many coverings |
| The state | 8 min | One bit per row, 1024 pictures |
| The border and the three cases | 8 min | Drawing with the step, meaning of a bit |
| Code | 6 min | Three loops |
| Test | 5 min | 1 × 1, 1 × 2, 3 × 2 |
| Questions | 6 min | Blocked cells, large m, swapped sides |

**Where the time should go:** into the drawing of the border. When the meaning of each bit is written down, the three cases can be read off the picture.

**If you get stuck:**

1. Fill one column by hand and write down which rows stick out. Do it for each way with 3 rows. That's the state.
2. If the border with a step confuses you, go back to whole columns and give Approach 2 or 3. That's a complete solution.
3. If your counts are wrong, print the table after each cell for 3 × 2 and compare it with a drawing. There are only six cells.

## 9. Interviewer challenges

### About the state

#### Why is one bit per row enough? Couldn't a tile reach further?

**What they are testing:** whether you can prove that the state contains everything important.

**How to reason:** which cells behind the border can be covered by a tile that starts before the border?

**What I say:** "A tile has two cells. If it starts in a cell that's done and sticks out, its second cell touches the first one. So it's the first cell behind the border in that row, or the cell below the current position. Both are among the cells that I mark. Cells further away are free for sure."

**Nuance:** with tiles of length 3, one bit isn't enough. I'd store for each row how many cells stick out, 0, 1 or 2, and that gives 3^n borders.

#### What happens if you forget to check that the cell below is free?

**What they are testing:** whether you know what each condition prevents.

**How to reason:** when can the cell below be covered already? Then find a small grid where this happens.

**What I say:** "The cell below may be covered by a lying tile from the column before. A standing tile would overlap it. With `|`, the bit stays 1, and the program counts an impossible covering. I tried it: 4 × 7 gives 1414 instead of 781. But 3 × 2 still gives 3, so this small test doesn't show the mistake. 3 × 4 does: 12 instead of 11."

**Nuance:** that's a reason to test with more than one small grid. A wrong count for a border that never reaches the end stays hidden.

### About the limits

#### What if the input could also be 1000 rows and 10 columns?

**What they are testing:** whether you see which side belongs into the exponent.

**How to reason:** turning the grid by 90 degrees doesn't change the number of coverings.

**What I say:** "Then I swap n and m if n is the larger one. A lying tile becomes a standing tile, and the count stays the same. The bits must belong to the short side. With 1000 bits there's no table at all. The limits here promise n ≤ 10, so I leave the swap out, but I'd mention it."

**Nuance:** in Java, the mistake may not be loud. `1 << 1000` isn't an error: only the lowest five bits of the shift count for an `int`, so it's `1 << 8`, which is 256. A program with the wrong side then works with a table of a wrong size. In my test with 4 rows and 40 columns, the swapped program stopped with an `ArrayIndexOutOfBoundsException`.

#### Approach 3 needs fewer steps for n = 10. Why do you recommend Approach 4?

**What they are testing:** whether you can weigh simplicity against a number.

**How to reason:** are both fast enough? Which one is easier to get right?

**What I say:** "Both are far below the limit, about 6 million against 10 million short steps. So the speed doesn't decide. In Approach 4 I look at one cell and have three cases. In Approach 3, I need a recursion for a column and lists. And if the grid had blocked cells, the lists would be different for each column, while Approach 4 needs only one more case."

**Nuance:** if m were very large and all columns equal, whole columns would be better, because the lists are the table of a matrix.

## 10. Follow-up questions the interviewer might ask

**"Some cells are blocked and must stay empty."**
In Approach 4, a blocked cell is a fourth case: if its bit is 1, a tile covers it, so drop this border. If its bit is 0, keep the border unchanged, because the bit is 0 for the cell to the right too. The time stays O(n · m · 2^n) and the space O(2^n), plus the grid of blocked cells.

**"What if m is up to 10^18, with a small n?"**
One column is always the same step from old counts to new counts, so it is a multiplication by a matrix. Its m-th power needs about log₂ m squarings. With S reachable pictures this costs O(S³ · log m) time and O(S²) space. For n = 4 that's quick. For n = 10 with up to 1024 pictures, S³ is about 10^9, and 60 squarings are too slow without further tricks. [[cses-throwing-dice|Throwing Dice]] shows the method on a smaller matrix.

**"There are also tiles of size 1 × 1."**
Add one more choice for a free cell: cover only this cell. Then the bit of the row stays 0. O(n · m · 2^n) time and O(2^n) space. Now an odd number of cells is possible too.

**"Print one covering, or a random one."**
Keep the tables of all n · m cells, and walk back from the empty border at the end. In each step, choose a border before that leads to the current one. O(n · m · 2^n) space. For a random covering with equal chances, you need exact counts, not remainders, so big integers.

**"What if the tiles are 1 × 3 and 3 × 1?"**
Store for each row how many cells behind the border are covered: 0, 1 or 2. That's a number with n digits in base 3. A lying tile sets the digit to 2, and each step takes one away. A standing tile needs two free rows below. O(n · m · 3^n) time and O(3^n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the long side for the bits.** 2^1000 borders are impossible. The short side belongs into the exponent.
- **Counting only the free cells of a column, not their groups.** In Approach 2, "the number of free cells is even" isn't enough. For the picture 0 1 0 there are two free cells, but they don't touch. With this rule, 3 × 2 gives `4` instead of `3` (verified).
- **Adding up all borders at the end.** The other borders have tiles that stick out of the grid. For 3 × 2 the sum is `5` (verified).
- **Looking for a formula like Fibonacci.** With 2 rows the counts are 1, 2, 3, 5, 8, … For 3 rows this breaks: 0, 3, 0, 11.

### Implementation mistakes

> [!MISTAKE] Reading and writing in the same table
> With `after = ways` instead of a new table, a count that was moved to a larger border is moved again in the same step. For 3 × 2 the program prints `439` instead of `3` (verified).

- **Not clearing the bit of a covered cell.** Then the bit is wrong for the cell to the right. Every result becomes `0` (verified for 3 × 2 and 4 × 7).
- **Forgetting `row + 1 < n`.** The bit below the last row doesn't exist, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Forgetting that the cell below may be covered.** 4 × 7 gives `1414` instead of `781` (verified).
- **Leaving out `covered & out` in Approach 2.** 4 × 7 gives `64941` (verified). Again, 3 × 2 gives the right 3 by luck.
- **Mixing up rows and columns** when the state is one bit per row, but the loops go along the rows. The order of the cells must run down the side that has the bits.

## 12. Pattern recognition

**The pattern:** dynamic programming over the border of a grid, called profile DP. If the border moves cell by cell, it's a broken profile.

**Signals in the problem statement:**

- A grid with one very short side (up to about 10 or 15) and one long side.
- Count the ways to fill it, or find the best way, with a local rule: what you put into a cell matters only for its neighbours.
- A remainder modulo 10^9 + 7.
- Pieces that stick out of a column by at most one cell.

**Related problems in this list:**

- [[cses-counting-towers|Counting Towers]]: a tower of width 2. The state of the top row has only two values.
- [[cses-elevator-rides|Elevator Rides]]: a set as a state, for people instead of rows.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: a set and a position as a state.
- [[cses-grid-paths-i|Grid Paths I]]: a table over a grid, where one number per cell is enough.

**Takeaway:** draw the border between what is done and what is open. The state is what you need to know about this border, and nothing more.

## 13. 60-second revision card

**Key insight:** if the cells are filled in a fixed order, only the first cell behind the border in each row can be covered. That's one bit per row.

**Invariant:** before each cell, `ways[mask]` counts the ways to cover all earlier cells so that exactly the cells in `mask` are covered behind the border.

**Complexity:** O(n · m · 2^n) time, about 10 million rounds for 10 × 1000. O(2^n) space.

**Code skeleton:**

```java title="Counting Tilings with a broken profile"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String[] size = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().split(" +");
        int n = Integer.parseInt(size[0]), m = Integer.parseInt(size[1]), mod = 1_000_000_007;
        int[] ways = new int[1 << n];
        ways[0] = 1;
        for (int cell = 0; cell < n * m; cell++) {
            int row = cell % n, here = 1 << row, below = here << 1;
            int[] after = new int[1 << n];
            for (int mask = 0; mask < 1 << n; mask++) {
                int next = mask ^ here;                     // covered: clear the bit; free: a lying tile sets it
                after[next] = (after[next] + ways[mask]) % mod;
                if (row + 1 < n && (mask & (here | below)) == 0) {
                    after[mask | below] = (after[mask | below] + ways[mask]) % mod;
                }
            }
            ways = after;
        }
        System.out.println(ways[0]);
    }
}
```

The line with `mask ^ here` joins two cases of Approach 4: in both of them, the bit of the current row is flipped.

**Main traps:**

- One new table per cell.
- Clear the bit of a covered cell.
- A standing tile needs a row below, and its cell must be free.
- The answer is the count of the empty border, not the sum.

**What to say in one breath:** "I fill the grid cell by cell, down the short side. For each row, one bit says whether the first cell behind the border is covered. A covered cell only clears its bit. A free cell gets a lying tile, which sets its bit, or a standing tile, which sets the bit below. I add up counts per border, modulo 10^9 + 7, and at the end the border must be empty. That's 10 · 1000 · 1024 steps."
