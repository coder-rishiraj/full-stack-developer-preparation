---
problemId: cses-labyrinth
title: Labyrinth
source: cses
sourceUrl: https://cses.fi/problemset/task/1193
difficulty: medium
patterns: [graphs, bfs]
relatedLessons: [a8-bfs, a8-multi-source-bfs, a9-grid-search, a5-queue, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a map with n rows and m columns. A `.` is floor, a `#` is wall, `A` is where you stand and `B` is where you want to go. In one step you move to the cell on the left, on the right, above or below, but never into a wall or off the map. If you can get to `B`, print `YES`, the smallest number of steps, and the steps of one such path as a word made of the letters `L`, `R`, `U` and `D`. If you cannot, print `NO`.

**Example 1** (the CSES example)

```text
########
#.A#...#
#.##.#B#
#......#
########
```

- Input: `5 8` and this map.
- Output: `YES`, `9`, `LDDRRRRRU`.
- Why: the wall to the right of `A` closes the direct way. You have to go left, down, along the bottom and up again.

**Example 2** (an extra example)

```text
.B..
.##.
...A
```

- Input: `3 4` and this map.
- Output: `YES`, `4`, `UULL`.
- Why: there are two ways around the wall. The one along the left side, `LLLUUR`, takes 6 steps.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 1000.
- The map contains exactly one `A` and exactly one `B`.
- If there are several shortest paths, you can print any of them.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The search itself is short. Printing the path, and doing all of it for a million cells, is where most first attempts have trouble.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Take Example 2 on paper. Write into each floor cell how many steps it is away from `A`.
3. Notice in which order you filled the cells.
4. Decide what you must store in each cell so that you can print the letters at the end. Try to store as little as possible.
5. Trace your code on Example 2. Check the letters by walking them with a finger.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Mark all cells that are one step away from `A`. Then all new cells that are one step away from those. If you go on like this, what do you know about a cell at the moment when you mark it for the first time?

> [!HINT] Hint 2: the kind of tool you need
> Keep the marked cells in a line and always continue with the one that has waited longest. Mark a cell when it joins the line. For the letters: each cell only has to know which single step led into it.

> [!HINT] Hint 3: almost the whole plan
> Put `A` into a queue. Take a cell out and look at its four neighbours. A neighbour that is floor and has no letter yet gets the letter of the step that led to it, and joins the queue. When `B` has a letter, start at `B`, write its letter down, take that step back, and repeat until you stand on `A`. The letters are in the opposite order, so reverse them.

**Check yourself before revealing the walkthrough**

- [ ] My program prints a path with 4 steps for Example 2
- [ ] The letters lead from `A` to `B`, not from `B` to `A`
- [ ] It works on a map that is not square, such as `2 1` or `1 7`
- [ ] I can say how much memory I use per cell
- [ ] I can explain why no cell ever needs a second letter

## 3. Interview script: understand the problem (≈3 min)

**Me:** I walk on a map from A to B, only up, down, left and right. I want the fewest steps, and I print the steps as letters. No diagonal steps?

**Interviewer:** No diagonal steps.

**Me:** Is the length the number of steps? So if B is right next to A, it's 1?

**Interviewer:** Yes.

**Me:** Can the path cross floor cells at the edge of the map? In the example there is a wall all around.

**Interviewer:** The edge can be open. Then you must not walk off the map.

**Me:** So I need a border check. How large is the map?

**Interviewer:** Up to 1000 by 1000. One second.

**Me:** A million cells. So I look at each cell a small constant number of times, and I should avoid creating an object per cell. The path itself can be long too. If the map is one long corridor that winds back and forth, it has about 500,000 steps. So the letters must be collected in one buffer and printed once.

**Interviewer:** Good. Which path do you print, if there are several?

**Me:** You said "any shortest one" in the statement, so I take the one my search finds first. Let me do the second example by hand. I write the number of steps into the cells.

```text
map        steps from A

.B..       5 4 3 2
.##.       4 # # 1
...A       3 2 1 0
```

**Me:** B gets the 4. The path goes along 0, 1, 2, 3, 4: up, up, left, left.

The map is a graph in disguise. Each floor cell is a vertex, and two floor cells that touch are joined by an edge. Nobody has to write the edges down, because the position tells you the neighbours. The lesson [[a8-multi-source-bfs|Multi-Source BFS and Grids]] calls this a grid graph.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 1000 | Up to 10^6 cells with 4 neighbours each. Work linear in the cells is a few million steps. Anything like cells times path length is too much. |
| Exactly one `A` and one `B` | I can stop when `B` is found. The path always has at least 1 step. |
| Moves left, right, up, down | Four neighbours per cell. All moves cost the same. |
| Any shortest path is accepted | The order in which I try the directions does not matter. |
| Memory limit 512 MB | A few numbers per cell are fine. A whole path per cell is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The edge of the map can be floor | Every step needs a border check. |
| The length counts steps, not cells | It is the number of letters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Every map line has exactly m characters, without spaces | I copy the first m characters of each line. |
| `A` and `B` are floor for the purpose of walking | I treat everything that is not `#` as free. |

### Edge cases I will keep in mind

- `B` next to `A`: `1 2` / `AB`, and above it: `2 1` / `B` / `A`.
- A wall between them: `1 3` / `A#B`.
- `A` is closed in: `3 3` / `A#.` / `##.` / `..B`.
- One long row: `1 7` / `A.....B`.
- An open map with many shortest paths: `3 3` / `A..` / `...` / `..B`.
- The largest map, open, and as one long winding corridor.

## 4. Think out loud: from first idea to best solution

> "I could walk every possible path. In an open room there are far too many. Next idea: write the distance into the cells, and repair the numbers until they are all right. That works, but it sweeps over a million cells again and again. If I fill the cells in the order of their distance, one visit per cell is enough. Then I only need a trick to get the letters."

### Approach 1: Walk every path (too slow)

#### What I say out loud

> "I stand on A and try left, right, up and down. I mark the cells of the current path, so that I don't walk in circles. When I reach B, I compare the length with the best path so far. When I come back from a cell, I remove its mark, because another path may use it."

#### Intuition

This is **backtracking**: go forward until you are stuck or finished, take one step back, and try the next direction. The lesson [[a9-grid-search|Grid Search]] uses the same skeleton to look for words.

```mermaid title="All calls of walk for Example 2 (row, column)"
flowchart TD
    A["A (2,3)"] -->|L| B["(2,2)"]
    A -->|U| H["(1,3)"]
    B -->|L| C["(2,1)"]
    C -->|L| D["(2,0)"]
    D -->|U| E["(1,0)"]
    E -->|U| F["(0,0)"]
    F -->|R| G["B: LLLUUR, 6 steps"]
    H -->|U| I["(0,3)"]
    I -->|L| J["(0,2)"]
    J -->|L| K["B: UULL, 4 steps"]
```

The search takes the direction `L` first, so it follows the long way to its end before it looks at the short one. The first path that arrives has 6 steps.

#### Algorithm

1. `walk(r, c)`: if the cell is `B`, compare the current path with the best one and return.
2. Mark the cell. For each direction whose cell is inside the map, not a wall and not marked: add the letter, call `walk` for that cell, and remove the letter.
3. Remove the mark.
4. Print `NO` if no path was found, otherwise the best one.

#### Why it is correct

- **Only valid paths:** each step leads to a free cell inside the map.
- **Misses no shortest path:** a shortest path never enters a cell twice, since the loop could be left out. All paths without repeated cells are tried.

#### Dry run

Example 2.

| Step | Cell | Path so far | What happens |
|---|---|---|---|
| 1 | (2,3) | | A. `L` is free |
| 2 | (2,2), (2,1), (2,0) | `LLL` | nothing free but the way on |
| 3 | (1,0), (0,0) | `LLLUU` | next is `R` |
| 4 | (0,1) | `LLLUUR` | B. Best so far: 6 steps |
| 5 | back to (2,3) | | six letters and five marks are removed one by one. Next free direction: `U` |
| 6 | (1,3), (0,3), (0,2) | `UUL` | next is `L` |
| 7 | (0,1) | `UULL` | B. 4 is less than 6, so this is the best |
| 8 | back to (2,3) | | no direction is left |

The method was called 11 times. It prints `YES`, `4`, `UULL`.

#### Java code

```java title="Approach 1: walk every path (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int[] DR = {0, 0, -1, 1};
    static final int[] DC = {-1, 1, 0, 0};
    static final String NAMES = "LRUD";               // the letter of each direction
    static char[][] map;
    static boolean[][] onPath;
    static StringBuilder path = new StringBuilder();  // the moves of the path being tried
    static String best;                               // the shortest complete path so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        map = new char[n][];
        for (int r = 0; r < n; r++) map[r] = in.readLine().toCharArray();

        onPath = new boolean[n][m];
        best = null;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (map[r][c] == 'A') walk(r, c);
            }
        }
        System.out.println(best == null ? "NO" : "YES\n" + best.length() + "\n" + best);
    }

    /** Tries every way to go on from (r, c) without entering a cell of the current path again. */
    static void walk(int r, int c) {
        if (map[r][c] == 'B') {
            if (best == null || path.length() < best.length()) best = path.toString();
            return;
        }
        onPath[r][c] = true;
        for (int d = 0; d < 4; d++) {
            int nr = r + DR[d], nc = c + DC[d];
            if (nr < 0 || nr == map.length || nc < 0 || nc == map[0].length) continue;
            if (map[nr][nc] == '#' || onPath[nr][nc]) continue;
            path.append(NAMES.charAt(d));
            walk(nr, nc);
            path.setLength(path.length() - 1);        // undo the move
        }
        onPath[r][c] = false;                         // undo: other paths may use this cell
    }
}
```

#### Time complexity

**Exponential in the number of floor cells.** In an open room there is a real choice in almost every cell. With `A` and `B` in opposite corners, I counted the complete paths and the calls: 8,512 paths and 90,111 calls for a 5 × 5 room, and 1,262,816 paths and 18,470,411 calls for 6 × 6. One more row and column multiplied the work by about 200.

#### Space complexity

**O(n · m)** for the map and the marks. The calls are nested as deep as the path is long, up to n · m. In a corridor with 500,000 cells that can end the program with a stack overflow.

#### The bridge to the next approach

> "In an open room, thousands of paths lead into the same cell, and I continue from there each time as if I had never been there. But for the rest of the way it only matters how many steps I have used so far. So I store one number per cell: the fewest steps I know. When I have a better number for a cell, its neighbours can profit from it."

### Approach 2: Sweep over the map until the distances are stable (too slow)

#### What I say out loud

> "A has distance 0, everything else is unknown. I go over the map, row by row. For each free cell I check whether one of its neighbours offers a shorter way: its distance plus 1. I repeat the sweep until nothing changes. For the path, I start at B and always step to a neighbour whose distance is one smaller."

#### Intuition

In the finished picture, every free cell has a neighbour with a distance that is one smaller. So the numbers go down along the path like water. Before that, the numbers are only upper limits, and each sweep improves some of them. This improving step is called **relaxation**.

How fast the numbers spread depends on the direction. A sweep goes from left to right and from top to bottom. In this direction a number can run through the whole map in one sweep. Against it, it advances by one cell per sweep. Example 2 has `A` in the bottom right corner, so it shows the slow case:

```text
sweep 1      sweep 2      sweep 3      sweep 4      sweep 5

.  .  .  .   .  .  .  2   .  .  3  2   .  4  3  2   5  4  3  2
.  #  #  1   .  #  #  1   .  #  #  1   4  #  #  1   4  #  #  1
.  .  1  0   .  2  1  0   3  2  1  0   3  2  1  0   3  2  1  0
```

A dot is a cell without a number. Each sweep looks at all 10 free cells, but it adds only one or two numbers. A sixth sweep changes nothing and ends the loop.

#### Algorithm

1. Distance 0 for `A`, unknown for all other cells.
2. Sweep: for every free cell and each of its neighbours, if `dist[neighbour] + 1 < dist[cell]`, take the smaller value.
3. Repeat while a sweep changes something.
4. If `B` has no distance, print `NO`.
5. Otherwise go from `B` to `A`: find a neighbour with a distance one smaller, write down the letter of the step that leads from there to here, and move there. Fill the letters from the back.

#### Why it is correct

- **No distance is too small,** because each one comes from a real path: the way to the neighbour plus one step.
- **At the end no distance is too large.** Follow a shortest path from `A`. The first cell has the right value 0. If a cell on the path has the right value and its successor had a value that is too large, the last sweep would have changed it.
- **The way back always finds a neighbour,** because a cell got its value from a neighbour with exactly one less, and in the stable state this is still true.

#### Dry run

Example 2, one row per sweep. The pictures above show the map after each of them.

| Sweep | New numbers | Changed? |
|---|---|---|
| 1 | (1,3) = 1, (2,2) = 1 | yes |
| 2 | (0,3) = 2, (2,1) = 2 | yes |
| 3 | (0,2) = 3, (2,0) = 3 | yes |
| 4 | (0,1) = 4, (1,0) = 4 | yes |
| 5 | (0,0) = 5 | yes |
| 6 | none | no, stop |

Way back from (0,1) with 4: the neighbour with 3 is (0,2), and the step from there is `L`. Then (0,3), `L`. Then (1,3), `U`. Then (2,3), `U`. Filled from the back, this is `UULL`.

#### Java code

```java title="Approach 2: sweep until the distances are stable (too slow)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int[] DR = {0, 0, -1, 1};
    static final int[] DC = {-1, 1, 0, 0};
    static final String NAMES = "LRUD";          // the letter of each direction
    static final int UNKNOWN = 1_000_000_000;    // larger than any distance

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        char[][] map = new char[n][];
        int[][] dist = new int[n][m];            // fewest steps from A that we know of
        int endR = 0, endC = 0;
        for (int r = 0; r < n; r++) {
            map[r] = in.readLine().toCharArray();
            for (int c = 0; c < m; c++) {
                dist[r][c] = map[r][c] == 'A' ? 0 : UNKNOWN;
                if (map[r][c] == 'B') {
                    endR = r;
                    endC = c;
                }
            }
        }

        while (sweep(map, dist)) {
            // one more sweep, as long as the last one changed something
        }

        if (dist[endR][endC] == UNKNOWN) {
            System.out.println("NO");
            return;
        }
        char[] path = new char[dist[endR][endC]];
        int r = endR, c = endC;
        for (int left = path.length; left > 0; left--) {
            for (int d = 0; d < 4; d++) {        // the cell before (r, c) is one step closer to A
                int pr = r - DR[d], pc = c - DC[d];
                if (pr < 0 || pr == n || pc < 0 || pc == m || dist[pr][pc] != left - 1) continue;
                path[left - 1] = NAMES.charAt(d);
                r = pr;
                c = pc;
                break;
            }
        }
        System.out.println("YES\n" + path.length + "\n" + new String(path));
    }

    /** Looks at every free cell once. True if some distance became smaller. */
    static boolean sweep(char[][] map, int[][] dist) {
        boolean changed = false;
        for (int r = 0; r < map.length; r++) {
            for (int c = 0; c < map[0].length; c++) {
                if (map[r][c] == '#') continue;
                for (int d = 0; d < 4; d++) {
                    int nr = r + DR[d], nc = c + DC[d];
                    if (nr < 0 || nr == map.length || nc < 0 || nc == map[0].length) continue;
                    if (dist[nr][nc] + 1 < dist[r][c]) {
                        dist[r][c] = dist[nr][nc] + 1;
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

**O((n · m)²) in the worst case.** One sweep looks at n · m cells, four neighbours each. The number of sweeps can be a fixed share of the number of cells. On a winding corridor of 101 × 101 cells I counted 2,502 sweeps, about a quarter of the cells. For 1000 × 1000 this means about 250,000 sweeps of 10^6 cells. On an open map it depends on where `A` is: for 100 × 100, it took 2 sweeps from the top left corner, and 199 from the bottom right.

#### Space complexity

**O(n · m)**: one `int` per cell. No recursion.

#### The bridge to the next approach

> "Look at sweep 4. It visits ten cells and changes two of them, the two next to the cells that changed in sweep 3. All other work is wasted. A cell can only pass on something new directly after it got its own number. So I keep a list of the cells that are new, and go on from there.
>
> The pictures show something else. The numbers appear in order: first the ones, then the twos, then the threes. No number was corrected later. If I go on from the new cells in the order in which they were found, a number is right when it's written. So a cell never needs a second look. A list where I add at the end and take from the front is a queue."

### Approach 3: Breadth-first search that stores one letter per cell (recommended)

#### What I say out loud

> "I search from A in rings, with a queue. Each cell stores the letter of the step that found it. This letter is also the mark that the cell has been found. When B has a letter, I walk back: the letter of B tells me which step I took to get there, so I undo it, read the next letter, and so on until A. Then I reverse the letters. Each cell enters the queue once."

#### Intuition

Imagine water that flows out of `A`. After one second it covers all cells one step away, after two seconds all cells two steps away. It cannot reach a cell later than on the shortest way, and not earlier either. A search in rings like this is a **[[a8-bfs|breadth-first search]]** (BFS), and the [[a5-queue|queue]] keeps the rings in order.

```text
Example 2: when each cell is found        the letter it gets

           5 4 3 2                         . L L U
           4 # # 1                         U # # U
           3 2 1 0                         L L L A
```

In the right picture, start at `B`, the second cell of the top row. Its letter `L` says "somebody came here with a step to the left". So the finder is one cell to the right. Follow this rule until you are at `A`. The corner has no letter, because the search stops as soon as `B` has one.

**What to store per cell.** You could store the whole path to each cell. On an open map of 1000 × 1000, all these paths together have 999,000,000 letters. You could store the distance and search for a neighbour with one less, as in Approach 2. Or you store the one letter of the last step. It takes 2 bytes, it doubles as the "found" mark, and the way back needs no searching.

**How to store a cell.** Creating an object for each of a million cells costs time and memory. Give each cell one number instead: `r * m + c`. This is how you count the cells if you read the map like a text. From the number you get `r` as `cell / m` and `c` as `cell % m`.

#### Algorithm

1. Read the map into one array. Find `A` and `B`.
2. Give `A` a mark that is not a direction, and add it to the queue.
3. While the queue is not empty and `B` has no letter: take a cell out. For each of the four directions, if the cell there is inside the map, not a wall and has no letter: write the letter into it and add it to the queue.
4. If `B` has no letter, print `NO`.
5. Start at `B`. Add its letter to the path and go one step in the opposite direction. Repeat until you stand on `A`.
6. Reverse the path and print it.

#### Why it is correct

**Invariant:** the cells in the queue are ordered by their distance from `A`, and the last one is at most one step further away than the first.

- It holds at the start. If the first cell has distance d, its new neighbours have distance d + 1 and go to the end. So the order stays intact.
- **A cell is found over a shortest path.** The cells leave the queue in the order of their distance. Take a cell with true distance k + 1. One of its neighbours has the true distance k. The first neighbour with this distance that leaves the queue finds it, unless it has been found already. It cannot have been found by a cell nearer than k, because then its own distance would be smaller.
- **`NO` is right.** If there is a path to `B`, then each cell on it gets found after the one before it.
- **The letters are right.** The letter of a cell is the step from its finder into it. So undoing it leads to the finder, which is one step nearer to `A`. After as many steps as the distance of `B`, you stand on `A`.
- **Stopping early is safe.** The letter of `B` never changes after it has been written.

**The 20-second version to say to the interviewer:**

> "The queue makes me visit the cells in the order of their distance. So the first time I touch a cell, I came on a shortest way. I store the step I came with, and that is enough to walk back from B to A. Reversed, this is the answer. Every cell enters the queue at most once and looks at four neighbours, so it's linear in the size of the map."

#### Dry run

Example 2. The directions are tried in the order `L`, `R`, `U`, `D`.

| Taken out | Newly found, with letter | Queue after |
|---|---|---|
| (2,3) | (2,2) `L`, (1,3) `U` | (2,2) (1,3) |
| (2,2) | (2,1) `L` | (1,3) (2,1) |
| (1,3) | (0,3) `U` | (2,1) (0,3) |
| (2,1) | (2,0) `L` | (0,3) (2,0) |
| (0,3) | (0,2) `L` | (2,0) (0,2) |
| (2,0) | (1,0) `U` | (0,2) (1,0) |
| (0,2) | (0,1) `L`, this is B | (1,0) (0,1) |

`B` has a letter, so the search stops. The two ways around the wall were followed in turns, one ring at a time. The short one arrived first.

| Standing on | Its letter | Path so far | Go back to |
|---|---|---|---|
| (0,1) | `L` | `L` | (0,2) |
| (0,2) | `L` | `LL` | (0,3) |
| (0,3) | `U` | `LLU` | (1,3) |
| (1,3) | `U` | `LLUU` | (2,3), this is A |

Reversed: `UULL`. It prints `YES`, `4`, `UULL`.

#### Java code

```java title="Approach 3: breadth-first search with one letter per cell (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int[] DR = {0, 0, -1, 1};
    static final int[] DC = {-1, 1, 0, 0};
    static final String NAMES = "LRUD";          // the letter of each direction

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        char[] map = new char[n * m];            // the cell (r, c) has the number r * m + c
        int start = 0, end = 0;
        for (int r = 0; r < n; r++) {
            in.readLine().getChars(0, m, map, r * m);
        }
        for (int cell = 0; cell < n * m; cell++) {
            if (map[cell] == 'A') start = cell;
            if (map[cell] == 'B') end = cell;
        }

        char[] move = new char[n * m];           // the move that found a cell; 0 = not found yet
        int[] queue = new int[n * m];            // every cell enters at most once
        int head = 0, tail = 0;
        move[start] = 'S';                       // marks the start, so that nobody finds it again
        queue[tail++] = start;
        while (head < tail && move[end] == 0) {
            int cell = queue[head++], r = cell / m, c = cell % m;
            for (int d = 0; d < 4; d++) {
                int nr = r + DR[d], nc = c + DC[d];
                if (nr < 0 || nr == n || nc < 0 || nc == m) continue;
                int to = nr * m + nc;
                if (map[to] == '#' || move[to] != 0) continue;
                move[to] = NAMES.charAt(d);
                queue[tail++] = to;
            }
        }

        if (move[end] == 0) {
            System.out.println("NO");
            return;
        }
        StringBuilder path = new StringBuilder();
        for (int cell = end; cell != start; ) {  // walk back from B, undoing one move at a time
            int d = NAMES.indexOf(move[cell]);
            path.append(move[cell]);
            cell -= DR[d] * m + DC[d];
        }
        System.out.println("YES\n" + path.length() + "\n" + path.reverse());
    }
}
```

The queue is a plain `int` array. A cell enters at most once, so n · m places are enough, and `head` and `tail` only move forward.

#### Time complexity

**O(n · m).** Each cell enters the queue at most once and tries four directions. On an open map of 1000 × 1000, all 10^6 cells were added, so there are about 4 · 10^6 neighbour checks. The way back has at most n · m steps. At a rough 10^8 simple steps per second this is well below the limit of one second.

#### Space complexity

**O(n · m)**: 2 bytes per cell for the map, 2 for the letter and 4 for the queue. That is about 8 MB for a million cells, plus the path.

## 5. Comparison table

n = rows, m = columns. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk every path | exponential in open rooms | exponential in the number of free cells | O(n · m), recursion as deep as the path |
| 2. Sweep until stable | O(s · n · m) for s sweeps | O((n · m)²), on winding corridors | O(n · m) |
| 3. Breadth-first search, one letter per cell | O(n · m) | O(n · m) | O(n · m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk every path | Easy to believe; can list all paths | Hopeless from a 7 × 7 room | As a reference for tests |
| 2. Sweep until stable | No queue, no recursion | Up to a million cells per sweep, for a few changes | Tiny maps, or a spreadsheet |
| 3. Breadth-first search | Linear, and each cell is final at once | The path must be read backwards | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every cell, because a single wall anywhere can cut the only path.

**When another one is better in practice:** if the map is open and you know where the target is, a search that prefers cells nearer to the target (called A*) usually visits fewer cells. Its worst case is not better, and it needs a priority queue. For a map in a game that is worth it. Here it is not.

**Where to stop:** after the letter per cell and the numbers `r * m + c`. You could avoid the border checks by drawing a frame of walls around the map. The code in section 13 does that. It makes the code shorter, not faster in the O-notation.

## 7. Interview script: code it and test it

### What I say while coding

> "One array for the whole map. A cell is `r * m + c`, with m, the width. If I multiplied by the height, it would only work for square maps."

> "The arrays for the directions and the letters have the same order: left, right, up, down. So the index d fits all three."

> "The border check comes before I use the number. If c is −1, `r * m + c` would be a valid cell in the row above, at the wrong end of the map."

> "The start gets an `S`. It only has to be different from 0, so that the search doesn't come back to it."

> "On the way back I subtract the step instead of adding it. And at the end I reverse."

### Testing out loud

**Example 1 (normal case):** the search goes left, down, down, then along the bottom row. At (3,4) it splits: one part goes on to the right, the other goes up into the room at (2,4). The right part reaches (3,6) and finds `B` at (2,6). The way back reads `URRRRRDDL`, reversed `LDDRRRRRU`. Prints 9 steps. Correct.

**B next to A:** `1 2` / `AB`. `A` is taken out and finds `B` with `R`. Prints `YES`, `1`, `R`. With `2 1` / `B` / `A` the letter is `U`. Correct, and both maps are not square.

**A wall between them:** `1 3` / `A#B`. `A` finds nothing, the queue is empty, and `B` has no letter. Prints `NO`. Correct.

