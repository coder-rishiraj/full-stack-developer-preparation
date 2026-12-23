---
problemId: nc-redundant-connection
title: Redundant Connection
source: neetcode
sourceUrl: https://leetcode.com/problems/redundant-connection/
difficulty: medium
patterns: [graphs, union-find, dfs]
relatedLessons: [a8-union-find, a8-cycle-undirected, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A **tree** is a graph in which all nodes are connected and which has no cycle. Somebody took a tree with the nodes 1 to n and added one more edge between two nodes that had no edge between them. You get all n edges in one list, in any order. Find an edge that can be removed so that a tree is left. If several edges would work, return the one that comes last in the list.

**Example 1**

- Input: `edges = [[1, 2], [1, 3], [2, 3]]`
- Output: `[2, 3]`
- Why: the three edges form a triangle. Without any one of them, the other two still connect all nodes. `[2, 3]` is the last one in the list.

**Example 2**

- Input: `edges = [[1, 2], [2, 3], [3, 4], [1, 4], [1, 5]]`
- Output: `[1, 4]`
- Why: `[1, 5]` comes last, but node 5 has no other edge, so it must stay. The edge before it, `[1, 4]`, can go: 1 and 4 are still connected over 2 and 3.

**What the problem statement guarantees**

- n = `edges.length`, and 3 ≤ n ≤ 1000.
- Every edge is `[a, b]` with 1 ≤ a < b ≤ n.
- There are no repeated edges.
- The graph is connected.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. The part that needs thought is the word "last".

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw Example 2. Mark all edges that could be removed, and all edges that must stay. What do the first ones have in common?
3. Write the same five edges in another order. Does the answer change? Do the marks change?
4. Say a first solution that is certainly correct, and count its steps for 1000 edges.
5. Write the code, and test it with an input where the answer is not the last edge.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Build the graph edge by edge, in the order of the list. For most edges, the two ends were not connected before. For exactly one edge, something is different. What is it?

> [!HINT] Hint 2: the kind of tool you need
> You need to ask "are these two nodes connected already?" before you add an edge. A search can answer it. A structure that keeps groups and merges them can answer it faster.

> [!HINT] Hint 3: almost the whole plan
> Use union-find. Every node starts as its own group. For each edge, find the representatives of both ends. If they differ, merge the groups. If they are equal, return this edge. Then convince yourself that this is also the last removable edge of the list.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives `[1, 4]` and not `[1, 5]`
- [ ] I can say exactly which edges are removable
- [ ] I can explain why the first edge that closes a cycle is the last removable one
- [ ] My arrays have a place for node n
- [ ] I know why n is the number of edges and the number of nodes

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get the edges of a graph that is a tree plus one edge. I return an edge whose removal leaves a tree. Does it have to be the edge that was really added?

**Interviewer:** How would you know which one that was?

**Me:** I can't. In a triangle, each of the three could be the added one. So any removable edge would be right, and you make the answer unique with "the last one in the list".

**Interviewer:** Exactly.

**Me:** The number of nodes isn't given. A tree with n nodes has n − 1 edges, and one was added. So the number of nodes is the length of the list. Right?

**Interviewer:** Right.

**Me:** Then let me draw the second example and look at which edges can go.

```text
   5 --- 1 --- 2         on the cycle:      1-2, 2-3, 3-4, 1-4
         |     |         not on the cycle:  1-5
         4 --- 3
```

**Me:** If I remove 1–5, node 5 is cut off. If I remove any edge of the square, I can walk around the other way. So the removable edges are exactly the edges of the cycle. And there's only one cycle, because a tree has none, and one new edge makes one.

**Interviewer:** So what is the answer, in one sentence?

**Me:** The last edge of the list that lies on the cycle. In the list I see 1–5 last, that's not on the cycle, and before it 1–4. So `[1, 4]`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n = `edges.length`, 3 ≤ n ≤ 1000 | The number of nodes is known without a scan. Even one search per edge, about 10^6 steps, is fast enough. |
| 1 ≤ a < b ≤ n | Nodes start at 1: arrays need n + 1 places. No edge from a node to itself. |
| No repeated edges | The cycle has at least three nodes. A search may skip "the node I came from" without missing a double edge. |
| The graph is connected | With n nodes and n edges, there is exactly one cycle. So an answer always exists. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any removable edge is right in principle, and the last one in the list is wanted | I must connect "last in the list" with my algorithm, and not only find some cycle edge. |
| The number of nodes is the number of edges | I take n from `edges.length`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array must not be changed | Nothing allows it. I return a copy of the edge, so the caller can't change its own list through my answer. |
| For an input that breaks the promise, an exception is fine | The code needs some statement after the loop. It is never reached for valid inputs. |

### Edge cases I will keep in mind

- The smallest graph, a triangle: `[[1, 2], [1, 3], [2, 3]]`.
- The triangle in another order: `[[1, 3], [2, 3], [1, 2]]`.
- The cycle is complete early, and a tail follows: `[[1, 2], [1, 3], [2, 3], [3, 4], [4, 5], [5, 6]]`.
- Separate pieces grow together, and everything is on the cycle: `[[1, 2], [3, 4], [5, 6], [2, 3], [4, 5], [1, 6]]`.
- The largest size: one ring with 1000 nodes.

## 4. Think out loud: from first idea to best solution

> "The definition gives me a first solution: remove an edge and check. That's one search per edge. Then I turn it around: I add the edges one by one and ask whether an edge is needed at this moment. That's still a search per edge, but over a graph without a cycle. At last I replace the search by groups."

### Approach 1: Remove each edge, starting with the last

#### What I say out loud

> "I take the statement literally. I try the last edge first: leave it out, and search from node 1. If all nodes are still reached, it's the answer. If not, I put it back and try the edge before it. The first success is automatically the last removable edge."

#### Intuition

After removing one edge, n − 1 edges are left. A connected graph with n nodes and n − 1 edges is always a tree. So I don't have to look for cycles. I only check that everything is connected. [[nc-graph-valid-tree|Graph Valid Tree]] has the proof of this rule.

The order of the attempts does the rest. "The last one in the list" means: go through the list from the back, and stop at the first edge that works.

#### Algorithm

1. For `skip` from the last index down to 0:
   - build neighbour lists from all edges except `edges[skip]`;
   - search from node 1 and count the reached nodes;
   - if all n nodes are reached, return `edges[skip]`.

#### Why it is correct

If all nodes are reached, the remaining n − 1 edges form a connected graph, which is a tree. So the edge is a valid answer. All edges after it were tried before and failed, because they cut something off. So it is the last valid one. An answer is always found, since the edges of the cycle are removable.

#### Dry run

Example 2: `[[1, 2], [2, 3], [3, 4], [1, 4], [1, 5]]`

| Left out | Nodes reached from 1, in order | All 5? | Decision |
|---|---|---|---|
| [1, 5] | 1, 2, 4, 3 | no | node 5 is cut off, put it back |
| [1, 4] | 1, 2, 5, 3, 4 | yes | return `[1, 4]` |

Without `[1, 4]`, node 4 is still reached, only later: over 2 and 3.

#### Java code

```java title="Approach 1: remove each edge, starting with the last"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[] findRedundantConnection(int[][] edges) {
        for (int skip = edges.length - 1; skip >= 0; skip--) {     // from the last edge backwards
            if (connectedWithout(edges, skip)) return edges[skip].clone();
        }
        throw new IllegalArgumentException("every edge is needed");
    }

    /** Do the other edges still connect all nodes? */
    private static boolean connectedWithout(int[][] edges, int skip) {
        int n = edges.length;
        List<List<Integer>> adj = new ArrayList<>();
        for (int node = 0; node <= n; node++) adj.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            if (i == skip) continue;
            adj.get(edges[i][0]).add(edges[i][1]);
            adj.get(edges[i][1]).add(edges[i][0]);
        }
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int reached = 0;
        queue[reached++] = 1;                          // start in node 1
        seen[1] = true;
        for (int i = 0; i < reached; i++) {
            for (int next : adj.get(queue[i])) {
                if (!seen[next]) {
                    seen[next] = true;
                    queue[reached++] = next;
                }
            }
        }
        return reached == n;
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes and also of edges. One attempt builds the lists and searches in O(n). There are up to n attempts.

The worst case is a triangle at the start of the list and a long tail behind it. For n = 1000 the tail edges fail one after the other. I counted 998 searches, which reach 500,497 nodes together. By the rough guide of 10^8 simple steps per second, that is a small fraction of a second.

#### Space complexity

**O(n)**: the neighbour lists with 2(n − 1) entries, the marks and the queue. They are built again for each attempt, so only one set exists at a time.

#### The bridge to the next approach

> "This is fast enough for 1000 nodes. But each search starts from zero, and most of the graph is the same as before. Let me look at the edges in the order of the list instead. While I build the graph, each new edge either connects two parts that were separate, or it doesn't. If its ends were connected before, it closes the cycle. So I need no attempts. I ask one question before each edge."

### Approach 2: Search before adding each edge

#### What I say out loud

> "I start with no edges and add them in order. Before I add `[a, b]`, I check whether I can already walk from a to b. If yes, this edge closes the cycle, and I return it. The graph has no cycle until then, so my search needs no marks. It only must not turn around."

#### Intuition

Why is the first edge that closes a cycle the **last** cycle edge of the list? This is the heart of the problem.

There is only one cycle in the whole graph. While I add edges in the order of the list, the cycle is complete at one moment: when its last edge arrives. Before that moment, at least one cycle edge is missing, so no cycle exists, and no edge can find its ends connected. At that moment, all other cycle edges are there. They form a path between the two ends of the last one. So the search says "yes" for exactly this edge.

```text
list:      1-2     2-3     3-4     1-4     1-5
cycle:     yes     yes     yes     yes     no
                                    ^
                                    the 4th and last cycle edge:
                                    here the search finds 1 -> 2 -> 3 -> 4
```

Notice that 1–5 comes later in the list. It is no cycle edge, so it cannot be the answer. My loop never even looks at it.

For the search I use recursion. The graph so far is a **forest**, which means one or more trees without any cycle. In a tree, the only way to come back to a node is to turn around. So it is enough to remember the node I came from.

#### Algorithm

1. Start with empty neighbour lists.
2. For each edge `[a, b]` in order:
   - if `reaches(a, b)`, return the edge;
   - otherwise add it to both lists.

`reaches(node, target, from)`: return `true` if `node` is the target. Otherwise ask the same question for each neighbour except `from`. If no neighbour says yes, return `false`.

#### Why it is correct

- **What a call promises.** `reaches(node, target, from)` says whether the target can be reached from `node` without going back to `from`. In a forest, the parts behind different neighbours are separate, so I may ask each neighbour on its own.
- **It ends.** Without a cycle and without turning around, no node is visited twice.
- **The right edge.** The returned edge closes the only cycle. As shown above, that is the last cycle edge of the list. Cycle edges are the removable ones, so it is the last removable edge.

#### Dry run

Example 2. The last column shows which nodes the search visits.

| Edge | Question | Calls | Answer |
|---|---|---|---|
| [1, 2] | 1 → 2? | 1 | no, add it |
| [2, 3] | 2 → 3? | 2, 1 | no, add it |
| [3, 4] | 3 → 4? | 3, 2, 1 | no, add it |
| [1, 4] | 1 → 4? | 1, 2, 3, 4 | yes, return `[1, 4]` |

The calls for the last two edges, as trees:

```mermaid title="The calls for the edges [3, 4] and [1, 4]"
flowchart TD
    subgraph no["edge 3-4: is there a way from 3 to 4?"]
        N3["reaches(3, 4)"] --> N2["reaches(2, 4), from 3"]
        N2 --> N1["reaches(1, 4), from 2"]
        N1 --> NF["false: only neighbour is 2"]
    end
    subgraph yes["edge 1-4: is there a way from 1 to 4?"]
        Y1["reaches(1, 4)"] --> Y2["reaches(2, 4), from 1"]
        Y2 --> Y3["reaches(3, 4), from 2"]
        Y3 --> Y4["reaches(4, 4), from 3: true"]
    end
```

Look at the left side. In node 1, the only neighbour is 2, and that is where the call came from. So it returns `false`, and the calls for 2 and 3 return `false` as well. Nothing has to be undone, because the search leaves no marks behind.

#### Java code

```java title="Approach 2: search before adding each edge"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[] findRedundantConnection(int[][] edges) {
        List<List<Integer>> adj = new ArrayList<>();
        for (int node = 0; node <= edges.length; node++) adj.add(new ArrayList<>());
        for (int[] edge : edges) {
            int a = edge[0], b = edge[1];
            if (reaches(adj, a, b, 0)) return edge.clone();        // a path exists already
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
        throw new IllegalArgumentException("no edge closes a cycle");
    }

    /** Is there a path from node to target that does not go back to "from"? The graph has no cycle yet. */
    private static boolean reaches(List<List<Integer>> adj, int node, int target, int from) {
        if (node == target) return true;
        for (int next : adj.get(node)) {
            if (next != from && reaches(adj, next, target, node)) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n²)**. One search visits at most all nodes of one tree, up to n. There are up to n edges.

The worst case is a long path. For a ring with 1000 nodes, given in order, I counted 500,500 calls, which is 1 + 2 + … + 1000. For a cycle at the start of the list, it stops early: a triangle in front costs only 6 calls. So the bad cases of Approach 1 are good ones here, and the other way round.

#### Space complexity

**O(n)**: the neighbour lists, and the recursion. On the ring with 1000 nodes, the last search is 1000 calls deep. That worked in my tests with Java 17 and the default stack. For 100,000 nodes I would not rely on it.

#### The bridge to the next approach

> "Look at the searches for the path: 1, then 2 and 1, then 3, 2 and 1. I walk the same nodes again and again. And what do I learn? Only yes or no: are these two in the same tree? I don't need the way itself. So I can store groups. Each node knows a representative of its group, and I compare two representatives. When an edge joins two groups, I merge them. That's union-find."

### Approach 3: Union-find (recommended)

#### What I say out loud

> "Every node starts as its own group. For each edge, I find the roots of both ends. If they differ, the edge connects two groups, and I merge them. If they are the same, there's a path between the ends already. So this edge closes the cycle, and I return it. The graph has only one cycle, so this is its last edge in the list."

#### Intuition

**Union-find** stores groups as small trees of parent pointers. The node at the top is the **root**, and it represents the group. `find` walks up to the root. A merge lets one root point to the other. Two rules keep the walks short: the smaller tree goes below the larger one, and each walk shortens its own path. [[cses-road-construction|Road Construction]] builds all of this up step by step, and the lesson is [[a8-union-find|Union-Find]].

What is special here is what I look for. Usually, an edge inside a group is the boring case, and it is skipped. Here, it is the answer.

You can also see it by counting. There are n groups at the start and one at the end, so exactly n − 1 edges merge something. There are n edges. So exactly one edge merges nothing, and that is the one I return.

#### Algorithm

1. `parent[node] = node` and `size[node] = 1` for the nodes 1 to n.
2. For each edge `[a, b]` in the order of the list:
   - find the roots of a and b;
   - if they are equal, return the edge;
   - otherwise let the root of the smaller tree point to the other root, and add the sizes.

#### Why it is correct

**Invariant:** before each edge, two nodes have the same root exactly when a path of earlier edges connects them. Up to this point, these edges contain no cycle.

- Different roots: the edge connects two separate trees. That can't close a cycle, and the merge keeps the invariant.
- Same root: there is a path between the ends, and with this edge it becomes a cycle. All edges of this cycle are in the list up to here, and this edge is the last of them.
- The graph has only one cycle, and the removable edges are exactly its edges. So no later edge is removable, and this is the answer.

**The 30-second version to say to the interviewer:**

> "A tree plus one edge has exactly one cycle, and I can remove exactly the edges of this cycle. So I want the cycle edge that comes last in the list. I add the edges in order with union-find. As long as a cycle edge is missing, no cycle exists, and each edge joins two different groups. When the last cycle edge arrives, its ends are already in the same group. So the first edge that merges nothing is the answer. It's almost linear."

#### Dry run

Example 2.

| Edge | Roots | What happens | parent of 1 … 5 | size of the group |
|---|---|---|---|---|
| start | | | 1 2 3 4 5 | |
| [1, 2] | 1, 2 | sizes 1 and 1: 2 goes below 1 | 1 1 3 4 5 | 2 |
| [2, 3] | 1, 3 | sizes 2 and 1: 3 goes below 1 | 1 1 1 4 5 | 3 |
| [3, 4] | 1, 4 | sizes 3 and 1: 4 goes below 1 | 1 1 1 1 5 | 4 |
| [1, 4] | 1, 1 | same root: return `[1, 4]` | unchanged | |

The edge `[1, 5]` is never read. The path in the graph is 1–2–3–4, but in the parent tree all nodes are directly below 1. The tree of parents does not look like the graph, and it doesn't have to.

#### Java code

```java title="Approach 3: union-find (recommended)"
class Solution {
    public int[] findRedundantConnection(int[][] edges) {
        int n = edges.length;                          // a tree has n - 1 edges, one was added
        int[] parent = new int[n + 1];
        int[] size = new int[n + 1];
        for (int node = 1; node <= n; node++) {
            parent[node] = node;
            size[node] = 1;
        }
        for (int[] edge : edges) {
            int a = find(parent, edge[0]);
            int b = find(parent, edge[1]);
            if (a == b) return edge.clone();           // both ends are connected already: cycle
            if (size[a] < size[b]) {
                int t = a;
                a = b;
                b = t;
            }
            parent[b] = a;
            size[a] += size[b];
        }
        throw new IllegalArgumentException("no edge closes a cycle");
    }

    private static int find(int[] parent, int node) {
        while (parent[node] != node) {
            parent[node] = parent[parent[node]];
            node = parent[node];
        }
        return node;
    }
}
```

#### Time complexity

**O(n · α(n))**, where α is the inverse Ackermann function, at most 4 in practice. The setup takes n steps. Each edge needs two calls of `find` and at most one merge. The bound is amortised, so it holds for all calls together. A single `find` takes at most log₂ n steps, here 9, because of the merge by size.

For n = 1000 that is a few thousand steps instead of half a million.

#### Space complexity

**O(n)**: two arrays with n + 1 numbers. No neighbour lists and no recursion.

#### The bridge to the alternative

> "This answers the question. But it doesn't show me the cycle, only its last edge. If I'm asked 'which edges could I remove, all of them?', I need another idea. The nodes that are not on the cycle hang on it like branches. I can cut them off from the outside."

### Alternative: Cut off the leaves until only the cycle is left

This version is strictly linear, and it finds all removable edges. It needs the whole list before it starts.

#### What I say out loud

> "A node with only one edge can't be on a cycle, so I remove it. Then its neighbour may have only one edge left, and I remove that too. When no such node is left, I have the cycle. Then I go through the list from the back and take the first edge between two nodes of the cycle."

#### Intuition

The number of edges at a node is its **degree**. A node with degree 1 is a **leaf**. On a cycle, every node has at least two edges, one to each side. So a leaf is never on the cycle. If I remove leaves again and again, all branches disappear, from their tips to the cycle. The cycle nodes always keep their two cycle edges, so they stay.

```text
   1 --- 2           1 --- 2           1 --- 2           1 --- 2
   |   /             |   /             |   /             |   /
   3 --- 4 --- 5     3 --- 4 --- 5     3 --- 4           3
               |
               6

   remove 6          remove 5          remove 4          done
```

This is the graph with the early triangle from my edge cases. After 6 is gone, 5 has become a leaf, and then 4. Node 3 had three edges. It loses one and stops at two.

#### Algorithm

1. Build the neighbour lists and the degrees. Put all nodes with degree 1 into a list.
2. Take each node from this list and mark it as removed. Lower the degree of its neighbours that are still there. A neighbour that reaches degree 1 is added to the list.
3. Go through the edges from the last to the first. Return the first one whose two ends were not removed.

#### Why it is correct

- **Cycle nodes stay.** Suppose a cycle node is the first one that is removed. At that moment both of its cycle neighbours are still there, so its degree is at least 2. But only nodes with degree 1 are removed. So this can't happen.
- **All others go.** Suppose some nodes outside the cycle were left at the end. Everything that is left is still connected, because removing a leaf never cuts a graph apart. Every node left has degree 2 or more. Take one that is outside the cycle and walk away from the cycle, never turning around. The walk can't end at a leaf, so it must return to a visited node some day. That would be a second cycle, and there is only one.
- **The edges between the remaining nodes are the cycle edges.** An additional edge between two cycle nodes would make a second cycle.

So step 3 returns the last cycle edge of the list.

#### Dry run

Example 2.

| Step | Removed | Degrees of 1 … 5 | Leaves waiting |
|---|---|---|---|
| start | | 3 2 2 2 1 | 5 |
| take 5 | 5 | 2 2 2 2 1 | none |

The nodes 1, 2, 3 and 4 are left. From the back of the list: `[1, 5]` has a removed end, skip it. `[1, 4]` has two remaining ends. Return `[1, 4]`.

#### Java code

```java title="Alternative: cut off the leaves until only the cycle is left"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[] findRedundantConnection(int[][] edges) {
        int n = edges.length;
        List<List<Integer>> adj = new ArrayList<>();
        for (int node = 0; node <= n; node++) adj.add(new ArrayList<>());
        for (int[] edge : edges) {
            adj.get(edge[0]).add(edge[1]);
            adj.get(edge[1]).add(edge[0]);
        }

        int[] degree = new int[n + 1];                 // edges that are still there
        int[] leaves = new int[n];
        int count = 0;
        for (int node = 1; node <= n; node++) {
            degree[node] = adj.get(node).size();
            if (degree[node] == 1) leaves[count++] = node;
        }
        boolean[] removed = new boolean[n + 1];
        for (int i = 0; i < count; i++) {
            int leaf = leaves[i];
            removed[leaf] = true;
            for (int next : adj.get(leaf)) {
                if (!removed[next] && --degree[next] == 1) leaves[count++] = next;
            }
        }

        for (int i = n - 1; i >= 0; i--) {             // the last edge between two cycle nodes
            if (!removed[edges[i][0]] && !removed[edges[i][1]]) return edges[i].clone();
        }
        throw new IllegalArgumentException("the graph has no cycle");
    }
}
```

#### Time complexity

**O(n)**. Each node is removed at most once, and then its list is read once. All lists together have 2n entries. The last loop reads at most n edges.

#### Space complexity

**O(n)**: the neighbour lists with 2n entries, and three arrays.

## 5. Comparison table

n = number of nodes = number of edges, at most 1000. α is the inverse Ackermann function, at most 4 in practice. Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Remove each edge, starting with the last | O(n²) | O(n²) | O(n) |
| 2. Search before adding each edge | O(n²) | O(n²) | O(n), with up to n nested calls |
| 3. Union-find | O(n · α(n)) | O(n · α(n)) | O(n) |
| Alt. Cut off the leaves | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Remove each edge, starting with the last | Follows the statement word by word; no proof about "last" needed | A full search per attempt | To test the others; as a safe first answer |
| 2. Search before adding each edge | Leads to the main insight; can also print the cycle | Walks the same paths again; deep recursion | Small graphs |
| 3. Union-find | Short, no neighbour lists, works while edges arrive | Tells only one edge, not the whole cycle | The answer |
| Alt. Cut off the leaves | Strictly linear; gives all removable edges | Needs all edges first; more code | "Show me every edge that could be removed" |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code is short, but the reason why the first closing edge is the last removable one must come with it.

**Is it optimal?** Up to the factor α(n), yes. In the worst case, a correct algorithm must look at essentially all edges: any edge at the end of the list could be the one that closes the cycle. So there is an Ω(n) lower bound. The alternative reaches it exactly. For n ≤ 1000 you would not notice the difference.

**When another one is better in practice:** cut off the leaves if you need the whole cycle.

**When to stop:** after union-find and the argument about "last". A nicer cycle search gives no extra points here.

## 7. Interview script: code it and test it

### What I say while coding

> "n is the number of edges. A tree has n − 1 edges, one was added, so there are also n nodes. They start at 1, so I need n + 1 places."

> "For each edge I look up both roots first. The check for equal roots comes before the merge. If I merged first, the roots would always be equal."

> "I return a clone of the edge. If I returned the array itself, the caller could change the input through my answer. For LeetCode it makes no difference."

> "After the loop there's an exception. A valid input never gets there, because one of the n edges can't merge anything. But Java wants a return or a throw."

### Testing out loud

**Normal case:** Example 2. The edges `[1, 2]`, `[2, 3]`, `[3, 4]` merge. `[1, 4]` finds root 1 twice. Returns `[1, 4]`. Correct, and not the last edge of the list.

**Triangle:** `[[1, 2], [1, 3], [2, 3]]`. Nodes 2 and 3 go below 1. `[2, 3]` finds root 1 twice. Returns `[2, 3]`. Correct.

**Triangle in another order:** `[[1, 3], [2, 3], [1, 2]]`. Node 3 goes below 1. For `[2, 3]`, the roots are 2 and 1, with sizes 1 and 2. So they are swapped, and 2 goes below 1. `[1, 2]` finds 1 twice. Returns `[1, 2]`. Correct.

**Cycle early, then a tail:** `[[1, 2], [1, 3], [2, 3], [3, 4], [4, 5], [5, 6]]`. The third edge finds root 1 twice. Returns `[2, 3]`, and the tail is never read. Correct: every tail edge is needed.

**Pieces grow together:** `[[1, 2], [3, 4], [5, 6], [2, 3], [4, 5], [1, 6]]`. Three groups of two. Then `[2, 3]` merges the roots 1 and 3, and `[4, 5]` merges 1 and 5. `[1, 6]`: node 6 walks over 5 to root 1. Same root. Returns `[1, 6]`. Correct.

**The largest ring:** 1000 nodes in order. 999 merges, and then `[1, 1000]` finds root 1 twice. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Which edges are removable; number of nodes; what "last" means |
| First solution | 3 min | Leave out one edge, search, from the back of the list |
| Turn it around | 6 min | Add edges in order; why first closing = last removable |
| Code | 6 min | Union-find with the check before the merge |
| Trace | 4 min | Example 2, and the triangle in another order |
| Challenges and follow-ups | the rest, about 23 min | Directed version, all removable edges, edges with a cost |

**Where the time should go:** into the sentence "the first edge that closes a cycle is the last cycle edge of the list". It sounds wrong at first, first and last at the same time. Take a minute for it, with the list written on the board.

**If you get stuck:**

1. Write Approach 1. It is correct, fast enough for 1000 edges, and it needs no insight.
2. If you don't see which edges are removable, take each edge of Example 2 away on paper.
3. If you forgot union-find, use the search of Approach 2. Then say that only its yes or no is needed.

## 9. Interviewer challenges

### About the word "last"

#### You return the first edge that closes a cycle. The task asks for the last one. Is that not the opposite?

**What they are testing:** whether you understand your own solution, or only remember it.

**How to reason:** separate the two orders. "First" is about my checks. "Last" is about the edges of the one cycle.

**What I say:** "There's only one cycle. It's complete at the moment when its last edge arrives. Before that, no edge can close anything. So the first edge that closes a cycle is the last edge of that cycle in the list. And only cycle edges can be removed, so later edges don't matter."

**Nuance:** this needs the promise that there is exactly one cycle. With two additional edges, the first closing edge is the last one of its own cycle, but another cycle may be completed later in the list.

#### What if the task asked for the first removable edge of the list?

**What they are testing:** whether you can adapt the idea instead of repeating it.

**How to reason:** the answer is now the cycle edge that comes first. Which order of adding makes this one the closing edge?

**What I say:** "I go through the list from the back to the front, with the same union-find. Then the cycle is complete when its first edge of the list arrives. For Example 2, that's `[1, 2]`."

**Nuance:** this trick is useful in general. The order in which you add edges decides which edge of a cycle is rejected. Kruskal's algorithm uses it: it adds cheap edges first, so the most expensive edge of a cycle is the one left out.

### About the structure

#### Why is it enough to check whether the graph is connected in Approach 1? Don't you have to look for a cycle?

**What they are testing:** the basic facts about trees.

**How to reason:** count the edges that are left.

**What I say:** "n − 1 edges are left. To connect n nodes, I need at least n − 1 edges, because each edge joins at most two groups. If the graph is connected with exactly n − 1, then every edge was needed, and so no edge closes a cycle."

**Nuance:** any two of the facts "connected", "no cycle", "n − 1 edges" give the third one.

#### Does your solution work if an edge can be repeated?

**What they are testing:** which of your steps depend on the constraints.

**How to reason:** a repeated edge is a cycle of length two. Go through each approach and ask what it does with it.

**What I say:** "Union-find still works. The second copy finds its ends in the same group and is returned. The recursive search works too, because it runs before the edge is added. The alternative also works, since each copy counts for the degree, so both nodes keep degree 2. But a search over the finished graph that skips the node it came from would miss this cycle."

**Nuance:** the constraints exclude it here. It is still a good question to ask before you use the parent rule.

## 10. Follow-up questions the interviewer might ask

**"Return all edges that could be removed."**
These are all edges of the cycle. Cut off the leaves, and return every edge whose two ends are left. O(n) time and space. If the graph may have more than one additional edge, the removable edges are those that are no **bridges**; see [[a8-bridges|Bridges]]. That is O(n + E) with one search.

**"Each edge has a cost. Remove the most expensive one that you can."**
Find the cycle and take its most expensive edge: O(n). If there are many additional edges and you want the cheapest tree, sort the edges by cost and run the same union-find. This is Kruskal's algorithm for a minimum spanning tree, O(E log E) time. See [[a8-mst-kruskal|Kruskal]] and [[cses-road-reparation|Road Reparation]].

**"The edges have a direction, and the tree has a root."**
Now there are two kinds of damage: a node with two parents, or a cycle, or both together. First look for a node with two incoming edges. If there is one, one of these two edges is the answer. Test it with union-find while leaving out the second one. If there is none, the edge that closes the cycle is the answer. O(n · α(n)) time, O(n) space.

**"Edges arrive one by one, forever. Report each edge that is not needed."**
The same loop without the return. Each edge with equal roots is reported and not merged. O(α(n)) amortised per edge, O(n) space, and no edge has to be stored.

**"Print the cycle itself."**
When the closing edge `[a, b]` is found, search for the path from a to b over the edges before it. Together with `[a, b]` it is the cycle. O(n) in addition. [[cses-round-trip|Round Trip]] does this.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Returning the last edge of the list.** In Example 2 this is `[1, 5]`, and node 5 would be cut off.
- **Returning any edge of the cycle.** Approach 1 with a loop from the front returns `[1, 2]` for Example 2. That edge is removable, but it is not the last one.
- **Looking for "the added edge".** Nobody can know which one it was. Only the rule "last in the list" makes the answer unique.
- **Assuming that the edges are sorted.** "Last" means the position in the list, not the largest numbers. In `[[1, 3], [2, 3], [1, 2]]` the answer is `[1, 2]`.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Linking the nodes instead of their roots
> With `parent[edge[1]] = edge[0]`, the input `[[1, 3], [2, 3], [1, 2]]` finds no answer at all. Node 3 first points to 1. The second edge lets it point to 2, and the connection to 1 is lost. So the third edge looks like a merge, and my code ends with the exception.

> [!MISTAKE] Forgetting the node you came from
> Without `next != from`, Approach 2 walks from 1 to 2, back to 1, and so on. The triangle `[[1, 2], [1, 3], [2, 3]]` ends with a `StackOverflowError` at its second edge.

- **Arrays with n places.** The nodes go from 1 to n. For the triangle, you get an `ArrayIndexOutOfBoundsException` with index 3.
- **Merging before the check.** Afterwards the roots are always equal, and the first edge is returned.
- **Counting the nodes with a set first.** It works, but it is not needed: n is the length of the list.

## 12. Pattern recognition

**The pattern:** add edges in a given order and watch for the first one that connects nothing new. The order decides which edge of a cycle is rejected.

**Signals in the problem statement:**

- "A tree with one additional edge", "remove an edge so that a tree is left".
- n nodes and n edges in a connected graph: exactly one cycle.
- "If there are several answers, return the last one in the input."
- Only the question "connected or not?" matters, and not the way.

**Related problems in this list:**

- [[nc-graph-valid-tree|Graph Valid Tree]]: is there an edge that connects nothing new, or a missing one?
- [[cses-road-construction|Road Construction]]: the same structure, where such edges are ignored.
- [[cses-round-trip|Round Trip]]: print a cycle, and not only one of its edges.
- [[nc-number-of-connected-components|Number of Connected Components]]: count the merges.
- [[nc-min-cost-to-connect-points|Min Cost to Connect All Points]]: the order of the edges is chosen by their cost.

**Takeaway:** a cycle is complete when its last edge arrives. So the first rejected edge is the last edge of the cycle in your order.

## 13. 60-second revision card

**Key insight:** exactly the edges of the one cycle are removable. If you add the edges in the order of the list, the last cycle edge is the first one whose ends are already connected.

**Invariant:** before each edge, the edges so far form a forest, and two nodes have the same root exactly when they are connected.

**Complexity:** O(n · α(n)) time, O(n) space.

**Code skeleton:**

```java title="Redundant Connection: the core" fragment="public int[] findRedundantConnection(int[][] edges)"
int[] parent = new int[edges.length + 1];
int[] size = new int[edges.length + 1];
for (int i = 1; i < parent.length; i++) {
    parent[i] = i;
    size[i] = 1;
}
for (int[] e : edges) {
    int a = e[0], b = e[1];
    while (parent[a] != a) a = parent[a] = parent[parent[a]];
    while (parent[b] != b) b = parent[b] = parent[parent[b]];
    if (a == b) return e.clone();                      // already connected: the last cycle edge
    if (size[a] < size[b]) { int t = a; a = b; b = t; }
    parent[b] = a;
    size[a] += size[b];
}
```

**Main traps:**

- Compare and link roots, not the nodes themselves.
- Check before you merge.
- Nodes start at 1: n + 1 places.
- Be ready to explain why "first closing edge" and "last removable edge" are the same.

**What to say in one breath:** "A tree plus one edge has one cycle, and only cycle edges can go. I add the edges in order with union-find. The first edge whose ends already have the same root completes the cycle, so it's the last cycle edge in the list. That's the answer, in almost linear time."
