---
problemId: cses-grid-path-description
title: Grid Path Description
source: cses
sourceUrl: https://cses.fi/problemset/task/1625
difficulty: medium
patterns: [introductory, backtracking, pruning, matrix]
relatedLessons: [a9-grid-search, a9-pruning, a9-constraint-backtracking, a1-recursion, a13-bitmasking]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There is a grid with 7 rows and 7 columns. A path starts on the upper left square and ends on the lower left square. It moves one square at a time, up, down, left or right, and it visits **every** square exactly once. So it makes 48 moves.

A path is described by 48 letters: `D` (down), `U` (up), `L` (left), `R` (right). You get such a description in which some letters may be replaced by `?`. A question mark stands for any direction.

Count the paths that fit the description.

**Example 1** (the CSES example)

- Input: `??????R??????U??????????????????????????LD????D?`
- Output: `201`
- Why: 201 of the paths go right in move 7, up in move 14, left in move 41, and down in the moves 42 and 47.

**Example 2** (the path from the statement)

- Input: `DRURRRRRDDDLUULDDDLDRRURDDLLLLLURULURRUULDLLDDDD`
- Output: `1`
- Why: all letters are given, and they describe a path that visits every square and ends in the lower left corner.

**What the problem statement guarantees**

- The input is one line with 48 characters, each of them `?`, `D`, `U`, `L` or `R`.
- There are 88,418 paths in total. That is the answer when all characters are `?`.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw a 5 × 5 grid. Find a full path from the upper left to the lower left square with a pencil.
2. Then find a way to get stuck. Look at the drawing and ask when you could have known.
3. Set a timer for 40 minutes and write the program. Let it take the grid size from the length of the input. Then you can test 3 × 3 (8 letters), 4 × 4 (15 letters) and 5 × 5 (24 letters).
4. With only question marks, these grids have 2, 8 and 86 paths.
5. Count how many positions your program looks at before you run it on 48 question marks.

> [!HINT] Hint 1: a small nudge
> A program that follows all paths is easy to write, and much too slow. Most of its time goes into beginnings of paths that can never be completed. What does such a hopeless beginning look like on paper?

> [!HINT] Hint 2: the kind of tool you need
> Try the moves one after another, mark visited squares, and unmark them on the way back. Then add tests that stop early. Think about the target square, about a path that cuts the free squares into two pieces, and about free squares with too few free neighbours.

> [!HINT] Hint 3: almost the whole plan
> Stop when the lower left square is reached too early. Stop when you cannot go straight on, but the squares on your left and on your right are both free: you can only ever visit one side. And look at the free neighbours of your position. If one of them has fewer than two free neighbours itself, you must go there now. If there are two of these, stop.

**Check yourself before revealing the walkthrough**

- [ ] My program finds 2, 8 and 86 paths for the small grids and 88,418 for 48 question marks
- [ ] The example gives 201
- [ ] For each of my early stops, I can say why no full path is lost
- [ ] The lower left square is treated separately where it has to be

## 3. Interview script: understand the problem (≈4 min)

**Me:** The path visits all 49 squares once, starts upper left and ends lower left. And I count the paths whose letters agree with the given ones. Is the grid always 7 × 7?

**Interviewer:** Always.

**Me:** The worst input for a search is probably 48 question marks, because no letter rules anything out. The statement gives that answer: 88,418. Could I print it directly for that case?

**Interviewer:** You could, but one letter less, and the trick is gone.

**Me:** Right, there are too many patterns. Then the number tells me something else. The answer is small, so walking along every single full path is affordable: 88,418 paths with 48 moves are about 4 million steps. The danger is in the partial paths that lead nowhere.

**Interviewer:** How many of those are there?

**Me:** I don't know, I'd count them for smaller grids. Can the answer be 0?

**Interviewer:** Yes.

**Me:** Let me look at a 3 × 3 grid. The start is at the top left, the target at the bottom left:

> `S . .`
>
> `. . .`
>
> `T . .`

**Me:** If I go down first, I'm next to the target, but I must not enter it yet. So I turn right into the middle, then up, right, down, down, left, left: `DRURDDLL`. If I go right first, I take the top row, then snake back: `RRDDLULD`. These are the two paths. Every other beginning gets stuck. For example, right, down into the middle and down again: now two free squares are on my left and three are on my right. I can't visit both sides.

**Interviewer:** That sounds like an idea.

**Me:** Yes. I'd like to recognise that situation as soon as it appears.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 7 × 7 grid, 48 moves | Always the same size. What counts is the number of partial paths. |
| Each character is `?`, `D`, `U`, `L` or `R` | A letter removes the other three directions in its move. `?` removes none. |
| 88,418 paths in total | The answer fits into an `int`, and following every full path is affordable. |
| Time limit 1 s, memory limit 512 MB | About 10^8 simple steps as a rough guide. A search with billions of partial paths fails. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The grid never changes its size | I may tune the search for this one size. |
| The answer may be 0 | A pattern such as `U…` leaves the grid at once. No special case, the search returns 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| My program reads the size from the length of the line: n · n − 1 letters for an n × n grid | The official input always has 48 letters, so nothing changes for it. But I can test and compare on small grids, and the dry runs on this page use them. |

### Edge cases I will keep in mind

- 48 question marks: the most work, 88,418.
- All letters given, a valid path: 1.
- All letters given except that the last move is wrong: 0.
- A first letter that leaves the grid, such as `U`: 0.
- A letter that enters the target too early: 0.

## 4. Think out loud: from first idea to best solution

> "The crudest idea is to try all 4^48 strings, about 8 · 10^28. That's hopeless, even as a thought. So I walk through the grid instead and never enter a visited square. That's still too slow, but it's the frame for everything else. From there, each step asks: which partial paths are hopeless, and how do I see it early?"

### Approach 1: Follow every path without reuse (too slow for 7 × 7)

#### What I say out loud

> "I start in the corner and try the four directions. I skip a direction if the letter forbids it or if the square is outside or visited. I mark the square, go on, and unmark it when I come back. After 48 moves I check that I'm on the lower left square. It's correct, and I expect it to be far too slow for question marks."

#### Intuition

This is **[[a9-grid-search|backtracking on a grid]]**: mark a square, explore everything that can follow, and remove the mark. Without removing it, a square would stay blocked for all other paths.

