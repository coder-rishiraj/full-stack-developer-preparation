---
problemId: cses-graph-girth
title: Graph Girth
source: cses
sourceUrl: https://cses.fi/problemset/task/1707
difficulty: medium
patterns: [advanced-graphs, bfs, shortest-path]
relatedLessons: [a8-cycle-undirected, a8-bfs, a8-graph-representation, a5-queue]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get an undirected graph: n nodes, and m edges that join pairs of nodes. A cycle is a closed walk that repeats no node and no edge. Print the number of edges of the shortest cycle in the graph. This number is called the **girth**. If the graph has no cycle, print `-1`.

**Example 1**

- Input: `5 6`, then the edges `1 2`, `1 3`, `2 4`, `2 5`, `3 4`, `4 5`
- Output: `3`
- Why: the nodes 2, 4 and 5 form a triangle. The other cycles are 1–2–4–3 with 4 edges and 1–2–5–4–3 with 5 edges.

**Example 2** (an extra example)

- Input: `5 5`, then the edges `1 2`, `2 3`, `3 4`, `4 5`, `5 3`
- Output: `3`
- Why: the only cycle is 3–4–5. Nodes 1 and 2 are a tail that leads to it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2500 and 1 ≤ m ≤ 5000.
- There is at most one edge between two nodes.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The program is short. The hard part is to say why its answer is right, because one step in it computes numbers that are sometimes too large. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. List all cycles of Example 1 by hand.
3. Find a slow method that is certainly correct.
4. Look at the limits before you optimize. They are smaller than usual.

> [!HINT] Hint 1: a small nudge
> Fix one edge of a cycle and take it away. What is left of the cycle? Which of all cycles through this edge is the shortest one?

> [!HINT] Hint 2: the kind of tool you need
> What is left is a path between the two ends of the edge, and you want the shortest. In a graph where all edges count the same, a search with a queue finds shortest paths. Now ask whether one search can judge many edges at the same time.

> [!HINT] Hint 3: almost the whole plan
> Start a search at a node s and write down the distance of every node. When you see an edge between two known nodes u and v that the search did not use itself, then "distance of u + distance of v + 1" is the length of a closed walk through s. It may be longer than the cycle inside it. Do this from every node, and take the smallest number.

**Check yourself before revealing the walkthrough**

- [ ] I can give an example where one start gives a number that is larger than the shortest cycle
- [ ] I can explain why the minimum over all starts is still right
- [ ] My program prints `-1` for a tree, and never prints `2`
- [ ] I know roughly how many steps my program needs for n = 2500 and m = 5000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I need the length of a shortest cycle, counted in edges. Only the number, not the cycle itself?

**Interviewer:** Only the number.

**Me:** Can there be two edges between the same nodes, or an edge from a node to itself?

**Interviewer:** There is at most one edge between two nodes. Assume there are no loops.

**Me:** Then the smallest possible answer is 3. Is the graph connected?

**Interviewer:** It doesn't have to be.

**Me:** So I have to look everywhere. And the size?

**Interviewer:** 2500 nodes, 5000 edges.

**Me:** That's small. n times m is 12.5 million. So I can afford one search per node, perhaps even one per edge. Let me draw the example.

```mermaid title="Example 1: the triangle 2-4-5 is the shortest cycle"
flowchart LR
    A((1)) --- B((2))
    A --- C((3))
    B === D((4))
    B === E((5))
    C --- D
    D === E
```

**Me:** 2–4–5 has three edges, and nothing can be shorter. If I look from node 1, though, the triangle does not contain node 1. So the place where I start matters.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2500, m ≤ 5000 | One search costs at most n + 2m = 12,500 steps. A search per node is about 31 million steps, a search per edge about 62 million. Both fit in a second by the rough guide of 10^8 simple steps. |
| At most one edge between two nodes | There is no cycle of length 2. The edge to the parent can be recognised by the node number. |
| Time limit 1 s | Trying all paths is out: their number grows exponentially. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The graph can have several parts | I start from every node, not only from node 1. |
| No edge from a node to itself | The answer is at least 3 (or −1). The CSES statement only says "between each two nodes". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All edges have the same length | The length of a cycle is its number of edges. With weights, this method would be wrong. |

