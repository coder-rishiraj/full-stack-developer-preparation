---
problemId: cses-robot-path
title: Robot Path
source: cses
sourceUrl: https://cses.fi/problemset/task/1742
difficulty: hard
patterns: [geometry, sweep-line, binary-search, fenwick-tree]
relatedLessons: [a3-binary-search-on-answer, a12-fenwick, a2-intervals, a12-segment-trees, c1-treemap, a1-time-complexity]
companies: []
timeToSolve: 55
---

## 1. Problem restatement

A robot starts at the point (0, 0) and gets n commands. Each command is a direction (U, D, L or R) and a distance. The robot moves straight on for this distance. It stops as soon as it comes to a point where it has been before. Otherwise it stops after the last command. Print the total distance that it has moved.

**Example 1** (the CSES example)

- Input: `5`, then `U 2`, `R 3`, `D 1`, `L 5`, `U 2`
- Output: `9`
- Why: after 2 + 3 + 1 = 6 units, the robot is at (3, 1) and goes left. After 3 more units it is at (0, 1). It was there during the first command, so it stops. The rest of `L 5` and the last command don't happen.

**Example 2** (an extra example)

```text
  3   .   .   +-------+   .   .        commands: R 1, R 3, U 3,
  2   .   .   |   .   |   .   .                  L 2, D 5, R 4
  1   .   .   |   .   |   .   .
  0   S-------X-------+   .   .        S = start (0,0)
 -1   .   .   :   .   .   .   .        X = the robot stops at (2,0)
 -2   .   .   :........   .   .
  y   0   1   2   3   4   5   6  x
```

- Input: `6`, then `R 1`, `R 3`, `U 3`, `L 2`, `D 5`, `R 4`
- Output: `12`
- Why: 1 + 3 + 3 + 2 = 9 units, and then 3 of the 5 units down to the point X. The dotted part is never reached.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 1 ≤ x ≤ 10^6 for each distance x.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rule fits into one sentence. The difficulty is to find the first meeting among 100,000 commands, and to get the special cases right.

**How to practise**

1. Set a timer for 55 minutes and talk out loud.
2. Solve it for short distances by walking step by step.
3. What happens if the robot goes up 5 and then down 5? Decide before you write code.
4. Draw a path that comes back exactly to the start, and one that touches an old corner with its last point.
5. Test with both examples and with two commands in the same direction.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Finding the first meeting directly is hard. An easier question is: do the first k commands contain a meeting at all? If they do, then the first k + 1 commands do as well. What does this allow you to do with k?

> [!HINT] Hint 2: the kind of tool you need
> For a fixed k you have a set of horizontal and vertical lines and ask whether two of them touch. A line that moves from left to right can count these pairs, with a tree that knows the open heights. But neighbours on the path always touch at their corner. How many such pairs are there?

> [!HINT] Hint 3: almost the whole plan
> Join commands in the same direction. If a command turns back, cut the path there. Now horizontal and vertical pieces alternate. Add the start as a piece of length 0. Among the pieces 0 to k, exactly k pairs are neighbours. So count the touching pairs of horizontal and vertical pieces with a sweep and a Fenwick tree: more than k means a meeting. Find the smallest such k by binary search. Then compare piece k with all pieces before it, and take the nearest touching point.

**Check yourself before revealing the walkthrough**

- [ ] `U 5`, `D 5` gives 5, and `U 5`, `U 5` gives 10
- [ ] `R 3`, `U 1`, `L 4`, `D 1`, `R 5` gives 10: the robot runs into its start
- [ ] A piece that touches the path with its very last point stops there
- [ ] I know how large the coordinates and the answer can get
- [ ] I can say why a larger k never makes a meeting disappear

## 3. Interview script: understand the problem (≈5 min)

**Me:** The robot stops at the first point that it visited before. Does that mean only at corners, or anywhere on its path?

**Interviewer:** Anywhere on the path.

**Me:** Then what about a command that turns back, like up 5 and down 5? Directly after the turn, the robot is on points that it has visited.

**Interviewer:** What would you say is the distance?

**Me:** It moves on a continuous line, not in jumps. After any tiny move down it's on an old point. So it stops at the moment of turning, and the distance is 5. If I walked in steps of 1, I'd say 6 and be wrong.

**Interviewer:** Right, it's 5.

**Me:** And up 5, then up 5 again?

**Interviewer:** That's one straight move. The distance is 10.

**Me:** Is the start a visited point?

**Interviewer:** Yes.

**Me:** Let me draw a path that returns to the start, because I think that's a special place:

```text
  1   +---------------+        R 3, U 1, L 4, D 1, R 5
  0   +---S-----------+
  y  -1   0   1   2   3  x     the last move goes right from (-1,0)
                               and meets the start S after 1 unit
```

**Me:** The distance is 3 + 1 + 4 + 1 + 1 = 10. Every other end of a line is a corner, where two lines meet. The start has only one line. I'll keep that in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | About 5 · 10^9 pairs of commands. Comparing all pairs is too slow. |
| x ≤ 10^6 | The path can be 10^11 long. Walking step by step is impossible, and coordinates and the answer need `long`. |
| x ≥ 1 | Every command moves the robot. No line has the length 0. |
| Only four directions | All lines are horizontal or vertical. |
| Time limit 1 s | A few passes with logarithmic steps are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any point of the path counts, not only corners | I need crossings of whole lines. Touching also counts. |
| Turning back stops the robot at once | The path can be cut there. Nothing after it matters. |
| Two commands in the same direction are one move | I join them. Then the directions alternate between horizontal and vertical. |
| The start counts as visited | It needs care, because it isn't a corner between two lines. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The robot stops as soon as it touches the path, also with the last point of a command | "Immediately when it returns to a visited point" includes this case. The distance is the same, but the next commands don't happen. |

### Edge cases I will keep in mind

- One command.
- Turning back directly, also after two commands in the same direction.
- Commands that are all in the same direction.
- Touching the path with the last point of a command.
- Running into the start along the first line.
- Running into the end of an old line, at a corner.
- A path that never meets itself.
- Coordinates beyond the range of `int`.

