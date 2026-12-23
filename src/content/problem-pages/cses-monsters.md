---
problemId: cses-monsters
title: Monsters
source: cses
sourceUrl: https://cses.fi/problemset/task/1194
difficulty: medium
patterns: [graphs, bfs]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a5-queue, a14-clarifying-requirements, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You stand in a labyrinth with n rows and m columns, and there are monsters in it. In every step you move to a free cell on the left, on the right, above or below. At the same time, each monster may take one step too. You want to get to a cell on the border of the map, and you must never be on the same cell as a monster. The monsters may know your whole plan before you start, so the plan must work whatever they do. Print `YES`, the length of the plan and its steps as letters `L`, `R`, `U`, `D`. If no plan is safe, print `NO`.

**Example 1** (the CSES example)

```text
########
#M..A..#
#.#.M#.#
#M#..#..
#.######
```

- Input: `5 8` and this map.
- Output: `YES`, `5`, `RRDDR`.
- Why: the right side is free of monsters, and none of them can catch up with you there.

**Example 2** (an extra example)

```text
##.####
#M.A..M
####.##
####.##
```

- Input: `4 7` and this map.
- Output: `YES`, `3`, `RDD`.
- Why: the exit at the top is only 2 steps away, `LU`. But the left monster can step onto the cell next to you at the same moment as you. The longer way down is safe.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 1000.
- The map contains only `.` (floor), `#` (wall), `A` (you) and `M` (a monster). There is exactly one `A`.
- You can print any safe path with at most n · m steps. It does not have to be the shortest.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The monsters sound like opponents in a game who react to you. The main work is to find out why you don't have to simulate any of that.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Take Example 2 on paper. For each cell, ask: when is the earliest moment at which a monster can stand here?
3. Then ask when you can be there. Write down what must be true so that you can use the cell.
4. Decide what happens if both numbers are equal, and give a reason.
5. Count the work of your plan for a map with a million cells and half a million monsters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The monsters may know your plan. If a monster can get to a cell on your path before you, what will it do? And if it can't, is there anything it can do to you on this cell?

> [!HINT] Hint 2: the kind of tool you need
> You need two numbers for each cell: the first moment when some monster can be there, and the first moment when you can be there safely. Both come from a search in rings. The first search has many starting points. Do they need a search each?

> [!HINT] Hint 3: almost the whole plan
> Put all monsters into one queue at time 0 and spread out. This gives the earliest monster time of every cell. Then search from your cell in the same way, but enter a cell only if your time is strictly smaller than the monster time. The first border cell you take out of the queue is the exit. Store the letter of the step into each cell to print the path.

**Check yourself before revealing the walkthrough**

- [ ] My program prints a path with 3 steps for Example 2, not with 2
- [ ] It handles a start on the border: `YES`, `0` and an empty path
- [ ] It handles a map without monsters
- [ ] I can explain why the comparison must be strict
- [ ] The number of monsters does not matter for my running time

## 3. Interview script: understand the problem (≈5 min)

**Me:** I have to leave the labyrinth, and the monsters try to catch me. Do they see me and react, or do they move at random?

**Interviewer:** Assume the worst. They may know your complete path before you begin, and your path has to be safe anyway.

**Me:** So I print a fixed plan, and it must survive every possible behaviour of the monsters. When exactly am I caught?

**Interviewer:** When you and a monster are on the same square at the same time.

**Me:** Does a monster have to move in every step, or can it wait?

**Interviewer:** It *may* take a step. So it can also stay where it is.

**Me:** Good, that will matter. If a monster can arrive somewhere before me, it can wait for me there. And if we arrive in the same step?

**Interviewer:** Then you share a square, and you're caught.

**Me:** So I have to be strictly earlier. What if I'm already on the border at the beginning?

**Interviewer:** Then you've reached the goal, with 0 steps.

**Me:** Monsters walk like me, four directions, not through walls?

**Interviewer:** Yes. And they don't block each other.

**Me:** Let me write the times for the second example. On the left, the earliest moment when any monster can be on a cell. On the right, my own times on the ways that I could try.

```text
earliest monster        my time

#  #  2  #  #  #  #     #  #  2  #  #  #  #
#  0  1  2  2  1  0     #  .  1  0  1  2  .
#  #  #  #  3  #  #     #  #  #  #  2  #  #
#  #  #  #  4  #  #     #  #  #  #  3  #  #
```

**Me:** On the left side I have 1 against 1: not safe. Downwards it's 1 against 2, 2 against 3 and 3 against 4: always strictly smaller. So `RDD` works.

**Interviewer:** How big can this get?

**Me:** 1000 by 1000 in one second, as I understand it, and any number of monsters. So the work must be linear in the cells, and it must not grow with the number of monsters.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 1000 | Up to 10^6 cells. One or two passes over the map are fine. |
| No limit on the number of monsters | There can be close to 10^6 of them. A search per monster is up to 10^12 steps. |
| Exactly one `A` | One start for me. A map without `M` is possible. |
| "Even if the monsters know your path beforehand" | I need the earliest *possible* time of a monster, not its actual moves. |
| Any path with at most n · m steps is accepted | A path that enters no cell twice is always short enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A monster may stay where it is | If it can be on a cell at time 3, it can also be there at every later time. |
| Arriving in the same step means caught | The comparison is strict. |
| Starting on the border is a success with 0 steps | I test for the border when I take a cell out, the start included. |
| Monsters do not block each other | The distance of a monster does not depend on the other monsters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For a path of length 0, the third line can be empty | The CSES example output for this case has an empty line there. |
| After I have reached the border, nothing more can happen to me | The goal is to reach the border, not to stay there. |

