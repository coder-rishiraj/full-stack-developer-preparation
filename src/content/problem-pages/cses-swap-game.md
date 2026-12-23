---
problemId: cses-swap-game
title: Swap Game
source: cses
sourceUrl: https://cses.fi/problemset/task/1670
difficulty: medium
patterns: [additional, bfs, state-space-search]
relatedLessons: [a8-bfs, a8-multi-source-bfs, a5-queue, a1-hashmap]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a 3 × 3 grid that contains each of the numbers 1 to 9 once. In one move you swap two numbers that stand next to each other, side by side or one above the other. How many moves do you need at least to reach the sorted grid?

```text
1 2 3
4 5 6
7 8 9
```

**Example 1**

- Input: `2 1 3` / `7 5 9` / `8 4 6`
- Output: `4`
- Why: swap 2 and 1, then 8 and 4, then 7 and 4, then 9 and 6. Fewer moves are not enough.

**Example 2** (an extra example)

- Input: `2 3 1` / `4 5 6` / `7 8 9`
- Output: `2`
- Why: 1 has to move two places to the left. Two swaps do that, and they also put 2 and 3 in place.

**What the problem statement guarantees**

- The grid has three lines with three integers, and contains 1, 2, …, 9.
- There are no other limits, because there is only this one grid size.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. There is no large n here. The question is how you organise a search so that it does not do the same work again and again. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Count: how many different moves are there in one grid? How many different grids are there?
3. Solve Example 1 by hand.
4. Write a program and test it on the sorted grid (answer 0), on Example 1, and on `9 8 7` / `6 5 4` / `3 2 1`.

> [!HINT] Hint 1: a small nudge
> There are 12 possible moves in every grid. So sequences of ten moves are far too many to try. But how many different grids can appear at all? Many sequences must lead to the same grid.

> [!HINT] Hint 2: the kind of tool you need
> Think of each whole grid as one point on a map. Two points are joined if one move leads from one to the other. You look for the shortest way between two points. Every step costs the same.

> [!HINT] Hint 3: almost the whole plan
> Search in rounds: first all grids that need one move, then two, and so on. Remember every grid that you have seen, and never put it into the queue again. For the memory you can use the grid as a text. It gets faster if you give every grid a number from 0 to 9! − 1 and use a plain array.

**Check yourself before revealing the walkthrough**

- [ ] My list of moves has 12 entries, and none joins the end of a row with the start of the next one
- [ ] I know the number of different grids without a calculator, roughly
- [ ] My program prints 0 for the sorted grid
- [ ] It answers the reversed grid quickly

## 3. Interview script: understand the problem (≈3 min)

**Me:** Each move swaps two neighbours, horizontally or vertically. No diagonals, and no swap around the edge?

**Interviewer:** Right.

**Me:** This looks like the sliding puzzle, but there is no empty square here. So any two neighbours can be swapped at any time.

**Interviewer:** Yes.

**Me:** Then every grid can be solved. I can carry 1 to its place, then 2, and so on. I ask because in the sliding puzzle half of the positions can't be solved. How many moves are there? In each row two horizontal pairs, that's 6. In each column two vertical pairs, 6 more. So 12.

```text
squares are numbered 0 to 8

0 - 1 - 2
|   |   |
3 - 4 - 5
|   |   |
6 - 7 - 8

6 horizontal pairs:  0-1 1-2   3-4 4-5   6-7 7-8
6 vertical pairs:    0-3 1-4 2-5         3-6 4-7 5-8
```

**Me:** Note that 2–3 and 5–6 are not neighbours, although the numbers follow each other. And the number of grids is 9 factorial, which is 362,880. That is small enough to visit all of them.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| The grid is always 3 × 3 with 1…9 | There are 9! = 362,880 different grids. One value per grid fits into memory with ease. |
| A move swaps two adjacent squares | 12 possible moves in every grid. Visiting all grids with all moves costs about 4.35 million steps. |
| Fewest moves | All moves count the same. The first time a round-based search reaches a grid, it has found its smallest number of moves. |
| Time limit 1 s | A few million cheap steps are fine. Trying 12^k sequences is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No diagonal swaps, no wrapping around | The list of 12 pairs above is complete. |
| There is no empty square | Every pair can always be swapped, so every grid can be solved, and I need no "impossible" case. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input contains a single grid | One search per run is enough. For many grids I would search once from the sorted grid (see the follow-ups). |

### Edge cases I will keep in mind

