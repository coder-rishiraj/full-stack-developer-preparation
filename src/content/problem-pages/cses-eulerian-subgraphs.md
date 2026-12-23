---
problemId: cses-eulerian-subgraphs
title: Eulerian Subgraphs
source: cses
sourceUrl: https://cses.fi/problemset/task/2078
difficulty: hard
patterns: [advanced, union-find, spanning-tree, parity, counting]
relatedLessons: [a8-union-find, a8-connected-components, a8-euler-path, a13-xor-tricks, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a graph with n nodes and m edges. The edges have no direction. For each edge you decide: keep it or remove it. All nodes stay. The **degree** of a node is the number of kept edges at this node.

Count in how many ways you can choose the edges so that every node has an even degree. Print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4 3`, then the edges `1 2`, `1 3`, `2 3`
- Output: `2`
- Why: you can keep all three edges, and each of the nodes 1, 2 and 3 has the degree 2. Or you remove all of them, and each degree is 0. Node 4 has no edges, so it always has the degree 0.

**Example 2** (an extra example)

- Input: `4 5`, then the edges `1 2`, `1 3`, `2 3`, `2 4`, `3 4`
- Output: `4`
- Why: keep nothing, or the triangle 1, 2, 3, or the triangle 2, 3, 4, or the square 1, 2, 4, 3 without the edge 2–3.

**Example 3** (an extra example)

- Input: `5 0`
- Output: `1`
- Why: there are no edges, so there is only one choice: keep nothing.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, 0 ≤ m ≤ 2 · 10^5, and 1 ≤ a, b ≤ n.
- There is at most one edge between two nodes, and each edge connects two different nodes.
- Time limit: 1 second (memory limit 512 MB).

The statement calls such a choice of edges an Eulerian subgraph. For this task, only the even degrees matter. The kept edges need not be connected.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is very short. The difficulty is to understand which decisions are free, and which ones follow from the others.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. List all solutions for Example 2 by hand.
3. Add one edge at a time to an empty graph with four nodes. Write down the answer after each edge. When does it change, and how?
4. Say a first solution. Up to how many edges can it work?
5. Write a solution that can handle 200,000 edges, and test it with all three examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at a graph without any circle, such as a line or a star. A node with one edge has no choice. What is the answer for such a graph?

> [!HINT] Hint 2: the kind of tool you need
> Choose a tree that connects the nodes of each part. Decide the other edges first, in any way you like. How many ways are left for the tree edges?

> [!HINT] Hint 3: almost the whole plan
> The edges outside the trees are free, and the tree edges follow from them. So the answer is 2 to the power of the number of edges outside the trees. To count them, go through the edges and keep track of which nodes are connected already. An edge between two nodes that are connected already is such an edge: double the answer.

**Check yourself before revealing the walkthrough**

- [ ] A graph without edges gives 1, not 0
- [ ] A line of nodes gives 1
- [ ] Example 1 gives 2, although node 4 is alone
- [ ] Two separate triangles give 4
- [ ] The answer stays correct when it gets larger than 10^9 + 7
- [ ] I can explain why the answer is always a power of 2

## 3. Interview script: understand the problem (≈4 min)

**Me:** I decide for each edge whether to keep it, and all degrees must be even. Normally "Eulerian" also means that you can walk over all edges in one round trip. Do the kept edges have to be connected?

**Interviewer:** No. In this task only the even degrees count.

**Me:** And is it allowed to keep nothing?

**Interviewer:** Look at the example.

**Me:** The triangle has the answer 2: all edges or none. So the empty choice counts. Then the answer is always at least 1. Let me do Example 2 by hand.

```text
the graph       nothing     triangle     triangle     square
1 --- 2         1     2     1 --- 2      1     2      1 --- 2
|   / |                     |   /            / |      |     |
|  /  |                     |  /            /  |      |     |
3 --- 4         3     4     3     4      3 --- 4      3 --- 4
```

**Me:** That's 4. And I see a connection: if I take both triangles together, the edge 2–3 is in both of them. If it cancels out, I get the square.

**Interviewer:** Why should it cancel out?

**Me:** I'm not sure yet whether that helps. But think of the parities. If I combine two solutions and drop the edges that are in both, each degree is even plus even, minus 2 for each dropped edge. So it's even again. New solutions can be built from old ones.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| m ≤ 2 · 10^5 | There are 2^m choices, so I can't go through them. I need a rule for the count. |
| 0 ≤ m | The graph can have no edges. Then the answer is 1. |
| The answer is taken modulo 10^9 + 7 | The true count can have about 60,000 digits. I reduce after each step. |
| n ≤ 10^5 | About one step per node and edge is fine. |
| Time limit 1 s | Fast input for 400,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The kept edges need not be connected | Two separate triangles may both be kept. I only look at degrees. |
| Keeping nothing counts | The count starts at 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The graph may be disconnected | The statement doesn't promise a connected graph, and in Example 1 node 4 is alone. |

### Edge cases I will keep in mind

- No edges at all: `5 0`.
- One node and no edges: `1 0`.
- A line of nodes: only the empty choice works.
- Two separate triangles: the choices in the parts are independent.
- An answer that is larger than the modulus: ten nodes with all 45 edges.
- The largest input: 200,000 edges.

## 4. Think out loud: from first idea to best solution

> "I can test all choices for a small graph. Then I look for decisions that aren't really decisions. In a tree, everything is forced from the leaves inwards. So only the edges outside of a tree are free. If each choice for them can be completed in exactly one way, I only have to count these edges."

As on the page [[cses-even-outdegree-edges|Even Outdegree Edges]], only the **parity** of a degree matters, which means whether it is even or odd. Keeping an edge flips the parity of both of its ends.

### Approach 1: Test every choice of edges (too slow)

#### What I say out loud

> "Each edge is kept or removed, so there are 2^m choices. For each one I compute the parities of all degrees, and count it if all are even."

#### Intuition

A choice can be written as a number with one binary digit for each edge: 1 means "kept". So going from 0 to 2^m − 1 goes through all choices.

```text
edges of Example 2:    3-4   2-4   2-3   1-3   1-2
kept = 11011            1     1     0     1     1     the square
```

#### Algorithm

1. For each number `kept` from 0 to 2^m − 1: go through the edges, and for each kept edge, flip `odd` at both of its ends.
2. If no node is odd, add 1 to the count.
3. Print the count.

#### Why it is correct

The numbers from 0 to 2^m − 1 and the choices belong together one to one. Each choice is tested against the definition, and counted once if it passes.

#### Dry run

Example 2 with 5 edges, so there are 32 choices. These are four of them.

| `kept` | Kept edges | Odd nodes | Decision |
|---|---|---|---|
| 00000 | none | none | count = 1 |
| 00001 | 1–2 | 1, 2 | no |
| 00011 | 1–2, 1–3 | 2, 3 | no |
| 00111 | 1–2, 1–3, 2–3 | none | count = 2 |

Later, 11011 (the square) and 11100 (the triangle 2, 3, 4) pass too. It prints `4`. The other 28 choices fail.

#### Java code

```java title="Approach 1: test every choice of edges (only for small m)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = read(in);
            b[i] = read(in);
        }
        int count = 0;
        for (long kept = 0; kept < 1L << m; kept++) {       // bit i is 1: edge i is kept
            if (allEven(kept, n, a, b)) count = (count + 1) % MOD;
        }
        System.out.println(count);
    }

    /** Does every node have an even degree if only these edges are kept? */
    static boolean allEven(long kept, int n, int[] a, int[] b) {
        boolean[] odd = new boolean[n + 1];
        for (int i = 0; i < a.length; i++) {
            if ((kept >> i & 1) == 0) continue;
            odd[a[i]] = !odd[a[i]];
            odd[b[i]] = !odd[b[i]];
        }
        for (boolean o : odd) if (o) return false;
        return true;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^m · (n + m))**: 2^m choices, and each test goes through all edges and all nodes. For m = 30 that is about 10^9 choices, and m may be 200,000.

