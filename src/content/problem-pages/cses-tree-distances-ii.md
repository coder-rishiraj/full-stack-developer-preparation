---
problemId: cses-tree-distances-ii
title: Tree Distances II
source: cses
sourceUrl: https://cses.fi/problemset/task/1133
difficulty: medium
patterns: [trees, tree-dp, rerooting, subtree-sizes]
relatedLessons: [a11-tree-dp, a6-nary-trees, a6-dfs, a8-bfs, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given a **tree**: n nodes and n − 1 edges, with exactly one way between any two nodes. The distance between two nodes is the number of edges on this way. For every node, add up its distances to all other nodes. Print the n sums in the order of the nodes.

**Example 1** (the CSES example)

- Input: `5`, then the edges `1 2`, `1 3`, `3 4`, `3 5`
- Output: `6 9 5 8 8`
- Why: node 1 is one step away from 2 and 3, and two steps away from 4 and 5. That makes 1 + 1 + 2 + 2 = 6.

**Example 2** (an extra example)

- Input: `7`, then the edges `1 2`, `1 3`, `3 4`, `3 5`, `5 6`, `5 7`
- Output: `12 17 9 14 10 15 15`
- Why: node 3 has the distances 1, 2, 1, 1, 2, 2 to the others. That makes 9, the smallest sum.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- The input is a tree with n − 1 edges, and 1 ≤ a, b ≤ n for each edge.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short, and it rests on one small observation about a single edge.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the tree of Example 2 and compute the sums for the nodes 1 and 3 by hand.
3. Compare the two calculations number by number. Which distances got smaller when you moved from 1 to 3, and which got larger? By how much?
4. Say a first solution. Estimate how many steps it needs for n = 200,000.
5. Estimate the largest sum that can appear in the output. Then write a program and test it with a line of 200,000 nodes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take one edge away. The tree falls into two parts. If you walk over this edge, you get one step closer to every node of one part. What happens to the nodes of the other part?

> [!HINT] Hint 2: the kind of tool you need
> Hang the tree up at node 1 and count how many nodes are below each node, with the node itself. With these sizes, you can get the sum of a child from the sum of its parent in one step.

> [!HINT] Hint 3: almost the whole plan
> Make a list of the nodes in which every parent stands before its children. Go through it backwards and add up the sizes. The sum for node 1 is the total of the sizes of all other nodes. Then go through the list forwards: the sum of a child is the sum of its parent, plus n, minus two times the size of the child.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 12 17 9 14 10 15 15
- [ ] n = 1 gives 0
- [ ] A line of 5 nodes gives 10 7 6 7 10
- [ ] A line of 200,000 nodes gives 19999900000 for node 1, and no negative number appears
- [ ] I can say why walking over an edge changes the sum by "n minus two times a size"

## 3. Interview script: understand the problem (≈4 min)

**Me:** For each node, I need the sum of its distances to all others. All sums on one line, in the order of the nodes?

**Interviewer:** Yes.

**Me:** Then I first ask how large a sum can get. The worst tree is a line. From its end, the distances are 1, 2, 3, up to n − 1. The sum is n(n − 1)/2. For n = 200,000 that's 19,999,900,000.

**Interviewer:** Why does that matter?

**Me:** An `int` in Java goes up to 2,147,483,647. So the sums need `long`. I'm glad I asked now, because the examples would never show it. Now let me compare two neighbours in Example 2 by hand.

```mermaid title="Example 2, and the edge between 1 and 3"
flowchart TD
    N1["1: sum 12"] ==>|"cross this edge"| N3["3: sum 9"]
    N1 --> N2["2"]
    N3 --> N4["4"]
    N3 --> N5["5"]
    N5 --> N6["6"]
    N5 --> N7["7"]
```

```text
to node        1    2  |  3    4    5    6    7     sum
from 1         0    1  |  1    2    2    3    3      12
from 3         1    2  |  0    1    1    2    2       9
change        +1   +1  | -1   -1   -1   -1   -1      -3
```

**Me:** That's a nice pattern. When I walk from 1 to 3, the five nodes on the side of 3 get one step closer. The two nodes on the side of 1 get one step farther. So the sum changes by 2 − 5 = −3.

**Interviewer:** Keep that thought.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A search from each node needs more than 10^11 steps. The largest sum is about 2 · 10^10, so I use `long`. |
| n = 1 is allowed | No edges, and the only sum is 0. |
| The input is a tree | Every edge splits it into exactly two parts. The whole solution uses this. |
| Time limit 1 s | Fast input, and one output for all results. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The results are printed in the order of the node numbers | I store them in an array, because I compute them in another order. |
| The exact sums are wanted, without a modulus | I need a type that is large enough. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space after the last number is accepted | The CSES output shows numbers separated by spaces. |
| A node with a small number can be below a node with a large one | The statement says nothing about the numbering. So I must not use the numbers as an order. |

### Edge cases I will keep in mind

- One node: `1`. The answer is 0.
- Two nodes: 1 1.
- A line of 5 nodes: 10 7 6 7 10.
- A star with 5 nodes: 4 7 7 7 7.
- A parent with a larger number than its child: the edges `1 3` and `3 2` give 3 3 2.
- The first line whose sum does not fit into an `int`: n = 65,537.
- The largest line: n = 200,000.

## 4. Think out loud: from first idea to best solution

> "One search per node gives the sums directly, but that's n². So I hang the tree up at node 1. Then every other node is either inside my subtree or outside of it. I compute the inside sums from the children and the outside sums from the parent. That's linear. And if I write down the formula for inside plus outside, most of it cancels out. What's left is the rule from my small table: when I cross an edge, the sum changes by n minus two times the size."

All programs store the tree in three arrays. Each edge a–b becomes two links, a → b and b → a, with the numbers 1, 2, 3, … `to[link]` is the node where the link leads. `head[v]` is the newest link of node v, and `next[link]` is the link of the same node before it, or 0 at the end. [[cses-tree-diameter|Tree Diameter]] shows these arrays with all values for a small tree.

### Approach 1: Search from every node (too slow)

#### What I say out loud

> "A breadth-first search from a node gives me all its distances. I add them up. I repeat this for each node."

#### Intuition

A **breadth-first search** (BFS) uses a queue and moves away from the start step by step. When a node is taken out of the queue, its distance is known, so I can add it to the sum right there. In a tree, it is enough to skip the neighbour from which I came. More about BFS is in the lesson [[a8-bfs|BFS]].

#### Algorithm

1. For each node `start` from 1 to n: run a BFS with `queue`, `parent` and `distance`.
2. For each node that leaves the queue, add its distance to `sum`, a `long`.
3. Write down `sum`.

#### Why it is correct

Every node enters the queue exactly once, with its exact distance. So the sum contains the distance to each node once. The start itself adds 0.

#### Dry run

Example 2.

| Start | to 1 | to 2 | to 3 | to 4 | to 5 | to 6 | to 7 | Sum |
|---|---|---|---|---|---|---|---|---|
| 1 | 0 | 1 | 1 | 2 | 2 | 3 | 3 | 12 |
| 2 | 1 | 0 | 2 | 3 | 3 | 4 | 4 | 17 |
| 3 | 1 | 2 | 0 | 1 | 1 | 2 | 2 | 9 |
| 4 | 2 | 3 | 1 | 0 | 2 | 3 | 3 | 14 |
| 5 | 2 | 3 | 1 | 2 | 0 | 1 | 1 | 10 |
| 6 | 3 | 4 | 2 | 3 | 1 | 0 | 2 | 15 |
| 7 | 3 | 4 | 2 | 3 | 1 | 2 | 0 | 15 |

It prints `12 17 9 14 10 15 15`.

#### Java code

```java title="Approach 1: search from every node (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0

    public static void main(String[] args) throws IOException {
        int n = readTree();
        StringBuilder out = new StringBuilder();
        for (int start = 1; start <= n; start++) {
            out.append(sumFrom(start, n)).append(' ');
        }
        System.out.println(out);
    }

    /** The sum of the distances from start to all nodes (BFS). */
    static long sumFrom(int start, int n) {
        int[] queue = new int[n];
        int[] parent = new int[n + 1];
        int[] distance = new int[n + 1];
        int count = 0;
        long sum = 0;
        queue[count++] = start;
        for (int i = 0; i < count; i++) {
            int node = queue[i];
            sum += distance[node];
            for (int link = head[node]; link != 0; link = next[link]) {
                int other = to[link];
                if (other == parent[node]) continue;        // the way back
                parent[other] = node;
                distance[other] = distance[node] + 1;
                queue[count++] = other;
            }
        }
        return sum;
    }

    /** Reads n and the edges. Each edge becomes two links, one for each direction. */
    static int readTree() throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            in.nextToken();
            int a = (int) in.nval;
            in.nextToken();
            int b = (int) in.nval;
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
        return n;
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes. Each of the n searches handles n nodes and 2(n − 1) links. For n = 200,000 these are about 1.2 · 10^11 steps, or about 20 minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)**: about 5n places for the links and 3n for one search.

#### The bridge to the next approach

> "The table has 49 numbers, and I print only 7 sums. For n = 200,000 it has 40 billion numbers. So I can't look at single distances any more. I must work with whole groups of nodes: if a group moves one step away from me, the sum grows by the size of the group. Which groups are there? If the tree hangs from a root, everything below a child is such a group. From the child to its parent, all distances into this group grow by exactly one."

### Approach 2: Sum inside the subtree and sum outside of it (too deep for a line)

#### What I say out loud

> "Node 1 is the root. inside[v] is the sum of the distances from v to all nodes of its subtree. outside[v] is the sum to all other nodes. The answer is inside plus outside. I get inside from the children, on the way back up. I get outside from the parent, on a second way down. For both, I also need the number of nodes in each subtree."

#### Intuition

A **subtree** of v is v with everything below it, and `size[v]` is its number of nodes. ([[cses-subordinates|Subordinates]] is only about computing these sizes.)

**From the children to the parent.** Suppose child c has the sum `inside[c]` over `size[c]` nodes. Its parent p is one step farther from each of these nodes. So c contributes `inside[c] + size[c]` to `inside[p]`.

**From the parent to a child.** The nodes outside the subtree of c are of two kinds, seen from p:

```text
                 (above p)          outside[p]
                     |
                     p              p itself: distance 0
                   /   \
                  /     \
                 c      siblings    rest = inside[p] - (inside[c] + size[c])
               / | \
             subtree of c           not outside, so it is taken away

outside[c] = outside[p] + rest + (n - size[c])
```

The first two parts are the distances measured from p. The last part is the extra step from c up to p. It is needed for each of the `n - size[c]` nodes outside, p included.

#### Algorithm

1. `goDown(node, parent)`: set `size[node] = 1`. For each child: call `goDown`, add `size[child]` to `size[node]`, and add `inside[child] + size[child]` to `inside[node]`.
2. `spread(node, parent)`: for each child, compute `outside[child]` with the formula above, then call `spread` for the child.
3. Call both for node 1. `outside[1]` is 0, because nothing is outside the subtree of the root.
4. Print `inside[v] + outside[v]` for each v.

#### Why it is correct

- **`inside`:** the subtree of v consists of v (distance 0) and the subtrees of its children, which do not overlap. The way from v into the subtree of c starts with the step to c. So each distance is the one from c, plus 1.
- **`outside`:** the way from c to any node outside its subtree starts with the step to p. So each distance is the one from p, plus 1. The distances from p to these nodes are `outside[p]` and what `inside[p]` contains apart from c's part.
- **Order:** `spread` sets the value of a child before it goes down to it. So `outside[node]` is always ready.
- Every node is inside or outside, never both. So `inside + outside` counts each node once.

#### Dry run

Example 2. After `goDown`:

| Node | 1 | 2 | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|---|---|
| `size` | 7 | 1 | 5 | 1 | 3 | 1 | 1 |
| `inside` | 12 | 0 | 6 | 0 | 2 | 0 | 0 |

For example, `inside[3]` = (0 + 1) for node 4 + (2 + 3) for node 5 = 6. Then `spread`, in the order of the calls:

| Child c | Parent p | `outside[p]` | `rest` | `n - size[c]` | `outside[c]` | Answer |
|---|---|---|---|---|---|---|
| 3 | 1 | 0 | 12 − (6 + 5) = 1 | 2 | 3 | 6 + 3 = 9 |
| 5 | 3 | 3 | 6 − (2 + 3) = 1 | 4 | 8 | 2 + 8 = 10 |
| 7 | 5 | 8 | 2 − (0 + 1) = 1 | 6 | 15 | 15 |
| 6 | 5 | 8 | 2 − (0 + 1) = 1 | 6 | 15 | 15 |
| 4 | 3 | 3 | 6 − (0 + 1) = 5 | 6 | 14 | 14 |
| 2 | 1 | 0 | 12 − (0 + 1) = 11 | 6 | 17 | 17 |

Node 1 has 12 + 0. It prints `12 17 9 14 10 15 15`.

#### Java code

```java title="Approach 2: sum inside the subtree and sum outside of it (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0

    static int[] size;                                      // nodes in the subtree of v, with v itself
    static long[] inside;                                   // sum of distances from v into its subtree
    static long[] outside;                                  // sum of distances from v to all other nodes

    public static void main(String[] args) throws IOException {
        int n = readTree();
        size = new int[n + 1];
        inside = new long[n + 1];
        outside = new long[n + 1];
        goDown(1, 0);
        spread(1, 0, n);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(inside[v] + outside[v]).append(' ');
        System.out.println(out);
    }

    /** Fills size and inside for the whole subtree of node. */
    static void goDown(int node, int parent) {
        size[node] = 1;
        for (int link = head[node]; link != 0; link = next[link]) {
            int child = to[link];
            if (child == parent) continue;                  // the way back up
            goDown(child, node);
            size[node] += size[child];
            inside[node] += inside[child] + size[child];    // each of these nodes is one step farther
        }
    }

    /** Fills outside for all nodes below node. outside[node] is already correct. */
    static void spread(int node, int parent, int n) {
        for (int link = head[node]; link != 0; link = next[link]) {
            int child = to[link];
            if (child == parent) continue;
            long rest = inside[node] - (inside[child] + size[child]);       // node's subtree without child's
            outside[child] = outside[node] + rest + (n - size[child]);      // one step more for each node
            spread(child, node, n);
        }
    }

    /** Reads n and the edges. Each edge becomes two links, one for each direction. */
    static int readTree() throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            in.nextToken();
            int a = (int) in.nval;
            in.nextToken();
            int b = (int) in.nval;
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
        return n;
    }
}
```

#### Time complexity

**O(n).** Each of the two methods is called once for each node, and together their loops look at each link twice. For n = 200,000 that is a bit more than a million steps.

#### Space complexity

**O(n)** for the arrays, and **O(h)** for the open calls, where h is the depth of the tree. For a line, h is n.

I tried lines of different length with JDK 17 and default settings on my laptop. With 15,000 nodes, three runs out of three worked. With 20,000, all three ended with a `StackOverflowError`. The exact limit depends on the machine and its settings, but a line of 200,000 nodes is allowed in this problem, and it is far too deep.

#### The bridge to the next approach

> "Two things bother me: the depth, and the long formula. The depth is easy to repair. A BFS gives an order with parents before children, and two loops over it replace the recursions. For the formula, I add inside[c] on both sides and look what happens."

```text
answer[c] = inside[c] + outside[c]
          = inside[c] + outside[p] + inside[p] - inside[c] - size[c]
                                               + n - size[c]
          =             outside[p] + inside[p] + n - 2 * size[c]
          = answer[p]                          + n - 2 * size[c]
