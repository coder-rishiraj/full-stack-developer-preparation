---
problemId: cses-strongly-connected-edges
title: Strongly Connected Edges
source: cses
sourceUrl: https://cses.fi/problemset/task/2177
difficulty: hard
patterns: [advanced-graphs, dfs, bridges, low-link, strongly-connected-components]
relatedLessons: [a8-bridges, a8-scc, a8-graph-representation, a6-dfs, a5-stack]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get n nodes and m edges without a direction, like streets that can be used both ways. Turn every edge into a one-way street. In the end, it must be possible to get from every node to every other node.

Print one line for each edge, with the start first and the end second. If there is no way to do it, print only `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `3 3`, then the edges `1 2`, `1 3`, `2 3`
- Output: `1 2`, `2 3`, `3 1`
- Why: this is a circle, 1 → 2 → 3 → 1. You can walk around it from every node to every other one. The other way round works too.

**Example 2** (an extra example)

- Input: `5 6`, then the edges `1 2`, `1 3`, `2 3`, `3 4`, `3 5`, `4 5`
- Output: `1 3`, `3 5`, `5 4`, `4 3`, `3 2`, `2 1`
- Why: these are two circles, 1 → 3 → 2 → 1 and 3 → 5 → 4 → 3. They share node 3, so you can change from one to the other there.

**Example 3** (an extra example)

- Input: `4 4`, then the edges `1 2`, `1 3`, `2 3`, `3 4`
- Output: `IMPOSSIBLE`
- Why: node 4 has only one edge. If it leads to node 4, you can never leave. If it leads away, you can never get there.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5, and 1 ≤ a, b ≤ n.
- The graph is simple: at most one edge between two nodes, and no edge from a node to itself.
- You can print any valid solution.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say that the graph is connected. If it is not, the answer is `IMPOSSIBLE`.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short. The work is to find out when it is impossible, and why a simple rule is enough in all other cases.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2 and choose directions by hand. Then do the same for a square with one diagonal.
3. Draw a graph with six nodes for which it is impossible, although every node has at least two edges.
4. Say a first solution. How many ways are there to choose directions for 30 edges?
5. Write a solution that can handle 200,000 edges. Test it with all three examples and with a graph that is not connected.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look for a single edge that makes it impossible. What is special about it? What would happen to the graph if you took this edge away?

> [!HINT] Hint 2: the kind of tool you need
> Take a walk through the graph from node 1, always as deep as possible, and go back only when you are stuck. Direct each edge the way you use it first. Which kinds of edges do you see on such a walk?

> [!HINT] Hint 3: almost the whole plan
> The edges that lead to new nodes go down, all others lead back up to a node on the current path. For each node, remember the earliest node that can be reached from it or from below it by one arrow up. When you leave a node for good and nothing below it leads further up than the node itself, print IMPOSSIBLE. Also check that every node was found.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 works, although node 3 connects two circles
- [ ] Example 3 gives IMPOSSIBLE
- [ ] Two circles without a connection give IMPOSSIBLE
- [ ] Two circles that are connected by one edge give IMPOSSIBLE
- [ ] Each edge is printed once
- [ ] A circle of 100,000 nodes does not crash my program

## 3. Interview script: understand the problem (≈4 min)

**Me:** I give each edge one direction, and afterwards every node must reach every other node. That's called **strongly connected**. Must I keep the order of the edges in the output?

**Interviewer:** The task asks for m lines with the directions. You may print them in any order.

**Me:** Is the graph connected?

**Interviewer:** The statement doesn't promise it.

**Me:** Then a graph with two separate parts is impossible, and I have to notice that. Let me look at examples. A circle works: I direct it all the way round. Example 3 is a triangle with one more edge to node 4.

```text
1 --- 3 --- 4          3 -> 4 :   nobody gets away from 4
 \   /                 4 -> 3 :   nobody gets to 4
   2
```

**Interviewer:** So a node with one edge is a problem. Is that the only problem?

**Me:** No. Take two triangles, and connect them by one edge.

```text
1 --- 3 --- 4 --- 6
 \   /       \   /
   2           5