**A is closed in:** `3 3` / `A#.` / `##.` / `..B`. The same: `NO`. Correct.

**One long row:** `1 7` / `A.....B`. Six cells are taken out, each finds the next one. Prints `6` and `RRRRRR`. Correct.

**An open map:** `3 3` / `A..` / `...` / `..B`. The code prints `4` and `RRDD`. `DDRR` or `RDRD` would be right as well.

**The largest maps:** on an open map of 1000 × 1000 the path from corner to corner has 1998 steps, and 10^6 cells are added to the queue. On a winding corridor with 999 rows and 1000 columns, the path has 500,498 steps. My tests check both by walking the printed letters.

**Official tests:** Approaches 2 and 3 give a valid answer for all 9 CSES tests stored with this site. Approach 1 finished 6 of them. On the other three, 10 × 10 maps with much open space, I stopped it after 6 seconds each.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Four directions, steps as length, open border, map size |
| Naive ideas | 4 min | Why all paths explode, why sweeps waste work |
| Breadth-first search | 5 min | Rings, and why the first visit is final |
| The path | 4 min | What to store: path, distance or one letter |
| Code | 12 min | Reading, search, way back, output |
| Trace | 5 min | Example 2, and a map without a path |
| Challenges and follow-ups | 12 min | Memory, both ends, costs |