```

> "`inside[c]` cancels out. The answer of a child depends only on the answer of its parent, on n, and on one size. And that's what I saw in my table at the beginning: −3 = 7 − 2 · 5."

### Approach 3: Move the root over each edge (recommended)

#### What I say out loud

> "I compute the sum for node 1 directly. Then I walk through the tree. When I step from a parent to a child, the size[child] nodes on the child's side get one step closer, and the n − size[child] others get one step farther. So the sum changes by n − 2 · size[child]. Every other sum follows from its parent's in one step."

#### Intuition

This technique is called **rerooting**: the answer is known for one root, and then the root moves over one edge at a time. I don't rebuild anything. I ask only what the move changes.

```text
     side of p                 side of c
     n - size[c] nodes         size[c] nodes

        ( ..... p ) --------- ( c ..... )

from p to c:   each +1         each -1

change = (n - size[c]) - size[c] = n - 2 * size[c]
```

Two examples from the tree: the step 1 → 3 has size 5, so the change is 7 − 10 = −3. The step 3 → 5 has size 3, so it is 7 − 6 = +1. Notice the sign. The sum gets smaller as long as the larger half of the tree lies ahead of me.

**The sum for node 1** also comes from the sizes. Each edge between a child c and its parent is used by the ways from node 1 to the `size[c]` nodes below it. So the edge contributes `size[c]` steps in total. The sum for node 1 is the sum of all sizes, without the root's own.

#### Algorithm

1. BFS from node 1: the array `order` and the parents.
2. From the end of `order` to the beginning, without the root: add 1 to `size[child]` for the child itself, add this size to its parent, and add it to `sum[1]`.
3. From the beginning to the end, without the root: `sum[child] = sum[parent] + n - 2 * size[child]`.
4. Print all sums.

#### Why it is correct

- **Sizes:** in the backward loop, all children of a node have added their sizes before it is the node's turn, because they stand after it in the BFS order. Then it adds itself.
- **`sum[1]`:** the distance from node 1 to a node v is the number of edges on the way. Count these steps edge by edge instead of node by node: the edge above c is on the way to v exactly if v is in the subtree of c. That gives `size[c]` for each edge.
- **The step over an edge:** removing the edge p–c splits the tree into two parts. From c, a way into the part of p starts with this edge, so it is one longer than from p. From p, a way into the part of c starts with this edge, so from c it is one shorter.
- **Order of the forward loop. Invariant:** when a child is handled, the sum of its parent is final, because the parent stands before it.

**The 30-second version to say to the interviewer:**

> "Take an edge between a parent and a child, and stand at the parent. If I walk over the edge, every node on the child's side gets one step closer, and every other node gets one step farther. The child's side has size[child] nodes. So the sum changes by n minus two times this size. I compute the sizes and the sum for node 1 with one loop from the leaves up, and all other sums with one loop from the root down."

#### Dry run

Example 2, `order` = 1 3 2 5 4 7 6. First the loop from the back:

| Child | `size[child]` | Parent | `size[parent]` after | `sum[1]` after |
|---|---|---|---|---|
| 6 | 1 | 5 | 1 | 1 |
| 7 | 1 | 5 | 2 | 2 |
| 4 | 1 | 3 | 1 | 3 |
| 5 | 3 | 3 | 4 | 6 |
| 2 | 1 | 1 | 1 | 7 |
| 3 | 5 | 1 | 6 | **12** |

A size in the column "after" does not contain the parent itself yet. The parent adds itself when it is its turn: 5 goes from 2 to 3, and 3 goes from 4 to 5. The root never has a turn, so `size[1]` stays 6. Nobody reads it.

Then the loop from the front:

| Child | Parent | `sum[parent]` | `size[child]` | Change 7 − 2 · size | `sum[child]` |
|---|---|---|---|---|---|
| 3 | 1 | 12 | 5 | −3 | 9 |
| 2 | 1 | 12 | 1 | +5 | 17 |
| 5 | 3 | 9 | 3 | +1 | 10 |
| 4 | 3 | 9 | 1 | +5 | 14 |
| 7 | 5 | 10 | 1 | +5 | 15 |
| 6 | 5 | 10 | 1 | +5 | 15 |

It prints `12 17 9 14 10 15 15`.

#### Java code

```java title="Approach 3: move the root over each edge (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0

    public static void main(String[] args) throws IOException {
        int n = readTree();
        int[] parent = new int[n + 1];
        int[] order = parentsFirst(n, parent);

        int[] size = new int[n + 1];                        // nodes in the subtree of v, with v itself
        long[] sum = new long[n + 1];                       // sum[v] = the answer for v
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i];
            size[child]++;                                  // the child itself
            size[parent[child]] += size[child];
            sum[1] += size[child];                          // so many ways from node 1 use this edge
        }
        for (int i = 1; i < n; i++) {                       // parents before children
            int child = order[i];
            sum[child] = sum[parent[child]] + n - 2 * size[child];
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(sum[v]).append(' ');
        System.out.println(out);
    }

    /** The nodes in BFS order from node 1: every parent stands before its children. */
    static int[] parentsFirst(int n, int[] parent) {
        int[] order = new int[n];
        int count = 0;
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            int node = order[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int child = to[link];
                if (child == parent[node]) continue;        // the way back up
                parent[child] = node;
                order[count++] = child;
            }
        }
        return order;
    }

    /** Reads n and the edges. Each edge becomes two links, one for each direction. */
    static int readTree() throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            in.nextToken();
            int a = (int) in.nval;
            in.nextToken();
            int b = (int) in.nval;
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
        return n;
    }
}
```

#### Time complexity

**O(n)** for every shape of the tree. The BFS handles n nodes and 2(n − 1) links, and each of the two loops has n − 1 rounds with a fixed number of steps. For n = 200,000 that is about one million steps. n numbers must be printed, so a better order of growth is not possible.

#### Space complexity

**O(n)**: about 5n places for the links, three `int` arrays, and one `long` array with n + 1 places (1.6 MB for the largest n). There is no recursion. The output has at most 11 digits and a space for each node, up to 2.4 MB of text in the `StringBuilder`.

## 5. Comparison table

n = number of nodes, h = depth of the tree when it hangs from node 1 (up to n − 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every node | O(n²) | O(n²) | O(n) |
| 2. Inside and outside, recursion | O(n) | O(n) | O(n) arrays, O(h) open calls |
| 3. Move the root over each edge | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every node | The definition as a program | About 10^11 steps for the largest input | As a reference in tests |
| 2. Inside and outside | Works step by step; also a model for questions without a short formula | A long formula; `StackOverflowError` for deep trees | If the combination of the children can't be written as one change per edge |
| 3. Move the root | One line per step; easy to explain with one picture; safe for every shape | You must see what one step changes | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw one edge with the two sides, write "+1" and "−1", and the formula is there. The code follows from two loops over a BFS order.

**If you don't see the formula:** go through Approach 2 on paper. It is longer but needs no trick, and the formula falls out of it at the end. You can also give Approach 2 with loops instead of recursion.

**Is it optimal?** Yes. The input has n − 1 edges and the output n numbers, so no program can grow more slowly than O(n).

**When another one is better in practice:** the idea of inside and outside is more general. In [[cses-tree-distances-i|Tree Distances I]], the question is about the largest distance. There, a move over an edge has no simple change, because the farthest node can be a different one. So that page keeps the two best branches of each node.

**Where to stop:** when the two loops are written. There is nothing left to gain except constants.

## 7. Interview script: code it and test it

### What I say while coding

> "`sum` is a `long` array. The largest value is n(n − 1)/2, about 2 · 10^10."

> "`parentsFirst` is a BFS. It returns the queue, and it fills the parents. In the queue, each parent stands before its children."

> "The backward loop stops before position 0, since the root has no parent."

> "`size[child]++` counts the child itself. Everything below it has been added already."

> "`2 * size[child]` is at most 400,000, so this part can be an `int`. The sum is a `long`, and Java computes the whole expression as `long`, from left to right."

### Testing out loud

**A normal case, Example 2:** the sizes of the nodes 2 to 7 are 1, 5, 1, 3, 1, 1, together 12. Then 12 − 3 = 9 for node 3, and 9 + 1 = 10 for node 5. It prints `12 17 9 14 10 15 15`. Correct.

**Example 1:** the sizes are 1, 3, 1, 1, so node 1 gets 6. Node 3: 6 + 5 − 6 = 5. Node 2: 6 + 5 − 2 = 9. The nodes 4 and 5: 5 + 5 − 2 = 8. It prints `6 9 5 8 8`. Correct.

**One node:** both loops have no rounds. It prints `0`. Correct.

**Two nodes:** node 2 has size 1, so node 1 gets 1. The change is 2 − 2 = 0. It prints `1 1`. Correct.

**A line of 5 nodes:** the sizes are 4, 3, 2, 1, so node 1 gets 10. The changes are −3, −1, +1, +3. It prints `10 7 6 7 10`. Correct.

**A star with 5 nodes:** node 1 gets 4, and each leaf gets 4 + 5 − 2 = 7. It prints `4 7 7 7 7`. Correct.

**The edges `1 3` and `3 2`:** the order is 1, 3, 2. Size of 2 is 1, size of 3 is 2, so node 1 gets 3. Node 3: 3 + 3 − 4 = 2. Node 2: 2 + 3 − 2 = 3. It prints `3 3 2`. Correct.

**A line with 65,537 nodes:** the first sum is 2,147,516,416, which is a little more than the largest `int`. It prints `2147516416`. Correct.

**A line with 200,000 nodes:** the output starts with `19999900000`. My tests compare all 200,000 values with the formula for a line. Correct.

**Official tests:** all three approaches pass the 7 CSES tests stored with this site. They have at most 10 nodes, so they show neither the overflow nor the deep recursion. My own tests cover both.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One sum per node, size of the largest sum |
| By hand | 5 min | Sums of two neighbours, compared column by column |
| First idea | 3 min | n searches, 10^11 steps |
| The step over an edge | 9 min | Two sides, n − 2 · size, sum for node 1 |
| Order | 4 min | BFS instead of recursion, backward and forward |
| Code | 8 min | Reading the links, BFS, two loops |
| Test | 5 min | Example 2, one node, a line |
| Challenges and follow-ups | 8 min | Overflow, best node, weights |

**Where the time should go:** into the table of two neighbours. Everything else follows from it.

**If you get stuck:**

1. Write the distances from two neighbouring nodes in two rows. Look at the differences, not at the numbers.
2. If the formula seems to have the wrong sign, test it on a leaf. Its size is 1, and moving into a leaf must make the sum larger: n − 2.
3. If you can't find the sum for node 1 from the sizes, compute it with a BFS. That costs nothing extra.

## 9. Interviewer challenges

### About the idea

#### Why does the sum change by n − 2 · size and not by n − size?

**What they are testing:** whether you know where the factor 2 comes from.

**How to reason:** count both groups. What happens to the nodes in front of you, and what to those behind you?

**What I say:** "Two groups change. The nodes behind me, n − size of them, get one step farther. The nodes in front of me, size of them, get one step closer. So it's (n − size) − size. If I forget the second group, the example gives 6 10 8 12 12 instead of 6 9 5 8 8."

**Nuance:** with edge lengths, only the factor changes. For an edge of length w, the sum changes by w · (n − 2 · size).

#### Which node has the smallest sum? Can you tell without comparing all of them?

**What they are testing:** whether you can read more out of the formula.

**How to reason:** when is a step over an edge an improvement?

**What I say:** "A step to a child makes the sum smaller exactly if n − 2 · size is negative, so if more than half of all nodes are in the subtree of this child. So I start at the root and walk to the child with more than half of the nodes, as long as there is one. There can be only one such child. Where I stop, no part is larger than half of the tree. That node has the smallest sum."

**Nuance:** such a node is called a **centroid**, and [[cses-finding-a-centroid|Finding a Centroid]] asks for it. If a child has exactly n/2 nodes, the change is 0, and both nodes have the smallest sum. In general, the centroid is not the middle of the longest way. For the largest distance, the middle is best. For the sum, it is the centroid.

### About the code

#### Where exactly would an `int` fail?

**What they are testing:** whether you estimate the values or only say "to be safe".

**How to reason:** which tree has the largest sum, and for which n does it pass 2^31 − 1?

**What I say:** "The largest sum belongs to the end of a line, n(n − 1)/2. For n = 65,536 that's 2,147,450,880, which still fits. For n = 65,537 it's 2,147,516,416, and an `int` array would print −2147450880. I tried both."

**Nuance:** for a star, the largest sum is about 2n, so it always fits. That's why a test with a star, or with a random tree that is not deep, does not find this bug. The test must be a long line.

#### Why do you need the BFS order? The nodes have numbers, so loop from n down to 2.

**What they are testing:** whether you check what the statement promises.

**How to reason:** the loop needs every child before its parent. Is a child's number always larger?

**What I say:** "The statement gives edges without a direction, and says nothing about the numbers. With the edges 1–3 and 3–2, node 3 is the parent of node 2, seen from node 1. The loop from n down would handle 3 before 2, and the size of 3 would be too small. In BFS order, a parent always comes before its children, whatever the numbers are."

**Nuance:** in some problems, the input has this property, for example if each new node is attached to an older one. Then the extra order can be left out. It has to be written in the statement, though.

## 10. Follow-up questions the interviewer might ask

**"The edges have lengths."**
For the first sum, the edge above c contributes `w · size[c]`. The change over the edge is `w · (n − 2 · size[c])`. O(n) time and O(n) space. Check the largest value again: with lengths up to 10^9 it is about 2 · 10^19, too large for a `long`.

**"Only the distances to some marked nodes count."**
Let `size` count only the marked nodes of a subtree, and replace n by the number of all marked nodes m. The change is m − 2 · size. O(n) time and O(n) space. With weights at the nodes, it works in the same way with sums of weights.

**"Print only the total over all pairs of nodes."**
Look at one edge: it is used by every pair with one node on each side. That gives size · (n − size) for each edge. Add this over all edges. One loop, O(n) time and O(n) space. For a line of 200,000 nodes, this is about 1.3 · 10^15, which fits into a `long`. The product size · (n − size) alone can be 10^10, so compute it as `long` too.

**"Print the sum of the squared distances for each node."**
If a distance d grows by 1, its square grows by 2d + 1. So keep three values for each group of nodes: the number, the sum of the distances, and the sum of the squares. Use inside and outside as in Approach 2, in loops. O(n) time and O(n) space. A line has the largest sum, about n³/3, which is 2.7 · 10^15.

**"Edges are removed and added, and the sums are asked for in between."**
One change can alter all n sums, so recomputing costs O(n) for each change. If there are many changes and only single nodes are asked for, more advanced structures for changing trees exist (link-cut trees or top trees), with about O(log n) per operation. I would name them, and not write them in an interview.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only one of the two groups.** With `n - size` instead of `n - 2 * size`, Example 1 gives `6 10 8 12 12` (verified).
- **Turning the sign around.** With `2 * size - n`, Example 1 gives `6 3 7 4 4` (verified). A leaf can't be better than its neighbour in a tree with more than two nodes.
- **Adding the child's sum without the extra step.** In Approach 2, `inside[child] + 1` instead of `inside[child] + size[child]` moves only one node, not the whole group. Example 1 gives `4 7 3 6 6` (verified).
- **Trying the two ends of the longest way.** That idea belongs to the largest distance. It says nothing about a sum.

### Implementation mistakes

> [!MISTAKE] Sums in an `int` array
> The examples and all small tests are right. For a line of 200,000 nodes, the first number printed is −1474936480 instead of 19999900000 (verified). Compute the largest possible value before you choose the type.

- **Not counting the node itself.** Without `size[child]++`, all sizes are 0, and Example 1 gives `0 5 5 10 10` (verified).
- **Running the second loop backwards.** Then the sum of the parent is still 0 when a child reads it. Example 1 gives `6 9 5 3 3` (verified). The children of the root are right, everything below is wrong.
- **Recursion for a line of 200,000 nodes.** It ends with a `StackOverflowError`.
- **Reading `size[1]`.** In Approach 3, it is n − 1, not n, because the root never adds itself. Use n.
- **Printing in BFS order.** The results must stand in the order 1, 2, …, n.

## 12. Pattern recognition

**The pattern:** rerooting. Compute the answer for one root from the leaves up, then carry it over each edge from the root down. The lesson [[a11-tree-dp|Tree DP]] teaches the first half.

**Signals in the problem statement:**

- "For each node 1, 2, …, n" together with a tree.
- The answer for one single node is easy in O(n).
- A question about distances to all nodes, where whole groups move by the same amount.
- n around 10^5, so O(n) or O(n log n) is needed.

**Related problems in this list:**

- [[cses-tree-distances-i|Tree Distances I]]: the largest distance for each node, by rerooting or with the ends of a longest way.
- [[cses-subordinates|Subordinates]]: the subtree sizes alone.
- [[cses-finding-a-centroid|Finding a Centroid]]: the node with the smallest sum, found with the sizes.
- [[cses-tree-diameter|Tree Diameter]]: one number for the whole tree.
- [[cses-transfer-speeds-sum|Transfer Speeds Sum]]: a sum over all pairs, also counted edge by edge.

**Takeaway:** don't compute the answer for the next node. Compute what changes when you go there.

## 13. 60-second revision card

**Key insight:** crossing the edge from p to c brings size[c] nodes one step closer and moves n − size[c] nodes one step away. So `sum[c] = sum[p] + n - 2 * size[c]`.

**Invariant:** in BFS order, backwards: the sizes of all children are complete. Forwards: the sum of the parent is final.

**Complexity:** O(n) time and O(n) space, no recursion.

**Code skeleton:**

```java title="Tree Distances II, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, links = 0;
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        for (int i = 1; i < n; i++) {
            in.nextToken();
            int a = (int) in.nval;
            in.nextToken();
            int b = (int) in.nval;
            to[++links] = b; next[links] = head[a]; head[a] = links;
            to[++links] = a; next[links] = head[b]; head[b] = links;
        }
        int[] order = new int[n], parent = new int[n + 1], size = new int[n + 1];
        int count = 0;
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            for (int link = head[order[i]]; link != 0; link = next[link]) {
                if (to[link] == parent[order[i]]) continue;
                parent[to[link]] = order[i];
                order[count++] = to[link];
            }
        }
        long[] sum = new long[n + 1];
        for (int i = n - 1; i > 0; i--) {
            size[parent[order[i]]] += ++size[order[i]];
            sum[1] += size[order[i]];
        }
        for (int i = 1; i < n; i++) sum[order[i]] = sum[parent[order[i]]] + n - 2 * size[order[i]];
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(sum[v]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- `long` for the sums: a line of 65,537 nodes is already too much for an `int`.
- n − 2 · size, not n − size.
- Backwards for the sizes, forwards for the sums.
- The numbers of the nodes are not an order.

**What to say in one breath:** "I hang the tree up at node 1 and count the nodes in each subtree. The sum for node 1 is the total of these sizes without the root. When I walk from a parent to a child, the child's subtree gets one step closer and everything else one step farther, so I add n minus two times the size. Two loops over a BFS order, linear time, and the sums need long."
