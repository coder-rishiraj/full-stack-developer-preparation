---
problemId: cses-mst-edge-check
title: MST Edge Check
source: cses
sourceUrl: https://cses.fi/problemset/task/3407
difficulty: hard
patterns: [advanced-graphs, union-find, sorting, greedy]
relatedLessons: [a8-mst-kruskal, a8-union-find, a8-bfs, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a connected graph with n nodes and m edges. An edge works in both directions and has a weight.

A **spanning tree** is a choice of n − 1 edges that connects all nodes. Its cost is the sum of its weights. A **minimum spanning tree** (MST) is a spanning tree with the smallest possible cost. If some weights are equal, there can be several minimum spanning trees.

For each edge, print `YES` if at least one minimum spanning tree contains it, and `NO` if none does.

**Example 1** (the CSES example)

- Input: 5 nodes and the edges `1 2 4`, `1 3 2`, `2 4 2`, `3 4 1`, `3 5 3`, `4 5 3`.
- Output: `NO`, `YES`, `YES`, `YES`, `YES`, `YES`.
- Why: the smallest cost is 8. The edges `1 3`, `2 4`, `3 4` are always in. Node 5 can be connected with `3 5` or with `4 5`, and both cost 3. So there are two minimum spanning trees, and each of these two edges is in one of them. The edge `1 2` costs 4. It is in no tree of cost 8.

**Example 2** (an extra example)

- Input: 4 nodes and the edges `1 2 5`, `2 3 5`, `1 3 5`, `3 4 2`, `1 4 7`.
- Output: `YES`, `YES`, `YES`, `YES`, `NO`.
- Why: the smallest cost is 12: the edge `3 4`, and any two of the three edges with weight 5.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n and 1 ≤ w ≤ 10^9.
- The graph is connected and simple, and each edge appears at most once.
- Time limit: 1 second (memory limit 512 MB).

The answers come in the order of the input, one per line.

## 2. Practice first: try it before reading on

You may know how to build one minimum spanning tree. This question is about all of them at once. That is where the thinking is.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 2. Write down all three minimum spanning trees.
3. Change one weight 5 to 6, and look at which answers change.
4. For an edge with the answer `NO`, find the reason in the picture. What makes this edge useless?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take one edge from a to b with weight w. Suppose you can also travel from a to b over other edges, and each of them is lighter than w. Would you ever pay for the edge? And what if one edge on that other route has exactly the weight w?

> [!HINT] Hint 2: the kind of tool you need
> The answer for an edge depends only on the edges that are strictly lighter: do they already connect its two ends? Many edges ask almost the same question. Which order of the edges lets you answer all of them while the set of lighter edges only grows?

> [!HINT] Hint 3: almost the whole plan
> Sort the edges by weight and keep the components in a union-find. Handle all edges of one weight as a group. First ask for every edge of the group whether its ends are in different components: that is `YES`. Only after that, merge the edges of the whole group. Store the answers by input position.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 prints one `NO`, and it is the first line
- [ ] A triangle with three equal weights prints `YES` three times
- [ ] I can prove both directions: when `YES` is right, and when `NO` is right
- [ ] I know what goes wrong if I merge an edge right after its own question
- [ ] My answers are in input order, not in sorted order

## 3. Interview script: understand the problem (≈4 min)

**Me:** I want to be sure about "can be included". There can be several minimum spanning trees. Is one of them enough for a `YES`?

**Interviewer:** Yes, one is enough.

**Me:** And each edge is judged on its own? Two edges can both get `YES`, although no single tree contains both?

**Interviewer:** Right. Every line is its own question.

**Me:** Then I expect that equal weights make the problem interesting. If all weights were different, there would be only one minimum spanning tree, and I'd build it and look the edges up. Can weights be equal?

**Interviewer:** They can.

**Me:** Let me draw the first example then.

```mermaid title="Example 1: weights on the edges"
flowchart LR
    A((1)) ---|"4"| B((2))
    A ---|"2"| C((3))
    B ---|"2"| D((4))
    C ---|"1"| D
    C ---|"3"| E((5))
    D ---|"3"| E
```

**Me:** For node 5 I need one of the two edges with weight 3. It doesn't matter which one. So both are `YES`. The edge from 1 to 2 costs 4. But I can go 1, 3, 4, 2 with the weights 2, 1 and 2. All three are cheaper than 4. If a tree used the 4, I could replace it by one of them.

**Interviewer:** Always by one of them? Which one?

**Me:** One that reconnects the tree after I take out the 4. I'll make that precise in the proof.

**Me:** Last question: can the graph be disconnected, or have two edges between the same nodes?

**Interviewer:** Neither.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | One pass over the graph per edge is about 2 · 10^5 · 3 · 10^5 = 6 · 10^10 steps. Too slow. Sorting the edges once is cheap. |
| 1 ≤ w ≤ 10^9 | A weight fits into an `int`. A total does not: up to 99,999 · 10^9, about 10^14. So any sum is a `long`. |
| Equal weights are not excluded | There can be many minimum spanning trees. I may not test the edges of one of them only. |
| The graph is connected | A spanning tree exists. |
| The graph is simple | No edge from a node to itself, and no two edges between the same pair. |
| Time limit 1 s | Up to 600,000 numbers come in. I read them with a buffer and print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One minimum spanning tree with the edge is enough | The question is "can be", not "must be". |
| Each edge is judged on its own | I don't look for one tree that contains all `YES` edges. |
| Answers in input order | I store each answer under the input position of its edge. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n is at least 2 in practice | The constraints allow n = 1. But a simple graph with one node has no edge, and m is at least 1. |
| It is fine to read everything before I print | I need the edges in sorted order. The judge reads the finished output. |

### Edge cases I will keep in mind

- One edge only: `2 1` / `2 1 1000000000`.
- The graph is a tree, so every edge is needed: `4 3` / `1 2 7` / `2 3 1` / `3 4 1000000000`.
- A triangle with equal weights: `1 2 4` / `2 3 4` / `1 3 4`.
- A triangle where one edge is the heaviest alone: `1 2 4` / `2 3 4` / `1 3 5`.
- A triangle where two edges share the largest weight: `1 2 4` / `2 3 5` / `1 3 5`.
- A ring with four different weights: `1 2 1` / `2 3 2` / `3 4 3` / `4 1 4`.
- The largest input: 100,000 nodes, all weights equal to 10^9.

## 4. Think out loud: from first idea to best solution

> "First I turn the definition into a program: force the edge into a tree and look at the cost. Then I ask what decides the answer. It's only the lighter edges. With that I can answer one edge by a search. And if I take the edges in sorted order, one growing structure answers all of them."

### Approach 1: Force each edge into a tree (too slow)

#### What I say out loud

> "I know how to build a minimum spanning tree with Kruskal's algorithm. For each edge, I run it again, but I take this edge first, before all others. If the total is the same as the normal minimum, the edge can be in a minimum spanning tree."

#### Intuition

A short recap of **Kruskal's algorithm**: go through the edges from the lightest to the heaviest. Take an edge if its two ends are not connected yet. Skip it if they are, because it would close a cycle. To know what is connected, use **union-find**: every group of connected nodes has one representative, the root. `find` returns the root of a node. Two nodes are connected if their roots are equal. [[cses-road-reparation|Road Reparation]] explains Kruskal's algorithm and its proof from the start, and the lesson [[a8-union-find|Union-Find]] the structure.

Taking one edge first means: start with its two ends already merged and its weight already paid. The rest of the algorithm stays the same. The result is the cheapest tree among those that contain the edge.

#### Algorithm

1. Sort the edges by weight.
2. Run Kruskal's algorithm. Call the total `best`.
3. For each edge e: merge the ends of e, start the total with its weight, and run Kruskal's algorithm over all edges. Print `YES` if the total is `best`.

#### Why it is correct

An edge is in some minimum spanning tree exactly if the cheapest tree that contains it costs `best`. So the only thing to show is that the forced run finds this cheapest tree.

Glue the two ends of e together to one node. The trees that contain e are now the spanning trees of the smaller graph, each with w(e) added. The forced run is Kruskal's algorithm on this smaller graph. So it finds the cheapest one.

#### Dry run

Example 1. The normal run takes `3 4`, `1 3`, `2 4`, `3 5` with the running totals 1, 3, 5, 8. So `best` = 8.

| Forced edge | Taken after it, with the running total | Total | Answer |
|---|---|---|---|
| `1 2 4` | `3 4` (5), `1 3` (7), `3 5` (10) | 10 | `NO` |
| `1 3 2` | `3 4` (3), `2 4` (5), `3 5` (8) | 8 | `YES` |
| `2 4 2` | `3 4` (3), `1 3` (5), `3 5` (8) | 8 | `YES` |
| `3 4 1` | `1 3` (3), `2 4` (5), `3 5` (8) | 8 | `YES` |
| `3 5 3` | `3 4` (4), `1 3` (6), `2 4` (8) | 8 | `YES` |
| `4 5 3` | `3 4` (4), `1 3` (6), `2 4` (8) | 8 | `YES` |

Look at the first row. The edge `1 2` pushes out `2 4`, which costs 2 less. That is why the total goes up by 2.

#### Java code

```java title="Approach 1: force each edge into a tree (only for small graphs)"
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
        long best = cheapestWith(-1, n, a, b, w, order);           // no edge is forced
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(cheapestWith(e, n, a, b, w, order) == best ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** The total of a cheapest spanning tree that contains the forced edge. */
    static long cheapestWith(int forced, int n, int[] a, int[] b, int[] w, int[] order) {
        int[] parent = singles(n);
        long total = 0;
        if (forced >= 0) {
            parent[a[forced]] = b[forced];             // take it before all others
            total = w[forced];
        }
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

The sort uses a small trick: weight and edge number are packed into one `long`, the weight in the upper bits. Then `Arrays.sort` works on plain numbers, and no comparator is needed. 18 bits are enough for the edge number, because 2^18 = 262,144.

#### Time complexity

**O(m log m + m · (n + m) · log n)**, where n is the number of nodes and m the number of edges. There are m + 1 runs. Each run sets up n nodes and calls `find` twice per edge. This `find` shortens paths, which makes it O(log n) on average over many calls. In practice it is close to constant.

For the largest input that is 2 · 10^5 runs over 3 · 10^5 items, about 6 · 10^10 steps. With the rough guide of 10^8 simple steps per second, that is around ten minutes.

#### Space complexity

**O(n + m)** for the edges, the sorted order and one parent array per run.

#### The bridge to the next approach

> "Each run builds a whole tree, and I only look at one number of it. In the first row, what decided the answer? At the moment when 1 and 2 were compared, they were connected already, over 3 and 4, with cheaper edges. The heavier edges had nothing to do with it. Neither had the total.
>
> So my guess is: the edge is useless exactly if lighter edges already connect its ends. This I can test with one search, without building any tree."

### Approach 2: One search over lighter edges per edge (too slow)

#### What I say out loud

> "For an edge from a to b with weight w, I start at a and walk only over edges that are strictly lighter than w. If I reach b, the answer is `NO`. Otherwise it is `YES`. An edge with equal weight doesn't count as lighter."

#### Intuition

Think of the edge as an offer: connect a and b for the price w. If a route of cheaper edges exists already, nobody needs the offer. If no such route exists, then a and b are in two different parts of the "cheap" map, and somebody has to pay at least w to connect these parts.

```text
edge 1-2, weight 4                 edge 3-5, weight 3
edges lighter than 4:              edges lighter than 3:

  1 --2-- 3 --1-- 4 --2-- 2          1 --2-- 3 --1-- 4 --2-- 2
          |       |                                              5
          +-3- 5 -3+                 5 is alone

  1 reaches 2: NO                    3 does not reach 5: YES
```

Notice the right side. The edge `4 5` also has weight 3. It is not lighter than 3, so it isn't in the picture. That is why it can't spoil the answer for `3 5`. By the same reason `3 5` can't spoil the answer for `4 5`.

#### Algorithm

1. For each node, store the numbers of its edges.
2. For each edge e from a to b with weight w: run a breadth-first search from a. It walks over an edge only if its weight is smaller than w.
3. If the search reaches b, print `NO`, otherwise `YES`.

#### Why it is correct

First, one word. A **cut** is a split of all nodes into two groups. An edge **crosses** the cut if its ends are in different groups. If you start on one side, end on the other, and walk along edges, you must cross the cut somewhere.

Both directions use the same exchange: swap one edge of a tree for another one that crosses the same cut. Let e be the edge from a to b with weight w.

**If lighter edges connect a and b, no minimum spanning tree contains e.** Suppose a spanning tree T contains e. Take e out. T falls into two parts, one with a and one with b. This is a cut. The route of lighter edges starts in one part and ends in the other, so one of its edges, f, crosses the cut. Put f in. Now everything is connected again, by n − 1 edges. The cost has changed by w(f) − w, and that is negative, because w(f) < w. The new tree is cheaper, so T was not minimal.

**If lighter edges do not connect a and b, some minimum spanning tree contains e.** Let S be all nodes that a reaches over lighter edges. b is not in S. The cut is S and the rest, and e crosses it. Every edge that crosses it weighs at least w. Otherwise its other end would be in S too. Now take any minimum spanning tree T. If it contains e, we are done. If not, the path in T from a to b crosses the cut with some edge f, and w(f) ≥ w. Put e in and take f out. The result is a spanning tree again, and it does not cost more than T. So it is a minimum spanning tree, and it contains e.

Equal weights are covered. In the first part, f is strictly lighter. In the second part, f may have the same weight as e, and then both trees are minimal.

#### Dry run

Example 1. The search looks at the nodes in this order:

| Edge | Allowed edges | Nodes visited | Reaches the other end? | Answer |
|---|---|---|---|---|
| `1 2 4` | weight < 4 | 1, 3, 4, 5, 2 | yes | `NO` |
| `1 3 2` | weight < 2 | 1 | no | `YES` |
| `2 4 2` | weight < 2 | 2 | no | `YES` |
| `3 4 1` | none | 3 | no | `YES` |
| `3 5 3` | weight < 3 | 3, 1, 4, 2 | no | `YES` |
| `4 5 3` | weight < 3 | 4, 2, 3, 1 | no | `YES` |

The last two searches visit the same four nodes, only in a different order.

#### Java code

```java title="Approach 2: one search over lighter edges per edge (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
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
        List<List<Integer>> edgesAt = new ArrayList<>();           // the numbers of the edges at a node
        for (int v = 0; v <= n; v++) edgesAt.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            edgesAt.get(a[i]).add(i);
            edgesAt.get(b[i]).add(i);
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(lighterRoute(e, n, a, b, w, edgesAt) ? "NO\n" : "YES\n");
        }
        System.out.print(out);
    }

    /** Is there a route between the ends of e that uses only strictly lighter edges? */
    static boolean lighterRoute(int e, int n, int[] a, int[] b, int[] w, List<List<Integer>> edgesAt) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        queue[size++] = a[e];
        seen[a[e]] = true;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            if (v == b[e]) return true;
            for (int f : edgesAt.get(v)) {
                int u = a[f] + b[f] - v;               // the other end of f
                if (w[f] >= w[e] || seen[u]) continue; // equal weight does not help
                seen[u] = true;
                queue[size++] = u;
            }
        }
        return false;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m · (n + m))** in the worst case. A search visits up to n nodes and reads up to 2m list entries. If the edge in question is heavy, most of the graph is allowed. For the largest input this is again more than 10^10 steps. The bound looks the same as before. But no total and no sorting is needed any more, and light edges are answered quickly.

