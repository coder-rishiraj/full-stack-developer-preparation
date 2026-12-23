---
problemId: cses-bouncing-ball-cycle
title: Bouncing Ball Cycle
source: cses
sourceUrl: https://cses.fi/problemset/task/3216
difficulty: hard
patterns: [additional, math, periodicity, number-theory, counting]
relatedLessons: [a14-deriving-optimization, a4-cycle-detection, a1-time-complexity, a14-brute-force-first]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

A ball lies in the top-left cell of a grid with n rows and m columns. It moves diagonally, one cell per step, and begins down and to the right. When it enters a cell at the border, it is turned back like a ball at a wall. After some time it is in the top-left cell again. Print two numbers: how many steps that takes, and how many different cells the ball has visited. There are up to 1000 independent grids.

**Example 1** (part of the CSES example)

- Input: `3 4`, so 3 rows and 4 columns
- Output: `12 6`
- Why: the ball visits (1,1), (2,2), (3,3), (2,4), (1,3), (2,2), (3,1). The last cell is a corner, so the ball goes back the same way. That is 6 steps there and 6 steps back. The cell (2,2) appears twice on the way there, so there are 6 different cells and not 7.

**Example 2** (an extra example)

- Input: `5 7`
- Output: `24 12`
- Why: the first corner after the start is reached after 12 steps. One cell, (3,3), is visited twice on this way. So there are 12 different cells. The grid has 35 cells, and most of them are never visited.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000, where t is the number of grids.
- 2 ≤ n, m ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The first number is much easier than the second one. Finding the first number alone is already a good result.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw the path for the grids 3 × 4, 4 × 5 and 5 × 7. Write the step numbers into the cells.
3. Write a slow program that moves the ball and prints both numbers. Run it for all grids up to 10 × 10 and look at the results.
4. Find the rule for the number of steps.
5. Look at the cells that have two step numbers in your drawings. What do these step numbers have in common?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the row alone: after how many steps is it back at 1? Do the same for the column. When does both happen at the same time? And what does the ball do halfway, when it is in another corner?

> [!HINT] Hint 2: the kind of tool you need
> With a = n − 1 and b = m − 1, the first other corner is reached after the least common multiple of a and b. The way back visits nothing new. So count the cells on the way there: one more than the steps, minus the cells that you cross twice. The greatest common divisor g of a and b tells you where such crossings can be.

> [!HINT] Hint 3: almost the whole plan
> A cell is crossed twice only at step numbers that are multiples of g. The other way round, every multiple of g belongs to such a crossing, unless the ball is at a wall at this step. Walls are at the multiples of a and of b. Count the multiples of g that are left: with A = a / g and B = b / g there are (A − 1) · (B − 1). Two of them share a cell, so divide by 2.

**Check yourself before revealing the walkthrough**

- [ ] `3 4` gives 12 6, and `5 7` gives 24 12
- [ ] `2 2` gives 2 2
- [ ] A square grid with side n gives 2(n − 1) steps and n cells
- [ ] `1000000000 999999999` gives 1999999994000000004 499999999500000000
- [ ] My formula agrees with my slow program for all small grids

## 3. Interview script: understand the problem (≈5 min)

**Me:** This is the ball from [[cses-bouncing-ball-steps|Bouncing Ball Steps]]. It moves diagonally and turns back when it enters a border cell. I need the number of steps until it's in the first cell again. Does it also have to move in the same direction as at the beginning?

**Interviewer:** Does it make a difference?

**Me:** Let me think. The start is a corner. The ball can enter this corner only from (2,2), and then it turns back towards (2,2). So whenever it's in the first cell, it continues as at the beginning. There's no difference.

**Interviewer:** Good. Now the cells.

**Me:** Let me draw the grid with 3 rows and 4 columns.

```text
step numbers of the first 6 steps

          col 1   col 2   col 3   col 4
row 1       0       .       4       .
row 2       .      1, 5     .       3
row 3       6       .       2       .
```

**Me:** After 6 steps the ball is in the corner (3,1). Both parts of its direction flip, so it goes back exactly the way it came: (2,2), (1,3), and so on. After 12 steps it is home. The way back shows no new cells.

**Interviewer:** How many cells is that?

**Me:** 7 step numbers from 0 to 6, but the cell (2,2) has two of them. So 6 cells. The question is how many such double cells there are in general.

**Interviewer:** Can a cell have three step numbers on the way there?

