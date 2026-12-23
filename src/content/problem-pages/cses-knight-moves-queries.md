---
problemId: cses-knight-moves-queries
title: Knight Moves Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/3218
difficulty: hard
patterns: [additional, math, bfs]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a9-grid-search]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A knight stands on a chessboard that has a top left corner and is endless to the right and downwards. Rows and columns are numbered from 1. You get many starting squares (x, y). For each, print the smallest number of moves that the knight needs to reach the corner (1, 1).

A knight move goes two squares in one direction and one square to the side of it.

**Example 1**

- Input: `4`, then the squares `1 1`, `2 3`, `4 1`, `42 1337`
- Output: `0`, `1`, `3`, `669`
- Why: from (1, 1) no move is needed. From (2, 3) one move leads to the corner. From (4, 1) a shortest way is (5, 3), (3, 2), (1, 1).

**Example 2** (an extra example)

- Input: `3`, then the squares `2 1`, `2 2`, `3 3`
- Output: `3`, `4`, `4`
- Why: squares close to the corner can be surprisingly expensive. From (2, 2) a shortest way is (3, 4), (4, 2), (2, 3), (1, 1).

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 squares, with 1 ≤ x, y ≤ 10^9.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. A search solves it for small numbers. For numbers up to a billion you need a rule, and the search is the tool that helps you to find it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write a search that prints the number of moves for the first 10 rows and columns.
3. Look at the numbers along the first row, and along the diagonal. How fast do they grow?
4. Guess a rule, and let the program compare it with the search on some thousand squares.

> [!HINT] Hint 1: a small nudge
> How much closer can one move bring you at best? Ask this for the larger of the two distances, and then for the sum of both.

> [!HINT] Hint 2: the kind of tool you need
> Count rows and columns from 0. One move lowers the larger coordinate by at most 2 and the sum of both by at most 3. That gives two lower limits for the number of moves. A third fact: what happens to "even or odd" of the sum with every move?

> [!HINT] Hint 3: almost the whole plan
> Take the larger of the two lower limits, rounded up. If its parity does not fit the parity of the sum, add 1. Compare the result with a search near the corner. It is wrong for only three distances, up to swapping row and column. Treat those by hand.

**Check yourself before revealing the walkthrough**

- [ ] My answer for (2, 2) is 4 and for (3, 3) it is 4
- [ ] My answer for (42, 1337) is 669
- [ ] I can say which part of my rule is proved, and which part I only compared with a search
- [ ] I know the largest number that appears in my calculation

## 3. Interview script: understand the problem (≈4 min)

**Me:** The board is called infinite, but there is a top left corner. So the board ends at row 1 and column 1, and it goes on forever in the other two directions?

**Interviewer:** Yes. The knight must stay on squares with positive numbers.

**Me:** I ask because it changes an answer. From (2, 2), a knight could reach (1, 1) in two moves if it were allowed to use (0, 3), a square outside. On this board it can't.

**Interviewer:** Right. It has to stay on the board.

**Me:** How many questions, and how far away can the knight be?

**Interviewer:** 100,000 questions, coordinates up to a billion.

**Me:** So the answer itself can be hundreds of millions. I can't even walk along one path. I need a formula, or something like it. I'll begin with small squares, to see the pattern. Let me count from 0, so the corner is (0, 0) and the square (x, y) becomes (x − 1, y − 1).

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| x, y ≤ 10^9 | The board cannot be stored, and the path cannot be walked. The answer goes up to 666,666,667 or so and fits into an `int`. |
| n ≤ 10^5 | Every question must cost only a few steps. |
| The corner is (1, 1) | I subtract 1 from both numbers first. |
| Time limit 1 s | Fast reading and one output text. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The knight may not leave the board over the top or left edge | Squares near the corner need extra moves. From (2, 2) it takes 4 moves, not 2. |

The CSES statement does not say this in a sentence. It follows from "top-left corner" and "the rows and columns are 1-indexed". The official example does not decide it either, because no square in it has a different answer with and without the edge.

### My assumptions

| Assumption | Why I state it |
|---|---|
| Starting at the corner needs 0 moves | The example shows it. |
| Moving from the square to the corner takes as many moves as moving back | Every knight move can be undone. So I may search from the corner. |

### Edge cases I will keep in mind