- The sorted grid: 0 moves.
- One horizontal swap: `2 1 3` / `4 5 6` / `7 8 9`. Answer 1.
- One vertical swap: `4 2 3` / `1 5 6` / `7 8 9`. Answer 1.
- 1 and 3 exchanged: `3 2 1` / `4 5 6` / `7 8 9`. Answer 3, not 1, because they are not neighbours.
- The hardest grid: `9 8 7` / `6 5 4` / `3 2 1`. Answer 16. (I computed all 362,880 answers. This is the only grid that needs 16.)

## 4. Think out loud: from first idea to best solution

> "First idea: try all sequences of moves, first the short ones. With 12 choices per move that explodes. But there are only 362,880 grids, so the sequences must meet in the same grids all the time. If I remember which grids I have seen, the work is bounded by the number of grids. Then I make the memory cheaper: first a map with texts, then a plain array with a number for each grid."

### Approach 1: Try all sequences, short ones first (too slow)

#### What I say out loud

> "I ask: can I sort the grid with 0 moves? With 1? With 2? For a given number I try every sequence of this length. The first number that works is the answer."

#### Intuition

For each length there is a tree of decisions: 12 branches per move. After the last move I look at the grid. Before I try the next branch, I swap the two numbers back. Trying and undoing is called **backtracking**.

```mermaid title="Example 2, sequences of length 2 (only some branches are drawn)"
flowchart TD
    A["2 3 1 (2 left)"] -->|"swap 0-1"| B["3 2 1 (1 left)"]
    A -->|"swap 1-2"| C["2 1 3 (1 left)"]
    A -.->|"never tried"| D["10 more branches"]
    B --> E["12 grids, none sorted"]
    C -->|"swap 0-1"| F["1 2 3: sorted"]
```

After the branch on the left fails, the program swaps 3 and 2 back and has the grid `2 3 1` again. Only then it tries the pair 1–2.

#### Algorithm

1. For moves = 0, 1, 2, …: call `solvable(moves)`. Stop at the first success.
2. `solvable(left)`: if `left` is 0, check whether the grid is sorted.
3. Otherwise, for each of the 12 pairs: swap, call `solvable(left - 1)`, swap back.
4. Return true as soon as one call returned true.

#### Why it is correct

All sequences of a length are tried before any longer one. So the first success has the smallest possible number of moves. There is a success at some point, because every grid can be solved. The lengths are repeated from the start each time, but that costs little: the last length has about 12 times as many sequences as the one before.

#### Dry run

Example 2: `2 3 1` in the first row, the rest is sorted.

| moves | What happens | Calls |
|---|---|---|
| 0 | the grid is not sorted | 1 |
| 1 | 12 swaps, no result is sorted; each swap is undone | 13 |
| 2 | swap 0–1 gives `3 2 1`; 12 second swaps fail; undo | 14 |
| 2 | swap 1–2 gives `2 1 3`; then swap 0–1 gives `1 2 3`: sorted | 2 |

That is 30 calls, and the answer is 2. For Example 1 with the answer 4, I counted 2817 calls.

#### Java code

```java title="Approach 1: try all sequences (only for small answers)"
import java.util.Scanner;

public class Main {
    // Squares are numbered 0..8, row by row. The 12 pairs of neighbours:
    static final int[][] PAIRS = {{0, 1}, {1, 2}, {3, 4}, {4, 5}, {6, 7}, {7, 8}, {0, 3}, {1, 4}, {2, 5}, {3, 6}, {4, 7}, {5, 8}};
    static int[] grid;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        grid = new int[9];
        for (int i = 0; i < 9; i++) {
            grid[i] = in.nextInt();
        }
        int moves = 0;
        while (!solvable(moves)) {
            moves++;                             // no sequence of this length works
        }
        System.out.println(moves);
    }

    /** Does some sequence of exactly "left" swaps sort the grid? */
    static boolean solvable(int left) {
        if (left == 0) {
            return isSorted();
        }
        for (int[] pair : PAIRS) {
            swap(pair[0], pair[1]);
            boolean works = solvable(left - 1);
            swap(pair[0], pair[1]);              // undo
            if (works) {
                return true;
            }
        }
        return false;
    }

    static boolean isSorted() {
        for (int i = 0; i < 9; i++) {
            if (grid[i] != i + 1) {
                return false;
            }
        }
        return true;
    }

    static void swap(int i, int j) {
        int number = grid[i];
        grid[i] = grid[j];
        grid[j] = number;
    }
}
```

#### Time complexity

**O(12^d)**, where d is the answer. All sequences of length d − 1 fail for certain, and there are 12^(d−1) of them. For the hardest grid that is 12^15, about 1.5 · 10^16. This is hopeless. An average grid needs about 9 moves, and 12^8 is already 430 million.

#### Space complexity

**O(d)**: one call per move, at most 17 nested calls, and one grid.

#### The bridge to the next approach

