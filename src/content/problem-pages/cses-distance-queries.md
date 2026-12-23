---
problemId: cses-distance-queries
title: Distance Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1135
difficulty: medium
patterns: [trees, lowest-common-ancestor, binary-lifting, bfs, sparse-table]
relatedLessons: [a6-lca, a8-bfs, a8-graph-representation, a6-height-depth, a12-sparse-tables]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a tree with n nodes: n − 1 edges connect all nodes, and there are no circles. Then you get q questions. Each question names two nodes a and b. Print the distance between them, which means the number of edges on the way from a to b. In a tree there is exactly one such way without turning back.

**Example 1** (the CSES example)

- Input: `5 3`, then the edges `1 2`, `1 3`, `3 4`, `3 5`, then the questions `1 3`, `2 5`, `1 4`
- Output: `1`, `3`, `2`
- Why: 1 and 3 are neighbours. From 2 to 5 the way is 2, 1, 3, 5, with three edges. From 1 to 4 it is 1, 3, 4.

**Example 2** (an extra example)

- Input: `2 2`, then the edge `2 1`, then the questions `1 2`, `2 2`
- Output: `1`, `0`
- Why: an edge can be used in both directions, whatever the order of its two numbers is. A node has the distance 0 to itself.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n, for edges and for questions.
- The edges form a tree.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The problem looks like a search for a shortest way, but the number of questions changes what is possible.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the tree with the edges `5 1`, `1 8`, `8 3`, `3 6`, `6 2`, `3 9`, `9 4`, `4 10`, `8 7`. Find the distances for `2 10`, `5 10`, `8 4` and `7 7`.
3. Hold your drawing at node 1, so that everything else hangs down from it. What does the way from 2 to 10 look like now?
4. You know how far each node is from node 1. What is missing to work out the distance between 2 and 10?
5. Write a program for n = q = 200,000, and test it with a tree that is one long line.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> One search from node 1 gives the distance from node 1 to every other node. Take two nodes whose ways to node 1 are partly the same. Which part of the two ways do you not need?

> [!HINT] Hint 2: the kind of tool you need
> Make node 1 the root. The way from a to b goes up to a highest node, and then down. This highest node is the lowest common ancestor of a and b. If you know its depth, a short formula gives the distance.

> [!HINT] Hint 3: almost the whole plan
> Run one breadth-first search from node 1 and store the parent and the depth of each node. Build a table with the nodes 1, 2, 4, 8, … steps above each node. For a question, bring both nodes to the same depth, and then up together as long as they are different. This gives the common ancestor c. The answer is depth of a plus depth of b minus two times the depth of c.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 1, 3, 2
- [ ] The same node twice gives 0
- [ ] A question in which one node lies between node 1 and the other node is right
- [ ] n = 1 works, although there are no edges
- [ ] A line of 200,000 nodes in random order, with 200,000 questions, is fast enough

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get a tree and need distances between pairs of nodes. Do the edges have lengths?

**Interviewer:** No. Count the edges.

**Me:** And no node is special? In the company problems there was a director at the top.

**Interviewer:** No. You get pairs of numbers, in any order.

**Me:** So `5 1` doesn't tell me that one of them is above the other. Let me draw an example with ten nodes.

```mermaid title="The example tree, as it comes from the input"
flowchart LR
    N5((5)) --- N1((1)) --- N8((8)) --- N3((3)) --- N9((9)) --- N4((4)) --- N10((10))
    N8 --- N7((7))
    N3 --- N6((6)) --- N2((2))
```

**Me:** From 2 to 10 I go 6, 3, 9, 4, 10. That's 5 edges. From 5 to 10 I go 1, 8, 3, 9, 4, 10, so 6.

**Interviewer:** How would you do it for one question?

**Me:** With a breadth-first search from a, until I reach b. That's O(n). But with 200,000 questions it's 4 · 10^10 steps. The searches all run through the same tree. Is the tree the same for all questions?

**Interviewer:** Yes. It never changes.

**Me:** Then I'd like to do one search, and use it for all questions. One search gives me the distance from one fixed node to all others. I have to think about how to get from there to the distance between two arbitrary nodes.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | One search per question is too slow. I need about log n steps for a question. |
| The graph is a tree | There is only one way between two nodes. So I don't have to compare ways, only to measure the one that exists. |
| Node numbers have no order | Unlike in the company problems, a parent can have a larger number than its child. I need a search to find out who is above whom. |
| Time limit 1 s | The input has up to 800,000 numbers. Reading must be fast. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Edges have no lengths | Depth can be counted in steps. The largest answer is n − 1, so `int` is enough. |
| The two numbers of an edge come in any order | I store each edge in both directions. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may choose any node as the root | The task is only about distances, and they do not depend on how I hold the tree. I take node 1, because it always exists. |
| a = b is possible in a question | The limits allow it. The answer is 0. |

### Edge cases I will keep in mind

