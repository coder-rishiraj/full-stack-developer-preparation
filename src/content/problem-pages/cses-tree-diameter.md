---
problemId: cses-tree-diameter
title: Tree Diameter
source: cses
sourceUrl: https://cses.fi/problemset/task/1131
difficulty: medium
patterns: [trees, tree-dp, bfs, dfs, diameter]
relatedLessons: [a6-diameter, a6-nary-trees, a11-tree-dp, a6-height-depth, a8-bfs, a8-graph-representation]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You are given n places and n − 1 roads. The roads connect all the places, and there is exactly one way to get from any place to any other without using a road twice. Such a network is called a **tree**, and its places are called **nodes**. The way between two nodes is also called a path, and their distance is the number of roads on it. Find the largest distance that any two nodes have. This number is called the **diameter** of the tree.

**Example 1** (the CSES example)

- Input: `5`, then the edges `1 2`, `1 3`, `3 4`, `3 5`
- Output: `3`
- Why: the way 2 → 1 → 3 → 5 has three edges. No two nodes are farther apart.

**Example 2** (an extra example)

- Input: `7`, then the edges `1 2`, `2 3`, `2 4`, `3 5`, `4 6`, `6 7`
- Output: `5`
- Why: the way 5 → 3 → 2 → 4 → 6 → 7 has five edges. Node 1 is not on it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- The input is a tree with n − 1 edges, and 1 ≤ a, b ≤ n for each edge.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question fits into one sentence, and there are several good answers to it. Finding one of them alone is worth the time.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw the tree of Example 2 and find the longest way by eye.
3. Write next to every node how far its farthest node is, and which node that is. What do you notice?
4. Say a first solution. Estimate how many steps it needs for n = 200,000.
5. Write a program for n = 200,000. Test it with a tree that is one long line.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at your notes from step 3. The same few nodes appear as "the farthest one" again and again. Which nodes are these?

> [!HINT] Hint 2: the kind of tool you need
> A breadth-first search from one node gives you all distances from it. You do not need it from every node. There is also a second way: hang the tree up at one node, and work out for each node how deep the tree goes below it.

> [!HINT] Hint 3: almost the whole plan
> Start a breadth-first search at any node and take the node that is reached last. It is one end of a longest way. Start a second search there. The largest distance it finds is the answer. Use a loop with a queue, and not a recursion, because the tree can be one line of 200,000 nodes.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 5, not 4
- [ ] n = 1 gives 0, and the program does not crash
- [ ] A star (one node in the middle, all others connected to it) with n = 5 gives 2
- [ ] A line of 200,000 nodes gives 199999 and does not crash
- [ ] I can say why my answer is right even if node 1 is not on the longest way

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get a tree as a list of edges, and I look for the two nodes that are farthest apart. Do I print the nodes or the distance?

**Interviewer:** The distance only.

**Me:** Counted in edges or in nodes? For Example 1 the way 2, 1, 3, 5 has four nodes and three edges.

**Interviewer:** The expected output is 3. So edges.

**Me:** Then a tree with one node has the answer 0. Is there a root, or can I choose one?

**Interviewer:** The edges have no direction. If you want a root, choose one.

**Me:** Let me draw Example 2 and hang it up at node 1.

```mermaid title="Example 2, hung up at node 1"
flowchart TD
    N1["1"] --> N2["2"]
    N2 --> N3["3"]
    N2 --> N4["4"]
    N3 --> N5["5"]
    N4 --> N6["6"]
    N6 --> N7["7"]
```

**Me:** The deepest node is 7, four steps below node 1. But the longest way goes from 5 up to 2 and down to 7: five steps. So the depth of the tree is not the answer, and the longest way may miss the root completely.

**Interviewer:** That's an important observation. How large can the depth get?

**Me:** With 200,000 nodes in one line, the depth is 199,999. A recursion would have that many open calls. I'll keep that in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A search from every node needs more than 10^11 steps. I need a method that goes through the tree a fixed number of times. |
| n = 1 is allowed | There are no edges to read, and the answer is 0. |
| The input is a tree | Exactly one way between two nodes. I don't need marks for visited nodes: the only way back is the neighbour I came from. |
| Time limit 1 s | Up to 400,000 numbers must be read fast. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The distance is the number of edges | A single node has the distance 0 to itself. I count steps, not nodes. |
| The edges have no direction | I store each edge twice, once for each end. |
| Only the length is wanted | I don't need to remember the way itself. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces or line breaks | I read number by number and do not depend on the lines. |
| The tree can have any shape, also one long line | The statement gives no limit for the depth, so I must not use deep recursion. |