> "12^9 is about 5 billion sequences of nine moves. But there are only 362,880 grids. So on average, each grid is reached more than ten thousand times. It doesn't matter how I reached a grid, only how early. So I need a memory of grids. And if I go through the grids in rounds, first those with one move, then those with two, the first visit is the best one. I can ignore every later visit."

### Approach 2: Search the grids in rounds, stored as text

#### What I say out loud

> "I treat each grid as a point, and each move as a connection between two points. That is a graph, and I need a shortest path. All moves cost the same, so I use breadth-first search. As the key of a grid I write its nine digits as a text, and a map tells me the number of moves for each text."

#### Intuition

A graph does not have to be given in the input. It is enough to know the start and a rule that produces the neighbours. This is called an **implicit graph** or a **state graph**. Here a state is a whole grid. [[nc-open-the-lock|Open the Lock]] has the same idea with four wheels.

**Breadth-first search** (BFS) keeps a queue. It takes the oldest state, and appends all its neighbours that are new. So it finishes all states with k moves before it starts with k + 1. See [[a8-bfs|BFS and DFS]].

How the 362,880 grids spread over the rounds, seen from any start:

```text
moves   new grids        moves   new grids
  0             1          9        83,000
  1            12         10        76,688
  2            88         11        48,316
  3           470         12        18,975
  4         1,978         13         4,024
  5         6,658         14           382
  6        18,081         15            24
  7        38,936         16             1
  8        65,246
```

Notice round 2: there are 144 sequences of two moves, but only 88 new grids. The number of sequences keeps growing by a factor of 12, while the number of new grids shrinks after round 9.

#### Algorithm

1. Join the nine numbers to a text such as `213759846`.
2. Put it into the map with 0 moves and into the queue.
3. While the goal `123456789` is not in the map: take the first text from the queue.
4. For each of the 12 pairs, build the text with these two characters exchanged.
5. If it is not in the map, store it with one more move and append it to the queue.
6. Print the value of the goal.

#### Why it is correct

**The invariant:** the queue contains the grids in the order of their number of moves, and the values in it differ by at most 1. A grid with k moves appends only grids with k + 1 moves behind everything that is there. So a grid is stored for the first time with its smallest number of moves. A smaller number would have needed a neighbour with a smaller number, and that neighbour was taken earlier.

The loop ends, because every grid can be reached.

#### Dry run

Example 2. The text starts as `231456789`. After it only the first characters change in the interesting rows.

| Taken from the queue | Moves | New texts, in order | Goal in the map? |
|---|---|---|---|
| 231456789 | 0 | 12 texts: 321456789, 213456789, 231546789, … | no |
| 321456789 | 1 | 11 texts, and 231456789 is already known | no |
| 213456789 | 1 | the first one is **123456789** with 2 moves | yes |

The program finishes the 12 pairs of `213456789` and then prints 2.

#### Java code

```java title="Approach 2: breadth-first search on texts"
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

public class Main {
    // Squares are numbered 0..8, row by row. The 12 pairs of neighbours:
    static final int[][] PAIRS = {{0, 1}, {1, 2}, {3, 4}, {4, 5}, {6, 7}, {7, 8}, {0, 3}, {1, 4}, {2, 5}, {3, 6}, {4, 7}, {5, 8}};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        StringBuilder numbers = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            numbers.append(in.nextInt());
        }
        System.out.println(fewestMoves(numbers.toString(), "123456789"));
    }

    static int fewestMoves(String start, String goal) {
        Map<String, Integer> dist = new HashMap<>();         // grid -> fewest moves from the start
        ArrayDeque<String> queue = new ArrayDeque<>();
        dist.put(start, 0);
        queue.add(start);
        while (!dist.containsKey(goal)) {
            String grid = queue.remove();
            int moves = dist.get(grid);
            for (int[] pair : PAIRS) {
                char[] cells = grid.toCharArray();
                char number = cells[pair[0]];
                cells[pair[0]] = cells[pair[1]];
                cells[pair[1]] = number;
                String next = new String(cells);
                if (dist.putIfAbsent(next, moves + 1) == null) {
                    queue.add(next);                         // seen for the first time
                }
            }
        }
        return dist.get(goal);
    }
}
```

#### Time complexity

**O(S · (12 · 9))** expected, assuming hash codes spread well. S = 9! = 362,880 is the number of grids, 12 is the number of moves, and building or hashing a text costs 9 steps. For the hardest grid the search looks at nearly all grids, so it builds about 4.35 million texts.

Because the grid size is fixed, all of this is a constant. It is still useful to count it.

#### Space complexity

**O(S · 9)**: up to 362,880 texts in the map, each with an entry, a boxed number and a place in the queue. That is tens of megabytes, well below the limit of 512.