**Me:** I don't think so. There are two diagonals through a cell, and I'd guess that each one is used at most once on the way there. I need to prove it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n, m ≤ 10^9 | The path can have about 2 · 10^18 steps, and about 5 · 10^17 cells can be visited. Neither can be gone through one by one. Both numbers need `long`. |
| n, m ≥ 2 | n − 1 and m − 1 are at least 1. No division by zero, and the ball can always move. |
| 1 ≤ t ≤ 1000 | A loop over the rows, 10^9 per grid, is also too slow. I need a formula. |
| Time limit 1 s | A few operations for each grid. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "Reached its initial location" means the first return to the cell (1,1) | The direction is then automatically the same as at the start. |
| The first cell counts as visited | On a path with s steps and no repeated cell there are s + 1 cells. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Direction changes happen as in Bouncing Ball Steps | A wall cell is entered and left with the next step. The ball does not stay there. The example `2 2` with 2 steps confirms it. |
| The order of n and m does not matter for the answer | Swapping rows and columns only mirrors the picture. I use it as a test. |

### Edge cases I will keep in mind

- The smallest grid: `2 2`.
- A square grid: the ball only moves on the diagonal.
- Only two rows: the ball visits one cell in each column.
- One side fits into the other: `3 5`, where 4 is a multiple of 2. No cell is crossed twice.
- n − 1 and m − 1 with a common divisor: `5 7`.
- The largest numbers without a common divisor: `1000000000 999999999`.

## 4. Think out loud: from first idea to best solution

> "I can move the ball and collect the cells, but only in small grids. For the number of steps I have a formula from the two rhythms. For the cells, I first look for a test: does the path visit this cell, yes or no? With such a test I can count row by row. That's better, but 10^9 rows are still too many. In the end I count differently: the length of the path, minus the crossings. The crossings follow a regular pattern."

In this section, I number rows and columns from 0. So the ball begins at (0, 0), and a = n − 1 and b = m − 1 are the last row and the last column.

### Approach 1: Move the ball and collect the cells (too slow)

#### What I say out loud

> "I move the ball step by step until it's in the first cell again. I count the steps, and I put each cell into a set. A set keeps each cell only once. At the end its size is the second answer."

#### Intuition

This follows the statement. A **set** is a collection without duplicates. When the ball comes to (2,2) for the second time, the set does not change.

```text
step   0      1      2      3      4      5      6
cell  (1,1)  (2,2)  (3,3)  (2,4)  (1,3)  (2,2)  (3,1)  then back again
                                          ^ already in the set
```

#### Algorithm

1. Begin in row 1, column 1, with both directions +1.
2. Move one step. Flip the row direction at row 1 or n, and the column direction at column 1 or m.
3. Put the cell into the set.
4. Repeat until the ball is in row 1, column 1. Print the number of steps and the size of the set.

A cell is stored as one number, `row * m + col`. Different cells get different numbers, because the column is between 1 and m.

#### Why it is correct

It is the movement from the statement, step by step. The first cell itself is added in the last step, when the ball returns. The loop ends, because the ball does return: the row is 1 after each multiple of 2a steps, the column is 1 after each multiple of 2b steps, and 2ab is a multiple of both.

#### Dry run

`3 4`.

| Step | Cell | New? | Size of the set |
|---|---|---|---|
| 1 | (2,2) | yes | 1 |
| 2 | (3,3) | yes | 2 |
| 3 | (2,4) | yes | 3 |
| 4 | (1,3) | yes | 4 |
| 5 | (2,2) | no | 4 |
| 6 | (3,1) | yes, the corner | 5 |
| 7 to 11 | (2,2), (1,3), (2,4), (3,3), (2,2) | no, the way back | 5 |
| 12 | (1,1) | yes | 6 |

It prints `12 6`.

#### Java code

```java title="Approach 1: move the ball and collect the cells (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringBuilder out = new StringBuilder();
        for (int t = Integer.parseInt(in.readLine().trim()); t > 0; t--) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            long n = Long.parseLong(line.nextToken()), m = Long.parseLong(line.nextToken());
            out.append(simulate(n, m)).append('\n');
        }
        System.out.print(out);
    }

    /** Moves the ball until it is in the first cell again, and collects all cells. */
    static String simulate(long n, long m) {
        long row = 1, col = 1, down = 1, right = 1, steps = 0;
        Set<Long> seen = new HashSet<>();
        do {
            row += down;
            col += right;
            steps++;
            if (row == 1 || row == n) down = -down;
            if (col == 1 || col == m) right = -right;
            seen.add(row * m + col);                        // a different number for each cell
        } while (row != 1 || col != 1);
        return steps + " " + seen.size();
    }
}
```

