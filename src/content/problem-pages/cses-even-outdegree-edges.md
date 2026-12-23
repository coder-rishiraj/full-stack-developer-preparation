---
problemId: cses-even-outdegree-edges
title: Even Outdegree Edges
source: cses
sourceUrl: https://cses.fi/problemset/task/2179
difficulty: hard
patterns: [advanced-graphs, graphs, spanning-tree, parity, bfs]
relatedLessons: [a8-graph-representation, a8-connected-components, a6-bfs, a8-euler-path, a13-xor-tricks]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get n nodes and m edges without a direction. Turn each edge into an arrow. The **outdegree** of a node is the number of arrows that start there. In the end, every node must have an even outdegree: 0, 2, 4, and so on.

Print one line for each edge, with the start first and the end second. If there is no way to do it, print only `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `4 4`, then the edges `1 2`, `2 3`, `3 4`, `1 4`
- Output: `1 2`, `3 2`, `3 4`, `1 4`
- Why: two arrows start at node 1 and two at node 3. No arrow starts at the nodes 2 and 4, and 0 is even. If you turn all four arrows round, that is right too.

**Example 2** (an extra example)

- Input: `6 6`, then the edges `1 2`, `2 3`, `3 4`, `4 5`, `2 5`, `5 6`
- Output: `2 1`, `3 2`, `3 4`, `5 4`, `2 5`, `5 6`
- Why: the nodes 2, 3 and 5 have two arrows each, and the nodes 1, 4 and 6 have none.

**Example 3** (an extra example)

- Input: `5 4`, then the edges `1 2`, `2 3`, `1 3`, `4 5`
- Output: `IMPOSSIBLE`
- Why: the edge 4–5 is alone. Whichever way it points, one of its two nodes has the outdegree 1.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5, and 1 ≤ a, b ≤ n.
- The graph is simple: at most one edge between two nodes, and no edge from a node to itself.
- You can print any valid solution.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say that the graph is connected.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program has no difficult data structure. The work is to see when it is possible, and to find an order in which nothing has to be corrected later.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw a line of three nodes, then a line of four nodes. Which one works?
3. Do Example 2 by hand. Start with any directions, and repair the nodes that are wrong. What changes when you turn one edge round?
4. Say a first solution. How many ways are there to choose directions for 30 edges?
5. Write a solution that can handle 200,000 edges, and test it with all three examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Add up the outdegrees of all nodes. Which number do you always get? What does that say about a graph with an odd number of edges?

> [!HINT] Hint 2: the kind of tool you need
> A node with only one edge has no choice: that edge must point to it. Take this node and its edge away. In a graph without circles, you can go on like that until nothing is left. What can you do with the edges that close circles?

> [!HINT] Hint 3: almost the whole plan
> Choose a tree that connects all nodes of a part. Direct all other edges in any way you like. Then go through the nodes from the leaves to the root. If a node has an odd number of arrows so far, the edge to its parent starts at the node. Otherwise it starts at the parent. Only the root has no edge left to correct itself, so check it at the end.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 0 or 2 arrows for each node
- [ ] Example 3 gives IMPOSSIBLE, although the number of edges is even
- [ ] Two separate lines with two edges each work
- [ ] Nodes without any edge do no harm
- [ ] A line of 100,000 nodes does not crash my program

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose a direction for each edge, and count for each node how many arrows leave it. All these counts must be even. Is 0 fine?

**Interviewer:** Yes, 0 is even.

**Me:** And the number of arrows that come in?

**Interviewer:** That doesn't matter.

**Me:** Then let me start with one edge. One of its nodes gets the outdegree 1, so it's impossible. Two edges in a line work: both arrows start in the middle.

```text
1 --- 2                 1 -> 2         impossible: node 1 has 1

1 --- 2 --- 3           1 <- 2 -> 3    works: 0, 2, 0

1 --- 2 --- 3 --- 4     1 <- 2 -> 3    3 -- 4 is left over:
                                       impossible
