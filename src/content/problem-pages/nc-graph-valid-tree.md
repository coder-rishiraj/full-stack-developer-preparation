---
problemId: nc-graph-valid-tree
title: Graph Valid Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/graph-valid-tree/
difficulty: medium
patterns: [graphs, bfs, dfs, union-find]
relatedLessons: [a8-cycle-undirected, a8-connected-components, a8-union-find, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

There are n nodes with the numbers 0 to n − 1, and a list of edges. An edge `[a, b]` joins two nodes in both directions. Decide whether the nodes and edges form a tree. That means two things. You can get from every node to every other node. And there is never a second way: nowhere can you walk in a circle.

**Example 1**

- Input: `n = 5`, `edges = [[0, 1], [0, 2], [0, 3], [1, 4]]`
- Output: `true`
- Why: node 0 is joined with 1, 2 and 3, and node 4 hangs on 1. Everything is reachable, and there is no circle.

**Example 2**

- Input: `n = 5`, `edges = [[0, 1], [1, 2], [2, 3], [1, 3], [1, 4]]`
- Output: `false`
- Why: you can walk 1 → 2 → 3 → 1. That is a circle.

**Example 3** (an extra example)

- Input: `n = 5`, `edges = [[0, 1], [1, 2], [2, 0], [3, 4]]`
- Output: `false`
- Why: 0, 1 and 2 form a circle, and the nodes 3 and 4 cannot be reached from them. Both rules are broken.

**What the problem statement guarantees**

This problem is a premium problem on LeetCode. The statement, the first two examples and the constraints here are from NeetCode's free version of it, which is the one this list follows. The method name is LeetCode's.

- 1 ≤ n ≤ 2000.
- 0 ≤ edges.length ≤ 5000.
- An edge never joins a node to itself, and no edge is repeated. `[0, 1]` and `[1, 0]` count as the same edge, so they do not both appear.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a very short solution, but you should be able to prove it before you use it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw all kinds of trees with four nodes. Count their edges.
3. Draw a graph with four nodes and three edges that is **not** a tree.
4. Write down the two properties you have to check, and one way to check each of them.
5. Write the code, then test it with one node and no edges, and with Example 3.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Did you notice something when you counted the edges of your trees? What happens to a tree if you add one more edge, and what if you take one away?

> [!HINT] Hint 2: the kind of tool you need
> A search from node 0 tells you what can be reached. A search can also notice a circle: it meets a node that it knows already. Be careful with the node you came from.

> [!HINT] Hint 3: almost the whole plan
> A tree with n nodes has exactly n − 1 edges. If the number is different, return false at once. If it is right, it is enough to check that a search from node 0 reaches all nodes. Work out why a circle is impossible then.

**Check yourself before revealing the walkthrough**

- [ ] One node without edges gives `true`
- [ ] Example 3 gives `false`, although it has n − 1 edges
- [ ] A single edge is not taken for a circle
- [ ] I can explain why n − 1 edges and "all reachable" exclude a circle
- [ ] I know which one of the two properties I check, and which one I get for free

## 3. Interview script: understand the problem (≈3 min)

**Me:** I should decide whether the graph is a tree. There is no root given. So you mean a tree in the sense of graphs: connected and without cycles?

**Interviewer:** Yes. Any node could be the root.

**Me:** Good. Then the number 0 has no special role either. I may start my search there. The edges have no direction?

**Interviewer:** Right.

**Me:** Is a single node without edges a tree?

**Interviewer:** Yes.

**Me:** And two nodes without an edge are not, because they aren't connected. Can the same edge appear twice?

**Interviewer:** No. And `[1, 0]` doesn't appear if `[0, 1]` is there. Would it matter?

**Me:** It would. Two edges between the same nodes are a small circle: you go over one and come back over the other. A solution that says "never go back to the node I came from" would miss it. I'll remember that. Now let me look at both ways to fail.

```text
Example 2                  two pieces               Example 3

0 --- 1 --- 2              0 --- 1                  0 --- 1     3
      | \   |                                        \   /      |
      4  \  |              2 --- 3                     2        4
          \ |
            3
connected, a circle        no circle, in pieces     circle AND in pieces
5 nodes, 5 edges           4 nodes, 2 edges         5 nodes, 4 edges
```

**Me:** The third one is interesting. It has one edge less than nodes, like a real tree. So the number of edges alone proves nothing. But the first two have a wrong number. Maybe the number is useful together with something else.

**Interviewer:** Keep that in mind.

### Given constraints

These are from NeetCode's statement of the problem (LeetCode's own version is premium).

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2000 | There is always a node 0 where a search can start. A recursion is at most 2000 calls deep. |
| 0 ≤ edges.length ≤ 5000 | The edges can be too few or too many for a tree. Even E searches, about 3.5 · 10^7 steps, would be fast enough. |
| No edge from a node to itself | Such an edge would be a circle at once. |
| No repeated edges, in either direction | "Skip the node I came from" is a correct rule only because of this. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "Tree" means connected and without a circle, with no fixed root | I may start anywhere. |
| One node without edges is a tree | The code must return `true` for `n = 1` and `[]`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All node numbers in the edges are valid | The statement says so. I write no check. |
| The edge array must not be changed | Nothing in the statement allows it. |

