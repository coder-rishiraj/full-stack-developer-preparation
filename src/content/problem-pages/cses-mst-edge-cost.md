---
problemId: cses-mst-edge-cost
title: MST Edge Cost
source: cses
sourceUrl: https://cses.fi/problemset/task/3409
difficulty: hard
patterns: [advanced-graphs, union-find, trees, sorting]
relatedLessons: [a8-mst-kruskal, a8-union-find, a6-lca, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a connected graph with n nodes and m edges. Each edge has a weight and works in both directions.

A **spanning tree** is a choice of n − 1 edges that connects all nodes. Its cost is the sum of its weights. Now one edge is fixed: the spanning tree must contain it. How cheap can the tree be? Answer this question for each of the m edges.

**Example 1** (the CSES example)

- Input: 5 nodes and the edges `1 2 4`, `1 3 2`, `2 4 2`, `3 4 1`, `3 5 4`, `4 5 3`.
- Output: `10`, `8`, `8`, `8`, `9`, `8`.
- Why: the cheapest tree of all costs 8. It has the edges `1 3`, `2 4`, `3 4`, `4 5`, so each of them gets 8. If `3 5` must be in, it takes the place of `4 5` and costs 1 more. If `1 2` must be in, it can take the place of `1 3`, and the cost is 8 + 4 − 2 = 10.

**Example 2** (an extra example)

- Input: 6 nodes and the edges `1 2 2`, `2 3 5`, `3 4 1`, `4 5 5`, `5 6 3`, `1 6 6`, `1 3 5`, `2 5 9`.
- Output: `16`, `16`, `16`, `16`, `16`, `17`, `16`, `20`.
- Why: the first five edges form a tree of cost 16, and no tree is cheaper. The edge `1 3` is not in this tree, but it can replace `2 3`, which has the same weight. So its answer is 16 too. The edge `2 5` costs 9 and can replace an edge of weight 5: 16 + 9 − 5 = 20.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n and 1 ≤ w ≤ 10^9.
- The graph is connected and simple, and each edge appears at most once.
- Time limit: 1 second (memory limit 512 MB).

The answers come in the order of the input, one per line.

## 2. Practice first: try it before reading on

The problem has two parts. The first one is a formula, and a pencil is enough to find it. The second one is about computing one part of the formula 200,000 times.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the cheapest tree of Example 2 as a line. Add the edge `2 5` to it. Which edges can you take out now? Which one do you want to take out?
3. Write down a formula for the answer.
4. Then think about a graph where the cheapest tree is one long line of 100,000 nodes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Don't build a new tree for every edge. Start with one cheapest tree and put the edge into it. Now there is exactly one cycle. What do you gain by removing an edge of this cycle, and which one should it be?

> [!HINT] Hint 2: the kind of tool you need
> The answer is: the total of the cheapest tree, plus w, minus the heaviest edge on the tree path between a and b. In a long line, walking along this path is too slow. You need a structure in which the way up is short. There are at least two: jumps with lengths that double, or a structure that you have already used to build the tree.

> [!HINT] Hint 3: almost the whole plan
> Run Kruskal's algorithm with a union-find that always puts the smaller component below the larger one, and do not shorten any path. Store at each link the weight of the edge that made it. No node is then more than log₂ n links below the top. For each edge, climb from both ends, always over the lighter link, until both meet. The largest weight on the way is the heaviest edge on the tree path.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 prints `10 8 8 8 9 8`
- [ ] I can prove that no tree with the edge is cheaper than the formula says
- [ ] An edge that is in my tree gives the total itself, without a special case
- [ ] My totals are `long`
- [ ] My program is fast if the cheapest tree is one line with 100,000 nodes

## 3. Interview script: understand the problem (≈4 min)

**Me:** For each edge I must print the cost of a tree. The tree has to contain this edge, and apart from that it's as cheap as possible. Do I also have to print the tree?

**Interviewer:** No, only the cost.

**Me:** What if the edge is in the cheapest tree anyway?

**Interviewer:** What would you print then?

**Me:** The cost of the cheapest tree. The condition is fulfilled for free. So most answers will be equal to that number, and for the other edges it's something on top.

**Interviewer:** Good. And how much is on top?

**Me:** Let me look at the second example. The cheapest tree is a line.

```text
   1 --2-- 2 --5-- 3 --1-- 4 --5-- 5 --3-- 6       total 16

           +-----------------------+
                 new edge 2-5, weight 9
```

**Me:** If I add the edge from 2 to 5, there's a cycle: 2, 3, 4, 5 and back to 2. A tree has no cycle, so one edge has to go. It must be one of the cycle, otherwise the tree falls apart. I may choose, so I take out the heaviest one. That's a 5. So 16 + 9 − 5 = 20.

**Interviewer:** There are two edges with weight 5. Which one do you take?

**Me:** It makes no difference. I only print the cost.

**Interviewer:** And how do you know that starting from your tree is a good idea? Maybe the best tree with this edge looks completely different.

**Me:** That needs a proof. I'll give one before I write the code.

**Me:** How large can the numbers get? A tree has up to 99,999 edges with weights up to 10^9. That's about 10^14.

**Interviewer:** Right.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | Anything that costs n steps per edge is up to 2 · 10^10 steps. I need something like log n per edge. |
| 1 ≤ w ≤ 10^9 | The largest total is 99,999 · 10^9, about 10^14. An `int` ends at about 2.1 · 10^9. So the total is a `long`. |
| Equal weights are not excluded | An edge outside of my tree can cost nothing extra. |
| The graph is connected | A spanning tree exists, and any two nodes have a tree path between them. |
| The graph is simple | No edge from a node to itself, so each tree path in question has at least one edge. |
| Time limit 1 s | Up to 600,000 numbers in and 200,000 lines out. Read with a buffer, print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the cost is printed | I need the weight of the edge that leaves, not the edge itself. |
| Each edge is a question of its own | All questions refer to the same cheapest tree. I build it once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n is at least 2 in practice | The constraints allow n = 1. But a simple graph with one node has no edge, and m is at least 1. |
| The tree can be one long line | Nothing forbids it. So I count with paths of 10^5 edges, and I don't use a recursion over the tree. |

### Edge cases I will keep in mind

- One edge only: `2 1` / `2 1 1000000000`.
- The graph is a tree: `4 3` / `1 2 7` / `2 3 1` / `3 4 5`.
- A triangle with equal weights: `1 2 4` / `2 3 4` / `1 3 4`.
- One very expensive edge: `1 2 1` / `2 3 1` / `1 3 1000000000`.
- A total that does not fit into an `int`: a ring of 4 nodes, all weights 10^9.
- A line with an edge between its two ends: `5 6` / `4 5 1` / `3 4 2` / `2 3 3` / `1 2 4` / `1 5 9` / `3 5 2`.
- The largest input: 100,000 nodes in one line, and 100,000 edges on top.

## 4. Think out loud: from first idea to best solution

> "The slow way is to build a tree for each edge. The proof gives me a formula, so one tree is enough. Then the whole problem is one question, asked 200,000 times: what is the heaviest edge on a tree path? Walking is too slow for a long line. I know jumps that double. But I also remember that union-find already builds a very flat tree, and I look at whether it can answer the question."

### Approach 1: Build a tree for each edge (too slow)

#### What I say out loud

> "For each edge, I pay for it first and connect its two ends. Then I run Kruskal's algorithm for the rest. The total is the answer. That's m runs over m edges, so far too slow. But it's correct, and I can test against it."

#### Intuition

A short recap of **Kruskal's algorithm**: go through the edges from the lightest to the heaviest, and take each edge whose ends are not connected yet. The connected groups are kept in a **union-find**: each group has one representative, the root, and `find` returns it. [[cses-road-reparation|Road Reparation]] explains both the algorithm and its proof from the start.

To force an edge, take it before all others. Its ends are then connected, and the algorithm fills in the cheapest rest.

#### Algorithm

1. Sort the edges by weight once.
2. For each edge e:
   - Every node is alone. Connect the ends of e, and start the total with its weight.
   - Go through all edges in sorted order. Take each one that connects two groups, and add its weight.
   - Print the total.

#### Why it is correct

Glue the two ends of e together to one node. A spanning tree that contains e becomes a spanning tree of this smaller graph, and the other way round. The costs differ by w(e), always the same number. Kruskal's algorithm finds the cheapest tree of the smaller graph.

#### Dry run

Example 1:

| Forced edge | Taken after it, with the running total | Answer |
|---|---|---|
| `1 2 4` | `3 4` (5), `1 3` (7), `4 5` (10) | 10 |
| `1 3 2` | `3 4` (3), `2 4` (5), `4 5` (8) | 8 |
| `2 4 2` | `3 4` (3), `1 3` (5), `4 5` (8) | 8 |
| `3 4 1` | `1 3` (3), `2 4` (5), `4 5` (8) | 8 |
| `3 5 4` | `3 4` (5), `1 3` (7), `2 4` (9) | 9 |
| `4 5 3` | `3 4` (4), `1 3` (6), `2 4` (8) | 8 |

Compare the rows. The same edges come again and again. Every tree differs from the cheapest one, {`1 3`, `2 4`, `3 4`, `4 5`}, in at most one edge.

#### Java code

```java title="Approach 1: build a tree for each edge (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        int[] order = sortedByWeight(w);
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(cheapestWith(e, n, a, b, w, order)).append('\n');
        }
        System.out.print(out);
    }

    /** The total of a cheapest spanning tree that contains the forced edge. */
    static long cheapestWith(int forced, int n, int[] a, int[] b, int[] w, int[] order) {
        int[] parent = singles(n);
        parent[a[forced]] = b[forced];                 // take it before all others
        long total = w[forced];
        for (int e : order) {
            int ra = find(parent, a[e]), rb = find(parent, b[e]);
            if (ra == rb) continue;                    // it would close a cycle
            parent[ra] = rb;
            total += w[e];
        }
        return total;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];             // shortens the path on the way
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

Weight and edge number are packed into one `long` for sorting. The weight is in the upper bits, so it decides. 18 bits are enough for the number of an edge, because 2^18 = 262,144.

#### Time complexity

**O(m log m + m · (n + m) · log n)**, where n is the number of nodes and m the number of edges. Each of the m runs sets up n nodes and calls `find` twice for each of the m edges. This `find` shortens paths and costs O(log n) on average over many calls. For the largest input this is at least 2 · 10^5 · 3 · 10^5 = 6 · 10^10 steps. With the rough guide of 10^8 simple steps per second, that takes around ten minutes.

#### Space complexity

**O(n + m)** for the edges, the order and one parent array per run.

#### The bridge to the next approach

> "In the table, each tree differs from the cheapest one in at most one edge: the forced edge comes in, and one goes out. In the first row `1 2` came in and `2 4` went out. If that's always so, I don't need m runs. I need one tree, and for each edge the weight of the one that goes out.
>
> Which one is it? The new edge closes a cycle with the tree path between its ends. I must break this cycle, and I want to save as much as possible. So the heaviest edge on the path goes out."

### Approach 2: One tree, and walk along the path (too slow)

#### What I say out loud

> "I build one cheapest tree and remember its total. For an edge from a to b with weight w, the answer is total plus w minus the heaviest edge on the tree path from a to b. To find this edge, I hang the tree up at node 1, store the parent of each node, and walk up from both ends until they meet."

#### Intuition

Between two nodes of a tree there is exactly one path. If I choose a top node, each node has a **parent**, the next node on the way to the top, and a **depth**, the number of steps to the top. The path from a to b goes up from a, and up from b, until both ways meet.

To walk without missing the meeting point: always move the deeper one of the two.

```text
Example 1, tree hung up at node 1          (number: weight of the edge)

        1        depth 0
        |2
        3        depth 1       path for the edge 1-2, weight 4:
        |1                     2 -(2)-> 4 -(1)-> 3 -(2)-> 1
        4        depth 2       heaviest: 2
      2/ \3                    answer: 8 + 4 - 2 = 10
      2   5      depth 3
```

What about an edge that is in the tree already? Then the path from a to b is this edge itself. The heaviest edge on it weighs w, and the formula gives total + w − w = total. No special case is needed.

#### Algorithm

1. Run Kruskal's algorithm. Add up the total, and store the chosen edges as neighbour lists.
2. Start at node 1 and go through the tree with a queue. Store for each node its parent, the weight of the edge to the parent, and its depth.
3. For each edge of the input: as long as a and b differ, move the deeper one up and keep the largest weight. Print total + w − largest.

#### Why it is correct

First a word. A **cut** is a split of all nodes into two groups. An edge **crosses** the cut if its ends are in different groups. A route that starts in one group and ends in the other must cross the cut at least once.

Let T be the cheapest tree with cost `total`. Let e be an edge from a to b with weight w, and let h be the weight of the heaviest edge on the path between a and b in T.

**A tree with this cost exists.** Add e to T. This closes one cycle: the path and e. Remove the heaviest edge of the path. Everything stays connected, because the cycle offers a way around. There are n − 1 edges again, so it is a spanning tree. It contains e and costs total + w − h.

**No tree with e is cheaper.** Take any spanning tree S that contains e. Remove e. S falls into two parts, one with a and one with b. That is a cut. The path from a to b in T must cross it, with some edge f. Put f into S instead of e. The result is a spanning tree again, so it costs at least `total`:

cost(S) − w + w(f) ≥ total.

f is on the path, so w(f) ≤ h. That gives cost(S) ≥ total + w − w(f) ≥ total + w − h.

This also covers equal weights. Nothing in the proof needs the weights to be different. If there are several cheapest trees, any of them gives the same answer, because the answer is defined without my choice of T.

#### Dry run

Example 1. The tree hung up at node 1: 3 has the parent 1 (weight 2), 4 has the parent 3 (weight 1), 2 has the parent 4 (weight 2), 5 has the parent 4 (weight 3). The total is 8.

| Edge | Steps | Heaviest | Answer |
|---|---|---|---|
| `1 2 4` | 2 → 4 (2), 4 → 3 (1), 3 → 1 (2) | 2 | 8 + 4 − 2 = 10 |
| `1 3 2` | 3 → 1 (2) | 2 | 8 + 2 − 2 = 8 |
| `2 4 2` | 2 → 4 (2) | 2 | 8 |
| `3 4 1` | 4 → 3 (1) | 1 | 8 |
| `3 5 4` | 5 → 4 (3), 4 → 3 (1) | 3 | 8 + 4 − 3 = 9 |
| `4 5 3` | 5 → 4 (3) | 3 | 8 |

#### Java code

```java title="Approach 2: one tree, and walk along the path (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        List<List<int[]>> tree = new ArrayList<>();                // node -> {neighbour, weight}
        for (int v = 0; v <= n; v++) tree.add(new ArrayList<>());
        int[] group = singles(n);
        long total = 0;
        for (int e : sortedByWeight(w)) {
            int ra = find(group, a[e]), rb = find(group, b[e]);
            if (ra == rb) continue;                    // it would close a cycle
            group[ra] = rb;
            total += w[e];
            tree.get(a[e]).add(new int[] {b[e], w[e]});
            tree.get(b[e]).add(new int[] {a[e], w[e]});
        }

        int[] parent = new int[n + 1], up = new int[n + 1], depth = new int[n + 1];
        int[] queue = new int[n];                      // hang the tree up at node 1
        int size = 0;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int[] edge : tree.get(v)) {
                int u = edge[0];
                if (u == parent[v]) continue;
                parent[u] = v;
                up[u] = edge[1];                       // the weight of the edge from u to its parent
                depth[u] = depth[v] + 1;
                queue[size++] = u;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(total + w[e] - walk(a[e], b[e], parent, up, depth)).append('\n');
        }
        System.out.print(out);
    }

    /** The heaviest edge on the tree path, one step at a time. */
    static int walk(int a, int b, int[] parent, int[] up, int[] depth) {
        int max = 0;
        while (a != b) {
            if (depth[a] < depth[b]) {
                int t = a;
                a = b;
                b = t;
            }
            max = Math.max(max, up[a]);                // the deeper one goes up
            a = parent[a];
        }
        return max;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];             // shortens the path on the way
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m + m · h)**, where h is the length of the longest path in the tree. In the worst case h is n − 1, so this is **O(m · n)**. For a flat tree it is fast. For a long line it is not: with 2,000 nodes in a line and 2,000 extra edges between random nodes, I counted 1,333,180 steps, about n / 3 per edge. For n = 10^5 with 10^5 extra edges that becomes about 3.3 · 10^9 steps.

