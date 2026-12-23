---
problemId: cses-tree-coin-collecting-i
title: Tree Coin Collecting I
source: cses
sourceUrl: https://cses.fi/problemset/task/3114
difficulty: hard
patterns: [advanced-graphs, trees, multi-source-bfs, binary-lifting, lowest-common-ancestor]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a11-tree-dp, a12-sparse-tables, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a tree with n nodes: all nodes are connected, and there is exactly one route between any two of them. Some nodes contain a coin.

Then there are q questions. Each one gives two nodes a and b. You start in a, you must end in b, and on the way you must visit at least one node with a coin. You may go over an edge more than once. What is the smallest number of steps?

**Example 1** (the CSES example)

- Input: 5 nodes, coins in 1 and 4, edges 2–4, 2–3, 1–3, 3–5, questions (1, 5), (3, 2), (4, 4), (5, 5)
- Output: `2`, `3`, `0`, `4`
- Why: from 1 to 5 there are two steps, and node 1 already has a coin. From 3 to 2 there is one step, but no coin on it. The walk 3, 2, 4, 2 has three steps. In (4, 4) you stand on a coin. In (5, 5) you walk to node 1 and back.

**Example 2** (an extra example)

- Input: 9 nodes, coins in 6 and 9, edges 1–2, 2–3, 3–4, 4–5, 2–6, 1–7, 7–8, 8–9, questions (5, 7), (5, 3), (4, 4), (9, 9), (5, 9)
- Output: `7`, `6`, `6`, `0`, `7`
- Why: from 5 to 7 the route is 5, 4, 3, 2, 1, 7. At node 2 you make a detour to the coin in 6 and come back. That is 5 + 2 steps.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n.
- At least one node has a coin.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One question alone is easy. The work is to answer 200,000 of them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2 and answer the five questions by hand. For each answer, write down where the walk leaves the direct route.
3. Write a formula for the answer: which part depends on a and b only, and which part depends on the coins?
4. Which numbers could you prepare before the first question, one for each node?
5. How many steps does your method need for one question, if the tree is a path with 200,000 nodes?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A best walk follows the direct route from a to b. At one node of the route it goes to a coin and comes back the same way. How long is that, if you know the distance from this node to its nearest coin?

> [!HINT] Hint 2: the kind of tool you need
> First compute for every node the distance to the nearest coin, with one search that starts at all coins together. Then each question asks for the smallest of these numbers on the route from a to b. To avoid walking over the whole route, prepare jumps upwards whose lengths are powers of two.

> [!HINT] Hint 3: almost the whole plan
> Hang the tree below node 1 and store parent and depth. For each node v and each k, store the node 2^k edges above v, and the smallest coin distance among the 2^k nodes that this jump passes. For a question, lift the deeper node to the level of the other one, then lift both until they are right below the node where they meet. Collect the smallest number on the way, with the meeting node too. The answer is the length of the route plus twice this number.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 7, 6, 6, 0, 7
- [ ] n = 1 with a coin and the question (1, 1) gives 0
- [ ] My answer for a = b is right, with a coin there and without
- [ ] The node where the two ways meet is included in the minimum
- [ ] A path with 200,000 nodes and 200,000 questions fits into the time

## 3. Interview script: understand the problem (≈5 min)

**Me:** I walk from a to b and have to touch a coin. The statement says "path". Can I visit a node twice?

**Interviewer:** Look at the second question of the example.

**Me:** From 3 to 2, the answer is 3. Nodes 3 and 2 are neighbours, and neither has a coin. So the walk must be 3, 2, 4, 2. It visits node 2 twice. Then I may repeat nodes and edges, and it's really a walk.

**Interviewer:** Yes.

**Me:** Is one coin enough, or do I need all?

**Interviewer:** One is enough. All coins would be a different problem.

**Me:** If a or b has a coin itself, does that count as visited?

**Interviewer:** It does.

**Me:** Then let me draw Example 2. Nodes with a coin are marked.

```mermaid title="Example 2, hanging below node 1. Coins in 6 and 9"
flowchart TD
    A((1)) --- B((2))
    A --- G((7))
    B --- C((3))
    B --- F(("6 coin"))
    C --- D((4))
    D --- E((5))
    G --- H((8))
    H --- I(("9 coin"))
```

**Me:** From 5 to 7 the direct route is 5, 4, 3, 2, 1, 7. No coin on it. I could leave it at node 2 for the coin in 6. That's one step there and one back. Or at node 7 for the coin in 9, two steps there and two back. The first is better: 5 + 2 = 7.

**Interviewer:** Could it be useful to make the detour in several pieces?

**Me:** No. The coin hangs on a side branch, and in a tree I can only return the way I came. So the cost is the direct route plus two times the length of the branch. I want the shortest branch from any node of the route to a coin.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | A search per question is n · q = 4 · 10^10 steps. Each question may cost only some tens of steps. |
| The graph is a tree | There is one direct route, and a detour returns the way it came. |
| At least one node has a coin | Every question has an answer. I need no output for "impossible". |
| c_i is 0 or 1 | A node has a coin or not. Amounts don't matter. |
| Time limit 1 s | Up to about 10^6 numbers of input and 200,000 lines of output: read and write in bulk. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nodes and edges may be repeated | The answer is a walk: route plus detour. |
| One coin is enough | I need a minimum over the nodes of the route, not a sum. |
| A coin in a or b counts | Both ends belong to the minimum. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree can be one long path | No recursion, and no method that walks over the route node by node. |
| The questions are independent | The coins stay where they are after a question. So I can prepare everything once. |

### Edge cases I will keep in mind

- One node: n = 1, coin in it, question (1, 1). The answer is 0.
- a = b with a coin, and a = b without one.
- A coin at the node where the ways from a and b meet, or hanging below it: a star with the coin in one outer node.
- One of the two nodes lies above the other one.
- The coin at the far end of a path: n = 6, coin in 6, question (1, 1). The answer is 10.