### Edge cases I will keep in mind

- One node, no edges: `true`.
- Two nodes, no edges: `false`.
- Two nodes, one edge: `true`.
- Two pieces without a circle: `n = 4`, `[[0, 1], [2, 3]]`.
- Only a circle: `n = 3`, `[[0, 1], [1, 2], [2, 0]]`.
- Node 0 is alone, and the circle is elsewhere: `n = 4`, `[[1, 2], [2, 3], [3, 1]]`.
- A path of 2000 nodes.

## 4. Think out loud: from first idea to best solution

> "I can test the definition with a search per edge: in a tree, every edge is needed. That's many searches. One depth-first search can check both properties at the same time, if I take care of the edge I came by. And then the count of the edges makes it even simpler, because it replaces the search for a circle."

### Approach 1: Is every edge needed?

#### What I say out loud

> "First I check that everything can be reached. Then I ask whether there's a circle. An edge on a circle can be left out, and everything is still connected, because you can go around the other way. So I leave out each edge once and search again. If the graph is still connected, the edge was on a circle, and it's not a tree."

#### Intuition

A tree is a network without spare parts. Take away any edge, and it falls apart. In Example 1, leaving out `[0, 1]` cuts off nodes 1 and 4.

In a graph with a circle, there is at least one spare edge. In Example 2, leaving out `[1, 2]` changes nothing for the visitors: they go 1 → 3 → 2.

#### Algorithm

1. Search from node 0 with all edges. If fewer than n nodes are reached, return `false`.
2. For each edge: search from node 0 without this edge. If all n nodes are still reached, return `false`.
3. Return `true`.

#### Why it is correct

- **Connected:** step 1 checks this directly. Edges work both ways. So if node 0 reaches all nodes, every node reaches every other one, over node 0.
- **A circle is found.** If there is a circle, take any edge a–b on it. Every route that uses a–b can go around the circle instead. So the graph is still connected without a–b, and step 2 returns `false`.
- **No false alarm.** If the graph is still connected without a–b, there is another route from a to b. This route and the edge a–b form a circle. So `false` is right.

#### Dry run

Example 1, `[[0, 1], [0, 2], [0, 3], [1, 4]]`:

| Left out | Reached from node 0 | Number | Decision |
|---|---|---|---|
| nothing | 0, 1, 2, 3, 4 | 5 | connected, go on |
| [0, 1] | 0, 2, 3 | 3 | needed |
| [0, 2] | 0, 1, 3, 4 | 4 | needed |
| [0, 3] | 0, 1, 2, 4 | 4 | needed |
| [1, 4] | 0, 1, 2, 3 | 4 | needed, return `true` |

Example 2, `[[0, 1], [1, 2], [2, 3], [1, 3], [1, 4]]`:

| Left out | Reached from node 0 | Number | Decision |
|---|---|---|---|
| nothing | all | 5 | connected, go on |
| [0, 1] | 0 | 1 | needed |
| [1, 2] | all | 5 | not needed: a circle, return `false` |

For Example 3, the first search reaches only 0, 1 and 2, so it returns `false` at once.

#### Java code