#### Space complexity

**O(n + m)**: the edges, the tree and three arrays per node.

#### The bridge to the next approach

> "The formula is proved, and the tree is built once. What costs time now is walking. In a line, two questions about long paths walk over the same edges, one by one.
>
> I could store the result of a longer walk. If I know, for each node, the heaviest edge on the next 1, 2, 4, 8 steps, then a walk of 13 steps is three jumps: 8, 4 and 1. This is binary lifting. It's known from the lowest common ancestor."

### Approach 3: Jumps of 1, 2, 4, 8, … steps (binary lifting)

#### What I say out loud

> "For each node and each k, I store where I am after 2^k steps up, and the heaviest edge on these steps. A long walk becomes at most 17 jumps. First I lift the deeper node to the depth of the other one. Then I lift both together until they are right below their meeting point."

#### Intuition

The table is built from its own previous row: 2^k steps are 2^(k−1) steps, and then 2^(k−1) steps again. The heaviest edge on the long way is the larger one of the two halves. The lesson [[a6-lca|Lowest Common Ancestor]] explains the jumps. Here each jump carries one more number, the heaviest edge.

```text
Example 2, the line hung up at node 1

node               1    2    3    4    5    6
depth              0    1    2    3    4    5
edge to parent     -    2    5    1    5    3

1 step   to        -    1    2    3    4    5
         heaviest  -    2    5    1    5    3
2 steps  to        -    -    1    2    3    4
         heaviest  -    -    5    5    5    5
4 steps  to        -    -    -    -    1    2
         heaviest  -    -    -    -    5    5

path from 6 to 1 has 5 steps: 6 -(4 steps)-> 2 -(1 step)-> 1
heaviest: the larger one of 5 and 2, so 5
```