## 4. Think out loud: from first idea to best solution

> "Walking step by step is hopeless for long distances. Comparing lines doesn't depend on the distance, but there are 5 billion pairs. What I look for is the first piece that touches an earlier one. If I can answer 'is there a meeting among the first k pieces' in one fast pass, then a binary search over k finds it. And that question is a sweep over horizontal and vertical lines."

### Approach 1: Walk step by step (only for small distances)

#### What I say out loud

> "I simulate the robot. I keep all visited points in a hash set. After each step of 1, I check whether the new point is already in the set. Turning back is a special case: the robot stops before it makes a step."

#### Intuition

All corners have whole coordinates. So if a horizontal and a vertical line meet, they meet at a point with whole coordinates. And if the robot runs into a line in its own direction, it first meets the end of that line, which is a corner or the start. So steps of 1 don't jump over the first meeting.

There is one exception. After turning back, the first old point is not 1 unit away. It's directly there. So I handle it separately.

#### Algorithm

1. Put (0, 0) into the set.
2. For each command: if it's opposite to the one before, return the distance so far.
3. Otherwise make the steps. After each one, add the point to the set. If it was already there, return the distance.
4. If all commands are done, return the distance.

#### Why it is correct

As long as the robot hasn't stopped, the set contains exactly the whole-number points of its path. By the argument above, the first meeting is at such a point, except for a turn back. Both cases are checked in the order in which the robot reaches them.

#### Dry run

Example 2. One row per command; the program makes one step per unit.

| Command | Points | Distance after | What happens |
|---|---|---|---|
| R 1 | (1,0) | 1 | new |
| R 3 | (2,0), (3,0), (4,0) | 4 | all new |
| U 3 | (4,1), (4,2), (4,3) | 7 | all new |
| L 2 | (3,3), (2,3) | 9 | all new |
| D 5 | (2,2), (2,1), (2,0) | 12 | (2,0) is in the set: stop |

#### Java code

```java title="Approach 1: walk step by step (only for small distances)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        char[] direction = new char[n];
        int[] length = new int[n];
        for (int i = 0; i < n; i++) {
            String line = in.readLine().trim();
            direction[i] = line.charAt(0);
            length[i] = Integer.parseInt(line.substring(1).trim());
        }
        System.out.println(stepByStep(direction, length));
    }

    static long stepByStep(char[] direction, int[] length) {
        Set<Long> visited = new HashSet<>();
        long x = 0, y = 0, moved = 0;
        visited.add(key(x, y));
        for (int i = 0; i < length.length; i++) {
            char d = direction[i];
            if (i > 0 && opposite(d, direction[i - 1])) return moved;   // turns back on its own path
            for (int step = 0; step < length[i]; step++) {
                x += d == 'R' ? 1 : d == 'L' ? -1 : 0;
                y += d == 'U' ? 1 : d == 'D' ? -1 : 0;
                moved++;
                if (!visited.add(key(x, y))) return moved;              // this point is not new
            }
        }
        return moved;
    }

    static long key(long x, long y) {
        return x * 4_000_000_007L + y;
    }

    static boolean opposite(char a, char b) {
        return a == 'U' && b == 'D' || a == 'D' && b == 'U' || a == 'L' && b == 'R' || a == 'R' && b == 'L';
    }
}
```

`Set.add` returns `false` if the element was already in the set. So one call does the test and the insertion.

#### Time complexity

**O(S) expected**, where S is the length of the path, assuming that the hash codes spread well. S can be 10^5 · 10^6 = 10^11. By the rough rule of 10^8 simple steps per second, that's a quarter of an hour, and a hash set is slower than a simple step.

#### Space complexity

**O(S)** for the points. 10^11 points don't fit into any normal memory.

#### The bridge to the next approach

> "The work depends on the distances. But a command is one straight line, described by two corners. Whether two lines meet takes a few comparisons, no matter how long they are. So I compare lines, not points."

### Approach 2: Compare each piece with all earlier pieces (too slow)

#### What I say out loud

> "First I clean up the path. Commands in the same direction become one piece. At a turn back I cut the path. Then I take the pieces in order and compare each one with all earlier ones, except its neighbour. If it touches some of them, the robot stops at the nearest touching point."

#### Intuition

After the cleaning, horizontal and vertical pieces alternate. The path of Example 2 has 5 pieces, numbered from 1, with the corners 0 to 5 between them:

```text
piece       1            2            3            4             5
from     (0,0)        (4,0)        (4,3)        (2,3)         (2,-2)
to       (4,0)        (4,3)        (2,3)        (2,-2)        (6,-2)
         R 1 + R 3    U 3          L 2          D 5           R 4
```

Piece 4 has to be compared with the pieces 1 and 2. Its neighbour, piece 3, is left out: they share the corner (2, 3), and that's no meeting.

#### Algorithm

1. Read the commands. If one is opposite to the last direction, stop reading. If it has the same direction, make the last piece longer. Otherwise start a new piece.
2. For i = 1, 2, …, compare piece i with the pieces 1 to i − 2. Two pieces touch if their x ranges and their y ranges both overlap.
3. If they touch, find the point of piece j that is nearest to the start of piece i. Remember the smallest distance.
4. If piece i touched something, add this distance and stop. Otherwise add the whole length of the piece.

#### Why it is correct

**Cutting at a turn back:** the robot stops there, if it hasn't stopped before. So nothing after it matters, and the distance up to there is the sum of the pieces.

**The test:** a horizontal or vertical piece is a rectangle with the height or the width 0. Two such rectangles have a common point exactly if both ranges overlap.

**The distance:** the common part of the two pieces is a point or a part of piece i. The robot comes from outside of piece j, otherwise it would have stopped earlier. So its first common point is the one that is nearest to its start. Over all touched pieces j, the nearest point counts.

**The neighbour:** the pieces i − 1 and i are at a right angle, so they share only the corner. The robot is there once, at the moment of turning.

#### Dry run

Example 2.