#### Space complexity

**O(n + m)** for the lists, the marks and the queue.

#### The bridge to the next approach

> "The searches for `3 5` and `4 5` found the same component, {1, 2, 3, 4}. Both walk over all edges with a weight below 3. And the search for weight 4 sees everything that weight 3 has seen, and a bit more.
>
> So the allowed edges only grow if I go through the weights from small to large. Components that only grow: that is union-find. And I don't need the route, only a yes or no. The one thing to be careful about is the word *strictly*. When I ask about an edge of weight 3, no edge of weight 3 may be merged yet. So I ask for all edges of the same weight first, and merge them afterwards."

### Approach 3: Sort, ask the whole group, then merge it (recommended)

#### What I say out loud

> "I sort the edges by weight and go through them in groups of equal weight. At the start of a group, my union-find contains exactly the edges that are strictly lighter. So I ask for every edge of the group whether its ends have different roots. Then I merge the whole group and go on."

#### Intuition

The union-find is now the "cheap map" of Approach 2. It is not built again for each edge. It grows from group to group.

```text
Example 1: what the union-find knows when a group is asked

weight 1:   {1} {2} {3} {4} {5}      3-4 joins two groups:  YES
weight 2:   {1} {2} {3,4} {5}        1-3 and 2-4:           YES YES
weight 3:   {1,2,3,4} {5}            3-5 and 4-5:           YES YES
weight 4:   {1,2,3,4,5}              1-2 is inside:         NO
```

