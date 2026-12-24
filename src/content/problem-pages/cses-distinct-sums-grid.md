---
problemId: cses-distinct-sums-grid
title: Distinct Sums Grid
source: cses
sourceUrl: https://cses.fi/problemset/task/3424
difficulty: hard
patterns: [construction, local-repair, invariants, backtracking]
relatedLessons: [a2-matrix, a9-constraint-backtracking, a9-pruning, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a number n. Fill a square grid with n rows and n columns. Each number from 1 to n must appear exactly n times. Then add up every row and every column. These 2n sums must all be different. Print such a grid, or `IMPOSSIBLE` if there is none.

**Example 1** (the CSES example)

```text
Input    Output            row sum
5        2 3 1 1 1            8
         1 5 5 3 3           17
         2 3 5 2 4           16
         5 4 5 4 1           19
         2 3 4 4 2           15

column  12 18 20 14 11
```

The sums are 8, 11, 12, 14, 15, 16, 17, 18, 19 and 20. No sum comes twice.

**Example 2** (an extra example)

```text
Input    Output            row sum
4        1 1 1 2              5
         1 2 2 3              8
         2 3 4 4             13
         3 4 4 3             14

column   7 10 11 12
```

Only the numbers of the grid are printed, not the sums.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000.
- Any valid grid is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are very many solutions. The question is how to get one for n = 1000 for sure.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Show that n = 2 is impossible. Then think about n = 3.
3. Fill row 1 with ones, row 2 with twos, and so on. Which sums are fine, and which are not?
4. In this grid, exchange two cells of neighbouring rows. Which four sums change, and by how much?
5. Try to repair the column sums for n = 6, without making two rows equal.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you exchange two cells, every number still appears n times. So start with any grid that has the right numbers, and use only exchanges. Then you need to think about the sums only.

> [!HINT] Hint 2: the kind of tool you need
> There are two ways from here. Exchange random cells, and keep an exchange if the number of repeated sums doesn't rise. Or plan it: start with row i full of the number i. The row sums are n, 2n, 3n, …, far apart. An exchange between the rows i and i + 1 makes one column larger by 1 and another one smaller by 1.

> [!HINT] Hint 3: almost the whole plan
> All columns start with the same sum. Take the columns in pairs. One gets d larger, the other one d smaller, with a different d for each pair. For this, use d different pairs of neighbouring rows, always taken from the same list in the same order. The column sums then fill a window around the middle. Choose the list so that no row sum lies in this window. For n = 4, print a fixed grid.

**Check yourself before revealing the walkthrough**

- [ ] n = 1, 2 and 3 print `IMPOSSIBLE`, and I can say why
- [ ] n = 4 works
- [ ] n = 5 and n = 6 work, one odd and one even size
- [ ] Every number appears exactly n times
- [ ] A row sum is never equal to a column sum

## 3. Interview script: understand the problem (≈4 min)

**Me:** All 2n sums must be different, so a row may not have the same sum as a column either?

**Interviewer:** Right. All rows and all columns together.

**Me:** Then n = 1 is impossible, because the only cell is a row and a column with the same sum.

**Interviewer:** Yes. What about n = 2?

**Me:** Each sum has two numbers from 1 to 2, so it is 2, 3 or 4. I need four different sums, but there are only three.

```text
n    possible sums      how many    needed
2    2 to 4                    3         4      impossible
3    3 to 9                    7         6      one spare
4    4 to 16                  13         8
5    5 to 25                  21        10
```

**Me:** For n = 3, there is little room, so I must look closer. For larger n there is more and more room. I'd guess that there is always a grid from some size on.

**Interviewer:** How would you find one for n = 1000?

**Me:** That's a million cells. I can't search that. I need a rule, or a way to improve a bad grid step by step. May I print any valid grid?

**Interviewer:** Any.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 1000 | The output has up to 10^6 numbers. The work must stay near n² steps. |
| Each number appears n times | The total of all cells is fixed: n · n(n + 1)/2. Exchanging cells never breaks this rule. |
| 2n different sums | Row sums, column sums, and rows against columns: three things to check. |
| Any valid grid is accepted | I may choose a very regular grid that I can prove. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A row and a column may not have equal sums | It isn't enough to handle rows and columns separately. |
| Any valid grid will do | I can start from a simple grid and change it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Diagonals don't matter | The statement speaks only of rows and columns. |
| The sums are not printed | The output is only the grid. |

### Edge cases I will keep in mind

- n = 1, 2, 3: impossible.
- n = 4: the smallest possible size, which often needs its own treatment.
- n = 5: the smallest odd size that works.
- n = 6: the smallest even size after 4.
- n = 1000 and n = 999: the largest even and odd size.

## 4. Think out loud: from first idea to best solution

> "A search shows which small sizes work. For large n, a random grid has only a few repeated sums, and I can repair them with exchanges. That works well, but I can't prove that it always ends. So I also want a grid that I can write down directly: rows with constant numbers, and a few planned exchanges."

### Approach 1: Search cell by cell (too slow)

#### What I say out loud

> "I fill the cells row by row. As soon as a row or a column is complete, I check that its sum is new. If not, I try the next number, or go back."

#### Intuition

It is **backtracking** on the grid. A row is complete at its last cell, a column only in the last row. So most conflicts are found late.

But for n = 3, this search can try everything, and it finds nothing. There is also a short reason. The nine cells have the total 18, so the three rows have the total 18, and so do the three columns. Together the six sums have the total 36. All possible sums 3, 4, …, 9 have the total 42. So the one missing sum is 6, and the sums are 3, 4, 5, 7, 8 and 9.

```text
sum 3 = 1 + 1 + 1      a line with only ones
sum 9 = 3 + 3 + 3      a line with only threes

If one is a row and the other one a column, they share a cell. Impossible.
So both are rows (or both are columns). The third row has 18 - 3 - 9 = 6.
But 6 is the missing sum. Contradiction.
```

Notice how the count of the possible sums does most of the work here.

#### Algorithm

1. Go through the cells row by row. Try each number that has been used fewer than n times.
2. If the cell ends a row, compute the row sum. If it is in the last row, compute the column sum.
3. Reject the number if one of these sums was already taken, or if both are equal.
4. Otherwise mark the sums and fill the next cell. Unmark them when going back.

#### Why it is correct

It accepts a complete grid only if every sum was new when its line was finished. So all 2n sums are different. It tries all numbers in all cells, and rejects only when two finished lines are equal. Such a conflict never disappears later. So `IMPOSSIBLE` is printed only if there is no grid.

#### Dry run

n = 2, the complete search. The cells are (1,1), (1,2), (2,1), (2,2).

| Cells before | Cell | Number | Finished sums | Decision |
|---|---|---|---|---|
| 1 | (1,2) | 1 | row 2 | go on |
| 1 1 | (2,1) | 2 | column 3 | go on |
| 1 1 2 | (2,2) | 2 | row 4, column 3 | 3 is taken: reject |
| 1 | (1,2) | 2 | row 3 | go on |
| 1 2 | (2,1) | 1 | column 2 | go on |
| 1 2 1 | (2,2) | 2 | row 3 | 3 is taken: reject |
| 1 2 | (2,1) | 2 | column 3 | 3 is taken: reject |
| 2 | (1,2) | 1 | row 3 | go on |
| 2 1 | (2,1) | 1 | column 3 | 3 is taken: reject |
| 2 1 | (2,1) | 2 | column 4 | go on |
| 2 1 2 | (2,2) | 1 | row 3 | 3 is taken: reject |
| 2 | (1,2) | 2 | row 4 | go on |
| 2 2 | (2,1) | 1 | column 3 | go on |
| 2 2 1 | (2,2) | 1 | row 2, column 3 | 3 is taken: reject |

With the two numbers for the cell (1,1), that's 16 placements. Everything fails: `IMPOSSIBLE`.

#### Java code

```java title="Approach 1: search cell by cell (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[][] grid = new int[n][n];
        int[] left = new int[n + 1];                        // left[v] = how often v may still be used
        for (int v = 1; v <= n; v++) left[v] = n;
        if (!fill(0, grid, left, new boolean[n * n + 1])) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int[] row : grid) {
            for (int v : row) out.append(v).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Fills cell number k and all later ones, row by row. taken = the sums of all finished lines. */
    static boolean fill(int k, int[][] grid, int[] left, boolean[] taken) {
        int n = grid.length, r = k / n, c = k % n;
        if (k == n * n) return true;
        for (int v = 1; v <= n; v++) {
            if (left[v] == 0) continue;
            grid[r][c] = v;
            left[v]--;
            int row = 0, column = 0;                        // sums of the lines that end in this cell
            if (c == n - 1) for (int x = 0; x < n; x++) row += grid[r][x];
            if (r == n - 1) for (int y = 0; y < n; y++) column += grid[y][c];
            boolean fits = !(row > 0 && taken[row]) && !(column > 0 && taken[column]) && (row == 0 || row != column);
            if (fits) {
                if (row > 0) taken[row] = true;
                if (column > 0) taken[column] = true;
                if (fill(k + 1, grid, left, taken)) return true;
                if (row > 0) taken[row] = false;
                if (column > 0) taken[column] = false;
            }
            left[v]++;
        }
        return false;
    }
}
```

#### Time complexity

**Exponential.** There are (n²)! / (n!)^n ways to put the numbers into the cells: 1,680 for n = 3, about 63 million for n = 4, and about 6 · 10^14 for n = 5. The search stops at the first solution. I counted 2,895 placements for n = 3 (all of them, no solution), 48,684 for n = 4, 8,955 for n = 5 and 16,364,045 for n = 6. n = 7 didn't finish in 6 seconds on my laptop. Computing a sum costs O(n) at the end of a line.

#### Space complexity

**O(n²)** for the grid, the marks and the recursion, which is n² calls deep.

#### The bridge to the next approach

> "The search builds a perfect grid from the beginning, and conflicts show up late. Let me turn it around: take a full grid with the right numbers and some repeated sums, and remove the repetitions. An exchange of two cells keeps the numbers right and changes at most four sums."

### Approach 2: Start with a random grid and repair it

#### What I say out loud

> "I shuffle all cells. Then I count how many sums are repeated. I exchange two random cells. If the number of repetitions gets larger, I take it back. Otherwise I keep it. I stop when nothing is repeated."

#### Intuition

A random grid for n = 1000 has sums that are spread over a range of many thousands. With only 2000 sums, few of them meet. In the run of my program, there were 56 repetitions at the start.

This method is called **local search** or **hill climbing**: always change a little, and never get worse. It's important to keep exchanges that don't change the count. Otherwise the search can get stuck at a place from which no single exchange is better.

To make one step cheap, I store how many lines have each sum:

```text
lines[s]    number of rows and columns with the sum s
repeats     how many lines are too many: the sum of lines[s] - 1
            over all s that occur

exchange of the cells p and q, with d = number at q - number at p

row of p     + d         column of p     + d
row of q     - d         column of q     - d
```

Notice that one exchange costs constant time, whatever n is.

#### Algorithm

1. If n ≤ 3, print `IMPOSSIBLE`.
2. Put each number n times into the cells and shuffle them.
3. Compute all sums, `lines` and `repeats`.
4. While `repeats` > 0: choose two random cells and exchange them. If `repeats` became larger, exchange them back.

#### Why it is correct

The numbers are right at every moment, because the program only exchanges cells. It ends only when `repeats` is 0, and then all 2n sums are different. So a printed grid is always valid.

**What I can't prove:** that the loop always ends. In theory, there could be a grid with a few repetitions where every exchange makes it worse. I tested 20,000 different starts for each of n = 4, 5, 6, 7 and 10, and every one ended.

#### Dry run

n = 5. The shuffled grid has the row sums 14, 13, 16, 14, 18 and the column sums 11, 18, 13, 13, 20. The sum 14 comes twice, 13 three times, 18 twice: 1 + 2 + 1 = 4 repetitions.

| Exchange (row, column) | New row sums | New column sums | Repetitions | Decision |
|---|---|---|---|---|
| (5,4) with (2,2) | 14 15 16 14 16 | 11 20 13 11 20 | 4 | not worse: keep |
| (3,4) with (2,1) | 14 18 13 14 16 | 14 20 13 8 20 | 4 | keep |
| (4,1) with (1,4) | 17 18 13 11 16 | 11 20 13 11 20 | 4 | keep |
| (5,5) with (2,3) | 17 20 13 11 14 | 11 20 15 11 18 | 3 | better: keep |
| (1,1) with (4,5) | 16 20 13 12 14 | 10 20 15 11 19 | 1 | better: keep |
| (4,5) with (4,2) | 16 20 13 12 14 | 10 18 15 11 21 | 0 | done |

The last exchange is inside row 4, so the row sums stay the same. By luck, no exchange had to be taken back in this run.

#### Java code

```java title="Approach 2: start with a random grid and repair it"
import java.util.Scanner;

public class Main {
    static int seed;
    static int[] lines;                                     // lines[s] = number of rows and columns with the sum s
    static int repeats;                                     // 2n minus the number of different sums

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        if (n <= 3) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        seed = 1105;
        repeats = 0;
        int[] cell = new int[n * n];                        // the cell in row r and column c is cell[r * n + c]
        for (int k = 0; k < n * n; k++) cell[k] = k / n + 1;
        for (int k = n * n - 1; k > 0; k--) exchange(cell, k, random(k + 1));

        int[] row = new int[n], column = new int[n];
        for (int k = 0; k < n * n; k++) {
            row[k / n] += cell[k];
            column[k % n] += cell[k];
        }
        lines = new int[n * n + 1];
        for (int i = 0; i < n; i++) {
            add(row[i]);
            add(column[i]);
        }
        while (repeats > 0) {
            int p = random(n * n), q = random(n * n), before = repeats;
            move(cell, row, column, p, q);
            if (repeats > before) move(cell, row, column, p, q);        // worse: take it back
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n * n; k++) out.append(cell[k]).append(k % n == n - 1 ? '\n' : ' ');
        System.out.print(out);
    }

    /** Exchanges the cells p and q and corrects the sums of their lines. */
    static void move(int[] cell, int[] row, int[] column, int p, int q) {
        int n = row.length, d = cell[q] - cell[p];
        change(row, p / n, d);
        change(row, q / n, -d);
        change(column, p % n, d);
        change(column, q % n, -d);
        exchange(cell, p, q);
    }

    static void change(int[] sum, int i, int d) {
        if (--lines[sum[i]] > 0) repeats--;
        sum[i] += d;
        add(sum[i]);
    }

    static void add(int s) {
        if (lines[s]++ > 0) repeats++;
    }

    static void exchange(int[] cell, int p, int q) {
        int x = cell[p];
        cell[p] = cell[q];
        cell[q] = x;
    }

    /** A number from 0 to bound - 1 that looks random. */
    static int random(int bound) {
        seed = (seed * 1103515245 + 12345) & Integer.MAX_VALUE;
        return (int) ((long) seed * bound >> 31);
    }
}
```

If p and q lie in the same row, `change` first adds d and then subtracts it, so the row sum is right in the end.

#### Time complexity

**O(n²)** for the shuffle and the output, plus **O(1)** per exchange. The number of exchanges depends on chance, and I have no proof for it. In my counts it was small: on average 221 for n = 4, 80 for n = 10, 177 for n = 100 (30 starts) and 1,623 for n = 1000 (30 starts, at most 4,280). So the n² part dominates by far. The whole program took about 0.1 seconds for n = 1000 on my laptop.

There is **no bound for the worst case**.

#### Space complexity

**O(n²)** for the cells and the counts of the sums.

#### The bridge to the next approach

> "This is a fine program, but if you ask me why it always ends, I have no answer. So I look for a grid that I can describe. Random exchanges showed me the tool: exchanging changes two rows and two columns by d. Now I choose the exchanges myself."

### Approach 3: Constant rows and planned exchanges (recommended)

#### What I say out loud

> "I start with row i full of the number i. The row sums are n, 2n, 3n, and so on, with large distances. All column sums are equal, so the columns are the problem. An exchange between the rows i and i + 1 moves one unit from one column to another. I make pairs of columns: one gets d more, the other one d less, with a different d for each pair. Then I check that the rows still have different sums and that no row meets a column."

#### Intuition

**One step.** Take the rows i and i + 1. In column x, change i to i + 1. In column y, change i + 1 to i.

```text
              column x     column y                       row sum
row i          i -> i+1       i                             + 1
row i + 1      i+1            i+1 -> i                      - 1

column sum       + 1           - 1
```

The number i + 1 went from row i + 1 to row i, and the number i the other way. So all numbers still appear n times.

**A pair of columns with ± d.** Do this for d different values of i, always in the same two columns. Column x gets d more, and column y gets d less.

**The window.** Without steps, every column sum is C = 1 + 2 + … + n = n(n + 1)/2. The new column sums lie around C. The row sums are near the multiples of n. I must keep the row sums out of the window of the column sums. This is n = 6 with C = 21:

```mermaid title="n = 6: all sums from left to right"
flowchart LR
    A["rows 1 to 3: 9, 11, 16"] --> B["columns: 18, 19, 20, 22, 23, 24"]
    B --> C["rows 4 to 6: 25, 29, 36"]
```

The column sums reach from 18 = 3 · 6 to 24 = 4 · 6. In the start grid, rows 3 and 4 had exactly these sums. So they must move away from the middle. That's why the list of steps **leaves out the step between the two middle rows**, but uses the steps next to it. Row 3 loses something to row 2, and row 4 gains something from row 5.

**The list of steps.** Let h = ⌊n / 2⌋. A step i means the rows i and i + 1.

```text
n even:  d = 1, 2, ..., h        steps 1, 2, ..., h-1, h+1
n odd:   d = 2, 3, ..., h+1      steps 1, 2, ..., h-1, h+2, h+1
         and one column stays unchanged

A pair of columns with the number d uses the first d steps of the list.
```

Why does the odd case skip d = 1? For odd n, the middle row h + 1 has the sum n(h + 1) = C, right in the center of the window. The last step of the list moves it to C + 1. The columns use C, C ± 2, C ± 3, and so on. So C + 1 is free for this row.

#### Algorithm

1. If n ≤ 3, print `IMPOSSIBLE`. If n = 4, print a fixed grid, found by Approach 1.
2. Fill row i with the number i.
3. Build the list of steps for even or odd n.
4. For each d, take the next two columns. For the first d steps i of the list: write i + 1 into row i of the first column, and i into row i + 1 of the second column.

#### Why it is correct

Let a_i be the number of pairs of columns that use step i, and a_i = 0 for a step that isn't in the list. There are h pairs, so a_i ≤ h.

**The numbers are right:** each use of step i changes one i to i + 1 and one i + 1 to i. The cells are different, because within a column each step touches another row.

**The columns are different from each other:** their sums are C + d and C − d with different d > 0, and C itself for the unchanged column if n is odd.

**The rows are different from each other:** row i gains a_i in step i and loses a_(i−1) in step i − 1. So its sum is n · i + a_i − a_(i−1). From row i to row i + 1, the sum grows by n + a_(i+1) + a_(i−1) − 2a_i.

- For odd n, 2a_i ≤ 2h = n − 1. So it grows by at least 1.
- For even n, 2a_i ≤ 2h = n. This could be 0 only if a_i = h and both neighbours are 0. Only step 1 is used by all h pairs. For n ≥ 6, step 2 is in the list as the second one, so a_2 = h − 1 > 0. So it grows again.

**No row meets a column, n even:** C = nh + h, and the columns lie between nh and nh + n. Step h isn't used. Row h has the sum nh − a_(h−1), and row h + 1 has n(h + 1) + a_(h+1). Both steps h − 1 and h + 1 are in the list, and the largest d uses the whole list. So row h is below nh, and row h + 1 is above nh + n. The row sums grow, so all other rows are even further away.

**No row meets a column, n odd:** C = n(h + 1), and the columns lie between C − (h + 1) and C + (h + 1). Step h isn't used, and step h + 1 is the last one of the list, so only the largest d uses it.

- Row h + 1 has the sum C + 1. No column has this sum.
- Row h has at most the sum nh = C − n, and n = 2h + 1 > h + 1. So it is below the window.
- Row h + 2 has the sum C + n + a_(h+2) − 1. Step h + 2 is in the list, so this is at least C + n, above the window.

**n = 4 is special,** because the list for h = 2 would be 1, 3. Step 1 has no neighbour in the list, and the first two rows both get the sum 6.

**n ≤ 3** is impossible: one cell for n = 1, three possible sums for four lines for n = 2, and the argument from Approach 1 for n = 3.

**The 30-second version to say to the interviewer:**

> "Row i holds only the number i, so the rows are n apart, and all columns have the same sum C. I take pairs of columns and make one larger by d and the other one smaller by d. For each unit, I exchange an i with an i + 1 in neighbouring rows, so the numbers stay right. The column sums are C plus or minus different d. A row changes by less than its distance to the next one, so the rows stay different. I leave out the step in the middle and use the ones next to it. That pushes the middle rows out of the window of the columns."

#### Dry run

n = 6: h = 3, C = 21, the list of steps is 1, 2, 4.

| d | Columns | Steps used | Changes in the first column | Changes in the second column | Column sums |
|---|---|---|---|---|---|
| 1 | 1 and 2 | 1 | row 1: 2 | row 2: 1 | 22 and 20 |
| 2 | 3 and 4 | 1, 2 | row 1: 2, row 2: 3 | row 2: 1, row 3: 2 | 23 and 19 |
| 3 | 5 and 6 | 1, 2, 4 | row 1: 2, row 2: 3, row 4: 5 | row 2: 1, row 3: 2, row 5: 4 | 24 and 18 |

The finished grid:

```text
                       row sum
 2  1  2  1  2  1         9
 2  1  3  1  3  1        11
 3  3  3  2  3  2        16
 4  4  4  4  5  4        25
 5  5  5  5  5  4        29
 6  6  6  6  6  6        36

22 20 23 19 24 18        column sums
```

And n = 5: h = 2, C = 15, the list of steps is 1, 4, 3, and d is 2 or 3.

```text
                    row sum
 2  1  2  1  1         7
 2  1  2  1  2         8
 3  3  4  3  3        16        C + 1, free because d = 1 is not used
 5  4  5  3  4        21
 5  4  5  4  5        23

17 13 18 12 15        column sums
```

#### Java code

```java title="Approach 3: constant rows and planned exchanges (recommended)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        if (n <= 3) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[][] grid = n == 4 ? new int[][] {{1, 1, 1, 2}, {1, 2, 2, 3}, {2, 3, 4, 4}, {3, 4, 4, 3}} : build(n);
        StringBuilder out = new StringBuilder();
        for (int[] row : grid) {
            for (int v : row) out.append(v).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    static int[][] build(int n) {
        int h = n / 2, size = 0;
        int[] step = new int[h + 1];                        // step i: between the rows i and i + 1, counted from 1
        for (int i = 1; i < h; i++) step[size++] = i;
        if (n % 2 == 1) step[size++] = h + 2;
        step[size++] = h + 1;

        int[][] grid = new int[n][n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) grid[r][c] = r + 1;
        }
        int column = 0;
        for (int d = size - h + 1; d <= size; d++) {        // d = 1 to h for even n, 2 to h + 1 for odd n
            for (int k = 0; k < d; k++) {
                int i = step[k];
                grid[i - 1][column] = i + 1;                // row i: this column gets a sum larger by d
                grid[i][column + 1] = i;                    // row i + 1: this one gets a sum smaller by d
            }
            column += 2;
        }
        return grid;
    }
}
```

In the code, `size` is the length of the list: h for even n and h + 1 for odd n. So the loop from `size - h + 1` to `size` gives the right values of d in both cases.

#### Time complexity

**O(n²)** in the worst case: filling the grid takes n² steps, and all exchanges together at most h(h + 1) more. For n = 1000 that's about 1.25 million writes, plus the output with a million numbers. This is optimal, since n² numbers must be printed.

#### Space complexity

**O(n²)** for the grid and the output text. The list needs O(n).

## 5. Comparison table

n is the size of the grid.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search cell by cell | exponential | O((n²)! / (n!)^n · n) | O(n²) |
| 2. Random grid and repair | O(n²) in all my runs, not proved | no bound | O(n²) |
| 3. Planned exchanges | O(n²) | O(n²) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search cell by cell | Proves that n = 2 and 3 are impossible | Ends at about n = 6 | For small sizes and for the fixed grid of n = 4 |
| 2. Random grid and repair | Easy to find, fast, works for changed rules too | No proof that it ends | If you have little time, or in practice |
| 3. Planned exchanges | Full proof, no chance involved | Careful with even, odd and n = 4 | The answer if a proof is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** if the interviewer wants a reason why it always works, Approach 3. If time is short, give Approach 2 and say openly that you have tests but no proof. Both take O(n²).

**Is it optimal?** Yes. The output has n² numbers.

**When another one is better in practice:** the repair is more flexible. If the diagonals must be different too, only the bookkeeping changes. The construction would have to be invented again.

**Where to stop:** when all three comparisons are proved: row with row, column with column, row with column. There is nothing to gain in speed.

## 7. Interview script: code it and test it

### What I say while coding

> "n up to 3 is impossible. For n = 4, I print a grid that I found with a small search. My construction needs at least two steps on one side."

> "I count the rows from 1 in my list of steps, because then row i holds the number i. The array starts at 0, so row i is `grid[i - 1]`."

> "The list is 1 to h − 1. For odd n comes h + 2. The last one is always h + 1."

> "For each d, I use two columns. The first one gets larger numbers in the rows i, the second one smaller numbers in the rows i + 1."

> "The output has a million numbers, so I use one StringBuilder."

### Testing out loud

**A normal case, n = 6:** the row sums are 9, 11, 16, 25, 29, 36, and the column sums are 22, 20, 23, 19, 24, 18. These are 12 different numbers. Correct.

**n = 1, 2, 3:** it prints `IMPOSSIBLE`. Correct.

**n = 4:** the fixed grid has the row sums 5, 8, 13, 14 and the column sums 7, 10, 11, 12. Correct.

**n = 5:** the row sums are 7, 8, 16, 21, 23, and the column sums are 17, 13, 18, 12, 15. Row 3 has 16 = C + 1, and no column has it. Correct.

**n = 1000 and n = 999:** I can't add these up by hand. I ran a program that checked the numbers and all sums for every n from 5 to 1000. All 996 grids were right.

**Official tests:** Approaches 2 and 3 pass the 10 CSES tests stored with this site, which are n = 1 to 10. Approach 1 passes the first seven when it gets up to 20 seconds; n = 8, 9 and 10 took longer than that.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Rows against columns, any grid |
| Small sizes | 6 min | n = 1, 2, 3 impossible |
| Repair idea | 6 min | Exchanges keep the numbers, count the repetitions |
| Planned exchanges | 12 min | One step, pairs of columns, the window |
| Code | 8 min | List of steps, two loops |
| Test | 4 min | n = 5 and n = 6 with all sums |
| Challenges and follow-ups | 5 min | Proof that it ends, diagonals |
| Reserve | 1 min | |

**Where the time should go:** into the window of the column sums. Rows and columns alone are easy. The collisions between them cause the trouble.

**If you get stuck:**

1. Give the repair by random exchanges. It is a complete solution in practice.
2. Write the sums for n = 6 on a line. Then you see which row stands in the way.
3. Solve n divisible by 4 first, or only even n. Explain what is different for odd n, and ask whether you should go on.

## 9. Interviewer challenges

### About the repair

#### Your random repair may run forever. Why would you use it?

**What they are testing:** whether you can separate "correct if it ends" from "always ends".

**How to reason:** say what is proved, what is measured, and what you would do if it failed.

**What I say:** "Whatever it prints is right, because it stops only without repetitions. That it ends is an observation. In 20,000 starts for each of five small sizes, it never needed more than 2,466 exchanges. For safety, I could start again with a new shuffle after a million exchanges. If you need a guarantee, I'd use the construction."

**Nuance:** accepting exchanges that change nothing is important. When I accepted only real improvements, the program didn't finish for n = 4 within 3 seconds, although it did for n = 5.

### About the construction

#### Why can't a row sum meet a column sum?

**What they are testing:** the hardest part of the proof.

**How to reason:** find the interval that contains all column sums. Then look at the two or three rows in the middle.

**What I say:** "Take even n. The columns lie between h · n and (h + 1) · n. In the start grid, the rows h and h + 1 have exactly these two sums. The step between them is never used. Row h only loses, because of step h − 1, so it falls below. Row h + 1 only gains, because of step h + 1, so it goes above. The other rows are further out."

**Nuance:** it isn't enough that the sums look different in one example. If I use step h instead of h + 1 for n = 6, row 4 gets the sum 23, and a column has 23 as well.

#### Why is n = 3 impossible, although there are 7 possible sums for 6 lines?

**What they are testing:** whether you can use the total.

**How to reason:** rows and columns count every cell once each.

**What I say:** "The rows have the total 18, and the columns too, so the six sums add up to 36. All seven possible sums add up to 42. So exactly the 6 is missing, and 3 and 9 are both there. A line of ones and a line of threes can't cross, so both are rows, or both are columns. The third line of this kind has 18 − 12 = 6. But 6 is missing."

**Nuance:** I also let a program test all 1,680 grids. The best ones have five different sums.

## 10. Follow-up questions the interviewer might ask

**"The two diagonals must have different sums as well."**
Change the bookkeeping of Approach 2: a cell on a diagonal belongs to three or four lines, and an exchange changes all of them. Still O(1) per exchange and O(n²) space, without a proof that it ends. The construction doesn't promise anything for the diagonals.

**"The grid has n rows and m columns, and each number from 1 to n appears m times."**
The repair of Approach 2 needs no change besides the sizes: O(n · m) for the start, O(1) per exchange, O(n · m) space. Which sizes are impossible is a new question. For small sizes, a complete search answers it.

**"You get a grid. Make its sums different with as few exchanges as possible."**
That's a much harder question. One exchange changes at most four sums, so r repeated sums need at least r / 4 exchanges. For the minimum I'd only know a search over sets of exchanges, exponential in the number of exchanges. The repair gives a small number in practice, but not the smallest one.

**"Print only the row sums and column sums, not the grid."**
With the construction, the sums follow from formulas: C ± d for the columns, and n · i + a_i − a_(i−1) for the rows. O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking rows and columns separately.** With constant rows and different columns, a row in the middle can have the same sum as a column.
- **Believing that n = 3 must work, because 7 sums are possible.** The total of the sums rules it out.
- **Taking the same rule for odd and even n.** For odd n, the middle row stands exactly in the center of the columns.

### Implementation mistakes

> [!MISTAKE] Starting with d = 1 for odd n
> Then the list ends too early, and the middle row keeps the sum C, like the unchanged column. For n = 5, the grid has only 9 different sums instead of 10: row 3 and the last column both have 15 (verified). For n = 7, there are 13 instead of 14 (verified).

- **Using step h instead of h + 1 for even n.** For n = 6, row 4 and column 3 both have the sum 23, so there are 11 different sums (verified). For n = 8, there are 15 instead of 16 (verified).
- **Using the construction for n = 4.** The first two rows both get the sum 6, and only 7 sums are different (verified).
- **Keeping only real improvements in the repair.** For n = 4, the program was still running after 3 seconds (verified).
- **Mixing up rows counted from 0 and from 1.** Row i of the text is `grid[i - 1]` in the code.

## 12. Pattern recognition

**The pattern:** start with a simple object that fulfils one rule completely. Then use small changes that keep this rule, and plan them so that the other rules become true.

**Signals in the problem statement:**

- Any valid answer is accepted, and there are very many.
- One condition is about how often each number appears. Exchanges keep it.
- The other condition is about sums, which change by a small known amount.

**Related problems in this list:**

- [[cses-third-permutation|Third Permutation]]: start with a copy and repair it with exchanges, there with a proof.
- [[cses-mex-grid-construction|Mex Grid Construction]]: another square grid, filled by a rule for each cell.
- [[cses-grid-coloring-i|Grid Coloring I]]: a grid with a condition for neighbouring cells.
- [[cses-two-sets|Two Sets]]: uses the total of 1 to n to decide what is possible.

**Takeaway:** find a change that keeps one rule and moves the other one by exactly 1. Then you can build any sums you need.

## 13. 60-second revision card

**Key insight:** put the number i into all of row i. An exchange of i and i + 1 between neighbouring rows makes one column larger by 1 and another one smaller by 1.

**Invariant:** each number appears n times. After each pair of columns, all finished columns have the sums C ± d with different d.

**Complexity:** O(n²) time and space, which is the size of the output.

**Code skeleton:**

```java title="Distinct Sums Grid with planned exchanges"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        if (n <= 3) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[][] grid = n == 4 ? new int[][] {{1, 1, 1, 2}, {1, 2, 2, 3}, {2, 3, 4, 4}, {3, 4, 4, 3}} : build(n);
        StringBuilder out = new StringBuilder();
        for (int[] row : grid) {
            for (int v : row) out.append(v).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    static int[][] build(int n) {
        int h = n / 2, size = 0;
        int[] step = new int[h + 1];                        // step i: between the rows i and i + 1, counted from 1
        for (int i = 1; i < h; i++) step[size++] = i;
        if (n % 2 == 1) step[size++] = h + 2;
        step[size++] = h + 1;

        int[][] grid = new int[n][n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) grid[r][c] = r + 1;
        }
        int column = 0;
        for (int d = size - h + 1; d <= size; d++) {        // d = 1 to h for even n, 2 to h + 1 for odd n
            for (int k = 0; k < d; k++) {
                int i = step[k];
                grid[i - 1][column] = i + 1;                // row i: this column gets a sum larger by d
                grid[i][column + 1] = i;                    // row i + 1: this one gets a sum smaller by d
            }
            column += 2;
        }
        return grid;
    }
}
```

**Main traps:**

- n ≤ 3 is impossible, and n = 4 needs a fixed grid.
- Even n: leave out step h, but use h + 1.
- Odd n: use d = 2 to h + 1, and one column stays unchanged.
- Compare rows with columns too.

**What to say in one breath:** "Row i holds the number i, so the row sums are n apart and all column sums are equal. For each pair of columns, I exchange neighbouring numbers in d pairs of rows, so one column gets d more and the other one d less. The rows change less than their distance. I leave out the step between the middle rows, so that they move out of the range of the column sums. Sizes up to 3 are impossible, and 4 is a fixed grid."