## 4. Think out loud: from first idea to best solution

> "For one question, I can search from a and from b, and try every coin as the turning point. That repeats almost everything for the next question. The distance from a node to its nearest coin doesn't depend on the question, so I compute it once for all nodes. Then a question is: the length of the route, plus twice the smallest number on it. Walking over the route is too slow in a deep tree. So I prepare long jumps, with the smallest number for each jump."

### Approach 1: Two searches per question (too slow)

#### What I say out loud

> "The walk goes from a to some coin c, and from there to b. If I know the distances from a and from b to all nodes, I try every coin and take the smallest sum."

#### Intuition

The coin splits the walk into two parts. Each part should be as short as possible, and in a tree the shortest way is the only direct route.

```text
question (5, 7) in Example 2

coin 6:   5 -> 4 -> 3 -> 2 -> 6      4 steps
          6 -> 2 -> 1 -> 7           3 steps      sum  7
coin 9:   5 -> ... -> 1 -> 7 -> 8 -> 9   7 steps
          9 -> 8 -> 7                2 steps      sum  9
```

Notice that node 5 is nearer to coin 6 and node 7 is nearer to coin 9. So "take the coin that is nearest to a" is not a safe rule. In the question (5, 9), it would go to coin 6 first, which costs 4 + 5 = 9 steps. The best walk has 7.

#### Algorithm

1. Read the tree. Each node has a chain of edges in the arrays `head`, `next`, `to`: `head[v]` is the first edge of v, `next[e]` the following one, `to[e]` the node at the other end. This is explained with a picture in [[cses-creating-offices|Creating Offices]].
2. For each question: compute all distances from a, and all distances from b, with a [[a8-bfs|breadth-first search]] (BFS). It visits the start first, then all nodes at distance 1, then distance 2, and so on.
3. Print the smallest `fromA[c] + fromB[c]` over all coins c.

#### Why it is correct

Each allowed walk visits at least one coin c. Its part up to c has at least `fromA[c]` steps, and the rest at least `fromB[c]`. So no walk is shorter than the smallest sum. And the smallest sum is reached by a real walk: go directly to this coin, then directly to b.

#### Dry run

Example 2, question (5, 7).

| Node | 1 | 2 | 3 | 4 | 5 | **6** | 7 | 8 | **9** |
|---|---|---|---|---|---|---|---|---|---|
| `fromA` (from 5) | 4 | 3 | 2 | 1 | 0 | 4 | 5 | 6 | 7 |
| `fromB` (from 7) | 1 | 2 | 3 | 4 | 5 | 3 | 0 | 1 | 2 |
| sum, for coins only | | | | | | **7** | | | 9 |

The program prints `7`.

#### Java code

```java title="Approach 1: two searches per question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the edges of each node

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int a = read(in), b = read(in), best = Integer.MAX_VALUE;
            int[] fromA = distancesFrom(a, n), fromB = distancesFrom(b, n);
            for (int c = 1; c <= n; c++) {                  // c = the coin where we turn to b
                if (coin[c]) best = Math.min(best, fromA[c] + fromB[c]);
            }
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    /** The number of edges from the start to every node. */
    static int[] distancesFrom(int start, int n) {
        int[] dist = new int[n + 1], from = new int[n + 1], queue = new int[n];
        queue[0] = start;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[v]) continue;             // do not walk back
                from[to[e]] = v;
                dist[to[e]] = dist[v] + 1;
                queue[size++] = to[e];
            }
        }
        return dist;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two nodes. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }
}
```

#### Time complexity

**O(n · q).** Each question visits all n nodes twice and looks at all of them once more. For the largest input that is more than 10^11 steps. At a rough 10^8 simple steps per second, it takes a quarter of an hour or longer.

#### Space complexity

**O(n)** for the edges, the distances and the queue.

#### The bridge to the next approach

> "The two searches learn the same tree again for each question. What does really depend on the question? The route from a to b. What doesn't? How far each node is from the nearest coin. In the drawing, the detour starts at one node x of the route and costs two times the distance from x to its nearest coin. So one number for each node, computed once, replaces all the searching."

### Approach 2: Coin distances once, then walk over the route (too slow for deep trees)

#### What I say out loud

> "`near[v]` is the distance from v to its nearest coin. I compute it for all nodes with one search that starts at all coins at the same time. For a question, I walk from a and b towards each other and keep the smallest `near`. The answer is the number of steps plus two times this minimum."

#### Intuition

**All coins at once.** Put all coins into the queue of the BFS at the start, with distance 0. Then the search spreads from all of them together, and each node is reached first by its nearest coin. This is a [[a8-multi-source-bfs|multi-source BFS]].

**The route.** Let the tree hang below node 1, which is called the **root**. Each other node has a **parent**, the neighbour on the way to the root, and a **depth**, the number of steps to the root. ([[cses-subordinates|Subordinates]] shows these words in a picture.) If I go up from a and from b, the two ways meet at some node. The first common node is called the **lowest common ancestor** (LCA) of a and b. The direct route goes up from a to the LCA and then down to b.

```text
question (5, 7)             near
                    1        2         <- the ways meet here (LCA)
                  /   \
                2       7    1 | 2
               /
             3               2
            /
          4                  3
         /
       5                     4

route: 5 4 3 2 1 7     near: 4 3 2 1 2 2     smallest: 1, at node 2
answer: 5 steps + 2 * 1 = 7
```

Notice that the LCA itself is part of the route. In another tree, the smallest number could stand exactly there.

#### Algorithm