#### Time complexity

**O(s) expected for each grid**, where s is the number of steps, assuming the hash codes spread well. s can be almost 2 · a · b, so about 2 · 10^18. At a rough 10^8 simple steps per second, that would be more than 600 years.

#### Space complexity

**O(c)**, where c is the number of visited cells. For the largest grids that is about 5 · 10^17 entries. No computer has that much memory.

#### The bridge to the next approach

> "The number of steps doesn't need a walk. The row is back every 2a steps, the column every 2b steps, so both are back at the least common multiple. For the cells I'd like to ask each cell: are you on the path? The row of a cell tells me which step numbers are possible, and the column does the same. If these two lists have a number in common, the ball is there at this step."

### Approach 2: Test the cells of each row with a remainder rule (too slow)

#### What I say out loud

> "A cell in row x and column y is visited if x minus y or x plus y is a multiple of 2g, where g is the greatest common divisor of a and b. So in each row, the visited columns are the ones with two certain remainders. I count them with a division, for each row, and add up."

#### Intuition

**When is the ball in row x?** The row goes 0, 1, …, a, …, 1, 0, 1, … with the period 2a. So the row is x at the steps x, 2a − x, 2a + x, 4a − x, and so on. In short: at each multiple of 2a, plus x or minus x. In the same way, the column is y at each multiple of 2b, plus y or minus y.

```text
a = 2, b = 3.  Is the cell (1, 1) visited?

row 1 at the steps      1     3     5     7     9    11
column 1 at the steps   1           5     7          11

in both lists           1           5     7          11     visited
```

**When do the two lists meet?** I need a multiple of 2a and a multiple of 2b that differ by exactly y − x, or by y + x (or by the negative of one of these). Which differences are possible?

Let g be the **greatest common divisor** of a and b: the largest number that divides both. Then 2g is the greatest common divisor of 2a and 2b. Every multiple of 2a and every multiple of 2b is a multiple of 2g. So their difference is a multiple of 2g too. The other direction is also true: every multiple of 2g appears as such a difference. This is known as **Bézout's identity**. For example, for 4 and 6 the greatest common divisor is 2, and 2 = 6 − 4, 4 = 4 − 0, 6 = 6 − 0, 8 = 8 − 0.

So the rule is: **the cell (x, y) is visited exactly if x − y or x + y is a multiple of 2g.**

Here is the grid 5 × 7, with a = 4, b = 6, g = 2. So x − y or x + y must be a multiple of 4.

```text
          y=0  y=1  y=2  y=3  y=4  y=5  y=6
x = 0      #    .    .    .    #    .    .       2 cells
x = 1      .    #    .    #    .    #    .       3 cells
x = 2      .    .    #    .    .    .    #       2 cells
x = 3      .    #    .    #    .    #    .       3 cells
x = 4      #    .    .    .    #    .    .       2 cells
                                                12 cells
```

Notice the pattern: diagonal lines at the distance 2g in both directions. With a large g, there is much empty space between them. With g = 1, the pattern is a chessboard, and half of the cells are visited.

#### Algorithm

1. a = the shorter side minus 1, b = the longer side minus 1, g = gcd(a, b).
2. The number of steps is 2 · lcm(a, b) = 2 · a / g · b.
3. For each row x from 0 to a: the visited columns have the remainder x mod 2g or −x mod 2g.
4. Count the columns from 0 to b with the first remainder. If the second remainder is different, count those too.

#### Why it is correct

**Steps:** the ball is in (0, 0) exactly if the row is 0 and the column is 0. That is at the common multiples of 2a and 2b. The smallest one is lcm(2a, 2b) = 2 · lcm(a, b).

**Cells:** the ball is in row x and column y at the same step exactly if a step number appears in both lists. The rule above says when this happens. If the common number is negative or very large, add or subtract the full round of 2 · lcm(a, b) steps. Both lists repeat with it, so there is also a common step within the first round.

**No cell is counted twice:** the two remainders are the same only if 2x is a multiple of 2g, so if x is a multiple of g. The program counts them once in this case.

**Swapping the sides** changes nothing: the rule is symmetric in x and y.

#### Dry run

`5 7`, so a = 4, b = 6, g = 2, and 2g = 4. The number of steps is 2 · 4 / 2 · 6 = 24.

