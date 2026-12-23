---
problemId: nc-find-critical-pseudo-edges-mst
title: Find Critical/Pseudo Edges MST
source: neetcode
sourceUrl: https://leetcode.com/problems/find-critical-and-pseudo-critical-edges-in-minimum-spanning-tree/
difficulty: hard
patterns: [advanced-graphs, minimum-spanning-tree, union-find, greedy, dfs]
relatedLessons: [a8-mst-kruskal, a8-union-find, a8-bridges]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a connected graph with n vertices, numbered from 0. `edges[i] = [a, b, weight]` is a two-way connection between a and b. A **spanning tree** is a choice of edges that connects all vertices without forming a ring. A **minimum spanning tree**, short MST, is a spanning tree with the smallest possible total weight. A graph can have several of them.

Sort the edges into three kinds:

- **Critical:** the edge is in every MST. Without it, the best total gets worse.
- **Pseudo-critical:** the edge is in at least one MST, but not in all of them.
- All other edges are in no MST.

Return two lists of edge numbers: first the critical ones, then the pseudo-critical ones. The order inside each list doesn't matter. Edges of the third kind are not returned.

**Example 1**

- Input: `n = 5`, `edges = [[0, 1, 1], [1, 2, 1], [2, 3, 2], [0, 3, 2], [0, 4, 3], [3, 4, 3], [1, 4, 6]]`
- Output: `[[0, 1], [2, 3, 4, 5]]`
- Why: the best total is 7, and four trees reach it. All of them contain the edges 0 and 1. Vertex 3 is connected by edge 2 or by edge 3, and vertex 4 by edge 4 or by edge 5. Edge 6 is too heavy for any of them.

**Example 2**

- Input: `n = 4`, `edges = [[0, 1, 1], [1, 2, 1], [2, 3, 1], [0, 3, 1]]`
- Output: `[[], [0, 1, 2, 3]]`
- Why: the edges form a ring with equal weights. Any three of them are an MST, so each edge can be left out.

**Example 3** (an extra example)

- Input: `n = 4`, `edges = [[0, 1, 2], [1, 2, 2], [0, 2, 2], [2, 3, 2]]`
- Output: `[[3], [0, 1, 2]]`
- Why: all weights are equal again. But edge 3 is the only connection to vertex 3, so every tree needs it. From the triangle, any two edges will do.

**What the problem statement guarantees**

- 2 ≤ n ≤ 100.
- There are between 1 and 200 edges, and at most n(n − 1)/2.
- Every weight is between 1 and 1,000.
- The graph is connected. There is at most one edge between two vertices, and no edge from a vertex to itself.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need to know one method for finding a minimum spanning tree. The question is what one tree can tell you about all the others.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 1 and find all four best trees by hand.
3. For edges 0, 2 and 6, write down what happens to the best total if the edge is forbidden, and if it is compulsory.
4. Look at the limits before you start to optimise. How much work can you afford per edge?
5. Write the code and test it with Example 3.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Turn the two definitions into experiments. What can you do to a graph to find out whether you need an edge? And what can you do to find out whether an edge could be useful?

> [!HINT] Hint 2: the kind of tool you need
> Kruskal's algorithm with union-find computes the best total in one pass over the sorted edges. With 200 edges, you can afford to run it many times, each time with a small change.

> [!HINT] Hint 3: almost the whole plan
> Compute the best total once. For each edge, run Kruskal without it. If the total is larger or the graph falls apart, the edge is critical. Otherwise run Kruskal again, but take this edge first. If the total is still the best one, the edge is pseudo-critical.

**Check yourself before revealing the walkthrough**

- [ ] My code gives the right lists for all three examples
- [ ] A graph with a single edge gives `[[0], []]`
- [ ] I return the original numbers of the edges, although I sort them
- [ ] I know what my code does if the graph falls apart without an edge
- [ ] I can explain why edges of the same weight can be of different kinds

## 3. Interview script: understand the problem (≈5 min)

**Me:** Let me say the two terms in my own words. A critical edge is in every minimum spanning tree. A pseudo-critical edge is in some, but not in all. And edges that are in none are not reported?

**Interviewer:** Correct.

**Me:** The statement defines "critical" by deletion: the MST weight increases without the edge. What if the graph is no longer connected after the deletion? Then there's no MST at all.

**Interviewer:** Then the edge is critical. You can't do without it.

**Me:** Good, so I treat "no tree" as an infinite weight. Both definitions agree then: every tree needs this edge. If all weights were different, how many MSTs would there be?

**Interviewer:** You tell me.

**Me:** Exactly one. Then its edges are all critical, and the second list is empty. So the whole difficulty comes from equal weights. Let me draw the example with the edge numbers.

```mermaid title="Example 1: e2 (2) means edge number 2 with weight 2"
flowchart LR
    V0(("0")) ---|"e0 (1)"| V1(("1"))
    V1 ---|"e1 (1)"| V2(("2"))
    V2 ---|"e2 (2)"| V3(("3"))
    V0 ---|"e3 (2)"| V3
    V0 ---|"e4 (3)"| V4(("4"))
    V3 ---|"e5 (3)"| V4
    V1 ---|"e6 (6)"| V4
```

**Me:** The edges 0 and 1 have the same weight, and both are needed. The edges 2 and 3 have the same weight, and one of them is enough. So "there's another edge with this weight" doesn't decide it.

**Interviewer:** What does decide it?

**Me:** Whether another edge can do the same job. Edges 2 and 3 both connect vertex 3 to the group 0, 1, 2. Edges 0 and 1 do different jobs. I'll make that precise.

**Me:** One last question. Can I return the numbers in any order?