#### The bridge to the next approach

> "The number of grids is fine. What costs is the packaging: 4.35 million new texts, each hashed and compared, most of them only to learn that they are known. A plain array would answer 'known?' with one access. For that I need an index: a different number for every grid, and best without gaps, from 0 to 362,879. There is a natural one: the position of the grid in the sorted list of all grids."

### Approach 3: Number the grids and use an array (recommended)

#### What I say out loud

> "I write all 9! grids into a sorted list in my mind. Each grid is identified by its position, its rank. I need two methods: from the grid to the rank and back. Then distances and queue are two int arrays with 362,880 entries. The search itself stays the same."

#### Intuition

How do you find the position in a sorted list without writing the list? Go from left to right, and count at each place how many **smaller unused numbers** could stand there instead. Each of them starts a block of grids that comes earlier in the list.

For `2 1 3 7 5 9 8 4 6`:

```text
square    number   smaller and unused   weight of the square
  0         2      1            -> 1      8! = 40320
  1         1      none         -> 0      7! =  5040
  2         3      none         -> 0      6! =   720
  3         7      4 5 6        -> 3      5! =   120
  4         5      4            -> 1      4! =    24
  5         9      4 6 8        -> 3      3! =     6
  6         8      4 6          -> 2      2! =     2
  7         4      none         -> 0      1! =     1
  8         6      none         -> 0      0! =     1

rank = 1*40320 + 3*120 + 1*24 + 3*6 + 2*2 = 40726
```

The weights are factorials, because behind square i the remaining 8 − i numbers can stand in (8 − i)! orders. The sorted grid has rank 0, and the reversed grid has rank 362,879.

The code does not need the factorials. It multiplies step by step, as you do when you read a decimal number digit by digit.

#### Algorithm

1. `rank(grid)`: for each square count the smaller unused numbers. Combine the counts: multiply by the number of values that the next count can have, then add it.
2. `unrank(rank, grid)`: take the counts out again from the last square to the first, with remainder and division. Turn them into numbers: a new number on the left pushes all equal or larger ones on the right up by one.
3. `dist` is an array with one entry per rank, filled with −1.
4. Do the same BFS as before, with ranks in the queue. For each grid from the queue: unrank it, and for each pair swap, rank, and swap back.
5. Stop when `dist[0]` is known.

#### Why it is correct

**Different grids have different ranks.** Take two grids and the first square where they differ. The one with the smaller number there has a smaller count in this square. The squares behind it can never make up for the difference, because all counts behind square i together are worth at most (8 − i)! − 1. So the ranks differ. There are 9! grids and 9! possible ranks from 0 to 9! − 1, so every rank is used once.

The search is the one from Approach 2 with other names for the grids, so the same argument holds.

**The 25-second version to say to the interviewer:**

> "Every grid is a node, and the twelve swaps are its edges. All edges cost the same, so a breadth-first search reaches each grid first with its smallest number of moves. There are 362,880 grids, so that is the upper bound for the work, times twelve. I number the grids by their position in sorted order, so that the visited set is an int array."

#### Dry run

Example 2. The start has rank 1 · 40320 + 1 · 5040 = 45360.

| Taken from the queue | Grid (first row) | dist | Neighbours of interest |
|---|---|---|---|
| 45360 | 2 3 1 | 0 | swap 0–1: `3 2 1`; swap 1–2: `2 1 3`, rank 40320; both get 1 |
| rank of `3 2 1` | 3 2 1 | 1 | swap 0–1 leads back to 45360, known |
| 40320 | 2 1 3 | 1 | swap 0–1: `1 2 3`, rank 0, gets 2 |

After this row `dist[0]` is 2, and the loop ends.

#### Java code

