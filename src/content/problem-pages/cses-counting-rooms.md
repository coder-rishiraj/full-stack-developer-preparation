---
problemId: cses-counting-rooms
title: Counting Rooms
source: cses
sourceUrl: https://cses.fi/problemset/task/1192
difficulty: easy
patterns: [graphs, grid, flood-fill, bfs]
relatedLessons: [a8-connected-components, a8-bfs, a8-multi-source-bfs, a8-graph-representation]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get the map of a building. It has n rows with m characters each. A `.` is a square of floor, a `#` is a square of wall. You can walk from a floor square to the floor squares directly above, below, left and right of it.

Two floor squares belong to the same room if you can walk from one to the other. Print the number of rooms.

**Example 1**

- Input:

```text
5 8
########
#..#...#
####.#.#
#..#...#
########
```

- Output: `3`
- Why: there is a room of two squares at the top left, one of two squares at the bottom left, and one large room on the right that goes around a pillar.

**Example 2** (an extra example)

- Input:

```text
3 5
...#.
##.#.
...#.
```

- Output: `2`
- Why: the left room makes a turn: right, down, and back to the left. The three squares on the right are the second room.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 1000.
- The map consists only of `.` and `#`.
- Time limit: 1 second. Memory limit: 512 MB.

The statement does not promise a wall around the building. In Example 2 the floor touches the edge of the map.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Small maps are easy. Think about the largest map too, before you trust your program. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Count the rooms in both examples by hand. Notice how you avoid counting a room twice.
3. Write a complete program that reads the map and prints the number.
4. Test it with a map of 1000 × 1000 floor squares without any wall. The answer is 1.

> [!HINT] Hint 1: a small nudge
> You read the map from the top left and meet a floor square. How do you know whether its room was counted before? What would you have to do to the map at the first visit, so that this question is easy?

> [!HINT] Hint 2: the kind of tool you need
> When you find a new room, visit all of it at once and mark every square. Then every unmarked floor square you meet later belongs to a room that is still uncounted.

> [!HINT] Hint 3: almost the whole plan
> The visit needs a list of squares that were found but not yet looked at. Take one out, look at its four neighbours, mark the new ones and put them into the list. A method that calls itself does this too, but one room can have a million squares. Think about where Java stores a million unfinished calls.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 3 and 2 for the examples
- [ ] It handles floor at the edge of the map
- [ ] It survives a map of 1000 × 1000 floor squares
- [ ] I can say how often each square is looked at

## 3. Interview script: understand the problem (≈2 min)

**Me:** I count connected areas of floor. Do rooms connect diagonally, if two floor squares touch at a corner?

**Interviewer:** No. You walk left, right, up and down.

**Me:** Is there always a wall around the building, as in the example?

**Interviewer:** Don't rely on it.

**Me:** Then I have to check the edge of the map at each step. How large is the map?

**Interviewer:** Up to 1000 by 1000. One second.

**Me:** That's a million squares. So I can afford a few steps per square, but not a search over the whole map for every square. And one room could have all million squares.

**Interviewer:** Why does that matter?

**Me:** If I walk through the room with a method that calls itself, there might be a million calls inside each other. I'd expect that to be too deep for the stack. I'll keep that in mind. Let me count a small map first.

> `...#.`
>
> `##.#.`
>
> `...#.`

**Me:** The first square is floor: room 1. I follow it: right, right, down, down, left, left. Seven squares. If I mark them, then reading on, the next unmarked floor is at the top right: room 2, three squares. After that everything is marked. Two rooms.

**Interviewer:** And without the marks?