- The corner: `1 1`. Answer 0.
- Its neighbours: `2 1` and `1 2`. Answer 3.
- The next square on the diagonal: `2 2`. Answer 4.
- `3 3`: also 4.
- The far corner of the input range: `1000000000 1000000000`. Answer 666,666,666.
- On the edge and far away: `1000000000 1`. Answer 500,000,001.

## 4. Think out loud: from first idea to best solution

> "A search per question works for small boards. The first improvement is one search from the corner for all questions. Both fail for a billion. So I use the search as a laboratory: I print a table, find limits that every path has to respect, and check whether the knight always reaches them. It does, except for very few squares."

### Approach 1: Search a board for every question (too slow)

#### What I say out loud

> "I put the knight on its square and search in rounds: all squares after one move, after two, and so on, until the corner appears. The board is endless, so I have to cut it off somewhere. I need to know how much space the knight needs."

#### Intuition

Squares are nodes, and moves are edges that all cost the same. **Breadth-first search** (BFS) finds the fewest moves. The page [[cses-knight-moves-grid|Knight Moves Grid]] explains this search in detail, and [[a8-bfs|BFS and DFS]] explains why it is right.

**How large must the board be?** It must contain the start and the corner, and a shortest path between them. For the start (1, 1) in the counting from 0, a board of 3 × 3 is not enough: from the middle square a knight has no move at all.

```text
from 0     col 0  1  2  3       the path from (1,1) to (0,0)
row 0          4  .  .  .
row 1          .  0  3  .       numbers = moves made so far
row 2          .  .  .  1
row 3          .  2  .  .       it needs row 3 and column 3
```

Two more rows and columns than the start itself are enough: a side length of max(x, y) + 3 in the counting from 0. For squares near the corner I checked this with a search. For the others it follows from the proof in Approach 3, where the knight never goes farther out than its start.

#### Algorithm

1. Subtract 1 from both coordinates.
2. Create a square board with side length max(x, y) + 3, filled with −1.
3. BFS from (x, y), until (0, 0) has a number.
4. Print this number.

#### Why it is correct

BFS reaches every square of the board with its smallest number of moves on this board. A smaller board could only make paths longer, never shorter. With the margin from above, a shortest path of the endless board fits onto it, so the result is right.

#### Dry run

The question `4 1`, so (3, 0) in the counting from 0. The board has 6 × 6 squares.

| Moves | Squares reached for the first time |
|---|---|
| 0 | (3,0) |
| 1 | (4,2) (2,2) (5,1) (1,1) |
| 2 | (5,4) (5,0) (3,4) (2,3) (2,1) (1,4) (1,0) (4,3) (4,1) (0,3) (0,1) (3,2) |
| 3 | …, (0,0) is found from (2,1) |

The answer is 3.

#### Java code

```java title="Approach 1: search a board for every question (only for small coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int[] DX = {1, 1, -1, -1, 2, 2, -2, -2};
    static final int[] DY = {2, -2, 2, -2, 1, -1, 1, -1};

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int n = next(in); n > 0; n--) {
            int x = next(in) - 1, y = next(in) - 1;       // the corner becomes (0, 0)
            out.append(moves(x, y)).append('\n');
        }
        System.out.print(out);
    }

    /** Breadth-first search from (x, y) to (0, 0) on a board with two more rows and columns. */
    static int moves(int x, int y) {
        int size = Math.max(x, y) + 3;
        int[] dist = new int[size * size], queue = new int[size * size];
        Arrays.fill(dist, -1);
        dist[x * size + y] = 0;
        queue[0] = x * size + y;
        int head = 0, tail = 1;
        while (dist[0] == -1) {
            int cell = queue[head++];
            for (int i = 0; i < 8; i++) {
                int nx = cell / size + DX[i], ny = cell % size + DY[i];
                if (nx >= 0 && ny >= 0 && nx < size && ny < size && dist[nx * size + ny] == -1) {
                    dist[nx * size + ny] = dist[cell] + 1;
                    queue[tail++] = nx * size + ny;
                }
            }
        }
        return dist[0];
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · M²)** in the worst case, where M is the largest coordinate. The board has about M² squares with 8 moves each. The question `42 1337` alone creates a board with 1339² ≈ 1.8 million squares. For M = 10^9 there would be 10^18 squares.

#### Space complexity

**O(M²)** for the board and the queue.

#### The bridge to the next approach

> "The questions have different starts but the same goal. Every move can be undone. So one search from the corner gives the answer for all squares at once."

### Approach 2: One search from the corner (too slow)

#### What I say out loud

> "I read all questions first and look for the largest coordinate. Then I search once from the corner over the whole board. After that, every question is a lookup."

#### Intuition

This is the usual step from "many starts, one goal" to "one start". It also gives me the table in which I look for a rule:

```text
counting from 0