### Edge cases I will keep in mind

- `A` on the border: `1 1` / `A`, and `1 3` / `A.M`.
- No monsters: `3 3` with `A` in the middle of floor.
- `A` closed in by walls: `NO`.
- A monster next to `A` that is faster on the only way out: `4 4` / `####` / `#A.#` / `#M.#` / `##.#`.
- A monster behind walls that cannot get to me: `3 5` / `#####` / `#A.#M` / `##.##`.
- Very many monsters.

## 4. Think out loud: from first idea to best solution

> "At first this looks like a game with moves and answers. But the monsters know my plan, and they can wait. So all that matters is who can be on a cell first. I compute the earliest monster time for each cell, and then search for a way on which I'm always earlier. The naive version searches once per monster. The better one lets all monsters start together."

### Approach 1: One search per monster (too slow)

#### What I say out loud

> "For each monster I compute its distance to every cell, with a search in rings. For each cell I keep the smallest of these distances. That's the first moment when any monster can be there. Then I do one more search for myself, and I only enter cells where I'm strictly earlier."

#### Intuition

First, turn the game into numbers. Look at one cell and call two moments by name:

- `monsterAt` = the smallest number of steps that any monster needs to get to this cell,
- `t` = the moment when you enter it.

If `monsterAt` ≤ t, the cell is lost. The nearest monster walks there, waits if it is early, and you meet. If `monsterAt` > t, no monster can be there at time t, whatever it does. So you do not need to know what the monsters *do*. You only need to know what they *can* do.

This is true for each cell of the path on its own. So a path is safe exactly when every cell on it passes the test `t < monsterAt`.

The number `monsterAt` for one monster is a distance on a map with equal steps. A **[[a8-bfs|breadth-first search]]** (BFS) finds it: visit the cells in rings, with a [[a5-queue|queue]].

```text
Example 2: distances of the two monsters, and the smaller one per cell

left monster (1,1)      right monster (1,6)     smallest: monsterAt

#  #  2  #  #  #  #     #  #  5  #  #  #  #     #  #  2  #  #  #  #
#  0  1  2  3  4  5     #  5  4  3  2  1  0     #  0  1  2  2  1  0
#  #  #  #  4  #  #     #  #  #  #  3  #  #     #  #  #  #  3  #  #
#  #  #  #  5  #  #     #  #  #  #  4  #  #     #  #  #  #  4  #  #
```

In the third picture, each cell belongs to the monster that is nearer. The left one owns the cells up to column 3, the right one owns the rest.

#### Algorithm

1. `monsterAt` = never, for all cells.
2. For each monster: BFS from its cell. For every cell, keep the smaller of the old value and the new distance.
3. BFS from `A`, with a time per cell. Take a cell out. If it is on the border, walk back along the stored letters and print the path.
4. Otherwise look at the four neighbours. Enter one if it is not a wall, has not been entered yet, and `time + 1 < monsterAt`.
5. If the queue gets empty, print `NO`.

#### Why it is correct

- **Every printed path is safe.** On each cell of the path, your time is smaller than the earliest time of any monster. So no monster can be there with you.
- **No safe path is overlooked.** On a safe path, every cell must satisfy `t < monsterAt`, as shown above. The search finds each cell at the earliest time that is possible over safe cells. If a cell fails the test at this earliest time, it also fails at every later time, because t only grows. So it is right to reject it.
- **Waiting or detours do not help you,** for the same reason: they only make t larger.
- **The path is short enough.** The search enters each cell at most once, so the path has fewer than n · m steps.

What if you and a monster swap places, and pass each other in the middle? The rule only forbids sharing a square, but the question does not come up. A monster that stands on your next cell now has `monsterAt` ≤ your present time, so the test has already rejected that cell.

#### Dry run

Example 2. The first part, `monsterAt`, is the third picture above. Now your own search, with the directions in the order `L`, `R`, `U`, `D`:

| Taken out | Neighbour | My time | monsterAt | Decision |
|---|---|---|---|---|
| (1,3), time 0 | `L` (1,2) | 1 | 1 | not smaller: blocked |
| | `R` (1,4) | 1 | 2 | enter |
| (1,4), time 1 | `R` (1,5) | 2 | 1 | blocked |
| | `D` (2,4) | 2 | 3 | enter |
| (2,4), time 2 | `D` (3,4) | 3 | 4 | enter |
| (3,4), time 3 | | | | on the border: done |

The letters backwards are `D`, `D`, `R`. It prints `YES`, `3`, `RDD`.

#### Java code