```java title="Approach 1: is every edge needed?"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public boolean validTree(int n, int[][] edges) {
        if (reached(n, edges, -1) != n) return false;                // not connected
        for (int skip = 0; skip < edges.length; skip++) {
            if (reached(n, edges, skip) == n) return false;          // this edge was not needed
        }
        return true;
    }

    /** How many nodes can be reached from node 0 if edge number skip is left out. */
    private static int reached(int n, int[][] edges, int skip) {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int i = 0; i < edges.length; i++) {
            if (i == skip) continue;
            neighbours.get(edges[i][0]).add(edges[i][1]);
            neighbours.get(edges[i][1]).add(edges[i][0]);
        }
        boolean[] seen = new boolean[n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[0] = true;
        queue.add(0);
        int count = 0;
        while (!queue.isEmpty()) {
            int node = queue.remove();
            count++;
            for (int next : neighbours.get(node)) {
                if (!seen[next]) {
                    seen[next] = true;
                    queue.add(next);
                }
            }
        }
        return count;
    }
}
```

#### Time complexity

**O(E · (n + E))**, where n is the number of nodes and E the number of edges. There are up to E + 1 searches. Each of them builds the neighbour lists, which takes n + E steps, and then visits up to n nodes. For a tree with 2000 nodes, I counted 2,001,000 visits and about 8 million entries put into lists. For E = 5000 the limit is about 3.5 · 10^7 steps. By the rough guide of 10^8 simple steps per second, this passes. It is still a lot of repeated work.

#### Space complexity

**O(n + E)** for the lists, the marks and the queue of one search.

#### The bridge to the next approach

> "Each search does almost the same as the one before. And I use it in a strange way: I leave out an edge to find out whether there's a second route. But a single search can notice a second route by itself. It's the moment when it comes to a node that it knows already. If there are two routes to a node, the search will come by both."

### Approach 2: One search that watches for circles

#### What I say out loud

> "I do one depth-first search from node 0. At each node, I look at all neighbours. The node I came from is no surprise, I skip it. If another neighbour is marked already, I have found a second way to it, so there's a circle. If the search ends without a circle, I check that every node is marked."

#### Intuition

Walk through the graph with a piece of chalk, and mark each node. If you come to a node that has a mark, you have walked in a circle. There is one exception. From node 1 you see node 0, which has a mark. But you came from there a moment ago, over the same edge. That is not a circle.

So each call needs to know two things: where it is, and where it came from. What does a call promise? `findsCycle(node, parent)` returns `true` if it meets a circle in the part of the graph behind `node`. The lesson [[a8-cycle-undirected|Cycle Detection in Undirected Graphs]] treats this in full.

```mermaid title="The search on Example 2, in order"
flowchart TD
    A["0, came from nowhere"] --> B["1, came from 0"]
    B --> C["2, came from 1"]
    C --> D["3, came from 2"]
    D -->|"neighbour 2: came from there, skip"| D
    D -.->|"neighbour 1: marked, a circle"| B
```

The dotted arrow is the edge that closes the circle 1 → 2 → 3 → 1. Node 4 is never visited. One circle is enough for the answer.

#### Algorithm

1. Build the neighbour lists.
2. Start `findsCycle(0, −1)`. The −1 means "came from nowhere".
3. In a call: mark the node. For each neighbour:
   - it is the parent: skip it;
   - it is marked: return `true`;
   - otherwise call `findsCycle(neighbour, node)`, and pass a `true` on.
4. If a circle was found, return `false`.
5. Return `true` if all nodes are marked, otherwise `false`.

#### Why it is correct

- **A reported circle is real.** At the moment of the report, the neighbour is marked and is not the parent. Two different routes lead to it: the edge I am looking at, and the way the search has taken. So there is a circle.
- **No circle is missed** in the part that is reached. Assume that the search ends without a report. Then every edge it looked at led either to a new node or back to the parent. So the edges it used are exactly those of the calls: each node except node 0 was reached over one edge. That is a tree.
- **Both properties are checked.** A circle in a part that is not reached stays unseen. But then some node is unmarked, and step 5 returns `false` anyway.
- **The rule about the parent** needs the guarantee that no edge is repeated. With two edges between 0 and 1, there would be a circle, and this rule would skip it.

#### Dry run

Example 1. The neighbours: 0 has 1, 2, 3; 1 has 0, 4; 2 has 0; 3 has 0; 4 has 1.