#### Space complexity

**O(n + m)** for the edges and the parities.

#### The bridge to the next approach

> "28 of 32 choices fail in Example 2. When does a choice fail? In the second row, node 1 has only one kept edge. The decision about 1–3 was wrong, given the one about 1–2. So some decisions follow from others. If a node has only one undecided edge left, its parity tells me what to do with this edge. I need an order in which this happens again and again."

### Approach 2: Decide only the edges outside a tree (too slow)

#### What I say out loud

> "I grow a tree in each part of the graph. First I decide the edges outside the trees, in all possible ways. Then I go from the leaves to the root. At each node, the only undecided edge is the one to its parent. If the node is odd, I keep this edge, and otherwise I remove it. If the root is even at the end, it's a solution."

#### Intuition

A **spanning tree** connects all nodes of a part without a circle. One node is the **root**, and each other node has one tree edge to its **parent**. All trees together are called a **spanning forest**.

```mermaid title="Example 2: solid lines are the tree, dotted lines are the free edges"
flowchart TD
    A["1: root"] --- B["2"]
    A --- C["3"]
    C --- D["4"]
    B -.- C
    B -.- D
```

There are five edges, but only two of them are free. So there are 4 cases instead of 32.

```text
free edges kept     then the tree edges must be      result

none                none                             nothing
2-3                 1-2 and 1-3                      triangle 1, 2, 3
2-4                 3-4, 1-2 and 1-3                 square
2-3 and 2-4         3-4                              triangle 2, 3, 4
```