A small trick saves four comparisons per move: put a **wall** of blocked squares around the grid. Then "outside" and "visited" are the same test.

```text
3 x 3 grid with its wall. S = start, T = target

  col 0 1 2 3 4
row 0 # # # # #
row 1 # S . . #
row 2 # . . . #
row 3 # T . . #
row 4 # # # # #
```

The real squares have the rows and columns 1 to n. After n · n − 1 moves without reuse, all n · n squares have been visited. So I never have to check "is every square visited" separately.

#### Algorithm

1. Read the line, compute n, and build the array `blocked` with its wall.
2. `walk(row, col, step)`: if `step` is the number of letters, return 1 if we stand on (n, 1), else 0.
3. Mark the square.
4. For each of the four directions: skip it if the letter is neither `?` nor this direction, or if the next square is blocked. Otherwise add `walk` of the next square.
5. Unmark the square and return the sum.

#### Why it is correct

- **Only valid paths count:** each move goes to a free neighbour and fits its letter. After the last move, all squares are visited, and the last square is checked.
- **None is missed:** a valid path never enters a blocked square and never contradicts a letter. So no step of it is skipped.
- **None counts twice:** two different paths differ in some move, so they are different branches of the search.

#### Dry run

n = 3 with the description `R???????`. The first move goes to (1, 2). From there, these are all ways to the end or to a point where nothing is free. There are ten.

| Letters | Squares visited | Result |
|---|---|---|
| `RDDLU` | 6 | stuck on (2, 1) |
| `RDDRUU` | 7 | stuck on (1, 3) |
| `RDLDRRUU` | 9 | ends on (1, 3), not the target: 0 |
| `RDRDLLU` | 8 | stuck on (2, 1) |
| `RDRU` | 5 | stuck on (1, 3) |
| `RRDDLULD` | 9 | ends on (3, 1): **1** |
| `RRDDLLUR` | 9 | ends on (2, 2), not the target: 0 |
| `RRDLDLU` | 8 | stuck on (2, 1) |
| `RRDLDR` | 7 | stuck on (3, 3) |
| `RRDLLDRR` | 9 | ends on (3, 3), not the target: 0 |

The answer is 1, after 40 calls. Here is the undo between the first and the second line:

```text
stuck on (2,1)     unmark (2,1),      go right
after RDDLU        then (3,1)         instead: RDDR

 # # .              # # .              # # .
 X # .              . # .              . # .
 # # .              . X .              . # X
```

The squares (2, 1) and (3, 1) are free again, so later paths can use them. Without the unmarking, the rest of the search would find them blocked.

#### Java code

```java title="Approach 1: visited squares only (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int[] ROW_STEP = {1, -1, 0, 0}; // row change for D, U, L, R
    static final int[] COL_STEP = {0, 0, -1, 1}; // column change for D, U, L, R
    static final String LETTERS = "DULR";
    static String path;
    static int n;                                // the grid is n x n
    static boolean[][] blocked;                  // visited squares, and a wall around the grid

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        path = in.readLine().trim();
        n = (int) Math.round(Math.sqrt(path.length() + 1));   // 48 letters: 7 x 7
        blocked = new boolean[n + 2][n + 2];
        for (int i = 0; i < n + 2; i++) {
            blocked[0][i] = blocked[n + 1][i] = blocked[i][0] = blocked[i][n + 1] = true;
        }
        System.out.println(walk(1, 1, 0));
    }

    /** We stand on (row, col) after "step" moves. Counts the ways to finish the path. */
    static int walk(int row, int col, int step) {
        if (step == path.length()) {
            return row == n && col == 1 ? 1 : 0;
        }
        blocked[row][col] = true;
        int paths = 0;
        for (int d = 0; d < 4; d++) {
            if (path.charAt(step) != '?' && path.charAt(step) != LETTERS.charAt(d)) continue;
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c]) continue;
            paths += walk(r, c, step + 1);
        }
        blocked[row][col] = false;               // undo: other paths may use this square
        return paths;
    }
}
```

If you run this version or the next one, use a small grid, such as 15 question marks. The CSES example already needs 1,083,166,433 calls here.

#### Time complexity

**O(3^(n²))** as an upper bound: there are n² − 1 moves, and after the first one, at most three directions are free, because we came from the fourth. The work per call is constant. The real number is smaller, but it explodes. I counted the calls for grids full of question marks:

| Grid | Paths | Calls |
|---|---|---|
| 3 × 3 | 2 | 79 |
| 4 × 4 | 8 | 2,111 |
| 5 × 5 | 86 | 153,745 |
| 6 × 6 | 1,770 | 31,811,177 |
| 7 × 7 | 88,418 | 19,012,099,005 |

For the last line I let a C version of the same search run to the end. 19 billion calls are about 190 times the 10^8 simple steps of the rough guide, and one call is more than one step.

#### Space complexity

**O(n²)**: the grid, and at most n² open calls, 49 for the real grid.

#### The bridge to the next approach

> "19 billion calls for 88,418 results. Where does the time go? In the table, `RDDLU` walks over the target square after four moves and carries on. But the target must be the last square. Whoever enters it earlier can never enter it again. So this is lost at once."

### Approach 2: Stop at the target (still too slow for 7 × 7)

#### What I say out loud

> "The lower left square has to be the last one. So whenever I arrive there, the path is over. If all moves are used, I count one. Otherwise zero. I don't continue from there."

#### Intuition

Dropping a partial solution that cannot be completed is called **pruning**. A prune is allowed only if it never throws away a real solution. (See [[a9-pruning|Pruning]].) So for each one I need an argument, not only a feeling.

Here it is short. Each square is visited once. If the target is visited in move 4, it cannot also be the square of the last move.

#### Algorithm

As in Approach 1, with another first step: if the current square is the target, return 1 if all moves are used, else 0. The separate test for the last step is no longer needed. When all moves are used, every square is visited, and the path would have stopped at the target if it had met it earlier. So the last square can only be the target.

#### Why it is correct

- A full path has the target at the end and nowhere else. The new test never stops such a path before its end.
- What is counted is a path that stands on the target after exactly n² − 1 moves without reuse. That is a full path.
- The method never reads a letter beyond the end of the description. For that, it would have to stand on a square other than the target after n² − 1 moves. But then all squares would be visited, including the target, where it would have stopped.

#### Dry run