| Piece | From – to | Compared with | Touches | Distance after |
|---|---|---|---|---|
| 1 | (0,0) – (4,0) | nothing | | 4 |
| 2 | (4,0) – (4,3) | nothing | | 7 |
| 3 | (4,3) – (2,3) | 1 | no | 9 |
| 4 | (2,3) – (2,−2) | 1, 2 | piece 1 at (2,0), 3 units away | 12, stop |

#### Java code

```java title="Approach 2: compare all pairs of pieces (only for small numbers of commands)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        long[] x = new long[n + 1], y = new long[n + 1];                // piece i goes from corner i-1 to corner i
        int m = 0;
        char last = ' ';
        for (int i = 0; i < n; i++) {
            String line = in.readLine().trim();
            char d = line.charAt(0);
            int length = Integer.parseInt(line.substring(1).trim());
            if (opposite(d, last)) break;                               // it stops at once
            if (d != last) {                                            // a turn: a new piece begins
                m++;
                x[m] = x[m - 1];
                y[m] = y[m - 1];
                last = d;
            }
            x[m] += d == 'R' ? length : d == 'L' ? -length : 0;
            y[m] += d == 'U' ? length : d == 'D' ? -length : 0;
        }

        long moved = 0;
        for (int i = 1; i <= m; i++) {
            long hit = compareWithAll(x, y, i);
            if (hit >= 0) {
                moved += hit;
                break;
            }
            moved += Math.abs(x[i] - x[i - 1]) + Math.abs(y[i] - y[i - 1]);
        }
        System.out.println(moved);
    }

    /** How far piece i gets until it touches one of the pieces 1 to i-2, or -1 if it never does. */
    static long compareWithAll(long[] x, long[] y, int i) {
        long best = -1;
        for (int j = 1; j <= i - 2; j++) {
            long left = Math.min(x[j - 1], x[j]), right = Math.max(x[j - 1], x[j]);
            long bottom = Math.min(y[j - 1], y[j]), top = Math.max(y[j - 1], y[j]);
            if (right < Math.min(x[i - 1], x[i]) || Math.max(x[i - 1], x[i]) < left) continue;
            if (top < Math.min(y[i - 1], y[i]) || Math.max(y[i - 1], y[i]) < bottom) continue;
            // They touch, first at the point of piece j that is nearest to the start of piece i.
            long nearX = Math.max(left, Math.min(right, x[i - 1]));
            long nearY = Math.max(bottom, Math.min(top, y[i - 1]));
            long distance = Math.abs(nearX - x[i - 1]) + Math.abs(nearY - y[i - 1]);
            if (best < 0 || distance < best) best = distance;
        }
        return best;
    }

    static boolean opposite(char a, char b) {
        return a == 'U' && b == 'D' || a == 'D' && b == 'U' || a == 'L' && b == 'R' || a == 'R' && b == 'L';
    }
}
```

`Math.max(left, Math.min(right, a))` moves the number a into the range from `left` to `right`. That gives the nearest point.

#### Time complexity

**O(m²)** for m pieces, m ≤ n. If the path never meets itself, all pairs are compared: about 10^5 · 10^5 / 2 = 5 · 10^9. A spiral is such a path. For a spiral with 100,000 commands, my laptop needed 12 seconds, measured once with JDK 17.

#### Space complexity

**O(n)** for the corners.

#### The bridge to the next approach

> "Each piece asks all earlier ones, one by one. For a set of horizontal and vertical lines, I know a faster way to find out whether some of them meet: a sweep from left to right. But a sweep goes in the order of x, not in the order of time. It can tell me *that* pieces meet, not which meeting is the first. So I need a question where the order doesn't matter: 'is there any meeting among the first k pieces?' The answer changes from no to yes exactly once when k grows. That's a case for binary search."

### Approach 3: Binary search over the number of pieces, with a sweep (recommended)

#### What I say out loud

> "I look for the smallest k so that the first k pieces contain a meeting. For one k, I count with a sweep how many pairs of a horizontal and a vertical piece touch. Neighbours always touch, so there are always k such pairs. If there are more, two other pieces meet. When I know k, I compare this one piece with all earlier ones to get the exact point."

#### Intuition

**The binary search.** Adding a piece never removes a meeting. For Example 2, the answers for k = 1 to 5 are no, no, no, yes, yes. I look for the first yes. This is a [[a3-binary-search-on-answer|binary search on the answer]].

```mermaid title="Binary search in Example 2 (6 would mean: never)"
flowchart LR
  A["k from 1 to 6<br>ask k = 3"] -->|"no meeting"| B["k from 4 to 6<br>ask k = 5"]
  B -->|"meeting"| C["k from 4 to 5<br>ask k = 4"]
  C -->|"meeting"| D["k = 4: piece 4<br>is the first to touch"]
```

**The start as a piece.** I add a piece 0 with length 0 at the start. It's treated as a line at a right angle to piece 1. This solves the problem from the clarifications: now *every* end of a line is also on a line of the other direction. For the end between the pieces j and j + 1 that's the neighbour, and for the start it's piece 0. So I never have to compare two parallel lines. The proof is below.

**The count.** The pieces 0 to k have k pairs of neighbours: (0, 1), (1, 2), …, (k − 1, k). Each pair touches at its corner. So I count all touching pairs of a horizontal and a vertical piece, in the way of [[cses-intersection-points|Intersection Points]], and compare with k.

This is the sweep for k = 4 in Example 2:

```text
  x    event                              open heights    touching
  0    piece 1 opens at y = 0             0
  0    piece 0 asks for y = 0             0               1  (0,1)
  2    piece 3 opens at y = 3             0  3
  2    piece 4 asks from y = -2 to 3      0  3            3  (3,4) (1,4)
  4    piece 2 asks from y = 0 to 3       0  3            5  (1,2) (2,3)
                                                          5 > 4: meeting
```

Four of the five pairs are neighbours. The pair (1, 4) is the meeting.

#### Algorithm