**Me:** The square at the bottom left would look like a new room. The connection to the first room is not visible from there.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 1000 | Up to 10^6 squares. The work per square must be constant. |
| Four directions | Each square has at most four neighbours. The whole map has fewer than 2 · 10^6 pairs of neighbours. |
| Time limit 1 s | Reading must be fast as well: whole lines with `BufferedReader`, not single tokens with `Scanner`. |
| Memory limit 512 MB | A few numbers per square are fine: 10^6 ints are 4 MB. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Corners do not connect | Four steps, not eight. |
| Floor may touch the edge | Every step needs a bounds check. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The program may change its own copy of the map | It read the map itself, so nobody else needs it. Turning visited floor into wall saves an array of marks. |
| No blank lines between the rows | The input format shows none. |

### Edge cases I will keep in mind

- One square: `.` gives 1, `#` gives 0.
- A map that is only wall: 0.
- One row such as `.#.#.`: 3 rooms.
- Two floor squares that touch only at a corner: 2 rooms.
- No wall at all, 1000 × 1000: one room with a million squares.
- Many more rows than columns, or the reverse.

## 4. Think out loud: from first idea to best solution

> "One way without any walking: give every floor square its own number, and let neighbours agree on the smaller one until nothing changes. That is right, but winding rooms need many rounds. Walking through each room once is much better. I write the walk as a recursion first, because it's the shortest version, and I check how deep it gets. Then I replace the recursion by my own queue."

### Approach 1: Let neighbours agree on a number (too slow)

#### What I say out loud

> "Every floor square gets its own number. Then I go over the map again and again. Each square takes the smallest number among itself and its neighbours. When a whole round changes nothing, all squares of a room have the same number. The number of different numbers is the number of rooms."

#### Intuition

A square cannot see its room, but it can see its neighbours. If the smallest number is passed on from neighbour to neighbour, it reaches the whole room in the end.

This is what happens on the small map. The number of a square is row · 5 + column.

```text
numbers at the start     after round 1

  0  1  2  #  4            0  0  0  #  4
  #  #  7  #  9            #  #  0  #  4
 10 11 12  # 14           10 10  0  #  4

after round 2            after round 3

  0  0  0  #  4            0  0  0  #  4
  #  #  0  #  4            #  #  0  #  4
 10  0  0  #  4            0  0  0  #  4
```

In round 1 the 0 runs to the right and down, because the round itself moves in these directions. In the bottom row it has to go to the left, against the direction of reading. There it advances by one square per round.

#### Algorithm

1. Give the square (r, c) the number r · m + c. A wall gets −1.
2. Go over all squares row by row. Set each floor square to the smallest number among itself and its floor neighbours.
3. Repeat step 2 until a round changes nothing.
4. Count the squares that still have their own number. There is one per room: its smallest square.

#### Why it is correct

- Numbers only move between neighbours, so a number never leaves its room.
- When a round changes nothing, no two neighbours have different numbers: the larger one would have been replaced. So all squares of a room have the same number.
- That number is the smallest one of the room. It can never disappear, because the square that owns it has nothing smaller to take. So exactly one square per room keeps its own number.

#### Dry run

The small map from Example 2.

| Round | Changes | Squares with their own number |
|---|---|---|
| 1 | the 0 reaches the end of the first row and goes down to (2, 2); (2, 1) takes the 10 from its left; the 4 goes down the right column | 0, 4, 10 |
| 2 | (2, 1) takes the 0 | 0, 4, 10 |
| 3 | (2, 0) takes the 0 | 0, 4 |
| 4 | nothing: stop | 0, 4 |

Two squares keep their own number, so there are 2 rooms.

#### Java code

