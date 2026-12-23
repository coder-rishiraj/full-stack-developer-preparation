---
problemId: nc-number-of-connected-components
title: Number of Connected Components
source: neetcode
sourceUrl: https://leetcode.com/problems/number-of-connected-components-in-an-undirected-graph/
difficulty: medium
patterns: [graphs, union-find, dfs, bfs]
relatedLessons: [a8-union-find, a8-connected-components, a8-graph-representation, a8-bfs, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

There are n nodes with the numbers 0 to n − 1. You also get a list of edges. Each edge `[a, b]` joins two nodes, and it works in both directions. Two nodes belong together if you can walk from one to the other along edges, maybe over other nodes. Return how many separate groups there are.

**Example 1**

- Input: `n = 5`, `edges = [[0, 1], [1, 2], [3, 4]]`
- Output: `2`
- Why: the nodes 0, 1 and 2 belong together. The nodes 3 and 4 form the other group.

**Example 2**

- Input: `n = 5`, `edges = [[0, 1], [1, 2], [2, 3], [3, 4]]`
- Output: `1`
- Why: the edges form one chain through all nodes.

**What the problem statement guarantees**

This problem is a premium problem on LeetCode. The statement, the examples and the constraints here are from NeetCode's free version of it, which is the one this list follows. The method name is LeetCode's.

- 1 ≤ n ≤ 2000.
- 1 ≤ edges.length ≤ 5000.
- Each edge joins two different nodes.
- There are no repeated edges.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two good solutions that look very different. Try to find both.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw seven nodes, and add the edges `[2, 3]`, `[0, 1]`, `[4, 5]`, `[1, 3]`, `[0, 2]` one after the other. After each edge, write down the number of groups.
3. For which of these edges did the number not change? How did you see that?
4. Say a first solution that is certainly correct, and its cost for 2000 nodes and 5000 edges.
5. Write the code, then test it with a node that has no edge.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Start with no edges at all. How many groups are there? Now add one edge. By how much can the number change?

> [!HINT] Hint 2: the kind of tool you need
> You need to know quickly whether two nodes are in the same group already. Give each group one node that speaks for it. Or, on another way: walk through one group completely, then look for a node you have not visited.

> [!HINT] Hint 3: almost the whole plan
> Start with a counter of n. Let each node point to a parent, and a representative point to itself. For each edge, walk up from both ends to the representatives. If they differ, let one point to the other, and subtract 1 from the counter. This structure is called union-find.

**Check yourself before revealing the walkthrough**

- [ ] The seven nodes with five edges give 3
- [ ] A node without edges counts as a group
- [ ] An edge inside a group does not change the number
- [ ] I can say which two nodes I link, and why not the two ends of the edge
- [ ] I can explain why the way up to the representative stays short

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get the number of nodes and a list of edges. I return the number of connected groups. The edges have no direction?

**Interviewer:** Right, they work both ways.

**Me:** A node without any edge is a group of its own?

**Interviewer:** Yes.

**Me:** That matters, because such a node never appears in the edge list. I only know about it from n. Are the nodes numbered from 0 without gaps?

**Interviewer:** From 0 to n − 1.

**Me:** Then I can use arrays instead of maps. Can an edge appear twice, or join a node to itself?

**Interviewer:** Neither.

**Me:** Let me count an example by hand, and I'll add the edges one at a time.

```text
n = 7

no edges      0    1    2    3    4    5    6        7 groups
+ [2, 3]      0    1    2--3      4    5    6        6
+ [0, 1]      0--1      2--3      4    5    6        5
+ [4, 5]      0--1      2--3      4--5      6        4
+ [1, 3]      0--1--3--2          4--5      6        3
+ [0, 2]      0--1--3--2--0       4--5      6        3   no change!
```

**Me:** The first four edges each joined two groups. The last one joined 0 and 2, which were in the same group already, over 1 and 3. So it changed nothing. The answer is 3.

**Interviewer:** So how do you get the answer from the number of edges?

**Me:** Not from the number alone. 7 nodes minus 5 edges would be 2. I must know how many edges were useful. That's 4, and 7 − 4 = 3.

### Given constraints

These are from NeetCode's statement of the problem (LeetCode's own version is premium).

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2000 | Small. Even n · E = 10^7 steps are fine. A recursive search can be 2000 calls deep at most. |
| 1 ≤ edges.length ≤ 5000 | Fewer than the n(n − 1) / 2 = 1,999,000 possible edges. So lists of neighbours are better than an n × n table. |
| The numbers go from 0 to n − 1 | A node can be an array index. |
| Two different nodes per edge, no repeated edges | Both would only be edges inside a group. The solutions here would survive them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Edges work in both directions | In an adjacency list, each edge is stored twice. |
| A node without edges is a group | The count must start from n, or the loop must run over all nodes, not over the edges. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| An empty edge list should work, too | The statement promises at least one edge. But "no edges yet" is a natural question, and the answer is n. It costs me no extra code. |
| The edge array must not be changed | Nothing in the statement allows it. |

