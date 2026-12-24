---
problemId: cses-graph-paths-ii
title: Graph Paths II
source: cses
sourceUrl: https://cses.fi/problemset/task/1724
difficulty: hard
patterns: [mathematics, matrix-exponentiation, graphs, shortest-paths, dp]
relatedLessons: [a8-bellman-ford, a8-floyd-warshall, a8-graph-representation, a13-powers-of-two]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a directed graph with n nodes and m edges. Each edge has a length, which the statement calls its weight. Look at all paths from node 1 to node n that have exactly k edges. A path may use nodes and edges several times. Print the smallest total length of such a path, or −1 if there is none.

**Example 1** (the CSES example)

```text
Input        Output
3 4 8        27
1 2 5
2 3 4
3 1 1
3 2 2
```

A best path is 1 → 2 → 3 → 2 → 3 → 2 → 3 → 2 → 3 with the length 5 + 4 + 2 + 4 + 2 + 4 + 2 + 4 = 27.

**Example 2** (an extra example)

```text
Input        Output
3 4 5        10
1 2 1
1 3 7
2 3 2
3 1 4
```

There are two paths with 5 edges. 1 → 2 → 3 → 1 → 2 → 3 has the length 1 + 2 + 4 + 1 + 2 = 10, and 1 → 3 → 1 → 3 → 1 → 3 has 7 + 4 + 7 + 4 + 7 = 29.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 1 ≤ m ≤ n(n − 1).
- 1 ≤ k ≤ 10^9.
- 1 ≤ a, b ≤ n and 1 ≤ c ≤ 10^9 for each edge from a to b with the weight c.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The number of edges is fixed, and it can be a billion. So this is not the usual question for a shortest path.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Compute Example 2 by hand for k = 1, 2, 3, 4, 5. Does the answer grow with k?
3. Write a solution that is right for small k. What does it store after each edge?
4. Think of a best path with 8 edges and cut it in the middle. What can you say about its two halves?
5. Before you code, decide which number stands for "no path". Compute the largest possible answer first.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know the shortest length to every node with exactly 7 edges, one look at each edge gives you the lengths with exactly 8 edges. Keep the two rounds in separate arrays. This is right but needs k rounds. What must you know to go from 4 edges to 8 edges at once?

> [!HINT] Hint 2: the kind of tool you need
> Store the shortest lengths between all pairs of nodes for a fixed number of edges. To double this number, try every middle node: the first half plus the second half, and take the smallest sum. The loops are those of a matrix product, but with "plus" instead of "times" and "minimum" instead of "sum".

> [!HINT] Hint 3: almost the whole plan
> Start with the table for one edge, with a large number where there is no edge. Compute its k-th power by repeated squaring, where a product means: smallest first half + second half over all middle nodes. The table for zero edges has 0 on the diagonal and "no path" elsewhere. The largest real length is 10^18, so "no path" must be larger, and two of them added must still fit into a `long`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 27 and Example 2 gives 10
- [ ] If there is no path with exactly k edges, I print −1
- [ ] An answer of exactly 10^18 is printed, not taken for "no path"
- [ ] For two edges between the same nodes, I keep the shorter one
- [ ] I can explain why the doubling is allowed

## 3. Interview script: understand the problem (≈4 min)

**Me:** The path must have exactly k edges. So a shorter path with fewer edges doesn't count?

**Interviewer:** Exactly k. You have to find a way to use them all.

**Me:** And nodes and edges may repeat.

**Interviewer:** Yes, otherwise k couldn't be larger than n.

**Me:** Let me do Example 2 by hand for several k.

```mermaid title="Example 2: the numbers are the lengths"
flowchart LR
    A["1"] -->|"1"| B["2"]
    A -->|"7"| C["3"]
    B -->|"2"| C
    C -->|"4"| A
```

```text
k     best path from 1 to 3           length
1     1 3                              7
2     1 2 3                            3
3     1 3 1 3                         18
4     1 2 3 1 3  or  1 3 1 2 3        14
5     1 2 3 1 2 3                     10
```

**Me:** Interesting. With more edges, the length can go down: 7, then 3, then 18, 14, 10. So I can't stop early or search only for the shortest path. How large can the answer get?

**Interviewer:** You have the limits. What do you think?

**Me:** 10^9 edges with 10^9 each, so 10^18. That fits into a `long`, which goes up to about 9.2 · 10^18. But I need a number for "no path" that is larger than 10^18. If I add two of these, the sum must not overflow either. A quarter of the largest `long` works: about 2.3 · 10^18.