Notice that each of the 4 cases gives a different solution, and that none of them fails. I will come back to this.

#### Algorithm

1. Run a breadth-first search in each part. It gives the list `order`, in which parents come before their children, and the array `parent`. Mark the tree edges.
2. For each choice of the free edges: compute the parities that they cause.
3. Go through `order` backwards. If a node is odd, keep the edge to its parent, which flips the parity of the parent. If an odd node has no parent, this choice fails.
4. Count the choices that don't fail.

#### Why it is correct

**The tree edges are forced.** When the loop comes to a node v, all edges of v are decided, except the one to its parent. The edges outside the tree were decided first. The edges to the children were decided when the children were handled, since they come later in `order`. So v has exactly one edge left, and exactly one decision makes v even.

**Every solution is counted once.** Take any solution. It contains some set of free edges. When the loop starts with this set, each step is forced, so it ends with exactly this solution. Two different sets of free edges can't give the same solution, because the solutions differ in the free edges.

#### Dry run

Example 2. The order is 1, 3, 2, 4. The free edges are 2–3 (last digit) and 2–4. The loop handles the nodes 4, 2, 3, 1.

| `kept` | Odd at the start | Node 4 | Node 2 | Node 3 | Root 1 | `count` |
|---|---|---|---|---|---|---|
| 00 | none | even | even | even | even | 1 |
| 01 | 2, 3 | even | odd: keep 1–2 | odd: keep 1–3 | even | 2 |
| 10 | 2, 4 | odd: keep 3–4 | odd: keep 1–2 | odd: keep 1–3 | even | 3 |
| 11 | 3, 4 | odd: keep 3–4 | even | even | even | 4 |

In the row 10, node 3 is even at the start. It gets odd when node 4 keeps the edge 3–4. In the row 11 it's the other way round: 3 is odd at the start and becomes even. It prints `4`.

#### Java code