### Edge cases I will keep in mind

- Two nodes, one edge: `n = 2`, `[[1, 0]]`.
- Many nodes without an edge: `n = 5`, `[[3, 4]]`.
- A cycle: `n = 4`, `[[0, 1], [1, 2], [2, 0]]`.
- Two groups that are joined late: `n = 4`, `[[0, 1], [2, 3], [0, 3]]`.
- No edges: `n = 3`, `[]` (my assumption).
- A path of 2000 nodes.

## 4. Think out loud: from first idea to best solution

> "I can write a label on each node, and let the smallest label win along every edge until nothing changes. That's easy, but it can take many rounds. A search through each group needs only one visit per node. And if I think about adding edges one by one, I get union-find: it never looks at a whole group again."

### Approach 1: Let the smallest label spread

#### What I say out loud

> "Each node starts with its own number as a label. For each edge, both ends take the smaller of their two labels. I repeat this for all edges until a complete round changes nothing. Then all nodes of a group have the same label, the smallest number in the group. I count the nodes that kept their own number."

#### Intuition

It is like a rumour. Everybody knows a number. When two people meet, both remember the smaller one. If they meet often enough, everybody in the group knows the smallest number of the group. Nobody outside hears it.

#### Algorithm

1. `label[node] = node` for all nodes.
2. For each edge: set both labels to the smaller one of the two.
3. If any label has changed in this round, repeat step 2.
4. Count the nodes with `label[node] == node`.

#### Why it is correct

- **Labels stay inside the group.** A label moves only along an edge. So a node can only get the number of a node in its own group.
- **At the end, a group has one label.** The last round changed nothing. So the two ends of each edge have equal labels, and then all nodes along any path have the same label.
- **This label is the smallest number of the group.** The node with the smallest number, call it s, can never get a smaller label, because none exists in its group. So its label stays s, and with it the label of the group.
- **So the count is right.** Exactly one node per group kept its own number.
- **It ends**, because labels only get smaller and never go below 0.

#### Dry run

`n = 7`, `edges = [[2, 3], [0, 1], [4, 5], [1, 3], [0, 2]]`

| Edge | Smaller label | Labels of 0 … 6 afterwards |
|---|---|---|
| start | | 0 1 2 3 4 5 6 |
| [2, 3] | 2 | 0 1 2 2 4 5 6 |
| [0, 1] | 0 | 0 0 2 2 4 5 6 |
| [4, 5] | 4 | 0 0 2 2 4 4 6 |
| [1, 3] | 0 | 0 0 2 0 4 4 6 |
| [0, 2] | 0 | 0 0 0 0 4 4 6 |
| round 2, all five edges | | no change, stop |

The nodes 0, 4 and 6 kept their own number: 3 groups. Look at the row of `[1, 3]`. Node 3 now has label 0, but node 2, its old partner, still has label 2. This was repaired by luck, because `[0, 2]` came later. In another order it would have taken another round.

#### Java code

```java title="Approach 1: let the smallest label spread"
class Solution {
    public int countComponents(int n, int[][] edges) {
        int[] label = new int[n];
        for (int node = 0; node < n; node++) label[node] = node;     // all different at the start

        boolean changed = true;
        while (changed) {
            changed = false;
            for (int[] edge : edges) {
                int smaller = Math.min(label[edge[0]], label[edge[1]]);
                if (label[edge[0]] != smaller || label[edge[1]] != smaller) {
                    label[edge[0]] = smaller;
                    label[edge[1]] = smaller;
                    changed = true;
                }
            }
        }

        int components = 0;
        for (int node = 0; node < n; node++) {
            if (label[node] == node) components++;                   // one owner per component
        }
        return components;
    }
}
```