**Interviewer:** Inside each list, yes. But the critical list comes first.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 100, at most 200 edges | One pass over all edges is 200 steps. Several passes per edge are still fewer than 100,000 steps. This decides which solution I give. |
| 1 ≤ weight ≤ 1,000 | A tree weighs at most 99 · 1,000 = 99,000. An `int` is enough. |
| The graph is connected | At least one MST exists. But it can fall apart when I remove an edge. |
| No repeated pairs, no edge from a vertex to itself | The input has no parallel edges. My last approach creates some while it works. |
| The answer consists of edge numbers | I must keep the numbers when I sort. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| An edge without which the graph falls apart is critical | "Not connected" counts as an infinite weight. |
| The order inside each list is free | I add the numbers in the order in which I find them. |
| Edges in no MST are not reported | There are three kinds, and I need two tests per edge. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal weights are common | The statement allows them, and without them the second list is always empty. |
| I don't change the input array | I sort a list of edge numbers instead of the edges. |

### Edge cases I will keep in mind

- One edge: `n = 2`, `[[0, 1, 1000]]` gives `[[0], []]`.
- All weights different: `n = 3`, `[[0, 1, 1], [1, 2, 2], [0, 2, 3]]` gives `[[0, 1], []]`.
- The graph is a tree: `n = 4`, `[[0, 1, 5], [1, 2, 9], [2, 3, 1]]` gives `[[0, 1, 2], []]`.
- Two equal edges close a ring with a lighter one: `n = 3`, `[[0, 1, 1], [1, 2, 5], [0, 2, 5]]` gives `[[0], [1, 2]]`.
- The heaviest edge is the only way to a vertex: `n = 4`, `[[0, 1, 1], [1, 2, 1], [0, 2, 1], [2, 3, 1000]]` gives `[[3], [0, 1, 2]]`.
- Equal weights with different kinds: Example 3.
- 100 vertices and 200 edges, with all weights equal and with many different weights.

## 4. Think out loud: from first idea to best solution

> "The definitions talk about all minimum spanning trees. So the direct way is to list them all. That explodes. Then I notice that I don't need the trees. I only need to know what happens to the best total when I forbid an edge or insist on it. That's two runs of a fast algorithm per edge. And finally, I look at what the algorithm does with a group of equal weights, and read all answers from a single run."

### Approach 1: List all minimum spanning trees (too slow)

#### What I say out loud

> "I try every selection of n − 1 edges. If it's a spanning tree, I compute its weight. I keep the best weight, the number of trees that reach it, and for each edge the number of these trees that contain it. If an edge is in all of them, it's critical. If it's in some, it's pseudo-critical."

#### Intuition

A spanning tree has exactly n − 1 edges. Each edge that closes no ring joins two separate groups of vertices, and I need to go from n groups to one. Turned around: n − 1 edges without a ring always connect everything. So for each selection I only have to check for rings.

In Example 1, these are the best trees. The decisions are independent:

```mermaid title="Example 1: every path from top to bottom is one minimum spanning tree"
flowchart TD
    R["e0 and e1: in every tree"] --> A["e2 for vertex 3"]
    R --> B["e3 for vertex 3"]
    A --> A4["e4 for vertex 4"]
    A --> A5["e5 for vertex 4"]
    B --> B4["e4 for vertex 4"]
    B --> B5["e5 for vertex 4"]
```

Notice that e0 and e1 are above all branches. That's what "critical" means. The others appear only on some paths. Edge 6 appears nowhere.

#### Algorithm

1. Create all bit patterns with n − 1 ones out of m bits. Bit i says whether edge i is chosen.
2. For each pattern, join the ends of its edges. If an edge closes a ring, drop the pattern. Otherwise its weight is known.
3. If the weight is a new record, forget all counts. If it equals the record, count the tree and its edges.
4. Edge i is critical if its count equals the number of trees, and pseudo-critical if the count is between 0 and that number.

#### Why it is correct

It follows the definitions word by word. Every spanning tree is one of the patterns, so at the end the counts are exactly about all minimum spanning trees.

#### Dry run

Example 1. There are 35 ways to choose 4 of the 7 edges. In 11 of them there is a ring, and 24 are spanning trees. Here are some of them, in the order of the program:

| Edges | Weight | Record | Trees with the record |
|---|---|---|---|
| 0, 1, 2, 3 | a ring | none | 0 |
| 0, 1, 2, 4 | 1 + 1 + 2 + 3 = 7 | 7 | 1 |
| 0, 1, 3, 4 | 7 | 7 | 2 |
| 0, 2, 3, 4 | 8 | 7 | 2 |
| 0, 1, 2, 5 | 7 | 7 | 3 |
| 0, 1, 3, 5 | 7 | 7 | 4 |
| … the other 29 … | a ring, or 8 and more | 7 | 4 |

The counts at the end:

| Edge | 0 | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|---|
| In how many of the 4 trees? | 4 | 4 | 2 | 2 | 2 | 2 | 0 |

So the answer is `[[0, 1], [2, 3, 4, 5]]`.

#### Java code

```java title="Approach 1: list all minimum spanning trees (only for small graphs)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> findCriticalAndPseudoCriticalEdges(int n, int[][] edges) {
        int m = edges.length;
        int best = Integer.MAX_VALUE, trees = 0;
        int[] uses = new int[m];                            // in how many of the best trees is edge i?
        for (int chosen : allSelections(m, n - 1)) {
            int weight = treeWeight(n, edges, chosen);
            if (weight > best) continue;                    // too heavy, or not connected
            if (weight < best) {                            // a new record: forget the old trees
                best = weight;
                trees = 0;
                uses = new int[m];
            }
            trees++;
            for (int i = 0; i < m; i++) uses[i] += chosen >> i & 1;
        }
        List<Integer> critical = new ArrayList<>(), pseudo = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            if (uses[i] == trees) critical.add(i);
            else if (uses[i] > 0) pseudo.add(i);
        }
        return List.of(critical, pseudo);
    }

    /** All selections of k out of m edges, as bit patterns. Works for at most 30 edges. */
    private static List<Integer> allSelections(int m, int k) {
        List<Integer> result = new ArrayList<>();
        for (int bits = 0; bits < 1 << m; bits++) {
            if (Integer.bitCount(bits) == k) result.add(bits);
        }
        return result;
    }

    /** The weight of the chosen n - 1 edges, or MAX_VALUE if they contain a ring. */
    private static int treeWeight(int n, int[][] edges, int chosen) {
        int[] parent = new int[n];
        for (int v = 0; v < n; v++) parent[v] = v;
        int weight = 0;
        for (int i = 0; i < edges.length; i++) {
            if ((chosen >> i & 1) == 0) continue;
            int a = edges[i][0], b = edges[i][1];
            while (parent[a] != a) a = parent[a];
            while (parent[b] != b) b = parent[b];
            if (a == b) return Integer.MAX_VALUE;
            parent[a] = b;
            weight += edges[i][2];
        }
        return weight;
    }
}
```