```java title="Approach 1: let neighbours agree on a number (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int m = Integer.parseInt(first.nextToken());
        int[] label = new int[n * m];            // the square (r, c) has the number r * m + c
        for (int r = 0; r < n; r++) {
            String row = in.readLine();
            for (int c = 0; c < m; c++) {
                label[r * m + c] = row.charAt(c) == '.' ? r * m + c : -1;   // -1: wall
            }
        }
        boolean changed = true;
        while (changed) {                        // one sweep over the whole map
            changed = false;
            for (int r = 0; r < n; r++) {
                for (int c = 0; c < m; c++) {
                    int i = r * m + c;
                    if (label[i] == -1) {
                        continue;
                    }
                    int best = label[i];
                    if (r > 0) best = smaller(best, label[i - m]);
                    if (r < n - 1) best = smaller(best, label[i + m]);
                    if (c > 0) best = smaller(best, label[i - 1]);
                    if (c < m - 1) best = smaller(best, label[i + 1]);
                    if (best < label[i]) {
                        label[i] = best;
                        changed = true;
                    }
                }
            }
        }
        int rooms = 0;
        for (int i = 0; i < label.length; i++) {
            if (label[i] == i) {
                rooms++;                         // the smallest square of a room keeps its own number
            }
        }
        System.out.println(rooms);
    }

    /** The smaller label. A wall (-1) never wins. */
    static int smaller(int best, int other) {
        return other == -1 ? best : Math.min(best, other);
    }
}
```

#### Time complexity

**O((n · m)²)** in the worst case. A round costs n · m, and a number may need as many rounds as the room has squares.

A long corridor that winds through the map comes close. I built such maps and counted the rounds:

| Map | Rounds |
|---|---|
| 21 × 21 | 102 |
| 41 × 41 | 402 |
| 81 × 81 | 1602 |

Twice the side length means four times the rounds. The three values fit (n − 1)² / 4 + 2. If that goes on, a map with 997 rows needs about 248,000 rounds with a million squares each. That is 2.5 · 10^11 steps, far too many for one second.

#### Space complexity

**O(n · m)** for the numbers.

#### The bridge to the next approach

> "Each round looks at the whole map, although only a few squares change. In a corridor it's one square per round. The number should not wait for the next round. When a square is reached, I want to go on from there directly to its neighbours. So I don't sweep over the map, I walk through the room. And if I visit a whole room at the first contact, I don't need numbers at all: I count one, and mark everything."

### Approach 2: Walk through each room with recursion (only for small maps)

This one is fast. But it makes one nested call per square on open maps, and for the largest maps that is too deep for Java's normal call stack.

#### What I say out loud

> "I read the map from the top left. When I find floor, that's a new room, and I count it. Then I fill the room: turn the square into wall, and do the same for its four neighbours. When the filling is done, the room is gone from the map, so I can't count it again."

#### Intuition

Filling a room like this is called a **flood fill**. The order is a **depth-first search**, or DFS: go on from the newest square, and come back only when there is no way forward. (See [[a8-connected-components|Connected Components]].)

The numbers show the order in which the squares are filled. The steps are tried in the order up, down, left, right.

```text
order on the small map          order on open floor, 3 x 3

  1  2  3  #  8                   1  6  7
  #  #  4  #  9                   2  5  8
  7  6  5  # 10                   3  4  9
```

Look at the open floor on the right. The walk goes down, moves one to the right, goes up, moves one to the right, and goes down again. It never has to turn back. So when it reaches square 9, all nine calls are still open. On open floor the depth is the number of squares.

#### Algorithm

1. Read the map. Go through all squares.
2. If a square is floor, add 1 to the number of rooms and call `fill` for it.
3. `fill(r, c)`: return if the square is outside or not floor. Otherwise turn it into wall and call `fill` for up, down, left, right.

#### Why it is correct

- **`fill` stays in the room:** it only steps from floor to neighbouring floor.
- **`fill` reaches the whole room:** suppose a square of the room is left over. On a walk from the start to it, take the first square that was not filled. The square before it was filled, and then `fill` was called for all its neighbours. That is a contradiction.
- **Each room is counted once:** at its first square in reading order. Afterwards it is wall.

#### Dry run

The small map.

| Reading reaches | What happens | Filled squares in order | Rooms |
|---|---|---|---|
| (0, 0) | floor: new room | (0, 0), (0, 1), (0, 2), (1, 2), (2, 2), (2, 1), (2, 0) | 1 |
| (0, 1), (0, 2) | wall now | | 1 |
| (0, 4) | floor: new room | (0, 4), (1, 4), (2, 4) | 2 |
| all others | wall | | 2 |