#### Time complexity

**O(n · E)** in the worst case, where n is the number of nodes and E the number of edges. A round looks at all E edges. How many rounds? After round r, each node knows the smallest number that is at most r edges away. A way has at most n − 1 edges, so there are at most n rounds, including the last one without a change.

The worst case is real. I ran a path of 2000 nodes with the edges listed from the far end: 2000 rounds with 1999 edges each, 3,998,000 looks. With 5000 edges, 10^7 is the limit. By the rough guide of 10^8 simple steps per second, that is a tenth of a second. So this rung is fast enough for these constraints, but not for larger graphs.

#### Space complexity

**O(n)** for the labels.

#### The bridge to the next approach

> "In the slow example, each round moves the label one step further, and it looks at all other edges for nothing. If I stand on a node with a new label, I'd like to go to its neighbours directly, and from there to theirs. So I need a list of neighbours for each node. And I need no label at all: it's enough to mark a node as visited. Each start from an unvisited node is a new group."

### Approach 2: Walk through each group once

#### What I say out loud

> "I build a list of neighbours for each node. Then I go through the nodes from 0 to n − 1. If a node is unvisited, I count a new group, and I visit everything that can be reached from it with a depth-first search. Nodes that were visited before belong to a group I have counted already."

#### Intuition

Think of islands connected by bridges. You land on an island, count one, and paint every island you can walk to. Then you look for an island without paint. The number of landings is the number of groups.

A group like this is called a **connected component**: all its nodes reach each other, and no node outside is joined to it. The page [[cses-building-roads|Building Roads]] uses the same pattern with a stack of its own. Here n is small, so I can use the shorter recursive form of the **depth-first search** (DFS): go to a neighbour, and finish everything behind it before you try the next neighbour.

What does one call promise? `visit(node)` marks `node` and everything that can be reached from it through nodes that are not marked yet.

```mermaid title="The calls of visit for the example, in order"
flowchart TD
    S["loop over the nodes 0 to 6"] -->|"component 1"| A["visit(0)"]
    S -->|"component 2"| E["visit(4)"]
    S -->|"component 3"| G["visit(6)"]
    A --> B["visit(1)"]
    B --> C["visit(3)"]
    C --> D["visit(2)"]
    D -.-> X["0 and 3 are marked: no call"]
    E --> F["visit(5)"]
```

Notice that node 2 is reached over 1 and 3, although it is also a neighbour of 0. The search goes deep first. When it comes back to node 0, node 2 is marked already.

#### Algorithm

1. Build the neighbour lists. Each edge goes into two lists.
2. For each node from 0 to n − 1: if it is not marked, add 1 to the count and call `visit(node)`.
3. `visit(node)`: mark the node. For each neighbour that is not marked, call `visit`.
4. Return the count.

#### Why it is correct

- **One landing marks the whole component, and nothing else.** The calls follow edges, so they stay inside. Assume that a node of the component stayed unmarked. On a path from the start to it, there is a first unmarked node. The node before it was visited, and its visit looks at all neighbours. So the unmarked one would have been visited too, a contradiction.
- **Each component is counted once.** It is counted when the loop meets its smallest node. After that, all its nodes are marked.

#### Dry run

The neighbour lists: 0 has 1, 2; 1 has 0, 3; 2 has 3, 0; 3 has 2, 1; 4 has 5; 5 has 4; 6 has none.

| Loop | Calls and returns | Marked afterwards | Count |
|---|---|---|---|
| node 0 | enter 0, enter 1 | 0, 1 | 1 |
| | 1 sees 0: marked; enter 3 | 0, 1, 3 | 1 |
| | enter 2 | 0, 1, 2, 3 | 1 |
| | 2 sees 3 and 0: marked; leave 2 | | 1 |
| | 3 sees 1: marked; leave 3, leave 1 | | 1 |
| | 0 sees 2: marked; leave 0 | 0, 1, 2, 3 | 1 |
| nodes 1, 2, 3 | marked, skip | | 1 |
| node 4 | enter 4, enter 5; 5 sees 4: marked; leave 5, leave 4 | 0 to 5 | 2 |
| node 5 | marked, skip | | 2 |
| node 6 | enter 6, no neighbours, leave 6 | all | 3 |