#### Time complexity

**O(2^m + C(m, n − 1) · (m + n²))**, where n is the number of vertices, m the number of edges, and C(m, n − 1) the number of selections. The loop looks at 2^m patterns. For each selection with n − 1 edges, there is a look at m bits and up to n − 1 walks to a root, each with up to n steps.

With n = 100 and m = 200, there are about 9 · 10^58 selections. This works up to about 20 edges.

#### Space complexity

**O(C(m, n − 1))** for the list of patterns, and O(n + m) for the rest.

#### The bridge to the next approach

> "I look at all trees, although I have a question about one edge. Is it in every best tree? If not, there is a best tree without it, and I would find one of the same weight in the graph without this edge. So I delete the edge and compute the best total again. I don't have to list anything. And for 'is it in some best tree?' I do the opposite: I insist on the edge and look at the best total."

### Approach 2: Run Kruskal without each edge, and with it (recommended)

#### What I say out loud

> "First I compute the weight of an MST. Then I do two experiments per edge. I forbid it: if the best total gets larger, or if there's no tree any more, the edge is critical. If not, I force it: I take it first and complete the tree as cheaply as possible. If the total is still the best one, the edge is in some best tree, so it's pseudo-critical. Each experiment is one run of Kruskal."

#### Intuition

**Kruskal's algorithm** goes through the edges from light to heavy. It takes an edge if its ends are in different groups, and skips it otherwise. **Union-find** knows the groups. [[cses-road-reparation|Road Reparation]] derives and proves this method, and [[a8-union-find|Union-Find]] is the lesson about the structure.

The two experiments place each edge in one of three boxes:

| Best total without the edge | Best total with the edge forced | Kind |
|---|---|---|
| larger, or no tree | (not needed) | critical |
| the same | the same | pseudo-critical |
| the same | larger | in no MST |

Look at three edges of Example 1, where the best total is 7:

```text
edge 0 (weight 1)   without: 8                       critical
edge 2 (weight 2)   without: 7      with: 7          pseudo-critical
edge 6 (weight 6)   without: 7      with: 10         in no MST
```

Notice that edges 2 and 6 look the same in the first experiment. Nobody misses them. Only the second one tells them apart.

The order of the tests matters as well. A critical edge would also pass the second test, because it is in a best tree. So I ask the second question only when the first one said no.

#### Algorithm

1. Sort the edge numbers by weight.
2. `best` = Kruskal with all edges.
3. For each edge i:
   - if Kruskal without i gives more than `best`, i is critical;
   - otherwise, if Kruskal with i as its first edge gives exactly `best`, i is pseudo-critical.
4. Kruskal returns a very large number if it doesn't reach n − 1 edges.

#### Why it is correct

**The test without the edge.** The spanning trees that avoid edge i are exactly the spanning trees of the graph without i. Kruskal finds the lightest one of them. If it weighs more than `best`, or if none exists, no MST avoids i, so i is in all of them. If it weighs `best`, there is an MST without i.

**The test with the edge.** I claim that Kruskal, started with edge i, returns the lightest spanning tree that contains i. Then the rest is easy: if this weight is `best`, there's an MST with i, and otherwise there is none.

For the claim I use the usual swap argument, with a look at the forced edge. A **cut** divides the vertices into two sides, and an edge **crosses** it if it has one end on each side.

1. Suppose T is a lightest tree among those that contain i, and T contains everything that I have taken so far. At the start that's only i itself.
2. Now I take the next edge e = a–b. Let A be the group of a, that is all vertices connected to a by my edges. No edge that I have taken crosses the cut between A and the rest. All lighter edges have been handled already, and none of them crosses the cut either, because it would have been taken and would have made A larger. So e is a lightest edge across this cut.
3. If e is not in T, add it. This closes a ring, and the ring must cross the cut a second time, over some edge f. The edge f is at least as heavy as e. Swap: put e in, take f out. The result is a spanning tree again, and it's not heavier.
4. **The forced edge survives.** Edge i is one of my taken edges, so it doesn't cross the cut. But f does. So f is never i. The new tree still contains i, and still contains all my other edges.

At the end, my tree is complete, so it is a lightest one that contains i.

**Equal weights:** in step 3, f may have the same weight as e. Then the swap leads from one lightest tree to another one. Nothing in the argument needs different weights. And the kinds of the edges don't depend on which tree Kruskal happens to build, because I only compare totals.

**The 30-second version to say to the interviewer:**

> "I translate both definitions into totals. An edge is in every best tree if the best total gets worse without it. It's in some best tree if I can insist on it and still reach the best total. Kruskal gives me the best total in both cases. With the forced edge it's still right: the swaps in the proof only remove edges that lead out of a group, and the forced edge is always inside one."

#### Dry run

Example 1. The edges are already sorted by weight. The first run takes 0, 1, 2, 4, so `best` = 7.