### Edge cases I will keep in mind

- No cycle: `4 3` / `1 2` / `2 3` / `3 4`. Answer −1.
- A triangle: the smallest cycle.
- The whole graph is one cycle: `5 5` / `1 2` / `2 3` / `3 4` / `4 5` / `5 1`. Answer 5.
- A tail that leads to the cycle: Example 2.
- Two parts with different cycles: `7 7` / `1 2` / `2 3` / `3 4` / `4 1` / `5 6` / `6 7` / `7 5`. Answer 3, from the second part.
- A long cycle with a shortcut: `6 7` / `1 2` / `2 3` / `3 4` / `4 5` / `5 6` / `6 1` / `1 4`. Answer 4.

## 4. Think out loud: from first idea to best solution

> "First: walk along all paths and see when I get back to the start. That's exponential. Second: a cycle is an edge plus a detour between its ends, so I look for the shortest detour of every edge. That's one search per edge, and here it would even pass. Third: one search per node can judge all edges at once. I have to be careful there, because it can also measure walks that are not cycles."

### Approach 1: Walk along every path (too slow)

#### What I say out loud

> "I start at a node, walk on without repeating a node, and whenever a neighbour is the start again, I have a cycle. I do this for every start and keep the smallest length."

#### Intuition

This is **backtracking**: go on as far as possible, take the last step back, try the next edge. To avoid finding each cycle from each of its nodes, I let the start be the smallest number on the cycle. So from start s only larger nodes may be used.

```mermaid title="The calls that start at node 2 in Example 1. Node 1 is smaller and not allowed"
flowchart TD
    A["2"] --> B["2 5"]
    A --> C["2 4"]
    B --> D["2 5 4: back to 2, cycle of 3"]
    D --> E["2 5 4 3: no way on"]
    C --> F["2 4 5: back to 2, cycle of 3"]
    C --> G["2 4 3: no way on"]
```

Notice that the triangle appears twice, once in each direction. Every cycle does.

#### Algorithm

1. For every node `start`: call `walk(start, start, 1)`.
2. `walk` marks its node u as used and looks at each neighbour v.
3. If v is the start and the path has at least three nodes, record its number of nodes. That is also the number of edges of the cycle.
4. If v is larger than the start and not used, go on from v.
5. At the end, unmark u.

#### Why it is correct

Every recorded path returns to its start over an edge and repeats no node, so it is a cycle. On the other hand, take any cycle and its smallest node. The program starts there at some point, and going around the cycle is one of the paths that it tries.

#### Dry run

Example 1. The calls from start 2 are in the picture. The row for each start sums up its calls.

| start | Calls of `walk` | Cycles recorded | best |
|---|---|---|---|
| 1 | 14 | 5, 4, 5, 4 | 4 |
| 2 | 7 | 3, 3 | 3 |
| 3 | 3 | none | 3 |
| 4 | 2 | none | 3 |
| 5 | 1 | none | 3 |

#### Java code

