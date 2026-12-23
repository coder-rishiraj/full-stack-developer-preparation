---
problemId: cses-counting-paths
title: Counting Paths
source: cses
sourceUrl: https://cses.fi/problemset/task/1136
difficulty: medium
patterns: [trees, lca, binary-lifting, difference-on-tree]
relatedLessons: [a6-lca, a2-difference-arrays, a6-nary-trees, a8-bfs, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given a **tree**: n nodes and n − 1 edges, with exactly one way between any two nodes. You also get m pairs of nodes. Each pair a, b stands for the path from a to b. For every node, count how many of the m paths contain it. The two ends belong to the path. Print the n counts in the order of the nodes.

**Example 1** (the CSES example)

- Input: `5 3`, then the edges `1 2`, `1 3`, `3 4`, `3 5`, then the paths `1 3`, `2 5`, `1 4`
- Output: `3 1 3 1 1`
- Why: the three paths are 1–3, then 2–1–3–5, then 1–3–4. The nodes 1 and 3 are on all three. Each other node is on one.

**Example 2** (an extra example)

- Input: `7 4`, then the edges `1 2`, `1 3`, `2 4`, `2 5`, `5 6`, `5 7`, then the paths `4 6`, `6 3`, `2 7`, `5 5`
- Output: `1 3 1 1 4 2 1`
- Why: the paths are 4–2–5–6, then 6–5–2–1–3, then 2–5–7, and node 5 alone. Node 5 is on all four.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- The edges form a tree, and 1 ≤ a, b ≤ n for each edge and each path.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program does a fixed small number of additions for each path, no matter how long the path is.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw the tree of Example 2 and trace the four paths with a pencil. Count for each node.
3. Say a first solution. Estimate its steps for a line of 200,000 nodes and 200,000 paths from end to end.
4. Look at one long path. You touch every node on it to add 1. Which few places would be enough to describe the same path?
5. Write a program and test it with a path that has only one node.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Hang the tree up at node 1. Then every path goes up from one end, reaches a highest node, and goes down to the other end. So a path is two straight pieces. How would you describe one straight piece without listing its nodes?

> [!HINT] Hint 2: the kind of tool you need
> Leave a mark at an end of the path and let it travel upwards later, together with the marks of all other paths. You need marks that cancel it at the right height. And you need a fast way to find the highest node of a path, its lowest common ancestor.

> [!HINT] Hint 3: almost the whole plan
> For each path, add 1 at a and 1 at b. Subtract 1 at their lowest common ancestor and 1 at the parent of that ancestor. When all paths are read, go through the nodes with children before parents and add the number of each node to its parent. Then each node holds its answer. Find the common ancestor with a table of jumps of 1, 2, 4, 8, … steps.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 1 3 1 1 4 2 1
- [ ] A path from a node to itself counts once for this node
- [ ] n = 1 with three paths `1 1` gives 3
- [ ] 200,000 paths over a whole line of 200,000 nodes finish within a second
- [ ] I can say why there are two subtractions at two different nodes

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each path is given by its two ends, and I count for each node the paths that go through it. Do the ends count as part of the path?

**Interviewer:** Check with the example.

**Me:** The path 1–3 has no nodes between its ends. If the ends didn't count, it would add nothing. Node 2 is only ever an end, and its answer is 1. So the ends count.

**Interviewer:** Yes.

**Me:** Can a and b be the same node?

**Interviewer:** The limits don't exclude it.

**Me:** Then the path is one node, and this node gets 1, not 2. I'll keep that case in my tests. Now let me hang up Example 2 at node 1 and draw the path from 6 to 3.

```mermaid title="Example 2: the path from 6 to 3 (thick edges)"
flowchart TD
    N1["1 (highest node)"] === N2["2"]
    N1 === N3["3 (end)"]
    N2 --- N4["4"]
    N2 === N5["5"]
    N5 === N6["6 (end)"]
    N5 --- N7["7"]
```

**Me:** It climbs from 6 over 5 and 2 to node 1, and then goes down to 3. A path never goes down and up again, because that would use an edge twice. So every path has one highest node, and two sides that hang from it. One side can be empty: the path from 2 to 7 starts at its highest node.

**Interviewer:** How long can the paths be?

**Me:** In a line, up to n nodes. With 200,000 such paths, that's 4 · 10^10 visits. So I can't touch every node of every path. I need to describe a path by a few places.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 2 · 10^5 | Work of n steps per path is too much. About log n steps per path is fine. |
| 1 ≤ a, b ≤ n | a = b is possible: a path with one node. |
| The input is a tree | There is one path between two nodes, and one highest node on it. |
| Time limit 1 s | Fast input for up to 800,000 numbers, and one output for all results. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The two ends belong to the path | I count nodes, not edges. This decides where the marks go. |
| a = b is allowed | The rule for the marks must give 1 for this node, and 0 for all others. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may choose any node as the root | The statement has no root. The answer does not depend on it, so I take node 1. |
| All paths are known before I print | The counts are asked for once, at the end. So I can collect first and add up later. |
| A node with a small number can be below a node with a large one | The statement says nothing about the numbering. So the numbers are not an order. |

A count is at most m = 200,000, so `int` is enough.

### Edge cases I will keep in mind

- One node, with the path `1 1` three times: 3.
- A path that is a single leaf: the line 1–2–3 with `3 3` twice gives 0 0 2.
- A path that ends at the root: the line of 4 nodes with `4 1` gives 1 1 1 1.
- A parent with a larger number than its child: the edges `1 3` and `3 2` with the path `2 3` give 0 1 1.
- The same path several times: `1 2`, `2 1`, `1 2` on two nodes give 3 3.
- A star whose path runs over the root: 5 nodes with the path `2 5` give 1 1 0 0 1.
- The largest case: 200,000 paths, each over a whole line of 200,000 nodes. Every answer is 200,000.

## 4. Think out loud: from first idea to best solution

> "The direct way is to find each path and add 1 on every node. Finding it with a search visits the whole tree. With a root, I can climb from both ends instead, so I touch only the path. But a path can be the whole tree. So I stop touching all its nodes. I put a few marks at the ends of the straight pieces, and one pass over the tree turns the marks into counts. Then the only expensive part left is the highest node, and jumps of powers of two find it."

All programs store the tree in three arrays. Each edge a–b becomes two links, a → b and b → a, with the numbers 1, 2, 3, … `to[link]` is the node where the link leads. `head[v]` is the newest link of node v, and `next[link]` is the link of the same node before it, or 0 at the end. [[cses-tree-diameter|Tree Diameter]] shows these arrays with all values for a small tree.

### Approach 1: Search for every path (too slow)

#### What I say out loud

> "For each pair I run a breadth-first search from a until I meet b. For each node I remember from where I came. Then I walk back from b to a and add 1 on every node."

#### Intuition

A **breadth-first search** (BFS) uses a queue and moves away from the start step by step (see [[a8-bfs|BFS]]). In a tree there is only one way to each node. So the remembered steps back from b are exactly the path.

```text
search from 6 for 3:    6 -> 5 -> 7, 2 -> 4, 1 -> 3 found
remembered:             from[5]=6  from[2]=5  from[1]=2  from[3]=1
walk back:              3 -> 1 -> 2 -> 5 -> 6            +1 on each
```

Notice the nodes 7 and 4. The search visits them, although they are not on the path.

#### Algorithm

1. For each path a, b: start a BFS at a. For each new node store `from[node]`.
2. Stop when b is at the front of the queue.
3. Follow `from` from b until it is 0, and add 1 to `count` of each node. `from[a]` is 0, so a is the last one.
4. Print `count[1]` to `count[n]`.

#### Why it is correct

The BFS reaches every node of a tree, so it finds b. The steps back lead from b to a without repeating a node, and there is only one such path. Each of its nodes gets one mark, both ends included. For a = b, the search stops at once and the walk has one node.

#### Dry run

Example 2.

| Path | Nodes taken from the queue before b | Walk back from b | `count[1..7]` after |
|---|---|---|---|
| 4 6 | 4, 2, 5, 1, 7 | 6, 5, 2, 4 | `0 1 0 1 1 1 0` |
| 6 3 | 6, 5, 7, 2, 4, 1 | 3, 1, 2, 5, 6 | `1 2 1 1 2 2 0` |
| 2 7 | 2, 5, 4, 1 | 7, 5, 2 | `1 3 1 1 3 2 1` |
| 5 5 | none | 5 | `1 3 1 1 4 2 1` |

It prints `1 3 1 1 4 2 1`.

#### Java code

```java title="Approach 1: search for every path (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] count;                                     // count[v] = paths that contain v

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), m = readInt();
        readTree(n);
        count = new int[n + 1];
        for (int i = 0; i < m; i++) searchPath(readInt(), readInt(), n);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(count[v]).append(' ');
        System.out.println(out);
    }

    /** Searches from a until b is found, then follows the way back and counts its nodes. */
    static void searchPath(int a, int b, int n) {
        int[] queue = new int[n];
        int[] from = new int[n + 1];                        // from[v] = the node before v, seen from a
        int size = 0;
        queue[size++] = a;
        for (int i = 0; queue[i] != b; i++) {
            int node = queue[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int other = to[link];
                if (other == from[node]) continue;          // the way back
                from[other] = node;
                queue[size++] = other;
            }
        }
        for (int v = b; v != 0; v = from[v]) count[v]++;    // from[a] is 0
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = readInt(), b = readInt();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }

    static int readInt() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · n)** in the worst case, where n is the number of nodes and m the number of paths. One search can visit all n nodes. Even making the two arrays costs n steps for each path. For the largest input these are at least 4 · 10^10 steps, some minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)**: about 5n places for the links, and 2n for the search.

#### The bridge to the next approach

> "In the row for the path from 2 to 7, the search also visits 4 and 1. It looks around because it doesn't know in which direction b is. If the tree hangs from a root, there is a direction: up. Every node has one parent, so climbing needs no search. If both ends climb, they must meet, at the latest in the root."

### Approach 2: Climb from both ends (too slow for a deep tree)

#### What I say out loud

> "I hang the tree up at node 1 and store the parent and the depth of each node. For a path, I always move the deeper of the two ends one step up, and add 1 on the node that I leave. When both ends are on the same node, that is the highest node of the path. I count it once and stop."

#### Intuition

The **depth** of a node is its number of steps from the root. The **ancestors** of a node are the node itself and all nodes above it on the way to the root. The place where the two climbs meet is the **lowest common ancestor** (LCA): the deepest node that is an ancestor of both a and b. [[cses-company-queries-ii|Company Queries II]] is only about finding it.

Why always the deeper one? If b is deeper than a, then b can't be the meeting node or above it. So b can move without passing the meeting node. If both moved at the same time, one of them could run past it.

#### Algorithm

1. BFS from node 1: `parent` and `depth`.
2. While a ≠ b: if `depth[a] >= depth[b]`, add 1 to `count[a]` and move a to its parent. Otherwise do the same with b.
3. Add 1 to `count[a]`: the meeting node.

#### Why it is correct

**Invariant:** the LCA of the two current nodes is the LCA of the original ends, and all nodes left so far are on the path, below the LCA. The node that moves is at least as deep as the other one, and they are different. So it is not an ancestor of the other, and not the LCA. Moving it keeps the LCA.

The total depth shrinks with each step, so the loop ends. The nodes left on both sides plus the meeting node are the whole path, each one counted once.

#### Dry run

Example 2, the path 6 3. The counts already contain the first path.

| a (depth) | b (depth) | Decision | Count added at |
|---|---|---|---|
| 6 (3) | 3 (1) | a is deeper, a moves to 5 | 6 |
| 5 (2) | 3 (1) | a is deeper, a moves to 2 | 5 |
| 2 (1) | 3 (1) | same depth, a moves to 1 | 2 |
| 1 (0) | 3 (1) | b is deeper, b moves to 1 | 3 |
| 1 | 1 | they meet, stop | 1 |

After it, `count[1..7]` is `1 2 1 1 2 2 0`, as in Approach 1. All four paths together print `1 3 1 1 4 2 1`.

#### Java code

```java title="Approach 2: climb from both ends (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), m = readInt();
        readTree(n);
        parent = new int[n + 1];
        depth = new int[n + 1];
        parentsFirst(n);

        int[] count = new int[n + 1];                       // count[v] = paths that contain v
        for (int i = 0; i < m; i++) climb(readInt(), readInt(), count);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(count[v]).append(' ');
        System.out.println(out);
    }

    /** Counts every node on the path: the deeper end moves up until both ends meet. */
    static void climb(int a, int b, int[] count) {
        while (a != b) {
            if (depth[a] >= depth[b]) {
                count[a]++;
                a = parent[a];
            } else {
                count[b]++;
                b = parent[b];
            }
        }
        count[a]++;                                         // the meeting node, once
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent and depth. */
    static int[] parentsFirst(int n) {
        int[] order = new int[n];
        int count = 0;
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            int node = order[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int child = to[link];
                if (child == parent[node]) continue;        // the way back up
                parent[child] = node;
                depth[child] = depth[node] + 1;
                order[count++] = child;
            }
        }
        return order;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = readInt(), b = readInt();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }

    static int readInt() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · h)**, where h is the depth of the tree. A climb takes at most 2h steps. For a tree with small depth this is fast. But a line has h = n − 1, and then the 200,000 longest paths need about 4 · 10^10 steps.