```java title="Approach 1: one search per monster (too slow with many monsters)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int NEVER = Integer.MAX_VALUE;
    static final int[] DR = {0, 0, -1, 1};
    static final int[] DC = {-1, 1, 0, 0};
    static final String NAMES = "LRUD";          // the letter of each direction

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        char[] map = new char[n * m];            // the cell (r, c) has the number r * m + c
        for (int r = 0; r < n; r++) in.readLine().getChars(0, m, map, r * m);

        int[] monsterAt = new int[n * m];        // first moment when some monster can be here
        Arrays.fill(monsterAt, NEVER);
        int start = 0;
        for (int cell = 0; cell < n * m; cell++) {
            if (map[cell] == 'A') start = cell;
            if (map[cell] == 'M') {
                int[] steps = distancesFrom(cell, map, n, m);
                for (int i = 0; i < n * m; i++) monsterAt[i] = Math.min(monsterAt[i], steps[i]);
            }
        }
        System.out.println(escape(start, map, monsterAt, n, m));
    }

    /** The number of steps from one cell to every other cell. */
    static int[] distancesFrom(int from, char[] map, int n, int m) {
        int[] steps = new int[n * m], queue = new int[n * m];
        Arrays.fill(steps, NEVER);
        int tail = 0;
        steps[from] = 0;
        queue[tail++] = from;
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            for (int d = 0; d < 4; d++) {
                int r = cell / m + DR[d], c = cell % m + DC[d], to = r * m + c;
                if (r < 0 || r == n || c < 0 || c == m || map[to] == '#' || steps[to] != NEVER) continue;
                steps[to] = steps[cell] + 1;
                queue[tail++] = to;
            }
        }
        return steps;
    }

    /** The player's search. It enters a cell only if it is there before every monster. */
    static String escape(int start, char[] map, int[] monsterAt, int n, int m) {
        int[] time = new int[n * m], queue = new int[n * m];
        char[] move = new char[n * m];           // the move that found a cell; 0 = not found
        int tail = 0;
        move[start] = 'S';
        queue[tail++] = start;
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            if (cell / m == 0 || cell / m == n - 1 || cell % m == 0 || cell % m == m - 1) {
                StringBuilder path = new StringBuilder();
                while (cell != start) {
                    path.append(move[cell]);
                    int d = NAMES.indexOf(move[cell]);
                    cell -= DR[d] * m + DC[d];
                }
                return "YES\n" + path.length() + "\n" + path.reverse();
            }
            for (int d = 0; d < 4; d++) {        // not a boundary cell: all four neighbours exist
                int to = cell + DR[d] * m + DC[d];
                if (map[to] == '#' || move[to] != 0) continue;
                if (time[cell] + 1 >= monsterAt[to]) continue;   // a monster can be there first
                time[to] = time[cell] + 1;
                move[to] = NAMES.charAt(d);
                queue[tail++] = to;
            }
        }
        return "NO";
    }
}
```

#### Time complexity

**O(k · n · m)** for k monsters. Each of their searches can visit all cells, and taking the minimum always does. Your own search adds O(n · m). With one monster this is fine. With 500,000 monsters on 10^6 cells, it is on the order of 10^11 to 10^12 steps.

#### Space complexity

**O(n · m)**: a few arrays with one entry per cell. Each monster's search creates two new arrays, and the old ones can be cleaned up.

#### The bridge to the next approach

> "The searches of the monsters overlap everywhere. The left monster walks all the way to the right side, although the right monster has been there long before. In the end I keep only the smallest number per cell and throw the others away. So a monster should stop where another monster is faster.
>
> When does a search notice that? If all monsters start at the same time and spread at the same speed, then whoever comes to a cell first is the nearest one. The others find the cell taken and stop there. That's one search with many starting cells."

### Approach 2: One search for all monsters, then one for me (recommended)

#### What I say out loud

> "I put all monsters into one queue at time 0. Then I run an ordinary breadth-first search. Each cell gets its time from the first monster that reaches it, and that's the earliest possible time. This costs one pass over the map, no matter how many monsters there are. Then I do my own search with the strict test."

#### Intuition

Picture the monsters as several stones thrown into a pond at the same moment. Each one makes a ring. Where two rings meet, they stop. Every point of the water is reached first by the ring of the nearest stone. This is a **[[a8-multi-source-bfs|multi-source breadth-first search]]**.

Another way to see it: add one extra place that is connected to all monsters. An ordinary search from this place visits all monsters first, then everything one step from a monster, and so on. Leaving out the extra place and beginning with all monsters in the queue is the same search.

```text
Example 2: the monsters' search in rings. A letter shows whose ring it is.

time 0            time 1            time 2            time 4

# # . # # # #     # # . # # # #     # # l # # # #     # # l # # # #
# l . . . . r     # l l . . r r     # l l l r r r     # l l l r r r
# # # # . # #     # # # # . # #     # # # # . # #     # # # # r # #
# # # # . # #     # # # # . # #     # # # # . # #     # # # # r # #
```

After time 2 the two rings touch between column 3 and column 4. Neither goes on into the other's area.

#### Algorithm