### Edge cases I will keep in mind

- One node: `1`. The answer is 0.
- Two nodes: the answer is 1.
- A line of 5 nodes. The answer is 4.
- A star with 5 nodes. The answer is 2.
- The longest way does not touch node 1: Example 2.
- A node whose neighbour towards node 1 has a larger number: the edges `1 3` and `3 2`. The answer is 2.
- The largest line: n = 200,000. The answer is 199999.

## 4. Think out loud: from first idea to best solution

> "I can search from every node and take the largest distance. That's correct, but far too slow. Then I look at a longest way from above: it goes up to a highest point and down again. So for each node I need its two deepest branches, and one visit of the tree gives me that. The recursion for it can get too deep, so I turn it into a loop. And at the end I come back to the first idea: maybe I don't need a search from every node, but only from the right ones. Two searches are enough."

All programs on this page store the tree in the same way, so let me explain it once. For each node I need a list of its neighbours. A list object for each of 200,000 nodes works, but it costs memory for the lists and for the `Integer` objects in them. Three `int` arrays do the same job. Each edge a–b becomes two **links**, one from a to b and one from b to a. The links have the numbers 1, 2, 3, …

```text
Example 2, links in the order of the input

link        1   2   3   4   5   6   7   8   9  10  11  12
from        1   2   2   3   2   4   3   5   4   6   6   7   (not stored)
to          2   1   3   2   4   2   5   3   6   4   7   6
next        0   0   2   0   3   0   4   0   6   0  10   0

head[2] = 5:   link 5 leads to 4,  next[5] = 3
               link 3 leads to 3,  next[3] = 2
               link 2 leads to 1,  next[2] = 0: the end
```

`head[v]` is the newest link that starts at v. `next[link]` is the link of the same node that was added before it, and 0 means that there is none. So the neighbours of a node come out in the reversed order of the input: 4, 3, 1 for node 2. The order does not matter for the answer. More ways to store a graph are in the lesson [[a8-graph-representation|Graph Representation]].

### Approach 1: Search from every node (too slow)

#### What I say out loud

> "The diameter is the largest distance of all pairs. A breadth-first search from one node gives me the distances to all others. I do that for each node and keep the largest number."

#### Intuition

A **breadth-first search** (BFS) visits the nodes in the order of their distance: first the start, then everything one step away, then everything two steps away. It uses a queue. So the node that comes out of the queue last is one of the farthest. If this is new to you, see [[a8-bfs|BFS]].

A search in a general graph needs a mark for each visited node. In a tree I need only the **parent**: the neighbour from which I came. All other neighbours are new, because a second way to one of them would close a **cycle**: a round trip that comes back to its start without using an edge twice. A tree has none.

#### Algorithm

1. Read the tree.
2. For each node as the start: run a BFS with the arrays `queue`, `parent` and `distance`.
3. The distance of the last node in the queue is the largest one for this start.
4. Print the maximum over all starts.

#### Why it is correct

It is the definition as a program. A longest way has two ends. When the search starts at one of them, it finds the full length. No search can find more, since every number it reports is a real distance.

#### Dry run

Example 2. Each row is one search over all seven nodes.

| Start | Order of the visits | Farthest node | Its distance | `longest` |
|---|---|---|---|---|
| 1 | 1 2 4 3 6 5 7 | 7 | 4 | 4 |
| 2 | 2 4 3 1 6 5 7 | 7 | 3 | 4 |
| 3 | 3 5 2 4 1 6 7 | 7 | 4 | 4 |
| 4 | 4 6 2 7 3 1 5 | 5 | 3 | 4 |
| 5 | 5 3 2 4 1 6 7 | 7 | 5 | 5 |
| 6 | 6 7 4 2 3 1 5 | 5 | 4 | 5 |
| 7 | 7 6 4 2 3 1 5 | 5 | 5 | 5 |