| Edge i | Without i: edges taken | Total | With i first: edges taken | Total | Kind |
|---|---|---|---|---|---|
| 0 | 1, 2, 3, 4 | 8 | not run | | critical |
| 1 | 0, 2, 3, 4 | 8 | not run | | critical |
| 2 | 0, 1, 3, 4 | 7 | 2, 0, 1, 4 | 7 | pseudo-critical |
| 3 | 0, 1, 2, 4 | 7 | 3, 0, 1, 4 | 7 | pseudo-critical |
| 4 | 0, 1, 2, 5 | 7 | 4, 0, 1, 2 | 7 | pseudo-critical |
| 5 | 0, 1, 2, 4 | 7 | 5, 0, 1, 2 | 7 | pseudo-critical |
| 6 | 0, 1, 2, 4 | 7 | 6, 0, 1, 2 | 10 | in no MST |

That's 1 + 7 + 5 = 13 runs. Look at edge 3: it wasn't in the first tree, and it is still pseudo-critical. One tree alone doesn't show that.

#### Java code

```java title="Approach 2: run Kruskal without each edge, and with it (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int NOT_CONNECTED = Integer.MAX_VALUE;

    public List<List<Integer>> findCriticalAndPseudoCriticalEdges(int n, int[][] edges) {
        List<Integer> order = new ArrayList<>();            // edge numbers, lightest edge first
        for (int i = 0; i < edges.length; i++) order.add(i);
        order.sort((i, j) -> Integer.compare(edges[i][2], edges[j][2]));

        int best = kruskal(n, edges, order, -1, -1);
        List<Integer> critical = new ArrayList<>(), pseudo = new ArrayList<>();
        for (int i = 0; i < edges.length; i++) {
            if (kruskal(n, edges, order, i, -1) > best) critical.add(i);        // we can't do without it
            else if (kruskal(n, edges, order, -1, i) == best) pseudo.add(i);    // it can be part of a best tree
        }
        return List.of(critical, pseudo);
    }

    /** Weight of the best spanning tree that avoids edge "banned" and contains edge "forced" (-1: none). */
    private static int kruskal(int n, int[][] edges, List<Integer> order, int banned, int forced) {
        int[] parent = new int[n], size = new int[n];
        for (int v = 0; v < n; v++) {
            parent[v] = v;
            size[v] = 1;
        }
        int weight = 0, taken = 0;
        if (forced >= 0) {
            union(parent, size, edges[forced][0], edges[forced][1]);
            weight += edges[forced][2];
            taken++;
        }
        for (int i : order) {
            if (i == banned || !union(parent, size, edges[i][0], edges[i][1])) continue;
            weight += edges[i][2];
            taken++;
        }
        return taken == n - 1 ? weight : NOT_CONNECTED;
    }

    /** Joins the groups of a and b. Returns false if they were one group before. */
    private static boolean union(int[] parent, int[] size, int a, int b) {
        int x = find(parent, a), y = find(parent, b);
        if (x == y) return false;
        if (size[x] < size[y]) {
            int t = x;
            x = y;
            y = t;
        }
        parent[y] = x;
        size[x] += size[y];
        return true;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }
}
```

#### Time complexity

**O(m² · α(n))** after sorting once in O(m log m). Here α is the inverse Ackermann function, at most 4 in practice. There are at most 1 + 2m runs: one for `best`, and one or two per edge. Each run sets up two arrays with n entries and looks at m edges. A connected graph has m ≥ n − 1, so O(m · (n + m)) is O(m²).

For m = 200 that is at most 401 · 200 = 80,200 looks at an edge, each with two short walks to a root. By the rough guide of 10^8 simple steps per second, it's a few milliseconds. For a random graph with 100 vertices and 200 edges, all of weight 1, I counted 392 runs and 78,400 looks.

#### Space complexity

**O(n + m)**: the sorted order, and the arrays of one run. The answer has at most m numbers.

#### The bridge to the next approach

> "For these limits I'm done. But the runs repeat each other. Without edge 5 or without edge 6, the first steps are the same. Two runs for neighbouring edges differ only around the edge itself. So what does Kruskal know at the moment when it reaches edge i? The groups that all lighter edges have built. If both ends are in one group, edge i is useless. If not, only other edges with the same weight can compete with it. So I should look at all edges of one weight together."

### Approach 3: One pass, equal weights together, bridges between the groups

#### What I say out loud

> "I go through the weights from light to heavy. For one weight, I take the groups that the lighter edges have built, and treat each group as one node. I draw all edges of this weight between these nodes. An edge inside a group is in no MST. Among the others, an edge is critical if it is the only connection between its two sides, a bridge. If it lies on a ring, it can be replaced, so it's pseudo-critical. Then I merge the groups and go on to the next weight."

#### Intuition

This is what happens in Example 1:

```text
weight 1    nodes: 0  1  2  3  4
            0 --e0-- 1 --e1-- 2        no ring: e0 and e1 are critical

weight 2    nodes: {0,1,2}  3  4
            {0,1,2} ==e2, e3== 3       a ring of two: both pseudo-critical

weight 3    nodes: {0,1,2,3}  4
            {0,1,2,3} ==e4, e5== 4     a ring of two: both pseudo-critical

weight 6    nodes: {0,1,2,3,4}
            e6 has both ends in the same node: in no MST
```

Notice the second step. In the original graph, edge 2 joins 2 and 3, and edge 3 joins 0 and 3. They have only one end in common. But 0 and 2 are in one node now, so both edges lead from the same node to the same node. They do the same job. This is what I called "another edge can do the same job" at the beginning.

An edge whose removal cuts a connected part in two is called a **bridge**. An edge is a bridge exactly when it lies on no ring. One depth-first search finds all bridges; the lesson [[a8-bridges|Bridges]] explains it in full. In short:

- The search numbers the nodes in the order of its visits: `visit[v]`.
- `low[v]` is the smallest visit number that v or a node below it can touch, without the edge over which the search came to v.
- For an edge from v down to w: if `low[w] > visit[v]`, nothing below w leads back to v or higher. So the edge is a bridge.

