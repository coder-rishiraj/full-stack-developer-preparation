---
problemId: cses-graph-paths-i
title: Graph Paths I
source: cses
sourceUrl: https://cses.fi/problemset/task/1723
difficulty: medium
patterns: [mathematics, matrix-exponentiation, graphs, dp, counting]
relatedLessons: [a8-graph-representation, a11-1d-dp, a2-matrix, a13-powers-of-two]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a directed graph with n nodes and m edges. Every edge can only be used in its direction. Count the paths from node 1 to node n that have exactly k edges. A path may visit the same node several times and use the same edge several times. Print the count modulo 10^9 + 7, which means its remainder after a division by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input        Output
3 4 8        2
1 2
2 3
3 1
3 2
```

The two paths are 1 → 2 → 3 → 1 → 2 → 3 → 1 → 2 → 3 and 1 → 2 → 3 → 2 → 3 → 2 → 3 → 2 → 3. Both have 8 edges.

**Example 2** (an extra example)

```text
Input        Output
3 4 5        2
1 2
1 3
2 3
3 1
```

Here the two paths with 5 edges are 1 → 2 → 3 → 1 → 2 → 3 and 1 → 3 → 1 → 3 → 1 → 3.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 1 ≤ m ≤ n(n − 1).
- 1 ≤ k ≤ 10^9.
- 1 ≤ a, b ≤ n for each edge from a to b.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The graph is small. The difficulty is k: a path with a billion edges can't be followed step by step.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve it for small k. What do you need to know after each edge?
3. Take a path with 8 edges and look at the node in its middle. What is on the left, and what is on the right?
4. Ask which numbers you need so that you can double the length of all paths at once.
5. Test with both examples and with the same edge given twice.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know, for every node, how many paths with 7 edges lead to it from node 1. How do you get the numbers for 8 edges? This is right, but it takes k rounds. What would you need to go from 4 edges to 8 edges in one round?

> [!HINT] Hint 2: the kind of tool you need
> Keep a table for all pairs of nodes: how many paths with a certain length lead from a to b. A path of double length has a node in the middle. Add over all possible middle nodes the product of the two counts. Do you know an operation on tables that does exactly this?

> [!HINT] Hint 3: almost the whole plan
> The adjacency matrix holds the paths with one edge. Its k-th power, with normal matrix multiplication modulo 10^9 + 7, holds the paths with k edges. Compute the power by repeated squaring with the bits of k. The answer is the entry in row 1 and column n.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give 2
- [ ] The same edge given twice counts as two edges
- [ ] An edge from a node to itself works
- [ ] I can explain the sum over the middle node
- [ ] I know how many multiplications the largest input needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** The word "path" sometimes means that no node repeats. With k up to 10^9 and only 100 nodes, that can't be the case here?

**Interviewer:** Right. Nodes and edges may be used again and again.

**Me:** So it's what some books call a walk. And exactly k edges, not at most k?

**Interviewer:** Exactly k. If the path reaches node n earlier, it has to go on.

**Me:** Can the same edge appear twice in the input? Can an edge lead from a node to itself?

**Interviewer:** The statement doesn't forbid it. What would you do then?

**Me:** I'd treat two equal lines as two different edges. A path that uses the first is different from one that uses the second. A loop is a normal edge from a to a.

**Interviewer:** Good.

**Me:** Let me count Example 2 by hand. This is the graph:

```mermaid title="Example 2: four directed edges"
flowchart LR
    A["1"] --> B["2"]
    A --> C["3"]
    B --> C
    C --> A