Look at the line for weight 3. Both edges lead from {1, 2, 3, 4} to {5}. Kruskal's algorithm would take the first one and skip the second. Here both are asked before anything is merged, so both see the same picture.

#### Algorithm

1. Sort the edges by weight. Every node starts alone.
2. Take the next group: all edges with the same weight.
   - For each edge of the group: `YES` if the roots of its ends differ, otherwise `NO`. Store this under the input number of the edge.
   - For each edge of the group: merge the components of its ends.
3. When all groups are done, print the answers in input order.

#### Why it is correct

**Invariant:** when a group with weight w is asked, two nodes have the same root exactly if edges with a weight below w connect them.

At the beginning no edge is merged, and no edge is lighter than the lightest. When a group is finished, all its edges are merged. The next group has the next larger weight. So all edges below that weight are merged, and none of the group itself.

With the invariant, step 2 answers the question from Approach 2: are a and b connected by strictly lighter edges? The proof there says that this decides the answer.

**The 30-second version to say to the interviewer:**

> "An edge can be in a minimum spanning tree exactly if strictly lighter edges don't connect its ends. If they do, I could take the edge out of the tree and put in a lighter one from that route. If they don't, take the nodes that a reaches with lighter edges. Every edge that leaves this set costs at least w. So in any minimum spanning tree I can swap such an edge for mine and pay nothing extra. I process the weights in ascending order. For each weight I ask all edges first and merge them after that, so ties don't influence each other."