- One node: n = 1, no edges, question `1 1`.
- The same node twice.
- One of the two nodes is the root.
- One node lies on the way from the other one to the root.
- The way goes through the root.
- One long line with 200,000 nodes.

## 4. Think out loud: from first idea to best solution

> "A search for each question is the first idea, and it visits far too much. If I hang up the tree at node 1, a search isn't needed any more: the way goes up from both nodes until they meet. Then I see that I don't have to walk this way to know its length. Three depths are enough. And the one that is missing, the depth of the meeting point, can be found with jumps."

### Approach 1: A search for each question (too slow)

#### What I say out loud

> "I start at a and spread out in rounds: first the neighbours of a, then their neighbours, and so on. Every node gets its distance from a when I reach it for the first time. When b has a distance, I'm done."

#### Intuition

This is **[[a8-bfs|breadth-first search]]**, short BFS. For `2 10` the rounds look like this.

```text
distance    0     1     2      3        4         5
nodes       2     6     3     9 8     4 7 1       10
```

Notice that 8, 7 and 1 are visited too, although they are not on the way from 2 to 10. The search doesn't know in which direction b lies.

**How the tree is stored.** I use three arrays and not a list of lists. Each edge gets two entries, one for each direction. `to[e]` is the node where the entry e leads. `head[v]` is the first entry of node v, and `after[e]` is the next entry of the same node. The number 0 means "no more entries", so the entries start at 2.

```text
after reading the edges 5 1 and 1 8:

entry e        2     3     4     5
direction    5->1  1->5  1->8  8->1
to[e]          1     5     8     1
after[e]       0     0     3     0

head[1] = 4:   entry 4 (to 8), then entry 3 (to 5), then 0: the end
```

The two entries of an edge are neighbours, and the newest entry of a node comes first. Three `int` arrays need much less memory than 200,000 `ArrayList` objects, and they are faster to read. [[a8-graph-representation|Graph Representation]] compares the ways to store a graph.

#### Algorithm

1. Read the edges and store both directions.
2. For each question: fill `dist` with −1, set `dist[a]` to 0 and put a into the queue.
3. Take the nodes from the queue in order. Each neighbour without a distance gets the distance of the current node plus 1, and goes to the end of the queue.
4. Stop when b has a distance, and print it.

#### Why it is correct

BFS reaches the nodes in the order of their distance from a. In a tree there is only one way to each node, so there can't even be a shorter one that comes later. All nodes are connected, so b is always reached.

#### Dry run

The question `2 10`.

| Taken from the queue | New nodes | Their distance |
|---|---|---|
| start | 2 | 0 |
| 2 | 6 | 1 |
| 6 | 3 | 2 |
| 3 | 9, 8 | 3 |
| 9 | 4 | 4 |
| 8 | 7, 1 | 4 |
| 4 | 10 | 5, print `5` |

Nine of the ten nodes got a distance, for a way with six nodes. The other questions give `6`, `3` and `0`.

#### Java code

```java title="Approach 1: a search for each question (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] head = new int[n + 1], after = new int[2 * n], to = new int[2 * n];
        for (int e = 2; e < 2 * n; e += 2) {                // each edge is stored in both directions
            int a = next(in), b = next(in);
            to[e] = b;
            after[e] = head[a];
            head[a] = e;
            to[e + 1] = a;
            after[e + 1] = head[b];
            head[b] = e + 1;
        }

        int[] dist = new int[n + 1], queue = new int[n];
        StringBuilder out = new StringBuilder();
        while (q-- > 0) out.append(search(head, after, to, dist, queue, next(in), next(in))).append('\n');
        System.out.print(out);
    }

    /** Breadth-first search from a, until b is reached. */
    static int search(int[] head, int[] after, int[] to, int[] dist, int[] queue, int a, int b) {
        Arrays.fill(dist, -1);                              // -1 = not reached yet
        int count = 0;
        dist[a] = 0;
        queue[count++] = a;
        for (int i = 0; dist[b] < 0; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = after[e]) {
                if (dist[to[e]] >= 0) continue;
                dist[to[e]] = dist[v] + 1;
                queue[count++] = to[e];
            }
        }
        return dist[b];
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The input is read with `StreamTokenizer`, which is fast enough for 800,000 numbers. The answers go into one `StringBuilder` and are printed once.

#### Time complexity

**O(n · q)** in the worst case. A tree with n nodes has n − 1 edges, and a search looks at each edge at most twice. `Arrays.fill` alone writes n + 1 numbers for each question. For the largest input that is 4 · 10^10 writes, more than six minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)** for the edges, the distances and the queue.

#### The bridge to the next approach

> "Each search finds out again where everything lies. If I do one search from node 1 and remember for each node from which side it was reached, I get a tree with a top. Then I know the direction: from any node, the way to node 1 goes to its parent. And the way from a to b must be made of such steps, up from a and up from b."

### Approach 2: Hang up the tree and walk up from both sides (too slow)

#### What I say out loud

> "I make node 1 the root. One search gives me the parent and the depth of each node. For a question, I move the deeper of the two nodes to its parent, and count one step. When both are the same node, the number of steps is the distance."

#### Intuition

Here is the same tree, held at node 1.

```mermaid title="The same tree with node 1 as the root; bold: the way from 2 to 10"
flowchart TD
    N1((1)) --- N8((8))
    N1 --- N5((5))
    N8 --- N7((7))
    N8 --- N3((3))
    N3 === N9((9))
    N3 === N6((6))
    N9 === N4((4))
    N6 === N2((2))
    N4 === N10((10))
