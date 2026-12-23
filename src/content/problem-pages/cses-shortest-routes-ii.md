---
problemId: cses-shortest-routes-ii
title: Shortest Routes II
source: cses
sourceUrl: https://cses.fi/problemset/task/1672
difficulty: medium
patterns: [graphs, floyd-warshall, shortest-paths]
relatedLessons: [a8-floyd-warshall, a8-dijkstra, a8-graph-representation, a11-2d-dp, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n cities and m roads. Each road connects two cities, has a length, and can be used in both directions. Then there are q questions. Each one names two cities a and b and asks for the length of the shortest route between them. Print one number per question, or `-1` if there is no route.

**Example 1** (the CSES example)

- Input: `4 3 5`, then the roads `1 2 5`, `1 3 9`, `2 3 3`, then the questions `1 2`, `2 1`, `1 3`, `1 4`, `3 2`.
- Output: `5`, `5`, `8`, `-1`, `3`, each on its own line.
- Why: from 1 to 3, the way over 2 has the length 5 + 3 = 8. That is shorter than the direct road with 9. City 4 has no road.

**Example 2** (an extra example)

- Input: `5 6 5`, then the roads `1 2 9`, `1 4 1`, `4 3 1`, `3 2 1`, `2 4 8`, `3 4 6`, then the questions `1 2`, `2 1`, `4 2`, `3 3`, `1 5`.
- Output: `3`, `3`, `2`, `0`, `-1`.
- Why: the shortest route from 1 to 2 is 1, 4, 3, 2. There are two roads between 3 and 4, and only the shorter one matters. You are in city 3 already, so the route from 3 to 3 has the length 0.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500, 1 ≤ m ≤ n², and 1 ≤ q ≤ 10^5.
- 1 ≤ a, b ≤ n, and 1 ≤ c ≤ 10^9 for the length c of a road.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Compare the size of n with the size of q before you choose a method.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the table of all distances for Example 2 by hand.
3. Say a first solution and count its steps for n = 500, m = 250,000 and q = 100,000.
4. How many different questions are there?
5. Write the code. Test two roads between the same cities, and a question with a = b.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> With 500 cities, there are only 250,000 pairs. Could you prepare the answers to all questions before you read the first one?

> [!HINT] Hint 2: the kind of tool you need
> Take a table with the direct roads. Now allow city 1 as a place to pass through. Which entries can get smaller? Then allow city 2 as well, and so on.

> [!HINT] Hint 3: almost the whole plan
> Fill a table: 0 on the diagonal, the shortest direct road between two cities, infinity everywhere else. Then use three loops. The outer one is the newly allowed city k, the two inner ones are the start i and the goal j. The entry (i, j) becomes the smaller one of itself and (i, k) + (k, j). After that, each question is one look into the table.

**Check yourself before revealing the walkthrough**

- [ ] My answers for Example 2 are 3, 3, 2, 0, −1
- [ ] It does not matter which of two roads between the same cities comes last
- [ ] A question with a = b gives 0, also for a city without roads
- [ ] My distances can hold 499 · 10^9
- [ ] I counted the steps of my solution for the largest input

## 3. Interview script: understand the problem (≈3 min)

**Me:** Two-way roads with lengths, and many questions about shortest routes. Do I know all questions in advance?

**Interviewer:** You can read them all, but does that help you?

**Me:** Perhaps not. The numbers tell me more. There are up to 100,000 questions, but only 500 cities. So the work per question should be tiny, and I can afford work for the network as a whole. Can there be several roads between the same two cities?

**Interviewer:** Yes. m can be as large as n², and the statement doesn't forbid it.

**Me:** Then I keep the shortest one. Can a road lead from a city to itself?

**Interviewer:** That isn't excluded either.

**Me:** It never helps, because all lengths are positive. And a question with the same city twice?

**Interviewer:** Possible. What is the answer?

**Me:** 0, since I'm there already. Let me draw the second example.

```mermaid title="Example 2: roads with their lengths; city 5 has none"
flowchart LR
    A((1)) ---|9| B((2))
    A ---|1| D((4))
    D ---|1| C((3))
    C ---|1| B
    B ---|8| D
    C ---|6| D
    E((5))
```

**Me:** From 1 to 2 the direct road has the length 9. Over 4 it is 1 + 8 = 9 too. Over 4 and 3 it is 1 + 1 + 1 = 3. So the best route passes through two other cities. City 5 is alone, so every question about it gives −1, except from 5 to 5.

Cities and roads form an **undirected graph** with **weights**: a road counts in both directions. Asking for the distance between any two vertices is the **all pairs shortest path** problem. The basics are in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 500 | A table for all pairs has 250,000 entries. n³ is 1.25 · 10^8. |
| m ≤ n² = 250,000 | The network can be dense, and it can have several roads between two cities. |
| q ≤ 10^5 | A question must cost next to nothing. |
| 1 ≤ c ≤ 10^9 | All lengths are positive. A route can have the length 499 · 10^9, so I need `long`. |
| 1 ≤ a, b ≤ n, also for questions | a = b is possible for roads and for questions. |
| Time limit 1 s | 1.25 · 10^8 steps are close to the limit. The inner loop must be small. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Several roads between two cities | I take the minimum when I fill the table. |
| A road from a city to itself | It must not change the 0 on the diagonal. |
| A question with a = b | The answer is 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same question can come twice | The statement does not exclude it. With a table, it doesn't matter. |

### Edge cases I will keep in mind

- One city and a road to itself: `1 1 1` / `1 1 7` / `1 1`, answer 0.
- A road to itself next to a normal one: `2 2 2` / `1 1 5` / `1 2 3` / `1 1` / `2 1`, answers 0 and 3.
- Several roads, and the shortest is not the last: `2 3 1` / `1 2 4` / `2 1 2` / `1 2 6` / `1 2`, answer 2.
- A city without roads: `3 1 3` / `1 2 1` / `3 3` / `3 1` / `1 2`, answers 0, −1 and 1.
- Large lengths: `5 4 1` with four roads of 10^9 in a line and the question `1 5`, answer 4,000,000,000.

## 4. Think out loud: from first idea to best solution

> "One question is a normal shortest path search. But 100,000 searches are too many. They have only 500 different starts, so 500 searches give all answers. Then I ask whether 500 separate searches are the best way to fill a table. They don't share anything: the search from 1 learns the way from 4 to 2, and the search from 4 finds it again. A method that fills the whole table together could avoid that."

### Approach 1: One search per question (too slow)

#### What I say out loud

> "All lengths are positive, so I use Dijkstra's algorithm. For a question a, b, I start at a and always go on from the nearest city that is not finished. When b comes out, I know its distance and stop. If b never comes out, the answer is −1."

#### Intuition

[[a8-dijkstra|Dijkstra's algorithm]] visits the cities in the order of their distance from the start. The page [[cses-shortest-routes-i|Shortest Routes I]] explains it in full, so here is only the short version. A heap holds pairs of distance and city. The smallest one comes out first, and its distance is final, since every other way would have to go through something that is at least as far away.

A city can be in the heap several times, with different distances. When an old entry comes out later, its distance is larger than the stored one, and I skip it. This is called **lazy deletion**.

#### Algorithm

1. Store each road in the lists of both cities.
2. For each question: set all distances to infinity, the one of a to 0, and put (0, a) into the heap.
3. Take out the smallest entry. Skip it if it is outdated. If its city is b, this is the answer.
4. Otherwise try all roads of this city. If a neighbour gets a shorter distance, store it and add an entry.
5. If the heap is empty, the answer is −1.

#### Why it is correct

When a city comes out with its stored distance, no shorter way exists: a different way would first leave the finished cities at some city with an entry that is not smaller, and all roads after it add something positive. So the answer for b is right at the moment when it comes out. If b never comes out, no chain of roads leads to it.

#### Dry run

Example 2.

| Question | Cities that come out, with their distances | Answer |
|---|---|---|
| 1 2 | 1 at 0, 4 at 1, 3 at 2, 2 at 3 | 3 |
| 2 1 | 2 at 0, 3 at 1, 4 at 2, 1 at 3 | 3 |
| 4 2 | 4 at 0, 1 at 1, 3 at 1, 2 at 2 | 2 |
| 3 3 | 3 at 0 | 0 |
| 1 5 | 1 at 0, 4 at 1, 3 at 2, 2 at 3, then the heap is empty | −1 |

The first and the last question start with the same four steps. The program does not remember them.

#### Java code

```java title="Approach 1: one search per question (only for small inputs)"
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

public class Main {
    static final long INF = Long.MAX_VALUE;                 // no route known

    public static void main(String[] args) throws IOException {
        FastReader in = new FastReader();
        int n = in.nextInt(), m = in.nextInt(), q = in.nextInt();
        List<List<int[]>> roads = new ArrayList<>();        // roads.get(a) holds {b, length}
        for (int i = 0; i <= n; i++) roads.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = in.nextInt(), b = in.nextInt(), c = in.nextInt();
            roads.get(a).add(new int[] {b, c});
            roads.get(b).add(new int[] {a, c});             // two-way road
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = in.nextInt(), b = in.nextInt();
            long d = distanceBetween(a, b, roads);          // a whole search for one number
            out.append(d == INF ? -1 : d).append('\n');
        }
        System.out.print(out);
    }

    /** Length of the shortest route from a to b, or INF (Dijkstra with a heap). */
    static long distanceBetween(int a, int b, List<List<int[]>> roads) {
        long[] dist = new long[roads.size()];
        Arrays.fill(dist, INF);
        dist[a] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {0, a});                        // {distance, city}
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > dist[u]) continue;                 // outdated entry: skip it
            if (u == b) return top[0];                      // this distance is final
            for (int[] road : roads.get(u)) {
                long d = top[0] + road[1];
                if (d < dist[road[0]]) {
                    dist[road[0]] = d;
                    heap.add(new long[] {d, road[0]});
                }
            }
        }
        return INF;
    }

    /** Reads whitespace-separated positive numbers from System.in in blocks of bytes. */
    static final class FastReader {
        private final InputStream in = System.in;
        private final byte[] buffer = new byte[1 << 16];
        private int size, at;

        private int read() throws IOException {
            if (at == size) {
                size = in.read(buffer, 0, buffer.length);
                at = 0;
                if (size <= 0) return -1;
            }
            return buffer[at++];
        }

        int nextInt() throws IOException {
            int c = read();
            while (c <= ' ') c = read();
            int value = 0;
            while (c > ' ') {
                value = 10 * value + (c - '0');
                c = read();
            }
            return value;
        }
    }
}
```

`Scanner` would be too slow for this input: there can be up to 950,000 numbers. So `FastReader` reads blocks of bytes and builds the numbers itself. All answers go into one `StringBuilder`, which is printed once.

#### Time complexity

**O(q · m log m) in the worst case.** One search looks at each road at most twice, once from each side. It adds at most one heap entry per look, and each entry costs a logarithm.

I counted for 500 cities, 250,000 random roads and 1,000 questions: 242,974,945 looks at roads. So for 100,000 questions, it is about 2.4 · 10^10. That is minutes by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the lists, the distances and the heap.

#### The bridge to the next approach

> "100,000 questions, but only 500 possible starts. So on average, 200 questions have the same start, and I repeat the same search 200 times. If I don't stop at b, one search from a finds the distances to all cities. That's a complete row of the table 'distance from a to b'. I run it once per city and keep the rows."

### Approach 2: One search per city

#### What I say out loud

> "I run Dijkstra from every city and store its array of distances as a row of a table. That's 500 searches, no matter how many questions come. Then each question is one look into the table."

#### Intuition

The table for Example 2:

```text
          to 1  2  3  4  5
from 1       0  3  2  1  -
from 2       3  0  1  2  -
from 3       2  1  0  1  -
from 4       1  2  1  0  -
from 5       -  -  -  -  0
```

Notice that it is symmetric, because all roads are two-way. The distance from 1 to 2 is the same as from 2 to 1.

This is a common trade: more work before the first question, almost none per question. It pays as soon as there are more questions than cities.

#### Algorithm

1. Store each road in the lists of both cities.
2. For each city a: run Dijkstra from a until the heap is empty, and keep the distances as row a.
3. For each question, read the entry in row a and column b. Print −1 for infinity.

#### Why it is correct

Each row is the result of a correct search. It contains the distance to every city that can be reached, and infinity for the others.

#### Dry run

Example 2.

| Search from | Distances to 1, 2, 3, 4, 5 | Used for the question |
|---|---|---|
| 1 | 0, 3, 2, 1, none | 1 2 → 3, and 1 5 → −1 |
| 2 | 3, 0, 1, 2, none | 2 1 → 3 |
| 3 | 2, 1, 0, 1, none | 3 3 → 0 |
| 4 | 1, 2, 1, 0, none | 4 2 → 2 |
| 5 | none, none, none, none, 0 | |

#### Java code

```java title="Approach 2: one search per city"
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

public class Main {
    static final long INF = Long.MAX_VALUE;                 // no route known

    public static void main(String[] args) throws IOException {
        FastReader in = new FastReader();
        int n = in.nextInt(), m = in.nextInt(), q = in.nextInt();
        List<List<int[]>> roads = new ArrayList<>();        // roads.get(a) holds {b, length}
        for (int i = 0; i <= n; i++) roads.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = in.nextInt(), b = in.nextInt(), c = in.nextInt();
            roads.get(a).add(new int[] {b, c});
            roads.get(b).add(new int[] {a, c});             // two-way road
        }

        long[][] dist = new long[n + 1][];                  // row a: all distances from city a
        for (int a = 1; a <= n; a++) dist[a] = distancesFrom(a, roads);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            long d = dist[in.nextInt()][in.nextInt()];
            out.append(d == INF ? -1 : d).append('\n');
        }
        System.out.print(out);
    }

    /** Shortest distances from s to all cities (Dijkstra with a heap). */
    static long[] distancesFrom(int s, List<List<int[]>> roads) {
        long[] dist = new long[roads.size()];
        Arrays.fill(dist, INF);
        dist[s] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {0, s});                        // {distance, city}
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > dist[u]) continue;                 // outdated entry: skip it
            for (int[] road : roads.get(u)) {
                long d = top[0] + road[1];
                if (d < dist[road[0]]) {
                    dist[road[0]] = d;
                    heap.add(new long[] {d, road[0]});
                }
            }
        }
        return dist;
    }

    /** Reads whitespace-separated positive numbers from System.in in blocks of bytes. */
    static final class FastReader {
        private final InputStream in = System.in;
        private final byte[] buffer = new byte[1 << 16];
        private int size, at;

        private int read() throws IOException {
            if (at == size) {
                size = in.read(buffer, 0, buffer.length);
                at = 0;
                if (size <= 0) return -1;
            }
            return buffer[at++];
        }

        int nextInt() throws IOException {
            int c = read();
            while (c <= ' ') c = read();
            int value = 0;
            while (c > ' ') {
                value = 10 * value + (c - '0');
                c = read();
            }
            return value;
        }
    }
}
```

#### Time complexity

**O(n · m log m + q) in the worst case.** There are n searches.

How much is that? For 500 cities and 250,000 roads I counted exactly 250,000,000 looks at roads: 500 searches, and each road from both sides. With random lengths, only 1,617,341 entries went into the heaps. So the looks at the roads dominate, and they jump around in memory through lists and small arrays. That is risky for a limit of one second.

For a sparse network it is very good: with 1,000 roads I counted 1,000,000 looks and 329,412 entries.

#### Space complexity

**O(n² + m)**: the table with 250,000 numbers of 8 bytes, about 2 MB, and the lists of roads.

#### The bridge to the next approach

> "In a dense network, 250,000 roads are used 1,000 times. Many of them are useless: there are only about 125,000 pairs of cities, so many roads have a shorter twin. I could keep the shortest road per pair in a table. If I have the roads in a table anyway, can I work directly on this table?
>
> The entry (i, j) is the direct road at first. A better route goes through some other city k. If I knew the final distances from i to k and from k to j, I'd add them. But I don't know them yet, and that sounds like going round in circles. I need an order in which things become final. What if I limit the cities in the middle? First none, then only city 1, then 1 and 2, and so on. That's something that grows step by step."

### Approach 3: Floyd-Warshall (recommended)

#### What I say out loud

> "I start with the table of direct roads. Then I allow the cities one after the other as stopovers. When city k becomes allowed, I ask for every pair i, j: is it shorter to go from i to k and then from k to j? Both parts only use stopovers that were allowed before, so I know them. After all cities are allowed, the table holds the shortest distances."

#### Intuition

Think of the cities as airports that open one after the other. At the beginning, you can only use direct connections. When airport k opens, a trip from i to j can be shortened by changing in k. It is enough to check that one change, because the two halves are already as short as possible with the airports that were open before.

This is the **[[a8-floyd-warshall|Floyd-Warshall algorithm]]**, a [[a11-2d-dp|dynamic programming]] method on a table. The page [[nc-course-schedule-iv|Course Schedule IV]] uses the same three loops for a yes/no question: "can I get from i to j?"

```text
the best route from i to j, if the stopovers 1..k are allowed

        without k:   i ------------------------> j     table[i][j]

        with k:      i --------> k --------> j         table[i][k]
                      only 1..k-1   only 1..k-1        + table[k][j]
```

Notice that k appears only once in the second picture. Visiting k twice would be a detour, since all lengths are positive.

**Why must k be the outer loop?** The two halves must be final for the stopovers 1 to k − 1 before city k is used. So *all* pairs have to finish step k − 1 before *any* pair starts step k. If k is the inner loop, the pair (1, 2) is worked on once, at the very beginning. It tries all k, but the entries (1, 3) and (4, 2) have not been improved yet. In Example 2, this version finds 9 for the way from 1 to 2, and the right answer is 3 (I ran it). In Example 1, it gives the right answers by luck.

#### Algorithm

1. Fill a table with infinity, and put 0 on the diagonal.
2. For each road a, b, c: set the entries (a, b) and (b, a) to the smaller one of the old value and c.
3. For k from 1 to n, for i from 1 to n, for j from 1 to n: if `dist[i][k] + dist[k][j] < dist[i][j]`, store the sum.
4. For each question, print the entry, or −1 if it is infinity.

#### Why it is correct

**Invariant:** after step k, `dist[i][j]` is the length of the shortest route from i to j whose stopovers are all in 1..k.

- **Start:** with no stopovers allowed, only direct roads count, or staying where you are.
- **Step:** take the shortest route with stopovers in 1..k. If k is not on it, the old entry is right. If k is on it, it is there once. The part before it and the part after it have stopovers in 1..k − 1 only. So their lengths are `dist[i][k]` and `dist[k][j]` from the step before.
- **One table is enough:** in step k, the row k and the column k do not change. The offer for (i, k) would be `dist[i][k] + dist[k][k]`, and the diagonal is 0. So it does not matter whether I read them before or after the others are updated.
- **End:** after step n, all cities are allowed, so the entries are the true distances. An entry is still infinity only if no route exists.

**The 20-second version to say to the interviewer:**

> "After step k, the table has the shortest routes that only pass through cities 1 to k. When I add city k, a route either doesn't use it, or it goes once through it, and then it splits into two parts I already know. After n steps every city is allowed. That's n cubed, 125 million small steps, and each question is one look."

#### Dry run

Example 2. The table is symmetric, so I show only the pairs with i < j. City 5 has no roads and stays at infinity.

| Step | New offers that are accepted | (1,2) | (1,3) | (1,4) | (2,3) | (2,4) | (3,4) |
|---|---|---|---|---|---|---|---|
| start | direct roads; 3–4 keeps 1, not 6 | 9 | – | 1 | 1 | 8 | 1 |
| k = 1 | none: 2–1–4 is 10, not better than 8 | 9 | – | 1 | 1 | 8 | 1 |
| k = 2 | 1–2–3 is 9 + 1 = 10 | 9 | 10 | 1 | 1 | 8 | 1 |
| k = 3 | 2–3–4 is 1 + 1 = 2 | 9 | 10 | 1 | 1 | 2 | 1 |
| k = 4 | 1–4–2 is 1 + 2 = 3, and 1–4–3 is 1 + 1 = 2 | 3 | 2 | 1 | 1 | 2 | 1 |
| k = 5 | none | 3 | 2 | 1 | 1 | 2 | 1 |

Look at k = 4: the route from 1 to 2 has two stopovers, 4 and 3. It is found with one addition, because the entry (4, 2) already contains the way over 3 from the step before. The answers are 3, 3, 2, 0, −1.

#### Java code

```java title="Approach 3: Floyd-Warshall (recommended)"
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

public class Main {
    static final long INF = Long.MAX_VALUE / 4;             // INF + INF still fits into a long

    public static void main(String[] args) throws IOException {
        FastReader in = new FastReader();
        int n = in.nextInt(), m = in.nextInt(), q = in.nextInt();
        long[][] dist = new long[n + 1][n + 1];
        for (int i = 1; i <= n; i++) {
            Arrays.fill(dist[i], INF);
            dist[i][i] = 0;                                 // you are there already
        }
        for (int i = 0; i < m; i++) {
            int a = in.nextInt(), b = in.nextInt(), c = in.nextInt();
            dist[a][b] = Math.min(dist[a][b], c);           // keep the shortest of several roads
            dist[b][a] = dist[a][b];                        // two-way road
        }

        for (int k = 1; k <= n; k++) {                      // k is the new stopover: outer loop
            long[] fromK = dist[k];
            for (int i = 1; i <= n; i++) {
                long toK = dist[i][k];
                if (toK == INF) continue;                   // k cannot help city i
                long[] row = dist[i];
                for (int j = 1; j <= n; j++) {
                    if (toK + fromK[j] < row[j]) row[j] = toK + fromK[j];
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            long d = dist[in.nextInt()][in.nextInt()];
            out.append(d == INF ? -1 : d).append('\n');
        }
        System.out.print(out);
    }

    /** Reads whitespace-separated positive numbers from System.in in blocks of bytes. */
    static final class FastReader {
        private final InputStream in = System.in;
        private final byte[] buffer = new byte[1 << 16];
        private int size, at;

        private int read() throws IOException {
            if (at == size) {
                size = in.read(buffer, 0, buffer.length);
                at = 0;
                if (size <= 0) return -1;
            }
            return buffer[at++];
        }

        int nextInt() throws IOException {
            int c = read();
            while (c <= ' ') c = read();
            int value = 0;
            while (c > ' ') {
                value = 10 * value + (c - '0');
                c = read();
            }
            return value;
        }
    }
}
```

**`long` and infinity.** The longest shortest route has 499 roads of 10^9, so about 5 · 10^11. An `int` ends at about 2.1 · 10^9. For infinity I need a number that is larger than every distance, and two of them must fit into a `long` when I add them. `Long.MAX_VALUE / 4` is about 2.3 · 10^18, so both are true. With `Long.MAX_VALUE` itself, infinity plus something wraps around to a negative number. This would look like a very short route: without the check `toK == INF`, Example 2 then prints 5, 7, 4, −10 and −9223372036854775807.

With my value for infinity, the check is not needed for a correct result. It skips a whole row when city i cannot reach k.

#### Time complexity

**O(n³ + m + q).** The three loops make n · n · n = 1.25 · 10^8 inner steps for n = 500. Reading the roads takes m steps, and each question one look. In my largest random test I counted 124,966,000 inner steps. It is a little less than n³, because some rows are skipped at the beginning.

Is this fast enough for one second? By the rough guide of 10^8 simple steps per second, it is on the edge. But each step here is as small as a step can be: one addition and one comparison, on two arrays that are read from left to right. That is why I take the row `dist[i]`, the row `dist[k]` and the value `dist[i][k]` out of the inner loop.

I measured it once: 500 cities, 250,000 roads and 100,000 questions on my laptop with Java 17, five runs of the whole program, including the start of Java and reading the input. Each took about 0.3 seconds. The program of Approach 2 took about 1.25 seconds on the same file. The judge's computer will give other numbers.

#### Space complexity

**O(n²)**: one table with 501 · 501 `long` values, about 2 MB. The roads themselves are not stored. That is a difference to the other two approaches.

## 5. Comparison table

n = cities, m = roads, q = questions. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One search per question | O(q · m log m) | O(q · m log m), over 10^10 looks | O(n + m) |
| 2. One search per city | O(n · m log m + q) | O(n · m log m + q), 2.5 · 10^8 looks at roads | O(n² + m) |
| 3. Floyd-Warshall | O(n³ + m + q) | O(n³ + m + q), 1.25 · 10^8 inner steps | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One search per question | No table; stops early | Repeats the same searches | A few questions in a large network |
| 2. One search per city | Very good for sparse networks | Slow for dense ones; needs positive lengths | Many cities, few roads, all pairs |
| 3. Floyd-Warshall | Five lines; ignores the number of roads; also works with negative lengths if there is no negative cycle | Always n³, even for few roads | Up to about 500 cities, all pairs: the answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The limit n ≤ 500 is made for it, and there is little that can go wrong.

**Is it optimal?** For dense networks, no method is known that is faster than n³ by a factor of n to some fixed power. For practical purposes this is the standard. For sparse networks, Approach 2 is better.

**When another one is better in practice:** for 5,000 cities with 10,000 roads, n³ would be 1.25 · 10^11 steps. Approach 2 needs about 10^8 looks at roads there, plus the heap operations.

**Where to stop:** once the inner loop works on local arrays. The table is symmetric, so half of the inner steps could be saved. I would mention that and leave it.

## 7. Interview script: code it and test it

### What I say while coding

> "Infinity is a quarter of the largest `long`, so I can add two of them without overflow."

> "The diagonal gets 0 before I read the roads. A road from a city to itself then has no effect, because I take the minimum."

> "For each road I set both directions, and I keep the shorter length if there is one already."

> "k is the outer loop. I say it out loud: first the city in the middle, then all pairs."

> "I take the rows out of the inner loop. So the inner loop is one addition and one comparison."

### Testing out loud

**Example 1 (normal case):** the table starts with (1,2) = 5, (1,3) = 9, (2,3) = 3. For k = 1, the way 2–1–3 is 14, not better than 3. For k = 2, the way 1–2–3 is 8, so (1,3) becomes 8. k = 3 and k = 4 change nothing. It prints 5, 5, 8, −1, 3. Correct.

**One city:** `1 1 1` / `1 1 7` / `1 1`. The diagonal has 0, and the road with 7 is not shorter. It prints 0. Correct.

**A road to itself next to a normal one:** `2 2 2` / `1 1 5` / `1 2 3` / `1 1` / `2 1`. It prints 0 and 3. Correct.

**Several roads:** `2 3 1` / `1 2 4` / `2 1 2` / `1 2 6` / `1 2`. The entry goes 4, 2, and stays 2. It prints 2. Correct.

**A city without roads:** `3 1 3` / `1 2 1` / `3 3` / `3 1` / `1 2`. Row 3 has 0 on the diagonal and infinity elsewhere. It prints 0, −1 and 1. Correct.

**Large lengths:** four roads of 10^9 in a line. It prints 4000000000. Correct.

**Official tests:** all three programs give the right answers for the 7 CSES tests stored with this site, which are small ones. My own largest tests have 500 cities, up to 250,000 roads and 100,000 questions. Approach 1 did not run on those: it only gets inputs where questions times roads is at most 2,000,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Several roads, a = b, no route |
| First ideas | 6 min | A search per question, then per city, with counts |
| Floyd-Warshall | 9 min | Stopovers 1..k, the invariant, why k is outside |
| Code | 8 min | Table, three loops, questions |
| Trace | 5 min | Example 2 with k = 3 and k = 4 |
| Challenges and follow-ups | 12 min | Loop order, one table, printing the route |
| Reserve | 2 min | |

**Where the time should go:** into the invariant. The code has five important lines, and many candidates know them by heart. Being able to say what the table means after step k is what counts.

**If you get stuck:**

1. If you can't remember the loops, write Approach 2. It is a complete solution for sparse networks.
2. If you're not sure about the order of the loops, ask: which entries must be ready before I use city k?
3. If a result is wrong, print the table after each k for four cities and compare it with the invariant.

## 9. Interviewer challenges

### About the loops

#### What goes wrong if k is the inner loop?

**What they are testing:** whether you understand the algorithm or remember its shape.

**How to reason:** look at the first pair that is worked on. What does the table contain at that moment?

**What I say:** "Then each pair gets its turn once, and it uses entries that are not ready. For the pair (1, 2) in Example 2, the entry (4, 2) is still 8, because the way over 3 has not been found. So 1 + 8 = 9 is no improvement, and the pair stays at 9. The right answer is 3. With k outside, (4, 2) becomes 2 in step 3, before it is used in step 4."

**Nuance:** the order of the two inner loops does not matter for the result. And the wrong version is right on many small examples, so it can pass a quick test.

#### You overwrite the table while you read from it. Why is that fine?

**What they are testing:** the difference between the formula with two tables and the code with one.

**How to reason:** which entries does step k read? Can step k change them?

**What I say:** "Step k reads only the row k and the column k. The offer for the entry (i, k) is (i, k) plus (k, k), and (k, k) is 0. So it never gets smaller during step k. The same is true for the row. All other entries are written, but no one reads them for an addition in this step."

**Nuance:** this needs a diagonal that is not negative. With a negative cycle, the diagonal gets negative, and the numbers are no distances any more.

### About the limits

#### 1.25 · 10^8 steps in one second: are you sure?

**What they are testing:** if you can judge a bound that is close to the limit.

**How to reason:** not all steps cost the same. Ask what one step does and how it moves through memory.

**What I say:** "The rough guide says it is on the edge, so I look at the step itself. It is one addition and one comparison on neighbouring numbers in two arrays. There is no list, no object, and no jump in memory. That's the cheapest kind of loop. My test took about 0.3 seconds for the whole program. If it were too slow, I'd use the symmetry and compute only j < i, which halves the work."

**Nuance:** with the half table, I must read (i, k) and (k, j) from the half that is filled. That needs a mirrored write or a swap of the indices.

#### Why not run Dijkstra 500 times? It has the better bound for sparse networks.

**What they are testing:** whether you choose by the limits given.

**How to reason:** put m = n² into both bounds.

**What I say:** "Here m can be 250,000. Then the searches look at 500 · 500,000 = 2.5 · 10^8 road ends, twice as many steps as Floyd-Warshall, and each one is more expensive. If the limits were 5,000 cities and 10,000 roads, I'd choose Dijkstra."

**Nuance:** first reducing the several roads between two cities to the shortest one halves the looks at least. A Dijkstra version without a heap, with O(n²) per start, also gets to O(n³) in total. It has no advantage over three loops.

## 10. Follow-up questions the interviewer might ask

**"Print the route, not only its length."**
Keep a second table with the next city on the way from i to j. When the way over k wins, copy the entry of (i, k). Then follow the entries. O(n²) more space, and a question costs as much as its route is long.

**"The roads are one-way."**
Fill only the entry (a, b). The three loops stay the same. O(n³) time, O(n²) space.

**"A new road is added, and the questions go on."**
For a new road between a and b with the length c, check for each pair whether i–a–b–j or i–b–a–j is shorter. That is O(n²) per road, and not a new run of n³. Removing a road is much harder, because you don't know which entries used it.

**"Cities become available one after the other."**
That is what the outer loop does. Take the cities in this order as k, and answer the questions between the steps, as long as both cities of the question are open. O(n³ + q) time.

**"Some lengths are negative."**
With two-way roads, a single negative road is already a negative cycle: go there and back again and again. With one-way roads, Floyd-Warshall still works if there is no negative cycle. A negative number on the diagonal shows that there is one. See [[cses-cycle-finding|Cycle Finding]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Choosing by the size of one search.** One Dijkstra run is fast. 100,000 of them are not.
- **Thinking that k is a stopover "in the middle" of the route.** It is only the newest one that is allowed. The route may have others before and after it.
- **Forgetting that several roads exist between two cities.** The input can have 250,000 roads, and there are only 124,750 pairs of different cities.

### Implementation mistakes

> [!MISTAKE] The wrong loop order
> With k as the inner loop, Example 2 prints 9, 9, 2, 0, −1 instead of 3, 3, 2, 0, −1 (verified). Example 1 comes out right with the same bug, so it does not warn you.

- **Keeping the last road instead of the shortest.** Example 2 then prints 8, 8, 7, 0, −1 (verified), because the road 3–4 with the length 6 replaces the one with 1.
- **Not setting the diagonal to 0.** The question `3 3` in Example 2 then gives 2, there and back again (verified).
- **Filling only one direction.** Example 2 then gives −1 for the question `2 1` (verified).
- **Infinity that is too large.** `Long.MAX_VALUE` plus a length wraps around to a negative number.
- **Printing infinity.** The output for "no route" is −1.
- **Slow input.** Up to 950,000 numbers have to be read. `Scanner` is not made for that.

## 12. Pattern recognition

**The pattern:** shortest distances between all pairs, with a table and one more allowed stopover per step.

**Signals in the problem statement:**

- Many questions about pairs, and a network that doesn't change.
- n is at most about 500, and the number of edges can be large.
- "For each pair", "between any two".
- Points that become available one after the other.

**Related problems in this list:**

- [[nc-course-schedule-iv|Course Schedule IV]]: the same loops with yes and no instead of lengths.
- [[cses-shortest-routes-i|Shortest Routes I]]: one start, but 10^5 cities, so Dijkstra's algorithm.
- [[nc-network-delay-time|Network Delay Time]]: one start in a small network.
- [[cses-high-score|High Score]]: one start and negative values, with Bellman-Ford.

**Takeaway:** if n is about 500 and you need all pairs, think of three loops, with the stopover outside.

## 13. 60-second revision card

**Key insight:** a shortest route with the stopovers 1..k either avoids k, or it passes k once and splits into two parts that are known already.

**Invariant:** after step k, the table holds the shortest lengths with stopovers in 1..k only.

**Complexity:** O(n³ + m + q) time, O(n²) space.

**Code skeleton:**

```java title="Shortest Routes II with Floyd-Warshall"
import java.io.IOException;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static StreamTokenizer in;

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;                               // exact: all numbers are below 2^53
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)));
        int n = next(), m = next(), q = next();
        final long inf = Long.MAX_VALUE / 4;
        long[][] dist = new long[n + 1][n + 1];
        for (int i = 1; i <= n; i++) {
            Arrays.fill(dist[i], inf);
            dist[i][i] = 0;
        }
        for (int i = 0; i < m; i++) {
            int a = next(), b = next(), c = next();
            dist[a][b] = dist[b][a] = Math.min(dist[a][b], c);
        }
        for (int k = 1; k <= n; k++) {                      // the stopover is outside
            for (int i = 1; i <= n; i++) {
                long toK = dist[i][k];
                for (int j = 1; j <= n; j++) dist[i][j] = Math.min(dist[i][j], toK + dist[k][j]);
            }
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            long d = dist[next()][next()];
            out.append(d == inf ? -1 : d).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- k is the outer loop.
- The minimum of several roads, in both directions.
- 0 on the diagonal.
- `long`, and an infinity that can be added to itself.
- −1 for "no route".

**What to say in one breath:** "I fill a table with the shortest direct roads, 0 on the diagonal and infinity elsewhere. Then I allow the cities as stopovers one by one, with k as the outer loop, and take the minimum of the old entry and the way over k. That's 1.25 · 10^8 small steps for 500 cities, and each question is one look."
