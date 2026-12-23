---
problemId: cses-creating-offices
title: Creating Offices
source: cses
sourceUrl: https://cses.fi/problemset/task/1752
difficulty: hard
patterns: [advanced-graphs, trees, greedy, tree-dp, centroid-decomposition]
relatedLessons: [a11-tree-dp, a8-bfs, a10-local-vs-global, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n cities. They are connected by n − 1 roads, and between any two cities there is exactly one route. The distance of two cities is the number of roads on this route.

A company wants to open offices in some of the cities. Any two offices must be at least d apart. Open as many offices as possible. Print their number, and then the cities.

**Example 1** (the CSES example)

- Input: n = 5, d = 3, roads 1–2, 2–3, 3–4, 3–5
- Output: `2`, then `1 4`
- Why: from 1 to 4 there are three roads. A third office is not possible: 4 and 5 are only 2 apart, and city 2 and city 3 are too close to everything. `1 5` is also a right answer.

**Example 2** (an extra example)

- Input: n = 9, d = 4, roads 1–2, 2–3, 3–4, 2–5, 1–6, 6–7, 1–8, 8–9
- Output: `3`, then for example `4 7 9`
- Why: 7 and 9 are 4 apart, and 4 is 5 away from both. No four cities are pairwise at least 4 apart.

**What the problem statement guarantees**

- 1 ≤ n, d ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each road, and there is a unique route between any two cities.
- You can print any valid solution.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short in the end. The difficulty is to find a rule for the next office that you can defend.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2 and solve it by hand. Then take city 1 as the first office and see what happens.
3. Which city would you choose first, if you had to choose one that can never be a mistake?
4. Say how your first idea finds out whether a city is too close to an office. How many steps is that for n = 200,000?
5. Write a program and test it with a star: one city in the middle, all others next to it, d = 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Choose any city as the top of a drawing and let all others hang below it. Look at the city that hangs lowest. Is there a reason not to open an office there?

> [!HINT] Hint 2: the kind of tool you need
> A greedy rule works: always take the deepest city that is still allowed. What remains is a question of speed: how far is the nearest office? For the cities below a given city, one number answers this, and it can be handed upwards from child to parent.

> [!HINT] Hint 3: almost the whole plan
> Go through the cities from the lowest level to the top. For each city, know the distance to the nearest office below it. If this is at least d, or there is none, open an office here. When a city gets such numbers from two children, add them up. If the sum is less than d, these two offices are too close: close the one that is nearer to this city, and remember the other one.

**Check yourself before revealing the walkthrough**

- [ ] The star with five cities and d = 2 gives 4 offices, and with d = 3 it gives 1
- [ ] d = 1 gives n offices
- [ ] n = 5 and d = 200,000 gives 1 office
- [ ] My program prints the cities, not only their number
- [ ] A path with 200,000 cities does not crash

## 3. Interview script: understand the problem (≈5 min)

**Me:** The cities form a tree: they are all connected, and there is only one route between any two. I choose as many as possible with pairwise distance at least d. Is exactly d allowed?

**Interviewer:** Yes. "At least d".

**Me:** Do I print only the number, or the cities too?

**Interviewer:** Both. Any best choice is fine, in any order.

**Me:** Let me draw your second example, with d = 4, and hang everything below city 1.

```mermaid title="Example 2: nine cities, d = 4"
flowchart TD
    A((1)) --- B((2))
    A --- F((6))
    A --- H((8))
    B --- C((3))
    B --- E((5))
    C --- D((4))
    F --- G((7))
    H --- I((9))
```

**Me:** If I go through the cities by number and take each one that fits, I begin with city 1. No city is more than 3 away from it. So I would stop with one office. That's bad: 4, 7 and 9 are possible.

**Interviewer:** So the order matters.

**Me:** It does. City 1 is in the middle and is close to everything. A city at the edge is close to fewer others. So I'd rather start at the edge. I have to make "edge" precise, and I have to prove it.

**Interviewer:** Go on. How large can d be?

**Me:** You said up to 200,000, independent of n. So d can be larger than every distance in the tree. Then the answer is one office, never zero.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Something like n · n is 4 · 10^10 steps, too many. O(n log n) or O(n) is needed. |
| 1 ≤ d ≤ 2 · 10^5 | d may be 1 (every city gets an office) or larger than n (one office). |
| n − 1 roads, a unique route between any two cities | It is a tree. I may hang it below any city, and there are no cycles. |
| Any valid solution may be printed | I am free to choose the top city and to break ties. |
| Time limit 1 s | Up to 400,000 numbers must be read fast. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A distance of exactly d is allowed | The conflict test is `< d`. |
| The cities must be printed, in any order | A count is not enough. I must remember which offices stay. |
| d is not limited by n | The value for "no office here" must be larger than 200,000, and adding two of them must not overflow. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree can be one long path | A recursion could be 200,000 calls deep. I use loops. |
| For n = 1 no road follows | The program must not try to read one. |

### Edge cases I will keep in mind

- One city: n = 1. One office.
- d = 1: all cities.
- d larger than n: one office.
- A star with d = 2: all outer cities. City 1 may be in the middle or outside.
- A star with d = 3: one office.
- A path whose ends are exactly d apart: n = 6, d = 5. Two offices.

## 4. Think out loud: from first idea to best solution

> "I could try every set of cities. Then I look for a safe first office. If I hang the tree below city 1, the deepest city is safe, and I can prove it with one picture. This gives a greedy rule. Its slow part is to find out which cities are too close to an office. First I walk around each new office. Then I stop these walks early. At last I see that I only need the nearest office below each city, and one pass from the bottom to the top is enough."

### Approach 1: Try every set of cities (too slow)

#### What I say out loud

> "For small n, I compute all distances. Then I go through all sets of cities, throw away the sets with two cities that are too close, and keep the largest one."

#### Intuition

This is the definition of the problem as a program. It is worth having, because I can compare faster ideas with it.

A set of cities is written as one whole number. In the binary form of the number, the last digit stands for city 1, the digit before it for city 2, and so on. The digit 1 means "has an office". This idea is explained in [[cses-elevator-rides|Elevator Rides]].

```text
city              9 8 7 6 5 4 3 2 1
number 324        1 0 1 0 0 0 1 0 0        offices in 3, 7 and 9
```

In Java, `1 << (v - 1)` is the number with only the digit of city v. `set & (1 << (v - 1))` keeps this digit and clears all others, so the result is not 0 exactly if city v is in the set.

To store the roads, I use three arrays instead of a list for each city. All roads of one city form a chain: `head[v]` is the first entry, `next[e]` leads to the following entry, and 0 means the end. `to[e]` is the city at the other end. Each road needs two entries, one for each direction.

```text
roads 1-2 and 2-3
entry e       1      2      3      4
to[e]         2      1      3      2
next[e]       0      0      2      0          head[1] = 1
                            |                 head[2] = 3   -> 3, then 2
                            +-> entry 2       head[3] = 4
```

Notice the chain of city 2: entry 3 leads to city 3, then entry 2 leads to city 1. The three arrays have a fixed size, and there is no object for each city. Other ways to store a graph are in [[a8-graph-representation|Graph Representation]].

#### Algorithm

1. From each city, compute the distance to all others with a [[a8-bfs|breadth-first search]] (BFS): a queue that first contains the start, then its neighbours, then their neighbours.
2. For each set from 1 to 2^n − 1: if it is larger than the best set, check all pairs in it. If no pair is nearer than d, keep it.
3. Print the best set.

#### Why it is correct

Every possible choice is one of the sets. A set is kept only if all pairs are far enough apart. So the largest kept set is the answer. In a tree, BFS counts the roads of the only route, which is the distance.

#### Dry run

Example 2: n = 9, d = 4. There are 511 sets. For 471 of them the pairs are checked, because they are larger than the best one so far.

| Best set so far | As a binary number | Size |
|---|---|---|
| {1} | `000000001` | 1 |
| {4, 6} | `000101000` | 2 |
| {3, 7, 9} | `101000100` | 3 |

Only 21 sets are allowed at all: 9 with one city, 9 with two, 3 with three. The program prints `3` and `3 7 9`. The other two best sets are {4, 7, 9} and {5, 7, 9}.

#### Java code

```java title="Approach 1: try every set of cities (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] head, next, to;                            // the roads of each city

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), d = read(in);
        readRoads(in, n);
        int[][] dist = new int[n + 1][];
        for (int v = 1; v <= n; v++) dist[v] = distancesFrom(v, n);

        int best = 0;
        for (int set = 1; set < (1 << n); set++) {            // bit v - 1 of set: city v has an office
            if (Integer.bitCount(set) > Integer.bitCount(best) && allowed(set, dist, n, d)) best = set;
        }
        StringBuilder out = new StringBuilder().append(Integer.bitCount(best)).append('\n');
        for (int v = 1; v <= n; v++) if (has(best, v)) out.append(v).append(' ');
        System.out.println(out);
    }

    static boolean has(int set, int v) {
        return (set & (1 << (v - 1))) != 0;
    }

    /** Are all offices of the set at least d apart? */
    static boolean allowed(int set, int[][] dist, int n, int d) {
        for (int a = 1; a <= n; a++) {
            for (int b = a + 1; b <= n; b++) {
                if (has(set, a) && has(set, b) && dist[a][b] < d) return false;
            }
        }
        return true;
    }

    /** The number of roads from the start to every city. */
    static int[] distancesFrom(int start, int n) {
        int[] dist = new int[n + 1], queue = new int[n];
        Arrays.fill(dist, -1);
        dist[start] = 0;
        queue[0] = start;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (dist[to[e]] != -1) continue;
                dist[to[e]] = dist[v] + 1;
                queue[size++] = to[e];
            }
        }
        return dist;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each road twice: once for each of its two cities. */
    static void readRoads(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }
}
```

#### Time complexity

**O(2^n · n²)** in the worst case: 2^n sets, and up to n²/2 pairs for each. The distances cost O(n²). For n = 20 there are about a million sets with 190 pairs each. For n = 40 there are 10^12 sets, and that is hopeless.

#### Space complexity

**O(n²)** for the table of distances.

#### The bridge to the next approach

> "Most sets are useless, because I decide about the cities without a plan. I'd like a first office that is never a mistake. Look at the drawing. City 4 hangs lowest. Everything that's too close to 4 is either near the bottom around it or on the way up. If a best solution doesn't use 4, then at most one of its offices can be in the way, and I can exchange it for 4. Let me check this claim, because then I never need to try alternatives."

### Approach 2: Always take the deepest city, and walk around it (too slow)

#### What I say out loud

> "I hang the tree below city 1. Then I go through the cities from the deepest level to the top. If a city isn't blocked, I open an office there. After that I walk from it in all directions, less than d steps, and block every city that I reach."

#### Intuition

I choose one city as the top. It is called the **root**. Then each other city has one neighbour on the way to the root, its **parent**, and the number of steps to the root is its **depth**. The words are explained with a picture in [[cses-subordinates|Subordinates]].

The whole solution rests on one fact about depth.

> [!NOTE] The key fact
> Let s be an office, and let x and y be two cities that are both less than d away from s, and not deeper than s. Then x and y are also less than d away from each other.

```text
                 b                 walk up from s:
                / \                at a the way to x leaves,
               a   \               at b (above a) the way to y leaves
              / \   y
             /   x
            s                      x is not deeper than s,
                                   so  a..x  is not longer than  a..s
```

From s, the way to x goes up to some city a and then down. The way to y goes up to some city b and then down. Both a and b are on the way from s to the root. Say that b is above a, or the same city. (Otherwise, swap the names of x and y.) Now replace the piece from s to a by the piece from x to a. It is not longer, because x is not deeper than s. So

distance(x, y) ≤ (x to a) + (a to y) ≤ (s to a) + (a to y) = distance(s, y) < d.

What does it mean? If the deepest city s gets no office in some solution, then at most **one** office of this solution is too close to s. Two of them would be too close to each other. So I can move this one office to s and lose nothing. That is why the deepest city is never a mistake.

#### Algorithm

1. Hang the tree below city 1. A BFS from city 1 lists the cities level by level.
2. Go through this list from the end to the beginning.
3. If the city is blocked, skip it. If not, open an office there, and block all cities at distance less than d with a limited BFS.
4. Print the offices.

#### Why it is correct

**The solution is valid:** a city that is less than d away from an earlier office is blocked. So a new office is at least d away from all earlier ones.

**It is as large as possible.** Give each city a partner:

- An office is its own partner.
- A city without an office was blocked by some office s. This s was opened earlier, so it is at least as deep. Take s as the partner.

Now let T be any other valid solution. Could two cities x and y of T have the same partner s? If one of them is s itself, the other one is less than d away from it. If not, the key fact says that x and y are less than d apart. Both contradict that T is valid. So the cities of T have different partners, and the partners are my offices. Therefore T is not larger than my solution.

Such a step, from a choice that looks best now to a proof that it is best for the whole task, is what every greedy algorithm needs. See [[a10-local-vs-global|local and global choices]].

#### Dry run

Example 2, d = 4. The BFS lists the cities as 1, 8, 6, 2, 9, 7, 5, 3, 4. From the end:

| City | Blocked? | What happens | Cities on the walk (distance) |
|---|---|---|---|
| 4 | no | **office** | 4 (0), 3 (1), 2 (2), 5 (3), 1 (3) |
| 3 | yes | skip | |
| 5 | yes | skip | |
| 7 | no | **office** | 7 (0), 6 (1), 1 (2), 8 (3), 2 (3) |
| 9 | no | **office** | 9 (0), 8 (1), 1 (2), 6 (3), 2 (3) |
| 2, 6, 8, 1 | yes | skip | |

The program prints `3` and `4 7 9`. The three walks visit 15 cities, although there are only 9. City 1 and city 2 are visited three times.

#### Java code

```java title="Approach 2: deepest city first, walk around it (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the roads of each city
    static int[] parent;                                    // the neighbour on the way to city 1

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), d = read(in);
        readRoads(in, n);
        int[] order = levelOrder(n);

        boolean[] blocked = new boolean[n + 1];             // an office is less than d away
        int[] queue = new int[n], from = new int[n], dist = new int[n];
        StringBuilder cities = new StringBuilder();
        int offices = 0;
        for (int i = n - 1; i >= 0; i--) {                  // deepest level first
            if (blocked[order[i]]) continue;
            offices++;
            cities.append(order[i]).append(' ');
            block(order[i], d, blocked, queue, from, dist);
        }
        System.out.println(offices + "\n" + cities);
    }

    /** Walks over every city that is less than d away from the new office. */
    static void block(int office, int d, boolean[] blocked, int[] queue, int[] from, int[] dist) {
        queue[0] = office;                                  // from[0] and dist[0] stay 0
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            blocked[v] = true;
            if (dist[i] + 1 >= d) continue;                 // the next cities are far enough away
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[i]) continue;             // do not walk back
                queue[size] = to[e];
                from[size] = v;
                dist[size++] = dist[i] + 1;
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each road twice: once for each of its two cities. */
    static void readRoads(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** All cities, level by level from city 1. Also fills parent. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O(n · k)** in the worst case, where k is the number of offices. Each office walks over all cities near it, and these areas can overlap a lot.

The bad case is a tree with n = 199,999: city 1 in the middle and 99,999 arms with two cities each, and d = 4. Every outer end gets an office. Each walk visits its own arm, city 1, and the first city of every other arm: 100,001 cities. That is 99,999 · 100,001, about 10^10 visits. At a rough 10^8 simple steps per second, it takes 100 seconds. (I counted the visits for smaller trees of this kind: 4,004,000 for n = 4,001.)

#### Space complexity

**O(n)** for the roads, the order, and the queue.

#### The bridge to the next approach

> "In the tree with many arms, every walk goes over the same middle again. But look at city 1 in the dry run. When the walk from 9 reaches it with distance 2, city 7 has already been there with distance 2. Whatever lies behind city 1 is at least as close to 7 as to 9. So the walk could stop at city 1. For this I must store more than 'blocked': I store the distance to the nearest office."

### Approach 3: Stop a walk where another office is as near

#### What I say out loud

> "Instead of a yes or no, I keep `dist[v]`, the distance to the nearest office so far. A city is allowed if this is at least d. A walk from a new office continues only into cities whose distance gets smaller."

#### Intuition

Imagine that each office owns the cities for which it is the nearest one. A new office takes some cities over from its neighbours. The walk only has to visit the cities that it takes over.

```text
d = 4, offices 4 and 7 are open, now 9 opens

   9 --- 8 --- 1 --- 6 --- 7        dist before:   8: 3   1: 2   6: 1
   0     1     2                    walk from 9:   8: 1   1: 2
              stop: 2 is not less than 2
```

Notice that city 6 behind city 1 is not touched. It would get the distance 3 from office 9, and it has 1 from office 7.

#### Algorithm

1. List the cities level by level, as before. Fill `dist` with a very large number.
2. From the last city to the first: if `dist` is less than d, skip it.
3. Otherwise open an office with `dist` = 0, and walk in BFS order. Enter a neighbour only if the new distance is less than its `dist`, and less than d.

#### Why it is correct

The decisions are the same as in Approach 2, if `dist` is right for all values below d. Suppose a walk stops at city u, since u already has a value that is not larger than the new one. Take any city w behind u. The older office can reach w through u, and this way is not longer than the way of the new office. So w has a value that is at least as good, and the walk would change nothing there.

#### Dry run

Example 2, d = 4. A dash means "no office known".

| City | `dist` | What happens | Cities on the walk | `dist[1..9]` after |
|---|---|---|---|---|
| 4 | – | **office** | 4, 3, 2, 5, 1 | `3 2 1 0 3 - - - -` |
| 3 | 1 | skip | | |
| 5 | 3 | skip | | |
| 7 | – | **office** | 7, 6, 1, 8 | `2 2 1 0 3 1 0 3 -` |
| 9 | – | **office** | 9, 8 | `2 2 1 0 3 1 0 1 0` |
| 2, 6, 8, 1 | 2, 1, 1, 2 | skip | | |

The walk from 7 does not enter city 2, and the walk from 9 stops before city 1. The walks enter 11 cities instead of 15. The program prints `3` and `4 7 9`.

#### Java code

```java title="Approach 3: stop a walk where another office is as near"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 1 << 29;                         // no office known yet
    static int[] head, next, to;                            // the roads of each city
    static int[] parent;                                    // the neighbour on the way to city 1

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), d = read(in);
        readRoads(in, n);
        int[] order = levelOrder(n);

        int[] dist = new int[n + 1];                        // to the nearest office, if it is below d
        int[] queue = new int[n];
        Arrays.fill(dist, FAR);
        StringBuilder cities = new StringBuilder();
        int offices = 0;
        for (int i = n - 1; i >= 0; i--) {                  // deepest level first
            if (dist[order[i]] < d) continue;
            offices++;
            cities.append(order[i]).append(' ');
            improve(order[i], d, dist, queue);
        }
        System.out.println(offices + "\n" + cities);
    }

    /** Walks from the new office, but only through cities for which it is the nearest one. */
    static void improve(int office, int d, int[] dist, int[] queue) {
        dist[office] = 0;
        queue[0] = office;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i], steps = dist[v] + 1;
            if (steps >= d) break;                          // the queue is sorted by distance
            for (int e = head[v]; e != 0; e = next[e]) {
                if (dist[to[e]] <= steps) continue;         // another office is as near: stop here
                dist[to[e]] = steps;
                queue[size++] = to[e];
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each road twice: once for each of its two cities. */
    static void readRoads(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** All cities, level by level from city 1. Also fills parent. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O(n · √n)** in the worst case. This needs an argument, because it is not visible in the code.

Look at one city v and at the walks that enter it. Each one brings a smaller distance than the one before.

- Take two of these offices with the distances r₁ and r₂ to v. The two offices are at least d apart, so r₁ + r₂ ≥ d. Therefore at most one of the distances is less than d/2. The others are different whole numbers from d/2 to d − 1. So there are at most about d/2 + 1 visits.
- There cannot be more visits than offices. If there are at least two offices, there are at most 2n/d of them: each has at least d/2 cities within a distance less than d/2 around it, and these areas do not overlap.

One of the two numbers grows with d and the other one falls. They meet near d = 2√n, at about √n. For n = 200,000 that is about 450 visits for a city, or 9 · 10^7 for all.

Can it really get that slow? I built a comb: a path of 443 cities, and a path of 450 cities hanging from each of them, with d = 900. For these 199,793 cities, the walks entered 29,766,499 cities in total. For the random trees and the tree with many arms that I tried, it was less than 1.4 million. So this program is fast enough for the limits, in all cases that I tried.

#### Space complexity

**O(n)**, a few `int` arrays.

#### The bridge to the next approach

> "The walks go in all directions, and each city can be entered many times. But I go through the cities from the bottom to the top. When I decide about a city, everything below it is finished. Suppose each city reports one number to its parent: how far down is the nearest office? Then no walks are needed. One thing is missing: two offices in different branches don't see each other when they are opened. Their ways meet at the parent. So there I have to compare them, and if they are too close, one of them must go."

### Approach 4: One pass from the bottom to the top (recommended)

#### What I say out loud

> "`near[v]` is the distance from v down to the nearest office in its part of the tree. I go from the bottom to the top. If `near[v]` is at least d, I open an office at v. Then v reports `near[v]` + 1 to its parent. The parent keeps the smallest number. But if two numbers have a sum less than d, these two offices are too close, and I close the one that's nearer to the parent. The farther one is deeper, and deeper is the safe choice."

#### Intuition

The part of the tree that hangs below v, with v itself, is called the **subtree** of v. To the rest of the tree, a subtree matters only through its offices, and the nearest one to v is the most critical. So one number is enough as a message.

This is **dynamic programming on a tree**: each node gets its answer from the answers of its children. The lesson [[a11-tree-dp|Tree DP]] has more examples. What is special here is that an earlier decision can be taken back, once.

Here is the moment when city 2 of Example 2 has heard from its child 3 and now hears from its child 5.

```text
             2                      from 3:  nearest office is 4, distance 2
           /   \                    from 5:  nearest office is 5, distance 1
      (2) 3     5 (1)
          |     office              2 + 1 = 3  <  d = 4      too close
          4                         close office 5 (distance 1)
        office                      keep  office 4 (distance 2)
```

After closing office 5, what does city 2 report? The nearest office is now 4, at distance 2. So the kept number is the **larger** one. This is easy to get wrong: without a conflict it is the smaller one, and after a conflict it is the larger one.

But is there really no other office below 5 that is now the nearest one? In this picture there is none. In general, all other offices in the branch are at least d away from the closed one. If the closed one had distance a, the others have a distance of at least d − a. The kept office has the distance b, and a + b < d, so b < d − a. The kept one is nearer than all of them. So a single number stays enough.

#### Algorithm

1. List the cities level by level from city 1 (BFS). Fill `near` with a very large number.
2. Go through the list from the end. For city v with parent p:
   - If `near[v]` ≥ d: open an office at v, `near[v]` = 0, `who[v]` = v.
   - Let a = `near[p]` and b = `near[v]` + 1.
   - If a + b ≥ d: both offices can stay. `near[p]` becomes the smaller number, with its office in `who[p]`.
   - If a + b < d: close the office with the smaller number. `near[p]` becomes the larger number. If they are equal, close the one from v.
3. Print the number of offices and all cities that still have one.

The parent of city 1 is 0. This "city 0" gets a number too, but nobody reads it.

#### Why it is correct

**`near` is right.** Without a conflict it is a minimum. With a conflict, the argument from above holds: after closing the office at distance a, the nearest one is at distance b.

**The offices are at least d apart.** Take two offices that stay. Their route has a highest city p, and at p their branches were put together. If there was no conflict, the two smallest numbers add up to at least d, so all other pairs do too. If there was a conflict, the closed office is gone. Call its distance a again, and b the distance of the kept one, so b ≥ a. The rest of the closed branch has distances of at least d − a. The sum is at least d − a + b ≥ d. And an office at p itself is opened only if everything below is at least d away.

**There are as many as possible.** I use the partners from Approach 2. Every city without an office at the end needs an office that is at least as deep and less than d away.

- A city that was skipped had an office less than d below it at that moment.
- A closed office x was too close to an office y. At the city where they met, y had the larger or the same distance, so y is at least as deep as x.
- What if y itself is closed later, because of an office z? At the higher city w where y and z meet, let y have the distance a and z the distance b, with a + b < d. Then x is not farther from w than y, because it is not deeper. So distance(x, z) ≤ a + b < d. And z is at least as deep as y. So z can be the partner instead.

So every city has a partner, and the key fact says that no two cities of another valid solution share one. No solution is larger.

**The 30-second version to say to the interviewer:**

> "I root the tree. The deepest city is always a safe office: if two offices of another solution were both too close to it, they'd be too close to each other, since neither is deeper. So at most one has to move. I go from the bottom to the top, and each city reports the distance to the nearest office below it. If that's at least d, the city becomes an office itself. If two branches meet with a sum below d, I close the office nearer to the meeting point, because the other one is deeper. Each road is used once, so it's linear."

#### Dry run

Example 2, d = 4. The order is again 4, 3, 5, 7, 9, 2, 6, 8, 1. A dash means "none".

| City v | `near[v]` | Office? | Parent p | a = `near[p]` | b = `near[v]` + 1 | What happens at p | `near[p]`, `who[p]` |
|---|---|---|---|---|---|---|---|
| 4 | – | **opens** | 3 | – | 1 | first message | 1, city 4 |
| 3 | 1 | no | 2 | – | 2 | first message | 2, city 4 |
| 5 | – | **opens** | 2 | 2 | 1 | 3 < 4: **close 5** | 2, city 4 |
| 7 | – | **opens** | 6 | – | 1 | first message | 1, city 7 |
| 9 | – | **opens** | 8 | – | 1 | first message | 1, city 9 |
| 2 | 2 | no | 1 | – | 3 | first message | 3, city 4 |
| 6 | 1 | no | 1 | 3 | 2 | 5 ≥ 4: both stay | 2, city 7 |
| 8 | 1 | no | 1 | 2 | 2 | 4 ≥ 4: both stay | 2, city 7 |
| 1 | 2 | no | 0 | | | not used | |

City 5 opened for a moment and was closed at once. At the end, 4, 7 and 9 are open. The program prints `3` and `4 7 9`.

#### Java code

```java title="Approach 4: one pass from the bottom to the top (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 1 << 29;                         // no office below
    static int[] head, next, to;                            // the roads of each city
    static int[] parent;                                    // the neighbour on the way to city 1

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), d = read(in);
        readRoads(in, n);
        int[] order = levelOrder(n);

        int[] near = new int[n + 1];                        // distance down to the nearest office
        int[] who = new int[n + 1];                         // and the city of this office
        boolean[] office = new boolean[n + 1];
        Arrays.fill(near, FAR);
        int offices = 0;
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int v = order[i], p = parent[v];
            if (near[v] >= d) {                             // nothing in the way: open an office here
                near[v] = 0;
                who[v] = v;
                office[v] = true;
                offices++;
            }
            int a = near[p], b = near[v] + 1;               // both seen from the parent
            if (a + b >= d) {                               // both can stay, the nearer one counts
                if (b < a) {
                    near[p] = b;
                    who[p] = who[v];
                }
            } else {                                        // too close: close the nearer one
                offices--;
                if (a < b) {
                    office[who[p]] = false;
                    near[p] = b;
                    who[p] = who[v];
                } else {
                    office[who[v]] = false;
                }
            }
        }
        StringBuilder out = new StringBuilder().append(offices).append('\n');
        for (int v = 1; v <= n; v++) if (office[v]) out.append(v).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each road twice: once for each of its two cities. */
    static void readRoads(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** All cities, level by level from city 1. Also fills parent. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O(n).** Reading, listing the cities, and the pass from the bottom each handle every road once or twice. For n = 200,000 this is well below 10^7 simple steps, a few hundredths of a second at a rough 10^8 steps per second. Reading the input is probably the slowest part. `StreamTokenizer` turns the input into numbers without creating a `String` for each one.

#### Space complexity

**O(n)**: eight arrays with n or 2n places. There is no recursion, so a path with 200,000 cities is no problem for the call stack.

#### The bridge to the next approach

> "This is linear, and I'd stop here. But the pass uses that all offices are decided in one fixed order, from the bottom to the top. Suppose the company opens offices one by one, wherever it likes, and asks after each one: how far is the nearest office from this city? The walks of Approach 3 could then visit many cities again and again, and one pass isn't possible any more. For that I need a structure on the tree."

### Alternative: Ask a tree of centres for the nearest office

#### What I say out loud

> "I take a city in the middle of the tree, a centre, so that every part around it has at most half of the cities. I do the same in every part. So each city has at most 18 centres above it. For each centre I store the distance to its nearest office. A question about a city looks at its centres only."

#### Intuition

This is called **centroid decomposition**. How to find a middle city is the topic of [[cses-finding-a-centroid|Finding a Centroid]]. For Example 2, the centres form this new tree.

```mermaid title="The tree of centres for Example 2"
flowchart TD
    A["1: centre of all 9 cities"] --> C["3: centre of 2, 3, 4, 5"]
    A --> G["7: centre of 6, 7"]
    A --> I["9: centre of 8, 9"]
    C --> D["4"]
    C --> E["5: centre of 2, 5"]
    E --> B["2"]
    G --> F["6"]
    I --> H["8"]
```

Notice that city 2 is far down in this new tree, although it is next to city 1 in the real one. An edge here does not mean a road. It means "this centre was chosen first, then that one inside the remaining part".

Why does it help? Take any two cities v and x. There is a first centre that separates them, or that is one of them. The route from v to x goes through this centre c. So distance(v, x) = distance(v, c) + distance(c, x). It is enough to look at the centres above v.

#### Algorithm

1. Build the centres. For each part of the tree: walk through it, count subtree sizes, and find the lowest city with at least half of the part below it. Store for every city of the part its distance to this centre. Remove the centre, and handle each remaining part in the same way.
2. `near[c]` is the distance from centre c to the nearest office in its part, at first very large.
3. Question for v: the smallest value of `dist` to c + `near[c]`, over all centres c above v, including v itself.
4. New office at v: for all these centres, `near[c]` becomes the smaller one of `near[c]` and `dist` to c.
5. Use these two operations in the greedy rule of Approach 2: deepest city first.

#### Why it is correct

Let x be the office nearest to v. For the first centre c that separates them, `near[c]` is at most distance(c, x), so step 3 finds a value of at most distance(v, x). It never finds a smaller one: each value is the length of a real walk from v to c and on to some office, and no walk is shorter than the distance. So the answer is exact, and the greedy rule makes the same decisions as before.

**There are at most 18 levels:** each part has at most half of the cities of the part before it, and 2^17 < 200,000 < 2^18.

#### Dry run

Example 2, d = 4. A centre that is not listed has no office yet.

| City | Values from its centres | Nearest | What happens | `near` of the centres after |
|---|---|---|---|---|
| 4 | none | – | **office** | 4: 0, 3: 1, 1: 3 |
| 3 | 3: 0 + 1, 1: 2 + 3 | 1 | skip | |
| 5 | 3: 2 + 1, 1: 2 + 3 | 3 | skip | |
| 7 | 1: 2 + 3 | 5 | **office** | 7: 0, 1: 2 |
| 9 | 1: 2 + 2 | 4 | **office** | 9: 0, 1 stays 2 |
| 2 | 3: 1 + 1, 1: 1 + 2 | 2 | skip | |
| 6 | 7: 1 + 0, 1: 1 + 2 | 1 | skip | |
| 8 | 9: 1 + 0, 1: 1 + 2 | 1 | skip | |
| 1 | 1: 0 + 2 | 2 | skip | |

In the row for city 3, centre 1 gives 5: the way up to city 1 and back down. It is a real walk, but not the shortest one, and the minimum ignores it. The program prints `3` and `4 7 9`.

#### Java code

```java title="Alternative: ask a tree of centres for the nearest office"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 1 << 29;                         // no office known yet
    static int[] head, next, to;                            // the roads of each city
    static int[] parent;                                    // the neighbour on the way to city 1
    static int[] level, above;                              // the tree of centres
    static int[][] dist;                                    // dist[k][v]: from v to its centre of level k

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), d = read(in);
        readRoads(in, n);
        int[] order = levelOrder(n);
        buildCentres(n);

        int[] near = new int[n + 1];                        // from a centre to its nearest office
        Arrays.fill(near, FAR);
        StringBuilder cities = new StringBuilder();
        int offices = 0;
        for (int i = n - 1; i >= 0; i--) {                  // deepest level first
            int v = order[i], nearest = FAR;
            for (int c = v; c != 0; c = above[c]) nearest = Math.min(nearest, dist[level[c]][v] + near[c]);
            if (nearest < d) continue;
            offices++;
            cities.append(v).append(' ');
            for (int c = v; c != 0; c = above[c]) near[c] = Math.min(near[c], dist[level[c]][v]);
        }
        System.out.println(offices + "\n" + cities);
    }

    /** Takes the middle city of the tree as a centre, removes it, and does the same with each part. */
    static void buildCentres(int n) {
        level = new int[n + 1];
        Arrays.fill(level, -1);                             // -1: not a centre yet
        above = new int[n + 1];
        dist = new int[18][n + 1];                          // n <= 200,000 has at most 18 levels
        int[] queue = new int[n], from = new int[n + 1], size = new int[n + 1];
        int[] todo = new int[n + 1], todoAbove = new int[n + 1];
        int open = 1;
        todo[0] = 1;
        while (open > 0) {
            int start = todo[--open], up = todoAbove[open];
            int count = walk(start, queue, from, null);
            int centre = start;
            for (int i = count - 1; i >= 0; i--) {          // the lowest city with at least half below it
                int v = queue[i];
                size[v]++;                                  // the city itself; its children are already in
                if (2 * size[v] >= count) {
                    centre = v;
                    break;
                }
                size[from[v]] += size[v];
            }
            for (int i = 0; i < count; i++) size[queue[i]] = 0;
            level[centre] = up == 0 ? 0 : level[up] + 1;
            above[centre] = up;
            walk(centre, queue, from, dist[level[centre]]);
            for (int e = head[centre]; e != 0; e = next[e]) {
                if (level[to[e]] >= 0) continue;
                todo[open] = to[e];
                todoAbove[open++] = centre;
            }
        }
    }

    /** Visits the part of the tree around start, without the finished centres. Returns its size. */
    static int walk(int start, int[] queue, int[] from, int[] dist) {
        queue[0] = start;
        from[start] = 0;
        if (dist != null) dist[start] = 0;
        int count = 1;
        for (int i = 0; i < count; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                int w = to[e];
                if (w == from[v] || level[w] >= 0) continue;
                from[w] = v;
                if (dist != null) dist[w] = dist[v] + 1;
                queue[count++] = w;
            }
        }
        return count;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each road twice: once for each of its two cities. */
    static void readRoads(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** All cities, level by level from city 1. Also fills parent. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O(n log n).** Each city is in at most 18 parts, and each part is walked through twice, plus one pass for the sizes. Every question and every new office looks at up to 18 centres. For n = 200,000 that is up to 3.6 million for each kind of work. A single question costs O(log n), in any order.

#### Space complexity

**O(n log n)** for the distances: 18 · 200,001 `int` values, about 14 MB.

## 5. Comparison table

n = number of cities, d = smallest allowed distance, k = number of offices. No approach depends on chance. The two time columns differ where some trees are easier than others.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every set | O(2^n · n²) | O(2^n · n²) | O(n²) |
| 2. Deepest city first, walk around it | O(n + all cities on the walks) | O(n · k) | O(n) |
| 3. Stop a walk early | near O(n) for the random trees I tried | O(n · √n) | O(n) |
| 4. One pass from the bottom | O(n) | O(n) | O(n) |
| Alternative: tree of centres | O(n log n) | O(n log n) | O(n log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every set | Right by definition | Only up to about 20 cities | As a reference for tests |
| 2. Walk around each office | Shows the greedy rule in the shortest way | Visits the same cities for each office | To explain the rule and its proof |
| 3. Stop a walk early | One changed line makes it fast enough; works in any order | The time bound is hard to see | If you can't find the rule for closing offices |
| 4. One pass from the bottom | Linear and short | Closing an office needs a proof | The answer in an interview |
| Alternative: tree of centres | Answers "how far is the nearest office?" at any time | Much more code and memory | If offices are opened in any order, with questions in between |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Begin with the key fact and the greedy rule, because the pass only makes sense after it. If the rule for closing offices does not come to you, write Approach 3. It uses the same proof and is fast enough.

**Is it optimal?** Yes. A correct algorithm has to read essentially all roads in the worst case, so Ω(n) time is needed, and this one uses O(n).

**When another one is better in practice:** the tree of centres, if offices and questions come one after the other. Approach 3 can also answer such questions, but its time bound is only valid while the offices are at least d apart.

**Where to stop:** at Approach 4. Do not start with centroid decomposition for this problem. It is slower here, and there is much more that can go wrong.

## 7. Interview script: code it and test it

### What I say while coding

> "Three arrays hold the roads. Each road is stored twice, so `next` and `to` need 2n places. Entry 0 is unused, because 0 means the end of a chain."

> "`levelOrder` lists the cities by a BFS and fills `parent`. Read from the end, every child comes before its parent. No recursion, since a path could be 200,000 deep."

> "`FAR` is 2^29. It's larger than any distance and than d, and two of them still fit in an `int`."

> "First I decide about v itself. After this step every subtree has at least one office, so `near[v]` is less than d."

> "a and b are both measured from the parent. That's why b has the + 1."

> "If a + b is less than d, I close the office with the smaller number and keep the larger number. Otherwise I keep the smaller number."

> "I print with one `StringBuilder`. Printing each city on its own would be slow for 200,000 cities."

### Testing out loud

**A normal case, Example 2:** office 5 opens and is closed at city 2. 4, 7 and 9 stay. It prints `3`, `4 7 9`. The brute force found 3 as well. Correct.

**Example 1, d = 3:** 4 opens, and 5 opens. At city 3 the numbers are 1 and 1, the sum is 2 < 3, so 5 is closed again. City 1 gets the number 3, which is not less than d. So it becomes an office. It prints `2`, `1 4`. Correct.

**One city, n = 1:** the list has only city 1. Its number is `FAR`, so it opens. It reports to city 0, and nobody reads that. It prints `1`, `1`. Correct.

**d = 1, the tree of Example 1:** every number is at least 1 when it arrives at the parent, so every city opens an office. Two numbers of 1 add up to 2, so nothing is closed. It prints `5` and all cities. Correct.

**d = 200,000, the same tree:** 4 opens, 5 opens and is closed. The numbers 1, 2, 3 on the way up are all less than d. It prints `1`, `4`. Correct.

**A star, n = 5, d = 2, city 1 in the middle:** the four outer cities open. At city 1, each pair gives 1 + 1 = 2, which is allowed. City 1 has the number 1 and is skipped. It prints `4`, `2 3 4 5`. Correct.

**The same star with city 3 in the middle:** now city 1 is outside and is the root. 2, 4 and 5 open, city 3 is skipped, and city 1 gets the number 2, so it opens. It prints `4`, `1 2 4 5`. Correct: the choice of the root does not matter.

**The star with d = 3:** each new office meets 1 + 1 = 2 < 3 and is closed at once. It prints `1`, `2`. Correct.

**A path with n = 6, d = 5:** 6 opens, and the numbers go 1, 2, 3, 4, 5 up to city 1. 5 is not less than 5, so city 1 opens. It prints `2`, `1 6`. Correct.

**Official tests:** the site stores 7 CSES tests, all with n ≤ 10. All five programs on this page pass them. My own tests compare with a brute force for small trees, with a different calculation for larger ones, and include trees with 200,000 cities for Approaches 3, 4 and the alternative.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Tree, "at least d", print the cities, d larger than n |
| By hand | 4 min | Example 2, and why city 1 first is bad |
| Greedy rule and proof | 10 min | The key fact with its picture |
| Slow version | 3 min | Walk around each office, cost |
| One pass | 8 min | `near`, and what happens when two branches meet |
| Code | 8 min | Roads, order, the pass |
| Test | 4 min | Star with d = 2 and 3, one city |
| Challenges and follow-ups | 4 min | Ties, closing twice, weighted roads |

**Where the time should go:** into the key fact. With it you can defend every line. Without it, the program is a guess.

**If you get stuck:**

1. If you do not know which city to take first, solve a path and a star by hand. Both tell you to start at the ends.
2. If you cannot find the proof, say the exchange idea: "at most one office is in the way of the deepest city". Then look for a drawing that would break it.
3. If the pass confuses you, write Approach 3. It needs only the greedy rule.
4. If your number of offices is too small, check the conflict: do you close the nearer office and keep the larger number?

## 9. Interviewer challenges

### About the greedy rule

#### Why the deepest city? Why not any city at the end of a branch?

**What they are testing:** whether you know where the proof uses depth.

**How to reason:** find the step of the key fact in which "x is not deeper than s" is used. Then build a tree where it fails.

**What I say:** "A leaf that isn't the deepest one can be a mistake. Take the roads 1–2, 1–3, 2–4, 1–5, 5–6 with d = 4. City 3 is a leaf, and it's only 3 away from both 4 and 6. If I take 3, I get one office. But 4 and 6 are 4 apart, so two are possible. For the deepest city that can't happen: two offices that are both in its way would be too close to each other."

**Nuance:** the root is free. "Deepest" always means deepest for the chosen root. Another root can lead to other cities, but never to another number.

#### You close an office that you've opened. How do you know that you don't lose more later?

**What they are testing:** whether you can argue about a decision that is taken back.

**How to reason:** which cities could have become offices if the closed one had never been open?

**What I say:** "Suppose x is closed at p because of y. Between x and p, some cities were skipped because of x. Could one of them be an office now? No. Such a city is above x, so it's nearer to p than x is. And y was already too close to x. So y is too close to this city as well. Closing x doesn't open a gap."

**Nuance:** at each road at most one office is closed, and before that both had been counted. So the counter can go down, but never below 1 once the first office is open.

### About the code

#### After a conflict you store the larger number. Shouldn't `near` be a minimum?

**What they are testing:** whether you understand the most delicate line.

**How to reason:** which office does the smaller number belong to, and is it still there?

**What I say:** "The smaller number belongs to the office that I've closed. If I keep it, a city above may be skipped because of an office that doesn't exist. For the tree 1–2, 1–3, 3–4, 3–5, 5–6 with d = 4, this mistake gives 1 office instead of 2. And I don't need a second number for that branch: its other offices are at least d − a away, which is more than b."

**Nuance:** the program needs `who` only for printing. If the question were only "how many", `near` and a counter would be enough.

#### Why do you go through a list instead of using recursion?

**What they are testing:** whether you think of the call stack.

**How to reason:** how deep can the tree be?

**What I say:** "A path has 200,000 levels. A recursive function would have that many open calls, and Java's default stack is often too small for it. The BFS list gives me the same guarantee, children before parents, if I read it from the end."

**Nuance:** the list must come from a walk that starts at the root. Going through the numbers n, n − 1, …, 1 is not enough, because the numbers say nothing about the position in the tree.

## 10. Follow-up questions the interviewer might ask

**"The roads have different lengths."**
The proof only uses lengths of pieces of routes, so it stays. "Deepest" now means the largest length to the root. In the pass, b is `near[v]` + the length of the road, and the numbers need `long` if the total can exceed the `int` range. The order from the BFS is still right for the pass: children before parents. O(n) time and space.

**"Offices are opened one by one at given cities. After each one, tell me the distance from a given city to its nearest office."**
That is the tree of centres: O(log n) for a new office and O(log n) for a question, after O(n log n) preparation, with O(n log n) space.

**"Each city has a profit, and you want the largest total profit, not the largest number."**
The greedy rule fails, because one valuable city can be worth more than two others. Now the table must say, for each city v and each k, the best profit in the subtree if no office is nearer than k. That is a real table on the tree, O(n · d) states in the simple form. For d = 2 it is the classic question about a set without neighbours, as in [[nc-house-robber-iii|House Robber III]].

**"The roads form a general graph, not a tree."**
Then even d = 2 is a famous hard problem: the largest set of cities without a direct road between two of them (maximum independent set). No algorithm is known that is fast for all graphs. The proof breaks because there is no unique route.

**"You have k offices. How far apart can you place them?"**
If k offices fit with distance d, they also fit with d − 1. So binary search on d, and run this program for each value. O(n log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the cities by number, or from the top.** For Example 2, both give `1` office instead of `3` (verified). The CSES example does not show the mistake: both give 2.
- **Taking any leaf.** Only the deepest allowed city is safe. See the first challenge.
- **Believing that `near` alone is enough, without comparing branches.** If the check a + b < d is missing, the CSES example prints `3` and `1 4 5`, although 4 and 5 are only 2 apart (verified).
- **Closing the wrong office.** Keeping the one that is nearer to the parent blocks more cities above. For the roads 1–2, 1–3, 2–4, 1–5, 5–6 with d = 4, the program prints `1` instead of `2` (verified).

### Implementation mistakes

> [!MISTAKE] Keeping the smaller number after a conflict
> The smaller number belongs to the office that was closed. For the roads 1–2, 1–3, 3–4, 3–5, 5–6 with d = 4, the program then prints `1` and `6`. The answer is `2`, for example 2 and 6 (verified). The CSES example still comes out right, so it does not show this mistake.

- **`>` instead of `≥` in the test for a new office.** The CSES example gives `1` instead of `2` (verified).
- **Forgetting the + 1 for the road to the parent.** Then every office seems to be at the same place. Both examples give `1` (verified).
- **`Integer.MAX_VALUE` for "no office".** Adding to it overflows to a negative number. The program prints `0` offices for the CSES example (verified).
- **Leaving `near` filled with zeros.** Then no city ever opens an office. For the CSES example the counter ends at `-4` (verified).
- **Arrays of size n for the roads.** There are 2(n − 1) entries. The CSES example ends with an `ArrayIndexOutOfBoundsException` (verified).

## 12. Pattern recognition

**The pattern:** a greedy choice on a rooted tree, made from the deepest nodes upwards, with one number that each subtree reports to its parent.

**Signals in the problem statement:**

- "n − 1 roads" and "a unique route": the graph is a tree.
- Choose as many nodes as possible, or as few as possible, under a rule about distances.
- A choice influences only what is near, and a subtree is connected with the rest through one city.
- n is up to 2 · 10^5, so one or a few passes over the tree.

**Related problems in this list:**

- [[cses-tree-matching|Tree Matching]]: also a safe choice at the lowest leaves, with the same kind of exchange proof.
- [[cses-subordinates|Subordinates]]: the plain pass from the bottom, with the size of the subtree as the number.
- [[cses-finding-a-centroid|Finding a Centroid]]: the middle city that the alternative uses again and again.
- [[cses-tree-diameter|Tree Diameter]]: two branches meet at a node, and the sum of their depths matters.
- [[cses-nearest-shops|Nearest Shops]]: the distance to the nearest marked city in a general graph.

**Takeaway:** look for the node that hangs lowest. If at most one thing can be in its way, choose it and never look back.

## 13. 60-second revision card

**Key insight:** the deepest allowed city is always a safe office. Two cities that are too close to it, and not deeper, are too close to each other.

**Invariant:** when a city has been handled, the offices in its subtree are at least d apart, and `near` is the distance to the nearest of them.

**Complexity:** O(n) time and O(n) space.

**Code skeleton:**

```java title="Creating Offices, compact"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(new java.io.BufferedInputStream(System.in));
        int n = in.nextInt(), d = in.nextInt(), size = 1, offices = 0;
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int e = 1; e < 2 * n - 1; e += 2) {
            int a = in.nextInt(), b = in.nextInt();
            to[e] = b; next[e] = head[a]; head[a] = e;
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;
        }
        int[] parent = new int[n + 1], order = new int[n], near = new int[n + 1], who = new int[n + 1];
        java.util.Arrays.fill(near, 1 << 29);
        order[0] = 1;
        for (int i = 0; i < size; i++) {
            for (int e = head[order[i]]; e != 0; e = next[e]) {
                if (to[e] == parent[order[i]]) continue;
                parent[to[e]] = order[i];
                order[size++] = to[e];
            }
        }
        boolean[] office = new boolean[n + 1];
        for (int i = n - 1; i >= 0; i--) {
            int v = order[i], p = parent[v];
            if (near[v] >= d) { near[v] = 0; who[v] = v; office[v] = true; offices++; }
            int a = near[p], b = near[v] + 1;
            if (a + b < d) { office[a < b ? who[p] : who[v]] = false; offices--; }
            if (a + b < d ? a < b : b < a) { near[p] = b; who[p] = who[v]; }
        }
        StringBuilder out = new StringBuilder().append(offices).append('\n');
        for (int v = 1; v <= n; v++) if (office[v]) out.append(v).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- No conflict: keep the smaller number. Conflict: close the nearer office and keep the larger number.
- The test is `>= d` for a new office and `< d` for a conflict.
- `FAR` + `FAR` must fit in an `int`.
- Loops instead of recursion, and children before parents.

**What to say in one breath:** "I root the tree and go from the bottom to the top. Each city hears how far the nearest office below it is. If that's at least d, it becomes an office. If two branches meet and their distances add up to less than d, I close the office nearer to the meeting point, because the deeper one is the safe choice. An exchange argument shows that no solution has more offices, and the whole thing is linear."