```

**Interviewer:** Why is the last one impossible?

**Me:** Each edge gives exactly one arrow. So the sum of all outdegrees is the number of edges, here 3. But a sum of even numbers is even. So an odd number of edges can't work.

**Interviewer:** And with an even number of edges it always works?

**Me:** Not if the graph has several parts. In Example 3 there are four edges, but three are in one part and one is in the other. The rule holds for each part alone, because no arrow leads from one part to another. So each part needs an even number of edges. I guess that this is enough, but I need a way to build a solution to be sure.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| m ≤ 2 · 10^5 | Trying directions means 2^m ways. I need about one step per edge. |
| n ≤ 10^5 | A tree can be 100,000 nodes deep. I use a list of nodes instead of recursion. |
| The graph is simple | It is not important here. The method also works with several edges between two nodes. |
| Any valid solution is accepted | I may start with any directions and any tree. |
| Time limit 1 s | Fast input for 400,000 numbers, and all output in one piece. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Outdegree 0 is even | Nodes without edges are always fine. |
| The graph may have several parts | I have to look at each part alone. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I print the edges in the order of the input | The statement allows any valid solution, so this is safe, and it is easy to compare. |
| If it's impossible, nothing else is printed | "Only print IMPOSSIBLE". So I decide first and print afterwards. |

### Edge cases I will keep in mind

- One edge: impossible.
- Two edges in a line: the smallest graph that works.
- An even number of edges in total, but odd numbers in two parts: Example 3.
- Two parts that both work.
- Node 1 without any edge.
- All ten edges between five nodes: many edges outside the tree.
- A line of 99,999 nodes: the deepest tree with an even number of edges.

## 4. Think out loud: from first idea to best solution

> "Trying all directions is hopeless. So I start with any directions and repair the wrong nodes. Turning one edge round changes two nodes at once. If I turn round all edges on a path, only the two ends change. That repairs wrong nodes in pairs, but each repair needs a search. Then I ask: is there an order in which each node is repaired once and stays right?"

Only one thing about the outdegree matters: is it even or odd? This is called the **parity** of a number. Adding an arrow at a node changes its parity: even becomes odd, odd becomes even.

### Approach 1: Try all directions (too slow)

#### What I say out loud

> "Each edge has two directions, so there are 2^m combinations. For each one I count the outdegrees. I print the first combination where all are even."

#### Intuition

I use the binary digits of a number as a list of decisions, one digit for each edge. 0 means "as in the input", and 1 means "turned round".

```text
flips = 0010 in Example 1, read from the right:

last digit    0    edge 1-2 stays          1 -> 2
next          1    edge 2-3 turned round   3 -> 2
next          0    edge 3-4 stays          3 -> 4
first digit   0    edge 1-4 stays          1 -> 4
```

#### Algorithm

1. For each number `flips` from 0 to 2^m − 1:
2. Count the outdegrees. Edge i starts at `b[i]` if digit i is 1, and at `a[i]` otherwise.
3. If all are even, print the directions and stop.
4. If no number worked, print `IMPOSSIBLE`.

#### Why it is correct

All combinations are tried, and each one is checked against the definition. So the printed one is valid, and `IMPOSSIBLE` is printed only if none is.

#### Dry run

Example 1 with the edges 1–2, 2–3, 3–4, 1–4. The last digit of `flips` belongs to the first edge.

| `flips` | Arrows | Outdegrees of 1, 2, 3, 4 | Decision |
|---|---|---|---|
| 0000 | 1→2, 2→3, 3→4, 1→4 | 2, 1, 1, 0 | 2 and 3 are odd |
| 0001 | 2→1, 2→3, 3→4, 1→4 | 1, 2, 1, 0 | 1 and 3 are odd |
| 0010 | 1→2, 3→2, 3→4, 1→4 | 2, 0, 2, 0 | all even: print |

Compare the first two rows. One edge was turned round, and exactly two nodes changed their parity: the two ends of this edge. The odd nodes always come in pairs here.

Only 2 of the 16 combinations work, 0010 and 1101. They are the opposite of each other.

#### Java code

```java title="Approach 1: try all directions (only for small m)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = read(in);
            b[i] = read(in);
        }
        for (long flips = 0; flips < 1L << m; flips++) {    // bit i is 1: edge i goes from b to a
            if (!allEven(flips, n, a, b)) continue;
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < m; i++) {
                boolean flip = (flips >> i & 1) == 1;
                out.append(flip ? b[i] : a[i]).append(' ').append(flip ? a[i] : b[i]).append('\n');
            }
            System.out.print(out);
            return;
        }
        System.out.println("IMPOSSIBLE");
    }

    /** Does every node have an even outdegree with these directions? */
    static boolean allEven(long flips, int n, int[] a, int[] b) {
        int[] outdegree = new int[n + 1];
        for (int i = 0; i < a.length; i++) outdegree[(flips >> i & 1) == 1 ? b[i] : a[i]]++;
        for (int d : outdegree) if (d % 2 == 1) return false;
        return true;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^m · (n + m))** in the worst case: 2^m combinations, and each check goes through all edges and all nodes. For m = 30 that is about 10^9 combinations, and m may be 200,000.

#### Space complexity