```java title="Approach 3: number the grids, use an array (recommended)"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final int STATES = 362_880;           // 9! different grids
    // Squares are numbered 0..8, row by row. The 12 pairs of neighbours:
    static final int[][] PAIRS = {{0, 1}, {1, 2}, {3, 4}, {4, 5}, {6, 7}, {7, 8}, {0, 3}, {1, 4}, {2, 5}, {3, 6}, {4, 7}, {5, 8}};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int[] grid = new int[9];
        for (int i = 0; i < 9; i++) {
            grid[i] = in.nextInt();
        }
        System.out.println(fewestMoves(rank(grid)));
    }

    /** Breadth-first search over the numbers of the grids. The sorted grid has number 0. */
    static int fewestMoves(int start) {
        int[] dist = new int[STATES], queue = new int[STATES];
        Arrays.fill(dist, -1);
        dist[start] = 0;
        queue[0] = start;
        int head = 0, tail = 1;
        int[] grid = new int[9];
        while (dist[0] == -1) {
            int state = queue[head++];
            unrank(state, grid);
            for (int[] pair : PAIRS) {
                swap(grid, pair[0], pair[1]);
                int next = rank(grid);
                if (dist[next] == -1) {
                    dist[next] = dist[state] + 1;
                    queue[tail++] = next;
                }
                swap(grid, pair[0], pair[1]);    // back to the grid of "state"
            }
        }
        return dist[0];
    }

    /** The position of the grid in the sorted list of all 9! grids. Sorted grid: 0. */
    static int rank(int[] grid) {
        int rank = 0, used = 0;                  // bit v of used: number v stands further left
        for (int i = 0; i < 9; i++) {
            int smaller = grid[i] - 1 - Integer.bitCount(used & ((1 << grid[i]) - 1));
            rank = rank * (9 - i) + smaller;     // "smaller" unused numbers would come first here
            used |= 1 << grid[i];
        }
        return rank;
    }

    /** The reverse of rank: writes the grid with this rank into "grid". */
    static void unrank(int rank, int[] grid) {
        for (int i = 8; i >= 0; i--) {
            grid[i] = rank % (9 - i) + 1;
            rank /= 9 - i;
            for (int j = i + 1; j < 9; j++) {
                if (grid[j] >= grid[i]) {
                    grid[j]++;                   // make room for the number that comes before
                }
            }
        }
    }

    static void swap(int[] grid, int i, int j) {
        int number = grid[i];
        grid[i] = grid[j];
        grid[j] = number;
    }
}
```

`unrank` deserves a second look. It works from right to left. When square i gets its number, the numbers behind it are correct among themselves. The new number c takes its place in the order, so all numbers behind it that are at least c move up by one. For the counts 1, 0, 0 (three squares) this gives: last square 1; middle square 1, and the last becomes 2; first square 2, and the numbers behind it, 1 and 2, become 1 and 3. The result is `2 1 3`.

#### Time complexity

**O(S · 12 · 9)** in the worst case, with S = 9!. For each of at most 362,880 grids there are 12 calls of `rank`, each with 9 rounds, and one `unrank` with 36 inner steps. That is about 4.35 million ranks, or roughly 40 to 50 million simple steps. There is no hashing, so this is a real worst-case bound.

#### Space complexity

**O(S)**: two int arrays with 362,880 entries, about 2.9 MB in total.

#### The bridge to the next approach

> "This is a full solution: every grid is looked at once at most. For hard inputs it does look at almost all of them. One more idea: I know the goal, not only the start. If I search from both ends, each search only has to go half of the way, and the early rounds are tiny."

### Alternative: search from both ends

#### What I say out loud

> "Moves can be undone, so the way from the goal to the start is as long as the other way. I start one search at each end. In each step I extend the side whose last round is smaller. When one side reaches a grid of the other side, the two ways together are a shortest way."

#### Intuition

Look at the table of rounds again. A grid with 16 moves needs all rounds with one search. With two searches, both only go up to round 8. The rounds up to 8 hold 131,470 grids, and the last ones are the expensive ones.

```text
one search:    start -------------------------------> goal
two searches:  start ---------------> <-------------- goal
                      8 rounds            8 rounds
```

This is called **bidirectional search**. It needs a known goal, and moves that can be reversed.

#### Algorithm

1. If start and goal are equal, the answer is 0.
2. Mark the start as side 1 and the goal as side 2. Each side has a list with its newest round.
3. For moves = 1, 2, …: take the side with the shorter list and extend all its grids by one move.
4. If a neighbour is marked with the other side, the answer is `moves`.
5. If a neighbour has no mark, mark it and put it into the new list.

#### Why it is correct

Say that one side has finished a rounds and the other b rounds, and that they have not met. Then every grid within a moves of the start is marked with side 1, and every grid within b moves of the goal with side 2, and no grid has been claimed by both. So the distance is larger than a + b. The next extension checks whether it is a + b + 1. The variable `moves` is this number. So the first meeting gives the smallest value.

#### Dry run

Example 1, answer 4.

| moves | Side that is extended | Grids in its newest round | Grids in the other list | Met? |
|---|---|---|---|---|
| 1 | start | 1 | 1 | no |
| 2 | goal | 1 | 12 | no |
| 3 | goal | 12 | 12 | no |
| 4 | start | 12 | 88 | yes, answer 4 |

In my count this extended 15 grids. The one-sided search extended 135.

#### Java code