| Call | Neighbours, one by one | Marked afterwards |
|---|---|---|
| 0, from −1 | 1 is new, call | 0 |
| 1, from 0 | 0 is the parent; 4 is new, call | 0, 1 |
| 4, from 1 | 1 is the parent; done | 0, 1, 4 |
| back in 1, back in 0 | 2 is new, call | 0, 1, 4 |
| 2, from 0 | 0 is the parent; done | 0, 1, 2, 4 |
| back in 0 | 3 is new, call | 0, 1, 2, 4 |
| 3, from 0 | 0 is the parent; done | all |

No circle, all marked: `true`. In Example 2, the calls are 0, 1, 2, 3 as in the picture. Node 3 skips its parent 2 and sees node 1, which is marked: `false`. In Example 3, the calls are 0, 1, 2. Node 2 skips its parent 1 and sees 0, which is marked: `false`.

#### Java code

```java title="Approach 2: one search that watches for circles"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public boolean validTree(int n, int[][] edges) {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int[] edge : edges) {
            neighbours.get(edge[0]).add(edge[1]);
            neighbours.get(edge[1]).add(edge[0]);
        }
        boolean[] seen = new boolean[n];
        if (findsCycle(0, -1, neighbours, seen)) return false;
        for (boolean s : seen) {
            if (!s) return false;                      // a node that node 0 cannot reach
        }
        return true;
    }

    /** Walks on from node, which was reached from parent. True as soon as a cycle is found. */
    private static boolean findsCycle(int node, int parent, List<List<Integer>> neighbours, boolean[] seen) {
        seen[node] = true;
        for (int next : neighbours.get(node)) {
            if (next == parent) continue;              // the edge we came by
            if (seen[next]) return true;               // a second way to a node we know
            if (findsCycle(next, node, neighbours, seen)) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n + E)**. Building the lists takes n + E steps. There is at most one call per node. If there is no circle, the calls read each list once, which is 2(n − 1) entries at most. If there is one, the search stops early.

#### Space complexity

**O(n + E)** for the lists and the marks. The recursion can be n calls deep, if the graph is a path. For n = 2000 I tested this with Java 17 and the default stack without a problem. On my laptop, a similar search failed only after about 24,000 nested calls. This number depends on the machine.

#### The bridge to the next approach

> "That's linear, and it's a good answer. But the rule about the parent is easy to get wrong. Let me go back to my drawing. All trees with five nodes have four edges. If I know the number of edges, do I still need to look for circles? A graph with more than n − 1 edges must have one. One with fewer can't be connected. And with exactly n − 1 edges, I think one of the two properties follows from the other."

### Approach 3: Count the edges, then check that all is connected (recommended)

#### What I say out loud

> "A tree with n nodes has exactly n − 1 edges. So if the number is different, I return false right away. If it is n − 1, I only check whether node 0 reaches all nodes. I don't look for circles at all. If there were one, one edge would be wasted, and the other n − 2 edges could not connect n nodes."

#### Intuition

Think of the edges as a budget. At the start you have n separate nodes, so n groups. An edge joins at most two groups. To get from n groups to one, you need n − 1 edges **that all do something**. An edge that closes a circle does nothing, because its two ends are in the same group already.

```text
n = 5: the budget is 4 edges

Example 1:  5 groups -> 4 -> 3 -> 2 -> 1      every edge joined two groups
Example 3:  5 groups -> 4 -> 3 -> 3 -> 2      [2, 0] was wasted
                                              one group too many at the end