```

**Me:** Every node has at least two edges. But the edge 3–4 is the only connection between the two halves. It can lead to the right or to the left, not both. Such an edge is called a **bridge**: without it, the graph falls apart.

**Interviewer:** And if there is no bridge?

**Me:** I hope that it always works then. In Example 2 the two triangles share a node instead, and there it works. I need a rule for the directions, and a proof.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| m ≤ 2 · 10^5 | Trying directions means 2^m ways. Testing each edge with its own search means up to 8 · 10^10 steps. |
| n ≤ 10^5 | The walk can get 100,000 nodes deep. I need my own path instead of recursion. |
| The graph is simple | Two edges between the same nodes don't occur. With at least one edge there are at least two nodes. |
| Any valid solution is accepted | I can take the directions that my search gives me. |
| Time limit 1 s | Fast input for 400,000 numbers, and all output in one piece. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The lines may come in any order | I can write an edge at the moment when I use it. |
| The graph may be disconnected | At the end I check whether all nodes were found. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If it's impossible, nothing else is printed | "Only print IMPOSSIBLE". So I collect the lines first, and print them when I know that it works. |

### Edge cases I will keep in mind

- Two nodes and one edge: impossible.
- Two separate circles: impossible, although each part would work.
- Two circles that are connected by one edge: impossible.
- Two circles that share a node: possible.
- Node 1 without any edge: impossible.
- All possible edges between four nodes: several arrows up from one node.
- A circle of 100,000 nodes: the longest path.

## 4. Think out loud: from first idea to best solution

> "I can try all directions, but there are 2^m. A bridge makes it impossible. If there's none, a walk that goes as deep as possible gives good directions: down to new nodes, and up from there to nodes on the path. So I could test every edge for being a bridge, and then walk. The test is expensive. But I can turn it around: walk first, and check whether the result is strongly connected. In the end I see that the walk itself can notice a bridge."

### Approach 1: Try all directions (too slow)

#### What I say out loud

> "Each edge has two directions, so there are 2^m combinations. For each one I check whether the graph is strongly connected. I print the first one that works."

#### Intuition

**How to check "everyone reaches everyone" without n searches.** Two questions are enough: does node 1 reach every node, and does every node reach node 1? If both are true, then you get from a to b over node 1: first a → 1, then 1 → b.

For the second question, I turn all arrows round and ask the first question again. [[cses-flight-routes-check|Flight Routes Check]] explains this trick in detail.

```text
from node 1 along the arrows              1 => every node
from node 1 against the arrows            every node => 1
together                                  a => 1 => b
```

#### Algorithm

1. Use the binary digits of a number `flips`. If digit i is 0, edge i goes from a to b, and otherwise from b to a.
2. For each `flips` from 0 to 2^m − 1, build the arrows.
3. Check with `reachesEverything` whether node 1 reaches all nodes, once along the arrows and once against them.
4. Print the first combination that passes both checks. If there is none, print `IMPOSSIBLE`.

`reachesEverything` marks node 1, and goes through the list of all arrows again and again. An arrow from a marked node marks its end. When a round brings nothing new, it stops.

#### Why it is correct

All combinations are tried, and each one is checked against the definition. So the first one that passes is valid, and if none passes, there is no solution.

#### Dry run

Example 1, with the edges 1–2, 1–3 and 2–3. The last digit of `flips` belongs to the first edge.

| `flips` | Arrows | Node 1 reaches all | All reach node 1 | Decision |
|---|---|---|---|---|
| 000 | 1→2, 1→3, 2→3 | yes | no | next |
| 001 | 2→1, 1→3, 2→3 | no | no | next |
| 010 | 1→2, 3→1, 2→3 | yes | yes | print |

The program prints `1 2`, `3 1`, `2 3`. Only 2 of the 8 combinations work: the two ways round the circle. In Example 2 it is 4 of 64.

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
            int[] from = new int[m], to = new int[m];
            for (int i = 0; i < m; i++) {
                boolean flip = (flips >> i & 1) == 1;
                from[i] = flip ? b[i] : a[i];
                to[i] = flip ? a[i] : b[i];
            }
            if (!reachesEverything(n, from, to) || !reachesEverything(n, to, from)) continue;
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < m; i++) out.append(from[i]).append(' ').append(to[i]).append('\n');
            System.out.print(out);
            return;
        }
        System.out.println("IMPOSSIBLE");
    }

    /** Can node 1 reach every node with the arrows from[i] -> to[i]? */
    static boolean reachesEverything(int n, int[] from, int[] to) {
        boolean[] seen = new boolean[n + 1];
        seen[1] = true;
        int found = 1;
        boolean changed = true;
        while (changed) {                                   // go through all arrows until nothing is new
            changed = false;
            for (int i = 0; i < from.length; i++) {
                if (!seen[from[i]] || seen[to[i]]) continue;
                seen[to[i]] = true;
                found++;
                changed = true;
            }
        }
        return found == n;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^m · n · m)** in the worst case. There are 2^m combinations. One check goes through all m arrows in each round, and a round without a new node is the last one, so there are at most n rounds. For m = 30 there are about 10^9 combinations, and m may be 200,000.

#### Space complexity

**O(n + m)** for the arrows and the marks.

#### The bridge to the next approach

> "Most combinations fail for a reason that I can see without trying. If an edge is a bridge, both of its directions are wrong, whatever the other edges do. So first I look for such an edge. And if there's none, I don't want to search for directions. I want a rule that gives them to me."

### Approach 2: Look for a bridge, then direct along a deep walk (too slow)

#### What I say out loud

> "For each edge, I leave it out and search from node 1. If I don't find all nodes, the answer is IMPOSSIBLE. If no edge fails, I walk through the graph as deep as possible, and direct each edge the way I use it first."

#### Intuition

The walk is a **depth-first search**, DFS for short. From the current node I take the next edge that has no direction yet. If it leads to a new node, I go there. If I know the node already, I only write down the arrow and stay. If no edge is left, I go back one step.

Here is what it does with Example 2.

```mermaid title="Example 2: solid arrows lead to new nodes, dotted arrows lead back up"
flowchart TD
    A["1"] --> C["3"]
    C --> E["5"]
    E --> D["4"]
    C --> B["2"]
    D -.-> C
    B -.-> A