```java title="Alternative: search from both ends"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final int STATES = 362_880;           // 9! different grids
    // Squares are numbered 0..8, row by row. The 12 pairs of neighbours:
    static final int[][] PAIRS = {{0, 1}, {1, 2}, {3, 4}, {4, 5}, {6, 7}, {7, 8}, {0, 3}, {1, 4}, {2, 5}, {3, 6}, {4, 7}, {5, 8}};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int[] grid = new int[9];
        for (int i = 0; i < 9; i++) {
            grid[i] = in.nextInt();
        }
        System.out.println(fromBothSides(rank(grid), 0));
    }

    static int fromBothSides(int start, int goal) {
        if (start == goal) {
            return 0;
        }
        byte[] side = new byte[STATES];          // 0: not reached, 1: from the start, 2: from the goal
        side[start] = 1;
        side[goal] = 2;
        int[] layerA = {start}, layerB = {goal};
        byte a = 1, b = 2;
        int[] grid = new int[9];
        for (int moves = 1; ; moves++) {         // moves: the answer if the sides touch now
            if (layerA.length > layerB.length) { // always extend the smaller layer
                int[] layer = layerA;
                layerA = layerB;
                layerB = layer;
                byte mark = a;
                a = b;
                b = mark;
            }
            int[] next = new int[Math.min(STATES, 12 * layerA.length)];
            int size = 0;
            for (int state : layerA) {
                unrank(state, grid);
                for (int[] pair : PAIRS) {
                    swap(grid, pair[0], pair[1]);
                    int found = rank(grid);
                    if (side[found] == b) {
                        return moves;            // reached from the other side as well
                    }
                    if (side[found] == 0) {
                        side[found] = a;
                        next[size++] = found;
                    }
                    swap(grid, pair[0], pair[1]);
                }
            }
            layerA = Arrays.copyOf(next, size);
        }
    }

    /** The position of the grid in the sorted list of all 9! grids. Sorted grid: 0. */
    static int rank(int[] grid) {
        int rank = 0, used = 0;                  // bit v of used: number v stands further left
        for (int i = 0; i < 9; i++) {
            int smaller = grid[i] - 1 - Integer.bitCount(used & ((1 << grid[i]) - 1));
            rank = rank * (9 - i) + smaller;     // "smaller" unused numbers would come first here
            used |= 1 << grid[i];
        }
        return rank;
    }

    /** The reverse of rank: writes the grid with this rank into "grid". */
    static void unrank(int rank, int[] grid) {
        for (int i = 8; i >= 0; i--) {
            grid[i] = rank % (9 - i) + 1;
            rank /= 9 - i;
            for (int j = i + 1; j < 9; j++) {
                if (grid[j] >= grid[i]) {
                    grid[j]++;                   // make room for the number that comes before
                }
            }
        }
    }

    static void swap(int[] grid, int i, int j) {
        int number = grid[i];
        grid[i] = grid[j];
        grid[j] = number;
    }
}
```

#### Time complexity

**O(S · 12 · 9)** in the worst case, the same bound. In practice it is much less. Over 60 random grids, the one-sided search extended about 140,000 grids on average, and the two-sided one about 3,600. For the reversed grid it was 362,859 against 93,537.

#### Space complexity

**O(S)**: one byte per grid and the lists of two rounds.

## 5. Comparison table

d = the answer (at most 16), S = 9! = 362,880 grids.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All sequences (too slow) | O(12^d) | O(12^d) | O(d) |
| 2. BFS on texts | O(S · 12 · 9), assuming hash codes spread well | larger if many texts share a bucket | O(S · 9) |
| 3. BFS on ranks (recommended) | O(S · 12 · 9) | O(S · 12 · 9) | O(S) |
| Alternative: from both ends | O(S · 12 · 9), usually far less | O(S · 12 · 9) | O(S) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All sequences | A few lines | Explodes from about 7 moves on | Only to check small cases |
| 2. BFS on texts | Shortest correct program; easy to debug | Millions of short-lived texts | First version in an interview; often good enough |
| 3. BFS on ranks | Small arrays, no hashing | You must explain `rank` and `unrank` | The answer when time is limited, as here |
| Alternative: from both ends | Looks at far fewer grids | More code, and the stop rule needs a proof | Larger puzzles with a known goal |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** write Approach 2 first if the interviewer wants working code quickly. It is correct, and all the ideas are in it. Then offer Approach 3 as the version with arrays. On CSES the limit is one second, and the array version leaves much more room.

**Is it optimal?** The number of states cannot be reduced for a plain search, and every state is visited at most once. The two-sided search and methods with an estimate (see the follow-ups) look at fewer states, but not in a way that changes the result here.

**A simpler key:** if you do not remember ranks, use the nine digits as an `int`, such as 213759846, in a `HashMap<Integer, Integer>`. It saves the texts but keeps the hashing.

**When to stop:** after the arrays. The two-sided search is worth two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the 12 pairs as a constant table. That avoids all index arithmetic with rows and columns, and I can check it against my drawing."

