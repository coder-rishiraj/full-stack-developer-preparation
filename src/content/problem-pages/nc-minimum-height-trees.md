---
problemId: nc-minimum-height-trees
title: Minimum Height Trees
source: neetcode
sourceUrl: https://leetcode.com/problems/minimum-height-trees/
difficulty: medium
patterns: [graphs, bfs, trees]
relatedLessons: [a8-topological-sorting, a8-bfs, a6-diameter, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a tree as a graph: n nodes with the numbers 0 to n − 1, and n − 1 edges without a direction. Any node can be chosen as the root. Then the tree hangs down from it, and its height is the number of edges on the longest way from the root down to a leaf. Some roots give a smaller height than others. Return all nodes for which the height is as small as possible, in any order.

**Example 1**

- Input: `n = 4`, `edges = [[1, 0], [1, 2], [1, 3]]`
- Output: `[1]`
- Why: with node 1 as the root, all others are one step below, so the height is 1. With any other root the height is 2.

**Example 2**

- Input: `n = 6`, `edges = [[3, 0], [3, 1], [3, 2], [3, 4], [5, 4]]`
- Output: `[3, 4]`
- Why: from node 3, the farthest node is 5, two steps away. From node 4, the farthest ones are 0, 1 and 2, also two steps away. Every other root has height 3.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^4.
- There are exactly n − 1 edges, and they form a tree. So everything is connected, and there is no cycle.
- No edge is repeated, and no node is joined to itself.
- The answer may be returned in any order.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Draw trees. Almost everything in this problem can be seen on paper.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw the tree with the edges `[1, 0]`, `[1, 2]`, `[1, 3]`, `[3, 4]`, `[4, 5]`, `[5, 6]`. Write next to each node the height you get when it is the root.
3. Is the node with the most neighbours a best root?
4. Say a solution that is certainly correct, and count its steps for 20,000 nodes.
5. Draw a few more trees, and count how many best roots they have. Can you get three?

Open a hint only after three minutes without progress.

> [!HINT] Hint 1: a small nudge
> A node at the edge of the tree is never a good root, if there are at least three nodes. Its only neighbour is always better. Which nodes can you rule out at once?

> [!HINT] Hint 2: the kind of tool you need
> The best roots are in the middle. There are two ways to find the middle: find a longest path in the tree and take its centre, or come from the outside and remove the leaves layer by layer.

> [!HINT] Hint 3: almost the whole plan
> Count the neighbours of each node. Put all nodes with one neighbour into a list. Remove this whole layer, lower the counts of their neighbours, and collect the nodes that have one neighbour left now. Repeat while more than two nodes remain. The nodes that remain are the answer.

**Check yourself before revealing the walkthrough**

- [ ] The tree from step 2 gives nodes 3 and 4, not node 1
- [ ] One single node gives `[0]`
- [ ] Two nodes give both of them
- [ ] I can explain why there are never three best roots
- [ ] I remove complete layers, not one leaf after the other

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get a tree without a root. I choose the root so that the height is as small as possible, and I return all roots that reach this minimum. Is the height counted in edges?

**Interviewer:** Yes, the edges on the longest way down.

**Me:** So a single node has height 0. Is the input always a tree? Or do I have to check that?

**Interviewer:** It's guaranteed.

**Me:** Good. Then between any two nodes there's exactly one path. The height for a root is the distance to the node that is farthest away. My first guess would be the node with the most neighbours. Let me test it.

```text
0 --- 1 --- 3 --- 4 --- 5 --- 6
      |
      2

root      0   1   2   3   4   5   6
height    5   4   5   3   3   4   5
```

**Me:** Node 1 has three neighbours, more than any other. But its height is 4, because node 6 is far away. The best roots are 3 and 4. So the number of neighbours is not the point. What counts is the position in the middle.

**Interviewer:** In the middle of what?

**Me:** Of the longest path, I think. The longest path here is 0–1–3–4–5–6, with five edges. Its middle is the edge between 3 and 4. A root somewhere else is farther away from at least one end.

**Interviewer:** How many nodes can the answer have?

**Me:** A path has one middle node or two. So I expect one or two. I'd like to prove that later. And the order of the output doesn't matter?

**Interviewer:** No.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^4 | A search from every root is n² = 4 · 10^8 visits. That is too slow for comfort. I look for something linear. |
| Exactly n − 1 edges, and they form a tree | There is one path between two nodes. In a search, I only have to avoid the node I came from. For n ≥ 2 there are always at least two leaves. |
| Labels from 0 to n − 1 | Arrays instead of maps. |
| No repeated edges | The number of entries in a neighbour list is the number of neighbours. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The height is counted in edges | One node has height 0. For the answer only the comparison matters. |
| The input is always a tree | I need no check for cycles or separate parts. |
| Any order of the output | I don't sort. In my tests I compare sets. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The returned list may be unmodifiable | `List.of` creates such a list. The statement asks only for a `List<Integer>`. |
| The edge array must not be changed | Nothing in the statement allows it. |

### Edge cases I will keep in mind

- One node: `n = 1`, `[]`.
- Two nodes: `n = 2`, `[[0, 1]]`.
- A path with an odd number of nodes: 0–1–2–3–4.
- A star: `n = 5`, all joined with node 4.
- The largest path: 20,000 nodes in a row.

## 4. Think out loud: from first idea to best solution

> "I can compute the height for each root with a search. That's n searches. Then I use what I saw in the drawing: the best roots are the middle of a longest path, and two searches find such a path. And there's a way to reach the middle without knowing the path: remove the leaves again and again, until one or two nodes are left."

### Approach 1: Try every root (too slow)

#### What I say out loud

> "For each node, I do a breadth-first search and find out how far the farthest node is. That's the height with this root. I keep the smallest height so far and all roots that reach it. It's correct, but with 20,000 nodes it's 20,000 searches over the whole tree."

#### Intuition

A **breadth-first search** (BFS) visits the nodes in layers: first the root, then everything one step away, then everything two steps away. So the last node that comes out of the queue is one of the farthest, and its depth is the height. See [[a8-bfs|BFS]].

Because the graph is a tree, I don't need marks for visited nodes. The only visited neighbour of a node is the one it was reached from, its parent.

#### Algorithm

1. Build the neighbour lists.
2. For each node as the root: run a BFS. The depth of the last node in the queue is the height.
3. If the height is smaller than the best one so far, forget the old roots. If it is equal to the best one, add this root.
4. Return the roots.

#### Why it is correct

It computes the height exactly as it is defined, for every possible root. It keeps all roots with the smallest value: whenever a smaller height appears, the list is cleared, and equal heights are added.

#### Dry run

`n = 7`, `edges = [[1, 0], [1, 2], [1, 3], [3, 4], [4, 5], [5, 6]]`, the tree from the interview.

| Root | Height | Best so far | Roots |
|---|---|---|---|
| 0 | 5 | 5 | 0 |
| 1 | 4 | 4 | 1 |
| 2 | 5 | 4 | 1 |
| 3 | 3 | 3 | 3 |
| 4 | 3 | 3 | 3, 4 |
| 5 | 4 | 3 | 3, 4 |
| 6 | 5 | 3 | 3, 4 |

Returns `[3, 4]`. Each row stands for a search over all seven nodes.

#### Java code

```java title="Approach 1: try every root (only for small trees)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> findMinHeightTrees(int n, int[][] edges) {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int[] edge : edges) {
            neighbours.get(edge[0]).add(edge[1]);
            neighbours.get(edge[1]).add(edge[0]);
        }

        int best = n;                                  // larger than every possible height
        List<Integer> roots = new ArrayList<>();
        for (int root = 0; root < n; root++) {
            int height = heightFrom(root, neighbours);
            if (height < best) {
                best = height;
                roots.clear();                         // the old ones are not the best any more
            }
            if (height == best) roots.add(root);
        }
        return roots;
    }

    /** The height of the tree when it hangs from root: the number of levels below it. */
    private static int heightFrom(int root, List<List<Integer>> neighbours) {
        int n = neighbours.size();
        int[] queue = new int[n];
        int[] depth = new int[n];
        int[] parent = new int[n];
        int tail = 0;
        parent[root] = -1;
        queue[tail++] = root;
        for (int head = 0; head < tail; head++) {
            int node = queue[head];
            for (int next : neighbours.get(node)) {
                if (next != parent[node]) {            // in a tree, that is the only way back
                    parent[next] = node;
                    depth[next] = depth[node] + 1;
                    queue[tail++] = next;
                }
            }
        }
        return depth[queue[n - 1]];                    // the last node is on the deepest level
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes. Each search visits all n nodes and reads 2(n − 1) list entries. For n = 20,000 that is 4 · 10^8 visits and 8 · 10^8 entries. By the rough guide of 10^8 simple steps per second, it takes on the order of ten seconds.

#### Space complexity

**O(n)**: the neighbour lists with 2(n − 1) entries, and three arrays for one search. They can be freed after each search.

#### The bridge to the next approach

> "In the table, the heights go down towards the middle and up again on the other side: 5, 4, 3, 3, 4, 5 along the path from 0 to 6. The farthest node is always one of the two ends of this longest path. So the other nodes don't influence the height at all. If I find a longest path, I can read off the answer: its middle."

### Approach 2: Find a longest path and take its middle

#### What I say out loud

> "A longest path in a tree is called its diameter. I can find one with two searches. The first one starts anywhere, and its farthest node is one end. The second one starts at this end, and its farthest node is the other end. If I remember the parents in the second search, I can walk back and collect the path. Then I take the middle node, or the two middle nodes."

#### Intuition

Look at the longest path as a stick, and at the rest of the tree as threads that hang from it. The threads are short: a long one would make a longer path. If you hold the stick in the middle, both ends hang equally low.

One fact explains the whole problem. Let D be the length of a longest path, and let M be its midpoint. If D is even, M is a node. If D is odd, M is the middle of an edge.

**The height with root x is dist(x, M) + D / 2.**

```text
D = 5, so D/2 = 2.5, and M is in the middle of the edge 3-4

0 --- 1 --- 3 -- M -- 4 --- 5 --- 6
      |
      2

node             0     1     2     3     4     5     6
dist to M       2.5   1.5   2.5   0.5   0.5   1.5   2.5
+ 2.5            5     4     5     3     3     4     5
```

These are exactly the heights from the first approach. The proof follows below.

The lesson [[a6-diameter|Diameter]] shows another way to find D, with one recursion from the bottom to the top.

#### Algorithm

1. Build the neighbour lists.
2. BFS from node 0. The last node in the queue is `oneEnd`.
3. BFS from `oneEnd`, with parents. The last node is `otherEnd`.
4. Follow the parents from `otherEnd` back to `oneEnd` and collect the path.
5. If the path has an odd number of nodes, return the one in the middle. Otherwise return the two in the middle.

#### Why it is correct

- **No node is farther than D / 2 from M.** Assume that some node z was. The two halves of the longest path leave M in different directions. At least one of them goes in another direction than the way to z. Join this half with the way to z. The result is a path longer than D / 2 + D / 2 = D. That is a contradiction.
- **The formula for the height.** Take any root x. On the one hand, no node is farther from x than dist(x, M) + D / 2: go over M. On the other hand, at least one end of the longest path lies in another direction from M than x. The way from x to this end leads over M, and has exactly this length. So this is the height.
- **The answer is the middle.** The height is smallest where dist(x, M) is smallest. If M is a node, that is only M itself. If M is the middle of an edge, these are the two ends of this edge. So there are **never more than two** best roots.
- **Two searches find a longest path.** Let a be a farthest node from any start s. By the formula, its distance is dist(s, M) + D / 2. The way from s to a is at most dist(s, M) + dist(M, a). So a is at least D / 2 away from M, and thus exactly D / 2. One of the two halves of the longest path leaves M in another direction than the way to a. Joined with the way from M to a, it has length D. So a is an end of a longest path, and the second search measures D from there.

#### Dry run

| Search | Order of the visits | Last node |
|---|---|---|
| from 0 | 0, 1, 2, 3, 4, 5, 6 | 6, so `oneEnd = 6` |
| from 6 | 6, 5, 4, 3, 1, 0, 2 | 2, so `otherEnd = 2` |

The parents after the second search: 2 → 1 → 3 → 4 → 5 → 6. The path has 6 nodes, an even number. The two in the middle are at the positions 2 and 3: nodes 3 and 4. Returns `[3, 4]`.

The path ends in 2, not in 0. Both are equally far from 6, and the last one in the queue wins. There can be several longest paths. They all share the same middle, because the formula for the height does not depend on the path.

#### Java code

```java title="Approach 2: find a longest path and take its middle"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> findMinHeightTrees(int n, int[][] edges) {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int[] edge : edges) {
            neighbours.get(edge[0]).add(edge[1]);
            neighbours.get(edge[1]).add(edge[0]);
        }

        int[] parent = new int[n];
        int oneEnd = farthest(0, neighbours, parent);
        int otherEnd = farthest(oneEnd, neighbours, parent);

        List<Integer> path = new ArrayList<>();        // the longest path, from otherEnd to oneEnd
        for (int node = otherEnd; node != -1; node = parent[node]) path.add(node);
        int length = path.size();
        return length % 2 == 1
                ? List.of(path.get(length / 2))
                : List.of(path.get(length / 2 - 1), path.get(length / 2));
    }

    /** A node with the largest distance from start. Afterwards parent leads from every node back to start. */
    private static int farthest(int start, List<List<Integer>> neighbours, int[] parent) {
        int[] queue = new int[parent.length];
        int tail = 0;
        parent[start] = -1;
        queue[tail++] = start;
        for (int head = 0; head < tail; head++) {
            int node = queue[head];
            for (int next : neighbours.get(node)) {
                if (next != parent[node]) {
                    parent[next] = node;
                    queue[tail++] = next;
                }
            }
        }
        return queue[tail - 1];                        // BFS reaches the farthest nodes last
    }
}
```

#### Time complexity

**O(n)**. There are two searches, and each visits n nodes and reads 2(n − 1) entries. Walking back takes at most n steps. For n = 20,000 that is well under a million steps.

#### Space complexity

**O(n)**: the lists, the parents, one queue at a time, and the path.

#### The bridge to the next approach

> "This is linear, and I can't do better than linear. But I do a lot of things that I don't need: two searches, the parents, the way back, two cases at the end. I only want the middle. Think of a candle that burns at both ends: it goes out in the middle. If I take away the outermost nodes from all sides at the same speed, I arrive at the middle without knowing the longest path."

### Approach 3: Remove the leaves layer by layer (recommended)

#### What I say out loud

> "A leaf is a node with one neighbour. If there are at least three nodes, a leaf is never a best root, because its neighbour is closer to everything else. So I remove all leaves at once. The neighbours lose a connection, and some of them become leaves now. I repeat this until at most two nodes are left. These are the answer."

#### Intuition

It is like peeling an onion. Each round removes the outermost layer. The longest path loses one node at each end, so its middle stays where it is.

```mermaid title="The layers of the example tree"
flowchart LR
    N0["0: layer 1"] --- N1["1: layer 2"]
    N2["2: layer 1"] --- N1
    N1 --- N3["3: stays"]
    N3 --- N4["4: stays"]
    N4 --- N5["5: layer 2"]
    N5 --- N6["6: layer 1"]