Notice that the path has five edges, and I looked at two numbers.

#### Algorithm

1. Build the cheapest tree and hang it up at node 1, as before.
2. Fill the tables `jump[k][v]` and `heavy[k][v]` for k = 0, 1, …, 16.
3. For an edge from a to b, let a be the deeper one.
   - Lift a to the depth of b. Go through k from large to small, and jump if the jump isn't too long.
   - If a and b are equal now, stop.
   - Go through k from large to small again. If the two jumps lead to different nodes, take both. After that, a and b are children of the meeting point. Include the last step of both.
4. The largest number seen is the heaviest edge.

#### Why it is correct

`heavy[k][v]` is the maximum over exactly 2^k edges, because each row joins two neighbouring pieces of the row before. The jumps of a question cover the path from a to the meeting point and from b to the meeting point, without a gap. So the maximum over the jumps is the maximum over the path. The formula itself was proved in Approach 2.

In the second phase, both nodes have the same depth. If two jumps of the same length lead to different nodes, both are still below the meeting point. If they lead to the same node, the jump might be too long, so I don't take it. In the end, one step is left.

#### Dry run

Example 2, total 16. All questions here end in the first phase, because the tree is a line.

| Edge | Jumps | Heaviest | Answer |
|---|---|---|---|
| `1 2 2` | 2 → 1 (1 step, 2) | 2 | 16 |
| `2 3 5` | 3 → 2 (1 step, 5) | 5 | 16 |
| `3 4 1` | 4 → 3 (1 step, 1) | 1 | 16 |
| `4 5 5` | 5 → 4 (1 step, 5) | 5 | 16 |
| `5 6 3` | 6 → 5 (1 step, 3) | 3 | 16 |
| `1 6 6` | 6 → 2 (4 steps, 5), 2 → 1 (1 step, 2) | 5 | 16 + 6 − 5 = 17 |
| `1 3 5` | 3 → 1 (2 steps, 5) | 5 | 16 |
| `2 5 9` | 5 → 3 (2 steps, 5), 3 → 2 (1 step, 5) | 5 | 16 + 9 − 5 = 20 |