`R???????` again. These are the six partial paths that now end early at the target, in the order of the program.

| Letters | Move number at the target | Before | Now |
|---|---|---|---|
| `RDDL` | 4 | 1 more call | stop |
| `RDLD` | 4 | 4 more calls | stop |
| `RDRDLL` | 6 | 1 more call | stop |
| `RRDDLL` | 6 | 2 more calls | stop |
| `RRDLDL` | 6 | 1 more call | stop |
| `RRDLLD` | 6 | 2 more calls | stop |

That is 11 calls less: 29 instead of 40. The path `RRDDLULD` reaches the target in move 8, the last one, and counts.

#### Java code

```java title="Approach 2: the target ends the path (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int[] ROW_STEP = {1, -1, 0, 0}; // row change for D, U, L, R
    static final int[] COL_STEP = {0, 0, -1, 1}; // column change for D, U, L, R
    static final String LETTERS = "DULR";
    static String path;
    static int n;                                // the grid is n x n
    static boolean[][] blocked;                  // visited squares, and a wall around the grid

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        path = in.readLine().trim();
        n = (int) Math.round(Math.sqrt(path.length() + 1));   // 48 letters: 7 x 7
        blocked = new boolean[n + 2][n + 2];
        for (int i = 0; i < n + 2; i++) {
            blocked[0][i] = blocked[n + 1][i] = blocked[i][0] = blocked[i][n + 1] = true;
        }
        System.out.println(walk(1, 1, 0));
    }

    /** We stand on (row, col) after "step" moves. Counts the ways to finish the path. */
    static int walk(int row, int col, int step) {
        if (row == n && col == 1) {              // the target must be the last square
            return step == path.length() ? 1 : 0;
        }
        blocked[row][col] = true;
        int paths = 0;
        for (int d = 0; d < 4; d++) {
            if (path.charAt(step) != '?' && path.charAt(step) != LETTERS.charAt(d)) continue;
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c]) continue;
            paths += walk(r, c, step + 1);
        }
        blocked[row][col] = false;               // undo: other paths may use this square
        return paths;
    }
}
```

#### Time complexity

**O(3^(n²))** as an upper bound, as before. Counted for question marks: 90,398 calls for 5 × 5, 18,454,290 for 6 × 6, and 10,944,913,053 for 7 × 7 (again with a C version). It saves a bit less than half.

#### Space complexity

**O(n²)**: the grid and the open calls.

#### The bridge to the next approach

> "Half of 19 billion is still 11 billion. The early target was a mistake at one particular square. I need a kind of mistake that happens all over the grid. On the 3 × 3 grid I saw one: I ran straight into the wall and had free squares on both sides. I turn to one side, and the other side is lost."

### Approach 3: Stop when the free squares are cut in two

#### What I say out loud

> "Suppose I can't go straight on, because there's a wall or a visited square. And the squares to my left and right are both free. Then my own path, together with that wall or visited square, separates left from right. I can go to one side only and never get to the other. So no full path exists from here."

#### Intuition

Two positions on a 5 × 5 grid. `#` is visited, `X` is the current square, and `T` is the target. The letters a and b mark the two pieces of free squares.

```text
RRDDDD: ahead is the wall        RRRRDDDLLUU: ahead is (1,3), visited

      # # # b b                        # # # # #
      a a # b b                        a a X b #
      a a # b b                        a a # b #
      a a # b b                        a a # # #
      T a X b b                        T a a a a
```

On the left, the path runs down to the bottom row. It is a fence between a and b. On the right, the path went around, came up to X, and touches its own earlier part. The two free squares b are locked in. In both pictures, X can move to an a or to a b, but no a touches a b.

The rule looks only at the four neighbours of X. So it costs almost nothing:

| Up and down | Left and right | Meaning | Decision |
|---|---|---|---|
| both blocked | both free | we move vertically and must turn | stop |
| both free | both blocked | we move horizontally and must turn | stop |
| anything else | | at least one side is closed, or we can go straight on | go on |

One of the "blocked" neighbours is always the square we came from.

#### Algorithm

1. The target test, as before.
2. If `cutInTwo(row, col)` is true, return 0.
3. The rest as before: mark, try the directions, unmark.

#### Why it is correct

We have to show that a full path can never continue from such a position. Say we came from below and arrived at X. The square A above X is blocked. L on the left and R on the right are free.

**Case 1: A was visited.** The path went through A at some time and later reached X. Take this part of the path and add the step from X to A. That gives a closed loop. It passes X in a straight line, from below to above, so L is on one side of the loop and R on the other: one is inside, and one is outside. All later moves go between free squares, and a move cannot cross the loop, because the loop consists of visited squares. So after the next move we stay on one side forever.

**Case 2: A is the wall.** The path began in the corner of the grid, which touches the wall as well. So the path from the start to X and the wall together form a closed fence. L and R are on different sides of it again.

In both cases, L and R would both have to be visited later, and that is impossible. The number of full paths from here is 0, and returning 0 is right.

The same holds for the other three directions of arrival, turned by 90 degrees.

**The start** needs a look, because nobody arrived there. In the corner, up and left are blocked, right and down are free. Neither line of the rule applies.

#### Dry run

`R???????` on the 3 × 3 grid, all 19 calls. A square is written as (row, column).

```mermaid title="Approach 3 for R???????: where the search stops"
flowchart TD
    A["(1,1), (1,2)"] --> B["(2,2)"]
    A --> C["(1,3), (2,3)"]
    B --> B1["X: (3,2) cut in two"]
    B --> B2["X: (2,1), then target too early"]
    B --> B3["X: (2,3) cut in two"]
    C --> D["(3,3), (3,2)"]
    C --> E["(2,2)"]
    D --> D1["(2,2), (2,1), (3,1): full path"]
    D --> D2["X: target too early"]
    E --> E1["X: (3,2) cut in two"]
    E --> E2["X: (2,1), then target too early"]
```

Take the first X. The state of the grid there:

```text
# # .       (1,1) and (1,2) are visited
. # .       (2,2) is visited, we came from there
T X .       below X is the wall, T and (3,3) are free: cut in two
```

In Approach 2, this position still led to four more calls. Now it is the end. After returning, the program unmarks (2, 2) as soon as its three directions are done, and goes on with (1, 3).

#### Java code