1. `monsterAt` = never for all cells. For each `M`: `monsterAt` = 0, and add it to the queue.
2. BFS: take a cell out. Every neighbour that is not a wall and has the value "never" gets the value of the cell plus 1 and joins the queue.
3. Your own search, as in Approach 1.

#### Why it is correct

**`monsterAt` is the distance to the nearest monster.**

- The queue starts with cells of distance 0 only. A cell taken out with distance d adds cells with d + 1 at the end. So the cells leave the queue in the order of their distance, as in a search with one start.
- Take a cell whose nearest monster is d steps away, and a shortest way from there. The first cell of this way has the right value 0. When a cell of the way with the value i is taken out, the next cell gets i + 1 or already has a value. It cannot have a smaller one, because then some monster would be nearer. So every cell on the way is right, up to the last.

**The strict test is right.** This is the core of the problem, in both directions:

- **`monsterAt` ≤ t means caught.** The monsters know your plan. The nearest one goes to this cell and arrives at the time `monsterAt`. If that is before t, it waits. At time t you are both there.
- **`t < monsterAt` means safe on this cell.** To be there at time t, a monster would need a way with at most t steps. There is none.

The rest is the argument from Approach 1.

**The 20-second version to say to the interviewer:**

> "Since the monsters know my plan and may wait, a cell is lost as soon as one of them can be there at my time or earlier. So I need the earliest monster time for each cell. That's one breadth-first search with all monsters in the queue at the start. Then I search from my own cell and enter only cells where I'm strictly earlier. The first border cell gives the path. Two passes over the map, O(n · m)."

#### Dry run

Example 2, the monsters' search. All monsters are in the queue before the loop begins.

| Taken out, time | Newly reached | Queue after |
|---|---|---|
| start | (1,1), (1,6) with time 0 | (1,1) (1,6) |
| (1,1), 0 | (1,2) | (1,6) (1,2) |
| (1,6), 0 | (1,5) | (1,2) (1,5) |
| (1,2), 1 | (1,3), (0,2) | (1,5) (1,3) (0,2) |
| (1,5), 1 | (1,4) | (1,3) (0,2) (1,4) |
| (1,3), 2 | none: (1,4) is taken | (0,2) (1,4) |
| (0,2), 2 | none | (1,4) |
| (1,4), 2 | (2,4) | (2,4) |
| (2,4), 3 | (3,4) | (3,4) |
| (3,4), 4 | none | empty |

Nine cells were taken out. Approach 1 took all nine cells out once per monster, and there are only two monsters here. The result is the same `monsterAt`, so your own search is the one from the table of Approach 1. It prints `YES`, `3`, `RDD`.

#### Java code

```java title="Approach 2: one search for all monsters, then one for the player (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int NEVER = Integer.MAX_VALUE;
    static final int[] DR = {0, 0, -1, 1};
    static final int[] DC = {-1, 1, 0, 0};
    static final String NAMES = "LRUD";          // the letter of each direction

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        char[] map = new char[n * m];            // the cell (r, c) has the number r * m + c
        for (int r = 0; r < n; r++) in.readLine().getChars(0, m, map, r * m);
        int start = 0;
        while (map[start] != 'A') start++;
        System.out.println(escape(start, map, monsterTimes(map, n, m), n, m));
    }

    /** For every cell, the first moment when some monster can be there. One search for all monsters. */
    static int[] monsterTimes(char[] map, int n, int m) {
        int[] monsterAt = new int[n * m], queue = new int[n * m];
        Arrays.fill(monsterAt, NEVER);
        int tail = 0;
        for (int cell = 0; cell < n * m; cell++) {
            if (map[cell] == 'M') {              // every monster starts at time 0
                monsterAt[cell] = 0;
                queue[tail++] = cell;
            }
        }
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            for (int d = 0; d < 4; d++) {
                int r = cell / m + DR[d], c = cell % m + DC[d], to = r * m + c;
                if (r < 0 || r == n || c < 0 || c == m || map[to] == '#' || monsterAt[to] != NEVER) continue;
                monsterAt[to] = monsterAt[cell] + 1;
                queue[tail++] = to;
            }
        }
        return monsterAt;
    }

    /** The player's search. It enters a cell only if it is there before every monster. */
    static String escape(int start, char[] map, int[] monsterAt, int n, int m) {
        int[] time = new int[n * m], queue = new int[n * m];
        char[] move = new char[n * m];           // the move that found a cell; 0 = not found
        int tail = 0;
        move[start] = 'S';
        queue[tail++] = start;
        for (int head = 0; head < tail; head++) {
            int cell = queue[head];
            if (cell / m == 0 || cell / m == n - 1 || cell % m == 0 || cell % m == m - 1) {
                StringBuilder path = new StringBuilder();
                while (cell != start) {          // walk back, undoing one move at a time
                    path.append(move[cell]);
                    int d = NAMES.indexOf(move[cell]);
                    cell -= DR[d] * m + DC[d];
                }
                return "YES\n" + path.length() + "\n" + path.reverse();
            }
            for (int d = 0; d < 4; d++) {        // not a boundary cell: all four neighbours exist
                int to = cell + DR[d] * m + DC[d];
                if (map[to] == '#' || move[to] != 0) continue;
                if (time[cell] + 1 >= monsterAt[to]) continue;   // a monster can be there first
                time[to] = time[cell] + 1;
                move[to] = NAMES.charAt(d);
                queue[tail++] = to;
            }
        }
        return "NO";
    }
}
```