Here is Example 3, where all four edges have the same weight:

```text
search order 0, 1, 2, 3

  0 (visit 1, low 1)
  |  e0          low[1] = 1, not above visit[0] = 1:  on a ring
  1 (visit 2, low 1)
  |  e1          low[2] = 1, not above visit[1] = 2:  on a ring
  2 (visit 3, low 1)   --- e2 leads back to 0 (visit 1)
  |  e3          low[3] = 4, above visit[2] = 3:      a bridge
  3 (visit 4, low 4)
```

Notice that e2 never led to a new node. It closed the ring and gave node 2 the value low = 1, which then travelled up to node 1.

#### Algorithm

1. Sort the edge numbers by weight. Every vertex is its own group.
2. For each block of edges with the same weight:
   - find the roots x and y of each edge. If they're equal, the edge is in no MST;
   - otherwise add the edge between the nodes x and y to a small map;
   - search the map for bridges. Bridges are critical, the other edges of the map are pseudo-critical;
   - merge the groups along all edges of the block, and clear the map.
3. Return both lists.

The merging must wait until the whole block is judged. Otherwise the first of two equal edges would make the second one look useless.

#### Why it is correct

Let e = a–b be an edge with weight w. There are three cases.

**Case 1: the ends are connected by lighter edges.** Then no MST contains e. Suppose T did. Take e out of T. The tree falls into two sides, and that is a cut. The lighter way from a to b must cross this cut over some edge f, and f is lighter than e. Putting f in gives a spanning tree with a smaller total. So T was not minimal.

**Case 2: not case 1, and e is on a ring of the map.** The order of equal weights is free in Kruskal: every order leads to an MST.

- Let Kruskal look at e first among the edges of weight w. Its ends are still in different groups, so e is taken. There's an MST with e.
- Let Kruskal look at e last among them. The rest of the ring has already connected its ends. So e is skipped. There's an MST without e.

Together: e is pseudo-critical.

**Case 3: e is a bridge of the map.** Let A be all vertices that a can reach over edges of weight at most w, without using e. The vertex b is not in A, otherwise e would be on a ring of the map. So every other edge that crosses the cut between A and the rest is heavier than w: a lighter or equal one would have made A larger. Now suppose an MST doesn't contain e. Add e. The ring that appears crosses the cut a second time, over a heavier edge f. Take f out, and the total gets smaller. That's impossible for an MST. So every MST contains e: it's critical.

**Invariant:** before a block with weight w, two vertices are in the same group exactly when lighter edges connect them.

#### Dry run

Example 1. The table shows the roots of the two ends, and the visit and low numbers of the nodes in the small map. The visit numbers go on from block to block.

| Weight | Edges between nodes | visit / low | Bridges | Critical | Pseudo-critical |
|---|---|---|---|---|---|
| 1 | e0: 0–1, e1: 1–2 | 0: 1/1, 1: 2/2, 2: 3/3 | e0, e1 | 0, 1 | |
| 2 | e2: 0–3, e3: 0–3 | 0: 4/4, 3: 5/4 | none | 0, 1 | 2, 3 |
| 3 | e4: 0–4, e5: 0–4 | 0: 6/6, 4: 7/6 | none | 0, 1 | 2, 3, 4, 5 |
| 6 | e6: 0 and 0, not added | | | 0, 1 | 2, 3, 4, 5 |

In the block of weight 2, the search goes from node 0 to node 3 over e2. At node 3 it sees e3. This is another edge to node 0, so `low[3]` becomes `visit[0]` = 4. That's not above 4, so e2 is no bridge.

#### Java code

```java title="Approach 3: one pass, equal weights together, bridges between the groups"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> findCriticalAndPseudoCriticalEdges(int n, int[][] edges) {
        List<Integer> order = new ArrayList<>();            // edge numbers, lightest edge first
        for (int i = 0; i < edges.length; i++) order.add(i);
        order.sort((i, j) -> Integer.compare(edges[i][2], edges[j][2]));

        int[] parent = new int[n], size = new int[n];
        for (int v = 0; v < n; v++) {
            parent[v] = v;
            size[v] = 1;
        }
        List<Integer> critical = new ArrayList<>(), pseudo = new ArrayList<>();
        Bridges map = new Bridges(n, edges.length);
        for (int from = 0, to; from < order.size(); from = to) {
            int weight = edges[order.get(from)][2];
            to = from;                                      // the group is order[from .. to - 1]
            while (to < order.size() && edges[order.get(to)][2] == weight) to++;
            List<Integer> group = new ArrayList<>();
            for (int i : order.subList(from, to)) {
                int x = find(parent, edges[i][0]), y = find(parent, edges[i][1]);
                if (x == y) continue;                       // lighter edges connect its ends: useless
                map.addEdge(i, x, y);
                group.add(i);
            }
            map.search(group);
            for (int i : group) (map.isBridge[i] ? critical : pseudo).add(i);
            for (int i : group) union(parent, size, edges[i][0], edges[i][1]);
            map.clear(group);
        }
        return List.of(critical, pseudo);
    }

    private static void union(int[] parent, int[] size, int a, int b) {
        int x = find(parent, a), y = find(parent, b);
        if (x == y) return;
        if (size[x] < size[y]) {
            int t = x;
            x = y;
            y = t;
        }
        parent[y] = x;
        size[x] += size[y];
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    /** The small map of one weight: its nodes are the roots of the current groups. */
    private static class Bridges {
        final boolean[] isBridge;
        private final List<List<Integer>> adj = new ArrayList<>();  // edge numbers per node
        private final int[] endX, endY;
        private final int[] visit, low;                     // visit[v] == 0: not visited yet
        private int clock = 0;

        Bridges(int n, int m) {
            isBridge = new boolean[m];
            endX = new int[m];
            endY = new int[m];
            visit = new int[n];
            low = new int[n];
            for (int v = 0; v < n; v++) adj.add(new ArrayList<>());
        }

        void addEdge(int i, int x, int y) {
            endX[i] = x;
            endY[i] = y;
            adj.get(x).add(i);
            adj.get(y).add(i);
        }

        void search(List<Integer> group) {
            for (int i : group) if (visit[endX[i]] == 0) dfs(endX[i], -1);
        }

        /** low[v]: the smallest visit number that v and the nodes below it can touch. */
        private void dfs(int v, int cameBy) {
            visit[v] = low[v] = ++clock;
            for (int i : adj.get(v)) {
                if (i == cameBy) continue;                  // compare the edge, not the node
                int w = endX[i] == v ? endY[i] : endX[i];
                if (visit[w] == 0) {
                    dfs(w, i);
                    low[v] = Math.min(low[v], low[w]);
                    isBridge[i] = low[w] > visit[v];        // no other way back from w
                } else {
                    low[v] = Math.min(low[v], visit[w]);
                }
            }
        }

        /** Resets only the nodes that this group touched. */
        void clear(List<Integer> group) {
            for (int i : group) {
                for (int v : new int[] {endX[i], endY[i]}) {
                    visit[v] = 0;
                    adj.get(v).clear();
                }
            }
        }
    }
}
```