1. Read and clean the path as in Approach 2.
2. Create the events of all pieces 0 to m: a horizontal piece opens at its left x and closes at its right x; a vertical piece asks at its x. Sort them once, by x, then by open, ask, close.
3. Replace the y values by their ranks, because they can be as large as 10^11.
4. `meets(k)`: go through the sorted events, skip pieces with a number above k, and count touching pairs with a Fenwick tree. As soon as the count is above k, return true.
5. Find the smallest k with `meets(k)` by binary search. If there is none, print the length of the whole path.
6. Otherwise compare piece k with the pieces k − 3, k − 5, … that are at a right angle to it, down to 0 or 1. The nearest touching point gives the last part of the distance.

#### Why it is correct

**The answer changes only once.** If two of the pieces 0 to k touch, the same two are among the pieces 0 to k + 1.

**Right angles are enough.** Let piece i be the first one that reaches an old point, and let P be the first old point on it. I show that P lies on an earlier piece at a right angle to piece i that isn't its neighbour.

- If P lies on a piece of the other direction, this isn't piece i − 1: the two share only the corner where piece i starts, and that's not a return.
- Otherwise, P lies on a piece j in the same direction as i, on the same straight line. The robot comes from outside of j and meets it first at one end. This end is a corner with a neighbour of j, or it's the start, where piece 0 lies. In both cases, a line of the other direction contains P. It isn't piece i − 1, for the same reason as above.

So a meeting always shows up as a pair of a horizontal and a vertical piece. And the nearest such pair gives the right distance, so step 6 is enough too.

**The count.** Two pieces at a right angle share at most one point. The sweep counts each touching pair once, with the invariant of [[cses-intersection-points|Intersection Points]]: at a question, exactly the horizontal pieces over this x are in the tree. Because of the order open, ask, close, touching at an end counts as well. The k pairs of neighbours are always counted. So the count is above k exactly if another pair touches.

**In 30 seconds:** "After joining and cutting, pieces alternate between horizontal and vertical. With the start as an extra piece, any return to an old point shows up as a horizontal and a vertical piece that touch without being neighbours. Among the first k pieces there are always k neighbour pairs, so I count touching pairs with a sweep and compare with k. More pieces can only add meetings, so I can search the first bad k by halving. Then I check this one piece against all earlier ones."

#### Dry run

Example 2, with the pieces 0 to 5. The ranks of the heights −2, 0 and 3 are 2, 4 and 6, since each height occurs at two corners.

| Search range | k | Touching pairs | Result |
|---|---|---|---|
| 1–6 | 3 | 3 after all events | not above 3: no meeting, go on with 4–6 |
| 4–6 | 5 | 1, then 4 at x = 2, then 6 at x = 4 | 6 > 5: meeting, go on with 4–5 |
| 4–5 | 4 | 1, then 3 at x = 2, then 5 at x = 4 | 5 > 4: meeting, go on with 4–4 |

So k = 4. The pieces 1 to 3 have the length 4 + 3 + 2 = 9. Piece 4 starts at (2, 3) and is compared only with piece 1. It touches it at a distance of 3. The answer is 12.

#### Java code

```java title="Approach 3: binary search with a sweep (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int OPEN = 0, ASK = 1, CLOSE = 2;                      // order at the same x
    final int m;                                                        // pieces 1..m, and piece 0 = the start
    final long[] x, y;                                                  // piece i goes from corner i-1 to corner i
    final int[] low, high;                                              // y range of each piece, as ranks
    final long[] events;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        long[] x = new long[n + 1], y = new long[n + 1];                // piece i goes from corner i-1 to corner i
        int m = 0;
        char last = ' ';
        for (int i = 0; i < n; i++) {
            String line = in.readLine().trim();
            char d = line.charAt(0);
            int length = Integer.parseInt(line.substring(1).trim());
            if (opposite(d, last)) break;                               // it stops at once
            if (d != last) {                                            // a turn: a new piece begins
                m++;
                x[m] = x[m - 1];
                y[m] = y[m - 1];
                last = d;
            }
            x[m] += d == 'R' ? length : d == 'L' ? -length : 0;
            y[m] += d == 'U' ? length : d == 'D' ? -length : 0;
        }
        System.out.println(new Main(m, x, y).distance());
    }

    Main(int m, long[] x, long[] y) {
        this.m = m;
        this.x = x;
        this.y = y;
        low = new int[m + 1];
        high = new int[m + 1];
        long[] ys = Arrays.copyOf(y, m + 1);
        Arrays.sort(ys);
        long[] all = new long[2 * (m + 1)];
        int size = 0;
        for (int i = 0; i <= m; i++) {
            int from = Math.max(i - 1, 0);                              // piece 0: from corner 0 to corner 0
            low[i] = rank(ys, Math.min(y[from], y[i]));
            high[i] = rank(ys, Math.max(y[from], y[i]));
            if (horizontal(i)) {
                all[size++] = event(Math.min(x[from], x[i]), OPEN, i);
                all[size++] = event(Math.max(x[from], x[i]), CLOSE, i);
            } else {
                all[size++] = event(x[i], ASK, i);
            }
        }
        events = Arrays.copyOf(all, size);
        Arrays.sort(events);
    }

    long distance() {
        int lo = 1, hi = m + 1;                                         // m + 1 means: never
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (meets(mid)) hi = mid;
            else lo = mid + 1;
        }
        long moved = 0;
        for (int i = 1; i < lo; i++) moved += Math.abs(x[i] - x[i - 1]) + Math.abs(y[i] - y[i - 1]);
        return lo <= m ? moved + firstHit(lo) : moved;
    }

    /** Do two of the pieces 0..k touch that are not neighbours? */
    boolean meets(int k) {
        int[] tree = new int[m + 2];                                    // Fenwick tree: open lines per rank of y
        int touching = 0;
        for (long event : events) {
            int i = (int) (event & 0x1FFFF), type = (int) ((event >> 17) % 3);
            if (i > k) continue;
            if (type == OPEN) add(tree, low[i], 1);
            else if (type == CLOSE) add(tree, low[i], -1);
            else touching += upTo(tree, high[i]) - upTo(tree, low[i] - 1);
            if (touching > k) return true;                              // the k pairs of neighbours always touch
        }
        return false;
    }

    /** How far piece k gets until it touches a piece before its neighbour. */
    long firstHit(int k) {
        long best = Long.MAX_VALUE;
        for (int j = k - 3; j >= 0; j -= 2) {                           // the pieces at a right angle to k
            int from = Math.max(j - 1, 0);
            if (horizontal(k)) {
                if (between(x[k - 1], x[j], x[k]) && between(y[from], y[k], y[j])) {
                    best = Math.min(best, Math.abs(x[j] - x[k - 1]));
                }
            } else {
                if (between(y[k - 1], y[j], y[k]) && between(x[from], x[k], x[j])) {
                    best = Math.min(best, Math.abs(y[j] - y[k - 1]));
                }
            }
        }
        return best;
    }

    /** Pieces alternate. Piece 0 counts as a line of length 0 at a right angle to piece 1. */
    boolean horizontal(int i) {
        return (y[0] == y[1]) == (i % 2 == 1);
    }

    static boolean between(long a, long v, long b) {
        return Math.min(a, b) <= v && v <= Math.max(a, b);
    }

    static long event(long x, int type, int piece) {
        return ((x + 100_000_000_000L) * 3 + type) << 17 | piece;
    }

    /** How many entries are at most value. */
    static int rank(long[] sorted, long value) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static void add(int[] tree, int i, int change) {
        for (; i < tree.length; i += i & -i) tree[i] += change;
    }

    static int upTo(int[] tree, int i) {
        int sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static boolean opposite(char a, char b) {
        return a == 'U' && b == 'D' || a == 'D' && b == 'U' || a == 'L' && b == 'R' || a == 'R' && b == 'L';
    }
}
```