The second phase shows up in a tree with branches. Take the triangle `1 2 1`, `1 3 1`, `2 3 1000000000`. The nodes 2 and 3 have the same depth and are different. Every jump leads both to the same place, so none is taken. The last step of both gives the heaviest edge 1, and the answer is 2 + 1,000,000,000 − 1 = 1,000,000,001.

#### Java code

```java title="Approach 3: jumps of 1, 2, 4, 8, ... steps (binary lifting)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int LOG = 17;                         // 2^17 > 100,000

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        List<List<int[]>> tree = new ArrayList<>();                // node -> {neighbour, weight}
        for (int v = 0; v <= n; v++) tree.add(new ArrayList<>());
        int[] group = singles(n);
        long total = 0;
        for (int e : sortedByWeight(w)) {
            int ra = find(group, a[e]), rb = find(group, b[e]);
            if (ra == rb) continue;                    // it would close a cycle
            group[ra] = rb;
            total += w[e];
            tree.get(a[e]).add(new int[] {b[e], w[e]});
            tree.get(b[e]).add(new int[] {a[e], w[e]});
        }

        int[][] jump = new int[LOG][n + 1];            // jump[k][v]: 2^k steps above v, 0 = above the top
        int[][] heavy = new int[LOG][n + 1];           // heavy[k][v]: the heaviest edge on these steps
        int[] depth = new int[n + 1];
        int[] queue = new int[n];
        int size = 0;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int[] edge : tree.get(v)) {
                int u = edge[0];
                if (u == jump[0][v]) continue;
                jump[0][u] = v;
                heavy[0][u] = edge[1];
                depth[u] = depth[v] + 1;
                queue[size++] = u;
            }
        }
        for (int k = 1; k < LOG; k++) {
            for (int v = 1; v <= n; v++) {
                int half = jump[k - 1][v];             // two jumps of half the length
                jump[k][v] = jump[k - 1][half];
                heavy[k][v] = Math.max(heavy[k - 1][v], heavy[k - 1][half]);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(total + w[e] - heaviest(a[e], b[e], jump, heavy, depth)).append('\n');
        }
        System.out.print(out);
    }

    /** The heaviest edge on the tree path, with jumps of 2^k steps. */
    static int heaviest(int a, int b, int[][] jump, int[][] heavy, int[] depth) {
        if (depth[a] < depth[b]) {
            int t = a;
            a = b;
            b = t;
        }
        int max = 0;
        for (int k = LOG - 1; k >= 0; k--) {           // lift a to the depth of b
            if (depth[a] - depth[b] >= 1 << k) {
                max = Math.max(max, heavy[k][a]);
                a = jump[k][a];
            }
        }
        if (a == b) return max;
        for (int k = LOG - 1; k >= 0; k--) {           // lift both, but stay below the meeting point
            if (jump[k][a] != jump[k][b]) {
                max = Math.max(max, Math.max(heavy[k][a], heavy[k][b]));
                a = jump[k][a];
                b = jump[k][b];
            }
        }
        return Math.max(max, Math.max(heavy[0][a], heavy[0][b]));              // the last step of both
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];             // shortens the path on the way
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m + n log n + m log n)**, together O(m log m), because m ≥ n − 1 and n ≤ 10^5. The tables have 17 · 10^5 entries each. A question makes at most 34 checks. That is about 7 million checks for all edges. Fast enough.

#### Space complexity

**O(n log n + m)**. The two tables hold 2 · 17 · 100,001 numbers, about 3.4 million, or 14 MB.

#### The bridge to the next approach

> "This passes. But it's a lot of machinery: the tree as lists, a search to hang it up, two tables, and a question with two phases. Every part can hide a mistake.
>
> What makes it necessary? The tree can be a long line, and I can't choose its shape. But there's another tree in my program that I can shape: the arrows of the union-find. If the smaller group always goes below the larger one, no node is deeper than log₂ n. That's 16 for 10^5 nodes, so there I can walk step by step.
>
> Does this flat tree know the heaviest edge? Its arrows are not edges of the graph. But every arrow was made by an edge, at a certain weight. And two nodes get connected in it at the same moment as in the real tree. Let me check whether that moment is what I need."

### Approach 4: Climb the union-find itself (recommended)

#### What I say out loud

> "I run Kruskal's algorithm with union by size and without shortening any path. When a root goes below another root, I store the weight of the edge that caused it. The path up is at most log₂ n arrows long, and the weights only grow on the way up. For a question I climb from both ends, always over the lighter arrow, until they meet. The heaviest arrow I used is the heaviest edge on the tree path."

#### Intuition

Ask a different question: **at which weight did a and b become connected?** Kruskal's algorithm adds edges from light to heavy. The tree path between a and b is complete at the moment when its last edge is added, and this is its heaviest edge. So the weight of that moment is exactly the number h.

The union-find records these moments. Here is Example 2:

```text
real tree (a line)                union-find (arrows go up)

