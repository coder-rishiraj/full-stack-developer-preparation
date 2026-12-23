---
problemId: cses-fixed-length-paths-i
title: Fixed-Length Paths I
source: cses
sourceUrl: https://cses.fi/problemset/task/2080
difficulty: medium
patterns: [trees, centroid-decomposition, counting, subtree-merging]
relatedLessons: [a6-path-problems, a6-diameter, a6-nary-trees, a6-bfs, a11-tree-dp, a8-graph-representation, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a tree with n nodes and a number k. Count the paths that have exactly k edges, and print this one number.

A path goes from one node to another without using a node twice. A path and the same path read backwards are one path.

**Example 1** (the CSES example)

- Input: `5 2`, then the edges `1 2`, `2 3`, `3 4`, `3 5`
- Output: `4`
- Why: the paths with two edges are 1–2–3, 2–3–4, 2–3–5 and 4–3–5.

**Example 2** (an extra example)

- Input: `8 3`, then the edges `1 2`, `2 3`, `3 4`, `4 5`, `3 6`, `6 7`, `6 8`
- Output: `8`
- Why: the paths with three edges join the pairs 1 and 4, 1 and 6, 2 and 5, 2 and 7, 2 and 8, 4 and 7, 4 and 8, 5 and 6.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each edge, and the edges form a tree.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A slow solution takes a few minutes. The interesting part is to make it fast for every shape of tree, also for one long chain.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2 and find all eight paths by hand. For each path, mark its two ends.
3. Look at node 3 only. How many of the eight paths go through it? How could you count them without listing them?
4. Say a first solution. How many steps does it take for a chain of 200,000 nodes?
5. Write a solution that is fast for every tree. Test it with both examples and with k = n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix one node, and look only at the paths through it. Such a path comes out of one branch and goes into another one, or it ends at the node. What is the only thing you need to know about each node of a branch?

> [!HINT] Hint 2: the kind of tool you need
> For one fixed node, count how many nodes there are at each distance. A node at distance d needs partners at distance k − d in the other branches. When all paths through the node are counted, you can remove it, and the tree falls apart. Which node makes the largest remaining part small?

> [!HINT] Hint 3: almost the whole plan
> There are two fast ways. First way: always take a node that leaves parts of at most half the size, count the paths through it, remove it, and go on in each part. Second way: hang the tree up at node 1. For each node, keep the counts "how many nodes are d edges below me". Take over the counts of the deepest child without copying them, shifted by one place, and add only the counts of the other children.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4, and Example 2 gives 8
- [ ] n = 1 with k = 1 gives 0
- [ ] k = 1 gives n − 1
- [ ] A star with 200,000 nodes and k = 2 gives 19999700001
- [ ] A chain of 200,000 nodes with k = 100,000 is fast and does not crash

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count paths with exactly k edges. Is the path from 1 to 3 different from the path from 3 to 1?

**Interviewer:** What does the example say?

**Me:** For n = 5 and k = 2, I find 1–2–3, 2–3–4, 2–3–5 and 4–3–5. That's four, and the expected answer is 4. So the direction doesn't count.

**Interviewer:** Right.

**Me:** In a tree there's only one way from one node to another without turning back. So a path is fixed by its two ends. That means I count the pairs of nodes whose distance is k.

**Interviewer:** Yes. How many pairs can that be?

**Me:** Let me think of a star: one node in the middle and 199,999 around it. With k = 2, every two outer nodes form a path. That's 199,999 · 199,998 / 2, about 2 · 10^10. An `int` can't hold that, so the answer is a `long`. It also means that I can't touch each path one by one.

**Interviewer:** Good. Go through a second example.

**Me:** I take this tree, with k = 3.

```mermaid title="Example 2, drawn from node 1"
flowchart TD
    N1["1"] --- N2["2"]
    N2 --- N3["3"]
    N3 --- N4["4"]
    N3 --- N6["6"]
    N4 --- N5["5"]
    N6 --- N7["7"]
    N6 --- N8["8"]
```

```text
paths with 3 edges, sorted by their highest node

highest node 1:   1-2-3-4    1-2-3-6
highest node 2:   2-3-4-5    2-3-6-7    2-3-6-8
highest node 3:   5-4-3-6    4-3-6-7    4-3-6-8
```

**Me:** Eight paths. All of them go through node 3 here, but only three have it as the highest node. The highest node might be a good way to sort the paths, because each path has only one.

**Interviewer:** Keep that thought.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There are up to 2 · 10^10 pairs of nodes. I have to count in groups. |
| 1 ≤ k ≤ n | k can be larger than every distance in the tree. Then the answer is 0, and no array index may break. |
| The edges form a tree | Two nodes are joined by exactly one path, so I count pairs of nodes. |
| Time limit 1 s | Something near n log n or n steps, and fast input for 400,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A path and its reverse are the same | If I find a path from both ends, I divide by 2. |
| Only the number is wanted | I never have to list the paths. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree may be one long chain | The statement doesn't limit the depth. A recursion may get 200,000 calls deep, so I use loops. |
| The numbers of the nodes have no order | An edge `a b` doesn't say which end is nearer to node 1. |

### Edge cases I will keep in mind

- One node, k = 1: the answer is `0`.
- Two nodes, k = 2: k is larger than every distance, so the answer is `0`.
- k = 1: every edge is a path, so the answer is n − 1.
- k = n: a path with n edges would need n + 1 nodes, so the answer is always `0`.
- A chain of 6 with k = 5: only the whole chain, answer `1`.
- A star of 6 nodes with the centre 6 and k = 2: every two outer nodes, answer `10`.
- A star with 200,000 nodes and k = 2: the answer is `19999700001`, too large for an `int`.

## 4. Think out loud: from first idea to best solution

> "I can search from every node and count what is k steps away. That's n² for long trees. So I count many paths at once: I fix a node and combine its branches by distance. If I go through the nodes from the top down, a long chain is still slow, since only one node falls off at a time. If I always take a middle node, the parts halve, and I get n log n. And there's a second way out: the lists of distances of a parent and of its child are almost the same list. If the parent takes over the longest one, the total work is linear."

All programs store the tree in the arrays `head`, `next` and `to`. Each edge is stored as two links, one for each direction. `head[v]` is the first link of v, `to[e]` is the node to which link e leads, and `next[e]` is the next link of the same node. The value 0 ends a list. [[cses-tree-diameter|Tree Diameter]] shows these arrays with all values for a small tree.

### Approach 1: Search from every node (too slow)

#### What I say out loud

> "I start at each node, walk outwards level by level, and count the nodes that are exactly k steps away. Each path is found twice, once from each end. So at the end I divide by 2."

#### Intuition

This is the definition as a program. The walk is a breadth-first search: it visits all nodes at distance 1, then all at distance 2, and so on. In a tree I don't need marks for visited nodes. It is enough not to step back to the node I came from.

```text
walk from 1, k = 3:      1        distance 0
                         2        distance 1
                         3        distance 2
                       6   4      distance 3    count 2, stop here
```

Notice that the nodes 5, 7 and 8 are not visited. A walk never goes further than k steps.

#### Algorithm

1. `nodesAt(start, k)`: put `start` into a queue with distance 0. Take the nodes in order. If a node has distance k, count it and do not go further. Otherwise append its neighbours, except the one it was reached from.
2. Add up `nodesAt(v, k)` for all nodes v.
3. Print half of the sum.

#### Why it is correct

From `start`, each other node is reached on exactly one way, and the number stored with it is the length of this way. So `nodesAt` returns the number of nodes at distance k.

A path with ends a and b is counted in the walk from a and in the walk from b. Since k ≥ 1, a and b are different nodes, so these are two different walks. No other walk counts it. So the sum is exactly twice the number of paths.

#### Dry run

Example 2, k = 3.

| Start | Nodes at distance 3 | Sum so far | Nodes visited |
|---|---|---|---|
| 1 | 6, 4 | 2 | 5 |
| 2 | 8, 7, 5 | 5 | 8 |
| 3 | none | 5 | 8 |
| 4 | 8, 7, 1 | 8 | 8 |
| 5 | 6, 2 | 10 | 5 |
| 6 | 5, 1 | 12 | 8 |
| 7 | 4, 2 | 14 | 6 |
| 8 | 4, 2 | 16 | 6 |

The sum is 16, and the program prints `8`.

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
        int n = read(in), k = read(in);
        readEdges(in, n);
        queue = new int[n];
        from = new int[n];
        dist = new int[n];

        long ends = 0;
        for (int v = 1; v <= n; v++) ends += nodesAt(v, k);
        System.out.println(ends / 2);                       // each path was found from both ends
    }

    /** The number of nodes that are exactly k edges away from start. */
    static int nodesAt(int start, int k) {
        queue[0] = start;                                   // from[0] and dist[0] stay 0
        int size = 1, found = 0;
        for (int i = 0; i < size; i++) {
            if (dist[i] == k) {
                found++;
                continue;                                   // do not walk further
            }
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

**O(n²)** in the worst case. There are n walks, and one walk visits up to n nodes.

I counted the visited nodes. A chain of 4,000 nodes with k = 4,000 takes 16,000,000 visits, and so does a star with 4,000 nodes and k = 2. For n = 200,000 this grows to 4 · 10^10. At a rough 10^8 simple steps per second, that is more than six minutes.

#### Space complexity

**O(n)** for the links and the queue.

#### The bridge to the next approach

> "In the star, each of the 199,999 outer nodes looks at all the others, although they are all in the same position: one step away from the centre. If I stand on the centre, I can say 'there are 199,999 nodes at distance 1' and count the pairs at once. So I should look at a path from a node on it, not from its end. Which node of the path? I need one that every path has exactly once. The highest node, when the tree hangs at node 1."

### Approach 2: Count each path at its highest node (too slow for deep trees)

#### What I say out loud

> "I hang the tree up at node 1. For each node, called top, I count the paths whose highest node is top. I go through the branches below top, one child after the other. For each distance d, I keep how many nodes I've already seen at this distance. A new node at distance d gets `seen[k - d]` partners."

#### Intuition

A path with the highest node `top` consists of two pieces that go down from `top`: one with d edges and one with k − d edges. The pieces lie in different branches, or one of them is empty.

So the exact nodes don't matter, only their distances. This is the same idea as in [[nc-two-sum|Two Sum]]: go through the values, and for each one ask how many earlier values complete it to k.

```text
top = 3, k = 3                     seen[0] seen[1] seen[2] seen[3]
                                      1       0       0       0     3 itself
branch of 6:   6 at 1, 8 and 7 at 2
   ask:  seen[2], seen[1], seen[1]   -> 0 + 0 + 0
   add:                               1       1       2       0
branch of 4:   4 at 1, 5 at 2
   ask:  seen[2] = 2, seen[1] = 1    -> 2 + 1 = 3 paths
   add:                               1       2       3       0
```

Notice the order: first ask for the whole branch, then add the whole branch. Two nodes in the same branch must not find each other. The way from 7 to 8 does not go through node 3.

When `top` is finished, I mark it as removed. From then on, no walk enters it. So for the next nodes, only the part below them is left.

#### Algorithm

1. List the nodes from node 1 downwards, parents before children. Take them as `top` in this order.
2. Set `seen[0] = 1`, for `top` itself.
3. For each branch: `walk` lists its nodes with their distance from `top`, up to distance k. First add `seen[k - dist]` for each of them. Then count each of them in `seen`.
4. Set the used places of `seen` back to 0. Mark `top` as removed.

#### Why it is correct

**Each path is counted at one place only.** In a tree with a root, a path goes up and then down, and it has exactly one highest node. When this node is `top`, all nodes of the path are still there, because only nodes that came earlier in the list are removed, and the nodes of the path are all below `top`. No earlier `top` is on the path, so it wasn't counted before. After this turn its highest node is gone, so it can't be counted again.

**At `top`, exactly the right pairs are counted.** Two nodes x and y in different branches have the distance dist(x) + dist(y). The later one of them finds the earlier one in `seen[k - dist]` exactly if this sum is k. A path that ends at `top` is found through `seen[0]`.

#### Dry run

Example 2, k = 3. "Partners" are the values `seen[k - dist]`.

| top | Branch: node@distance | Partners | `seen[0..3]` after | Paths at this top |
|---|---|---|---|---|
| 1 | 2@1 3@2 6@3 4@3 | 0, 0, 1, 1 | 1 1 1 2 | 2 |
| 2 | 3@1 6@2 4@2 8@3 7@3 5@3 | 0, 0, 0, 1, 1, 1 | 1 1 2 3 | 3 |
| 3 | 6@1 8@2 7@2 | 0, 0, 0 | 1 1 2 0 | 0 |
| 3 | 4@1 5@2 | 2, 1 | 1 2 3 0 | 3 |
| 6 | 8@1 | 0 | 1 1 0 0 | 0 |
| 6 | 7@1 | 0 | 1 2 0 0 | 0 |
| 4 | 5@1 | 0 | 1 1 0 0 | 0 |
| 8, 7, 5 | no branches | | | 0 |

2 + 3 + 3 = 8. The program prints `8`.

#### Java code

```java title="Approach 2: count each path at its highest node (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static int[] parent;
    static boolean[] removed;                               // this node has had its turn
    static int[] seen;                                      // seen[d] = nodes at distance d, finished branches
    static int[] queue, from, dist;                         // the current walk

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        readEdges(in, n);
        removed = new boolean[n + 1];
        seen = new int[k + 1];
        queue = new int[n];
        from = new int[n];
        dist = new int[n];

        long answer = 0;
        for (int top : levelOrder(n)) {                     // parents before children
            answer += pathsThrough(top, k);
            removed[top] = true;
        }
        System.out.println(answer);
    }

    /** The number of paths with k edges that contain c and no removed node. */
    static long pathsThrough(int c, int k) {
        long paths = 0;
        int deepest = 0;
        seen[0] = 1;                                        // c itself
        for (int e = head[c]; e != 0; e = next[e]) {
            if (removed[to[e]]) continue;
            int size = walk(to[e], c, k);
            for (int i = 0; i < size; i++) paths += seen[k - dist[i]];
            for (int i = 0; i < size; i++) seen[dist[i]]++;
            deepest = Math.max(deepest, dist[size - 1]);
        }
        Arrays.fill(seen, 0, deepest + 1, 0);               // clean only what was used
        return paths;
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

**O(n · min(h, k))**, where h is the number of levels below node 1. A node is visited once for each node above it that is at most k steps away.

This is fast for flat trees. For a complete binary tree with 200,000 nodes and k = 20, I counted 3,137,875 visited nodes. For a chain it is still **O(n²)**: 7,998,000 visits for n = k = 4,000, which is n(n − 1)/2. For n = 200,000 that is 2 · 10^10.

#### Space complexity

**O(n + k)**, which is O(n) because k ≤ n: the links, the list of nodes, the queue and `seen`.

#### The bridge to the next approach

> "Why is the chain slow? I remove its first node, and what remains is a chain that is only one node shorter. Then I walk through all of that again. But nothing in the count at one node depends on it being the highest. I could take any node: count the paths through it, remove it, and go on with what is left. So I'm free to choose. If I took the middle of the chain first, two halves would remain. For a general tree I need a node that leaves only parts of at most half the size."

### Approach 3: Always take the middle node

#### What I say out loud

> "I look for a node that leaves no part with more than half of the nodes. That's a centroid. I count all paths through it, in the same way as before, and remove it. Every other path lies completely inside one of the parts. I do the same in each part. Since the sizes halve, each node is in at most 18 parts."

#### Intuition

A node that splits a tree into parts of at most half the size is called a **centroid**. The page [[cses-finding-a-centroid|Finding a Centroid]] shows that every tree has one, and how to find it: list the part from any node downwards, add up the subtree sizes from the bottom, and stop at the first node with at least half of the part below it (itself included).

Removing a centroid, and then a centroid of each remaining part, and so on, is called **centroid decomposition**. The order of removal forms a new tree. This is it for Example 2:

```mermaid title="Which node is removed first in which part"
flowchart TD
    C3["3: part 1..8, counts 8 paths"] --> C1["1: part 1, 2"]
    C3 --> C5["5: part 4, 5"]
    C3 --> C6["6: part 6, 7, 8"]
    C1 --> C2["2"]
    C5 --> C4["4"]
    C6 --> C7["7"]
    C6 --> C8["8"]
```

Notice two things. An arrow here is not an edge of the tree: 3 and 5 are not neighbours. It means "then this node, inside a part that was left". And the new tree has three levels, although the old one has five. For a chain of 200,000 nodes, the difference is 200,000 levels against at most 18.

Why at most 18? The first part has n nodes, the parts on the next level have at most n/2, then n/4, and so on. After 17 halvings of 200,000, one node is left: 200,000 / 2^17 is about 1.5. So the levels 0 to 17 are enough.

#### Algorithm

1. Keep a list `todo` with one node of each part that is waiting. At the beginning, it contains node 1, which stands for the whole tree.
2. Take a node out of `todo`. `findCentre` finds the centroid of its part.
3. Count the paths through the centroid with `pathsThrough`. This method is the same as in Approach 2.
4. Mark the centroid as removed. Each of its neighbours that is still there begins a new part: put it into `todo`.
5. Stop when `todo` is empty.

`todo` replaces a recursion. In which order the parts are handled does not matter, since they don't share a node.

#### Why it is correct

Take any path with k edges. At the start, it lies inside one part, the whole tree. Look at the first removed node that is on the path. Until then, the path was not cut, so all of its nodes were in the same part, and `pathsThrough` counts it there. Afterwards, the node is gone, so the path can't be counted again.

Every node gets removed at some time, because each part with at least one node loses its centroid. So each path is counted exactly once.

#### Dry run

Example 2, k = 3.

| Part, as listed | Half | Centroid | Branches: node@distance | Partners | Paths |
|---|---|---|---|---|---|
| 1 2 3 6 4 8 7 5 | 4 | 3 (6 nodes in its subtree) | 6@1 8@2 7@2 | 0, 0, 0 | 0 |
| | | | 4@1 5@2 | 2, 1 | 3 |
| | | | 2@1 1@2 | 3, 2 | 5 |
| 2 1 | 1 | 1 | 2@1 | 0 | 0 |
| 2 | 0.5 | 2 | none | | 0 |
| 4 5 | 1 | 5 | 4@1 | 0 | 0 |
| 4 | 0.5 | 4 | none | | 0 |
| 6 8 7 | 1.5 | 6 | 8@1, then 7@1 | 0, then 0 | 0 |
| 7, then 8 | 0.5 | 7, then 8 | none | | 0 |

All 0 + 3 + 5 = 8 paths go through node 3, and the program prints `8`. The later parts are too small for a path with three edges.

Compare the branch 2@1 1@2 with Approach 2. There, node 3 did not look upwards any more. Here, the nodes 1 and 2 are a normal branch of node 3.

#### Java code

```java title="Approach 3: always take the middle node (centroid decomposition)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static boolean[] removed;                               // this node has had its turn
    static int[] seen;                                      // seen[d] = nodes at distance d, finished branches
    static int[] queue, from, dist;                         // the current walk
    static int[] up, below;                                 // only for findCentre

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        readEdges(in, n);
        removed = new boolean[n + 1];
        seen = new int[k + 1];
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
            answer += pathsThrough(centre, k);
            removed[centre] = true;
            for (int e = head[centre]; e != 0; e = next[e]) {
                if (!removed[to[e]]) todo[open++] = to[e];  // each neighbour begins a new part
            }
        }
        System.out.println(answer);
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

    /** The number of paths with k edges that contain c and no removed node. */
    static long pathsThrough(int c, int k) {
        long paths = 0;
        int deepest = 0;
        seen[0] = 1;                                        // c itself
        for (int e = head[c]; e != 0; e = next[e]) {
            if (removed[to[e]]) continue;
            int size = walk(to[e], c, k);
            for (int i = 0; i < size; i++) paths += seen[k - dist[i]];
            for (int i = 0; i < size; i++) seen[dist[i]]++;
            deepest = Math.max(deepest, dist[size - 1]);
        }
        Arrays.fill(seen, 0, deepest + 1, 0);               // clean only what was used
        return paths;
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

**O(n log n)**, for every shape of the tree. A part with s nodes costs O(s): `findCentre` lists all s nodes once, `pathsThrough` lists at most s − 1 nodes and cleans at most s places of `seen`. The parts on one level of the new tree have at most n nodes together, and there are at most log₂ n + 1 levels.

For a chain of 200,000 nodes with k = 100,000, I counted 3,337,875 nodes listed in `findCentre` and 3,137,875 in `pathsThrough`. That is about 6.5 million instead of 2 · 10^10.

#### Space complexity

**O(n)**: twelve `int` values per node (four of them for `next` and `to`), about 9.6 MB, and the marks. No recursion.

#### The bridge to the next approach

> "This is fast enough. But each node is still looked at up to 18 times. Let me go back to the rooted tree. Suppose I know for child c how many nodes are 0, 1, 2, … edges below it. Seen from the parent, these are the same numbers, one step further away. In Approach 2, I walked through the whole branch again to find them. If I store them, I can reuse them. Copying them for each parent would still be n² for a chain. But I don't have to copy: moving a list by one place can be done by putting one new value in front of it."

### Approach 4: Take over the counts of the deepest child (recommended)

#### What I say out loud

> "For each node v, I keep a list: how many nodes are d edges below v. The list of v is the list of its deepest child with a 1 in front, for v itself. So v uses the same memory as this child, beginning one place earlier. The other children have shorter lists. I add them one by one, and before I add one, I count the pairs. The cost of adding a child is the length of its list, and each list is added only once."

#### Intuition

Let the **height** of v be the number of edges from v down to its deepest node. The list of v needs height + 1 places. The **deep child** is a child with the largest height. If there are several, any of them will do.

Follow the deep children downwards from a node until you reach a leaf. This is a chain. All nodes of a chain share one block of memory:

```text
Example 2.  Chains:  1-2-3-4-5     6-7     8

array count:     place     0   1   2   3   4 | 5   6 | 7
                 node      1   2   3   4   5 | 6   7 | 8

pos[1] = 0       list of 1:  places 0..4
pos[2] = 1       list of 2:      places 1..4
pos[3] = 2       list of 3:          places 2..4      height 2
pos[6] = 5       list of 6:  places 5..6              height 1
```

Notice that the place `pos[v] + d` means "d edges below v". For node 3, place 4 means distance 2. For node 2, the same place means distance 3. Nothing has to be moved.

Each node is in exactly one chain. So the blocks together have n places.

Now look at node 3, at the moment when the list of child 6 is added:

```text
k = 3               distance from 3:     0   1   2
list of 3 so far  (3, 4, 5)              1   1   1      places 2, 3, 4
list of 6         (6 | 7, 8)                 1   2      places 5, 6

pairs:   distance 1 of child 6 with distance 2 of 3:    1 * 1 = 1
         distance 2 of child 6 with distance 1 of 3:    2 * 1 = 2

list of 3 after adding                   1   2   3
```

Notice that the numbers are multiplied: two nodes at distance 2 and one partner at distance 1 make two paths. Three paths at node 3, in agreement with Approach 2.

#### Algorithm

1. List the nodes from node 1 downwards. Read the list backwards to compute `height` and `deep`.
2. Read it forwards to compute `pos`. A deep child gets `pos[parent] + 1`. Every other child begins a new block with `height + 1` places.
3. Read it backwards again. For each node v:
   - Set `count[pos[v]] = 1`. The list of the deep child is already behind this place.
   - Paths that begin at v and go down into the deep child: add `count[pos[v] + k]`, if the list is that long.
   - For each other child c: first add the products for all distances d in the list of c. Then add the list of c to the list of v, one place further.
4. Print the sum.

#### Why it is correct

**Invariant:** when v is finished, `count[pos[v] + d]` is the number of nodes that are d edges below v, for each d from 0 to `height[v]`.

- When v has its turn, all its children are finished, since they stand behind v in the list of nodes.
- The deep child's list begins one place after `pos[v]`. A node that is d edges below the child is d + 1 edges below v. So these values are already right. The new 1 is for v itself.
- For another child c, the value for distance d from v is the value for distance d − 1 from c. The second inner loop adds it.
- v may overwrite the list of its deep child, because nobody needs it any more. The only one who asks for the list of a child is its parent.

**Each path is counted once**, at its highest node v. Its two pieces end in v itself or in branches of v. Take the branch that was added later. If it is a child c with its own block, the path is part of the product for this child: the piece in c has d edges, and the other end is among the nodes counted so far, at distance k − d. If the later one is the deep child, the other end is v itself, and the path is part of `count[pos[v] + k]`.

**The 30-second version to say to the interviewer:**

> "Every path has one highest node, and I count it there. Each node has a list with the number of nodes at each depth below it. The deepest child's list is taken over in place: one new number in front, no copying. Each other child's list is first paired with the current list, for a total length of k, and then added to it. A list is added at most once, and all lists together have n places. So the whole thing is linear."

#### Dry run

Example 2, k = 3. The program computes:

| Node | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| `height` | 4 | 3 | 2 | 1 | 0 | 1 | 0 | 0 |
| `deep` | 2 | 3 | 4 | 5 | – | 7 | – | – |
| `pos` | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 |

The list of nodes is `1 2 3 6 4 8 7 5`. Backwards:

| v | What happens | Answer | `count[0..7]` after |
|---|---|---|---|
| 5 | write 1 | 0 | 0 0 0 0 1 0 0 0 |
| 7 | write 1 | 0 | 0 0 0 0 1 0 1 0 |
| 8 | write 1 | 0 | 0 0 0 0 1 0 1 1 |
| 4 | write 1 in front of the list of 5 | 0 | 0 0 0 1 1 0 1 1 |
| 6 | write 1 in front of the list of 7 | 0 | 0 0 0 1 1 1 1 1 |
| 6 | child 8: d = 1 needs distance 2, but the height is 1. Add the list | 0 | 0 0 0 1 1 1 2 1 |
| 3 | write 1 in front of the list of 4; height 2 < 3 | 0 | 0 0 1 1 1 1 2 1 |
| 3 | child 6: d = 1 gives 1 · 1, d = 2 gives 2 · 1. Add the list | 3 | 0 0 1 2 3 1 2 1 |
| 2 | write 1; `count[1 + 3]` = 3 paths go down from 2 | 6 | 0 1 1 2 3 1 2 1 |
| 1 | write 1; `count[0 + 3]` = 2 paths go down from 1 | 8 | 1 1 1 2 3 1 2 1 |

The program prints `8`.

#### Java code

```java title="Approach 4: take over the counts of the deepest child (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the links of each node
    static int[] parent;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        readEdges(in, n);
        int[] order = levelOrder(n);

        int[] height = new int[n + 1];                      // edges from v down to its deepest node
        int[] deep = new int[n + 1];                        // the child with the largest height, 0 = none
        for (int i = n - 1; i > 0; i--) {
            int v = order[i], p = parent[v];
            if (deep[p] == 0 || height[v] + 1 > height[p]) {
                deep[p] = v;
                height[p] = height[v] + 1;
            }
        }

        int[] pos = new int[n + 1];                         // where the cells of v begin; pos[1] = 0
        int free = height[1] + 1;
        for (int i = 1; i < n; i++) {
            int v = order[i];
            if (v == deep[parent[v]]) {
                pos[v] = pos[parent[v]] + 1;                // shares the cells of its parent
            } else {
                pos[v] = free;                              // gets height + 1 new cells
                free += height[v] + 1;
            }
        }

        int[] count = new int[n];                           // count[pos[v] + d] = nodes d edges below v
        long answer = 0;
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int v = order[i], at = pos[v];
            count[at] = 1;                                  // v itself; the deep child is already behind it
            if (k <= height[v]) answer += count[at + k];    // paths from v down into the deep child
            for (int e = head[v]; e != 0; e = next[e]) {
                int c = to[e];
                if (c == parent[v] || c == deep[v]) continue;
                int cells = height[c] + 1;
                for (int d = 1; d <= cells; d++) {          // d = distance from v
                    int rest = k - d;
                    if (rest < 0 || rest > height[v]) continue;
                    answer += (long) count[pos[c] + d - 1] * count[at + rest];
                }
                for (int d = 1; d <= cells; d++) count[at + d] += count[pos[c] + d - 1];
            }
        }
        System.out.println(answer);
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

**O(n).** The list of nodes, `height` and `pos` need one pass each. In the last pass, the inner loops run over the list of a child only if this child is not the deep one. Then the child begins its own block, and the cost is the length of this block. Each block is added once, and all blocks together have n places. So the inner loops do at most n steps each, for the whole tree.

I counted the added places for n = 200,000: 0 for a chain with node 1 at its end, 199,982 for a complete binary tree, 199,998 for a star. With reading the input, the program does a few million simple steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n)**: eleven `int` values per node (four of them for `next` and `to`), about 8.8 MB. No recursion.

## 5. Comparison table

n = number of nodes, k = wanted length, h = number of levels below node 1 (up to n − 1 for a chain). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every node | O(n · nodes within k steps) | O(n²) | O(n) |
| 2. Count at the highest node | O(n · min(h, k)) | O(n²) for a chain | O(n) |
| 3. Always take the middle node | O(n log n) | O(n log n) | O(n) |
| 4. Take over the deepest child's counts | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every node | The definition as a program; hard to get wrong | Up to 4 · 10^10 steps | As a reference for tests, or if k is very small and no node has many neighbours |
| 2. Count at the highest node | Counts many paths at once; short | A deep tree is as bad as before | If you know that the tree is flat |
| 3. Always take the middle node | Works for many questions about paths, also with lengths on the edges | More code, 18 passes over the nodes | If the edges have weights, or if the interviewer asks for centroids |
| 4. Take over the deepest child's counts | Linear; one array for all counts | Needs lengths counted in edges; the shared places need an explanation | The answer for this problem |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Begin with "every path has one highest node" and `seen`, since both fast solutions grow out of it.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all edges: moving one leaf to another node can change the answer. So Ω(n) is a lower bound.

**When another one is better in practice:** Approach 3 is a tool for a whole family of tasks. The new list of a parent is the old one moved by one place only because every edge has the length 1. With weights, this trick is gone, and centroids still work. If you know centroid decomposition well and the shared array makes you nervous, give Approach 3. It is fast enough for the limits.

**Where to stop:** after Approach 4. If you reach Approach 3 with 10 minutes left, stop there, and explain Approach 4 in words.

## 7. Interview script: code it and test it

### What I say while coding

> "First I make a list of the nodes, parents before children. I read it backwards when children must be ready, and forwards when the parent must be ready. That replaces the recursion."

> "`deep[p] == 0` is needed for the first child: a leaf child has height 0, so p gets height 1."

> "`pos` is where the list of a node begins. A deep child begins one place after its parent. Any other child opens a new block with height + 1 places. In the end all n places are used."

> "The answer is a `long`, and I cast one factor of the product as well. Otherwise Java multiplies two `int` values and overflows before the addition."

> "For each child I use two loops: ask, then add. In one loop, two nodes of the same child could find each other."

> "k − d can be negative, or larger than the height of v. In both cases there's no partner, so I skip it. Without the check, I'd read places that belong to other nodes."

### Testing out loud

**A normal case, Example 1:** the list is `1 2 3 5 4`. The chain 1–2–3–4 has the places 0 to 3, and node 5 has place 4. The nodes 4 and 5 write 1. Node 3 has height 1, less than k = 2. Child 5: d = 1 needs distance 1, and there is one node, the 4. That's 1 path, and the list of 3 becomes 1, 2. Node 2 reads its place for distance 2: 2 paths, sum 3. Node 1 reads its place for distance 2: 1 path, sum 4. It prints `4`. Correct.

**One node, k = 1:** the height is 0, and 1 ≤ 0 is false. There are no links. It prints `0`. Correct.

**Two nodes, k = 2:** node 1 has height 1, and 2 ≤ 1 is false. It prints `0`. Correct.

**k = 1, the tree of Example 1:** node 3 reads one path to 4. For child 5, d = 1 needs distance 0, and that is node 3 itself: one more. Nodes 2 and 1 read 1 each. It prints `4`, which is n − 1. Correct.

**k = n = 5, the same tree:** the largest height is 3, so no node reads a value. For child 5, d = 1 needs distance 4, and node 3 has height 1. It prints `0`. Correct.

**A chain of 6, k = 5:** all nodes share one block. Only node 1 has a height of 5. It reads 1. It prints `1`. Correct.

**A star with 6 nodes and the centre 6, k = 2:** node 1 is the root, and 6 is its only child. The deep child of 6 is 2. The children 5, 4 and 3 are added one after the other and find 1, 2 and 3 partners at distance 1. The sum is 6. Then node 1 reads four nodes at distance 2. It prints `10`. Correct.

**A star with 200,000 nodes, k = 2:** it prints `19999700001`. Correct, that is 199,999 · 199,998 / 2.

**Official tests:** all four approaches pass the one CSES test that is stored with this site. My own tests compare small random trees with all pairs of nodes. For large trees they use shapes for which I know a formula.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Path = pair of nodes at distance k, `long` |
| First idea | 3 min | Search from each node, O(n²), divide by 2 |
| Count at one node | 7 min | Highest node, `seen[k - d]`, ask before add |
| Better than n² | 9 min | The chain as the bad case, middle node or shared lists |
| Code | 11 min | Order, height, places, the counting loop |
| Test | 4 min | Example 1, k = 1, k = n, one node |
| Challenges and follow-ups | 5 min | Why linear, weights |
| Reserve | 2 min | |

**Where the time should go:** into the count at one node. Both fast solutions use it, and most wrong answers come from it.

**If you get stuck:**

1. Write down the distances from one node for each of its branches. Count the pairs by hand. Then look for the numbers that you really used.
2. If the count at one node works but a chain is slow, ask: "What do I compute again for the next node?"
3. If you can't get the shared places right, give each node its own array and copy the longest one. It is correct, and you can explain what is slow about it.
4. If the choice is between two ideas, write the one that you can test. Approach 2 with a middle node is Approach 3.

## 9. Interviewer challenges

### About the running time

#### Adding lists looks like nested loops over the depth. Why is the sum only n?

**What they are testing:** whether you can add up the work over the whole tree, instead of multiplying the worst cases.

**How to reason:** ask who pays for one step of the inner loop. Which list is read there, and how often in the whole run?

**What I say:** "The inner loops run over the list of a child that isn't the deep child of its parent. This child begins its own block of places, and the loop has as many steps as the block is long. A block belongs to one child, and a child has one parent, so it's added once. The blocks don't overlap and have n places together. So that's at most n steps for the products and n for the additions."

**Nuance:** this works because the deep child is the one with the longest list. In a chain where each node also has one leaf, taking over the leaf's list would mean copying the long list at every node, which is n² again. The page [[cses-distinct-colors|Distinct Colors]] uses a similar rule for sets, "add the smaller set to the larger one". There, an element can be moved log₂ n times. Here, each list is read once, because afterwards the counts melt into the list of the parent.

#### Why does the middle node give log n levels, and not the node with the most neighbours?

**What they are testing:** whether you know which property of the centroid the proof needs.

**How to reason:** the number of levels depends on how fast the largest part shrinks. What does the number of neighbours say about that?

**What I say:** "I need parts of at most half the size. Then the size after j steps is at most n / 2^j, and for 200,000 nodes that's over after 18 levels. The number of neighbours says nothing about sizes. A long chain with a small star at its end has its largest number of neighbours at the end, and removing that node leaves almost the whole chain."

**Nuance:** "at most half" is what I can always reach. If the largest part had at most 90 percent, the depth would still be logarithmic, with a larger factor. So a part that is roughly in the middle would do as well.

### About correctness

#### What happens if you put the two loops for a child into one?

**What they are testing:** whether you understand why asking and adding are separate.

**How to reason:** follow one child with a list of at least two places. After the first step, which nodes are in the list of v?

**What I say:** "Then nodes of the same child can find each other. In Example 2, at node 3, child 6 comes with 1 node at distance 1 and 2 nodes at distance 2. If I add the first one before I ask for the second, the nodes 7 and 8 see node 6 as a partner at distance 1. The program would count 6–7 and 6–8 as paths with three edges. I tried it: it prints 10 instead of 8."

**Nuance:** Example 1 still gives 4 with this mistake, because every added list there has only one place. A test needs a side branch with at least two levels.

#### Where exactly can an overflow happen?

**What they are testing:** whether "I use long" was thought through.

**How to reason:** estimate the largest answer, and then each intermediate value. Which operation is done with which type?

**What I say:** "The answer can be 19,999,700,001, for a star with k = 2. Each count is at most 200,000, so the array can be `int`. But a product of two counts can be large: if node 1 has two children with 99,998 leaves each, k = 4 gives one product of 99,998 squared. In Java, `int * int` is computed as `int`, even if I add it to a `long`. So I cast one factor."

**Nuance:** I ran both mistakes. With `int answer`, the star prints -1475136479. Without the cast, the star is still right, because each leaf adds a product with the factor 1. The tree with two times 99,998 leaves prints 1409665412 instead of 9999600004.

## 10. Follow-up questions the interviewer might ask

**"Count the paths with at least k₁ and at most k₂ edges."**
That is [[cses-fixed-length-paths-ii|Fixed-Length Paths II]]. Now a node needs a range of partners. Both fast ways can be extended with running sums, still in O(n log n) or O(n) time.

**"The edges have lengths. Count the paths with total length exactly K."**
Use Approach 3. The distances can be large, so `seen` becomes a hash map from distance to count. Instead of cleaning an array, take a new map for each centroid. O(n log n) expected time, assuming that the hash codes spread well, and O(n) space.

**"Count only the paths with k edges that go through a given node x."**
Call `pathsThrough(x, k)` once, with nothing removed. It walks through each branch of x once. O(n) time and space.

**"Give me the answers for all k from 1 to n."**
Calling Approach 4 for each k costs O(n²), which is fine up to about n = 10,000. For more, use centroids. At each one, the numbers of nodes per distance are the coefficients of a polynomial, and the pairs come from multiplying polynomials with a fast Fourier transform. For each centroid, square the list of all its nodes, subtract the square of each branch, and halve. O(n log² n) time.

**"For k = 2, is there a shorter way?"**
Yes. A path with two edges has a middle node, and its ends are two neighbours of this node. So the answer is the sum of g · (g − 1) / 2 over all nodes, where g is the number of neighbours. O(n) time, and the tree doesn't even have to be stored.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only paths that go down from a node.** With the line `answer += count[at + k]` alone, the paths with a bend are missing. In Example 2, these are the three paths with node 3 on top.
- **Pairing a branch with itself.** Two nodes at distance d and k − d in the same branch have a shorter way that does not go through the fixed node.
- **Believing that Approach 2 is fast enough because the example trees are flat.** It depends on the shape. One chain is enough to make it quadratic.
- **Taking a new centroid without removing the old one.** Then paths through the old one are counted again.

### Implementation mistakes

> [!MISTAKE] Adding a branch before asking
> If the two loops in `pathsThrough` change places, the nodes of a branch find each other and themselves. Approach 3 then prints `8` for Example 1 instead of 4, and `16` for Example 2 instead of 8 (verified).

- **Forgetting to clean `seen`.** The next centroid sees old nodes. Example 2 gives `24` (verified). Cleaning one place too few also gives `24` there, but Example 1 stays right, so it can go unnoticed.
- **Forgetting `removed` in `walk`.** The walk leaves its part. Example 1 gives `5`, and Example 2 gives `12` (verified).
- **Leaving out the check `rest > height[v]`.** The program then reads places of another chain. Example 2 gives `9` instead of 8, and Example 1 with k = 5 stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Leaving out the check `rest < 0`.** Both examples still work. The tree 1–2–3 with a second arm 1–4–5 and k = 1 stops with an `ArrayIndexOutOfBoundsException` for index −1 (verified).
- **Cleaning the whole array `seen` at every centroid.** With k near n, that is n · k steps. Clean only up to the deepest distance that was used.

## 12. Pattern recognition

**The pattern:** give each path one responsible node, and count it there by combining branches. To make it fast, either choose the responsible nodes so that the parts halve, or keep the branch information and merge the smaller piece into the larger one.

**Signals in the problem statement:**

- "Count the paths in a tree" with a condition on the length.
- Up to about 10^5 nodes, so there are too many pairs to look at each.
- The condition can be checked from two halves: a distance on one side and a distance on the other side.
- No root is given, or the root has no meaning.

**Related problems in this list:**

- [[cses-fixed-length-paths-ii|Fixed-Length Paths II]]: the same tree, with a range of lengths.
- [[cses-finding-a-centroid|Finding a Centroid]]: one step of Approach 3.
- [[cses-distinct-colors|Distinct Colors]]: merges sets of children, the smaller one into the larger one.
- [[cses-tree-diameter|Tree Diameter]]: also combines the branches at the highest node, but needs only the two largest depths.
- [[nc-two-sum|Two Sum]]: "how many earlier values complete this one?" without a tree.

**Takeaway:** a path is two distances that meet at one node. Decide which node that is, and make sure that you don't measure the same branch too often.

## 13. 60-second revision card

**Key insight:** the counts per depth of a node are the counts of its deepest child, with a 1 in front. Only the shorter lists of the other children have to be added.

**Invariant:** when v is finished, `count[pos[v] + d]` is the number of nodes d edges below v, and all paths whose highest node is v or lies below v are counted.

**Complexity:** O(n) time, O(n) space, no recursion. With centroids: O(n log n) time.

**Code skeleton:**

```java title="Fixed-Length Paths I with shared lists"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
        int[] order = new int[n], parent = new int[n + 1];
        order[0] = 1;
        for (int i = 0, size = 1; i < n; i++) {
            for (int e = head[order[i]]; e != 0; e = next[e]) {
                if (to[e] == parent[order[i]]) continue;
                parent[to[e]] = order[i];
                order[size++] = to[e];
            }
        }
        int[] height = new int[n + 1], deep = new int[n + 1], pos = new int[n + 1], count = new int[n];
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
            int v = order[i], at = pos[v];
            count[at] = 1;
            if (k <= height[v]) answer += count[at + k];
            for (int e = head[v]; e != 0; e = next[e]) {
                int c = to[e];
                if (c == parent[v] || c == deep[v]) continue;
                for (int d = 1; d <= height[c] + 1; d++) {
                    int rest = k - d;
                    if (rest >= 0 && rest <= height[v]) answer += (long) count[pos[c] + d - 1] * count[at + rest];
                }
                for (int d = 1; d <= height[c] + 1; d++) count[at + d] += count[pos[c] + d - 1];
            }
        }
        System.out.println(answer);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- For each branch: ask for all nodes first, then add them.
- Check that k − d lies between 0 and the height of v.
- `long` for the answer, and a cast in the product.
- No recursion: the tree can be a chain of 200,000 nodes.

**What to say in one breath:** "Every path has one highest node. There, I pair the depths of its branches so that they add up to k. A node takes over the list of depths of its deepest child in place, and adds the shorter lists of the others. Each list is added once, and all lists together have n places, so it's linear."