Returns 3.

#### Java code

```java title="Approach 2: walk through each group once"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int countComponents(int n, int[][] edges) {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int[] edge : edges) {
            neighbours.get(edge[0]).add(edge[1]);
            neighbours.get(edge[1]).add(edge[0]);
        }

        boolean[] seen = new boolean[n];
        int components = 0;
        for (int node = 0; node < n; node++) {
            if (!seen[node]) {
                components++;                          // nobody before could reach this node
                visit(node, neighbours, seen);
            }
        }
        return components;
    }

    /** Marks node and everything that can be reached from it through unseen nodes. */
    private static void visit(int node, List<List<Integer>> neighbours, boolean[] seen) {
        seen[node] = true;
        for (int next : neighbours.get(node)) {
            if (!seen[next]) visit(next, neighbours, seen);
        }
    }
}
```

#### Time complexity

**O(n + E)**. The outer loop has n steps. `visit` is called once per node, because it marks the node at once and is called only for unmarked ones. Each call reads one neighbour list, and all lists together have 2E entries. That is at most 2000 calls and 10,000 entries.

#### Space complexity

**O(n + E)**: 2E list entries, n marks, and the call stack. The recursion can be as deep as the longest way without a branch. A path of 2000 nodes gives a depth of 2000. I tested this with Java 17 and the default stack, and it was no problem. On my laptop a similar search failed only after about 24,000 nested calls. That number depends on the machine, so for much larger n use a stack or a queue of your own.

#### The bridge to the next approach

> "This is linear. I can't beat the running time. But look at what it needs: all edges, stored twice, before the first step. In my drawing I did something else. I started with 7, looked at one edge after the other, and subtracted 1 when it joined two groups. For that I never walked through a group. I only had to answer one question: are these two nodes in the same group already? Let me find a structure for exactly this question."

### Approach 3: Union-find (recommended)

#### What I say out loud

> "I start with n groups and go through the edges once. For each edge I find the representative of both ends. If they are equal, the edge is inside a group and changes nothing. If not, I merge the two groups and subtract 1. For the representatives I use a parent array: each node points to another node of its group, and the representative points to itself. To merge, I let one representative point to the other."

#### Intuition

**First try: a name for each group.** Every node stores the name of its group. The question "same group?" is one comparison. But to merge two groups, I must find all nodes with one of the names and rename them. That means looking at all n nodes for each merge: up to 1999 · 2000, about 4 · 10^6 steps. Asking is cheap, merging is expensive.

**Better: rename only one node.** Let each group be a small tree. Each node points to its **parent**. The node at the top, the **root**, points to itself, and it is the representative. To merge two groups, only one root gets a new parent. All nodes below it follow, without being touched. Now merging is cheap, and asking means walking up to the root.

This structure is called **union-find** or **disjoint set union**. The lesson [[a8-union-find|Union-Find]] treats it in full.

```mermaid title="The two trees before the edge [1, 3], and after it"
flowchart BT
    subgraph before["before: roots 0 and 2"]
        B1["1"] --> B0["0"]
        B3["3"] --> B2["2"]
    end
    subgraph after["after: root 2 hangs below root 0"]
        A1["1"] --> A0["0"]
        A2["2"] --> A0
        A3["3"] --> A2
    end
```

The arrows go to the parents. The edge is between 1 and 3, but the new arrow is between the roots 2 and 0. If I let 3 point to 1 instead, node 2 would stay behind, alone, although it belongs to the group.

**Keeping the way up short.** Two small rules do this.

1. **Union by size.** Hang the smaller tree below the root of the larger one. A node gets one step further away from its root only when its tree is the smaller one. Then its new tree has at least twice as many nodes. Doubling from 1 to 2000 is possible at most 10 times, since 2^11 = 2048. So no node is ever more than 10 steps from its root.
2. **Path shortening.** While walking up, let each visited node point to its grandparent. The next walk is shorter. (This variant is called **path halving**.)