```java title="Approach 2: decide only the edges outside a tree (only for small numbers of circles)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static int[] order, parent;                             // nodes from the roots outwards; 0 = no parent

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = read(in);
            b[i] = read(in);
        }
        boolean[] inTree = growTrees(n, a, b);
        int free = 0;                                       // move the edges outside the trees to the front
        for (int i = 0; i < m; i++) {
            if (inTree[i]) continue;
            a[free] = a[i];
            b[free++] = b[i];
        }
        int count = 0;
        for (long kept = 0; kept < 1L << free; kept++) {    // bit i is 1: free edge i is kept
            if (canBeCompleted(kept, free, n, a, b)) count = (count + 1) % MOD;
        }
        System.out.println(count);
    }

    /** Decides the tree edges from the leaves to the roots. Are the roots even in the end? */
    static boolean canBeCompleted(long kept, int free, int n, int[] a, int[] b) {
        boolean[] odd = new boolean[n + 1];
        for (int i = 0; i < free; i++) {
            if ((kept >> i & 1) == 0) continue;
            odd[a[i]] = !odd[a[i]];
            odd[b[i]] = !odd[b[i]];
        }
        for (int k = n - 1; k >= 0; k--) {                  // children before their parents
            int v = order[k];
            if (!odd[v]) continue;                          // v is even: its tree edge is removed
            if (parent[v] == 0) return false;               // an odd root has no edge left
            odd[parent[v]] = !odd[parent[v]];               // v is odd: its tree edge is kept
        }
        return true;
    }

    /** Breadth-first search in each part. Fills order and parent, and marks the tree edges. */
    static boolean[] growTrees(int n, int[] a, int[] b) {
        int m = a.length;
        int[] head = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2];
        for (int i = 0; i < m; i++) {                       // the links 2i + 2 and 2i + 3 are edge i
            int e = 2 * i + 2;
            to[e] = b[i]; next[e] = head[a[i]]; head[a[i]] = e;
            to[e + 1] = a[i]; next[e + 1] = head[b[i]]; head[b[i]] = e + 1;
        }
        order = new int[n];
        parent = new int[n + 1];
        boolean[] seen = new boolean[n + 1], inTree = new boolean[m];
        int size = 0;
        for (int root = 1; root <= n; root++) {
            if (seen[root]) continue;
            seen[root] = true;
            order[size++] = root;
            for (int k = size - 1; k < size; k++) {
                for (int e = head[order[k]]; e != 0; e = next[e]) {
                    if (seen[to[e]]) continue;
                    seen[to[e]] = true;
                    inTree[e / 2 - 1] = true;
                    parent[to[e]] = order[k];
                    order[size++] = to[e];
                }
            }
        }
        return inTree;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m + 2^f · (n + f))**, where f is the number of free edges. A tree with k nodes has k − 1 edges. With c connected parts, all trees together have n − c edges. So f = m − n + c.

For a graph that is almost a tree, this is a big step forward. But with n = 100,000 and m = 200,000 there are at least 100,001 free edges.

#### Space complexity

**O(n + m)** for the links, the list and the parities.

#### The bridge to the next approach

> "In the dry run the root was even each time. Is that luck? Keeping an edge adds 1 to the degree of two nodes. So the sum of all degrees in a part is always even: twice the number of kept edges. If all nodes except the root are even, the root must be even too. So no choice ever fails, and I count to 2^f one by one. I can compute 2^f directly. I don't even need the trees, only the number of edges outside of them."

### Approach 3: Double the answer for each edge that closes a circle (recommended)

#### What I say out loud

> "I add the edges one by one, and keep track of the groups of connected nodes. If an edge joins two groups, the answer stays the same. If both ends are in the same group already, the edge closes a circle, and the answer doubles. To know the groups I use union–find."

#### Intuition

Let me ask what one new edge a–b changes.

**Case 1: a and b weren't connected.** Then the new edge is the only connection between two groups. No solution can keep it. Suppose one did, and look only at the group of a. All its nodes have an even degree, and the edge a–b adds 1 to that sum. All other kept edges in the group add 2. So the sum would be odd, but it is a sum of even numbers. That is a contradiction. So the count stays as it was.

**Case 2: a and b were connected.** Then there is a path between them, and together with the new edge it is a circle. Now I can pair up solutions.

```text
S:   a solution without the new edge
C:   the circle through the new edge