**Interviewer:** And if two edges connect the same nodes?

**Me:** Then only the shorter one can be useful.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | A table for all pairs has 10,000 entries, and n³ = 10^6 steps can run some dozens of times. |
| k ≤ 10^9 | k rounds over 9,900 edges are too many. k has only 30 bits. |
| c ≤ 10^9 | The largest length is k · c = 10^18. I need `long`, and "no path" must be larger than 10^18. |
| c ≥ 1 | No negative edges. A length is never negative, so −1 can't be confused with an answer. |
| 1 ≤ m ≤ n(n − 1) | At most 9,900 edges. With n = 1, no m would be allowed, so n is at least 2. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Exactly k edges | Waiting at a node is not allowed. The length for "stay at a node" is 0 only in the table for zero edges. |
| Nodes and edges may repeat | I don't store the visited nodes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Several edges between the same nodes may be given | Nothing forbids them, and the stored official tests contain them. I keep the shortest. |
| Edges a → a may be given | The bounds 1 ≤ a, b ≤ n allow them. They are normal edges that lead back to the same node. |

### Edge cases I will keep in mind

- One edge from 1 to 2 and k = 1.
- Only an edge in the wrong direction: −1.
- Two nodes with edges in both directions and an even k: −1, although node n can be reached.
- Two edges with different lengths between the same nodes, and a loop.
- The largest answers: 999,999,999 · 10^9, and exactly 10^18.

## 4. Think out loud: from first idea to best solution

> "Following all paths is exponential. For each node, only the shortest length matters, so one round per edge is enough, but k rounds are too many. To double the number of edges, I need the lengths between all pairs. Then I join two halves at every possible middle node and keep the best sum."

### Approach 1: Follow every path (too slow)

#### What I say out loud

> "From the current node, I try every edge and ask for the best rest with one edge less. The smallest sum of edge and rest is my answer. If no edge is left, I must be at node n."

#### Intuition

For Example 2 the program follows these paths. The numbers are the results of the calls, "none" means that node 3 can't be reached with the edges that are left:

```text
node 1, 5 left                               10 = min(1 + 9, 7 + 22)
  node 2, 4 left                              9 = 2 + 7
    node 3, 3 left                            7 = 4 + 3
      node 1, 2 left                          3 = min(1 + 2, none)
        node 2, 1 left                        2 = 2 + 0
        node 3, 1 left                     none: it leads to node 1
  node 3, 4 left                             22 = 4 + 18
    node 1, 3 left                           18 = min(none, 7 + 11)
      node 2, 2 left                       none
      node 3, 2 left                         11 = 4 + 7
        node 1, 1 left                        7 = min(none, 7 + 0)
```

Notice that each result belongs to a node and a number of edges. The way that led there plays no role.

#### Algorithm

1. `follow(node, left)`: if `left` is 0, return 0 for node n and "no path" for any other node.
2. Otherwise, for each edge from the node, compute its length plus `follow` for its end with `left - 1`. Skip it if the rest has no path.
3. Return the smallest sum, or "no path" if there was none.

#### Why it is correct

Each path with at least one edge has one first edge, and what follows is any path from its end with one edge less. For a fixed first edge, the total is smallest if the rest is as short as possible. The program tries all first edges, so it finds the smallest total.

#### Dry run

Example 2, k = 5. These are all calls that still have edges left, in the order in which they end.

| Call | Edges and rests | Returns |
|---|---|---|
| node 2, 1 left | to 3: 2 + 0 | 2 |
| node 3, 1 left | to 1: no path | none |
| node 1, 2 left | to 2: 1 + 2, to 3: no path | 3 |
| node 3, 3 left | to 1: 4 + 3 | 7 |
| node 2, 4 left | to 3: 2 + 7 | 9 |
| node 3, 1 left | to 1: no path | none |
| node 2, 2 left | to 3: no path | none |
| node 1, 1 left | to 2: no path, to 3: 7 + 0 | 7 |
| node 3, 2 left | to 1: 4 + 7 | 11 |
| node 1, 3 left | to 2: no path, to 3: 7 + 11 | 18 |
| node 3, 4 left | to 1: 4 + 18 | 22 |
| node 1, 5 left | to 2: 1 + 9, to 3: 7 + 22 | 10 |

With the five calls that have no edge left, the run makes 17 calls.

#### Java code