What do the rules save? Take 2000 nodes and the edges `[0, 1]`, `[0, 2]`, `[0, 3]`, … I counted the steps upwards in all calls of `find`:

| Version | Steps upwards |
|---|---|
| root of the first end always goes below the other root, no shortening | 1,997,001 |
| the same, with path shortening | 1,998 |
| by size, without shortening | 0 |
| by size, with shortening | 0 |

Without the rules, the tree becomes a chain, and node 0 sits at its far end. With union by size, all nodes hang directly below node 0.

#### Algorithm

1. `parent[node] = node` and `size[node] = 1` for all nodes. `components = n`.
2. For each edge `[x, y]`:
   - `a = find(x)`, `b = find(y)`.
   - If `a == b`, go on with the next edge.
   - Otherwise make sure that `a` is the root of the larger tree. Set `parent[b] = a`, add `size[b]` to `size[a]`, and subtract 1 from `components`.
3. Return `components`.

`find(node)`: while the node is not its own parent, let it point to its grandparent and go there.

#### Why it is correct

- **Same root means same group.** At the start, each node is its own root, and there are no edges. An edge between two trees merges exactly the two groups that it connects. An edge inside a tree changes nothing, and that is right, because its ends can reach each other already.
- **There are no circles in the parent arrows.** Only a root gets a new parent, and this parent is the root of another tree. So a walk up always ends.
- **Shortening is harmless.** A grandparent is in the same tree. So the node stays below the same root.
- **The counter is right.** It starts with n groups. It goes down by 1 exactly when two groups become one.

**Invariant:** after each edge, the trees are exactly the connected components of the graph with the edges so far, and `components` is their number.

**The 30-second version to say to the interviewer:**

> "Without edges there are n components. Each edge either joins two components, then there's one less, or it lies inside one, then nothing changes. To tell the two cases apart, every component is a tree of parent pointers, and I compare the roots. I hang the smaller tree below the larger one and shorten paths while I walk. So the trees stay flat, and each edge costs almost constant time."

#### Dry run

`n = 7`, `edges = [[2, 3], [0, 1], [4, 5], [1, 3], [0, 2]]`

| Edge | Roots | What happens | parent of 0 … 6 | components |
|---|---|---|---|---|
| start | | | 0 1 2 3 4 5 6 | 7 |
| [2, 3] | 2, 3 | sizes 1 and 1: 3 goes below 2 | 0 1 2 2 4 5 6 | 6 |
| [0, 1] | 0, 1 | sizes 1 and 1: 1 goes below 0 | 0 0 2 2 4 5 6 | 5 |
| [4, 5] | 4, 5 | sizes 1 and 1: 5 goes below 4 | 0 0 2 2 4 4 6 | 4 |
| [1, 3] | 0, 2 | sizes 2 and 2: root 2 goes below 0 | 0 0 0 2 4 4 6 | 3 |
| [0, 2] | 0, 0 | same root, nothing to do | 0 0 0 2 4 4 6 | 3 |

Returns 3. In the row of `[1, 3]`, `find(1)` walked up to 0 and `find(3)` to 2. Only `parent[2]` changed. Node 3 still points to 2, but its root is now 0.

The sizes at the end are 4 1 2 1 2 1 1. Only the entries of the roots count: 4 for root 0, 2 for root 4, and 1 for root 6. Together that is 7. The entry 2 of node 2 is old and is never read again.

#### Java code