At (2, 0), seven calls are open, one for each square of the room.

#### Java code

```java title="Approach 2: walk through each room with recursion (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, m;
    static char[][] map;                         // visited floor is turned into wall

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        n = Integer.parseInt(first.nextToken());
        m = Integer.parseInt(first.nextToken());
        map = new char[n][];
        for (int r = 0; r < n; r++) {
            map[r] = in.readLine().toCharArray();
        }
        int rooms = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (map[r][c] == '.') {
                    rooms++;                     // floor that no earlier walk has reached
                    fill(r, c);
                }
            }
        }
        System.out.println(rooms);
    }

    /** Turns all floor that can be reached from (r, c) into wall. */
    static void fill(int r, int c) {
        if (r < 0 || r == n || c < 0 || c == m || map[r][c] != '.') {
            return;
        }
        map[r][c] = '#';
        fill(r - 1, c);
        fill(r + 1, c);
        fill(r, c - 1);
        fill(r, c + 1);
    }
}
```

#### Time complexity

**O(n · m)**. A square is filled at most once, and each filled square makes four calls. So there are at most 4 · 10^6 calls from `fill` and at most one per room from the main loop.

#### Space complexity

**O(n · m)** for the call stack in the worst case, and this is the problem. On open floor, the depth equals the number of squares: 10^6 nested calls for the largest map.

I tried square maps without walls, with OpenJDK 17 and default settings on my laptop. 150 × 150 worked. 200 × 200 and everything larger ended with a `StackOverflowError`. The exact limit depends on the machine, on the Java version and on the settings. But a million nested calls are far beyond it.

#### The bridge to the next approach

> "The time is right, only the place where the waiting squares are stored is wrong. The call stack is small. An array is not: a million ints are 4 MB. So I keep my own list of squares that still have to be looked at, and a loop takes them out one by one. To make an entry small, I store a square as one number, row times m plus column."

### Approach 3: Walk with a queue in an array (recommended)

#### What I say out loud

> "The same count and the same marking. But the walk is a loop. I have an int array as a queue. A new square is marked and written at the end. The loop reads from the front and looks at the four neighbours. No recursion, so the depth doesn't matter."

#### Intuition

This is a **breadth-first search**, or BFS: first the start, then its neighbours, then their neighbours. (See [[a8-bfs|Breadth-First Search]].) For counting, the order has no influence. What matters is that the waiting squares are in an array.

Each square enters the queue at most once in the whole program, not only once per room. So one array with n · m places is enough for all rooms together. Two positions tell what is still waiting: `head` is the next square to take, `tail` the next free place.

```text
the queue after the program has finished the small map

place    0   1   2   3   4   5   6 |  7   8   9 | 10 ... 14
square   0   1   2   7  12  11  10 |  4   9  14 |  unused
         ---------- room 1 ------- | -- room 2 -|
                                                ^
                                          head = tail = 10
```

When `head` catches up with `tail`, nothing is waiting, and the room is finished. The next room continues behind it.

From a number back to the square: the row is `square / m`, the column is `square % m`. Both use m, the number of columns.

#### Algorithm

1. Read the map. Create the queue with n · m places.
2. For each floor square in reading order: add 1 to the rooms, turn the square into wall, and put it into the queue.
3. While `head < tail`: take a square. For each neighbour that is inside the map and floor, turn it into wall **now** and put it into the queue.
4. Print the number of rooms.

#### Why it is correct

**Invariant:** every square that ever entered the queue is marked, and every marked square entered the queue exactly once.

- **The whole room is visited:** when a square is taken out, all its floor neighbours enter. So, as in Approach 2, no square of the room can be left over.
- **Nothing else is visited:** only floor neighbours enter.
- **The array is large enough:** a square is marked when it enters, and a marked square is not floor any more. So it cannot enter twice, and there are at most n · m entries.
- **Each room is counted once,** at its first square.