```java title="Approach 1: follow every path (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MAX_VALUE / 4;            // "no path"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] from = new int[m], to = new int[m], cost = new int[m];
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            from[e] = Integer.parseInt(st.nextToken());
            to[e] = Integer.parseInt(st.nextToken());
            cost[e] = Integer.parseInt(st.nextToken());
        }
        long best = follow(from, to, cost, 1, n, k);
        System.out.println(best >= NONE ? -1 : best);
    }

    /** Smallest length of a path from node to target with exactly left edges. */
    static long follow(int[] from, int[] to, int[] cost, int node, int target, int left) {
        if (left == 0) return node == target ? 0 : NONE;
        long best = NONE;
        for (int e = 0; e < from.length; e++) {
            if (from[e] != node) continue;
            long rest = follow(from, to, cost, to[e], target, left - 1);
            if (rest < NONE) best = Math.min(best, cost[e] + rest);
        }
        return best;
    }
}
```

#### Time complexity

**O(m · d^k)**, where d is the largest number of edges that leave a node (for d ≥ 2). The number of paths grows exponentially with k, and each call looks through all m edges.

#### Space complexity

**O(k)** for the recursion, besides the edges.

#### The bridge to the next approach

> "There are only n nodes, but exponentially many paths. Of all paths to the same node with the same number of edges, only the shortest can be the start of a best path. So I keep one number per node."

### Approach 2: One more edge per round (too slow)

#### What I say out loud

> "I store the shortest length from node 1 to every node with exactly i edges. In a round, I try to extend each of these paths by each edge. The new lengths go into a new array, because otherwise a path could grow by two edges in one round."

#### Intuition

This is close to the [[a8-bellman-ford|Bellman–Ford algorithm]], which also goes through all edges in rounds. But there the question is usually "at most this many edges", and old lengths stay valid. Here they expire: a path with 3 edges is no longer allowed when 4 are asked.

```text
                    node 1         node 2         node 3
exactly 1 edge      none           1              7
exactly 2 edges     7 + 4 = 11     none           1 + 2 = 3
at most 2 edges     0              1              3
```

Notice node 3. The length 7 is forgotten and replaced by 3. Node 2 has no path any more, because its only edge comes from node 1, and node 1 has no path with exactly 1 edge. The last line shows the other question, where old lengths stay.

#### Algorithm

1. `best` is 0 for node 1 and "no path" for the others.
2. Repeat k times: fill a new array with "no path". For each edge a → b with length c, if `best[a]` is a real length, set `next[b]` to the smaller one of `next[b]` and `best[a] + c`.
3. Print `best[n]`, or −1.

#### Why it is correct

**Invariant:** after i rounds, `best[v]` is the smallest length of a path from 1 to v with exactly i edges. A path with i + 1 edges has one last edge a → b. The part before it has exactly i edges and ends in a. If this part were not the shortest of its kind, I could replace it by a shorter one, and the whole path would get shorter. So the best path to b is found when the edge a → b is looked at.

#### Dry run

Example 2.

| Round | node 1 | node 2 | node 3 | What happens |
|---|---|---|---|---|
| start | 0 | – | – | no edge used |
| 1 | – | 1 | 7 | both edges from node 1 |
| 2 | 11 | – | 3 | 7 + 4, and 1 + 2 |
| 3 | 7 | 12 | 18 | 3 + 4, 11 + 1, 11 + 7 |
| 4 | 22 | 8 | 14 | 18 + 4, 7 + 1, and the smaller one of 7 + 7 and 12 + 2 |
| 5 | 18 | 23 | 10 | 14 + 4, 22 + 1, and the smaller one of 22 + 7 and 8 + 2 |

The answer is 10. The column of node 3 shows the lengths 7, 3, 18, 14, 10 from my hand calculation.

#### Java code

```java title="Approach 2: one more edge per round (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MAX_VALUE / 4;            // "no path"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] from = new int[m], to = new int[m], cost = new int[m];
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            from[e] = Integer.parseInt(st.nextToken());
            to[e] = Integer.parseInt(st.nextToken());
            cost[e] = Integer.parseInt(st.nextToken());
        }

        long[] best = new long[n + 1];                      // best[v] = shortest way 1 to v so far
        Arrays.fill(best, NONE);
        best[1] = 0;                                        // no edge: we stand on node 1
        for (int step = 1; step <= k; step++) best = walkOneEdge(best, from, to, cost);
        System.out.println(best[n] >= NONE ? -1 : best[n]);
    }

    static long[] walkOneEdge(long[] best, int[] from, int[] to, int[] cost) {
        long[] next = new long[best.length];                // a new array: exactly one more edge
        Arrays.fill(next, NONE);
        for (int e = 0; e < from.length; e++) {
            if (best[from[e]] < NONE) next[to[e]] = Math.min(next[to[e]], best[from[e]] + cost[e]);
        }
        return next;
    }
}
```