```java title="Approach 3: stop when the free squares are cut in two"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int[] ROW_STEP = {1, -1, 0, 0}; // row change for D, U, L, R
    static final int[] COL_STEP = {0, 0, -1, 1}; // column change for D, U, L, R
    static final String LETTERS = "DULR";
    static String path;
    static int n;                                // the grid is n x n
    static boolean[][] blocked;                  // visited squares, and a wall around the grid

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        path = in.readLine().trim();
        n = (int) Math.round(Math.sqrt(path.length() + 1));   // 48 letters: 7 x 7
        blocked = new boolean[n + 2][n + 2];
        for (int i = 0; i < n + 2; i++) {
            blocked[0][i] = blocked[n + 1][i] = blocked[i][0] = blocked[i][n + 1] = true;
        }
        System.out.println(walk(1, 1, 0));
    }

    /** We stand on (row, col) after "step" moves. Counts the ways to finish the path. */
    static int walk(int row, int col, int step) {
        if (row == n && col == 1) {              // the target must be the last square
            return step == path.length() ? 1 : 0;
        }
        if (cutInTwo(row, col)) return 0;
        blocked[row][col] = true;
        int paths = 0;
        for (int d = 0; d < 4; d++) {
            if (path.charAt(step) != '?' && path.charAt(step) != LETTERS.charAt(d)) continue;
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c]) continue;
            paths += walk(r, c, step + 1);
        }
        blocked[row][col] = false;               // undo: other paths may use this square
        return paths;
    }

    /** True if we cannot go straight on, but both sides are free. */
    static boolean cutInTwo(int row, int col) {
        boolean up = blocked[row - 1][col], down = blocked[row + 1][col];
        boolean left = blocked[row][col - 1], right = blocked[row][col + 1];
        return (up && down && !left && !right) || (left && right && !up && !down);
    }
}
```

#### Time complexity

**O(3^(n²))** as an upper bound. I have no better formula, but the count is a different world: 6,735 calls for 5 × 5, 348,383 for 6 × 6, and 46,816,433 for 7 × 7, all with question marks. That is 234 times fewer than in Approach 2. For the CSES example it is 2,642,437 calls.

47 million short calls are close to the limit of one second by the rough guide. On my laptop the program passed, but on a slower judge I would not rely on it.

#### Space complexity

**O(n²)**: the grid and at most 49 open calls.

#### The bridge to the next approach

> "The cut rule notices that two pieces are separated. But a path can be lost in another way: it leaves a single square behind, a dead end. A square in the middle of a path needs a way in and a way out. If a free square has only one free neighbour left, it can still be visited only if I'm next to it and go there right now."

### Approach 4: Enter dead ends at once (recommended)

#### What I say out loud

> "After arriving on a square, I look at its free neighbours. For each of them I count how many free neighbours it has itself. If it has at least two, it can wait. If it has fewer than two, then I must be one of its two connections, so my next move has to go there. If two neighbours need that at the same time, I can't satisfy both, and I stop. The target is the exception: it needs a way in, but no way out."

#### Intuition

Every square on a path, except the first and the last, has two connections: the square before it and the square after it. For a free square, the only candidates are its free neighbours and, if it is next to us, our own square X.

In these pictures, the numbers are the free neighbours of the squares next to X:

```text
3 x 3 after R                    5 x 5 after DDRUURRRDDDDLLURU
one square with 1: go there      two squares with 1: stop

      # X 1                            # # # # #
      . 3 .                            # # . 1 #
      T . .                            # # 1 X #
                                       . . # # #
                                       T . # # #
```

On the left, the corner (1, 3) has one free neighbour, the square below it. If X goes down now, the corner can be entered later from below, but then there is no way out. So the path must go into the corner now, and leave it downwards.

On the right, (2, 4) and (3, 3) both have only the free neighbour (2, 3). Both need X as their other connection. But the path leaves X only once.

#### Algorithm

1. Test the target and the cut, as before. Mark the square.
2. For each free neighbour that is not the target: count its free neighbours with `exits`. The current square is marked already, so it is not counted.
3. If the count is below 2, this direction is **forced**. If another direction is forced already, unmark the square and return 0.
4. Try the directions as before. If one is forced, try only that one. It must still agree with the letter.
5. Unmark the square and return the sum.

#### Why it is correct

**The forced move.** Let N be a free neighbour of the current square X, and not the target. In any full path from here, N is visited later and is not the last square. So it has a square before it and a square after it. Both are different, and each is X or a free neighbour of N. If N has at most one free neighbour, then X must be one of the two. We stand on X, so X can only be the square *before* N. So N is the next square. All other directions lead to no full path, and skipping them loses nothing.

**Two forced moves.** Only one square can come next. So no full path exists, and 0 is right.

**The target** needs only a square before it. One free neighbour is enough, so it must be left out of this test.

**The letters** are not affected. If the forced direction contradicts the letter, the loop finds no allowed direction, and the sum is 0. That is right, because the only possible move is forbidden.

**Why looking at the neighbours of X is enough.** Marking X takes one free neighbour away from the squares next to X, and from no others. So a square can become a dead end only when we arrive next to it, and that is when we look.

**The 20-second version to say to the interviewer:**

> "I follow all paths and stop in three cases. At the target too early, because it must be last. When I can't go straight on and both sides are free, because the visited squares separate the sides, and I could visit only one of them. And I look for dead ends: a free square with fewer than two free neighbours must be entered now, and two of them at once are impossible. Each stop is proved to have zero full paths behind it, so the count stays exact."

#### Dry run

`R???????` on the 3 × 3 grid. "Free neighbours" lists the squares next to the current one, with the number that `exits` returns.

| Step | Square | Free neighbours | Forced | Letter | Next |
|---|---|---|---|---|---|
| 0 | (1, 1) | (2, 1): 2, (1, 2): 2 | none | `R` | right |
| 1 | (1, 2) | (2, 2): 3, (1, 3): 1 | right | `?` | right |
| 2 | (1, 3) | (2, 3): 2 | none | `?` | down, the only way |
| 3 | (2, 3) | (3, 3): 1, (2, 2): 2 | down | `?` | down |
| 4 | (3, 3) | (3, 2): 2 | none | `?` | left, the only way |
| 5 | (3, 2) | (2, 2): 1, target | up | `?` | up |
| 6 | (2, 2) | (2, 1): 1 | left | `?` | left |
| 7 | (2, 1) | target | none | `?` | down |
| 8 | (3, 1) | | | | target after 8 moves: **1** |