```java title="Approach 1: walk along every path (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[][] adj;
    static boolean[] onPath;
    static int best;                             // the shortest cycle found so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        adj = readGraph(in, n, m);
        onPath = new boolean[n + 1];
        best = Integer.MAX_VALUE;
        for (int start = 1; start <= n; start++) {
            walk(start, start, 1);
        }
        System.out.println(best == Integer.MAX_VALUE ? -1 : best);
    }

    /** The path from start to u has "count" nodes. Tries every way to go on. */
    static void walk(int start, int u, int count) {
        onPath[u] = true;
        for (int v : adj[u]) {
            if (v == start && count >= 3) {
                best = Math.min(best, count);    // back at the start: a cycle of count edges
            } else if (v > start && !onPath[v]) {
                walk(start, v, count + 1);       // start stays the smallest node of the cycle
            }
        }
        onPath[u] = false;                       // undo: other paths may use u again
    }

    /** Reads m edges. Returns, for every node, the array of its neighbours. */
    static int[][] readGraph(StreamTokenizer in, int n, int m) throws IOException {
        int[] a = new int[m], b = new int[m], degree = new int[n + 1];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            degree[a[i]]++;
            degree[b[i]]++;
        }
        int[][] adj = new int[n + 1][];
        for (int v = 0; v <= n; v++) {
            adj[v] = new int[degree[v]];
        }
        for (int i = 0; i < m; i++) {
            adj[a[i]][--degree[a[i]]] = b[i];
            adj[b[i]][--degree[b[i]]] = a[i];
        }
        return adj;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential.** In a graph where all k nodes are joined to each other, there are more than (k − 1)! paths. For k = 10 (45 edges) I counted 1,112,083 calls. The limits allow about 100 nodes that are all joined to each other (4950 edges).

#### Space complexity

**O(n + m)**: the neighbours of every node, and at most one nested call per node of the path. That can be 2500 calls, which my tests passed with default settings.

#### The bridge to the next approach

> "Most of these paths are long, and I only want a short one. Is there a way to ask directly for the shortest? I know a method for shortest paths from one node to another. But a cycle goes from a node to itself, and that distance is 0. So I cut the cycle open: I remove one of its edges. What remains is a path between two different nodes, and I can ask for the shortest one."

### Approach 2: Remove each edge and find the shortest detour

#### What I say out loud

> "For each edge a–b I forbid the edge and compute the distance from a to b. That distance plus one is the shortest cycle through this edge. The smallest value over all edges is the girth."

#### Intuition

```text
the cycle 2-4-5              without the edge 2-5

    2 ----- 4                    2 ----- 4
     \     /                            /
      \   /                            /
        5                             5

3 edges                      the detour from 2 to 5 has 2 edges
```

Notice that the detour is a normal path with two different ends. **Breadth-first search** (BFS) finds shortest paths when all edges count the same: it visits the nodes in order of their distance. See [[a8-bfs|BFS and DFS]] and [[cses-message-route|Message Route]].

#### Algorithm

1. For every edge a–b (each only once, with a < b):
2. Run a BFS from a that does not use this edge. Stop when b is reached.
3. If b was reached with distance d, then d + 1 is a candidate.
4. Print the smallest candidate, or −1.

#### Why it is correct

The shortest path from a to b repeats no node. It does not contain the edge a–b. So path plus edge is a cycle, and every candidate is the length of a real cycle. Now take a shortest cycle and any of its edges a–b. The rest of the cycle is a path from a to b without this edge, so the BFS finds a path that is at most as long. The candidate is at most the girth. Both together: the smallest candidate is the girth.

#### Dry run

Example 1, in the order in which the program takes the edges.

| Edge | Shortest detour | Candidate | best |
|---|---|---|---|
| 1–3 | 1, 2, 4, 3: 3 edges | 4 | 4 |
| 1–2 | 1, 3, 4, 2: 3 edges | 4 | 4 |
| 2–5 | 2, 4, 5: 2 edges | 3 | 3 |
| 2–4 | 2, 5, 4: 2 edges | 3 | 3 |
| 3–4 | 3, 1, 2, 4: 3 edges | 4 | 3 |
| 4–5 | 4, 2, 5: 2 edges | 3 | 3 |

Here each row is exact for its edge: no candidate is larger than the shortest cycle through that edge.

#### Java code

```java title="Approach 2: remove each edge, find the shortest detour"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        int[][] adj = readGraph(in, n, m);
        int[] dist = new int[n + 1], queue = new int[n];
        int best = Integer.MAX_VALUE;
        for (int a = 1; a <= n; a++) {
            for (int b : adj[a]) {
                if (a < b) {                     // look at every edge once
                    int detour = distanceWithoutEdge(adj, a, b, dist, queue);
                    if (detour != -1) {
                        best = Math.min(best, detour + 1);
                    }
                }
            }
        }
        System.out.println(best == Integer.MAX_VALUE ? -1 : best);
    }

    /** The length of the shortest path from a to b that does not use the edge a-b, or -1. */
    static int distanceWithoutEdge(int[][] adj, int a, int b, int[] dist, int[] queue) {
        Arrays.fill(dist, -1);
        dist[a] = 0;
        queue[0] = a;
        int head = 0, tail = 1;
        while (head < tail && dist[b] == -1) {
            int u = queue[head++];
            for (int v : adj[u]) {
                boolean removed = u == a && v == b;
                if (!removed && dist[v] == -1) {
                    dist[v] = dist[u] + 1;
                    queue[tail++] = v;
                }
            }
        }
        return dist[b];
    }

    /** Reads m edges. Returns, for every node, the array of its neighbours. */
    static int[][] readGraph(StreamTokenizer in, int n, int m) throws IOException {
        int[] a = new int[m], b = new int[m], degree = new int[n + 1];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            degree[a[i]]++;
            degree[b[i]]++;
        }
        int[][] adj = new int[n + 1][];
        for (int v = 0; v <= n; v++) {
            adj[v] = new int[degree[v]];
        }
        for (int i = 0; i < m; i++) {
            adj[a[i]][--degree[a[i]]] = b[i];
            adj[b[i]][--degree[b[i]]] = a[i];
        }
        return adj;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · (n + m))**: m searches, and each one takes at most n nodes from the queue and looks at each edge at most twice. The upper bound for the largest input is 5000 · (2500 + 10,000), about 62 million steps. In practice a search stops as soon as it reaches b. On a random graph with n = 2500 and m = 5000 I counted 14 million neighbours looked at. So this version fits the limits.