**O(n + m)** for the edges and the counts.

#### The bridge to the next approach

> "Most combinations are thrown away, although they are nearly right. In the first row, only two nodes were wrong, and turning one edge round repaired both. So I don't start from zero each time. I take any directions and repair them. If two odd nodes aren't neighbours, I need something that changes these two and nobody else."

### Approach 2: Repair odd nodes in pairs (too slow)

#### What I say out loud

> "I take the directions from the input. Then I look for a node with an odd outdegree, and search for another odd node in the same part. I turn round every edge on the path between them. Both ends become even, and the nodes in between don't change their parity. I repeat this until no odd node is left."

#### Intuition

Let me turn round all edges on a path from v to w.

```text
      v --------- x --------- y --------- w
        one edge    two edges   two edges   one edge
        changes     change      change      changes
parity:   flips      stays        stays       flips
```

An edge that is turned round changes the outdegree of both its ends by one. A node in the middle of the path has two such edges. Its outdegree changes by +2, −2 or 0, so its parity stays. The two ends have only one such edge, so their parity flips. That's what I wanted.

The directions on the path before the change don't matter. I search on the graph as if the edges had no direction.

#### Algorithm

1. Direct each edge as in the input: from a to b. Note for each node whether its outdegree is odd.
2. For each node v that is odd: run a breadth-first search from v, which visits near nodes first. Stop at the first other odd node w.
3. Go back from w to v along the links that were used, and turn each of these edges round. Mark v and w as even.
4. If the search finds no other odd node, print `IMPOSSIBLE`.
5. At the end, print all edges with their directions.

#### Why it is correct

- **Each repair is right:** it makes two nodes even and leaves the parity of all others as it was. So the number of odd nodes drops by 2, and the process ends.
- **At the end** no node is odd, so the directions are valid.
- **`IMPOSSIBLE` is right:** suppose that the search from v finds no other odd node. Then v is the only odd node in its part. The sum of the outdegrees in this part is then odd. But this sum is the number of edges in the part, whatever the directions are. So with other directions the sum is odd too, and a sum of even numbers is never odd.

This also proves the answer to my guess from the beginning: **it is possible exactly if each part has an even number of edges.** For then a part never has exactly one odd node, and the repairs go through.

#### Dry run

Example 2. With the directions of the input, one arrow starts at each of the nodes 1, 3, 4 and 5, two start at 2, and none at 6. So 1, 3, 4 and 5 are odd.

| Odd nodes | Start | Nodes found, in order | Path | Turned round |
|---|---|---|---|---|
| 1, 3, 4, 5 | 1 | 1, 2, 5 | 1 – 2 – 5 | 2→1, 5→2 |
| 3, 4 | 3 | 3, 4 | 3 – 4 | 4→3 |
| none | | | | print |

```text
at the start            after the first repair    after the second
1 -> 2 -> 3 -> 4        1 <- 2 -> 3 -> 4          1 <- 2 -> 3 <- 4
     2 -> 5                  2 <- 5                    2 <- 5
     4 -> 5                  4 -> 5                    4 -> 5
     5 -> 6                  5 -> 6                    5 -> 6
```

Notice node 2 in the first repair. Before, its arrows went to 3 and 5. Now they go to 1 and 3. It still has two.

The program prints `2 1`, `2 3`, `4 3`, `4 5`, `5 2`, `5 6`. Compared with the output in Example 2, the circle 2, 3, 4, 5 runs the other way round. Both are valid.

#### Java code