#### Space complexity

**O(n)**: the links, the queue, `parent`, `depth` and `count`. There is no recursion.

#### The bridge to the next approach

> "Now I touch only nodes of the path, so no visit is wasted. Still it's too much, because the paths themselves are too long. Many paths climb over the same nodes. If ten paths come through node 5 from below, I'd like to carry '10' to the parent once, instead of 1 ten times. So a path should only leave a mark at its end, and the marks climb together at the end of the program."

### Approach 3: Four marks for each path (recommended)

#### What I say out loud

> "Each path leaves +1 at a and +1 at b. At the end, I move all marks up through the tree once, so a node gets the total of the marks in its subtree. On the two sides of the path that's right: 1. At the highest node, both marks arrive, so that's 2, and I subtract 1 there. Above it, one mark would still go on, so I subtract 1 at the parent as well. I find the highest node with binary lifting, in about log n steps."

#### Intuition

First the same idea on an array. To add 1 on the places 2 to 5, it is enough to write +1 at place 2 and −1 at place 6. Running totals from left to right turn these two marks into a row of ones. This is a **[[a2-difference-arrays|difference array]]**: store where something starts and ends, and add up once.

On a tree, "running totals from left to right" becomes "totals from the leaves up to the root". A mark at a node is counted at this node and at all its ancestors. Here is the path from 6 to 3, and in the second picture the path from 4 to 6:

```text
path 6-3, highest node 1              path 4-6, highest node 2

  (outside: -1)  arrives 0              1: -1   total 0
       |                                |
      1: -1   total 1                   2: -1   total 1
     /   \                             /   \
    2     3: +1  total 1       4: +1  1     5   total 1
    |                                       |
    5                                       6: +1  total 1
    |
    6: +1
  (2, 5 and 6 have total 1)
```

Notice the two subtractions in the right picture. Node 2 receives 1 from the left and 1 from the right. Its own −1 makes the total 1, because the path contains node 2 only once. This 1 goes up to node 1, which is not on the path. The −1 at node 1 cancels it.

If the highest node is the root, there is no parent. Then `parent[1]` is 0, and the mark goes to `mark[0]`, a place that nobody reads.

**The highest node in few steps.** A line can be deep, so I may not climb step by step. **Binary lifting** stores for each node where it gets with 1, 2, 4, 8, … steps up: `up[k][v]` is the node 2^k steps above v, or 0 if this is outside the tree. Two jumps of 2^(k−1) steps make one of 2^k. Every distance is a sum of different powers of two, so at most log₂ n jumps cover it. [[cses-company-queries-i|Company Queries I]] teaches this table from the beginning.

To find the LCA, I lift the deeper node to the depth of the other one. If they are now the same node, that is the LCA. Otherwise I try the jumps from large to small, and take a jump only if the two nodes stay **different** after it. At the end both are directly below the LCA.