#### Time complexity

**O(k · (n + m))**. For the largest input, these are about 10^9 · 9,900 ≈ 10^13 steps. In one run on my laptop, 100,000 rounds with 9,900 edges took about 1.2 seconds, so a billion rounds would need more than three hours.

#### Space complexity

**O(n)** for two arrays, besides the edges.

#### The bridge to the next approach

> "Every round adds one edge. If I could add 4 edges to a path with 4 edges, I'd double. For that, I need the best 4 edges from any node to any node, not only from node 1. So I store a table for all pairs. For the join, I don't know at which node the best path is after 4 edges. I try all of them and take the smallest sum."

### Approach 3: Doubling with minimum and plus (recommended)

#### What I say out loud

> "Entry a, b of my table is the shortest length from a to b with exactly p edges. To join a table for p edges and one for q edges, I go over the middle node: first half plus second half, and I keep the minimum. That looks like a matrix product with other operations. So I can use repeated squaring: the tables for 1, 2, 4, 8 edges, and I join those that belong to the one bits of k."

#### Intuition

Example 2 with 5 = 1 + 4 edges. Where can the path be after its first edge?

```mermaid title="From 1 to 3 with 5 edges, sorted by the node after the first edge"
flowchart LR
    S["from 1"] -->|"no edge"| A["middle 1"]
    S -->|"1 edge, length 1"| B["middle 2"]
    S -->|"1 edge, length 7"| C["middle 3"]
    A -->|"4 edges, length 14"| T["to 3"]
    B -->|"4 edges, length 9"| T
    C -->|"4 edges, length 22"| T
```

Over node 2 it is 1 + 9 = 10, over node 3 it is 7 + 22 = 29. Over node 1 there is no way. The minimum is 10. Along a chain I add, and between the chains I choose.

Compare this with [[cses-graph-paths-i|Graph Paths I]], where the paths are counted:

```text
                       join two halves     combine the middle nodes
number of paths        times               plus
shortest length        plus                minimum

no path is             0                   a very large number
"zero edges" table     1 on the diagonal   0 on the diagonal
```

The new product is called the **(min, +) product**. Each entry of the new table is computed like this:

```text
z[a][b] = minimum over all mid of ( x[a][mid] + y[mid][b] )

table for 1 edge           table for 4 edges          table for 5 edges
        to 1  2  3                 to 1   2   3               to 1   2   3
from 1    -   1  7         from 1   22   8  14        from 1   18  23  10
from 2    -   -  2         from 2   17   -   9        from 2   13  18  24
from 3    4   -  -         from 3   11  16  22        from 3   26  12  18
```

Notice how the 10 in the upper right corner of the last table is made: the row `-, 1, 7` of the first table meets the column `14, 9, 22` of the second one.

#### Algorithm

1. `square` = the table for one edge: the shortest edge for each pair, otherwise "no path".
2. `result` = the table for zero edges: 0 on the diagonal, otherwise "no path".
3. While k > 0: if the last bit of k is 1, join `result` with `square`. Halve k. If anything is left, join `square` with itself.
4. Print the entry for 1 and n, or −1.

This is the same loop as for normal powers in [[cses-exponentiation|Exponentiation]]. Only the product is another one.

#### Why it is correct

**One join:** let x be right for exactly p edges and y for exactly q edges. Take a shortest path from a to b with p + q edges, and call the node after p edges `mid`. Its first part has at least the length x[a][mid], and its second part at least y[mid][b]. So z[a][b] is not larger than the length of this path. And z[a][b] is not too small either: each real sum belongs to two real paths that can be put together at `mid`. This gives a path with p + q edges. So z is right for exactly p + q edges.

**Why squaring works:** the last paragraph never uses in which order the edges were collected. The table for 8 edges is well defined by its meaning, no matter if I get it as 4 + 4 or as 1 + 7. In algebra, one says that the (min, +) product is **associative**, which means that brackets don't matter: both (x · y) · z and x · (y · z) are the minimum over two middle nodes of the same sums of three parts. That is all that repeated squaring needs. It never needs a division or a subtraction, and minimum has no inverse.

