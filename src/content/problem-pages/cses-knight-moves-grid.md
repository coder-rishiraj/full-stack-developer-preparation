---
problemId: cses-knight-moves-grid
title: Knight Moves Grid
source: cses
sourceUrl: https://cses.fi/problemset/task/3217
difficulty: medium
patterns: [introductory, graphs, bfs]
relatedLessons: [a8-bfs, a8-multi-source-bfs, a5-queue, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

There is a chessboard with n rows and n columns. For every square, print the smallest number of moves that a knight needs to get from this square to the top left corner. A knight moves two squares in one direction and one square to the side of it. It must stay on the board.

**Example 1** (the CSES example)

- Input: `8`
- Output:

```text
0 3 2 3 2 3 4 5
3 4 1 2 3 4 3 4
2 1 4 3 2 3 4 5
3 2 3 2 3 4 3 4
2 3 2 3 4 3 4 5
3 4 3 4 3 4 5 4
4 3 4 3 4 5 4 5
5 4 5 4 5 4 5 6
```

- Why: the square right next to the corner needs 3 moves, although it is so near. A knight cannot step to a neighbour directly.

**Example 2** (an extra example, the smallest board)

- Input: `4`
- Output:

```text
0 3 2 5
3 4 1 2
2 1 4 3
5 2 3 2
```

- Why: on this small board, the knight in another corner of the first row needs 5 moves. On the 8 × 8 board, the same square needs only 3.

**What the problem statement guarantees**

- 4 ≤ n ≤ 1000. The input is this one number.
- The output has n lines with n numbers each.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The board of the example looks irregular, and it is tempting to look for a rule in the numbers. There is a safer way.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a 4 × 4 board. Write 0 into the corner. Then write 1 into every square from which one move leads there.
3. Go on until the board is full. Compare it with Example 2.
4. Describe what you did as steps for a program. How often did you look at each square?
5. Count the steps for a board of 1000 × 1000.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A knight's move can be undone by another knight's move. So what is the difference between "from this square to the corner" and "from the corner to this square"?

> [!HINT] Hint 2: the kind of tool you need
> Start in the corner and fill the board in rings: all squares with 1, then all squares with 2, and so on. You need a line of squares that are waiting for their turn.

> [!HINT] Hint 3: almost the whole plan
> Fill a table with −1. Write 0 into the corner and put it into a queue. Take a square out, and look at its eight knight moves. Every square on the board that still holds −1 gets the number of the current square plus 1, and joins the queue. Print the table at the end, with one single write.

**Check yourself before revealing the walkthrough**

- [ ] My output for `8` is exactly the board of Example 1
- [ ] For `4`, the other two corners next to the first row and column hold a 5
- [ ] I have written all eight moves, and tested the border before I read the table
- [ ] I can say why one pass over the board is enough
- [ ] I can say why I do not print the numbers one by one

## 3. Interview script: understand the problem (≈2 min)

**Me:** For every square, the fewest knight moves to the top left corner. The knight is alone on the board?

**Interviewer:** Yes, no other pieces.

**Me:** It may not leave the board on the way?

**Interviewer:** Right.

**Me:** That matters near the border, especially on small boards. Can it happen that a square has no way to the corner? On a 3 by 3 board, the knight can't get out of the centre, and nobody can get in.

**Interviewer:** The smallest board is 4 by 4.

**Me:** There, every square works, as the example shows. So I need no output for "impossible". What's the largest board?

**Interviewer:** 1000 by 1000, one second.

**Me:** A million squares, with eight moves each. That's fine if I handle every square once. The output has a million numbers, so I collect them and write them at once. Let me fill the 4 by 4 board by hand, in rings.

```text
0 moves     1 move      2 moves     3 moves     4 moves     5 moves

0 . . .     0 . . .     0 . 2 .     0 3 2 .     0 3 2 .     0 3 2 5
. . . .     . . 1 .     . . 1 2     3 . 1 2     3 4 1 2     3 4 1 2
. . . .     . 1 . .     2 1 . .     2 1 . 3     2 1 4 3     2 1 4 3
. . . .     . . . .     . 2 . 2     . 2 3 2     . 2 3 2     5 2 3 2
```

**Me:** That's the board of Example 2. I went from the corner outwards, although the question asks for the way to the corner. That's allowed, because every knight move can also be made backwards.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 4 ≤ n ≤ 1000 | Up to 10^6 squares. Eight looks per square are 8 · 10^6 steps, which is fine. Anything with n³ is over 10^9. |
| Print a number for every square | Up to 10^6 numbers, about 4 MB of text. The output must be collected first. |
| The input is one number | Reading speed does not matter. `Scanner` is fine here. |
| Time limit 1 s, memory limit 512 MB | Two `int` arrays with 10^6 entries take 8 MB. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The knight stays on the board | The border check is part of each move. It changes answers near the border. |
| No other pieces | Every square on the board can be used. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space at the end of each line is fine | The sample output has one, and the checker compares numbers. |
| Every square can get to the corner for n ≥ 4 | The statement asks for a number for each square. My tests confirm it for the boards I ran. |

### Edge cases I will keep in mind

- n = 4, where the small board makes some ways longer.
- n = 5, the first board where the square (0, 3) needs 3 moves.
- The squares next to the corner: (0, 1) needs 3 and (1, 1) needs 4.
- n = 1000, for the time and for the size of the output.

## 4. Think out loud: from first idea to best solution

> "The question is asked once per square, so the first idea is one search per square. That's a million searches. The squares could share their results: if I know a square's number, its neighbours in knight moves differ by at most 1. Repairing a whole table in rounds is better, but still wasteful. One search from the corner fills everything in one pass."

### Approach 1: One search per square (too slow)

#### What I say out loud

> "I take a square and look at all squares that the knight can reach with one move, then with two, and so on, until I meet the corner. The number of the round is the answer for this square. Then I do the same for the next square."

#### Intuition

Think of the squares as places and of the knight moves as roads between them. All roads have the same length. The shortest way in such a network is found by a search in rings, called **[[a8-bfs|breadth-first search]]** (BFS). The squares wait in a [[a5-queue|queue]], and the one that has waited longest is next.

The eight moves are easy to forget one by one. Write them as two lists with the same order:

```text
the eight moves of a knight at K        row change, column change

.  1  .  2  .                           1: -2 -1      5: +1 -2
3  .  .  .  4                           2: -2 +1      6: +1 +2
.  .  K  .  .                           3: -1 -2      7: +2 -1
5  .  .  .  6                           4: -1 +2      8: +2 +1
.  7  .  8  .
```

#### Algorithm

1. For each square (r, c), create a table with −1 and start a BFS there.
2. When the corner is taken out of the queue, its number is the answer for (r, c).
3. Collect all answers and print them.

#### Why it is correct

The queue hands out squares in the order of their distance from the start. So the corner is taken out with its smallest possible number of moves. For n ≥ 4 the corner can always be reached, so the search always ends this way.

#### Dry run

n = 4, the first row of the output.

| Start | Squares taken out | The corner comes out with |
|---|---|---|
| (0,0) | 1 | 0 |
| (0,1) | 11 | 3 |
| (0,2) | 7 | 2 |
| (0,3) | 15 | 5 |

The first line of the output is `0 3 2 5`. For all 16 squares together, 145 squares were taken out. The search from (0,3) alone looked at almost the whole board.

#### Java code

```java title="Approach 1: one search per square (only for small boards)"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final int[] DR = {-2, -2, -1, -1, 1, 1, 2, 2};
    static final int[] DC = {-1, 1, -2, 2, -2, 2, -1, 1};

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) out.append(movesToCorner(r, c, n)).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** A search of its own for one square: ring by ring, until it meets the corner. */
    static int movesToCorner(int startR, int startC, int n) {
        int[] moves = new int[n * n], queue = new int[n * n];
        Arrays.fill(moves, -1);                  // -1 = not reached yet
        int tail = 0;
        moves[startR * n + startC] = 0;
        queue[tail++] = startR * n + startC;
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            if (cell == 0) return moves[cell];
            for (int k = 0; k < 8; k++) {
                int r = cell / n + DR[k], c = cell % n + DC[k];
                if (r < 0 || r >= n || c < 0 || c >= n || moves[r * n + c] != -1) continue;
                moves[r * n + c] = moves[cell] + 1;
                queue[tail++] = r * n + c;
            }
        }
        throw new IllegalStateException("the knight reaches every square when n >= 4");
    }
}
```

#### Time complexity

**O(n⁴)**: n² searches, each with up to n² squares and eight moves per square. I counted the squares taken out: 2,486 for n = 8, 45,210 for n = 16 and 773,549 for n = 32. That is about 0.7 · n⁴. For n = 1000 it means roughly 7 · 10^11 squares, more than an hour at a rough 10^8 steps per second.

#### Space complexity

**O(n²)** for the table and the queue of the current search.

#### The bridge to the next approach

> "The search from (0,3) goes over squares like (1,1), whose distance to the corner I may know already. I throw that away and begin again. If I keep one table for all squares, they can help each other. A square that is one move away from a square with the number 4 has at most the number 5."

### Approach 2: Repair one table in rounds (too slow)

#### What I say out loud

> "The corner has 0, all others are unknown. I go over the board. For each square I look at its eight knight moves, and if one of them offers a smaller number plus 1, I take it. I repeat this until a whole round changes nothing."

#### Intuition

In the finished table, the numbers of two squares that are one move apart differ by at most 1. As long as this rule is broken somewhere, the larger number can be improved. This is called **relaxation**.

```text
n = 4, the table after each round (a dot is unknown)

round 1       round 2       round 3       round 4

0 . . .       0 3 2 .       0 3 2 5       no change
. . 1 .       3 4 1 2       3 4 1 2
2 1 . .       2 1 4 3       2 1 4 3
. 2 3 2       5 2 3 2       5 2 3 2
```

A round can fill more than one ring, because a square can use a number that was written a moment earlier in the same round. In round 1, the 2 at (2,0) already uses the 1 at (1,2). But (0,2) was visited before there was anything to use, so it has to wait for round 2.

#### Algorithm

1. `moves[0][0] = 0`, a very large number everywhere else.
2. For every square and each of its eight moves: if `moves[target] + 1` is smaller than the square's own number, take it.
3. Repeat until a round changes nothing. Print the table.

#### Why it is correct

- **No number is too small:** each is the length of a real way, one move plus the way of the target.
- **No number stays too large:** take a shortest way from a square to the corner and walk along it from the corner outwards. If one square on it is right and the next one is too large, the last round would have repaired it. So all are right.
- **It stops,** because numbers only get smaller and never go below 0.

#### Dry run

n = 4. The table shows some of the changes, in the order in which the code makes them.

| Round | Square | Best target | New number |
|---|---|---|---|
| 1 | (1,2) | (0,0) with 0 | 1 |
| 1 | (2,0) | (1,2) with 1 | 2 |
| 1 | (2,1) | (0,0) with 0 | 1 |
| 1 | (3,1) | (1,2) with 1 | 2 |
| 1 | (3,2) | (2,0) with 2 | 3 |
| 1 | (3,3) | (1,2) or (2,1) with 1 | 2 |
| 2 | eight more squares, for example (0,1) from (2,0) | | 3 |
| 3 | (0,3) | (1,1) or (2,2) with 4 | 5 |
| 4 | none | | stop |

#### Java code

```java title="Approach 2: repair one table in rounds (too slow for large boards)"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final int[] DR = {-2, -2, -1, -1, 1, 1, 2, 2};
    static final int[] DC = {-1, 1, -2, 2, -2, 2, -1, 1};
    static final int UNKNOWN = 1_000_000_000;    // larger than any answer

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[][] moves = new int[n][n];
        for (int[] row : moves) Arrays.fill(row, UNKNOWN);
        moves[0][0] = 0;
        while (improve(moves, n)) {
            // one more round, as long as the last one changed something
        }
        StringBuilder out = new StringBuilder();
        for (int[] row : moves) {
            for (int x : row) out.append(x).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Looks at every square once. True if some number became smaller. */
    static boolean improve(int[][] moves, int n) {
        boolean changed = false;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                for (int k = 0; k < 8; k++) {
                    int nr = r + DR[k], nc = c + DC[k];
                    if (nr < 0 || nr >= n || nc < 0 || nc >= n) continue;
                    if (moves[nr][nc] + 1 < moves[r][c]) {
                        moves[r][c] = moves[nr][nc] + 1;
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }
}
```

#### Time complexity

**O(R · n²)** for R rounds, with eight looks per square. R is at most the largest number on the board plus 1, and this grows in proportion to n. So the worst case is **O(n³)**. Counted rounds: 26 for n = 100, 101 for n = 400 and 251 for n = 1000. The last one means 251 · 8 · 10^6 ≈ 2 · 10^9 looks, about 20 seconds at a rough 10^8 per second, and too much for a limit of one second.

#### Space complexity

**O(n²)** for the table.

#### The bridge to the next approach

> "In each round I look at all squares, but only few change: the ones next to squares that changed before. The rest is wasted. If I go on only from squares that are new, each square passes its number on once.
>
> I need the right order for that. If I take new squares in the order of their numbers, then nobody ever gets a number that has to be repaired. A queue does this, because new squares always have the current number plus 1. So this is the search from Approach 1 again. But I start it once, in the corner, and let it run over the whole board."

### Approach 3: One breadth-first search from the corner (recommended)

#### What I say out loud

> "Moves can be reversed: if the knight can go from x to y, it can go from y to x. So the distance to the corner is the distance from the corner. I run one breadth-first search that starts in the corner. Every square gets its number when it is found for the first time. That's the answer for all squares at once."

#### Intuition

Approach 1 asked every square for the way to the same goal. All these ways end in one place. So start in that place and go backwards, and one search answers all questions.

The numbers in the pictures of section 3 are the rings of this search. A number is written once, and it is right from the beginning.

```mermaid title="Who found whom on the 4 × 4 board (first three rings)"
flowchart TD
    A["(0,0): 0"] --> B["(1,2): 1"]
    A --> C["(2,1): 1"]
    B --> D["(2,0): 2"]
    B --> E["(3,1): 2"]
    B --> F["(3,3): 2"]
    C --> G["(0,2): 2"]
    C --> H["(1,3): 2"]
```

(2,1) could also have found (3,3), but (1,2) was earlier in the queue. The number would have been the same.

A square is stored as one number, `r * n + c`. So the queue is a plain `int` array with n² places, and no objects are created for a million squares.

#### Algorithm

1. Fill the table with −1. Write 0 into the corner and add it to the queue.
2. While squares are waiting, take the next one. For each of the eight moves: if the target is on the board and holds −1, it gets the current number plus 1 and joins the queue.
3. Print the table.

#### Why it is correct

- **Reversing is allowed:** the list of moves contains the opposite of each move. A way from a square to the corner, read backwards, is a way from the corner to the square, over the same squares. So it also stays on the board.
- **Invariant:** the numbers in the queue never go down from front to back, and the last is at most 1 larger than the first. So squares leave the queue ordered by their number.
- **The first number is final:** a square with distance d + 1 has a target with distance d. The first such target that leaves the queue writes d + 1. No square with a smaller number than d could have written something before, because then the distance would be smaller than d + 1.

**The 20-second version to say to the interviewer:**

> "Knight moves are reversible, so I search from the corner instead of from every square. All moves cost the same, so breadth-first search finds each square on a shortest way. Every square enters the queue once and tries eight moves. That's 8 million steps for the largest board. The output goes into one buffer."

#### Dry run

n = 4. The number of a square stands behind the `=`.

| Taken out | Newly found | Waiting after |
|---|---|---|
| (0,0)=0 | (1,2)=1, (2,1)=1 | 2 |
| (1,2)=1 | (2,0)=2, (3,1)=2, (3,3)=2 | 4 |
| (2,1)=1 | (0,2)=2, (1,3)=2 | 5 |
| (2,0)=2 | (0,1)=3, (3,2)=3 | 6 |
| (3,1)=2 | (1,0)=3, (2,3)=3 | 7 |
| (3,3), (0,2), (1,3), each 2 | none | 4 |
| (0,1)=3 | (2,2)=4 | 4 |
| (3,2)=3 | (1,1)=4 | 4 |
| (1,0), (2,3), each 3 | none | 2 |
| (2,2)=4 | (0,3)=5, (3,0)=5 | 3 |
| (1,1)=4, (0,3)=5, (3,0)=5 | none | 0 |

16 squares were taken out, one time each. Approach 1 needed 145 for the same board.

#### Java code

```java title="Approach 3: one breadth-first search from the corner (recommended)"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final int[] DR = {-2, -2, -1, -1, 1, 1, 2, 2};
    static final int[] DC = {-1, 1, -2, 2, -2, 2, -1, 1};

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[] moves = new int[n * n];            // the square (r, c) has the number r * n + c
        Arrays.fill(moves, -1);                  // -1 = not reached yet
        int[] queue = new int[n * n];            // every square enters exactly once
        int tail = 0;
        moves[0] = 0;
        queue[tail++] = 0;
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            for (int k = 0; k < 8; k++) {
                int r = cell / n + DR[k], c = cell % n + DC[k];
                if (r < 0 || r >= n || c < 0 || c >= n || moves[r * n + c] != -1) continue;
                moves[r * n + c] = moves[cell] + 1;
                queue[tail++] = r * n + c;
            }
        }

        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) out.append(moves[r * n + c]).append(' ');
            out.append('\n');
        }
        System.out.print(out);                   // one write instead of up to a million
    }
}
```

#### Time complexity

**O(n²).** Each square enters the queue once, because its −1 is replaced at that moment. It tries eight moves when it is taken out. For n = 1000 that is 8 · 10^6 looks. Printing 10^6 numbers is of the same order.

#### Space complexity

**O(n²)**: two `int` arrays, 8 MB for n = 1000. The output buffer holds 3,966,357 characters for this board.

#### The bridge to the next approach

> "This is linear in the size of the output, so for this task there's nothing left to gain. But suppose you only ask for one square on a huge board. Then filling a table is a waste. The numbers grow very regularly, so maybe the answer can be computed from r and c directly."

### Alternative: a formula per square

This is not needed for this problem. It is useful when single squares are asked on a board that is too large for a table, as in [[cses-knight-moves-queries|Knight Moves Queries]].

#### What I say out loud

> "One move changes a coordinate by at most 2, and the sum r + c by at most 3. That gives two lower limits for the number of moves. A third fact is that r + c changes between even and odd with each move. The smallest number that respects all three is the answer, except for a few squares next to the corner."

#### Intuition

Let `far` be the larger of r and c, and `near` the smaller one.

- Each move brings `far` down by at most 2. So at least far / 2 moves are needed, rounded up.
- Each move brings r + c down by at most 1 + 2 = 3. So at least (far + near) / 3 moves are needed, rounded up.
- Each move changes r + c by 1 or 3 in one direction or the other, so by an odd number. The corner has the sum 0, which is even. So the number of moves is even exactly when r + c is even. On a chessboard you see this as the colour, which changes with every move.

Take the larger of the two limits. If it does not have the same parity as r + c, add 1.

```text
square (0,5)    far 5, near 0     limits 3 and 2   sum 5, odd    ->  3
square (0,6)    far 6, near 0     limits 3 and 2   sum 6, even   ->  4
square (7,7)    far 7, near 7     limits 4 and 5   sum 14, even  ->  6
```

You can find these three numbers on the 8 × 8 board above: 3 and 4 in the first row, and 6 in the last corner.

Near the corner there is not enough room to use the full steps. The squares (0,1), (1,1) and (2,2) need 3, 4 and 4 moves. And on the 4 × 4 board, the square (0,3) needs 5 moves instead of 3, because the short way leads over a fifth row.

#### Algorithm

1. For each square, sort the coordinates into `far` and `near`.
2. Return the special values for the few squares near the corner.
3. Otherwise return the larger lower limit, plus 1 if its parity differs from that of r + c.

#### Why it is correct

The three facts prove that the answer cannot be *smaller* than the formula. That it is never larger is not proven here. I checked it by running it: the formula and the search agree on every square for all n from 4 to 400, and for n = 1000. If you use a formula like this in an interview, say how you know it, and test it against the search.

#### Dry run

n = 4, the first two rows.

| Square | far, near | Special? | Limits | Same parity as r + c? | Answer |
|---|---|---|---|---|---|
| (0,0) | 0, 0 | no | 0, 0 | yes | 0 |
| (0,1) | 1, 0 | yes | | | 3 |
| (0,2) | 2, 0 | no | 1, 1 | no, 2 is even | 2 |
| (0,3) | 3, 0 | yes, for n = 4 | | | 5 |
| (1,0) | 1, 0 | yes | | | 3 |
| (1,1) | 1, 1 | yes | | | 4 |
| (1,2) | 2, 1 | no | 1, 1 | yes | 1 |
| (1,3) | 3, 1 | no | 2, 2 | yes | 2 |

The rows are `0 3 2 5` and `3 4 1 2`.

#### Java code

```java title="Alternative: a formula per square"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) out.append(moves(r, c, n)).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** The answer for one square, without looking at any other square. */
    static int moves(int r, int c, int n) {
        int far = Math.max(r, c), near = Math.min(r, c);
        if (far == 1) return near == 0 ? 3 : 4;              // (0, 1) and (1, 1): too close
        if (far == 2 && near == 2) return 4;
        if (n == 4 && far == 3 && near == 0) return 5;       // the way with 3 moves leaves the 4 x 4 board
        int least = Math.max((far + 1) / 2, (far + near + 2) / 3);
        return least + (least + far + near) % 2;             // moves and r + c are both even or both odd
    }
}
```

#### Time complexity

**O(1) per square**, so O(n²) for the board. That is the same as the search, because the output itself has n² numbers.

#### Space complexity

**O(1)** besides the output buffer.

## 5. Comparison table

n = side length of the board. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One search per square | O(n⁴) | O(n⁴), about 7 · 10^11 for n = 1000 | O(n²) |
| 2. Repair one table in rounds | O(n³) | O(n³), about 2 · 10^9 for n = 1000 | O(n²) |
| 3. One BFS from the corner | O(n²) | O(n²), about 8 · 10^6 | O(n²) |
| Alternative: formula | O(n²), O(1) per square | O(n²), O(1) per square | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One search per square | Follows the question word by word | Hopeless from n of about 100 | To test the others |
| 2. Repair in rounds | Short, no queue | Looks at the whole board for a few changes | Small boards |
| 3. One BFS from the corner | Linear, easy to prove, works for other pieces too | Needs a table for the whole board | The answer |
| Alternative: formula | No table, any single square | Special cases; hard to prove; only for the knight and the corner | Huge boards with few questions |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3.

**Is it optimal?** Yes, up to a constant factor. The output has n² numbers, so every program needs at least n² steps.

**When another one is better in practice:** for one square on a board of 10^9 × 10^9, the formula is the only one of these that works.

**Where to stop:** when the search and the buffered output are written. Mention the formula if there is time. Do not try to find it under pressure, since the squares near the corner make it easy to get wrong.

## 7. Interview script: code it and test it

### What I say while coding

> "Eight moves in two arrays. I check that each pair has one 1 and one 2, and that all four sign combinations appear for both orders."

> "The table starts with −1, because 0 is a real answer."

> "The border check stands before the access to the table. With one number per square, a column of −1 would otherwise land in the row above."

> "The queue has n² places. That's enough, because a square enters only when its −1 disappears."

> "I print with one `StringBuilder`. A million calls of `print` would cost more than the search."

### Testing out loud

**Example 1 (normal case), n = 8:** the corner finds (1,2) and (2,1) with 1. They find nine squares with 2 in the next step, among them (0,2), (0,4), (3,3) and (2,0). The output is the board of the statement. The opposite corner has 6.

**n = 4:** traced in section 4. The squares (0,3) and (3,0) get 5. Correct.

**n = 5:** the first row is `0 3 2 3 2`. The square (0,3) needs 3 moves now, for example (0,3), (2,4), (1,2), (0,0). The first of these moves needs a fifth column. Correct.

**The squares next to the corner:** on both boards (0,1) has 3 and (1,1) has 4. The parity fits: 0 + 1 is odd and so is 3, 1 + 1 is even and so is 4.

**n = 1000:** all 10^6 squares are filled, and the largest number is 667. The output has almost 4 million characters.

**Official tests:** the two CSES tests stored with this site are n = 16 and n = 4. All four programs pass both.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | The knight stays on the board, size, output format |
| Fill a small board by hand | 4 min | Rings from the corner, moves can be reversed |
| Naive ideas and their cost | 4 min | n⁴ and n³, and why both repeat work |
| Code the search | 8 min | Moves, border, queue, output |
| Trace | 5 min | n = 4 against the example |
| Challenges and follow-ups | 20 min | Other pieces, one target on a huge board, the formula |
| Reserve | 2 min | |

**Where the time should go:** into the turn from "search from every square" to "search once from the goal". It is the one idea in this problem, and it returns in many others.

**If you get stuck:**

1. Fill the 4 × 4 board by hand and watch the order of your pencil.
2. If the numbers come out wrong, print the board after the search and compare it with the example. A missing move shows up as numbers that are too large, or as −1.
3. If you start to guess a formula, stop, and write the search first. You need it to check the formula anyway.

## 9. Interviewer challenges

### About the idea

#### The question asks for the way to the corner. Why may you search from the corner?

**What they are testing:** whether you noticed the assumption behind the reversal.

**How to reason:** turn one move around and see whether it is still allowed.

**What I say:** "Each knight move has an opposite: if (+1, +2) is allowed, then (−1, −2) is too. So every way can be walked backwards, with the same number of moves and over the same squares. The two distances are equal."

**Nuance:** for a pawn this would be wrong, because it cannot go back. Then the search from the corner must use the moves in the opposite direction.

#### Why not always move closer to the corner?

**What they are testing:** whether you trust a greedy idea without checking it.

**How to reason:** look at a square near the corner, such as (1, 1).

**What I say:** "From (1,1), no move leads closer. The first move has to go away, for example to (0,3) or (2,3). In total it takes 4 moves. Even on a large board, the last steps need this kind of detour. The search handles it without a special rule."

**Nuance:** far away from the corner, moving closer works well. That is why the formula has only a few exceptions.

### About the details

#### How large can the numbers get, and does it matter?

**What they are testing:** whether you can estimate the result.

**How to reason:** use the sum r + c. It is at most 2(n − 1), and a move changes it by at most 3.

**What I say:** "The opposite corner needs at least 2 · 999 / 3 = 666 moves for n = 1000. The search says 666, and the largest number on the board is 667. So a `short` would be enough for each square. I use `int`, since 4 MB more or less doesn't matter here."

**Nuance:** this number is also the number of rings, and it explains why the rounds of Approach 2 grow with n.

#### Is the search or the output slower?

**What they are testing:** whether you think about the whole program.

**How to reason:** compare 8 · 10^6 looks into a table with 10^6 numbers that become text.

**What I say:** "They are of the same order, as long as I collect the text and write it once. If I print every number separately, each call goes through the output stream, and that can easily become the slowest part."

**Nuance:** how slow it gets depends on the system. I would measure it before I quote a number.

## 10. Follow-up questions the interviewer might ask

**"Print the way itself for one square."**
Store for each square which move found it, in a second table. From the square, undo the moves until you are in the corner. O(n²) for the table, and then one step per move. [[cses-labyrinth|Labyrinth]] does this on a map.

**"Some squares are blocked."**
Treat them like squares outside the board. Some squares may now be unreachable and keep −1. O(n²) time and space.

**"The distance between any two squares, for many pairs."**
On a board without a border, only the differences of the coordinates matter, so a formula answers each pair in O(1). With a border, squares near the corners need care.

**"One pair on a very large board."**
Search from both squares at the same time, and stop when the two searches meet. Or use the formula to get far away squares near each other, and search only the last part.

**"Another piece, which moves a squares and b squares to the side."**
Only the list of moves changes. For some pairs, such as (2, 2) or (1, 3), not every square can be reached, so you need an output for this case. O(n²).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting a search from every square.** It is correct, but it takes n⁴ steps. Ask what all these searches have in common.
- **Guessing a rule from the 8 × 8 example.** Without the special cases, the formula gives 1 for (0,1) and 2 for (1,1), instead of 3 and 4 (verified). And without the rule for n = 4 it gives 3 for (0,3) instead of 5 (verified).
- **Using only moves that go down and to the right.** With the two moves (1, 2) and (2, 1), most squares are never found. For n = 5, the first row is `0 -1 -1 -1 -1` (verified).

### Implementation mistakes

> [!MISTAKE] Writing the number when a square is taken out of the queue
> Then a square can enter the queue several times before its turn. The numbers are still right if you skip repeated squares. But for n = 1000, 3,988,009 entries were added instead of 1,000,000 (verified). A queue array with n² places would be too small.

- **A typing error in the eight moves.** Print the board for n = 4 and compare. It is the fastest test.
- **Testing the border after the access.** `r * n + c` with c = −1 is a valid position in the row above, so the knight walks through the border. For n = 5 the first row becomes `0 3 2 1 2` instead of `0 3 2 3 2` (verified).
- **Starting the table with 0.** Then "not found" and "is the corner" look the same. The corner is found again and enters the queue a second time. For n = 4 the queue array is then too small, and the program ends with an exception (verified).
- **Printing number by number.** Use one buffer for up to 4 million characters.

## 12. Pattern recognition

**The pattern:** the fewest moves from every place to one goal, with moves of equal cost. Run one breadth-first search that starts at the goal.

**Signals in the problem statement:**

- "Minimum number of moves" with a fixed list of moves.
- The same goal for all places.
- A board or a map as the input, or only its size.
- An answer is asked for every place, not for one.

**Related problems in this list:**

- [[cses-knight-moves-queries|Knight Moves Queries]]: single squares on a huge board, where the formula is needed.
- [[nc-open-the-lock|Open The Lock]]: the board is replaced by codes, and the moves turn a wheel.
- [[nc-walls-and-gates|Walls And Gates]]: many goals, and every cell asks for the nearest one.
- [[cses-two-knights|Two Knights]]: counts positions of knights, without any search.
- [[cses-labyrinth|Labyrinth]]: walls on the board, and the way must be printed.

**Takeaway:** if many places ask for the way to one goal, start at the goal.

## 13. 60-second revision card

**Key insight:** knight moves can be reversed. One search from the corner gives the answer for all squares.

**Invariant:** squares leave the queue in the order of their number, and a number is never changed after it was written.

**Complexity:** O(n²) time and space. The output has the same size.

**Code skeleton:**

```java title="Knight Moves Grid with one breadth-first search"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt(), tail = 1;
        int[] dr = {-2, -2, -1, -1, 1, 1, 2, 2}, dc = {-1, 1, -2, 2, -2, 2, -1, 1};
        int[] moves = new int[n * n], queue = new int[n * n];   // queue[0] = 0 is the corner
        Arrays.fill(moves, -1);
        moves[0] = 0;
        for (int head = 0; head < tail; head++) {
            for (int k = 0; k < 8; k++) {
                int r = queue[head] / n + dr[k], c = queue[head] % n + dc[k];
                if (r < 0 || r >= n || c < 0 || c >= n || moves[r * n + c] != -1) continue;
                moves[r * n + c] = moves[queue[head]] + 1;
                queue[tail++] = r * n + c;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n * n; i++) out.append(moves[i]).append(i % n == n - 1 ? '\n' : ' ');
        System.out.print(out);
    }
}
```

**Main traps:**

- All eight moves, border first.
- −1 for "not found", because 0 is an answer.
- Write the number when the square enters the queue.
- One buffer for the output.
- Check: the number and r + c are both even or both odd.

**What to say in one breath:** "All moves cost the same and can be reversed, so I run one breadth-first search from the corner. Every square gets its number when it's first found, and then tries its eight moves. That's eight million steps for a board of a million squares, and I print everything with one write."