#### Algorithm

1. BFS from node 1: `order`, `parent`, `depth`. Build `up`.
2. For each path a, b with `meet = lca(a, b)`: `mark[a]++`, `mark[b]++`, `mark[meet]--`, `mark[parent[meet]]--`.
3. Go through `order` from the back, without the root: add `mark[child]` to the mark of its parent.
4. Print `mark[1]` to `mark[n]`.

#### Why it is correct

**After step 3, a node v holds the sum of all marks in its subtree** (v and everything below). In the BFS order, children stand after their parent. So when v gives its number to its parent, all children of v have already given theirs.

**One path adds exactly 1 on its nodes and 0 elsewhere.** Take a path with highest node `meet`, and count how many of the two ends are in the subtree of v:

| Where is v? | Marks in its subtree | Total |
|---|---|---|
| Above neither end | none | 0 |
| Above exactly one end: on one side, below `meet` | +1 | 1 |
| v is `meet` itself | +1, +1, −1 | 1 |
| Above `meet` | +1, +1, −1, −1 | 0 |

(Here "above an end" includes being this end.) A node that is an ancestor of both ends is `meet` or above it, because `meet` is the lowest one. So the four rows cover every node. The path consists of the nodes in rows 2 and 3. That is what we want.

For a = b, `meet` is a too. The marks at a are +1 + 1 − 1 = 1, and the parent gets −1. This is right.

**All paths together:** the total of a sum is the sum of the totals. So the paths don't disturb each other.

**The LCA:** all common ancestors of two nodes lie on one line upwards from the LCA. If a jump leads both to the same node, it went to the LCA or too far, so I don't take it. If the nodes stay different, both are still below the LCA. Let the distance from the two nodes to the level directly below the LCA be r. The jumps from large to small build up the binary digits of r, so the nodes end exactly there. Their parent is the LCA.

**The 30-second version to say to the interviewer:**

> "I put plus one at both ends and later add up each subtree. A node on one side of the path sees one end below it. The highest node sees both, so I subtract one there. Everything above also sees both, so I subtract one more at its parent, and nothing is left above. One pass from the leaves to the root adds up the marks of all paths at once. The highest node is the lowest common ancestor, and binary lifting finds it in log n steps."

#### Dry run

Example 2. First the paths. The columns show the two nodes after lifting, and the jumps that are tried. `up` has three levels, for 1, 2 and 4 steps.

| Path | After lifting to the same depth | Jumps tried, large to small | `meet` | Marks |
|---|---|---|---|---|
| 4 6 | 5 and 4 | 4 steps: 0, 0 no. 2 steps: 1, 1 no. 1 step: 2, 2 no | parent of 5 = 2 | 4 and 6: +1; 2 and 1: −1 |
| 6 3 | 2 and 3 | 4 steps: 0, 0 no. 2 steps: 0, 0 no. 1 step: 1, 1 no | parent of 2 = 1 | 6 and 3: +1; 1 and 0: −1 |
| 2 7 | 2 and 2, the same | none | 2 | 2 and 7: +1; 2 and 1: −1 |
| 5 5 | 5 and 5, the same | none | 5 | 5: +1 twice; 5 and 2: −1 |

The marks after each path:

| After path | `mark[0]` | 1 | 2 | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|---|---|---|
| 4 6 | 0 | −1 | −1 | 0 | 1 | 0 | 1 | 0 |
| 6 3 | −1 | −2 | −1 | 1 | 1 | 0 | 2 | 0 |
| 2 7 | −1 | −3 | −1 | 1 | 1 | 0 | 2 | 1 |
| 5 5 | −1 | −3 | −2 | 1 | 1 | 1 | 2 | 1 |

Then the marks climb. `order` is 1 3 2 5 4 7 6, read from the back:

| Child | Its total | Parent | Mark of the parent after |
|---|---|---|---|
| 6 | 2 | 5 | 1 + 2 = 3 |
| 7 | 1 | 5 | 3 + 1 = 4 |
| 4 | 1 | 2 | −2 + 1 = −1 |
| 5 | 4 | 2 | −1 + 4 = 3 |
| 2 | 3 | 1 | −3 + 3 = 0 |
| 3 | 1 | 1 | 0 + 1 = 1 |

It prints `1 3 1 1 4 2 1`. Negative numbers appear on the way, and none is left at the end.

#### Java code