It prints `5`. Look at the column "farthest node": only 5 and 7 appear there. I will use that later.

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
        int longest = 0;
        for (int start = 1; start <= n; start++) {
            longest = Math.max(longest, farthestFrom(start, n));
        }
        System.out.println(longest);
    }

    /** The distance from start to the node that is farthest away (BFS). */
    static int farthestFrom(int start, int n) {
        int[] queue = new int[n];
        int[] parent = new int[n + 1];
        int[] distance = new int[n + 1];
        int count = 0;
        queue[count++] = start;
        for (int i = 0; i < count; i++) {
            int node = queue[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int other = to[link];
                if (other == parent[node]) continue;        // the way back
                parent[other] = node;
                distance[other] = distance[node] + 1;
                queue[count++] = other;
            }
        }
        return distance[queue[n - 1]];                      // the last node is one of the farthest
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

**O(n²)**, where n is the number of nodes. Each of the n searches takes n nodes out of the queue and looks at 2(n − 1) links. For n = 200,000 that is about 4 · 10^10 nodes and 8 · 10^10 links. At a rough 10^8 simple steps per second, this takes about 20 minutes. One second is allowed.

`StreamTokenizer` reads numbers without creating a string for each of them. With up to 400,000 numbers this is a good choice; `Scanner` is much slower.

#### Space complexity

**O(n)**: the three arrays for the links have about 5n places together. One search needs three more arrays with n places each, and they are free again after the search.

#### The bridge to the next approach

> "Every search walks over the same edges again. For Example 2, the part 4–6–7 is walked seven times. What do I learn from it? Always the same: below node 4, the tree goes two steps down. If I hang the tree up at node 1, such a fact belongs to a node and never changes. So I should compute it once for each node. Can I build the longest way from these depths? A way in a hanging tree goes up for a while and then down. So it has one highest node, and there it is made of two branches."

### Approach 2: Join the two deepest branches at each node (too deep for a line)

#### What I say out loud

> "I choose node 1 as the root. For each node, height(node) is the number of steps from it down to the deepest node below it. The longest way that has this node at its top uses the two deepest branches, through two different children. I compute the heights with a recursion, and at each node I also record the sum of the two best branches."

#### Intuition

When a tree hangs from a **root**, each node has one **parent** above it and any number of **children** below it. A node together with everything below it is its **subtree**. If these words are new, [[cses-subordinates|Subordinates]] introduces them slowly.

Let me call the way from a node through one child down to the deepest node there an **arm**. The picture shows node 2.

```text
              1
              |
              2          <- the top of the longest way
            /   \
           3     4
           |     |
           5     6
                 |
                 7

arm through 3:   2-3-5      2 steps
arm through 4:   2-4-6-7    3 steps
way over the top 2:         2 + 3 = 5 steps
```

Two numbers have to be kept apart:

- What the call **returns** to the parent: one arm only, the longest. The parent wants to extend it by one step, and a way cannot use two branches below and then also go up.
- What the call **records**: the sum of two arms. This way ends here and cannot be extended.

I trust the calls for the children, because they do the same job on smaller trees. In a leaf, the loop finds no child, and the height is 0.

#### Algorithm

1. `height(node, parent)`: set `deepest` to 0.
2. For each neighbour except the parent: `arm` = height of this child + 1.
3. Join the arm with the best earlier one: `longest = max(longest, deepest + arm)`.
4. Then `deepest = max(deepest, arm)`. At the end, return `deepest`.
5. Call `height(1, 0)` and print `longest`.

#### Why it is correct

- **Every longest way is found.** Take a longest way, and look at its node with the smallest depth, its top. From the top, both parts go down into two different children, or one part is empty. The largest sum of two arms of this node is at least as long as this way.
- **Nothing too long is recorded.** `deepest + arm` joins two arms through different children. These arms share only the top. So together they are a real way in the tree. If `deepest` is 0, it is a single arm.
- **The two best arms do meet.** Whichever of the two comes later in the loop is added to the `deepest` of that moment, and this is the other one, or an arm of the same length.

#### Dry run

Example 2. The recursion finishes the deepest nodes first. One row is one arm that arrives at its parent.

| Node | Child | `arm` | `deepest` before | Sum | `longest` | Comment |
|---|---|---|---|---|---|---|
| 6 | 7 | 1 | 0 | 1 | 1 | 7 is a leaf, height 0 |
| 4 | 6 | 2 | 0 | 2 | 2 | |
| 2 | 4 | 3 | 0 | 3 | 3 | the first arm of node 2 |
| 3 | 5 | 1 | 0 | 1 | 3 | |
| 2 | 3 | 2 | 3 | 5 | **5** | the second arm: 5–3–2–4–6–7 |
| 1 | 2 | 4 | 0 | 4 | 5 | the root has only one arm |

It prints `5`. The largest sum appears at node 2, not at the root. There were 7 calls, one for each node.

#### Java code

```java title="Approach 2: join the two deepest branches at each node (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0

    static int longest;                                     // the longest path found so far

    public static void main(String[] args) throws IOException {
        readTree();
        longest = 0;
        height(1, 0);
        System.out.println(longest);
    }

    /** Returns the longest way down from node, and records the longest path that has node at its top. */
    static int height(int node, int parent) {
        int deepest = 0;                                    // the longest arm among the children so far
        for (int link = head[node]; link != 0; link = next[link]) {
            int child = to[link];
            if (child == parent) continue;                  // the way back up
            int arm = height(child, node) + 1;              // one step to the child, then down
            longest = Math.max(longest, deepest + arm);     // join it with the best earlier arm
            deepest = Math.max(deepest, arm);
        }
        return deepest;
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

**O(n).** There is one call for each node. All loops together look at each link once, which is 2(n − 1) links. For n = 200,000 that is about 600,000 steps.

#### Space complexity

**O(n)** for the links, and **O(h)** for the open calls, where h is the depth of the tree. For a tree that branches evenly, h is about log₂ n. For a line it is n.

That is the weak point. I tried lines of different length, with JDK 17 and default settings on my laptop. With 12,000 nodes, three runs out of three worked. With 15,000, one of three ended with a `StackOverflowError`. With 20,000, all of them did. The exact limit depends on the machine and its settings, but 200,000 is far beyond it.

#### The bridge to the next approach

> "The number of steps is right. Only the depth of the recursion is a problem. What do I use the recursion for? It makes sure that a child is finished before its parent. I can get this order in another way. A BFS from the root puts every parent into the queue before its children. If I read the queue backwards, every child comes before its parent."

### Approach 3: The same calculation in a loop, from the last node back

#### What I say out loud

> "I run one BFS from node 1. The queue becomes an array with all nodes, parents before children. Then I go through this array from the end. When I get to a node, all its children have already reported their arms. So its height is final, and I report its arm to its parent."

#### Intuition

A calculation in which each node combines the results of its children is called **tree DP** (dynamic programming on a tree, see [[a11-tree-dp|Tree DP]]). It needs an order with children before parents, and nothing else. The recursion is only one way to get such an order.

```text
BFS order from node 1:     1   2   4   3   6   5   7
parent:                    -   1   2   2   4   3   6

read from the right:       7 -> 6,  5 -> 3,  6 -> 4,  3 -> 2,
                           4 -> 2,  2 -> 1
```

Notice that each arrow leads to a node that stands further left. So when it is a node's turn, nothing can arrive at it any more.

#### Algorithm

1. BFS from node 1. Keep the array `order` and the parents.
2. `deepest[v]` = the longest arm that has arrived at v so far, 0 at the start.
3. For i from n − 1 down to 1: `child = order[i]`, `top = parent[child]`, `arm = deepest[child] + 1`.
   - `longest = max(longest, deepest[top] + arm)`;
   - `deepest[top] = max(deepest[top], arm)`.
4. Print `longest`.

#### Why it is correct

**Invariant:** when the loop reaches position i, `deepest[v]` is final for `v = order[i]`. All children of v were added to the queue when v was taken out, so they stand after v, and their rounds are over. The two lines of a round are the same as in Approach 2, so each node joins its two best arms.

The root at position 0 has no parent, and the loop stops before it. For n = 1 the loop does not run, and the answer stays 0.

#### Dry run

Example 2, `order` = 1 2 4 3 6 5 7.

| i | `child` | `top` | `arm` | `deepest[top]` before | Sum | `longest` | `deepest[top]` after |
|---|---|---|---|---|---|---|---|
| 6 | 7 | 6 | 1 | 0 | 1 | 1 | 1 |
| 5 | 5 | 3 | 1 | 0 | 1 | 1 | 1 |
| 4 | 6 | 4 | 2 | 0 | 2 | 2 | 2 |
| 3 | 3 | 2 | 2 | 0 | 2 | 2 | 2 |
| 2 | 4 | 2 | 3 | 2 | 5 | **5** | 3 |
| 1 | 2 | 1 | 4 | 0 | 4 | 5 | 4 |

It prints `5`. The order differs from the recursion: here node 3 reports before node 4. The result is the same.

#### Java code

```java title="Approach 3: the same calculation in a loop, from the last node back"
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

        int longest = 0;
        int[] deepest = new int[n + 1];                     // deepest[v] = longest arm of v so far
        for (int i = n - 1; i > 0; i--) {                   // children before parents, without the root
            int child = order[i], top = parent[child];
            int arm = deepest[child] + 1;
            longest = Math.max(longest, deepest[top] + arm);
            deepest[top] = Math.max(deepest[top], arm);
        }
        System.out.println(longest);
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

**O(n).** The BFS takes n nodes out of the queue and looks at 2(n − 1) links. The loop afterwards has n − 1 rounds with a few steps each. Together that is about 800,000 steps for n = 200,000.

#### Space complexity

**O(n)** for every shape of the tree: about 5n places for the links and 3n for `parent`, `order` and `deepest`. There is no recursion.

#### The bridge to the next approach

> "This is linear and safe, and I could stop here. But my first table still bothers me. The farthest node was always 5 or 7, and these are the two ends of the longest way. If that's always true, then one search from any node gives me one end. And a search from an end gives me the answer. I would need no heights and no joining, only the same BFS two times. I have to prove it, though."

### Approach 4: Two searches (recommended)

#### What I say out loud

> "I start a BFS at node 1 and take a farthest node. This is always an end of a longest way. Then I start a second BFS there. Its largest distance is the diameter."

#### Intuition

Imagine a tree made of strings with knots. Hold it at any knot and let it hang. The lowest knot is one end of a longest string. Now hold it at this end. The new lowest knot is the other end, and the string between your hand and that knot is the longest one.

```text
walk 1 from node 1             walk 2 from node 7

1      0                       7      0
2      1                       6      1
4 3    2                       4      2
6 5    3                       2      3
7      4   <- farthest         3 1    4
                               5      5   <- the answer
```

Notice that node 1 is not on the longest way. Walk 1 enters the longest way at node 2, and then follows it to its far end.

#### Algorithm

1. `walk(start)`: BFS that fills `distance` and returns the last node in the queue.
2. `end = walk(1)`.
3. `otherEnd = walk(end)`.
4. Print `distance[otherEnd]`.

#### Why it is correct

I have to show: **a node a that is farthest from the start s is an end of some longest way.** Then the second walk measures the length of a longest way.

Take any longest way, with the ends u and v and the length D. The walk from s towards this way enters it at one node p. (If s is on the way, p is s.) To get from s to any node of the way, you must pass p. Now look at the route from s to a. There are two cases.

```text
Case 1: the route to a uses the way        Case 2: it does not

        s                                          s
        |                                          |
 u -----p-----q------ v                            r ------ a
              |                                    |
              a                             u -----p------- v
```

**Case 1.** The route goes over p and leaves the way at some node q, on the side of v or at p itself. (If it is the side of u, exchange the names u and v.) Since a is farthest from s, dist(p, a) ≥ dist(p, v). The route from u to a goes over p, so its length is dist(u, p) + dist(p, a) ≥ dist(u, p) + dist(p, v) = D. So the way from u to a is also a longest way, and a is one end of it.

**Case 2.** The route to a turns off at a node r before it reaches p. Since a is farthest from s, dist(r, a) ≥ dist(r, v), and dist(r, v) is larger than dist(p, v), because r is before p. Now walk from u over p and r to a. The length is dist(u, p) + dist(p, r) + dist(r, a), and this is larger than dist(u, p) + dist(p, v) = D. That is impossible, since D is the largest distance. So Case 2 never happens.

Both cases use the fact that every edge has a positive length, and that there is only one route between two nodes.

**The 30-second version to say to the interviewer:**

> "Take a longest way from u to v, and let my walk enter it at p. If my farthest node a is reached over p, then a is at least as far from p as v is. So I can replace v by a, and the way from u to a is still a longest one. If the walk turned off before p, then a would be even farther from u than v is, and the longest way wouldn't be the longest. So a is always an end, and the second search measures the full length."

#### Dry run

Example 2.

| Walk | Queue | Distances of the queue | Returned |
|---|---|---|---|
| from 1 | 1 2 4 3 6 5 7 | 0 1 2 2 3 3 4 | `end` = 7 |
| from 7 | 7 6 4 2 3 1 5 | 0 1 2 3 4 4 5 | `otherEnd` = 5 |

It prints `distance[5]`, which is `5`. These are the first and the last row of the table in Approach 1. The five rows between them are not needed.

#### Java code

```java title="Approach 4: two searches (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0

    public static void main(String[] args) throws IOException {
        int n = readTree();
        int[] distance = new int[n + 1];
        int end = walk(1, n, distance);                     // farthest from node 1: one end of a longest path
        int otherEnd = walk(end, n, distance);              // farthest from there: the other end
        System.out.println(distance[otherEnd]);
    }

    /** Fills distance with the distances from start (BFS). Returns a node that is farthest away. */
    static int walk(int start, int n, int[] distance) {
        int[] queue = new int[n];
        int[] parent = new int[n + 1];
        int count = 0;
        queue[count++] = start;
        distance[start] = 0;
        for (int i = 0; i < count; i++) {
            int node = queue[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int other = to[link];
                if (other == parent[node]) continue;        // the way back
                parent[other] = node;
                distance[other] = distance[node] + 1;
                queue[count++] = other;
            }
        }
        return queue[n - 1];                                // BFS reaches the farthest nodes last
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

**O(n).** Two searches, each with n nodes and 2(n − 1) links: about 1.2 million steps for n = 200,000. The time does not depend on the shape of the tree.

Every correct algorithm must read essentially the whole input in the worst case, since one edge can change the answer. So O(n) is optimal.

#### Space complexity

**O(n)**: about 5n places for the links, n for `distance`, and 2n for each walk. Even if the arrays of the first walk are still in memory, that is at most 10n `int` values, about 8 MB for n = 200,000. There is no recursion.

## 5. Comparison table

n = number of nodes, h = depth of the tree when it hangs from node 1 (up to n − 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every node | O(n²) | O(n²) | O(n) |
| 2. Two deepest branches, recursion | O(n) | O(n) | O(n) links, O(h) open calls |
| 3. Two deepest branches, loop | O(n) | O(n) | O(n) |
| 4. Two searches | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every node | Correct by definition | About 10^11 steps for the largest input | As a reference in tests |
| 2. Recursion | Short; shows the idea of the top node | `StackOverflowError` for deep trees | If the depth is known to be small, as in many binary tree problems |
| 3. Loop | Safe for every shape; easy to prove; works with negative edge lengths too | An order array and two loops | If the question is extended: weights, or a value for each node |
| 4. Two searches | One method, called twice; also gives both ends | Needs a proof; wrong for negative lengths and for graphs with cycles | The answer for this problem |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It has the least code of the fast ones, and there is little that can go wrong. Be ready to give the proof, because the interviewer will probably ask for it.

**If you can't remember the proof:** give Approach 3. "Each way has a highest node, and there it consists of two arms" is easy to explain, and the running time is the same.

**Is it optimal?** Yes, O(n) is the best possible order of growth, since the input must be read. Approach 3 needs one search instead of two, but it has an extra loop. The difference is not worth a discussion.

**When another one is better in practice:** Approach 3, if the edges can have negative lengths, or if each node needs its own result. If the tree is given as objects with child pointers, as in [[nc-diameter-of-binary-tree|Diameter of Binary Tree]], the recursion is the natural form, as long as the depth is small.

**Where to stop:** after two searches. Do not try to do it with one search and without heights.

## 7. Interview script: code it and test it

### What I say while coding

> "Each edge becomes two links. So `next` and `to` need 2(n − 1) places, and I start counting at 1, because 0 means 'no link'. That's 2n places in the array."

> "`walk` returns a node, not a distance. The first time I need the node, the second time I look up its distance."

> "I skip `parent[node]`. That's enough in a tree, and I don't need a visited array. For the start, the parent is 0, and no node has this number."

> "`distance[start] = 0` is necessary, because I use the same array twice. After the first walk, the entry for this node is not 0."

> "The last place in the queue is n − 1, because the tree is connected and every node gets into the queue."

### Testing out loud

**A normal case, Example 2:** walk 1 ends at node 7 with distance 4. Walk 2 ends at node 5 with distance 5. It prints `5`. Correct.

**Example 1:** walk 1 visits 1, 3, 2, 5, 4 and returns 4. Walk 2 from 4 visits 4, 3, 5, 1, 2 with the distances 0, 1, 2, 2, 3. It prints `3`. My longest way is 4 → 3 → 1 → 2, not the one from the statement, and that's fine. Correct.

**One node:** there is no edge to read. Both walks put only node 1 into the queue, and `queue[0]` is node 1. It prints `0`. Correct.

**Two nodes:** walk 1 returns 2, walk 2 returns 1 with distance 1. It prints `1`. Correct.

**A line of 5 nodes:** walk 1 returns 5, walk 2 goes back to 1. It prints `4`. Correct.

**A star with 5 nodes:** walk 1 returns node 2, a leaf at distance 1. Walk 2 goes over the middle to the other leaves, and the last one is 3 with distance 2. It prints `2`. Correct.

**The edges `1 3` and `3 2`:** walk 1 visits 1, 3, 2, and walk 2 goes back from 2 to 1. It prints `2`. The size of the numbers plays no role here. Correct.

**A line of 200,000 nodes:** it prints `199999`. The queue is a loop, so the depth is no problem. Correct.

**Official tests:** all four approaches pass the 11 CSES tests stored with this site. These are small, with at most 10 nodes. So my own tests also contain lines, stars and random trees with 200,000 nodes for Approaches 3 and 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Edges or nodes, n = 1, no root given |
| Draw | 4 min | Example 2, with the longest way beside the root |
| First idea | 3 min | Search from every node, 10^11 steps |
| Better idea | 8 min | Top node with two arms, or the farthest nodes in the table |
| Proof | 7 min | Two cases, with the picture |
| Code | 8 min | Reading the links, one `walk` method |
| Test | 5 min | Example 2, one node, a star |
| Challenges and follow-ups | 6 min | Weights, cycles, recursion depth |

**Where the time should go:** into the reason why the first farthest node is an end. The code is a BFS that you have written before.

**If you get stuck:**

1. Write down the farthest node for each node of a small tree. The two ends repeat, and this leads to Approach 4.
2. If you can't prove it, ask "what is the highest node of the way?" instead. This leads to Approach 3.
3. If the program crashes only for large inputs, look for recursion and for arrays that are too small for two links per edge.

## 9. Interviewer challenges

### About the idea

#### Why does the first search have to be followed by a second one? Isn't the depth of the tree enough?

**What they are testing:** whether you mix up the depth and the diameter.

**How to reason:** find a tree in which node 1 is not an end of a longest way.

**What I say:** "The first search measures from node 1, and node 1 is an arbitrary node. In Example 2, its farthest node is 4 steps away, but the diameter is 5. In Example 1 it's 2 instead of 3. The first search finds only a good starting point. The second one measures."

**Nuance:** the depth is right only if node 1 happens to be an end of a longest way. In general, the diameter lies between the depth and twice the depth.

#### Does the method work for a graph with cycles?

**What they are testing:** whether you know which property the proof needs.

**How to reason:** where did I use that there is only one route between two nodes? Can I find a small graph in which it fails?

**What I say:** "No. My proof says that every route from s to the longest way passes the same node p. With cycles that's not true. I searched for a small counterexample with a program. With the seven nodes and the edges 1–2, 1–3, 2–4, 2–5, 3–4, 3–6 and 4–7, the farthest node from 1 is 7, at distance 3. From 7, the farthest one is also at distance 3. But 5 and 6 have the distance 4."

**Nuance:** in a general graph, the distance is the length of a shortest route, and the usual exact way is a search from every node. Two searches still give a lower bound for the largest distance. Also, the code on this page would not run on such a graph, because it has no marks for visited nodes.

### About the code

#### Why don't you use recursion? It would be shorter.

**What they are testing:** whether you think about the depth of the tree.

**How to reason:** how many calls are open at the same time in a line of 200,000 nodes?

**What I say:** "All of them. On my laptop with default settings, a line of 20,000 nodes already ended with a `StackOverflowError`. The BFS keeps its waiting nodes in an array on the heap, and that array never needs more than n places. So the shape of the tree doesn't matter."

**Nuance:** there are ways to make recursion work, for example a `Thread` with a larger stack size. The Java documentation calls this size a suggestion that a platform may ignore. A loop does not depend on it.

#### In the loop version, why do you need the BFS order? Couldn't you loop over the nodes n, n − 1, …, 2?

**What they are testing:** whether you have a reason for the order.

**How to reason:** the loop needs children before parents. Does the numbering guarantee it?

**What I say:** "No. The statement doesn't promise that a parent has a smaller number. Take the edges 1–3 and 3–2. Seen from node 1, 3 is the parent of 2. If I handle 3 first, the arm from 2 has not arrived there yet. The program would then print 1 instead of 2. In BFS order, a parent always stands before its children."

**Nuance:** both examples on this page would still give the right answer with the wrong loop, so they don't show the mistake. A test with shuffled numbers does.

## 10. Follow-up questions the interviewer might ask

**"Print the nodes of a longest way, too."**
Keep the parents of the second walk. Start at `otherEnd` and follow them until you are back at `end`. O(n) time and O(n) space.

**"The edges have lengths, all of them positive."**
Add the length instead of 1. In a tree, each node is reached on only one route, so the BFS order still visits everything correctly. But the last node in the queue is not always the farthest one any more. So keep the node with the largest distance during the walk. O(n) time and O(n) space.

**"The lengths can be negative."**
Two searches fail then. Take the edges 1–2 with length −5 and 2–3 with length 4. From node 1, the farthest node is node 1 itself, with distance 0, and the second search gives 0 again. The right answer is 4. Approach 3 still works: an arm that is negative is left out, because `deepest` starts at 0. O(n) time and O(n) space, if a single node counts as a way of length 0.

**"For each node, how far is its farthest node?"**
That is [[cses-tree-distances-i|Tree Distances I]]. The two ends from this page are enough to answer it for all nodes, with one more search. O(n) time and O(n) space.

**"New nodes are attached one by one, and you want the diameter after each step."**
Keep the two ends a and b. After a new leaf v, the longest way is the old one, or it goes from v to a or from v to b. So two distances are enough. With the tools of [[cses-distance-queries|Distance Queries]], each costs O(log n) if all attachments are known in advance: O(n log n) time and space in total.

**"How many pairs of nodes have the largest distance?"**
For each node, also count how many deepest nodes lie at the end of its longest arm. When two arms are joined to a new maximum, multiply their counts, and for an equal sum add the product. O(n) time and O(n) space. The number can be about n²/2, so use `long`.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the depth from node 1 as the answer.** Example 1 gives `2` instead of `3`, Example 2 gives `4` instead of `5` (verified).
- **Joining two arms only at the root.** In Example 2, the root has only one child. The top of the longest way is node 2.
- **Returning the joined length to the parent.** If `height` returns `longest` instead of `deepest`, both examples give `9` (verified). The parent can extend only one arm.
- **Counting nodes instead of edges.** Example 1 gives `4`, and a single node gives `1`.
- **Using the two searches for other graphs.** They need a tree with edge lengths that are not negative.

### Implementation mistakes

> [!MISTAKE] Updating `deepest` before joining
> If the line `deepest = max(deepest, arm)` comes first, the longest arm is joined with itself. Example 1 then gives `4` and Example 2 gives `8` (verified). Join first, update afterwards.

- **Not resetting the start of the second walk.** Without `distance[start] = 0`, the old value stays, and all distances are too large: `5` for Example 1 and `9` for Example 2 (verified).
- **Too little room for the links.** Each edge is stored twice. With `next` of size n, the program stops with an `ArrayIndexOutOfBoundsException` while reading Example 1 (verified).
- **Giving a link the number 0.** 0 means the end of the list. If the first link gets the number 0, it is lost, and both examples print `0` (verified).
- **Not skipping the parent.** The search walks back and forth between two nodes, until the queue is full. Even for two nodes it stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Reading the BFS order forwards in Approach 3.** The arms are then reported before they are complete. Both examples print `2` (verified).

## 12. Pattern recognition

**The pattern:** one value for the whole tree, found by combining the branches of each node (tree DP), or by searches from well-chosen nodes. The lesson [[a6-diameter|Diameter]] shows both forms.

**Signals in the problem statement:**

- n nodes and n − 1 edges, all connected: a tree without a given root.
- "Farthest", "longest path", "maximum distance between two nodes".
- n is around 10^5 or larger, so the time must be close to linear, and deep recursion is dangerous.

**Related problems in this list:**

- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: the same question for a binary tree with a given root.
- [[nc-binary-tree-max-path-sum|Binary Tree Maximum Path Sum]]: values at the nodes, also negative ones, so only the joining method works.
- [[nc-minimum-height-trees|Minimum Height Trees]]: asks for the middle of a longest way.
- [[cses-tree-distances-i|Tree Distances I]]: the farthest node for every node.
- [[cses-subordinates|Subordinates]]: the same loop from the last node back, with sizes instead of depths.

**Takeaway:** ask for the highest node of the way. There it splits into two arms. Or ask which nodes are always the farthest: the ends of a longest way.

## 13. 60-second revision card

**Key insight:** the node farthest from any start is an end of a longest way. A second search from this end measures it.

**Invariant:** BFS takes the nodes out in the order of their distance. So the last node in the queue is a farthest one.

**Complexity:** O(n) time, two searches. O(n) space, no recursion.

**Code skeleton:**

```java title="Tree Diameter, compact"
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
        int[] distance = new int[n + 1];
        int end = walk(1, n, distance);
        System.out.println(distance[walk(end, n, distance)]);
    }

    /** Fills distance, returns a farthest node. */
    static int walk(int start, int n, int[] distance) {
        int[] queue = new int[n], parent = new int[n + 1];
        int count = 0;
        queue[count++] = start;
        distance[start] = 0;
        for (int i = 0; i < count; i++) {
            int node = queue[i];
            for (int link = head[node]; link != 0; link = next[link]) {
                int other = to[link];
                if (other == parent[node]) continue;
                parent[other] = node;
                distance[other] = distance[node] + 1;
                queue[count++] = other;
            }
        }
        return queue[n - 1];
    }
}
```

**Main traps:**

- Two links per edge, numbered from 1.
- Set `distance[start] = 0` in every walk.
- The depth from node 1 is not the diameter.
- No recursion for 200,000 nodes.

**What to say in one breath:** "I search from any node and take the farthest one. It's always an end of a longest way: otherwise I could make that way longer or replace one of its ends. Then I search from this end, and the largest distance is the diameter. That's two BFS runs, linear time, and it works for a line of 200,000 nodes, because there's no recursion."