```

```text
paths from node 1 with    to 1   to 2   to 3
0 edges                     1      0      0
1 edge                      0      1      1
2 edges                     1      0      1
3 edges                     1      1      1
4 edges                     1      1      2
5 edges                     2      1      2     <- the answer is 2
```

**Me:** I went from line to line by looking at the edges. For example, node 3 with 5 edges gets the paths of node 1 and of node 2 with 4 edges, 1 + 1. This costs one round per edge of the path, so a billion rounds are too many.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | A table for all pairs has 10,000 entries. An algorithm with n³ = 10^6 steps can run some dozens of times. |
| k ≤ 10^9 | k rounds with up to 9,900 edges are 10^13 steps. But k has only 30 bits. |
| m ≤ n(n − 1) | At most 9,900 edges. For n = 1 this would mean m ≤ 0, while m ≥ 1. So in valid inputs n is at least 2. |
| Answer modulo 10^9 + 7 | A product of two remainders needs a `long`, and I have to watch the sums. |
| Time limit 1 s | About 6 · 10^7 multiplications are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nodes and edges may repeat | I don't store which nodes were visited. Only the current node matters. |
| Exactly k edges | Paths with fewer edges must not slip in. |
| Equal lines are different edges | The table for one edge counts with `++`, it doesn't set a 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Edges a → a may occur | The bounds 1 ≤ a, b ≤ n allow them, and the stored official tests contain them. |
| The graph may be in several parts, and node n may be out of reach | Then the answer is 0. |

The limit m ≤ n(n − 1) looks as if every pair could occur only once. That's not promised. One of the stored official tests has the line `4 2` twice.

### Edge cases I will keep in mind

- One edge from 1 to 2 and k = 1, the smallest input.
- Only an edge in the wrong direction: the answer is 0.
- Two nodes with edges in both directions: only odd k give a path.
- The same edge twice, and a loop.
- A dead end with a huge k.
- The complete graph with n = 100 and a k with many one bits.

## 4. Think out loud: from first idea to best solution

> "Following every path is exponential. If I only count how many paths end at each node, one more edge costs m steps, but k rounds are too many. So I want to double the length. For that I need the counts between all pairs of nodes, not only from node 1. Joining two halves at a middle node is a matrix product."

### Approach 1: Follow every path (too slow)

#### What I say out loud

> "I start at node 1 with k edges left. I try every edge that leaves the node and continue from there with one edge less. When no edge is left, I check if I'm at node n."

#### Intuition

For Example 2, the program makes these calls. Each line shows the node, and the indentation shows how many edges were used:

```text
node 1, 5 edges left
  node 2, 4 left
    node 3, 3 left
      node 1, 2 left
        node 2, 1 left
          node 3, 0 left     counts 1
        node 3, 1 left
          node 1, 0 left     counts 0
  node 3, 4 left
    node 1, 3 left
      node 2, 2 left
        node 3, 1 left
          node 1, 0 left     counts 0
      node 3, 2 left
        node 1, 1 left
          node 2, 0 left     counts 0
          node 3, 0 left     counts 1
```

Notice that "node 3, 1 left" and "node 1, 3 left" and others depend only on two numbers: the node and the edges that are left. How we came there doesn't matter. "Node 3, 1 left" appears twice and gives the same result twice.

#### Algorithm

1. `follow(node, left)`: if `left` is 0, return 1 for node n and 0 for any other node.
2. Otherwise, go through all edges that start at the node, and add up `follow` for their ends with `left - 1`.
3. The answer is `follow(1, k)`.

#### Why it is correct

Every path with at least one edge has exactly one first edge. So the paths from a node are split into groups by their first edge, and each path is in one group. After the first edge, any path with one edge less may follow. With 0 edges there is only the path that stays where it is.

Equal lines in the input are different entries of the edge list, so each of them opens its own group.

#### Dry run

Example 2, k = 5. These are all calls that still have edges left, in the order in which they end.

| Call | Edges that it follows | Results | Returns |
|---|---|---|---|
| node 2, 1 left | to 3 | 1 | 1 |
| node 3, 1 left | to 1 | 0 | 0 |
| node 1, 2 left | to 2, to 3 | 1, 0 | 1 |
| node 3, 3 left | to 1 | 1 | 1 |
| node 2, 4 left | to 3 | 1 | 1 |
| node 3, 1 left | to 1 | 0 | 0 |
| node 2, 2 left | to 3 | 0 | 0 |
| node 1, 1 left | to 2, to 3 | 0, 1 | 1 |
| node 3, 2 left | to 1 | 1 | 1 |
| node 1, 3 left | to 2, to 3 | 0, 1 | 1 |
| node 3, 4 left | to 1 | 1 | 1 |
| node 1, 5 left | to 2, to 3 | 1, 1 | 2 |

With the five calls that have no edge left, the run makes 17 calls.

#### Java code

```java title="Approach 1: follow every path (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] from = new int[m], to = new int[m];
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            from[e] = Integer.parseInt(st.nextToken());
            to[e] = Integer.parseInt(st.nextToken());
        }
        System.out.println(follow(from, to, 1, n, k));
    }

    /** Number of paths from node to target with exactly left edges. */
    static int follow(int[] from, int[] to, int node, int target, int left) {
        if (left == 0) return node == target ? 1 : 0;
        int total = 0;
        for (int e = 0; e < from.length; e++) {
            if (from[e] == node) total = (total + follow(from, to, to[e], target, left - 1)) % MOD;
        }
        return total;
    }
}
```

#### Time complexity

**O(m · d^k)**, where d is the largest number of edges that leave a node (for d ≥ 2). There are up to d^k paths, and each call looks through all m edges. Even in the small Example 2, k = 5 needs 17 calls, k = 20 needs 1,428, and k = 50 needs 6,601,565.

#### Space complexity

**O(k)** for the recursion, besides the edges. With k = 10^9 the stack overflows, whatever the graph looks like, if some path is that long.

#### The bridge to the next approach

> "The result depends only on the node and the number of edges left. There are only n nodes. So for each length, I need n numbers and not a list of paths."

### Approach 2: Count edge by edge (too slow)

#### What I say out loud

> "For each node I keep the number of paths that end there. For one more edge, I go through all edges and send the count of the start node to the end node. After k rounds I read the number of node n."

#### Intuition

This is the table from my hand calculation. It is dynamic programming, where the state is "number of edges used, current node". Only the last line of the table is needed for the next one.

```text
4 edges           1: 1 path      2: 1 path      3: 2 paths
                   │    \          │              │
                   │     └────┐    │              │
                   ↓          ↓    ↓              ↓
