---
problemId: cses-path-queries
title: Path Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1138
difficulty: medium
patterns: [trees, euler-tour, fenwick-tree, range-update-point-query]
relatedLessons: [a12-fenwick, a2-difference-arrays, a6-path-problems, a6-dfs, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given a tree with n nodes that hangs from node 1, the **root**. Each node has a value. You must handle q queries, one after the other:

- `1 s x`: the value of node s becomes x.
- `2 s`: print the sum of the values on the path from the root to s, as they are now. Both ends count.

**Example 1** (the CSES example)

- Input: `5 3`, the values `4 2 5 2 1`, the edges `1 2`, `1 3`, `3 4`, `3 5`, then the queries `2 4`, `1 3 2`, `2 4`
- Output: `11` and `8`
- Why: the path to node 4 is 1, 3, 4 with the sum 4 + 5 + 2 = 11. Then node 3 changes from 5 to 2, and the sum is 8.

**Example 2** (an extra example)

- Input: `6 6`, the values `3 1 4 2 5 6`, the edges `1 4`, `4 2`, `4 6`, `6 3`, `1 5`, then the queries `2 3`, `1 4 7`, `2 3`, `2 5`, `1 3 1`, `2 3`
- Output: `15`, `20`, `8`, `17`
- Why: the path to node 3 is 1, 4, 6, 3 with 3 + 2 + 6 + 4 = 15. Node 4 changes from 2 to 7, so it is 20. The path to node 5 is 1, 5 with 3 + 5 = 8, and node 4 is not on it. Then node 3 changes from 4 to 1, and its path has 17.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- The edges form a tree, and 1 ≤ a, b, s ≤ n.
- 1 ≤ v_i, x ≤ 10^9 for the old and new values.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question looks upwards in the tree. The good solution comes from looking at the change instead.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Do the six queries of Example 2 by hand.
3. Write down the answers for all six nodes before and after the change `1 4 7`. Which answers changed, and by how much?
4. Say a first solution, and find the tree that makes it slow.
5. Write a program. Test it with a line of nodes, and with two changes of the same node.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Don't ask which nodes are on the path to s. Ask the reverse: if the value of one node grows by 5, for which nodes does the answer grow by 5?

> [!HINT] Hint 2: the kind of tool you need
> Those nodes are one whole subtree. Number the nodes in depth-first order, so that each subtree is a range. Then a change adds the same amount to a range, and a question reads one place. A Fenwick tree can do that if it stores differences.

> [!HINT] Hint 3: almost the whole plan
> For each node, compute the first and the last number of its subtree. A change by d writes +d at the first number and −d directly behind the last one. The answer for s is the sum of all marks from place 1 to the place of s. Keep the marks in a Fenwick tree. Enter the starting values in the same way, as changes from 0.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 15, 20, 8, 17
- [ ] A change of the root changes every answer
- [ ] A change of one child does not change the answer of its siblings
- [ ] Three nodes in a line with 10^9 each give 3000000000 for the last one
- [ ] I can say where the −d goes, and what goes wrong without it

## 3. Interview script: understand the problem (≈4 min)

**Me:** The path always starts at the root? Not between two arbitrary nodes?

**Interviewer:** Always from the root to s.

**Me:** That is a strong restriction, and I want to use it. Do both ends count? In the example, 4 + 5 + 2 contains the root and node 4, so yes.

**Interviewer:** Yes.

**Me:** And a change replaces the value. Let me see what one change does. I write the answer of each node next to it, before and after `1 4 7` in Example 2.

```mermaid title="Example 2: answers before and after node 4 changes from 2 to 7"
flowchart TD
    N1["1: 3, stays 3"] --- N4["4: 5 becomes 10"]
    N1 --- N5["5: 8, stays 8"]
    N4 --- N2["2: 6 becomes 11"]
    N4 --- N6["6: 11 becomes 16"]
    N6 --- N3["3: 15 becomes 20"]
```

**Me:** Four answers grow by 5: those of 4, 2, 6 and 3. That is node 4 and everything below it. The answers of 1 and 5 stay, because their paths don't come through 4.

**Interviewer:** Is that always so?

**Me:** Yes. Node 4 is on the path to v exactly if v is 4 itself or below 4. So one change touches the answers of one subtree, all by the same amount. I'd like to use that later.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | A path can have n nodes, so walking along it for each question can take 4 · 10^10 steps. |
| 1 ≤ v_i, x ≤ 10^9 | A path sum can be 2 · 10^14, so `long`. |
| Every path starts at the root | A change concerns exactly one subtree. |
| Time limit 1 s | Fast input for up to 1.2 million numbers, and one output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The path starts at the root, and both ends count | The answer for the root is its own value. |
| A change replaces the value | I work with the difference between new and old. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The shape of the tree never changes | No query changes an edge. So one preparation is enough. |
| A node with a small number can be below a node with a large one | In Example 2, node 2 is below node 4. |
| There may be no question at all | Then the output is empty. |

### Edge cases I will keep in mind

- One node: value 7, ask, change to 1, ask. The answers are 7 and 1.
- Only changes and no question: empty output.
- A change to the same value: values 5 6, `1 2 6`, then `2 2` gives 11 and `2 1` gives 5.
- A parent with a larger number than its child: the edges `1 3` and `3 2`, values 1 2 4. Node 2 has 1 + 4 + 2 = 7.
- A change of a sibling: the edges `1 2` and `1 3`, values 1 2 4. After `1 2 8`, node 3 still has 5. After a change of the root to 5, it has 9.
- Large sums: a line of three nodes with 10^9 gives 3000000000.
- The largest line: n = q = 200,000.

## 4. Think out loud: from first idea to best solution

> "For a question I can climb from s to the root and add up. In a line that's n steps. If I keep the answers of all nodes ready, a question is one read, but a change must correct a whole subtree. With depth-first numbers, this subtree is a range of an array. All places of the range get the same amount. And 'add the same amount to a range' can be written with two marks. Then a question has to add up the marks in front of it, and a Fenwick tree does that fast."

All programs store the tree in the arrays `head`, `next` and `to`, which [[cses-tree-diameter|Tree Diameter]] explains with all values.

### Approach 1: Climb to the root for every question (too slow)

#### What I say out loud

> "I store the parent of each node and the current values. A change writes one number. A question walks from s up to the root and adds up the values."

#### Intuition

Downwards, a node can have many children, so finding the way from the root to s would need a search. Upwards there is only one way. So I walk the path from its lower end.

```text
question "2 3" in Example 2:

   3 (value 4)  ->  6 (6)  ->  4 (2)  ->  1 (3)  ->  0, stop
   sum:       4         10         12         15
```

#### Algorithm

1. BFS from node 1 to get `parent`. The parent of the root is 0.
2. `1 s x`: `value[s] = x`.
3. `2 s`: start with v = s. While v is not 0, add `value[v]` and go to `parent[v]`.

#### Why it is correct

The path from the root to s consists of s, its parent, the parent of that, and so on up to the root. The loop visits exactly these nodes, each one once. The values are always current.

#### Dry run

Example 2.

| Query | Nodes with their values | Output |
|---|---|---|
| `2 3` | 3 (4), 6 (6), 4 (2), 1 (3) | 15 |
| `1 4 7` | | |
| `2 3` | 3 (4), 6 (6), 4 (7), 1 (3) | 20 |
| `2 5` | 5 (5), 1 (3) | 8 |
| `1 3 1` | | |
| `2 3` | 3 (1), 6 (6), 4 (7), 1 (3) | 17 |

#### Java code

```java title="Approach 1: climb to the root (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        readTree(n);
        parent = new int[n + 1];
        parentsFirst(n);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                value[s] = x;
            } else {
                out.append(climbToRoot(s, value)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Adds up the values from s up to the root. The parent of the root is 0. */
    static long climbToRoot(int s, int[] value) {
        long sum = 0;
        for (int v = s; v != 0; v = parent[v]) sum += value[v];
        return sum;
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent. */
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

**O(1) for a change and O(depth of s) for a question**, so O(n + q · h) in total. Here n is the number of nodes, q the number of queries, and h the depth of the tree. In a line, h is n − 1. Then 200,000 questions about the last node take 4 · 10^10 steps, some minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)**: links, parents and values. There is no recursion.

#### The bridge to the next approach

> "In Example 2, I climb from node 3 three times, and node 6 gives the same 6 every time. I'd like to have the finished answer at each node. What does a change cost then? I saw it in the drawing: the answers of node 4 and everything below it grow by the same amount. That's a subtree. And I know a numbering in which a subtree is a range of an array."

### Approach 2: Keep all answers ready (too slow)

#### What I say out loud

> "I number the nodes in depth-first order. The subtree of s is then the range from enter[s] to leave[s]. In an array `total`, I keep the finished answer of each node at its place. A question reads one place. A change adds the difference to all places of the range."

#### Intuition

A depth-first walk finishes a subtree before it goes on. So the nodes of a subtree get consecutive numbers: the first one is `enter[s]`, the last one is `leave[s]`. [[cses-subtree-queries|Subtree Queries]] explains this and shows how to get the numbers without recursion. In short: compute the subtree sizes from the leaves up. Then go from the root down, and give each child the next free block of places inside its parent's block.

```text
place             1     2     3     4     5     6
node              1     5     4     6     3     2
total before      3     8     5    11    15     6
change "1 4 7"              [--------+5---------]     subtree of 4: 3..6
total after       3     8    10    16    20    11
```

Notice the difference to Subtree Queries. There, a change touches one place, and a question reads a range. Here it is the other way round.

#### Algorithm

1. Number the nodes: `enter` and `leave`.
2. In BFS order: the answer of a node is the answer of its parent plus its own value.
3. `1 s x`: add `x - value[s]` to `total` at the places `enter[s]` to `leave[s]`. Then store x.
4. `2 s`: print `total[enter[s]]`.

#### Why it is correct

**Invariant:** after each query, `total[enter[v]]` is the sum of the current values from the root to v.

- At the start, the path to a node is the path to its parent plus the node. The parent stands earlier in the BFS order, so its answer is ready. For the root, `total[enter[0]]` is `total[0]` = 0.
- A change of s matters for v exactly if s is on the path to v, which means that v is in the subtree of s. These are the places of the range. Their sums change by the difference, all others stay.

#### Dry run

Example 2. The numbers from `number`: node 5 has 2..2, node 4 has 3..6, node 6 has 4..5, node 2 has 6..6, node 3 has 5..5, and the root has 1..6.

| Query | What happens | `total[1..6]` after | Output |
|---|---|---|---|
| start | | `3 8 5 11 15 6` | |
| `2 3` | read place 5 | | 15 |
| `1 4 7` | +5 at the places 3 to 6 | `3 8 10 16 20 11` | |
| `2 3` | read place 5 | | 20 |
| `2 5` | read place 2 | | 8 |
| `1 3 1` | −3 at place 5 | `3 8 10 16 17 11` | |
| `2 3` | read place 5 | | 17 |

#### Java code

```java title="Approach 2: keep all answers ready (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, enter, leave;                      // subtree of v = places enter[v]..leave[v]

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        readTree(n);
        parent = new int[n + 1];
        int[] order = number(n);

        long[] total = new long[n + 1];                     // total[enter[v]] = answer for v
        for (int node : order) {                            // parents before children
            total[enter[node]] = total[enter[parent[node]]] + value[node];
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                addToSubtree(s, x - value[s], total);
                value[s] = x;
            } else {
                out.append(total[enter[s]]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Every node of the subtree of s has s on its way to the root. */
    static void addToSubtree(int s, int change, long[] total) {
        for (int place = enter[s]; place <= leave[s]; place++) total[place] += change;
    }

    /** Gives each node a place, so that a subtree fills enter..leave without gaps. Returns the BFS order. */
    static int[] number(int n) {
        int[] order = parentsFirst(n);
        int[] size = new int[n + 1], free = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i];
            size[child]++;                                  // the child itself
            size[parent[child]] += size[child];
        }
        enter = new int[n + 1];
        leave = new int[n + 1];
        enter[1] = 1;
        leave[1] = n;
        free[1] = 2;                                        // free[v] = next free place below v
        for (int i = 1; i < n; i++) {                       // parents before children
            int child = order[i], above = parent[child];
            enter[child] = free[above];
            leave[child] = enter[child] + size[child] - 1;
            free[above] += size[child];                     // the next sibling starts behind this block
            free[child] = enter[child] + 1;
        }
        return order;
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent. */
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

**O(1) for a question and O(size of the subtree) for a change**, so O(n + q · n) in the worst case. If every query changes the root, each one touches all 200,000 places. That is 4 · 10^10 additions again. A tree with small depth does not help this time: the root of a star also has all nodes below it.

#### Space complexity

**O(n)**: the links, some `int` arrays for the numbering, and one `long` array.

#### The bridge to the next approach

> "Adding +5 to the places 3, 4, 5 and 6 is four times the same thing. The information is only: 'from place 3 on, 5 more; from place 7 on, no longer'. These are two marks. If I store marks instead of finished answers, a change costs two steps. But now a question has to add up all marks up to its place, which may be n of them. So the question has become a prefix sum over an array in which single places change. That is exactly what a Fenwick tree is for."

### Approach 3: Two marks per change, in a Fenwick tree (recommended)

#### What I say out loud

> "A change by d writes +d at enter[s] and −d at leave[s] + 1. The answer for a node is the sum of all marks from place 1 to its own place. A Fenwick tree adds a mark in log n steps, and it adds up a prefix in log n steps. The starting values go in with the same method, as changes from 0."

#### Intuition

An array that stores only the changes from one place to the next is a **[[a2-difference-arrays|difference array]]**. The running total up to a place gives back the value there.

```text
place             1     2     3     4     5     6    (7)
total             3     8     5    11    15     6
mark              3    +5    -3    +6    +4    -9     change to the left

change "1 4 7":              +5                      -5    two marks
new marks         3    +5    +2    +6    +4    -9    -5
running total     3     8    10    16    20    11          as in Approach 2
```

Notice place 7. It is behind the array, because the subtree of 4 ends at the last place. A mark there is never read, so the program may leave it out. In the code, the loop of `add` does not run for such a place.

**A second way to see it.** Read the places from left to right like a walk through the tree. A node s adds its value when the walk enters its subtree, and takes it away when the walk has left it. At the moment when the walk enters v, which nodes have been added and not taken away? Exactly those whose subtree contains v. These are v and all nodes above it: the path to the root.

**The Fenwick tree** stores the marks. Cell i holds the sum of a block of places that ends at i and has the length `i & -i`, the largest power of two that divides i. `prefix` goes to the left from block to block, `add` goes to the right to all larger blocks. [[cses-subtree-queries|Subtree Queries]] shows both loops with a picture, and the lesson [[a12-fenwick|Fenwick trees]] has the details.

#### Algorithm

1. Number the nodes: `enter` and `leave`.
2. `addToSubtree(s, d)`: `add(enter[s], d)` and `add(leave[s] + 1, -d)`.
3. Call `addToSubtree(v, value[v])` for each node v.
4. `1 s x`: `addToSubtree(s, x - value[s])`, then store x.
5. `2 s`: print `prefix(enter[s])`.

#### Why it is correct

Take one call `addToSubtree(s, d)`, and look at a node v with the place p = `enter[v]`.

| Where is p? | Marks that `prefix(p)` contains | Effect on the answer of v |
|---|---|---|
| before `enter[s]` | none | 0 |
| in `enter[s]..leave[s]` | +d | d |
| behind `leave[s]` | +d and −d | 0 |

The middle row means that v is in the subtree of s, so s is on the path from the root to v. So each call adds d to exactly the right answers.

**Invariant:** the sum of all calls for a node s so far is its current value: first the starting value, then each difference. So `prefix(enter[v])` is the sum of the current values of all nodes on the path to v.

**The 30-second version to say to the interviewer:**

> "If one value grows by d, the answers of its whole subtree grow by d, and no others. In depth-first numbering a subtree is a range. I add d to a range with two marks: plus d at the start, minus d behind the end. The answer for a node is the sum of the marks up to its place. A Fenwick tree makes both the marks and the prefix sum cost log n."

#### Dry run

Example 2. After the start, `tree[1..6]` is `3 8 -3 11 4 -5`.

| Query | Marks or cells | Changed cells | Output |
|---|---|---|---|
| `2 3` | place 5: cell 5 + cell 4 = 4 + 11 | | 15 |
| `1 4 7` | +5 at place 3, −5 at place 7 (outside) | cell 3 becomes 2, cell 4 becomes 16 | |
| `2 3` | cell 5 + cell 4 = 4 + 16 | | 20 |
| `2 5` | place 2: cell 2 = 8 | | 8 |
| `1 3 1` | −3 at place 5, +3 at place 6 | cell 5 becomes 1; cell 6 first becomes −8, then −5 | |
| `2 3` | cell 5 + cell 4 = 1 + 16 | | 17 |

In the row for `1 3 1`, cell 6 covers the places 5 and 6. So it gets −3 and +3, and ends with its old value.

#### Java code

```java title="Approach 3: two marks per change, Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, enter, leave;                      // subtree of v = places enter[v]..leave[v]
    static long[] tree;                                     // Fenwick tree over marks at the places 1..n

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        readTree(n);
        parent = new int[n + 1];
        number(n);

        tree = new long[n + 1];
        for (int v = 1; v <= n; v++) addToSubtree(v, value[v]);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                addToSubtree(s, x - value[s]);
                value[s] = x;
            } else {
                out.append(prefix(enter[s])).append('\n');
            }
        }
        System.out.print(out);
    }

    /** All answers in the subtree of s change by the same amount: one mark at each end. */
    static void addToSubtree(int s, long change) {
        add(enter[s], change);                              // from here on
        add(leave[s] + 1, -change);                         // and no longer from here on
    }

    /** Adds change at one place: every cell whose block contains the place gets it. Place n + 1 is outside: nothing happens. */
    static void add(int place, long change) {
        for (int i = place; i < tree.length; i += i & -i) tree[i] += change;
    }

    /** The sum of the places 1..place. */
    static long prefix(int place) {
        long sum = 0;
        for (int i = place; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    /** Gives each node a place, so that every subtree fills the places enter..leave without gaps. */
    static void number(int n) {
        int[] order = parentsFirst(n);
        int[] size = new int[n + 1], free = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i];
            size[child]++;                                  // the child itself
            size[parent[child]] += size[child];
        }
        enter = new int[n + 1];
        leave = new int[n + 1];
        enter[1] = 1;
        leave[1] = n;
        free[1] = 2;                                        // free[v] = next free place below v
        for (int i = 1; i < n; i++) {                       // parents before children
            int child = order[i], above = parent[child];
            enter[child] = free[above];
            leave[child] = enter[child] + size[child] - 1;
            free[above] += size[child];                     // the next sibling starts behind this block
            free[child] = enter[child] + 1;
        }
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent. */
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

**O((n + q) log n)**.

- The numbering is one BFS and two loops: O(n).
- Each call of `add` or `prefix` has at most 18 steps, because n < 2^18.
- The start makes 2n calls of `add`. A change makes two, a question one call of `prefix`.

In the worst case these are about 400,000 · 18 + 400,000 · 18, so about 14 million steps. By the rough guide this is far below one second, for every shape of the tree and every mix of queries.

#### Space complexity

**O(n)**: the links, some `int` arrays, and one `long` array with n + 1 places. There is no recursion.

#### The bridge to the alternative

> "Both kinds of queries now cost log n. That's the best balance if I know nothing about the mix. What if there are very many questions and few changes? Then I'd like a question to be a plain read again, as in Approach 2, but without paying n steps for a change. If I write a change for a whole block of places at once, I get something in between."

### Alternative: Blocks, if questions are much more frequent

#### What I say out loud

> "I cut the places into blocks of about √n. Each place has its own number, and each block has an extra number that counts for all its places. A change writes to whole blocks where it can, and to single places at the borders. A question adds two numbers."

#### Intuition

```text
place            1  |  2     3  |  4     5  |  6
own              3  |  8     5  | 11    15  |  6
extra            0  |     0     |     0     |  0

change "1 4 7", places 3..6:
own              3  |  8    10  | 11    15  | 11      single places 3, 6
extra            0  |     0     |    +5     |  0      one whole block
```

Notice that the places 4 and 5 are not touched. Their +5 stands in the block, and the question adds it: 15 + 5 = 20 for node 3.

#### Algorithm

1. Number the nodes, and compute the starting answers into `own`, as in Approach 2.
2. `1 s x`: go from `enter[s]` to `leave[s]`. Where a whole block fits, add the difference to its `extra` and jump over it. Otherwise add it to `own` of one place.
3. `2 s`: print `own[p] + extra[block of p]` with p = `enter[s]`.

#### Why it is correct

**Invariant:** `own[p] + extra[block of p]` is the entry `total[p]` of Approach 2. A change covers each place of the range once, either by its own number or by its block. A whole block is only used if all its places are in the range. So no place outside gets anything.

#### Dry run

Example 2. A block has 2 places. Because the places start at 1, block 0 has only place 1, and block 3 has only place 6.

| Query | What happens | `own[1..6]` after | `extra[0..3]` after | Output |
|---|---|---|---|---|
| start | | `3 8 5 11 15 6` | `0 0 0 0` | |
| `2 3` | place 5, block 2: 15 + 0 | | | 15 |
| `1 4 7` | +5 at place 3, block 2, place 6 | `3 8 10 11 15 11` | `0 0 5 0` | |
| `2 3` | 15 + 5 | | | 20 |
| `2 5` | place 2, block 1: 8 + 0 | | | 8 |
| `1 3 1` | −3 at place 5 | `3 8 10 11 12 11` | `0 0 5 0` | |
| `2 3` | 12 + 5 | | | 17 |

#### Java code

```java title="Alternative: blocks, a question reads two numbers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, enter, leave;                      // subtree of v = places enter[v]..leave[v]
    static int block;                                       // places per block
    static long[] own, extra;                               // answer = own[place] + extra[its block]

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        readTree(n);
        parent = new int[n + 1];
        int[] order = number(n);

        block = Math.max(1, (int) Math.sqrt(n));
        own = new long[n + 1];
        extra = new long[n / block + 1];
        for (int node : order) {                            // parents before children
            own[enter[node]] = own[enter[parent[node]]] + value[node];
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                addToRange(enter[s], leave[s], x - value[s]);
                value[s] = x;
            } else {
                out.append(own[enter[s]] + extra[enter[s] / block]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Adds change to the places from..to: whole blocks in one step, the rest one by one. */
    static void addToRange(int from, int to, int change) {
        int place = from;
        while (place <= to) {
            if (place % block == 0 && place + block - 1 <= to) {
                extra[place / block] += change;
                place += block;
            } else {
                own[place++] += change;
            }
        }
    }

    /** Gives each node a place, so that a subtree fills enter..leave without gaps. Returns the BFS order. */
    static int[] number(int n) {
        int[] order = parentsFirst(n);
        int[] size = new int[n + 1], free = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i];
            size[child]++;                                  // the child itself
            size[parent[child]] += size[child];
        }
        enter = new int[n + 1];
        leave = new int[n + 1];
        enter[1] = 1;
        leave[1] = n;
        free[1] = 2;                                        // free[v] = next free place below v
        for (int i = 1; i < n; i++) {                       // parents before children
            int child = order[i], above = parent[child];
            enter[child] = free[above];
            leave[child] = enter[child] + size[child] - 1;
            free[above] += size[child];                     // the next sibling starts behind this block
            free[child] = enter[child] + 1;
        }
        return order;
    }

    /** The nodes in BFS order from node 1, parents before children. Fills parent. */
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

**O(1) for a question and O(√n) for a change**, so O(n + q · √n) in the worst case. For n = 200,000, a block has 447 places, and one change writes at most about 1,340 numbers. With 200,000 changes these are up to 2.7 · 10^8 steps, too many to be sure about one second. With 1,000 changes and any number of questions it is very fast.

#### Space complexity

**O(n)** for `own` and the numbering, and O(√n) for `extra`.

## 5. Comparison table

n = number of nodes, q = number of queries, h = depth of the tree (up to n − 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Climb to the root | O(1) per change, O(depth) per question | O(n + q · h) in total, h up to n − 1 | O(n) |
| 2. Keep all answers ready | O(size) per change, O(1) per question | O(n + q · n) in total | O(n) |
| 3. Two marks, Fenwick tree | O(log n) per query | O((n + q) log n) in total | O(n) |
| Alternative: blocks | O(√n) per change, O(1) per question | O(n + q · √n) in total | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Climb to the root | Shortest code; fast for flat trees | A line makes every question slow | If the depth is known to be small |
| 2. Keep all answers ready | A question is one read | A change near the root touches everything | If there are almost no changes |
| 3. Two marks, Fenwick tree | Fast for every tree and every mix | Two ideas must be explained: range and marks | The answer in an interview |
| Alternative: blocks | A question reads two numbers; no special structure | Changes cost about 1,000 steps | Many questions, few changes |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the sentence "a change of s changes the answers of the subtree of s". With it, the rest follows step by step.

**Is it optimal?** It is far below the limit, with about 14 million steps. For sums under changes in general, no structure with a better order than log n for both operations is possible in the usual model of a computer. You can only shift the cost from one side to the other, as the blocks do.

**When another one is better in practice:** in a flat tree, for example a menu with a depth of 5, Approach 1 is the best program. It has no preparation apart from the parents.

**A small saving:** the starting answers can be kept in an own array, computed in O(n) as in Approach 2. Then the Fenwick tree starts empty and holds only the changes. That avoids 2n calls of `add`, but needs one more array.

**Where to stop:** after Approach 3. The next step would be paths between any two nodes. That is a follow-up question, not an improvement.

## 7. Interview script: code it and test it

### What I say while coding

> "`number` gives each node its place. The subtree sizes go from the leaves up, the places from the root down. No recursion, because the tree can be a line."

> "`addToSubtree` is the core: plus at `enter`, minus at `leave + 1`."

> "`leave + 1` can be n + 1. The loop in `add` runs only while i is smaller than the length of the array, which is n + 1. So nothing happens, and I need no extra case."

> "For the starting values I use the same method. A node that goes from 0 to its value is a change like any other."

> "After a change I store the new value. The next difference needs it."

> "`change` is a `long` in `addToSubtree`, and the tree is `long` too."

### Testing out loud

**A normal case, Example 2:** the path sums are 15, then 20 after +5 at node 4. Node 5 stays at 8. After −3 at node 3 it is 17. It prints 15, 20, 8, 17. Correct.

**Example 1:** node 3 has the places 2..4, node 4 has place 4. prefix(4) = 11. The change adds −3 at place 2 and +3 at place 5. prefix(4) = 8. Correct.

**One node with the value 7:** +7 at place 1, and −7 at place 2, which is outside. The answer is 7. The change to 1 adds −6, and the answer is 1. Correct.

**Only a change, on a line of 3 nodes:** two calls of `add`, and nothing is printed. Correct.

**A change to the same value:** the difference is 0. With the values 5 6, node 2 has 11 and node 1 has 5. Correct.

**The edges `1 3` and `3 2`, values 1 2 4:** node 3 has 2..3 and node 2 has 3..3. prefix(3) = 7. After `1 3 9` it is 12. Correct.

**A change of a sibling:** with the edges `1 2` and `1 3`, node 3 gets place 2 and node 2 gets place 3. After `1 2 8`, prefix(2) is still 5. After `1 1 5` it is 9. Correct.

**A line of three nodes with 10^9 each:** the answer for the last node is `3000000000`. After changing the root to 1 it is `2000000001`. Correct.

**The largest line, 200,000 nodes with 10^9:** the last node has `200000000000000`. After the root changes to 1, it has `199999000000001`. Correct. My tests also run 200,000 mixed queries on it.

**Official tests:** all four programs pass the 5 CSES tests stored with this site. They have 10 nodes, so they say nothing about the speed. My own tests cover that.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | From the root, both ends, set and not add |
| By hand | 5 min | Answers of all nodes before and after one change |
| First idea | 3 min | Climb, and why a line is bad |
| Turn the question round | 8 min | A change concerns a subtree; subtree as a range |
| Two marks | 6 min | Range change, prefix sum, Fenwick tree |
| Code | 10 min | Numbering, marks, queries |
| Test | 5 min | Example 1, a sibling, one node |
| Questions | 5 min | Paths between two nodes |

**Where the time should go:** into the drawing with the answers before and after a change. It shows the subtree without any theory.

**If you get stuck:**

1. If the path does not want to become a range, stop trying. A path to the root is a range only in special trees. Look at what a change does.
2. If you have the range but forgot how to add to it, think of an array and write the row of answers before and after. Only two differences between neighbours change.
3. If you can't remember the Fenwick tree, write the blocks. They use the same numbering.

## 9. Interviewer challenges

### About the idea

#### In Subtree Queries, the values stand at their places and the question is a range sum. Why not here?

**What they are testing:** whether you understand what the numbering can do and what it can't.

**How to reason:** look at the places of the nodes on one path. Are they next to each other?

**What I say:** "The path to node 3 has the places 1, 3, 4 and 5. Place 2 belongs to node 5, which is not on the path. If I take the prefix sum of the values up to place 5, I also count node 5 and get 20 instead of 15. So a path is not a range. But the set of nodes affected by a change is one. So I turn the roles round: a change is a range, a question is one place."

**Nuance:** the −d behind the subtree repairs exactly this. It takes away the branches that the walk has already left.

#### Can you answer the path between any two nodes a and b with this?

**What they are testing:** whether you can build a new answer from the ones you have.

**How to reason:** both paths to the root have a part in common. Where does it end?

**What I say:** "Yes. Let R(v) be the answer from the root to v, and let c be the lowest common ancestor of a and b. R(a) + R(b) counts everything from the root to c twice. The path from a to b needs only c itself, once. So the sum is R(a) + R(b) − 2 · R(c) + value[c]. That's three prefix sums and one LCA, so O(log n)."

**Nuance:** this works because a sum can be subtracted. For the largest value on the path it does not work, and [[cses-path-queries-ii|Path Queries II]] needs another method. How to find the LCA is on the page [[cses-company-queries-ii|Company Queries II]].

### About the code

#### What happens if you forget the mark behind the subtree?

**What they are testing:** whether you can predict the effect of a bug.

**How to reason:** which places come after `leave[s]`, and what do they read?

**What I say:** "All nodes with a later place would also get d, even if s is not above them. Example 2 would print 20, 25, 8, 22. The first answer contains the 5 of node 5, whose place is before that of node 3."

**Nuance:** in a line, this mistake is invisible, because every subtree ends at the last place. That's one more reason to test with a tree that branches.

#### Why is `leave[s] + 1` not a problem at the end of the array?

**What they are testing:** care with borders.

**How to reason:** what are the largest index and the length of the array?

**What I say:** "The array has n + 1 places, 0 to n. If the subtree ends at n, the second mark has the index n + 1. The condition of the loop is checked before the first access, so nothing is written. And the mark is not needed, because no question reads beyond place n."

**Nuance:** in a version with a plain difference array, the same line would throw an exception. There the array needs n + 2 places.

## 10. Follow-up questions the interviewer might ask

**"The path is between any two nodes, and I want the sum."**
R(a) + R(b) − 2 · R(c) + value[c], with c as the LCA. O(log n) for each query, after a preparation of O(n log n) time for the LCA with binary lifting.

**"I want the largest value on the path, not the sum."**
A change can no longer be written as a difference, since a maximum has no subtraction. Cut the tree into heavy chains and use a segment tree over them. That is [[cses-path-queries-ii|Path Queries II]]. O(log² n) for each query in the usual version, and O(n) memory.

**"The edges have values, not the nodes."**
Give each edge to its lower node, and give the root the value 0. Then the path from the root to s contains exactly the edges of its nodes. Same time and space.

**"A query adds d to all nodes of a subtree, and the question is still the path sum."**
A node v below s then gets d for each node from s down to v. That is d · (depth[v] − depth[s] + 1). So keep two Fenwick trees: one for the sum of d, one for the sum of d · (1 − depth[s]). The answer is the starting sum plus depth[v] times the first plus the second. O(log n) for each query and O(n) memory.

**"All queries are changes first, then all questions."**
Then no Fenwick tree is needed. Make all changes in the array `value`, compute all answers once from the root down, and read them. O(n + q) time and O(n) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating the path as a range of places.** The prefix sum over the values also counts branches that are already finished. Example 1 prints `12 9` instead of `11 8` (verified).
- **Copying the formula of the subtree problem.** `prefix(leave) - prefix(enter - 1)` over the marks prints `1 1` for Example 1 (verified).
- **Trusting a small depth.** The climb passes the official tests stored here, which have 10 nodes. A line of 200,000 nodes is allowed.
- **Only looking at the question.** Many attempts end because the path is hard to describe. The change is easy to describe.

### Implementation mistakes

> [!MISTAKE] The second mark at `leave[s]` instead of behind it
> Then the last node of each subtree loses the value. Example 1 prints `4 4` instead of `11 8` (verified). Every leaf loses its own value, because its range has only one place.

- **Adding x instead of the difference.** Example 1 prints `11 13` (verified).
- **Not storing the new value.** Both examples stay right. With the values 5 6 on two nodes and the changes `1 1 7` and `1 1 9`, the answers for the nodes 1 and 2 are 11 and 17 instead of 9 and 15 (verified).
- **`prefix(s)` instead of `prefix(enter[s])`.** Example 1 stays right by luck, because node 4 has place 4. Example 2 prints `5 10 20 10` (verified).
- **Sums in `int`.** Three nodes with 10^9 in a line give −1294967296 (verified).
- **Recursion for the numbering.** A line of 200,000 nodes overflows the call stack with default settings.

## 12. Pattern recognition

**The pattern:** turn the question round. Instead of "what is on the path to s?", ask "which answers does a change of s touch?". The result is a subtree, a subtree is a range, and adding to a range takes two marks.

**Signals in the problem statement:**

- Paths that always start at the root.
- Values change between the questions.
- An operation that can be undone, such as a sum or xor.

**Related problems in this list:**

- [[cses-subtree-queries|Subtree Queries]]: the same numbering, with the roles of change and question swapped.
- [[cses-range-update-queries|Range Update Queries]]: the array part alone, add to a range and read one place.
- [[cses-counting-paths|Counting Paths]]: marks that are added up over subtrees, once at the end.
- [[cses-path-queries-ii|Path Queries II]]: any path, and the maximum.
- [[cses-distance-queries|Distance Queries]]: joining two paths to the root at the LCA.

**Takeaway:** if a question is hard to describe as a range, describe the effect of a change.

## 13. 60-second revision card

**Key insight:** a change of s by d adds d to the answers of exactly the subtree of s, and this is the range `enter[s]..leave[s]`.

**Invariant:** `prefix(enter[v])` over the marks is the sum of the current values from the root to v.

**Complexity:** O((n + q) log n) time and O(n) space.

**Code skeleton:**

```java title="Path Queries, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static long[] tree;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt(), links = 0, count = 0;
        int[] value = new int[n + 1], head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        for (int i = 1; i < n; i++) {
            int a = readInt(), b = readInt();
            to[++links] = b; next[links] = head[a]; head[a] = links;
            to[++links] = a; next[links] = head[b]; head[b] = links;
        }
        int[] order = new int[n], parent = new int[n + 1], size = new int[n + 1];
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            for (int link = head[order[i]]; link != 0; link = next[link]) {
                if (to[link] == parent[order[i]]) continue;
                parent[to[link]] = order[i];
                order[count++] = to[link];
            }
        }
        for (int i = n - 1; i >= 0; i--) size[parent[order[i]]] += ++size[order[i]];
        int[] enter = new int[n + 1], free = new int[n + 1];
        free[0] = 1;
        tree = new long[n + 1];
        for (int v : order) {                               // parents before children
            enter[v] = free[parent[v]];
            free[parent[v]] += size[v];
            free[v] = enter[v] + 1;
            add(enter[v], value[v]);
            add(enter[v] + size[v], -value[v]);
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                add(enter[s], x - value[s]);
                add(enter[s] + size[s], value[s] - x);
                value[s] = x;
            } else {
                out.append(prefix(enter[s])).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(int i, long change) {
        for (; i < tree.length; i += i & -i) tree[i] += change;
    }

    static long prefix(int i) {
        long sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static int readInt() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The second mark goes behind the subtree, to `leave + 1`.
- Add the difference, and store the new value.
- Ask for the place `enter[s]`, not for s.
- `long` for the marks and sums.
- No recursion for the numbering.

**What to say in one breath:** "When a value grows by d, all answers in its subtree grow by d. In depth-first order the subtree is a range, so I write plus d at its start and minus d behind its end. The answer for a node is the prefix sum of the marks up to its place, and a Fenwick tree does both in log n steps."