```java title="Approach 3: four marks for each path, binary lifting (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;
    static int[][] up;                                      // up[k][v] = 2^k steps above v, 0 = outside

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), m = readInt();
        readTree(n);
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = parentsFirst(n);
        buildJumps(n);

        int[] mark = new int[n + 1];                        // mark[0] collects what leaves the root
        for (int i = 0; i < m; i++) {
            int a = readInt(), b = readInt(), meet = lca(a, b);
            mark[a]++;
            mark[b]++;
            mark[meet]--;                                   // both sides arrive here: one too many
            mark[parent[meet]]--;                           // and nothing goes further up
        }
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            mark[parent[order[i]]] += mark[order[i]];
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(mark[v]).append(' ');
        System.out.println(out);
    }

    static void buildJumps(int n) {
        int levels = 1;
        while ((1 << levels) < n) levels++;                 // the largest depth is n - 1
        up = new int[levels][];
        up[0] = parent;
        for (int k = 1; k < levels; k++) {
            up[k] = new int[n + 1];
            for (int v = 1; v <= n; v++) up[k][v] = up[k - 1][up[k - 1][v]];
        }
    }

    /** The lowest common ancestor: the highest node on the path from a to b. */
    static int lca(int a, int b) {
        if (depth[a] < depth[b]) {
            int swap = a;
            a = b;
            b = swap;
        }
        int gap = depth[a] - depth[b];
        for (int k = 0; k < up.length; k++) {               // lift a to the depth of b
            if ((gap >> k & 1) == 1) a = up[k][a];
        }
        if (a == b) return a;
        for (int k = up.length - 1; k >= 0; k--) {          // jump while the two stay different
            if (up[k][a] != up[k][b]) {
                a = up[k][a];
                b = up[k][b];
            }
        }
        return parent[a];
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent and depth. */
    static int[] parentsFirst(int n) {
        int[] order = new int[n];
        int count = 0;
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            int node = order[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int child = to[link];
                if (child == parent[node]) continue;        // the way back up
                parent[child] = node;
                depth[child] = depth[node] + 1;
                order[count++] = child;
            }
        }
        return order;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = readInt(), b = readInt();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }

    static int readInt() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + m) log n)**.

- The table `up` has at most 18 levels for n = 200,000, because 2^18 = 262,144. That is 18 · n entries, 3.6 million, with one step each.
- One LCA tries each level at most twice: up to 36 small steps. For 200,000 paths these are about 7 million steps.
- The four marks cost O(1) for each path, and the climb of the marks is one loop over n − 1 nodes.

Together that is roughly 10^7 steps, for every shape of the tree. The rough guide of 10^8 simple steps per second leaves enough room.

#### Space complexity

**O(n log n)** for the table: 18 arrays with 200,001 `int` values are about 14 MB. Everything else is O(n). There is no recursion.

#### The bridge to the next approach

> "The marks cost four steps for each path. What's left is the search for the highest node, with a table of 3.6 million numbers. Can I find it with only a few numbers per node? The slow case for climbing is a long line. But a long line without choices is easy: if both nodes are on the same line, the higher one is the answer. So I cut the tree into long lines, and jump over a whole line in one step."

### Approach 4: Jump over whole chains (less memory)

#### What I say out loud

> "Each node continues its line into the child with the largest subtree. So the tree falls into chains, and each node knows the top of its chain. For the lowest common ancestor, I look at both chains. If they're different, I leave the chain whose top is deeper, and go to the parent of that top. If they're the same, the higher of the two nodes is the answer. Leaving a chain at least doubles the size of the subtree I'm in, so it happens at most log n times on each side."

#### Intuition

The child with the largest subtree is called the **heavy child**, and the cut into chains is the **heavy path decomposition**. In Example 2, node 1 has the children 2 (5 nodes) and 3 (1 node), so the chain goes on to 2. The result:

```text
chain with top 1:    1 - 2 - 5 - 6
chain with top 3:    3                (hangs below 1)
chain with top 4:    4                (hangs below 2)
chain with top 7:    7                (hangs below 5)

lca(4, 6):   tops 4 and 1.  4 is deeper, so 4 -> parent[4] = 2
             tops 1 and 1.  same chain, 2 is higher than 6  -> 2