1. Multi-source BFS from all coins: fill `near`.
2. BFS from node 1: fill `parent` and `depth`.
3. For a question: while a ≠ b, take the deeper one of the two, put its `near` into the minimum, and move it to its parent. Count the steps.
4. When a = b, this is the LCA. Put its `near` into the minimum too. Print steps + 2 · minimum.

#### Why it is correct

**No walk is shorter.** Take a walk from a to b that visits the coin c. Let x be the node of the direct route where the branch to c begins (x = c is possible). In a tree, each edge of the direct route must be used, because without this edge a and b would not be connected. Each edge between x and c must be used at least twice: once to get to c, once to come back. These are different edges. So the walk has at least distance(a, b) + 2 · distance(x, c) steps, and distance(x, c) ≥ `near[x]`.

**This length is reached.** Take the node x of the route with the smallest `near`. Walk to x, go to its nearest coin, come back, and continue to b.

**The loop finds the route.** The deeper node cannot be the meeting node, so moving it up is always right. If both are equally deep and different, neither of them is the meeting node.

#### Dry run

Example 2. The multi-source BFS gives:

| Node | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|
| `near` | 2 | 1 | 2 | 3 | 4 | 0 | 2 | 1 | 0 |
| `depth` | 0 | 1 | 2 | 3 | 4 | 2 | 1 | 2 | 3 |

Now the question (5, 7):

| Node that moves | The other node | Its `near` | Smallest so far | Steps |
|---|---|---|---|---|
| 5 → 4 | 7 | 4 | 4 | 1 |
| 4 → 3 | 7 | 3 | 3 | 2 |
| 3 → 2 | 7 | 2 | 2 | 3 |
| 2 → 1 | 7 | 1 | **1** | 4 |
| 7 → 1 | 1 | 2 | 1 | 5 |
| both at 1 | | 2 | 1 | 5 |

In the fourth row both nodes have depth 1, and the program moves the one that is called a at that moment. The answer is 5 + 2 · 1 = `7`.

#### Java code

```java title="Approach 2: coin distances once, then walk over the route (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int FAR = 1 << 29;
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below node 1

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        int[] near = nearestCoin(n, coin);
        levelOrder(n);

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) out.append(climb(read(in), read(in), near)).append('\n');
        System.out.print(out);
    }

    /** Walks from a and b up to the node where they meet, one edge at a time. */
    static int climb(int a, int b, int[] near) {
        int steps = 0, best = near[a];
        while (a != b) {
            if (depth[a] < depth[b]) {                      // always move the deeper one
                int t = a; a = b; b = t;
            }
            best = Math.min(best, near[a]);
            a = parent[a];
            steps++;
        }
        return steps + 2 * Math.min(best, near[a]);         // a is the meeting node now
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two nodes. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** The distance from every node to its nearest coin: one search that starts at all coins. */
    static int[] nearestCoin(int n, boolean[] coin) {
        int[] near = new int[n + 1], queue = new int[n];
        int size = 0;
        for (int v = 0; v <= n; v++) {
            near[v] = FAR;
            if (!coin[v]) continue;
            near[v] = 0;
            queue[size++] = v;
        }
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (near[to[e]] != FAR) continue;
                near[to[e]] = near[v] + 1;
                queue[size++] = to[e];
            }
        }
        return near;
    }

    /** All nodes, level by level from node 1. Also fills parent and depth. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O(n + q · h)**, where h is the height of the tree, the largest depth. A question walks at most 2h steps.

If the tree is flat, this is fast. In a random tree, where each new node hangs below a random earlier one, the height is a few dozen. But for a path with 200,000 nodes, an average question between random nodes walks about 67,000 steps. For 200,000 questions that is more than 10^10.

#### Space complexity

**O(n)**, a few arrays.

#### The bridge to the next approach

> "Every question climbs edge by edge, and many questions climb over the same edges. I want to climb many edges in one step. For one step I need two things: where do I land, and what was the smallest `near` on the way? If I know that for a jump of 4 edges, I get a jump of 8 edges from two jumps of 4. So with few prepared jumps per node, namely 1, 2, 4, 8, and so on, I can reach every height quickly."

### Approach 3: Jumps of 1, 2, 4, 8, … edges (recommended)

#### What I say out loud

> "For every node v and every k, I store `up[k][v]`, the node 2^k edges above v, and `low[k][v]`, the smallest `near` among the 2^k nodes that the jump passes, starting with v. First I lift the deeper node to the level of the other. Then I lift both together, with long jumps first, as long as they stay different. At the end, they stand right below their meeting node."

#### Intuition

This technique is called **binary lifting**. Each number is a sum of powers of two. So each height can be climbed with different jump lengths, and for 200,000 nodes there are only 18 of them: 1, 2, 4, …, 131,072.

Be careful about which nodes a jump covers. The start is included, and the landing node is not. Then two jumps in a row cover each node exactly once.

```text
upwards from node 5:       5     4     3     2     1
near                       4     3     2     1     2

jump k = 1 from 5         [5     4]                     lands on 3
jump k = 1 from 3                     [3     2]         lands on 1
jump k = 2 from 5         [5     4     3     2]         lands on 1

