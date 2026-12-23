---
problemId: cses-bouncing-ball-steps
title: Bouncing Ball Steps
source: cses
sourceUrl: https://cses.fi/problemset/task/3215
difficulty: medium
patterns: [additional, math, simulation, periodicity, inclusion-exclusion]
relatedLessons: [a14-deriving-optimization, a4-cycle-detection, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A ball lies in the top-left cell of a grid with n rows and m columns. It begins to move diagonally, down and to the right. In every step it moves one cell. When it reaches the border of the grid, it is turned back, like a ball that hits a wall. You are given a number of steps k. Print the row and the column of the ball after k steps, and how many times it has changed its direction. There are up to 1000 independent questions.

**Example 1** (part of the CSES example)

- Input: `3 4 4`, so 3 rows, 4 columns, 4 steps
- Output: `1 3 3`
- Why: the ball visits (1,1), (2,2), (3,3), (2,4), (1,3). It has touched the bottom, the right side and the top. These are 3 changes of direction.

**Example 2** (an extra example)

- Input: `3 4 6`
- Output: `3 1 4`
- Why: after (1,3) it goes on to (2,2) and (3,1). The last cell is a corner. The ball turns back completely there, but this is **one** change of direction. So the count goes from 3 to 4, not to 5.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000, where t is the number of questions.
- 2 ≤ n, m ≤ 10^9.
- 0 ≤ k ≤ 10^18.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You do not need any special knowledge, only a sheet of squared paper and some patience.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw a grid with 3 rows and 4 columns. Move the ball 12 steps. Write down the row, the column and the number of changes after each step.
3. Look at your list of rows alone. Then look at your list of columns alone. What do you see?
4. Write the program that moves the ball step by step. For which k is it too slow?
5. Find a way to answer the question for k = 10^18.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Cover the column numbers in your list with your hand. Can you continue the list of rows without knowing the columns?

> [!HINT] Hint 2: the kind of tool you need
> The row only goes up and down between 1 and n. After 2 · (n − 1) steps it is where it began, moving in the same direction. So a remainder tells you the row. The column works the same way with its own length. For the changes, ask at which step numbers the ball touches a horizontal wall.

> [!HINT] Hint 3: almost the whole plan
> The ball touches the top or the bottom at every multiple of n − 1, and the left or the right side at every multiple of m − 1. Count both kinds of multiples up to k. If the ball is in a corner, you have counted one change twice. That happens at the common multiples of n − 1 and m − 1. Subtract the number of those once. For the row, take t = k modulo 2 · (n − 1), and decide if the ball is on its way down or on its way back.

**Check yourself before revealing the walkthrough**

- [ ] `3 4 0` gives 1 1 0: lying in the corner at the beginning is no change
- [ ] `3 4 6` gives 3 1 4, not 3 1 5
- [ ] `42 1337 123456789` gives 34 300 3101295
- [ ] n = m = 2 with k = 10^18 gives 1 1 1000000000000000000
- [ ] I know why no intermediate result is too large for a `long`

## 3. Interview script: understand the problem (≈5 min)

**Me:** The ball moves diagonally, one cell per step. Let me check what "hits the border" means. Is it when the ball enters a border cell, or when it would leave the grid?

**Interviewer:** Look at the example with 3 rows and 4 columns. After 2 steps, the answer is `3 3 1`.

**Me:** After 2 steps the ball is in row 3, the last row, and one change is already counted. So the direction changes at the moment when the ball enters a border cell. It doesn't wait there, and it doesn't stay in the same row for two steps.

**Interviewer:** Right. And the start?

**Me:** After 0 steps the count is 0. The start is a corner, but the ball hasn't hit anything. Let me draw the first steps.

```text
step numbers in the cells, 3 rows and 4 columns

          col 1   col 2   col 3   col 4
row 1       0       .       4       .
row 2       .      1, 5     .       3
row 3       6       .       2       .
```

**Me:** Touching a wall at step 2, step 3, step 4 and step 6. Step 6 is a corner. There, both the row direction and the column direction flip. Do I count one change or two?

**Interviewer:** What does "changes its direction" suggest?

**Me:** The ball has one direction, for example "down and left". At the corner it changes once, to "up and right". So I count 1. The answer for k = 6 is 3, 1, 4. I'd like to test this against an official example, because the small sample has no corner in it.

**Interviewer:** The large sample line does: 42 rows, 1337 columns, 123456789 steps. The expected count is 3101295.

**Me:** Good, I'll check it. That number also tells me how large the inputs get. With k up to 10^18, I can't move the ball step by step.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ k ≤ 10^18 | No loop over the steps. k needs `long`. |
| 2 ≤ n, m ≤ 10^9 | No loop over the rows either, for 1000 questions. The grid itself can never be stored: up to 10^18 cells. |
| n, m ≥ 2 | n − 1 and m − 1 are at least 1, so I may divide by them. The ball always has room to move. |
| 1 ≤ t ≤ 1000 | Each question needs a handful of operations. |
| Time limit 1 s | Easy for a formula, hopeless for a simulation. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The direction changes when a border cell is entered | The ball is in row n at step n − 1 and in row n − 1 at step n. A wall cell is not visited twice in a row. |
| The start does not count as a change | I count step numbers from 1 to k, not from 0. |
| A corner is one change | I must not add up the changes of rows and columns without a correction. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| "Location" means row first, then column | The example `3 4 3` gives `2 4`: 4 can only be a column. |
| The questions are independent | Each line begins again in the top-left corner. |

### Edge cases I will keep in mind

- No step at all: k = 0.
- The smallest grid, 2 × 2: every step ends in a corner.
- The ball is in a corner after k steps: `3 4 6`.
- A square grid: the ball only moves on the diagonal, and every wall contact is a corner.
- Two rows, many columns, k = 10^18: a wall contact in every step.
- The largest common multiple: n = 10^9, m = 999,999,999.

## 4. Think out loud: from first idea to best solution

> "I can move the ball step by step, but not 10^18 times. Between two walls nothing interesting happens, so I can jump from wall to wall. That helps in large grids, but with 2 rows there's a wall in every step. So I have to stop following the ball at all. The row doesn't care about the column. Each of them runs back and forth in a fixed rhythm. That gives a formula. Only the corners connect the two, and I handle them when I count."

### Approach 1: Move the ball step by step (too slow)

#### What I say out loud

> "I store the row, the column, and for each of them a direction of plus 1 or minus 1. In each step I add the directions. If the new row is 1 or n, I flip the row direction. The same for the column. If one of them flipped, or both, I count one change."

#### Intuition

This is the problem as it is written. There are only four directions, and each wall flips one part of the direction.

```text
direction (row, column)        bottom wall flips the row part:

 (-1,-1)  up left              (+1,+1)  down right
 (-1,+1)  up right      ==>    (-1,+1)  up right
 (+1,-1)  down left
 (+1,+1)  down right           a corner flips both parts:
                               (+1,-1)  ==>  (-1,+1)
```

Notice the last line: in a corner both parts flip, and the ball goes back the way it came. It is still one event.

#### Algorithm

1. Begin with row 1, column 1, both directions +1, and 0 changes.
2. Repeat k times: add the directions to row and column.
3. If the row is 1 or n, flip the row direction. If the column is 1 or m, flip the column direction.
4. If at least one of them flipped, add 1 to the changes.

#### Why it is correct

It follows the rules of the statement directly. The check comes after the move, so the start in the corner is not counted. And a flip at a border cell always points back into the grid: at row n the direction was +1 and becomes −1, and at row 1 it was −1 and becomes +1. Since n ≥ 2, the ball never leaves the grid.

#### Dry run

`3 4 7`.

| Step | Cell | Wall | Direction after | Changes |
|---|---|---|---|---|
| start | (1,1) | | (+1, +1) | 0 |
| 1 | (2,2) | | (+1, +1) | 0 |
| 2 | (3,3) | bottom | (−1, +1) | 1 |
| 3 | (2,4) | right | (−1, −1) | 2 |
| 4 | (1,3) | top | (+1, −1) | 3 |
| 5 | (2,2) | | (+1, −1) | 3 |
| 6 | (3,1) | bottom and left | (−1, +1) | 4 |
| 7 | (2,2) | | (−1, +1) | 4 |

It prints `2 2 4`.

#### Java code

```java title="Approach 1: move the ball step by step (only for small k)"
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
            long k = Long.parseLong(line.nextToken());
            out.append(simulate(n, m, k)).append('\n');
        }
        System.out.print(out);
    }

    /** Moves the ball k times, one cell per round. */
    static String simulate(long n, long m, long k) {
        long row = 1, col = 1, down = 1, right = 1, changes = 0;
        for (long step = 1; step <= k; step++) {
            row += down;
            col += right;
            boolean rowWall = row == 1 || row == n, colWall = col == 1 || col == m;
            if (rowWall) down = -down;
            if (colWall) right = -right;
            if (rowWall || colWall) changes++;              // a corner is one change, not two
        }
        return row + " " + col + " " + changes;
    }
}
```

#### Time complexity

**O(k) for each question.** For k = 10^18, at a rough 10^8 simple steps per second, one question takes 10^10 seconds. That is more than 300 years.

#### Space complexity

**O(1)** besides the output. The grid is never stored.

#### The bridge to the next approach

> "Most steps do nothing except add 1 or subtract 1. In a grid with 10^9 rows, the ball flies straight for almost 10^9 steps. I know how far the next wall is. So I can make all steps up to the next wall at once."

### Approach 2: Jump from wall to wall (too slow for narrow grids)

#### What I say out loud

> "I compute the distance to the next horizontal wall and to the next vertical wall. The ball reaches the closer one first. I move it that many steps in one go, or fewer if k is used up. Then I flip what has to be flipped."

#### Intuition

```text
4 rows, 8 columns; the numbers are steps, * is a wall contact

row 1    0     .     .     .     .     .     6*    .
row 2    .     1     .     .     .     5     .     7*
row 3    .     .     2     .     4     .     .     .
row 4    .     .     .     3*    .     .     .     .

rounds of the loop:   0 -> 3   3 -> 6   6 -> 7
```

Notice that 3 rounds replace 7 steps. In a large grid, one round can replace a billion steps.

If the ball moves down from row r, the bottom is n − r steps away. If it moves up, the top is r − 1 steps away. The column works the same way.

#### Algorithm

1. While steps are left: compute `toRowWall` and `toColWall`.
2. Take the smallest of these two and the remaining steps. Move the ball by this many cells.
3. If the move reached a horizontal wall, flip the row direction. If it reached a vertical wall, flip the column direction. If at least one, add 1 to the changes.

#### Why it is correct

During a move the ball touches no wall before the last cell, because the move is not longer than the distance to the closer wall. So nothing is skipped, and the result is the same as for single steps.

**The loop makes progress.** After a flip, the ball looks away from the wall it touches, and the opposite wall is at least n − 1 ≥ 1 steps away. So a move is never 0 steps long.

If both distances are equal, the ball arrives in a corner, and both directions flip in the same round. The count goes up by one.

#### Dry run

`3 4 7` again.

| Round | To row wall | To column wall | Move | Cell after | Steps left | Changes |
|---|---|---|---|---|---|---|
| 1 | 2 | 3 | 2 | (3,3) | 5 | 1 |
| 2 | 2 | 1 | 1 | (2,4) | 4 | 2 |
| 3 | 1 | 3 | 1 | (1,3) | 3 | 3 |
| 4 | 2 | 2 | 2 | (3,1), a corner | 1 | 4 |
| 5 | 2 | 3 | 1 | (2,2), no wall | 0 | 4 |

It prints `2 2 4`, after 5 rounds instead of 7.

#### Java code

```java title="Approach 2: jump from wall to wall (only for small numbers of wall contacts)"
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
            long k = Long.parseLong(line.nextToken());
            out.append(bounce(n, m, k)).append('\n');
        }
        System.out.print(out);
    }

    /** Moves the ball in one go to the next wall, as long as there are steps left. */
    static String bounce(long n, long m, long k) {
        long row = 1, col = 1, down = 1, right = 1, changes = 0;
        while (k > 0) {
            long toRowWall = down == 1 ? n - row : row - 1;
            long toColWall = right == 1 ? m - col : col - 1;
            long steps = Math.min(k, Math.min(toRowWall, toColWall));
            row += steps * down;
            col += steps * right;
            k -= steps;
            if (steps == toRowWall) down = -down;
            if (steps == toColWall) right = -right;
            if (steps == toRowWall || steps == toColWall) changes++;
        }
        return row + " " + col + " " + changes;
    }
}
```

#### Time complexity

**O(k / (n − 1) + k / (m − 1) + 1) for each question**, because each round except the last ends at a wall. For the last line of the CSES example, that is about 3.1 million rounds instead of 123 million steps.

If n and m are both near 10^9, there can still be about 2 · 10^9 rounds. And with n = 2 there is a wall in every step. Then nothing is gained, and k = 10^18 is out of reach.

#### Space complexity

**O(1)** besides the output.

#### The bridge to the next approach

> "The number of wall contacts can be 10^18, and it is part of the answer. So I can't go through the contacts one by one. I have to calculate their number. When does the ball touch a horizontal wall? In the dry run that was at the steps 2, 4 and 6. A vertical wall: 3 and 6. These are the multiples of 2 and of 3, so of n − 1 and m − 1. The row has a fixed rhythm, and the column has its own."

### Approach 3: Two rhythms and a formula (recommended)

#### What I say out loud

> "I look at the row alone. It goes from 1 to n and back, and one such trip takes 2 times n minus 1 steps. So only the remainder of k matters for the row. The same for the column. The ball touches a horizontal wall at each multiple of n minus 1, and a vertical wall at each multiple of m minus 1. I count both. The corners are the common multiples, and I've counted them twice, so I subtract them once."

#### Intuition

**The row and the column do not know each other.** Here are both lists for 3 rows and 4 columns.

```text
step      0  1  2  3  4  5  6  7  8  9 10 11 12
row       1  2 [3] 2 [1] 2 [3] 2 [1] 2 [3] 2 [1]     wall every 2 steps
column    1  2  3 [4] 3  2 [1] 2  3 [4] 3  2 [1]     wall every 3 steps

contact         r  c  r     rc    r  c  r     rc
changes   0  0  1  2  3  3  4  4  5  6  7  7  8
```

Notice the steps 6 and 12. There, both lists have a bracket, but the last line goes up by 1 only.

The column list repeats after 6 steps. As a picture, the column and its direction move around a ring.

```mermaid title="Column and direction for m = 4: a ring with 6 states"
flowchart LR
    A["col 1, going right"] --> B["col 2, going right"] --> C["col 3, going right"]
    C --> D["col 4, going left"] --> E["col 3, going left"] --> F["col 2, going left"]
    F --> A
```

A ring with 6 states means: after 6, 12, 18, … steps I am back at the beginning. So I can throw away all full rounds and look only at the remainder. The length of the ring is 2 · (m − 1), not 2 · m, because the columns 1 and m appear only once.

**The place from the remainder.** Write a = n − 1 for the number of steps from wall to wall. Let t be the remainder of k modulo 2a.

- For t ≤ a the ball is on the way down. It has moved t cells away from row 1. The row is t + 1.
- For t > a it is on the way back. It has reached row a + 1 and has moved t − a cells back. The row is a + 1 − (t − a) = 2a − t + 1.

**The number of changes.** The row wall is touched at the steps a, 2a, 3a, …. Up to k, these are k / a contacts, rounded down. In the same way, there are k / b contacts of the column, with b = m − 1. A step that is a multiple of both a and b is a corner. The smallest such step is the **least common multiple** of a and b, written lcm(a, b), and all others are multiples of it. So there are k / lcm(a, b) corners.

Adding two groups and subtracting what is in both is called **inclusion-exclusion**.

```text
k = 7,  a = 2,  b = 3

row walls       2     4     6          7 / 2 = 3
column walls       3        6          7 / 3 = 2
in both                     6          7 / 6 = 1
                                       3 + 2 - 1 = 4 changes
```

**How to get the least common multiple.** Let gcd(a, b) be the greatest common divisor, the largest number that divides both. Then lcm(a, b) = a · b / gcd(a, b). Euclid's algorithm finds the gcd: replace the pair (a, b) by (b, a mod b) until the second number is 0. [[nc-insert-greatest-common-divisors-in-linked-list|Insert Greatest Common Divisors in Linked List]] uses it too.

#### Algorithm

1. For each question set a = n − 1 and b = m − 1.
2. The row is `place(k, a)` and the column is `place(k, b)`, with the two cases above.
3. The number of changes is k / a + k / b − k / lcm(a, b), with whole-number divisions.

#### Why it is correct

**Row and column are independent.** In every step the row changes by its own direction. This direction flips only when the row is 1 or n. The column never plays a part. So I may work out both on their own.

**The row.** The first a steps lead from row 1 to row n. The direction flips, and a more steps lead back to row 1. The direction flips again, and the ball is as at the beginning: row 1, moving down. So everything repeats after 2a steps, and k and k modulo 2a give the same row.

**The contacts.** Within one trip, the row is 1 or n exactly at the steps 0, a and 2a. So row walls are touched exactly at the multiples of a. Step 0 is not a contact, and the division k / a counts the multiples from a to k, without 0.

**The corners.** A step at which only the row or only the column touches a wall is counted once. A step at which both do is counted twice in the sum and subtracted once. So each contact is counted exactly once.

**The size of the numbers.** a and b are below 10^9, so a · b is below 10^18. The sum k / a + k / b is at most 2 · 10^18. A `long` holds up to about 9.2 · 10^18. So nothing overflows.

**The 25-second version to say to the interviewer:**

> "Row and column move independently. The row repeats every 2 times n minus 1 steps, so I take k modulo that. If the remainder is at most n minus 1, the ball is on the way down, otherwise it's on the way back. Row walls are touched at the multiples of n minus 1, column walls at the multiples of m minus 1. A corner is in both groups but is only one change. So I subtract the multiples of the least common multiple."

#### Dry run

`3 4 7`, so a = 2, b = 3, k = 7.

| Value | Calculation | Result | Meaning |
|---|---|---|---|
| lcm | 2 / 1 · 3 | 6 | a corner every 6 steps |
| t for the row | 7 mod 4 | 3 | 3 > 2: on the way back |
| row | 2 · 2 − 3 + 1 | 2 | |
| t for the column | 7 mod 6 | 1 | 1 ≤ 3: on the way to the right |
| column | 1 + 1 | 2 | |
| changes | 3 + 2 − 1 | 4 | steps 2, 4, 6 and 3, 6; step 6 is in both |

It prints `2 2 4`. And the large line of the CSES example, `42 1337 123456789`, has a = 41 and b = 1336.

| Value | Calculation | Result |
|---|---|---|
| lcm | 41 · 1336 | 54,776 |
| t for the row | 123456789 mod 82 | 49, so the row is 82 − 49 + 1 = 34 |
| t for the column | 123456789 mod 2672 | 2373, so the column is 2672 − 2373 + 1 = 300 |
| changes | 3,011,141 + 92,407 − 2,253 | 3,101,295 |

It prints `34 300 3101295`. This confirms that a corner counts once. Without the subtraction, the count would be 2,253 too large.

#### Java code

```java title="Approach 3: two rhythms and a formula (recommended)"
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
            long k = Long.parseLong(line.nextToken());
            long a = n - 1, b = m - 1;                      // steps from wall to wall
            long both = a / gcd(a, b) * b;                  // steps from corner to corner
            long changes = k / a + k / b - k / both;
            out.append(place(k, a)).append(' ').append(place(k, b)).append(' ').append(changes).append('\n');
        }
        System.out.print(out);
    }

    /** The row (or column) after k steps between the walls 1 and a + 1. */
    static long place(long k, long a) {
        long t = k % (2 * a);                               // whole trips there and back change nothing
        return t <= a ? t + 1 : 2 * a - t + 1;
    }

    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
```

#### Time complexity

**O(log(min(n, m))) for each question.** Everything except the gcd is a fixed number of operations. In Euclid's algorithm, the larger number is at least halved every two rounds. For numbers below 10^9 this means fewer than 60 rounds. For 1000 questions it is at most 60,000 rounds, far below one second.

#### Space complexity

**O(log(min(n, m)))** for the recursive calls of the gcd, so fewer than 60 calls. As a loop it would be O(1). The output with up to 1000 short lines comes on top.

## 5. Comparison table

n, m = rows and columns, k = number of steps. All times are for one question. No approach depends on chance, but Approach 2 depends strongly on the shape of the grid.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Step by step | O(k) | O(k) | O(1) |
| 2. Wall to wall | O(k / (n − 1) + k / (m − 1) + 1) | O(k), if n = 2 or m = 2 | O(1) |
| 3. Two rhythms and a formula | O(log(min(n, m))) | O(log(min(n, m))) | O(log(min(n, m))) for the gcd calls |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Step by step | Follows the statement word by word | Hopeless for large k | To find the pattern, and as a reference for tests |
| 2. Wall to wall | Gives every wall contact in order | Up to 10^18 rounds in a narrow grid | If the list of contacts is needed, for example to draw the path |
| 3. Two rhythms and a formula | A few operations for any input | Needs the right treatment of corners | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say in one sentence how the simulation works, because your formula must agree with it. Then draw the two lists for a 3 × 4 grid, and read the formula from them.

**Is it optimal?** For this problem, yes in practice. The only part that is not constant is the gcd, with fewer than 60 rounds. Reading the input takes longer.

**When another one is better in practice:** if somebody wants to see the path, for example in a game, Approach 2 produces the turning points one after the other.

**Where to stop:** after Approach 3. Spend the remaining time on the test with the corner and on the size of the numbers.

## 7. Interview script: code it and test it

### What I say while coding

> "All values are `long`. k needs it, and with `long` for n and m the product in the least common multiple can't overflow by accident."

> "I call the distances a and b. They are n − 1 and m − 1. I want this −1 in one place only."

> "The row and the column use the same function `place`. I write it once and test it once."

> "In `place`, both cases give a + 1 for t = a, so it doesn't matter whether I write `<=` or `<` there."

> "For the least common multiple, I divide first and multiply afterwards. Here it isn't needed, since a times b fits. But it's a good habit."

> "The changes: multiples of a, plus multiples of b, minus common multiples."

### Testing out loud

**A normal case, `3 4 4`:** a = 2, b = 3. Row: 4 mod 4 = 0, so row 1. Column: 4 mod 6 = 4, on the way back, 6 − 4 + 1 = 3. Changes: 2 + 1 − 0 = 3. It prints `1 3 3`. Correct.

**No step, `3 4 0`:** both remainders are 0, and all three divisions give 0. It prints `1 1 0`. Correct.

**In a corner, `3 4 6`:** row: 6 mod 4 = 2, so row 3. Column: 6 mod 6 = 0, so column 1. Changes: 3 + 2 − 1 = 4. It prints `3 1 4`. That is Example 2. Correct.

**The smallest grid, `2 2 1`:** a = b = 1. Row and column are 2. Changes: 1 + 1 − 1 = 1. It prints `2 2 1`. With k = 10^18, the remainder is 0, and the count is 10^18 + 10^18 − 10^18. It prints `1 1 1000000000000000000`. Correct.

**A square grid, `1000000000 1000000000 999999999`:** the ball has crossed the whole diagonal. It prints `1000000000 1000000000 1`. Correct.

**Two rows, `2 1000000000 1000000000000000000`:** the row flips in every step. All column contacts are corners, since every number is a multiple of 1. It prints `1 999999999 1000000000000000000`. Correct.

**The largest common multiple, `1000000000 999999999 1000000000000000000`:** the lcm is 999,999,997,000,000,002, still below 10^18. So there is exactly one corner. The changes are 1,000,000,001 + 1,000,000,002 − 1 = 2,000,000,002. It prints `999999999 5 2000000002`. Correct.

**Official tests:** the site stores 2 of the CSES tests with 1000 questions each and k up to 10^6. All three programs pass both. The tests for larger k are my own: random questions up to the limits, compared with exact arithmetic of any size, and all grids up to 12 × 12 compared step by step.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | When a change counts, the start, the corner |
| Simulation | 5 min | Directions +1 and −1, and why it is too slow |
| The two lists | 8 min | Row and column apart, length 2(n − 1) |
| Counting changes | 7 min | Multiples, corners, lcm |
| Code | 6 min | `place`, `gcd`, one line for the changes |
| Test | 5 min | k = 0, a corner, 2 × 2, the largest numbers |
| Challenges and follow-ups | 7 min | Overflow, period, other start cells |
| Reserve | 2 min | |

**Where the time should go:** into the two lists for the small grid. The period, the case distinction and the corner can all be seen there.

**If you get stuck:**

1. Move the ball by hand for 12 steps and write one line for the row and one for the column. Don't think about both at once.
2. If you are not sure about n or n − 1, use n = 3: the list 1 2 3 2 | 1 2 3 2 repeats after 4 steps, and 4 = 2 · (3 − 1).
3. If your count is too large by a small amount, look at the corners.

## 9. Interviewer challenges

### About the rhythm

#### Why is the period 2(n − 1) and not 2n?

**What they are testing:** whether you count steps or cells.

**How to reason:** how many steps are there from row 1 to row n? Is a wall cell visited twice in a row?

**What I say:** "From row 1 to row n there are n − 1 steps, and n − 1 steps back. The direction changes when the ball enters the wall cell, so it leaves this cell with the next step. In the list 1 2 3 2, the rows 1 and 3 appear once. With a period of 2n, the ball would stay at each wall for two steps. For `3 4 3` I'd then get row 3 and not row 2."

**Nuance:** other tasks have the other rule. If a ball is reflected at the edge **between** the last cell and the outside, it stays in the last cell for two steps, and the period is 2n. That is why I asked about this at the start.

#### After how many steps is the ball back at the start and moves as at the beginning?

**What they are testing:** whether you can combine the two rhythms.

**How to reason:** the row is back after multiples of 2(n − 1), the column after multiples of 2(m − 1). When does both happen?

**What I say:** "At the least common multiple of 2(n − 1) and 2(m − 1). For 3 × 4 that's the least common multiple of 4 and 6, so 12. My list confirms it. I don't use this number in the program, because it can be about 2 · 10^18, which is larger than k. Reducing row and column on their own is much stronger."

**Nuance:** this is the first half of [[cses-bouncing-ball-cycle|Bouncing Ball Cycle]]. The second half asks how many different cells the ball has visited by then.

### About counting

#### Prove that you don't miss or double count any change.

**What they are testing:** whether you can use inclusion-exclusion with a clear meaning.

**How to reason:** take one step number between 1 and k. In which of the three terms is it counted?

**What I say:** "There are four kinds of steps. No wall: it's in no group and adds 0. Only a row wall: it's a multiple of a but not of b, and adds 1. Only a column wall: the same with b. A corner: it's a multiple of both, so it adds 1 + 1 − 1 = 1. A number is a multiple of both exactly if it is a multiple of the least common multiple. So the formula counts each contact once."

**Nuance:** if the task counted a corner as two changes, the formula would be k / a + k / b. The large sample line decides between the two: 3,101,295 against 3,103,548.

#### Where could an overflow happen in your program?

**What they are testing:** whether you check the size of products.

**How to reason:** go through all operations and use the largest inputs.

**What I say:** "The product for the least common multiple is the largest one. a and b are at most 999,999,999, so it stays below 10^18. The sum of the two counts is at most 2 · 10^18, for n = m = 2. Both are below 9.2 · 10^18, the limit of `long`. With `int` for the product it would go wrong: for `1000000000 999999999 1000000000000000000` I got 7,217,808,931 changes instead of 2,000,000,002."

**Nuance:** if n and m could be up to 10^18, the least common multiple would no longer fit. Then I'd check first whether b / gcd is larger than k / a. In this case there is no corner up to step k, and the third term is 0.

## 10. Follow-up questions the interviewer might ask

**"The ball begins in any cell and with any diagonal direction."**
Give the row a head start. On the way down, row r belongs to the step number r − 1. On the way up, it belongs to 2a − (r − 1). Add k to this number and use the same function. The contacts of the row are the multiples of a between the head start and head start + k. For the corners I need step numbers that hit both, which leads to two remainders at once (the Chinese remainder theorem). O(log(min(n, m))) time.

**"After how many steps has the ball changed its direction c times?"**
The number of changes never goes down when k grows. So use binary search over k with the same formula. O(log(min(n, m)) + log(c · min(n, m))) time, O(1) further space.

**"Now it's a box with three dimensions."**
The third coordinate gets its own rhythm with length c. For the changes, use inclusion-exclusion with three groups: add k / a, k / b and k / c, subtract the terms for the three pairs, and add the term for all three. The common multiple of three numbers can be about 10^27, so it needs an overflow check: if it is larger than k, the term is 0. O(log) time again.

**"There are extra walls inside the grid."**
Then the row and the column are not independent any more. A state is a cell with a direction, and there are at most 4 · n · m states. Each state has exactly one next state. For a small grid, follow the states until one repeats, and use the length of this circle. Or build a table of jumps with the lengths 1, 2, 4, 8, …, as on [[cses-planets-queries-i|Planets Queries I]]. O(n · m) time and space for the first way, O(n · m · log k) for the second.

**"Has the ball already visited the cell (r, c)?"**
The row must be r, which fixes the step number modulo 2a up to its sign, and the column does the same modulo 2b. Find the smallest step number that satisfies both, and compare it with k. The page on [[cses-bouncing-ball-cycle|Bouncing Ball Cycle]] shows when such a step exists.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting a corner as two changes.** `3 4 6` then gives `3 1 5` instead of `3 1 4` (verified). The small lines of the CSES example contain no corner and do not show the mistake. The last line does.
- **Taking a · b as the distance between corners.** It is the least common multiple. For `3 5 4`, a = 2 and b = 4, and the first corner is at step 4, not at 8. The wrong program gives `1 5 3` instead of `1 5 2` (verified).
- **Using the period 2n.** For `3 4 3`, a version with this period prints `3 4 2` instead of `2 4 2` (verified).
- **Reducing k first and counting the changes afterwards.** The remainder is right for the position only. The changes need the whole k.
- **Believing that jumping from wall to wall is enough.** With two rows there is a wall in every step.

### Implementation mistakes

> [!MISTAKE] Reading k as a floating-point number
> `StreamTokenizer`, which is popular for fast input, stores each number as a `double`. A `double` holds whole numbers exactly only up to 2^53, about 9 · 10^15. The input `3 4 999999999999999999` is then read as 10^18, and the program prints `1 3 666666666666666667` instead of `2 4 666666666666666666` (verified). Use `Long.parseLong`.

- **`int` for the least common multiple.** It overflows for large grids. The result is a wrong count, not an error message (see section 9).
- **An error of one on the way back.** With `2 * a - t` instead of `2 * a - t + 1`, `3 4 3` gives `1 4 2` instead of `2 4 2` (verified).
- **Checking the walls before the move in the simulation.** Then the start in the corner flips both directions, and the ball leaves the grid. After one step it is at `0 0` with 1 change (verified for `3 4 1`).
- **Printing column before row.** The example `3 4 3` with the answer `2 4 2` shows the right order.

## 12. Pattern recognition

**The pattern:** independent periodic movements. Split the movement into parts that do not influence each other, find the period of each part, and use remainders. Count events with multiples and inclusion-exclusion.

**Signals in the problem statement:**

- A number of steps as large as 10^18, and a rule that is the same in every step.
- A movement that goes back and forth between two limits.
- Two coordinates that change by their own rules.
- "How many times does something happen until step k", where it happens at regular distances.

**Related problems in this list:**

- [[cses-bouncing-ball-cycle|Bouncing Ball Cycle]]: the same ball. How long is the full round, and how many cells does it visit?
- [[cses-planets-queries-i|Planets Queries I]]: many steps in a structure without a formula, solved with jumps.
- [[cses-planets-cycles|Planets Cycles]]: the general way to find out when a movement repeats.
- [[nc-greatest-common-divisor-of-strings|Greatest Common Divisor of Strings]]: another task in which two lengths meet in their greatest common divisor.

**Takeaway:** if a movement has two parts that do not know each other, write them down as two separate lists. The formula is usually visible there.

## 13. 60-second revision card

**Key insight:** the row repeats after 2(n − 1) steps and the column after 2(m − 1) steps, independently of each other. Walls are touched at multiples of n − 1 and m − 1.

**Invariant:** row = 1 + the distance from k to the nearest multiple of 2(n − 1). The column works the same way with m.

**Complexity:** O(log(min(n, m))) for each question, because of the gcd. O(1) further operations.

**Code skeleton:**

```java title="Bouncing Ball Steps, compact"
import java.io.*;
import java.util.StringTokenizer;

public class Main {
    static long place(long k, long a) {
        long t = k % (2 * a);
        return t <= a ? t + 1 : 2 * a - t + 1;
    }

    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringBuilder out = new StringBuilder();
        for (int t = Integer.parseInt(in.readLine().trim()); t > 0; t--) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            long a = Long.parseLong(line.nextToken()) - 1, b = Long.parseLong(line.nextToken()) - 1;
            long k = Long.parseLong(line.nextToken());
            long changes = k / a + k / b - k / (a / gcd(a, b) * b);
            out.append(place(k, a) + " " + place(k, b) + " " + changes + "\n");
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- A corner is one change: subtract k / lcm.
- The period is 2(n − 1), not 2n.
- The start does not count.
- `long` for everything, and no reading through `double`.

**What to say in one breath:** "Row and column are independent. The row goes back and forth with a period of 2 times n minus 1, so a remainder gives me its place, and the same for the column. The ball touches row walls at multiples of n minus 1 and column walls at multiples of m minus 1. A corner is one change but in both groups, so I add the two counts and subtract the multiples of the least common multiple."