| Row x | First remainder | Columns | Second remainder | Columns | Cells so far |
|---|---|---|---|---|---|
| 0 | 0 | 0, 4 | 0, the same | | 2 |
| 1 | 1 | 1, 5 | 3 | 3 | 5 |
| 2 | 2 | 2, 6 | 2, the same | | 7 |
| 3 | 3 | 3 | 1 | 1, 5 | 10 |
| 4 | 0 | 0, 4 | 0, the same | | 12 |

It prints `24 12`.

#### Java code

```java title="Approach 2: test the cells of each row with a remainder rule (only for small numbers of rows)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringBuilder out = new StringBuilder();
        for (int t = Integer.parseInt(in.readLine().trim()); t > 0; t--) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            long n = Long.parseLong(line.nextToken()), m = Long.parseLong(line.nextToken());
            long a = Math.min(n, m) - 1, b = Math.max(n, m) - 1;    // go through the shorter side
            long g = gcd(a, b);
            long steps = 2 * (a / g * b);
            out.append(steps).append(' ').append(countByRows(a, b, 2 * g)).append('\n');
        }
        System.out.print(out);
    }

    /** Counts the cells (x, y), 0 <= x <= a and 0 <= y <= b, where x - y or x + y is a multiple of gap. */
    static long countByRows(long a, long b, long gap) {
        long cells = 0;
        for (long x = 0; x <= a; x++) {
            long first = x % gap, second = (gap - first) % gap;     // y leaves one of these remainders
            cells += countUpTo(b, first, gap);
            if (second != first) cells += countUpTo(b, second, gap);
        }
        return cells;
    }

    /** How many of the numbers rest, rest + gap, rest + 2 * gap, ... are at most b. */
    static long countUpTo(long b, long rest, long gap) {
        return b < rest ? 0 : (b - rest) / gap + 1;
    }

    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
```

#### Time complexity

**O(min(n, m)) for each grid**, with a few divisions for each row. That is an enormous gain compared with the walk. But for 1000 grids with a shorter side of up to 10^9 there can be 10^12 rows. At a rough 10^8 simple steps per second this is almost three hours.

#### Space complexity

**O(log(min(n, m)))** for the recursive calls of the gcd, and O(1) otherwise.

#### The bridge to the next approach

> "The rows with the same remainder give the same count, so one could group them. But I see a nicer way. I know the length of the path to the opposite corner: lcm(a, b) steps, so lcm(a, b) + 1 places. The only thing missing is how many cells I count twice. In the 5 × 7 picture that is one cell, (2, 2), at the steps 2 and 10. In the 3 × 4 picture it's (1, 1), at the steps 1 and 5. The sums are 12 and 6, so there is a rule behind it."

### Approach 3: The length of the path minus the crossings (recommended)

#### What I say out loud

> "After lcm(a, b) steps, the ball is in another corner and turns back completely. So the full cycle is twice that, and the way back shows nothing new. On the way there it's in lcm(a, b) + 1 places. Some cells are crossed twice. That happens at exactly the steps that are multiples of g, but not multiples of a or b. With A = a / g and B = b / g, these are (A − 1) times (B − 1) steps. Two of them belong to one cell. So I subtract half of that."

#### Intuition

Here is the way there in the 3 × 4 grid. Each arrow is a step, and each box is a cell.

```mermaid title="3 x 4: six steps, but only six boxes and not seven"
flowchart LR
    A["(0,0) start"] -->|1| B["(1,1)"]
    B -->|2| C["(2,2)"]
    C -->|3| D["(1,3)"]
    D -->|4| E["(0,2)"]
    E -->|5| B
    B -->|6| F["(2,0) corner"]
```

A path with 6 arrows and no repeated box would have 7 boxes. The box (1,1) is entered twice, so there are 7 − 1 = 6. Each crossing costs one cell.

Where are the crossings in a larger grid? This is 5 × 7, with g = 2.

```text
          y=0   y=1   y=2   y=3   y=4   y=5   y=6
x = 0      0     .     .     .     8     .     .
x = 1      .     1     .     9     .     7     .
x = 2      .     .    2,10   .     .     .     6
x = 3      .    11     .     3     .     5     .
x = 4     12     .     .     .     4     .     .

steps that are multiples of 2:   0   2   4   6   8   10   12
                                 C   X   r   c   r   X    C
r = the row is at a wall, c = the column is at a wall, C = a corner
X = a crossing
```

Notice that all odd steps lie on cells with only one number. The even steps are at a wall, or they belong to a crossing. There is no third kind. That is the whole pattern, and it leads to the count.

#### Algorithm