```java title="Approach 2: repair odd nodes in pairs (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;
    static int[] from;                                      // from[i] = the node where edge i starts now
    static boolean[] odd;                                   // odd[v]: the outdegree of v is odd

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the link after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the node that link e leads to
        from = new int[m + 1];
        odd = new boolean[n + 1];
        for (int i = 1; i <= m; i++) {                      // the links 2i and 2i + 1 are edge i
            int a = read(in), b = read(in);
            to[2 * i] = b; next[2 * i] = head[a]; head[a] = 2 * i;              // a -> b
            to[2 * i + 1] = a; next[2 * i + 1] = head[b]; head[b] = 2 * i + 1;  // b -> a
            from[i] = a;                                    // first guess: as in the input
            odd[a] = !odd[a];
        }
        int[] foundBy = new int[n + 1], cameBy = new int[n + 1], queue = new int[n];
        for (int v = 1; v <= n; v++) {
            if (odd[v] && !repair(v, foundBy, cameBy, queue)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= m; i++) {
            int other = to[2 * i] == from[i] ? to[2 * i + 1] : to[2 * i];
            out.append(from[i]).append(' ').append(other).append('\n');
        }
        System.out.print(out);
    }

    /** Finds the nearest other odd node, and turns round all edges on the way to it. */
    static boolean repair(int start, int[] foundBy, int[] cameBy, int[] queue) {
        int size = 0;
        foundBy[start] = start;                             // foundBy[v] = the last search that found v
        queue[size++] = start;
        for (int k = 0; k < size; k++) {
            for (int e = head[queue[k]]; e != 0; e = next[e]) {
                int w = to[e];
                if (foundBy[w] == start) continue;
                foundBy[w] = start;
                cameBy[w] = e;                              // the link that led to w
                queue[size++] = w;
                if (!odd[w]) continue;
                for (int v = w; v != start; v = to[cameBy[v] ^ 1]) {
                    int i = cameBy[v] / 2;
                    from[i] = from[i] == v ? to[cameBy[v] ^ 1] : v;
                }
                odd[start] = odd[w] = false;
                return true;
            }
        }
        return false;                                       // this part of the graph has no other odd node
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m))** in the worst case. There are at most n / 2 repairs, and each search can look at all 2m links.

Often the nearest odd node is close, and then it is fast. But that isn't guaranteed. I counted the links for a star with long arms: a centre, k nodes around it, and one more node behind each of these. The input directs the edges so that only the outer nodes are odd.

| k | Nodes | Searches | Links looked at |
|---|---|---|---|
| 1,000 | 2,001 | 500 | 751,500 |
| 2,000 | 4,001 | 1,000 | 3,003,000 |
| 49,998 | 99,997 | 24,999 | 1,874,925,000 |

Twice the size means four times the work. The last row is far above the limit of one second, with a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the links, the directions and the queue. `foundBy` stores the number of the search, so it doesn't have to be cleared before the next one.

#### The bridge to the next approach

> "The repairs cross the same edges again and again, because I choose the pairs one after another. In a tree there's only one path between two nodes. So I can ask for each tree edge: how often do the paths cross it, an even or an odd number of times? Only that decides its direction. And I don't even need the pairs for it. If I start at a leaf, its edge has to repair the leaf, since nobody else can. Then the leaf is finished, and I go on inwards."

### Approach 3: Fix the nodes from the leaves to the root (recommended)

#### What I say out loud

> "In each part I grow a tree that contains all its nodes. The edges outside the tree get any direction. Then I go through the nodes from the leaves to the root. When I come to a node, all its edges have a direction, except the one to its parent. I direct this edge so that the node becomes even. In the end only the root is left. It is even exactly if the part has an even number of edges."

#### Intuition

A **spanning tree** is a choice of edges that connects all nodes of a part without a circle. One node is the **root**. Each other node has one edge towards the root, to its **parent**. This gives each node, except the root, an edge of its own to repair itself with.

```mermaid title="Example 2: solid lines are the tree, the dotted edge 3–4 is outside"
flowchart TD
    A["1: root"] --- B["2"]
    B --- E["5"]
    B --- C["3"]
    E --- F["6"]
    E --- D["4"]
    C -.- D
```

I start with the dotted edge, and it may point anywhere. Then I need an order in which each node comes after all its children. A node and its edge to the parent are finished in the same moment.

```text
node v, and all edges below it are fixed

    arrows from v so far: odd            arrows from v so far: even

        parent                               parent
          ^                                    |
          |   v gets one more                  |   v stays as it is,
          v   and is even                      v   the parent gets one more
        (node)                               (node)