#### Dry run

Example 1. The arrays show `parent[1..5]` after the step.

| Group | Step | Edge | Roots | Result | `parent` |
|---|---|---|---|---|---|
| 1 | ask | `3 4` | 3 and 4 | `YES` | 1 2 3 4 5 |
| | merge | `3 4` | 3 below 4 | | 1 2 4 4 5 |
| 2 | ask | `1 3` | 1 and 4 | `YES` | 1 2 4 4 5 |
| | ask | `2 4` | 2 and 4 | `YES` | 1 2 4 4 5 |
| | merge | `1 3` | 1 below 4 | | 4 2 4 4 5 |
| | merge | `2 4` | 2 below 4 | | 4 4 4 4 5 |
| 3 | ask | `3 5` | 4 and 5 | `YES` | 4 4 4 4 5 |
| | ask | `4 5` | 4 and 5 | `YES` | 4 4 4 4 5 |
| | merge | `3 5` | 4 below 5 | | 4 4 4 5 5 |
| | merge | `4 5` | both 5 | nothing changes | 4 4 4 5 5 |
| 4 | ask | `1 2` | 5 and 5 | `NO` | 4 4 4 5 5 before, 5 5 4 5 5 after |

The last row changes `parent` although nothing is merged: `find` shortens the paths of 1 and 2 on the way. The answers by input number are `NO YES YES YES YES YES`.