A packed event needs up to 2 · 10^11 · 3 · 2^17 ≈ 7.9 · 10^16, which fits into a `long`. The variable `touching` can stay an `int`: it's at most k before each addition, and one addition adds at most k.

#### Time complexity

**O(m log² m)** for m ≤ n pieces. Sorting takes O(m log m). The binary search asks at most 17 times, because 2^17 is larger than 10^5. Each time, the program goes through at most about 1.5 · m events, and an event walks through the tree once or twice, with at most 17 steps each. That gives at most about 17 · 150,000 · 30 ≈ 8 · 10^7 small steps. The last comparison is O(m). The spiral with 100,000 commands took about 0.7 seconds on my laptop, including the start of Java. The search asked 16 times.

#### Space complexity

**O(n)** for the corners, the events, the ranks and the tree.

#### The bridge to an alternative

> "The binary search throws away its work after each round. Can I follow the robot in the order of time? Then each new piece asks: which is the next line in front of me? The structure must find the nearest line over my place, and it must accept new lines. That's possible with a segment tree whose nodes hold sorted sets."

### Alternative: Ask for the next line in front of the robot

#### What I say out loud

> "I follow the robot piece by piece. Before each move, I ask how far the way is free. A vertical move needs the nearest horizontal line above or below that covers its x. I keep the horizontal lines in a segment tree over x, and each node has a sorted set of heights. The vertical lines have a second tree of the same kind."

#### Intuition

A horizontal line covers a range of x values. As in every segment tree, this range is split into a few nodes, and the height of the line is stored in the set of each of them. All lines over one x are then found in the sets on the way from the leaf of x to the root.

When piece 4 of Example 2 starts at (2, 3) and goes down, these sets are on its way:

```text
corner x values, sorted      0    2    2    4    4    6
                                  |
leaf of x = 2                    { 3 }          piece 3 lies here
one level up                     { 0 }          piece 1 covers this block
root                              { }

the largest height below 3:   0     ->   the way is free for 3 units
```

Notice that piece 3 is found too. But its height is exactly the start of the move, and I ask for heights strictly below 3. So the neighbour is left out without a special rule.

#### Algorithm

1. Clean the path and sort the x values and the y values of all corners.
2. Insert the start as a line of length 0 into both trees.
3. For each piece: ask the other tree for the nearest line strictly in front of the start of the piece.
4. If it isn't further away than the length of the piece, add this distance and stop. Otherwise add the length and insert the piece.

#### Why it is correct

Before piece i moves, the trees contain the start and the pieces 1 to i − 1. By the proof in Approach 3, the first old point of piece i lies on a line at a right angle, or on the start. The tree of the other direction holds all of these, sorted by their place. `higher` and `lower` return the nearest one in each set, and the smallest over all sets on the way is the nearest of all.

At the start point of the piece itself there is only the neighbour. Any other line there would have stopped the robot already. The strict comparison leaves it out.

#### Dry run

Example 2.

| Piece | Start and direction | Next line in front | Length | Distance after |
|---|---|---|---|---|
| 1 | (0,0), right | none | 4 | 4 |
| 2 | (4,0), up | none | 3 | 7 |
| 3 | (4,3), left | none | 2 | 9 |
| 4 | (2,3), down | y = 0, 3 units away | 5 | 12, stop |

For piece 1, the program finds the start in the set, but 0 isn't larger than 0. For piece 2 it finds only the height 0, where it starts.

#### Java code

