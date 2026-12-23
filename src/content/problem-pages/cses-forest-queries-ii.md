---
problemId: cses-forest-queries-ii
title: Forest Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/1739
difficulty: hard
patterns: [range-queries, fenwick-tree, prefix-sums, inclusion-exclusion]
relatedLessons: [a12-fenwick, a2-prefix-suffix, a12-segment-trees, a13-and-or-xor, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A forest is drawn as a grid with n rows and n columns. Each square is `.` (empty) or `*` (a tree). Then q queries follow, of two kinds. The query `1 y x` changes the square in row y and column x: an empty square gets a tree, and a tree disappears. The query `2 y1 x1 y2 x2` asks how many trees are in the rectangle with the rows y1 to y2 and the columns x1 to x2, borders included. Rows and columns count from 1, and the row always comes first. Print the answer to each query of the second kind.

**Example 1** (the CSES example)

```text
Input                 Output
4 3
.*..
*.**
**..
****
2 2 2 3 4             3
1 3 3
2 2 2 3 4             4
```

The rectangle has the rows 2 and 3 and the columns 2 to 4. Row 2 has `.**` there, and row 3 has `*..`. That's 2 + 1 = 3 trees. Then the square in row 3 and column 3 gets a tree, so the same rectangle has 4.

**Example 2** (an extra example)

```text
Input                 Output
3 4
*..
.*.
..*
2 1 1 3 3             3
1 2 2
2 1 1 3 3             2
2 2 2 2 2             0
```

This time the change removes a tree, the one in the middle.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000 and 1 ≤ q ≤ 2 · 10^5.
- 1 ≤ y, x ≤ n.
- 1 ≤ y1 ≤ y2 ≤ n and 1 ≤ x1 ≤ x2 ≤ n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you know a solution for a forest that never changes, start with it and see what a single change does to it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution. Count its steps for a rectangle that covers the whole grid.
3. For each of your first ideas, name the query that is worst for it. Is it a change or a question?
4. Look for a solution in which neither kind of query is slow.
5. Test with both examples, and with a change in a square whose row and column are different.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you can quickly count the trees in any rectangle that starts in the top left corner of the grid. How do you get a rectangle in the middle from a few of those? Draw it.

> [!HINT] Hint 2: the kind of tool you need
> For a single row, a Fenwick tree changes one place and adds up the first x places, each in about log n steps. For a grid you can use the same idea in both directions: groups of rows, and inside them groups of columns.

> [!HINT] Hint 3: almost the whole plan
> Let `sum[i][j]` count the trees in a block that ends at row i and column j. It has `i & -i` rows and `j & -j` columns. A change at (y, x) runs i from y upwards by `i += i & -i`, and for each i runs j from x in the same way. The count for the corner (1, 1) to (y, x) runs both downwards with `-=`. A rectangle needs four such counts: the large one, minus the part above, minus the part on the left, plus the part that was removed twice.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 3 and 4
- [ ] Changing the same square twice brings back the old state
- [ ] A change in row 1, column 2 is not found in row 2, column 1
- [ ] I can draw the four rectangles and their signs
- [ ] I can say how many entries a change touches at most for n = 1000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I know the version without changes: a table with the number of trees from the top left corner to each square, and four reads per question. What is new is that squares change. Does the query say what the square becomes?

**Interviewer:** No, only which square. The state flips.

**Me:** So I must remember the current state of each square, to know whether the count goes up or down by one. How large is all that?

**Interviewer:** 1000 by 1000, and 200,000 queries.

**Me:** The table of the old solution has a million entries. Let me see how many of them a single change affects. In Example 1, the square (3, 3) gets a tree.

```text
trees from (1, 1) to each square

  before             after the change at (3, 3)
  0  1  1  1          0  1  1  1
  1  2  3  4          1  2  3  4
  2  4  5  6          2  4 [6][7]
  3  6  8 10          3  6 [9][11]
```

**Me:** All entries to the right and below, including the square itself. If the square is in the top left corner, that's the whole table: a million entries for one query.

**Interviewer:** And without the table?

**Me:** Then a question about the whole forest reads a million squares. So both simple ways can cost a million steps for a query, only for different kinds. I need something in between.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 1000 | The grid has up to 10^6 squares. A table of this size is fine, and going through it once is fine too. |
| q ≤ 2 · 10^5 | 10^6 steps per query would be 2 · 10^11. Even 1000 steps per query are 2 · 10^8. |
| y1 ≤ y2 and x1 ≤ x2 | The corners are already in order, and no rectangle is empty. |
| Time limit 1 s, 512 MB | An `int` table with 1001 × 1001 entries has about 4 MB. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A change flips the square | I keep the current state in a `boolean` array. The change is +1 or −1. |
| The row comes before the column | I read y first. In a square grid, swapped numbers don't cause an error, only wrong answers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The grid lines contain only `.` and `*`, without spaces | I read them as whole lines, and everything after them as numbers. |
| A question sees all changes before it | I answer in the given order. |

### Edge cases I will keep in mind

- A grid with one square, empty at first, then with a tree.
- The same square changed twice.
- A square whose row and column are different.
- A full forest, with the whole grid, one row and one column as questions.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Counting squares makes a question slow. The table of corner counts makes a change slow. Prefix sums per row put about n steps on both. That's already close. To get further, I look at one row: there, a Fenwick tree gives log n for both. Then I notice that the rows can be grouped in the same way as the columns."

### Approach 1: Count square by square (too slow)

#### What I say out loud

> "I keep the grid. A change flips one square. A question goes through the rectangle and counts."

#### Intuition

Nothing is stored besides the forest itself, so a change is one write.

#### Algorithm

1. Read the grid.
2. For `1 y x`: replace `*` by `.`, or `.` by `*`.
3. For `2 y1 x1 y2 x2`: go through the rows y1 to y2 and the columns x1 to x2, and count the stars.

#### Why it is correct

The grid always shows the current forest. The two loops visit each square of the rectangle once, and no other square.

#### Dry run

Example 1.

| Query | Squares, row by row | Count | Output |
|---|---|---|---|
| `2 2 2 3 4` | row 2: `. * *`, row 3: `* . .` | 0, 1, 2, then 3, 3, 3 | 3 |
| `1 3 3` | (3, 3) becomes `*` | | |
| `2 2 2 3 4` | row 2: `. * *`, row 3: `* * .` | 0, 1, 2, then 3, 4, 4 | 4 |

#### Java code

```java title="Approach 1: count square by square (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(reader.readLine());
        int n = Integer.parseInt(first.nextToken()), q = Integer.parseInt(first.nextToken());
        char[][] forest = new char[n + 1][];                // rows 1..n, columns 1..n
        for (int y = 1; y <= n; y++) forest[y] = (" " + reader.readLine()).toCharArray();

        StreamTokenizer in = new StreamTokenizer(reader);   // numbers only from here on
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            if (read(in) == 1) {
                int y = read(in), x = read(in);
                forest[y][x] = forest[y][x] == '*' ? '.' : '*';
            } else {
                int y1 = read(in), x1 = read(in), y2 = read(in), x2 = read(in);
                out.append(count(forest, y1, x1, y2, x2)).append('\n');
            }
        }
        System.out.print(out);
    }

    static int count(char[][] forest, int y1, int x1, int y2, int x2) {
        int trees = 0;
        for (int y = y1; y <= y2; y++) {
            for (int x = x1; x <= x2; x++) {
                if (forest[y][x] == '*') trees++;
            }
        }
        return trees;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The grid is read line by line. After that, only numbers follow, so a `StreamTokenizer` takes over the same reader. It would be wrong to use it for the grid as well, because it treats a dot as part of a number.

#### Time complexity

**O(n²) per question, O(1) per change.** 200,000 questions about the whole grid are 2 · 10^11 steps. At a rough 10^8 simple steps per second, that is more than half an hour.

#### Space complexity

**O(n²)** for the grid. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "Two questions about large rectangles count the same squares again. For a forest without changes, I'd store the count for every rectangle that starts in the top left corner. Then a question is four reads. I'll take this table and repair it after each change."

### Approach 2: Table of corner counts, repaired after each change (too slow)

#### What I say out loud

> "`sum[y][x]` is the number of trees in the rows 1 to y and the columns 1 to x. Any rectangle can be computed from four entries. If a square changes, I correct all entries whose rectangle contains it: those to the right and below."

#### Intuition

I call the rectangle from (1, 1) to (y, x) the *corner* (y, x). A question is made of four corners.

```text
              x1-1       x2
        +------+----------+
        |  C   |    A     |
 y1-1   +------+----------+
        |  B   |    R     |      R = the rectangle I want
 y2     +------+----------+

 corner(y2, x2)     = C + A + B + R
 corner(y1-1, x2)   = C + A
 corner(y2, x1-1)   = C     + B
 corner(y1-1, x1-1) = C

 R = corner(y2, x2)   - corner(y1-1, x2)
   - corner(y2, x1-1) + corner(y1-1, x1-1)
```

Notice the part C. It lies in both corners that are subtracted, so it is taken away twice. The last term puts it back once. Counting with such a correction is called **inclusion–exclusion**. [[cses-forest-queries|Forest Queries]] uses this formula for a forest that never changes.

#### Algorithm

1. While reading, set `sum[y][x] = sum[y-1][x] + sum[y][x-1] - sum[y-1][x-1]`, plus 1 for a tree. Row 0 and column 0 stay 0.
2. For a change: flip the state. Add +1 or −1 to all `sum[i][j]` with i ≥ y and j ≥ x.
3. For a question: compute the four-corner formula.

#### Why it is correct

**The formula:** a square in R is only in the first corner, so it counts once. A square in A is in the first and the second: 1 − 1 = 0. For B it's the same with the third. A square in C is in all four: 1 − 1 − 1 + 1 = 0.

**The repair:** the corner (i, j) contains the square (y, x) exactly if i ≥ y and j ≥ x. These are the entries that the loops correct.

#### Dry run

Example 1. The table before and after the change is in section 3.

| Query | What happens | Output |
|---|---|---|
| `2 2 2 3 4` | `sum[3][4]` − `sum[1][4]` − `sum[3][1]` + `sum[1][1]` = 6 − 1 − 2 + 0 | 3 |
| `1 3 3` | +1: (3,3) becomes 6, (3,4) becomes 7, (4,3) becomes 9, (4,4) becomes 11 | |
| `2 2 2 3 4` | 7 − 1 − 2 + 0 | 4 |

#### Java code

```java title="Approach 2: table of corner counts, repaired after each change (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(reader.readLine());
        int n = Integer.parseInt(first.nextToken()), q = Integer.parseInt(first.nextToken());
        boolean[][] tree = new boolean[n + 1][n + 1];       // rows 1..n, columns 1..n
        int[][] sum = new int[n + 1][n + 1];                // sum[y][x] = trees from (1, 1) to (y, x)
        for (int y = 1; y <= n; y++) {
            String row = reader.readLine();
            for (int x = 1; x <= n; x++) {
                tree[y][x] = row.charAt(x - 1) == '*';
                sum[y][x] = sum[y - 1][x] + sum[y][x - 1] - sum[y - 1][x - 1] + (tree[y][x] ? 1 : 0);
            }
        }

        StreamTokenizer in = new StreamTokenizer(reader);   // numbers only from here on
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            if (read(in) == 1) {
                int y = read(in), x = read(in);
                tree[y][x] = !tree[y][x];
                repairTable(sum, y, x, tree[y][x] ? 1 : -1);
            } else {
                int y1 = read(in), x1 = read(in), y2 = read(in), x2 = read(in);
                out.append(sum[y2][x2] - sum[y1 - 1][x2] - sum[y2][x1 - 1] + sum[y1 - 1][x1 - 1]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Square (y, x) has changed: correct every entry whose rectangle contains it. */
    static void repairTable(int[][] sum, int y, int x, int change) {
        for (int i = y; i < sum.length; i++) {
            for (int j = x; j < sum.length; j++) sum[i][j] += change;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²) per change, O(1) per question**, and O(n²) to build the table. A change at (1, 1) corrects 10^6 entries. 200,000 of them are again 2 · 10^11 steps.

#### Space complexity

**O(n²)** for the table: 1001 · 1001 `int` values, about 4 MB.

#### The bridge to the next approach

> "A tree in the top left corner is counted in all million entries. That's because an entry adds up many rows. If each row had its own prefix sums, a change would stay in its row. A question then has to visit each row of the rectangle, but only with one subtraction per row."

### Approach 3: Prefix sums for each row

#### What I say out loud

> "`sum[y][x]` now counts only the trees of row y in the columns 1 to x. A change corrects one row, at most n entries. A question adds one difference for each row of the rectangle, at most n rows."

#### Intuition

The rows of Example 1, each with its own running count:

```text
row     forest      prefix sums        columns 2 to 4
 1      . * . .     0  1  1  1
 2      * . * *     1  1  2  3         3 - 1 = 2
 3      * * . .     1  2  2  2         2 - 1 = 1
 4      * * * *     1  2  3  4
                                       total    3
```

Notice that the question reads two numbers per row, no matter how wide the rectangle is. Only its height costs time.

#### Algorithm

1. While reading, set `sum[y][x] = sum[y][x-1]`, plus 1 for a tree.
2. For a change at (y, x): correct `sum[y][x]`, …, `sum[y][n]`.
3. For a question: for each row y from y1 to y2, add `sum[y][x2] - sum[y][x1 - 1]`.

#### Why it is correct

`sum[y][x2] - sum[y][x1 - 1]` counts the trees of row y in the columns x1 to x2: the trees up to x2, without those before x1. The rows don't overlap, so their counts can be added. A change at (y, x) concerns only the prefixes of row y that reach column x or further.

#### Dry run

Example 1.

| Query | Row by row | Output |
|---|---|---|
| `2 2 2 3 4` | row 2: 3 − 1 = 2, row 3: 2 − 1 = 1 | 3 |
| `1 3 3` | row 3 becomes `1 2 3 3` | |
| `2 2 2 3 4` | row 2: 3 − 1 = 2, row 3: 3 − 1 = 2 | 4 |

#### Java code

```java title="Approach 3: prefix sums for each row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(reader.readLine());
        int n = Integer.parseInt(first.nextToken()), q = Integer.parseInt(first.nextToken());
        boolean[][] tree = new boolean[n + 1][n + 1];       // rows 1..n, columns 1..n
        int[][] sum = new int[n + 1][n + 1];                // sum[y][x] = trees in row y, columns 1..x
        for (int y = 1; y <= n; y++) {
            String row = reader.readLine();
            for (int x = 1; x <= n; x++) {
                tree[y][x] = row.charAt(x - 1) == '*';
                sum[y][x] = sum[y][x - 1] + (tree[y][x] ? 1 : 0);
            }
        }

        StreamTokenizer in = new StreamTokenizer(reader);   // numbers only from here on
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            if (read(in) == 1) {
                int y = read(in), x = read(in);
                tree[y][x] = !tree[y][x];
                int change = tree[y][x] ? 1 : -1;
                for (int j = x; j <= n; j++) sum[y][j] += change;   // only this row
            } else {
                int y1 = read(in), x1 = read(in), y2 = read(in), x2 = read(in);
                int trees = 0;
                for (int y = y1; y <= y2; y++) trees += sum[y][x2] - sum[y][x1 - 1];
                out.append(trees).append('\n');
            }
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n) per query**, plus O(n²) to read the grid. 200,000 questions with 1000 rows each need 4 · 10^8 reads. By the rough rule of 10^8 simple steps per second, that is several seconds.

On my laptop, the program took about 0.6 seconds for an input with 196,000 questions of this height and 4,000 changes (four runs with JDK 17, with the start of the JVM). So the rough rule is too strict here. Still, the time is of the size of the limit, and a slower machine could need more than a second.

#### Space complexity

**O(n²)**: the table has about 4 MB, the states of the squares about 1 MB.

#### The bridge to the next approach

> "Both kinds of queries cost up to n steps now. In one row, I can do better: a Fenwick tree changes a place and adds up a prefix, both in log n. With one such tree per row, a change takes about 10 steps. But a question still visits up to 1000 rows.
>
> So look at the rows. I want the total of the first y rows, and single rows change. That is again a prefix sum with changes, only that each 'number' is now a whole row. So I group the rows in the same way as the columns."

### Approach 4: Fenwick tree in both directions (recommended)

#### What I say out loud

> "In one dimension, cell i covers a block of places that ends at i, and its length is the lowest 1 bit of i. Here, `sum[i][j]` covers a block of rows that ends at i, and a block of columns that ends at j. A change visits all blocks that contain the square: some row blocks times some column blocks. A corner is put together from blocks in the same way. For a rectangle I need four corners."

#### Intuition

A recap of the **[[a12-fenwick|Fenwick tree]]** for one row; [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains it from zero. `i & -i` is the lowest 1 bit of i, the largest power of two that divides i. Cell i covers that many places, and it ends at i. To add up the first i places, go on with `i - (i & -i)`. To change a place, go on with `i + (i & -i)`.

For n = 4, the blocks are:

```text
i or j      1        2        3        4
covers      1        1..2     3        1..4

          j = 1        j = 2          j = 3        j = 4
i = 1     row 1        row 1          row 1        row 1
          col 1        cols 1..2      col 3        cols 1..4
i = 2     rows 1..2    rows 1..2      rows 1..2    rows 1..2
          col 1        cols 1..2      col 3        cols 1..4
i = 3     row 3        row 3          row 3        row 3
          col 1        cols 1..2      col 3        cols 1..4
i = 4     rows 1..4    rows 1..4      rows 1..4    rows 1..4
          col 1        cols 1..2      col 3        cols 1..4
```

The row i decides the height of the block, and the column j decides its width. They don't influence each other. That is why two nested loops are enough: the outer one goes through the row blocks, the inner one through the column blocks.

Here is the change of Example 1, a new tree at (3, 3):

```mermaid title="The change at (3, 3) for n = 4: two row blocks times two column blocks"
flowchart TD
    S["new tree at row 3, column 3"] --> I3["i = 3: row 3"]
    S --> I4["i = 4: rows 1–4"]
    I3 --> A["sum[3][3]: 0 → 1"]
    I3 --> B["sum[3][4]: 2 → 3"]
    I4 --> C["sum[4][3]: 2 → 3"]
    I4 --> D["sum[4][4]: 10 → 11"]
```

Notice that j runs through the same two values, 3 and 4, for each i. The four blocks are exactly those in the table above that contain the square (3, 3).

#### Algorithm

1. Put a 1 into `sum[y][x]` for each tree.
2. **Build:** first pass each entry on to the right inside its row, from j to `j + (j & -j)`. Then every row is a finished Fenwick tree. After that, add each whole row i to row `i + (i & -i)`.
3. **Change:** flip the state of the square. Add +1 or −1 to all blocks with i = y, then `i + (i & -i)`, … and j = x, then `j + (j & -j)`, ….
4. **`corner(y, x)`:** add up the blocks with i = y, then `i - (i & -i)`, … and j = x, then `j - (j & -j)`, …, down to 0.
5. **Question:** `corner(y2, x2) - corner(y1 - 1, x2) - corner(y2, x1 - 1) + corner(y1 - 1, x1 - 1)`.

#### Why it is correct

I use two facts about one dimension, which are proved on [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]:

- (a) The blocks visited by the loop with `-=` from p cover the places 1 to p, each once.
- (b) The loop with `+=` from p visits exactly the blocks that contain p.

**The corner.** Take a square (r, c) with r ≤ y and c ≤ x. By (a), exactly one visited row block contains r, and exactly one visited column block contains c. So exactly one pair (i, j) covers the square: it is counted once. A square with r > y or c > x is in no pair.

**The change.** Block (i, j) contains the square (y, x) exactly if row block i contains y and column block j contains x. By (b), the two loops visit all these i, and for each of them all these j, and nothing else.

**The build.** After the first pass, `sum[i][j]` counts the trees of row i alone, in the column block of j. The second pass adds up the rows with the same rule, so then it counts the whole row block. Each cell is passed on when it is complete, because everything it receives comes from a smaller number.

**The rectangle** follows from the four corners, as in Approach 2.

**The 30-second version to say to the interviewer:**

> "One Fenwick tree cuts a prefix into at most log n blocks. I do this for the rows and for the columns. Entry i, j counts the trees where row block i and column block j cross. For a corner, each square has exactly one row block and one column block, so it's counted once. A change corrects all pairs of blocks that contain the square. That's at most 10 times 10 entries for n = 1000. A rectangle is one corner minus two plus one."

#### Dry run

**Build, Example 1.**

```text
single squares      after the pass       after adding rows
                    inside the rows      1 to 2, 2 to 4, 3 to 4

0  1  0  0          0  1  0  1           0  1  0  1
1  0  1  1          1  1  1  3           1  2  1  4
1  1  0  0          1  2  0  2           1  2  0  2
1  1  1  1          1  2  1  4           3  6  2 10
```

The last number is 10: all trees of the forest. The entry (2, 4) is 4, the trees in the first two rows.

**The queries:**

| Query | Blocks visited | Result |
|---|---|---|
| `2 2 2 3 4` | corner (3, 4): (3,4) = 2, (2,4) = 4 | 6 |
| | corner (1, 4): (1,4) = 1 | 1 |
| | corner (3, 1): (3,1) = 1, (2,1) = 1 | 2 |
| | corner (1, 1): (1,1) = 0 | 0, so 6 − 1 − 2 + 0 = **3** |
| `1 3 3` | +1: (3,3) = 1, (3,4) = 3, (4,3) = 3, (4,4) = 11 | |
| `2 2 2 3 4` | corner (3, 4): (3,4) = 3, (2,4) = 4 | 7 |
| | the other three corners as before | 7 − 1 − 2 + 0 = **4** |

A corner with an odd row and an odd column shows the nested loops better. In Example 2, `corner(3, 3)` visits (3,3) = 1, (3,2) = 0, (2,3) = 0 and (2,2) = 2, which is 3 together.

#### Java code

```java title="Approach 4: Fenwick tree in both directions (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(reader.readLine());
        int n = Integer.parseInt(first.nextToken()), q = Integer.parseInt(first.nextToken());
        boolean[][] tree = new boolean[n + 1][n + 1];       // rows 1..n, columns 1..n
        int[][] sum = new int[n + 1][n + 1];                // sum[i][j] = trees in block (i, j)
        for (int y = 1; y <= n; y++) {
            String row = reader.readLine();
            for (int x = 1; x <= n; x++) {
                tree[y][x] = row.charAt(x - 1) == '*';
                if (tree[y][x]) sum[y][x] = 1;
            }
        }
        build(sum, n);

        StreamTokenizer in = new StreamTokenizer(reader);   // numbers only from here on
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            if (read(in) == 1) {
                int y = read(in), x = read(in);
                tree[y][x] = !tree[y][x];
                add(sum, y, x, tree[y][x] ? 1 : -1);
            } else {
                int y1 = read(in), x1 = read(in), y2 = read(in), x2 = read(in);
                int trees = corner(sum, y2, x2) - corner(sum, y1 - 1, x2)
                        - corner(sum, y2, x1 - 1) + corner(sum, y1 - 1, x1 - 1);
                out.append(trees).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Turns single squares into blocks: first inside each row, then whole rows into larger rows. */
    static void build(int[][] sum, int n) {
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= n; j++) {
                int right = j + (j & -j);
                if (right <= n) sum[i][right] += sum[i][j];
            }
        }
        for (int i = 1; i <= n; i++) {
            int down = i + (i & -i);
            if (down > n) continue;
            for (int j = 1; j <= n; j++) sum[down][j] += sum[i][j];
        }
    }

    /** Square (y, x) has changed: correct every block that contains it. */
    static void add(int[][] sum, int y, int x, int change) {
        for (int i = y; i < sum.length; i += i & -i) {
            for (int j = x; j < sum.length; j += j & -j) sum[i][j] += change;
        }
    }

    /** The number of trees in the rows 1..y and the columns 1..x. */
    static int corner(int[][] sum, int y, int x) {
        int trees = 0;
        for (int i = y; i > 0; i -= i & -i) {
            for (int j = x; j > 0; j -= j & -j) trees += sum[i][j];
        }
        return trees;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² + q · log² n).** The build passes each entry on at most twice, so it takes fewer than 2 · 10^6 additions.

For n = 1000, a loop with `+=` has at most 10 steps, for the start at 1: 1, 2, 4, …, 512. So a change corrects at most 10 · 10 = 100 entries. A loop with `-=` has at most 9 steps, one for each 1 bit. So a corner reads at most 81 entries, and a question at most 4 · 81 = 324. For 200,000 queries that is at most 6.5 · 10^7 steps. By the rough rule of 10^8 per second, it fits.

On average it is much less: over all rectangles of the 1000 × 1000 grid, a question reads about 97 entries.

#### Space complexity

**O(n²)**: about 4 MB for `sum` and 1 MB for the states. That is the same as in Approach 3.

## 5. Comparison table

n = number of rows and of columns, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count square by square | O(n² + q + squares in all rectangles) | O(n² + q · n²) | O(1) |
| 2. Table of corner counts, repaired | O(n² + q + entries repaired) | O(n² + q · n²) | O(n²) |
| 3. Prefix sums for each row | O(n² + q · n) | O(n² + q · n) | O(n²) |
| 4. Fenwick tree in both directions | O(n² + q · log² n) | O(n² + q · log² n) | O(n²) |

The grid itself and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count square by square | No preparation, change in one step | Up to 10^6 steps per question | If the rectangles are small |
| 2. Table of corner counts, repaired | Question in four reads | Up to 10^6 steps per change | If there are no changes, or very few |
| 3. Prefix sums for each row | Short code, easy to explain | Up to 2000 reads per question | If rectangles are flat, or n is a few hundred |
| 4. Fenwick tree in both directions | At most 324 reads per question and 100 writes per change | Four corners and two loop directions to get right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say first why the table of corner counts fails after a change. Then solve one row, and say that rows can be grouped like columns.

**Is it optimal?** In the worst case the grid and the queries have to be read, which is O(n² + q). On top of that, log² n is at most 100 for a change and 324 reads for a question. There are more complicated structures for such grids, but for these limits there is no reason to use one.

**When another one is better in practice:** without changes, take the table of [[cses-forest-queries|Forest Queries]]. For a grid with a few hundred rows, Approach 3 is good enough and harder to get wrong.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the grid by lines and the queries by numbers. Both use the same `BufferedReader`, so nothing gets lost in between."

> "I keep `tree[y][x]` as a `boolean`. The query doesn't tell me whether the tree comes or goes, so I look at the state."

> "I flip first and then ask for the new state: +1 if there is a tree now, −1 if not."

> "The inner loop has to start again at x for each i. So j is declared inside the outer loop."

> "I write the four corners in the order large, above, left, both. The signs are plus, minus, minus, plus."

> "`int` is enough, since there are at most a million trees."

> "For the build I could call `add` for every tree. That's up to 25.6 million additions for a full forest of 1000 rows. It would be fast enough too, but two passes are cheaper."

### Testing out loud

**A normal case, Example 1:** the corners are 6, 1, 2 and 0, which gives 3. The change adds 1 to four entries. Then the first corner is 7, which gives 4. Correct.

**A tree disappears, Example 2:** the square (2, 2) has a tree, so the change is −1. It only touches the entry (2, 2), because the next number would be 4, outside. It prints `3`, `2` and `0`. For the last question the corners are all 1, and 1 − 1 − 1 + 1 = 0. Correct.

**One square, `.` with a question, a change and a question:** `corner(1, 1)` reads one entry. The other corners have a 0 in them, and their loops don't start. It prints `0` and `1`. Correct.

**The same square changed twice, a 2 × 2 grid without trees, two times `1 1 2`:** the entries (1, 2) and (2, 2) go from 0 to 1 and back to 0. The question about the whole grid prints `0`. Correct.

**Row and column different, the same grid with `1 1 2`:** the question `2 1 2 1 2` asks for row 1, column 2 and gives 1. The question `2 2 1 2 1` asks for row 2, column 1 and gives 0. Correct.

**A full forest, 3 × 3:** the whole grid is 1 + 2 + 2 + 4 = 9. Row 2 is 6 − 3 = 3. Column 3 is 9 − 6 = 3. It prints `9 3 3`. Correct.

**Only changes:** the entries are corrected, and nothing is printed. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = 10 and 10 queries. All programs on this page pass it. As that is little, I also compared them with a plain count for every rectangle of small random grids. Approaches 3 and 4 also ran with n = 1000 and q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Flip, row first, sizes |
| Count and corner table | 5 min | Four corners with a drawing, cost of a change |
| Prefix sums per row | 4 min | n steps for both kinds |
| One row with a Fenwick tree | 5 min | Recap of the blocks and the two loops |
| Both directions | 7 min | Block (i, j), why nested loops are right |
| Code | 9 min | Reading, add, corner, formula |
| Test | 5 min | Example, unequal row and column, remove a tree |
| Challenges and follow-ups | 5 min | Memory, other shapes |
| Reserve | 2 min | |

**Where the time should go:** into the drawing of the four corners and into the sentence about pairs of blocks. The code is short.

**If you get stuck:**

1. Solve one row first and say so. An interviewer can see from this that you are on a good way.
2. If you are not sure about the signs, take a square in each of the parts C, A, B and R, and count how often it is added.
3. If the step to two directions doesn't come, write Approach 3. It is correct, short, and close to the time limit. Then say that the loop over the rows is what you would like to replace.

## 9. Interviewer challenges

### About the idea

#### Why are two nested loops correct? Couldn't a block be counted twice?

**What they are testing:** whether you can carry an argument from one dimension to two.

**How to reason:** take one square. In how many visited row blocks does its row lie, and in how many visited column blocks its column?

**What I say:** "For a corner, the visited row blocks lie next to each other and cover the rows 1 to y. So row r is in exactly one of them. The same is true for the column. The square is counted for the pair of these two blocks, and for no other pair. So it's counted once. If I moved i and j together in one loop, I would miss most pairs. For Example 1, that gives 0 and 1 instead of 3 and 4. I tried it."

**Nuance:** it works because the two directions are independent. The height of a block depends only on i, and its width only on j.

#### Why do you subtract y1 − 1 and not y1?

**What they are testing:** whether you can handle borders.

**How to reason:** which rows must be removed from the large corner?

**What I say:** "The rows above the rectangle, and these are 1 to y1 − 1. Row y1 itself belongs to the rectangle. If I subtract the corner with y1 in the second term, I lose the trees of row y1. For Example 1, that gives 0 and 1."

**Nuance:** y1 − 1 can be 0. Then the corner is empty, and the loop returns 0 without a special case.

### About the costs

#### What if the grid were 100,000 × 100,000, with few trees?

**What they are testing:** whether you see that memory is the limit, and not time.

**How to reason:** compute the number of entries. Which of them are ever used?

**What I say:** "A table with 10^10 entries doesn't fit. But only squares with trees or changes matter. If I may read all queries first, I know these squares. I can sort everything by the column and use one Fenwick tree over the rows, for example with a divide and conquer over time. That takes about m · log² m steps for m events, and O(m) memory."

**Nuance:** another way is a Fenwick tree over the rows in which each cell has its own compressed Fenwick tree over the columns that occur in it. With m squares that needs O(m log n) memory.

#### Would a segment tree be better here?

**What they are testing:** whether you compare tools for this problem, and not in general.

**How to reason:** what does the problem need? Sums, single changes, rectangles.

**What I say:** "A segment tree in both directions has the same O(log² n), but about four times as many entries here or more, and longer code. Its advantage would be operations without subtraction, such as the maximum in a rectangle. For counting trees I don't need that."

**Nuance:** for the maximum, the four-corner formula fails, because nothing can be subtracted. So that is the case for the segment tree.

## 10. Follow-up questions the interviewer might ask

**"The squares hold numbers, and a query sets one of them."**
Store the current numbers instead of the states. The change is new minus old, and `long` may be needed. O(log² n) per query, O(n²) space.

**"The forest never changes."**
Then the table of corner counts is best: O(n²) once, O(1) per question, O(n²) space. See [[cses-forest-queries|Forest Queries]].

**"A change flips no single square, but adds u to a whole rectangle. A question asks for one square."**
Store differences: +u at (y1, x1), −u at (y1, x2 + 1), −u at (y2 + 1, x1), +u at (y2 + 1, x2 + 1). A square is then one corner sum. O(log² n) per query, O(n²) space. [[cses-range-update-queries|Range Update Queries]] shows the idea for a row.

**"The forest has three dimensions."**
Three nested loops, and eight corners with alternating signs. O(log³ n) per query and O(n³) space, so n can only be a few hundred.

**"There are 200,000 questions but only 100 changes."**
Keep the first table, and a list of the changed squares. A question reads four entries and goes through the list. O(1 + number of changes) per question, O(n²) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Repairing only the row of the changed square in a corner table.** In the table of Approach 2, all rows below are affected too.
- **Forgetting that a change can remove a tree.** Always adding 1 gives `3 4 2` instead of `3 2 0` for Example 2 (verified). Example 1 doesn't show this, since its only change plants a tree.
- **Building one Fenwick tree per row and stopping there.** Changes become fast, but a question still visits up to 1000 rows.

### Implementation mistakes

> [!MISTAKE] Forgetting to add the last corner back
> Without `+ corner(y1 - 1, x1 - 1)`, Example 1 is still right, because the square (1, 1) is empty there. Example 2 ends with `-1` instead of `0` (verified). Test with a tree in the top left corner.

- **Row and column swapped in the change.** Example 1 changes the square (3, 3), so it can't show the mistake (verified). For an empty 2 × 2 grid with `1 1 2`, `2 1 2 1 2`, `2 2 1 2 1`, the output is `0 1` instead of `1 0` (verified).
- **Row and column swapped in the question.** Example 1 then prints `4 5` instead of `3 4` (verified).
- **Not storing the new state.** If the `boolean` stays as it was, two changes of the same empty square add 1 twice. The 2 × 2 grid with `1 1 2`, `1 1 2`, `2 1 1 2 2` prints `2` instead of `0` (verified).
- **`y1` instead of `y1 - 1`.** Example 1 prints `0 1` (verified).
- **Building both directions in one pass.** If a row is passed down before the next row has done its own pass, trees are counted twice. Example 1 prints `4 5` (verified). Finish all rows first.
- **Reading the grid with the `StreamTokenizer`.** It parses numbers, and a dot can be part of a number.

## 12. Pattern recognition

**The pattern:** a Fenwick tree in two directions, with inclusion–exclusion for the rectangle.

**Signals in the problem statement:**

- A grid of about 1000 × 1000, so that n² memory is possible.
- Changes of single squares, mixed with questions about rectangles.
- The question is a count or a sum.

**Related problems in this list:**

- [[cses-forest-queries|Forest Queries]]: the same questions without changes, with the four-corner formula in detail.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the same tree for one row, explained from the beginning.
- [[cses-range-update-queries|Range Update Queries]]: differences in the tree, for changes of whole ranges.
- [[nc-range-sum-query-2d-immutable|Range Sum Query 2D - Immutable]]: rectangles with numbers instead of trees, without changes.

**Takeaway:** if a structure works for a row and the two directions are independent, nest it. The costs multiply: log n becomes log² n.

## 13. 60-second revision card

**Key insight:** `sum[i][j]` counts the trees where a block of rows and a block of columns cross. Both blocks have the length of the lowest 1 bit of their index.

**Invariant:** `sum[i][j]` is the number of trees in the last `i & -i` rows up to i and the last `j & -j` columns up to j, for the current forest.

**Complexity:** O(n²) to build with two passes, O(log² n) per query, O(n²) space.

**Code skeleton** (the build calls `flip` for each tree, which is shorter and takes O(n² log² n)):

```java title="Forest Queries II with a Fenwick tree in both directions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(reader.readLine());
        int n = Integer.parseInt(first.nextToken()), q = Integer.parseInt(first.nextToken());
        boolean[][] tree = new boolean[n + 1][n + 1];
        int[][] sum = new int[n + 1][n + 1];
        for (int y = 1; y <= n; y++) {
            String row = reader.readLine();
            for (int x = 1; x <= n; x++) {
                if (row.charAt(x - 1) == '*') flip(tree, sum, y, x);
            }
        }
        StreamTokenizer in = new StreamTokenizer(reader);
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            if (read(in) == 1) {
                flip(tree, sum, read(in), read(in));
            } else {
                int y1 = read(in), x1 = read(in), y2 = read(in), x2 = read(in);
                out.append(corner(sum, y2, x2) - corner(sum, y1 - 1, x2)
                        - corner(sum, y2, x1 - 1) + corner(sum, y1 - 1, x1 - 1)).append('\n');
            }
        }
        System.out.print(out);
    }

    static void flip(boolean[][] tree, int[][] sum, int y, int x) {
        tree[y][x] = !tree[y][x];
        int change = tree[y][x] ? 1 : -1;
        for (int i = y; i < sum.length; i += i & -i) {
            for (int j = x; j < sum.length; j += j & -j) sum[i][j] += change;
        }
    }

    static int corner(int[][] sum, int y, int x) {
        int trees = 0;
        for (int i = y; i > 0; i -= i & -i) {
            for (int j = x; j > 0; j -= j & -j) trees += sum[i][j];
        }
        return trees;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Row first, then column, in both kinds of queries.
- A change can be −1, and the state must be stored.
- The inner loop starts again at x for each i.
- Plus the last corner.

**What to say in one breath:** "A question is four corners: large, minus above, minus left, plus both. A table of corners is too slow to repair. So I use a Fenwick tree in both directions: entry i, j covers a block of rows and a block of columns, with the lengths of the lowest 1 bits. A change goes up in both directions, a corner goes down in both. That's at most 100 entries for a change and 324 for a question."