low[2][5] = min( low[1][5], low[1][3] ) = min( 3, 1 ) = 1
```

Notice that node 1 is in none of these jumps. The node where the climbing ends must be added at the end.

**How do two nodes find their meeting node?** They are on the same level now. Above the LCA, both ways are the same. Below it, they are different. If a jump of 2^k edges leads both nodes to the **same** place, this place may be too high, so I don't take the jump. If it leads to **different** places, we are still below the LCA, and I take it.

#### Algorithm

1. Compute `near`, `parent` and `depth` as in Approach 2.
2. `up[0]` = `parent`, `low[0]` = `near`. For k from 1 to 17 and each node v, with `middle` = `up[k-1][v]`: `up[k][v]` = `up[k-1][middle]`, and `low[k][v]` = the smaller one of `low[k-1][v]` and `low[k-1][middle]`.
3. Node 0 stands for "above the root". Its parent is 0, and its `near` is very large.
4. For a question, let a be the deeper node. Write the difference of the depths in binary. For each digit 1 at place k, take the jump 2^k from a.
5. For k from 17 down to 0: if `up[k][a]` and `up[k][b]` are different, take this jump with both nodes.
6. If a and b are still different, their parent is the LCA: take one more step with both.
7. Add `near` of the LCA to the minimum. Print depth(a) + depth(b) − 2 · depth(LCA) + 2 · minimum.

#### Why it is correct

**The tables:** a jump of 2^k edges is two jumps of 2^(k−1) edges. The nodes of the first and of the second one follow each other without gap or overlap.

**After step 4,** a and b are on the same level, and all nodes that a has left are in the minimum.

**In step 5,** let t be the number of edges from a up to the LCA. If t = 0, all jumps lead both nodes to the same place, and nothing happens. If t ≥ 1, I want to climb t − 1 edges, to the last level where the two nodes differ. A jump is taken exactly if it does not go beyond this level. Going from the largest power to the smallest, this builds t − 1 as a sum of powers of two. So after the loop, both nodes are right below the LCA.

**Every node of the route is in the minimum:** each jump adds its nodes, step 6 adds the last two, step 7 adds the LCA. No other node gets in. That the answer is the route plus twice the minimum was shown in Approach 2.

**The 30-second version to say to the interviewer:**

> "Any walk must use the whole direct route once, and it must use the branch to the coin twice. So the answer is the distance of a and b, plus two times the smallest coin distance of a node on the route. I get all coin distances with one BFS from all coins. For the minimum on the route, I store for every node jumps of 1, 2, 4, 8 edges upwards, each with its smallest number. Then I lift the deeper node, and after that both, until they meet. That's about 36 jumps per question."

#### Dry run

Example 2. These are the tables for the first jump lengths. A 0 in `up` means "above the root".

| Node v | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|
| `up[0]` (1 edge) | 0 | 1 | 2 | 3 | 4 | 2 | 1 | 7 | 8 |
| `low[0]` | 2 | 1 | 2 | 3 | 4 | 0 | 2 | 1 | 0 |
| `up[1]` (2 edges) | 0 | 0 | 1 | 2 | 3 | 1 | 0 | 1 | 7 |
| `low[1]` | 2 | 1 | 1 | 2 | 3 | 0 | 2 | 1 | 0 |
| `up[2]` (4 edges) | 0 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 |
| `low[2]` | 2 | 1 | 1 | 1 | 1 | 0 | 2 | 1 | 0 |

Question (5, 9): the route is 5, 4, 3, 2, 1, 7, 8, 9. The depths are 4 and 3.

| Step | a | b | What happens | Smallest so far |
|---|---|---|---|---|
| level | 5 → 4 | 9 | difference 1: jump k = 0, `low[0][5]` = 4 | 4 |
| both, k = 17 to 2 | 4 | 9 | both jumps lead to 0: not taken | 4 |
| both, k = 1 | 4 → 2 | 9 → 7 | 2 ≠ 7: taken, `low[1][4]` = 2, `low[1][9]` = 0 | **0** |
| both, k = 0 | 2 | 7 | both lead to 1: not taken | 0 |
| last step | 2 → 1 | 7 | 2 ≠ 7: `near` 1 and 2 | 0 |
| LCA | 1 | | `near[1]` = 2 | 0 |

The answer is 4 + 3 − 2 · 0 + 2 · 0 = `7`. The coin is in node 9 itself, so no detour is needed.

Question (5, 7): the difference is 3 = 1 + 2. Jump k = 0 from 5 to 4 (minimum 4), jump k = 1 from 4 to 2 (minimum 2). No jump is taken with both. The last step adds `near` 1 and 2, the LCA adds 2. The minimum is 1, and the answer is 4 + 1 − 0 + 2 = `7`.

#### Java code

```java title="Approach 3: jumps of 1, 2, 4, 8, ... edges (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int FAR = 1 << 29, LEVELS = 18;            // 2^18 is more than any depth
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below node 1
    static int[][] up, low;                                 // jumps of 2^k edges

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        int[] near = nearestCoin(n, coin);
        levelOrder(n);

        up = new int[LEVELS][n + 1];                        // up[k][v]  = the node 2^k edges above v, or 0
        low = new int[LEVELS][n + 1];                       // low[k][v] = smallest near among the 2^k nodes
        up[0] = parent;                                     //             from v upwards, v included
        low[0] = near;
        for (int k = 1; k < LEVELS; k++) {
            for (int v = 0; v <= n; v++) {                  // node 0 = "above the root", near[0] = FAR
                int middle = up[k - 1][v];
                up[k][v] = up[k - 1][middle];
                low[k][v] = Math.min(low[k - 1][v], low[k - 1][middle]);
            }
        }

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) out.append(answer(read(in), read(in))).append('\n');
        System.out.print(out);
    }

    static int answer(int a, int b) {
        if (depth[a] < depth[b]) {                          // a is the deeper one
            int t = a; a = b; b = t;
        }
        int total = depth[a] + depth[b], best = FAR;
        int gap = depth[a] - depth[b];
        for (int k = 0; k < LEVELS; k++) {                  // lift a to the level of b
            if ((gap & (1 << k)) == 0) continue;
            best = Math.min(best, low[k][a]);
            a = up[k][a];
        }
        for (int k = LEVELS - 1; k >= 0; k--) {             // lift both, as long as they do not meet
            if (up[k][a] == up[k][b]) continue;
            best = Math.min(best, Math.min(low[k][a], low[k][b]));
            a = up[k][a];
            b = up[k][b];
        }
        if (a != b) {                                       // the meeting node is one step above
            best = Math.min(best, Math.min(low[0][a], low[0][b]));
            a = up[0][a];
        }
        best = Math.min(best, low[0][a]);                   // a is the meeting node now
        return total - 2 * depth[a] + 2 * best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two nodes. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** The distance from every node to its nearest coin: one search that starts at all coins. */
    static int[] nearestCoin(int n, boolean[] coin) {
        int[] near = new int[n + 1], queue = new int[n];
        int size = 0;
        for (int v = 0; v <= n; v++) {
            near[v] = FAR;
            if (!coin[v]) continue;
            near[v] = 0;
            queue[size++] = v;
        }
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (near[to[e]] != FAR) continue;
                near[to[e]] = near[v] + 1;
                queue[size++] = to[e];
            }
        }
        return near;
    }

    /** All nodes, level by level from node 1. Also fills parent and depth. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O((n + q) · log n).** The two searches take O(n). The tables have 18 · n entries each, and each entry takes constant time: 3.6 million steps. A question runs two loops with 18 rounds. For 200,000 questions that is 7.2 million rounds. Together this is around 10^7 rounds with a few simple operations each. At a rough 10^8 simple steps per second, that is a few tenths of a second.

18 levels are needed, because the depth can be 199,999, and 2^17 is only 131,072.

#### Space complexity

**O(n · log n):** 2 · 18 · 200,001 `int` values, about 29 MB. The other arrays are small in comparison. There is no recursion.

#### The bridge to the next approach

> "This is the standard answer, and I'd give it. The tables are the largest part of the memory. Each node knows 18 jumps, but most of them are used rarely. Could each node have only one long jump, if the nodes have jumps of different lengths? Then a climb would use a long jump when it fits, and a single step when it doesn't."

### Approach 4: One long jump per node

#### What I say out loud

> "Every node has its parent and one more pointer, `far`, to some node higher up. I choose the lengths by a simple rule: if my parent's jump and the jump after it have the same length, I join them and my own step into one long jump. Otherwise I jump to my parent. With each jump I store the smallest `near`."

#### Intuition

The rule gives short and long jumps in a regular pattern. For a path, where node number and depth are the same, it looks like this.

```text
depth            1   2   3   4   5   6   7   8   9  10
far leads to     0   1   0   3   4   3   0   7   8   7
jump length      1   1   3   1   1   3   7   1   1   3
```

The lengths are 1, 3, 7, 15, …: always two equal ones and one step more. From any node, a few steps lead to a node with a long jump. After it, there is another long one, or the target is near. So the number of moves grows like log n. These pointers are known as skew-binary jump pointers.

Two nodes on the same level always have jumps of the same length, since the rule depends on depth only. That is why they can climb together.

#### Algorithm

1. Compute `near`, `parent`, `depth` and the BFS order from the root.
2. The root jumps to itself over no node: `far[1]` = 1, `low[1]` = very large.
3. For each other node v in BFS order, with parent p and f = `far[p]`: if the jump from p to f is as long as the jump from f to `far[f]`, set `far[v]` = `far[f]`, and `low[v]` = the smallest of `near[v]`, `low[p]`, `low[f]`. Otherwise `far[v]` = p and `low[v]` = `near[v]`.
4. For a question, lift the deeper node: jump if the landing node is not above the level of the other node, else go to the parent.
5. While a ≠ b: jump with both if the landing nodes are different, else go to the parents.
6. Now a = b is the LCA. Add its `near`, and compute the answer as before.

#### Why it is correct

`low[v]` covers the nodes from v up to `far[v]`, without `far[v]`. In the first case of the rule these are v itself, the nodes from p to f, and the nodes from f to `far[f]`: no gap and no overlap.

In step 5, equal landing nodes could be the LCA or a node above it. So we only go to the parents, which can never go beyond the LCA, because a ≠ b. If the landing nodes are different, they are below the LCA. In all cases, each node is added to the minimum when it is left.

#### Dry run

Example 2.

| Node v | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|
| depth | 0 | 1 | 2 | 3 | 4 | 2 | 1 | 2 | 3 |
| `far` | 1 | 1 | 2 | **1** | 4 | 2 | 1 | 7 | **1** |
| `low` | – | 1 | 2 | **1** | 4 | 0 | 2 | 1 | **0** |

Nodes 4 and 9 have depth 3 and a jump of length 3. Question (5, 9):

| a | b | Move | Added to the minimum | Smallest so far |
|---|---|---|---|---|
| 5 → 4 | 9 | a jumps (length 1) | 4 | 4 |
| 4 → 3 | 9 → 8 | `far` is 1 for both: go to the parents | 3 and 0 | **0** |
| 3 → 2 | 8 → 7 | `far` is 2 and 7: jump | 2 and 1 | 0 |
| 2 → 1 | 7 → 1 | `far` is 1 for both: go to the parents | 1 and 2 | 0 |
| 1 | 1 | LCA | 2 | 0 |

The answer is 4 + 3 − 0 + 0 = `7`.

#### Java code

```java title="Approach 4: one long jump per node"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int FAR = 1 << 29;
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below node 1
    static int[] near, far, low;                            // far[v] = one long jump upwards from v

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        near = nearestCoin(n, coin);
        int[] order = levelOrder(n);

        far = new int[n + 1];
        low = new int[n + 1];                               // smallest near from v up to far[v], without far[v]
        far[1] = 1;                                         // the root jumps to itself, over no node at all
        low[1] = FAR;
        for (int i = 1; i < n; i++) {                       // parents before children
            int v = order[i], p = parent[v], f = far[p];
            if (depth[p] - depth[f] == depth[f] - depth[far[f]]) {
                far[v] = far[f];                            // two equal jumps in a row become one
                low[v] = Math.min(near[v], Math.min(low[p], low[f]));
            } else {
                far[v] = p;
                low[v] = near[v];
            }
        }

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) out.append(answer(read(in), read(in))).append('\n');
        System.out.print(out);
    }

    static int answer(int a, int b) {
        if (depth[a] < depth[b]) {                          // a is the deeper one
            int t = a; a = b; b = t;
        }
        int total = depth[a] + depth[b], best = FAR;
        while (depth[a] > depth[b]) {                       // lift a to the level of b
            boolean jump = depth[far[a]] >= depth[b];
            best = Math.min(best, jump ? low[a] : near[a]);
            a = jump ? far[a] : parent[a];
        }
        while (a != b) {                                    // lift both until they meet
            boolean jump = far[a] != far[b];
            best = Math.min(best, jump ? Math.min(low[a], low[b]) : Math.min(near[a], near[b]));
            a = jump ? far[a] : parent[a];
            b = jump ? far[b] : parent[b];
        }
        return total - 2 * depth[a] + 2 * Math.min(best, near[a]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    /** Stores each edge twice: once for each of its two nodes. */
    static void readEdges(StreamTokenizer in, int n) throws IOException {
        head = new int[n + 1];
        next = new int[2 * n];
        to = new int[2 * n];
        int e = 0;
        for (int i = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[++e] = b; next[e] = head[a]; head[a] = e;
            to[++e] = a; next[e] = head[b]; head[b] = e;
        }
    }

    /** The distance from every node to its nearest coin: one search that starts at all coins. */
    static int[] nearestCoin(int n, boolean[] coin) {
        int[] near = new int[n + 1], queue = new int[n];
        int size = 0;
        for (int v = 0; v <= n; v++) {
            near[v] = FAR;
            if (!coin[v]) continue;
            near[v] = 0;
            queue[size++] = v;
        }
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (near[to[e]] != FAR) continue;
                near[to[e]] = near[v] + 1;
                queue[size++] = to[e];
            }
        }
        return near;
    }

    /** All nodes, level by level from node 1. Also fills parent and depth. */
    static int[] levelOrder(int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                order[size++] = to[e];
            }
        }
        return order;
    }
}
```

#### Time complexity

**O(n + q · log n).** The preparation is only O(n), because each node gets one jump. I counted the moves for 200,000 random questions with n = 200,000: on a path at most 43 for one question, and 28 on average. The largest number in the trees that I tried was 73, for a tree made of two long branches.

#### Space complexity

**O(n):** two additional `int` arrays, 1.6 MB instead of 29 MB.

## 5. Comparison table

n = number of nodes, q = number of questions, h = height of the tree below node 1 (between 1 and n − 1 for n ≥ 2). No approach depends on chance. In the "expected" column, a flat tree means a height of a few dozen.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Two searches per question | O(n · q) | O(n · q) | O(n) |
| 2. Walk over the route | O(n + q · h), fast for flat trees | O(n · q) for a path | O(n) |
| 3. Jumps of 1, 2, 4, 8, … | O((n + q) · log n) | O((n + q) · log n) | O(n · log n) |
| 4. One long jump per node | O(n + q · log n) | O(n + q · log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Two searches per question | Works directly from the definition | Learns the tree again for each question | As a reference for tests, or for a handful of questions |
| 2. Walk over the route | Short, no tables | Bad for deep trees | If you know that the tree is flat |
| 3. Jumps of 1, 2, 4, 8, … | Well known, easy to explain and to check | 29 MB of tables | The answer in an interview |
| 4. One long jump per node | Little memory, fast preparation; a new leaf can be added later | The rule for the lengths is hard to invent | If memory is short, or if the tree grows |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The interviewer probably knows binary lifting, and each table can be explained in one sentence. Say the formula "route plus twice the smallest coin distance" first. It is the real idea of this problem. The jumps are a tool that you can use for many others.

**Is it optimal?** Not in theory. Reading the input takes Ω(n + q) in the worst case, and there are methods that come very close to that if all questions are known in advance. For the given limits, the factor log n is about 18, and that is fine.

**When another one is better in practice:** Approach 4 for memory or for a growing tree. Approach 2, if the trees are flat, for example a folder structure with a few levels.

**Where to stop:** after Approach 3. If the interviewer asks for less memory, name the idea of Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "`nearestCoin` puts all coins into the queue first. The rest is a normal BFS."

> "`near[0]` stays very large. Node 0 is what's above the root, and it must never win a minimum."

> "`levelOrder` fills parent and depth with a loop. A recursive search could be 200,000 calls deep."

> "`low[k][v]` covers 2^k nodes, beginning with v. The landing node isn't included. I write this down, since both loops depend on it."

> "The first loop lifts a by the difference of the depths. Each 1 in the binary form of the difference is one jump."

> "The second loop goes from long to short jumps. It takes a jump only if the two nodes land in different places."

> "After it, a and b are equal, or they are children of the meeting node. The meeting node itself still has to be added."

### Testing out loud

**A normal case, Example 2, question (5, 7):** lifts from 5 to 4 to 2, then the last step to 1. The minimum is 1, the route has 5 steps. It prints `7`. Correct.

**Example 1:** the four answers are `2`, `3`, `0`, `4`. For (1, 5), node 5 is lifted by 2 to node 1, and `near[1]` = 0 is added at the end as the LCA. Correct.

**One node, (1, 1) with a coin:** no jump, the LCA is 1, `near[1]` = 0. It prints `0`. Correct.

**a = b without a coin, Example 2, (4, 4):** no jump, `near[4]` = 3, the route has 0 steps. It prints `6`: from 4 to 6 and back. Correct. **With a coin, (9, 9):** it prints `0`. Correct.

**A star, n = 5, edges from 1 to all others, coin in 4:** for (2, 3), the last step adds 2 and 2, and the LCA adds `near[1]` = 1. The answer is 2 + 2 · 1 = `4`: 2, 1, 4, 1, 3. Correct. For (2, 2) it prints `4`. For (1, 5), where one node is above the other, it prints `3`. Correct.

**The coin at the far end, path with n = 6, coin in 6:** (1, 1) gives 2 · 5 = `10`, and (1, 6) gives `5`. Correct.

**The largest answer:** a path with 200,000 nodes, the only coin at one end, and a = b at the other end. The program prints `399998`. It fits easily into an `int`.

**Official tests:** the site stores only 2 CSES tests, with n = 5 and n = 100. All four programs pass both. Because that is not much, my own tests compare every pair of nodes in hundreds of small trees with a search over (node, coin seen or not), and do the same for trees with 200,000 nodes. Approaches 1 and 2 are left out where they would be too slow.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | A walk may repeat nodes, one coin, ends count |
| By hand | 4 min | Example 2, the detour |
| Formula and reason | 6 min | Route once, branch twice |
| Coin distances | 4 min | One BFS from all coins |
| Meeting node and jumps | 9 min | `up`, `low`, what a jump covers |
| Code | 9 min | Two searches, two tables, one question method |
| Test | 5 min | a = b, star, one node above the other |
| Challenges and follow-ups | 4 min | Memory, changing coins |

**Where the time should go:** into the formula first, then into the sentence "a jump covers its start, but not its landing node". Most mistakes come from there.

**If you get stuck:**

1. If you don't see the formula, solve the question for a path. Mark a and b on it and a coin outside of them.
2. If you forget how the two nodes find each other, write Approach 2 and say that it is too slow for a path. Then replace single steps by jumps.
3. If a result is too large, the meeting node is probably missing in the minimum.
4. If you run out of time, a correct Approach 2 with a clear statement of its weakness is a good result.

## 9. Interviewer challenges

### About the idea

#### How do you know that the smallest `near` on the route is enough? The nearest coin of that node could lie on the other side of the route.

**What they are testing:** whether you proved the formula or guessed it.

**How to reason:** let x be the node with the smallest `near`, and suppose the way from x to its coin runs along the route for a while. What is `near` at the node where it leaves the route?

**What I say:** "If the way to the coin runs along the route from x to another node y, then y is closer to this coin than x. So `near[y]` would be smaller than `near[x]`, and x wasn't the minimum. For the best node, the detour really leaves the route at once."

**Nuance:** even without this argument, the number would be the length of a real walk. So the program could never print a value that is too small.

#### Why not go to the coin that is nearest to a?

**What they are testing:** whether you check a greedy shortcut.

**How to reason:** find a question where the coin near a lies in the wrong direction.

**What I say:** "In Example 2, for the question (5, 9), the nearest coin to 5 is in node 6, 4 steps away. From there to 9 it's 5 more, so 9 steps. But node 9 has a coin itself, and the direct route has 7 steps. The CSES example doesn't show the difference, all four answers are right with this rule."

**Nuance:** the nearest coin to b fails in the same way, by symmetry. And taking the better one of the two is not enough either: a coin next to the middle of a long route can be far from both ends.

### About the jumps

#### In the second loop, why from the longest jump to the shortest?

**What they are testing:** whether you understand the search for the meeting node.

**How to reason:** we climb a height that we don't know. Which order allows a decision for each power of two that is never taken back?

**What I say:** "I want to climb t − 1 edges, where t is the unknown distance to the meeting node. In binary, I find the digits of t − 1 from the largest place to the smallest. If a jump keeps the two nodes different, this digit is 1. After it, the rest is smaller than this jump length, so each length is needed at most once. From short to long, I'd take short jumps too early."

**Nuance:** in the first loop the height is known, so the order does not matter there.

#### Which nodes does `low[k][v]` contain?

**What they are testing:** precision about borders.

**How to reason:** take k = 0. A jump of one edge connects two nodes. Which of them is counted?

**What I say:** "Only v. In general 2^k nodes, from v upwards, without the landing node. So when I chain two jumps, no node is missing. The price is that the last node, the meeting node, has to be added by hand. Without it, the question (4, 4) of the first example would print about a billion, because the minimum would still be the starting value."

**Nuance:** for a minimum, counting a node twice does no harm. For a sum it would. With this definition the same tables work for sums.

## 10. Follow-up questions the interviewer might ask

**"The walk must visit all coins, not only one."**
That is [[cses-tree-coin-collecting-ii|Tree Coin Collecting II]]. The coins span a part of the tree, and most of its edges are used twice. The minimum on the route is not needed there, but the meeting node is.

**"The edges have lengths."**
Then a BFS from all coins is not enough for `near`. In a tree, two passes do it: from the leaves to the root, then from the root to the leaves, O(n). Or use [[cses-shortest-routes-i|Dijkstra's algorithm]] with all coins as starts, O(n log n). The rest stays the same, with sums of lengths instead of depths, probably in a `long`.

**"All questions are known before you have to answer. Can you use less than O(log n) per question?"**
Yes. Process the tree from the bottom and join each finished part with its parent in a union-find structure that also keeps the minimum on the way to its root. Each question is answered when its meeting node is reached. O((n + q) · α(n)) time with a very slowly growing α, and O(n + q) space.

**"Coins appear and disappear between the questions."**
Now `near` changes for many nodes at once, so the tables are not valid any more. A decomposition with centres, as on the [[cses-creating-offices|Creating Offices]] page, can maintain the nearest coin if coins are only added. For the minimum on a route on top of it, a more complex structure is needed. For rare changes, rebuilding everything in O(n log n) is the practical answer.

**"Print the walk, not only its length."**
Store in `low` the node with the smallest `near`, not only the value, and store for each node the neighbour that leads to its nearest coin. O(log n) to find the node, plus the length of the walk for printing.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only at a, b and their meeting node.** The best place for the detour can be any node of the route. For the question (5, 7) in Example 2 this gives `9` instead of `7` (verified). The CSES example does not show it.
- **Counting the detour once.** You have to come back. With `+ best` instead of `+ 2 * best`, the CSES example prints `2 2 0 2` (verified).
- **Forbidding repeated nodes** because the statement says "path". Then the question (3, 2) of the CSES example would have no answer.
- **Going to the coin nearest to a.** See the second challenge: `9` instead of `7`.

### Implementation mistakes

> [!MISTAKE] Forgetting the meeting node
> The jumps don't contain the node where they end. Without the line that adds `near` of the LCA, the CSES example prints `4 3 1073741824 1073741824` (verified). Only one of the four answers is right. For a = b no jump is made at all, so the minimum is still the starting value.

- **Leaving out the last step** when a and b are still different after the second loop. Example 2 then gives `5` instead of `7` for (5, 7) (verified). The CSES example is still right, because there one node is always above the other.
- **Changing `a` before reading `low[k][a]`.** Then the numbers of the wrong jump are used. For (5, 3) in Example 2, the program prints `4` instead of `6` (verified).
- **17 levels instead of 18.** 2^17 is 131,072, and a path has depth 199,999. On a path with 200,000 nodes and a coin only in node 1, the question (10, 200000) gives `199990` instead of `200008` (verified).
- **A list object for each node, and `Scanner` for the input.** Both work, but they use much more time and memory than arrays and a `StreamTokenizer`.

## 12. Pattern recognition

**The pattern:** many questions about routes in a tree. Prepare a number for each node, then combine these numbers along the route with jumps upwards.

**Signals in the problem statement:**

- A tree that does not change, and up to 2 · 10^5 questions with two nodes each.
- The answer combines something along the direct route: a minimum, a maximum or a sum.
- "The nearest special node" for every node: one search from all special nodes together.
- A tree can be a path, so walking along the route is too slow.

**Related problems in this list:**

- [[cses-company-queries-i|Company Queries I]]: only the jumps, "who is k levels above me".
- [[cses-company-queries-ii|Company Queries II]]: the lowest common ancestor.
- [[cses-distance-queries|Distance Queries]]: the length of the route, without coins.
- [[cses-nearest-shops|Nearest Shops]]: distances to the nearest special node in a general graph.
- [[cses-tree-coin-collecting-ii|Tree Coin Collecting II]]: all coins instead of one.

**Takeaway:** in a tree, a detour is a branch that you walk twice. Separate what depends on the question (the route) from what doesn't (the distance to a coin).

## 13. 60-second revision card

**Key insight:** answer = distance(a, b) + 2 · (smallest distance to a coin among the nodes on the route from a to b).

**Invariant:** at each moment, the minimum covers all nodes that a and b have left. The nodes where they stand are not in it yet.

**Complexity:** O((n + q) · log n) time and O(n · log n) space.

**Code skeleton:**

```java title="Tree Coin Collecting I, compact"
import java.io.IOException;
import java.io.StreamTokenizer;