**Invariant of the loop:** (edges in `result`) + (the current k) · (edges in `square`) is the original k. At the end, `result` is right for exactly k edges.

**"No path" stays "no path":** NONE is `Long.MAX_VALUE / 4`, about 2.3 · 10^18. A row starts with NONE, and an entry is only replaced by something smaller. If `second[b]` is NONE, the sum is at least NONE, since no length is negative, so it replaces nothing. So every entry is either NONE or a real length. Real lengths are at most 10^9 · 10^9 = 10^18, because no table holds more than k edges. And a real length plus NONE is at most 3.4 · 10^18, which fits into a `long`.

**The 30-second version to say to the interviewer:**

> "I keep a table with the shortest length between all pairs for a fixed number of edges. A path with p + q edges has a node after p edges. I try all of them, add the two halves and take the minimum. So two tables can be joined in n³ steps. I start with the edges themselves, double the number of edges by joining a table with itself, and join the tables for the one bits of k. These are at most 58 joins, about 60 million additions."

#### Dry run

Example 2, k = 5, which is 101 in binary. The rows are separated by a slash, and a dash means "no path".

| k in the loop | Last bit | `square` holds | `square` | `result` after the round |
|---|---|---|---|---|
| 5 | 1 | 1 edge | – 1 7 / – – 2 / 4 – – | – 1 7 / – – 2 / 4 – – (1 edge) |
| 2 | 0 | 2 edges | 11 – 3 / 6 – – / – 5 11 | – 1 7 / – – 2 / 4 – – (1 edge) |
| 1 | 1 | 4 edges | 22 8 14 / 17 – 9 / 11 16 22 | 18 23 10 / 13 18 24 / 26 12 18 (5 edges) |

The first rows of the tables are 1, 2, 4 and 5 edges from node 1. Compare them with the rounds 1, 2, 4 and 5 of Approach 2: they are the same. Round 3 was never needed.

#### Java code

```java title="Approach 3: doubling with minimum and plus (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MAX_VALUE / 4;            // "no path"; NONE + NONE still fits

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long[][] square = emptyTable(n);                    // best with 1 edge, then 2, 4, 8, ...
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()) - 1, b = Integer.parseInt(st.nextToken()) - 1;
            square[a][b] = Math.min(square[a][b], Integer.parseInt(st.nextToken()));
        }
        long[][] result = emptyTable(n);                    // best with 0 edges
        for (int v = 0; v < n; v++) result[v][v] = 0;

        while (k > 0) {
            if ((k & 1) == 1) result = combine(result, square);
            k >>= 1;
            if (k > 0) square = combine(square, square);
        }
        long best = result[0][n - 1];
        System.out.println(best == NONE ? -1 : best);
    }

    /** z[a][b] = smallest x[a][mid] + y[mid][b] over all middle nodes. */
    static long[][] combine(long[][] x, long[][] y) {
        int n = x.length;
        long[][] z = emptyTable(n);
        for (int a = 0; a < n; a++) {
            long[] row = z[a];
            for (int mid = 0; mid < n; mid++) {
                long first = x[a][mid];
                if (first == NONE) continue;                // no path from a to mid
                long[] second = y[mid];
                for (int b = 0; b < n; b++) {
                    long length = first + second[b];
                    if (length < row[b]) row[b] = length;
                }
            }
        }
        return z;
    }

    static long[][] emptyTable(int n) {
        long[][] table = new long[n][n];
        for (long[] row : table) Arrays.fill(row, NONE);
        return table;
    }
}
```

#### Time complexity

**O(n³ · log k)** in the worst case. A join has three loops with n rounds each, 10^6 additions for n = 100. For k ≤ 10^9 there are at most 29 squarings and 29 other joins, for example for k = 939,524,095.

For the complete graph with n = 100 and this k, I counted 56,990,000 additions. The whole program took about 0.07 seconds on my laptop, with JDK 17. There is no `%` here, so the inner loop is only an addition and a comparison.

#### Space complexity

**O(n²)**: a few tables with 10,000 `long` values, 80 KB each.

## 5. Comparison table

n = number of nodes, m = number of edges, k = number of edges of the path, d = largest number of edges that leave one node (d ≥ 2). No approach depends on chance, so both time columns are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow every path | O(m · d^k) | O(m · d^k) | O(k) |
| 2. One more edge per round | O(k · (n + m)) | O(k · (n + m)) | O(n) |
| 3. Doubling with minimum and plus | O(n³ · log k) | O(n³ · log k) | O(n²) |