**The 20-second version to say to the interviewer:**

> "I scan the map. Unmarked floor means a new room. I count it and visit the whole room with a queue, marking each square when it enters. So every square enters once and has four neighbours, which is O(n · m). The queue is an int array, so a room with a million squares is no problem."

#### Dry run

The small map. Squares are shown as numbers, r · 5 + c.

| Room | Taken out | Enters | Waiting afterwards |
|---|---|---|---|
| 1, start 0 | 0 = (0, 0) | 1 | 1 |
| | 1 = (0, 1) | 2 | 2 |
| | 2 = (0, 2) | 7 | 7 |
| | 7 = (1, 2) | 12 | 12 |
| | 12 = (2, 2) | 11 | 11 |
| | 11 = (2, 1) | 10 | 10 |
| | 10 = (2, 0) | none | empty: room 1 is finished |
| 2, start 4 | 4 = (0, 4) | 9 | 9 |
| | 9 = (1, 4) | 14 | 14 |
| | 14 = (2, 4) | none | empty: room 2 is finished |

In a corridor only one square is waiting at a time. The large room of Example 1 shows more: its walk splits in two at (1, 4) and goes around the pillar on both sides.

```text
order of leaving the queue      what is waiting

    #  1  3  5  #               after 1:  (2,4) (1,5)
    #  2  #  7  #               after 2:  (1,5) (3,4)
    #  4  6  8  #               after 4:  (1,6) (3,5)
                                after 7:  (3,6)
```

Both arms move forward in turns and meet at the bottom right. The square 8 is entered from one side only, because it was marked at once.

#### Java code

```java title="Approach 3: walk with a queue in an array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int[] DR = {-1, 1, 0, 0};       // up, down, left, right
    static final int[] DC = {0, 0, -1, 1};

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int m = Integer.parseInt(first.nextToken());
        char[][] map = new char[n][];
        for (int r = 0; r < n; r++) {
            map[r] = in.readLine().toCharArray();
        }
        int[] queue = new int[n * m];            // squares as r * m + c; each one enters at most once
        int head = 0, tail = 0;                  // waiting squares: queue[head .. tail - 1]
        int rooms = 0;
        for (int startRow = 0; startRow < n; startRow++) {
            for (int startCol = 0; startCol < m; startCol++) {
                if (map[startRow][startCol] != '.') {
                    continue;
                }
                rooms++;                         // floor that no earlier search has reached
                map[startRow][startCol] = '#';
                queue[tail++] = startRow * m + startCol;
                while (head < tail) {
                    int square = queue[head++];
                    int r = square / m, c = square % m;
                    for (int d = 0; d < 4; d++) {
                        int nr = r + DR[d], nc = c + DC[d];
                        if (nr < 0 || nr == n || nc < 0 || nc == m || map[nr][nc] != '.') {
                            continue;
                        }
                        map[nr][nc] = '#';       // mark it now, so that it enters only once
                        queue[tail++] = nr * m + nc;
                    }
                }
            }
        }
        System.out.println(rooms);
    }
}
```

#### Time complexity

**O(n · m)**. The scan looks at each square once. Each floor square leaves the queue once and checks four neighbours. For the largest map that is about 5 · 10^6 checks. By the rough guide of 10^8 simple operations per second, that is a small part of the time limit. Reading a million characters costs a similar amount.

#### Space complexity

**O(n · m)**: 2 MB for the characters of the map and 4 MB for the queue at the maximum size. That is far below 512 MB.

## 5. Comparison table