#### Space complexity

**O(n + m)**: the neighbour arrays, one distance array and one queue that are used again for every edge.

#### The bridge to the next approach

> "This would pass. Can I do with fewer searches? All edges at node a start their search at a. These searches differ only in the forbidden edge, and most of the distances are the same. So let me run a single search from a without forbidding anything. The search itself uses some edges, namely those that reach a new node. They form a tree. Every other edge joins two known nodes, and there I can read off a closed walk: down the tree to one end, over the edge, back up from the other end. One search then judges all edges, and there are only n starts."

### Approach 3: One search from every node (recommended)

#### What I say out loud

> "I run a BFS from every node s. When I look at an edge u–v, v is already known, and v is not the parent of u, then I take dist[u] + dist[v] + 1 as a candidate. A candidate can be too large when s is not on the cycle. It can't be too small. And when s is on a shortest cycle, the right value appears. So the minimum over all starts is exact. I also stop a search as soon as it can't beat the best value."

#### Intuition

The search from s gives every node a distance and a **parent**, the node from which it was reached. The edges to the parents form a tree. An edge outside of the tree closes a ring:

```text
start s on the cycle                start s outside of the cycle

        s                                   s
       / \                                  |
      a   b                                 w
      |   |                                / \
      u - v                               u - v

dist[u] = 2, dist[v] = 2             dist[u] = 2, dist[v] = 2
candidate 2 + 2 + 1 = 5              candidate 2 + 2 + 1 = 5
real cycle: s a u v b, length 5      real cycle: w u v, length 3
```

Both pictures give the same candidate. On the left, the two ways from s to u and to v have only s in common, so the closed walk is a cycle. On the right, both ways begin with the piece s–w. The walk goes over this piece twice, there and back, and 2 · 1 = 2 edges too many are counted.

So a candidate can be **larger than the cycle it contains**, by twice the length of the common piece. If you start at w instead, the common piece has length 0, and the candidate is exact.

#### Algorithm

1. For every node s: set all distances to −1, and dist[s] = 0. Put s into the queue.
2. Take the first node u from the queue.
3. If 2 · dist[u] + 1 is not smaller than `best`, stop this search.
4. For every neighbour v of u: if v is new, store its distance and parent and append it.
5. If v is known and not the parent of u, use dist[u] + dist[v] + 1 to improve `best`.
6. After all starts, print `best`, or −1 if there never was a candidate.

#### Why it is correct