The list of edges, O(m), is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow every path | Follows the statement word by word | Exponential | To check other programs on tiny graphs |
| 2. One more edge per round | Short, little memory, works for large sparse graphs | k rounds | If k · m is up to about 10^8 |
| 3. Doubling with minimum and plus | k hardly matters, answers for all pairs | n must be small | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 2 first. It shows that you noticed the word "exactly", and the step from one node to all pairs follows from it.

**Is it optimal?** For the (min, +) product, no method is known that is faster than n³ by a real power of n for general lengths. This is a well-known open question. The number of joins can be reduced a little: `result` needs only the row of node 1, which saves almost half of the work. [[cses-graph-paths-i|Graph Paths I]] shows this as its alternative.

**When another one is better in practice:** for small k, or for a large graph with few edges, use Approach 2. For a graph with 10^5 nodes, a table for all pairs doesn't fit into memory.

**Where to stop:** after Approach 3. With 60 million simple steps, there is nothing to gain in one second.

## 7. Interview script: code it and test it

### What I say while coding

> "First the constant for 'no path'. The largest length is 10^18, so I can't take 10^18 itself. And I can't take `Long.MAX_VALUE`, because I add something to it. A quarter of it is right for both."

> "For the edges I use the minimum, in case two edges connect the same nodes."

> "The result starts with 0 on the diagonal: with no edge, you stay where you are and pay nothing."

> "In the join, every row starts with 'no path', and I replace an entry if I find something smaller. If the first half has no path, I skip the inner loop. For the second half I need no test, because the sum is too large to win."

> "At the end, 'no path' becomes −1."

### Testing out loud

**A normal case, Example 1 with k = 8:** the entries for 1 → 3 are: no path with 1 edge, 9 with 2 edges, 15 with 4 edges, 27 with 8 edges. The only one bit of 8 is the highest, so `result` takes over the last table. It prints `27`. Correct.

**One edge 1 → 2 with length 1, k = 1:** one join with the table for zero edges. It prints `1`. Correct.

**Only the edge 2 → 1, k = 1:** the row of node 1 is empty. It prints `-1`. Correct.

**The edges 1 → 2 and 2 → 1 with lengths 5 and 6, k = 8:** with 2 edges, only the diagonal has values: 11 and 11. This stays so for 4 and 8 edges, with 22 and 44. It prints `-1`. Correct, because with an even number of edges you are back at node 1.

**Two edges 1 → 3 with 9 and 4, a loop at 3 with 3, k = 3:** the table keeps the 4. Then the loop is used twice: 4 + 3 + 3. It prints `10`. Correct.

**The edges 1 → 2 and 2 → 1 with length 10^9, k = 999,999,999:** it prints `999999999000000000`. Correct, since there is only one path.

**k = 10^9 and all edges with length 10^9 (three nodes, the official test):** it prints `1000000000000000000`, which is 10^18. Correct, and it is smaller than NONE.

**Official tests:** Approach 3 and the skeleton pass all 11 CSES tests stored with this site. Approach 2 passes 8 of them, all except the three with k above 10^8. Approach 1 passes 6. It also needs too long for five nodes with 20 edges and k = 16 or 20.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Exactly k, nodes may repeat, largest length 10^18 |
| Round by round | 7 min | One number per node, new array, k · m = 10^13 |
| Joining tables | 11 min | Middle node, minimum of sums, why doubling is allowed |
| Code | 10 min | NONE, two start tables, join, loop over the bits |
| Test | 5 min | Example 2, an even k with two nodes |
| Challenges and follow-ups | 6 min | At most k, the path itself, overflow |
| Reserve | 1 min | |

**Where the time should go:** into the proof of one join, and into the value for "no path". These two decide whether the program is right.

**If you get stuck:**

1. Solve the counting version first: how many paths with exactly k edges? Then ask what changes if you want the shortest one.
2. If the doubling is unclear, write down the tables for 1 and 2 edges for three nodes by hand, and join them.
3. If you are unsure about the bits, use recursion: the table for k is the table for k / 2 joined with itself, and joined with the edges once more if k is odd.

## 9. Interviewer challenges

### About the idea

#### Why can't you run Dijkstra's algorithm?

**What they are testing:** whether you see that "exactly k" changes the problem.

**How to reason:** what does Dijkstra's algorithm assume when it finishes a node?

**What I say:** "Dijkstra finds the shortest path with any number of edges, and it finishes each node once. Here, the shortest way to a node may have the wrong number of edges. In Example 2, the shortest path has length 3 with 2 edges, but for 5 edges I have to go through node 3 twice. I could run it on pairs of node and number of edges. But these are n · k states."