#### Time complexity

**O(m log m + n)**. Sorting is the largest part. Every edge belongs to one block. It is added to one small map, seen twice by one search, and used for one merge. A map only visits nodes that have an edge in this block, so there are at most two visits per edge. Union-find adds O(m · α(n)).

On random graphs with 100 vertices and 200 edges, the searches visited 100 nodes when all weights were equal, and 196 nodes with weights up to 1,000. Approach 2 needed 60,400 to 78,400 looks at edges for the same graphs.

#### Space complexity

**O(n + m)** for the order, the groups and the small map. The recursion is at most as deep as the number of nodes in a map, so at most 100 calls here.

## 5. Comparison table

n = number of vertices (at most 100), m = number of edges (at most 200), C(m, n − 1) = number of ways to choose n − 1 edges. Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all minimum spanning trees | O(2^m + C(m, n − 1) · (m + n²)) | the same, about 9 · 10^58 selections | O(C(m, n − 1)) |
| 2. Kruskal without and with each edge | O(m² · α(n)) | O(m² · α(n)), about 80,000 looks | O(n + m) |
| 3. One pass with bridges | O(m log m + n) | O(m log m + n) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all minimum spanning trees | The definition as code | Works for about 20 edges | To test the others |
| 2. Kruskal without and with each edge | Two clear experiments; one helper method does everything | Repeats nearly the same run up to 401 times | The answer for these limits |
| 3. One pass with bridges | Nearly linear after the sort; explains why an edge is critical | Two algorithms combined; several places for mistakes | Graphs with 100,000 edges, or as a follow-up |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The limits speak for it. At most 401 runs over at most 200 edges are about 80,000 steps. A faster method would save milliseconds that nobody notices. In return, Approach 2 follows the two definitions, and its only building block is the Kruskal that you know.

**Is it optimal?** No. Approach 3 needs only O(m log m). In the worst case, a correct algorithm must read essentially all edges, so Ω(m) is a lower bound, and Approach 3 is close to it.

**When another one is better in practice:** with 100,000 vertices and 200,000 edges, Approach 2 would need 4 · 10^10 steps or more. Then you need Approach 3, with a search that doesn't recurse. [[cses-mst-edge-check|MST Edge Check]] has such limits.

**When to stop:** write Approach 2, trace it, and then offer Approach 3 in words: "group equal weights, compress the groups, find the bridges". Write it only if the interviewer wants to see it.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort a list of edge numbers, and not the edges. The answer consists of the original numbers, and the input stays as it was."

> "One method does all runs. It gets one edge that is banned and one that is forced. −1 means 'none'. So I don't write Kruskal three times."

> "The forced edge is joined first. When the loop meets it again, its ends are in the same group, and `union` returns false. So it isn't counted twice."

> "`union` tells me whether two groups were joined. That's the only question that Kruskal asks."

> "At the end I compare `taken` with n − 1. If the graph has fallen apart, I return the largest `int`. That's larger than any real weight, so the comparison with `best` marks the edge as critical. I never add anything to this value."

> "The second test is in an `else`. A critical edge must not appear in both lists."

### Testing out loud

**Normal case:** Example 3, the triangle with a tail, all weights 2. `best` = 6 with the edges 0, 1, 3. Without 0: 1, 2, 3, total 6. With 0: total 6, so it's pseudo-critical. The same for 1 and 2. Without 3: only two edges can be taken, and 2 is not n − 1 = 3. So 3 is critical. Returns `[[3], [0, 1, 2]]`. Correct.

**One edge:** `best` = 1000. Without it nothing is taken, 0 is not 1. Returns `[[0], []]`. Correct.

**All weights different:** a triangle with 1, 2, 3. `best` = 3. Without edge 0: 5. Without edge 1: 4. Without edge 2: 3, and with it: 3 + 1 = 4. So edge 2 is in no MST. Returns `[[0, 1], []]`. Correct.

**The graph is a tree:** without any of the three edges, only two are left. Returns `[[0, 1, 2], []]`. Correct.

**Two equal edges and a lighter one:** weights 1, 5, 5. `best` = 6. Without edge 0: 10. Without edge 1: 6, with it: 6. The same for edge 2. Returns `[[0], [1, 2]]`. Correct.

**The heaviest edge is the only way to a vertex:** `best` = 1002. Without edge 3 the graph falls apart. The light edges of the triangle can replace each other. Returns `[[3], [0, 1, 2]]`. Correct: the weight of an edge says nothing about its kind.

**All equal in a ring:** Example 2. Each edge can be left out, and each can be forced. Returns `[[], [0, 1, 2, 3]]`. Correct.