```

So with exactly n − 1 edges, a circle always shows itself: some node cannot be reached. That is why one check is enough.

#### Algorithm

1. If `edges.length != n − 1`, return `false`.
2. Build the neighbour lists.
3. Search from node 0 with a queue (breadth-first search) and count the reached nodes.
4. Return whether the count is n.

#### Why it is correct

- **`false` in step 1 is right.** Each edge lowers the number of groups by at most 1. With fewer than n − 1 edges, at least two groups are left, so it is not connected. With more than n − 1 edges, at least one edge has not lowered the number: even if the graph ends as one group, only n − 1 edges could lower it. This edge joined two nodes that could reach each other already. So it closed a circle.
- **`false` in step 4 is right.** Some node cannot be reached.
- **`true` is right.** The graph is connected and has n − 1 edges. From n groups to 1 group, the number went down n − 1 times. So each of the n − 1 edges lowered it, and none closed a circle.

**The rule behind it:** of the three facts "connected", "no circle" and "n − 1 edges", any two give you the third one.

**The 25-second version to say to the interviewer:**

> "Start with n separate nodes. Each edge joins at most two groups. To end with one group you need n − 1 edges that all join something. So a tree has exactly n − 1 edges. If the count is right and everything is connected, no edge was wasted, and a wasted edge is exactly one that closes a circle. So I check the count, and then I do one search."

#### Dry run

Example 1: four edges, n − 1 = 4, go on.

| Taken out | New neighbours | Queue afterwards | Reached |
|---|---|---|---|
| start | | 0 | 1 |
| 0 | 1, 2, 3 | 1, 2, 3 | 4 |
| 1 | 4 | 2, 3, 4 | 5 |
| 2, 3, 4 | none | empty | 5 |

5 = n: `true`.

Example 2 has five edges, and 5 ≠ 4: `false`, without any search.

Example 3 has four edges, so the count is fine:

| Taken out | New neighbours | Queue afterwards | Reached |
|---|---|---|---|
| start | | 0 | 1 |
| 0 | 1, 2 | 1, 2 | 3 |
| 1, 2 | none | empty | 3 |

3 ≠ 5: `false`. The search never noticed the circle 0–1–2. It noticed that two nodes are missing, and that is the same thing here.

#### Java code

```java title="Approach 3: count the edges, then check that all is connected (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public boolean validTree(int n, int[][] edges) {
        if (edges.length != n - 1) return false;       // too few to connect, or one too many

        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int[] edge : edges) {
            neighbours.get(edge[0]).add(edge[1]);
            neighbours.get(edge[1]).add(edge[0]);
        }

        boolean[] seen = new boolean[n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[0] = true;
        queue.add(0);
        int reached = 1;
        while (!queue.isEmpty()) {
            int node = queue.remove();
            for (int next : neighbours.get(node)) {
                if (!seen[next]) {
                    seen[next] = true;
                    reached++;
                    queue.add(next);
                }
            }
        }
        return reached == n;
    }
}
```

#### Time complexity

**O(n)**. That is not a typing error: after the first line, E is n − 1. If the number of edges is wrong, the method takes one comparison. Otherwise it builds lists with 2(n − 1) entries, and it takes each node out of the queue at most once.

#### Space complexity

**O(n)** for the lists, the marks and the queue, for the same reason. There is no recursion.

#### The bridge to the next approach

> "The count needs all edges at the start. If they arrived one by one, I'd like to say 'stop, this one closes a circle' at the right moment. And the picture with the groups that join is an algorithm by itself. That's union-find."

### Alternative: union-find

This version is useful when the edges come one at a time, or when you should name the edge that breaks the tree.

#### What I say out loud

> "Every node starts as its own group. For each edge, I look up the groups of both ends. If they are the same, the edge closes a circle, and I return false. Otherwise I merge them. At the end, there must be exactly one group."

#### Intuition

This is the budget picture as a program. The groups are trees of parent pointers, and the root of each tree is the representative of the group. `find` walks up to the root, and a merge hangs one root below the other. [[nc-number-of-connected-components|Number of Connected Components]] explains the structure and the two rules that make it fast. The lesson is [[a8-union-find|Union-Find]].

The new part is what we do with an edge inside a group. There, it was ignored. Here, it ends the program.

#### Algorithm

1. Each node is its own group, `groups = n`.
2. For each edge: find both roots. If they are equal, return `false`. Otherwise merge them, and subtract 1 from `groups`.
3. Return whether `groups` is 1.

#### Why it is correct

- **`false` in the loop:** both ends are in the same group, so there is a route between them. With the new edge, that is a circle.
- **`true` at the end:** no edge closed a circle, and there is one group. These are the two properties of a tree.
- **`false` at the end:** more than one group, so it is not connected.

#### Dry run

Example 2, `[[0, 1], [1, 2], [2, 3], [1, 3], [1, 4]]`:

| Edge | Roots | Groups before | Decision |
|---|---|---|---|
| [0, 1] | 0 and 1 | 5 | merge |
| [1, 2] | 0 and 2 | 4 | merge |
| [2, 3] | 0 and 3 | 3 | merge |
| [1, 3] | 0 and 0 | 2 | same group: a circle, return `false` |

In Example 1, all four edges merge something, and one group is left: `true`. In Example 3, the third edge `[2, 0]` finds the root 0 twice: `false`.

#### Java code

```java title="Alternative: union-find"
class Solution {
    public boolean validTree(int n, int[][] edges) {
        int[] parent = new int[n];
        int[] size = new int[n];
        for (int node = 0; node < n; node++) {
            parent[node] = node;
            size[node] = 1;
        }
        int groups = n;
        for (int[] edge : edges) {
            int a = find(parent, edge[0]);
            int b = find(parent, edge[1]);
            if (a == b) return false;                  // both ends were connected already: a cycle
            if (size[a] < size[b]) {
                int t = a;
                a = b;
                b = t;
            }
            parent[b] = a;
            size[a] += size[b];
            groups--;
        }
        return groups == 1;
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

**O(n · α(n))**. The loop can run at most n times. After n − 1 merges there is only one group, and then the next edge returns `false`. α is the inverse Ackermann function, at most 4 in practice.

#### Space complexity

**O(n)**: two arrays. There are no neighbour lists.

## 5. Comparison table

n = number of nodes (at most 2000), E = number of edges (at most 5000). α is the inverse Ackermann function. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Is every edge needed? | O(E · (n + E)) | O(E · (n + E)) | O(n + E) |
| 2. One search that watches for circles | O(n + E) | O(n + E) | O(n + E) |
| 3. Count, then check that all is connected | O(n) | O(n) | O(n) |
| Alt. Union-find | O(n · α(n)) | O(n · α(n)) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Is every edge needed? | Follows from the meaning of "no spare parts" | A search per edge | As a check for the other versions |
| 2. One search that watches for circles | Works for any number of edges; can show the circle | The rule about the parent; recursion | You must print a circle |
| 3. Count, then check that all is connected | Shortest; no rule about parents | Needs the small proof; says nothing about where the problem is | The answer |
| Alt. Union-find | Names the edge that closes a circle; no lists | More code | Edges arrive one at a time |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. One comparison and one plain search. The search is the standard one, with nothing special in it.

**Is it optimal?** Yes, up to constant factors. If there are n − 1 edges, a correct algorithm must look at essentially all of them in the worst case: change one end of one edge, and a tree can turn into a circle with a separate piece. So there is an Ω(n) lower bound for these inputs.

**When another one is better in practice:** if a user asks "why is it not a tree?", you need Approach 2 (it can print a circle) or union-find (it names the edge).

**When to stop:** after the proof that one check is enough. There is no faster way, and the constraints are small.

## 7. Interview script: code it and test it

### What I say while coding

> "The first line compares the number of edges with n − 1. This line does half of the work: afterwards I can forget about circles."

> "It also protects me. If someone gives me 5000 edges for 200 nodes, I return at once."

> "Then the neighbour lists. Each edge goes in twice."

> "I mark a node when I put it into the queue, and I count at the same moment. `reached` starts at 1, because node 0 is in already."

> "I don't treat the node I came from in a special way. It's marked, so it's skipped like any other. I don't draw any conclusion from a marked node here."

### Testing out loud

**A tree:** Example 1. Four edges, reached 5. Returns `true`. Correct.

**A circle:** Example 2. Five edges instead of four. Returns `false`. Correct.

**Right number, wrong shape:** Example 3. Four edges, reached 3. Returns `false`. Correct.

**One node, no edges:** 0 = 1 − 1. The queue holds node 0, `reached` is 1. Returns `true`. Correct.

**Two nodes, no edges:** 0 ≠ 1. Returns `false`. Correct.

**Two nodes, one edge:** 1 = 1. Reached 2. Returns `true`. Correct.

**Two pieces:** `n = 4`, `[[0, 1], [2, 3]]`. 2 ≠ 3. Returns `false`. Correct.

**Only a circle:** `n = 3`, `[[0, 1], [1, 2], [2, 0]]`. 3 ≠ 2. Returns `false`. Correct.

**Node 0 alone:** `n = 4`, `[[1, 2], [2, 3], [3, 1]]`. 3 = 3, go on. Node 0 has no neighbours, reached 1. Returns `false`. Correct.

**A path of 2000 nodes:** 1999 edges, reached 2000. Returns `true`. The queue never holds more than one node.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Meaning of "tree", one node, repeated edges |
| Two ways to fail | 3 min | A circle, two pieces, and both together |
| First solutions | 5 min | Leaving out edges; one search with the parent rule |
| Count of edges | 4 min | The groups that join; any two facts give the third |
| Code | 5 min | One comparison, one search |
| Trace | 4 min | Example 3 and the single node |
| Challenges and follow-ups | the rest, about 21 min | Which edge to remove, directed edges, edges over time |

**Where the time should go:** into the proof. The code is a standard search. The interviewer will ask why you don't look for circles, and that answer decides.

**If you get stuck:**

1. Check the two properties one after the other, each with its own search. That is a correct answer.
2. If the search for circles returns `true` for every graph, you forgot the node you came from.
3. If you don't believe the rule with n − 1, try to draw a graph with 5 nodes and 4 edges that is connected and has a circle. After a few tries, you will see where the edge is missing.

## 9. Interviewer challenges

### About the count

#### You never look for a cycle. How can you be sure that there is none?

**What they are testing:** whether you can prove the shortcut, or have only heard about it.

**How to reason:** count groups. Every edge lowers their number by one or not at all. Compare how often it must go down with how many edges there are.

**What I say:** "At the start there are n groups, and at the end one, because I checked that everything is connected. So the number went down n − 1 times. I have exactly n − 1 edges, so each of them lowered it. An edge that closes a cycle doesn't lower it, because its ends are in the same group already. So there's no such edge."

**Nuance:** the order in which I imagine adding the edges does not matter. In any order, a cycle has a last edge, and this one is wasted.

#### Could you check "no cycle" instead of "connected", together with the count?

**What they are testing:** whether you understand the rule as a symmetric one.

**How to reason:** if no edge closes a cycle, then every edge lowers the number of groups.

**What I say:** "Yes. With n − 1 edges and no cycle, every edge joins two groups. So n − (n − 1) = 1 group is left, and it's connected. That's what union-find does: if I check the count first, I don't have to look at the number of groups at the end."

**Nuance:** checking the connection is easier to write, because no special rule for the parent is needed. That is why I prefer it.

### About the details

#### Why does the search in Approach 2 need the parent, and yours does not?

**What they are testing:** whether you know what conclusion is drawn from a marked node.

**How to reason:** compare what each version does when it meets a marked neighbour.

**What I say:** "In Approach 2, a marked neighbour means 'circle found', and it returns. The node I came from is always marked, so without the exception, a single edge 0–1 would count as a circle. I tried it: for n = 2 with one edge it returns false. In my version, a marked neighbour means only 'I was there', and I skip it."

**Nuance:** the exception for the parent is correct only without repeated edges. If they were allowed, I would remember the number of the edge I came by, instead of the node.

#### What if the edges had directions?

**What they are testing:** whether you notice that the definition changes.

**How to reason:** in a rooted tree with arrows from parent to child, each node except the root has exactly one incoming arrow.

**What I say:** "Then I'd ask what a tree means here. Usually there's one root that reaches everything, and every other node has exactly one parent. So I count the incoming edges. Exactly one node must have none, all others one. Then I search from this node, and all must be reached. The last step is needed: a circle that is separate from the root also has one incoming edge per node."

**Nuance:** [[nc-find-the-town-judge|Find the Town Judge]] uses the same kind of counting with incoming and outgoing edges.

## 10. Follow-up questions the interviewer might ask

**"There is exactly one edge too many. Which one can be removed?"**
That is [[nc-redundant-connection|Redundant Connection]]. Go through the edges with union-find. The first edge whose ends are in the same group closes the circle. O(n · α(n)) time, O(n) space.

**"How many edges must be added or removed to make it a tree?"**
Count the groups c. Wasted edges are E − (n − c). Remove all of them, and add c − 1 new ones. O(n + E) time. The part about adding is [[cses-building-roads|Building Roads]].

**"Is the graph a forest, a set of separate trees?"**
Now only circles are forbidden. A graph has no circle exactly when E = n − c. So count the groups with a search and compare. O(n + E) time. The lesson [[a8-connected-components|Connected Components]] has a section about this formula.

**"Edges arrive one at a time. Tell me when it becomes a tree, and when it is broken for good."**
Union-find with a counter. It is a tree when the counter reaches 1 for the first time. It is broken forever with the first edge inside a group, because later edges cannot remove a circle. O(α(n)) per edge on average.

**"Which node should be the root, if the tree should be as low as possible?"**
That is [[nc-minimum-height-trees|Minimum Height Trees]]. The best roots lie in the middle of the longest path. O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only the number of edges.** Example 3 has n − 1 edges, and it is not a tree.
- **Checking only for circles.** `n = 4`, `[[0, 1], [2, 3]]` has no circle, but it is in two pieces.
- **Searching for a circle only from node 0 and stopping there.** For `n = 4`, `[[1, 2], [2, 3], [3, 1]]`, the search sees node 0 and nothing else. The answer is still right if you check afterwards that all nodes were marked.
- **Thinking of 0 as the root.** Every node of a tree can be the root. No node is special.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Forgetting the node you came from
> Without the line `if (next == parent) continue;`, Approach 2 returns `false` for `n = 2` and `[[0, 1]]`. Every edge looks like a circle, seen from its other end.

> [!MISTAKE] Not checking the marks at the end
> If Approach 2 returns `true` as soon as no circle was found, `n = 4` with `[[0, 1], [2, 3]]` gives `true`. The nodes 2 and 3 were never visited.

- **Using −1 for "no parent" when −1 could be a node.** Here the nodes start at 0, so −1 is safe.
- **`edges.length > n - 1` instead of `!=`.** The method is still right, because the search finds the missing nodes. But the proof is about "exactly n − 1".
- **Counting `reached` when a node is taken out, and starting at 1.** Then node 0 is counted twice. Count at one place only.

## 12. Pattern recognition

**The pattern:** combine a count with a search. If two of the facts "connected", "no circle" and "n − 1 edges" hold, you get the third one for free.

**Signals in the problem statement:**

- "Is this a tree?", "exactly one path between any two nodes".
- A network without spare links, where every link matters.
- Nodes from 0 to n − 1 and a list of edges without direction.

**Related problems in this list:**

- [[nc-number-of-connected-components|Number of Connected Components]]: the same groups, but only counted.
- [[nc-redundant-connection|Redundant Connection]]: a tree with one edge too many.
- [[cses-building-roads|Building Roads]]: how many edges are missing for a connected graph.
- [[cses-round-trip|Round Trip]]: find a circle and print it.
- [[nc-minimum-height-trees|Minimum Height Trees]]: you know that it is a tree, and look for the best root.

**Takeaway:** before you write a search for two properties, ask whether a simple count gives you one of them.

## 13. 60-second revision card

**Key insight:** a tree has exactly n − 1 edges. With exactly n − 1 edges, "connected" already means "no circle", because no edge can be wasted.

**Invariant:** with every edge, the number of groups goes down by 1, or the edge closes a circle.

**Complexity:** O(n) time and space, after the comparison of the number of edges.

**Code skeleton:**

```java title="Graph Valid Tree: the core" fragment="public boolean validTree(int n, int[][] edges)"
if (edges.length != n - 1) return false;              // the count excludes cycles later on
List<List<Integer>> adj = new ArrayList<>();
for (int i = 0; i < n; i++) adj.add(new ArrayList<>());
for (int[] e : edges) {
    adj.get(e[0]).add(e[1]);
    adj.get(e[1]).add(e[0]);
}
boolean[] seen = new boolean[n];
ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(0));
seen[0] = true;
int reached = 1;
while (!queue.isEmpty()) {
    for (int next : adj.get(queue.remove())) {
        if (!seen[next]) {
            seen[next] = true;
            reached++;
            queue.add(next);
        }
    }
}
// connected with n - 1 edges: a tree
return reached == n;
```

**Main traps:**

- The count alone is not enough: a triangle and a separate edge.
- One node without edges is a tree.
- When you search for circles: skip the parent, and check afterwards that all nodes were reached.
- The parent rule breaks with repeated edges.

**What to say in one breath:** "A tree is connected and has no circle. n nodes need n − 1 edges to be connected, and with exactly n − 1 none of them can be wasted on a circle. So I compare the number of edges with n − 1, and then one BFS from node 0 must reach all nodes. O(n)."