```

Notice the shape of the way from 2 to 10: it goes up to 3 and down again. It never goes up a second time. That is true for every pair in every rooted tree.

The **depth** of a node is its distance from the root. If the word is new to you, see [[cses-subordinates|Subordinates]] for a rooted tree with all its names.

#### Algorithm

1. Run one BFS from node 1. Store `parent` and `depth` for each node. The parent of node 1 is 0.
2. For a question, set `steps` to 0. While a and b are different: replace the deeper one by its parent (a, if both are equally deep), and add 1 to `steps`.
3. Print `steps`.

#### Why it is correct

Suppose a ≠ b and a is at least as deep as b. Then b is not below a, because nodes below a are deeper than a. So the way from a to b leaves the part of the tree below a, and the only edge out of this part goes to the parent of a. This edge is on the way, so moving a over it and counting 1 is right. What remains is the way from the parent of a to b, which is one edge shorter. The same holds for b.

Each round makes the remaining way one edge shorter. When it has no edges, a = b, and `steps` is the full length.

#### Dry run

The search from node 1 gives:

| v | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| `parent` | 0 | 6 | 8 | 9 | 1 | 3 | 8 | 1 | 3 | 4 |
| `depth` | 0 | 4 | 2 | 4 | 1 | 3 | 2 | 1 | 3 | 5 |

The question `2 10`:

| Round | Depths of a and b | Who moves | a | b | `steps` |
|---|---|---|---|---|---|
| start | 4 and 5 | | 2 | 10 | 0 |
| 1 | 4 and 5 | b is deeper | 2 | 4 | 1 |
| 2 | 4 and 4 | equal, so a | 6 | 4 | 2 |
| 3 | 3 and 4 | b is deeper | 6 | 9 | 3 |
| 4 | 3 and 3 | equal, so a | 3 | 9 | 4 |
| 5 | 2 and 3 | b is deeper | 3 | 3 | 5, print `5` |

The other questions take 6, 3 and 0 rounds and print `6`, `3` and `0`.

#### Java code

```java title="Approach 2: hang up the tree and walk up from both sides (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] head = new int[n + 1], after = new int[2 * n], to = new int[2 * n];
        for (int e = 2; e < 2 * n; e += 2) {                // each edge is stored in both directions
            int a = next(in), b = next(in);
            to[e] = b;
            after[e] = head[a];
            head[a] = e;
            to[e + 1] = a;
            after[e + 1] = head[b];
            head[b] = e + 1;
        }

        int[] parent = new int[n + 1], depth = new int[n + 1], queue = new int[n];
        int count = 0;
        queue[count++] = 1;                                 // node 1 is the root, its parent is 0
        for (int i = 0; i < count; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = after[e]) {
                if (to[e] == parent[v]) continue;           // that is the way back up
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                queue[count++] = to[e];
            }
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) out.append(climb(parent, depth, next(in), next(in))).append('\n');
        System.out.print(out);
    }

    /** Moves the deeper of the two nodes up until they meet, and counts the steps. */
    static int climb(int[] parent, int[] depth, int a, int b) {
        int steps = 0;
        while (a != b) {
            if (depth[a] >= depth[b]) a = parent[a];
            else b = parent[b];
            steps++;
        }
        return steps;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The search from the root is a loop with a queue. A recursive search would be 200,000 calls deep if the tree is one long line, and that can overflow the call stack of Java.

#### Time complexity

**O(n + q · h)**, where h is the largest depth. A question takes exactly as many rounds as its answer is large. In flat trees that is little. If the tree is one line, the answer can be n − 1, and all questions together can take up to 4 · 10^10 rounds.

#### Space complexity

**O(n)** for the edges, the parents and the depths.

#### The bridge to the next approach

> "I count every edge of the way, one by one. But depths are already counted edges: the depth of 2 is 4, so there are 4 edges from 2 up to the root. The way to the meeting point is the beginning of that. If I know where they meet, I subtract, and I don't have to count. So the question becomes: where do they meet? For this there's a fast method from the company problems."

### Approach 3: Three depths and a fast search for the meeting point (recommended)

#### What I say out loud

> "Let c be the node where the two ways up meet. From a to c there are depth of a minus depth of c edges, and from b to c it's depth of b minus depth of c. So the distance is depth a plus depth b minus two times depth c. I find c with a table of jumps of length 1, 2, 4 and so on."

#### Intuition

The node c is the **lowest common ancestor** of a and b, short LCA: the deepest node that lies on both ways to the root. Look at the two ways to the root for 2 and 10.

```text
depth      5     4     3     2     1     0
from 2           2     6    (3)    8     1        4 edges
from 10   10     4     9    (3)    8     1        5 edges
                             |___________|
                             both ways: 2 edges, counted twice

distance = 4 + 5 - 2 * 2 = 5
```

The sum of the two depths counts the edges from c up to the root twice, and none of them belongs to the way between a and b. So I subtract them twice.

**How to find c, in short.** [[cses-company-queries-ii|Company Queries II]] derives this step by step. `up[j][v]` is the node 2^j steps above v, or 0 if there is none. Row 0 is the parent, and each further row is the row before, used twice. First the deeper node jumps up to the depth of the other one, with one jump for each binary digit 1 of the difference. Then both jump together, from the longest jump to the shortest, but only if they land on different nodes. In the end they stand directly below c.

What is new here is only the preparation: the parents are not in the input. The BFS from node 1 finds them.

#### Algorithm

1. Store the edges in both directions.
2. BFS from node 1: fill `depth` and `up[0]`, the parents.
3. Fill the other 17 rows of `up`.
4. For each question, find the lowest common ancestor c, and print `depth[a] + depth[b] - 2 * depth[c]`.

#### Why it is correct

**The formula:** the way from a up to c and the way from b up to c have only the node c in common. If they had a lower node in common, this node would be a deeper common ancestor. So the two parts together form a way without repetition from a to b. In a tree there is only one such way. Its length is (depth a − depth c) + (depth b − depth c).

**Special cases need no extra code.** If a is an ancestor of b, then c = a, and the formula gives depth b − depth a. If a = b, it gives 0. If the ways meet only at the root, the depth of c is 0, and the distance is the sum of the depths.

**The root does not matter.** With another root the depths and the node c are different. But for each root the formula gives the length of the only way from a to b.

**18 rows are enough,** because a depth is at most 199,999, and this is smaller than 2^18.

**The 30-second version to say to the interviewer:**

> "I hang up the tree at node 1. One search gives the depth and the parent of each node. The way between a and b goes up to their lowest common ancestor and down again. So its length is the sum of both depths, minus twice the depth of the ancestor, because the part above it was counted twice. To find the ancestor, I store for each node the nodes 1, 2, 4, 8 steps above. I bring both nodes to the same depth and then up together, longest jumps first. That's at most 36 looks for a question."

#### Dry run

The table. Row 3 and all later rows are 0.

| v | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| `depth` | 0 | 4 | 2 | 4 | 1 | 3 | 2 | 1 | 3 | 5 |
| j = 0, length 1 | 0 | 6 | 8 | 9 | 1 | 3 | 8 | 1 | 3 | 4 |
| j = 1, length 2 | 0 | 3 | 1 | 3 | 0 | 8 | 1 | 0 | 8 | 9 |
| j = 2, length 4 | 0 | 1 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 8 |

| Question | To the same depth | Together | c | Distance |
|---|---|---|---|---|
| `2 10` | 10 is deeper by 1: 10 → 4 | length 4: 1 and 1, no. Length 2: 3 and 3, no. Length 1: 9 and 6, jump | 3 | 4 + 5 − 2 · 2 = `5` |
| `5 10` | 10 is deeper by 4: 10 → 8 | 8 and 5 have the same parent, no jump | 1 | 1 + 5 − 2 · 0 = `6` |
| `8 4` | 4 is deeper by 3: 4 → 9 → 8 | both are 8 | 8 | 1 + 4 − 2 · 1 = `3` |
| `7 7` | equal | both are 7 | 7 | 2 + 2 − 2 · 2 = `0` |

In the question `2 10` the jump of length 1 is made last, and it lands on 9 and 6. Their parent is 3.

#### Java code

```java title="Approach 3: three depths and a fast search for the meeting point (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any depth

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] head = new int[n + 1], after = new int[2 * n], to = new int[2 * n];
        for (int e = 2; e < 2 * n; e += 2) {                // each edge is stored in both directions
            int a = next(in), b = next(in);
            to[e] = b;
            after[e] = head[a];
            head[a] = e;
            to[e + 1] = a;
            after[e + 1] = head[b];
            head[b] = e + 1;
        }

        int[][] up = new int[LEVELS][n + 1];                // up[j][v] = the node 2^j steps above v, 0 = none
        int[] parent = up[0], depth = new int[n + 1], queue = new int[n];
        int count = 0;
        queue[count++] = 1;                                 // node 1 is the root, its parent is 0
        for (int i = 0; i < count; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = after[e]) {
                if (to[e] == parent[v]) continue;           // that is the way back up
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                queue[count++] = to[e];
            }
        }
        for (int j = 1; j < LEVELS; j++) {
            for (int v = 1; v <= n; v++) up[j][v] = up[j - 1][up[j - 1][v]];
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in);
            int distance = depth[a] + depth[b] - 2 * depth[meeting(up, depth, a, b)];
            out.append(distance).append('\n');
        }
        System.out.print(out);
    }

    /** The lowest common ancestor of a and b: the highest node of the path between them. */
    static int meeting(int[][] up, int[] depth, int a, int b) {
        if (depth[a] < depth[b]) {
            int t = a;                                      // from now on a is the deeper one
            a = b;
            b = t;
        }
        int gap = depth[a] - depth[b];
        for (int j = 0; j < LEVELS; j++) {
            if ((gap & (1 << j)) != 0) a = up[j][a];        // bring a to the level of b
        }
        if (a == b) return a;                               // b was above a, or a itself
        for (int j = LEVELS - 1; j >= 0; j--) {
            if (up[j][a] != up[j][b]) {                     // still different: safe to jump
                a = up[j][a];
                b = up[j][b];
            }
        }
        return up[0][a];                                    // one level above the last difference
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) · log n).** The BFS looks at each of the 2 · (n − 1) entries once. The table has 18 · 200,000 = 3.6 million entries with two reads each. A question takes at most 36 rounds, which is 7.2 million for all of them. At a rough 10^8 simple steps per second, this fits well into one second.

#### Space complexity

**O(n · log n)**: about 14.4 MB for the table, and a few arrays of size n or 2n for the tree.

#### The bridge to the next approach

> "This is what I'd write. But look at the formula again: I search for the node c, and then I use only its depth. The node itself is not needed. If I can get this depth directly, as the smallest number in some range of an array, a question takes constant time."

### Alternative: Read the depth of the meeting point from an array

#### What I say out loud

> "I walk through the tree with a depth-first search and number the nodes in the order in which I come to them. For each node I write down the depth of its parent. The smallest of these numbers, from directly behind a up to b, is the depth of the meeting point."

#### Intuition

Imagine the walk from a to b in this order. To leave the branch of a and reach the branch of b, it has to enter the branch of b from c. The first node of this branch has the parent c. Its number is the depth of c, and nothing in between is higher up.

```text
place            0   1   2   3   4   5   6   7   8   9
node             1   5   8   3   6   2   9   4  10   7
depth of
the parent       0   0   0   1   2   3  [2   3   4]  1
                                     a           b

question 2 10:  smallest value 2, distance = 4 + 5 - 2 * 2 = 5
```

The smallest value stands at node 9, the first node of the branch in which 10 lies. Its parent is 3, with depth 2.

For the smallest value of a range I use a sparse table: `low[j][i]` is the minimum of the 2^j values from place i on. Two overlapping blocks cover any range. [[cses-company-queries-ii|Company Queries II]] uses the same idea, but stores the place of the parent, since it has to print the node. Here the depth is enough. See also the lesson [[a12-sparse-tables|Sparse Tables]].

#### Algorithm

1. Store the edges. Walk through the tree from node 1 with a stack. Give each node the next place, and write the depth of its parent into `low[0]`. For the root this value is 0 and never read.
2. Fill `low[j]` with the minimum of two blocks from `low[j - 1]`.
3. For a question with a = b, print 0.
4. Otherwise take the range from the smaller place plus 1 to the larger place. Its minimum, taken from two blocks, is the depth of the meeting point. Use the formula from Approach 3.

#### Why it is correct

Let a have the smaller place, and let c be the lowest common ancestor. In a depth-first order, all nodes of the part below c, with c first, stand in one block.

- Each node in the range is below c: it stands behind a and not behind b, so it is in the block, and it is not c itself. Its parent is c or a node below c, so no value is smaller than the depth of c.
- The child of c on the way to b is in the range: it stands not behind b, and behind a, because a is c itself or belongs to a branch that was finished before. Its value is the depth of c.

So the minimum is exactly the depth of c.

#### Dry run

| Question | Places | Range | Values | Smallest | Distance |
|---|---|---|---|---|---|
| `2 10` | 5 and 8 | 6 to 8 | 2, 3, 4 | 2 | 4 + 5 − 4 = `5` |
| `5 10` | 1 and 8 | 2 to 8 | 0, 1, 2, 3, 2, 3, 4 | 0 | 1 + 5 − 0 = `6` |
| `8 4` | 2 and 7 | 3 to 7 | 1, 2, 3, 2, 3 | 1 | 1 + 4 − 2 = `3` |
| `7 7` | the same | | | | `0` |

For `5 10`, the range has 7 places. The largest block length that fits is 4. So the program reads the blocks from 2 to 5 and from 5 to 8, with the minimums 0 and 2.

#### Java code

```java title="Alternative: read the depth of the meeting point from an array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any n

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] head = new int[n + 1], after = new int[2 * n], to = new int[2 * n];
        for (int e = 2; e < 2 * n; e += 2) {                // each edge is stored in both directions
            int a = next(in), b = next(in);
            to[e] = b;
            after[e] = head[a];
            head[a] = e;
            to[e + 1] = a;
            after[e + 1] = head[b];
            head[b] = e + 1;
        }

        int[] parent = new int[n + 1], depth = new int[n + 1], place = new int[n + 1], stack = new int[n];
        int[][] low = new int[LEVELS][n];                   // low[j][i] = smallest value in 2^j places from i on
        int size = 0, count = 0;
        stack[size++] = 1;
        while (size > 0) {
            int v = stack[--size];
            place[v] = count;                               // v is number `count` in the order of the walk
            low[0][count++] = depth[parent[v]];             // the depth of the parent of v
            for (int e = head[v]; e != 0; e = after[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                stack[size++] = to[e];
            }
        }
        for (int j = 1; j < LEVELS; j++) {
            for (int i = 0; i + (1 << j) <= n; i++) {
                low[j][i] = Math.min(low[j - 1][i], low[j - 1][i + (1 << (j - 1))]);
            }
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), distance = 0;
            if (a != b) {
                int from = Math.min(place[a], place[b]) + 1, last = Math.max(place[a], place[b]);
                int j = 31 - Integer.numberOfLeadingZeros(last - from + 1);      // largest 2^j that fits
                int highest = Math.min(low[j][from], low[j][last - (1 << j) + 1]);
                distance = depth[a] + depth[b] - 2 * highest;
            }
            out.append(distance).append('\n');
        }
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · log n + q).** The table has at most 18 · n entries, and each question needs two looks into it.