**No candidate is smaller than the girth.** Let u–v be an edge that is not in the tree. Follow the tree ways from s to u and from s to v, and let w be the last node they have in common. From w on, the two ways share no node. So the way from w to u, the edge u–v, and the way from v back to w form a real cycle. Its length is dist[u] + dist[v] + 1 − 2 · dist[w]. That is at most the candidate. So the candidate is at least as large as the length of a real cycle, and that is at least the girth.

**From a node on a shortest cycle, the girth appears.** Let C be a shortest cycle with g edges, and let s be on C. The tree contains no cycle, so at least one edge u–v of C is not in the tree. Going around C, one way from s leads to u and the other leads to v, and together with u–v they have g edges. The BFS distances are at most as long as these ways. So dist[u] + dist[v] + 1 ≤ g. Because of the first part it cannot be smaller than g, so it is g.

**Both together:** the program tries every start, so also one on a shortest cycle. The minimum is the girth.

**The early stop loses nothing.** The queue delivers nodes with growing distance. Take an edge that is looked at from u, where v is known and not the parent. If dist[v] is at least dist[u], the candidate is at least 2 · dist[u] + 1. If dist[v] is smaller, then v was taken from the queue before u. At that time v looked at the same edge. Node u must have been known already, because otherwise v would be its parent. So the same candidate was counted then. New candidates from u on are therefore at least 2 · dist[u] + 1.

**The 30-second version to say to the interviewer:**

> "From a start s, a non-tree edge u–v gives the closed walk s to u, over the edge, and back from v. If the two tree ways share a beginning, the walk is longer than the cycle inside it, but there always is a cycle inside. So candidates are never too small. If s lies on a shortest cycle, some edge of that cycle is not in the tree, and BFS distances are at most the ways along the cycle. So the candidate is not larger than the girth. The minimum over all starts is exact."

#### Dry run

Example 1. "Looks at" lists only the events that change something.

| Start | u | dist[u] | Looks at | Result | best |
|---|---|---|---|---|---|
| 1 | 1 | 0 | 3, 2 | both new, distance 1 | – |
| 1 | 3 | 1 | 4 | new, distance 2 | – |
| 1 | 2 | 1 | 5, 4 | 5 is new; 4 is known: 1 + 2 + 1 | 4 |
| 1 | 4 | 2 | – | 2 · 2 + 1 = 5 ≥ 4, stop | 4 |
| 2 | 2 | 0 | 5, 4, 1 | all new, distance 1 | 4 |
| 2 | 5 | 1 | 4 | known: 1 + 1 + 1 | 3 |
| 2 | 4 | 1 | – | 2 · 1 + 1 = 3 ≥ 3, stop | 3 |

The starts 3, 4 and 5 stop in the same way at the first node with distance 1. The answer is 3.

Look at start 1. The triangle 2–4–5 does not contain node 1. The edge 4–5 would have given 2 + 2 + 1 = 5, not 3. Only a start on the triangle measures it correctly.

#### Java code