1 -2- 2 -5- 3 -1- 4 -5- 5 -3- 6            4
                                       1/  |5  \5
order of the edges:                    3   2    6
3-4 (1), 1-2 (2), 5-6 (3),                 |2   |3
2-3 (5), 4-5 (5)                           1    5

edge 1-6:  1 -(2)-> 2 -(5)-> 4 <-(5)- 6    heaviest 5
edge 2-5:  5 -(3)-> 6 -(5)-> 4 <-(5)- 2    heaviest 5
```

The arrow from 2 to 4 is not an edge of the graph. It says: the group with the root 2 went below 4 when an edge of weight 5 was added. Notice that the line of 6 nodes became a tree with only 2 levels below the top.

Two facts make the climb work:

- **The way up is short.** A node gets one level deeper only if its group is the smaller one, or equally large. Then its group at least doubles. Starting with 1 node, that can happen at most log₂ n times.
- **The weights on the way up never get smaller.** A root gets its arrow once. Its parent is a root at that time, so the parent gets its own arrow later, by an edge that is at least as heavy.

#### Algorithm

1. Every node is a root with size 1. Its link weight is "infinite", because it has no arrow yet.
2. Go through the edges in sorted order. If the roots differ: put the smaller group below the larger one, store the weight of the edge as the link weight of the lower root, and add it to the total.
3. For each edge of the input: as long as a and b differ, take the one with the smaller link weight, remember this weight if it is the largest so far, and move up.
4. Print total + w − largest.

#### Why it is correct

The formula was proved in Approach 2. Here I show that the climb returns h, the heaviest edge on the tree path.

Let W be the weight of the edge that connected a and b in Kruskal's algorithm. The tree path was complete with this edge and not before. The edges come in ascending order, so this is the heaviest one: W = h.

- **The climb never uses an arrow above W.** Look only at arrows with a weight of at most W. They connect a and b, so both have the same top in this smaller forest. If the two positions differ, at most one of them is this top. The other one has an arrow of weight at most W. I always take the smaller arrow, so it weighs at most W too, and it leads to a node below the same top or to the top itself.
- **The climb uses an arrow of weight W or more.** When it ends, its arrows connect a and b. Arrows below W connect only nodes that were connected before weight W was reached, and a and b were not.

So the largest arrow is exactly W. The climb ends, because each step goes up.

Equal weights do no harm. If both positions have arrows with the same weight, it doesn't matter which one moves. One of them may even climb past the point where the two ways meet. But all of that happens over arrows of weight at most W, so the maximum stays the same.

**The 30-second version to say to the interviewer:**

> "The answer is the cost of a minimum spanning tree, plus w, minus the heaviest edge on the tree path between the two ends. Adding the edge closes one cycle, and I throw out its heaviest edge. It can't be cheaper: from any tree with this edge, I can swap it for an edge of the path, and the result costs at least the minimum. For the heaviest edge I use the union-find from Kruskal's algorithm. With union by size it has at most log n levels, and each link stores the weight at which it was made. Climbing from both ends over the lighter link gives the weight at which they became connected, and that is the heaviest edge."

#### Dry run

Example 2. First the links, in sorted order. "Size" is the size of the group after the step.

| Edge | Roots | New arrow | Link weight | Size | Total |
|---|---|---|---|---|---|
| `3 4 1` | 3 and 4 | 3 → 4 | 1 | 2 | 1 |
| `1 2 2` | 1 and 2 | 1 → 2 | 2 | 2 | 3 |
| `5 6 3` | 5 and 6 | 5 → 6 | 3 | 2 | 6 |
| `2 3 5` | 2 and 4 | 2 → 4 | 5 | 4 | 11 |
| `4 5 5` | 4 and 6 | 6 → 4, because {5, 6} is smaller | 5 | 6 | 16 |
| `1 3 5`, `1 6 6`, `2 5 9` | 4 and 4 | none | | 6 | 16 |

Then the questions:

| Edge | Climb | Heaviest | Answer |
|---|---|---|---|
| `1 2 2` | 1 → 2 (2) | 2 | 16 |
| `2 3 5` | 3 → 4 (1), 2 → 4 (5) | 5 | 16 |
| `3 4 1` | 3 → 4 (1) | 1 | 16 |
| `4 5 5` | 5 → 6 (3), 6 → 4 (5) | 5 | 16 |
| `5 6 3` | 5 → 6 (3) | 3 | 16 |
| `1 6 6` | 1 → 2 (2), 2 → 4 (5), 6 → 4 (5) | 5 | 16 + 6 − 5 = 17 |
| `1 3 5` | 3 → 4 (1), 1 → 2 (2), 2 → 4 (5) | 5 | 16 + 5 − 5 = 16 |
| `2 5 9` | 5 → 6 (3), 6 → 4 (5), 2 → 4 (5) | 5 | 16 + 9 − 5 = 20 |

It prints `16 16 16 16 16 17 16 20`.

#### Java code

```java title="Approach 4: climb the union-find itself (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        int[] parent = new int[n + 1], size = new int[n + 1], link = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            parent[v] = v;
            size[v] = 1;
            link[v] = Integer.MAX_VALUE;               // a root has no link yet
        }
        long total = 0;
        for (int e : sortedByWeight(w)) {
            int ra = find(parent, a[e]), rb = find(parent, b[e]);
            if (ra == rb) continue;                    // it would close a cycle
            if (size[ra] > size[rb]) {
                int t = ra;
                ra = rb;
                rb = t;
            }
            parent[ra] = rb;                           // the smaller tree goes below the larger one
            size[rb] += size[ra];
            link[ra] = w[e];                           // the weight that made this link
            total += w[e];
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(total + w[e] - heaviest(a[e], b[e], parent, link)).append('\n');
        }
        System.out.print(out);
    }

    /** The heaviest edge on the tree path between two nodes: climb the lighter link until both meet. */
    static int heaviest(int a, int b, int[] parent, int[] link) {
        int max = 0;
        while (a != b) {
            if (link[a] > link[b]) {
                int t = a;
                a = b;
                b = t;
            }
            max = Math.max(max, link[a]);
            a = parent[a];
        }
        return max;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** The root of x. The path stays as it is, because the links carry weights. */
    static int find(int[] parent, int x) {
        while (parent[x] != x) x = parent[x];
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m + m log n)**, which is O(m log m). The sort costs O(m log m). In Kruskal's algorithm each edge calls `find` twice, and each `find` walks at most log₂ n arrows, 16 for n = 10^5. A question climbs from two ends, at most 32 steps. So all questions together need at most 6.4 million steps. I also built the deepest possible case: 65,536 nodes, always two equal groups merged. The deepest node had 16 arrows above it. A million questions about random pairs took 15 steps on average and never more than 28.

#### Space complexity

**O(n + m)**: the edges, the sort keys, and three arrays with n + 1 numbers. There is no recursion and no second copy of the tree.

## 5. Comparison table

n = nodes, m = edges, h = the longest path in the cheapest tree, up to n − 1. Nothing here depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build a tree for each edge | O(m · (n + m) · log n) | O(m · (n + m) · log n), at least 6 · 10^10 steps | O(n + m) |
| 2. Walk along the path | O(m log m + m · h) | O(m · n), if the tree is a line | O(n + m) |
| 3. Binary lifting | O(m log m + n log n) | O(m log m + n log n) | O(n log n + m) |
| 4. Climb the union-find | O(m log m) | O(m log m), a climb has at most 2 · log₂ n steps | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build a tree for each edge | Follows the statement | Repeats nearly the same tree m times | To test the others |
| 2. Walk along the path | Shows the formula with basic tools | Slow for long paths | If the tree is known to be flat |
| 3. Binary lifting | Works for any given tree, and also for sums along a path | Long code, two phases, 3.4 million table entries | If the tree is given, or something other than the maximum is needed |
| 4. Climb the union-find | Shortest code, little memory, no hanging up of the tree | Only gives the maximum, and only if you build the tree in sorted order | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the formula with its proof first. Then Approach 4. Mention Approach 3 as the standard tool, and say why you don't need it here.

**How I choose between 3 and 4.** Both are O(m log m), and the sort is part of both. Approach 3 needs neighbour lists, a search, two tables with 1.7 million entries each, and a question with two phases. Approach 4 adds one array to a union-find that I write anyway, and a loop with four lines. In an interview, less code means fewer mistakes. If the interviewer prefers binary lifting because it is more general, write that. It is a good solution too.

**Is it optimal?** In the worst case a correct program must read essentially all edges and print m numbers, so Ω(m) is a lower bound. The logarithm in the questions can be reduced further, if all questions are known in advance: Tarjan's offline method for path maxima needs O(m · α(n)) after the sort. The sort still costs O(m log m) with comparisons. So there is nothing to gain here.

**Where to stop:** at a climb of at most 32 steps per edge.

## 7. Interview script: code it and test it

### What I say while coding

> "`link` starts with `Integer.MAX_VALUE` for every node. A root has no arrow, so it must never be the one that moves. All weights are at most 10^9, so the start value is larger than any of them."

> "I compare the sizes and swap, so that `ra` is the smaller group. Then `ra` goes below `rb`, and `link[ra]` gets the weight."

> "`find` must not shorten paths here. I know that the usual version does it. But an arrow that skips a node would also skip its weight."

> "In the loop of `heaviest`, I first swap so that `a` has the lighter arrow. Then only `a` moves. The loop ends when both are the same node."

> "The total is a `long`. In `total + w[e] - heaviest(...)` the first number is a `long`, so the whole sum is computed as a `long`."

### Testing out loud

**Example 1 (normal case):** the links are 3 → 4 (1), 1 → 4 (2), 2 → 4 (2), and then 5 → 4 (3), because {5} is smaller. The total is 8. For `1 2 4`: 1 → 4 (2), 2 → 4 (2), so 8 + 4 − 2 = 10. For `3 5 4`: 3 → 4 (1), 5 → 4 (3), so 8 + 4 − 3 = 9. The others give 8. Correct.

**Example 2:** see the dry run. Correct.

**One edge only:** 2 → 1 with the weight 10^9. The answer is 10^9 + 10^9 − 10^9 = 10^9. Correct. The sum in between is 2 · 10^9, and it is a `long`.

**A tree:** the links are 2 → 3 (1), 4 → 3 (5), 1 → 3 (7), the total is 13. For `1 2 7`: 2 → 3 (1), 1 → 3 (7), so 13 + 7 − 7 = 13. The other two give 13 as well. Correct, there is only one tree.

**A triangle with equal weights:** 1 → 2 (4) and 3 → 2 (4), the total is 8. The edge `1 3` is not in the tree. 1 → 2 (4), 3 → 2 (4), so 8 + 4 − 4 = 8. Correct: it replaces another 4.

**One very expensive edge:** the total is 2. The edge `1 3`: heaviest 1, so 2 + 1,000,000,000 − 1 = 1,000,000,001. The output is `2 2 1000000001`. Correct.

**A total beyond `int`:** three edges with weight 10^9 are taken. All four answers are 3,000,000,000. Correct.

**A line with an edge between its ends:** the links are 4 → 5 (1), 3 → 5 (2), 2 → 5 (3), 1 → 5 (4). The total is 10. The edge `1 5 9`: 1 → 5 (4), so 10 + 9 − 4 = 15. The edge `3 5 2`: 3 → 5 (2), so 10. The output is `10 10 10 10 15 10`. Correct. Here the real path from 1 to 5 has four edges, and the climb has one step.

**The largest input:** a line with 100,000 nodes and 100,000 edges on top. Each node of the line joins the large group, so the union-find is nearly flat.

**Official tests:** CSES has 6 tests for this problem. One of them is stored with this site, and all programs on this page pass it. I also compared them with a list of all spanning trees for 600 small random graphs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Cost only, edges that are in the tree anyway, size of the total |
| First idea and its cost | 3 min | One run per edge, 6 · 10^10 steps |
| Formula and proof | 9 min | Total + w − heaviest; both directions |
| How to find the heaviest edge | 7 min | Walk, jumps, then the union-find |
| Code | 9 min | Links with weights, climb, `long` |
| Trace | 4 min | Example 1 or 2, one edge outside of the tree |
| Challenges and follow-ups | 9 min | Path shortening, other questions about paths |

**Where the time should go:** into the lower bound of the formula, and into the reason why the climb gives the heaviest edge. These are the two places where a listener may not follow you.

**If you get stuck:**

1. Draw the cheapest tree and add one edge. Say "cycle" out loud. The formula is then one step away.
2. If you can't find a fast way for the heaviest edge, write the walk of Approach 2 first. It is correct, and only one function has to be replaced later.
3. If you know binary lifting well and the union-find idea feels unsafe, use binary lifting. A correct standard tool is better than a clever half-solution.

## 9. Interviewer challenges

### About the formula

#### Could the best tree with this edge be completely different from your tree?

**What they are testing:** whether you proved the lower bound, or only built one good tree.

**How to reason:** start from any tree with the edge, and turn it into a tree without the edge.

**What I say:** "It may look different, but it can't be cheaper. Take any tree S with the edge and remove the edge. S falls into two parts. The path in my tree leads from one part to the other, so it has an edge f that connects them. With f, S becomes a spanning tree again, and that costs at least the minimum. So S costs at least the minimum plus w minus the weight of f. And f is at most the heaviest edge of the path."

**Nuance:** the proof uses only that my tree is minimal. It doesn't use that it is the only one. So it doesn't matter which edges Kruskal's algorithm prefers among equal weights.

#### Why don't you need an extra case for edges in the tree?

**What they are testing:** whether you check special cases with the formula before you write an `if`.

**How to reason:** ask what the path looks like for such an edge.

**What I say:** "For an edge in the tree, the path between its ends is the edge itself. The heaviest edge on it is w, so I add w and subtract w. In the union-find it's the same: its ends became connected at the weight w."

**Nuance:** the answer equals the total also for some edges outside of the tree: those that are as heavy as the heaviest edge on their path. These are exactly the edges that get a `YES` in [[cses-mst-edge-check|MST Edge Check]].

### About the climb

#### The arrows of the union-find aren't edges of the graph. Why may you read weights from them?

**What they are testing:** whether you can say what the structure really stores.

**How to reason:** separate the shape of the arrows from the times when they were made.

**What I say:** "The arrows don't show the path. They show when groups became one. For the heaviest edge, that's all I need: the tree path between a and b is complete when its heaviest edge is added, and in that moment a and b get the same root. The shape of the arrows is my choice, so I make them short."

**Nuance:** this is why the method can't give the sum of the path, or its length. For these you need the real tree, for example with binary lifting.

#### What happens if find shortens the paths, as it usually does?

**What they are testing:** whether you know why this line differs from the standard code.

**How to reason:** let one arrow jump over a node and ask what weight belongs to it.

**What I say:** "The arrow of x then leads to its grandparent, but `link[x]` still has the weight of the old arrow. The weight of the skipped arrow is lost, and the arrow now claims a connection at the wrong moment. I tried it with Example 2. It prints `13 16 16 18 14 17 19 20`, and four of the eight lines are wrong."

**Nuance:** you could store the maximum on the skipped arrows. But then the weights belong to pairs of nodes that depend on when `find` was called, and the climb over the lighter arrow has no proof any more. Union by size alone already gives log₂ n steps, so there is no reason to do it.

#### And without the size rule, but also without shortening?

**What they are testing:** whether you can separate correctness from speed.

**How to reason:** check which of the two facts about the climb used the size.

**What I say:** "The answers stay right. The proof only uses that the weights grow on the way up, and that's true in any order of linking. But the arrows can form a long chain, and then a climb takes up to n steps. The size rule is there for the speed only."

**Nuance:** union by rank works too. It gives the same bound of log₂ n levels.

## 10. Follow-up questions the interviewer might ask

**"Questions come in for any pair a, b and any weight w, also for edges that don't exist yet."**
Nothing changes. The proof doesn't use that the edge is in the graph. After O(m log m) preparation, each question takes O(log n). The structure needs O(n) space.

**"What does the second-best spanning tree cost?"**
Some other tree differs from the cheapest one in a single swap. So take the minimum of total + w − heaviest over all edges outside of the tree. If "second-best" means strictly more expensive, also keep the heaviest edge below w for each path. This needs the two largest different weights on the path, and binary lifting can carry both. O(m log m) time, O(n log n + m) space.

**"The tree must not contain a certain edge."**
For an edge outside of my tree, the answer is the total. For an edge of the tree, I need the cheapest edge that reconnects the two parts. Go through the outside edges from light to heavy. Each one is the replacement for all tree edges on its path that have none yet. With a second union-find that skips finished edges, all of this costs O(m log m) time and O(n + m) space. If no replacement exists, the edge is a bridge.

**"Two edges are fixed at the same time."**
Add the first one, take out the heaviest edge of its cycle. Then do the same with the second one, in the new tree. But now the first fixed edge must stay, so the heaviest edge is taken among the others. For a few fixed edges, walk through the tree: O(n) per fixed edge. To ask only whether a fixed set costs nothing extra, see [[cses-mst-edge-set-check|MST Edge Set Check]].

**"On which day did two cities become connected, if roads are built day by day?"**
Use the same structure with the day instead of the weight. The links are made in the order of the days. O(log n) per question. This is [[cses-new-roads-queries|New Roads Queries]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking out the heaviest edge of the whole tree.** It must be on the path between the two ends, otherwise the tree falls apart. In Example 1 the first line becomes 9 instead of 10: the edge `4 5` with weight 3 is not on the cycle.
- **Proving only that the swap works.** This shows that the answer is at most this large. You also need the other half: no tree with the edge is cheaper.
- **Expecting a flat tree.** Random graphs often give short paths, and the walk of Approach 2 looks fast. A line with 10^5 nodes is a legal input.
- **Believing that the arrows are the tree.** In Example 2 there is an arrow from 6 to 4, but the graph has no such edge.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Shortening paths in `find`
> With `parent[x] = parent[parent[x]]` inside `find`, Example 2 prints `13 16 16 18 14 17 19 20` instead of `16 16 16 16 16 17 16 20`. The arrows and their weights no longer belong together.

> [!MISTAKE] An `int` for the total
> The ring of 4 nodes with weights 10^9 then prints `-1294967296` four times instead of `3000000000`.

- **Forgetting the last step in binary lifting.** After the second phase, both nodes are still one step below the meeting point. Without this step, `1 2 1`, `1 3 1`, `2 3 1000000000` gives 1,000,000,002 for the last edge instead of 1,000,000,001. Both examples of this page still come out right, because they never reach the second phase.
- **Starting `link` with 0.** The root then has the lightest arrow, and it points to itself. The climb never ends.
- **Recursion over the tree.** To hang up a line with 10^5 nodes, a recursive search is 10^5 calls deep. That can end in a `StackOverflowError`. Use a queue.
- **`Scanner` and one `println` per line.** There are up to 600,000 numbers to read and 200,000 to print.

## 12. Pattern recognition

**The pattern:** force something into an optimal solution, and pay for the smallest repair. For spanning trees the repair is one swap, and its price is found on one tree path.

**Signals in the problem statement:**

- "The minimum cost if this edge must be included", for every edge.
- The answers are close to each other, and only one element changes.
- "The heaviest edge on a path", or "from which threshold on are a and b connected?"
- The path can be long, and there are many questions.

**Related problems in this list:**

- [[cses-road-reparation|Road Reparation]]: the cost of the cheapest tree. The base of this page.
- [[cses-mst-edge-check|MST Edge Check]]: asks only whether the extra cost is 0.
- [[cses-mst-edge-set-check|MST Edge Set Check]]: whole sets of edges at once.
- [[nc-find-critical-pseudo-edges-mst|Find Critical and Pseudo-Critical Edges]]: force or forbid each edge in a small graph.
- [[cses-new-roads-queries|New Roads Queries]]: the same climb, with days instead of weights.
- [[cses-company-queries-ii|Company Queries II]]: binary lifting on a given tree.

**Takeaway:** union-find with union by size remembers when things became connected, if you let it keep its links and write down the time.

## 13. 60-second revision card

**Key insight:** the answer is total + w − (heaviest edge on the tree path between a and b). This heaviest edge is the weight at which a and b became connected in Kruskal's algorithm.

**Invariant:** on the way up in the union-find, the link weights never get smaller, and there are at most log₂ n links.

**Complexity:** O(m log m) time, O(n + m) space.

**Code skeleton:**

```java title="MST Edge Cost"
import java.io.*;
import java.util.*;

public class Main {
    static int[] parent;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        int[] a = new int[m], b = new int[m], w = new int[m];
        long[] keys = new long[m];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            w[i] = next(in);
            keys[i] = (long) w[i] << 18 | i;           // sorts by weight, remembers the edge
        }
        Arrays.sort(keys);
        parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        int[] size = new int[n + 1], link = new int[n + 1];
        Arrays.fill(size, 1);
        Arrays.fill(link, Integer.MAX_VALUE);
        long total = 0;
        for (long key : keys) {
            int e = (int) (key & (1 << 18) - 1), x = find(a[e]), y = find(b[e]);
            if (x == y) continue;
            if (size[x] > size[y]) { int t = x; x = y; y = t; }
            parent[x] = y;                             // small below large
            size[y] += size[x];
            link[x] = w[e];
            total += w[e];
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            int x = a[e], y = b[e], max = 0;
            while (x != y) {
                if (link[x] > link[y]) { int t = x; x = y; y = t; }
                max = Math.max(max, link[x]);          // climb the lighter link
                x = parent[x];
            }
            out.append(total + w[e] - max).append('\n');
        }
        System.out.print(out);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x];          // no path compression
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- No path shortening in `find`.
- `long` for the total.
- A root has an infinite link weight, not 0.
- Always climb over the lighter link.
- The real tree can be a line, so don't walk along it.

**What to say in one breath:** "The edge closes a cycle with the minimum spanning tree, and I throw out the heaviest edge of the path between its ends. No tree with the edge can be cheaper, because I can always swap back. I find the heaviest edge by climbing the union-find of Kruskal's algorithm. With union by size it has at most log n levels, and each link knows its weight."