public class Main {
    static int[][] up = new int[18][], low = new int[18][];
    static StreamTokenizer in;

    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)));
        int n = read(), q = read(), size = 0;
        int[] near = new int[n + 1], queue = new int[n], depth = new int[n + 1], parent = new int[n + 1];
        java.util.Arrays.fill(near, 1 << 29);
        for (int v = 1; v <= n; v++) if (read() == 1) { near[v] = 0; queue[size++] = v; }
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int e = 1; e < 2 * n - 1; e += 2) {
            int a = read(), b = read();
            to[e] = b; next[e] = head[a]; head[a] = e;
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;
        }
        for (int i = 0; i < size; i++) {                    // from all coins at once
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (near[to[e]] <= near[queue[i]] + 1) continue;
                near[to[e]] = near[queue[i]] + 1;
                queue[size++] = to[e];
            }
        }
        queue[0] = 1;
        size = 1;
        for (int i = 0; i < size; i++) {                    // parents and depths
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (to[e] == parent[queue[i]]) continue;
                parent[to[e]] = queue[i];
                depth[to[e]] = depth[queue[i]] + 1;
                queue[size++] = to[e];
            }
        }
        up[0] = parent;
        low[0] = near;
        for (int k = 1; k < 18; k++) {
            up[k] = new int[n + 1];
            low[k] = new int[n + 1];
            for (int v = 0; v <= n; v++) {
                up[k][v] = up[k - 1][up[k - 1][v]];
                low[k][v] = Math.min(low[k - 1][v], low[k - 1][up[k - 1][v]]);
            }
        }
        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int a = read(), b = read(), best = near[a], total = depth[a] + depth[b];
            if (depth[a] < depth[b]) { int t = a; a = b; b = t; }
            for (int k = 17; k >= 0; k--) {
                if (depth[a] - depth[b] >= 1 << k) { best = Math.min(best, low[k][a]); a = up[k][a]; }
            }
            for (int k = 17; k >= 0; k--) {
                if (up[k][a] == up[k][b]) continue;
                best = Math.min(best, Math.min(low[k][a], low[k][b]));
                a = up[k][a];
                b = up[k][b];
            }
            best = Math.min(best, Math.min(near[a], near[b]));
            if (a != b) a = parent[a];
            out.append(total - 2 * depth[a] + 2 * Math.min(best, near[a])).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- The detour counts twice.
- A jump covers its start, not its landing node. Add the meeting node.
- Long jumps first when both nodes climb.
- 18 levels, no recursion, fast input.

**What to say in one breath:** "The direct route must be walked anyway, and a coin beside it costs its branch twice. So I need the route length and the smallest coin distance on it. One BFS from all coins gives the coin distances. Jumps of 1, 2, 4, 8 edges, each with its smallest number, let me climb from a and b to their meeting node in about 36 moves."