n = rows, m = columns. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Let neighbours agree on a number | O((n · m)²) | O((n · m)²) | O(n · m) |
| 2. Walk with recursion | O(n · m) | O(n · m) | O(n · m) on the call stack |
| 3. Walk with a queue in an array | O(n · m) | O(n · m) | O(n · m) in an array |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Let neighbours agree on a number | No search, only loops | Winding rooms need a huge number of rounds | Only as a first thought |
| 2. Walk with recursion | Shortest code | Stack overflow on open maps | Small maps only |
| 3. Walk with a queue in an array | Linear and safe for any shape | A few more lines; numbers instead of pairs | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is linear and does not depend on the size of the call stack.

**Is it optimal?** Yes. In the worst case, a program must look at essentially every square, because one square can split a room or join two.

**Can the recursion be saved?** You can start it in a new `Thread` and ask for a larger stack in the constructor. Java's documentation says that this size is only a suggestion and may be ignored on some platforms. It is a known way out in contests. In an interview, the queue is the better answer, because it removes the cause.

**A stack instead of a queue** works as well: read from the end of the array instead of the front. The rooms are the same, only the order inside a room changes.

**When to stop:** after Approach 3 and a test with open floor. Do not replace the array by something cleverer. 4 MB are not a problem here.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n and m from the first line, then n lines. I turn each line into a char array, because I'm going to write into it."

> "The queue is one int array with n times m places. `head` and `tail` start at 0 and only go up."

> "Two loops over the map. If the square isn't floor, continue. Otherwise it's a new room: count, mark, put in."

> "The inner loop runs while `head` is less than `tail`. I compute the row with `/ m` and the column with `% m`. Both with the number of columns."

> "For each of the four steps, I check the bounds first and the character second. If the neighbour is floor, I mark it immediately and put it in. If I waited with the mark until it's taken out, it could enter twice, and then the array would be too small."

### Testing out loud

**Normal case:** Example 2. Room 1 starts at (0, 0) and takes the squares 0, 1, 2, 7, 12, 11, 10. Room 2 starts at (0, 4) and takes 4, 9, 14. It prints 2. Correct.

**Example 1:** rooms start at (1, 1), (1, 4) and (3, 1). It prints 3. Correct.

**One square:** `.` is a new room. It is taken out, all four neighbours are outside. Prints 1. For `#` the scan finds nothing. Prints 0. Correct.

**Only wall:** the inner part never starts. Prints 0. Correct.

**One row `.#.#.`:** rooms at columns 0, 2 and 4. The neighbours are wall or outside. Prints 3. Correct.

**Corner contact:** `.#` over `#.`. (0, 0) has no floor neighbours. (1, 1) is a second room. Prints 2. Correct.

**No walls:** 3 × 3 floor. The scan starts one room at (0, 0). All nine squares enter once, `tail` ends at 9, the length of the array. Prints 1. I also ran 1000 × 1000: it prints 1, and at most 1000 squares were waiting at the same time. Correct.

**Rows and columns differ:** with 3 rows and 5 columns, the square 7 is 7 / 5 = 1 and 7 % 5 = 2, so (1, 2). Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Four directions, no wall around the map, size |
| Example by hand | 2 min | Two rooms, one with a turn |
| First idea | 3 min | Numbers or recursion, with the problem of each |
| Improve | 3 min | Own queue, squares as single numbers |
| Code | 8 min | Reading, scan, inner loop |
| Trace | 5 min | The turn, one square, open floor |
| Challenges and follow-ups | the rest, about 20 min | Stack depth, moment of marking, less memory |

**Where the time should go:** into the inner loop. The scan is routine. The three details that can break it are the bounds check, the moment of marking, and `/ m` versus `% m`.

**If you get stuck:**

1. Write the recursive version. It is 10 lines, and it proves that you have the idea. Then say what happens on open floor.
2. If the numbers for the squares confuse you, use two arrays, one for rows and one for columns.
3. If the count is too high, print where each room starts. A start in the middle of a room means that a square was not marked.

## 9. Interviewer challenges

### About the approach

#### The recursive version is so much shorter. Why not use it?

**What they are testing:** whether you connect the limits of the problem with the limits of the machine.

