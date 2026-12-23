---
problemId: cses-knight-s-tour
title: Knight's Tour
source: cses
sourceUrl: https://cses.fi/problemset/task/1689
difficulty: medium
patterns: [graphs, backtracking, hamiltonian-path, greedy, pruning]
relatedLessons: [a9-grid-search, a9-pruning, a8-euler-path, a8-graph-representation, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A knight stands on one square of an 8 × 8 chessboard. It moves as in chess: two squares in one direction and one square sideways. Find a sequence of moves so that it visits all 64 squares, each of them once.

The input has two numbers x and y for the first square. Print the board as 8 lines with 8 numbers. The first square has the number 1, the square after the first move has the number 2, and so on up to 64.

**Example 1** (the CSES example)

- Input: `2 1`
- Output:

```text
 8  1 10 13  6  3 20 17
11 14  7  2 19 16 23  4
26  9 12 15 24  5 18 21
49 58 25 28 51 22 33 30
40 27 50 59 32 29 52 35
57 48 41 44 37 34 31 62
42 39 46 55 60 63 36 53
47 56 43 38 45 54 61 64
```

- Why: the 1 is in column 2 of row 1. From there the knight goes to the 2, which is two columns to the right and one row down. All other steps are knight moves too, and every number from 1 to 64 is there.

**Example 2** (an extra example)

- Input: `7 2`
- Output: any board with the 1 in column 7 of row 2 that follows the same rules. There are very many.

**What the problem statement guarantees**

- 1 ≤ x, y ≤ 8. The board is always 8 × 8.
- You can print any valid solution.
- Time limit: 1 second (memory limit 512 MB).

There is no "impossible" answer in the statement. So a tour exists for each of the 64 first squares.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first program is short. The surprise comes when you run it with different first squares.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Take squared paper and draw a tour by hand. Stop when you are stuck. Which squares are left over?
3. Write next to each square of an empty board how many moves a knight has from there.
4. Write a first program. Run it for `2 1`, for `7 2` and for `4 3`, and count how many squares it visits.
5. Improve it until all 64 first squares take well under a second.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> When you are stuck by hand, the squares that are left over are often at the border or in a corner. Why there, and when should you have visited them?

> [!HINT] Hint 2: the kind of tool you need
> Try a move, go on from there, and take it back if it doesn't work out. The program is allowed to try the moves in any order. A good order makes a huge difference.

> [!HINT] Hint 3: almost the whole plan
> For each square that the knight can go to, count the free squares it could go to after that. Go to the square with the smallest count first. If you get stuck, take back the last move and try the next best one. Test all 64 first squares, since a few of them need the taking back.

**Check yourself before revealing the walkthrough**

- [ ] The input `2 1` puts the 1 into the first line, not into the first column
- [ ] All numbers from 1 to 64 appear, and each step is a knight move
- [ ] The four corners work
- [ ] I ran all 64 first squares and not only the example
- [ ] I can say what happens if the program gets stuck

## 3. Interview script: understand the problem (≈4 min)

**Me:** I number the 64 squares in the order of the visits. Is x the column or the row?

**Interviewer:** Look at the example.

**Me:** The input is `2 1`, and the 1 is in the first line, in the second place. So x is the column and y is the row. That's easy to mix up, because in a program the row usually comes first.

**Interviewer:** Right.

**Me:** Does the knight have to return to the first square at the end?

**Interviewer:** No. It ends wherever it wants.

**Me:** And if there are several tours?

**Interviewer:** Any of them is fine.

**Me:** Then let me look at how much freedom the knight has. I write down for each square how many moves there are on an empty board.

```text
2 3 4 4 4 4 3 2
3 4 6 6 6 6 4 3
4 6 8 8 8 8 6 4
4 6 8 8 8 8 6 4
4 6 8 8 8 8 6 4
4 6 8 8 8 8 6 4
3 4 6 6 6 6 4 3
2 3 4 4 4 4 3 2
```

**Me:** In the middle there are 8 moves, and in a corner only 2. A corner needs both of them: one to come in, and one to get out. So the corners are the dangerous squares, and the middle is easy.

**Interviewer:** How will you use that?

**Me:** I don't know yet. First I'd write a search that tries moves and takes them back. Then I'd see where it loses its time.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| The board is 8 × 8 | The input can't get larger. There are only 64 different inputs, so I can test all of them. |
| Any valid solution is accepted | I may choose the order of the moves freely. My test must check the rules and not compare boards. |
| 1 ≤ x, y ≤ 8 | I subtract 1 from both, since arrays start at 0. |
| Time limit 1 s | A search that needs hundreds of millions of steps for some first squares fails. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| x is the column, y is the row | The first number belongs to `board[y - 1][x - 1]`. |
| The knight need not return | The last square can be anywhere. It is the only one besides the first that needs only one neighbour in the tour. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A tour exists for each first square | The statement has no answer for "impossible". I don't rely on it blindly: I run all 64 inputs. |

### Edge cases I will keep in mind

- A corner as the first square: `1 1`, with only two moves.
- x and y are different, so that a mix-up shows: `2 1`.
- A square in the middle, `4 4`, where the first move has 8 choices.
- First squares for which a good rule still gets stuck: `1 4`, `2 7` and `4 4`, as we will see.

## 4. Think out loud: from first idea to best solution

> "I try the moves one by one and take them back if I'm stuck. That's a correct search, but it can wander around for a very long time. So I look at why it fails: some square was cut off long before the program noticed. I can check for such squares. Even better, I can prevent it: always go to the square that is closest to being cut off."

I write squares as (column, row), like the input. So (2, 1) is the first square of the example.

### Approach 1: Try the moves in a fixed order (too slow)

#### What I say out loud

> "I put a number on the current square. Then I try the eight moves one after another. If the square is free, I continue from there with the next number. If no move leads to a full board, I erase the number and go back."

#### Intuition

The squares are the nodes of a graph, and two squares are connected if a knight can move between them. We look for a path that visits every node once. Such a path is called a **Hamiltonian path**. For general graphs nobody knows a fast method. This is very different from a path that uses every *edge* once, which has a linear solution, see [[cses-mail-delivery|Mail Delivery]]. The lesson [[a8-euler-path|Euler Path and Circuit]] compares the two.

So I search by trying and taking back. This is called **backtracking**. The program needs some order for the eight moves. I take the order in which you read the target squares, from the top left to the bottom right.

```text
 .  1  .  2  .        K = the knight
 3  .  .  .  4        1 to 8 = the order in which
 .  .  K  .  .        the moves are tried
 5  .  .  .  6
 .  7  .  8  .
```

#### Algorithm

1. `visit(x, y, number)`: write the number on the square.
2. If the number is 64, the board is full. Return true.
3. For each of the eight moves: if the new square is on the board and free, call `visit` for it with the next number. If that returns true, return true.
4. If no move worked, erase the number and return false.

#### Why it is correct

- **Only valid boards are printed:** each number is one knight move away from the number before it, and a square gets a number only while it is free. At 64, all squares have one.
- **No tour is missed:** at every square, all free moves are tried. A move is given up only after everything behind it has failed. So if there is a tour from the first square, it is found at some point.

#### Dry run

Input `2 1`. The first moves go well.

| Call | Square | Number | Free moves, in the order of trying | Next |
|---|---|---|---|---|
| 1 | (2, 1) | 1 | (4, 2), (1, 3), (3, 3) | (4, 2) |
| 2 | (4, 2) | 2 | (6, 1), (2, 3), (6, 3), (3, 4), (5, 4) | (6, 1) |
| 3 | (6, 1) | 3 | (8, 2), (5, 3), (7, 3) | (8, 2) |
| 4 | (8, 2) | 4 | (6, 3), (7, 4) | (6, 3) |

This goes on without a problem up to number 54 on the square (8, 6). There the knight is stuck for the first time.

```text
 8  1 10 13  6  3 20 17
11 14  7  2 19 16 23  4
26  9 12 15 24  5 18 21
37 40 25 28 35 22 33 30
48 27 36 39 32 29 44  .
41 38 49 46 43 34 31 54      <- stuck at 54, no free
50 47 42  . 52 45  .  .         square in reach
 .  . 51  .  .  . 53  .
```

Now the numbers 54, 53, 52, 51 and 50 are taken back, one after another, since none of them had another free move. At 49 there were three more choices.

```mermaid title="Everything that is tried after number 49: all branches are stuck"
flowchart TD
    A["49 on (3, 6)"] --> B["50 on (1, 7)"]
    A --> C["50 on (5, 7)"]
    A --> D["50 on (2, 8)"]
    A --> E["50 on (4, 8): stuck"]
    B --> F["51 to 54: stuck on (8, 6)"]
    C --> G["51 on (3, 8), 52 on (1, 7): stuck"]
    C --> H["51 on (7, 8), 52 on (8, 6): stuck"]
    D --> I["51 to 53: stuck on (8, 7)"]
```

Notice how local this is. The program changes only the last few numbers. But look at the lower right corner (8, 8). Its two neighbours are (7, 6) and (6, 7). The square (7, 6) got the number 31 long ago. So there is one way in and no way out, and the corner can only be the last square. The program knows nothing about that.

It goes on in this way for a long time. In the end it finds the board from Example 1. That took 5,201,828 calls, and 5,201,764 of them were taken back.

#### Java code

```java title="Approach 1: try the moves in a fixed order (only for small numbers of steps)"
import java.util.Scanner;

public class Main {
    // The eight moves of a knight, as steps to the right and steps down
    static final int[] RIGHT = {-1, 1, -2, 2, -2, 2, -1, 1};
    static final int[] DOWN = {-2, -2, -1, -1, 1, 1, 2, 2};
    static int[][] board;                                   // board[row][column], 0 = not visited yet

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int x = in.nextInt() - 1, y = in.nextInt() - 1;     // x = column, y = row, from 0 to 7
        board = new int[8][8];
        visit(x, y, 1);
        StringBuilder out = new StringBuilder();
        for (int[] row : board) {
            for (int number : row) out.append(number).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Puts the number on this square, and tries to finish the tour from here. */
    static boolean visit(int x, int y, int number) {
        board[y][x] = number;
        if (number == 64) return true;
        for (int d = 0; d < 8; d++) {
            int nx = x + RIGHT[d], ny = y + DOWN[d];
            if (free(nx, ny) && visit(nx, ny, number + 1)) return true;
        }
        board[y][x] = 0;                                    // no way on from here: take the number back
        return false;
    }

    static boolean free(int x, int y) {
        return x >= 0 && x < 8 && y >= 0 && y < 8 && board[y][x] == 0;
    }
}
```

#### Time complexity

**Exponential** in the number of squares. Each call can lead to up to 7 further ones, because one neighbour is the square where the knight came from. That gives a bound like 7^63, which says very little about the real number. So I counted the calls.

| First square | Calls |
|---|---|
| (7, 2) | 140,531 |
| (2, 1) | 5,201,828 |
| (4, 4) | 11,051,911 |
| (5, 6) | 26,974,388 |

I stopped each search after 30 million calls. Only 21 of the 64 first squares were finished by then. For the other 43, I don't know how long it would take.

#### Space complexity

**O(1)**, since the board has a fixed size: 64 numbers, and at most 64 calls that are open at the same time. For a board with s squares it would be O(s).

#### The bridge to the next approach

> "The program is stuck at 54, but the real mistake happened much earlier, when two squares were left with only one free neighbour. It tries millions of ways to fill the rest, and none can work. If I check after each move whether some square is cut off, I can give up at once."

### Approach 2: Stop when a square is cut off (still too slow for some first squares)

#### What I say out loud

> "After each move I look at all free squares. A free square needs a way in and a way out. If it has no way in, the board is hopeless. If it has only one, it can only be the last square. Two such squares are hopeless too, because there's only one last square."

#### Intuition

For a free square, I count its **doors**: the free squares one move away, and the square where the knight stands right now. The knight can enter and leave only through these.

```text
doors   what it means
  0     nobody can ever get there                  hopeless
  1     way in, but no way out: only as number 64  one is fine, two are not
  2+    way in and way out                         fine
```

Giving up a branch early, because it can't lead to a solution, is called **[[a9-pruning|pruning]]**.

#### Algorithm

1. Write the number on the square, as before.
2. `hopeless(x, y)`: go through all free squares and count their doors. Return true if one has 0 doors, or if more than one has exactly 1.
3. Try the moves only if the board is not hopeless. Otherwise erase the number and return false.

#### Why it is correct

The search is the same as in Approach 1. So I only have to show that no board with a solution is given up.

Suppose the numbers so far can be completed to a tour. Take any free square. In this tour, the square before it is either free now, or it is the square where the knight stands. So there is at least one door. If the free square doesn't have the number 64, there is also a square after it, which is free now. That makes at least two doors. So with a solution, no square has 0 doors, and at most one square has 1 door: the last one. The check gives up only if this is not the case.

#### Dry run

Input `2 1`. The first 35 calls are the same as in Approach 1.

| Call | Knight goes to | Number | Squares with one door | Decision |
|---|---|---|---|---|
| 31 | (7, 6) | 31 | none | go on |
| 32 | (5, 5) | 32 | (8, 8) | only one, go on |
| 33 | (7, 4) | 33 | (8, 8) | go on |
| 34 | (6, 6) | 34 | (8, 8) | go on |
| 35 | (5, 4) | 35 | (8, 5), (8, 8) | two: hopeless, take back |
| 36 | (4, 5) | 35 | (8, 5), (8, 8) | two: hopeless, take back |
| 37 | (8, 5) | 35 | (8, 8) | go on |

```text
after call 35                        neighbours of (8, 5):
 8  1 10 13  6  3 20 17                (7, 3) = 18
11 14  7  2 19 16 23  4                (6, 4) = 22
26  9 12 15 24  5 18 21                (6, 6) = 34, the knight was there
 .  . 25 28 35 22 33 30                (7, 7) free: the only door
 . 27  .  . 32 29  .  a
 .  .  .  .  . 34 31  .              neighbours of (8, 8):
 .  .  .  .  .  .  .  .                (7, 6) = 31
 .  .  .  .  .  .  .  b                (6, 7) free: the only door
```

Notice what the check does here. The knight stood on 34, and (8, 5) had two doors: the knight itself and (7, 7). When the knight goes somewhere else, one door closes. So the program takes 35 back twice, until it goes to (8, 5) itself. Approach 1 went on to 54 without seeing the problem.

The program finds the same board as Approach 1, with 178 calls instead of 5,201,828.

#### Java code

```java title="Approach 2: stop when a square is cut off (only for small numbers of steps)"
import java.util.Scanner;

public class Main {
    // The eight moves of a knight, as steps to the right and steps down
    static final int[] RIGHT = {-1, 1, -2, 2, -2, 2, -1, 1};
    static final int[] DOWN = {-2, -2, -1, -1, 1, 1, 2, 2};
    static int[][] board;                                   // board[row][column], 0 = not visited yet

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int x = in.nextInt() - 1, y = in.nextInt() - 1;     // x = column, y = row, from 0 to 7
        board = new int[8][8];
        visit(x, y, 1);
        StringBuilder out = new StringBuilder();
        for (int[] row : board) {
            for (int number : row) out.append(number).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Puts the number on this square, and tries to finish the tour from here. */
    static boolean visit(int x, int y, int number) {
        board[y][x] = number;
        if (number == 64) return true;
        if (!hopeless(x, y)) {
            for (int d = 0; d < 8; d++) {
                int nx = x + RIGHT[d], ny = y + DOWN[d];
                if (free(nx, ny) && visit(nx, ny, number + 1)) return true;
            }
        }
        board[y][x] = 0;                                    // no way on from here: take the number back
        return false;
    }

    /** The knight is on (x, y). Can the free squares no longer be put into one route? */
    static boolean hopeless(int x, int y) {
        int lastOnly = 0;                                   // squares that can only be the end of the tour
        for (int v = 0; v < 8; v++) {
            for (int u = 0; u < 8; u++) {
                if (board[v][u] != 0) continue;
                int doors = exits(u, v);
                if (Math.abs((u - x) * (v - y)) == 2) doors++;  // the knight can jump there now
                if (doors == 0) return true;
                if (doors == 1) lastOnly++;
            }
        }
        return lastOnly > 1;
    }

    /** The number of free squares that are one move away from (x, y). */
    static int exits(int x, int y) {
        int count = 0;
        for (int d = 0; d < 8; d++) {
            if (free(x + RIGHT[d], y + DOWN[d])) count++;
        }
        return count;
    }

    static boolean free(int x, int y) {
        return x >= 0 && x < 8 && y >= 0 && y < 8 && board[y][x] == 0;
    }
}
```

#### Time complexity

**Still exponential** in the number of squares. One call got more expensive: the check looks at up to 64 squares with 8 neighbours each, so about 500 steps.

The counts are much smaller, but not for every first square.

| First square | Calls, Approach 1 | Calls, Approach 2 |
|---|---|---|
| (7, 2) | 140,531 | 95 |
| (2, 1) | 5,201,828 | 178 |
| (4, 4) | 11,051,911 | 629 |
| (4, 1) | more than 30 million | 6,827,517 |
| (4, 3) | more than 30 million | more than 60 million |

53 of the 64 first squares were finished within 60 million calls, and most of them within a few thousand. The other 11 were not finished.

#### Space complexity

**O(1)**: the same board and the same 64 open calls. For a board with s squares it would be O(s).

#### The bridge to the next approach

> "The check notices a problem when it's there. Look at the dry run: the knight stood next to a square with few doors, tried two other squares first, and only then went there. The information was there before the move. I can use it to choose the move: go first to the square with the fewest ways out, because it's the next one that would be cut off."

### Approach 3: Fewest exits first, and take back if stuck (recommended)

#### What I say out loud

> "I use the plain search from Approach 1, but I change the order of the moves. For each free square I could go to, I count its exits: the free squares one move further. I go to the square with the fewest exits first. This is Warnsdorff's rule. It's a rule of thumb without a guarantee, so I keep the taking back as a safety net."

#### Intuition

A corner has only two neighbours. When the knight stands next to a corner and goes somewhere else, the corner loses one of its two doors and becomes a trap. So go to the corner now. The same holds for each square that has only few free neighbours left. Squares in the middle have many, and they can wait.

This is a **greedy** choice: take what looks best now. The rule is about 200 years old and named after H. C. von Warnsdorff. Here are the first moves for Example 1. The number in brackets counts the exits.

```mermaid title="Input 2 1: from each square, the knight goes to the one with the fewest exits"
flowchart LR
    A["1: (2, 1)"] ==> B["2: (1, 3) [3]"]
    A -.-> C["(4, 2) [5]"]
    A -.-> D["(3, 3) [7]"]
    B ==> E["3: (3, 2) [5]"]
    B -.-> F["(2, 5) [5]"]
    B -.-> G["(3, 4) [7]"]
    E ==> H["4: (1, 1) [1]"]
    E -.-> I["four others [3 to 7]"]
```

Notice two things. At number 4 the knight goes into the corner, which has one exit left, so it is entered and left at once. And after number 2 there is a tie: (3, 2) and (2, 5) both have 5 exits. Then the reading order from Approach 1 decides.

**What is proved, and what is not?** The rule alone does not always give a tour. With my order for ties, it reaches 64 without a mistake for 61 of the 64 first squares. For (1, 4), (2, 7) and (4, 4) it gets stuck. So I don't throw away the backtracking. Backtracking finds a tour if there is one, whatever the order of the moves is. The rule only makes it fast. How fast, I found out by running all 64 inputs, and that is a complete test, because there are no others.

#### Algorithm

1. Write the number on the square. If it is 64, return true.
2. For `wanted` = 0, 1, 2, …, 7: go through the eight moves. If the new square is free and has exactly `wanted` exits, call `visit` for it. If that returns true, return true.
3. If nothing worked, erase the number and return false.

The two loops together visit the free squares sorted by their exits, without a sort. A square can't have 8 exits here, since one of its neighbours is the square where the knight stands.

#### Why it is correct

- **Only valid boards are printed**, for the same reason as in Approach 1.
- **No tour is missed:** each free square one move away has some number of exits between 0 and 7. So it is tried in one of the rounds, and in only one. When a call comes back with false, it has erased its numbers. So the board looks as before, and the counts are the same as before.
- **It is fast enough for each input:** this is a fact from running all 64 inputs, not from a proof. The worst one needs 67,771 calls.

**The 30-second version to say to the interviewer:**

> "It's a backtracking search for a path through all 64 squares. I try the square with the fewest onward moves first, because it's the one most likely to be cut off later. The rule isn't perfect, but because I still take moves back, the program is always correct. Only the running time depends on the rule. There are only 64 possible inputs, and I tested all of them: 61 need no step back, and the worst one takes about 68 thousand calls."

#### Dry run

Input `2 1`. The exits are in brackets.

| Number | Square | Free squares in reach | Decision |
|---|---|---|---|
| 1 | (2, 1) | (4, 2) [5], (1, 3) [3], (3, 3) [7] | 3 is the fewest: (1, 3) |
| 2 | (1, 3) | (3, 2) [5], (3, 4) [7], (2, 5) [5] | a tie, (3, 2) comes first |
| 3 | (3, 2) | (1, 1) [1], (5, 1) [3], (5, 3) [7], (2, 4) [5], (4, 4) [7] | the corner |
| 4 | (1, 1) | (2, 3) [5] | the only one |
| 5 | (2, 3) | (3, 1) [3], (4, 2) [4], (4, 4) [6], (1, 5) [3], (3, 5) [7] | a tie, (3, 1) comes first |
| 6 | (3, 1) | (1, 2) [2], (5, 2) [5], (4, 3) [7] | (1, 2) |
| … | … | … | never stuck |
| 63 | (4, 5) | (5, 7) [0] | the last free square |
| 64 | (5, 7) | none | the board is full |

It needs 64 calls, the smallest possible number.

```text
 4  1  6 19 30 27 16 41
 7 20  3 26 17 40 31 28
 2  5 18 39 58 29 42 15
21  8 25 56 43 54 59 32
24 45 22 63 38 57 14 53
 9 48 37 44 55 62 33 60
46 23 50 11 64 35 52 13
49 10 47 36 51 12 61 34
```

Notice how the small numbers run around the border, and how the large ones are more in the middle.

**With taking back.** Input `1 4`. All goes well up to number 58 on (6, 6). Then this happens.

| Number | Square | Free squares in reach | Decision |
|---|---|---|---|
| 58 | (6, 6) | (8, 7) [2], (5, 8) [1] | (5, 8) has fewer exits |
| 59 | (5, 8) | (4, 6) [0] | the only one |
| 60 | (4, 6) | none | stuck: erase 60 |
| 59 | (5, 8) | none left to try | erase 59 |
| 58 | (6, 6) | (8, 7) is left | go there with number 59 |

```text
20 17 34  3 22  7 40  5
33  2 21 18 39  4 23  8
16 19 38 35 24 47  6 41
 1 32 25 46 37 42  9 48
26 15 36 57 52 45  . 43      stuck at 60 on (4, 6):
31 54 29 60  . 58 49 10      four squares are free, and none
14 27 56 53 12 51 44  .      of them is one move away
55 30 13 28 59  . 11 50
```

(8, 7) doesn't work either, and the program has to go back as far as number 54. After 157 calls, 93 of them taken back, it has a tour.

#### Java code

```java title="Approach 3: fewest exits first (recommended)"
import java.util.Scanner;

public class Main {
    // The eight moves of a knight, as steps to the right and steps down
    static final int[] RIGHT = {-1, 1, -2, 2, -2, 2, -1, 1};
    static final int[] DOWN = {-2, -2, -1, -1, 1, 1, 2, 2};
    static int[][] board;                                   // board[row][column], 0 = not visited yet

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int x = in.nextInt() - 1, y = in.nextInt() - 1;     // x = column, y = row, from 0 to 7
        board = new int[8][8];
        visit(x, y, 1);
        StringBuilder out = new StringBuilder();
        for (int[] row : board) {
            for (int number : row) out.append(number).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Puts the number on this square, and tries to finish the tour from here. */
    static boolean visit(int x, int y, int number) {
        board[y][x] = number;
        if (number == 64) return true;
        for (int wanted = 0; wanted < 8; wanted++) {        // squares with the fewest exits first
            for (int d = 0; d < 8; d++) {
                int nx = x + RIGHT[d], ny = y + DOWN[d];
                if (!free(nx, ny) || exits(nx, ny) != wanted) continue;
                if (visit(nx, ny, number + 1)) return true;
            }
        }
        board[y][x] = 0;                                    // no way on from here: take the number back
        return false;
    }

    /** The number of free squares that are one move away from (x, y). */
    static int exits(int x, int y) {
        int count = 0;
        for (int d = 0; d < 8; d++) {
            if (free(x + RIGHT[d], y + DOWN[d])) count++;
        }
        return count;
    }

    static boolean free(int x, int y) {
        return x >= 0 && x < 8 && y >= 0 && y < 8 && board[y][x] == 0;
    }
}
```

#### Time complexity

**Exponential** in the number of squares in the worst case, because it is still backtracking. I don't know a proof of a better bound for this rule.

For this problem, the counts are what matters:

| First square | Calls |
|---|---|
| 61 of the 64 | 64 |
| (1, 4) | 157 |
| (2, 7) | 302 |
| (4, 4) | 67,771 |

One call runs 8 rounds with 8 moves, and counts the exits of the free squares again in each round. That is at most 8 · 8 looks at a square, plus 8 · 8 · 8 for the exits, so fewer than 600. The worst input needs at most about 67,771 · 600 ≈ 4 · 10^7 looks. With a rough 10^8 simple steps per second, that fits into one second.

#### Space complexity

**O(1)**: 64 numbers on the board, and at most 64 open calls. For a board with s squares it would be O(s).

#### The bridge to the alternative

> "This is what I'd hand in. One thing is not so nice: the time depends on the first square, and on the order for ties. If the knight could walk in a circle, so that 64 is one move away from 1, then one single tour would be enough. I could start it anywhere."

### Alternative: One round trip for all first squares

#### What I say out loud

> "I search for one closed tour: the last square is one move away from the first. Then the numbers form a circle. For another first square, I turn the circle until the 1 is there. So the search is always the same, and it doesn't depend on the input."

#### Intuition

On a circle there is no first and no last place. If the wanted square has the number 19 in my tour, I subtract 18 from all numbers. The numbers 1 to 18 would become 0 and less, so they go to the end: 1 becomes 47.

```text
stored round trip     1   2  ...  18  19  20  ...  63  64  (back to 1)
turned to start      47  48  ...  64   1   2  ...  45  46  (back to 47)
at the 19
```

Notice the place where the stored tour goes from 64 back to 1. In the turned tour, this is the step from 46 to 47. It has to be a knight move. So a tour that ends somewhere else can't be used.

#### Algorithm

1. Search with the rule from Approach 3, always starting at (4, 1). Accept number 64 only if it is one move away from (4, 1).
2. Read the number `first` on the square of the input.
3. Print `(number - first + 64) % 64 + 1` for each square.

#### Why it is correct

The square of the input gets (0 + 64) % 64 + 1 = 1. The new numbers are the old ones, moved along the circle by the same distance. So they are 1 to 64, each once. Two neighbours on the circle stay neighbours, and each such pair is one knight move apart, also the pair 64 and 1. So each step of the new tour is a knight move.

That a round trip exists is shown by the program: it finds one.

#### Dry run

The search from (4, 1) gets to 64 on the square (7, 3) after 64 calls. That is a tour, but (7, 3) is not one move away from (4, 1). So 64, 63 and 62 are taken back. The program continues from number 61.

| Number | First try | Second try |
|---|---|---|
| 61 | (5, 4) | (5, 4) |
| 62 | (6, 2) | (7, 3) |
| 63 | (8, 1) | (8, 1) |
| 64 | (7, 3), too far from (4, 1) | (6, 2), one move from (4, 1) |

It needs 67 calls. For the input `2 1`, the square (2, 1) has the number 19 in the round trip. So `first` is 19. This is the first row before and after:

| Column | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| Round trip | 34 | 19 | 16 | 1 | 32 | 49 | 14 | 63 |
| Printed | 16 | 1 | 62 | 47 | 14 | 31 | 60 | 45 |

For example, 16 becomes (16 − 19 + 64) % 64 + 1 = 62.

#### Java code

```java title="Alternative: one round trip for all first squares"
import java.util.Scanner;

public class Main {
    // The eight moves of a knight, as steps to the right and steps down
    static final int[] RIGHT = {-1, 1, -2, 2, -2, 2, -1, 1};
    static final int[] DOWN = {-2, -2, -1, -1, 1, 1, 2, 2};
    static final int START_X = 3, START_Y = 0;              // the search for the round trip starts here
    static int[][] board;                                   // board[row][column], 0 = not visited yet

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int x = in.nextInt() - 1, y = in.nextInt() - 1;     // x = column, y = row, from 0 to 7
        board = new int[8][8];
        visit(START_X, START_Y, 1);                         // the same round trip for every input
        int first = board[y][x];                            // this number has to become 1
        StringBuilder out = new StringBuilder();
        for (int[] row : board) {
            for (int number : row) out.append((number - first + 64) % 64 + 1).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Puts the number on this square, and tries to finish the round trip from here. */
    static boolean visit(int x, int y, int number) {
        board[y][x] = number;
        if (number == 64 && Math.abs((x - START_X) * (y - START_Y)) == 2) return true;  // one move from 1
        for (int wanted = 0; wanted < 8; wanted++) {        // squares with the fewest exits first
            for (int d = 0; d < 8; d++) {
                int nx = x + RIGHT[d], ny = y + DOWN[d];
                if (!free(nx, ny) || exits(nx, ny) != wanted) continue;
                if (visit(nx, ny, number + 1)) return true;
            }
        }
        board[y][x] = 0;                                    // no way on from here: take the number back
        return false;
    }

    /** The number of free squares that are one move away from (x, y). */
    static int exits(int x, int y) {
        int count = 0;
        for (int d = 0; d < 8; d++) {
            if (free(x + RIGHT[d], y + DOWN[d])) count++;
        }
        return count;
    }

    static boolean free(int x, int y) {
        return x >= 0 && x < 8 && y >= 0 && y < 8 && board[y][x] == 0;
    }
}
```

#### Time complexity

**O(1)** with the same small number of steps for each input: 67 calls, then 64 numbers are printed. The search itself is exponential in general, as in Approach 3. But it always runs with the same first square, so running it once has shown that it is fast.

#### Space complexity

**O(1)**, as in Approach 3.

## 5. Comparison table

The board is fixed, so I give the counted calls for the 64 inputs. In general, all these searches are exponential in the number of squares s. No approach uses chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Fixed order | 21 of 64 inputs within 30 million calls | exponential, more than 30 million calls | O(s): board and call stack |
| 2. Stop when a square is cut off | 53 of 64 inputs within 60 million calls | exponential, more than 60 million calls | O(s): board and call stack |
| 3. Fewest exits first | 64 calls for 61 of 64 inputs | exponential in s; 67,771 calls on this board | O(s): board and call stack |
| Alternative: one round trip | 67 calls for each input | exponential in s; 67 calls on this board | O(s): board and call stack |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Fixed order | The shortest correct search | Most inputs don't finish | As the first step in the interview |
| 2. Stop when a square is cut off | The check is proved to be safe | Expensive per call, and some inputs still don't finish | Together with a good order, on harder boards |
| 3. Fewest exits first | A few more lines, and fast for all inputs | The speed is measured, not proved | The answer in an interview |
| Alternative: one round trip | Same time for every input | One more idea to explain; needs a board with a closed tour | If many first squares are asked |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say in one sentence that it is backtracking, and in the next one that the order of the moves makes it fast.

**Is it optimal?** For 61 inputs it visits each square once, and nothing can do better, since 64 numbers must be printed. For the other three it goes back a few times, and still fits the limit. For large boards there are other methods that build tours from smaller pieces, without a search.

**When another one is better in practice:** the alternative, if the same board is used for many first squares. One search and 64 subtractions per question are enough.

**Where to stop:** when all 64 inputs were tested. A better rule for ties would save a few calls, and nobody would notice.

## 7. Interview script: code it and test it

### What I say while coding

> "Two small arrays hold the eight moves, one for the steps to the right and one for the steps down."

> "The board is `board[y][x]`: row first, then column. x is the column in the input. I say this out loud, because it's the easiest mistake here."

> "0 means free, so the numbers start at 1. `free` checks the border first, and only then reads the board."

> "`exits` counts free neighbours. I call it for the square I might go to, not for the one I'm standing on."

> "`wanted` starts at 0. The last square of the tour has no exits, so without the 0 the tour could never be finished."

> "At the end of `visit` I erase the number. That's needed for the three first squares where the rule gets stuck."

### Testing out loud

**A normal case, `2 1`:** the program goes to (1, 3), (3, 2) and the corner (1, 1), and gets to 64 without going back. The 1 is in the first line, second place. That is a different board from the one in the example, and that's allowed.

**A corner, `1 1`:** the two moves lead to (3, 2) and (2, 3), with 5 exits each. The tie goes to (3, 2). It needs 64 calls. Correct.

**A square in the middle, `4 4`:** this is the hardest input. The rule gets stuck at number 62, with two squares left. The program has to go back very far, and needs 67,771 calls. The board is valid.

**`1 4` and `2 7`:** both get stuck, at 60 and at 56. With going back, they need 157 and 302 calls. The boards are valid.

**All 64 inputs:** a loop in my test runs every first square and checks three things: the 1 is in the right place, each number appears once, and each step is a knight move.

**Official tests:** Approach 3 and the alternative give a valid board on all 12 CSES tests stored with this site. Approach 2 does so on 11 of them, and for `4 3` I stopped it. Approach 1 finishes `1 1`, `2 1`, `1 4` and `4 4` within 30 million calls. I stopped it on the other eight.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | x is the column, any tour is fine, no return |
| By hand | 4 min | Number of moves per square, the corners |
| Backtracking | 6 min | The search, and why it can take too long |
| The rule | 7 min | Squares with few exits first, no guarantee |
| Code | 10 min | Moves, `free`, `exits`, `visit` |
| Test | 5 min | Column and row, all 64 inputs |
| Challenges and follow-ups | 7 min | Ties, round trip, larger boards |
| Reserve | 2 min | |

**Where the time should go:** into the reason for the rule. "Go where it will soon be too late" is easy to remember, and it explains the code.

**If you get stuck:**

1. Write the plain backtracking first. It is a correct program, and you can improve it by changing only the order of the moves.
2. Print the board at the moment when it is stuck, and look at the free squares. They show you what went wrong.
3. If you don't remember the rule, use the check from Approach 2. It follows from "a way in and a way out".

## 9. Interviewer challenges

### About the rule

#### Your rule always worked in my test. Can you remove the line that erases the number?

**What they are testing:** whether you can tell a rule of thumb from a proof.

**How to reason:** for which inputs is this line ever reached? What would the program print there?

**What I say:** "For 61 first squares nothing would change, because the program never goes back. For `1 4`, `2 7` and `4 4` it does. Without erasing, the numbers of the dead end stay on the board. I tried `1 4`: the program prints a board with the 59 on two squares. A test with only the example would not show it."

**Nuance:** with another order for ties, other first squares fail. When I list the moves clockwise, only (5, 6) gets stuck, and it needs 110 calls. An order without any failure may exist, but I would still keep the safety net. It costs one line.

#### Why the fewest exits? Many exits sound better, because then you have more choice.

**What they are testing:** whether you understand the reason for the rule.

**How to reason:** what happens to a square with one or two exits, if you don't go there now?

**What I say:** "A square with many exits can be reached later from many sides. A square with few exits can't. If I pass by, it loses one more, and then it can only be the end of the tour, or nothing at all. So I handle the squares that can't wait. I tried it the other way round, with the most exits first. For `2 1` I stopped it after 200 million calls without a tour."

**Nuance:** the same idea is used in other searches with rules: fill in the place with the fewest possibilities first. In Sudoku, that is the cell with the fewest candidates. [[a9-constraint-backtracking|Constraint Backtracking]] shows more of this.

### About the proof

#### How do you know that a tour exists for every first square?

**What they are testing:** whether you accept things without a reason.

**How to reason:** can one single object show it for all 64 squares at once?

**What I say:** "From the program: I ran all 64 inputs and checked the boards. There's also a shorter reason. If one closed tour exists, then I can start it on any square and walk around once. The search finds such a closed tour from (4, 1), and I can check it by hand. So all 64 first squares are possible."

**Nuance:** this is special to the board. On a 5 × 5 board, a knight changes its colour with each move, so the colours alternate along the tour. There are 13 squares of one colour and 12 of the other. So a tour has to start on the colour with 13, and a first square of the other colour is impossible. For the same reason there is no closed tour on a board with an odd number of squares.

#### Is the check from Approach 2 useful together with the rule?

**What they are testing:** whether you can judge a combination, and not only add features.

**How to reason:** what does the check cost, and how often would it help?

**What I say:** "It would be correct, because the check never gives up a board that has a solution. But for 61 inputs there's nothing to cut, and each call would get more expensive. So I leave it out here."

**Nuance:** if the board had holes, or were much larger, the rule would get stuck more often. Then I'd measure it with the check.

## 10. Follow-up questions the interviewer might ask

**"The knight has to come back to the first square at the end."**
Accept number 64 only if the last square is one move away from the first. That is the search from the alternative. For a given first square, turn the numbers of one stored round trip: 64 steps per question, O(1) for this board.

**"What about an n × n board with n up to 1,000?"**
The recursion would be a million calls deep, so the calls need an own stack. The rule itself costs O(n²) for the whole board as long as it never gets stuck, but there is no promise for that, and going back can take exponential time. The safe way is to build the tour from small boards, whose tours are joined at the borders. That takes O(n²) time and space.

**"Find the smallest number of moves from one square to another."**
That is a different question: a shortest path, solved by a breadth-first search. O(n²) time and space for an n × n board. See [[cses-knight-moves-grid|Knight Moves Grid]].

**"Count all tours from a given first square."**
Don't stop at the first tour. For 8 × 8 the number is far too large to walk through. For very small boards you can store the results by the set of visited squares and the current square, as in [[cses-hamiltonian-flights|Hamiltonian Flights]]. With s squares that is O(2^s · s) time and space, because there are at most 8 moves per state. So it works up to about 20 or 25 squares.

**"Some squares are blocked."**
Mark them with a number like −1 before the search, and stop at 64 minus the number of blocked squares. The search stays correct. But now there may be no tour, and then the program has to try everything, which is exponential. The check from Approach 2 gets important.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the rule without a safety net.** It is not a theorem. Three of the 64 inputs get stuck with the order of this page.
- **Testing only the example.** Approach 1 passes it. It fails the time limit for many other first squares.
- **Taking this for a shortest path.** A breadth-first search finds the fewest moves to each square. It doesn't build one path through all of them.
- **Thinking of an Euler path.** That one uses every edge once. Here every square is visited once, and most of the possible moves are never used.

### Implementation mistakes

> [!MISTAKE] Mixing up column and row
> If the first number of the input is used as the row, the input `2 1` puts the 1 into the first place of the second line (verified). The board is a valid tour, but for another first square. An input like `4 4` doesn't show the mistake.

- **Not erasing the number.** In Approach 1 with the input `2 1`, the 50 then appears three times on the printed board (verified).
- **Counting the exits of the current square** instead of the next one. Then all moves get the same count, and it is Approach 1 again.
- **Starting `wanted` at 1.** The 64th square has 0 exits at the moment when the knight wants to go there. It would never be chosen.
- **Reading the board before checking the border.** Many moves lead outside, and the program stops with an `ArrayIndexOutOfBoundsException`.

## 12. Pattern recognition

**The pattern:** backtracking on a grid, with a good order for the choices. The most restricted place comes first. The lesson [[a9-grid-search|Grid Search]] explains the search itself.

**Signals in the problem statement:**

- "Visit every square exactly once": a path through all nodes, for which no fast general method is known.
- A small, fixed size, here 64 squares.
- "Print any valid solution": you are free to choose the order.
- Some places have far fewer possibilities than others.

**Related problems in this list:**

- [[cses-grid-path-description|Grid Path Description]]: a path through all squares of a 7 × 7 grid, with a check for squares that are cut off.
- [[cses-chessboard-and-queens|Chessboard and Queens]]: backtracking on the same board, with counting.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: counts paths through all cities with a table over sets.
- [[cses-mail-delivery|Mail Delivery]]: every edge once instead of every node once, with a linear method.
- [[cses-knight-moves-grid|Knight Moves Grid]]: the same moves, but the shortest way.

**Takeaway:** if you search by trying, go first where it will soon be too late. The order of the choices can turn millions of steps into 64.

## 13. 60-second revision card

**Key insight:** go to the free square with the fewest free neighbours, because it would be cut off next. Keep the backtracking, since the rule can fail.

**Invariant:** the numbers 1 to `number` are on the board, each one knight move after the one before. A call that returns false leaves the board as it found it.

**Complexity:** 64 calls for 61 of the 64 inputs, 67,771 calls for the worst one. Exponential in general. 64 numbers and 64 open calls as memory.

**Code skeleton:**

```java title="Knight's Tour with the fewest exits first"
import java.util.Scanner;

public class Main {
    static final int[] RIGHT = {-1, 1, -2, 2, -2, 2, -1, 1}, DOWN = {-2, -2, -1, -1, 1, 1, 2, 2};
    static int[][] board;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int x = in.nextInt() - 1, y = in.nextInt() - 1;
        board = new int[8][8];
        visit(x, y, 1);
        for (int[] row : board) {
            StringBuilder line = new StringBuilder();
            for (int number : row) line.append(number).append(' ');
            System.out.println(line);
        }
    }

    static boolean visit(int x, int y, int number) {
        board[y][x] = number;
        if (number == 64) return true;
        for (int wanted = 0; wanted < 8; wanted++) {
            for (int d = 0; d < 8; d++) {
                int nx = x + RIGHT[d], ny = y + DOWN[d];
                if (free(nx, ny) && exits(nx, ny) == wanted && visit(nx, ny, number + 1)) return true;
            }
        }
        board[y][x] = 0;
        return false;
    }

    static int exits(int x, int y) {
        int count = 0;
        for (int d = 0; d < 8; d++) if (free(x + RIGHT[d], y + DOWN[d])) count++;
        return count;
    }

    static boolean free(int x, int y) {
        return x >= 0 && x < 8 && y >= 0 && y < 8 && board[y][x] == 0;
    }
}
```

**Main traps:**

- x is the column, y is the row.
- Erase the number when a call fails.
- `wanted` starts at 0.
- Test all 64 first squares.

**What to say in one breath:** "I search with backtracking for a path through all 64 squares. From each square I go first to the one with the fewest free neighbours, because it's the next one to be cut off. That rule has no guarantee, so I take moves back if I'm stuck. I ran all 64 inputs: almost all need no step back, and the worst one needs about 68 thousand calls."