#### Time complexity

**O(n · m)**, for any number of monsters. In the monsters' search each cell enters the queue at most once and looks at four neighbours. Your own search does the same. That is at most 2 · 10^6 cells taken out and 8 · 10^6 neighbour checks for the largest map, well below a second at a rough 10^8 simple steps per second.

#### Space complexity

**O(n · m)**: four `int` arrays (`monsterAt`, `time` and the two queues) and two `char` arrays. That is about 20 MB for 10^6 cells.

#### The bridge to the next approach

> "This is linear, and I'd stop here. But I notice that the two searches are the same loop with different starting cells. And I only use `monsterAt` to find out who was first. If both search in the same queue, then the order in the queue already says who was first. That needs less memory. The price is that I have to think carefully about ties, and about the monsters' search being stopped by my own cells."

### Alternative: both searches in one queue

This version does everything in a single pass. It is useful when memory is tight, and it stops as soon as you have escaped. I would present it as a variant, because its proof has one more difficult step.

#### What I say out loud

> "I put all monsters into the queue first, and myself last. Then each cell belongs to whoever takes it first. Within one ring, the monsters are always in front of me, so they win every tie. That's my strict comparison. When one of my cells on the border comes out of the queue, I'm free."

#### Intuition

Two colours of water spread over the map at the same speed: the monsters' and yours. A cell gets the colour of the first water that touches it. The order at the start decides what happens when both could take a cell in the same step.

```text
Example 2: who owns the cells after each step (M = monsters, P = you)

start             step 1            step 2            step 3

# # . # # # #     # # . # # # #     # # M # # # #     # # M # # # #
# M . P . . M     # M M P P M M     # M M P P M M     # M M P P M M
# # # # . # #     # # # # . # #     # # # # P # #     # # # # P # #
# # # # . # #     # # # # . # #     # # # # . # #     # # # # P # #
```

In step 1, the cell left of you is a tie, and the monsters get it. In step 2 the monsters could have entered your cells, but they do not have to: those cells are already yours.

#### Algorithm

1. Add all monsters to the queue and mark their cells with `M`. Then add `A`.
2. Take a cell out. If it is yours and on the border, print the path.
3. Otherwise every free neighbour without an owner gets an owner: `M`, or the letter of your step. Add it to the queue.
4. If the queue gets empty, print `NO`.

#### Why it is correct

- **Monsters win ties.** In the first ring, all monsters stand before you. If in one ring the monsters' cells stand before yours, they are taken out first, so in the next ring their cells also stand first. So a cell that both reach in the same step always goes to the monsters.
- **Your cells are safe.** You get a cell at time t only if no monster has taken it at time t or earlier.
- **Your cells do not hold the monsters back in a way that matters.** This is the difficult step. The monsters' water does not flow through your cells, so could some cell further on look safer than it is? Suppose you own the cell v with time t, earlier than every monster. Now look at a cell x whose fastest monster comes through v, with x directly behind v. This monster can be at v at time t + 1 at the earliest, and at x at time t + 2 at the earliest. No other monster is faster. But you enter x from v already at time t + 1, if you did not own it before. So x is yours, and rightly so. The same step works for the next cell behind x, and so on.

#### Dry run

Example 2. `M` marks a monster's entry, `P` marks yours.

| Taken out | New owner | Queue after |
|---|---|---|
| start | | M(1,1) M(1,6) P(1,3) |
| M(1,1) | (1,2) → `M` | M(1,6) P(1,3) M(1,2) |
| M(1,6) | (1,5) → `M` | P(1,3) M(1,2) M(1,5) |
| P(1,3) | (1,4) → `R`. (1,2) is already taken | M(1,2) M(1,5) P(1,4) |
| M(1,2) | (0,2) → `M` | M(1,5) P(1,4) M(0,2) |
| M(1,5) | none | P(1,4) M(0,2) |
| P(1,4) | (2,4) → `D` | M(0,2) P(2,4) |
| M(0,2) | none | P(2,4) |
| P(2,4) | (3,4) → `D` | P(3,4) |
| P(3,4) | on the border: done | |

It prints `YES`, `3`, `RDD`.

#### Java code