**Nuance:** in this larger graph, every edge goes from layer i to layer i + 1. So no priority queue is needed, and it becomes Approach 2.

#### Matrix powers need a matrix product. Why may you replace the operations?

**What they are testing:** whether you understand what repeated squaring needs.

**How to reason:** which laws does the algorithm use? Associativity. When is the new product associative?

**What I say:** "Squaring only needs that the grouping doesn't matter. For my tables, this follows from the meaning: the table for 8 edges is the same whether I cut the path after 4 edges or after 1. In terms of laws, plus must distribute over minimum: c + min(a, b) is min(c + a, c + b). That's true for all numbers."

**Nuance:** other pairs work too: "or" with "and" for reachability, or minimum with maximum for the smallest possible longest edge. But fast matrix methods such as Strassen's use subtraction, and minimum has no inverse. So they can't be used directly here.

### About the details

#### How did you choose the number for "no path"?

**What they are testing:** whether you compute bounds on both sides.

**How to reason:** it must be larger than any answer, and sums with it must not overflow.

**What I say:** "The largest real length is 10^9 · 10^9 = 10^18. So NONE must be larger. The largest sum in my code is a real length plus NONE. With a quarter of `Long.MAX_VALUE`, even NONE plus NONE is only about 4.6 · 10^18, half of what fits."

**Nuance:** wrong choices can survive simple tests. With exactly 10^18 as NONE, Example 1 is right, but the official test with the answer 10^18 prints −1. With `Long.MAX_VALUE`, the sum becomes negative, and a negative number always wins.

#### Isn't this Floyd–Warshall?

**What they are testing:** whether you can tell two similar triple loops apart.

**How to reason:** compare the order of the loops and what a table means after each round.

**What I say:** "Both use 'first part plus second part, take the minimum'. Floyd–Warshall has the middle node in the outermost loop and works in one table. After the rounds for the nodes 1 to i, paths may use these nodes in between. The number of edges is never known. My join reads two finished tables and writes a third one, so I know the number of edges exactly."

**Nuance:** if you want shortest paths with any number of edges, Floyd–Warshall is better: O(n³) without the factor log k. See [[cses-shortest-routes-ii|Shortest Routes II]].

## 10. Follow-up questions the interviewer might ask

**"At most k edges instead of exactly k."**
Allow waiting: put 0 on the diagonal of the table for one edge. Then a shorter path waits until k steps are over, and waiting costs nothing. In Example 2 with k = 5, the answer becomes 3 (I ran it). Paths with more than n − 1 edges are then never needed, because all lengths are positive. So k can be cut to n − 1. O(n³ · log n) time, or O(n · m) with rounds.

**"Print the path, not only its length."**
Store the best middle node for each entry of each join, about 58 tables with n² entries. The path is then rebuilt by cutting it into halves again and again. The path has k edges, so printing all of it is only possible for moderate k. O(n² · log k) space, and O(k) time for the output.

**"Some lengths are negative."**
With exactly k edges, there is always a smallest length, even with negative cycles. The join stays right, but the test `second[b] == NONE` is needed too: NONE minus something is smaller than NONE and would look like a real length. O(n³ · log k) as before.

**"I want the longest path with exactly k edges."**
Use the maximum instead of the minimum and a very small number for "no path". Because of negative sums with this number, test for "no path" on both sides. O(n³ · log k).

**"There are many questions with different k."**
Compute the 30 squares once, in O(n³ · log k). For each question, carry only the row of node 1 through the squares for the one bits, O(n² · log k) per question. The squares need O(n² · log k) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading "exactly k" as "at most k".** With a 0 on the diagonal of the edge table, Example 1 gives `9` and Example 2 gives `3`, the lengths for 2 edges (verified).
- **Believing that more edges always cost more.** In Example 2, the best lengths for k = 1 to 5 are 7, 3, 18, 14, 10.
- **Printing −1 because k is larger than n.** Nodes may repeat.
- **Concluding that an answer exists because node n can be reached.** With edges 1 → 2 and 2 → 1 and k = 8, there is none.

### Implementation mistakes

> [!MISTAKE] Using Long.MAX_VALUE for "no path"
> The sum with a real length overflows and becomes negative. Example 1 gives `18` instead of 27, and Example 2 gives `-9223372036854775795` (verified). A wrong answer like 18 looks harmless, so test with more than one graph.

