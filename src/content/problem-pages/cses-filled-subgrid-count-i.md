---
problemId: cses-filled-subgrid-count-i
title: Filled Subgrid Count I
source: cses
sourceUrl: https://cses.fi/problemset/task/3413
difficulty: medium
patterns: [counting, grid-dp, dp]
relatedLessons: [a11-grid-dp, a2-matrix, a2-prefix-suffix, a3-binary-search-on-answer, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each cell holds one of the first k uppercase letters. Look at all square parts of the grid: a few neighbouring rows and equally many neighbouring columns. Call such a square **filled** if all its cells hold the same letter. For each of the k letters, print how many filled squares it has.

**Example 1** (the CSES example)

- Input: `5 3`, then the rows `ABBBC`, `BBBBC`, `BCAAA`, `AAAAA`, `AAAAA`
- Output: `21`, `10`, `3`, one number per line
- Why: a single cell is a square too. So the 8 cells with B give 8 squares, and two squares of size 2 come on top. All three cells with C stand alone.

**Example 2** (an extra example)

- Input: `3 2`, then three rows `AAA`
- Output: `14`, `0`
- Why: there are 9 squares of size 1, 4 of size 2 and 1 of size 3. The letter B does not occur, and it still gets a line.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000 and 1 ≤ k ≤ 26.
- The letters are the first k uppercase letters.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short. The work is to find out what a square knows about the squares next to it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Count the filled squares of the letter A in Example 1 by hand, and write down how you kept them apart.
3. Choose one cell. Which filled squares have this cell as their bottom right corner? What do you notice about their sizes?
4. Say a first solution, and estimate its steps for a grid of 3000 × 3000 equal letters.
5. Write a solution for n = 3000, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Count each square at its bottom right corner. If a square of size 5 ends in a cell, which other squares end in the same cell?

> [!HINT] Hint 2: the kind of tool you need
> For each cell, only one number is needed: the size of the largest filled square that ends there. A large filled square contains smaller ones that end in the neighbouring cells. Try to get the number of a cell from the numbers of its neighbours.

> [!HINT] Hint 3: almost the whole plan
> Go through the grid row by row. Compare the cell with the cell above, the cell to the left, and the one diagonally above to the left. If one of the four letters differs, the number is 1. Otherwise it is the smallest of the three neighbouring numbers plus 1. Add each number to the count of its letter.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 21, 10 and 3
- [ ] A letter that does not occur gets the line 0
- [ ] n = 1 works
- [ ] A full grid of one letter with n = 3000 gives 9004500500
- [ ] I can say why three neighbours are needed, and not two

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count squares in which all letters are equal, separately for each letter. Does a single cell count as a square?

**Interviewer:** Yes, of size 1.

**Me:** And if two squares overlap, or one lies inside the other?

**Interviewer:** They are different squares. Count both.

**Me:** Then a filled square of size 3 brings 14 squares with it: 9 + 4 + 1. That shows me that the answer can get much larger than the grid. For 3000 × 3000 equal letters it is the sum of the first 3000 square numbers. That's about 9 · 10^9, too large for an `int`.

**Interviewer:** Right. How would you count without missing one?

**Me:** I give each square an address: its bottom right corner and its size. Two different squares never have the same address. Let me do it for the last row of Example 1.

```text
        c=0  1  2  3  4
r=0       A  B  B  B  C
r=1       B  B  B  B  C
r=2       B  C  A  A  A
r=3       A  A  A  A  A
r=4       A  A  A  A  A

last row: filled squares that end in the cell
  c = 0   size 1                 1
  c = 1   sizes 1, 2             2
  c = 2   sizes 1, 2             2
  c = 3   sizes 1, 2             2
  c = 4   sizes 1, 2, 3          3
                                --
                                10 squares
```

**Me:** The sizes never have gaps. If a square of size 3 ends in a cell, the squares of size 2 and 1 that end there are parts of it, so they're filled too. So for each cell I only need the **largest** size, and this size is also the number of squares.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3000 | There are 9 million cells. I can afford a handful of steps per cell, but not a loop over 3000 rows per cell. |
| k ≤ 26 | One counter per letter. The work for a cell should not depend on k. |
| The letters are the first k uppercase letters | `letter - 'A'` is the index of the counter. |
| Time limit 1 s | The input alone has 9 MB, so it is read in whole lines. |
| Memory limit 512 MB | One `int` per cell would be 36 MB. That is allowed, but I can check whether it is needed. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A single cell is a square | Each cell has at least the size 1. |
| Overlapping squares all count | I count addresses, and don't have to look for a division of the grid. |
| Each letter has its own line | The counter of a square is chosen by the letter at its corner. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A letter among the first k may be missing in the grid | The statement doesn't exclude it. Its line is 0, which an array of counters gives for free. |
| The lines contain only the n letters | I still call `trim()`, in case a line ends with a space or a carriage return. |

### Edge cases I will keep in mind

- The smallest grid: n = 1, also with the letter C for k = 3.
- A letter that does not occur: Example 2.
- No two equal neighbours: a checkerboard.
- Only the diagonal neighbour differs: the rows `BA`, `AA`.
- A single wrong cell in the corner of a larger square: `BAA`, `AAA`, `AAA`.
- The largest answer: n = 3000 with one letter.

## 4. Think out loud: from first idea to best solution

> "Each square has an address: bottom right corner and size. The first idea checks each address from scratch. Then I see that the sizes at one corner build on each other, so I let the square grow. Next, a whole row can be checked with one number, the length of its run of equal letters. And in the end I ask the three neighbours, who have already done the work."

Rows and columns are counted from 0, so the bottom right corner (r, c) allows the sizes 1 to min(r, c) + 1.

### Approach 1: Check every square from scratch (too slow)

#### What I say out loud

> "For each bottom right corner and each size that fits, I look at all cells of the square. If all of them have the letter of the corner, I add one to the counter of this letter."

#### Intuition

This is the definition as a program. The corner cell belongs to every square that ends there. So its letter is the only one that can fill the square.

```text
corner (4, 4), letter A

size 1      size 2        size 3          size 4
                                          B B B C   <- B at the start: no
                          A A A           C A A A
            A A           A A A           A A A A
A           A A           A A A           A A A A
yes         yes           yes             no
```

#### Algorithm

1. Read the grid.
2. For each cell (r, c) and each size from 1 to min(r, c) + 1: compare all cells of the square with the letter at (r, c). Stop at the first difference.
3. If there was no difference, add one to the counter of the letter.
4. Print the k counters.

#### Why it is correct

Each square has exactly one bottom right corner and one size, so it is checked exactly once. The check is the definition of "filled".

#### Dry run

Example 1, corner (4, 4).

| Size | Rows and columns | Cells compared | Result | Squares so far |
|---|---|---|---|---|
| 1 | 4 to 4 | 1 | all A | 1 |
| 2 | 3 to 4 | 4 | all A | 2 |
| 3 | 2 to 4 | 9 | all A | 3 |
| 4 | 1 to 4 | 1 | (1, 1) is B | 3 |
| 5 | 0 to 4 | 2 | (0, 1) is B | 3 |

These are 17 comparisons for one corner. The cell (4, 4) itself was read three times. For the whole grid I counted 90 comparisons, and the program prints `21`, `10`, `3`.

#### Java code

```java title="Approach 1: check every square from scratch (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        long[] count = new long[k];                         // count[x] = squares filled with letter x
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {                   // (r, c) = the bottom right corner
                for (int size = 1; size <= Math.min(r, c) + 1; size++) {
                    if (oneLetter(grid, r, c, size)) count[grid[r].charAt(c) - 'A']++;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (long squares : count) out.append(squares).append('\n');
        System.out.print(out);
    }

    /** Has the square with this bottom right corner and size only one letter? */
    static boolean oneLetter(String[] grid, int r, int c, int size) {
        char letter = grid[r].charAt(c);
        for (int i = r - size + 1; i <= r; i++) {
            for (int j = c - size + 1; j <= c; j++) {
                if (grid[i].charAt(j) != letter) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n⁵)** in the worst case. There are about n³/3 squares, and a check costs up to size² comparisons. The worst case is a grid with one letter, because no check stops early. I counted 350,336,680 comparisons for n = 100. For n = 3000 the same sum gives about 8 · 10^15. At a rough 10^8 simple steps per second, that is more than two years.

#### Space complexity

**O(1)** besides the stored grid of n² letters and the k counters.

#### The bridge to the next approach

> "Two things are wasted. After size 4 has failed, I still try size 5, although the square of size 5 contains the one of size 4. And for size 3 I read the four cells of size 2 again. So I should let one square grow, read only the new cells, and stop at the first failure."

### Approach 2: Let the square grow (too slow)

#### What I say out loud

> "I start with the corner cell. To get from one size to the next, I need one more row on top and one more column on the left. I read only these cells. If one of them has another letter, no larger square can be filled, and I have the largest size."

#### Intuition

```text
corner (4, 4), growing

size 1 to 2       size 2 to 3        size 3 to 4
                                     x . . .    x = B: stop
                  n n n              . o o o
n n               n o o              . o o o
n o               n o o              . o o o

o = known to be A,  n = new cell, read now
```

Notice that each cell of the square is read only once. The new cells have the shape of an L turned upside down.

#### Algorithm

1. Read the grid.
2. For each corner (r, c): start with size 1.
3. While a larger square fits: read the new row and the new column. If all letters are equal to the corner, increase the size. Otherwise stop.
4. Add the size to the counter of the letter.

#### Why it is correct

- **Growing:** a square of size s + 1 consists of the square of size s with the same corner and the new cells. So it is filled exactly if both are.
- **Stopping:** every larger square contains the one that failed, so it contains a wrong letter too.
- **Adding the size:** the filled squares at this corner have the sizes 1, 2, …, up to the largest. That is as many squares as the largest size.

#### Dry run

Example 1, corner (4, 4) again.

| Size before | New row and column | New cells read | Decision | Size after |
|---|---|---|---|---|
| 1 | 3 and 3 | 3 | all A, grow | 2 |
| 2 | 2 and 2 | 5 | all A, grow | 3 |
| 3 | 1 and 1 | 1 | (1, 1) is B, stop | 3 |

These are 9 comparisons instead of 17. The counter of A grows by 3. For the whole grid there are 42 instead of 90.

#### Java code

```java title="Approach 2: let the square grow (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        long[] count = new long[k];                         // count[x] = squares filled with letter x
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) count[grid[r].charAt(c) - 'A'] += grow(grid, r, c);
        }
        StringBuilder out = new StringBuilder();
        for (long squares : count) out.append(squares).append('\n');
        System.out.print(out);
    }

    /** The size of the largest one-letter square whose bottom right corner is (r, c). */
    static int grow(String[] grid, int r, int c) {
        char letter = grid[r].charAt(c);
        int size = 1;                                       // the square of size 1 is always filled
        while (size <= Math.min(r, c)) {
            int top = r - size, left = c - size;            // the row and the column that are new
            for (int j = left; j <= c; j++) if (grid[top].charAt(j) != letter) return size;
            for (int i = top + 1; i <= r; i++) if (grid[i].charAt(left) != letter) return size;
            size++;
        }
        return size;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. At each of the n² corners, the work is at most the area of the largest square, plus one failed border. For a grid with one letter I counted 269,306,700 comparisons for n = 200. In general it is about n⁴/6, so about 1.35 · 10^13 for n = 3000. That is still more than a day.

If all letters are random, the squares stay small and this is fast. But the worst case decides.

#### Space complexity

**O(1)** besides the grid and the counters.

#### The bridge to the next approach

> "The new row has up to 3000 cells, and I read them one by one. But all I want to know is: do the last s + 1 cells of this row, up to column c, have the same letter? If I know for each cell how many equal letters in a row end there, one number answers this. I can work out all these numbers in one pass."

### Approach 3: Climb up with the narrowest run (too slow)

#### What I say out loud

> "`run[r][c]` is the number of equal letters in row r that end in column c. From the corner I climb up, row by row, as long as the letter in column c stays the same. I remember the shortest run I've met. After s rows, the square of size s is filled if this shortest run is at least s."

#### Intuition

A block of equal letters next to each other in a row is called a **run**. The number for a cell is the one of the cell to its left plus 1, or 1 if the letter changes.

```text
grid                run

A B B B C           1 1 2 3 1
B B B B C           1 2 3 4 1
B C A A A           1 1 1 2 3   <- row 2: run 3
A A A A A           1 2 3 4 5   <- row 3: run 5
A A A A A           1 2 3 4 5   <- row 4: run 5
                            ^
                            column 4
```

From the corner (4, 4) upwards I meet the runs 5, 5 and 3. The shortest one is 3 after three rows, so all three rows reach three columns to the left. The square of size 3 is filled.

#### Algorithm

1. Read the grid and work out `run` for all cells.
2. For each corner (r, c): set the size to 0, and go up from row r while the letter in column c is the same.
3. In each row, update the narrowest run. If it is not larger than the current size, stop. Otherwise increase the size by 1.
4. Add the size to the counter of the letter.

#### Why it is correct

**Invariant:** after s rows without a stop, the square of size s is filled.

- The s rows have the same letter in column c, and in each of them the run that ends in column c has at least s cells. So the last s cells of each row have this letter.
- If the narrowest run is not larger than the current size s, then one of the s + 1 rows is too short for size s + 1. Climbing further can only make the narrowest run smaller, so larger squares fail as well.
- If the letter in column c changes, no square can contain this row.

#### Dry run

Example 1, corner (4, 4).

| Row | Letter in column 4 | `run` | Narrowest | Size before | Decision |
|---|---|---|---|---|---|
| 4 | A | 5 | 5 | 0 | 5 > 0: size 1 |
| 3 | A | 5 | 5 | 1 | 5 > 1: size 2 |
| 2 | A | 3 | 3 | 2 | 3 > 2: size 3 |
| 1 | C | | | 3 | another letter: stop |

And the corner (4, 2), where a run is too short:

| Row | Letter in column 2 | `run` | Narrowest | Size before | Decision |
|---|---|---|---|---|---|
| 4 | A | 3 | 3 | 0 | size 1 |
| 3 | A | 3 | 3 | 1 | size 2 |
| 2 | A | 1 | 1 | 2 | 1 is not larger than 2: stop |

#### Java code

```java title="Approach 3: climb up with the narrowest run"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        int[][] run = new int[n][n];                        // equal letters in a row that end at (r, c)
        long[] count = new long[k];                         // count[x] = squares filled with letter x
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                char letter = grid[r].charAt(c);
                run[r][c] = c > 0 && grid[r].charAt(c - 1) == letter ? run[r][c - 1] + 1 : 1;
                count[letter - 'A'] += climb(grid, run, r, c);
            }
        }
        StringBuilder out = new StringBuilder();
        for (long squares : count) out.append(squares).append('\n');
        System.out.print(out);
    }

    /** The size of the largest one-letter square whose bottom right corner is (r, c). */
    static int climb(String[] grid, int[][] run, int r, int c) {
        char letter = grid[r].charAt(c);
        int size = 0, narrowest = run[r][c];
        for (int i = r; i >= 0 && grid[i].charAt(c) == letter; i--) {
            narrowest = Math.min(narrowest, run[i][c]);
            if (narrowest <= size) break;                   // the rows are too short for size + 1
            size++;
        }
        return size;
    }
}
```

#### Time complexity

**O(n³)** in the worst case. Working out `run` takes n² steps. Then each corner climbs at most min(r, c) + 1 rows. With one letter everywhere, the number of steps is the sum of all sizes, which is the answer itself: 2,686,700 for n = 200, and 9,004,500,500 for n = 3000. That is about 90 seconds at a rough 10^8 steps per second.

#### Space complexity

**O(n²)** for `run`: 9 million `int` values, or 36 MB.

#### The bridge to the next approach

> "In the full grid, the corner (r, c) climbs 3000 rows. Then the corner below it climbs nearly the same rows again. The neighbours already know their largest squares. If a square of size 5 ends here, squares of size 4 must end above, to the left and diagonally. Can I turn this around, and build my square from theirs?"

### Approach 4: Ask the three neighbours (recommended)

#### What I say out loud

> "`size` of a cell is the size of the largest filled square that ends there. I look at the cell above, the cell to the left and the diagonal one. If all four letters are equal, my size is the smallest of the three sizes plus 1. Otherwise it's 1. I go row by row, so the three values are ready."

#### Intuition

Say all three neighbours have a filled square of size 2, with my letter. Here is what these squares cover, in the 3 × 3 square that ends in my cell X.

```text
diagonal     above        left         together with X

D D .        . U U        . . .        * * *
D D .        . U U        L L .        * * *
. . .        . . .        L L .        * * X
```

Notice that no cell is missing. The three squares and X cover the whole square of size 3. And without the diagonal one, the cell in the top left corner would be missing.

This is **dynamic programming** on a grid: one stored answer for each cell, made from the answers of neighbouring cells. [[cses-grid-paths-i|Grid Paths I]] introduces it step by step. Here is the finished table for Example 1.

```text
grid                size

A B B B C           1 1 1 1 1
B B B B C           1 1 2 2 1
B C A A A           1 1 1 1 1
A A A A A           1 1 1 2 2
A A A A A           1 2 2 2 3
```

The sum over the cells with A is 21, over B 10 and over C 3.

**Less memory.** A cell needs only values from its own row and the row above. So I keep one array with one value per column, and overwrite it from left to right. At column c, `size[c]` is still the value from above, and `size[c - 1]` is already the value from the left. The diagonal value was in `size[c - 1]` before I overwrote it. So I save it in a variable.

```text
going through row r, now at column c

size:      new  new  new | old  old  old
                     c-1    c
                      |     |
                    left   above          diagonal = the old size[c-1]
```

The letters are needed for two rows only as well. So the program reads one line at a time, and never stores the grid.

#### Algorithm

1. Start with an array `size` with n places and k counters.
2. For each row, read the line. Set `diagonal` to 0.
3. For each column c: save the old `size[c]` as `up`.
4. If there is a row above and a column to the left, and all four letters are equal, set `size[c]` to 1 + min(`diagonal`, `up`, `size[c - 1]`). Otherwise set it to 1.
5. Set `diagonal` to `up`, and add `size[c]` to the counter of the letter.
6. Print the k counters.

#### Why it is correct

Let m be the smallest of the three neighbouring sizes, and let all four letters be equal. I show two things.

- **A square of size m + 1 is filled.** Each neighbour has a filled square of size m. Its letter is the letter of the neighbour, so it's my letter. The three squares together with my cell cover the square of size m + 1: the diagonal one covers everything except the last row and the last column of it. The one above covers the last column except my cell, and the left one covers the last row except my cell.
- **A larger square is not filled.** If a square of size t ends in my cell and is filled, then the squares of size t − 1 that end in the three neighbours lie inside it. So they are filled too, and each neighbour has at least the size t − 1. So t − 1 ≤ m, which means t ≤ m + 1.

If one of the four letters differs, or a neighbour is missing, no filled square of size 2 ends here. So the size is 1.

**The count:** at each corner, the sizes 1 to `size[c]` are filled and no others. Each square has one bottom right corner, so nothing is counted twice.

**The 30-second version to say to the interviewer:**

> "For each cell I store the largest one-letter square that ends there. If the cell, the one above, the left one and the diagonal one have the same letter, it's one plus the minimum of the three. The three smaller squares and the cell cover the new square, so it's filled. And a larger square would force all three neighbours to be larger. The stored size is also the number of squares that end in the cell, so I add it to the counter of its letter. One pass, nine million cells, one row of memory."

#### Dry run

Example 1, the last row, r = 4. Before it, `size` is `[1, 1, 1, 2, 2]`, and the counters are A = 11, B = 10, C = 3.

| c | Letters equal? | `diagonal` | `up` | Left | New `size[c]` | Counter of A |
|---|---|---|---|---|---|---|
| 0 | no left neighbour | 0 | 1 | | 1 | 12 |
| 1 | yes | 1 | 1 | 1 | 2 | 14 |
| 2 | yes | 1 | 1 | 2 | 2 | 16 |
| 3 | yes | 1 | 2 | 2 | 2 | 18 |
| 4 | yes | 2 | 2 | 2 | 3 | 21 |

At c = 3 the diagonal value decides. It is the cell (3, 2), and its size is 1 because of the C at (2, 1). The square of size 3 that ends in (4, 3) would contain this C.

#### Java code

```java title="Approach 4: ask the three neighbours (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());

        long[] count = new long[k];                         // count[x] = squares filled with letter x
        int[] size = new int[n];                            // largest one-letter square ending in column c
        String above = null;                                // the row before this one
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            int diagonal = 0;                               // the old size[c - 1]
            for (int c = 0; c < n; c++) {
                char letter = row.charAt(c);
                int up = size[c];                           // still the value of the row above
                if (r > 0 && c > 0 && above.charAt(c) == letter && row.charAt(c - 1) == letter
                        && above.charAt(c - 1) == letter) {
                    size[c] = 1 + Math.min(diagonal, Math.min(up, size[c - 1]));
                } else {
                    size[c] = 1;
                }
                diagonal = up;
                count[letter - 'A'] += size[c];             // the squares of size 1, 2, ..., size[c]
            }
            above = row;
        }
        StringBuilder out = new StringBuilder();
        for (long squares : count) out.append(squares).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n² + k).** Each of the n² cells takes a fixed number of steps: three letter comparisons, two minima and one addition. Printing takes k steps. For n = 3000 these are 9 million cells, so below 10^8 simple steps. The work is almost the same for every grid.

#### Space complexity

**O(n + k):** one `int` array with n places, two lines of the input, and the counters. The grid itself is not stored.

#### The bridge to the next approach

> "This is as good as it gets, since every letter has to be read. There's one more idea that I'd like to mention, because it answers a different question: is this one square, anywhere in the grid, filled? With a table of sums I can answer that in constant time. And because the sizes have no gaps, a binary search then finds the largest one."

### Alternative: Binary search with a table of mixed blocks

#### What I say out loud

> "I call a 2 × 2 block mixed if its four letters aren't all equal. A square is filled exactly if it contains no mixed block. A two-dimensional prefix sum tells me the number of mixed blocks in any square, with four reads. So I can search for the largest size at each corner by halving."

#### Intuition

A **prefix sum** in two dimensions stores for each (r, c) a total over the first r rows and c columns. [[cses-forest-queries|Forest Queries]] explains how four of these totals give the total of any rectangle.

```text
corner (5, 5), counted from 1, in Example 1

size    1     2     3     4     5
        yes   yes   yes   no    no
        ------------------  ----------
        no mixed block      at least one

low = 1, high = 5: look at the middle, and keep the half with the border
```

The answers are first "yes" and then "no", with one change. That's what a **binary search** needs.

#### Algorithm

1. For each cell, note whether the 2 × 2 block that ends there is mixed. Add it to the table `mixed` of prefix sums. Rows and columns are counted from 1, so row 0 and column 0 hold zeros.
2. For each corner, search between `low = 1` and `high = min(r, c)`. A size `mid` is filled if the last `mid - 1` rows and columns up to the corner have no mixed block that ends there.
3. Add the size found to the counter of the letter.

#### Why it is correct

If all 2 × 2 blocks in a square have equal letters, then all neighbouring cells are equal, and from cell to cell so is the whole square. The other way round, a filled square has no mixed block. A 2 × 2 block lies inside the square of size s exactly if its bottom right corner is in the last s − 1 rows and columns.

**Invariant of the search:** size `low` is filled, and no size above `high` is.

#### Dry run

Example 1, corner (5, 5), which is the cell (4, 4) from before.

| `low` | `high` | `mid` | Mixed blocks inside | Decision |
|---|---|---|---|---|
| 1 | 5 | 3 | 0 | filled: `low = 3` |
| 3 | 5 | 4 | 4 | not filled: `high = 3` |
| 3 | 3 | | | the size is 3 |

#### Java code

```java title="Alternative: binary search with a table of mixed blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());

        int[][] mixed = new int[n + 1][n + 1];              // mixed[r][c] = mixed blocks in the first r rows, c columns
        long[] count = new long[k];                         // count[x] = squares filled with letter x
        String above = null;
        for (int r = 1; r <= n; r++) {                      // rows and columns are counted from 1 here
            String row = in.readLine().trim();
            for (int c = 1; c <= n; c++) {
                char letter = row.charAt(c - 1);
                boolean bad = r > 1 && c > 1 && (above.charAt(c - 1) != letter
                        || row.charAt(c - 2) != letter || above.charAt(c - 2) != letter);
                mixed[r][c] = mixed[r - 1][c] + mixed[r][c - 1] - mixed[r - 1][c - 1] + (bad ? 1 : 0);

                int low = 1, high = Math.min(r, c);         // size low works, sizes above high do not
                while (low < high) {
                    int mid = (low + high + 1) / 2;
                    if (blocks(mixed, r, c, mid - 1) == 0) low = mid;
                    else high = mid - 1;
                }
                count[letter - 'A'] += low;
            }
            above = row;
        }
        StringBuilder out = new StringBuilder();
        for (long squares : count) out.append(squares).append('\n');
        System.out.print(out);
    }

    /** The number of mixed blocks that end in the last "side" rows and columns up to (r, c). */
    static int blocks(int[][] mixed, int r, int c, int side) {
        return mixed[r][c] - mixed[r - side][c] - mixed[r][c - side] + mixed[r - side][c - side];
    }
}
```

#### Time complexity

**O(n² log n).** Each corner needs at most about log₂ n rounds. For n = 3000 and one letter I counted 89,022,405 rounds, about 10 per cell. Each round reads four places in a large table, so this is noticeably more work than Approach 4.

#### Space complexity

**O(n²)** for the table: about 9 million `int` values, or 36 MB.

## 5. Comparison table

n = the size of the grid, k = the number of letters. No approach depends on chance. The space for the grid is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every square from scratch | O(n³) if almost all checks stop early | O(n⁵) | O(k) |
| 2. Let the square grow | O(n²) if the filled squares stay small | O(n⁴) | O(k) |
| 3. Climb with the narrowest run | O(n²) if the filled squares stay small | O(n³) | O(n² + k) |
| 4. Ask the three neighbours | O(n² + k) | O(n² + k) | O(n + k) |
| Alternative: binary search | O(n² log n) | O(n² log n) | O(n² + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every square from scratch | The definition as a program | More than two years for the largest grid | As a reference for tests |
| 2. Let the square grow | No table, easy to explain | Slow as soon as large areas are equal | A small grid, or as the first improvement you mention |
| 3. Climb with the narrowest run | Also gives rectangles with a small change | 9 · 10^9 steps in the worst case | As a step towards Filled Subgrid Count II |
| 4. Ask the three neighbours | One pass, one row of memory, short code | Needs the argument with the three squares | The answer in an interview |
| Alternative: binary search | The table answers questions about any square in O(1) | More memory and more steps | If many single squares are asked for later |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say Approach 1 in one sentence, and then the observation that the sizes at a corner have no gaps. This leads to "one number per cell".

**Is it optimal?** Yes, in the order of growth. In the worst case a correct program must look at essentially every cell, because changing a single letter changes the counts of two letters. So Ω(n²) is a lower bound for the time.

**When another one is better in practice:** the alternative, if the task is to answer questions about single squares of a fixed grid. Then the table is worth its memory.

**Where to stop:** after the version with one row. If you are unsure about `diagonal`, write the full table with n × n numbers first. It has the same speed and needs 36 MB, which is allowed here. Offer the single row afterwards.

## 7. Interview script: code it and test it

### What I say while coding

> "The counters are `long`. With one letter everywhere the answer is about nine billion."

> "I read a line, work through it, and keep only the line before. Nine million letters as whole lines are quick to read with a `BufferedReader`."

> "`up` is the old value in this column. I save it first, because I overwrite `size[c]` in the next step."

> "I check `r > 0 && c > 0` first. If one is false, Java doesn't evaluate the rest, so `above` is never used while it's `null`."

> "All three letters are compared with my letter. The sizes alone don't say which letter they belong to."

> "`diagonal = up` is the last step with the sizes: the value above me is the diagonal value for the next column."

> "I add `size[c]`, not 1. That many squares end here."

### Testing out loud

**A normal case, Example 1:** the table of sizes is in Approach 4. The rows add 1, 0, 3, 7 and 10 to A, which is 21. B gets 3 and 6 from the first two rows and 1 from the third, which is 10. C gets 3. Correct.

**n = 1, letter A, k = 1:** no neighbours, size 1. It prints `1`. With the letter C and k = 3 it prints `0`, `0`, `1`. Correct.

**Example 2, the letter B is missing:** the sizes are 1 1 1, then 1 2 2, then 1 2 3. The sum is 14. The counter of B is never touched: `14`, `0`. Correct.

**A checkerboard with n = 4:** each cell has a different letter above it. All sizes are 1, so it prints `8`, `8`. Correct.

**Only the diagonal neighbour differs, `BA`, `AA`:** at (1, 1) the letters above and to the left are A, but the diagonal one is B. So the size is 1, and it prints `3`, `1`. Correct.

**A wrong cell in the corner, `BAA`, `AAA`, `AAA`:** the sizes are 1 1 1, then 1 1 2, then 1 2 2. At (2, 2) the four letters are equal, `up` and the left value are 2, but `diagonal` is 1. So the size is 2, not 3. It prints `11`, `1`. Correct.

**The largest answer, n = 3000 with one letter:** the size at (r, c) is min(r, c) + 1. It prints `9004500500`, the same as 3000 · 3001 · 6001 / 6. Correct.

**Official tests:** the site stores one of the four CSES tests, a grid with n = 10. All approaches pass it. My own tests compare small random grids with a brute force that works differently, and check large grids with known answers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Single cells, overlaps, one line per letter |
| By hand | 5 min | Squares by their bottom right corner, no gaps in the sizes |
| First ideas | 6 min | Growing a square, the number of steps for one letter |
| Three neighbours | 8 min | The picture with the three squares, both directions of the proof |
| Code | 7 min | One row, `up` and `diagonal` |
| Test | 5 min | Example 1, a wrong diagonal cell, n = 1 |
| Challenges and follow-ups | 8 min | Overflow, memory, rectangles |
| Reserve | 2 min | |

**Where the time should go:** into the picture with the three overlapping squares. If you can draw it, you can defend the minimum.

**If you get stuck:**

1. Write the largest size into each cell of a small grid by hand. Then look at one cell and its neighbours.
2. If the formula seems wrong, look for the cell that no neighbour's square covers. That's how you find out that the diagonal is needed.
3. If the single row confuses you, use a full table. Memory is not the problem here.

## 9. Interviewer challenges

### About the formula

#### Why do you need the diagonal neighbour? Isn't the minimum of the other two enough?

**What they are testing:** whether you proved the formula or remembered it.

**How to reason:** which cell of the new square is covered neither by the square above nor by the one to the left?

**What I say:** "The top left corner of the new square. The square above starts one column later, and the left one starts one row later. For the rows `BAA`, `AAA`, `AAA`, the last cell has 2 above and 2 to the left. Without the diagonal I'd say size 3, but there's a B in the corner. I tried it: the count for A is then 12 instead of 11."

**Nuance:** if the sizes above and to the left are different, the minimum of these two would be right anyway. Suppose the left one is smaller, with size m. The square above then has at least the size m + 1, and it covers the missing corner. So the diagonal matters only if both are equal. Using all three is easier to explain than this case.

#### Where in your program do you make sure that the three squares have the same letter?

**What they are testing:** whether you noticed that a size alone says nothing about the letter.

**How to reason:** what would the formula do with four different letters?

**What I say:** "In the condition before the minimum. A filled square has the letter of its corner. So it's enough to compare the three corners with my cell. Without the comparison, every grid would be treated like a grid with one letter. On Example 1 the program would print 39, 11 and 5."

**Nuance:** all three comparisons are needed. If I leave out the diagonal letter, `BA`, `AA` gives 4 for A instead of 3, because the B has size 1 as well.

### About the count and the memory

#### Each square of size 3 contains smaller ones. Don't you count something twice?

**What they are testing:** whether you can say precisely what is counted where.

**How to reason:** what identifies a square, and at which cell is it counted?

**What I say:** "A square is identified by its bottom right corner and its size. At each cell I count only squares that end in this cell, one for each size from 1 to the largest. The smaller squares inside a square of size 3 that end elsewhere are counted at their own corners. If I added 1 per cell instead of the size, I'd get 14, 8 and 3 for the example, which is the number of cells per letter."

**Nuance:** the same idea works with any other corner. The bottom right one fits, because then all cells of the square have been read already.

#### What changes if the grid doesn't fit in memory?

**What they are testing:** whether you know which data the program really uses.

**How to reason:** which old values does a cell read, and for how long?

**What I say:** "Nothing. I read one row at a time, and I keep the row before, one array of sizes and the counters. That's a few times 3000 values. I could process a grid with any number of rows, as long as one row fits."

**Nuance:** this is an advantage of the bottom right corner. With the top left corner, I would have to start with the last row of the input.

## 10. Follow-up questions the interviewer might ask

**"Count rectangles instead of squares."**
The sizes at a corner no longer form one row 1, 2, 3, …, so one number per cell is not enough. The heights of the columns and a stack solve it in O(n²) time and O(n) space. That is [[cses-filled-subgrid-count-ii|Filled Subgrid Count II]].

**"Print the largest filled square and where it is."**
Keep the maximum of all sizes together with its cell. The top left corner is then (r − size + 1, c − size + 1). O(n²) time, O(n) space.

**"How many filled squares are there of each size?"**
Count how many cells have the largest size s. A cell with the largest size s has one square for each size up to s. So the number of squares of size t is the number of cells with a value of at least t: add up the counts from large to small. O(n²) time, O(n) space per letter.

**"The grid has h rows and w columns."**
The formula doesn't change, since it only looks at neighbours. O(h · w) time. For the array, take the shorter side if the grid is stored, so O(min(h, w)) space.

**"Now I ask many questions: is the square with this corner and size filled?"**
For squares, the full table of sizes answers it: compare the asked size with the stored one. For rectangles, use the table of mixed blocks, and the runs from Approach 3, to the left and upwards, if the rectangle has only one row or one column. O(n²) preparation and space, O(1) per question.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the maximum of the neighbours.** One large neighbour doesn't help if another one is small. All three must cover their part.
- **Forgetting the diagonal neighbour.** `BAA`, `AAA`, `AAA` gives 12 for A instead of 11 (verified).
- **Counting only the largest square per cell.** Example 1 then gives 14, 8, 3 (verified).
- **Making one table per letter.** That works, but it takes 26 times the work and memory. The letter of the cell already decides which counter is meant.

### Implementation mistakes

> [!MISTAKE] Reading the diagonal value from the overwritten array
> `size[c - 1]` holds the new value of this row. If you use it as the diagonal value, Example 1 gives 22 for A instead of 21 (verified). Save the old value before you overwrite it.

- **Counters of type `int`.** Everything is right up to n = 1860 with one letter. For n = 1861 the program prints −2144821865 instead of 2150145431 (verified).
- **Leaving the old size if the letters differ.** The array still holds the value from the row above. Without the `else` branch it is wrong.
- **Reading the grid letter by letter with a `Scanner`.** Nine million letters are too many for that.
- **Skipping letters that don't occur.** The output always has k lines.

## 12. Pattern recognition

**The pattern:** dynamic programming on a grid, with one value per cell: the size of the largest good square that ends there. It works if all smaller squares at the same corner are good too. More of its forms are in the lesson [[a11-grid-dp|Grid DP]].

**Signals in the problem statement:**

- Squares, not rectangles.
- A property that every smaller part inherits, such as "all letters are equal".
- "Count all squares", while the limit allows only a few steps per cell.

**Related problems in this list:**

- [[cses-filled-subgrid-count-ii|Filled Subgrid Count II]]: the same grid with rectangles, solved with column heights and a stack.
- [[cses-all-letter-subgrid-count-i|All Letter Subgrid Count I]]: squares that contain all letters. There the property is passed on to larger squares, and the same minimum of three neighbours comes back.
- [[cses-border-subgrid-count-i|Border Subgrid Count I]]: only the border has to be equal, so the sizes at a corner do have gaps.
- [[cses-grid-paths-i|Grid Paths I]]: the introduction to tables on a grid.
- [[cses-forest-queries|Forest Queries]]: prefix sums in two dimensions, as in the alternative.

**Takeaway:** if good squares contain only good squares, store the largest size per cell. It is the count and the building block at the same time.

## 13. 60-second revision card

**Key insight:** the filled squares that end in a cell have the sizes 1, 2, …, s without gaps. And s is 1 plus the minimum of the three neighbours, if all four letters are equal.

**Invariant:** when column c is handled, `size[c]` is the value from above, `size[c - 1]` the one from the left, and `diagonal` the old `size[c - 1]`.

**Complexity:** O(n² + k) time, O(n + k) space, the grid is not stored.

**Code skeleton:**

```java title="Filled Subgrid Count I with one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        long[] count = new long[k];
        int[] size = new int[n];
        String above = "";
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0, diagonal = 0; c < n; c++) {
                char x = row.charAt(c);
                int up = size[c];
                boolean same = r > 0 && c > 0 && above.charAt(c) == x && row.charAt(c - 1) == x
                        && above.charAt(c - 1) == x;
                size[c] = same ? 1 + Math.min(diagonal, Math.min(up, size[c - 1])) : 1;
                diagonal = up;
                count[x - 'A'] += size[c];
            }
            above = row;
        }
        for (long squares : count) System.out.println(squares);
    }
}
```

**Main traps:**

- Compare all three letters, and use all three sizes.
- Save the old value before you overwrite it.
- `long` counters.
- Add the size, not 1.

**What to say in one breath:** "I count each square at its bottom right corner. The filled sizes there have no gaps, so I need only the largest one. If the cell and its three neighbours above, left and diagonal have the same letter, it's one plus their minimum, because the three smaller squares cover the new one. I add it to the counter of the letter. One pass, one row of memory."