```java title="Alternative: both searches in one queue"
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
        for (int r = 0; r < n; r++) in.readLine().getChars(0, m, map, r * m);
        System.out.println(escape(map, n, m));
    }

    static String escape(char[] map, int n, int m) {
        char[] owner = new char[n * m];          // 0 = free, 'M' = a monster, otherwise the player's move
        int[] queue = new int[n * m];
        int tail = 0, start = 0;
        for (int cell = 0; cell < n * m; cell++) {
            if (map[cell] == 'A') start = cell;
            if (map[cell] == 'M') {              // monsters first: they win every tie
                owner[cell] = 'M';
                queue[tail++] = cell;
            }
        }
        owner[start] = 'S';
        queue[tail++] = start;                   // the player after all monsters
        for (int head = 0; head < tail; head++) {
            int cell = queue[head], r = cell / m, c = cell % m;
            boolean monster = owner[cell] == 'M';
            if (!monster && (r == 0 || r == n - 1 || c == 0 || c == m - 1)) {
                return pathTo(cell, start, owner, m);
            }
            for (int d = 0; d < 4; d++) {
                int nr = r + DR[d], nc = c + DC[d], to = nr * m + nc;
                if (nr < 0 || nr == n || nc < 0 || nc == m || map[to] == '#' || owner[to] != 0) continue;
                owner[to] = monster ? 'M' : NAMES.charAt(d);
                queue[tail++] = to;
            }
        }
        return "NO";
    }

    static String pathTo(int cell, int start, char[] owner, int m) {
        StringBuilder path = new StringBuilder();
        while (cell != start) {                  // walk back, undoing one move at a time
            path.append(owner[cell]);
            int d = NAMES.indexOf(owner[cell]);
            cell -= DR[d] * m + DC[d];
        }
        return "YES\n" + path.length() + "\n" + path.reverse();
    }
}
```

#### Time complexity

**O(n · m)**: each cell has one owner and is taken out at most once, so at most 10^6 cells instead of 2 · 10^6. It can end earlier, when you escape before the monsters have spread over the whole map.

#### Space complexity

**O(n · m)**: one `int` array and two `char` arrays, about 8 MB for 10^6 cells. That is less than half of Approach 2.

## 5. Comparison table

n = rows, m = columns, k = number of monsters. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One search per monster | O(k · n · m) | O(k · n · m), up to about 10^12 | O(n · m) |
| 2. One search for all monsters, one for me | O(n · m) | O(n · m) | O(n · m), about 20 MB |
| Alternative: one queue | O(n · m) | O(n · m) | O(n · m), about 8 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One search per monster | Shows the rule in its plainest form | Hopeless with many monsters | A handful of monsters |
| 2. Two searches | The two questions stay apart; the strict test is visible | An array of times that is used once | The answer |
| Alternative: one queue | One pass, less memory, can end early | Ties are decided by the order in the queue; harder to prove | When memory matters, or as a follow-up |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It separates "where can the monsters be?" from "where can I go?". The rule for safety is one visible comparison.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every cell, since a single wall or monster can change the answer. So n · m is a lower bound.

**When another one is better in practice:** if there are only one or two monsters and they move during the game, recomputing a search per monster can be fine. If memory is tight, use the single queue.

**Where to stop:** after the two searches. Do not simulate the monsters step by step. The interviewer mainly wants to hear why that is unnecessary.

## 7. Interview script: code it and test it

### What I say while coding

> "First the monsters. I fill `monsterAt` with the largest `int`, which means never. All monsters get 0 and go into the queue before the loop starts."

> "Now my own search. The test for the border stands where I take a cell out. So the start is tested too, and I don't need a special case."

> "If the cell isn't on the border, all four neighbours exist. So I don't need border checks in this loop."

> "The test is `time + 1 >= monsterAt`: then I skip the cell. Equal means caught."

> "I compare `time + 1` with the largest `int`, never the largest `int` plus 1. So nothing overflows."

### Testing out loud

**Example 1 (normal case):** the earliest monster times and my own ways:

```text
monsterAt               my times

#  #  #  #  #  #  #  #      #  #  #  #  #  #  #  #
#  0  1  2  1  2  3  #      #  .  x  1  0  1  2  #
#  1  #  1  0  #  4  #      #  .  #  x  x  #  3  #
#  0  #  2  1  #  5  6      #  .  #  .  .  #  4  5
#  1  #  #  #  #  #  #      #  .  #  #  #  #  #  #
```

An `x` is a cell that I tried and rejected: at (1,2) it is 2 against 1, at (2,3) 2 against 1, at (2,4) 1 against 0. On the right side I am always one step ahead: 1 against 2, 2 against 3, up to 5 against 6. Prints `YES`, `5`, `RRDDR`. Correct.

**A on the border:** `1 1` / `A`. The first cell taken out is on the border. Prints `YES`, `0` and an empty line. With `1 3` / `A.M` the same happens, although a monster is near. Correct.

**No monsters:** `3 3`, all floor, `A` in the middle. The monsters' queue is empty, so every cell keeps "never". My first neighbour, `L`, is on the border. Prints `1` and `L`. Correct.

**A closed in:** `3 3`, walls around `A`. No neighbour is free. Prints `NO`. Correct.

**A monster next to me:** `4 4` / `####` / `#A.#` / `#M.#` / `##.#`. To the right it is 1 against 2, so I enter (1,2). Then (2,2) is 2 against 1: blocked. Prints `NO`. Correct: the monster steps to (2,2) and waits.

**A monster behind walls:** `3 5` / `#####` / `#A.#M` / `##.##`. The monster cannot leave its cell, so all my cells have "never". Prints `YES`, `2`, `RD`. Correct. A test with the straight-line distance would have been too careful here.

**Very many monsters:** a 1000 × 1000 map with a monster on every cell but one. All cells have the time 0, and I cannot take a step. Prints `NO`. The work is the same as with one monster.