- **Using exactly 10^18 for "no path".** The official test with k = 10^9 and all lengths 10^9 prints `-1` instead of 1000000000000000000 (verified).
- **Using `Integer.MAX_VALUE` for "no path".** Both examples have small numbers. For lengths of 10^9 and k = 999,999,999, the program prints `-1` (verified).
- **Storing the last edge instead of the shortest.** For the edges 1 → 3 with 4, then 1 → 3 with 9, and a loop at 3 with 3, k = 3 gives `15` instead of 10 (verified).
- **Filling the start table with zeros.** `result` must have "no path" outside of the diagonal. With zeros everywhere, a path could start at any node: Example 1 gives `24` (verified). Example 2 is still right by luck.
- **Copying the 1 on the diagonal from the counting version.** Here the neutral element is 0. With 1, Example 1 gives `28` and Example 2 gives `11` (verified).
- **In Approach 2: writing into the same array and keeping old lengths.** Then it computes "at most". Example 1 gives `9` (verified).
- **Printing "no path" as a number.** Without the last test, the program prints `2305843009213693951` instead of −1 (verified).

## 12. Pattern recognition

**The pattern:** repeated squaring works for every operation that joins two parts and doesn't depend on the grouping. Here, joining means: try all middle nodes, add, take the minimum.

**Signals in the problem statement:**

- "Exactly k" steps with a huge k and few states.
- A minimum or maximum over all paths, not a count.
- A known solution with one round per step, where every round does the same.

**Related problems in this list:**

- [[cses-graph-paths-i|Graph Paths I]]: the same graph, but counting the paths.
- [[cses-shortest-routes-ii|Shortest Routes II]]: shortest paths for all pairs with any number of edges.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: at most k edges with small k, where rounds are enough.
- [[cses-planets-queries-i|Planets Queries I]]: doubling of steps when each node has only one edge.
- [[cses-throwing-dice|Throwing Dice]]: normal matrix powers for a fixed counting rule.

**Takeaway:** ask what a table means for p edges and for q edges. If you can compute the one for p + q from them, you can double.

## 13. 60-second revision card

**Key insight:** a shortest path with p + q edges consists of a shortest path with p edges to some middle node and a shortest one with q edges from there. Try all middle nodes: minimum of sums.

**Invariant:** `result` holds the shortest lengths for exactly its number of edges, and edges in `result` + k · edges in `square` = the original k.

**Complexity:** O(n³ · log k) time, O(n²) space.

**Code skeleton:**

```java title="Graph Paths II with the (min, +) product"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MAX_VALUE / 4;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long[][] square = emptyTable(n), result = emptyTable(n);
        for (int v = 0; v < n; v++) result[v][v] = 0;       // no edge, length 0
        while (m-- > 0) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()) - 1, b = Integer.parseInt(st.nextToken()) - 1;
            square[a][b] = Math.min(square[a][b], Integer.parseInt(st.nextToken()));
        }
        for (; k > 0; k >>= 1) {
            if ((k & 1) == 1) result = combine(result, square);
            if (k > 1) square = combine(square, square);
        }
        System.out.println(result[0][n - 1] == NONE ? -1 : result[0][n - 1]);
    }

    static long[][] combine(long[][] x, long[][] y) {
        int n = x.length;
        long[][] z = emptyTable(n);
        for (int a = 0; a < n; a++) {
            for (int mid = 0; mid < n; mid++) {
                for (int b = 0; b < n; b++) z[a][b] = Math.min(z[a][b], x[a][mid] + y[mid][b]);
            }
        }
        return z;
    }

    static long[][] emptyTable(int n) {
        long[][] table = new long[n][n];
        for (long[] row : table) Arrays.fill(row, NONE);
        return table;
    }
}
```

The skeleton has no test for "no path" inside the join. NONE + NONE is larger than NONE and still fits, so the minimum never takes it.

**Main traps:**

- "No path" must be larger than 10^18, and twice this number must fit into a `long`.
- 0 on the diagonal only in the table for zero edges.
- Keep the shortest of several edges.
- Exactly k is not at most k.

**What to say in one breath:** "For a fixed number of edges, I store the shortest length between all pairs. To join two tables, I try every middle node, add the two halves and take the minimum. This product is associative, so I can square repeatedly: 1, 2, 4, 8 edges, and join the tables for the one bits of k. With 100 nodes, that's about 60 million steps. 'No path' is a quarter of the largest long, because real lengths go up to ten to the eighteen."