> "`used` is a bit set. Bit v is on if the number v stands further left. To count the used numbers below v, I mask the lower bits and count the ones."

> "After I ranked a neighbour, I swap back. The grid must be the one from the queue again before the next pair."

> "The loop stops when `dist[0]` is set. If the start is the sorted grid, the loop doesn't run at all."

### Testing out loud

**Normal case, Example 1:** the rank of the start is 40726. The search goes through the rounds 1, 2, 3 and finds rank 0 in round 4. Output 4. Correct.

**Sorted grid:** the start has rank 0, `dist[0]` is 0 at once. Output 0. Correct.

**One horizontal swap:** the first pair 0–1 leads to rank 0. Output 1. Correct.

**One vertical swap, `4 2 3` / `1 5 6`:** the pair 0–3 is the seventh in the table. It leads to rank 0. Output 1. Correct. This test would fail if the vertical pairs were missing.

**1 and 3 exchanged:** no single swap works, because the squares 0 and 2 are not neighbours. The answer is 3: for example 3 2 1, 2 3 1, 2 1 3, 1 2 3. Correct.

**Hardest grid, reversed:** the start has rank 362,879, the last one. The search visits all rounds and finds rank 0 in round 16. Output 16. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | 12 moves; no empty square; 9! grids |
| Slow idea | 4 min | All sequences; count them |
| State graph | 6 min | Grid = node, swap = edge, BFS |
| Code | 10 min | Approach 2 |
| Trace | 5 min | Sorted grid, one swap, Example 2 |
| Faster memory | 10 min | Rank and unrank |
| Follow-ups | 7 min | Two-sided search, many queries |

**Where the time should go:** the step from "sequences" to "grids". Say the two numbers next to each other: 12^9 sequences, 362,880 grids.

**If you get stuck:**

1. Count the states. If you can afford one entry per state, a BFS will do.
2. If you cannot find a number for a grid, use the text as the key and go on.
3. If the result is too small, check the table of pairs for 2–3 and 5–6.
4. If the result is too large, check whether you swap back.

## 9. Interviewer challenges

### About the idea

#### Why can't you solve it greedily: bring 1 to its place, then 2, and so on?

**What they are testing:** whether you can tell "a solution" from "a shortest solution".

**How to reason:** every swap moves two numbers. A good swap helps both. A fixed order ignores the second number.

**What I say:** "It always reaches the goal, but not with the fewest moves. For the grid 1 2 3, 4 6 8, 7 5 9, my greedy version needed four moves, and two are enough. Bringing 5 up first pushes 6 down, away from its place. Swapping 6 with 8 and then 8 with 5 puts all three right."

**Nuance:** I ran the greedy version on all grids. It was too long for 281,216 of the 362,880. On Example 1 it gives the right 4, so the example does not reveal the mistake.

#### Is there a formula, as there is for sorting a row with neighbour swaps?

**What they are testing:** whether you know a related result and its limits.

**How to reason:** in a row, the number of swaps equals the number of inversions, that is pairs in the wrong order. In a grid there are two directions.

**What I say:** "In a row, yes: count the inversions. For a grid I don't know such a formula. I do have a lower bound: each swap moves two numbers by one step each, so the sum of all distances to the goal shrinks by at most 2 per move. Half of this sum is a lower bound, but not always the answer."

**Nuance:** for the grid with 1 and 3 exchanged, the sum is 4, so the bound is 2, and the answer is 3.

### About the code

#### Why is the first visit the best one? Later you could find a shorter sequence.

**What they are testing:** the core property of BFS.

**How to reason:** look at the order in the queue.

**What I say:** "The queue delivers grids in the order of their number of moves. A grid is stored by the first neighbour that comes out of the queue, and no other neighbour has a smaller number. So its value can't be improved later."

**Nuance:** this only holds because every move costs the same. If swaps had different costs, I would need Dijkstra's algorithm.

#### How do you know the two-sided search doesn't stop too early?

**What they are testing:** the rule for stopping, which is the usual mistake.

**How to reason:** say what is known after each complete round.

**What I say:** "I extend whole rounds. After a rounds on one side and b on the other without a meeting, the distance is larger than a + b. The next round tests exactly a + b + 1. So the first meeting is the shortest."

**Nuance:** this proof uses that a round on one side only adds one to the sum. If you mix single steps of both queues without rounds, you must compare candidates before you stop.

## 10. Follow-up questions the interviewer might ask

**"There are 100,000 grids to answer."**
Search once from the sorted grid and fill `dist` for all 362,880 grids. The moves can be reversed, so the distances are the same. Then each query is one `rank`: O(S · 12 · 9) once, O(9) per query, O(S) memory.