**How to reason:** find the input with the deepest recursion. Count the open calls there.

**What I say:** "On open floor, the walk goes down one column and up the next. It never has to go back, so every square adds one open call. With 1000 by 1000 squares that's a million nested calls. On my laptop, the recursive version failed between 150 by 150 and 200 by 200 squares. With a queue in an array, I need 4 MB and no luck."

**Nuance:** the failing size is not a property of the algorithm. It depends on the size of the stack, on the number of local variables, and on what the compiler does. That is why you should not tune a program to be slightly below the limit.

#### Why do you mark a square when it enters the queue and not when it leaves?

**What they are testing:** the most common bug in this kind of search.

**How to reason:** take a 2 × 2 block. Two squares are waiting, and both are neighbours of the fourth.

**What I say:** "Between entering and leaving, other squares look at it too. If it isn't marked, each of them puts it in again. The copies then add copies of their own neighbours. The number of rooms would still be right, but my queue array has one place per square. With 3 by 3 floor squares, the late version already stops with 'Index 9 out of bounds for length 9'."

**Nuance:** with a queue that can grow, the bug is worse, because it does not crash. On a 10 × 10 area of floor, I counted 184,755 entries instead of 100. The program looks as if it hangs.

### About the code

#### Can you do it without storing the whole map?

**What they are testing:** whether you see what information is really needed.

**How to reason:** the map arrives row by row. What does a new row need to know about everything above it?

**What I say:** "It needs only the previous row, and for each floor square there, which room it belongs to. A square joins the room of its upper and its left neighbour. If these are two different rooms so far, they turn out to be one, and I count one less. Merging groups is what union-find does. With labels that are cleaned up after each row, O(m) memory is enough."

**Nuance:** this is more difficult to write without errors. With 512 MB allowed there is no reason to do it here. The page [[nc-number-of-islands|Number of Islands]] shows a union-find version that keeps the whole grid.

#### What if the corners connected?

**What they are testing:** whether the design is easy to change.

**How to reason:** which part of the code knows the directions?

**What I say:** "Only the two arrays with the steps. I'd add the four diagonal steps, and the loop runs to 8. Everything else stays the same, also the complexity."

**Nuance:** the answer can change a lot. The map `.#` over `#.` has two rooms with four directions and one room with eight.

## 10. Follow-up questions the interviewer might ask

**"What is the size of the largest room?"**
The queue already knows. When a room starts, remember `head`. When it is finished, the difference between the new `head` and the old one is the number of squares. Keep the maximum. O(n · m) time, no extra memory. [[nc-max-area-of-island|Max Area of Island]] is this question.

**"Print a map in which every room has its own letter or number."**
Do not turn visited floor into wall. Write the number of the room into an `int` array instead, and use 0 for "not visited". O(n · m) time and space.

**"How many walls must I break to connect all rooms?"**
If walls between any two rooms could be opened directly, it would be rooms − 1, as in [[cses-building-roads|Building Roads]]. On a map, the walls have a thickness, so the answer depends on the geometry. For two rooms, it is a shortest path where wall squares cost 1 and floor costs 0. That is a BFS with a double-ended queue (0-1 BFS) in O(n · m).

**"How far is it from square A to square B?"**
Now the order matters. BFS visits squares by their distance from the start. So store the distance with each square when it enters. O(n · m). [[cses-labyrinth|Labyrinth]] asks for this and for the path. With a stack instead of a queue, the distances would be wrong.

**"Walls are removed one at a time. Tell me the number of rooms after each removal."**
A new floor square is a new room at first. Then it is merged with each of its floor neighbours that belongs to another room. Union-find does this in almost constant time per step, averaged over all steps, after O(n · m) preparation. Starting the search again each time would cost O(n · m) per removal.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Doing one round of numbers and stopping.** On Example 2, a single round leaves three squares with their own number, so the answer is 3 instead of 2.
- **Counting floor squares without a floor neighbour above or to the left.** In a room with a turn, two squares may look like a start. In Example 2, (0, 0) and (2, 0) both do.
- **Trusting the example's wall around the building.** Without bounds checks, floor at the edge leads to a read outside the map.
- **Testing only small maps.** The recursion passes all of them.