```

Notice that a line of 200,000 nodes is one single chain. The worst case for climbing has become the easiest case.

#### Algorithm

1. BFS from node 1: `order`, `parent`, `depth`.
2. From the back of `order`: compute the subtree sizes, and keep the child with the largest size in `heavy`.
3. From the front: `top[child]` is `top[parent]` if the child is the heavy one, otherwise the child itself.
4. `lca(a, b)`: while the tops differ, move the node whose top is deeper to the parent of this top. At the end return the node with the smaller depth.
5. The marks work exactly as in Approach 3.

#### Why it is correct

**The jump never passes the LCA.** Suppose the tops differ and `top[a]` is at least as deep as `top[b]`. If `top[a]` were an ancestor of b, then the way from b up to the root would pass through `top[a]`. The top of b's chain is not deeper than `top[a]`, so b's chain would also contain `top[a]`, and the two chains would be the same. That is a contradiction. So the whole part from a to `top[a]` has no ancestor of b, and I may leave it.

**The end:** if both nodes are on one chain, one is an ancestor of the other. So the higher one is the LCA.

**Few jumps:** I leave a chain at its top t, which is not the heavy child of its parent p. The heavy child is at least as large as t. So the subtree of p has more than twice as many nodes as the one of t. Starting from 1 node, doubling can happen at most log₂ n times.

#### Dry run

Example 2. The sizes of the nodes 2 to 7 are 5, 1, 1, 3, 1, 1. The nodes 6 and 7 are both leaves below 5. Node 6 stands later in `order`, so it is seen first, and 7 is not larger. So 6 is the heavy child.

| Path | Tops | Decision | `meet` |
|---|---|---|---|
| 4 6 | 4 and 1 | 4 is deeper: go to `parent[4]` = 2. Now both tops are 1, and 2 is higher than 6 | 2 |
| 6 3 | 1 and 3 | 3 is deeper: go to `parent[3]` = 1. Both tops are 1, and 1 is higher than 6 | 1 |
| 2 7 | 1 and 7 | 7 is deeper: go to `parent[7]` = 5. Both tops are 1, and 2 is higher than 5 | 2 |
| 5 5 | 1 and 1 | the same chain | 5 |

The meeting nodes are the same as before, so the marks and the output are too: `1 3 1 1 4 2 1`.

#### Java code

```java title="Approach 4: four marks for each path, jumps over chains"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;
    static int[] top;                                       // top[v] = highest node of v's chain

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), m = readInt();
        readTree(n);
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = parentsFirst(n);
        buildChains(n, order);

        int[] mark = new int[n + 1];                        // mark[0] collects what leaves the root
        for (int i = 0; i < m; i++) {
            int a = readInt(), b = readInt(), meet = lca(a, b);
            mark[a]++;
            mark[b]++;
            mark[meet]--;                                   // both sides arrive here: one too many
            mark[parent[meet]]--;                           // and nothing goes further up
        }
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            mark[parent[order[i]]] += mark[order[i]];
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(mark[v]).append(' ');
        System.out.println(out);
    }

    /** Every node continues its chain into the child with the largest subtree. */
    static void buildChains(int n, int[] order) {
        int[] size = new int[n + 1], heavy = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i], above = parent[child];
            size[child]++;                                  // the child itself
            size[above] += size[child];
            if (heavy[above] == 0 || size[child] > size[heavy[above]]) heavy[above] = child;
        }
        top = new int[n + 1];
        top[1] = 1;
        for (int i = 1; i < n; i++) {                       // parents before children
            int child = order[i], above = parent[child];
            top[child] = child == heavy[above] ? top[above] : child;
        }
    }

    /** The lowest common ancestor: leave the chain with the deeper top until both share a chain. */
    static int lca(int a, int b) {
        while (top[a] != top[b]) {
            if (depth[top[a]] >= depth[top[b]]) a = parent[top[a]];
            else b = parent[top[b]];
        }
        return depth[a] <= depth[b] ? a : b;
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent and depth. */
    static int[] parentsFirst(int n) {
        int[] order = new int[n];
        int count = 0;
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            int node = order[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int child = to[link];
                if (child == parent[node]) continue;        // the way back up
                parent[child] = node;
                depth[child] = depth[node] + 1;
                order[count++] = child;
            }
        }
        return order;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = readInt(), b = readInt();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }

    static int readInt() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m log n)**. The chains are built in two loops over the nodes. One LCA leaves at most log₂ n chains on each side. In a line or a star it needs at most two jumps.

#### Space complexity

**O(n)**: `size`, `heavy`, `top`, and the arrays from before. No table with levels.

## 5. Comparison table