```java title="Alternative: a segment tree of sorted sets, piece by piece"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

public class Main {
    final long[] places;                                                // sorted coordinates of all corners
    final List<TreeSet<Long>> node = new ArrayList<>();                 // node v: lines over its whole range

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        long[] x = new long[n + 1], y = new long[n + 1];                // piece i goes from corner i-1 to corner i
        int m = 0;
        char last = ' ';
        for (int i = 0; i < n; i++) {
            String line = in.readLine().trim();
            char d = line.charAt(0);
            int length = Integer.parseInt(line.substring(1).trim());
            if (opposite(d, last)) break;                               // it stops at once
            if (d != last) {                                            // a turn: a new piece begins
                m++;
                x[m] = x[m - 1];
                y[m] = y[m - 1];
                last = d;
            }
            x[m] += d == 'R' ? length : d == 'L' ? -length : 0;
            y[m] += d == 'U' ? length : d == 'D' ? -length : 0;
        }

        Main horizontal = new Main(Arrays.copyOf(x, m + 1));            // lines over an x range, stored by y
        Main vertical = new Main(Arrays.copyOf(y, m + 1));              // lines over a y range, stored by x
        horizontal.insert(0, 0, 0);                                     // the start, for both kinds of moves
        vertical.insert(0, 0, 0);
        long moved = 0;
        for (int i = 1; i <= m; i++) {
            boolean flat = y[i] == y[i - 1];
            long start = flat ? x[i - 1] : y[i - 1], end = flat ? x[i] : y[i], at = flat ? y[i] : x[i];
            long length = Math.abs(end - start);
            long free = (flat ? vertical : horizontal).freeWay(at, start, end > start);
            if (free <= length) {
                moved += free;
                break;
            }
            moved += length;
            (flat ? horizontal : vertical).insert(Math.min(start, end), Math.max(start, end), at);
        }
        System.out.println(moved);
    }

    Main(long[] corners) {
        Arrays.sort(corners);
        places = corners;
        for (int v = 0; v < 2 * places.length; v++) node.add(null);
    }

    /** Stores a line that covers the places from..to and lies at the coordinate at. */
    void insert(long from, long to, long at) {
        int a = first(from) + places.length, b = first(to + 1) + places.length;
        while (a < b) {
            if (a % 2 == 1) put(a++, at);
            if (b % 2 == 1) put(--b, at);
            a /= 2;
            b /= 2;
        }
    }

    void put(int v, long at) {
        if (node.get(v) == null) node.set(v, new TreeSet<>());
        node.get(v).add(at);
    }

    /** Distance from start to the next line over this place, in the direction of growing or falling values. */
    long freeWay(long place, long start, boolean growing) {
        long best = Long.MAX_VALUE;
        for (int v = first(place) + places.length; v >= 1; v /= 2) {
            if (node.get(v) == null) continue;
            Long hit = growing ? node.get(v).higher(start) : node.get(v).lower(start);
            if (hit != null) best = Math.min(best, Math.abs(hit - start));
        }
        return best;
    }

    /** The index of the first place that is at least value. */
    int first(long value) {
        int lo = 0, hi = places.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (places[mid] < value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static boolean opposite(char a, char b) {
        return a == 'U' && b == 'D' || a == 'D' && b == 'U' || a == 'L' && b == 'R' || a == 'R' && b == 'L';
    }
}
```

#### Time complexity

**O(m log² m)**. Each piece is stored in at most about 2 · 17 sets, and each insertion costs O(log m). A question looks into at most 18 sets with O(log m) each. The spiral took about 1.1 seconds on my laptop, a little more than Approach 3.

#### Space complexity

**O(m log m)** in the worst case. For the spiral with 100,000 commands, 1,464,475 entries were stored in all sets together, and the program held about 110 MB. Approach 3 needs only a few arrays.

## 5. Comparison table