On the way back, all nine squares are unmarked, the last one first, except the target, which was never marked. The answer is 1.

The path is found without a single wrong step: 9 calls for 9 squares. The earlier approaches needed 40, 29 and 19 calls.

#### Java code

```java title="Approach 4: target, cut and dead ends (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int[] ROW_STEP = {1, -1, 0, 0}; // row change for D, U, L, R
    static final int[] COL_STEP = {0, 0, -1, 1}; // column change for D, U, L, R
    static final String LETTERS = "DULR";
    static String path;
    static int n;                                // the grid is n x n
    static boolean[][] blocked;                  // visited squares, and a wall around the grid

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        path = in.readLine().trim();
        n = (int) Math.round(Math.sqrt(path.length() + 1));   // 48 letters: 7 x 7
        blocked = new boolean[n + 2][n + 2];
        for (int i = 0; i < n + 2; i++) {
            blocked[0][i] = blocked[n + 1][i] = blocked[i][0] = blocked[i][n + 1] = true;
        }
        System.out.println(walk(1, 1, 0));
    }

    /** We stand on (row, col) after "step" moves. Counts the ways to finish the path. */
    static int walk(int row, int col, int step) {
        if (row == n && col == 1) {              // the target must be the last square
            return step == path.length() ? 1 : 0;
        }
        if (cutInTwo(row, col)) return 0;
        blocked[row][col] = true;
        int forced = -1;                         // the direction we have to take, if any
        for (int d = 0; d < 4; d++) {
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c] || (r == n && c == 1) || exits(r, c) >= 2) continue;
            if (forced != -1) {                  // two squares both have to be next
                blocked[row][col] = false;
                return 0;
            }
            forced = d;
        }
        int paths = 0;
        for (int d = 0; d < 4; d++) {
            if (forced != -1 && d != forced) continue;
            if (path.charAt(step) != '?' && path.charAt(step) != LETTERS.charAt(d)) continue;
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c]) continue;
            paths += walk(r, c, step + 1);
        }
        blocked[row][col] = false;               // undo: other paths may use this square
        return paths;
    }

    /** True if we cannot go straight on, but both sides are free. */
    static boolean cutInTwo(int row, int col) {
        boolean up = blocked[row - 1][col], down = blocked[row + 1][col];
        boolean left = blocked[row][col - 1], right = blocked[row][col + 1];
        return (up && down && !left && !right) || (left && right && !up && !down);
    }

    /** How many free neighbours a square has. */
    static int exits(int row, int col) {
        int free = 0;
        for (int d = 0; d < 4; d++) {
            if (!blocked[row + ROW_STEP[d]][col + COL_STEP[d]]) free++;
        }
        return free;
    }
}
```

#### Time complexity

**O(3^(n²))** as an upper bound. The bound does not show the effect of the rules, so here are the counted calls with question marks only:

| Grid | Approach 1 | Approach 2 | Approach 3 | Approach 4 |
|---|---|---|---|---|
| 3 × 3 | 79 | 50 | 30 | 18 |
| 4 × 4 | 2,111 | 1,274 | 308 | 112 |
| 5 × 5 | 153,745 | 90,398 | 6,735 | 1,701 |
| 6 × 6 | 31,811,177 | 18,454,290 | 348,383 | 44,106 |
| 7 × 7 | 19,012,099,005 | 10,944,913,053 | 46,816,433 | 2,866,561 |

A call costs a constant amount of work: four neighbours, and up to four looks at each. For 7 × 7 there are 2,866,561 calls and 3,322,583 calls of `exits`. That is far below the limit. The CSES example needs 117,844 calls.

This is the one place where a measured time helps, because the limit is one second. The whole program took 0.10 to 0.12 seconds for 48 question marks, including the start of the Java machine. I ran it five times with OpenJDK 17 on one laptop (Apple M2 Pro) that was doing other work at the same time. Approach 3 took 0.52 to 0.53 seconds in the same way. The judge's machine may be faster or slower.

**Which rule does the work?** Without the cut rule, the dead-end rule alone needs 9,755,564 calls. The cut rule alone needs 46,816,433. Together they need 2,866,561. They find different mistakes.

#### Space complexity

**O(n²)**: the grid with its wall, and at most 49 open calls. That is no depth to worry about.

#### The bridge to the next approach

> "This is done for 7 × 7. One kind of repetition is left, though. Two paths can visit the same squares in a different order and arrive at the same square. From there, everything is the same: the same free squares, the same letters. I count the rest twice."

### Alternative: remember the count for each position

Ten times fewer calls, but each one needs a look into a hash map. For 7 × 7 the gain is not noticeable. Pick it for a larger grid, or when the number of full paths gets too large to walk along each of them.

#### What I say out loud

> "What can still happen depends on two things: which squares are visited, and where I stand. The number of the move follows from the number of visited squares, so the letters that are left are the same too. I store the result under this pair. When I come to it again, I return the stored number."

#### Intuition

Two beginnings on the 4 × 4 grid. The numbers show the order of the visits.

```text
DDRRULUR              RDLDRRUU

 1 8 X .               1 2 X .
 2 7 6 .               4 3 8 .
 3 4 5 .               5 6 7 .
 T . . .               T . . .
```

The same eight squares are visited, and both stand on (1, 3) after 8 moves. So the number of ways to finish is the same: 1. Storing results of repeated subproblems is called **memoization**.

The visited squares fit into the bits of a `long`: one bit per square, 49 bits. (See [[a13-bitmasking|Bitmasking]].) The position is a number from 0 to 48. Both together become one key: `visited · 49 + position`. It is smaller than 2^55, so it fits.

#### Algorithm

As in Approach 4, with these additions:

1. Each call receives `visited`, the bits of all squares visited before the current one.
2. After the cut test, look up the key. If it is there, return the stored number.
3. Otherwise compute the number, store it, and return it. Store also the 0 of the case with two forced moves.

#### Why it is correct

The result of a call depends on the free squares, on the current square and on the letters from `step` on. The free squares follow from `visited`. `step` is the number of 1 bits in `visited`. So two calls with the same key have the same result, and the stored number can replace the search.

The key is exact. Different pairs give different numbers, since the position is below n². So no two situations are mixed up.

#### Dry run