```

Notice that there are only two kinds of arrows. The solid ones form a tree. I call the direction along them "down", and everything below a node its **subtree**. The dotted ones lead **up**, from a node to one that is above it in the tree. There is no arrow from one branch to another, for example from 2 to 4.

Why is that so? When I find an edge v–w without a direction and w is known already, then w can't be finished. If it were, w would have used all its edges, and this one would have a direction. So w is still on the path from node 1 to v, which means that it is above v.

#### Algorithm

1. Store each edge as two links with the numbers e and e + 1, where e is even. Then `e / 2` is the number of the edge, for both links.
2. For each edge: search from node 1 without using it. If fewer than n nodes are found, print `IMPOSSIBLE` and stop.
3. Start a path with node 1. Look at the last node v of the path, and at its next unused link e.
   - If there is none, take v off the path.
   - If the edge `e / 2` already has a direction, skip it.
   - Otherwise, write the arrow from v to w = `to[e]`. If w is new, append it to the path.

#### Why it is correct

**IMPOSSIBLE is right.** If the graph falls apart without an edge, this edge is the only connection between two parts, or the graph was not connected in the first place. In the first case the arrow leads from one part to the other, and there is no way back.

**Otherwise the directions are right.** The graph is connected and has no bridge.

- Node 1 reaches every node: go down along the solid arrows.
- Every node reaches node 1. Take a node v that isn't node 1, and the edge between v and the node p above it. This edge is no bridge. So there is another edge that connects the subtree of v with the rest of the graph. It isn't a solid arrow, since the only solid arrow into the subtree is the one from p to v. So it is dotted. It leads up, from a node x in the subtree of v to a node y outside of it. Since y is above x and not in the subtree of v, it is above v.
- So from v, I can go down to x and jump to y, which is above v. From y, I do the same again. Each time I get closer to node 1, until I am there.

Both together: from a to node 1, and from node 1 to b.

This is a well-known result: a connected graph can be directed in this way exactly if it has no bridge.

#### Dry run

Example 2. First the searches without one edge. The nodes are listed in the order in which they are found.

| Left out | Nodes found from node 1 | Decision |
|---|---|---|
| 1–2 | 1 3 5 4 2 | all found, no bridge |
| 1–3 | 1 2 3 5 4 | all found, no bridge |
| 2–3 | 1 3 2 5 4 | all found, no bridge |
| 3–4 | 1 3 2 5 4 | all found, no bridge |
| 3–5 | 1 3 2 4 5 | all found, no bridge |
| 4–5 | 1 3 2 5 4 | all found, no bridge |

Then the walk.

| Path | Edge | What happens | Arrow |
|---|---|---|---|
| `1` | 1–3 | 3 is new, go down | 1 → 3 |
| `1 3` | 3–5 | 5 is new, go down | 3 → 5 |
| `1 3 5` | 5–4 | 4 is new, go down | 5 → 4 |
| `1 3 5 4` | 4–3 | 3 is known | 4 → 3 |
| `1 3 5 4` | none left | leave 4, then leave 5 | |
| `1 3` | 3–2 | 2 is new, go down | 3 → 2 |
| `1 3 2` | 2–1 | 1 is known | 2 → 1 |
| `1 3 2` | none left | leave 2, then 3, then 1 | |

The program prints `1 3`, `3 5`, `5 4`, `4 3`, `3 2`, `2 1`. For Example 3, the fourth search (without 3–4) finds only 1, 3 and 2, and the program prints `IMPOSSIBLE`.

#### Java code

```java title="Approach 2: look for a bridge, then direct along a deep walk (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the link after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the node that link e leads to
        for (int e = 2; e <= 2 * m; e += 2) {               // the links e and e + 1 are one edge
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e;              // a -> b
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;  // b -> a
        }
        for (int edge = 1; edge <= m; edge++) {
            if (!connectedWithout(edge, n)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        System.out.print(directions(n, m));
    }

    /** Can node 1 reach every node without the given edge? */
    static boolean connectedWithout(int edge, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[1] = true;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (e / 2 == edge || seen[to[e]]) continue;
                seen[to[e]] = true;
                queue[size++] = to[e];
            }
        }
        return size == n;
    }

    /** Walks as deep as possible from node 1, and directs each edge the way it is used first. */
    static StringBuilder directions(int n, int m) {
        StringBuilder out = new StringBuilder();
        int[] unused = head.clone(), path = new int[n];     // unused[v] = the next link of v to look at
        boolean[] seen = new boolean[n + 1], used = new boolean[m + 1];
        int size = 0;
        seen[1] = true;
        path[size++] = 1;
        while (size > 0) {
            int v = path[size - 1], e = unused[v];
            if (e == 0) {                                   // all edges of v have a direction: go back
                size--;
                continue;
            }
            unused[v] = next[e];
            if (used[e / 2]) continue;                      // directed from the other end already
            used[e / 2] = true;
            int w = to[e];
            out.append(v).append(' ').append(w).append('\n');
            if (!seen[w]) {
                seen[w] = true;
                path[size++] = w;
            }
        }
        return out;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · (n + m))** in the worst case, if there is no bridge: m searches, and each one looks at all 2m links. The walk at the end is only O(n + m).

