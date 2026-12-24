---
problemId: cses-moving-robots
title: Moving Robots
source: cses
sourceUrl: https://cses.fi/problemset/task/1726
difficulty: medium
patterns: [mathematics, dynamic-programming, grid, matrix-exponentiation]
relatedLessons: [a11-grid-dp, a2-matrix, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A chessboard has 8 × 8 squares. At the start, one robot stands on each of the 64 squares. Then there are k turns. In each turn, every robot moves one step left, right, up or down. It never leaves the board: it picks one of the directions that are possible from its square, all with the same chance. The robots ignore each other, and many of them can stand on the same square.

After k turns, some squares are empty. How many are empty on average? Print this number with six digits after the point.

**Example 1** (the CSES example)

```text
Input     Output
10        23.120740
```

After ten turns, about 23 of the 64 squares are empty on average.

**Example 2** (an extra example)

```text
Input     Output
1         19.673611
```

Look at a corner after one turn. Only the robots from its two neighbours can come there. Each of them has three possible directions, so it goes to the corner in one of three cases. The corner stays empty if both choose something else: 2/3 · 2/3 = 4/9 of the cases.

**What the problem statement guarantees**

- 1 ≤ k ≤ 100.
- The robots move independently of each other.
- The answer is rounded to six decimal places, "rounding half to even".
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The input is only one number, but 64 robots sound like far too many cases. The art is to look at them in the right order.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Take a board with 2 × 2 squares and one turn. List all 16 cases and count the empty squares.
3. Take one robot in the corner of the large board. Where can it be after two turns, and how likely is each square?
4. Find a plan for all robots and all squares.
5. Test with k = 1 and k = 2, and compare with the example k = 10.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Don't look at the whole board at once. Take one single square. What must every robot do so that this square is empty at the end?

> [!HINT] Hint 2: the kind of tool you need
> The robots are independent, so for one square you may multiply over the robots. The average number of empty squares is the sum over the 64 squares, by linearity of expectation. For one robot, keep a table with the probability of each square and update it turn by turn.

> [!HINT] Hint 3: almost the whole plan
> For each of the 64 robots, start with a board that has 1 on its square and 0 elsewhere. In each turn, every square gives its probability in equal parts to its 2, 3 or 4 neighbours. After k turns, multiply (1 − probability of the robot) over all robots, separately for each square. The sum of these 64 products is the answer.

**Check yourself before revealing the walkthrough**

- [ ] k = 1 gives 19.673611
- [ ] k = 2 gives 21.280980
- [ ] k = 10 gives 23.120740
- [ ] I know why a robot in a corner divides by 2, and not by 4
- [ ] I can say where I use independence, and where I don't need it

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each robot chooses only among the possible directions. So in a corner there are 2 choices, at another edge square 3, and inside 4. All with the same probability?

**Interviewer:** Yes. The robot never stays where it is, and it never tries to leave the board.

**Me:** And several robots on one square don't disturb each other?

**Interviewer:** No. They are independent.

**Me:** Let me make it smaller: a board of 2 × 2 squares and one turn. Each robot has two choices, so there are 2 · 2 · 2 · 2 = 16 cases. If I count the empty squares in each case, 4 cases have none, 8 cases have one, and 4 cases have two. That's 8 + 8 = 16 empty squares in 16 cases, so 1 on average.

```text
the board         who can come to square A?

  A  B            the robot from B  with probability 1/2
  C  D            the robot from C  with probability 1/2

P(A is empty) = 1/2 * 1/2 = 1/4         four squares:  4 * 1/4 = 1
```

**Me:** I get the same 1 if I look at each square alone and add up. That's much less work.

**Interviewer:** But the squares aren't independent. If A is empty, both robots went to D.

**Me:** Right, A and D are never empty at the same time. But I only *add* the four numbers, and I don't multiply them. For adding, independence isn't needed.

**Interviewer:** Good. Keep that in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| The board is always 8 × 8 | 64 robots and 64 squares. Work of 64 · 64 per turn is tiny. |
| k ≤ 100 | One robot has up to 4^100 paths. I can't list them, but I can go turn by turn. |
| The robots are independent | For one square, I may multiply the probabilities of the robots. |
| Six decimals, half to even | I should check how close the results are to a rounding border. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only possible directions are chosen, all equally likely | I divide by the number of neighbours: 2, 3 or 4. |
| Robots never stay in place | After one turn, a robot is never on its own starting square. |
| All robots move at the same time and don't block each other | I can follow each robot on its own board. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| "Expected number" is the average over all possible developments, weighted by their probability | This is the usual meaning of the word. |
| Only the board after the last turn counts | The statement asks for the empty squares after k turns. |

### Edge cases I will keep in mind

- k = 1, which I can check by hand.
- k = 2: some robots are back at their start.
- An odd and an even number of turns.
- The largest k.

## 4. Think out loud: from first idea to best solution

> "All 64 robots together have an enormous number of developments. So I split twice. By linearity, I look at each square alone. By independence, I look at each robot alone. What remains is one question: with which probability is one robot on one square after k turns? First I follow all its paths, then I use a table."

Both approaches below share the same plan, so I explain it here once.

**Step 1: split by squares.** For each square s, let the counter X_s be 1 if s is empty at the end, and 0 otherwise. The number of empty squares is the sum of the 64 counters. The expected value of a sum is the sum of the expected values. This is **linearity of expectation**, and it holds even if the counters influence each other. The expected value of a 0/1 counter is the probability of the 1. So

expected number of empty squares = sum over all squares of P(square is empty).

**Step 2: split by robots.** A square is empty if robot 1 is not there *and* robot 2 is not there, and so on. The robots are **independent**: knowing one robot's path tells nothing about the others. For independent things, "and" means multiply. So

P(s is empty) = product over all robots of (1 − P(this robot is on s)).

```mermaid title="Two splits, and where each rule is used"
flowchart TD
    A["average number of empty squares"] -->|"add 64 squares: linearity, no independence needed"| B["P(square s is empty)"]
    B -->|"multiply 64 factors: the robots are independent"| C["1 - P(robot is on s)"]
    C -->|"one robot alone on the board"| D["at[robot][r][c]"]
```

Notice that the two rules are used at different places. Mixing them up is the main danger of this problem. The rules are explained from the beginning on [[cses-dice-probability|Dice Probability]] and [[cses-candy-lottery|Candy Lottery]].

### Approach 1: Follow every path of each robot (too slow)

#### What I say out loud

> "I take one robot and try all its paths with a recursion. Each path has a probability, the product of 1 divided by the number of choices at each step. At the end of a path, I add its probability to the square where it ends."

#### Intuition

The robot from the corner (0,0) with k = 2 has six paths:

```mermaid title="All paths of the corner robot for k = 2"
flowchart TD
    A["(0,0): 1"] -->|"1/2"| B["(0,1): 1/2"]
    A -->|"1/2"| C["(1,0): 1/2"]
    B -->|"1/3"| D["(0,2): 1/6"]
    B -->|"1/3"| E["(0,0): 1/6"]
    B -->|"1/3"| F["(1,1): 1/6"]
    C -->|"1/3"| G["(1,1): 1/6"]
    C -->|"1/3"| H["(2,0): 1/6"]
    C -->|"1/3"| I["(0,0): 1/6"]
```

Notice that (1,1) and (0,0) appear twice. Two different paths can't both happen, so their probabilities are added: 1/6 + 1/6 = 1/3.

#### Algorithm

1. For each robot, call `tryAll` with its square, k steps left and the probability 1.
2. If no step is left, add the probability to `end[r][c]`.
3. Otherwise divide the probability by the number of possible directions, and go on in each of them.
4. For each square, multiply the 64 factors 1 − `at[robot][r][c]`. Add up the 64 products.

#### Why it is correct

The recursion goes through each path once. The probability of a path is the product of its choices, since each choice is made without looking at the earlier ones. A robot is on a square at the end if one of the paths to this square happened. Different paths exclude each other, so adding is right. The rest are the two splits from above.

#### Dry run

The robot from (0,0) with k = 2, in the order of the program (right, left, down, up):

| Path | Probability | `end` afterwards |
|---|---|---|
| (0,0) (0,1) (0,2) | 1 · 1/2 · 1/3 = 0.166667 | (0,2): 0.166667 |
| (0,0) (0,1) (0,0) | 0.166667 | (0,0): 0.166667 |
| (0,0) (0,1) (1,1) | 0.166667 | (1,1): 0.166667 |
| (0,0) (1,0) (1,1) | 0.166667 | (1,1): 0.333333 |
| (0,0) (1,0) (2,0) | 0.166667 | (2,0): 0.166667 |
| (0,0) (1,0) (0,0) | 0.166667 | (0,0): 0.333333 |

For k = 2, all 64 robots together have 808 paths. The program prints `21.280980`.

#### Java code

```java title="Approach 1: follow every path (only for small k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int SIZE = 8;
    static final int[] DR = {0, 0, 1, -1}, DC = {1, -1, 0, 0};

    public static void main(String[] args) throws IOException {
        int k = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());

        double[][][] at = new double[SIZE * SIZE][SIZE][SIZE];  // at[robot][r][c] = P(it ends here)
        for (int robot = 0; robot < SIZE * SIZE; robot++) {
            tryAll(robot / SIZE, robot % SIZE, k, 1, at[robot]);
        }
        System.out.println(sixDecimals(expectedEmpty(at)));
    }

    /** Follows every path from here. The path so far has this probability. */
    static void tryAll(int r, int c, int left, double chance, double[][] end) {
        if (left == 0) {
            end[r][c] += chance;                            // one more path that ends here
            return;
        }
        double each = chance / directions(r, c);
        for (int d = 0; d < 4; d++) {
            int nr = r + DR[d], nc = c + DC[d];
            if (inside(nr, nc)) tryAll(nr, nc, left - 1, each, end);
        }
    }

    /** In how many directions a robot on this square can move. */
    static int directions(int r, int c) {
        int count = 0;
        for (int d = 0; d < 4; d++) if (inside(r + DR[d], c + DC[d])) count++;
        return count;
    }

    static boolean inside(int r, int c) {
        return r >= 0 && r < SIZE && c >= 0 && c < SIZE;
    }

    /** The expected number of empty squares: add up P(square is empty) over all squares. */
    static double expectedEmpty(double[][][] at) {
        double sum = 0;
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                double empty = 1;                           // P(no robot is here)
                for (double[][] robot : at) empty *= 1 - robot[r][c];
                sum += empty;
            }
        }
        return sum;
    }

    /** The value with six decimals. No k from 1 to 100 gives a tie, so "half goes up" is safe. */
    static String sixDecimals(double value) {
        long units = (long) (value * 1_000_000 + 0.5);      // the nearest number of millionths
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

#### Time complexity

**O(s · 4^k)** with s = 64 robots. The exact number is a bit smaller, because of the edges: 149,560 paths for k = 6 and 29,131,960 for k = 10. For k = 100 it's impossible.

#### Space complexity

**O(s²)** for the 64 boards, and O(k) for the recursion.

#### The bridge to the next approach

> "Two paths that end on (1,1) after two turns continue in the same way. Still, I follow both of them. I don't need to know how the robot got there. It's enough to know how likely each square is now. So I update a whole board once per turn."

### Approach 2: One board of probabilities per robot (recommended)

#### What I say out loud

> "For each robot I keep a board with the probability of each square. At the start, it's 1 on its own square. In a turn, each square gives its probability in equal parts to its neighbours. After k turns, I multiply over the robots and add over the squares."

#### Intuition

It's the idea from [[cses-dice-probability|Dice Probability]], with squares instead of sums. Here is the upper left part of the board for the robot from the corner:

```text
before          after 1 turn       after 2 turns      after 3 turns

1    0    0     0    1/2  0        1/3  0    1/6      0      0.306  0
0    0    0     1/2  0    0        0    1/3  0        0.306  0      0.139
0    0    0     0    0    0        1/6  0    0        0      0.139  0
```

(After three turns there is also 0.056 on each of the squares (0,3) and (3,0).)

Notice the zeros. They look like the colours of a chessboard. Each step changes the colour of the square. So after an even number of turns, the robot is on a square of its starting colour.

#### Algorithm

1. For each of the 64 robots: make a board with a 1 on the robot's square.
2. Do k times: `board = move(board)`. In `move`, each square divides its value by the number of its neighbours and adds this part to each of them, on a new board.
3. For each square, multiply 1 − `at[robot][r][c]` over all robots.
4. Add up the 64 products, round to millionths and print.

#### Why it is correct

**Invariant:** after t turns, `board[r][c]` is the probability that this robot is on (r, c). At the start that's true. In the next turn, the robot comes to a square from exactly one neighbour. "It was on the neighbour *and* chose this direction" has the probability board[neighbour] / directions(neighbour). The different neighbours exclude each other, so the parts are added.

After that, the two splits from the beginning of this section give the answer.

**Is a `double` exact enough?** The input has only 100 possible values, so I checked them all against exact fractions. No answer is a tie. The closest one is still 4 · 10^-9 away from a rounding border, and the error of the `double` is about 10^-14. All 100 outputs are right. So the rule "half to even" is never needed here.

In short, for the interviewer: "I add the probability of 'empty' over the squares. That's linearity, and the squares may depend on each other. For one square, I multiply over the robots, because they are independent. And one robot's probabilities come from a simulation that spreads the probability turn by turn."

#### Dry run

k = 1. First, `move` for the robot from (0,0): the square (0,0) has 2 directions, so (0,1) and (1,0) get 0.5 each. All other robots work the same way. Then the products:

| Kind of square | How many | Factors that are not 1 | P(empty) |
|---|---|---|---|
| corner, such as (0,0) | 4 | from (0,1): 2/3, from (1,0): 2/3 | 0.444444 |
| next to a corner, such as (0,1) | 8 | from (0,0): 1/2, from (0,2): 2/3, from (1,1): 3/4 | 0.250000 |
| other edge squares, such as (0,2) | 16 | 2/3, 2/3, 3/4 | 0.333333 |
| (1,1) and the like | 4 | 2/3, 2/3, 3/4, 3/4 | 0.250000 |
| next to the edge, such as (1,2) | 16 | 2/3, 3/4, 3/4, 3/4 | 0.281250 |
| the 16 squares in the middle | 16 | 3/4 four times | 0.316406 |

The sum is 1.777778 + 2 + 5.333333 + 1 + 4.5 + 5.0625 = 19.673611. The program prints `19.673611`.

For k = 2, the upper left quarter of the values P(empty) is this. The other quarters are mirror images.

```text
0.438957   0.341073   0.351852   0.375309
0.341073   0.235661   0.291869   0.298502
0.351852   0.291869   0.324683   0.332062
0.375309   0.298502   0.332062   0.339609
```

The sum over all 64 squares is 21.280980.

#### Java code

```java title="Approach 2: one board of probabilities per robot"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int SIZE = 8;
    static final int[] DR = {0, 0, 1, -1}, DC = {1, -1, 0, 0};

    public static void main(String[] args) throws IOException {
        int k = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());

        double[][][] at = new double[SIZE * SIZE][][];      // at[robot][r][c] = P(it is here)
        for (int robot = 0; robot < SIZE * SIZE; robot++) {
            double[][] board = new double[SIZE][SIZE];
            board[robot / SIZE][robot % SIZE] = 1;          // before the first move
            for (int turn = 1; turn <= k; turn++) board = move(board);
            at[robot] = board;
        }
        System.out.println(sixDecimals(expectedEmpty(at)));
    }

    /** The probabilities of one robot after one more move. */
    static double[][] move(double[][] board) {
        double[][] next = new double[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                double each = board[r][c] / directions(r, c);
                for (int d = 0; d < 4; d++) {
                    int nr = r + DR[d], nc = c + DC[d];
                    if (inside(nr, nc)) next[nr][nc] += each;
                }
            }
        }
        return next;
    }

    /** In how many directions a robot on this square can move. */
    static int directions(int r, int c) {
        int count = 0;
        for (int d = 0; d < 4; d++) if (inside(r + DR[d], c + DC[d])) count++;
        return count;
    }

    static boolean inside(int r, int c) {
        return r >= 0 && r < SIZE && c >= 0 && c < SIZE;
    }

    /** The expected number of empty squares: add up P(square is empty) over all squares. */
    static double expectedEmpty(double[][][] at) {
        double sum = 0;
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                double empty = 1;                           // P(no robot is here)
                for (double[][] robot : at) empty *= 1 - robot[r][c];
                sum += empty;
            }
        }
        return sum;
    }

    /** The value with six decimals. No k from 1 to 100 gives a tie, so "half goes up" is safe. */
    static String sixDecimals(double value) {
        long units = (long) (value * 1_000_000 + 0.5);      // the nearest number of millionths
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

#### Time complexity

**O(k · s²)** with s = 64 squares. For each robot and turn, the program visits 64 squares and four directions each. For k = 100 that is 64 · 100 · 64 · 4 = 1.6 million steps for the moves, and about the same again for counting the directions.

#### Space complexity

**O(s²)**: 64 boards with 64 numbers, about 32 KB. You could multiply each finished board into one board of products and forget it. Then O(s) is enough, as in the skeleton at the end.

#### The bridge to the alternative

> "k = 100 is easy. If k were 10^18, I couldn't go turn by turn. But every turn does the same thing. So I could first compute what two turns do, then four, then eight."

### Alternative: Doubling the number of turns

#### What I say out loud

> "I write one turn as a table with 64 rows and 64 columns: the probability to go from one square to another. Two turns are this table multiplied by itself. So I square it again and again, and take the powers of two that k consists of."

#### Intuition

To go from a square to another in ten turns, you are on some middle square after two turns. So

P(from → to in 10) = sum over middle of P(from → middle in 2) · P(middle → to in 8).

This is a matrix product. "And then" is a multiplication, and the different middle squares exclude each other, so they are added. [[cses-throwing-dice|Throwing Dice]] and [[cses-exponentiation|Exponentiation]] explain the method. It is worth it if k is huge.

#### Algorithm

1. `power` is the table for one turn, `result` the table for zero turns: every robot stays.
2. While k > 0: if k is odd, `result = result · power`. Then `power = power · power` and halve k.
3. `result[robot][square]` is what `at` was before. Multiply over the robots, add over the squares.

#### Why it is correct

`power` always describes 1, 2, 4, … turns, by the sum over the middle square. The chosen powers add up to k, as in the binary form of k.

#### Dry run

k = 10, which is 1010 in binary. The column "corner" is the probability that the robot from the corner is in the corner.

| k | Odd? | `result` stands for | corner in `result` | `power` afterwards | corner in `power` |
|---|---|---|---|---|---|
| 10 | no | 0 turns | 1.000000 | 2 turns | 0.333333 |
| 5 | yes | 2 turns | 0.333333 | 4 turns | 0.203704 |
| 2 | no | 2 turns | 0.333333 | 8 turns | 0.116575 |
| 1 | yes | 2 + 8 = 10 turns | 0.096439 | 16 turns | 0.063925 |

The sum of the products is 23.12073981…, and the program prints `23.120740`.

#### Java code

```java title="Alternative: doubling the number of turns"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int SIZE = 8, SQUARES = SIZE * SIZE;

    public static void main(String[] args) throws IOException {
        int k = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());

        double[][] power = oneMove();                       // the moves for 1, 2, 4, 8, ... turns
        double[][] result = new double[SQUARES][SQUARES];   // the moves for the turns taken so far
        for (int s = 0; s < SQUARES; s++) result[s][s] = 1; // zero turns: every robot stays
        while (k > 0) {
            if (k % 2 == 1) result = multiply(result, power);
            power = multiply(power, power);
            k /= 2;
        }

        double sum = 0;
        for (int square = 0; square < SQUARES; square++) {
            double empty = 1;                               // P(no robot is here)
            for (int robot = 0; robot < SQUARES; robot++) empty *= 1 - result[robot][square];
            sum += empty;
        }
        System.out.println(sixDecimals(sum));
    }

    /** table[from][to] = probability that one move goes from the one square to the other. */
    static double[][] oneMove() {
        double[][] table = new double[SQUARES][SQUARES];
        for (int from = 0; from < SQUARES; from++) {
            int neighbours = 0;
            for (int to = 0; to < SQUARES; to++) if (touch(from, to)) neighbours++;
            for (int to = 0; to < SQUARES; to++) if (touch(from, to)) table[from][to] = 1.0 / neighbours;
        }
        return table;
    }

    /** Do the two squares share a side? */
    static boolean touch(int s, int t) {
        return Math.abs(s / SIZE - t / SIZE) + Math.abs(s % SIZE - t % SIZE) == 1;
    }

    /** First the moves of x, then the moves of y. */
    static double[][] multiply(double[][] x, double[][] y) {
        double[][] product = new double[SQUARES][SQUARES];
        for (int from = 0; from < SQUARES; from++) {
            for (int middle = 0; middle < SQUARES; middle++) {
                for (int to = 0; to < SQUARES; to++) {
                    product[from][to] += x[from][middle] * y[middle][to];
                }
            }
        }
        return product;
    }

    /** The value with six decimals. No k from 1 to 100 gives a tie, so "half goes up" is safe. */
    static String sixDecimals(double value) {
        long units = (long) (value * 1_000_000 + 0.5);      // the nearest number of millionths
        return units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1);
    }
}
```

#### Time complexity

**O(s³ · log k)**. One multiplication has 64³ = 262,144 steps. For k = 100 there are 7 squarings and 3 further products, together 2.6 million steps. So it is not faster than Approach 2 here. For k = 10^18, it would be about 120 products.

#### Space complexity

**O(s²)** for a few tables with 4096 numbers.

## 5. Comparison table

s = number of squares, which is also the number of robots (64), k = number of turns. No approach uses random numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every path | O(s · 4^k) | O(s · 4^k) | O(s² + k) |
| 2. One board per robot | O(k · s²) | O(k · s²) | O(s²), possible with O(s) |
| Alternative: doubling | O(s³ · log k) | O(s³ · log k) | O(s²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every path | Shows what a probability of a path is | Stops at about k = 10 | To check the others |
| 2. One board per robot | Short, follows the story, fast enough | Work grows with k | The answer in an interview |
| Alternative: doubling | k can be enormous | More abstract, slower for k = 100 | If k is in the thousands or more |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The simulation is easy to write. The interesting part is to say why you add over the squares and multiply over the robots.

**Is it optimal?** No, but it is far below the limit. The board has symmetries: you can turn it and mirror it. So 10 starting squares are enough, and the other 54 boards are turned or mirrored copies. That saves a factor of about 6, and costs code in which you can make mistakes. For 1.6 million steps I would not do it. Say it as a remark.

**When another one is better in practice:** if you only need a rough number, let a computer throw random numbers. I tried it for k = 10: a million simulated games gave 23.1187, and the true value is 23.1207. Six correct decimals are out of reach this way, because for ten times the accuracy you need a hundred times the games.

**Where to stop:** after Approach 2. Mention the doubling if the interviewer asks about a large k.

## 7. Interview script: code it and test it

### What I say while coding

> "`at[robot][r][c]` is the probability that this robot is on this square. I number the robots from 0 to 63, so the start square is robot / 8 and robot % 8."

> "`move` makes a new board. I share the value of each square between its neighbours. The helper `directions` counts them: 2, 3 or 4."

> "For the empty squares I start with 1 and multiply (1 − probability) for each robot. Then I add this to the sum."

> "I multiply inside, over the robots, and add outside, over the squares. The other way round would be wrong."

### Testing out loud

**A case that I can check by hand, k = 1:** the six kinds of squares give 1.777778 + 2 + 5.333333 + 1 + 4.5 + 5.0625. It prints `19.673611`. Correct.

**Some robots are back, k = 2:** the robot from the corner is in the corner again with 1/3. The corner is empty with 0.438957. It prints `21.280980`, as in the official test. Correct.

**The example, k = 10:** the sum is 23.120739815…. It prints `23.120740`, with the zero at the end. Correct.

**Odd and even:** for k = 10, exactly 36 of the 64 factors of the corner square are exactly 1. 32 of these robots started on the other colour, so they can't be in the corner after an even number of turns. The other 4 started too far away: the opposite corner, for example, is 14 steps away. So 28 robots remain.

**The largest k, 100, and its neighbour 99:** they print `23.556866` and `23.556860`. The numbers hardly change any more, because after many turns it is almost forgotten where a robot started. Only the colour of its square is left.

**Official tests:** the site stores 12 CSES tests for this problem. Approach 2 and the alternative pass all of them. Approach 1 passes the 8 tests with k up to 10. I skipped it for k = 13, 15, 60 and 99.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Choices at the edge, no staying, independent robots |
| Small board | 5 min | 2 × 2 with 16 cases, the same answer square by square |
| Two splits | 8 min | Add over squares, multiply over robots, and why |
| Code | 11 min | `move`, products, sum, output |
| Test | 5 min | k = 1 by hand |
| Challenges and follow-ups | 10 min | Independence, symmetry, huge k |
| Reserve | 2 min | |

**Where the time should go:** into the two splits. If they are right, the rest is a small simulation.

**If you get stuck:**

1. Go back to the 2 × 2 board. Compute P(A is empty) from the list of 16 cases, and then as a product.
2. Forget 63 robots. Write the program for one robot and print its board after one and two turns.
3. If the sum of a robot's board is not 1, probability gets lost or doubled. Look at the number of directions first.

## 9. Interviewer challenges

### About the two rules

#### The squares are not independent. Why is your sum still right?

**What they are testing:** the main point of linearity of expectation.

**How to reason:** use the 2 × 2 board, where you can see everything.

**What I say:** "On the 2 × 2 board, A and its diagonal neighbour D are never empty at the same time. So they strongly depend on each other. But the average number of empty squares counts, over all cases, how often A is empty, how often B is empty, and so on. I may count these separately and add. Each is empty in 4 of 16 cases, together 16 of 16. The dependence changes how the empty squares are spread over the cases, but not their total."

**Nuance:** other questions do need the dependence. P(A and D are both empty) is 0 there, and not 1/4 · 1/4. And the expected value of the square of the number can't be computed from single squares either.

#### Can't you put all 64 robots on one board and simulate them together?

**What they are testing:** whether you know what information the sum of the boards loses.

**How to reason:** ask what the sum of the 64 probabilities on one square means.

**What I say:** "Then the number on a square is the expected number of robots there. That's linearity again, and it needs only one board. But I can't get P(empty) from it. For example, two robots with 1/2 each and one robot with 1 both give an expected number of 1. In the first case the square is empty with 1/4, in the second never. I need the separate factors."

**Nuance:** if you use 1 minus the expected number as P(empty), the sum over all squares is 64 − 64 = 0 for every k. If you use e to the minus expected number, you get 23.706 for k = 1 instead of 19.674. That's an approximation for many unlikely robots, and here the robots are few.

### About the board

#### Could you use the symmetry of the board?

**What they are testing:** whether you see structure, and whether you judge its value.

**How to reason:** a turned or mirrored board has the same rules.

**What I say:** "Yes. The board has 8 symmetries. Each starting square can be moved into a triangle with 10 squares. So I'd simulate 10 robots and copy the other boards by turning and mirroring. That makes the moves about six times cheaper. With 1.6 million steps, the plain version is already fast, so I prefer the shorter code."

**Nuance:** it isn't enough to use the symmetry only for the squares that you add at the end. For one target square, you still need all 64 robots.

#### Why not multiply by 1/4 always, and let the robot stay if the step is impossible?

**What they are testing:** whether you read the rule for the edges.

**How to reason:** compare with the statement.

**What I say:** "That would be a different game. Here a robot at the edge chooses only among the possible steps, so each has 1/2 or 1/3. In the other game, a robot in the corner would stay there with probability 1/2, and the numbers would be different."

**Nuance:** a similar bug is to divide by 4 and forget the rest. Then probability disappears at the edges. For k = 1 this prints `23.765625` instead of `19.673611` (verified).

## 10. Follow-up questions the interviewer might ask

**"k is up to 10^18."**
Use the alternative: squaring the 64 × 64 table. About 60 squarings and at most 60 further products of 262,144 steps each, so some 30 million steps. O(s³ log k) time, O(s²) space.

**"What is the expected number of squares with exactly one robot?"**
Linearity again. For one square with the probabilities p₁, …, p₆₄, go through the robots and keep two numbers: P(none so far) and P(exactly one so far). O(k · s²) time, O(s) space for this part.

**"The board is n × n, for a larger n."**
The moves cost O(k · n⁴), since there are n² robots and n² squares. For n = 100 and k = 100 that is 10^10, too slow. But a robot can't go further than k steps, and most of the boards are nearly the same. With the symmetry you save up to a factor of 8.

**"Some robots stand on the same square at the start, others are missing."**
Compute the board once per starting square, and use its factor once for each robot that starts there. The time stays the same: O(k · s²).

**"What is the probability that a given square is never visited?"**
This needs a different table: P(the robot is on (r, c) and has not visited the target). Whenever probability flows into the target, remove it. The rest at the end is the robot's P(never there). Multiply over the robots. The robot that starts on the target makes it 0. O(k · s²) for one target.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Multiplying over squares, or adding over robots.** Remember the sentence: empty means "not robot 1 *and* not robot 2 …", so the robots are multiplied. "How many squares" is a sum, so the squares are added.
- **Avoiding linearity because the squares depend on each other.** Then you would need all 64 robots together, and no computer can do that.
- **Computing the expected number of robots per square.** It loses the information that you need for "empty".
- **Believing that after many turns all squares are equally likely.** A square in the middle has more neighbours, so robots are there more often. For k = 100, a corner is empty with 0.561808, but a middle square with 0.312308.

### Implementation mistakes

> [!MISTAKE] Changing the board while reading it
> If `move` writes into the same board, a value moves on several times in one turn, and the old values are never removed. The "probabilities" grow above 1. k = 1 prints `-1.28614`, and for k = 10 the output is a meaningless number with 19 digits (verified).

- **Dividing by 4 everywhere.** k = 1 prints `23.765625`, and k = 10 prints `42.102603`, since the robots disappear at the edges (verified).
- **Forgetting the "1 −".** Then the product is the probability that *all* robots are on the square. k = 10 prints `0.000000` (verified).
- **Using one array for the squares and moving to index + 1 at the right edge.** From square 7, the robot would jump to square 8 in the next row. Check rows and columns separately.
- **Printing the plain `double`.** For k = 10, Java prints `23.120739815852044`, and the expected text is `23.120740`.

## 12. Pattern recognition

**The pattern:** "the expected number of objects with some property" is the sum of the probabilities, one per object. Each probability is computed alone, here with a table that is updated turn by turn.

**Signals in the problem statement:**

- "Expected number of …": use one yes/no question per object.
- "Independently": you may multiply for one object.
- A random walk on a small board, with a fixed number of steps.
- All objects together would be far too many cases.

**Related problems in this list:**

- [[cses-dice-probability|Dice Probability]]: the same table of probabilities in one dimension, with the rules from the beginning.
- [[cses-candy-lottery|Candy Lottery]]: expected values and linearity from the beginning.
- [[cses-inversion-probability|Inversion Probability]]: one yes/no question per pair.
- [[cses-throwing-dice|Throwing Dice]]: many equal steps with matrix powers.
- [[cses-grid-paths-i|Grid Paths I]]: counting paths on a board with a table.

**Takeaway:** add over the objects, and you never need to know how they influence each other. Multiply only over things that are independent.

## 13. 60-second revision card

**Key insight:** expected number of empty squares = sum over the squares of the product over the robots of (1 − P(robot is there)).

**Invariant:** after t turns, the board of a robot contains the probability of each square, and these numbers add up to 1.

**Complexity:** O(k · s²) time with s = 64, O(s) space if each board is multiplied into the products at once.

**Code skeleton:**

```java title="Moving Robots with one board per robot"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final int[] DR = {0, 0, 1, -1}, DC = {1, -1, 0, 0};

    public static void main(String[] args) {
        int k = new Scanner(System.in).nextInt();
        double[] empty = new double[64];                    // P(no robot so far ends on this square)
        Arrays.fill(empty, 1);
        for (int robot = 0; robot < 64; robot++) {
            double[] board = new double[64];
            board[robot] = 1;
            for (int turn = 1; turn <= k; turn++) board = move(board);
            for (int s = 0; s < 64; s++) empty[s] *= 1 - board[s];
        }
        double sum = 0;
        for (double chance : empty) sum += chance;
        long units = (long) (sum * 1_000_000 + 0.5);        // no ties are possible here
        System.out.println(units / 1_000_000 + "." + ("" + (1_000_000 + units % 1_000_000)).substring(1));
    }

    static double[] move(double[] board) {
        double[] next = new double[64];
        for (int s = 0; s < 64; s++) {
            int ways = 0;
            for (int d = 0; d < 4; d++) if (inside(s, d)) ways++;
            for (int d = 0; d < 4; d++) if (inside(s, d)) next[s + 8 * DR[d] + DC[d]] += board[s] / ways;
        }
        return next;
    }

    static boolean inside(int s, int d) {
        int r = s / 8 + DR[d], c = s % 8 + DC[d];
        return r >= 0 && r < 8 && c >= 0 && c < 8;
    }
}
```

**Main traps:**

- Divide by the number of possible directions, not by 4.
- Make a new board for each turn.
- Multiply over robots, add over squares.
- Use 1 − probability.

**What to say in one breath:** "By linearity, the answer is the sum of P(empty) over the 64 squares, although the squares depend on each other. The robots are independent, so P(empty) is the product of one minus the probability of each robot. For each robot I spread the probability over the board, turn by turn, in equal parts to the possible neighbours. That's 64 robots times 100 turns times 64 squares, a few million steps."