S  with the edges of C turned round (kept <-> removed)
   = a solution with the new edge

Example 2, new edge 3-4, C = the triangle 2, 3, 4:

nothing            <->   triangle 2, 3, 4
triangle 1, 2, 3   <->   square
```

Each node of the circle has two circle edges. Turning both round changes the degree by +2, −2 or 0, so it stays even. And doing it twice brings back S. So for each solution without the new edge there is exactly one with it. The count doubles.

**[[a8-union-find|Union–find]]** is a data structure for groups. Each group has a leader. `find(v)` walks to the leader of v. Two nodes are in the same group exactly if they have the same leader. To join two groups, one leader gets the other one as its leader.

#### Algorithm

1. Each node is its own group. Set `answer = 1`.
2. For each edge, find the leaders of its two ends.
   - The same leader: `answer = answer * 2 % MOD`.
   - Different leaders: join the smaller group to the larger one.
3. Print `answer`.

#### Why it is correct

**Invariant:** after each edge, `answer` is the number of solutions for the graph with the edges read so far, modulo 10^9 + 7.

- At the start there are no edges. The empty choice is the only one, and it is a solution. So the answer is 1.
- In case 1 the count stays, and in case 2 it doubles. The intuition above proves both.
- The remainder of a doubled number can be computed from the remainder of the number. So reducing at each step is fine.

**The same as a formula.** Each edge that joins two groups lowers the number of groups by one. It starts at n and ends at c, the number of connected parts. So n − c edges join, and the other m − n + c edges double. The answer is **2^(m − n + c)**. This is the number of free edges from Approach 2.

**The 30-second version to say to the interviewer:**

> "Take a spanning tree in each part. I can choose the other edges freely. Then the tree edges are forced from the leaves to the root, and the root is even by itself, because the sum of all degrees is always even. So the answer is 2 to the number of edges outside the trees. While reading the edges, an edge is outside if its ends are connected already. Union–find tells me that, and I double the answer."

#### Dry run

Example 2.

| Edge | Leaders | Decision | Groups after | `answer` |
|---|---|---|---|---|
| start | | | {1} {2} {3} {4} | 1 |
| 1–2 | 1 and 2 | different: join | {1, 2} {3} {4} | 1 |
| 1–3 | 1 and 3 | different: join | {1, 2, 3} {4} | 1 |
| 2–3 | 1 and 1 | the same: a circle | {1, 2, 3} {4} | 2 |
| 2–4 | 1 and 4 | different: join | {1, 2, 3, 4} | 2 |
| 3–4 | 1 and 1 | the same: a circle | {1, 2, 3, 4} | 4 |

It prints `4`. With the formula: 5 − 4 + 1 = 2, and 2^2 = 4.

In Example 1, 1–2 and 1–3 join, and 2–3 doubles: `2`. The groups at the end are {1, 2, 3} and {4}, so c = 2, and 3 − 4 + 2 = 1.

#### Java code

```java title="Approach 3: double the answer for each edge that closes a circle (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] leader = new int[n + 1], size = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            leader[v] = v;                                  // at first, each node is a group of its own
            size[v] = 1;
        }
        int answer = 1;                                     // without edges: only the empty choice
        for (int i = 0; i < m; i++) {
            int a = find(leader, read(in)), b = find(leader, read(in));
            if (a == b) {
                answer = answer * 2 % MOD;                  // the edge closes a circle: keep it or not
                continue;
            }
            if (size[a] < size[b]) {
                int t = a;
                a = b;
                b = t;
            }
            leader[b] = a;                                  // join the smaller group to the larger one
            size[a] += size[b];
        }
        System.out.println(answer);
    }

    /** The leader of the group of v. Shortens the way for the next time. */
    static int find(int[] leader, int v) {
        while (leader[v] != v) {
            leader[v] = leader[leader[v]];
            v = leader[v];
        }
        return v;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · α(n))**. Here α is the inverse Ackermann function, which grows so slowly that it is at most 4 for every input that fits in a computer. This is the known bound for union–find that joins by size and shortens the ways, summed over all operations. A single `find` can take up to log₂ n steps.