1. a = n − 1, b = m − 1, g = gcd(a, b).
2. `half` = a / g · b. This is the least common multiple, and the number of steps to the other corner.
3. `crossings` = (a / g − 1) · (b / g − 1) / 2.
4. Print 2 · `half` and `half` + 1 − `crossings`.

#### Why it is correct

Let L be the least common multiple of a and b.

**1. The way back shows nothing new.** Row walls are at the multiples of a, column walls at the multiples of b. So the ball is in a corner at step L, and at no earlier step except 0. In a corner both directions flip, and the ball goes back on the same cells. After L more steps it is at the start. So the full round has 2L steps, and all visited cells appear at the steps 0 to L.

**2. Crossings are only possible at multiples of g.** Suppose the ball is in the same cell at the steps s and t, with 0 ≤ s < t ≤ L. The row is the same, so t − s or t + s is a multiple of 2a. The column is the same, so t − s or t + s is a multiple of 2b.

- It can't be t − s for both. Then t − s would be a multiple of 2L, but it is between 1 and L.
- It can't be t + s for both. Then t + s would be a multiple of 2L, but it is larger than 0 and smaller than 2L.
- So one of them belongs to 2a and the other to 2b. Both are multiples of 2g. Their sum is 2t, so t is a multiple of g. Their difference is 2s, so s is one too.

**3. A crossing is never at a wall.** Suppose t is a multiple of a. Then 2t is a multiple of 2a. As t − s and t + s add up to 2t, either both are multiples of 2a or none is. Both are, since one is. Then the one that belongs to 2b is a multiple of 2a as well, and this was ruled out in part 2. The same argument works for b, and for s.

**4. Every other multiple of g is part of exactly one crossing.** Let t be a multiple of g that is not a multiple of a or b. I look for a step s which has the same remainder as t modulo 2a, and the same remainder as −t modulo 2b. These two demands fit together if t and −t differ by a multiple of 2g. They do: the difference is 2t. So there is exactly one such s in a full round of 2L steps. The step 2L − s, on the way back, is in the same cell. One of these two lies on the way there, and it is not t itself. (If it were, t would be a multiple of a or b.) So t has exactly one partner.

**5. Counting.** Write t = g · u, with u between 1 and A · B − 1. This is because L = g · A · B. I remove the multiples of A, there are B − 1. I remove the multiples of B, there are A − 1. No number is in both groups, since A and B have no common divisor. What remains is

```text
(A*B - 1) - (B - 1) - (A - 1)  =  A*B - A - B + 1  =  (A - 1) * (B - 1)
```

These steps come in pairs, one pair for each crossing. So there are (A − 1)(B − 1) / 2 crossings, and the division has no remainder. L + 1 step numbers minus the crossings is the number of cells.

**The size of the numbers.** L is below 10^18, so 2L is below 2 · 10^18, and (A − 1)(B − 1) is below 10^18. All of it fits into a `long`, which holds up to about 9.2 · 10^18.

**The 30-second version to say to the interviewer:**

> "The ball reaches another corner after the least common multiple L of n minus 1 and m minus 1. There it turns around, so the cycle is 2L, and all cells are seen in the first L steps. That's L plus 1 places. If a cell is visited at two steps, their sum and their difference are multiples of 2a and 2b, so both steps are multiples of the gcd. And every multiple of the gcd that isn't at a wall has exactly one partner. There are A minus 1 times B minus 1 of those, so half as many crossings."

#### Dry run

| Grid | a, b | g | A, B | `half` | `crossings` | Output |
|---|---|---|---|---|---|---|
| `3 4` | 2, 3 | 1 | 2, 3 | 6 | 1 · 2 / 2 = 1 | `12 6` |
| `5 7` | 4, 6 | 2 | 2, 3 | 12 | 1 · 2 / 2 = 1 | `24 12` |
| `4 5` | 3, 4 | 1 | 3, 4 | 12 | 2 · 3 / 2 = 3 | `24 10` |
| `42 1337` | 41, 1336 | 1 | 41, 1336 | 54,776 | 40 · 1335 / 2 = 26,700 | `109552 28077` |

For `4 5`, the steps from 1 to 11 without the multiples of 3 and 4 are 1, 2, 5, 7, 10 and 11. The pairs are 1 and 7, 2 and 10, 5 and 11. Take the first pair: the difference is 6 = 2 · 3, and the sum is 8 = 2 · 4. That is what part 2 of the proof says.

#### Java code