#### Space complexity

**O(n · log n)**, about 14.4 MB for the table.

## 5. Comparison table

n = number of nodes, q = number of questions, h = largest depth if node 1 is the root, at most n − 1. No approach depends on chance. The time columns differ where flat trees are easier than deep ones.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. A search for each question | O(n · q) | O(n · q) | O(n) |
| 2. Walk up from both sides | O(n + q · h), fast in flat trees | O(n · q) | O(n) |
| 3. Three depths, jumps to the meeting point | O((n + q) · log n) | O((n + q) · log n) | O(n · log n), about 14.4 MB |
| Alternative: depth from an array | O(n · log n + q) | O(n · log n + q) | O(n · log n), about 14.4 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. A search for each question | Works in any graph, not only in trees | Visits up to the whole tree each time | One question, or a graph with circles |
| 2. Walk up from both sides | Short, and it can print the way itself | As many rounds as the way is long | Flat trees, or if the way has to be printed |
| 3. Three depths and jumps | Fast in every tree; finds the meeting point too | 18 numbers for each node | The answer in an interview |
| Alternative: depth from an array | Two looks for a question | A longer proof; doesn't tell which node the meeting point is | Many more questions than nodes |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the formula first and draw the two ways to the root. The search for the common ancestor is a known building block, and you can write it as a separate method.