I counted the steps of all `find` calls for a random connected graph with n = 100,000 and m = 200,000. The 400,000 calls made 293,077 steps, and the longest one made 3.

#### Space complexity

**O(n)**: two arrays with n + 1 numbers each, about 0.8 MB for the largest input. The edges are not stored. There is no recursion.

## 5. Comparison table

n = number of nodes, m = number of edges, f = m − n + c = number of edges outside the trees, where c is the number of connected parts. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every choice of edges | O(2^m · (n + m)) | O(2^m · (n + m)) | O(n + m) |
| 2. Decide only the edges outside a tree | O(m + 2^f · (n + f)) | O(m + 2^f · (n + f)) | O(n + m) |
| 3. Double for each circle | O(n + m · α(n)) | O(n + m · α(n)) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every choice of edges | The definition as a program | Stops working at about 20 edges | As a reference for tests |
| 2. Decide only the edges outside a tree | Builds each solution, without a failed try | Still counts one by one | If the solutions have to be listed |
| 3. Double for each circle | Short, almost linear, doesn't store the edges | The reason must be explained, since the code doesn't show it | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code takes a few minutes, so use the time for the reason. Interviewers will ask why the answer is a power of 2.

**Is it optimal?** Almost. In the worst case all edges must be read, so Ω(m) is a lower bound. Finding the connected parts with a breadth-first search takes O(n + m), without the factor α(n), but it has to store all edges. In practice there is no difference.

**When another one is better in practice:** if the graph is already stored as lists of neighbours, count the parts with a search and use the formula 2^(m − n + c). If somebody wants to see the solutions, use Approach 2.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "`answer` starts at 1, for the empty choice."

> "I read an edge and find both leaders at once. I don't store the edge, because I never need it again."

> "The same leader means that there is a path between the two ends already. So this edge closes a circle, and I double."

> "`answer * 2` is at most 2,000,000,012. That still fits in an `int`, where the limit is 2,147,483,647. So I don't need a `long`."

> "I join the smaller group to the larger one, and `find` shortens the way as it walks. Both keep the ways short."

> "`find` is a loop and not a recursion."

### Testing out loud

**A normal case, Example 2:** two edges close a circle, so 1 · 2 · 2 = 4. It prints `4`. Correct.

**Example 1:** two edges join and one doubles. It prints `2`. Node 4 is never touched. Correct.

**No edges, `5 0`:** the loop doesn't run. It prints `1`. Correct.

**One node, `1 0`:** the same, `1`. Correct.

**A line of 100,000 nodes:** each edge joins a new node. It prints `1`. Correct, because a tree has no circle.

**Two separate triangles:** each has one edge that closes a circle. It prints `4`: none, the first, the second, or both. Correct.

**Ten nodes with all 45 edges:** 9 edges join and 36 double. 2^36 = 68,719,476,736, and the remainder modulo 10^9 + 7 is 719,476,260. It prints `719476260`. Correct.

**The largest input:** a connected graph with n = 100,000 and m = 200,000 has 100,001 edges that double. It prints `215447033`, and a separate program for powers gives the same number.