```java title="Approach 3: one search from every node (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        int[][] adj = readGraph(in, n, m);
        int[] dist = new int[n + 1], parent = new int[n + 1], queue = new int[n];
        int best = Integer.MAX_VALUE;            // the smallest candidate so far
        for (int s = 1; s <= n; s++) {
            Arrays.fill(dist, -1);
            dist[s] = 0;
            parent[s] = 0;                       // no node has the number 0
            queue[0] = s;
            int head = 0, tail = 1;
            while (head < tail) {
                int u = queue[head++];
                if (2 * dist[u] + 1 >= best) {
                    break;                       // nothing smaller can come from this start
                }
                for (int v : adj[u]) {
                    if (dist[v] == -1) {
                        dist[v] = dist[u] + 1;
                        parent[v] = u;
                        queue[tail++] = v;
                    } else if (v != parent[u]) {
                        best = Math.min(best, dist[u] + dist[v] + 1);
                    }
                }
            }
        }
        System.out.println(best == Integer.MAX_VALUE ? -1 : best);
    }

    /** Reads m edges. Returns, for every node, the array of its neighbours. */
    static int[][] readGraph(StreamTokenizer in, int n, int m) throws IOException {
        int[] a = new int[m], b = new int[m], degree = new int[n + 1];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            degree[a[i]]++;
            degree[b[i]]++;
        }
        int[][] adj = new int[n + 1][];
        for (int v = 0; v <= n; v++) {
            adj[v] = new int[degree[v]];
        }
        for (int i = 0; i < m; i++) {
            adj[a[i]][--degree[a[i]]] = b[i];
            adj[b[i]][--degree[b[i]]] = a[i];
        }
        return adj;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m))** in the worst case. There are n searches, each with at most n nodes and 2m neighbours. For the largest input that is at most 2500 · 12,500, about 31 million steps.

The early stop does not change this bound: a graph without cycles never has a candidate, so nothing stops. But it helps a lot when there is a short cycle. On the random graph from above I counted 11,497 neighbours instead of 24,465,110 without the stop.

#### Space complexity

**O(n + m)**: the neighbour arrays, plus three arrays of size n that are used again for every start.

## 5. Comparison table

n = nodes, m = edges. Nothing here is random, so both time columns agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every path (too slow) | exponential | exponential | O(n + m) |
| 2. Remove each edge | O(m · (n + m)) | O(m · (n + m)) | O(n + m) |
| 3. Search from every node (recommended) | O(n · (n + m)) | O(n · (n + m)) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every path | Direct; good for testing | Hopeless beyond small graphs | Never for the real input |
| 2. Remove each edge | Every value is a real cycle, so the proof is short; can print the cycle; works with weights if you replace the search | One search per edge | You must print the cycle, or you are not sure about the proof of Approach 3 |
| 3. Search from every node | Fewest searches; the early stop is one line | Needs the argument about walks that are too long | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with its proof. Without the proof it looks like a guess, because a single search does give wrong numbers.

**If the proof does not come to you,** give Approach 2. With these limits it costs at most about twice as many steps, and its proof has two sentences. A correct program that you can explain is better than a faster one that you cannot.

**Is it optimal?** It is the standard exact method for sparse graphs. For dense graphs there are methods based on fast matrix multiplication, but they are not something to write in an interview. Here m is at most 5000, and 31 million steps are enough.

**When to stop:** after the early stop. It is one line, and it is safe.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the neighbours in arrays, because I walk through them thousands of times. I count the degrees first, then fill."

> "Per start I reset only the distances. The parent is overwritten whenever a node is reached."

> "The start gets the parent 0, and no node has the number 0."

> "`v != parent[u]` prevents a wrong answer of 2. Without it, going over an edge and straight back would count as a cycle."

### Testing out loud

**Normal case, Example 1:** start 1 gives 4, start 2 gives 3. The answer is 3. Correct.

**No cycle, a path of four nodes:** each start reaches all others, and every known neighbour is a parent. No candidate. Output −1. Correct.

**Triangle:** start 1 gives distance 1 to 3 and 2. Node 3 sees 2, which is known and not its parent: 1 + 1 + 1 = 3. The starts 2 and 3 stop at their first neighbour. Output 3. Correct.

**One cycle of five nodes:** from 1, nodes 5 and 2 have distance 1, nodes 4 and 3 have distance 2. Node 4 sees 3: 2 + 2 + 1 = 5. All other starts stop at distance 2, because 2 · 2 + 1 = 5. Output 5. Correct.

**Tail, Example 2:** start 1 gives 3 + 3 + 1 = 7. Start 2 gives 5. Start 3 gives 3. This is the picture with the common piece: it has length 2, then 1, then 0. Output 3. Correct.

**Two parts:** the starts 1 to 4 give 4. Start 5 gives 3. Output 3. Correct.

**Long cycle with a shortcut:** from 1, nodes 4, 6 and 2 have distance 1. Node 6 sees 5, which was reached from 4: 1 + 2 + 1 = 4. That is the cycle 1–4–5–6. Output 4. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Only the number; no double edges; several parts |
| Edge removal | 6 min | Cut the cycle open, shortest detour, count the steps |
| One search per node | 10 min | Candidate, picture with the common piece, proof |
| Code | 10 min | Neighbours, BFS, parent |
| Trace | 6 min | Example 2, three starts |
| Early stop | 3 min | Why nothing is lost |
| Follow-ups | 7 min | Printing the cycle, weights |

**Where the time should go:** the picture with s, w, u and v. It explains the mistake and the proof at the same time.

**If you get stuck:**

1. Say the edge removal. It is a complete answer for these limits.
2. If a single search gives a number that is too large, draw where the start lies.
3. If you doubt the proof, split it: can a candidate be too small? Does the right one appear?
4. If the code prints 2, look at the parent test.

## 9. Interviewer challenges

### About correctness

#### Your candidate can be larger than the cycle. Why is the result right?

**What they are testing:** whether you know the weak point of the method.

**How to reason:** two separate claims. Never too small, and at least once exact.

**What I say:** "Each candidate is a closed walk that contains a real cycle of at most this length. So no candidate is below the girth. For the other side I look at a start on a shortest cycle. One edge of that cycle is not in the search tree, and the distances of its ends are at most the ways along the cycle. So this candidate is not above the girth."

**Nuance:** the smallest candidate of one start s is never larger than the shortest cycle through s, by the same argument. It can even be smaller. Say that s lies on a ring of eight nodes and has one more edge to a node of a triangle. The other two triangle nodes have distance 2, so the search from s finds 2 + 2 + 1 = 5, but the shortest cycle through s has length 8. So do not read it as "the shortest cycle through s".

#### Why BFS? A depth-first search also finds every edge that closes a cycle.

**What they are testing:** whether you know that detecting is easier than measuring.

**How to reason:** in a depth-first search, a depth is the length of one path, not the shortest one.

**What I say:** "A depth-first search can take a long way to a node. Then the difference of the depths measures the ring along that long way. For the edges 4–5, 1–5, 1–2, 2–3, 2–4, 1–3 a depth-first search from 1 that uses depth differences gave me 4, but 1–2–3 is a triangle."

**Nuance:** for the question "is there any cycle" a depth-first search is perfect: [[cses-round-trip|Round Trip]].

### About the code

#### Is the early stop safe? The next node could see a smaller candidate.

**What they are testing:** whether you can defend an optimization.

**How to reason:** ask how small a new candidate from the current node can be.

**What I say:** "A new edge from u leads to a node with at least the same distance. Edges to nearer nodes were looked at from the other side before. So a new candidate is at least two times dist[u] plus one, and distances only grow in the queue."

**Nuance:** an off-by-one here is dangerous. With `2 * dist[u] + 2 >= best`, the graph with a square and a separate triangle prints 4 instead of 3.

#### How many steps does your program make for the largest input?

**What they are testing:** whether you connect the bound with the limits.

**How to reason:** searches times cost of a search.

**What I say:** "2500 searches, each with at most 2500 nodes and 10,000 neighbour entries. That's about 31 million. By the rough rule of 10^8 simple steps per second it fits."

**Nuance:** resetting the distances costs another n per start. That is included in the 2500 nodes.

## 10. Follow-up questions the interviewer might ask

**"Print the cycle as well."**
Use Approach 2: the path from the BFS plus the removed edge is a simple cycle. O(m · (n + m)) time, O(n + m) memory. With Approach 3 you can also remember the start and the edge of the best candidate, and climb the parents after repeating that one search. For the best candidate the common piece has length 0, so the result is a cycle.

**"The edges have positive weights."**
Remove each edge and run Dijkstra's algorithm instead of BFS: O(m · (n + m) log n) with a heap. See [[a8-dijkstra|Dijkstra]].

**"The edges are directed."**
For every node s, find the shortest way from s back to s by BFS over the directions. No parent test: two edges in opposite directions are a cycle of length 2. O(n · (n + m)).

**"What is the shortest cycle through one given node s?"**
For each neighbour b of s, run a BFS from s to b without the edge s–b. O(deg(s) · (n + m)). A single search is not enough with the simple candidate, as the challenge above shows. It can be done with one BFS if every node also stores through which neighbour of s it was reached: count only edges between different branches. O(n + m).

**"Can you save half of the work?"**
After the search from s, all cycles through s are covered. So s can be removed from the graph before the next start. The bound stays the same.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **One start is enough.** Only if the start lies on a shortest cycle. From node 1, Example 2 gives 7.
- **The first closed ring is the shortest.** In Example 1 the first candidate is 4, the answer is 3.
- **Depth-first search with depth differences.** It measures along the search path, not along shortest paths.
- **"The numbers are wrong, so the method is wrong."** Too large is allowed. Too small would be a bug.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Counting the edge to the parent
> Without `v != parent[u]`, Example 1 prints `2`. An edge walked there and back is not a cycle.

> [!MISTAKE] Not forbidding the edge in Approach 2
> The shortest way from a to b is then the edge itself. Example 1 prints `2`.

- **Printing the start value:** for a path of four nodes, the program prints `2147483647` instead of `-1`.
- **Stopping at the first candidate:** Example 1 prints `4`.
- **Stopping one step too early:** the square with a separate triangle prints `4` instead of `3`.
- **Forgetting to reset the distances:** the next search finds everything "known". Fill the array for each start.

## 12. Pattern recognition

**The pattern:** shortest closed structures by cutting them open. Remove an edge, or fix a start, and a cycle becomes a shortest path problem. Then take the minimum over all choices.

**Signals in the problem statement:**

- "Shortest cycle", "smallest ring", no weights: BFS.
- n in the low thousands and a sparse graph: a search from every node is planned for.
- "At most one edge between two nodes": the parent can be recognised by its number.

**Related problems in this list:**

- [[cses-round-trip|Round Trip]]: any cycle, in linear time.
- [[cses-message-route|Message Route]]: the shortest path search that is used here n times.
- [[cses-fixed-length-walk-queries|Fixed Length Walk Queries]]: also a search from every node, with the same limits.
- [[cses-building-teams|Building Teams]]: asks whether a cycle of odd length exists.

**Takeaway:** a method may produce values that are too large, as long as none is too small and the right one is among them.

## 13. 60-second revision card

**Key insight:** in a BFS from s, an edge u–v outside of the tree gives a closed walk of length dist[u] + dist[v] + 1. It contains a cycle that is at most that long, and it is exact when s lies on a shortest cycle.

**Invariant:** `best` is never smaller than the girth. After a search from a node on a shortest cycle, it is equal to it.

**Complexity:** O(n · (n + m)) time, about 31 million steps here. O(n + m) memory.

**Code skeleton:**

```java title="Girth: a BFS from every node"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        List<List<Integer>> adj = new ArrayList<>();
        for (int v = 0; v <= n; v++) adj.add(new ArrayList<>());
        while (m-- > 0) {
            int a = in.nextInt(), b = in.nextInt();
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
        int[] dist = new int[n + 1], parent = new int[n + 1], queue = new int[n];
        int best = Integer.MAX_VALUE;
        for (int s = 1; s <= n; s++) {
            Arrays.fill(dist, -1);
            dist[s] = 0;
            parent[s] = 0;
            queue[0] = s;
            for (int head = 0, tail = 1; head < tail; head++) {
                int u = queue[head];
                if (2 * dist[u] + 1 >= best) break;
                for (int v : adj.get(u)) {
                    if (dist[v] == -1) {
                        dist[v] = dist[u] + 1;
                        parent[v] = u;
                        queue[tail++] = v;
                    } else if (v != parent[u]) {
                        best = Math.min(best, dist[u] + dist[v] + 1);
                    }
                }
            }
        }
        System.out.println(best == Integer.MAX_VALUE ? -1 : best);
    }
}
```

**Main traps:**

- Skip the parent, or you print 2.
- Start from every node, also because the graph can have several parts.
- Print −1 when there was no candidate.
- The early stop is `2 * dist[u] + 1 >= best`, not one less.

**What to say in one breath:** "A search from every node. Every edge between two known nodes that is not the parent edge gives dist u plus dist v plus one. That can be too large if both ways share a beginning, but it's never too small, and it's exact when I start on a shortest cycle. So the minimum over all starts is the girth. n searches, 31 million steps."