I counted the links that the searches look at. For n = 1,000 and m = 2,000 it is 8,000,000, and for twice the size it is 32,000,000. That is 2m² in both cases. For m = 200,000 it would be 8 · 10^10, many minutes at a rough 10^8 per second.

#### Space complexity

**O(n + m)** for the links, the path and the output.

#### The bridge to the next approach

> "The walk is cheap, the tests are expensive. Do I need the tests at all? The proof says: if there's no bridge, the directions of the walk are good. Turned around: if the directions are not good, there was a bridge or a missing connection. So I can walk first and look at the result. One check with two searches replaces m searches."

### Approach 3: Direct first, then check the result

#### What I say out loud

> "I walk from node 1 and direct the edges. Then I check whether the result is strongly connected: one search from node 1 along the arrows, and one against them. If the check fails, no other choice would have worked either."

#### Intuition

This is the check from Approach 1, used once instead of 2^m times. It's allowed because of what we proved in Approach 2: the walk finds a solution if there is one.

```text
Example 3:    1 -> 3 -> 2 -> 1      3 -> 4

along the arrows from 1:      1 3 4 2     all four
against the arrows from 1:    1 2 3       4 is missing: IMPOSSIBLE
```

Notice what the two searches find. The search along the arrows fails if the graph isn't connected. The search against the arrows finds the nodes that have a way back to node 1. If there is a bridge, everything below it is missing.

#### Algorithm

1. Walk as in Approach 2. Store the direction in the arrays: edge i now leads from `a[i]` to `b[i]`.
2. Search from node 1 with the arrows `a[i]` → `b[i]`.
3. Search from node 1 with the arrows `b[i]` → `a[i]`.
4. If one of them does not find all nodes, print `IMPOSSIBLE`. Otherwise print all edges.

#### Why it is correct

If both searches find all nodes, the printed directions are strongly connected, as explained in Approach 1.

If a search fails, then the directions of the walk are not good. In Approach 2 we saw that they are always good for a connected graph without a bridge. So the graph has a bridge or isn't connected, and then there is no solution at all.

#### Dry run

Example 2. The walk is the same as before. Edge by edge, in the order of the input, this gives:

| Edge | 1–2 | 1–3 | 2–3 | 3–4 | 3–5 | 4–5 |
|---|---|---|---|---|---|---|
| Direction | 2 → 1 | 1 → 3 | 3 → 2 | 4 → 3 | 3 → 5 | 5 → 4 |

| Search from node 1 | Nodes in the order found | Decision |
|---|---|---|
| along the arrows | 1 3 5 2 4 | all 5 found |
| against the arrows | 1 2 3 4 5 | all 5 found: print |

The program prints `2 1`, `1 3`, `3 2`, `4 3`, `3 5`, `5 4`. These are the same arrows as in Approach 2, in the order of the input.

#### Java code

```java title="Approach 3: direct first, then check the result"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // edge i connects a[i] and b[i]
        for (int i = 1; i <= m; i++) {
            a[i] = read(in);
            b[i] = read(in);
        }
        direct(n, a, b);                                    // now edge i leads from a[i] to b[i]
        if (!reachesAll(n, a, b) || !reachesAll(n, b, a)) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= m; i++) out.append(a[i]).append(' ').append(b[i]).append('\n');
        System.out.print(out);
    }

    /** Walks as deep as possible from node 1, and turns each edge into the way it is used first. */
    static void direct(int n, int[] a, int[] b) {
        int m = a.length - 1;
        int[] unused = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2], path = new int[n];
        for (int i = 1; i <= m; i++) {                      // the links 2i and 2i + 1 are edge i
            to[2 * i] = b[i]; next[2 * i] = unused[a[i]]; unused[a[i]] = 2 * i;
            to[2 * i + 1] = a[i]; next[2 * i + 1] = unused[b[i]]; unused[b[i]] = 2 * i + 1;
        }
        boolean[] seen = new boolean[n + 1], used = new boolean[m + 1];
        int size = 0;
        seen[1] = true;
        path[size++] = 1;
        while (size > 0) {
            int v = path[size - 1], e = unused[v];
            if (e == 0) {                                   // all edges of v have a direction: go back
                size--;
                continue;
            }
            unused[v] = next[e];
            if (used[e / 2]) continue;                      // directed from the other end already
            used[e / 2] = true;
            a[e / 2] = v;
            b[e / 2] = to[e];
            if (!seen[to[e]]) {
                seen[to[e]] = true;
                path[size++] = to[e];
            }
        }
    }

    /** Can node 1 reach every node with the arrows from[i] -> end[i]? */
    static boolean reachesAll(int n, int[] from, int[] end) {
        int[] head = new int[n + 1], next = new int[from.length], queue = new int[n];
        for (int i = 1; i < from.length; i++) {
            next[i] = head[from[i]];
            head[from[i]] = i;
        }
        boolean[] seen = new boolean[n + 1];
        int size = 0;
        seen[1] = true;
        queue[size++] = 1;
        for (int k = 0; k < size; k++) {
            for (int i = head[queue[k]]; i != 0; i = next[i]) {
                if (seen[end[i]]) continue;
                seen[end[i]] = true;
                queue[size++] = end[i];
            }
        }
        return size == n;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** The walk uses each of the 2m links once. Each of the two searches looks at each arrow once. For the largest input that is about a million simple steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)** for the links, the path and the lists of the two searches. There is no recursion.

#### The bridge to the next approach

> "This is linear, and I could stop here. But I go through the graph three times. The second search asks: does every node have a way up? The walk sees all arrows up anyway. If I remember for each subtree how far up its arrows lead, I can answer the question at the moment when I leave a node. Then one walk is enough, and I can stop at the first bridge."

### Approach 4: Notice bridges during the walk (recommended)

#### What I say out loud

> "I number the nodes in the order in which I find them. For each node I keep the smallest number that an arrow from its subtree leads to. When I leave a node, I look at this value. If it isn't smaller than the node's own number, nothing below leads further up, so the edge above the node is a bridge. At the end I check that I found all nodes."

#### Intuition

`time[v]` is the number of v in the order of finding. On the path from node 1 to the current node, these numbers get larger and larger. So "further up" is the same as "smaller number".

`low[v]` is the smallest number that can be reached from v by going down as often as you like, and then using at most one arrow up. This value is usually called the **low-link**.

```text
Example 2                     time   low    way to the low node
        1                       1     1
        |
        3                       2     1     3 -> 2 -> 1
      /   \
     5     2                  3   5   2 1   5 -> 4 -> 3      2 -> 1
     |
     4                        4     2       4 -> 3