```java title="Approach 3: the length of the path minus the crossings (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringBuilder out = new StringBuilder();
        for (int t = Integer.parseInt(in.readLine().trim()); t > 0; t--) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            long n = Long.parseLong(line.nextToken()), m = Long.parseLong(line.nextToken());
            long a = n - 1, b = m - 1, g = gcd(a, b);
            long half = a / g * b;                          // steps to the first other corner
            long crossings = (a / g - 1) * (b / g - 1) / 2; // cells visited twice on the way there
            out.append(2 * half).append(' ').append(half + 1 - crossings).append('\n');
        }
        System.out.print(out);
    }

    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
```

#### Time complexity

**O(log(min(n, m))) for each grid.** Euclid's algorithm needs fewer than 60 rounds for numbers below 10^9, because the larger number is at least halved every two rounds. Everything else is a fixed number of operations. For 1000 grids that is far below one second.

#### Space complexity

**O(log(min(n, m)))** for the recursive calls of the gcd, fewer than 60. The output has at most 1000 short lines.

## 5. Comparison table

n, m = rows and columns, s = number of steps of the full round, up to about 2 · 10^18, c = number of visited cells. All values are for one grid. Only Approach 1 uses hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Move the ball | O(s) | O(s · log c) with the balanced buckets of current Java versions | O(c) |
| 2. Remainder rule for each row | O(min(n, m)) | O(min(n, m)) | O(log(min(n, m))) |
| 3. Path minus crossings | O(log(min(n, m))) | O(log(min(n, m))) | O(log(min(n, m))) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Move the ball | No theory at all | Only for grids up to about 1000 × 1000 | To see the pattern, and to check a formula |
| 2. Remainder rule for each row | Tells for each single cell whether it is visited | 10^9 rows are too many for 1000 grids | If somebody asks about certain rows or cells |
| 3. Path minus crossings | A few operations | The proof has several steps | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Begin with the number of steps, because it is quick to explain and already half of the answer. Then say "path length minus crossings" and draw the 5 × 7 grid.

**Is it optimal?** Yes, for all practical purposes. The only part that is not constant is the gcd.

**When another one is better in practice:** the rule in Approach 2 is useful on its own. It answers "is this cell visited?" in O(1) after one gcd. And Approach 1 is the best way to test the formula. In an interview without a proof, say openly that you found the formula in small examples and would check it with this program.

**Where to stop:** after Approach 3. If the time gets short, a formula with a good reason and three checked examples is better than a half finished proof.

## 7. Interview script: code it and test it

### What I say while coding

> "All numbers are `long`. The number of steps can be about 2 · 10^18."

> "I work with a = n − 1 and b = m − 1 from here on. The gcd is taken of a and b, not of n and m."

> "`half` is the least common multiple. I divide by g before I multiply."

> "For the crossings I multiply first and divide by 2 afterwards. One of the two factors is even, so nothing is lost. If I divided one factor first, it could be the odd one."

> "Then the output: twice `half`, and `half` plus 1 minus the crossings. The plus 1 is the start cell."

### Testing out loud

**A normal case, `3 4`:** a = 2, b = 3, g = 1. `half` = 6, crossings = 1 · 2 / 2 = 1. It prints `12 6`. That matches my drawing. Correct.

**The smallest grid, `2 2`:** a = b = g = 1, `half` = 1, crossings = 0. It prints `2 2`: one step there, one step back, two cells. Correct.

**A square grid, `1000 1000`:** g = 999, `half` = 999, no crossings. It prints `1998 1000`. The ball moves along the diagonal, which has 1000 cells. Correct.

**Two rows, `2 1000000000`:** a = 1, so A − 1 = 0 and there are no crossings. It prints `1999999998 1000000000`, one cell for each column. Correct.

**One side fits into the other, `3 5`:** a = 2, b = 4, g = 2, so A = 1. No crossings. It prints `8 5`: a zigzag from the left side to the right side. Correct.

**A common divisor, `5 7`:** g = 2, `half` = 12, one crossing. It prints `24 12`. And `7 5` prints the same. Correct.

**The largest numbers, `1000000000 999999999`:** g = 1, `half` = 999,999,997,000,000,002. It prints `1999999994000000004 499999999500000000`. The second number is exactly half of all cells, n · m / 2, as in a chessboard pattern. Correct.

