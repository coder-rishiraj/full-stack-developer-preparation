---
problemId: cses-path-queries-ii
title: Path Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/2134
difficulty: hard
patterns: [trees, heavy-light-decomposition, segment-tree, path-queries]
relatedLessons: [a12-segment-trees, a6-lca, a6-nary-trees, a8-bfs, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

You are given a **tree**: n nodes and n − 1 edges, with exactly one way between any two nodes. Each node has a value. Then q queries arrive, one after the other. There are two kinds:

- `1 s x`: the value of node s becomes x.
- `2 a b`: print the largest value on the path from a to b. Both ends belong to the path.

**Example 1** (the CSES example)

- Input: `5 3`, the values `2 4 1 3 3`, the edges `1 2`, `1 3`, `2 4`, `2 5`, then the queries `2 3 5`, `1 2 2`, `2 3 5`
- Output: `4 3`
- Why: the path from 3 to 5 is 3, 1, 2, 5 with the values 1, 2, 4, 3. The largest is 4. Then node 2 gets the value 2, and the largest value on the same path is 3.

**Example 2** (an extra example, used on the whole page)

- Input: `10 4`, the values `3 5 2 4 6 1 2 9 7 4`, the edges `1 2`, `1 3`, `2 4`, `2 5`, `4 6`, `4 7`, `3 8`, `6 9`, `5 10`, then the queries `2 10 7`, `1 5 1`, `2 10 7`, `2 9 8`
- Output: `6 5 9`
- Why: the path from 10 to 7 is 10, 5, 2, 4, 7 with the values 4, 6, 5, 4, 2. After node 5 drops from 6 to 1, the largest value is 5.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- 1 ≤ a, b, s ≤ n, and 1 ≤ v_i, x ≤ 10^9.
- The edges form a tree.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a hard problem. It is fine if you find only a part of the solution. Even a good first half is worth more than reading at once.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. Draw the tree of Example 2 and answer the four queries by hand.
3. Say a first solution. Which tree makes it slow? How many steps does it need for n = q = 200,000?
4. Now suppose the tree were a line. How would you answer the queries then?
5. Try to use your answer for the line on a tree that has branches.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> On a line, the question is about a stretch of an array: change one place, ask for the maximum of a stretch. There are well-known tools for that. Can you cut a tree into lines, so that every path uses only a few of them?

> [!HINT] Hint 2: the kind of tool you need
> Let each node continue its line into the child with the most nodes below it. Every other child starts a new line. Then think about how the number of nodes below you changes when you step from one line up into another. For each stretch of a line, use a segment tree.

> [!HINT] Hint 3: almost the whole plan
> Count the nodes of each subtree. Put the nodes of each line next to each other into one array, top first, and build a segment tree for maxima over it. For a query, look at the two lines on which a and b stand. While they differ, take the line whose top node is deeper. Ask for the maximum from its top to your node, and go to the parent of the top. When both nodes are on the same line, ask for the stretch between them.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 6 5 9
- [ ] A tree with one node works, and so does a query with a = b
- [ ] A line of 200,000 nodes neither crashes nor takes longer than a second
- [ ] I can say how many steps one question needs at most, and why
- [ ] A change of one value costs about 18 steps, not n

## 3. Interview script: understand the problem (≈5 min)

**Me:** I have a tree with values at the nodes. Queries either change one value or ask for the maximum on a path. Are both ends of the path included?

**Interviewer:** Yes. And a and b can be the same node.

**Me:** Then the answer is the value of that node. Do I get all queries at the start, or one by one?

**Interviewer:** You read them all from the input. Why do you ask?

**Me:** If I know the future, I could handle them in another order. But a method that answers them one by one is more useful, so I'll try that first. Can the tree itself change?

**Interviewer:** No. Only the values.

**Me:** Good. So I may do some heavy preparation on the shape of the tree, once. Let me do the first query of the example by hand.

```mermaid title="Example 2: node, value, and the path from 10 to 7"
flowchart TD
    N1["1: value 3"] --> N2["2: value 5"]
    N1 --> N3["3: value 2"]
    N2 ==> N4["4: value 4"]
    N2 ==> N5["5: value 6"]
    N4 --> N6["6: value 1"]
    N4 ==> N7["7: value 2"]
    N3 --> N8["8: value 9"]
    N6 --> N9["9: value 7"]
    N5 ==> N10["10: value 4"]
```

**Me:** The path, drawn with thick lines, goes up from 10 over 5 to node 2, and down over 4 to 7. The values are 4, 6, 5, 4, 2, so the answer is 6. Every path has this form when the tree hangs from a root: up to a meeting point, then down.

**Interviewer:** And if I change node 5 to 1?

**Me:** Then the largest is 5. This shows why a maximum is unpleasant. When the largest value disappears, the old answer doesn't tell me the new one. With a sum, I could subtract the old value. With a maximum I can't.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | Steps proportional to n for each query give up to 4 · 10^10 steps. I need something close to log n for both kinds of query. |
| Values from 1 to 10^9 | They fit into an `int`. No value is 0 or negative, so 0 can stand for "nothing seen yet". |
| The input is a tree | There is exactly one path between a and b. |
| Time limit 1 s | Up to 1.2 million numbers must be read, so I need fast input and one output at the end. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both ends count, and a = b is allowed | The stretch of one node must work. |
| Only values change, never edges | I can prepare the shape of the tree once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All answers on one line, separated by spaces | The CSES example prints them like this. |
| The numbers of the nodes say nothing about parent and child | The statement does not promise it. A parent can have a larger number than its child. |
| The tree can be one long line | The statement does not rule it out. So I avoid recursion over the tree. |

### Edge cases I will keep in mind

- One node, with a query, a change, and the query again: `5 9` for the values 5 and 9.
- No question at all: the output is empty.
- Two nodes, one with the largest value 10^9.
- A star, with a query between two leaves and a query with a = b.
- A line, asked in both directions.
- A parent with a larger number than its child: the edges `1 3` and `3 2`.
- The largest input, with trees of different shapes.

## 4. Think out loud: from first idea to best solution

> "Walking along the path is right but too slow on a long line. A jump table makes the questions fast, but then one change touches a huge part of the table. On a line I'd know what to do: a segment tree does both in log n. So I try to turn the tree into lines. The right cut follows the child with the largest subtree. Then a path changes lines only about log n times. Each piece of a line is a stretch in one array, and the segment tree answers it."

All programs hang the tree up at node 1. A node's **parent** is its neighbour on the way to node 1, its **depth** is the number of steps to node 1, and its **subtree** is the node with everything below it. If these words are new, start with [[cses-subordinates|Subordinates]].

The tree is stored in three arrays. Each edge a–b becomes two links, a → b and b → a, with the numbers 1, 2, 3, … `to[link]` is the node where the link leads. `head[v]` is the newest link of node v, and `next[link]` is the link of the same node before it, or 0 at the end. A **breadth-first search** (BFS, see [[a8-bfs|BFS]]) from node 1 visits the nodes level by level. It gives a list `order` in which every parent stands before its children.

### Approach 1: Walk along the path (too slow)

#### What I say out loud

> "I store the parent and the depth of each node. For a question, I have two fingers, one on a and one on b. The deeper one steps up. When they meet, I've seen the whole path. A change is one write."

#### Intuition

The two ways from a and b up to the root have a common upper part. The first common node is called the **lowest common ancestor** of a and b. The path goes from a up to it and down to b. If always the deeper finger moves, no finger can pass the meeting node. [[cses-company-queries-ii|Company Queries II]] explains this node in detail.

```text
query 10, 7       finger a: 10 -> 5 -> 2
                  finger b:  7 ------> 4 -> 2      they meet at 2
```

Notice that each finger visits only nodes of the path. So nothing foreign gets into the maximum.

#### Algorithm

1. Read the tree. Compute `parent` and `depth` with a BFS from node 1.
2. For `1 s x`, write x to `value[s]`.
3. For `2 a b`: start with the larger one of the two values. While a and b differ, replace the deeper one by its parent and take the new value into the maximum.

#### Why it is correct

- **All nodes of the path are seen:** a finger moves one edge at a time and never skips a node.
- **No other nodes are seen:** no finger ever goes above the meeting node m. If one finger stands on m and the other one is still below m, the finger on m has the smaller depth, so it waits. If both have the same depth but stand on different nodes, neither of them is m, and either may move.
- **It ends:** each step makes the sum of the two depths smaller.

#### Dry run

Example 2, first question: `2 10 7`. The values are 4 and 2, so `best` starts with 4.

| Step | Finger a (depth) | Finger b (depth) | Which one moves | `best` after |
|---|---|---|---|---|
| start | 10 (3) | 7 (3) | | 4 |
| 1 | 5 (2) | 7 (3) | equal depth: a | 6 |
| 2 | 5 (2) | 4 (2) | b is deeper | 6 |
| 3 | 2 (1) | 4 (2) | equal depth: a | 6 |
| 4 | 2 (1) | 2 (1) | b is deeper | 6 |

Then `1 5 1` writes 1 for node 5. The same walk now gives 4, 4, 5, 5. The last question, `2 9 8`, goes 9, 6, 4, 2, 1 on one side and 8, 3, 1 on the other. It finds 9 at node 8. The program prints `6 5 9`.

#### Java code

```java title="Approach 1: walk along the path (only for small depth)"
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
        int n = read(), q = read();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = read();
        readTree(n);
        parentsFirst(n);

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(), a = read(), b = read();
            if (type == 1) value[a] = b;                    // b is the new value
            else out.append(walkMax(a, b, value)).append(' ');
        }
        System.out.println(out);
    }

    /** The largest value on the path: the deeper node steps up until both meet. */
    static int walkMax(int a, int b, int[] value) {
        int best = Math.max(value[a], value[b]);
        while (a != b) {
            if (depth[a] >= depth[b]) {
                a = parent[a];
                best = Math.max(best, value[a]);
            } else {
                b = parent[b];
                best = Math.max(best, value[b]);
            }
        }
        return best;
    }

    /** BFS from node 1. Returns the nodes with every parent before its children; fills parent and depth. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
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

    /** Reads one number. */
    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }
}
```

#### Time complexity

**O(n + q · h)**, where h is the depth of the tree, the largest number of steps from a node to the root. A change is O(1). For a line, h is n − 1, so the worst case is **O(n + q · n)**. With n = q = 200,000 that is up to 4 · 10^10 steps, several minutes at a rough 10^8 simple steps per second.

For a tree that is not deep, this approach is fine. A binary tree with 200,000 nodes has h = 17.

#### Space complexity

**O(n)**: about 5n places for the links, and four arrays with one place per node.

#### The bridge to the next approach

> "The problem is the number of small steps. When I walk up a long line again and again, I see the same nodes each time. Can I store the maximum of many steps at once? If I know the maximum of the next 1, 2, 4, 8, … nodes above each node, a long way is made of a few such pieces."

### Approach 2: Jump tables for the maximum (changes are too slow)

#### What I say out loud

> "For each node and each power of two, I store where I land after so many steps up, and the largest value on the way. A question then takes about log n jumps. The changes are the problem. One value is part of very many of these stored maxima."

#### Intuition

This is **binary lifting**, explained in [[cses-company-queries-i|Company Queries I]]. Each number of steps is a sum of powers of two, for example 13 = 8 + 4 + 1. So three jumps replace 13 steps.

`jump[k][v]` is the node 2^k steps above v. `best[k][v]` is the maximum over the 2^k nodes that start with v and go up. The node where the jump lands is not included. This makes two jumps fit together without a gap:

```text
          best[1][9] = 7        best[1][4] = 5
        +-----------------+   +----------------+
          9 (7)    6 (1)        4 (4)    2 (5)      1 (3)
        +--------------------------------------+
                    best[2][9] = max(7, 5) = 7
```

Notice that `best[2][9]` consists of two halves: the one that starts at 9, and the one that starts where the first jump lands, at `jump[1][9] = 4`.

#### Algorithm

1. `jump[0]` is the parent, `best[0]` is the value. For k = 1, 2, …: combine two jumps of half the length.
2. For `1 s x`: write the value, and compute all rows of `best` again from k = 1.
3. For `2 a b`: lift the deeper node until both have the same depth. If they are different nodes, go from large jumps to small ones, and jump with both whenever the targets differ. Then both stand directly below the meeting node. Take their values and the value of the parent.

#### Why it is correct

- **One entry:** the 2^k nodes from v upwards are the 2^(k−1) nodes from v and the 2^(k−1) nodes from `jump[k - 1][v]`. So the maximum of both halves is right. Above the root there is the place 0 with the value 0, which is smaller than every real value.
- **One question:** each jump adds the maximum of exactly the nodes that it leaves behind. The jumps are taken only as long as the nodes stay below the meeting node or reach the same depth. So no node outside the path gets in.
- **Changes:** all rows depend only on the row below them, so rebuilding them in order gives the right values.

#### Dry run

Example 2. n = 10, so there are 4 rows. First the table before any query:

| Node v | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| `jump[0]` | 0 | 1 | 1 | 2 | 2 | 4 | 4 | 3 | 6 | 5 |
| `jump[1]` | 0 | 0 | 0 | 1 | 1 | 2 | 2 | 1 | 4 | 2 |
| `jump[2]` | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| `best[0]` | 3 | 5 | 2 | 4 | 6 | 1 | 2 | 9 | 7 | 4 |
| `best[1]` | 3 | 5 | 3 | 5 | 6 | 4 | 4 | 9 | 7 | 6 |
| `best[2]` | 3 | 5 | 3 | 5 | 6 | 5 | 5 | 9 | 7 | 6 |

The row `jump[3]` contains only zeros, and `best[3]` is equal to `best[2]`.

| Query | Jumps | a, b at the end | Maximum |
|---|---|---|---|
| `2 10 7` | same depth; k = 1 leads to 2 and 2, so no jump; k = 0 leads to 5 and 4: take 4 and 2 | 5, 4 | max(4, 2, then 6, 4, then 5) = 6 |
| `1 5 1` | `best` is rebuilt; `best[0][5]`, `best[1][5]`, `best[1][10]`, `best[2][5]`, `best[2][10]` and row 3 change | | |
| `2 10 7` | the same jumps | 5, 4 | max(4, 2, then 1, 4, then 5) = 5 |
| `2 9 8` | lift 9 by 2 nodes to 4: take 7; then k = 0 leads to 2 and 3: take 4 and 9 | 2, 3 | max(7, 4, 9, then 5, 2, then 3) = 9 |

It prints `6 5 9`.

#### Java code

```java title="Approach 2: jump tables for the maximum (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;
    static int levels;                                      // 2^levels > n
    static int[][] jump;                                    // jump[k][v] = 2^k steps up from v, 0 = above the root
    static int[][] best;                                    // best[k][v] = max of the 2^k nodes from v upwards

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), q = read();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = read();
        readTree(n);
        parentsFirst(n);
        levels = 1;
        while ((1 << levels) <= n) levels++;
        jump = new int[levels][n + 1];
        best = new int[levels][n + 1];
        jump[0] = parent;
        best[0] = value;
        for (int k = 1; k < levels; k++) {
            for (int v = 1; v <= n; v++) jump[k][v] = jump[k - 1][jump[k - 1][v]];
        }
        rebuildBest(n);

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(), a = read(), b = read();
            if (type == 1) {
                value[a] = b;                               // b is the new value
                rebuildBest(n);
            } else {
                out.append(jumpMax(a, b)).append(' ');
            }
        }
        System.out.println(out);
    }

    /** Fills best again, from short jumps to long ones. */
    static void rebuildBest(int n) {
        for (int k = 1; k < levels; k++) {
            for (int v = 1; v <= n; v++) {
                best[k][v] = Math.max(best[k - 1][v], best[k - 1][jump[k - 1][v]]);
            }
        }
    }

    /** The largest value on the path between a and b. */
    static int jumpMax(int a, int b) {
        int max = 0;
        if (depth[a] < depth[b]) {
            int t = a;
            a = b;
            b = t;
        }
        for (int k = levels - 1; k >= 0; k--) {             // lift a to the depth of b
            if (depth[a] - depth[b] >= 1 << k) {
                max = Math.max(max, best[k][a]);
                a = jump[k][a];
            }
        }
        if (a == b) return Math.max(max, best[0][a]);
        for (int k = levels - 1; k >= 0; k--) {             // lift both, but stay below the meeting node
            if (jump[k][a] != jump[k][b]) {
                max = Math.max(max, Math.max(best[k][a], best[k][b]));
                a = jump[k][a];
                b = jump[k][b];
            }
        }
        max = Math.max(max, Math.max(best[0][a], best[0][b]));
        return Math.max(max, best[0][parent[a]]);
    }

    /** BFS from node 1. Returns the nodes with every parent before its children; fills parent and depth. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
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

    /** Reads one number. */
    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }
}
```

#### Time complexity

**O(n log n + c · n log n + (q − c) · log n)**, where c is the number of changes. A question needs at most two rounds over the 18 rows. A change computes 17 rows with 200,000 entries again, about 3.4 million entries. With 200,000 changes that is about 7 · 10^11 entries. This is even slower than Approach 1.

I could update only the entries that contain the changed node. But near the root of a long line, almost all nodes below have such an entry. So the worst case stays proportional to n.

#### Space complexity

**O(n log n)**: two tables with 18 rows of 200,001 `int` values each, about 29 MB for the largest n.

#### The bridge to the next approach

> "Now I have two opposite solutions. Approach 1 stores nothing extra, so changes are cheap and questions are slow. Approach 2 stores overlapping pieces, one for each node, so questions are cheap and changes are slow. I want pieces that don't overlap so much. On a line I'd put the nodes into an array, and each node would have one place. A tree isn't a line. But I can cut it into lines: at each node, one child continues the line, and the other children start new ones. Which child should continue? If a path crosses many lines, I've won nothing. So the cut must keep the number of crossings small for every path."

### Approach 3: Cut the tree into heavy chains, and scan the pieces (too slow for a long line)

#### What I say out loud

> "Each node continues its line into the child with the largest subtree. I call that the heavy child. All other children are light and start a new line. When I go up over a light edge, the subtree at least doubles. So I cross at most 17 light edges on the way to the root. I put each line into one common array as a block. For the moment, I find the maximum of a piece with a loop."

#### Intuition

This cut has a name: **heavy-light decomposition**. The words mean the following.

- The **heavy child** of a node is the child with the largest subtree. If there is a tie, any of the largest ones will do.
- The edge to the heavy child is a **heavy edge**. All other edges are **light edges**.
- A **chain** is a line of nodes that are connected by heavy edges. It starts at the root or below a light edge, and it ends at a leaf. Every node is in exactly one chain. A leaf that is a light child is a chain of its own.

```mermaid title="Example 2 with subtree sizes: thick = heavy edge, dotted = light edge"
flowchart TD
    N1["1: size 10"] ==> N2["2: size 7"]
    N1 -.-> N3["3: size 2"]
    N2 ==> N4["4: size 4"]
    N2 -.-> N5["5: size 2"]
    N4 ==> N6["6: size 2"]
    N4 -.-> N7["7: size 1"]
    N3 ==> N8["8: size 1"]
    N6 ==> N9["9: size 1"]
    N5 ==> N10["10: size 1"]
```

There are four chains: 1–2–4–6–9, 3–8, 5–10, and 7. Each dotted edge starts a new one.

**Why are there few light edges on a way up?** Suppose I stand at a light child c and go up to its parent p. The heavy child h of p has at least as many nodes in its subtree as c. Both subtrees are inside the subtree of p:

```text
            p              size[p] >= 1 + size[h] + size[c]
          // \                     >= 1 + 2 * size[c]
         h    c
      size >= size[c]      so the subtree more than doubles
```

A subtree starts with at least 1 node and can't get larger than n. After k light edges, it has more than 2^k nodes. Since 2^18 = 262,144 is larger than 200,000, k is at most 17. A path has two sides, so it crosses at most 34 light edges, whatever the tree looks like. This is the heart of the whole solution.

**One array for all chains.** The nodes of a chain get consecutive places, top first.

```text
position    0   1   2   3   4 |  5   6 |  7   8 |  9
node        1   2   4   6   9 |  3   8 |  5  10 |  7
value       3   5   4   1   7 |  2   9 |  6   4 |  2
            chain of 1        | of 3   | of 5   | of 7
```

Notice that going up inside a chain means going left in the array. So the way from a node to the top of its chain is one stretch without gaps.

#### Algorithm

1. BFS from node 1 for `order`, `parent` and `depth`.
2. Go backwards through `order`: add up the subtree sizes. The child with the largest size becomes `heavy[parent]`.
3. Go forwards through `order`. Each node that is not a heavy child starts a chain. Follow the heavy children from there. Give each node of the chain the same `top` and the next free `position`.
4. For `1 s x`, write x to `line[position[s]]`.
5. For `2 a b`: while `top[a]` and `top[b]` differ, take the node whose top is deeper. Scan from its top to the node, and continue with the parent of the top.
6. Now both are on the same chain. Scan the stretch between them.

#### Why it is correct

- **The right node moves:** let a be the node whose chain has the deeper top t, and let u be the top of b's chain. I claim that b is not in the subtree of t. Suppose it were. If u is also in the subtree of t, then u is deeper than t, but t was the deeper one. If u is above t, then the chain from u down to b passes through t, so t and b are on the same chain. But the chains are different. Both cases are impossible. So the meeting node lies strictly above t, and the whole piece from t to a belongs to the path.
- **Nothing is missing or foreign:** each piece is a stretch of the path, and the next one starts at the parent of the last node. In the end both nodes are on one chain, and one of them is above the other. The upper one is the meeting node, and the stretch between them is the rest of the path.
- **It ends:** each round moves one node up over a light edge.

#### Dry run

Example 2. First the backward loop with the sizes, then the chains.

| Node | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| subtree size | 10 | 7 | 2 | 4 | 2 | 2 | 1 | 1 | 1 | 1 |
| `heavy` | 2 | 4 | 8 | 6 | 10 | 9 | 0 | 0 | 0 | 0 |
| `top` | 1 | 1 | 3 | 1 | 5 | 1 | 7 | 3 | 1 | 5 |
| `position` | 0 | 1 | 5 | 2 | 7 | 3 | 9 | 6 | 4 | 8 |

In the code, `size[1]` stays 9, because the loop leaves out the root and never adds the root itself. Nobody reads it.

| Query | a, b | Tops (depth) | Scan | Then |
|---|---|---|---|---|
| `2 10 7` | 10, 7 | 5 (2), 7 (3) | places 9..9: 2 | 7 goes to its parent 4 |
| | 4, 10 | 1 (0), 5 (2) | places 7..8: 6, 4 | 10 goes to the parent of 5, which is 2 |
| | 2, 4 | 1, 1: the same | places 1..2: 5, 4 | answer 6 |
| `1 5 1` | | | write 1 to place 7 | |
| `2 10 7` | the same three pieces | | 2; then 1, 4; then 5, 4 | answer 5 |
| `2 9 8` | 9, 8 | 1 (0), 3 (1) | places 5..6: 2, 9 | 8 goes to the parent of 3, which is 1 |
| | 1, 9 | 1, 1: the same | places 0..4: 3, 5, 4, 1, 7 | answer 9 |

It prints `6 5 9`. Look at the first question again. Node 10 and node 7 have the same depth. What decides is the depth of the tops, 2 and 3.

#### Java code

```java title="Approach 3: heavy chains, and a scan for each piece"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;
    static int[] top;                                       // top[v] = the highest node of v's chain
    static int[] position;                                  // place of v in the array with all chains
    static int[] line;                                      // line[position[v]] = value of v

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), q = read();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = read();
        readTree(n);
        cutIntoChains(n);
        line = new int[n];
        for (int v = 1; v <= n; v++) line[position[v]] = value[v];

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(), a = read(), b = read();
            if (type == 1) line[position[a]] = b;           // b is the new value
            else out.append(pathMax(a, b)).append(' ');
        }
        System.out.println(out);
    }

    /** The largest value on the path: one piece of a chain after the other. */
    static int pathMax(int a, int b) {
        int best = 0;
        while (top[a] != top[b]) {                          // different chains
            if (depth[top[a]] < depth[top[b]]) {            // a = the node whose chain starts deeper
                int t = a;
                a = b;
                b = t;
            }
            best = Math.max(best, scan(position[top[a]], position[a]));
            a = parent[top[a]];                             // cross the light edge
        }
        int from = Math.min(position[a], position[b]), end = Math.max(position[a], position[b]);
        return Math.max(best, scan(from, end));
    }

    /** The largest value in line[from..end]. */
    static int scan(int from, int end) {
        int best = 0;
        for (int i = from; i <= end; i++) best = Math.max(best, line[i]);
        return best;
    }

    /** Cuts the tree into chains and gives the nodes of each chain consecutive positions, top first. */
    static void cutIntoChains(int n) {
        int[] order = parentsFirst(n);
        int[] size = new int[n + 1];                        // nodes in the subtree of v, with v itself
        int[] heavy = new int[n + 1];                       // the child with the largest subtree, 0 = none
        for (int i = n - 1; i > 0; i--) {                   // children before parents, without the root
            int node = order[i], up = parent[node];
            size[node]++;                                   // the node itself
            size[up] += size[node];
            if (size[node] > size[heavy[up]]) heavy[up] = node;
        }
        top = new int[n + 1];
        position = new int[n + 1];
        int free = 0;
        for (int start : order) {
            if (start == heavy[parent[start]]) continue;    // already inside a chain
            for (int node = start; node != 0; node = heavy[node]) {
                top[node] = start;
                position[node] = free++;
            }
        }
    }

    /** BFS from node 1. Returns the nodes with every parent before its children; fills parent and depth. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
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

    /** Reads one number. */
    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }
}
```

#### Time complexity

- **Preparation: O(n).** The BFS and the two loops handle each node and each link a fixed number of times. The inner loop over a chain visits each node once in total.
- **A change: O(1).**
- **A question: O(log n) pieces, but O(n) steps in the worst case**, because a piece can be long. For a line, there are only one or two chains, and the loop runs over a large part of the array.

So the worst case is **O(n + q · n)** again. On trees without long chains it is fast. On a line it does the same number of steps as Approach 1, only over neighbouring places of an array.

#### Space complexity

**O(n)**: the links, and nine arrays with one place per node.

#### The bridge to the next approach

> "Now each question is a few stretches of one array, and each change is one place of that array. 'Change one place, ask for the maximum of a stretch': this is exactly what a segment tree does in O(log n) for both. So I replace the scan and touch nothing else."

### Approach 4: Heavy chains with a segment tree (recommended)

#### What I say out loud

> "The chains stay as they are. On top of the array I build a segment tree for maxima. A change repairs one leaf and the blocks above it, that's 18 steps. A question asks one stretch per chain. With at most 34 light edges and about 2 log n steps per stretch, the bound is O(log² n). In practice it's far less, because most pieces are short."

#### Intuition

A **[[a12-segment-trees|segment tree]]** stores the maximum of blocks with 1, 2, 4, 8, … places. A stretch is put together from a few of these blocks, and each place belongs to only one block of each size.

```text
position     0    1    2    3    4    5    6    7    8    9
value        3    5    4    1    7    2    9    6    4    2
blocks of 2 [   5   ][   4   ][   7   ][   9   ][   4   ]
blocks of 4 [        5       ][        9       ][   4 ...
blocks of 8 [                 9                ][   4 ...
```

For the places 0 to 4, the program takes the single place 4 (value 7) and the block 0–3 (value 5). It does not need to look at 3, 5, 4 and 1 one by one.

The tree is stored in one array. `tree[1]` is the block with everything. The two halves of `tree[i]` are `tree[2 * i]` and `tree[2 * i + 1]`. The single places come last, starting at `tree[leaves]`, where `leaves` is a power of two that is at least n. So going up means dividing the index by 2.

**A question from the bottom up.** `left` is the first block of the stretch, `right` is the first block after it. If `left` is odd, it is the right half of its parent. The parent would start too early, so I take the block alone and move on. In the same way, if `right` is odd, the block before it is a left half whose parent would end too late. After that, both borders fit the parents, and I go up one level.

#### Algorithm

1. Compute the chains, `top` and `position`, as in Approach 3.
2. Put the values into the leaves by position. Fill the blocks from the end of the array to the beginning.
3. For `1 s x`: write the leaf of `position[s]`, then compute all blocks above it again.
4. For `2 a b`: go over the chains as in Approach 3, and ask the segment tree for each stretch.

#### Why it is correct

- **The pieces** are the same as in Approach 3. They cover the path and nothing else.
- **The blocks. Invariant:** after each query, every block contains the maximum of its two halves. A change makes only the blocks above one leaf wrong, and the loop repairs all of them from the bottom to the top.
- **A stretch. Invariant:** before each round, the maximum of the asked stretch is the larger one of `best` and the maximum of the blocks from `left` to `right - 1`. A block that is taken alone moves from the second part to the first. Going up a level puts pairs of blocks together. When `left` meets `right`, the second part is empty.

**The 30-second version to say to the interviewer:**

> "I follow the largest child at each node. That cuts the tree into chains. Whenever I leave a chain upwards, the subtree at least doubles, so I leave at most log n chains on the way to the root. Every chain is a block in one array, so a path is at most about 2 log n stretches, and a segment tree gives the maximum of each one. For the question I always move the node whose chain starts deeper, so I never jump over the meeting point. A change is one leaf in the segment tree."

#### Dry run

Example 2. n = 10, so `leaves` = 16. Place p is `tree[16 + p]`.

| Query | Stretch | Rounds (`left`, `right`) | Blocks taken | Maximum so far |
|---|---|---|---|---|
| `2 10 7` | 9..9, node 7 | (25, 26) | `tree[25]` = 2 | 2 |
| | 7..8, nodes 5 and 10 | (23, 25) | `tree[23]` = 6, `tree[24]` = 4 | 6 |
| | 1..2, nodes 2 and 4 | (17, 19) | `tree[17]` = 5, `tree[18]` = 4 | **6** |
| `1 5 1` | place 7 | leaf 23, then 11, 5, 2, 1 | `tree[11]` = max(9, 1) = 9 | |
| `2 10 7` | 9..9, 7..8, 1..2 | the same as above | 2; then 1 and 4; then 5 and 4 | **5** |
| `2 9 8` | 5..6, nodes 3 and 8 | (21, 23) | `tree[21]` = 2, `tree[22]` = 9 | 9 |
| | 0..4, the chain of 1 | (16, 21) | `tree[20]` = 7 | 9 |
| | | (8, 10) | none, both are even | 9 |
| | | (4, 5) | `tree[4]` = 5, the block 0–3 | **9** |

It prints `6 5 9`. In the change, the block above place 7 is still 9, because its other half, node 8, has the value 9. The code goes on to the top anyway.

#### Java code

```java title="Approach 4: heavy chains with a segment tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;
    static int[] top;                                       // top[v] = the highest node of v's chain
    static int[] position;                                  // place of v in the array with all chains
    static int leaves;                                      // the leaf of position p is tree[leaves + p]
    static int[] tree;                                      // tree[i] = max(tree[2i], tree[2i + 1])

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), q = read();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = read();
        readTree(n);
        cutIntoChains(n);
        leaves = 1;
        while (leaves < n) leaves *= 2;                     // unused leaves stay 0
        tree = new int[2 * leaves];
        for (int v = 1; v <= n; v++) tree[leaves + position[v]] = value[v];
        for (int i = leaves - 1; i >= 1; i--) tree[i] = Math.max(tree[2 * i], tree[2 * i + 1]);

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(), a = read(), b = read();
            if (type == 1) change(position[a], b);          // b is the new value
            else out.append(pathMax(a, b)).append(' ');
        }
        System.out.println(out);
    }

    /** The largest value on the path: one piece of a chain after the other. */
    static int pathMax(int a, int b) {
        int best = 0;
        while (top[a] != top[b]) {                          // different chains
            if (depth[top[a]] < depth[top[b]]) {            // a = the node whose chain starts deeper
                int t = a;
                a = b;
                b = t;
            }
            best = Math.max(best, rangeMax(position[top[a]], position[a]));
            a = parent[top[a]];                             // cross the light edge
        }
        int from = Math.min(position[a], position[b]), end = Math.max(position[a], position[b]);
        return Math.max(best, rangeMax(from, end));
    }

    /** Writes a new value at a position and repairs the maxima above it. */
    static void change(int at, int newValue) {
        int i = leaves + at;
        tree[i] = newValue;
        for (i /= 2; i >= 1; i /= 2) tree[i] = Math.max(tree[2 * i], tree[2 * i + 1]);
    }

    /** The largest value at the positions from..end, both included. */
    static int rangeMax(int from, int end) {
        int best = 0;
        int left = leaves + from, right = leaves + end + 1;                 // right is not included
        while (left < right) {
            if (left % 2 == 1) best = Math.max(best, tree[left++]);         // the parent block starts too early
            if (right % 2 == 1) best = Math.max(best, tree[--right]);       // the parent block ends too late
            left /= 2;
            right /= 2;
        }
        return best;
    }

    /** Cuts the tree into chains and gives the nodes of each chain consecutive positions, top first. */
    static void cutIntoChains(int n) {
        int[] order = parentsFirst(n);
        int[] size = new int[n + 1];                        // nodes in the subtree of v, with v itself
        int[] heavy = new int[n + 1];                       // the child with the largest subtree, 0 = none
        for (int i = n - 1; i > 0; i--) {                   // children before parents, without the root
            int node = order[i], up = parent[node];
            size[node]++;                                   // the node itself
            size[up] += size[node];
            if (size[node] > size[heavy[up]]) heavy[up] = node;
        }
        top = new int[n + 1];
        position = new int[n + 1];
        int free = 0;
        for (int start : order) {
            if (start == heavy[parent[start]]) continue;    // already inside a chain
            for (int node = start; node != 0; node = heavy[node]) {
                top[node] = start;
                position[node] = free++;
            }
        }
    }

    /** BFS from node 1. Returns the nodes with every parent before its children; fills parent and depth. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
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

    /** Reads one number. */
    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }
}
```

#### Time complexity

- **Preparation: O(n)** for the chains and for the blocks.
- **A change: O(log n)**, at most 18 blocks above the leaf.
- **A question: O(log² n) in the worst case.** There are O(log n) stretches. A stretch of length L needs about log₂ L rounds, since the distance between `left` and `right` halves each time.

In total **O(n + q · log² n)**. The square sounds worse than it is: many light edges force the chains to be short. I counted the rounds of `rangeMax` for n = 200,000 and 200,000 random questions. In the last column is the running time of the whole program, with the start of Java. It is the middle one of three runs with JDK 17 on my laptop, so take it as a rough value.

| Tree | Most light edges | Rounds per question, average | Rounds, maximum | Time |
|---|---|---|---|---|
| line, numbers shuffled | 1 | 22.5 | 34 | 0.14 s |
| star | 2 | 3.0 | 3 | 0.12 s |
| binary tree | 26 | 22.5 | 32 | 0.18 s |
| caterpillar (a line, each node with one leaf) | 3 | 21.5 | 33 | 0.14 s |
| random parents | 15 | 14.3 | 24 | 0.16 s |
| long chains that split again and again | 24 | 64.4 | 125 | 0.20 s |

I built the last tree against this method: a chain of about √m nodes for a subtree with m nodes, then two equal halves below it. Even there, 125 rounds is the most I saw. The judge's computer can be slower than mine, but there is a lot of room.

#### Space complexity

**O(n)**: about 5n places for the links, eight arrays with one place per node, and the segment tree with 2 · 262,144 places for the largest n. That is 2 MB for the tree and about 10 MB for everything else. There is no recursion.

#### The bridge to the next approach

> "This is what I'd hand in. If the interviewer asks whether the second logarithm can go away, the answer is yes. It comes from starting anew at the bottom of the segment tree for each chain. If each chain had its own search tree, and a node with a big light subtree sat near the top of it, then the steps of all chains together would add up to O(log n)."

### Alternative: A balanced search tree for each chain (one logarithm)

#### What I say out loud

> "Each chain gets its own binary search tree, ordered by position. I don't cut the chain in the middle of its nodes, but in the middle of its weight. The weight of a node counts the node and everything that hangs on its light edges. So a node through which many ways come up stands near the root of its search tree. Then a whole way to the root of the tree costs O(log n), not O(log² n)."

#### Intuition

In Example 2, the chain 1–2–4–6–9 has the weights 3, 3, 2, 1, 1. Node 1 counts itself and the subtree of 3. Node 2 counts itself and the subtree of 5. The total is 10, the size of the whole tree. The first node at which the weights from the left reach one half is node 2: 3 + 3 = 6 ≥ 5. It becomes the root of the search tree.

```text
chain         1    2    4    6    9          2          best = 7
weight        3    3    2    1    1        /   \
position      1    2    3    4    5       1     4       best = 7
                                                 \
                                                  6     best = 7
                                                   \
                                                    9   best = 7
```

Each node of a search tree stores in `best` the maximum of everything below it, itself included. Notice that the search tree looks lopsided. That is intended: only light things hang on the lower nodes, so few ways start there.

In this program the positions start with 1, so that 0 can mean "nothing".

#### Algorithm

1. Compute the chains as before, and the weight of each node: its subtree size minus the size of its heavy child.
2. `build` a search tree for each chain: the root is the first position where the weight from the left reaches at least half of the total. Do the same for the left and the right part.
3. For `1 s x`: write the value, and compute `best` again on the way up in the search tree of this chain.
4. For `2 a b`: as long as the tops differ, ask for the maximum from the start of the chain up to the node (`upTo`). This walks from the root of the search tree down to the node. Each time it goes right, it takes the node and its left part.
5. For the last chain, find the first search tree node that lies inside the stretch. Take it, then the part to its left with `startingAt`, and the part to its right with `upTo`.

#### Why it is correct

The pieces are those of Approach 3. In a search tree, all positions in the left part are smaller, and all in the right part are larger. When `upTo` stands at p and the goal is further right, p and its left part lie completely inside the stretch, so their maximum may be taken. When the goal is further left, p and its right part lie outside. `startingAt` is the mirror image.

**Why O(log n) in total:** go up from a node to the root of the whole tree, and count both kinds of steps.

- A step up inside a search tree at least doubles the total weight below me, because no side has more than half of the weight. The weight counts nodes of the original tree, and it never gets smaller when I cross a light edge. So there are at most 17 such steps **in all chains together**.
- There are at most 17 light edges.

#### Dry run

Example 2, positions from 1: nodes 1, 2, 4, 6, 9 have 1 to 5, nodes 3, 8 have 6 and 7, nodes 5, 10 have 8 and 9, and node 7 has 10.

| Query | Chain | Walk in the search tree | Maximum so far |
|---|---|---|---|
| `2 10 7` | 7 | at node 7 at once: 2 | 2 |
| | 5–10 | root is node 5: go right, take 6; at node 10: 4 | 6 |
| | 1–2–4–6–9, from 2 to 4 | root 2 is inside: 5; right part: node 4: 4 | **6** |
| `1 5 1` | 5–10 | node 5 is the root: `best` = max(1, 4) = 4 | |
| `2 10 7` | the same three | 2; then 1, 4; then 5, 4 | **5** |
| `2 9 8` | 3–8 | root is node 3: go right, take 2; at node 8: 9 | 9 |
| | 1–2–4–6–9, from 1 to 9 | root 2: 5; left part: 3; right part: 4, 1, 7 | **9** |

It prints `6 5 9`.

#### Java code

```java title="Alternative: a balanced search tree for each chain"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, depth;
    static int[] top;                                       // top[v] = the highest node of v's chain
    static int[] position;                                  // place of v in the array with all chains
    static int[] root;                                      // root[t] = root of the search tree of chain t
    static int[] value, best;                               // by position; best = max of the search subtree
    static int[] left, right, above;                        // the search trees, 0 = nothing

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), q = read();
        int[] given = new int[n + 1];
        for (int v = 1; v <= n; v++) given[v] = read();
        readTree(n);
        int[] weight = cutIntoChains(n);
        value = new int[n + 1];
        int[] last = new int[n + 1];                        // last[t] = last position of chain t
        for (int v = 1; v <= n; v++) {
            value[position[v]] = given[v];
            last[top[v]] = Math.max(last[top[v]], position[v]);
        }
        best = new int[n + 1];
        left = new int[n + 1];
        right = new int[n + 1];
        above = new int[n + 1];
        root = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            if (top[v] == v) root[v] = build(position[v], last[v], weight);
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(), a = read(), b = read();
            if (type == 1) change(position[a], b);          // b is the new value
            else out.append(pathMax(a, b)).append(' ');
        }
        System.out.println(out);
    }

    /** A search tree for the positions from..end. No side gets more than half of the weight. */
    static int build(int from, int end, int[] weight) {
        if (from > end) return 0;
        long total = 0;
        for (int p = from; p <= end; p++) total += weight[p];
        int middle = from;
        long before = weight[from];
        while (2 * before < total) before += weight[++middle];
        left[middle] = build(from, middle - 1, weight);
        right[middle] = build(middle + 1, end, weight);
        above[left[middle]] = middle;
        above[right[middle]] = middle;
        above[middle] = 0;
        renew(middle);
        return middle;
    }

    static void renew(int p) {
        best[p] = Math.max(value[p], Math.max(best[left[p]], best[right[p]]));
    }

    static void change(int p, int newValue) {
        value[p] = newValue;
        for (; p != 0; p = above[p]) renew(p);
    }

    /** The largest value on the path: the start of a chain again and again, then one piece in the middle. */
    static int pathMax(int a, int b) {
        int max = 0;
        while (top[a] != top[b]) {
            if (depth[top[a]] < depth[top[b]]) {
                int t = a;
                a = b;
                b = t;
            }
            max = Math.max(max, upTo(root[top[a]], position[a]));
            a = parent[top[a]];
        }
        int from = Math.min(position[a], position[b]), end = Math.max(position[a], position[b]);
        int p = root[top[a]];
        while (p < from || p > end) p = p < from ? right[p] : left[p];      // the first node inside
        max = Math.max(max, value[p]);
        if (from < p) max = Math.max(max, startingAt(left[p], from));
        if (end > p) max = Math.max(max, upTo(right[p], end));
        return max;
    }

    /** The largest value in the search tree of p at positions up to end. */
    static int upTo(int p, int end) {
        int max = 0;
        while (p != end) {
            if (p < end) {
                max = Math.max(max, Math.max(value[p], best[left[p]]));
                p = right[p];
            } else {
                p = left[p];
            }
        }
        return Math.max(max, Math.max(value[p], best[left[p]]));
    }

    /** The largest value in the search tree of p at positions from "from" on. */
    static int startingAt(int p, int from) {
        int max = 0;
        while (p != from) {
            if (p > from) {
                max = Math.max(max, Math.max(value[p], best[right[p]]));
                p = left[p];
            } else {
                p = right[p];
            }
        }
        return Math.max(max, Math.max(value[p], best[right[p]]));
    }

    /** Cuts the tree into chains and gives the nodes of each chain consecutive positions, top first. */
    static int[] cutIntoChains(int n) {
        int[] order = parentsFirst(n);
        int[] size = new int[n + 1];                        // nodes in the subtree of v, with v itself
        int[] heavy = new int[n + 1];                       // the child with the largest subtree, 0 = none
        for (int i = n - 1; i > 0; i--) {                   // children before parents, without the root
            int node = order[i], up = parent[node];
            size[node]++;                                   // the node itself
            size[up] += size[node];
            if (size[node] > size[heavy[up]]) heavy[up] = node;
        }
        size[1]++;                                          // the root was left out above
        top = new int[n + 1];
        position = new int[n + 1];
        int[] weight = new int[n + 1];                      // weight[p] = v and everything on its light edges
        int free = 1;                                       // position 0 means "nothing"
        for (int start : order) {
            if (start == heavy[parent[start]]) continue;    // already inside a chain
            for (int node = start; node != 0; node = heavy[node]) {
                top[node] = start;
                position[node] = free;
                weight[free++] = size[node] - size[heavy[node]];
            }
        }
        return weight;
    }

    /** BFS from node 1. Returns the nodes with every parent before its children; fills parent and depth. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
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

    /** Reads one number. */
    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Reads the n - 1 edges. Each edge becomes two links, one for each direction. */
    static void readTree(int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int links = 0;
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b;                                // a link from a to b, in front of a's others
            next[links] = head[a];
            head[a] = links;
            to[++links] = a;                                // and one from b to a
            next[links] = head[b];
            head[b] = links;
        }
    }
}
```

#### Time complexity

**O(log n)** for a change and for a question. `build` goes over a stretch once on each level, and there are at most 18 levels, so the preparation is **O(n log n)**. In total **O((n + q) log n)**.

I counted the visited search tree nodes in the same tests as above. The maximum was 34 on the tree that I built against Approach 4 (there: 125 rounds). On the line it was 36 (there: 34 rounds).

The running time was not better. On the special tree both programs took 0.20 s. On all other trees this one was a little slower, for example 0.18 s against 0.14 s on the line. One step in this tree costs more than one step in the segment tree, and the preparation takes longer.

#### Space complexity

**O(n)**: sixteen arrays with one place per node next to the links. `build` is recursive, but at most about 18 calls deep, since each call has at most half of the weight. So a long line is no danger here.

## 5. Comparison table

n = number of nodes, q = number of queries, h = depth of the tree when it hangs from node 1 (up to n − 1). No approach depends on chance. The table shows the preparation, plus one question and one change.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk along the path | O(n); question O(h), change O(1) | question O(n), change O(1) | O(n) |
| 2. Jump tables | O(n log n); question O(log n), change O(n log n) | the same | O(n log n) |
| 3. Heavy chains with a scan | O(n); question O(log n) pieces, O(h) steps, change O(1) | question O(n), change O(1) | O(n) |
| 4. Heavy chains with a segment tree | O(n); question O(log² n), change O(log n) | the same | O(n) |
| Alternative: a search tree for each chain | O(n log n); question O(log n), change O(log n) | the same | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk along the path | Ten lines; fast for trees that are not deep | Up to 4 · 10^10 steps on a line | If the depth is known to be small; as a reference in tests |
| 2. Jump tables | Fast questions with a well-known tool | A change rebuilds millions of entries | If the values never change |
| 3. Heavy chains with a scan | Shows the cut without a second data structure; changes cost one write | Slow on long chains | As a step on the way; if changes are far more frequent than questions |
| 4. Heavy chains with a segment tree | Fast on every shape; the two parts can be tested alone | About 100 lines | The answer in an interview |
| Alternative: a search tree for each chain | One logarithm less in the worst case | More code, harder to explain, not faster in my tests | If the bound itself is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it in two separate parts. First the cut: heavy child, doubling, at most 17 light edges on a way up. Then the segment tree on one array. An interviewer can follow each part alone.

**Is it optimal?** Not in theory: the alternative needs O(log n) for each query. In practice, Approach 4 was as fast or faster in all my tests. So I name the better bound and stay with the simpler program.

**When another one is better in practice:** if no value ever changes, the jump tables of Approach 2 are enough, and they are easier to write. If the tree is known to be shallow, walking is the best solution, and it needs no preparation except the parents.

**If time is short:** write the cut and the scan of Approach 3 first. It is a complete and correct program. Then replace `scan` by the segment tree.

**Where to stop:** when changes and questions both run in logarithmic steps and the long line works.

## 7. Interview script: code it and test it

### What I say while coding

> "I start with the BFS. It gives me an order with every parent before its children. I avoid recursion, because the tree can be a line of 200,000 nodes."

> "Backwards through the order, I add each size to the parent. At the same moment, I check whether this child is the largest one so far. `size[0]` is 0, so the first child always wins against 'no child'."

> "Forwards, each node that isn't the heavy child of its parent starts a chain. I follow the heavy children and hand out positions."

> "In `pathMax` I compare the depth of the tops, not the depth of the nodes. I write that down, because it's the easiest place for a mistake."

> "`rangeMax` includes both ends. Inside, `right` is the first block that is not included, so I add 1."

> "0 is my neutral value. All values are at least 1."

### Testing out loud

**A normal case, Example 2:** the chains are 1–2–4–6–9, 3–8, 5–10 and 7. The first question uses the stretches 9..9, 7..8 and 1..2, with the maxima 2, 6 and 5. The answer is 6. After the change, they are 2, 4 and 5. For 9 and 8, the stretches are 5..6 and 0..4, with 9 and 7. It prints `6 5 9`. Correct.

**Example 1:** the chains are 1–2–4, 3 and 5. The question 3, 5 uses the places 4, 3 and 0..1, with the values 3 (node 5), 1 (node 3), and 2 and 4. The maximum is 4. After the change, node 2 has 2, so it is 3. It prints `4 3`. Correct.

**One node, the queries `2 1 1`, `1 1 9`, `2 1 1`:** `leaves` is 1, and the only leaf is `tree[1]`. The stretch 0..0 is one round with (1, 2). A change writes the leaf, and its loop has no rounds. It prints `5 9`. Correct.

**No question:** the input `1 1`, `5`, `1 1 9` prints an empty line. Correct.

**Two nodes with the values 1 and 10^9:** both are on one chain. The stretch 0..1 gives 1000000000. After the change of node 2 to 1, it gives 1. It prints `1000000000 1`. Correct.

**A star with the values 9, 1, 2, 3, the questions 2–3 and 3–3:** node 2 is the heavy child here, so it is on the chain of node 1. Node 3 is a chain of its own at place 3. The first question uses 3..3 and 0..1, with 2 and 9. The second one starts on the same chain, and uses only 3..3. It prints `9 2`. Correct.

**A line with the values 5, 4, 3, 2, 1, the questions 5–2 and 2–5:** one chain, the stretch 1..4 in both cases, since I sort the two positions. The first answer is 4. Then node 2 drops to 1, and the second answer is 3. It prints `4 3`. Correct.

**The edges `1 3` and `3 2`, the values 1, 2, 3:** the order is 1, 3, 2, one chain with the positions 0, 1, 2. The path from 2 to 1 contains node 3, so the answer is 3. The question 1–1 gives 1. It prints `3 1`. Correct.

**The largest inputs:** n = q = 200,000 with the six trees of the table above. My tests compare the answers with a walk over the known parents, and with a second method for the line and the caterpillar. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They have only 10 and 20 nodes, so the comparison with brute force on random trees and the large inputs are my own.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Both ends count, only values change, a line is possible |
| First ideas | 5 min | Walking; jump tables; what a change costs |
| The cut | 9 min | Heavy child, chains, why a light edge doubles the size |
| One array | 3 min | Positions, a path as a few stretches |
| Code | 14 min | BFS, sizes, chains, segment tree, `pathMax` |
| Test | 4 min | Example 2, one node, a line |
| Challenges and follow-ups | 7 min | Two logarithms, edges with values, sums |

**Where the time should go:** into the doubling argument. It is the reason why the whole thing works, and it takes only three sentences when you have the picture.

**If you get stuck:**

1. Solve the line first and say so: "On a line this is an array with a segment tree."
2. Then ask what is wrong with an arbitrary cut. Draw a line where each node has one extra leaf. If the chains turn into the leaves, a path crosses one chain per node.
3. If the code gets long, agree on parts: "I write `rangeMax` as a loop first, and replace it at the end."

## 9. Interviewer challenges

### About the idea

#### Why does a path cross only O(log n) light edges?

**What they are testing:** whether you can prove the central claim, not only quote it.

**How to reason:** look at one light edge, and compare the subtree sizes below and above it.

**What I say:** "Take a light child c and its parent p. Because c is light, p has another child with a subtree at least as large. So the subtree of p has more than twice as many nodes as the one of c. Going up, the size never shrinks, and at each light edge it more than doubles. Starting from 1, that can happen at most 17 times before it passes 200,000. A path has two sides, so there are at most 34."

**Nuance:** the number of chains is not small. A star with 200,000 nodes has 199,999 chains. Only the number of chains on one path is small.

#### Would another rule for the heavy child also work, for example the deepest child?

**What they are testing:** whether you know which property the proof needs.

**How to reason:** any rule gives correct answers, since each node is still in one chain. What changes is the number of crossings.

**What I say:** "The answers stay correct with any child. Only the speed depends on the rule. With the largest subtree, I have the doubling. If I let any child continue the chain, it can go wrong: in a test with a caterpillar of 200,000 nodes, one path then crossed 52,093 light edges. With the largest subtree it was at most 3."

**Nuance:** following the deepest child is a real technique too, called long-path decomposition. There, a way up can cross about √n light edges, so it's the wrong tool here. It is good for other tasks, as in [[cses-fixed-length-paths-i|Fixed-Length Paths I]].

#### In Path Queries, a difference of two values from the root is enough. Why not here?

**What they are testing:** whether you see what separates a sum from a maximum.

**How to reason:** what do I do with the part above the meeting node, which both ways to the root share?

**What I say:** "For a sum, I take the way from the root to a and the way to b, and subtract the part they share. A maximum can't be subtracted. If the way from the root to a has the maximum 9, I don't know whether the 9 is above or below the meeting node. So I need stretches that contain only the path itself."

**Nuance:** this is the difference between [[cses-path-queries|Path Queries]] and this problem. For sums, one tree over enter and leave times is enough. The method of this page would also answer sums, but with more code.

### About the code

#### Why do you compare the depth of the tops and not the depth of the two nodes?

**What they are testing:** whether you understand the loop or have learned it by heart.

**How to reason:** find two nodes where the deeper one stands on the chain that contains the meeting node.

**What I say:** "In my example, 9 is deeper than 10. But 9 is on the chain of the root, and 10 is on a chain that starts at 5. If I moved 9, I'd take its whole chain up to the root, with nodes above the meeting point. Moving the node whose chain starts deeper is safe: its whole piece is below the meeting point."

**Nuance:** the examples do not find this bug, because the extra nodes have small values. If node 1 in Example 2 gets the value 10, the question `2 9 10` prints 10 instead of 7 (verified).

## 10. Follow-up questions the interviewer might ask

**"The values are on the edges, not on the nodes."**
Give the value of each edge to its lower node. The root gets the neutral value 0. The pieces up to the chain tops stay the same, because the edge above the top belongs to the path. In the last stretch, leave out the upper node: ask for `from + 1` to `end`. If a = b, the stretch is empty. The time stays O(log² n) for a question, and the space O(n).

**"Print the sum on the path instead of the maximum."**
Replace the maximum by a sum in the segment tree, and use `long`: 200,000 · 10^9 = 2 · 10^14. O(log² n) for a question, O(log n) for a change, O(n) space. For sums alone, the shorter way of [[cses-path-queries|Path Queries]] is better.

**"Add x to all nodes on a path."**
The same pieces, but now each piece is a change of a stretch. The segment tree gets **lazy values**: a block remembers "add x to everything below", and hands it on only when needed. The lesson [[a12-segment-trees|Segment Trees]] shows them. O(log² n) for both kinds of query, O(n) space.

**"Also ask for the maximum in the subtree of a node."**
A subtree must then be one stretch of the array too. In my program it is not, because I hand out the positions chain by chain in BFS order. In a depth-first order that visits the heavy child first, both are true: each chain and each subtree is one stretch. The positions can be computed from the sizes without recursion. A subtree question then costs O(log n), and the space stays O(n).

**"The values never change."**
Then the jump tables of Approach 2 answer each question in O(log n), after O(n log n) preparation and with O(n log n) space. If the questions are known in advance, there are also methods with a union-find structure and almost constant time per question.

**"Edges are removed and added."**
Then the sizes change, and my cut can get bad. The usual answer is a **link-cut tree**: chains that adapt to the queries, stored in search trees that rebalance themselves. It needs O(log n) per operation on average over all operations, and O(n) space. I would name it, and not write it in an interview.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Believing that a tree with 200,000 nodes is about 18 levels deep.** That holds only for well-balanced trees. The statement allows a line.
- **Trying to subtract maxima.** The trick with the way from the root works for sums, not for maxima.
- **Cutting the tree without the sizes.** The answers are right, and the small tests are fast. Then a caterpillar needs tens of thousands of pieces for one question.
- **Counting the chains of the whole tree.** A star with 200,000 nodes has 199,999 of them. Only the chains on one path matter.

### Implementation mistakes

> [!MISTAKE] Comparing the depth of the nodes instead of the tops
> With `depth[a] < depth[b]`, Example 2 still prints the right answers. But when node 1 has the value 10, the question `2 9 10` prints 10 instead of 7 (verified). The program has walked past the meeting node.

- **Forgetting the last stretch.** When both nodes are on the same chain, the loop ends, but the stretch between them is still missing. Example 1 gives `3 3` instead of `4 3`, and Example 2 gives `6 4 9` (verified).
- **Losing the end of a stretch.** Without the `+ 1` for `right`, Example 1 gives `2 2` and Example 2 gives `6 5 5` (verified).
- **Changing the place of the node number.** The leaf belongs to `position[s]`, not to s. With `s - 1` as the place, Example 2 gives `6 6 9` (verified).
- **Changing only the leaf.** Without repairing the blocks above, Example 1 gives `4 4` (verified). Example 2 does not show this mistake.
- **Recursion over the tree.** Sizes and chains are often written with two recursive functions. On a line of 200,000 nodes, they are 200,000 calls deep, which is far too much for the default stack in Java.
- **Reading with `Scanner`.** There are up to 1.2 million numbers. Use a `StreamTokenizer` or your own reader, and collect the output in a `StringBuilder`.

## 12. Pattern recognition

**The pattern:** heavy-light decomposition. Cut a tree into chains so that every path consists of O(log n) stretches of one array. Then use a tool for arrays.

**Signals in the problem statement:**

- Questions about the path between two nodes, **and** values that change in between.
- The operation has no inverse: maximum, minimum, greatest common divisor.
- The shape of the tree is fixed.
- You would know the answer if the tree were a line.

**Related problems in this list:**

- [[cses-path-queries|Path Queries]]: sums from the root. The inverse exists, so a simpler method is enough.
- [[cses-subtree-queries|Subtree Queries]]: a subtree as one stretch of an array.
- [[cses-company-queries-ii|Company Queries II]]: the meeting node alone. The chains of this page find it too.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the same two kinds of query on an array.
- [[cses-distinct-colors|Distinct Colors]]: another method that rests on "the smaller part at least doubles".

**Takeaway:** follow the largest child. Then each change of the line doubles the subtree, and that can't happen often.

## 13. 60-second revision card

**Key insight:** let each node continue its chain into the child with the largest subtree. A step over any other edge more than doubles the subtree size, so a way to the root crosses at most log₂ n of them.

**Invariant:** in the loop, everything between the original a and the current a has been counted, and the same for b. The current nodes are still on the path.

**Complexity:** O(n) preparation, O(log n) for a change, O(log² n) for a question, O(n) space.

**Code skeleton:**

```java title="Path Queries II, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int leaves = 1;
    static int[] tree;

    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    static int rangeMax(int from, int end) {
        int best = 0;
        for (int l = leaves + from, r = leaves + end + 1; l < r; l /= 2, r /= 2) {
            if (l % 2 == 1) best = Math.max(best, tree[l++]);
            if (r % 2 == 1) best = Math.max(best, tree[--r]);
        }
        return best;
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), q = read(), links = 0, count = 0, free = 0;
        int[] value = new int[n + 1], head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int v = 1; v <= n; v++) value[v] = read();
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b; next[links] = head[a]; head[a] = links;
            to[++links] = a; next[links] = head[b]; head[b] = links;
        }
        int[] order = new int[n], parent = new int[n + 1], depth = new int[n + 1];
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            for (int link = head[order[i]]; link != 0; link = next[link]) {
                int child = to[link];
                if (child == parent[order[i]]) continue;
                parent[child] = order[i];
                depth[child] = depth[order[i]] + 1;
                order[count++] = child;
            }
        }
        int[] size = new int[n + 1], heavy = new int[n + 1], top = new int[n + 1], position = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {
            int node = order[i], up = parent[node];
            size[up] += ++size[node];
            if (size[node] > size[heavy[up]]) heavy[up] = node;
        }
        for (leaves = 1; leaves < n; ) leaves *= 2;
        tree = new int[2 * leaves];
        for (int start : order) {
            if (start == heavy[parent[start]]) continue;
            for (int node = start; node != 0; node = heavy[node]) {
                top[node] = start;
                position[node] = free;
                tree[leaves + free++] = value[node];
            }
        }
        for (int i = leaves - 1; i > 0; i--) tree[i] = Math.max(tree[2 * i], tree[2 * i + 1]);
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(), a = read(), b = read(), best = 0;
            if (type == 1) {
                int i = leaves + position[a];
                tree[i] = b;
                for (i /= 2; i > 0; i /= 2) tree[i] = Math.max(tree[2 * i], tree[2 * i + 1]);
                continue;
            }
            while (top[a] != top[b]) {
                if (depth[top[a]] < depth[top[b]]) { int t = a; a = b; b = t; }
                best = Math.max(best, rangeMax(position[top[a]], position[a]));
                a = parent[top[a]];
            }
            int from = Math.min(position[a], position[b]), end = Math.max(position[a], position[b]);
            out.append(Math.max(best, rangeMax(from, end))).append(' ');
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- Compare the depth of the chain tops, not of the nodes.
- Don't forget the last stretch on the common chain.
- Use `position[s]` for a change, and repair the blocks above it.
- No recursion over the tree: it can be a line.

**What to say in one breath:** "I hang the tree up at node 1, compute the subtree sizes, and let each node continue its chain into the largest child. All chains go into one array with a segment tree for maxima. For a question, I move the node whose chain starts deeper: take the stretch up to the top, go to its parent, until both are on one chain. Then I take the stretch between them. Each light edge doubles the subtree, so there are at most log n stretches on each side."