**The largest inputs:** a ring with 100 vertices and equal weights has 100 pseudo-critical edges. A chain with 100 vertices has 99 critical ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Three kinds, the graph can fall apart, order of the output |
| What makes edges different | 4 min | Equal weights, "the same job" |
| Two experiments per edge | 5 min | Forbid and force, the table with three boxes |
| Cost against the limits | 2 min | 401 runs with 200 edges |
| Code | 10 min | One Kruskal with two extra parameters |
| Trace | 5 min | Example 3, a single edge |
| Challenges and follow-ups | the rest, about 14 min | The one-pass method |

**Where the time should go:** into the two experiments and the code. Say the number 80,000 early. It gives you permission to use the direct solution.

**If you get stuck:**

1. Write down what "in every tree" and "in some tree" mean for the total weight. The two experiments follow from that.
2. If Kruskal doesn't come to mind, any MST method works as the building block, also Prim's algorithm.
3. If an edge has the wrong kind, print its two totals and compare them with `best`.

## 9. Interviewer challenges

### About the idea

#### Why isn't one minimum spanning tree enough to decide?

**What they are testing:** whether you see that Kruskal makes arbitrary choices between equal edges.

**How to reason:** look for an edge in the tree that isn't needed, and for an edge outside the tree that could be used.

**What I say:** "One tree is one of several. In Example 1, my first tree has the edges 0, 1, 2 and 4. Edge 2 is in it, but it's not critical, since edge 3 could take its place. And edge 3 is not in it, although another best tree contains it. So for both kinds of edges, I have to know about the other trees."

**Nuance:** one tree still helps a little. An edge outside of it can't be critical, because there is a best tree without it. So I could skip the first experiment for these edges. Then at most n − 1 edges need it.

#### An edge has the same weight as another one. Is it pseudo-critical?

**What they are testing:** the most tempting shortcut.

**How to reason:** ask whether the other edge could do the same job.

**What I say:** "Not in general. In Example 3, all four edges weigh 2. Edge 3 is the only connection to vertex 3, so it's critical. The equal weights help only if the edges lie on a common ring after everything lighter has been merged. The other direction is true: if no other edge has this weight, the edge can't be pseudo-critical. It's in all best trees or in none."

**Nuance:** this second part follows from Approach 3. A block with one edge gives a map with one edge, and that is always a bridge if it isn't inside a group.

### About the correctness

#### Why is Kruskal still right when you force an edge that isn't light?

**What they are testing:** whether you know what the forced run computes.

**How to reason:** go through the swap argument, and ask whether it could remove the forced edge.

**What I say:** "It doesn't compute an MST any more. It computes the lightest tree that contains this edge. The proof is the usual one: I replace an edge of the ideal tree by my edge. The one that I remove crosses the border of a group. The forced edge was joined at the beginning, so it's inside a group and never crosses a border. It's never removed."

**Nuance:** another way to see it is to glue the two ends together to a single vertex. Spanning trees of the smaller graph are exactly the trees with the forced edge, without that edge. Kruskal on the smaller graph is the ordinary algorithm.

### About the cost

#### You run Kruskal 400 times. Doesn't that bother you?

**What they are testing:** whether you connect the limits with the choice of the algorithm, and know what comes next.

**How to reason:** give the number of steps, and then say from which size on it fails.

**What I say:** "With 200 edges it's 80,000 looks at an edge. I sort only once. So the simple solution is the right one here. If m were 200,000, it would be more than 10^10. Then I'd handle all edges of one weight together, compress the groups from the lighter edges, and look for bridges. That's one pass after the sort."

**Nuance:** sorting inside of the Kruskal method would add a factor of log m. It would still be fast enough here, but it is needless work.

#### In the one-pass method, why do you compare edge numbers in the search, and not the parent node?

**What they are testing:** the detail that breaks the usual code for bridges.

**How to reason:** ask whether two edges can connect the same two nodes.

**What I say:** "The input has no parallel edges, but my compressed map does. In Example 1, edges 2 and 3 both join the group {0, 1, 2} with vertex 3. If the search ignores every edge back to the parent node, it ignores the second one, too, and reports a bridge. So I ignore only the one edge over which I came."

**Nuance:** with the wrong version, Example 1 gives `[[0, 1, 2, 4], [3, 5]]`. Examples 2 and 3 are still right, because they have no parallel edges in any map.

## 10. Follow-up questions the interviewer might ask

**"There are 100,000 vertices and 200,000 edges. For each edge, say whether it is in some MST."**
You need only the first half of Approach 3. For each block of equal weights, first check all its edges: are the ends in different groups? Then merge them all. No bridges are needed. O(m log m) time and O(n + m) space. [[cses-mst-edge-check|MST Edge Check]] is this question.

**"By how much does the best total grow if an edge must be used?"**
That's the difference between the forced run and `best`. For all edges at once, build one MST. If the edge a–b joins the tree, it replaces the heaviest edge on the tree path from a to b. So the growth is its weight minus that maximum. With a table of jumps in the tree, it takes O(log n) per edge after O(m log m + n log n) preparation, with O(n log n) space. [[cses-mst-edge-cost|MST Edge Cost]] asks for these totals.

**"Can a given set of edges be together in one MST?"**
Each edge being in some MST is not enough: in Example 2 each edge is, but not all four together. In the compressed map of every weight, the chosen edges of this weight must not form a ring. Check it with union-find, and then merge the rest of the block. [[cses-mst-edge-set-check|MST Edge Set Check]] asks this for many sets. For one set it's O(m log m) time and O(n + m) space.