**Official tests:** all three approaches pass both CSES tests stored with this site. These are small, with 9 and 6 edges. So I also compared the approaches with each other on random graphs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Connected or not, the empty choice, m = 0 |
| By hand | 6 min | Line, triangle, two triangles with a common edge |
| The reason | 12 min | Free edges, forced tree edges, why the root is even |
| Code | 7 min | Union–find and doubling |
| Test | 4 min | No edges, a line, two triangles |
| Challenges and follow-ups | 10 min | Listing solutions, other parities, connected solutions |
| Reserve | 2 min | |

**Where the time should go:** into the reason. The program is short, and it's worth little if you can't say why it doubles.

**If you get stuck:**

1. Add edges one at a time to a small graph, and write down the answer each time. You will see 1, 1, 2, 2, 4, …
2. Draw a tree and try to find a solution with at least one edge. The leaves show you why there is none.
3. If you see the formula but not the proof, take one solution and one circle, and turn all edges of the circle round.

## 9. Interviewer challenges

### About the proof

#### Your free edges cause odd nodes. How do you know that the tree can always repair all of them?

**What they are testing:** whether the step "no choice fails" is proved or guessed.

**How to reason:** every node except the root can repair itself with one edge. What is known about the sum of all degrees?

**What I say:** "Each node that isn't the root makes itself even with the edge to its parent. Only the root has no such edge. But each kept edge adds exactly 2 to the sum of the degrees in its part. So this sum is even. All other degrees are even, so the degree of the root is even as well."

**Nuance:** [[cses-even-outdegree-edges|Even Outdegree Edges]] uses the same tree. There, each edge adds only 1 to the sum, so the root can stay odd, and the answer can be IMPOSSIBLE. Here that can't happen.

#### Does the answer depend on the order of the edges or on the tree?

**What they are testing:** whether you can separate the method from the result.

**How to reason:** which edges are free changes with the order. Does their number change?

**What I say:** "No. In another order, other edges close the circles. But the number of joining edges is always n − c, because each of them lowers the number of groups by one, from n down to c. So the number of doublings is always m − n + c. And the count of solutions is a property of the graph, so it can't depend on my order anyway."

**Nuance:** this number is called the cycle rank of the graph. The solutions form a space in which "combine and cancel" is the addition, and the cycle rank is its dimension. You don't need these words in an interview, but they explain why the answer is a power of 2.

### About variations

#### What changes if the kept edges have to be connected?

**What they are testing:** whether you notice which part of the proof breaks.

**How to reason:** take two separate triangles. Which of the four solutions remain?

**What I say:** "Then the combination of two solutions may not be allowed any more. For two separate triangles, keeping both is not one connected piece. So 3 solutions remain if the empty one counts, and 3 is not a power of 2. The doubling argument fails, because turning a circle round can cut a solution into pieces. I don't know an efficient method for that version."

**Nuance:** that's why my first question was whether the kept edges must be connected. The word "Eulerian" suggests it, and the statement doesn't ask for it.

## 10. Follow-up questions the interviewer might ask

**"List all solutions."**
Use Approach 2: go through all choices of the f free edges, and complete each one along the tree. No choice fails. O(2^f · (n + m)) time, and the output itself can have up to 2^f · m edges. O(n + m) space besides the output.

**"Give me one random solution, each with the same chance."**
Keep each free edge with the chance one half, and then complete the tree edges from the leaves to the root. Each solution belongs to exactly one choice of free edges, so all have the same chance. O(n + m) time and space.

**"Some given nodes must have an odd degree, all others an even one."**
In each part, the number of given nodes must be even, because the sum of the degrees is even. If that fails in one part, the answer is 0. Otherwise it is again 2^(m − n + c): start the tree step with these nodes marked as odd. O(n + m · α(n)) time and O(n) space.

**"The edges arrive one after another, and I want the answer after each one."**
That is already what the program does. Print `answer` after each edge. O(α(n)) per edge on average over all edges, O(n) space. See [[cses-road-construction|Road Construction]] for the same idea with the sizes of the parts.