row\col   0   1   2   3   4   5   6   7   8   9
   0      0   3   2   3   2   3   4   5   4   5
   1      3   4   1   2   3   4   3   4   5   6
   2      2   1   4   3   2   3   4   5   4   5
   3      3   2   3   2   3   4   3   4   5   6
   4      2   3   2   3   4   3   4   5   4   5
   5      3   4   3   4   3   4   5   4   5   6
   6      4   3   4   3   4   5   4   5   6   5
   7      5   4   5   4   5   4   5   6   5   6
```

Notice three things. Neighbouring numbers in a row always differ by an odd number, so "even or odd" forms a chessboard pattern. Along row 0, the numbers grow by 2 for every 4 columns. Along the diagonal they grow by 2 for every 3 steps, once the first squares are passed.

#### Algorithm

1. Read all questions, subtract 1, and find the largest coordinate.
2. BFS from (0, 0) on a board with side length "largest + 3".
3. Look up the answers.

#### Why it is correct

A path from the corner to a square, read backwards, is a path from the square to the corner. So the numbers are the same. The board is at least as large as the one in Approach 1 for every question.

#### Dry run

The questions `1 1`, `2 3`, `4 1`. In the counting from 0 they are (0, 0), (1, 2) and (3, 0). The largest coordinate is 3, so the board has 6 × 6 squares.

| Question | Square from 0 | Table entry |
|---|---|---|
| 1 1 | (0, 0) | 0 |
| 2 3 | (1, 2) | 1 |
| 4 1 | (3, 0) | 3 |

#### Java code

```java title="Approach 2: one search from the corner (only for small coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int[] DX = {1, 1, -1, -1, 2, 2, -2, -2};
    static final int[] DY = {2, -2, 2, -2, 1, -1, 1, -1};

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), largest = 0;
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = next(in) - 1;                 // the corner becomes (0, 0)
            y[i] = next(in) - 1;
            largest = Math.max(largest, Math.max(x[i], y[i]));
        }
        int size = largest + 3;
        int[] dist = fromCorner(size);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            out.append(dist[x[i] * size + y[i]]).append('\n');
        }
        System.out.print(out);
    }

    /** The number of moves between the corner and every square of a size x size board. */
    static int[] fromCorner(int size) {
        int[] dist = new int[size * size], queue = new int[size * size];
        Arrays.fill(dist, -1);
        dist[0] = 0;
        int head = 0, tail = 1;                  // queue[0] = 0 is the corner
        while (head < tail) {
            int cell = queue[head++];
            for (int i = 0; i < 8; i++) {
                int nx = cell / size + DX[i], ny = cell % size + DY[i];
                if (nx >= 0 && ny >= 0 && nx < size && ny < size && dist[nx * size + ny] == -1) {
                    dist[nx * size + ny] = dist[cell] + 1;
                    queue[tail++] = nx * size + ny;
                }
            }
        }
        return dist;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(M² + n)**: one search over about M² squares, then O(1) per question. This works for M up to a few thousand.

#### Space complexity

**O(M² + n)**: two `int` arrays of the size of the board. For M = 4,000 that is about 128 MB.

#### The bridge to the next approach

> "For a billion, no table will do. But the table shows clear slopes: 2 moves per 4 squares along the edge, 2 moves per 3 diagonal steps. Where do they come from? A move changes the coordinates by 1 and 2. So the larger one shrinks by at most 2, and the sum by at most 3. These are limits that no path can beat. Perhaps the knight always reaches them."

### Approach 3: A formula with three exceptions (recommended)

#### What I say out loud

> "Let a be the larger and b the smaller coordinate, from 0. I need at least a / 2 moves, because a shrinks by at most 2. I need at least (a + b) / 3 moves, because the sum shrinks by at most 3. And each move changes the sum by an odd number, so the number of moves has the parity of a + b. The answer is the smallest number that respects all three. Near the corner, the edge gets in the way: three squares need more."

#### Intuition

Which limit counts depends on the direction.

```text
far to the side:  b small             near the diagonal:  a and b similar

every move goes 2 to the left,        moves take turns:
once up, once down:                   (-2,-1), (-1,-2), (-2,-1), ...

(8,0) (6,1) (4,0) (2,1) (0,0)         (6,6) (4,5) (3,3) (1,2) (0,0)

a / 2 = 4 moves                       (a + b) / 3 = 4 moves
```

On the left, going faster towards the corner is impossible, because no move takes more than 2 from a. On the right, every move takes 3 from the sum.

**The parity rule.** Each move changes a + b by +3, +1, −1 or −3. All are odd. So after an even number of moves the sum has kept its parity. The corner has the sum 0. So an even sum needs an even number of moves, an odd sum an odd number. On a chessboard you see the same thing as colours: a knight changes the colour with every move.

**The exceptions** (from 0): (1, 0) needs 3 where the formula says 1, (1, 1) needs 4 instead of 2, and (2, 2) needs 4 instead of 2. The same holds for (0, 1).

#### Algorithm

1. a = max(x, y) − 1, b = min(x, y) − 1.
2. If a = 1: return 3 for b = 0 and 4 for b = 1. If a = b = 2: return 4.
3. `least` = the larger of ⌈a / 2⌉ and ⌈(a + b) / 3⌉. (⌈ ⌉ means rounded up.)
4. If `least` and a + b do not have the same parity, add 1.
5. Return `least`.

#### Why it is correct

Call the result of steps 3 and 4 f(a, b). The proof has two directions. One of them needs a small table.

**No path is shorter than f (proved).** One move lowers the larger coordinate by at most 2 and the sum by at most 3, and the parity rule holds for every path. So the number of moves is at least ⌈a / 2⌉, at least ⌈(a + b) / 3⌉, and has the parity of a + b. f is the smallest number with these three properties.

**A path with f moves exists, for a ≥ 5 (proved).** I show one move that lowers f by 1 and stays on the board:

- If b ≥ 1: go to (a − 2, b − 1). The sum falls by 3. If a > b, then a − 2 is still at least b − 1, so the larger coordinate falls by 2. Both limits fall by 1. If a = b, the larger coordinate is now a − 1. Then ⌈(a − 1) / 2⌉ is at most ⌈2a / 3⌉ − 1 for a ≥ 5, so the larger limit still falls by at least 1.
- If b = 0: go to (a − 2, 1). The larger coordinate falls by 2. The sum falls only by 1, but ⌈(a − 1) / 3⌉ is at most ⌈a / 2⌉ − 1 for a ≥ 5.

In all cases, the larger limit falls by at least 1, and the parity of the sum changes. So f − 1 respects all rules for the new square, and the new f is at most f − 1. It cannot be less, or the lower limits would be broken. The new square still has a larger coordinate of at least 3, so it is none of the exceptions. Repeat this until a is 3 or 4.

**The squares with a ≤ 4 (checked one by one).** There are 15 of them. I computed the real distances with a search and compared:

| (a, b) | real | f | | (a, b) | real | f |
|---|---|---|---|---|---|---|
| (0,0) | 0 | 0 | | (3,2) | 3 | 3 |
| **(1,0)** | **3** | **1** | | (3,3) | 2 | 2 |
| **(1,1)** | **4** | **2** | | (4,0) | 2 | 2 |
| (2,0) | 2 | 2 | | (4,1) | 3 | 3 |
| (2,1) | 1 | 1 | | (4,2) | 2 | 2 |
| **(2,2)** | **4** | **2** | | (4,3) | 3 | 3 |
| (3,0) | 3 | 3 | | (4,4) | 4 | 4 |
| (3,1) | 2 | 2 | | | | |

The search is exact here: a path of at most 4 moves cannot go beyond coordinate 8, so a board of 9 × 9 contains every path that matters.

**What this means.** The rule is proved for all squares, if you accept the 15 values of the search. In addition, I compared the formula with a search on all squares with coordinates up to 200, and found no other exception. That comparison is a test, not a part of the proof. **What I could not test:** CSES does not publish small test files for this problem, so this page's programs were checked against searches of my own, not against official data.

**The 30-second version to say to the interviewer:**

> "A move takes at most 2 from the larger coordinate and at most 3 from the sum, and it flips the parity of the sum. That gives a lower bound. For squares that are not close to the corner, there is always a move that lowers this bound by one, so the bound is reached. Close to the corner I checked the squares with a search. Three of them need two more moves, because the edge of the board is in the way."

#### Dry run

| Question | a | b | ⌈a / 2⌉ | ⌈(a + b) / 3⌉ | larger | Parity of a + b | Answer |
|---|---|---|---|---|---|---|---|
| 1 1 | 0 | 0 | 0 | 0 | 0 | even, fits | 0 |
| 2 3 | 2 | 1 | 1 | 1 | 1 | odd, fits | 1 |
| 4 1 | 3 | 0 | 2 | 1 | 2 | odd, does not fit | 3 |
| 42 1337 | 1336 | 41 | 668 | 459 | 668 | odd, does not fit | 669 |
| 2 2 | 1 | 1 | – | – | – | exception | 4 |

And one far square step by step, to see the proof at work. The square `8 5` is (7, 4) from 0:

| Square (a, b) | f | Move |
|---|---|---|
| (7, 4) | 5 | (−2, −1) |
| (5, 3) | 4 | (−2, −1) |
| (3, 2) | 3 | table: real distance 3 |

So the answer is 5.

#### Java code

```java title="Approach 3: a formula with three exceptions (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int n = next(in); n > 0; n--) {
            out.append(moves(next(in) - 1, next(in) - 1)).append('\n');
        }
        System.out.print(out);
    }

    /** The fewest moves between (x, y) and the corner (0, 0). */
    static int moves(int x, int y) {
        int a = Math.max(x, y), b = Math.min(x, y);
        if (a == 1) {
            return b == 0 ? 3 : 4;               // next to the corner: the formula says 1 and 2
        }
        if (a == 2 && b == 2) {
            return 4;                            // the formula says 2
        }
        int byLongSide = (a + 1) / 2;            // a shrinks by at most 2 per move
        int bySum = (a + b + 2) / 3;             // a + b shrinks by at most 3 per move
        int least = Math.max(byLongSide, bySum);
        if ((least - a - b) % 2 != 0) {
            least++;                             // the number of moves has the parity of a + b
        }
        return least;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`(a + 1) / 2` and `(a + b + 2) / 3` are the usual ways to round up with integer division.

Look at the parity test: `(least - a - b) % 2 != 0`. The value in the brackets is often negative, and in Java the remainder is then 0 or −1. The comparison with 0 works for both signs. `== 1` would not. And I subtract, because the sum `least + a + b` can be about 2.67 · 10^9, which is too large for an `int`.

#### Time complexity

**O(1)** per question, so **O(n)** in total. Reading 200,000 numbers is the largest part of the work. This is optimal, since every question must be read.

#### Space complexity

**O(1)** besides the output, which is collected in one text of at most about 1 MB.

## 5. Comparison table

n = questions, M = largest coordinate.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search per question (too slow) | O(n · M²) | O(n · M²) | O(M²) |
| 2. One search from the corner (too slow) | O(M² + n) | O(M² + n) | O(M² + n) |
| 3. Formula (recommended) | O(n) | O(n) | O(1) besides the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search per question | Follows the rules of the game; can handle blocked squares | The board grows with the square of the distance | Small boards |
| 2. One search from the corner | Exact table for many questions | Needs the whole board in memory | Coordinates up to a few thousand, and to check a formula |
| 3. Formula | Instant for any distance | Must be derived and checked; the exceptions are easy to miss | Here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, together with the way that leads to it. Nobody is expected to know the formula. Show the search first, then the two limits and the parity, then compare.

**If you don't finish the proof,** say exactly that: "I have proved that no path is shorter. I have only tested that this bound is reached, on 40,000 squares." This is an honest and good answer.

**A middle way:** walk the far part with a rule and use a table near the corner. That is correct too, if the far part is skipped in one calculation instead of step by step. The formula is shorter.

**When to stop:** when formula and search agree on some hundred rows and columns.

## 7. Interview script: code it and test it

### What I say while coding

> "I subtract 1 first, and then I use only a and b with a ≥ b. The board is symmetric, so I can swap rows and columns."

> "The exceptions come first. For a = 1 there are two squares, and then (2, 2)."

> "I round up with integers, not with `Math.ceil` and doubles."

> "The parity: I subtract instead of adding, so nothing overflows, and I compare with `!= 0`, because Java's remainder can be negative."

### Testing out loud

**Normal case, `42 1337`:** a = 1336, b = 41. Half of a is 668. A third of the sum is 459. 668 is even and the sum 1377 is odd, so 669. This is the official answer. Correct.

**Corner, `1 1`:** a = b = 0. Both limits are 0, the parity fits. Answer 0. Correct.

**Neighbours, `2 1` and `1 2`:** both have a = 1 and b = 0. Answer 3, with the way (1, 3), (3, 2), (1, 1) from (2, 1). Correct.

**`2 2`:** a = b = 1. Answer 4. Correct, see the drawing in Approach 1.

**`3 3`:** a = b = 2. Answer 4, for example over (4, 5), (5, 3), (3, 2). Without the exception the formula gives 2. Correct.

**Far corner, `1000000000 1000000000`:** a = b = 999,999,999. Half is 500,000,000. The sum is 1,999,999,998, and a third of it is 666,666,666. That is even, like the sum. Answer 666,666,666. The largest intermediate value is a + b + 2 = 2,000,000,000, which fits into an `int`. Correct.

**Far along the edge, `1000000000 1`:** a = 999,999,999, b = 0. Half, rounded up, is 500,000,000, which is even, but the sum is odd. Answer 500,000,001. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Where does the board end? Limits |
| Search | 6 min | BFS, why it cannot work for 10^9 |
| Table | 6 min | First 8 rows, look at the slopes |
| Lower limits | 7 min | 2 per move, 3 per move, parity |
| Exceptions | 5 min | Compare near the corner |
| Code | 5 min | Eight lines and the parity test |
| Trace | 5 min | Example 1, `2 2`, the far corner |
| Proof and follow-ups | 7 min | A move that lowers the limit |

**Where the time should go:** the lower limits. They explain the formula, and the formula is then easy to write.

**If you get stuck:**

1. Print the table with a search. Reading patterns from it is legitimate.
2. Look only at the first row, then only at the diagonal.
3. If your formula is off by one in many places, you forgot the parity.
4. If it is off by two in three places, you found the exceptions.

## 9. Interviewer challenges

### About correctness

#### How do you know that there are no other exceptions far away?

**What they are testing:** whether you confuse testing and proving.

**How to reason:** show a step from each far square to a nearer one.

**What I say:** "From every square with a ≥ 5 I have a concrete move that lowers the bound by exactly one, stays on the board, and leads to a square with a larger coordinate of at least 3. So by repeating it I arrive at a square with a equal to 3 or 4. Those I checked one by one, and the bound is exact there. So the bound is exact for all far squares."

**Nuance:** testing up to some limit is strong evidence, but not a proof. The table of 15 squares is a proof for these squares, because a search on a board that is large enough is exact.

#### Why do exactly these squares need more moves?

**What they are testing:** whether you can explain an exception and not only list it.

**How to reason:** look at the paths that would reach the bound, and see where they go.

**What I say:** "For (1, 1), two moves would be enough on a board without edges: for example over (−1, 2). All such paths leave the board. For (1, 0) and (2, 2) the bound itself is not reached on any board: no single move leads from (1, 0) to (0, 0), and no two moves from (2, 2) to (0, 0)."

**Nuance:** I compared both boards with a search for all squares with coordinates below 100. (1, 1) is the only one where the edge makes a difference.

### About the code

#### Is `int` enough?

**What they are testing:** overflow awareness.

**How to reason:** find the largest intermediate value.

**What I say:** "a + b + 2 is at most 2,000,000,000, and an `int` holds 2,147,483,647. In the parity test I subtract, so the values stay above about −1.4 billion. If I added `least` to the sum, I'd get up to 2.67 billion, and that overflows."

**Nuance:** an overflow does not change the parity, so `(least + a + b) % 2 != 0` would still work by luck. With `% 2 == 1` it fails: for `1000000000 999999999` that version printed 666666666 instead of 666666667.

## 10. Follow-up questions the interviewer might ask

**"The board has no edges at all."**
Use the absolute values of the coordinate differences. The same formula holds with two exceptions instead of three: (1, 0) → 3 and (2, 2) → 4. (1, 1) then needs 2, which is what the formula says. O(1) per question.

**"The goal is any square (p, q), not the corner."**
Without edges: use |x − p| and |y − q| in the formula. On this board, a goal near the edge needs care, because paths may be blocked by the edge. You would again compare with a search for squares near the corner. O(1) per question.

**"Print the path."**
Use the moves from the proof until a ≤ 4, then a stored table of next moves. O(length of the path) time, which can be 666 million moves. So this is only possible for small distances.

**"Some squares are blocked."**
Then there is no formula. If the board is small, search it: O(M²). See [[cses-monsters|Monsters]] or [[cses-labyrinth|Labyrinth]] for searches with walls.

**"The piece moves 1 and 3 squares instead of 1 and 2."**
The limits become a / 3 and (a + b) / 4. But this piece never changes the colour of its square, so it can only reach squares with an even sum. The exceptions have to be found again with a search.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using one limit only.** (a + b) / 3 alone gives 459 for `42 1337`, and a / 2 alone gives 500,000,000 for the far corner.
- **Forgetting the parity.** `4 1` would become 2, and `42 1337` would become 668.
- **Trusting the official example for the exceptions.** It contains none of them.
- **Presenting the formula as proved after a test.** Say which part is which.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Leaving out the exceptions
> Without them, `2 1` prints `1`, `2 2` prints `2` and `3 3` prints `2`. The official example still passes.

> [!MISTAKE] Testing the parity with `== 1`
> In Java, −1 % 2 is −1, not 1. With `(least - a - b) % 2 == 1` the parity is never corrected: `4 1` prints `2` and `42 1337` prints `668`.

- **Not subtracting 1:** `1 1` prints `4`, because the program takes it for the square (1, 1) from 0.
- **A board that is too small in the search:** with a side of max + 1, the question `4 1` gives `5` instead of `3`, because the short way over (5, 3) does not fit.
- **Rounding down:** `a / 2` instead of `(a + 1) / 2`. For example (3, 0) would get the limit 1.

## 12. Pattern recognition

**The pattern:** find a formula with the help of a search. First compute small cases exactly. Then find limits that hold for every path. Then show that they are reached, and list where they are not.

**Signals in the problem statement:**

- Coordinates up to 10^9 and many questions, for something that a search could solve on a small board.
- A regular structure without obstacles.
- An official example with a large answer that is close to half of a coordinate.

**Related problems in this list:**

- [[cses-knight-moves-grid|Knight Moves Grid]]: the same distances for a small board, by search.
- [[cses-two-knights|Two Knights]]: also a formula that comes from looking at the moves near the edge.
- [[cses-josephus-queries|Josephus Queries]]: many questions with huge numbers, where a simulation of the small case shows the rule.
- [[cses-swap-game|Swap Game]]: a minimum number of moves where a search is the answer.

**Takeaway:** a search that is too slow for the task can still be the best tool for finding and checking the fast rule.

## 13. 60-second revision card

**Key insight:** counted from 0 with a ≥ b, one move lowers a by at most 2, lowers a + b by at most 3, and changes the parity of a + b. The answer is the smallest number that respects this, with three exceptions near the corner.

**Invariant:** from every square with a ≥ 5 there is a move that lowers the bound by exactly 1.

**Complexity:** O(1) per question.

**Code skeleton:**

```java title="The formula, compact"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        StringBuilder out = new StringBuilder();
        for (int n = in.nextInt(); n > 0; n--) {
            int x = in.nextInt() - 1, y = in.nextInt() - 1;
            int a = Math.max(x, y), b = Math.min(x, y);
            int m = Math.max((a + 1) / 2, (a + b + 2) / 3);
            if ((m - a - b) % 2 != 0) m++;
            if (a == 1) m = 3 + b;               // (1, 0) and (1, 1)
            if (a == 2 && b == 2) m = 4;
            out.append(m).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Subtract 1 first.
- Exceptions, from 0: (1, 0) → 3, (1, 1) → 4, (2, 2) → 4.
- Take the larger limit, then fix the parity.
- `% 2 != 0`, not `== 1`. Subtract, do not add.

**What to say in one breath:** "Counted from the corner, I need at least half of the larger coordinate and at least a third of the sum, rounded up, and the parity of the sum. That bound is reached for all squares except three near the corner, where I need 3, 4 and 4 moves. I proved the bound, I have a move that lowers it by one for far squares, and I checked the near squares with a search."