**"How many different MSTs are there?"**
Handle each weight on its own. For each connected part of the small map, count its spanning trees, for example with a determinant (Kirchhoff's theorem). Multiply all these numbers. For Example 1 that's 1 · 2 · 2 = 4. O(n³ + m log m) time and O(n² + m) space.

**"Is the MST unique?"**
Yes, exactly if there are no pseudo-critical edges. Then n − 1 edges are critical, and they are the whole tree. With Approach 3 it's O(m log m) time and O(n + m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading the answer from one tree.** It shows only one choice among equal edges.
- **Deciding by the weight alone.** In Example 3, four equal edges are of two kinds.
- **Calling every edge that isn't critical pseudo-critical.** There's a third kind: too heavy for any MST.
- **Forgetting that the graph can fall apart.** "The total increases" has to include "there is no tree".

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] No test for "not connected"
> If the run without an edge returns the weight of the edges that it could take, the total gets smaller instead of larger. Example 3 returns `[[], [0, 1, 2, 3]]`, and the single edge gives `[[], [0]]`. Examples 1 and 2 are still right.

> [!MISTAKE] Skipping the second experiment
> If all edges that aren't critical go into the second list, Example 1 returns `[[0, 1], [2, 3, 4, 5, 6]]`. Edge 6 is in no MST.

> [!MISTAKE] Two separate ifs instead of else
> A critical edge also passes the test with the forced edge. Example 1 returns `[[0, 1], [0, 1, 2, 3, 4, 5]]`.

> [!MISTAKE] Returning positions after sorting
> The edges `[[0, 1, 3], [1, 2, 1], [0, 2, 2]]` with n = 3 have the critical edges 1 and 2. With positions in the sorted order, the result is `[[0, 1], []]`.

> [!MISTAKE] Merging one edge at a time in Approach 3
> If equal weights are not handled together, the first of two equal edges looks critical and the second one useless. Example 1 returns `[[0, 1, 2, 4], []]`.

- **`low[w] >= visit[v]` instead of `>`.** That's the test for nodes and not for edges. Example 2 returns `[[0], [1, 2, 3]]`.
- **Using the original vertices in the small map.** Without the roots, the lighter edges are missing in the map. Example 1 then calls all seven edges critical.
- **Not clearing the map after a block.** The triangle with weights 1, 2, 3 then returns `[[0], [1]]` instead of `[[0, 1], []]`.
- **Subtracting weights in the comparator.** With weights up to 1,000 it works. `Integer.compare` also works for all others.

## 12. Pattern recognition

**The pattern:** a question about all best solutions, answered by comparing best values: forbid one element, then insist on it. For spanning trees, there is a direct answer: an edge competes only with edges of the same weight, between the groups that lighter edges have built.

**Signals in the problem statement:**

- "In every optimal solution" and "in at least one optimal solution."
- Very small limits, although a fast algorithm for one solution is known. That's an invitation to run it once per element.
- Equal weights in the examples.

**Related problems in this list:**

- [[cses-road-reparation|Road Reparation]]: Kruskal's algorithm from the beginning, with its proof.
- [[cses-mst-edge-check|MST Edge Check]]: is the edge in some MST? For large graphs.
- [[cses-mst-edge-cost|MST Edge Cost]]: the best total with a forced edge, for all edges.
- [[cses-mst-edge-set-check|MST Edge Set Check]]: can several edges be in one MST together?
- [[nc-min-cost-to-connect-points|Min Cost to Connect Points]]: only the total, but on a complete graph.
- [[nc-redundant-connection|Redundant Connection]]: which edge can be removed because it lies on a ring?

**Takeaway:** forbid it, then force it. If the best value gets worse without the element, it's in every best solution. If the value stays the best one with it, it's in some.

## 13. 60-second revision card

**Key insight:** compare totals and not trees. Without the edge the total gets worse: critical. With the edge forced the total stays the best: pseudo-critical. Otherwise the edge is in no MST.

**Invariant:** a run of Kruskal returns the lightest spanning tree that avoids the banned edge and contains the forced one.

**Complexity:** O(m² · α(n)) time, about 80,000 looks for m = 200, and O(n + m) space. One pass with bridges needs O(m log m).

**Code skeleton:**

```java title="Find Critical/Pseudo Edges MST: the core"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> findCriticalAndPseudoCriticalEdges(int n, int[][] edges) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < edges.length; i++) order.add(i);
        order.sort((i, j) -> Integer.compare(edges[i][2], edges[j][2]));
        int best = kruskal(n, edges, order, -1, -1);
        List<Integer> critical = new ArrayList<>(), pseudo = new ArrayList<>();
        for (int i = 0; i < edges.length; i++) {
            if (kruskal(n, edges, order, i, -1) > best) critical.add(i);
            else if (kruskal(n, edges, order, -1, i) == best) pseudo.add(i);
        }
        return List.of(critical, pseudo);
    }

    private static int kruskal(int n, int[][] edges, List<Integer> order, int banned, int forced) {
        int[] parent = new int[n];
        for (int v = 0; v < n; v++) parent[v] = v;
        int weight = 0, taken = 0;
        for (int k = -1; k < order.size(); k++) {           // k = -1: the forced edge goes first
            int i = k == -1 ? forced : order.get(k);
            if (i == -1 || i == banned) continue;
            int x = find(parent, edges[i][0]), y = find(parent, edges[i][1]);
            if (x == y) continue;
            parent[x] = y;
            weight += edges[i][2];
            taken++;
        }
        return taken == n - 1 ? weight : Integer.MAX_VALUE;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- "Not connected" counts as infinitely heavy.
- Use `else if`: a critical edge must not be in both lists.
- Return the original edge numbers.
- In the one-pass method: judge the whole block first, then merge, and watch out for parallel edges.

**What to say in one breath:** "I compute the MST weight with Kruskal. For each edge I run it again without the edge. If the weight grows or the graph falls apart, the edge is critical. If not, I run it with the edge taken first. If the weight is still the best, some MST contains it, so it's pseudo-critical. With 200 edges that's 401 short runs. For large graphs, I'd handle equal weights together and look for bridges between the groups."