**Is it optimal?** Not in theory, because the alternative answers in O(1). For 200,000 questions, 36 short rounds each are no problem. Any program has to read n − 1 edges and q questions, so O(n + q) is a lower limit.

**When another one is better in practice:** the alternative, if there are many millions of questions. Approach 2, if the tree is known to be flat, such as a folder structure.

**Where to stop:** after Approach 3. If there is time, say that only the depth of the meeting point is used, and that this leads to the array version.

## 7. Interview script: code it and test it

### What I say while coding

> "The edges come without a direction, so each one gets two entries. The entries start at 2, because 0 means the end of a list."

> "Node 1 is the root. Its parent stays 0, and no node has the number 0."

> "In the search I skip the neighbour that is the parent. In a tree this is the only way back to a visited node, so I need no array for visited nodes."

> "`parent` is the same array as `up[0]`. The search fills the first row of the table."

> "`meeting` is the common ancestor search: same depth first, then together from long to short jumps."

> "The formula subtracts the depth of the meeting point twice, once for each side."

### Testing out loud

**Example 1:** the depths are 0, 1, 1, 2, 2. `1 3`: 0 + 1 − 0 = 1. `2 5`: 5 jumps to 3, then 2 and 3 have the same parent 1. 1 + 2 − 0 = 3. `1 4`: 0 + 2 − 0 = 2. It prints `1`, `3`, `2`. Correct.