**"Print the moves too."**
Store for each grid the grid it was reached from, or the pair. Then walk back from the goal. O(S) more memory, O(d) time for the output.

**"The grid is 4 × 4."**
16! is about 2 · 10^13 states, too many to visit. You need a search with an estimate, such as **A\***: prefer states whose moves so far plus the lower bound "half of the sum of distances" are small. The result is exact, because the estimate is never too large. How many states it visits depends on the grid, and I have no good bound.

**"Now one square is empty, and only the empty square can be swapped."**
That is the sliding puzzle. There are at most 4 moves per state instead of 12, and only half of the states can be reached. The same BFS works, with an answer for "impossible". O(S · 4 · 9) time.

**"Each swap costs the sum of the two numbers."**
The edges have different weights. Use Dijkstra's algorithm on the same states: O(S · 12 · log S) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Searching sequences instead of grids.** Without a memory, the work is 12^d.
- **Greedy placement.** It finds a way, not a shortest one.
- **"A depth-first search with a visited set."** It reaches each grid on some way, not on a shortest one.
- **Fear of 9!.** 362,880 sounds large, but it is smaller than many inputs.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Treating 2–3 and 5–6 as neighbours
> "i and i + 1" is wrong at the end of a row. With these two extra pairs, `1 2 4` / `3 5 6` / `7 8 9` gives `1`, although 4 and 3 do not touch. Example 1 still gives the right `4`.

> [!MISTAKE] Not swapping back
> In Approach 3 the next pair is then applied to an already changed grid. Example 1 prints `6` instead of `4`.

- **Forgetting the test for the sorted grid in the two-sided search:** it prints `2` for the sorted grid, one move away and one back.
- **Counting `moves` from 0 in the two-sided search:** Example 1 prints `3`.
- **Marking a grid when it leaves the queue:** the answer stays right, but the same grid waits in the queue many times, and an array queue of size 9! can overflow.

## 12. Pattern recognition

**The pattern:** shortest path in a state graph. The nodes are not in the input. A node is a complete situation of the game, and the rules give the edges.

**Signals in the problem statement:**

- "Minimum number of moves" from one situation to another.
- All moves cost the same.
- The number of situations is small enough to count: 9! here, 10^4 for a lock with four wheels.

**Related problems in this list:**

- [[nc-open-the-lock|Open the Lock]]: states are four digits.
- [[nc-word-ladder|Word Ladder]]: states are words, and only words in a list are allowed. The two-sided search is worth it there too.
- [[cses-knight-moves-grid|Knight Moves Grid]]: states are the squares of a board.
- [[cses-tower-of-hanoi|Tower of Hanoi]]: also a puzzle with a minimum number of moves, but with a structure that replaces the search.

**Takeaway:** before you search, count two things: the sequences of moves, and the different situations. If the second number is small, remember the situations.

## 13. 60-second revision card

**Key insight:** there are only 9! = 362,880 grids. Treat each one as a node with 12 edges, and find a shortest path with BFS.

**Invariant:** the queue holds grids in the order of their number of moves, so each grid is stored with its smallest number.

**Complexity:** at most 9! · 12 neighbours, about 4.35 million. Memory: one entry per grid.

**Code skeleton** (with texts as keys):

```java title="BFS on the grids, compact"
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        String start = "", goal = "123456789";
        for (int i = 0; i < 9; i++) start += in.next();
        Map<String, Integer> dist = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        dist.put(start, 0);
        queue.add(start);
        while (!dist.containsKey(goal)) {
            String grid = queue.remove();
            for (int i = 0; i < 9; i++) {
                if (i % 3 < 2) add(grid, i, i + 1, dist, queue);     // right neighbour
                if (i < 6) add(grid, i, i + 3, dist, queue);         // neighbour below
            }
        }
        System.out.println(dist.get(goal));
    }

    static void add(String grid, int i, int j, Map<String, Integer> dist, ArrayDeque<String> queue) {
        char[] cells = grid.toCharArray();
        cells[i] = grid.charAt(j);
        cells[j] = grid.charAt(i);
        String next = new String(cells);
        if (dist.putIfAbsent(next, dist.get(grid) + 1) == null) queue.add(next);
    }
}
```

**Main traps:**

- 12 pairs. 2–3 and 5–6 are not among them.
- Mark a grid when it enters the queue.
- Swap back before the next pair.
- The sorted grid needs 0 moves.

**What to say in one breath:** "Each grid is a state, 362,880 in total, and there are twelve swaps from each. All swaps cost one, so I run a breadth-first search and remember every grid I have seen. For speed I number the grids by their position in sorted order and use an int array. If I need fewer states, I search from both ends, because swaps can be undone."