**Where the time should go:** into the search and the way back. Say what you store per cell before you write code. That decision shapes everything after it.

**If you get stuck:**

1. Write a version that prints only `YES` or `NO`. Then add the distance. Then add the letters.
2. If the path comes out wrong, print the letters as a map. You will see at once whether they point the wrong way.
3. If the numbers `r * m + c` confuse you, use two arrays for the row and the column in the queue first.

## 9. Interviewer challenges

### About the idea

#### Why is the first path that reaches B a shortest one?

**What they are testing:** the central property of breadth-first search, on a map.

**How to reason:** think in rings. A cell in ring k + 1 is found by a cell of ring k. All of ring k leaves the queue before anything from ring k + 1.

**What I say:** "The queue never mixes the rings. It holds cells of at most two neighbouring rings, the nearer ones in front. So when I find B from a cell with distance k, all cells with a smaller distance have had their turn already, and none of them touched B. So there's no path with k steps or fewer."

**Nuance:** this needs steps of equal cost. If walking through mud costs 3, the ring in which a cell is found says nothing about its cost.

#### Why do you mark a cell when it enters the queue?

**What they are testing:** whether you can keep the queue small.

**How to reason:** in an open room, a cell can have two neighbours that are nearer to `A`. Both look at it before it has left the queue.