**Official tests:** the site stores 5 of the CSES tests. Approach 3 passes all of them, and so does Approach 2. But for the two tests with sides of several hundred million, Approach 2 took more than a second on my laptop for one single grid. Approach 1 passes the three tests with small grids, the third one far too slowly. For the other two it ran out of memory, even with 3 GB. In addition, my own tests compare the formula with a moving ball for all grids up to 40 × 40.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify and draw | 6 min | The 3 × 4 grid, the corner, the way back |
| Number of steps | 5 min | Two periods, least common multiple |
| Cells: slow way | 4 min | Set of cells, how large the numbers get |
| Cells: the pattern | 13 min | Crossings in 5 × 7, multiples of g, pairs |
| Code | 4 min | Four lines and a gcd |
| Test | 4 min | `2 2`, a square, `5 7`, the largest numbers |
| Challenges and follow-ups | 7 min | Parts of the proof |
| Reserve | 2 min | |

**Where the time should go:** into the drawing of 5 × 7 with step numbers. Mark the multiples of 2 there. The rule can be read from the picture.

**If you get stuck:**

1. Write down the number of steps first. It is right and it is worth something.
2. Make a small table for the crossings: the grids 3 × 4, 4 × 5, 5 × 6 have 1, 3 and 6. In each case it is (a − 1)(b − 1) / 2.
3. Then try a grid where a and b have a common divisor, such as 5 × 7. It has as many crossings as 3 × 4, because it is the same picture, stretched by the factor 2.

## 9. Interviewer challenges

### About the path

#### Is the corner halfway always reached? Couldn't the ball return without it?

**What they are testing:** whether you can argue with the two periods.

**How to reason:** at which steps is the ball in any corner? At which steps is it at the start?

**What I say:** "It's in some corner exactly at the common multiples of a and b, so at L, 2L, 3L and so on. It's at the start exactly at the common multiples of 2a and 2b, so at 2L, 4L and so on. So at step L it's always in a corner, and this corner is never the start. There's no second case."

**Nuance:** which corner it is depends on L / a and L / b. If L / a is odd, the ball is in the last row, and if L / b is odd, in the last column. They can't both be even, since then L / 2 would be a common multiple too.

#### Why can't a cell be visited three times on the way there?

**What they are testing:** whether your subtraction is right: each crossing must cost exactly one cell.

**How to reason:** how many partners does a step have?

**What I say:** "Every step on a crossing has exactly one partner on the way there. If a cell had three step numbers, each of them would have two partners. In terms of the picture: a cell inside the grid lies on two diagonals, and the ball uses each of them once on the way there."

**Nuance:** on the full round, such a cell has four step numbers, two on the way there and two on the way back. In my 3 × 4 example, (2,2) has the steps 1, 5, 7 and 11.

### About the formula

#### Can you check the number of cells in a different way?

**What they are testing:** whether you can support a formula with an independent argument.

**How to reason:** draw lines at the distance g through the grid. What does the ball do in the squares between them?

**What I say:** "The lines at the rows 0, g, 2g, … and the same for the columns make A times B squares. In g steps, the ball crosses one square on a diagonal. It makes L / g = A times B such crossings of squares, one for each square. Inside a square, a diagonal has g − 1 cells. The other cells are the corners of the squares, and the ball visits half of those, (A + 1)(B + 1) / 2. For 5 × 7 that's 6 · 1 + 3 · 4 / 2 = 12. It's the same number."

**Nuance:** the two formulas are equal in general, and my tests use this second one for the large grids. For g = 1 the squares have no inner cells, and (A + 1)(B + 1) / 2 is n · m / 2: the chessboard.

#### Why is (A − 1)(B − 1) always even?

**What they are testing:** whether the whole-number division is safe.

**How to reason:** what would it mean if both factors were odd?

**What I say:** "Then A and B would both be even. But A and B are a and b divided by their greatest common divisor, so they have no common divisor left. They can't both be divisible by 2. So at least one of A − 1 and B − 1 is even."

**Nuance:** the pairs in the proof show the same thing. The steps on crossings come in pairs, so their number must be even.

## 10. Follow-up questions the interviewer might ask

**"Is a certain cell (r, c) visited?"**
Use the rule of Approach 2: with x = r − 1 and y = c − 1, check whether x − y or x + y is a multiple of 2g. O(log(min(n, m))) time for the gcd, then O(1) for each cell.

**"At which step is this cell visited for the first time?"**
Now the step number itself is needed. It has the remainder x or −x modulo 2a, and y or −y modulo 2b. For each of the combinations that fit, find the smallest common number with the extended version of Euclid's algorithm (the Chinese remainder theorem), and take the smallest result. O(log(min(n, m))) time and space.

**"Where is the ball after k steps?"**
That is [[cses-bouncing-ball-steps|Bouncing Ball Steps]]. Reduce k modulo 2a for the row and modulo 2b for the column. O(1) for the place.