edge              1->2       1->3  2->3          3->1
                   │           \   /              │
5 edges           2: 1         3: 1 + 1 = 2      1: 2
```

Notice that all paths of a node move along each edge that leaves the node. If two edges leave it, its count is used twice. That's right, because each path can continue in two ways.

#### Algorithm

1. With 0 edges, there is one path to node 1 and none to the others.
2. Repeat k times: start with a new array of zeros. For each edge a → b, add `ways[a]` to `next[b]`.
3. Print the number for node n.

#### Why it is correct

**Invariant:** after `step` rounds, `ways[v]` is the number of paths from node 1 to v with exactly `step` edges, modulo 10^9 + 7. A path with one more edge has exactly one last edge a → b. Before it, there is any path to a with one edge less. So adding up over all edges that end in b counts each path once.

The new array matters. If I wrote into the old one, a count that was already moved could be moved again in the same round.

#### Dry run

Example 2.

| Step | `ways[1]`, `ways[2]`, `ways[3]` | What happens |
|---|---|---|
| start | 1, 0, 0 | only the path without an edge |
| 1 | 0, 1, 1 | node 1 sends its 1 to the nodes 2 and 3 |
| 2 | 1, 0, 1 | node 2 sends to 3, node 3 sends to 1 |
| 3 | 1, 1, 1 | node 1 sends to 2 and 3, node 3 sends to 1 |
| 4 | 1, 1, 2 | node 3 gets 1 from node 1 and 1 from node 2 |
| 5 | 2, 1, 2 | the answer is 2 |

#### Java code

```java title="Approach 2: count edge by edge (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] from = new int[m], to = new int[m];
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            from[e] = Integer.parseInt(st.nextToken());
            to[e] = Integer.parseInt(st.nextToken());
        }

        int[] ways = new int[n + 1];                        // ways[v] = paths from 1 to v so far
        ways[1] = 1;                                        // no edge: we stand on node 1
        for (int step = 1; step <= k; step++) ways = walkOneEdge(ways, from, to);
        System.out.println(ways[n]);
    }

    static int[] walkOneEdge(int[] ways, int[] from, int[] to) {
        int[] next = new int[ways.length];
        for (int e = 0; e < from.length; e++) {
            next[to[e]] = (next[to[e]] + ways[from[e]]) % MOD;
        }
        return next;
    }
}
```

#### Time complexity

**O(k · (n + m))**: each round clears n numbers and goes through m edges. For the largest input these are 10^9 · 9,900 ≈ 10^13 steps. In one run on my laptop, 100,000 rounds with 9,900 edges took about 1.2 seconds. A billion rounds would need more than three hours.

#### Space complexity

**O(n)** for the two arrays, besides the edges.

#### The bridge to the next approach

> "Each round adds only one edge to the paths. I'd like to go from 4 edges to 8 in one round. A path with 8 edges is a path with 4 edges to some middle node, and then another one with 4 edges. The second half doesn't start at node 1. So I need the counts from every node to every node. That's a table with n² entries, and k has only 30 bits."

### Approach 3: Powers of the adjacency matrix (recommended)

#### What I say out loud

> "Entry a, b of my table is the number of paths from a to b with a certain number of edges. For one edge, that's the adjacency matrix. To join two tables, I sum over the middle node: paths from a to mid times paths from mid to b. This is matrix multiplication. So I need the k-th power, and I get it by repeated squaring."

#### Intuition

An **adjacency matrix** is a table whose entry in row a and column b tells how many edges lead from a to b. See [[a8-graph-representation|Graph Representation]].

Take the paths from node 1 to node 3 with 4 edges in Example 2. Cut each one in the middle, after 2 edges:

```mermaid title="Paths with 4 edges from 1 to 3, sorted by the node in the middle"
flowchart LR
    S["from 1"] -->|"1 way, 2 edges"| A["middle 1"]
    S -->|"0 ways"| B["middle 2"]
    S -->|"1 way, 2 edges"| C["middle 3"]
    A -->|"1 way, 2 edges"| T["to 3"]
    B -->|"0 ways"| T
    C -->|"1 way, 2 edges"| T