n = number of commands, m = number of pieces after joining (m ≤ n), S = length of the path (up to 10^11). Only Approach 1 uses hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Step by step | O(S), if hash codes spread well | O(S log S) with the tree bins of current Java, O(S²) for plain chains | O(S) |
| 2. All pairs of pieces | O(m²) | O(m²) | O(n) |
| 3. Binary search and sweep | O(n + m log² m) | O(n + m log² m) | O(n) |
| Alternative: next line in front | O(n + m log² m) | O(n + m log² m) | O(m log m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Step by step | Follows the statement | Up to 10^11 steps | For short paths, and to test the others |
| 2. All pairs of pieces | Handles every kind of touching with one test | 5 · 10^9 pairs | For some thousand commands |
| 3. Binary search and sweep | Little memory, known parts | Needs the proof about right angles | The answer in an interview |
| Alternative: next line in front | Follows the time, gives the stop directly | Much memory, more code | If the stop is wanted after each command |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It consists of parts that you can explain one by one: clean the path, a yes/no question for k pieces, a binary search, and one last comparison.

**Is it optimal?** In the worst case, any correct program must read all commands, which is Ω(n). Approach 3 is two logarithms away from that. I don't claim that it's the best possible.

**When another one is better in practice:** a real robot has short paths. Approach 2 with a few hundred pieces is the best choice there, because it is easy to check. The alternative fits if commands arrive one after the other, although this version needs all corners in advance.

**Where to stop:** after Approach 3. The special cases are worth more time than another logarithm.

## 7. Interview script: code it and test it

### What I say while coding

> "While reading, I handle three cases. Opposite direction: I stop reading. Same direction: the last corner moves on. A turn: a new corner."

> "Corner 0 is the start. Piece i goes from corner i − 1 to corner i, and piece 0 goes from corner 0 to corner 0. Pieces alternate, so the direction of piece i depends only on whether i is odd."

> "I sort the events once. For a smaller k, I skip the pieces with larger numbers. That saves a sort in each round."

> "I compare the count with k, because the pieces 0 to k have exactly k pairs of neighbours."

> "At the end I need the nearest touching point, not the first one that I find. So I take a minimum."

> "Everything that is a coordinate or a distance is a `long`."

### Testing out loud

**A normal case, Example 1:** there are 5 pieces. k = 3 gives no, 5 gives yes, 4 gives yes. The first three have the length 6, and piece 4 touches piece 1 after 3 units. It prints `9`. Correct.

**One command, `U 1`:** the search asks k = 1 and gets no. So k = 2, which means "never". It prints `1`. Correct.

**Turning back, `U 5`, `D 5`:** reading stops at the second command. One piece is left. It prints `5`. Correct.

**Turning back after joining, `U 5`, `U 2`, `D 9`, `R 1`:** the first two become one piece of length 7. It prints `7`. Correct.

**Always the same direction, three times `R 1000000`:** one piece. It prints `3000000`. Correct.

**Touching with the last point, `R 4`, `U 2`, `L 3`, `D 2`, `R 9`:** k = 3 gives no, 5 and 4 give yes. Piece 4 touches piece 1 after its whole length of 2. It prints `11`. Correct, the last command doesn't happen.

**Running into the start, `R 3`, `U 1`, `L 4`, `D 1`, `R 5`:** k = 3 and 4 give no, 5 gives yes. Piece 5 touches piece 2 after 4 units and piece 0 after 1 unit. The minimum is 1. It prints `10`. Correct.

**Running into a line from inside, `R 4`, `U 2`, `L 2`, `D 1`, `R 2`:** k = 5 is the first yes. Piece 5 touches piece 2 after 2 units. It prints `11`. Correct.

**Running into a corner, `R 1000000`, `U 1000000`, `L 1000000`, `D 1000000`:** piece 4 comes back to the start from above. It touches piece 1 after 1,000,000 units. It prints `4000000`. Correct.

**No meeting, `R 4`, `U 3`, `L 6`, `D 3`, `R 1`, `U 1`, `R 3`:** a spiral to the inside. k = 4, 6 and 7 give no. It prints the sum `21`. Correct.

**Large numbers:** `R 1000000` and `U 1000000` in turn, 1,500 times each. The robot never stops. The program from Approach 2 prints `3000000000`, which is too large for an `int`.

**Official tests:** all programs pass the 12 CSES tests stored with this site. They have at most 5 commands. So I also compared the programs with a walk on a grid that is four times as fine, for more than 3,000 random paths, and with large spirals, stairs and a comb with a known answer. Approach 1 and Approach 2 only ran the ones they can finish.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Turning back, same direction, the start, touching |
| Step by step, all pairs | 5 min | Why distance and number of pairs are too large |
| The yes/no question | 7 min | Smallest k, neighbours touch k times |
| Why right angles are enough | 5 min | The start as piece 0 |
| Code | 14 min | Reading, events, `meets`, search, last piece |
| Test | 5 min | Turning back, the start |
| Challenges and follow-ups | 4 min | Following the time directly |

This plan is tight for 45 minutes. If time runs out, a correct Approach 2 and a clear description of `meets` are worth more than half of Approach 3.

**Where the time should go:** into cleaning the path. After it, all pieces alternate, and most special cases are gone.

**If you get stuck:**

1. Write Approach 2. Its cleaning and its last step are needed in Approach 3 too.
2. Ask an easier question: "Does this whole path touch itself?" Then ask how to use the answer several times.
3. Draw special cases with lengths of at most 4.

## 9. Interviewer challenges

### About the search

#### Why may you use binary search here? The path isn't sorted.

**What they are testing:** whether you know what binary search needs.

**How to reason:** it doesn't need a sorted array. It needs a question whose answers are first all "no" and then all "yes".

**What I say:** "I search over k, the number of pieces. If the first k pieces contain two that touch, then the first k + 1 contain the same two. So the answer never goes back from yes to no. The first yes is the piece where the robot stops."

**Nuance:** after the stop, the real robot doesn't move on. For larger k, I look at a path that would have continued. That's allowed, because I only use whether there is a meeting at all.

#### Can the sweep return the first meeting directly, without the search?

**What they are testing:** whether you see why the order of x is a problem.

**How to reason:** the sweep finds pairs in the order of x. Which pair do I want?

**What I say:** "I want the pair whose later piece has the smallest number. The leftmost meeting can belong to a very late piece. So I would have to look at all pairs, or keep the smallest piece number per height, with care for the neighbours. Searching k is easier to get right, and costs a factor of 17."

**Nuance:** the alternative on this page finds the first meeting without a search, because it follows the time. It pays with more memory.

### About the geometry

#### Where do you check two parallel lines that overlap?

**What they are testing:** whether you left out a case or have a reason.

**How to reason:** how can the robot get onto a line of its own direction?

**What I say:** "It can only enter it at one end. At that end there is a corner, so a line of the other direction is there too. My count finds that one. The only end without a corner is the start, and for this I added a piece of length 0."

**Nuance:** without piece 0, `R 3`, `U 1`, `L 4`, `D 1`, `R 5` prints 13 instead of 10. I ran it. The robot then passes the start and stops only at the right end of its first line.

#### Neighbours always touch. How do you keep them out of the count?

**What they are testing:** whether your counting is exact.

**How to reason:** either remove the pairs one by one, or know how many they are.

**What I say:** "I don't remove them. The pieces 0 to k have exactly k pairs of neighbours, and each pair shares exactly one corner. So a path without a meeting has the count k, and every meeting makes it larger."

**Nuance:** this only works because the pieces really alternate. If two commands in the same direction stayed separate, the neighbours would be parallel, and the count would be wrong.

## 10. Follow-up questions the interviewer might ask

**"Print the point where the robot stops."**
Take the start of piece k and move along its direction by the last distance. The same time and space as before.

**"The commands arrive one by one, and I want to know at once whether the robot stops."**
Use the alternative. But the corners aren't known in advance, so the trees must create their nodes when they are needed, over the whole range of ±10^11. O(log² C) per command, with C as the size of the range. The space is O(m log C).

**"The robot can move in any direction, not only four."**
The question "do the first k pieces have a meeting" stays the same, but it needs the sweep for arbitrary segments (Shamos–Hoey), with the test from [[cses-line-segment-intersection|Line Segment Intersection]]. O(m log² m) time with the binary search, O(m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking one step after a turn back.** A walk in steps of 1 without the special rule prints `6` instead of `5` for `U 5`, `D 5` (verified).
- **Counting only real crossings.** Touching counts too. If the comparisons of Approach 2 are made strict, `R 2`, `U 2`, `L 2`, `D 5` prints `11` instead of `8` (verified). Both examples of this page are still right.
- **Forgetting the start.** See the challenge above: `13` instead of `10` (verified).

### Implementation mistakes

> [!MISTAKE] Not joining commands in the same direction
> Then the pieces no longer alternate, and horizontal pieces are treated as vertical ones. Example 2 begins with `R 1` and `R 3`, and the program prints `18` instead of `12` (verified). Example 1 is still right.

- **Asking before opening at the same x.** Then touching ends are not counted, not even those of the neighbours, and the comparison with k is wrong. Example 1 prints `13` instead of `9` (verified).
- **Taking any touching point instead of the nearest.** Piece k can touch several old pieces. If the last one found wins, `R 1`, `U 1`, `R 1`, `D 1`, `L 2` prints `6` instead of `5` (verified).
- **Comparing with the neighbour.** With pieces up to i − 1 instead of i − 2, each piece touches its neighbour at distance 0. Example 1 prints `2` (verified).
- **Using `int` for the distance.** The path with 3,000 commands of length 1,000,000 prints `-1294967296` instead of `3000000000` (verified).

## 12. Pattern recognition

**The pattern:** find the first moment at which something becomes true. Replace it by a yes/no question for a fixed moment, check that the answer changes only once, and search by halving. The yes/no question here is a sweep over horizontal and vertical lines.

**Signals in the problem statement:**

- "Stops immediately when", "the first time that".
- The question for one fixed moment is much easier than finding the moment.
- Only horizontal and vertical lines.
- Distances so large that no simulation is possible.

**Related problems in this list:**

- [[cses-intersection-points|Intersection Points]]: the sweep that counts the touching pairs.
- [[cses-area-of-rectangles|Area of Rectangles]]: another sweep, with a tree of covered lengths.
- [[cses-line-segment-intersection|Line Segment Intersection]]: the test for two lines in any direction.
- [[cses-new-roads-queries|New Roads Queries]]: "after how many steps is it true for the first time", in a graph.
- [[cses-factory-machines|Factory Machines]]: binary search on the answer in its simplest form.

**Takeaway:** "when does it happen first" is often "has it happened by time k", asked about log n times.

## 13. 60-second revision card

**Key insight:** among the pieces 0 to k (piece 0 is the start), exactly k pairs are neighbours. The path has met itself exactly if more than k pairs of a horizontal and a vertical piece touch.

**Invariant:** in the binary search, all k below `lo` have no meeting, and `hi` has one, or is m + 1.

**Complexity:** O(n + m log² m) time, O(n) space.

**Code skeleton:**

```java title="Robot Path with a binary search over sweeps"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), m = 0, last = -1;
        long[] x = new long[n + 1], y = new long[n + 1], way = new long[n + 1];
        for (int i = 0; i < n; i++) {
            String line = in.readLine().trim();
            int d = "URDL".indexOf(line.charAt(0)), length = Integer.parseInt(line.substring(1).trim());
            if (last >= 0 && (d + 2) % 4 == last) break;                // turns back: it stops at once
            if (d != last) {                                            // a turn: a new piece
                m++;
                x[m] = x[m - 1];
                y[m] = y[m - 1];
                way[m] = way[m - 1];
                last = d;
            }
            x[m] += d == 1 ? length : d == 3 ? -length : 0;
            y[m] += d == 0 ? length : d == 2 ? -length : 0;
            way[m] += length;                                           // distance up to the end of piece m
        }
        int flat = y[1] == 0 ? 1 : 0, size = 0;                         // piece i is horizontal if i % 2 == flat
        long[] ys = Arrays.copyOf(y, m + 1), events = new long[2 * m + 2];
        Arrays.sort(ys);
        for (int i = 0; i <= m; i++) {                                  // piece 0 is the start, with length 0
            long a = x[Math.max(i - 1, 0)], b = x[i];
            if (i % 2 != flat) {
                events[size++] = event(a, 1, i);
            } else {
                events[size++] = event(Math.min(a, b), 0, i);
                events[size++] = event(Math.max(a, b), 2, i);
            }
        }
        events = Arrays.copyOf(events, size);
        Arrays.sort(events);
        int lo = 1, hi = m + 1;                                         // the first piece that touches, or m + 1
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (meets(events, y, ys, mid)) hi = mid;
            else lo = mid + 1;
        }
        long hit = Long.MAX_VALUE;
        long[] along = lo % 2 == flat ? x : y, across = lo % 2 == flat ? y : x;
        for (int j = lo - 3; j >= 0 && lo <= m; j -= 2) {               // pieces at a right angle to piece lo
            boolean over = between(across[Math.max(j - 1, 0)], across[lo], across[j]);
            if (over && between(along[lo - 1], along[j], along[lo])) {
                hit = Math.min(hit, Math.abs(along[j] - along[lo - 1]));
            }
        }
        System.out.println(lo <= m ? way[lo - 1] + hit : way[m]);
    }

    static boolean meets(long[] events, long[] y, long[] ys, int k) {
        int[] tree = new int[ys.length + 1];
        int touching = 0;
        for (long event : events) {
            int i = (int) (event & 0x1FFFF), type = (int) ((event >> 17) % 3);
            if (i > k) continue;
            long a = y[Math.max(i - 1, 0)], b = y[i];
            if (type == 1) touching += sum(tree, ys, Math.max(a, b)) - sum(tree, ys, Math.min(a, b) - 1);
            else for (int r = rank(ys, b); r < tree.length; r += r & -r) tree[r] += 1 - type;
            if (touching > k) return true;                              // the k pairs of neighbours always touch
        }
        return false;
    }

    static int sum(int[] tree, long[] ys, long upTo) {
        int sum = 0;
        for (int r = rank(ys, upTo); r > 0; r -= r & -r) sum += tree[r];
        return sum;
    }

    static int rank(long[] ys, long value) {
        int lo = 0, hi = ys.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (ys[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static boolean between(long a, long v, long b) {
        return Math.min(a, b) <= v && v <= Math.max(a, b);
    }

    static long event(long x, int type, int piece) {
        return ((x + 100_000_000_000L) * 3 + type) << 17 | piece;
    }
}
```

**Traps:** cut at a turn back, join the same direction, add the start as a piece. Open, ask, close at the same x. The nearest touching point, and `long`.

**What to say in one breath:** "I clean the path so that pieces alternate, ask with a sweep whether the first k pieces have more than k touching pairs, find the smallest such k by binary search, and measure how far piece k gets."