### Implementation mistakes

> [!MISTAKE] Dividing by the number of rows
> The number of a square is `r * m + c` with m columns. So the way back is `/ m` and `% m`. With `/ n` and `% n`, Example 2 stops with an `ArrayIndexOutOfBoundsException`. On square maps the bug is invisible, because n = m.

- **Marking when a square leaves the queue.** See section 9.
- **Checking the character before the bounds.** `map[nr][nc]` must come last in the condition.
- **Creating a new n · m array for every room.** A chessboard pattern of 1000 × 1000 has 500,000 rooms. Creating an array of a million ints for each of them is hopeless. One array for all rooms is enough.
- **Reading the map with `Scanner`.** It is slow for large inputs. `readLine` returns a whole row at once.

## 12. Pattern recognition

**The pattern:** count connected areas in a grid. Scan all cells; at each unmarked cell, count one and mark the whole area. This is flood fill with an outer loop.

**Signals in the problem statement:**

- A map made of characters, and a rule for which steps are allowed.
- "How many rooms / islands / regions / groups?"
- The question is whether cells are connected, not how far apart they are.
- Large sizes, such as 1000 × 1000, warn you about deep recursion.

**Related problems in this list:**

- [[nc-number-of-islands|Number of Islands]]: the same question as a method on a smaller grid. That page compares marking in the grid, a separate array, and union-find.
- [[nc-max-area-of-island|Max Area of Island]]: measure each area instead of counting them.
- [[cses-labyrinth|Labyrinth]]: the same map, but now the shortest way is asked.
- [[cses-monsters|Monsters]]: the same map with many starting points at once.
- [[cses-building-roads|Building Roads]]: the same count on a graph that is given as a list of edges.

**Takeaway:** mark the whole area at the first contact, and keep the waiting cells in your own array when the area can be large.

## 13. 60-second revision card

**Key insight:** unmarked floor in reading order means a new room. Visit and mark all of it before you read on.

**Invariant:** a square is marked exactly when it has entered the queue, so it enters at most once.

**Complexity:** O(n · m) time and space.

**Code skeleton:**

```java title="Counting Rooms, compact"
import java.io.*;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        char[][] map = new char[n][];
        for (int r = 0; r < n; r++) map[r] = in.readLine().toCharArray();
        int[] queue = new int[n * m];
        int[] dr = {-1, 1, 0, 0}, dc = {0, 0, -1, 1};
        int head = 0, tail = 0, rooms = 0;
        for (int s = 0; s < n * m; s++) {
            if (map[s / m][s % m] != '.') continue;
            rooms++;                                     // new room: mark and visit all of it
            map[s / m][s % m] = '#';
            queue[tail++] = s;
            while (head < tail) {
                int r = queue[head] / m, c = queue[head++] % m;
                for (int d = 0; d < 4; d++) {
                    int nr = r + dr[d], nc = c + dc[d];
                    if (nr < 0 || nr == n || nc < 0 || nc == m || map[nr][nc] != '.') continue;
                    map[nr][nc] = '#';                   // mark on entry
                    queue[tail++] = nr * m + nc;
                }
            }
        }
        System.out.println(rooms);
    }
}
```

**Main traps:**

- Mark when a square enters, not when it leaves.
- `/ m` and `% m`, with m = number of columns.
- Floor can touch the edge of the map.
- No recursion for a million squares.

**What to say in one breath:** "I scan the map, and each unmarked floor square starts a new room. I visit the whole room with a queue in an int array and turn its squares into wall as they enter. Every square enters once, so it's linear, and nothing depends on the call stack."