`???????????????` (15 question marks, 4 × 4). The program makes 91 calls instead of 112 and finds 8 paths. It stores 71 numbers and uses a stored one six times. The first four of the six:

| Stored when coming from | Used when coming from | Square | Value |
|---|---|---|---|
| `DDRUURRDLDR` | `DDRRULURRDD` | (3, 4) | 1 |
| `DDRRULUR` | `RDLDRRUU` | (1, 3) | 1 |
| `DDRUURRDLDRDLL` | `RRRDDDLUULLDRD` | (4, 2) | 1 |
| `DRURRDLDRDLLUL` | `RRRDDDLLURULLD` | (3, 1) | 1 |

The second line is the picture above.

#### Java code

```java title="Alternative: remember results by visited squares and position"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static final int[] ROW_STEP = {1, -1, 0, 0}; // row change for D, U, L, R
    static final int[] COL_STEP = {0, 0, -1, 1}; // column change for D, U, L, R
    static final String LETTERS = "DULR";
    static String path;
    static int n;                                // the grid is n x n
    static boolean[][] blocked;                  // visited squares, and a wall around the grid
    static Map<Long, Integer> known;       // visited squares + position -> paths

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        path = in.readLine().trim();
        n = (int) Math.round(Math.sqrt(path.length() + 1));   // 48 letters: 7 x 7
        blocked = new boolean[n + 2][n + 2];
        for (int i = 0; i < n + 2; i++) {
            blocked[0][i] = blocked[n + 1][i] = blocked[i][0] = blocked[i][n + 1] = true;
        }
        known = new HashMap<>();
        System.out.println(walk(1, 1, 0, 0L));
    }

    /** As before. "visited" has one bit for every square visited before this one. */
    static int walk(int row, int col, int step, long visited) {
        if (row == n && col == 1) {              // the target must be the last square
            return step == path.length() ? 1 : 0;
        }
        if (cutInTwo(row, col)) return 0;
        int square = (row - 1) * n + col - 1;
        long key = visited * (n * n) + square;
        Integer before = known.get(key);
        if (before != null) return before;       // same squares used, same position: same answer
        long now = visited | 1L << square;
        blocked[row][col] = true;
        int forced = -1;                         // the direction we have to take, if any
        for (int d = 0; d < 4; d++) {
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c] || (r == n && c == 1) || exits(r, c) >= 2) continue;
            if (forced != -1) {                  // two squares both have to be next
                blocked[row][col] = false;
                known.put(key, 0);
                return 0;
            }
            forced = d;
        }
        int paths = 0;
        for (int d = 0; d < 4; d++) {
            if (forced != -1 && d != forced) continue;
            if (path.charAt(step) != '?' && path.charAt(step) != LETTERS.charAt(d)) continue;
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (blocked[r][c]) continue;
            paths += walk(r, c, step + 1, now);
        }
        blocked[row][col] = false;
        known.put(key, paths);
        return paths;
    }

    /** True if we cannot go straight on, but both sides are free. */
    static boolean cutInTwo(int row, int col) {
        boolean up = blocked[row - 1][col], down = blocked[row + 1][col];
        boolean left = blocked[row][col - 1], right = blocked[row][col + 1];
        return (up && down && !left && !right) || (left && right && !up && !down);
    }

    /** How many free neighbours a square has. */
    static int exits(int row, int col) {
        int free = 0;
        for (int d = 0; d < 4; d++) {
            if (!blocked[row + ROW_STEP[d]][col + COL_STEP[d]]) free++;
        }
        return free;
    }
}
```

#### Time complexity

**O(2^(n²) · n²)** as an upper bound: the number of possible keys, with expected constant work each, assuming that the hash codes spread well. The real numbers for 48 question marks: 294,504 calls, of which 27,269 were answered from the map. The time for the whole program was about the same as for Approach 4, because a map access costs more than looking at a few neighbours.

For an 8 × 8 grid the gap is larger. With C++ versions of both searches I counted 351,238,706 calls without and 12,786,833 calls with stored results, for 8,934,966 paths. The key then needs more than 64 bits, so the formula above must be replaced by a pair.

#### Space complexity

**O(number of stored keys)**: 197,446 entries for 7 × 7 and 8,576,207 for 8 × 8. Besides that, O(n²).

## 5. Comparison table

n is the side of the grid, 7 for the real input. The bound 3^(n²) is the same for all searches and far too high. So the second table shows the counted calls.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow every path (too slow for 7 × 7) | O(3^(n²)) | O(3^(n²)) | O(n²) |
| 2. Stop at the target (still too slow) | O(3^(n²)) | O(3^(n²)) | O(n²) |
| 3. Stop when cut in two | O(3^(n²)), far less in practice | O(3^(n²)) | O(n²) |
| 4. Enter dead ends at once | O(3^(n²)), far less in practice | O(3^(n²)) | O(n²) |
| Alternative: remember results | O(2^(n²) · n²), if hash codes spread well | O(2^(n²) · n²) keys, slower if many keys collide | one entry per visited state |

| Approach | Calls, 48 question marks | Calls, CSES example |
|---|---|---|
| 1 | 19,012,099,005 | 1,083,166,433 |
| 2 | 10,944,913,053 | 628,742,187 |
| 3 | 46,816,433 | 2,642,437 |
| 4 | 2,866,561 | 117,844 |
| Alternative | 294,504 | 42,895 |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow every path | Correct without any argument | Minutes for 7 × 7 | To check the others on small grids |
| 2. Stop at the target | One line, easy to prove | Saves less than half | As a first step |
| 3. Stop when cut in two | Two lines, 234 times fewer calls | Needs the fence argument; close to the limit | If time is short |
| 4. Enter dead ends at once | Far below the limit | More code, one exception for the target | The answer |
| Alternative: remember results | Fewest calls; helps on larger grids | Map access and memory; key must fit | From 8 × 8 on |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Build it in stages: first the plain search, tested on 3 × 3 and 4 × 4, and then one rule after the other. After each rule, the counts 2, 8 and 86 must stay the same.

**What if I only find the cut rule?** Then I have Approach 3 with 47 million short calls. It may pass, and it passed on my laptop. I would say that it is close to the limit and name dead ends as the next idea.

**Is it optimal?** I cannot show that. The search still makes 2.9 million calls for 88,418 paths of 49 squares, which are 4.3 million squares in total. The calls are fewer than that, because paths share their beginnings. So little is wasted, and a further rule has little to gain.