**Official tests:** all three versions give a valid answer for the 12 CSES tests stored with this site. These are small maps, up to 6 × 5. The large maps are covered by my own tests: open maps with one monster, a corridor with about 500,000 steps, and maps full of monsters. Approach 1 skips the last kind.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Who knows what, may monsters wait, ties, start on the border |
| Turn the game into numbers | 6 min | The rule `t < monsterAt`, with a reason for both directions |
| One search per monster, then for all | 5 min | Cost with many monsters, all in one queue |
| Code | 13 min | Two searches and the way back |
| Trace | 6 min | Example 2, start on the border, no monsters |
| Challenges and follow-ups | 10 min | Ties, one queue, faster monsters |

**Where the time should go:** into the rule. If you write code before you can say why monsters need not be simulated, you will lose time later.

**If you get stuck:**

1. Solve it without monsters first. That is the problem [[cses-labyrinth|Labyrinth]] with many exits.
2. Then add one monster and write its distance into each cell on paper.
3. If ties confuse you, draw a corridor with three cells: you, an empty cell, a monster. Both step into the middle.

## 9. Interviewer challenges

### About the idea

#### Why must the comparison be strict?

**What they are testing:** whether the detail that decides this problem is understood or guessed.

**How to reason:** look at the moment t itself. Equal times mean that you and the monster end the same step on the same cell.

**What I say:** "If the monster needs exactly as many steps as I do, it walks there and we arrive together. That's sharing a square. If I need fewer steps, it can't be there at my time, and one step later I'm gone. So `t < monsterAt` is exactly the safe case. In my second example, allowing equality gives the path `LU`, and it's wrong, because the monster steps onto the first cell with me."

**Nuance:** Example 1 does not show this. With `<=` instead of `<` it still prints `RRDDR`, so passing the official example proves nothing here.

#### The monsters react to you. How can fixed numbers be enough?

**What they are testing:** whether you can explain the step from a game to distances.

**How to reason:** separate what a monster can do from what it does. A plan is safe if no behaviour can break it.

**What I say:** "The plan has to work for every behaviour. A behaviour breaks it if a monster is on some cell of my path at my time. Such a behaviour exists exactly when the distance from some monster to this cell is at most my time, because the monster knows the path, goes there and waits. So for each cell, the only relevant fact is the smallest distance. Cooperation doesn't help them either, because each cell is decided by the nearest monster alone."

**Nuance:** this depends on "may take a step". If monsters had to move in every step, they could not wait, and odd and even times would play a role.

### About the details

#### Why don't you check only the exit cell? Whoever is first at the exit wins.

**What they are testing:** whether you know when a shortcut is right.

**How to reason:** suppose a monster can be on some middle cell of your path at your time or earlier. What about all later cells?

**What I say:** "If a monster can catch me in the middle, it can also follow my path from there and be at the exit when I am. So on a fixed shortest path, comparing at the exit is enough: if I'm strictly first there, I was strictly first everywhere before. That gives a second correct program: compute both distances without any interaction, and look for a border cell where mine is smaller. I check in each step because then I don't need this extra argument."

**Nuance:** both programs find an exit in the same cases. The comparison must still be strict, and your distances must be the true shortest ones.

#### What changes if the monsters are twice as fast?

**What they are testing:** whether the solution is a recipe or a model.

**How to reason:** which part of the solution knows the speed? Only the comparison.

**What I say:** "A monster with d steps to a cell then needs d / 2 time units, rounded up. So I compare my time with `(d + 1) / 2` in integer arithmetic. If a monster can also catch me halfway through its double step, I'd ask how that is counted. The searches stay as they are."

**Nuance:** the version with one queue does not carry over, since the two kinds of water would spread at different speeds.

## 10. Follow-up questions the interviewer might ask

**"You must reach one given cell instead of the border."**
Replace the border test by a test for this cell. O(n · m) time and space.

**"Print the shortest safe path."**
The code already does. The search enters each cell at the earliest safe time, and the first border cell that is taken out has the smallest time.

**"Some monsters wake up later, at a given time."**
Then not all starting times are 0. Sort the monsters by their time, and add each one to the queue when the search has come to this time. Or use a priority queue: O(n · m · log(n · m)) time. Your own search does not change.

**"There are several players. Which of them can escape?"**
The array `monsterAt` is computed once. If the players do not disturb each other, one search per player is the direct way: O(p · n · m) for p players. The exit argument from the challenges gives something better. A player escapes if, for some border cell e, the distance to e minus `monsterAt` of e is below 0. One search backwards from all border cells, with these negative starting values and a priority queue, computes the smallest such value for every cell: O(n · m · log(n · m)) for all players together.

**"The monsters can walk through walls."**
Then the distance of a monster is |row difference| + |column difference|. The same search with many starts gives it, if you ignore the walls in the monsters' part. O(n · m).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Simulating the monsters.** They have no fixed behaviour. The question is where they *could* be.
- **Finding a shortest path first, and then checking whether it is safe.** In Example 2, a search without monsters finds `LU` (verified). It is not safe, but `NO` would be wrong too, because `RDD` works. The test belongs inside the search.
- **Using the straight-line distance of a monster.** Walls make its way longer, or close it in completely.
- **One search per monster, because "there are only a few in the example".** The statement gives no limit for their number.