#### Java code

```java title="Approach 3: sort, ask the whole group, then merge it (recommended)"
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
        int[] parent = singles(n);
        boolean[] possible = new boolean[m];
        for (int from = 0, to; from < m; from = to) {
            to = from;
            while (to < m && w[order[to]] == w[order[from]]) to++;             // one group of equal weights
            for (int i = from; i < to; i++) {                                  // first ask ...
                int e = order[i];
                possible[e] = find(parent, a[e]) != find(parent, b[e]);
            }
            for (int i = from; i < to; i++) {                                  // ... then merge
                int e = order[i];
                parent[find(parent, a[e])] = find(parent, b[e]);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) out.append(possible[e] ? "YES\n" : "NO\n");
        System.out.print(out);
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

**O(m log m + m log n)**, which is O(m log m) because a connected graph has m ≥ n − 1. The sort costs O(m log m). After that, each edge is asked once and merged once. That is four `find` calls per edge, 800,000 for the largest input. With path shortening alone, a `find` costs O(log n) on average over many calls. With union by size on top, it would be nearly constant. The sort is the larger part either way: 2 · 10^5 · 18 is about 3.6 million comparisons.

#### Space complexity

**O(n + m)**: the edges, the sort keys, the order, the answers and the parent array.

#### The bridge to the next approach

> "This is what I would write. There is one more way to look at it, and it is worth knowing. Now the answers come out in sorted order, group by group. What if somebody asks later about an edge that isn't in the input: would a new edge between a and b with weight w be useful? Then I'd like to keep something from which I can read, for any two nodes, the weight at which they became connected. That number can be stored inside the union-find itself."

### Alternative: Compare with the heaviest edge on the tree path

#### What I say out loud

> "I build one minimum spanning tree. For each edge I look at the tree path between its ends. If the heaviest edge on this path weighs at least as much as my edge, the answer is `YES`. I read this heaviest edge from the union-find, because each link remembers the weight that made it."

#### Intuition

In a minimum spanning tree, the path between a and b is the "cheapest" route in this sense: its heaviest edge is as light as possible. So lighter edges than w connect a and b exactly if the heaviest edge on the path is lighter than w.

To find it quickly, I don't walk through the tree of the graph. I use the arrows of the union-find. If a union puts the smaller component below the larger one, the arrows form a very flat forest. If I also write the weight of the edge next to each arrow, then the weights only grow on the way up. [[cses-mst-edge-cost|MST Edge Cost]] needs exactly this number and derives the method in detail. Here is only the idea.

```text
Example 1: the arrows of the union-find, with the weight of each link

              4
           / / \ \
         1/ 2| |2 \3
         3   1 2   5