**What I say:** "Because both neighbours would add it otherwise. My queue has exactly n · m places. That's only safe if each cell enters once, and the mark at the moment of entering guarantees it."

**Nuance:** in the code, the mark and the letter are the same thing, so it is not possible to forget one of them.

### About memory and output

#### Why not keep the path as a string in the queue?

**What they are testing:** whether you estimate memory before you choose a data structure.

**How to reason:** add up the lengths of all paths on an open map. The cell (r, c) is r + c steps away from the corner.

**What I say:** "It's correct, and on a small map I might do it. But on an open map of 1000 by 1000, the lengths add up to 999 million letters. Building them takes that many copying steps too. One letter per cell holds the same information, because the path to the neighbour is already stored in the other cells."

**Nuance:** the strings would not all exist at the same time, since the queue drops them. The copying work stays.

#### Could you avoid reversing the path?

**What they are testing:** whether you see that the search can start at either end.

**How to reason:** the stored steps always point away from the start of the search. If it starts at `B`, following them leads from `A` towards `B`.

**What I say:** "Yes, I can search from B until I find A. Each cell then stores the step that leads one cell closer to B. That's the opposite of the step the search made. From A, I follow the letters and print them as I go."

**Nuance:** you have to store the opposite letter, for example `R` when the search moved left. Reversing at the end is less to think about.