```java title="Approach 3: union-find (recommended)"
class Solution {
    public int countComponents(int n, int[][] edges) {
        int[] parent = new int[n];
        int[] size = new int[n];
        for (int node = 0; node < n; node++) {
            parent[node] = node;                       // a root points to itself
            size[node] = 1;
        }

        int components = n;                            // no edges yet: every node is alone
        for (int[] edge : edges) {
            int a = find(parent, edge[0]);
            int b = find(parent, edge[1]);
            if (a != b) {                              // the edge joins two groups
                if (size[a] < size[b]) {
                    int t = a;
                    a = b;
                    b = t;
                }
                parent[b] = a;                         // the smaller tree goes below the larger root
                size[a] += size[b];
                components--;
            }
        }
        return components;
    }

    /** The root of the tree that contains node. Every step also shortens the path. */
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

**O(n + E · α(n))**, where α is the inverse Ackermann function. It grows extremely slowly and is at most 4 for every n that can occur. The setup takes n steps. Each edge needs two calls of `find` and at most one merge.

This bound is about all calls together, which is called **amortised**. One single `find` can take more steps, but because of the union by size never more than log₂ n, here 10. In a random graph with 2000 nodes and 5000 edges, I counted 7,788 steps in 10,000 calls of `find`. That is less than one step per call.

#### Space complexity

**O(n)**: two arrays with n numbers. There are no neighbour lists, and the edges can be read once and forgotten.

## 5. Comparison table

n = number of nodes (at most 2000), E = number of edges (at most 5000). α is the inverse Ackermann function, at most 4 in practice. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Let the smallest label spread | O(n · E), often only a few rounds | O(n · E) | O(n) |
| 2. Walk through each group once | O(n + E) | O(n + E) | O(n + E) |
| 3. Union-find | O(n + E · α(n)) | O(n + E · α(n)) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Let the smallest label spread | Shortest idea, one array | Up to n rounds | Small graphs; also when many machines each hold a part of the edges |
| 2. Walk through each group once | Linear; the same search solves many other tasks | Needs all edges first, stored twice; depth of the recursion | The neighbour lists exist already, or you also need the members in walking order |
| 3. Union-find | Works directly on the edge list; edges may arrive over time; little memory | Two rules to remember; cannot remove edges | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, union-find. The input is a list of edges, and union-find reads exactly that. If you feel safer with the depth-first search, give that one. It is as fast, and no interviewer will mark it down. Then mention union-find for edges that arrive later.

**Is it optimal?** For all practical sizes, yes. In the worst case a correct algorithm must look at essentially all edges, because one unread edge could join two groups. So there is an Ω(n + E) lower bound if we count reading n and the edges. The search reaches it exactly, and union-find up to the factor α(n).

**When another one is better in practice:** if the graph is given as neighbour lists, the search is the natural choice. If it is a grid, as in [[nc-number-of-islands|Number of Islands]], you don't need to build anything for the search.

**When to stop:** after union by size and path shortening. Each of them alone already gives a logarithmic bound (path shortening alone only on average over all calls). With both, there is nothing left to gain.

## 7. Interview script: code it and test it

### What I say while coding

> "Two arrays. Each node is its own parent, and all sizes are 1. The counter starts at n, so nodes without edges are counted from the beginning."

> "`find` is a loop, not a recursion. In each step, the node gets its grandparent as the new parent, and I go there. If the parent is the root already, the grandparent is the root too. So this never runs too far."

> "I compare the roots, not the parents. Two nodes can have different parents and still the same root."

> "For the merge, I swap a and b so that a is the larger one. Then `parent[b] = a`. I link roots. If I linked the ends of the edge, I would tear a node out of its tree."

> "I subtract from the counter only if I have really merged."

### Testing out loud

**Normal case:** the seven nodes. 7, then 6, 5, 4, 3, and the last edge changes nothing. Returns 3. Correct.

**Two nodes, one edge:** `n = 2`, `[[1, 0]]`. Roots 1 and 0, equal sizes, 0 goes below 1. Returns 1. Correct.

**Many nodes without an edge:** `n = 5`, `[[3, 4]]`. One merge. Returns 4. Correct.

**A cycle:** `n = 4`, `[[0, 1], [1, 2], [2, 0]]`. Two merges. For `[2, 0]`, both roots are 0. Node 3 stays alone. Returns 2. Correct.

**Two groups joined late:** `n = 4`, `[[0, 1], [2, 3], [0, 3]]`. The roots for the last edge are 0 and 2. Three merges. Returns 1. Correct.

**No edges:** `n = 3`, `[]`. The loop does not run. Returns 3. Correct.

**A path of 2000 nodes:** 1999 merges. Returns 1. There is no recursion, so the length does not matter.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Directions, nodes without edges, numbering |
| Example | 3 min | Add the edges one by one and write down the count |
| First solutions | 6 min | Depth-first search, its cost; mention the labels |
| Union-find | 7 min | From names to parents, link the roots, the two rules |
| Code | 7 min | Arrays, `find`, loop over the edges |
| Trace | 5 min | The parent array for five edges |
| Challenges and follow-ups | the rest, about 14 min | Why flat trees, removing edges, sizes of the groups |

**Where the time should go:** into the step from "every node knows its group" to "every node knows its parent". If you can explain why this makes the merge cheap, the rest follows.

**If you get stuck:**

1. Write the depth-first search. It is a complete answer for this problem.
2. If union-find gives wrong counts, print the parent array after each edge and draw the trees.
3. If you forget the rule about the size, leave it out first. The result is still right, only possibly slower. Say so.

## 9. Interviewer challenges

### About union-find

#### Why do you link the roots and not the two nodes of the edge?

**What they are testing:** whether you understand the structure, or have memorised it.

**How to reason:** a node has only one parent. Ask what happens to the old parent when you overwrite it.

**What I say:** "Each node has one arrow. If I set `parent[y] = x` for an edge, y loses its old arrow, and with it the connection to its old group. Take `[0, 1]`, `[2, 1]`, `[3, 1]`, `[0, 3]` with four nodes. If I link the ends of the edges, the groups fall apart again and again, and the counter goes down too often. I tried it: it returns 0 groups. A root has no arrow to lose, so linking roots is safe."

**Nuance:** you may link the root of one tree to any node of the other tree. The groups are still right. But the trees get deeper than necessary, so everybody links root to root.

#### Why is the tree never deeper than log₂ n?

**What they are testing:** whether you can prove the effect of union by size.

**How to reason:** follow one node, and ask when its depth grows, and what else happens at that moment.

**What I say:** "The depth of a node grows by 1 only if the root above it gets a new parent. That happens only to the smaller tree, or to one of two equal ones. So the new tree is at least twice as large as the old one. The size starts at 1 and can't be more than n. So it can double at most log₂ n times. For 2000 nodes that's 10."

**Nuance:** path shortening makes the trees flatter still. Both together give α(n) per operation on average over all operations. I would quote that result, not prove it.

#### Do you need both rules?

**What they are testing:** judgement. What is necessary, and what is an improvement?

**How to reason:** look at each version alone, in the worst case.

**What I say:** "For correctness I need neither. Without any rule, a bad order of the edges builds a chain. For 2000 nodes I counted almost two million steps, where union by size needed none. Each rule alone brings it down to a logarithm, by size for every call, shortening on average. I write both, because it's five more lines."

**Nuance:** if you leave out one of them, say which bound you still have. "O(1)" for each operation is never exactly right.

### About the choice

#### When would you prefer the depth-first search?

**What they are testing:** whether you see trade-offs, not only a favourite.

**How to reason:** compare what each method needs as input, and what it knows at the end.

**What I say:** "If the graph comes as neighbour lists or as a grid, the search needs no extra structure. It's exactly linear, and it can collect more on the way: the members, a path, a cycle. Union-find only knows who belongs together. It wins if the edges come as a list or one at a time, because it never needs to start again."

**Nuance:** union-find cannot take an edge away. If edges disappear, neither method is good as it is. See the follow-ups.

## 10. Follow-up questions the interviewer might ask

**"Edges are added over time. Return the number after each edge."**
That is what the loop does already. Print `components` after each step. O(α(n)) per edge on average, O(n) space. With a search, you would need O(n + E) for each edge. [[cses-road-construction|Road Construction]] asks for this, together with the size of the largest group.

**"What if edges are removed?"**
If all removals are known in advance, read the list backwards. Then each removal becomes an insertion, and union-find works. [[cses-network-breakdown|Network Breakdown]] is this problem. If you must answer at once, you need much heavier structures, and for a small graph a new search per question is fine: O(n + E).

**"Return the sizes of the groups, or the members."**
The sizes are in `size[root]` for each root. For the members, go through all nodes and put each one into the list of `find(node)`. O(n · α(n)) time, O(n) space.

**"How many edges could be removed without changing the number of groups?"**
These are the edges with `a == b`, the ones that joined nothing. There are E − (n − components) of them. In the example: 5 − (7 − 3) = 1. The first such edge is the answer to [[nc-redundant-connection|Redundant Connection]]. O(E · α(n)) time.

**"The nodes are names, not numbers."**
Give each name a number when you see it for the first time, with a `HashMap<String, Integer>`. Then use the same arrays. This adds O(1) expected time per name, assuming that hash codes spread well.

**"The edges don't fit into memory."**
Union-find needs only O(n) memory and reads each edge once, in any order. So you can stream the edges from a file. A search would need them all at the same time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Computing n − E.** That is right only if there is no cycle. In the example it gives 7 − 5 = 2 instead of 3.
- **Counting only nodes that appear in edges.** Node 6 appears nowhere, and it is a group.
- **Thinking that a chain is needed for the slow case of the labels.** The order of the edges decides. The same chain, listed from the front, takes two rounds.
- **Calling `find` O(1).** It is almost constant on average over many calls, and only with the two rules.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Linking the ends of the edge instead of the roots
> For `n = 4` and `[[0, 1], [2, 1], [3, 1], [0, 3]]`, this returns 0. The right answer is 1. Zero groups for four nodes should make you suspicious at once.

> [!MISTAKE] Storing each edge in only one neighbour list
> The depth-first search then returns 2 for `n = 2` and `[[1, 0]]`. Node 0 has an empty list, so node 1 is counted as a new group.

- **Counting different values in `parent` at the end.** In the example, the array is 0 0 0 2 4 4 6. It has four different values, but there are three groups. Node 3 points to 2, which is not a root. Count the nodes with `parent[node] == node` instead.
- **Comparing `parent[x]` with `parent[y]`.** Same problem. Always compare the results of `find`.
- **Reading `size` of a node that is not a root.** Old entries are not updated.
- **Subtracting 1 for every edge.** Only a real merge lowers the count.

## 12. Pattern recognition

**The pattern:** group elements by a relation that spreads: if a belongs to b, and b belongs to c, then a belongs to c. Start with n groups and merge.

**Signals in the problem statement:**

- "Connected", "same group", "same network", "belongs together".
- The input is a list of pairs.
- The question is how many groups there are, or whether two things are in the same one. It is not about distances.
- Pairs arrive one after the other, and there are questions in between.

**Related problems in this list:**

- [[nc-graph-valid-tree|Graph Valid Tree]]: exactly one group, and no edge without effect.
- [[cses-building-roads|Building Roads]]: count the groups, and print the roads that join them.
- [[nc-number-of-islands|Number of Islands]]: the same count in a grid, where a search is more natural.
- [[nc-redundant-connection|Redundant Connection]]: find the edge that joined nothing.
- [[nc-accounts-merge|Accounts Merge]]: the elements are e-mail addresses.
- [[nc-evaluate-division|Evaluate Division]]: union-find that also stores a number on each arrow.

**Takeaway:** components = nodes minus useful edges. An edge is useful if its two ends have different roots at that moment.

## 13. 60-second revision card

**Key insight:** start with n groups. Each edge between two different groups lowers the number by 1. Union-find answers "different groups?" in almost constant time.

**Invariant:** after each edge, the trees are the components of the graph so far, and `components` is the number of roots.

**Complexity:** O(n + E · α(n)) time, O(n) space. With a search: O(n + E) time and space.

**Code skeleton:**

```java title="Number of Connected Components: the core"
class Solution {
    public int countComponents(int n, int[][] edges) {
        int[] parent = new int[n], size = new int[n];
        for (int i = 0; i < n; i++) { parent[i] = i; size[i] = 1; }
        int components = n;
        for (int[] e : edges) {
            int a = find(parent, e[0]), b = find(parent, e[1]);
            if (a == b) continue;                             // already connected
            if (size[a] < size[b]) { int t = a; a = b; b = t; }
            parent[b] = a;                                    // link roots, not the nodes
            size[a] += size[b];
            components--;
        }
        return components;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- Link the roots, not the ends of the edge.
- Compare `find(x)` and `find(y)`, not the parents.
- Subtract only when two groups merge.
- Nodes without edges count, so start with n.
- The smaller tree goes below the larger one.

**What to say in one breath:** "With no edges there are n components. For each edge I look up the roots of both ends in a union-find structure. If they differ, I merge the trees, the smaller one below the larger one, and subtract 1. With path shortening each edge is almost constant time, so it's practically linear, with O(n) memory."
