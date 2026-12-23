---
problemId: cses-fixed-length-paths-ii
title: Fixed-Length Paths II
source: cses
sourceUrl: https://cses.fi/problemset/task/2081
difficulty: hard
patterns: [trees, centroid-decomposition, suffix-sums, fenwick-tree, subtree-merging]
relatedLessons: [a6-path-problems, a6-nary-trees, a6-bfs, a11-tree-dp, a12-fenwick, a8-graph-representation, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a tree with n nodes and two numbers k₁ and k₂. Count the paths that have at least k₁ and at most k₂ edges, and print this one number.

A path goes from one node to another without using a node twice. A path and the same path read backwards are one path.

**Example 1** (the CSES example)

- Input: `5 2 3`, then the edges `1 2`, `2 3`, `3 4`, `3 5`
- Output: `6`
- Why: four paths have two edges: 1–2–3, 2–3–4, 2–3–5 and 4–3–5. Two paths have three edges: 1–2–3–4 and 1–2–3–5.

**Example 2** (an extra example)

- Input: `9 2 3`, then the edges `4 1`, `1 7`, `7 2`, `2 9`, `7 5`, `5 3`, `5 8`, `8 6`
- Output: `19`
- Why: nine paths have two edges, and ten paths have three edges.

**What the problem statement guarantees**

- 1 ≤ k₁ ≤ k₂ ≤ n ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each edge, and the edges form a tree.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps a lot if you have already solved the version with one fixed length. The new question is how to deal with many lengths at once.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw Example 2. Count the paths with two edges and those with three edges.
3. Take the node 7. For the node 9, which is two steps away from 7, which partners in the other branches are allowed? What do their distances from 7 have in common?
4. Say a first solution. What does it cost for a chain of 200,000 nodes with k₁ = 1 and k₂ = n?
5. Write a solution that is fast for every tree and every range. Test it with both examples and with k₁ = 1, k₂ = n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the paths through one fixed node. A node at distance d from it needs partners in other branches. Their distances form a range without gaps. From where to where?

> [!HINT] Hint 2: the kind of tool you need
> You need "how many nodes have a distance in this range" very often. If you store sums instead of single counts, a range is one subtraction. The difficulty is to keep the sums right while nodes are added.

> [!HINT] Hint 3: almost the whole plan
> Hang the tree up at node 1. For each node v, keep a list: how many nodes are d or more edges below v. When you go from the deepest child to its parent, one new number goes in front, and all old numbers stay the same. Add the lists of the other children one by one. Before you add one, count the pairs with two reads per place.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 6, and Example 2 gives 19
- [ ] n = 1 with k₁ = k₂ = 1 gives 0
- [ ] k₁ = 1 and k₂ = n gives n · (n − 1) / 2 for every tree
- [ ] For n = 200,000, this is 19999900000
- [ ] The running time does not grow with k₂ − k₁

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count the paths whose number of edges is between k₁ and k₂. Are both ends of the range included?

**Interviewer:** Yes. At least k₁ and at most k₂.

**Me:** And a path has no direction, as in the example: 4–3–5 is counted once.

**Interviewer:** Right.

**Me:** In a tree, a path is fixed by its two ends. So I count the pairs of nodes with a distance from k₁ to k₂. With k₁ = 1 and k₂ = n, every pair counts. That's 200,000 · 199,999 / 2, about 2 · 10^10. I need a `long`, and I must count in groups.

**Interviewer:** Good. What's new compared to one fixed length?

**Me:** Let me see it on an example, with k₁ = 2 and k₂ = 3.

```mermaid title="Example 2, drawn from node 1"
flowchart TD
    N1["1"] --- N4["4"]
    N1 --- N7["7"]
    N7 --- N2["2"]
    N7 --- N5["5"]
    N2 --- N9["9"]
    N5 --- N3["3"]
    N5 --- N8["8"]
    N8 --- N6["6"]
```

```text
partners of node 9 for paths through node 7

node 9 is 2 edges away from 7.   Allowed: 2 to 3 edges in total.
so the partner is 0 to 1 edges away from 7:

distance from 7      0      1        2           3
nodes                7    1, 5    4, 3, 8        6      (without 9's branch)
                     \______/
                     allowed: 3 partners
```

**Me:** With one fixed length, node 9 would need partners at one distance. Now it needs them in a range of distances. The width of the range is the same for each node, but the position moves. So I want to know the number of nodes in a range quickly.

**Interviewer:** And if the range is very wide?

**Me:** Then I can't go through its lengths one by one. There can be 200,000 of them. I need sums.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Up to 2 · 10^10 pairs of nodes. I have to count in groups. |
| 1 ≤ k₁ ≤ k₂ ≤ n | The range can contain up to 200,000 lengths. The time must not depend on its width. Since k₁ ≥ 1, a single node is never a path. |
| The edges form a tree | Two nodes are joined by exactly one path, so I count pairs of nodes. |
| Time limit 1 s | Something near n log n or n steps, and fast input for 400,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both ends of the range are included | I must watch the + 1 and − 1 when I subtract sums. |
| A path and its reverse are the same | If I count both directions, I divide by 2. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree may be one long chain | The statement doesn't limit the depth. I use loops instead of recursion. |
| k₂ may be larger than every distance | It is only limited by n. Every read of a list needs a check for the end of the list. |

### Edge cases I will keep in mind

- One node, k₁ = k₂ = 1: the answer is `0`.
- Two nodes, k₁ = k₂ = 2: no path is that long, the answer is `0`.
- k₁ = 1, k₂ = n: every pair counts. For Example 1, the answer is `10`.
- k₁ = k₂ = 1: every edge, so n − 1. For Example 1, the answer is `4`.
- k₁ = k₂ = 3: one fixed length. For Example 1, the answer is `2`.
- A range above all distances: `4 5` for Example 1 gives `0`.
- A chain of 6 with the range 5 to 6: only the whole chain, answer `1`.
- A star of 6 nodes with the centre 6 and the range 1 to 2: every pair, answer `15`.
- 200,000 nodes, k₁ = 1, k₂ = n: `19999900000`, too large for an `int`.

## 4. Think out loud: from first idea to best solution

> "Searching from each node works for a range as well, but it's n². If I can solve one fixed length in linear time, I can add up all lengths of the range, but the range can be as large as n. So a node has to ask for all its partners at once: how many nodes have a distance from k₁ − d to k₂ − d? At a centroid, that's a sum over a part of an array which keeps changing. A Fenwick tree can do that. If I separate counting from changing, plain running sums are enough. And in the rooted tree, running sums from the deep end even survive the step from child to parent."

All programs store the tree in the arrays `head`, `next` and `to`: `head[v]` is the first link of v, `to[e]` is the node to which link e leads, and `next[e]` is the next link of the same node, with 0 at the end. [[cses-tree-diameter|Tree Diameter]] shows them with all values for a small tree.

This page builds on [[cses-fixed-length-paths-i|Fixed-Length Paths I]]. That page explains the count at one node, centroid decomposition, and shared lists from the beginning. Here they are repeated in a few sentences each.

### Approach 1: Search from every node (too slow)

#### What I say out loud

> "From each node, I walk outwards up to distance k₂. I count the nodes whose distance is at least k₁. Each path is found from both ends, so I halve the sum."

#### Intuition

A breadth-first search visits the nodes in the order of their distance. The nodes that I want are the last ones on the walk: everything from distance k₁ on, until I stop at k₂.

```text
walk from 4, range 2 to 3:

distance   0      1      2      3
node       4      1      7      5, 2
                         |---------|   counted: 3 nodes
```

Notice that the range costs nothing extra here. It is one more comparison per node. The price is that each node starts its own walk.

#### Algorithm

1. `nodesBetween(start, k1, k2)`: walk from `start`, level by level. Count each node with a distance of at least k₁. Do not go further from a node with distance k₂.
2. Add up the results for all nodes, and print half of the sum.

#### Why it is correct

In a tree, the walk reaches each node on the only way there is, so its distance is right. A path with ends a and b is counted in the walk from a and in the walk from b, and in no other one. Since k₁ ≥ 1, the start itself is never counted, so a and b are different.

#### Dry run

Example 2, range 2 to 3.

| Start | Nodes at distance 2 | Nodes at distance 3 | Found | Sum so far |
|---|---|---|---|---|
| 1 | 5, 2 | 8, 3, 9 | 5 | 5 |
| 2 | 5, 1 | 8, 3, 4 | 5 | 10 |
| 3 | 8, 7 | 6, 2, 1 | 5 | 15 |
| 4 | 7 | 5, 2 | 3 | 18 |
| 5 | 6, 2, 1 | 9, 4 | 5 | 23 |
| 6 | 5 | 3, 7 | 3 | 26 |
| 7 | 8, 3, 9, 4 | 6 | 5 | 31 |
| 8 | 3, 7 | 2, 1 | 4 | 35 |
| 9 | 7 | 5, 1 | 3 | 38 |

Half of 38 is 19. The program prints `19`.

#### Java code

```java title="Approach 1: search from every node (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static int[] queue, from, dist;                         // the current walk

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k1 = read(in), k2 = read(in);
        readEdges(in, n);
        queue = new int[n];
        from = new int[n];
        dist = new int[n];

        long ends = 0;
        for (int v = 1; v <= n; v++) ends += nodesBetween(v, k1, k2);
        System.out.println(ends / 2);                       // each path was found from both ends
    }

    /** The number of nodes that are at least k1 and at most k2 edges away from start. */
    static int nodesBetween(int start, int k1, int k2) {
        queue[0] = start;                                   // from[0] and dist[0] stay 0
        int size = 1, found = 0;
        for (int i = 0; i < size; i++) {
            if (dist[i] >= k1) found++;
            if (dist[i] == k2) continue;                    // do not walk further
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[i]) continue;             // the way we came from
                queue[size] = to[e];
                from[size] = v;
                dist[size++] = dist[i] + 1;
            }
        }
        return found;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two ends. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
    }
}
```

#### Time complexity

**O(n²)** in the worst case: n walks with up to n nodes each.

For 4,000 nodes, I counted 16,000,000 visited nodes for a chain with the range 1 to 4,000, and the same number for a star with the range 1 to 2. For n = 200,000 it would be 4 · 10^10. At a rough 10^8 simple steps per second, that is more than six minutes.

#### Space complexity

**O(n)** for the links and the queue.

#### The bridge to the next approach

> "Each walk handles one end of a path at a time. In a star, 199,999 leaves do the same walk. For one fixed length, I know how to count whole groups in linear time: each path has one highest node, and there I combine lists with counts per depth. A range is nothing but several fixed lengths. The groups don't overlap, since a path has only one length. So as a next step, I can call that solution for each length."

### Approach 2: Add up all lengths of the range (too slow for wide ranges)

#### What I say out loud

> "I solve the problem for exactly k edges, for each k from k₁ to k₂, and add up the answers. One length costs linear time. That's good for a narrow range, and bad for a wide one."

#### Intuition

A recap of the linear solution for one length. The tree hangs at node 1. Each node v has a list: how many nodes are d edges below v, for d = 0, 1, 2, … The list of v is the list of its **deep child** (the child with the deepest branch) with a 1 in front. So both share the same memory, and v begins one place earlier. The lists of the other children are first paired with the list of v, so that the distances add up to k, and then added to it. Each list is added once, and together they have n places.

```text
Example 2.   Chains of deep children:   1-7-5-8-6     4     2-9     3

place            0   1   2   3   4 | 5 | 6   7 | 8
node             1   7   5   8   6 | 4 | 2   9 | 3

pos[7] = 1:      the list of 7 has the places 1, 2, 3, 4 (distances 0 to 3)
pos[2] = 6:      the list of 2 has the places 6, 7       (distances 0 and 1)
```

Notice that the chains depend only on the tree and not on k. So they are computed once.

#### Algorithm

1. Build the order from node 1, `height`, `deep` and the places `pos`, once.
2. For each k from k₁ to k₂: go through the nodes from the bottom to the top and count the paths with exactly k edges. Each run writes the lists anew.
3. Print the sum of all runs.

#### Why it is correct

Each path in question has exactly one length k, and this k is one of the numbers from k₁ to k₂. So it is counted in one run only. That a single run is right is shown on the page of [[cses-fixed-length-paths-i|Fixed-Length Paths I]].

A run does not have to clean the array: `count[at] = 1` overwrites the first place of the list of v, and all other places of this list were written by the deep child before, in the same run.

#### Dry run

Example 2, range 2 to 3. All lists are the same in both runs. At the end, `count` is `1 2 2 3 1 | 1 | 1 1 | 1`.

| k | Paths down into the deep child | Paths with a bend, or into another child | Sum of the run | `answer` |
|---|---|---|---|---|
| 2 | from 5: 1, from 7: 2, from 1: 2 | at 5: 1, at 7: 1 + 1, at 1: 1 | 9 | 9 |
| 3 | from 7: 1, from 1: 3 | at 5: 1, at 7: 2 + 1, at 1: 2 | 10 | 19 |

The program prints `19`.

#### Java code

```java title="Approach 2: add up all lengths of the range (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static int[] parent, order;                             // the tree, hung up at node 1
    static int[] height;                                    // edges from v down to its deepest node
    static int[] deep;                                      // the child with the largest height, 0 = none
    static int[] pos;                                       // where the list of v begins
    static int[] count;                                     // count[pos[v] + d] = nodes d edges below v

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k1 = read(in), k2 = read(in);
        readEdges(in, n);
        order = levelOrder(n);
        placeLists(n);
        count = new int[n];

        long answer = 0;
        for (int k = k1; k <= k2; k++) answer += exactly(k, n);
        System.out.println(answer);
    }

    /** The number of paths with exactly k edges, as in Fixed-Length Paths I. */
    static long exactly(int k, int n) {
        long paths = 0;
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int v = order[i], at = pos[v];
            count[at] = 1;                                  // v itself; the deep child is already behind it
            if (k <= height[v]) paths += count[at + k];
            for (int e = head[v]; e != 0; e = next[e]) {
                int c = to[e];
                if (c == parent[v] || c == deep[v]) continue;
                int cells = height[c] + 1;
                for (int d = 1; d <= cells; d++) {          // d = distance from v
                    int rest = k - d;
                    if (rest < 0 || rest > height[v]) continue;
                    paths += (long) count[pos[c] + d - 1] * count[at + rest];
                }
                for (int d = 1; d <= cells; d++) count[at + d] += count[pos[c] + d - 1];
            }
        }
        return paths;
    }

    /** Fills height, deep and pos. All lists together need n places. */
    static void placeLists(int n) {
        height = new int[n + 1];
        deep = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int v = order[i], p = parent[v];
            if (deep[p] == 0 || height[v] + 1 > height[p]) {
                deep[p] = v;
                height[p] = height[v] + 1;
            }
        }
        pos = new int[n + 1];                               // pos[1] = 0
        int free = height[1] + 1;
        for (int i = 1; i < n; i++) {                       // parents before children
            int v = order[i];
            if (v == deep[parent[v]]) {
                pos[v] = pos[parent[v]] + 1;                // shares the places of its parent
            } else {
                pos[v] = free;                              // gets height + 1 new places
                free += height[v] + 1;
            }
        }
    }

    /** All nodes, level by level from node 1. Also fills parent. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];                            // parent[1] stays 0
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;           // the way we came from
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }
        return order;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two ends. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
    }
}
```

#### Time complexity

**O(n · (k₂ − k₁ + 1))**, which is **O(n²)** for the widest range.

For 4,000 nodes and the range 1 to 4,000, I counted 16,000,000 turns of the loop over the nodes, plus up to 15,992,000 added places. That is no better than Approach 1. For a range with ten lengths and n = 200,000, it is about two million turns, and very fast.

#### Space complexity

**O(n)**, eleven `int` values per node, about 8.8 MB. The number of lengths does not matter.

#### The bridge to the next approach

> "Two runs for k and k + 1 do almost the same. Take a node at distance d. In one run it looks at `count[k - d]`, in the next one at the neighbouring place. In the whole range, it reads all places from k₁ − d to k₂ − d, one after the other, and adds them up. I want this sum in one step. The difficulty is that the counts change all the time, since branches are added. A **Fenwick tree** is made for that: it changes one count and gives the sum of a range, both in O(log n). It needs one array that stays in place, and the count at a fixed node has one: all distances are measured from that node. To keep the number of rounds small, the fixed nodes are centroids."

### Approach 3: Centroids with a Fenwick tree

#### What I say out loud

> "I always take a centroid: a node that leaves only parts with at most half of the nodes. I count all paths through it, remove it, and go on in each part. At the centroid, I go through the branches. A Fenwick tree knows how many finished nodes there are at each distance. A node at distance d asks for the distances from k₁ − d to k₂ − d."

#### Intuition

**Centroids, in short.** Every path with a removed node on it is counted at the first removed one. The parts at least halve with every removal, so a node takes part in at most 18 rounds. How to find a centroid is explained in [[cses-finding-a-centroid|Finding a Centroid]].

**The Fenwick tree, in short.** It is an array in which place i holds the sum of a block of counts. The block ends at i, and its length is the lowest 1-bit of i, written `i & -i` in Java. For the numbers 1, 2, 3, 4 this is 1, 2, 1, 4. The lesson on [[a12-fenwick|Fenwick trees]] derives it, and [[cses-subtree-queries|Subtree Queries]] uses it on a tree. Because places begin with 1, distance d belongs to place d + 1.

```text
centroid 7, after the branch 5, 8, 3, 6

distance             0    1    2    3
nodes                1    1    2    1

tree[1] = 1         [0]                     only distance 0
tree[2] = 2         [0    1]                distances 0 and 1
tree[3] = 2                   [2]           only distance 2
tree[4] = 5         [0    1    2    3]      distances 0 to 3

atMost(2):  tree[3] + tree[2] = 2 + 2 = 4
add(1):     changes tree[2] and tree[4]
```

Notice that each question and each change touches only a few places: at most 18 for 200,000 distances.

The number of nodes in a range is a difference: at most k₂ − d, minus at most k₁ − d − 1.

#### Algorithm

1. Take a part, find its centroid c and the size of the part.
2. Clean the Fenwick tree up to the largest distance that this part can have, and add distance 0 for c itself.
3. For each branch of c: list its nodes with their distances, up to k₂. For each node, add `atMost(k2 - d) - atMost(k1 - d - 1)` to the answer. Only then add all nodes of the branch to the tree.
4. Remove c, and handle the remaining parts in the same way.

#### Why it is correct

Two nodes x and y in different branches of c have the distance dist(x) + dist(y). The later one, with distance d, finds the earlier one if its distance is between k₁ − d and k₂ − d. This is the same as k₁ ≤ dist(x) + dist(y) ≤ k₂. The node c itself stands in the tree with distance 0, so paths that end in c are found too. Nodes of the same branch are not in the tree when the branch asks.

If k₂ − d is larger than `limit`, `atMost` returns the number of all counted nodes, which is right. If k₁ − d − 1 is negative, the loop in `atMost` does not run and returns 0.

Each path is counted at the first removed node on it, and at no other one.

#### Dry run

Example 2, range 2 to 3. "Nodes per distance" is what the tree stands for after the branch was added.

| Part | Centroid | Branch: node@distance | Partners | Nodes per distance | Paths so far |
|---|---|---|---|---|---|
| all | 7 | 5@1 8@2 3@2 6@3 | 0, 1, 1, 1 | 1 1 2 1 | 3 |
| | | 2@1 9@2 | 3, 2 | 1 2 3 1 | 8 |
| | | 1@1 4@2 | 5, 3 | 1 3 4 1 | 16 |
| 1 4 | 4 | 1@1 | 0 | 1 1 | 16 |
| 2 9 | 9 | 2@1 | 0 | 1 1 | 16 |
| 5 8 3 6 | 8 | 6@1 | 0 | 1 1 0 0 | 16 |
| | | 5@1 3@2 | 1, 2 | 1 2 1 0 | 19 |
| 5 3 | 3 | 5@1 | 0 | 1 1 | 19 |

The parts with a single node (1, 2, 5 and 6) have no branches. The program prints `19`.

#### Java code

```java title="Approach 3: centroids with a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static boolean[] removed;                               // this node has had its turn
    static int[] tree;                                      // Fenwick tree: how many nodes at which distance
    static int limit;                                       // the largest distance the tree can hold now
    static int[] queue, from, dist;                         // the current walk
    static int[] up, below;                                 // only for findCentre
    static int partSize;                                    // nodes in the part that findCentre looked at

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k1 = read(in), k2 = read(in);
        readEdges(in, n);
        removed = new boolean[n + 1];
        tree = new int[n + 2];
        queue = new int[n];
        from = new int[n];
        dist = new int[n];
        up = new int[n];
        below = new int[n];

        long answer = 0;
        int[] todo = new int[n];                            // one node of each part that is still waiting
        int open = 1;
        todo[0] = 1;
        while (open > 0) {
            int centre = findCentre(todo[--open]);
            answer += pathsThrough(centre, k1, k2);
            removed[centre] = true;
            for (int e = head[centre]; e != 0; e = next[e]) {
                if (!removed[to[e]]) todo[open++] = to[e];  // each neighbour begins a new part
            }
        }
        System.out.println(answer);
    }

    /** The number of paths with k1 to k2 edges that contain c and no removed node. */
    static long pathsThrough(int c, int k1, int k2) {
        limit = Math.min(k2, partSize - 1);                 // no node of the part is farther away
        Arrays.fill(tree, 0, limit + 2, 0);
        add(0);                                             // c itself
        long paths = 0;
        for (int e = head[c]; e != 0; e = next[e]) {
            if (removed[to[e]]) continue;
            int size = walk(to[e], c, k2);
            for (int i = 0; i < size; i++) paths += atMost(k2 - dist[i]) - atMost(k1 - dist[i] - 1);
            for (int i = 0; i < size; i++) add(dist[i]);
        }
        return paths;
    }

    /** Counts one more node at distance d. */
    static void add(int d) {
        for (int i = d + 1; i <= limit + 1; i += i & -i) tree[i]++;
    }

    /** The number of counted nodes with a distance of at most d. */
    static int atMost(int d) {
        int nodes = 0;
        for (int i = Math.min(d, limit) + 1; i > 0; i -= i & -i) nodes += tree[i];
        return nodes;
    }

    /** Lists the branch of c that begins at start, up to distance k from c. Returns the number of nodes. */
    static int walk(int start, int c, int k) {
        queue[0] = start;
        from[0] = c;
        dist[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            if (dist[i] == k) break;                        // all others are at least as far away
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[i] || removed[to[e]]) continue;
                queue[size] = to[e];
                from[size] = v;
                dist[size++] = dist[i] + 1;
            }
        }
        return size;
    }

    /** The middle of the part that contains start: no branch has more than half of the part. */
    static int findCentre(int start) {
        queue[0] = start;
        up[0] = 0;
        below[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i], came = i == 0 ? 0 : queue[up[i]];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == came || removed[to[e]]) continue;
                queue[size] = to[e];
                up[size] = i;                               // the place of the parent in the queue
                below[size++] = 1;
            }
        }
        partSize = size;
        int i = size - 1;
        while (2 * below[i] < size) {                       // less than half: pass it on to the parent
            below[up[i]] += below[i];
            i--;
        }
        return queue[i];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two ends. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
    }
}
```

#### Time complexity

**O(n log² n)**. There are at most log₂ n + 1 levels of parts, and on each level there are at most n nodes. Each node makes two questions and one change, with O(log n) steps each. Cleaning a tree costs at most the size of the part.

For n = 200,000 I counted the steps inside the Fenwick tree. A chain with the range 50,000 to 150,000 needs 50,096,568, and a complete binary tree with the same range needs 73,926,548. This is below the rough 10^8 simple steps per second, but not by much.

#### Space complexity

**O(n)**: twelve `int` values per node, about 9.6 MB. No recursion.

#### The bridge to the next approach

> "The Fenwick tree is there because I ask and change in turns: one branch asks, then it is added, then the next one asks. Why do I need the turns? Only to keep nodes of the same branch apart. There's another way to do that. I put all nodes of all branches in at once, and count all pairs. This contains wrong pairs, those inside one branch. But I can count these in the same way, for each branch alone, and subtract them. Then nothing changes while I ask, and plain running sums are enough."

### Approach 4: Centroids, count all pairs, subtract the wrong ones

#### What I say out loud

> "At a centroid, I count all pairs of nodes whose two distances add up to something in the range, no matter in which branches they are. Then I do the same count for each branch alone, with the same distances, and subtract. What remains are the pairs from different branches. For the count, I use running sums over the distances."

#### Intuition

**Running sums.** Let `before[d]` be the number of nodes with a distance smaller than d. Then `before[high + 1] - before[low]` is the number of nodes with a distance from low to high (this is called a **prefix sum**, see [[cses-static-range-sum-queries|Static Range Sum Queries]]).

```text
centroid 7, all nodes            range 2 to 3

distance d            0    1    2    3
nodes                 1    3    4    1
before[0..4]          0    1    4    8    9

d = 0:  1 node   needs distance 2 to 3:   9 - 4 = 5       1 * 5 =  5
d = 1:  3 nodes  need  distance 1 to 2:   8 - 1 = 7       3 * 7 = 21
d = 2:  4 nodes  need  distance 0 to 1:   4 - 0 = 4       4 * 4 = 16
d = 3:  1 node   needs distance 0:        1 - 0 = 1       1 * 1 =  1
                                                          total   43
```

Notice that this total counts pairs in both directions, and it contains pairs from the same branch.

**The wrong pairs.** The branch of 5 has 1, 2 and 1 nodes at the distances 1, 2 and 3 from node 7. The same calculation gives 5 pairs. The branches of 2 and of 1 give 3 each. So 43 − 5 − 3 − 3 = 32 ordered pairs are right, and 32 / 2 = 16 paths go through node 7. That is the same number as in Approach 3.

#### Algorithm

1. `orderedPairs(start, blocked, first, k1, k2)`: walk from `start` without entering `blocked`, and give `start` the distance `first`. Fill `before`. For each distance d, multiply the number of its nodes by the number of nodes with a distance from k₁ − d to k₂ − d.
2. For a centroid c: `orderedPairs(c, 0, 0, …)`, minus `orderedPairs(u, c, 1, …)` for each neighbour u that is still there. Halve the result.
3. The rest is centroid decomposition as before.

The value 1 for `first` is important. The distances must be measured from c, not from u, because the wrong pairs were counted with the distances from c.

#### Why it is correct

Look at an ordered pair (x, y) of nodes in the part, with k₁ ≤ dist(x) + dist(y) ≤ k₂. It is counted once in the first call.

- **x and y in the same branch**, or x = y in a branch: the call for this branch counts the pair once more, with the same distances. It is subtracted, so 0 remains.
- **x = y = c:** the sum is 0. Since k₁ ≥ 1, it was not counted at all.
- **All others:** the way from x to y goes through c and has dist(x) + dist(y) edges. It is counted once as (x, y) and once as (y, x). So the halving gives the number of paths.

#### Dry run

Example 2, range 2 to 3.

| Part | Centroid | All pairs | Branches | Difference | Paths | Sum |
|---|---|---|---|---|---|---|
| all | 7 | 43 | from 5: 5, from 2: 3, from 1: 3 | 32 | 16 | 16 |
| 1 4 | 4 | 1 | from 1: 1 | 0 | 0 | 16 |
| 2 9 | 9 | 1 | from 2: 1 | 0 | 0 | 16 |
| 5 8 3 6 | 8 | 10 | from 6: 1, from 5: 3 | 6 | 3 | 19 |
| 5 3 | 3 | 1 | from 5: 1 | 0 | 0 | 19 |

In the row "1 4", the one pair is node 1 with itself: 1 + 1 = 2 is in the range. It is a wrong pair, and the subtraction removes it. The parts with one node give 0. The program prints `19`.

#### Java code

```java title="Approach 4: centroids, count all pairs, subtract the wrong ones"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static boolean[] removed;                               // this node has had its turn
    static int[] before;                                    // before[d] = nodes with a distance below d
    static int[] queue, from, dist;                         // the current walk
    static int[] up, below;                                 // only for findCentre

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k1 = read(in), k2 = read(in);
        readEdges(in, n);
        removed = new boolean[n + 1];
        before = new int[n + 2];
        queue = new int[n];
        from = new int[n];
        dist = new int[n];
        up = new int[n];
        below = new int[n];

        long answer = 0;
        int[] todo = new int[n];                            // one node of each part that is still waiting
        int open = 1;
        todo[0] = 1;
        while (open > 0) {
            int centre = findCentre(todo[--open]);
            answer += pathsThrough(centre, k1, k2);
            removed[centre] = true;
            for (int e = head[centre]; e != 0; e = next[e]) {
                if (!removed[to[e]]) todo[open++] = to[e];  // each neighbour begins a new part
            }
        }
        System.out.println(answer);
    }

    /** The number of paths with k1 to k2 edges that contain c and no removed node. */
    static long pathsThrough(int c, int k1, int k2) {
        long pairs = orderedPairs(c, 0, 0, k1, k2);         // all pairs, also those inside one branch
        for (int e = head[c]; e != 0; e = next[e]) {
            if (!removed[to[e]]) pairs -= orderedPairs(to[e], c, 1, k1, k2);
        }
        return pairs / 2;                                   // (x, y) and (y, x) are one path
    }

    /**
     * Walks from start, but not into blocked. The distances begin with first. Counts the pairs (x, y)
     * of visited nodes for which dist(x) + dist(y) is at least k1 and at most k2.
     */
    static long orderedPairs(int start, int blocked, int first, int k1, int k2) {
        queue[0] = start;
        from[0] = blocked;
        dist[0] = first;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[i] || removed[to[e]]) continue;
                queue[size] = to[e];
                from[size] = v;
                dist[size++] = dist[i] + 1;
            }
        }
        int far = dist[size - 1];                           // the queue is sorted by distance
        for (int d = 0, i = 0; d <= far + 1; d++) {
            while (i < size && dist[i] < d) i++;
            before[d] = i;
        }
        long pairs = 0;
        for (int d = first; d <= far && d <= k2; d++) {
            int nodes = before[d + 1] - before[d];          // nodes at distance d
            int high = Math.min(k2 - d, far), low = Math.max(k1 - d, 0);
            if (low <= high) pairs += (long) nodes * (before[high + 1] - before[low]);
        }
        return pairs;
    }

    /** The middle of the part that contains start: no branch has more than half of the part. */
    static int findCentre(int start) {
        queue[0] = start;
        up[0] = 0;
        below[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i], came = i == 0 ? 0 : queue[up[i]];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == came || removed[to[e]]) continue;
                queue[size] = to[e];
                up[size] = i;                               // the place of the parent in the queue
                below[size++] = 1;
            }
        }
        int i = size - 1;
        while (2 * below[i] < size) {                       // less than half: pass it on to the parent
            below[up[i]] += below[i];
            i--;
        }
        return queue[i];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two ends. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
    }
}
```

#### Time complexity

**O(n log n).** In a part with s nodes, `findCentre` lists s nodes. `orderedPairs` lists s nodes for the centroid and s − 1 for all branches together. The loops over the distances are not longer than the lists. So a part costs O(s), and there are at most log₂ n + 1 levels.

For a chain of 200,000 nodes, I counted 3,337,875 nodes listed in `findCentre` and 6,475,750 in `orderedPairs`, for every range. That is about 10 million, compared with the 50 million steps in the Fenwick tree that came on top in Approach 3.

#### Space complexity

**O(n)**: twelve `int` values per node, about 9.6 MB. No recursion.

#### The bridge to the next approach

> "This would be fast enough. But Approach 2 needs only one pass per length, without the 18 levels. Can I use running sums there? The lists are shared: a parent takes over the list of its deep child, with one new number in front. With normal running sums from the front, 'at most d edges below', the new node would change every sum behind it. That destroys the trick. But I could sum from the other end: 'd or more edges below'. The new node has distance 0, so it's only in the sum for d = 0. All other sums stay as they are."

### Approach 5: Shared lists with sums from the deep end (recommended)

#### What I say out loud

> "For each node v, I keep a list: how many nodes are d or more edges below v. The deepest child's list is taken over in place, and only one new number is written in front: the number of all nodes below v, with v. The other children are added one by one. Before I add one, each distance in its list asks for a range of partners, and that's one subtraction."

#### Intuition

Compare the two kinds of sums at the step from node 8 to its parent 5. Below 8 there is only node 6.

```text
distance                        0   1   2

list of 8: nodes                1   1
           at most d            1   2
           d or more            2   1

list of 5: nodes                1   1   1       before child 3 is added
           at most d            1   2   3       the old 1 2 became 2 3
           d or more            3   2   1       3 is new, the old 2 1 stays
```

Notice the last row: behind the new 3 stands the unchanged list of node 8. A sum from the deep end does not see what happens at the front. Such a sum is called a **suffix sum**.

From these sums, everything can be read:

- Nodes exactly d edges below v: `atLeast(v, d) - atLeast(v, d + 1)`.
- Nodes with a distance from low to high: `atLeast(v, low) - atLeast(v, high + 1)`.

And two lists of sums can be added place by place, like lists of counts. Here is the moment when child 2 joins the list of node 7:

```text
range 2 to 3           distance from 7:    0   1   2   3

list of 7 so far   (7 | 5 | 8, 3 | 6)      5   4   3   1
list of 2          (2 | 9)                     2   1

node 2, d = 1:   partners at 1 to 2:   4 - 1 = 3      (5, 8, 3)
node 9, d = 2:   partners at 0 to 1:   5 - 3 = 2      (7, 5)

list of 7 after adding                     7   6   4   1
```

Notice the first place. Both nodes of the child are 0 or more edges below node 7, so it grows by 2, the total of the child.

#### Algorithm

1. Compute the order from node 1, `height`, `deep` and `pos`, as in Approach 2.
2. Go through the nodes from the bottom to the top. For each node v:
   - `deeper[pos[v]]` = 1 + the number of all nodes of the deep child. The rest of the list is already there.
   - Paths from v into the deep child: add `atLeast(v, k1) - atLeast(v, k2 + 1)`.
   - For each other child c, and each distance d from v that occurs in c: multiply the number of nodes of c at this distance by `atLeast(v, k1 - d) - atLeast(v, k2 - d + 1)`. Then add the list of c to the list of v, one place further, and add its total to the first place.
3. Print the sum.

`atLeast` takes care of the borders. Above the height, there are no nodes, so it returns 0. A negative d means "any distance", so it is treated as 0.

#### Why it is correct

**Invariant:** when v is finished, `deeper[pos[v] + d]` is the number of nodes that are d or more edges below v, for d from 0 to `height[v]`.

- All children of v are finished before v.
- A node that is d or more edges below the deep child is d + 1 or more edges below v. The deep child's list begins one place after `pos[v]`, so these sums are right without a change. The first place gets all nodes: v and everything below the deep child.
- For another child c, the same shift by one is done by the second inner loop. In addition, all nodes of c are 0 or more edges below v, so the first place grows by the total of c.

**Each path is counted once**, at its highest node v. If it goes from v down into the deep child, it is part of the subtraction with k₁ and k₂ + 1. Otherwise look at the later one of its two branches, the child c. Its lower end in c has the distance d, and the other end was already in the list of v, with a distance from k₁ − d to k₂ − d. This end can be v itself, with distance 0. Nodes of c are not in the list of v yet, so no path is counted that stays inside c.

If d is larger than k₂, both calls of `atLeast` get a number of at most 0. They return the same value, and the difference is 0.

**The 30-second version to say to the interviewer:**

> "Every path has one highest node, and I count it there. For each node, I store how many nodes are at least d edges below it. When a parent takes over the list of its deepest child, one number is written in front, and the others stay right, because the sums run from the deep end. Each other child has a shorter list. Each of its distances asks for a range of partners with one subtraction, and then the list is added. Every list is added once, and all lists have n places together. So it's linear, for every range."

#### Dry run

Example 2, range 2 to 3. The list of nodes is `1 7 4 5 2 8 3 9 6`. The chains are 1–7–5–8–6 (places 0 to 4), 4 (place 5), 2–9 (places 6 and 7), and 3 (place 8).

| v | What happens | Answer | List of v after |
|---|---|---|---|
| 6 | write 1 | 0 | 1 |
| 9 | write 1 | 0 | 1 |
| 3 | write 1 | 0 | 1 |
| 8 | 1 + 1 in front. No node is 2 edges below | 0 | 2 1 |
| 2 | 1 + 1 in front. No node is 2 edges below | 0 | 2 1 |
| 5 | 1 + 2 in front. Down: 1 − 0 = 1 path | 1 | 3 2 1 |
| 5 | child 3: d = 1, one node, partners 2 − 0 = 2 | 3 | 4 3 1 |
| 4 | write 1 | 3 | 1 |
| 7 | 1 + 4 in front. Down: 3 − 0 = 3 paths | 6 | 5 4 3 1 |
| 7 | child 2: d = 1 gives 4 − 1 = 3, d = 2 gives 5 − 3 = 2 | 11 | 7 6 4 1 |
| 1 | 1 + 7 in front. Down: 6 − 1 = 5 paths | 16 | 8 7 6 4 1 |
| 1 | child 4: d = 1, one node, partners 7 − 4 = 3 | 19 | 9 8 6 4 1 |

The program prints `19`. The first number of the last list is 9: all nodes of the tree.

#### Java code

```java title="Approach 5: shared lists with sums from the deep end (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static int[] parent, order;                             // the tree, hung up at node 1
    static int[] height;                                    // edges from v down to its deepest node
    static int[] deep;                                      // the child with the largest height, 0 = none
    static int[] pos;                                       // where the list of v begins
    static int[] deeper;                                    // deeper[pos[v] + d] = nodes d or more edges below v

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k1 = read(in), k2 = read(in);
        readEdges(in, n);
        order = levelOrder(n);
        placeLists(n);
        deeper = new int[n];

        long answer = 0;
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int v = order[i], at = pos[v];
            deeper[at] = 1 + atLeast(deep[v], 0);           // v itself and all nodes of the deep child
            answer += atLeast(v, k1) - atLeast(v, k2 + 1);  // paths from v down into the deep child
            for (int e = head[v]; e != 0; e = next[e]) {
                int c = to[e];
                if (c == parent[v] || c == deep[v]) continue;
                int cells = height[c] + 1;
                for (int d = 1; d <= cells; d++) {          // d = distance from v
                    int nodes = atLeast(c, d - 1) - atLeast(c, d);  // at distance d from v
                    answer += (long) nodes * (atLeast(v, k1 - d) - atLeast(v, k2 - d + 1));
                }
                deeper[at] += deeper[pos[c]];
                for (int d = 1; d <= cells; d++) deeper[at + d] += deeper[pos[c] + d - 1];
            }
        }
        System.out.println(answer);
    }

    /** The nodes that are d or more edges below v, as far as they are counted. v = 0 means no node. */
    static int atLeast(int v, int d) {
        if (v == 0 || d > height[v]) return 0;
        return deeper[pos[v] + Math.max(d, 0)];
    }

    /** Fills height, deep and pos. All lists together need n places. */
    static void placeLists(int n) {
        height = new int[n + 1];
        deep = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int v = order[i], p = parent[v];
            if (deep[p] == 0 || height[v] + 1 > height[p]) {
                deep[p] = v;
                height[p] = height[v] + 1;
            }
        }
        pos = new int[n + 1];                               // pos[1] = 0
        int free = height[1] + 1;
        for (int i = 1; i < n; i++) {                       // parents before children
            int v = order[i];
            if (v == deep[parent[v]]) {
                pos[v] = pos[parent[v]] + 1;                // shares the places of its parent
            } else {
                pos[v] = free;                              // gets height + 1 new places
                free += height[v] + 1;
            }
        }
    }

    /** All nodes, level by level from node 1. Also fills parent. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];                            // parent[1] stays 0
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;           // the way we came from
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }
        return order;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two ends. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
    }
}
```

#### Time complexity

**O(n)**, for every tree and every range. The preparation needs a few passes over the nodes. The two inner loops run over the list of a child that begins its own chain. Each such list is added once, and all lists together have n places. Every step makes at most four calls of `atLeast`, and each of these is one read.

I counted the places of the added lists for n = 200,000: 0 for a chain with node 1 at its end, 199,982 for a complete binary tree, 199,998 for a star. The range does not change these numbers. The program is far below one second at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)**: eleven `int` values per node (four of them for `next` and `to`), about 8.8 MB. No recursion.