```

Notice node 5. Its low is 2, which is the number of node 3. So from 5, one arrow up doesn't lead to node 1. That's fine. It only has to lead above node 5. From node 3, there is another way up.

For a node v that isn't node 1, the question is: is `low[v]` smaller than `time[v]`? In Example 3, node 4 has time 3 and low 3. So the edge 3–4 is a bridge. [[cses-necessary-roads|Necessary Roads]] uses the same test to list all bridges, and the lesson [[a8-bridges|Bridges]] derives it step by step.

#### Algorithm

1. Give node 1 the time 1, and set `low` to the same value. Put it on the path.
2. Look at the last node v of the path and its next unused link.
3. If the edge has a direction already, skip it. Otherwise write down the arrow v → w.
   - If w is new: give it the next number, set `low[w] = time[w]`, and append it to the path.
   - If w is known: it is above v. Set `low[v]` to `time[w]`, if that is smaller.
4. If v has no link left, take it off the path.
   - If the path is empty, v was node 1. The walk is over.
   - If `low[v]` equals `time[v]`, return false.
   - Otherwise pass `low[v]` on to the node above: its low is the smaller one of the two.
5. The directions are valid if all n nodes were found.

#### Why it is correct

**`low[v]` is right when v is left.** All arrows up from v were looked at directly. All nodes below v belong to the subtree of some child, and each child passed its value on when it was left. Nothing else is in the subtree of v.

**The test is right.** `low[v]` is never larger than `time[v]`, because it starts there and only gets smaller.

- If `low[v]` is smaller than `time[v]`, an arrow leads from the subtree of v to a node above v. This is the way up that the proof in Approach 2 needs.
- If they are equal, no arrow leaves the subtree of v. The only connection to the rest is the edge above v. So this edge is a bridge, and `IMPOSSIBLE` is right.

**The end is right.** If the walk ends without a bridge but some nodes are missing, the graph is not connected. If all nodes were found and every node except node 1 passed the test, then each one has a way up, and step by step a way to node 1. Node 1 reaches all nodes along the solid arrows.

**The 30-second version to say to the interviewer:**

> "I direct every edge the way a depth-first search uses it first: down to new nodes, or up to a node on the path. Node 1 reaches everything by going down. For the way back, each subtree needs an arrow that leaves it upwards. I track that with the low value. If a subtree has no such arrow, the edge above it is a bridge, and no choice of directions can work. If every subtree has one, you can climb to node 1 from everywhere."

#### Dry run

Example 2. An edge that already has a direction is skipped, and not shown here.

| Path | What happens | `time` | `low` |
|---|---|---|---|
| `1` | start | 1: 1 | 1: 1 |
| `1 3` | 1 → 3, new | 3: 2 | 3: 2 |
| `1 3 5` | 3 → 5, new | 5: 3 | 5: 3 |
| `1 3 5 4` | 5 → 4, new | 4: 4 | 4: 4 |
| `1 3 5 4` | 4 → 3, up | | 4: 2 |
| `1 3 5` | leave 4: 2 < 4, fine | | 5: 2, from node 4 |
| `1 3` | leave 5: 2 < 3, fine | | 3: 2, unchanged |
| `1 3 2` | 3 → 2, new | 2: 5 | 2: 5 |
| `1 3 2` | 2 → 1, up | | 2: 1 |
| `1 3` | leave 2: 1 < 5, fine | | 3: 1, from node 2 |
| `1` | leave 3: 1 < 2, fine | | 1: 1, unchanged |
| empty | leave 1: the walk is over | 5 of 5 found | |

The program prints `1 3`, `3 5`, `5 4`, `4 3`, `3 2`, `2 1`.

#### Java code

```java title="Approach 4: notice bridges during the walk (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the link after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the node that link e leads to
        for (int e = 2; e <= 2 * m; e += 2) {               // the links e and e + 1 are one edge
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e;              // a -> b
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;  // b -> a
        }
        StringBuilder out = new StringBuilder();
        System.out.print(direct(n, m, out) ? out : "IMPOSSIBLE\n");
    }

    /** Directs the edges in one walk from node 1. Returns false if that cannot work. */
    static boolean direct(int n, int m, StringBuilder out) {
        int[] unused = head.clone(), path = new int[n];     // unused[v] = the next link of v to look at
        int[] time = new int[n + 1], low = new int[n + 1];  // time[v] = when v was found, 0 = not yet
        boolean[] used = new boolean[m + 1];
        int size = 0, clock = 1;
        time[1] = low[1] = 1;
        path[size++] = 1;
        while (size > 0) {
            int v = path[size - 1], e = unused[v];
            if (e == 0) {                                   // v is finished: go back to its parent
                size--;
                if (size == 0) break;
                if (low[v] == time[v]) return false;        // no arrow leads from below v to above v
                int parent = path[size - 1];
                low[parent] = Math.min(low[parent], low[v]);
                continue;
            }
            unused[v] = next[e];
            if (used[e / 2]) continue;                      // directed from the other end already
            used[e / 2] = true;
            int w = to[e];
            out.append(v).append(' ').append(w).append('\n');
            if (time[w] == 0) {                             // a new node: go down
                time[w] = low[w] = ++clock;
                path[size++] = w;
            } else {                                        // w is above v: an arrow back up
                low[v] = Math.min(low[v], time[w]);
            }
        }
        return clock == n;                                  // was every node found?
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Every pass of the loop either uses up one of the 2m links, or takes a node off the path. So there are at most 2m + n passes, 500,000 for the largest input. Each one does a fixed number of steps. Writing the output takes O(m) as well.

#### Space complexity

**O(n + m).** `next` and `to` have 2m places each, and `head`, `unused`, `path`, `time` and `low` have about n places each. That is about 1.3 million `int` values, or 5.2 MB. The output is collected in memory, at most 14 characters per edge. There is no recursion.

## 5. Comparison table

n = number of nodes, m = number of edges. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all directions | O(2^m · n · m) | O(2^m · n · m) | O(n + m) |
| 2. Look for a bridge, then walk | O(m · (n + m)) without a bridge, less if one is found early | O(m · (n + m)) | O(n + m) |
| 3. Direct first, then check | O(n + m) | O(n + m) | O(n + m) |
| 4. Notice bridges during the walk | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all directions | The definition as a program | Stops working at about 20 edges | As a reference for tests |
| 2. Look for a bridge, then walk | Shows the reason for IMPOSSIBLE | Up to 8 · 10^10 steps | To explain the idea |
| 3. Direct first, then check | Linear, and needs no low values | Three passes, more code | If you are not sure about low values |
| 4. Notice bridges during the walk | One pass; also tells you which edge is the problem | The test has to be explained well | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it in the order of the approaches: a bridge makes it impossible, the walk gives directions, and the low values notice the bridges.

**Is it optimal?** Yes, in time. All m edges must be read and printed, so Ω(m) is a lower bound.

**When another one is better in practice:** Approach 3 is a good second choice. It has the same order of growth, and each part is easy to test alone. If you get confused with the low values in an interview, switch to it.

**Where to stop:** after Approach 4. There is nothing left to gain except constant factors.

## 7. Interview script: code it and test it

### What I say while coding

> "The two links of an edge have the numbers e and e + 1, with e even. So `e / 2` is the same for both, and I can mark an edge as used. I start with 2, because 0 means the end of a list."

> "The mark `used` does two things. It makes sure that each edge is printed once. And it stops the walk from going back over the edge it came from."

> "`unused[v]` remembers where I am in the list of v. When I come back to v, I go on from there."

> "When I leave v, I take it off the path first. Then the end of the path is the node above it."

> "Node 1 has no node above it. So I must stop before I test its low value, since that is always equal to its time."

> "I print the text only if the walk succeeded and `clock` equals n."

### Testing out loud

**A normal case, Example 1:** the walk is 1 → 3, 3 → 2, 2 → 1. Node 2 gets the low 1 and passes it to node 3. Both are smaller than their times 3 and 2. All three nodes are found. It prints `1 3`, `3 2`, `2 1`. That's the circle in the other direction. Correct.

**Two nodes and one edge:** 1 → 2, node 2 has time 2. Its only edge is used, so it is left with low 2. They are equal, and it prints `IMPOSSIBLE`. Correct.

**Two separate circles, 1–2–3 and 4–5–6:** the walk goes round the first circle and ends. No bridge was found, but `clock` is 3 and n is 6. It prints `IMPOSSIBLE`. Correct.

**Two circles connected by the edge 3–4:** the walk goes 1 → 3 → 4 → 6 → 5, and 5 → 4 leads up. Nodes 5 and 6 get the low 3, which is the time of node 4. Both are fine. Node 4 is left with low 3 and time 3. It prints `IMPOSSIBLE`. Correct.

**Two circles that share a node:** this is Example 2. Node 5 has the low 2, the time of node 3. That is equal to the time of the node above it, but smaller than its own time 3. So it is no bridge. Correct.

**Node 1 without any edge, n = 4 with the circle 2–3–4:** the path starts with node 1, which has no links. The walk is over at once, `clock` is 1, and it prints `IMPOSSIBLE`. Correct.

**All six edges between four nodes:** the walk goes 1 → 4 → 3 → 2. From node 2, two arrows lead up: to 4 with the time 2, and to 1 with the time 1. The low gets smaller twice, to 2 and then to 1. After that 3 → 1 is written. It prints `1 4`, `4 3`, `3 2`, `2 4`, `2 1`, `3 1`. Correct.

**A circle of 100,000 nodes:** all nodes are on the path at the same time, and the array `path` has room for n nodes. The last arrow leads up to node 1, and the low 1 is passed on all the way. It prints 100,000 lines.

**Official tests:** all four approaches give a right answer on the 10 CSES tests stored with this site. The largest has 9 nodes and 11 edges. My test accepts every valid choice of directions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Any order of the lines, connected or not |
| Examples | 5 min | One edge at a node, two circles with one edge between them |
| The rule | 8 min | Deep walk, arrows only up or down, proof |
| Low values | 6 min | Meaning of time and low, the test when leaving |
| Code | 11 min | Links in pairs, path, low, output |
| Test | 4 min | Two nodes, two circles in three versions |
| Challenges and follow-ups | 5 min | Shared node, no arrows between branches |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "every subtree needs an arrow that leads out of it upwards". The proof, the low values and the test all follow from it.

**If you get stuck:**

1. Draw two triangles, once with a shared node and once with an edge between them. The difference shows you the reason for IMPOSSIBLE.
2. If you have no rule for the directions, walk through a small graph with a pencil and never lift it. Look at the edges that lead to known nodes.
3. If the low values are the problem, use Approach 3. It needs only searches.

## 9. Interviewer challenges

### About the walk

#### Can an edge connect two different branches of the tree?

**What they are testing:** whether you know why this search works for graphs without directions.

**How to reason:** suppose the edge v–w connects two branches, and w was found first. What did the walk do at w before it left w?

**What I say:** "No. Say w was found first. Before the walk leaves w for good, it looks at every edge of w, also at the one to v. If v is still new at that moment, the walk goes to v, and v is below w. So v can never be in another branch. That's why every edge that isn't in the tree leads up."

**Nuance:** this is only true without given directions. In a directed graph, the walk can meet arrows into branches that are finished already. That's why algorithms for strongly connected components are more complicated, see [[cses-planets-and-kingdoms|Planets and Kingdoms]]. A breadth-first search doesn't have this property either, so it can't replace the walk here.

#### In Example 2, the graph falls apart without node 3. Why is that not a problem?

**What they are testing:** the difference between a bridge and a node that holds the graph together.

**How to reason:** what can be used only in one direction, an edge or a node?

**What I say:** "A node can be passed as often as I like, in both directions. I can go from the first circle to the second over node 3, and later come back over node 3. An edge has one direction only. So only edges can be a bottleneck. In the code, this is the difference between two tests. `low[v] == time[v]` finds a bridge above v. `low[v] >= time[parent]` would find a parent that holds the graph together. With that second test, Example 2 gives IMPOSSIBLE, and so does Example 1. I tried it."

**Nuance:** such a node is called an articulation point or cut node. [[cses-necessary-cities|Necessary Cities]] asks for exactly these nodes.

### About the low values

#### An arrow up may only be used once. Why is that enough?

**What they are testing:** whether you understand what low really says, and what it doesn't say.

**How to reason:** look at node 5 in Example 2. Its low is 2, but it can also reach node 1, which has the time 1. Is the value wrong?

**What I say:** "low isn't the smallest number that v can reach. It's the smallest number with at most one arrow up. For the test this is enough. I only want to know whether the subtree of v can be left at all. To leave it, the first arrow out decides. What happens after that is the business of the node where I land. That node has passed or will pass its own test."

**Nuance:** if I used `low[w]` instead of `time[w]` for an arrow up from v to w, the test for bridges would still be right, because such a value still says that the subtree can be left. But for cut nodes it would be wrong. So I use the version that is right for both.

## 10. Follow-up questions the interviewer might ask

**"Print the edges that make it impossible."**
Don't stop at the first bridge. Collect the edge above v each time `low[v]` equals `time[v]`, and still go on. For a disconnected graph, start a walk in each part. O(n + m) time and space. This is [[cses-necessary-roads|Necessary Roads]].

**"How many edges must be added at least, so that it becomes possible?"**
Assume that the graph is connected. Combine all nodes that stay connected without the bridges into one group. The groups and the bridges form a tree. Every leaf of this tree needs a new edge, and one new edge can serve two leaves. With k leaves, (k + 1) / 2 edges are needed, rounded down, and that is also enough if there are at least two groups. O(n + m) time and space. [[cses-network-renovation|Network Renovation]] does this for a tree.

**"Choose the directions so that there is no circle at all."**
That is the opposite task, and much easier. Direct every edge from the smaller to the larger number. O(m) time, O(1) extra space. See [[cses-acyclic-graph-edges|Acyclic Graph Edges]].

**"There may be several edges between the same two nodes."**
Nothing has to be changed. The program marks edges by their number, not by the nodes. The second edge between v and the node above it counts as an arrow up, and that's right: two edges between the same nodes are a circle of length two. A program that skips "the node I came from" would fail here. O(n + m) time and space.

**"If it is impossible, get as close as possible: as few strongly connected components as you can."**
Use the same directions and ignore the bridges. Each bridge must separate two components, whatever its direction is. For a connected graph with b bridges, b + 1 components are the best possible, and the walk reaches this number. O(n + m) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only that each node has two edges.** Two circles connected by one edge pass this check, and it is still impossible.
- **Checking only one direction.** In Approach 3, without the search against the arrows, Example 3 prints `2 1`, `1 3`, `3 2`, `3 4` (verified). Nobody gets away from node 4.
- **Rejecting a node that holds the graph together.** Example 2 is possible.
- **Using a breadth-first search for the directions.** Then edges can connect two branches, and the proof doesn't hold any more.

### Implementation mistakes

> [!MISTAKE] Testing the start node
> Node 1 has nothing above it, so its low is always equal to its time. If the walk doesn't stop before the test, the program prints `IMPOSSIBLE` for every graph, also for Example 1 (verified).

- **Forgetting nodes that were never found.** With `return true` at the end, two separate circles give the directions of the first circle only (verified).
- **Not marking used edges.** Then each edge can be printed in both directions. Example 1 gives six lines instead of three (verified).
- **Not passing the low value on.** Without this line, node 3 in Example 1 keeps the low 2, and the program prints `IMPOSSIBLE` (verified).
- **Printing lines during the walk.** If a bridge is found later, some lines are already printed. Collect them first.
- **Recursion.** A circle of 100,000 nodes makes it 100,000 calls deep, too deep for the default stack of a typical JVM.

## 12. Pattern recognition

**The pattern:** depth-first search on a graph without directions, with the time of finding and a low value. The edges split into a tree and arrows up, and the low value says whether a subtree is connected to the rest in a second way.

**Signals in the problem statement:**

- "One-way streets", or "choose a direction for each edge".
- The question whether something still works when one edge is missing.
- "Every node reaches every other node", together with edges that can be chosen.
- Up to 10^5 nodes, so there is no time for one search per edge.

**Related problems in this list:**

- [[cses-necessary-roads|Necessary Roads]]: prints all bridges.
- [[cses-necessary-cities|Necessary Cities]]: the same question for nodes.
- [[cses-network-renovation|Network Renovation]]: adds edges until there is no bridge.
- [[cses-flight-routes-check|Flight Routes Check]]: the directions are given, and you only check.
- [[cses-acyclic-graph-edges|Acyclic Graph Edges]]: the opposite wish, no circle at all.

**Takeaway:** a graph can be turned into one-way streets exactly if it is connected and has no bridge, and a depth-first search gives you the directions for free.

## 13. 60-second revision card

**Key insight:** direct every edge the way a depth-first search uses it first. It works exactly if every subtree has an arrow that leads out of it upwards.

**Invariant:** when a node v is left, `low[v]` is the smallest time that the subtree of v reaches with at most one arrow up.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Strongly Connected Edges with one depth-first search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] unused = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2];
        for (int e = 2; e <= 2 * m; e += 2) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = unused[a]; unused[a] = e;
            to[e + 1] = a; next[e + 1] = unused[b]; unused[b] = e + 1;
        }
        int[] time = new int[n + 1], low = new int[n + 1], path = new int[n];
        boolean[] used = new boolean[m + 1];
        StringBuilder out = new StringBuilder();
        int size = 1, clock = 1;
        time[1] = low[1] = path[0] = 1;
        boolean possible = true;
        while (possible) {
            int v = path[size - 1], e = unused[v];
            if (e == 0) {
                if (--size == 0) break;
                possible = low[v] < time[v];
                low[path[size - 1]] = Math.min(low[path[size - 1]], low[v]);
                continue;
            }
            unused[v] = next[e];
            if (used[e / 2]) continue;
            used[e / 2] = true;
            int w = to[e];
            out.append(v).append(' ').append(w).append('\n');
            if (time[w] == 0) {
                time[w] = low[w] = ++clock;
                path[size++] = w;
            } else {
                low[v] = Math.min(low[v], time[w]);
            }
        }
        System.out.print(possible && clock == n ? out : "IMPOSSIBLE\n");
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Check that all nodes were found.
- Don't test the start node.
- Compare low with the time of the node itself, not with the time of the node above it.
- Mark edges, not nodes, as used, and print only at the end.

**What to say in one breath:** "A bridge makes it impossible, since it can lead in one direction only. Otherwise I run a depth-first search from node 1, and direct tree edges down and all others up. Each subtree has an arrow that leads out of it upwards, so everyone can climb to node 1, and node 1 reaches everyone. The low values find a bridge during the same walk. Linear time."