```

The total is 1 · 1 + 0 · 0 + 1 · 1 = 2. Along one arrow chain, I multiply, because every first half can be combined with every second half. Over the middle nodes, I add, because a path has only one node in its middle.

Now the same for all pairs. This is one multiplication of tables:

```text
 paths with 2 edges         paths with 2 edges         paths with 4 edges
        to 1  2  3                 to 1  2  3                 to 1  2  3
from 1    1  0  1          from 1    1  0  1          from 1    1  1  2
from 2    1  0  0     x    from 2    1  0  0     =    from 2    1  0  1
from 3    0  1  1          from 3    0  1  1          from 3    1  1  1
```

Notice the row of node 1 on the left and the column of node 3 in the middle: 1, 0, 1 and 1, 0, 1. Their product is the 2 in the upper right corner.

The rest is the usual power by squaring. [[cses-fibonacci-numbers|Fibonacci Numbers]] explains it for matrices from the beginning, and [[cses-exponentiation|Exponentiation]] for numbers.

#### Algorithm

1. `square`: count the edges for each pair (a, b).
2. `result`: ones on the diagonal, zeros elsewhere. With 0 edges you stay where you are.
3. While k > 0: if the last bit of k is 1, multiply `result` by `square`. Halve k. If anything is left, multiply `square` by itself.
4. Print the entry in row 1 and column n of `result`.

In `multiply`, the loops go over a, then `mid`, then b. So the inner loop runs along two rows in memory. If there is no path from a to `mid`, the inner loop is skipped.

#### Why it is correct

**Joining two tables:** let X hold the counts for p edges and Y those for q edges. Each path from a to b with p + q edges has exactly one node after p edges, call it `mid`. The first part is one of X[a][mid] paths, the second part is one of Y[mid][b] paths, and they can be chosen independently. So the sum over all `mid` of X[a][mid] · Y[mid][b] counts each path exactly once.

**Invariant of the loop:** (edges in `result`) + (the current k) · (edges in `square`) is the original k. If k is odd, one `square` moves over to `result`. Then halving k and doubling the edges of `square` cancel out. At the end the current k is 0, so `result` holds the paths with exactly k edges.

**No overflow:** a product of two remainders is less than M², with M = 10^9 + 7. The code keeps every running sum below 8 · M²: if it is larger, it subtracts 8 · M², which doesn't change the remainder. So before the subtraction, the sum is less than 9 · M² ≈ 9.0000002 · 10^18. A `long` holds up to about 9.22 · 10^18.

**The 30-second version to say to the interviewer:**

> "Entry a, b of the adjacency matrix is the number of paths with one edge. If I multiply the tables for p and q edges, I sum over the node after p edges, and each path with p + q edges is counted once. So the k-th power has the counts for exactly k edges. Repeated squaring needs at most 58 products of 100 by 100 matrices, about 60 million multiplications."

#### Dry run

Example 2, k = 5, which is 101 in binary. The rows of a table are separated by a slash.

| k in the loop | Last bit | `square` holds | `square` | `result` after the round |
|---|---|---|---|---|
| 5 | 1 | 1 edge | 0 1 1 / 0 0 1 / 1 0 0 | 0 1 1 / 0 0 1 / 1 0 0 (1 edge) |
| 2 | 0 | 2 edges | 1 0 1 / 1 0 0 / 0 1 1 | 0 1 1 / 0 0 1 / 1 0 0 (1 edge) |
| 1 | 1 | 4 edges | 1 1 2 / 1 0 1 / 1 1 1 | 2 1 2 / 1 1 1 / 1 1 2 (5 edges) |

The first row of the last table is 2, 1, 2, the same as the last line of Approach 2. The answer is the entry for 1 → 3, which is 2.

By hand: with 1 edge, node 1 reaches the nodes 2 and 3 in one way each. With 4 more edges, 1 path leads from 2 to 3 and 1 path from 3 to 3. Together 2.

#### Java code

```java title="Approach 3: powers of the adjacency matrix (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;
    static final long LIMIT = 8 * MOD * MOD;                // one more product still fits into a long

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long[][] square = new long[n][n];                   // paths with 1 edge, then 2, 4, 8, ...
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            square[a - 1][b - 1]++;                         // the same edge may come twice
        }
        long[][] result = new long[n][n];                   // paths with 0 edges
        for (int v = 0; v < n; v++) result[v][v] = 1;

        while (k > 0) {
            if ((k & 1) == 1) result = multiply(result, square);
            k >>= 1;
            if (k > 0) square = multiply(square, square);
        }
        System.out.println(result[0][n - 1]);
    }

    /** z[a][b] = sum over all middle nodes of x[a][mid] * y[mid][b]. */
    static long[][] multiply(long[][] x, long[][] y) {
        int n = x.length;
        long[][] z = new long[n][n];
        for (int a = 0; a < n; a++) {
            long[] row = z[a];
            for (int mid = 0; mid < n; mid++) {
                long first = x[a][mid];
                if (first == 0) continue;                   // no path from a to mid
                long[] second = y[mid];
                for (int b = 0; b < n; b++) {
                    long sum = row[b] + first * second[b];
                    row[b] = sum >= LIMIT ? sum - LIMIT : sum;
                }
            }
            for (int b = 0; b < n; b++) row[b] %= MOD;
        }
        return z;
    }
}
```

#### Time complexity

**O(n³ · log k)** in the worst case. One product has n³ = 10^6 multiplications for n = 100. There is a squaring for each bit of k except the highest, and one product for each one bit. For k ≤ 10^9 the largest number of products is 58, for example for k = 939,524,095.

I counted this k with the complete graph and n = 100: 56,990,000 multiplications. It is a little less than 58 · 10^6, because `result` and the first `square` contain zeros. The whole program took about 0.09 seconds on my laptop, with JDK 17.

**What about the slow `%`?** The simple version writes `row[b] = (row[b] + first * second[b]) % MOD`. The code above needs only one `%` per entry and compares and subtracts otherwise. I measured both in a loop inside one program. After a warm-up, one run took about 32 ms with the subtraction and mostly 43 to 55 ms with `%` for every product. These are times from one laptop. Both are far below one second, so in an interview the simple version is also fine.

#### Space complexity

**O(n²)**: a few tables with 10,000 `long` values, 80 KB each.

#### The bridge to the next approach

> "This is good enough. But I notice that I print one entry and compute `result` for all start nodes. I only need the row of node 1. If `result` is one row, a product with it costs n² and not n³."

### Alternative: One row times the squares

#### What I say out loud

> "I keep the squares as before. But instead of a result table, I carry the counts from node 1 only, like in the step-by-step solution. For each one bit of k, I advance this row by as many edges as the square has. That costs n² instead of n³."

#### Intuition

It is Approach 2 with longer steps. There, a step always had one edge. Here, a step has 1, 2, 4, 8, … edges:

```text
Example 2, k = 5 = 1 + 4