```

Node 1 starts with three neighbours. In the first round, it loses 0 and 2. Then only node 3 is left, and node 1 is a leaf. On the other side, 6 goes first, and then 5. After two rounds, 3 and 4 remain.

I don't delete anything from the lists. For each node, I keep a number: how many of its neighbours are still there. This number is called the **degree**. When it drops to 1, the node is a new leaf.

If you know [[a8-topological-sorting|Topological Sorting]] with Kahn's algorithm, this will look familiar. There, you take nodes with no incoming edges left. Here, you take nodes with one connection left.

#### Algorithm

1. If n is 1, return `[0]`.
2. Build the neighbour lists and the degrees. Collect all nodes with degree 1 in `leaves`.
3. While more than two nodes remain:
   - subtract the number of leaves from `remaining`;
   - for each leaf and each of its neighbours: lower the degree of the neighbour by 1. If it is 1 now, put the neighbour into the list for the next round.
   - the next list becomes `leaves`.
4. Return `leaves`.

#### Why it is correct

- **A leaf is never a best root, if there are at least three nodes.** Let l be a leaf and u its only neighbour. From l, every way starts with the step to u. So every other node is one step closer to u. The height of l is at least 2, since there is a third node. And l itself is only 1 away from u. So the height of u is smaller than that of l by one.
- **Removing all leaves does not change the answer.** Take a node x that is not a leaf. A farthest node from x is always a leaf, since otherwise you could go one step further. After the removal, the node before it on the way is still there. All other nodes are at most as far. So the height of every remaining node goes down by exactly 1. Those with the smallest height stay the ones with the smallest height.
- **It ends with one or two nodes.** Every tree with at least two nodes has at least two leaves, so each round removes something. The rest is a tree again. With three or more nodes, not all of them can be leaves, so at least one remains. The loop stops at 1 or 2 nodes.
- **All of them are answers.** With one node left, it is the only candidate. With two nodes, both have height 1 in the small tree, so they are equally good.

This is also a second proof that there are never more than two best roots.

**Invariant:** at the start of each round, the remaining nodes form a tree, `leaves` contains all its leaves, and its best roots are the best roots of the original tree.

**The 30-second version to say to the interviewer:**

> "With at least three nodes, a leaf can't be a best root, because its neighbour is one step closer to everything else. If I remove all leaves at once, the height for every remaining root goes down by exactly one. So the best roots stay the same. I repeat that until one or two nodes are left. Each node is removed once, and each edge is looked at twice, so it's linear."

#### Dry run

| Round | Remaining before | Leaves | Degrees of 0 … 6 before | What happens |
|---|---|---|---|---|
| 1 | 7 | 0, 2, 6 | 1 3 1 2 2 2 1 | 1 goes from 3 to 1, 5 goes from 2 to 1: both are new leaves |
| 2 | 4 | 1, 5 | 1 1 1 2 2 1 1 | 3 goes from 2 to 1, 4 goes from 2 to 1 |
| end | 2 | 3, 4 | 0 1 0 1 1 1 0 | at most two remain, return `[3, 4]` |

Why are the degrees of 0, 2 and 6 zero at the end? In round 2, the code also lowers the numbers of the neighbours that are gone already. They go from 1 to 0. That is harmless, because only a drop to exactly 1 makes a new leaf.

#### Java code

```java title="Approach 3: remove the leaves layer by layer (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> findMinHeightTrees(int n, int[][] edges) {
        if (n == 1) return List.of(0);                 // a single node has no edge, so it is no leaf

        List<List<Integer>> neighbours = new ArrayList<>();
        for (int node = 0; node < n; node++) neighbours.add(new ArrayList<>());
        for (int[] edge : edges) {
            neighbours.get(edge[0]).add(edge[1]);
            neighbours.get(edge[1]).add(edge[0]);
        }

        int[] degree = new int[n];                     // edges to nodes that are still there
        List<Integer> leaves = new ArrayList<>();
        for (int node = 0; node < n; node++) {
            degree[node] = neighbours.get(node).size();
            if (degree[node] == 1) leaves.add(node);
        }

        int remaining = n;
        while (remaining > 2) {
            remaining -= leaves.size();
            List<Integer> nextLeaves = new ArrayList<>();
            for (int leaf : leaves) {
                for (int next : neighbours.get(leaf)) {
                    degree[next]--;
                    if (degree[next] == 1) nextLeaves.add(next);
                }
            }
            leaves = nextLeaves;
        }
        return leaves;
    }
}
```

#### Time complexity

**O(n)**. Building the lists and degrees takes O(n), since there are n − 1 edges. Each node is a leaf in at most one round, and then its list is read once. All lists together have 2(n − 1) entries. The number of rounds does not matter for the sum: a path of 20,000 nodes has 9,999 rounds, but each one handles only two leaves.

#### Space complexity

**O(n)**: the lists, the degrees, and the lists of leaves.

## 5. Comparison table

n = number of nodes (at most 20,000). There are n − 1 edges. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every root | O(n²) | O(n²) | O(n) |
| 2. Longest path and its middle | O(n) | O(n) | O(n) |
| 3. Remove the leaves layer by layer | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every root | The definition as a program; gives the height of every root | 4 · 10^8 visits for the largest tree | Small trees, or as a check for the others |
| 2. Longest path and its middle | Also gives the longest path, its length and the smallest height | Needs a proof for the two searches; parents and two cases | You need the diameter as well |
| 3. Remove the leaves layer by layer | One loop, short proof, one or two nodes come out by themselves | Special case for n = 1; rounds must be complete | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its proof needs only two sentences about leaves. Approach 2 is as fast, and it is a good answer too, if you know the diameter well.

**Is it optimal?** Yes, up to constant factors. In the worst case, a correct algorithm must look at essentially all edges, because moving a single leaf can shift the middle. So there is an Ω(n) lower bound.

**When another one is better in practice:** if somebody also asks for the smallest height itself, Approach 2 has it: the length D of the path, divided by 2 and rounded up. With Approach 3 you count the rounds, and add 1 if two nodes are left.

**When to stop:** after you have explained why a whole layer must go at once. There is nothing faster than linear.

## 7. Interview script: code it and test it

### What I say while coding

> "First the case n = 1. This node has no neighbour, so its degree is 0, and it would never enter the list of leaves."

> "Then the neighbour lists. The degree is the size of the list."

> "The condition is `remaining > 2`. With two nodes left, both are leaves of each other. If I went on, I'd remove both and return nothing."

> "I subtract the size of the whole layer before I go through it. And I collect the new leaves in a separate list. So the layers don't mix."

> "The test is `degree[next] == 1`, exactly 1. A node with many leaves around it goes down step by step: 3, 2, 1, and it is added once, at 1."

### Testing out loud

**Normal case:** the tree with 7 nodes. Leaves 0, 2, 6, then 1, 5, then 3 and 4 remain. Returns `[3, 4]`. Correct.

**One node:** returns `[0]`. Correct.

**Two nodes:** `[[0, 1]]`. Leaves 0 and 1, `remaining` is 2, and the loop does not run. Returns `[0, 1]`. Correct.

**A path with five nodes:** 0–1–2–3–4. Leaves 0 and 4, remaining 3. Then 1 and 3, remaining 1. Node 2 goes from 2 to 1 because of node 1, and is added. Then it goes to 0 because of node 3, and is not added again. Returns `[2]`. Correct.

**A star:** node 4 with the leaves 0, 1, 2, 3. After the round, 1 node remains. The degree of node 4 went 3, 2, 1, 0, and it was added at 1. Returns `[4]`. Correct.

**The largest path:** 20,000 nodes. 9,999 rounds with two leaves each. Returns `[9999, 10000]`, in some order. Correct: these are the two middle nodes of 0 to 19,999.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Height in edges, always a tree, any order |
| Drawing | 5 min | Heights of all roots, counterexample to "most neighbours" |
| First version | 3 min | A BFS per root, 4 · 10^8 visits |
| Leaves | 5 min | Why a leaf is never best; why the heights go down together |
| Code | 8 min | Degrees, layers, `remaining > 2` |
| Trace | 5 min | The example, a star, two nodes |
| Challenges and follow-ups | the rest, about 16 min | At most two centres, all heights, the diameter version |

**Where the time should go:** into the drawing with the heights. When you see 5, 4, 3, 3, 4, 5, the middle is the natural answer, and both fast solutions follow from it.

**If you get stuck:**

1. Give the version with a BFS per root, and write down the heights along the longest path.
2. If the program returns an empty list, look at the condition of the loop, and at n = 1.
3. If it returns a wrong node, check whether you mix two layers.

## 9. Interviewer challenges

### About the idea

#### Why can there never be three best roots?

**What they are testing:** whether your observation is a proof or only an experience with a few drawings.

**How to reason:** either look at the midpoint of the longest path, or at the end of the peeling.

**What I say:** "The height of a root is its distance to the midpoint of a longest path, plus half the length of this path. If the midpoint is a node, only this node has distance 0. If it's in the middle of an edge, the two ends of this edge have distance one half, and all others have more. So it's one or two."

**Nuance:** if there are two, they are always neighbours. The answer has two nodes exactly when the longest path has an odd number of edges.

#### Why do you remove all leaves at once, and not one after the other?

**What they are testing:** whether you know what the proof depends on.

**How to reason:** the proof says that all heights go down by the same amount. That is true only if every direction gets shorter.

**What I say:** "If I remove one leaf, only one direction gets shorter. I tried a version that takes single leaves out of a queue and stops at two nodes. For the star of Example 1, it removes 0 and 2 and stops with 1 and 3. But 3 is not a best root. The stop came in the middle of a layer."

**Nuance:** a queue is fine if you remember where a layer ends, for example by its size at the start of the round. That is the same trick as in a BFS by levels.

### About the alternatives

#### Prove that the farthest node from any start is an end of a longest path.

**What they are testing:** the well-known gap in the solution with two searches. Many candidates use it without knowing why it works.

**How to reason:** use the midpoint M of a longest path with length D. No node is farther from M than D / 2.

**What I say:** "Let s be the start and a the farthest node. From M, at least one end of the longest path lies in another direction than s. This end has distance dist(s, M) + D / 2 from s. So a is at least that far away. The way from s to a is not longer than going over M, so a is at least D / 2 away from M, and that's the maximum. Then a and the end in another direction are D / 2 + D / 2 = D apart. So a is an end of a longest path."

**Nuance:** this is true for trees, and also for trees with positive lengths on the edges. In graphs with cycles it is wrong in general.

#### Could the height of each root be computed faster than one search per root?

**What they are testing:** whether you can get more out of the same insight.

**How to reason:** which nodes can be the farthest one? By the formula, always one of the two ends of a longest path.

**What I say:** "Yes. The height of x is the larger one of its distances to the two ends. So three searches are enough: one to find the first end, one from each end. Then I take the maximum for every node. That's O(n) for all heights. My tests use this to check large trees."

**Nuance:** this answers more than the problem asks. For the best roots alone, the peeling is shorter.

## 10. Follow-up questions the interviewer might ask

**"Return the smallest height, too."**
Count the rounds of the peeling. Each one lowers the height by 1. With one node left, the height is the number of rounds. With two nodes left, it is one more. O(n) time and space.

**"Return the height for every root."**
Run a BFS from both ends of a longest path, and take the larger distance for each node. O(n) time, O(n) space. This is [[cses-tree-distances-i|Tree Distances I]].

**"The edges have lengths."**
Peeling by layers does not work any more, since a leaf with a long edge must not go in the same round as one with a short edge. Find the longest path with two searches that add up the lengths. Then walk along it, and take the node where the larger distance to the two ends is smallest. O(n) time, for positive lengths.

**"Minimise the sum of all distances instead of the largest one."**
That is another kind of middle, called the centroid. In the example tree, the sums are 12 for node 1, 11 for node 3 and 12 for node 4, so only node 3 is best. It is found by counting how many nodes lie in each direction. O(n) time. [[cses-tree-distances-ii|Tree Distances II]] computes these sums for all nodes.

**"The graph is not a tree."**
Then peeling the leaves leaves the cycles, and it can stop with many nodes. The nodes with the smallest largest distance are called the centre of the graph. In a graph without lengths, a BFS from every node finds them in O(V · (V + E)) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the node with the most neighbours.** In the tree with 7 nodes, node 1 has the most, and its height is 4 instead of 3.
- **Returning only one node.** With an even number of nodes on the longest path, there are two answers.
- **Believing that the longest path is unique.** In the example, it can end in 0 or in 2. Only its middle is unique.
- **Thinking that many rounds make it quadratic.** Each node is removed once. The rounds share the work.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Removing single leaves until two nodes are left
> For Example 1, this returns `[3, 1]` instead of `[1]`. The layers must be removed as a whole.

> [!MISTAKE] `remaining > 1` as the condition
> For Example 2, this returns an empty list. The last two nodes are leaves of each other, and both are removed.

> [!MISTAKE] `degree[next] <= 1` instead of `== 1`
> For the tree with 7 nodes, this returns `[0, 2, 3, 4, 6]`. The leaves that are gone already go from 1 to 0 and are added again.

- **No special case for n = 1.** Then the method returns an empty list. The right answer is `[0]`.
- **Changing the list of leaves while going through it.** Use a new list for the next round.
- **A recursive search on a path of 20,000 nodes.** It may work, but its depth is close to where Java's default stack ended in my experiments, at about 24,000 calls on my laptop. The solutions here use loops.

## 12. Pattern recognition

**The pattern:** peel a tree from the outside. Nodes with one connection are finished, and removing them creates new ones. The centre remains.

**Signals in the problem statement:**

- A tree without a fixed root, and the question for the best root.
- "Smallest possible height" or "smallest largest distance".
- The best place is in the middle, and the leaves are the worst ones.

**Related problems in this list:**

- [[cses-tree-diameter|Tree Diameter]]: the length of the longest path itself.
- [[cses-tree-distances-i|Tree Distances I]]: the largest distance for every node.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: the longest path in a tree with a root, by recursion.
- [[nc-course-schedule|Course Schedule]]: also removes nodes when a counter drops, with directed edges.
- [[nc-graph-valid-tree|Graph Valid Tree]]: checks first that a graph is a tree at all.

**Takeaway:** when you look for the middle, come from all sides at the same speed. What is left at the end is the middle.

## 13. 60-second revision card

**Key insight:** a leaf is never a best root, if there are at least three nodes. Removing all leaves lowers the height of every other root by exactly 1, so the best roots stay the same. One or two nodes remain.

**Invariant:** before each round, the remaining nodes form a tree with the same best roots as the original one.

**Complexity:** O(n) time and space.

**Code skeleton:**

```java title="Minimum Height Trees: the core" fragment="public List<Integer> findMinHeightTrees(int n, int[][] edges)"
if (n == 1) return List.of(0);
List<List<Integer>> adj = new ArrayList<>();
for (int i = 0; i < n; i++) adj.add(new ArrayList<>());
for (int[] e : edges) {
    adj.get(e[0]).add(e[1]);
    adj.get(e[1]).add(e[0]);
}
int[] degree = new int[n];
List<Integer> leaves = new ArrayList<>();
for (int i = 0; i < n; i++) {
    degree[i] = adj.get(i).size();
    if (degree[i] == 1) leaves.add(i);
}
for (int remaining = n; remaining > 2; ) {
    remaining -= leaves.size();                       // one whole layer at a time
    List<Integer> nextLeaves = new ArrayList<>();
    for (int leaf : leaves) {
        for (int next : adj.get(leaf)) {
            if (--degree[next] == 1) nextLeaves.add(next);
        }
    }
    leaves = nextLeaves;
}
return leaves;
```

**Main traps:**

- n = 1 returns `[0]`.
- Stop at two nodes, not at one.
- Remove whole layers.
- A new leaf has degree exactly 1.
- The node with the most neighbours is not always the centre.

**What to say in one breath:** "The best roots are the middle of the longest path, so there are one or two. I find them by peeling: count the neighbours, remove all nodes with one neighbour at once, lower the counts of their neighbours, and repeat while more than two nodes remain. Each node and each edge is handled a constant number of times, so it's O(n)."