**"Edges can be deleted too."**
Union–find can't split a group. If all changes are known in advance, you can work backwards or use an offline method over time intervals. For the answer it's enough to know the current m and c, since it is 2^(m − n + c). With an offline method that can undo joins, q changes take O(q · log q · log n) time and O(n + q · log q) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Demanding a connected solution.** The statement defines "Eulerian" only by even degrees.
- **Forgetting the empty choice.** The count for Example 2 is then 3 instead of 4, and for `5 0` it is 0 instead of 1 (verified).
- **Counting circles.** Example 2 has three circles: two triangles and the square. The number of doublings is two. The third circle is a combination of the other two.
- **Using m − n + 1.** This is right only for a connected graph. In Example 1 it gives 2^0 = 1 instead of 2, because node 4 is a part of its own.

### Implementation mistakes

> [!MISTAKE] Comparing the nodes instead of their leaders
> `a == b` for the two ends of an edge is never true, because no edge connects a node with itself. Without `find`, the program prints `1` for each of the examples (verified).

- **Forgetting the modulus.** For ten nodes with all 45 edges, an `int` is doubled 36 times and ends as `0` (verified). Small tests don't show it.
- **Starting with `answer = 0`.** Doubling 0 gives 0, so the output is always `0` (verified).
- **Joining nodes instead of leaders.** `leader[b] = a` is only right if a and b are leaders. Otherwise a group is torn apart.
- **A recursive `find` without joining by size.** On a long line it can be very deep.

## 12. Pattern recognition

**The pattern:** count free decisions. A spanning tree separates the edges into free ones and forced ones, and each free one doubles the answer.

**Signals in the problem statement:**

- "Count the subgraphs" with a condition about even or odd.
- One decision changes exactly two nodes.
- The answer for small cases is always a power of 2.
- m is up to 2 · 10^5 and the answer is taken modulo a prime: there must be a formula.

**Related problems in this list:**

- [[cses-even-outdegree-edges|Even Outdegree Edges]]: the same tree and the same parities, with directions instead of keeping and removing.
- [[cses-mail-delivery|Mail Delivery]]: what even degrees mean for a round trip.
- [[cses-road-construction|Road Construction]]: union–find while edges are added.
- [[cses-building-roads|Building Roads]]: the number of connected parts.
- [[nc-redundant-connection|Redundant Connection]]: finds the first edge that closes a circle.

**Takeaway:** if a condition is about parities, look for the decisions that are really free. The others follow, and the count is a power of 2.

## 13. 60-second revision card

**Key insight:** edges outside a spanning forest can be chosen freely, and then the tree edges are forced. The answer is 2^(m − n + c).

**Invariant:** after each edge, `answer` counts the solutions for the edges read so far. It doubles exactly if the two ends were connected already.

**Complexity:** O(n + m · α(n)) time, O(n) space.

**Code skeleton:**

```java title="Eulerian Subgraphs with union–find"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), answer = 1;
        int[] leader = new int[n + 1], size = new int[n + 1];
        for (int v = 1; v <= n; v++) size[leader[v] = v] = 1;
        for (int i = 0; i < m; i++) {
            int a = find(leader, read(in)), b = find(leader, read(in));
            if (a == b) {
                answer = answer * 2 % 1_000_000_007;
            } else {
                int large = size[a] < size[b] ? b : a, small = a + b - large;
                leader[small] = large;
                size[large] += size[small];
            }
        }
        System.out.println(answer);
    }

    static int find(int[] leader, int v) {
        while (leader[v] != v) v = leader[v] = leader[leader[v]];
        return v;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Start with 1, for the empty choice.
- Compare leaders, not nodes.
- Reduce after each doubling.
- Count each part: c, not 1.

**What to say in one breath:** "I take a spanning tree in each part. The edges outside can be kept or removed as I like, and then each tree edge is forced from the leaves to the root. The root works out, because the sum of the degrees is always even. So the answer is 2 to the number of edges that close a circle, and I count them with union–find while reading."