edge 1-2, weight 4:  1 -(2)-> 4 <-(2)- 2    heaviest 2 < 4:  NO
edge 3-5, weight 3:  3 -(1)-> 4 <-(3)- 5    heaviest 3 >= 3: YES
```

#### Algorithm

1. Run Kruskal's algorithm with union by size and without path shortening. Store in `link[x]` the weight of the edge that put the root x below another root.
2. For each edge in input order: climb from both ends, always over the arrow with the smaller weight, until both are at the same node. Remember the largest weight on the way.
3. Print `YES` if w is at most this weight.

#### Why it is correct

Two nodes get a common root at the moment when Kruskal's algorithm reaches a certain weight W. Before that, edges below W did not connect them. So "connected by edges lighter than w" means W < w, and the answer is `YES` exactly if w ≤ W.

The climb returns W. All arrows with a weight up to W connect a and b to one common top. As long as the two positions differ, at least one of them is not at this top, so the smaller arrow weighs at most W. The climb therefore never uses an arrow above W. And it connects a and b, so it can't stay below W either.

#### Dry run

Example 1. The links are 3 → 4 with weight 1, 1 → 4 with 2, 2 → 4 with 2, and 5 → 4 with 3.

| Edge | Climb | Heaviest | w ≤ heaviest? | Answer |
|---|---|---|---|---|
| `1 2 4` | 1 → 4 (2), 2 → 4 (2) | 2 | 4 ≤ 2 is false | `NO` |
| `1 3 2` | 3 → 4 (1), 1 → 4 (2) | 2 | yes | `YES` |
| `2 4 2` | 2 → 4 (2) | 2 | yes | `YES` |
| `3 4 1` | 3 → 4 (1) | 1 | yes | `YES` |
| `3 5 3` | 3 → 4 (1), 5 → 4 (3) | 3 | yes | `YES` |
| `4 5 3` | 5 → 4 (3) | 3 | yes | `YES` |

#### Java code

```java title="Alternative: compare with the heaviest edge on the tree path"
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
        }
        StringBuilder out = new StringBuilder();
        for (int e = 0; e < m; e++) {
            out.append(w[e] <= heaviest(a[e], b[e], parent, link) ? "YES\n" : "NO\n");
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

**O(m log m + m log n)**. The sort dominates. Because the smaller tree always goes below the larger one, no node is more than log₂ n arrows below its root: 16 for n = 10^5. So a climb takes at most 32 steps.

#### Space complexity

**O(n + m)**: the edges and three arrays for the nodes.

## 5. Comparison table

n = nodes, m = edges. Nothing here depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Force each edge into a tree | O(m · (n + m) · log n) | O(m · (n + m) · log n), at least 6 · 10^10 steps | O(n + m) |
| 2. One search per edge | O(m · (n + m)) | O(m · (n + m)) | O(n + m) |
| 3. Sort, ask the group, merge it | O(m log m) | O(m log m) | O(n + m) |
| Alternative: heaviest edge on the path | O(m log m) | O(m log m), a climb has at most 2 · log₂ n steps | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Force each edge into a tree | Follows the definition, needs no new idea | Builds a whole tree per edge | To test the others; as the opening sentence |
| 2. One search per edge | Shows the condition that decides everything | Repeats the same searches | As the step where you prove the condition |
| 3. Sort, ask the group, merge it | Short, one pass, ties are handled in one place | All edges must be known in advance | The answer |
| Alternative: heaviest edge on the path | Also answers for edges that are not in the graph | One more array, a second small proof | If questions come later, or the costs are needed too |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 1 in one sentence, then state the condition with "strictly lighter" and prove it. The code follows from the condition.

**Is it optimal?** It needs a sort and nearly linear work after it. In the worst case a correct program must read essentially all m edges, so Ω(m) is a lower bound. With comparisons only, the sort costs O(m log m). A radix sort on the weights would remove the logarithm. At this size, that changes nothing that matters.

**When another one is better in practice:** if questions about new edges arrive after the graph was read, take the alternative. It keeps a small structure and answers each question in O(log n).

**Where to stop:** after the group trick works. Union by size is a nice addition, but the time limit doesn't need it.

## 7. Interview script: code it and test it

### What I say while coding

> "I need the original number of each edge after sorting. So I sort numbers that contain both, the weight in the upper bits and the edge number in the lower 18 bits. The cast to `long` comes before the shift. Otherwise the weight would overflow."

> "`from` is the start of a group and `to` its end. The inner `while` loop looks for the first edge with another weight."

> "Now two loops over the same group. The first one only asks. The second one only merges. If I put them together, I'd have Kruskal's algorithm, and that answers a different question."

> "`possible[e]` uses the input number e, not the position i. So I can print in input order at the end."

> "`find` is a loop. It lets every second node on the path point to its grandparent. That keeps the paths short, and there's no recursion that could get deep."

### Testing out loud

**Example 1 (normal case):** see the dry run. `NO YES YES YES YES YES`. Correct.

**Example 2:** weight 2: `3 4` joins 3 and 4, `YES`. Weight 5: the roots are 1 and 2, 2 and 4, 1 and 4. All differ, three times `YES`. Then they are merged. Weight 7: `1 4` has root 4 on both sides, `NO`. The output is `YES YES YES YES NO`. Correct.

**One edge only:** the roots are 2 and 1. `YES`. Correct.

**A tree:** the order is `2 3`, `1 2`, `3 4`. The roots are 2 and 3, then 1 and 3, then 3 and 4. Three times `YES`, also for the weight 10^9. Correct, because a tree has only one spanning tree.

**A triangle with equal weights:** one group. The roots are 1 and 2, 2 and 3, 1 and 3. Three times `YES`. Correct: any two of the edges form a minimum spanning tree.

**One heaviest edge alone:** `1 2 4` and `2 3 4` are asked and merged. Then `1 3 5` has root 3 on both sides. `YES YES NO`. Correct.

**Two edges share the largest weight:** `1 2 4` is merged first. Then `2 3 5` and `1 3 5` both see the roots 2 and 3. `YES YES YES`. Correct.

**A ring with four different weights:** the first three edges join different roots. The last one, `4 1 4`, has root 4 on both sides. `YES YES YES NO`. Correct: only the heaviest edge of the ring is useless.

**The largest input:** 100,000 nodes and 199,997 edges with the weight 10^9. There is one group, and every edge is asked before the first merge. All answers are `YES`.

**Official tests:** CSES has 6 tests for this problem. One of them is stored with this site, and all programs on this page pass it. I also compared them with a program that lists all spanning trees of 600 small random graphs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | "Can be", each edge alone, equal weights |
| First idea and its cost | 4 min | Force the edge, compare totals, 6 · 10^10 steps |
| Find the condition | 7 min | Useless exactly if strictly lighter edges connect the ends |
| Prove it | 7 min | One swap in each direction, with ties |
| Code | 8 min | Sort with numbers, group, ask, merge, print |
| Trace | 4 min | Example 1, the group with weight 3 |
| Challenges and follow-ups | 11 min | Must-have edges, costs, sets of edges |

**Where the time should go:** into the condition and its proof. The code is Kruskal's algorithm with one changed detail. The interviewer wants to know whether you see why this detail matters.

**If you get stuck:**

1. Take a triangle. Try the weights 4, 4, 4, then 4, 4, 5, then 4, 5, 5. Write down which edges are possible. These three cases contain the whole rule.
2. If you don't see how to handle ties, first solve the problem for different weights. Then ask what goes wrong when two weights are equal.
3. If the proof doesn't come, say which edge you would swap for which one, and draw the two parts of the tree. The rest is a sentence.

## 9. Interviewer challenges

### About the condition

#### Why not build one minimum spanning tree and print YES for its edges?

**What they are testing:** whether you noticed that there can be several trees.

**How to reason:** look for an edge that is left out only because another one came first.

**What I say:** "One tree is only one of the possible answers. In Example 1, Kruskal's algorithm takes `3 5` and then skips `4 5`, because node 5 is connected already. Both have weight 3. With the other order it would take `4 5`. So one run prints `NO` for an edge that deserves a `YES`. I tried it: the last line comes out wrong."

**Nuance:** if all weights are different, there is only one minimum spanning tree, and this simple idea is right. Say that, because it shows that you know where the problem starts.

#### Your swap takes out an edge and puts in another one. Why is the result a tree again?

**What they are testing:** whether the exchange argument is understood or only quoted.

**How to reason:** count the edges, and follow what happens to the two parts.

**What I say:** "If I take one edge out of a tree, it falls into exactly two parts, and each part is still connected. If I put in any edge that goes from one part to the other, everything is connected again. The number of edges is n − 1 as before. A connected graph with n − 1 edges on n nodes is a tree."

**Nuance:** it isn't enough that the new edge lies on some cycle with the old one in the graph. It must cross between the two parts. This is why the proof first finds the crossing edge on the route.

#### Two edges both get YES. Can I put both into the same tree?

**What they are testing:** the difference between a statement about one edge and one about a set.

**How to reason:** find two or three edges that compete for the same place.

**What I say:** "Not always. In Example 1, `3 5` and `4 5` both get `YES`. A tree with both would contain the cycle 3, 4, 5, or it would leave out `3 4` and cost more. In a triangle with equal weights any two edges fit together, but not all three. My answers are about each edge alone."

**Nuance:** the question for a whole set is a problem of its own, [[cses-mst-edge-set-check|MST Edge Set Check]]. There the edges of one weight must not form a cycle between the components of the lighter edges.

### About the code

#### Why do you need two loops per group? Couldn't you ask with a "less or equal" somewhere instead?

**What they are testing:** whether you know which state the union-find must be in.

**How to reason:** say what is merged when the question is asked.

**What I say:** "The question must see all lighter edges and no edge of equal weight. A single loop merges the first edge of the group before the second one is asked. A comparison can't repair that, because the union-find doesn't remember which weight made a connection. So either I ask the whole group first, or I store the weights with the links. The second idea is my alternative."

**Nuance:** a third way is to remember, for each group, the two roots of every edge before merging. It is the same idea with more memory. The set version of the problem uses it.

## 10. Follow-up questions the interviewer might ask

**"Which edges are in every minimum spanning tree?"**
An edge must be in every tree if it is possible and nothing can replace it. So at its turn, it must be the only connection between two parts. Take the components of the lighter edges as nodes and the edges of the group between them. The edges that must be used are the bridges of this small graph; see [[a8-bridges|Bridges]]. All groups together cost O(m log m) time and O(n + m) space. [[nc-find-critical-pseudo-edges-mst|Find Critical and Pseudo-Critical Edges]] asks this for a small graph, where trying each edge is enough.

**"If the answer is NO: how much more would a tree with this edge cost?"**
The cost grows by w minus the heaviest edge on the tree path between its ends. O(m log m) time for all edges, O(n + m) space. This is [[cses-mst-edge-cost|MST Edge Cost]].

**"Now I want maximum spanning trees."**
Sort in descending order. An edge is possible exactly if strictly heavier edges don't connect its ends. The proof is the same with the comparison turned around. O(m log m) time, O(n + m) space.

**"The graph may be disconnected."**
Then we speak about a minimum spanning forest: one tree per component. The program doesn't change, because it never uses that the graph is connected. An edge that connects two parts which nothing else connects gets a `YES`.

**"An edge gets lighter over time. When does its answer change to YES?"**
As soon as its weight is not larger than the heaviest edge on the best route between its ends without this edge. If its answer is `NO` now, it isn't in the tree, so this number can be read from the tree that you have. With the links of the alternative, one question costs O(log n) after O(m log m) preparation.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Testing one tree only.** The answer is about all minimum spanning trees. With equal weights, one run of Kruskal's algorithm shows only one of them.
- **Saying "lighter" and meaning "not heavier".** If the search in Approach 2 may also use edges of equal weight, it finds the edge itself at once. Every answer in Example 1 becomes `NO` (verified).
- **Proving only one direction.** "A lighter route makes the edge useless" is the easy half. You also have to show that without such a route a tree with the edge exists.
- **Reading YES as "all of these together".** In a triangle with equal weights all three get `YES`, and no tree contains all three.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Merging an edge right after its own question
> That is plain Kruskal. Example 1 then prints `NO` in the last line instead of `YES`, and Example 2 prints `YES YES NO YES NO` instead of `YES YES YES YES NO`. The first edge of a group takes the place of the others.

> [!MISTAKE] Shifting before widening
> `w[i] << 18` is computed as an `int` if the cast is missing. The weight 16,384 = 2^14 then becomes 0 and is sorted to the front. The triangle `1 2 16384`, `2 3 1`, `1 3 1` gives `YES YES YES`. The right answer is `NO YES YES`.

- **Linking the nodes instead of their roots.** With `parent[a] = b`, a node forgets its old component. Both examples still come out right. But `1 2 1`, `2 3 2`, `1 3 1` gives `YES YES YES` instead of `YES NO YES`.
- **Printing in sorted order.** `possible[order[e]]` prints `YES YES YES YES YES NO` for Example 1. All the right words, in the wrong lines.
- **An `int` for the total in Approach 1.** The total can reach about 10^14.
- **`Scanner` and one `println` per line.** With 600,000 numbers and 200,000 lines, use a buffered reader and one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** questions about an edge and the edges that are lighter than it. Sort by weight, let the components grow, and ask at the right moment. Equal weights are asked together and merged together.

**Signals in the problem statement:**

- "Can this edge be in a minimum spanning tree?", or "is there a route that only uses edges below x?"
- The answer depends on a threshold, and everything below it only grows.
- Many questions, all known in advance.
- Equal values are possible, and the word "strictly" matters.

**Related problems in this list:**

- [[cses-road-reparation|Road Reparation]]: build one minimum spanning tree. The base of this page.
- [[cses-mst-edge-cost|MST Edge Cost]]: the same edges, but the question is "how much?".
- [[cses-mst-edge-set-check|MST Edge Set Check]]: whole sets of edges. Here the group trick needs a cycle check.
- [[nc-find-critical-pseudo-edges-mst|Find Critical and Pseudo-Critical Edges]]: edges that must be used, and edges that can be used.
- [[cses-road-construction|Road Construction]]: union-find on its own, with one new road per day.
- [[nc-swim-in-rising-water|Swim in Rising Water]]: a threshold grows until two places are connected.

**Takeaway:** an edge competes only with strictly lighter edges. Ask before you merge, and do it for the whole group.

## 13. 60-second revision card

**Key insight:** an edge can be in a minimum spanning tree exactly if strictly lighter edges do not connect its two ends.

**Invariant:** when a group of weight w is asked, the union-find contains exactly the edges with a weight below w.

**Complexity:** O(m log m) time, O(n + m) space.

**Code skeleton:**

```java title="MST Edge Check"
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
        boolean[] possible = new boolean[m];
        for (int from = 0, to; from < m; from = to) {
            for (to = from; to < m && keys[to] >> 18 == keys[from] >> 18; to++) {
                int e = (int) (keys[to] & (1 << 18) - 1);
                possible[e] = find(a[e]) != find(b[e]);            // ask the whole group
            }
            for (int i = from; i < to; i++) {
                int e = (int) (keys[i] & (1 << 18) - 1);
                parent[find(a[e])] = find(b[e]);                   // then merge it
            }
        }
        StringBuilder out = new StringBuilder();
        for (boolean p : possible) out.append(p ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Ask the whole group first, then merge it.
- Strictly lighter, not "lighter or equal".
- Cast to `long` before the shift.
- Store the answer under the input number of the edge.
- One minimum spanning tree does not show all possible edges.

**What to say in one breath:** "I sort the edges by weight and keep the components in a union-find. For each group of equal weights I first ask every edge whether its ends are in different components, and then I merge the group. Different components mean yes, because no lighter route exists, so I can swap the edge into any minimum spanning tree without paying more."