**When to stop:** when the count of calls is some millions. A full test whether the free squares are still connected would find more hopeless positions, but it costs up to 49 steps per call. It is not needed here.

## 7. Interview script: code it and test it

### What I say while coding

> "I put a wall around the grid, as blocked squares. Then I never compare indices with the border."

> "The grid size comes from the length of the line. For the judge it's always 7, but I can test on small grids."

> "The order of the directions must be the same in three places: the row steps, the column steps and the letters `DULR`. I write them below each other."

> "First the target, because it needs no mark and no other test. Then the cut. Then I mark the square, and only then I count the exits of the neighbours. The current square must not count as free."

> "If I return in the middle, I unmark first. Every way out of the method after the marking line has to unmark."

### Testing out loud

**Normal case:** `R???????` gives 1 after 9 calls, as in the dry run. The CSES example gives `201`.

**48 question marks:** gives `88418`, the number from the statement, after 2,866,561 calls. All squares are unmarked at the end.

**All letters given, Example 2:** each call has one allowed direction. 49 calls, `1`. No rule stops the path. That is a good test for the rules: a real path must pass all of them.

**The last letter wrong, `…DDDU`:** the path follows the correct one for 47 moves. From the last square before the target, `U` leads to a visited square. 48 calls, `0`.

**First letter `U`:** the square above the start is the wall. One call, `0`.

**Target too early, `DDDDDD` and 42 question marks:** six moves down lead to the target at step 6. That is not 48, so `0`, after 7 calls.

**Official tests:** Approach 3, Approach 4 and the alternative print the expected output on all 12 CSES tests stored with this site. Approach 2 is correct on 10 of them, and Approach 1 on 9. I stopped them on the others after 12 seconds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Every square once, start and target, 48 letters |
| Small grid by hand | 4 min | 3 × 3, both paths, one way to get stuck |
| Plain search in words | 3 min | Mark, explore, unmark; why it is too slow |
| Finding the rules | 10 min | Target, cut, dead end, each with its reason |
| Code | 12 min | Search first, then one rule at a time |
| Test | 6 min | 2, 8 and 86 paths; `R???????` by hand |
| Follow-ups | 7 min | Other start squares, obstacles, larger grids |

**Where the time should go:** the reasons for the rules. A wrong rule gives a wrong count, and nobody sees it from the code.

**If you get stuck:**

1. Get the plain search right first. It gives you numbers to compare with.
2. Draw a 5 × 5 grid, lose on purpose, and circle the squares that cannot be reached any more. Then ask what the position looked like one move earlier.
3. If a rule changes the count on 4 × 4, print a path that the plain search finds and the new version does not. Follow it square by square until the rule stops it.
4. If you run out of time, give Approach 3 and explain the dead-end rule in words.

## 9. Interviewer challenges

### About correctness

#### How can you be sure that a rule removes no valid path?

**What they are testing:** whether you can prove a prune, and also test it.

**How to reason:** assume that a full path continues from the position, and look for a contradiction.

**What I say:** "For the cut: a full path would have to visit both sides, but visited squares separate them. For the dead end: each inner square of a path needs two neighbours on the path. If only one free neighbour is left, I must be the other one, and I can only be the one before it. As a test, I compare with the plain search on all small grids: 2, 8, 86, and random patterns."

**Nuance:** the reverse is not needed. The rules may miss hopeless positions. That only costs time, never correctness.

#### Is the cut rule also right if the path starts somewhere in the middle?

**What they are testing:** whether you know which assumption your proof uses.

**How to reason:** go back to the case in which the square ahead is the wall. Where did the fence come from?

**What I say:** "Not in this form. If the square ahead is the wall, my argument needs the path to start at the wall as well. Then path and wall make a closed fence. A path that starts in the middle and runs into the wall leaves an open end behind it, and one can walk around that end. So for a start in the middle, I'd use the rule only when the square ahead was visited."

**Nuance:** the same care is needed for obstacles inside the grid. An obstacle ahead does not close the fence, unless it is connected to the wall. The dead-end rule needs no such assumption. With another start it stays as it is, and with obstacles as well.

### About performance

#### Can you use symmetry and count only half of the paths?

**What they are testing:** whether you check a known trick instead of repeating it.

**How to reason:** look for a mirror that maps the start and the target to a legal pair again.

**What I say:** "If start and target were opposite corners, I could mirror at the diagonal and count only the paths that start downwards. Here the target is below the start. The mirror that fits is upside down, but it exchanges start and target, so I also have to read the path backwards. It pairs paths by their first and last letters, and that doesn't halve the search at the first move."

**Nuance:** the numbers show it. 45,647 paths begin with `D` and 42,771 with `R`, so doubling one of them is wrong. And 45,647 paths *end* with `D`, which is the pair that the mirror predicts. With given letters, the pattern would have to be symmetric too.

#### Your upper bound is astronomically large. Why should I believe that it is fast?

**What they are testing:** an honest treatment of a search without a useful formula.

**How to reason:** say what you know: the size is fixed, and the worst input is known.

**What I say:** "The grid is always 7 × 7. And 48 question marks are the worst input for my program: a letter can only remove branches, it never adds one. So I count the calls for this one input, and I get 2.9 million. No other input can need more."

**Nuance:** this argument works because the size is fixed. For a general n, I would have to say that the time grows exponentially. From 6 × 6 to 7 × 7, the calls already grow by a factor of 65.

## 10. Follow-up questions the interviewer might ask

**"Print one path that fits, or say that there is none."**
Return a boolean instead of a count, stop at the first success, and keep the chosen letters in an array of 48 characters. The bound stays O(3^(n²)) time and O(n²) memory. In the worst case, when no path fits, the whole search still runs.

**"Some squares are blocked and must not be visited."**
Mark them in the beginning, and count how many squares are left. The dead-end rule and the target rule stay valid. The cut rule may be used only if the square ahead was visited by the path. O(3^(n²)) time as an upper bound, O(n²) memory.

**"The grid is 8 × 8."**
Remember results for visited squares and position, with a pair as the key. I counted 12.8 million calls and 8.6 million stored entries for question marks only. O(2^(n²) · n²) time as an upper bound, and memory for all entries is then the real problem.