**A normal case, `2 10` in the big example:** the meeting point is 3 with depth 2. 4 + 5 − 4 = 5. Correct.

**One node, `1 1`:** the loop over the edges does not run, because `e < 2 * n` is 2 < 2. The BFS takes only node 1. It prints `0`. Correct.

**The same node twice, `7 7`:** the meeting point is 7 itself. 2 + 2 − 4 = 0. Correct.

**One node is the root, `1 10`:** the meeting point is 1. 0 + 5 − 0 = 5. Correct.

**One node on the way of the other one to the root, `8 4`:** 4 comes up to depth 1 and lands on 8. 1 + 4 − 2 = 3. Correct.

**The way goes through the root, `5 10`:** the meeting point is 1, and 1 + 5 = 6. Correct.

**One long line of 200,000 nodes:** my tests use one with the numbers in order and one with mixed numbers. In the ordered one, the distance between a and b is the difference of the two numbers. All 200,000 answers are right.

**Official tests:** the site stores 6 of the CSES tests, with n up to 10. All four programs pass them. The large cases come from my own tests with 200,000 nodes and 200,000 questions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | No lengths, no root, a = b |
| One search per question | 3 min | BFS and its cost |
| Hang up the tree | 6 min | Up and down, drawing with node 1 on top |
| The formula | 5 min | Which edges are counted twice |
| The meeting point | 7 min | Table, same depth, together |
| Code | 10 min | Edges, BFS, table, `meeting` |
| Test | 5 min | Root, one above the other, n = 1 |
| Challenges and follow-ups | 6 min | Choice of the root, lengths |