0 edges       1 edge              5 edges
1, 0, 0  -->  0, 1, 1  -------->  2, 1, 2
     table for 1     table for 4
```

Notice that the row for 1 edge is the first line of the table in Approach 2, and the row for 5 edges is the last line. The lines in between are never computed.

#### Algorithm

1. `square` is the adjacency matrix, `ways` is the row 1, 0, …, 0.
2. While k > 0: if the last bit is 1, replace `ways` by `ways` times `square`. Halve k. If anything is left, square the table.
3. Print the last number of `ways`.

A product of two tables is n such rows, so the program uses the same method for both.

#### Why it is correct

The row `ways` is always row 1 of the table `result` in Approach 3. Row 1 of a product X · Y needs only row 1 of X, together with the whole table Y. So leaving out the other rows of `result` changes nothing.

It also works because brackets don't matter in matrix products: (start · A) · A⁴ is the same as start · (A · A⁴).

#### Dry run

Example 2.

| k in the loop | Last bit | `square` holds | `ways` after the round |
|---|---|---|---|
| 5 | 1 | 1 edge | 0, 1, 1 |
| 2 | 0 | 2 edges | 0, 1, 1 |
| 1 | 1 | 4 edges | 2, 1, 2 |

#### Java code

```java title="Alternative: one row times the squares"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;
    static final long LIMIT = 8 * MOD * MOD;                // one more product still fits into a long

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long[][] square = new long[n][n];
        for (int e = 0; e < m; e++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            square[a - 1][b - 1]++;
        }
        long[] ways = new long[n];                          // ways[v] = paths from node 1 to v
        ways[0] = 1;

        while (k > 0) {
            if ((k & 1) == 1) ways = advance(ways, square);
            k >>= 1;
            if (k > 0) {
                long[][] next = new long[n][];
                for (int a = 0; a < n; a++) next[a] = advance(square[a], square);
                square = next;
            }
        }
        System.out.println(ways[n - 1]);
    }

    /** One row times a table: continue all paths of the row with the paths of the table. */
    static long[] advance(long[] row, long[][] table) {
        int n = row.length;
        long[] next = new long[n];
        for (int mid = 0; mid < n; mid++) {
            long first = row[mid];
            if (first == 0) continue;
            long[] second = table[mid];
            for (int b = 0; b < n; b++) {
                long sum = next[b] + first * second[b];
                next[b] = sum >= LIMIT ? sum - LIMIT : sum;
            }
        }
        for (int b = 0; b < n; b++) next[b] %= MOD;
        return next;
    }
}
```

#### Time complexity

**O(n³ · log k)** in the worst case, the same order of growth. The squarings remain, at most 29 of them. The products with one bits now cost only n² each. For the complete graph with n = 100 and k = 939,524,095, I counted 29,270,000 multiplications instead of 56,990,000.

If there are many questions with different k on the same graph, the difference is large: compute the 30 squares once, and each question costs only O(n² · log k).

#### Space complexity

**O(n²)** for the table, and O(n) for the row.

## 5. Comparison table

n = number of nodes, m = number of edges, k = length of the paths, d = largest number of edges that leave one node (d ≥ 2). No approach depends on chance, so both time columns are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow every path | O(m · d^k) | O(m · d^k) | O(k) |
| 2. Edge by edge | O(k · (n + m)) | O(k · (n + m)) | O(n) |
| 3. Matrix powers | O(n³ · log k) | O(n³ · log k) | O(n²) |
| Alternative: one row | O(n³ · log k), half the products | O(n³ · log k) | O(n²) |

The list of edges, O(m), is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow every path | Can print the paths themselves | Exponential | For tests with tiny graphs |
| 2. Edge by edge | Short, little memory, good for large sparse graphs | k rounds | If k · m is up to about 10^8 |
| 3. Matrix powers | k up to 10^9 and more, answers for all pairs | n must be small | The answer in an interview |
| Alternative: one row | About half the work, fast for many k | Two kinds of products to explain | If there are many questions for one graph |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It uses one method for all products, and its explanation is short: "cut the path at a node in the middle".

**Is it optimal?** Not in theory. There are matrix products with fewer than n³ multiplications, for example Strassen's method. For n = 100 they gain little and need much more code. The alternative saves about half of the work with a small change.

**When another one is better in practice:** compare k · m with n³ · log k. For a graph with 100,000 nodes and k = 50, a matrix is impossible, and edge by edge needs only 50 rounds.

**Where to stop:** after Approach 3. If time is left, mention that one row is enough for the result.

## 7. Interview script: code it and test it

### What I say while coding

> "The table for one edge: I count with `++`, in case an edge is given twice. Nodes are numbered from 1, so I subtract 1."

> "The result starts with ones on the diagonal. With no edge, there is one path from each node to itself."

> "In the loop, I halve k and square only if something is left. That saves the last square, which nobody uses."

> "In the product, the middle node is the second loop. Then the inner loop goes along a row, which is good for the cache."

> "Each product is about 10^18, so I can't add up 100 of them. I subtract 8 · M² when the sum gets that large. Taking the remainder every time would also be right."

### Testing out loud

**A normal case, Example 1 with k = 8:** three rounds only square the table. The table for 8 edges has the first row 2, 3, 2, and `result` takes it over in the last round. The entry for 1 → 3 is `2`. Correct.

**One edge 1 → 2, k = 1:** one round. `result` becomes the adjacency matrix. It prints `1`. Correct.

**Only the edge 2 → 1, k = 1:** the only one is in row 2, column 1. Row 1 is empty. It prints `0`. Correct.

**The edges 1 → 2 and 2 → 1, k = 8:** the table for 2 edges is the identity matrix, since you always come back. It stays like this for 4 and 8. The entry for 1 → 2 is `0`. Correct. For k = 999,999,999 it prints `1`, because this k is odd.

**The same edge twice and a loop, edges 1 → 3, 1 → 3, 3 → 3, k = 3:** the first edge can be chosen in two ways, then the loop is used twice. It prints `2`. Correct.

**A dead end, edges 1 → 2 and 2 → 3 with k = 1,000,000,000:** no path has more than 2 edges. All tables from 4 edges on are zero. It prints `0`. Correct.

**The complete graph, n = 100, k = 939,524,095:** the program prints `664672732`. For complete graphs there is a formula, ((n − 1)^k − (−1)^k) / n, and my tests compare the program with it for several k.

**Official tests:** Approach 3, the alternative and the skeleton pass all 10 CSES tests stored with this site. Approach 2 passes 8 of them, all except the two with k above 10^8. Approach 1 passes 7. It also fails on a chain with 60 nodes and k = 30, where every edge is given twice: 2^30 paths are too many.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Repeated nodes allowed, exactly k, equal edges, loops |
| Step by step | 6 min | n numbers per length, k · m = 10^13 |
| Doubling | 9 min | Middle node, why a table for all pairs, product |
| Code | 10 min | Adjacency counts, power loop, product with remainders |
| Test | 5 min | Example 2, a pair of nodes with k even |
| Challenges and follow-ups | 9 min | At most k, many questions, shortest path version |
| Reserve | 2 min | |

**Where the time should go:** into the middle node. If you can explain why the sum over the middle node counts each path once, the rest is standard code.

**If you get stuck:**

1. Write the step-by-step solution first. It is right and short, and it shows which numbers you need.
2. Ask how to get from 4 edges to 8. If the second half can start anywhere, you need all pairs.
3. If you forget the loop for powers, use recursion: the table for k is the square of the table for k / 2, times the adjacency matrix if k is odd.

## 9. Interviewer challenges

### About the method

#### Why do you need all pairs, if the path starts at node 1?

**What they are testing:** whether you understand what doubling needs.

**How to reason:** look at the second half of a path. Where does it start?

**What I say:** "The first half starts at node 1, but the second half starts at any node. To double the length, I need the second halves from every possible middle node. So the squares must be full tables. The result itself needs only the row of node 1."

**Nuance:** this is the idea of the alternative. It computes full tables for the squares, but only one row for the result.

#### Would diagonalizing the matrix be faster?

**What they are testing:** whether you know when a textbook formula is usable.

**How to reason:** which numbers would appear, and what do you need at the end?

**What I say:** "For a matrix that can be diagonalized, the power would be easy with its eigenvalues. But these are irrational or complex numbers in general, and I need an exact remainder. Also, not every adjacency matrix can be diagonalized, for example a single edge from 1 to 2. Repeated squaring has no such conditions."

**Nuance:** there is an exact relative of this idea: the characteristic polynomial. It gives a rule for the counts with n earlier values, and the power of x modulo this polynomial costs O(n² · log k). Finding the polynomial costs extra, and for n = 100 it's not needed.

### About the calculation

#### What happens with the sums in the product?

**What they are testing:** whether you see that one remainder at the end is not enough here.

**How to reason:** 100 products of up to 10^18 each.

**What I say:** "Nine such products fit into a `long`, but I add up to 100. So I reduce in between. Either with `%` after every product, or by subtracting 8 · M² when the sum reaches it. Then the sum always stays below 9 · M²."

**Nuance:** the bound is tight. With 9 · M² as the limit, one more product can overflow. I tried it: Example 1 is still right, but both large official tests are wrong.

#### Your matrix has many zeros in a sparse graph. Can you use that?

**What they are testing:** whether you know how the squares develop.

**How to reason:** the first table is sparse. What about the table for 64 edges?

**What I say:** "The code skips a middle node if there is no path to it. This helps in the first rounds. But the tables usually fill up quickly. After a few squarings, most pairs are connected by some path. So the worst case stays n³ per product."

**Nuance:** if the graph consists of separate parts or has no cycles, the tables stay sparse. In a graph without cycles, no path has more than n − 1 edges, and all higher powers are zero.

## 10. Follow-up questions the interviewer might ask

**"Count the paths with at most k edges."**
Add a new node S with an edge from n to S and a loop at S. A path that reaches n after at most k edges goes to S and waits there. So count the paths from 1 to S with exactly k + 1 edges. O(n³ · log k) time, O(n²) space. For Example 1 with k = 8 this gives 8 (I ran it).

**"There are 10^5 questions, each with its own a, b and k."**
Compute the 30 squares once. For each question, carry the row of a through the squares of the one bits. O(n³ · log k) once, then O(n² · log k) per question, with O(n² · log k) space. If the answers may be computed offline and many questions share the same k, compute that table only once.

**"The edges have lengths, and I want the shortest path with exactly k edges."**
Then a table holds minimum lengths. Joining two halves adds the lengths, and over the middle nodes you take the minimum instead of the sum. That's [[cses-graph-paths-ii|Graph Paths II]], also O(n³ · log k).

**"Is there any path with exactly k edges, yes or no?"**
Store true or false, with "or" instead of plus and "and" instead of times. With a row as a bit set, a product costs O(n³ / 64). A question for many lengths on one large undirected graph is [[cses-fixed-length-walk-queries|Fixed Length Walk Queries]].

**"The edges change with time: on odd days graph A, on even days graph B."**
Take the product A · B as one double step and raise it to the power k / 2, and multiply by A once more if k is odd. Here the order of the matrices matters. O(n³ · log k) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking of simple paths.** If visited nodes are forbidden, both examples give `0` instead of 2 (verified).
- **Counting at most k edges.** With an extra loop at every node, waiting is possible at every place, and Example 1 gives `200` (verified). This is not even the number of paths with at most 8 edges, which is 8, because the same path can wait at different moments.
- **Treating the edges as undirected.** Example 1 gives `896` (verified).
- **Raising each entry to a power.** Squaring the entries one by one is not the square of the matrix. Example 1 gives `0`, because the graph has no direct edge from 1 to 3 (verified).

### Implementation mistakes

> [!MISTAKE] Setting a 1 for an edge instead of counting
> With `square[a - 1][b - 1] = 1`, an edge that is given twice counts once. For the edges 1 → 3, 1 → 3, 3 → 3 and k = 3, the program prints `1` instead of 2 (verified). Both examples are still right.

- **Starting `result` with zeros.** Then all products are zero. Both examples give `0` (verified).
- **Adding up 100 products without a reduction.** Example 1 is still right. The second large official test gives `-199982641`, a negative number (verified).
- **Reading the wrong corner.** `result[n - 1][0]` counts the paths from n to 1. Example 1 gives `3` (verified).
- **In Approach 2: writing into the same array.** Then counts move over several edges in one round. Example 1 gives `23833` instead of 2 (verified).
- **Using `int` for the product.** Both factors can be about 10^9, so the product needs a `long`.

## 12. Pattern recognition

**The pattern:** count sequences of exactly k steps between a small number of states. The table of allowed steps, raised to the power k, holds the counts for all pairs of states.

**Signals in the problem statement:**

- "Exactly k" steps or edges, with k up to 10^9 or more.
- Few states, up to about 100.
- Nodes and edges may repeat.
- A count modulo a prime.

**Related problems in this list:**

- [[cses-graph-paths-ii|Graph Paths II]]: the same doubling with minimum and plus.
- [[cses-throwing-dice|Throwing Dice]]: a rule with six earlier values, written as a matrix.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: matrix powers from the beginning.
- [[cses-game-routes|Game Routes]]: counting paths of any length in a graph without cycles.
- [[cses-planets-queries-i|Planets Queries I]]: doubling with one edge per node, where a table of targets is enough.

**Takeaway:** if a path is too long to walk, cut it at its middle node. Sum over the middle, and the length doubles.

## 13. 60-second revision card

**Key insight:** the number of paths with p + q edges from a to b is the sum over the node after p edges. This is a matrix product, so the k-th power of the adjacency matrix counts the paths with exactly k edges.

**Invariant:** edges in `result` + k · edges in `square` = the original k.

**Complexity:** O(n³ · log k) time, O(n²) space.

**Code skeleton:**

```java title="Graph Paths I with matrix powers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = 1_000_000_007, LIMIT = 8 * MOD * MOD;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long[][] square = new long[n][n], result = new long[n][n];
        for (int v = 0; v < n; v++) result[v][v] = 1;       // paths with no edge
        while (m-- > 0) {
            st = new StringTokenizer(in.readLine());
            square[Integer.parseInt(st.nextToken()) - 1][Integer.parseInt(st.nextToken()) - 1]++;
        }
        for (; k > 0; k >>= 1) {
            if ((k & 1) == 1) result = multiply(result, square);
            if (k > 1) square = multiply(square, square);
        }
        System.out.println(result[0][n - 1]);
    }

    static long[][] multiply(long[][] x, long[][] y) {
        int n = x.length;
        long[][] z = new long[n][n];
        for (int a = 0; a < n; a++) {
            for (int mid = 0; mid < n; mid++) {
                if (x[a][mid] == 0) continue;
                for (int b = 0; b < n; b++) {
                    long sum = z[a][b] + x[a][mid] * y[mid][b];
                    z[a][b] = sum >= LIMIT ? sum - LIMIT : sum;
                }
            }
            for (int b = 0; b < n; b++) z[a][b] %= MOD;
        }
        return z;
    }
}
```

**Main traps:**

- Count equal edges with `++`.
- The result starts with ones on the diagonal.
- 100 products don't fit into a `long`, so reduce in between.
- Exactly k edges, not at most k.

**What to say in one breath:** "A table holds the number of paths between all pairs of nodes for a fixed number of edges. To join two tables, I multiply the two counts and sum over the node in the middle, which is matrix multiplication. The adjacency matrix is the table for one edge, so I need its k-th power, and repeated squaring needs at most 58 products of 100 by 100. The answer is the entry from 1 to n."