```

Notice that this step can make the parent odd. That's fine, since the parent comes later.

I get the order for free. A breadth-first search finds parents before their children. If I read its list backwards, the children come first. [[cses-subordinates|Subordinates]] uses the same trick.

#### Algorithm

1. For each node that wasn't found yet: make it a root and run a breadth-first search. All nodes go into the list `order`. For each new node w, store in `up[w]` the link that leads back to its parent, and mark the edge as a tree edge.
2. Direct each edge outside the trees as in the input. Keep `odd[v]` up to date.
3. Go through `order` backwards. For each node v:
   - If v is a root and odd, print `IMPOSSIBLE` and stop. If it is a root and even, go on.
   - If v is odd, the edge to its parent starts at v.
   - If v is even, the edge starts at the parent, and the parity of the parent flips.
4. Print all edges with their directions.

#### Why it is correct

**Invariant:** when the loop comes to a node v, all its edges have a direction, except the one to its parent. And all nodes that the loop has already left, except roots of finished parts, are even and stay even.

- The edges of v outside the tree were directed in step 2. The tree edges to its children were directed when the children were handled. They come later in the list, so the backward loop handles them earlier.
- After the step, v is even: if it was odd, it got one more arrow. If it was even, it got none.
- It stays even, since all its edges have a direction now, and no direction is changed again.

**The root.** At the end, all other nodes of the part are even. The sum of all outdegrees is the number of edges in the part. So the root is even exactly if this number is even. If it is odd, the sum rule says that no choice of directions can work. So `IMPOSSIBLE` is right, also if other parts are fine.

**The 30-second version to say to the interviewer:**

> "Each edge gives one arrow, so the outdegrees of a connected part add up to its number of edges. If that's odd, it's impossible. If it's even, I take a spanning tree, direct all other edges in any way, and work from the leaves to the root. Each node uses the edge to its parent to make itself even. All nodes except the root are even then, and because the sum is even, the root is even too."

#### Dry run

Example 2. The search from node 1 gives the order 1, 2, 5, 3, 6, 4. The edge 3–4 is outside the tree. It gets the direction 3 → 4, so node 3 is odd at the start.

| Node v | Parent | Odd nodes before | Decision | Arrow | Odd nodes after |
|---|---|---|---|---|---|
| 4 | 5 | 3 | 4 is even, the parent gives | 5 → 4 | 3, 5 |
| 6 | 5 | 3, 5 | 6 is even, the parent gives | 5 → 6 | 3 |
| 3 | 2 | 3 | 3 is odd, it gives itself | 3 → 2 | none |
| 5 | 2 | none | 5 is even, the parent gives | 2 → 5 | 2 |
| 2 | 1 | 2 | 2 is odd, it gives itself | 2 → 1 | none |
| 1 | root | none | even: this part is fine | | none |

Notice node 5. It gets an arrow for 4 and one for 6, and its parity flips twice. When its turn comes, both are done.

The program prints `2 1`, `3 2`, `3 4`, `5 4`, `2 5`, `5 6`, as in Example 2.

**Example 3:** the order is 1, 3, 2, 4, 5. The edge 2–3 is outside the trees and starts at 2.

| Node v | Parent | Odd nodes before | Decision | Arrow |
|---|---|---|---|---|
| 5 | 4 | 2 | 5 is even, the parent gives | 4 → 5 |
| 4 | root | 2, 4 | odd, and no edge is left | `IMPOSSIBLE` |

#### Java code

```java title="Approach 3: fix the nodes from the leaves to the root (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];                        // head[v] = first link of v, 0 = none
        int[] next = new int[2 * m + 2];                    // next[e] = the link after e in the same list
        int[] to = new int[2 * m + 2];                      // to[e] = the node that link e leads to
        for (int i = 1; i <= m; i++) {                      // the links 2i and 2i + 1 are edge i
            int a = read(in), b = read(in);
            to[2 * i] = b; next[2 * i] = head[a]; head[a] = 2 * i;              // a -> b
            to[2 * i + 1] = a; next[2 * i + 1] = head[b]; head[b] = 2 * i + 1;  // b -> a
        }

        // Grow a tree in each part of the graph, and list the nodes from the root outwards
        int[] order = new int[n], up = new int[n + 1];      // up[v] = the link from v to its parent, 0 = root
        boolean[] seen = new boolean[n + 1], inTree = new boolean[m + 1];
        int size = 0;
        for (int root = 1; root <= n; root++) {
            if (seen[root]) continue;
            seen[root] = true;
            order[size++] = root;
            for (int k = size - 1; k < size; k++) {
                for (int e = head[order[k]]; e != 0; e = next[e]) {
                    int w = to[e];
                    if (seen[w]) continue;
                    seen[w] = true;
                    inTree[e / 2] = true;
                    up[w] = e ^ 1;                          // the other link of the same edge
                    order[size++] = w;
                }
            }
        }

        int[] from = new int[m + 1];                        // from[i] = the node where edge i starts
        boolean[] odd = new boolean[n + 1];                 // odd[v]: the outdegree of v is odd so far
        for (int i = 1; i <= m; i++) {
            if (inTree[i]) continue;
            from[i] = to[2 * i + 1];                        // edges outside the tree: as in the input
            odd[from[i]] = !odd[from[i]];
        }
        for (int k = n - 1; k >= 0; k--) {                  // children before their parents
            int v = order[k];
            if (up[v] == 0) {
                if (!odd[v]) continue;
                System.out.println("IMPOSSIBLE");           // a root has no edge left to repair itself
                return;
            }
            int parent = to[up[v]];
            from[up[v] / 2] = odd[v] ? v : parent;
            if (!odd[v]) odd[parent] = !odd[parent];
        }

        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= m; i++) {
            int other = to[2 * i] == from[i] ? to[2 * i + 1] : to[2 * i];
            out.append(from[i]).append(' ').append(other).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** The search looks at each of the 2m links once. The loop over the edges has m steps, the loop over the nodes n steps, and the output m lines. For the largest input that is about one million simple steps, far below one second with a rough 10^8 per second.

#### Space complexity

**O(n + m).** `next` and `to` have 2m places each. `head`, `up` and `order` have about n places, and `from` has m. That is about 1.3 million `int` values, or 5.2 MB. The output text needs up to 14 characters per edge. There is no recursion, so a deep tree does no harm.

## 5. Comparison table

n = number of nodes, m = number of edges. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all directions | O(2^m · (n + m)) | O(2^m · (n + m)) | O(n + m) |
| 2. Repair odd nodes in pairs | O(n · (n + m)), much less if odd nodes are close together | O(n · (n + m)) | O(n + m) |
| 3. From the leaves to the root | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all directions | The definition as a program | Stops working at about 20 edges | As a reference for tests |
| 2. Repair odd nodes in pairs | Shows why pairs of odd nodes can be repaired; keeps most of the given directions | Up to 1.9 billion steps on a graph with 100,000 nodes | If a few nodes of an existing solution have to be repaired |
| 3. From the leaves to the root | Each node is repaired once; linear | Needs the tree and the right order | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Begin with the sum of the outdegrees, because it explains `IMPOSSIBLE`. Then explain why each node has an edge of its own to repair itself.

**Is it optimal?** Yes. All m edges must be read and printed, so Ω(m) is a lower bound. The n nodes add at most the same order of growth, except in graphs with many nodes without edges.

**When another one is better in practice:** Approach 2, if you already have directions and only two nodes became wrong, for example after a change by hand. Then one search and one path are enough, and all other arrows stay.

**Where to stop:** after Approach 3. You could join the search and the repair into one depth-first search. That saves an array, but it needs an own stack and is harder to explain.

## 7. Interview script: code it and test it

### What I say while coding

> "Edge i has two links, 2i and 2i + 1. So `e / 2` is the edge of a link, and `e ^ 1` is the other link of the same edge. The `^` turns the last binary digit round: 6 becomes 7, and 7 becomes 6."

> "`up[w] = e ^ 1`: I came to w over e, so the other link leads back to the parent."

> "The outer loop starts a search in each part. All parts go into one list, one after another. A parent is always before its children in this list."

> "I only store whether an outdegree is odd. The number itself is not needed."

> "For edges outside the tree I take the direction from the input. `to[2 * i + 1]` is the first node of the line."

> "A root has `up` equal to 0. No link has the number 0, because the edges start at 1."

> "I print only after the whole loop, since a later part can still be impossible."

### Testing out loud

**A normal case, Example 1:** the order is 1, 4, 2, 3, and the edge 2–3 is outside the tree. It starts at 2, so 2 is odd. Node 3 is even: 4 → 3, and now 4 is odd. Node 2 is odd: 2 → 1. Node 4 is odd: 4 → 1. Node 1 is even. It prints `2 1`, `2 3`, `4 3`, `4 1`. Nodes 2 and 4 have two arrows each. Correct, and it is the opposite of the CSES output.

**One edge:** node 2 is even, so 1 → 2. Now the root 1 is odd: `IMPOSSIBLE`. Correct.

**Two edges in a line, 1–2–3:** node 3 is even, so 2 → 3. Node 2 is odd: 2 → 1. The root is even. It prints `2 1`, `2 3`. Correct.

**Example 3:** the root of the second part is odd: `IMPOSSIBLE`. Correct.

**Two parts that work, 1–2–3 and 4–5–6:** the loop starts with the second part. Its arrows are 5 → 6 and 5 → 4, then 2 → 3 and 2 → 1 follow. It prints `2 1`, `2 3`, `5 4`, `5 6`. Correct.

**Node 1 without any edge, with the line 2–3–4:** node 1 is a root without children, and its outdegree is 0. It prints `3 2`, `3 4`. Correct.

**All ten edges between five nodes:** 4 edges are in the tree and 6 outside. My test checks that all outdegrees are even. Correct.

**A line of 99,999 nodes:** the tree is as deep as possible. The loop over the list doesn't care. With 100,000 nodes there are 99,999 edges, and the answer is `IMPOSSIBLE`.

**Official tests:** Approaches 2 and 3 give a right answer on all 3 CSES tests stored with this site. The largest has 1,000 nodes and 2,000 edges. Approach 1 can't finish that one. It solves the two with 19 and 20 edges.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | 0 is even, several parts are possible |
| Small examples | 5 min | One, two and three edges, the sum of the outdegrees |
| Repairing | 6 min | One turned edge changes two nodes, a path changes its ends |
| The tree | 7 min | Leaves first, one own edge per node, the root |
| Code | 10 min | Links in pairs, order, parity |
| Test | 4 min | One edge, two edges, two parts |
| Challenges and follow-ups | 7 min | Number of solutions, other parities |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "each node except the root has its own edge to repair itself". The program follows from it.

**If you get stuck:**

1. Draw a tree, for example a line with a branch. The leaves have no choice. Follow what that means for the next nodes.
2. If circles confuse you, take one edge of the circle, give it any direction, and forget about it. Only the parity of its start is left.
3. If the order is the problem, print the list of the breadth-first search and read it backwards.

## 9. Interviewer challenges

### About the proof

#### You direct the edges outside the tree without looking. Why can that never be a mistake?

**What they are testing:** whether you see which choices are free and which are forced.

**How to reason:** assume you had chosen the other direction for one such edge. What would the rest of the algorithm do?

**What I say:** "The tree can repair anything. Whatever parities the other edges cause, each node makes itself even with the edge to its parent. The only node that can't is the root, and its parity is fixed by the number of edges in the part. This number doesn't depend on my choice. So a different choice gives a different solution, but it never turns a possible case into an impossible one."

**Nuance:** this also counts the solutions. Each edge outside the trees has two free choices, and then each tree edge is forced. So a graph with c parts has 2^(m − n + c) solutions, if there is one. For Example 1 that is 2^(4 − 4 + 1) = 2, and the search over all combinations found exactly 2. [[cses-eulerian-subgraphs|Eulerian Subgraphs]] asks for the same number.

#### Why isn't it enough to check that m is even?

**What they are testing:** whether you remember that the graph can have several parts.

**How to reason:** look for two parts whose edge counts are both odd.

**What I say:** "The sum rule holds in each part alone, because an arrow never leaves its part. In Example 3, m is 4, but the parts have 3 edges and 1 edge. Both are odd. My program finds it, since it checks the root of each part. If I leave out the check at the roots, it prints `2 1`, `2 3`, `1 3`, `4 5` for this input. I tried it. Node 1 and node 4 then have one arrow each."

**Nuance:** I could count the edges of each part first and stop early. It gives the same answer, but it isn't needed, because the root shows it.

### About the implementation

#### Could you go through the nodes in any other order?

**What they are testing:** whether you know what the order is needed for.

**How to reason:** what goes wrong if a node is handled before one of its children?

**What I say:** "Any order works in which each child comes before its parent. If a parent comes too early, it makes itself even, and later a child takes an arrow from it. Then the parent is odd again, and its own edge is used up. I tried the list forwards instead of backwards. For the line 1–2–3 it prints `1 2` and `2 3`, so nodes 1 and 2 both have the outdegree 1."

**Nuance:** a depth-first search works too, if a node is handled when the search leaves it. With recursion it could be 100,000 calls deep, so I would need an own stack.

## 10. Follow-up questions the interviewer might ask

**"For some nodes the outdegree has to be odd, and I give you the list."**
Start with `odd[v] = true` for these nodes, meaning "one arrow is still missing for the right parity". Everything else stays. It is possible exactly if in each part the number of edges and the number of such nodes are both even or both odd. O(n + m) time and space.

**"Every node should have an even number of arrows coming in."**
Solve the original task and print each edge the other way round. O(n + m) time and space.

**"Some edges already have a direction that I can't change."**
Count their arrows into the parities first. Then grow the trees only from the free edges. A part is now a group of nodes connected by free edges, and each root must end up even. O(n + m) time and space.

**"How many solutions are there?"**
If one exists, there are 2^(m − n + c), where c is the number of parts. Nodes without edges count as parts too. O(n + m) time, or almost O(n + m) with [[a8-union-find|union–find]] and only O(n) memory.

**"What if every node has an even number of edges?"**
Then each part has a round trip that uses every edge once, see [[cses-mail-delivery|Mail Delivery]]. If the number of edges is even, walk along it and direct the edges alternately: one backwards, the next one forwards, and so on. Two arrows start where a backward edge is followed by a forward edge, and none start at the next place. So each visit adds 0 or 2 to a node. O(n + m) time and space. It is a nice view of the problem, but the tree method needs no such condition.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only that m is even.** Example 3 has four edges and is impossible.
- **Choosing directions greedily in the order of the input.** The last edge of a node may come at a moment when both of its ends need it, or neither does.
- **Repairing neighbours only.** Two odd nodes can be far apart. The path between them has to be turned round completely.
- **Trying to choose "good" directions outside the tree.** All of them are equally good.

### Implementation mistakes

> [!MISTAKE] Going from the root to the leaves
> With the list forwards, a node uses its edge before its children are done. The line 1–2–3 gives `1 2`, `2 3`, and two nodes are odd (verified).

- **Not flipping the parity of the parent.** If the edge starts at the parent, the parent has one more arrow. Without this line, the same input gives `1 2`, `2 3` too (verified).
- **Searching only from node 1.** The other parts then get no tree. For the two lines 1–2–3 and 4–5–6, the program prints `4 5`, `5 6` for the second one (verified).
- **Treating a tree edge as an outside edge.** Mark tree edges by their number. Checking whether both ends were found isn't enough, since that is true for all edges in the end.
- **Printing during the loop.** If a later root is odd, some lines are already printed.
- **Recursion.** A line of 99,999 nodes makes it 99,999 calls deep, too deep for the default stack of a typical JVM.

## 12. Pattern recognition

**The pattern:** take a spanning tree, choose everything outside of it freely, and let the tree repair the parities from the leaves to the root.

**Signals in the problem statement:**

- "Even" or "odd" for each node, and a decision for each edge.
- One decision changes exactly two nodes.
- "Any valid solution", so there is freedom somewhere.
- A sum over all nodes that can't be changed. It gives the condition for IMPOSSIBLE.

**Related problems in this list:**

- [[cses-eulerian-subgraphs|Eulerian Subgraphs]]: keep or remove edges so that each degree is even, and count the ways.
- [[cses-mail-delivery|Mail Delivery]]: even degrees decide whether a round trip exists.
- [[cses-strongly-connected-edges|Strongly Connected Edges]]: directions for edges with another goal, also with a tree.
- [[cses-subordinates|Subordinates]]: from the leaves to the root with a list that is read backwards.
- [[cses-building-roads|Building Roads]]: finds the connected parts of a graph.

**Takeaway:** each node except the root has one tree edge of its own. If a decision about an edge can repair a node, work from the leaves to the root, and only the root has to be checked.

## 13. 60-second revision card

**Key insight:** the outdegrees of a part add up to its number of edges, so this number must be even. Then a spanning tree can make every node even, one after another.

**Invariant:** when a node is handled, all its edges except the one to its parent have a direction. After that, it is even for good.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Even Outdegree Edges with a spanning tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2];
        for (int i = 2; i < 2 * m + 2; i += 2) {
            int a = read(in), b = read(in);
            to[i] = b; next[i] = head[a]; head[a] = i;
            to[i + 1] = a; next[i + 1] = head[b]; head[b] = i + 1;
        }
        int[] order = new int[n], up = new int[n + 1], from = new int[m + 1];
        boolean[] seen = new boolean[n + 1], odd = new boolean[n + 1];
        int size = 0;
        for (int root = 1; root <= n; root++) {
            if (seen[root]) continue;
            seen[root] = true;
            order[size++] = root;
            for (int k = size - 1; k < size; k++) {
                for (int e = head[order[k]]; e != 0; e = next[e]) {
                    if (seen[to[e]]) continue;
                    seen[to[e]] = true;
                    up[to[e]] = e ^ 1;
                    from[e / 2] = -1;                       // a tree edge, directed later
                    order[size++] = to[e];
                }
            }
        }
        for (int i = 1; i <= m; i++) {
            if (from[i] == 0) odd[from[i] = to[2 * i + 1]] ^= true;
        }
        boolean possible = true;
        for (int k = n - 1; k >= 0; k--) {
            int v = order[k], parent = to[up[v]];
            if (up[v] == 0) possible &= !odd[v];
            else if (odd[v]) from[up[v] / 2] = v;
            else odd[from[up[v] / 2] = parent] ^= true;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= m; i++) {
            out.append(from[i]).append(' ').append(to[2 * i] + to[2 * i + 1] - from[i]).append('\n');
        }
        System.out.print(possible ? out : "IMPOSSIBLE\n");
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Check each part, not only m.
- Children before parents.
- Flip the parity of the parent when it gives the arrow.
- Print only when all roots are even.

**What to say in one breath:** "The outdegrees add up to the number of edges, so each connected part needs an even number of them. If that holds, I take a spanning tree, direct all other edges as I like, and go from the leaves to the root. A node with an odd count takes the edge to its parent, otherwise the parent takes it. The root comes out even by itself. Linear time."