**"How often does the ball change its direction in one full round?"**
Up to step 2L there are 2L / a contacts with row walls and 2L / b with column walls. Two of the steps are corners, L and 2L, and they are in both groups. So 2B + 2A − 2 changes, with the one at the return to the start included. O(log(min(n, m))) time.

**"The ball begins in another cell."**
The row and the column still have the periods 2a and 2b. The ball may never reach a corner. Then there is no way back over the same cells, and the full round of 2L steps can visit more cells. The remainder rule still works, with a shifted difference and a shifted sum. Counting row by row gives O(min(n, m)) time. For a formula, one has to distinguish whether a corner is on the path.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the crossings.** Then `3 4` gives `12 7` instead of `12 6` (verified).
- **Taking half of all cells.** The rule n · m / 2 is right for `3 4`, and also for the largest example above. It works only if g = 1. For `5 7` it gives 17 instead of 12 (verified).
- **Counting the crossings with a and b instead of A and B.** For `3 4` there is no difference, because g = 1. For `5 7` it gives `24 6` instead of `24 12` (verified).
- **Trusting a formula that was tested only without a common divisor.** The two mistakes before this one are invisible for g = 1.

### Implementation mistakes

> [!MISTAKE] The gcd of n and m
> The distances are n − 1 and m − 1. With `gcd(n, m)` the result for `3 4` is still right, since both gcds are 1. For `3 5` the program prints `16 8` instead of `8 5` (verified).

- **a · b instead of the least common multiple.** For `5 7`, the program prints 48 steps instead of 24 (verified).
- **`int` for the products.** For `1000000000 999999999` two negative numbers are printed (verified).
- **Counting a row twice in Approach 2.** If the two remainders are equal, they describe the same columns. Without the check, `3 4` gives 12 cells instead of 6 (verified).
- **Collecting the cells for large grids.** With a set of `Long` objects, the memory is used up long before the time limit matters.

## 12. Pattern recognition

**The pattern:** two periods that run at the same time. They meet at the least common multiple, and the greatest common divisor decides which combinations are possible. Then count a whole and subtract what was counted twice.

**Signals in the problem statement:**

- "After how many steps is it back at the start", with two independent directions.
- Sides up to 10^9 and only a few numbers as input: a formula is expected.
- Something is counted "without repetition" along a path whose length is known.
- Small cases are easy to simulate, so a guess can be checked.

**Related problems in this list:**

- [[cses-bouncing-ball-steps|Bouncing Ball Steps]]: the same ball after exactly k steps. Solve it first.
- [[cses-planets-cycles|Planets Cycles]]: how many steps until a walk repeats, for any arrows instead of a formula.
- [[nc-greatest-common-divisor-of-strings|Greatest Common Divisor of Strings]]: two lengths that share a common pattern.
- [[cses-two-knights|Two Knights]]: count everything, then subtract the cases that do not fit.

**Takeaway:** if a path is easy to measure but its cells repeat, count the steps and subtract the crossings.

## 13. 60-second revision card

**Key insight:** the ball turns around in a corner after L = lcm(n − 1, m − 1) steps. The cycle is 2L, and the cells are L + 1 minus the crossings.

**Invariant:** two different steps on the way to the corner are in the same cell only if both are multiples of g and neither is at a wall. Each of these steps has exactly one partner.

**Complexity:** O(log(min(n, m))) for each grid, because of the gcd.

**Code skeleton:**

```java title="Bouncing Ball Cycle, compact"
import java.io.*;
import java.util.StringTokenizer;

public class Main {
    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringBuilder out = new StringBuilder();
        for (int t = Integer.parseInt(in.readLine().trim()); t > 0; t--) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            long a = Long.parseLong(line.nextToken()) - 1, b = Long.parseLong(line.nextToken()) - 1;
            long g = gcd(a, b), half = a / g * b;
            out.append(2 * half + " " + (half + 1 - (a / g - 1) * (b / g - 1) / 2) + "\n");
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- n − 1 and m − 1, also inside the gcd.
- Divide by g before counting the crossings.
- Do not forget the start cell: L + 1.
- `long` for all products.

**What to say in one breath:** "With a and b as the sides minus 1, the ball is in another corner after lcm(a, b) steps and goes back the same way. So the cycle is twice that. On the way there it's in lcm + 1 places. Cells are crossed twice exactly at multiples of the gcd that aren't at a wall. That makes (a/g − 1) times (b/g − 1) over 2 crossings, and I subtract them."
