---
problemId: cses-tree-coin-collecting-ii
title: Tree Coin Collecting II
source: cses
sourceUrl: https://cses.fi/problemset/task/3149
difficulty: hard
patterns: [advanced-graphs, trees, tree-dp, lowest-common-ancestor, binary-lifting]
relatedLessons: [a11-tree-dp, a8-bfs, a9-permutations, a12-sparse-tables, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a tree with n nodes: all nodes are connected, and there is exactly one route between any two of them. Some nodes contain a coin.

Then there are q questions. Each one gives two nodes a and b. You start in a, you must end in b, and on the way you must visit **every** node with a coin. You may use nodes and edges more than once. What is the smallest number of steps?

**Example 1** (the CSES example)

- Input: 5 nodes, coins in 1 and 4, edges 2–4, 2–3, 1–3, 3–5, questions (1, 5), (3, 2), (4, 4), (5, 5)
- Output: `6`, `5`, `6`, `8`
- Why: from 1 to 5, walk 1, 3, 2, 4, 2, 3, 5. From 3 to 2, walk 3, 1, 3, 2, 4, 2. From 4 to 4, go to node 1 and back.

**Example 2** (an extra example)

- Input: 9 nodes, coins in 3, 5 and 8, edges 1–2, 2–3, 2–5, 1–8, 3–4, 1–6, 6–7, 6–9, questions (4, 7), (7, 9), (5, 5), (3, 8), (4, 4)
- Output: `9`, `12`, `8`, `5`, `10`
- Why: from 4 to 7, one best walk is 4, 3, 2, 5, 2, 1, 8, 1, 6, 7. It has 9 steps.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n.
- At least one node has a coin.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It looks like a problem about finding the best order of the coins. Find out why the order is not the difficulty here.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw Example 2. Solve the question (5, 5) by hand. How often does your walk use each edge?
3. Now solve (3, 8). Which edges are used once, and which twice? Which are never used?
4. Move the start from 3 to 4. What changes?
5. Find a formula for one question. Then think about 200,000 questions: which part of it is the same for all?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you come back to where you started, each edge that you need is used exactly twice. If you end somewhere else, the edges between start and end are used only once.

> [!HINT] Hint 2: the kind of tool you need
> The coins span a fixed part of the tree: all edges that have a coin on both sides. This part is the same for every question. For a node outside of it, you need the place where its way enters this part, and the number of steps to it.

> [!HINT] Hint 3: almost the whole plan
> Hang the tree below a node with a coin. Mark every node that has a coin in it or below it: these nodes are the coin part, with E edges. For each node, store the first marked node on the way up (its gate) and the steps to it. The answer is steps(a) + steps(b) + 2 · E − distance(gate of a, gate of b). Find the distance of two nodes with jumps of 1, 2, 4, 8, … edges upwards.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 9, 12, 8, 5, 10
- [ ] My program is right if there is only one coin
- [ ] My program is right if node 1 has no coin and lies outside of all routes between coins
- [ ] a and b may both be far away from all coins, on the same branch
- [ ] A path with 200,000 nodes and 200,000 questions fits into the time

## 3. Interview script: understand the problem (≈5 min)

**Me:** I start in a, visit all coins in any order, and end in b. I may repeat nodes. The order is my choice?

**Interviewer:** Yes. Only the number of steps counts.

**Me:** In a general graph this is a version of the traveling salesman problem, which is very hard. Here the graph is a tree, and that must be the point. Let me draw your second example.

```mermaid title="Example 2. Coins in 3, 5 and 8"
flowchart TD
    A((1)) --- B((2))
    A --- F((6))
    A --- H(("8 coin"))
    B --- C(("3 coin"))
    B --- E(("5 coin"))
    C --- D((4))
    F --- G((7))
    F --- I((9))
```

**Me:** First the question (5, 5): start and end are the same. I go 5, 2, 3, 2, 1, 8, 1, 2, 5. That's 8 steps, over the edges 5–2, 2–3, 2–1 and 1–8. Each of these four edges is used twice.

**Interviewer:** Can you do it with fewer steps?

**Me:** No. Each of these edges has a coin on the far side. I have to cross it to get there, and I have to cross it again to come back.

**Interviewer:** And if you end in another node?

**Me:** Then I don't come all the way back. For (3, 8), I walk 3, 2, 5, 2, 1, 8. That's 5 steps. The edges between 3 and 8 are used once, and only 2–5 is used twice. So it's 8 minus the distance from 3 to 8.

**Me:** One more question: may a or b be far away from the coins?

**Interviewer:** They can be any nodes.

**Me:** Then I first have to walk to the area of the coins. I'll keep that apart.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | One pass over the tree per question is 4 · 10^10 steps. The common part must be prepared once. |
| The graph is a tree | Each edge splits the tree into two sides. I can count for each edge how often it must be used. |
| At least one node has a coin | There is a coin that I can take as the top of my drawing. |
| Up to all n nodes have a coin | Trying orders of the coins is hopeless. |
| Time limit 1 s | Read up to about 10^6 numbers fast, and write once at the end. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any order of the coins is allowed | The shape of the tree decides the length, not an order that I must search for. |
| Nodes and edges may be repeated | Edges to side branches are used twice. |
| a and b can be anywhere | Both can lie outside of the area of the coins, even on the same branch. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A coin in a or b counts as visited at once | The walk visits its start and its end. Example 1 agrees: the question (4, 4) costs 6, the way to node 1 and back. |
| The coins stay for the next question | All questions use the same coins, so the preparation is valid for all. |

### Edge cases I will keep in mind

- One node: n = 1. The answer is 0.
- Only one coin, in a node other than 1. The area of the coins has no edges.
- a and b outside, on the same branch: (7, 9) and (4, 4) in Example 2.
- Every node has a coin.
- A path with coins only at its two ends.
- The largest answer: a path with 200,000 nodes, a coin at the far end, and a = b.

## 4. Think out loud: from first idea to best solution

> "I could try every order of the coins. Then I notice that the order doesn't matter much: what matters is which edges must be used, and how often. For one question I can count these edges in one pass. Almost all of them are the same for every question, namely the edges between the coins. So I count them once. What remains for a question is how a and b are connected to this part, and the distance between the two places. For the distance I need a fast way to find the meeting node of two nodes."

### Approach 1: Try every order of the coins (too slow)

#### What I say out loud

> "I compute the distances between all nodes. Then I try every order in which the coins can be visited, add up the distances, and take the smallest sum."

#### Intuition

Between two coins, I always take the direct route. So a walk is determined by the order of the coins. These are the orders for the question (4, 7), where k = 3 coins give 3! = 6 orders.

```mermaid title="All orders for the question (4, 7), with the steps of each part"
flowchart TD
    S["start 4"] -->|1| C["3"]
    S -->|3| E["5"]
    S -->|4| H["8"]
    C -->|2| C5["5, then 8, then 7: total 9"]
    C -->|3| C8["8, then 5, then 7: total 11"]
    E -->|2| E3["3, then 8, then 7: total 11"]
    E -->|3| E8["8, then 3, then 7: total 13"]
    H -->|3| H3["3, then 5, then 7: total 13"]
    H -->|3| H5["5, then 3, then 7: total 13"]
```

Notice that no total is even. When the walk changes its order, it uses some edges two more times. That is a hint that the edges are worth a closer look.

#### Algorithm

1. Read the tree into the arrays `head`, `next` and `to`. They hold a chain of edges for each node, as explained in [[cses-creating-offices|Creating Offices]].
2. Compute the distances from each node with a [[a8-bfs|breadth-first search]] (BFS): first the start, then all nodes at distance 1, then distance 2, and so on.
3. For each question, choose the first coin, then the second one, and so on, with a recursion. `used` marks the coins that were visited. After each choice, take the mark back and try the next coin.
4. When no coin is left, add the distance to b. Return the smallest sum.

#### Why it is correct

Take a best walk, and write down the coins in the order of their first visits. Between two of them, the walk has at least as many steps as their distance. So the sum for this order is not longer than the walk. The recursion tries this order too. And each sum belongs to a real walk that visits all coins.

#### Dry run

Example 2, question (4, 7). The table shows what `visitRest` returns.

| Position | Coins left | Choices (step + rest) | Best |
|---|---|---|---|
| 3, after 4 | 5, 8 | to 5: 2 + 6, to 8: 3 + 7 | 8 |
| 5, after 4 | 3, 8 | to 3: 2 + 6, to 8: 3 + 7 | 8 |
| 8, after 4 | 3, 5 | to 3: 3 + 6, to 5: 3 + 6 | 9 |
| **4, start** | 3, 5, 8 | to 3: 1 + 8, to 5: 3 + 8, to 8: 4 + 9 | **9** |

After the choice "3 first", the mark of coin 3 is removed, and then coin 5 is tried as the first one. In total there are 16 calls. The program prints `9`.

#### Java code

```java title="Approach 1: try every order of the coins (only for small numbers of coins)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the edges of each node
    static int[] coins;                                     // the nodes with a coin

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        int[][] dist = new int[n + 1][];
        for (int v = 1; v <= n; v++) dist[v] = distancesFrom(v, n);
        coins = new int[n];
        int k = 0;
        for (int v = 1; v <= n; v++) if (coin[v]) coins[k++] = v;
        coins = java.util.Arrays.copyOf(coins, k);

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int a = read(in), b = read(in);
            out.append(visitRest(a, b, k, new boolean[k], dist)).append('\n');
        }
        System.out.print(out);
    }

    /** The shortest way from v over all coins that are not used yet, and then to b. */
    static int visitRest(int v, int b, int left, boolean[] used, int[][] dist) {
        if (left == 0) return dist[v][b];
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < coins.length; i++) {            // coins[i] = the next coin
            if (used[i]) continue;
            used[i] = true;
            best = Math.min(best, dist[v][coins[i]] + visitRest(coins[i], b, left - 1, used, dist));
            used[i] = false;                                // undo
        }
        return best;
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

**O(n² + q · k!)** calls and distances, where k is the number of coins. (Each call also looks at all k coins, so the work is up to about k times larger.) For 10 coins there are 3.6 million orders for each question. For 20 coins there are 2.4 · 10^18.

#### Space complexity

**O(n²)** for all distances, and O(k) for the open calls.

#### The bridge to the next approach

> "I could store results for sets of coins, as one does for the traveling salesman problem. That still doubles with every coin. But I haven't used the tree yet. Cut one edge: the tree falls into two sides. If there's a coin on the side away from a, I must cross this edge. If b is on that side, I may stay there. If not, I must come back. So for every edge I know the smallest number of uses, without thinking about an order. And maybe a walk exists that needs no more than that."

### Approach 2: Count the edges that must be used (too slow)

#### What I say out loud

> "I hang the tree below a. An edge is needed if there's a coin or b below it. Each needed edge is used twice, once down and once up, except the edges on the way to b. They're used once. So the answer is two times the number of needed edges, minus the distance from a to b."

#### Intuition

Here is Example 2 hanging below a = 4, for the question (4, 7).

```mermaid title="Example 2 below a = 4, with b = 7. The numbers say how often an edge is used"
flowchart TD
    D["4 = a"] -->|1| C["3 coin"]
    C -->|1| B["2"]
    B -->|2| E["5 coin"]
    B -->|1| A["1"]
    A -->|2| H["8 coin"]
    A -->|1| F["6"]
    F -->|1| G["7 = b"]
    F -->|0| I["9"]
```

Notice the three kinds of edges. The way from a to b is used once. The branches with a coin (5 and 8) are used twice. The branch to 9 has no coin and is not used. The sum is 9.

Walking like this is a **depth-first tour**: at each node, first go into the side branches with coins and come back from each, and take the branch with b last.

#### Algorithm

1. A BFS from a gives `parent`, `depth`, and a list of the nodes, level by level.
2. `needed[v]` is true at first if v has a coin or v = b.
3. Go through the list from the end, without a. If `needed[v]` is true, count the edge from v to its parent, and mark the parent as needed.
4. The answer is 2 · edges − `depth[b]`.

#### Why it is correct

**No walk is shorter.** Take an edge with a coin or b below it. The walk starts above it, so it must cross the edge at least once. If b is not below it, the walk must also come back, so it crosses the edge at least twice. The edges with b below them are exactly the `depth[b]` edges between a and b.

**The tour reaches this number.** It enters each needed side branch once and leaves it once. At every node it takes the branch with b last, and it does not return from there. So the edges to b are used once, all other needed edges twice, and the rest never.

#### Dry run

Example 2, question (4, 7). The list from the root 4 is 4, 3, 2, 5, 1, 6, 8, 9, 7. From the end:

| v | Parent | `needed[v]` | Why | Edges so far |
|---|---|---|---|---|
| 7 | 6 | true | b | 1 |
| 9 | 6 | false | no coin | 1 |
| 8 | 1 | true | coin | 2 |
| 6 | 1 | true | 7 is below | 3 |
| 1 | 2 | true | 8 and 6 are below | 4 |
| 5 | 2 | true | coin | 5 |
| 2 | 3 | true | 5 and 1 are below | 6 |
| 3 | 4 | true | coin | 7 |

There are 7 needed edges, and `depth[7]` is 5. The answer is 2 · 7 − 5 = `9`.

#### Java code

```java title="Approach 2: count the edges that must be used (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below a

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) out.append(countEdges(read(in), read(in), n, coin)).append('\n');
        System.out.print(out);
    }

    /** Hangs the tree below a and counts the edges that have a coin or b below them. */
    static int countEdges(int a, int b, int n, boolean[] coin) {
        int[] order = levelOrder(a, n);
        boolean[] needed = coin.clone();                    // a coin or b, here or below
        needed[b] = true;
        int edges = 0;
        for (int i = n - 1; i > 0; i--) {                   // children before parents, without a
            int v = order[i];
            if (!needed[v]) continue;
            edges++;                                        // the edge from v to its parent
            needed[parent[v]] = true;
        }
        return 2 * edges - depth[b];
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

    /** All nodes, level by level from the root. Also fills parent and depth. */
    static int[] levelOrder(int root, int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = root;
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

**O(n · q).** Each question goes over the whole tree twice. For the largest input that is at least 8 · 10^10 steps, and at a rough 10^8 simple steps per second more than 13 minutes.

#### Space complexity

**O(n)** for the arrays.

#### The bridge to the next approach

> "For each question I hang up the whole tree again and count nearly the same edges. Which edges change with the question? In Example 2, the edges 3–2, 2–5, 2–1 and 1–8 have coins on both sides. They're needed for every question. All other edges are used only because a or b lies out there. So I separate them: the fixed part between the coins, and the ways from a and from b to this part."

### Approach 3: Prepare the coin tree once, then climb (too slow for deep trees)

#### What I say out loud

> "The coins span a small tree inside the big one. I call it the coin tree. It has E edges. From a I walk to the nearest node of the coin tree, its gate. From b the same. Inside the coin tree I need two times E, minus the distance between the two gates."

#### Intuition

The **coin tree** consists of all nodes that lie on a route between two coins, and of the coins themselves. (In general graphs, a cheapest tree that connects given nodes is called a Steiner tree. In a tree there is only one choice.)

A trick makes it easy to find: hang the tree below a node with a coin. Then a node belongs to the coin tree exactly if there is a coin in it or below it. The route from this coin to the root leads through the node.

```text
hanging below coin 3               [ ] = coin tree, E = 4 edges

              [3]                  gate   hang
             /   \
           4      [2]              4:  3     1
                 /   \
              [5]     [1]
                     /   \
                   6      [8]      6:  1     1
                  / \
                 7   9             7:  1     2      9:  1     2
```

`gate[v]` is the first coin tree node on the way up from v, and `hang[v]` is the number of steps to it. For a node inside the coin tree, the gate is the node itself, with 0 steps.

Notice that the only way from node 7 to any coin leads through its gate 1.

**The formula:**

answer = `hang[a]` + `hang[b]` + 2 · E − distance(`gate[a]`, `gate[b]`)

For (4, 7): 1 + 2 + 8 − distance(3, 1) = 11 − 2 = 9.

#### Algorithm

1. Choose the root: any node with a coin. A BFS from it gives `parent`, `depth` and the list of nodes.
2. Go through the list from the end: a node is inside if it has a coin or a child that is inside. Count the inside nodes. E is this number minus 1.
3. Go through the list from the beginning: an inside node is its own gate with `hang` = 0. Any other node takes the gate of its parent, and `hang` of the parent + 1.
4. For each question, find the distance of the two gates: always move the deeper one to its parent, until both are equal, and count the steps. Then use the formula.

#### Why it is correct

I compare the formula with the count from Approach 2: how often must each edge be used?

- **An edge of the coin tree** has a coin on each side. If a and b are on different sides, it must be crossed at least once. If they are on the same side, at least twice, because the walk has to visit the other side and come back. The edges that separate a and b are those between the two gates. This gives 2 · E − distance(`gate[a]`, `gate[b]`).
- **An edge between a and its gate** separates a from all coins. If b is on the side of the coins, one crossing is enough. If b is on the same side as a, there must be two. In this case, the edge also lies between b and its gate, so the formula counts it once in `hang[a]` and once in `hang[b]`.
- **All other edges** are not needed.

So no walk is shorter. And this walk has exactly this length: go from a to its gate, make a tour through the coin tree that takes the branch with the gate of b last, and go from the gate of b to b.

**Why both gates can be equal:** for (7, 9), both are 1. The distance is 0, and the coin tree is walked with all edges twice. The edge 6–1 is used twice, once in each `hang`. It would be a mistake to subtract the distance from a to b here.

#### Dry run

Example 2, root 3. First the preparation.

| Node | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|
| `parent` | 2 | 3 | – | 3 | 2 | 1 | 6 | 1 | 6 |
| `depth` | 2 | 1 | 0 | 1 | 2 | 3 | 4 | 3 | 4 |
| inside? | yes | yes | yes | no | yes | no | no | yes | no |
| `gate` | 1 | 2 | 3 | 3 | 5 | 1 | 1 | 8 | 1 |
| `hang` | 0 | 0 | 0 | 1 | 0 | 1 | 2 | 0 | 2 |

There are 5 inside nodes, so E = 4. Now all five questions:

| Question | Gates | Climb | Distance | hang(a) + hang(b) + 8 − distance |
|---|---|---|---|---|
| (4, 7) | 3, 1 | 1 → 2 → 3 | 2 | 1 + 2 + 8 − 2 = **9** |
| (7, 9) | 1, 1 | none | 0 | 2 + 2 + 8 − 0 = **12** |
| (5, 5) | 5, 5 | none | 0 | 0 + 0 + 8 − 0 = **8** |
| (3, 8) | 3, 8 | 8 → 1 → 2 → 3 | 3 | 0 + 0 + 8 − 3 = **5** |
| (4, 4) | 3, 3 | none | 0 | 1 + 1 + 8 − 0 = **10** |

#### Java code

```java title="Approach 3: prepare the coin tree once, then climb (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below a coin
    static int[] gate, hang;                                // nearest node of the coin tree, steps to it
    static int coinEdges;                                   // number of edges in the coin tree

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        int root = 1;
        while (!coin[root]) root++;
        findCoinTree(levelOrder(root, n), coin);

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int a = read(in), b = read(in);
            int inside = climb(gate[a], gate[b]);
            out.append(hang[a] + 2 * coinEdges - inside + hang[b]).append('\n');
        }
        System.out.print(out);
    }

    /** The distance of two nodes: always move the deeper one to its parent. */
    static int climb(int a, int b) {
        int steps = 0;
        for (; a != b; steps++) {
            if (depth[a] >= depth[b]) a = parent[a];
            else b = parent[b];
        }
        return steps;
    }

    /** Finds the coin tree, and for every node its gate and the way to it. The root has a coin. */
    static void findCoinTree(int[] order, boolean[] coin) {
        boolean[] inside = coin.clone();                    // a coin here or below
        int nodes = 0;
        for (int i = order.length - 1; i >= 0; i--) {       // children before parents
            int v = order[i];
            if (!inside[v]) continue;
            inside[parent[v]] = true;
            nodes++;
        }
        coinEdges = nodes - 1;
        gate = new int[order.length + 1];
        hang = new int[order.length + 1];
        for (int v : order) {                               // parents before children
            gate[v] = inside[v] ? v : gate[parent[v]];
            hang[v] = inside[v] ? 0 : hang[parent[v]] + 1;
        }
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

    /** All nodes, level by level from the root. Also fills parent and depth. */
    static int[] levelOrder(int root, int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = root;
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

**O(n + q · h)**, where h is the height of the tree below the root. The preparation is three loops over the nodes. A question climbs at most 2h steps, and only inside the coin tree. If the tree is a path with coins at both ends, the coin tree is the whole path. Then two random nodes are about 67,000 steps apart, and 200,000 questions need more than 10^10 steps.

#### Space complexity

**O(n)**, some arrays.

#### The bridge to the next approach

> "Three of the four numbers in the formula are ready before the question comes. Only the distance of the gates is searched step by step. The distance of two nodes is depth plus depth, minus two times the depth of the node where their ways upwards meet. So I need only this meeting node, and I don't care about what lies between. That's a standard question on trees, and jumps of 1, 2, 4, 8, … edges answer it."

### Approach 4: Find the meeting node with jumps (recommended)

#### What I say out loud

> "I keep the formula. For the distance of the two gates, I prepare `up[k][v]`, the node 2^k edges above v. First I lift the deeper gate to the level of the other one. Then I lift both with the largest jumps that keep them different. Their common parent is the meeting node."

#### Intuition

The node where two ways upwards meet for the first time is the **lowest common ancestor** (LCA). With it, a distance needs no counting:

```text
question (5, 8): both are gates themselves

depth 0      [3]
              |
depth 1      [2]        <- LCA of 5 and 8, depth 1
            /   \
depth 2   [5]   [1]
                  \
depth 3           [8]

distance = depth(5) + depth(8) - 2 * depth(LCA) = 2 + 3 - 2 = 3
```

Notice that the part above the LCA is contained in both depths. That is why its depth is subtracted twice.

The table `up` is **binary lifting**. A jump of 2^k edges is two jumps of 2^(k−1) edges, so each entry comes from two entries of the row before. [[cses-tree-coin-collecting-i|Tree Coin Collecting I]] explains step by step how two nodes climb to their LCA. There, each jump also carries a minimum. Here the plain jumps are enough.

#### Algorithm

1. Root, coin tree, `gate`, `hang` and E as in Approach 3.
2. `up[0]` = `parent`. For k = 1 to 17: `up[k][v]` = `up[k-1][up[k-1][v]]`. The number 0 means "above the root", and `up[k][0]` = 0.
3. For a question, take the two gates. Lift the deeper one by the difference of the depths: one jump for each digit 1 in the binary form of the difference.
4. For k from 17 down to 0: if the two landing nodes are different, jump with both.
5. If the nodes are equal, this is the LCA. If not, it is their parent.
6. distance = depth + depth − 2 · depth(LCA), and the answer is `hang[a]` + `hang[b]` + 2 · E − distance.

#### Why it is correct

The formula was proved in Approach 3. For the distance: above the LCA, the ways of the two nodes are the same, and below it they have no common node. So the direct route goes up from one node to the LCA and down to the other.

The loop in step 4 keeps two facts true: both nodes are on the same level, and they are different (if they were different at the start). A jump that would land both on the same node is not taken, because this node could be above the LCA. From the largest jump to the smallest, the two nodes climb as far as they can, to the level right below the LCA.

**The 30-second version to say to the interviewer:**

> "The coins span a smaller tree with E edges. To visit all of it and come back takes two times E steps. If I leave it at another place than where I came in, I save the distance between these two places. So the answer is: from a to the coin tree, two E minus the distance of the two gates, and from the coin tree to b. I root the tree at a coin. Then a node is in the coin tree if there's a coin below it, and one pass down gives each node its gate. The distance comes from the lowest common ancestor with binary lifting. Preparation n log n, and log n per question."

#### Dry run

Example 2, root 3, E = 4. The first rows of the table `up`:

| Node v | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|
| `up[0]` (1 edge) | 2 | 3 | 0 | 3 | 2 | 1 | 6 | 1 | 6 |
| `up[1]` (2 edges) | 3 | 0 | 0 | 0 | 3 | 2 | 1 | 2 | 1 |
| `up[2]` (4 edges) | 0 | 0 | 0 | 0 | 0 | 0 | 3 | 0 | 3 |

| Question | Gates | Lift the deeper one | Both | LCA | Distance | Answer |
|---|---|---|---|---|---|---|
| (4, 7) | 3, 1 | 1 by 2 edges: k = 1, to 3 | equal | 3 | 0 + 2 − 0 = 2 | 1 + 2 + 8 − 2 = **9** |
| (7, 9) | 1, 1 | no difference | equal | 1 | 2 + 2 − 4 = 0 | 2 + 2 + 8 − 0 = **12** |
| (3, 8) | 3, 8 | 8 by 3 edges: k = 0 to 1, k = 1 to 3 | equal | 3 | 0 + 3 − 0 = 3 | 0 + 0 + 8 − 3 = **5** |
| (5, 8) | 5, 8 | 8 by 1 edge: k = 0, to 1 | 5 and 1: every jump would land on the same node | parent 2 | 2 + 3 − 2 = 3 | 0 + 0 + 8 − 3 = **5** |

#### Java code

```java title="Approach 4: find the meeting node with jumps (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 is more than any depth
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below a coin
    static int[] gate, hang;                                // nearest node of the coin tree, steps to it
    static int coinEdges;                                   // number of edges in the coin tree
    static int[][] up;                                      // up[k][v] = the node 2^k edges above v, or 0

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        int root = 1;
        while (!coin[root]) root++;
        findCoinTree(levelOrder(root, n), coin);

        up = new int[LEVELS][];
        up[0] = parent;
        for (int k = 1; k < LEVELS; k++) {
            up[k] = new int[n + 1];
            for (int v = 1; v <= n; v++) up[k][v] = up[k - 1][up[k - 1][v]];
        }

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int a = read(in), b = read(in);
            int inside = distance(gate[a], gate[b]);        // the only part that is walked once
            out.append(hang[a] + 2 * coinEdges - inside + hang[b]).append('\n');
        }
        System.out.print(out);
    }

    static int distance(int a, int b) {
        int total = depth[a] + depth[b];
        if (depth[a] < depth[b]) {                          // a is the deeper one
            int t = a; a = b; b = t;
        }
        int gap = depth[a] - depth[b];
        for (int k = 0; k < LEVELS; k++) {                  // lift a to the level of b
            if ((gap & (1 << k)) != 0) a = up[k][a];
        }
        for (int k = LEVELS - 1; k >= 0; k--) {             // lift both, as long as they do not meet
            if (up[k][a] == up[k][b]) continue;
            a = up[k][a];
            b = up[k][b];
        }
        int meet = a == b ? a : parent[a];
        return total - 2 * depth[meet];
    }

    /** Finds the coin tree, and for every node its gate and the way to it. The root has a coin. */
    static void findCoinTree(int[] order, boolean[] coin) {
        boolean[] inside = coin.clone();                    // a coin here or below
        int nodes = 0;
        for (int i = order.length - 1; i >= 0; i--) {       // children before parents
            int v = order[i];
            if (!inside[v]) continue;
            inside[parent[v]] = true;
            nodes++;
        }
        coinEdges = nodes - 1;
        gate = new int[order.length + 1];
        hang = new int[order.length + 1];
        for (int v : order) {                               // parents before children
            gate[v] = inside[v] ? v : gate[parent[v]];
            hang[v] = inside[v] ? 0 : hang[parent[v]] + 1;
        }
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

    /** All nodes, level by level from the root. Also fills parent and depth. */
    static int[] levelOrder(int root, int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = root;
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

**O((n + q) · log n).** The table has 18 rows with n entries, 3.6 million steps. Each question runs two loops with 18 rounds, 7.2 million rounds for all questions. All other loops are O(n). At a rough 10^8 simple steps per second, the whole program needs a few tenths of a second.

#### Space complexity

**O(n · log n):** 18 · 200,001 `int` values, about 14 MB. No recursion is used.

#### The bridge to the next approach

> "This is fast enough, and I'd stop here. But the questions could be many more than the nodes, say 10^8. Then the two loops per question are the main cost. The meeting node is somewhere between a and b, if I write the nodes in a good order. If it's the one with the smallest depth in a range of a list, two table lookups answer the question."

### Alternative: Answer each question with two lookups

#### What I say out loud

> "I list the nodes so that each node comes directly before all nodes below it. Next to each node I write the depth of its parent. For two gates, I take the smallest of these numbers between them in the list. That's the depth of the meeting node. A sparse table finds the smallest number in any range with two lookups."

#### Intuition

This order is called **preorder**: a node, then the whole block of its first child, then the whole block of the next child, and so on.

```text
place           0   1   2   3   4   5   6   7   8
node            3   4   2   5   1   6   9   7   8
parent depth   -1   0   0   1   1   2   3   3   2
                            ^   |_______________|
                            5           8 is at the end of this range
```

For the gates 5 (place 3) and 8 (place 8), look at the places 4 to 8, so without the left one. The smallest number is 1. It stands at node 1, whose parent 2 is the meeting node, with depth 1.

Notice why the left place is left out. If one gate is above the other, it stands on the left, and its own parent would be too high.

#### Algorithm

1. Prepare the coin tree as before.
2. Compute the size of the subtree of each node, from the end of the BFS list. Then, from the beginning, each node gets the next free block inside the block of its parent. So no recursion is needed.
3. Build a [[a12-sparse-tables|sparse table]]: `least[k][i]` is the smallest number in the 2^k places from i on. It comes from two halves of the row before.
4. For two different gates with the places l < r: the range is l + 1 to r. Take the largest 2^k that fits. One block starts at the left border and one ends at the right border. They may overlap, which does no harm for a minimum.
5. distance = depth + depth − 2 · minimum.

#### Why it is correct

Let c be the LCA of the two gates. All places from l + 1 to r belong to nodes below c, because the block of c contains both gates, and c itself is at place l or before it. So each parent in the range is c or a node below c, and no number is smaller than depth(c). And one node in the range is a child of c, namely the one whose block contains the right gate. Its number is depth(c). So the minimum is exactly depth(c).

#### Dry run

Example 2, question (4, 7): the gates are 3 (place 0) and 1 (place 4). The range is 1 to 4 with the numbers 0, 0, 1, 1. With k = 2, one block of 4 covers it. The minimum is 0, and the distance is 0 + 2 − 0 = 2. The answer is 1 + 2 + 8 − 2 = `9`.

Question (5, 8): the range is 4 to 8 with 1, 2, 3, 3, 2. Two blocks of 4 cover it.

| Block | Places | Smallest |
|---|---|---|
| left | 4 to 7 | 1 |
| right | 5 to 8 | 2 |

The minimum is 1, the distance is 2 + 3 − 2 = 3, and the answer is 0 + 0 + 8 − 3 = `5`.

#### Java code

```java title="Alternative: answer each question with two lookups"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // the edges of each node
    static int[] parent, depth;                             // in the tree that hangs below a coin
    static int[] gate, hang;                                // nearest node of the coin tree, steps to it
    static int coinEdges;                                   // number of edges in the coin tree
    static int[] place;                                     // place of a node in the list "parent first"
    static int[][] least;                                   // least[k][i]: smallest value in 2^k places from i

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        boolean[] coin = new boolean[n + 1];
        for (int v = 1; v <= n; v++) coin[v] = read(in) == 1;
        readEdges(in, n);
        int root = 1;
        while (!coin[root]) root++;
        int[] order = levelOrder(root, n);
        findCoinTree(order, coin);
        buildList(order, n);

        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int a = read(in), b = read(in);
            int inside = distance(gate[a], gate[b]);
            out.append(hang[a] + 2 * coinEdges - inside + hang[b]).append('\n');
        }
        System.out.print(out);
    }

    /** Lists each node directly before all nodes below it, and prepares the smallest parent depths. */
    static void buildList(int[] order, int n) {
        int[] size = new int[n + 1], free = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            size[order[i]]++;
            size[parent[order[i]]] += size[order[i]];
        }
        place = new int[n + 1];
        int[] parentDepth = new int[n];
        for (int v : order) {                               // parents before children
            int p = parent[v];
            place[v] = free[p];                             // the next free block below p
            free[p] += size[v];
            free[v] = place[v] + 1;
            parentDepth[place[v]] = depth[v] - 1;
        }
        int levels = 32 - Integer.numberOfLeadingZeros(n);
        least = new int[levels][];
        least[0] = parentDepth;
        for (int k = 1; k < levels; k++) {
            int half = 1 << (k - 1), count = n - (1 << k) + 1;
            least[k] = new int[count];
            for (int i = 0; i < count; i++) least[k][i] = Math.min(least[k - 1][i], least[k - 1][i + half]);
        }
    }

    static int distance(int a, int b) {
        if (a == b) return 0;
        int from = Math.min(place[a], place[b]) + 1, end = Math.max(place[a], place[b]) + 1;
        int k = 31 - Integer.numberOfLeadingZeros(end - from);          // two blocks of 2^k cover the range
        int meetDepth = Math.min(least[k][from], least[k][end - (1 << k)]);
        return depth[a] + depth[b] - 2 * meetDepth;
    }

    /** Finds the coin tree, and for every node its gate and the way to it. The root has a coin. */
    static void findCoinTree(int[] order, boolean[] coin) {
        boolean[] inside = coin.clone();                    // a coin here or below
        int nodes = 0;
        for (int i = order.length - 1; i >= 0; i--) {       // children before parents
            int v = order[i];
            if (!inside[v]) continue;
            inside[parent[v]] = true;
            nodes++;
        }
        coinEdges = nodes - 1;
        gate = new int[order.length + 1];
        hang = new int[order.length + 1];
        for (int v : order) {                               // parents before children
            gate[v] = inside[v] ? v : gate[parent[v]];
            hang[v] = inside[v] ? 0 : hang[parent[v]] + 1;
        }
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

    /** All nodes, level by level from the root. Also fills parent and depth. */
    static int[] levelOrder(int root, int n) {
        parent = new int[n + 1];
        depth = new int[n + 1];
        int[] order = new int[n];
        order[0] = root;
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

**O(n · log n + q).** The sparse table has at most 18 rows. A question needs a fixed number of steps.

#### Space complexity

**O(n · log n)**, at most about 14 MB, as in Approach 4.

## 5. Comparison table

n = number of nodes, q = number of questions, k = number of coins, h = height of the tree below the root (between 1 and n − 1 for n ≥ 2). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every order | O(n² + q · k! · k) | O(n² + q · k! · k) | O(n²) |
| 2. Count the needed edges | O(n · q) | O(n · q) | O(n) |
| 3. Coin tree, then climb | O(n + q · h), fast for flat trees | O(n · q) for a path | O(n) |
| 4. Meeting node with jumps | O((n + q) · log n) | O((n + q) · log n) | O(n · log n) |
| Alternative: two lookups | O(n · log n + q) | O(n · log n + q) | O(n · log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every order | Needs no idea about trees | Hopeless from about 10 coins on | As a reference for tiny tests |
| 2. Count the needed edges | Very short, and easy to prove | The whole tree for each question | For a few questions, or if the coins change each time |
| 3. Coin tree, then climb | Shows the formula, no tables | Slow if the coin tree is deep | If the tree is known to be flat |
| 4. Meeting node with jumps | Safe for every tree, standard tool | One more table | The answer in an interview |
| Alternative: two lookups | Constant work per question | More indices to get right | If there are far more questions than nodes |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it in the order of this page: needed edges for one question, then the fixed coin tree, then the distance of the gates. The interviewer sees that the formula is derived and not remembered.

**Is it optimal?** Reading the input needs Ω(n + q) in the worst case. The program has an additional factor log n, which is about 18. The alternative removes it from the questions. There are methods with O(n) preparation and O(1) per question, but they are long, and nobody expects them here.

**When another one is better in practice:** Approach 2, if every question brings its own set of coins and there are only a few questions. The alternative, for a huge number of questions.

**Where to stop:** when Approach 4 is tested with one coin and with a and b on the same branch. A faster LCA is a topic for a follow-up.

## 7. Interview script: code it and test it

### What I say while coding

> "The root must be a node with a coin. I take the first one. Then 'inside the coin tree' means 'a coin here or below'."

> "`levelOrder` is a BFS with a loop. Its list gives me both directions: from the end, children come before parents. From the beginning, parents come before children."

> "In the first loop I mark the parent of every inside node. For the root this marks node 0, which nobody reads."

> "E is the number of inside nodes minus one, since a tree with m nodes has m − 1 edges."

> "`gate` and `hang` are filled from the top down. A node outside copies the gate of its parent and adds one step."

> "In the question, I call `distance` with the gates, not with a and b."

> "The largest answer is 399,998: two times 199,999 edges. An `int` is enough."

### Testing out loud

**A normal case, Example 2, (4, 7):** gates 3 and 1, their distance is 2. 1 + 2 + 8 − 2 = `9`. This is the walk from the beginning. Correct.

**Example 1:** the root is 1, the coin tree has the nodes 1, 3, 2, 4, so E = 3. (1, 5): the gate of 5 is 3, `hang` = 1, 0 + 1 + 6 − 1 = `6`. (3, 2): 0 + 0 + 6 − 1 = `5`. (4, 4): `6`. (5, 5): 1 + 1 + 6 − 0 = `8`. Correct.

**One node:** E = 0, both gates are 1. It prints `0`. Correct.

**Only one coin, path 1–2–3–4 with a coin in 3:** the root is 3, E = 0, and every gate is 3. (1, 4) gives 2 + 1 = `3`, (1, 2) gives 2 + 1 = `3`, (4, 4) gives 1 + 1 = `2`, and (3, 3) gives `0`. For (1, 2) the walk is 1, 2, 3, 2. Correct.

**a and b on the same branch, Example 2, (7, 9):** both gates are 1. 2 + 2 + 8 − 0 = `12`. Correct. And (4, 4): 1 + 1 + 8 = `10`. Correct.

**Every node has a coin, path with n = 4:** E = 3, and every node is its own gate. (1, 4) gives 6 − 3 = `3`, (2, 2) gives `6`, (2, 3) gives 6 − 1 = `5`. Correct.

**A path with n = 6 and coins at both ends:** all nodes between them are inside, E = 5. (1, 6) gives `5`, (3, 3) gives `10`, (3, 4) gives `9`. Correct.

**The largest answer:** a path with 200,000 nodes, a coin at the far end, and the question (1, 1). It prints `399998`. Correct.

**Official tests:** the site stores only 2 CSES tests, with n = 5 and n = 100. Approaches 2, 3, 4 and the alternative pass both. Approach 1 passes the first. The second has 20 coins, which is too many for it. Because two tests are few, my own tests compare all pairs of nodes in hundreds of small trees with a search over (node, set of coins seen), and larger trees with an edge count, up to 200,000 nodes and questions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any order, repeats allowed, a and b anywhere |
| By hand | 5 min | (5, 5) and (3, 8): edges used once or twice |
| Needed edges for one question | 6 min | Lower bound and tour |
| Coin tree and formula | 8 min | Root at a coin, gate, hang |
| Meeting node | 5 min | Jumps, distance from depths |
| Code | 9 min | Preparation in two passes, then the question |
| Test | 5 min | One coin, same branch, all coins |
| Challenges and follow-ups | 4 min | Moving coins, edge lengths |

**Where the time should go:** into the question "how often must this edge be used?". It gives the formula and the proof at the same time.

**If you get stuck:**

1. If you are looking for a good order of the coins, stop. Solve (5, 5) by hand in two different orders without wasted steps, and count the edges. The number is the same.
2. If the formula is wrong for some question, draw the edges with the number of uses. Look for an edge outside of the coin tree that a and b share.
3. If you don't remember how to find the LCA fast, write Approach 3. The formula is worth more than the speed of the last step.
4. If a result is too large when there are few coins, check the root. It must have a coin.

## 9. Interviewer challenges

### About the formula

#### Visiting all points on a shortest walk is a very hard problem in general. Why is it easy here?

**What they are testing:** whether you know which property of the input makes the difference.

**How to reason:** what is true for an edge of a tree, and not for an edge of a general graph?

**What I say:** "In a tree, every edge is the only connection between its two sides. So I can say for each edge alone how often it must be used at least. Then one tour reaches all these minimums at the same time. In a general graph I could avoid an edge by going around, so the edges can't be judged one by one, and the order of the points matters."

**Nuance:** the problem on a tree is still a problem about orders, but every tour that finishes a branch before it leaves it, and takes the branch with b last, is a best one.

#### Why do you subtract the distance between the gates, and not between a and b?

**What they are testing:** whether you understand the case with a shared branch.

**How to reason:** try the question (7, 9) in Example 2. Which edges are used by the way from 7 and by the way from 9?

**What I say:** "From 7 to 9 there are two steps, over node 6. But I still have to go from 6 to the coins and back. If I subtract the distance of a and b, I subtract edges that I need. For (7, 9) I'd print 10, and the right answer is 12. For (4, 7) I'd even print 6 instead of 9. The saving happens only inside the coin tree."

**Nuance:** there is a second correct form: 2 · (number of edges needed for a, b and the coins together) − distance(a, b). It is the formula of Approach 2. There, the edges outside are counted twice first, so subtracting the full distance is right. Mixing the two forms is the mistake.

### About the preparation

#### Why must the root have a coin?

**What they are testing:** whether you see the hidden condition of the test "a coin here or below".

**How to reason:** take a root outside of the coin tree. Which nodes have a coin below them?

**What I say:** "With a root outside, all nodes between the root and the coin tree have coins below them, and they'd be marked as inside, although they aren't on a route between two coins. For the path 1–2–3–4 with one coin in 3 and the root 1, the program would find 2 edges instead of 0, and for (3, 3) it would print 4 instead of 0. The CSES example doesn't show it, because node 1 has a coin there."

**Nuance:** one can also keep any root and count coins: an edge belongs to the coin tree if there is at least one coin below it, but not all of them. Then the gate of a node can lie below it, which needs a second pass downwards. A root with a coin saves this work.

#### Your gate is the first inside node on the way up. Couldn't there be a nearer inside node somewhere else?

**What they are testing:** whether you can prove a claim that looks natural in a drawing.

**How to reason:** v is outside. What do you know about all nodes below v?

**What I say:** "If v is outside, no coin is in v or below it, so no inside node is below it either. Every way from v to the coin tree must go up. The nodes above are outside as well until the first inside one. Any other inside node can only be reached through this one."

**Nuance:** this also shows that the gate is unique, so there is no tie to break.

## 10. Follow-up questions the interviewer might ask

**"You don't have to end in b. End wherever you like."**
Then I save the longest possible way: from the gate of a to the farthest node of the coin tree. The answer is `hang[a]` + 2 · E − (farthest distance inside the coin tree from the gate). The farthest distances for all nodes come from the ends of the longest route, as in [[cses-tree-distances-i|Tree Distances I]]. O(n) preparation and O(1) per question, with O(n) space.

**"The edges have lengths."**
Replace E by the sum of the lengths in the coin tree, `hang` and `depth` by lengths, and use `long`. Edges are still used once or twice. The jumps don't change. Same time and space.

**"Coins are added and removed between the questions."**
Keep the coins sorted by their place in the list of the alternative (preorder). Two times E is the sum of the distances between neighbours in this circular order. A new coin changes only its two neighbours, so with a balanced tree such as `TreeSet` an update costs O(log n) for the search and a few distance queries. The gate of a node can be found from the neighbours of its place in the same order. O(log n) per operation with O(1) distance queries.

**"Only one coin is needed, not all."**
That is [[cses-tree-coin-collecting-i|Tree Coin Collecting I]]. The answer is the direct route plus two times the smallest distance from the route to a coin.

**"Each question has its own set of coins, and the total size of the sets is limited."**
Sort the nodes of each set by their place in preorder, and add up the distances between neighbours in the circle. The sum is two times the size of the tree that they span. With s nodes that is O(s log s) for sorting, plus s distance queries.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always going to the nearest coin.** Take the edges 1–2, 2–3, 1–4 with coins in 2, 3 and 4, and the question (2, 3). The nearest coin after 2 is 3, then 4, then back to 3: 7 steps. The best walk is 2, 1, 4, 1, 2, 3 with 5 steps (verified). Both examples of this page come out right with this rule, so they do not show the mistake.
- **Subtracting the distance of a and b.** With `distance(a, b)` in the formula, Example 2 gives `6 10 8 5 10` instead of `9 12 8 5 10` (verified).
- **Forgetting to subtract at all.** 2 · E is right only if you come back to the same gate. Example 1 then gives `7 6 6 8` (verified).
- **Thinking that a deep a or b changes the coin tree.** The coin tree depends on the coins only. That is what makes the preparation possible.

### Implementation mistakes

> [!MISTAKE] Taking node 1 as the root without a look at its coin
> For the path 1–2–3–4 with one coin in 3 and the questions (1, 4), (1, 2), (4, 4), (3, 3), the program prints `3 3 6 4` instead of `3 3 2 0` (verified). Two of the answers are right by luck. Example 1 is completely right, because node 1 has a coin there.

- **Counting nodes instead of edges.** E is one less than the number of inside nodes. Without the − 1, every answer is 2 too large: Example 1 gives `8 7 8 10` (verified).
- **Marking the inside nodes from the top down.** Then a parent is looked at before its children have reported their coins. Example 1 gives `4 1 2 6` (verified).
- **Going through the node numbers n, …, 1 instead of the BFS list.** Numbers say nothing about the position in the tree. Example 1 gives `4 3 4 6`, but Example 2 is right by luck (verified).
- **Recursion.** A path has depth 199,999. Use the list.

## 12. Pattern recognition

**The pattern:** count for each edge of a tree how often it must be used. Then split the count into a part that is the same for all questions and a part that a distance query answers.

**Signals in the problem statement:**

- A walk in a tree that must visit a set of nodes, with repeats allowed.
- The set is the same for all questions, and only the two ends change.
- The formula contains a distance between two nodes, and there are up to 2 · 10^5 questions.
- The general version of the task is known to be very hard, but the graph is a tree.

**Related problems in this list:**

- [[cses-tree-coin-collecting-i|Tree Coin Collecting I]]: one coin is enough, so a minimum on the route is needed.
- [[cses-distance-queries|Distance Queries]]: only the distance of two nodes, with the same jumps.
- [[cses-company-queries-ii|Company Queries II]]: the lowest common ancestor alone.
- [[cses-subordinates|Subordinates]]: the pass from the leaves to the root that also finds the coin tree here.
- [[cses-tree-distances-i|Tree Distances I]]: farthest nodes, needed if the end is free.

**Takeaway:** in a tree, do not search for the best order. Ask for each edge: once, twice, or never?

## 13. 60-second revision card

**Key insight:** answer = hang(a) + hang(b) + 2 · E − distance(gate(a), gate(b)), where E is the number of edges in the tree that the coins span.

**Invariant:** with a coin as the root, a node is in the coin tree exactly if there is a coin in it or below it.

**Complexity:** O((n + q) · log n) time and O(n · log n) space.

**Code skeleton:**

```java title="Tree Coin Collecting II, compact"
import java.io.IOException;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)));
        int n = read(), q = read(), root = 0, size = 1, coinEdges = -1;
        boolean[] inside = new boolean[n + 1];
        for (int v = 1; v <= n; v++) if (read() == 1) inside[root = v] = true;
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int e = 1; e < 2 * n - 1; e += 2) {
            int a = read(), b = read();
            to[e] = b; next[e] = head[a]; head[a] = e;
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;
        }
        int[] order = new int[n], depth = new int[n + 1], gate = new int[n + 1], hang = new int[n + 1];
        int[][] up = new int[18][n + 1];
        order[0] = root;
        for (int i = 0; i < size; i++) {
            for (int e = head[order[i]]; e != 0; e = next[e]) {
                if (to[e] == up[0][order[i]]) continue;
                up[0][to[e]] = order[i];
                depth[to[e]] = depth[order[i]] + 1;
                order[size++] = to[e];
            }
        }
        for (int i = n - 1; i >= 0; i--) {
            if (!inside[order[i]]) continue;
            inside[up[0][order[i]]] = true;
            coinEdges++;
        }
        for (int v : order) {
            gate[v] = inside[v] ? v : gate[up[0][v]];
            hang[v] = inside[v] ? 0 : hang[up[0][v]] + 1;
            for (int k = 1; k < 18; k++) up[k][v] = up[k - 1][up[k - 1][v]];
        }
        StringBuilder out = new StringBuilder();
        for (; q > 0; q--) {
            int s = read(), t = read(), a = gate[s], b = gate[t], total = depth[a] + depth[b];
            if (depth[a] < depth[b]) { a = b; b = gate[s]; }
            for (int k = 17; k >= 0; k--) if (depth[a] - depth[b] >= 1 << k) a = up[k][a];
            for (int k = 17; k >= 0; k--) if (up[k][a] != up[k][b]) { a = up[k][a]; b = up[k][b]; }
            int inTree = total - 2 * depth[a == b ? a : up[0][a]];
            out.append(hang[s] + hang[t] + 2 * coinEdges - inTree).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- The root must have a coin.
- Use the distance of the gates, not of a and b.
- E counts edges, one less than nodes.
- Children before parents for the coins, parents before children for the gates.

**What to say in one breath:** "Every edge between coins must be used twice if I come back, and once if it separates the two places where I enter and leave the coin tree. So I walk from a to the coin tree, take two E minus the distance of the two gates, and walk to b. Rooted at a coin, the coin tree is found from the leaves up, the gates from the root down, and the distance from the lowest common ancestor with jumps of 1, 2, 4, 8 edges."