## 10. Follow-up questions the interviewer might ask

**"What if diagonal steps are allowed?"**
Use eight directions. The rest stays the same. O(n · m) time and space.

**"What if some cells take longer to cross?"**
Rings no longer work. Take the cell with the smallest total cost next, with a priority queue: [[a8-dijkstra|Dijkstra's algorithm]], O(n · m · log(n · m)) time.

**"You may break through at most k walls."**
A cell is not enough to describe where you are. Use the pair (cell, walls broken so far). That gives n · m · (k + 1) states, and the same search over them: O(n · m · k) time and space.

**"There are many starting points. How far is each cell from the nearest one?"**
Put all of them into the queue before the search begins. It stays one search, O(n · m). See [[nc-walls-and-gates|Walls And Gates]].

**"Many questions about pairs of cells on the same map: is there a path?"**
Give each connected area a number with one pass over the map, as in [[cses-counting-rooms|Counting Rooms]]. Then compare two numbers: O(n · m) once, O(1) per question.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using a depth-first search with permanent marks and hoping for the shortest path.** On the map `#A.` / `B..` with the directions in the order L, R, U, D, it finds `RDLL` with 4 steps. The shortest path has 2 (verified). On other maps it is right by luck, for example on both examples of this page.
- **Walking in the direction of `B`.** In Example 1 the first step leads away from `B`. Walls make "closer in a straight line" worthless.
- **Storing a full path per cell.** Correct, but up to 999 million letters on an open map.

### Implementation mistakes

> [!MISTAKE] Multiplying by the height instead of the width
> With `nr * n + nc` instead of `nr * m + nc`, two different cells can get the same number. Example 1 then prints `NO` (verified). On square maps the bug is invisible, so always test a map with n ≠ m.

- **Forgetting to reverse.** Example 2 then prints `LLUU` instead of `UULL` (verified). The length is still right.
- **Adding the step on the way back instead of subtracting it.** On Example 2 the program leaves the map and ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Forgetting to take the letter away in Approach 1.** The second path then starts with the letters of the first one. It looks too long, and Example 2 prints `6` and `LLLUUR` (verified).
- **Recursion on a large map.** A corridor of 500,000 cells means 500,000 nested calls.
- **Printing the letters one by one.** Collect them in one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** a shortest path on a map with steps of equal cost. Breadth-first search, with the position as the vertex. To print the path, store the last step per cell and read it backwards.

**Signals in the problem statement:**

- A map of characters with floor and walls.
- "Shortest path", "fewest steps", "minimum moves".
- Moves in four (or eight) directions, all with the same cost.
- "Print the description of the path".

**Related problems in this list:**

- [[cses-message-route|Message Route]]: the same search and the same way back, with a list of connections instead of a map.
- [[cses-monsters|Monsters]]: this problem with somebody who hunts you.
- [[cses-counting-rooms|Counting Rooms]]: the same map, but only the separate areas count.
- [[nc-walls-and-gates|Walls And Gates]]: many starting points at the same time.
- [[cses-knight-moves-grid|Knight Moves Grid]]: a different set of steps.

**Takeaway:** you do not store paths. You store one step per cell, and the path is spread over the map.

## 13. 60-second revision card

**Key insight:** in a search ring by ring, the first visit to a cell comes over a shortest path. The step that made this visit is all you need to remember.

**Invariant:** the queue is ordered by distance, and its first and last cell differ by at most one step.

**Complexity:** O(n · m) time and space, about 8 bytes per cell.

**Code skeleton** (with a frame of walls, so that no border checks are needed):

```java title="Labyrinth, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), w = Integer.parseInt(st.nextToken()) + 2;
        StringBuilder rows = new StringBuilder("#".repeat(w));   // a frame of walls: no border tests
        for (int r = 0; r < n; r++) rows.append('#').append(in.readLine().trim()).append('#');
        String map = rows.append("#".repeat(w)).toString();
        int start = map.indexOf('A'), end = map.indexOf('B');
        int[] step = {-1, 1, -w, w}, queue = new int[map.length()];
        char[] move = new char[map.length()];
        int tail = 0;
        move[start] = 'S';
        queue[tail++] = start;
        for (int head = 0; head < tail; head++) {
            for (int d = 0; d < 4; d++) {
                int to = queue[head] + step[d];
                if (map.charAt(to) == '#' || move[to] != 0) continue;
                move[to] = "LRUD".charAt(d);
                queue[tail++] = to;
            }
        }
        StringBuilder path = new StringBuilder();
        for (int cell = end; move[cell] != 0 && cell != start; ) {
            path.append(move[cell]);
            cell -= step["LRUD".indexOf(move[cell])];
        }
        System.out.println(move[end] == 0 ? "NO" : "YES\n" + path.length() + "\n" + path.reverse());
    }
}
```

**Main traps:**

- The width m in `r * m + c`, not the height.
- Border check before the number is computed.
- Mark a cell when it enters the queue.
- Subtract the step on the way back, then reverse.

**What to say in one breath:** "The map is a graph with equal steps, so I use breadth-first search from A. Every cell stores the letter of the step that found it, which is also its visited mark. When B is found, I walk back by undoing the letters, and reverse them. Each cell is handled once, so it's O(n · m)."