## 5. Comparison table

n = number of nodes, w = k₂ − k₁ + 1, the number of lengths in the range (up to n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every node | O(n · nodes within k₂ steps) | O(n²) | O(n) |
| 2. Add up all lengths | O(n · w) | O(n²) for a wide range | O(n) |
| 3. Centroids with a Fenwick tree | O(n log² n) | O(n log² n) | O(n) |
| 4. Centroids, subtract wrong pairs | O(n log n) | O(n log n) | O(n) |
| 5. Shared lists, sums from the deep end | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every node | The definition as a program | Up to 4 · 10^10 steps | As a reference for tests |
| 2. Add up all lengths | Reuses a finished solution; gives the count for each length | Slow for a wide range | If the range has only a few lengths |
| 3. Centroids with a Fenwick tree | Each branch asks, then it is added; easy to explain | The most steps of the fast ones | If you know Fenwick trees well and want few new ideas |
| 4. Centroids, subtract wrong pairs | Only running sums; can be adapted to edges with lengths | You have to argue about the wrong pairs | If the edges have lengths, or as a safe second choice |
| 5. Shared lists, sums from the deep end | Linear; short main loop | Works only for lengths counted in edges; the shared places need an explanation | The answer for this problem |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. If you have already solved the version with one length by shared lists, only three lines change their meaning: what a place stores, how a range is read, and the first place.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all edges, because moving one leaf can change the answer. So Ω(n) is a lower bound.

**When another one is better in practice:** Approach 4 if the edges have lengths, because then a list can't be shifted by one place any more. Approach 3 if the condition is more complicated than one range, as long as each node can ask for its partners in a tree of sums.

**Where to stop:** both centroid versions are fast enough for n = 200,000. If you have one of them and 10 minutes are left, test it well instead of starting again. Then describe the linear idea in two sentences: "share the list of the deepest child, and sum from the deep end".

## 7. Interview script: code it and test it

### What I say while coding

> "First the preparation: a list of the nodes from the top down, the heights, the deep child, and the places. It's the same as for one fixed length."

> "`deeper[pos[v] + d]` counts the nodes that are d or more edges below v. I write this sentence as a comment, because everything depends on it."

> "I put the borders into one small method, `atLeast`. If d is larger than the height, the answer is 0. If d is negative, I take 0. Then the main loop has no special cases."

> "The range from low to high is `atLeast(low) - atLeast(high + 1)`. The + 1 is there because high itself still belongs to the range."

> "When a child is added, there is one more place to change than its list is long: the first place of v. All nodes of the child count there."

> "The answer is a `long`, and one factor of the product is cast to `long`."

### Testing out loud

**A normal case, Example 1 with the range 2 to 3:** the list of nodes is `1 2 3 5 4`. Node 3 takes over node 4: 2 1. Child 5 has d = 1 and asks for the distances 1 to 2: 1 − 0 = 1. The answer is 1. Both places of node 3 grow by 1, and its list is now 3 2. Node 2 writes 4 in front and reads `atLeast(2)` = 2: the answer is 3. Node 1 writes 5 in front, 5 4 3 2, and reads `atLeast(2)` = 3 minus `atLeast(4)` = 0: the answer is 6. It prints `6`. Correct.

**One node, range 1 to 1:** the list is 1. `atLeast(1)` is above the height, so it is 0. It prints `0`. Correct.

**Two nodes, range 2 to 2:** node 1 has the list 2 1 and height 1. `atLeast(2)` is 0. It prints `0`. Correct.

**Example 1, range 1 to 5:** node 3 adds 1 for the path to 4. Child 5 finds the distances 0 to 4: 2 partners, answer 3. Node 2 adds 3, node 1 adds 4. It prints `10`, which is 5 · 4 / 2. Correct.

**Example 1, range 1 to 1:** node 3 adds 1. Child 5 asks for distance 0 only: 2 − 1 = 1. Nodes 2 and 1 add 1 each. It prints `4`. Correct.

**Example 1, range 3 to 3:** only node 1 finds something: `atLeast(3)` − `atLeast(4)` = 2 − 0. It prints `2`. Correct.

**Example 1, range 4 to 5:** the largest height is 3, and child 5 finds nothing at distance 3 or 4. It prints `0`. Correct.

**A chain of 6, range 5 to 6:** all nodes share one list. Node 1 has the list 6 5 4 3 2 1 and reads the 1 at distance 5. It prints `1`. Correct.

**A star with 6 nodes and the centre 6, range 1 to 2:** node 6 adds 1 for its deep child 2. Then the children 5, 4 and 3 find 2, 3 and 4 partners: 10 so far. Node 1 is the root and has 5 nodes below it, all at distance 1 or 2. It prints `15`, all pairs. Correct.

**200,000 nodes, range 1 to 200,000:** for a chain, a star, a comb and random trees, it prints `19999900000`. Correct, that is 200,000 · 199,999 / 2.

**Official tests:** all five approaches pass the two CSES tests that are stored with this site. They are small. My own tests compare small random trees with all pairs of nodes, for many ranges. For large trees they use shapes for which I know a formula.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Both ends included, pairs of nodes, `long` |
| First ideas | 5 min | Search from each node; one length after the other |
| A range of partners | 7 min | k₁ − d to k₂ − d, sums instead of counts |
| The fast plan | 8 min | Shared lists, why the sums run from the deep end |
| Code | 12 min | Order, height, places, `atLeast`, main loop |
| Test | 4 min | Example 1, range 1 to n, range 1 to 1 |
| Challenges and follow-ups | 4 min | Prefix or suffix, edges with lengths |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "a node at distance d needs partners at distance k₁ − d to k₂ − d". All fast solutions are ways to answer this question.

**If you get stuck:**

1. Solve the version with one length first, and say so. Then ask which line reads one place where it should read a range.
2. If you can't get the shared lists right, use centroids. At one fixed node, all distances are measured from the same point, and that is easier to think about.
3. If a range gives a wrong number, test the range 1 to n. The answer must be n · (n − 1) / 2, for every tree. This finds most mistakes at the borders.

## 9. Interviewer challenges

### About the sums

#### Why do you store "d or more" and not "at most d"?

**What they are testing:** whether the direction of the sums is a decision or an accident.

**How to reason:** the list of the deep child is used again without touching it. Which sums change when one node with distance 0 comes in front, and all other distances grow by 1?

**What I say:** "The new node v has distance 0. A sum 'at most d' contains it for every d, so all sums would change by 1. For a chain, that's n² steps in total. A sum 'd or more' contains it only for d = 0. So I write one new number, and all others stay right."

**Nuance:** "at most d" could be saved with one extra number per chain, an amount that must be added to every place when it is read. That is called a lazy addition. It works, but it is one more thing to get wrong. Summing from the other end needs nothing extra.

#### Can't you compute "at most k₂" minus "at most k₁ − 1"?

**What they are testing:** whether you see simpler ways to handle a range.

**How to reason:** each path with a length in the range has at most k₂ edges, and it doesn't have at most k₁ − 1 edges. What do two runs cost?

**What I say:** "Yes, that's correct, and it's a good way to think: one method that counts the paths with at most K edges, called twice. It would still be linear. But the method needs the same lists of sums, because 'at most K' is a range of partners as well, from 0 to K − d. So it saves no idea, only one parameter. With my lists, the range costs one more read, so I do it in one run."

**Nuance:** for other conditions, the difference is a real help. With lengths on the edges, "at most K" can be counted by sorting and two pointers, and the difference then gives a range for free.

### About the code

#### What happens in `atLeast` when d is negative? When does that occur?

**What they are testing:** whether you know the borders of your own code.

**How to reason:** the argument is k₁ − d or k₂ − d + 1. Compare d with k₁ and k₂.

**What I say:** "If d is larger than k₁, the piece in the child is already long enough, and any partner will do. Then k₁ − d is negative, and it has to mean 'all nodes'. So I use 0. If d is even larger than k₂, both arguments become 0, and the difference is 0, which is right, because the piece alone is too long."

**Nuance:** without the correction, the program reads places in front of the list. Both examples on this page still work then. For the tree 1–2–3 with a second arm 1–4–5 and the range 1 to 1, it stops with an `ArrayIndexOutOfBoundsException` for index −1. I tried it.

#### You add the first place of the child separately. Isn't that already in the loop?

**What they are testing:** whether you understand what the first place stands for.

**How to reason:** the loop shifts the list of c by one place. Which place of v gets nothing from it?

**What I say:** "The loop changes the places for distance 1 and more. The place for distance 0 counts every node below v, and that includes all nodes of c. So it grows by the total of c. In a list with simple counts, this step doesn't exist, because a node of c never has distance 0 from v."

**Nuance:** if this line is missing, Example 1 gives 5 instead of 6, and Example 2 gives 13 instead of 19. I ran it. The next node upwards uses this total for its own first place, so the mistake spreads.

## 10. Follow-up questions the interviewer might ask

**"Many ranges are asked for the same tree."**
Compute the number of paths for each length once, and then build running sums over these numbers. A range is one subtraction. The numbers for all lengths cost O(n²) with Approach 2, or O(n log² n) with centroids and a fast Fourier transform. After that, each question costs O(1).

**"The edges have positive lengths. Count the paths with a total length of at most K."**
Use Approach 4, and sort the distances of each part instead of counting them per distance. Two pointers, one from each end of the sorted list, count the pairs with a sum of at most K. Subtract the pairs of each branch. O(n log² n) time because of the sorting, O(n) space.

**"What is the median distance between two nodes?"**
Search for it with binary search. For a number m, count the pairs with a distance of at most m, with k₁ = 1 and k₂ = m. Take the smallest m that reaches half of all pairs. O(n log n) time with Approach 5, O(n) space.

**"Print the paths too, not only their number."**
The output can have 2 · 10^10 lines, so it can only work if the answer is small. At a centroid, keep for each distance a list of the nodes, and go through the lists from k₁ − d to k₂ − d. None of these lists is empty up to the largest distance seen so far, so no step is wasted. O(n log n + number of paths) time, O(n) space besides the output.

**"Only some nodes are special. Count the paths whose two ends are special."**
In Approach 5, a node counts 1 in the lists only if it is special, and 0 otherwise. The first place becomes `special[v] + atLeast(deep[v], 0)`, and the paths that go down from v count only if v is special. Heights and places stay as they are. O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating a range as a loop over fixed lengths.** It is correct, but the range can have 200,000 lengths.
- **Summing from the front in shared lists.** Then a new node changes all sums, and either the time or the result is wrong.
- **Forgetting that pairs inside one branch are wrong pairs.** In Approach 4 without the subtraction, Example 1 gives `8` instead of 6, and Example 2 gives `26` instead of 19 (verified).
- **Measuring a branch from its own first node.** If the branches in Approach 4 start with distance 0 instead of 1, other pairs are subtracted than were added. Example 1 gives `8` (verified). Example 2 still gives 19, by luck.

### Implementation mistakes

> [!MISTAKE] One place too few at the upper end
> With `atLeast(v, k2 - d)` instead of `atLeast(v, k2 - d + 1)`, partners at the largest allowed distance are lost. Example 2 gives `13` instead of 19. Example 1 still gives 6 (both verified).

- **One too many at the lower end.** In Approach 3, `atMost(k1 - dist[i])` instead of `atMost(k1 - dist[i] - 1)` loses the partners at the smallest allowed distance. Example 1 gives `2` instead of 6 (verified).
- **No limit in `atMost`.** If k₂ − d is larger than the largest distance in the part, the question begins behind the end of the tree and reads old values. Example 1 gives `7`, and Example 2 gives `28` (verified).
- **Adding before asking.** If a child's list is added to v first, its nodes find each other. Approach 5 then gives `7` for Example 1 and `24` for Example 2 (verified).
- **`int` for the answer.** A star with 200,000 nodes and the range 1 to n gives `-1474936480` instead of 19999900000 (verified).
- **No cast in the product.** If node 1 has two children with 99,998 leaves each, the range 4 to 5 gives `1409665412` instead of 9999600004 (verified). Small tests don't show it.

## 12. Pattern recognition

**The pattern:** count pairs across the branches of a node, where each node needs partners in a range. Replace counts by running sums, and choose the direction of the sums so that the cheap step stays cheap.

**Signals in the problem statement:**

- "At least … and at most …" for the length of a path in a tree.
- The range can be as wide as the tree, so its lengths can't be handled one by one.
- Only the number of paths is wanted, and it can be larger than an `int`.
- There is a known solution for one exact value.

**Related problems in this list:**

- [[cses-fixed-length-paths-i|Fixed-Length Paths I]]: one length, with counts instead of sums.
- [[cses-finding-a-centroid|Finding a Centroid]]: one step of the centroid versions.
- [[cses-static-range-sum-queries|Static Range Sum Queries]]: a range as the difference of two running sums.
- [[cses-subtree-queries|Subtree Queries]]: a Fenwick tree for sums that change.
- [[cses-distinct-colors|Distinct Colors]]: children are merged into the largest one.

**Takeaway:** if you need a range instead of one value, store sums. If the list grows at the front, sum from the back.

## 13. 60-second revision card

**Key insight:** store for each node how many nodes are d or more edges below it. The deepest child's list can be taken over with one new number in front, and every range of partners is one subtraction.

**Invariant:** when v is finished, `deeper[pos[v] + d]` is the number of nodes that are d or more edges below v.

**Complexity:** O(n) time, O(n) space, for every range, no recursion. With centroids: O(n log n) time.

**Code skeleton:**

```java title="Fixed-Length Paths II with shared sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] height, pos, deeper;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k1 = read(in), k2 = read(in);
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
        int[] order = new int[n], parent = new int[n + 1], deep = new int[n + 1];
        order[0] = 1;
        for (int i = 0, size = 1; i < n; i++) {
            for (int e = head[order[i]]; e != 0; e = next[e]) {
                if (to[e] == parent[order[i]]) continue;
                parent[to[e]] = order[i];
                order[size++] = to[e];
            }
        }
        height = new int[n + 1];
        pos = new int[n + 1];
        deeper = new int[n];
        for (int i = n - 1; i > 0; i--) {
            int v = order[i], p = parent[v];
            if (deep[p] == 0 || height[v] + 1 > height[p]) {
                deep[p] = v;
                height[p] = height[v] + 1;
            }
        }
        for (int i = 1, free = height[1] + 1; i < n; i++) {
            int v = order[i];
            boolean shares = v == deep[parent[v]];
            pos[v] = shares ? pos[parent[v]] + 1 : free;
            if (!shares) free += height[v] + 1;
        }
        long answer = 0;
        for (int i = n - 1; i >= 0; i--) {
            int v = order[i];
            deeper[pos[v]] = 1 + atLeast(deep[v], 0);
            answer += atLeast(v, k1) - atLeast(v, k2 + 1);
            for (int e = head[v]; e != 0; e = next[e]) {
                int c = to[e];
                if (c == parent[v] || c == deep[v]) continue;
                for (int d = 1; d <= height[c] + 1; d++) {
                    long nodes = atLeast(c, d - 1) - atLeast(c, d);
                    answer += nodes * (atLeast(v, k1 - d) - atLeast(v, k2 - d + 1));
                }
                deeper[pos[v]] += deeper[pos[c]];
                for (int d = 0; d <= height[c]; d++) deeper[pos[v] + d + 1] += deeper[pos[c] + d];
            }
        }
        System.out.println(answer);
    }

    static int atLeast(int v, int d) {
        return v == 0 || d > height[v] ? 0 : deeper[pos[v] + Math.max(d, 0)];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The range low to high is `atLeast(low) - atLeast(high + 1)`.
- A negative distance means "all", a distance above the height means "none".
- The total of a child also goes into the first place of its parent.
- Ask first, then add. `long` for the answer and for the product.

**What to say in one breath:** "Each path is counted at its highest node. A node keeps the numbers of nodes that are at least d edges below it. It takes this list over from its deepest child and writes one number in front. For each other child, every distance d asks for the partners from k₁ − d to k₂ − d with one subtraction, and then the shorter list is added. All lists together have n places, so it's linear."