**Where the time should go:** into the code. There are four parts, and each one is short. Say what each part delivers before you write it: neighbours, parents and depths, jumps, meeting point.

**If you get stuck:**

1. If you have no idea beyond BFS, draw the tree with a root. The way "up, then down" is visible at once.
2. If you forget the formula, take a line 1, 2, 3 with the root 1. The distance from 2 to 3 is 1, the depths are 1 and 2. Which number do you have to subtract?
3. If the search for the meeting point doesn't work, use the walk from Approach 2. The rest of the program stays the same, and you can replace this part later.

## 9. Interviewer challenges

### About the root

#### You chose node 1 as the root. What if another node were better?

**What they are testing:** whether you know what depends on the root and what doesn't.

**How to reason:** which numbers change with another root? Does the answer change?

**What I say:** "The answer is the same for every root, because there's only one way between a and b. What changes are the depths and the meeting point. For the walk from Approach 2 it makes no difference at all: it takes as many rounds as the way has edges. For the jumps, a root in the middle could save one row of the table, since the depths would be at most half as large. That isn't worth an extra search."

**Nuance:** in some problems the root is part of the question, for example "how many nodes are below v". There you can't choose it.

#### Do you need the BFS? In the company problems you read the parents from the input.

**What they are testing:** whether you copy a solution without checking what it needs.

**How to reason:** does an input line `a b` say who is the parent?

**What I say:** "Yes, I need it. A line `a b` says only that they're neighbours. In my example the first edge is `5 1`, but 1 is the parent. Also, a parent can have a larger number: 8 is the parent of 3. So I can't go through the nodes in the order of their numbers either. The BFS gives me the parents, and the depth of a parent is always set before the depth of its children."

**Nuance:** I fill the table row by row after the search. If I wanted to fill it node by node, I'd have to follow the order of the queue, in which parents come first.

### About the formula

#### Is the formula still right if one node is above the other?

**What they are testing:** whether you check the special case with the formula, or add code for it.

**How to reason:** who is the common ancestor of a and b if a is on the way from b to the root?

**What I say:** "Then the common ancestor is a itself, because every node counts as its own ancestor. The formula gives depth a + depth b − 2 · depth a, so depth b − depth a. That's the length of a way that goes only downwards. For `8 4` it's 1 + 4 − 2 = 3. No extra code is needed, as long as the method `meeting` returns a in this case and not its parent."

**Nuance:** that is what the line `if (a == b) return a` is for. Without it, the ancestor would be one step too high, and the distance too large by 2: `8 4` gives 5, and `7 7` gives 2 (verified). If the ancestor is the root, the mistake can't be seen.

#### Could you group the questions by a, and run one BFS for each different a?

**What they are testing:** whether you can judge an improvement by its worst case.

**How to reason:** how many different nodes a can there be?

**What I say:** "That helps if only a few different nodes are asked about. With 200,000 questions, all of them can have a different a. Then it's one search per question again. So the worst case stays at 4 · 10^10 steps."

**Nuance:** if the questions name only a small group of nodes, say 20, one BFS for each of them is a very good solution. It also works in graphs that are not trees.

## 10. Follow-up questions the interviewer might ask

**"What if the edges have lengths?"**
Keep the depth in steps for the jumps. Add a second array with the length of the way from the root, computed in the same BFS. The formula uses the second array. The sums can be larger than an `int`, so use `long`. Time and space stay the same.

**"Does node c lie on the way from a to b?"**
Yes, exactly if distance(a, c) + distance(c, b) = distance(a, b). That is three questions, so O(log n).

**"Which node is k steps away from a, on the way to b?"**
Let m be the meeting point. If k is at most depth a − depth m, go up k steps from a. Otherwise go up from b by distance − k steps. Both are the jumps from [[cses-company-queries-i|Company Queries I]]. O(log n) for a question.

**"For each node, how far is the farthest other node?"**
That needs no pairs. Two searches find the ends of the longest way in the tree, and the farthest node is always one of these ends. O(n) for all nodes. That is [[cses-tree-distances-i|Tree Distances I]]. For the sum of all distances, see [[cses-tree-distances-ii|Tree Distances II]].

**"New leaves are added while questions are asked."**
A new node v with the neighbour p gets depth of p plus 1 and 18 entries in the table. No other node changes. O(log n) for a new leaf and for a question. The alternative with the array can't do this, since the places would move.