### Implementation mistakes

> [!MISTAKE] Allowing equal times
> With `>` instead of `>=` in the line that skips a cell, Example 2 prints `YES`, `2`, `LU` (verified). The monster arrives on the first cell in the same step. Example 1 still gives the right answer, so test a tie yourself.

- **Comparing `time[cell]` instead of `time[cell] + 1`.** You enter the neighbour one step later. The result for Example 2 is again `LU` (verified).
- **In the version with one queue, adding the player first.** Then you win all ties: `LU` once more (verified).
- **Forgetting the start on the border.** If only the neighbours are tested for the border, `1 1` / `A` finds no exit.
- **Printing something for the empty path.** With 0 steps there are no letters. My code prints an empty line.
- **Adding 1 to "never".** `Integer.MAX_VALUE + 1` is negative, and then every monster looks fast.

## 12. Pattern recognition

**The pattern:** somebody spreads from many places at once, and you must stay ahead. A multi-source breadth-first search gives the earliest time for each cell. A second search uses these times as a limit.

**Signals in the problem statement:**

- Several opponents, fires or floods that start at the same time.
- Everything moves one cell per step.
- "Whatever they do", "even if they know your path": the worst case replaces the behaviour.
- "The nearest of many".

**Related problems in this list:**

- [[nc-walls-and-gates|Walls And Gates]]: only the first half, the distance to the nearest of many starts.
- [[nc-rotting-oranges|Rotting Oranges]]: many starts, and the question is when the last cell is reached.
- [[cses-labyrinth|Labyrinth]]: only the second half, a path on a map with its letters.
- [[cses-nearest-shops|Nearest Shops]]: many starts on a network, with a twist.

**Takeaway:** against opponents who know everything and can wait, compare only the earliest arrival times, and be strictly earlier.

## 13. 60-second revision card

**Key insight:** a cell is usable at time t exactly when no monster can be there at time t or before. That is one number per cell.

**Invariant:** every cell that my search enters has `my time < monsterAt`. And both queues are ordered by time.

**Complexity:** O(n · m) time and space, for any number of monsters.

**Code skeleton** (the same method runs both searches):

```java title="Monsters, two searches with one method"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static int n, m;
    static char[] map, move;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        m = Integer.parseInt(st.nextToken());
        map = new char[n * m];
        for (int r = 0; r < n; r++) in.readLine().getChars(0, m, map, r * m);
        int[] never = new int[n * m], monsterAt = new int[n * m], playerAt = new int[n * m];
        Arrays.fill(never, Integer.MAX_VALUE);
        spread('M', never, monsterAt);
        int exit = spread('A', monsterAt, playerAt);         // the moves of this search stay in "move"
        if (exit < 0) {
            System.out.println("NO");
            return;
        }
        StringBuilder path = new StringBuilder();
        for (int cell = exit; playerAt[cell] > 0; cell -= step(move[cell])) path.append(move[cell]);
        System.out.println("YES\n" + path.length() + "\n" + path.reverse());
    }

    /** All cells of one kind start at time 0. Enters a cell only before limit[cell]. Returns the first exit. */
    static int spread(char kind, int[] limit, int[] time) {
        int[] queue = new int[n * m];
        int tail = 0, exit = -1;
        move = new char[n * m];
        Arrays.fill(time, Integer.MAX_VALUE);
        for (int i = 0; i < n * m; i++) {
            if (map[i] != kind) continue;
            time[i] = 0;
            queue[tail++] = i;
        }
        for (int head = 0; head < tail; head++) {
            int cell = queue[head], r = cell / m, c = cell % m;
            if (exit < 0 && (r == 0 || r == n - 1 || c == 0 || c == m - 1)) exit = cell;
            for (char d : new char[] {'L', 'R', 'U', 'D'}) {
                if (d == 'L' && c == 0 || d == 'R' && c == m - 1) continue;
                if (d == 'U' && r == 0 || d == 'D' && r == n - 1) continue;
                int to = cell + step(d);
                if (map[to] == '#' || time[to] != Integer.MAX_VALUE || time[cell] + 1 >= limit[to]) continue;
                time[to] = time[cell] + 1;
                move[to] = d;
                queue[tail++] = to;
            }
        }
        return exit;
    }

    static int step(char d) {
        return d == 'L' ? -1 : d == 'R' ? 1 : d == 'U' ? -m : m;
    }
}
```

**Main traps:**

- Strict comparison, with the time after the step.
- All monsters are in the queue before the loop starts.
- Test the border when a cell is taken out, so that the start counts.
- "Never" is a very large number, and nothing is added to it.

**What to say in one breath:** "The monsters know my plan and may wait, so a cell is lost once any of them can be there at my time or earlier. One breadth-first search with all monsters as starts gives the earliest monster time for every cell. Then I search from my cell and enter only cells where I'm strictly earlier. The first border cell ends the search, and the stored letters give the path. O(n · m)."