n = number of nodes, m = number of paths, h = depth of the tree when it hangs from node 1 (up to n − 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search for every path | O(m · n) | O(m · n) | O(n) |
| 2. Climb from both ends | O(n + m · h) | O(m · n) for a line | O(n) |
| 3. Four marks, binary lifting | O((n + m) log n) | O((n + m) log n) | O(n log n) |
| 4. Four marks, jumps over chains | O(n + m log n) | O(n + m log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search for every path | Needs no root and no new idea | 4 · 10^10 steps for the largest input | As a reference in tests |
| 2. Climb from both ends | Short; touches only the path | A deep tree makes it as slow as Approach 1 | If the depth is known to be small |
| 3. Four marks, binary lifting | A well-known tool; every step is easy to explain | 14 MB for the table | The answer in an interview |
| 4. Four marks, chains | Three small arrays; very fast on lines | The proof about doubling must be explained | If memory is scarce, or if you know the chains well |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The main idea is the four marks. Binary lifting is the standard way to find a lowest common ancestor, and an interviewer will recognise it at once.

**Is it optimal?** Not in the strict sense. Reading the input takes n + m steps, and there are methods that find all common ancestors together in almost linear time. One is Tarjan's offline method with a union-find structure. For these limits, log n is at most 18, so the gain would hardly be visible.

**When another one is better in practice:** Approach 4 needs less memory, and it is the base for harder questions such as [[cses-path-queries-ii|Path Queries II]]. If the tree is known to be flat, for example a company with 10 levels, Approach 2 is the shortest and good enough.

**Where to stop:** after Approach 3 works. Name Approach 4 as a way to save memory, and write it only if the interviewer asks.

## 7. Interview script: code it and test it

### What I say while coding

> "`parentsFirst` is a BFS. It returns the queue as an array. Each parent stands before its children, and I use this order backwards at the end."

> "`up[0]` is the parent array itself. The parent of the root is 0, and `up[k][0]` is 0. So a jump out of the tree stays at 0, without a special case."

> "The number of levels must cover the largest depth, n − 1. So I count up until 2 to the power of levels is at least n."

> "In the second loop of `lca` I compare the targets. If they are equal I don't jump, even if they are both 0."

> "Four marks for each path. `mark[parent[meet]]` can be `mark[0]`. The array has a place for it, and I never print it."

> "The last loop stops before position 0 of `order`, because the root has no parent."

### Testing out loud

**A normal case, Example 2:** the marks at the nodes 1 to 7 are −3, −2, 1, 1, 1, 2, 1. Node 5 gets 1 + 2 + 1 = 4. Node 2 gets −2 + 1 + 4 = 3. Node 1 gets −3 + 3 + 1 = 1. It prints `1 3 1 1 4 2 1`. Correct.

**Example 1:** it prints `3 1 3 1 1`. Correct.

**One node, three times `1 1`:** each path adds +2 − 1 at node 1, and −1 at place 0. The last loop has no rounds. It prints `3`. Correct.

**The line 1–2–3 with `3 3` twice:** node 3 has +2 and node 2 has −2. Node 2 gets −2 + 2 = 0. It prints `0 0 2`. Correct.

**The line of 4 nodes with `4 1`:** node 4 has +1. Node 1 has +1 for the end and −1 for `meet`, so 0. The 1 climbs from 4 to the root. It prints `1 1 1 1`. Correct.

**The edges `1 3` and `3 2` with the path `2 3`:** `meet` is 3. Node 2 has +1, node 3 has 0, node 1 has −1. The order is 1, 3, 2, so 2 gives its 1 to 3 first, and then 3 gives 1 to 1. It prints `0 1 1`. Correct.

**Two nodes with `1 2`, `2 1`, `1 2`:** node 2 has +3 and node 1 has 0. It prints `3 3`. Correct.

**A star with 5 nodes and the path `2 5`:** the root has −1 and receives 1 from node 2 and 1 from node 5. It prints `1 1 0 0 1`. Correct.

**The largest line, 200,000 paths from end to end:** every number in the output is `200000`. Correct.

**Official tests:** all four approaches pass the 5 CSES tests stored with this site. They have 10 nodes, so they say nothing about speed. My own tests compare Approaches 3 and 4 with a reference on trees with 200,000 nodes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The ends count, a = b, all paths known in advance |
| By hand | 4 min | One path with its highest node |
| First ideas | 4 min | Search, then climbing, and why a line is bad |
| The marks | 9 min | Array version, then the tree; two subtractions |
| The highest node | 6 min | Jumps of powers of two |
| Code | 10 min | Reading, BFS, table, LCA, marks |
| Test | 5 min | Example 1, one node, a = b |
| Questions | 4 min | Memory, edges instead of nodes |

**Where the time should go:** into the picture with the marks. The LCA is a known part, and you can write `lca(a, b)` as a call first and fill it in later.

**If you get stuck:**

1. Solve the problem on an array first: "add 1 on the places l to r, many times". Then ask what "left to right" means in a tree.
2. If the counts are too large above the path, look at the highest node and at its parent separately. What arrives there, and what should be there?
3. If you can't remember binary lifting, use the climb of Approach 2 to find the highest node. The marks are already correct with it. Then improve that one method.

## 9. Interviewer challenges

### About the idea

#### Why −1 at the meeting node and −1 at its parent? Why not −2 at the meeting node?

**What they are testing:** whether you know what is counted, nodes or edges.

**How to reason:** ask what total each of the two nodes should have.

**What I say:** "The meeting node is on the path, so its total must be 1. Two marks arrive, so I take away one. Above it the total must be 0, so I take away the second one a level higher. With −2 at the meeting node, it would get 0 itself. Example 1 would print 0 1 3 1 1."

**Nuance:** this wrong output is the right answer to another question. If the total of a node stands for the edge above it, −2 at the meeting node counts the paths over each edge. Node 3 has 3, and all three paths use the edge 1–3.

#### Does the choice of the root change the answer?

**What they are testing:** whether you separate the problem from your method.

**How to reason:** which parts of the method depend on the root, and which facts don't?

**What I say:** "No. The path between two nodes is the same for every root. With another root, a path has another highest node, and the marks are at other places. But the proof works for any root, so the totals are the same."

**Nuance:** the depth does depend on the root. In Approach 2, a root in the middle of a line would halve the longest climb. That does not change the order of growth.

### About the code

#### Can the marks overflow, and are negative values a problem?

**What they are testing:** whether you check intermediate values, not only the final ones.

**How to reason:** how much can one path add to a single place, and to a total?

**What I say:** "One path changes one place by at most 2. So a mark is between −2m and 2m, and also each partial total is at most 4m in size, below one million. An `int` is enough. Negative values are normal in between. They mean that more is cancelled here than starts here."

**Nuance:** if each path had a weight of up to 10^9, the sums could reach about 2 · 10^14. Then `mark` must be a `long` array.

#### Why do you take the jumps from large to small?

**What they are testing:** whether you understand binary lifting or only remember it.

**How to reason:** think of the distance to the level below the LCA as a binary number.

**What I say:** "I have to go up by some number of steps r, and I don't know it. But I can test for each jump whether it's too far. From large to small, each power is tried once, and I take it exactly if it still fits. That builds the binary digits of r. From small to large, I take small jumps too early. For a root with two arms of three nodes and the path between their ends, that order gives 0 for the root and prints 0 0 1 1 1 1 1."

**Nuance:** for the first part, lifting by a known gap, the order doesn't matter. There the digits are known.

## 10. Follow-up questions the interviewer might ask

**"Count the paths over each edge instead."**
Give each edge to its lower node. Mark +1 at a, +1 at b, and −2 at the LCA, with no mark at the parent. After adding up, the total of a node is the count of the edge above it. Same time and space as before.

**"Each path has a weight, and I want the sum of the weights at each node."**
Use ±w instead of ±1, and a `long` array. Everything else stays. O((n + m) log n) time.

**"Paths are added, and in between I ask for the count of one node."**
Now I can't wait until the end. The answer for v is the sum of the marks in the subtree of v at this moment. [[cses-subtree-queries|Subtree Queries]] shows how to number the nodes so that a subtree is a range, and how a Fenwick tree changes one place and adds up a range in O(log n). Each path makes four changes, each question is one range sum. O(log n) for each, and O(n) extra memory.

**"Which nodes are on all m paths?"**
The nodes with count m. If there are any, they form one connected piece, because the common part of paths in a tree is again a path. O(n) after the counts are known.

**"Memory is limited to a few arrays."**
Take Approach 4: O(n) memory. If all paths are known in advance, Tarjan's offline method also finds all LCAs with O(n + m) memory, in one walk through the tree with a union-find structure.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the parent of the LCA.** Then one mark climbs on to the root. Example 2 prints `4 4 1 1 4 2 1` instead of `1 3 1 1 4 2 1` (verified). Example 1 hides this mistake: all three paths have the root as their highest node.
- **Forgetting the LCA itself.** Then the highest node counts the path twice, and all nodes above count it once. Example 1 prints `6 1 3 1 1` (verified).
- **Subtracting 2 at the LCA.** That counts edges. Example 1 prints `0 1 3 1 1` (verified).
- **Improving the wrong part.** A faster search for the path does not help. A program that touches every node of every path needs 4 · 10^10 steps on a line, however it finds the nodes.

### Implementation mistakes

> [!MISTAKE] Using the node numbers as the order
> A loop from n down to 2 instead of the BFS order gives the right output for both examples. With the edges `1 3` and `3 2` and the path `2 3`, it handles node 3 before node 2, and prints `-1 1 1` instead of `0 1 1` (verified).

- **Letting the marks climb from front to back.** Then parents give their number away before their children have reported. Example 1 prints `1 1 3 1 1` (verified).
- **Too few levels.** With 16 levels, a line of 200,000 nodes needs a jump that is not in the table. For one path from end to end, the output contains −1 and 3 (verified).
- **Skipping the lift to the same depth.** Example 1 prints `6 1 3 1 1` (verified).
- **An array `mark` without place 0,** if you shift the nodes to 0…n − 1. Then the parent of the root needs a special case.
- **Recursion for the totals.** A line of 200,000 nodes is too deep for the call stack with default settings.

## 12. Pattern recognition

**The pattern:** differences on a tree. Describe each path by marks at its ends, at the LCA and at the parent of the LCA, and add up all subtrees once.

**Signals in the problem statement:**

- Many paths in a tree, and a question about every node or every edge.
- All paths are given before the answers are needed.
- "Add something along a path", with n and m around 10^5.

**Related problems in this list:**

- [[cses-company-queries-i|Company Queries I]]: the jump table.
- [[cses-company-queries-ii|Company Queries II]]: the lowest common ancestor alone.
- [[cses-distance-queries|Distance Queries]]: one number for each path, from three depths.
- [[cses-subordinates|Subordinates]]: adding up subtrees from the leaves to the root.
- [[cses-subtree-queries|Subtree Queries]]: subtree sums while the values change.

**Takeaway:** don't write along the whole path. Write where it starts and where it ends, and let one pass over the tree do the rest.

## 13. 60-second revision card

**Key insight:** +1 at a, +1 at b, −1 at the LCA, −1 at the parent of the LCA. Then the sum over the subtree of v is the number of paths through v.

**Invariant:** when a node gives its total to its parent, all its children have already given theirs.

**Complexity:** O((n + m) log n) time and O(n log n) space with binary lifting. With chains O(n + m log n) time and O(n) space.

**Code skeleton:**

```java title="Counting Paths, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), m = readInt(), links = 0, count = 0, levels = 1;
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int i = 1; i < n; i++) {
            int a = readInt(), b = readInt();
            to[++links] = b; next[links] = head[a]; head[a] = links;
            to[++links] = a; next[links] = head[b]; head[b] = links;
        }
        while ((1 << levels) < n) levels++;
        int[][] up = new int[levels][n + 1];
        int[] order = new int[n], depth = new int[n + 1], mark = new int[n + 1];
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            int v = order[i];
            for (int k = 1; k < levels; k++) up[k][v] = up[k - 1][up[k - 1][v]];
            for (int link = head[v]; link != 0; link = next[link]) {
                if (to[link] == up[0][v]) continue;
                up[0][to[link]] = v;
                depth[to[link]] = depth[v] + 1;
                order[count++] = to[link];
            }
        }
        for (int i = 0; i < m; i++) {
            int a = readInt(), b = readInt(), meet = lca(a, b, up, depth);
            mark[a]++;
            mark[b]++;
            mark[meet]--;
            mark[up[0][meet]]--;
        }
        for (int i = n - 1; i > 0; i--) mark[up[0][order[i]]] += mark[order[i]];
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(mark[v]).append(' ');
        System.out.println(out);
    }

    static int lca(int a, int b, int[][] up, int[] depth) {
        if (depth[a] < depth[b]) return lca(b, a, up, depth);
        for (int k = 0; k < up.length; k++) if ((depth[a] - depth[b] >> k & 1) == 1) a = up[k][a];
        if (a == b) return a;
        for (int k = up.length - 1; k >= 0; k--) {
            if (up[k][a] != up[k][b]) { a = up[k][a]; b = up[k][b]; }
        }
        return up[0][a];
    }

    static int readInt() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Two subtractions at two different nodes.
- a = b must give 1.
- The root has no parent: use place 0.
- Children before parents comes from the BFS order, not from the numbers.
- Enough levels for a line.

**What to say in one breath:** "Plus one at both ends, minus one at the lowest common ancestor and minus one at its parent. When all paths are read, I add up the marks from the leaves to the root, and every node holds its count. Binary lifting finds the common ancestor in log n steps, so the whole thing is n plus m times log n."