**"There are no letters, only the number of full paths is wanted, for larger grids."**
Then the order of the moves does not matter any more, and one can go through the squares line by line. The state is how the pieces of the path cross the border between finished and unfinished squares. For width n that is O(n² · 3^n) states as a rough upper bound, with O(3^n) memory. It does not work for the original problem, because a letter belongs to a move number, and this method does not know at which move a square is visited.

**"The path does not have to visit every square."**
Then the cut rule and the dead-end rule are both wrong, because squares may be left out. With a fixed number of moves k, only the distance helps: stop if the target is further away than the number of moves left, or if the difference is odd. O(3^k) time, O(n² + k) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing 88418 for question marks and optimizing nothing else.** One given letter brings back the full search.
- **Adding a rule because it feels right.** For example: "stop when both sides are free". Without the condition that the way ahead is blocked, 3 × 3 gives 1 instead of 2, and 5 × 5 gives 3 instead of 86.
- **Doubling the paths that start downwards.** That gives 91,294 for the empty pattern.
- **Checking the whole grid in every call.** A flood fill is a correct test, but the two local rules do nearly the same for a fraction of the cost.

### Implementation mistakes

Every number below comes from making the mistake in Approach 4 and running it.

> [!MISTAKE] Returning without unmarking
> If the return for two forced moves forgets `blocked[row][col] = false`, the grids 3 × 3 and 4 × 4 still give the right 2 and 8, because this case never happens there. 5 × 5 gives 17 instead of 86, and the CSES example gives 0. So test at least 5 × 5.

> [!MISTAKE] Treating the target like every other square
> The target needs no way out. If it is not left out of the dead-end test, the program is forced into the target too early, and every grid that I tried gives 0.

- **Never unmarking a square:** 3 × 3 gives 1 instead of 2, and the CSES example gives 0.
- **Returning 1 at the target without looking at `step`:** short paths count as well. 3 × 3 gives 3, and the CSES example gives 4039.
- **Mixing up the order of the letters,** `DURL` with the steps for `DULR`: all inputs with only question marks stay right, but `R???????` gives 0 instead of 1.
- **Counting the exits before marking the current square:** the results stay right, but every neighbour gets one exit too many, so fewer dead ends are found.
- **In the alternative, using only `visited` as the key,** without the position: 5 × 5 gives 256 instead of 86. The smaller grids are still right.

## 12. Pattern recognition

**The pattern:** backtracking on a grid with proved prunes. The frame is always the same: mark, explore, unmark. The work lies in finding cheap local tests for "this can never be completed".

**Signals in the problem statement:**

- Every square has to be visited exactly once.
- A small fixed grid, and a time limit that the plain search misses.
- The number of solutions is given and is small. So the waste is in the hopeless beginnings.
- Partly given information that only removes choices.

**Related problems in this list:**

- [[nc-word-search|Word Search]]: the same marking and unmarking, with letters that guide the path.
- [[cses-chessboard-and-queens|Chessboard and Queens]]: early stops through constraints between pieces.
- [[cses-knight-s-tour|Knight's Tour]]: also visits every square once. There, going first to squares with few exits helps to find one path quickly.
- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: another search that becomes possible only through early stops.

**Takeaway:** when a search is too slow, do not make the steps faster first. Look at a lost position, and ask how early it could have been recognised.

## 13. 60-second revision card

**Key insight:** follow all paths, but stop when no full path can exist: at the target too early, when the free squares are cut in two, and when two dead ends need the next move. A single dead end decides the next move.

**Invariant:** when `walk` starts, the blocked squares are the wall and the squares of the current path before this one.

**Complexity:** exponential in general. For 48 question marks: 2,866,561 calls instead of 19 billion. Recursion depth 49.

**Code skeleton:**

```java title="Grid Path Description: target, cut, dead ends"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int[] ROW_STEP = {1, -1, 0, 0}, COL_STEP = {0, 0, -1, 1};
    static String path;
    static int n;
    static boolean[][] blocked;                  // visited, or wall

    public static void main(String[] args) throws IOException {
        path = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        n = (int) Math.round(Math.sqrt(path.length() + 1));
        blocked = new boolean[n + 2][n + 2];
        for (int i = 0; i < n + 2; i++) {
            blocked[0][i] = blocked[n + 1][i] = blocked[i][0] = blocked[i][n + 1] = true;
        }
        System.out.println(walk(1, 1, 0));
    }

    static int walk(int row, int col, int step) {
        if (row == n && col == 1) return step == path.length() ? 1 : 0;
        if (cutInTwo(row, col)) return 0;
        blocked[row][col] = true;
        int forced = -1, needy = 0, paths = 0;
        for (int d = 0; d < 4; d++) {
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (!blocked[r][c] && !(r == n && c == 1) && exits(r, c) < 2) {
                forced = d;
                needy++;
            }
        }
        for (int d = 0; d < 4 && needy < 2; d++) {
            if (forced != -1 && d != forced) continue;
            if (path.charAt(step) != '?' && path.charAt(step) != "DULR".charAt(d)) continue;
            int r = row + ROW_STEP[d], c = col + COL_STEP[d];
            if (!blocked[r][c]) paths += walk(r, c, step + 1);
        }
        blocked[row][col] = false;
        return paths;
    }

    static boolean cutInTwo(int row, int col) {
        boolean up = blocked[row - 1][col], down = blocked[row + 1][col];
        boolean left = blocked[row][col - 1], right = blocked[row][col + 1];
        return up == down && left == right && up != left;
    }

    static int exits(int row, int col) {
        int free = 0;
        for (int d = 0; d < 4; d++) {
            if (!blocked[row + ROW_STEP[d]][col + COL_STEP[d]]) free++;
        }
        return free;
    }
}
```

**Main traps:**

- Unmark on every way out after marking.
- The target needs only one free neighbour.
- The cut rule needs "blocked ahead", not only "both sides free".
- Count exits after marking the current square.
- Test with 2, 8 and 86 paths for 3 × 3, 4 × 4 and 5 × 5.

**What to say in one breath:** "I walk through the grid, mark visited squares and unmark them on the way back. The target must come last, so arriving early ends the path. If I can't go straight on and both sides are free, my path has separated them, so I stop. And a free neighbour with fewer than two exits must be visited now, so it decides my move, or ends the path if there are two of them. These rules never remove a full path, and they bring 19 billion calls down to about 3 million."