**"What if the graph has circles?"**
Then there can be several ways, and the formula is wrong. For a few questions, use one BFS each: O(n + m) with m edges. For all pairs in a small graph, use one BFS from each node, or the table method from [[cses-shortest-routes-ii|Shortest Routes II]] if the edges have lengths.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting the depth of the meeting point only once.** `2 10` in the big example gives `7` instead of `5` (verified). If the meeting point is the root, the mistake can't be seen, because its depth is 0.
- **Moving the node with the larger number.** In the company problems that was right, since a boss had a smaller number. Here `2 10` gives `9` instead of `5` (verified): 3 moves up to 8 although it is the meeting point.
- **Reading a line `a b` as "a is the parent of b".** The order of the two numbers means nothing.

### Implementation mistakes

> [!MISTAKE] Storing each edge in one direction only
> If only `a → b` is stored, the search from node 1 doesn't see the node 5 in the edge `5 1`. In the big example, `5 10` gives `5` instead of `6` (verified). The CSES example is still right, because there the parent is always the first number of the line.

- **Not skipping the parent in the search.** Then the root is put into the queue again. In the big example the queue overflows with an `ArrayIndexOutOfBoundsException` for index 10 (verified).
- **Entries that start at 0.** The number 0 is needed as the end of a list. With the first edge at the entries 0 and 1, one direction of this edge would be lost.
- **A recursive depth-first search.** In one long line it is 200,000 calls deep and can overflow the call stack.
- **`Scanner` for the input.** 800,000 numbers are too many for it within one second, together with everything else.

## 12. Pattern recognition

**The pattern:** choose a root, turn a question about two nodes into questions about ways to the root, and correct at the lowest common ancestor.

**Signals in the problem statement:**

- A tree without a root, given by its edges.
- Many questions about the way between two nodes: its length, its sum, its nodes.
- The tree does not change.
- A value that can be added up along a way, and subtracted again. Edge counts and lengths can be, a maximum can't.

**Related problems in this list:**

- [[cses-company-queries-ii|Company Queries II]]: the search for the meeting point, explained from the beginning.
- [[cses-company-queries-i|Company Queries I]]: the table of jumps.
- [[cses-counting-paths|Counting Paths]]: the same split of a way at its meeting point, used to count.
- [[cses-path-queries|Path Queries]]: sums of values from the root to a node, with changes.
- [[cses-tree-diameter|Tree Diameter]]: the largest of all distances, without any questions.

**Takeaway:** in a rooted tree, every way goes up and then down. Know the turning point, and depths do the rest.

## 13. 60-second revision card

**Key insight:** distance = depth of a + depth of b − 2 · depth of their lowest common ancestor. The part above the ancestor is counted twice, so it is subtracted twice.

**Invariant:** while both nodes jump together, they stay on the same depth and below the meeting point.

**Complexity:** O((n + q) · log n) time, O(n · log n) space with 18 rows, about 14.4 MB.

**Code skeleton:**

```java title="Distance Queries, compact"
import java.io.*;

public class Main {
    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in), count = 1;
        int[] head = new int[n + 1], after = new int[2 * n], to = new int[2 * n];
        for (int e = 2; e < 2 * n; e += 2) {
            to[e + 1] = next(in);
            to[e] = next(in);
            for (int i = e; i <= e + 1; i++) {              // entry i starts at the other end, to[i ^ 1]
                after[i] = head[to[i ^ 1]];
                head[to[i ^ 1]] = i;
            }
        }
        int[][] up = new int[18][n + 1];
        int[] depth = new int[n + 1], queue = new int[n];
        queue[0] = 1;
        for (int i = 0; i < count; i++) {
            int v = queue[i];
            for (int j = 1; j < 18; j++) up[j][v] = up[j - 1][up[j - 1][v]];
            for (int e = head[v]; e != 0; e = after[e]) {
                if (to[e] == up[0][v]) continue;
                up[0][to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                queue[count++] = to[e];
            }
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), sum = depth[a] + depth[b];
            for (int j = 17; j >= 0; j--) {
                if (depth[a] - depth[b] >= 1 << j) a = up[j][a];
                if (depth[b] - depth[a] >= 1 << j) b = up[j][b];
            }
            for (int j = 17; j >= 0; j--) {
                if (up[j][a] != up[j][b]) {
                    a = up[j][a];
                    b = up[j][b];
                }
            }
            out.append(sum - 2 * depth[a == b ? a : up[0][a]]).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Store each edge in both directions.
- Node numbers say nothing about who is above.
- Subtract the depth twice.
- Use a queue or a stack, not recursion.

**What to say in one breath:** "I root the tree at node 1. One BFS gives parents and depths. The way from a to b goes up to the lowest common ancestor and down again, so its length is the two depths minus twice the depth of the ancestor. I find the ancestor with jumps of length 1, 2, 4 and so on: first to the same depth, then together, longest jumps first, as long as the nodes are different."
