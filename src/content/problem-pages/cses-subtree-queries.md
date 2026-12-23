---
problemId: cses-subtree-queries
title: Subtree Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1137
difficulty: medium
patterns: [trees, euler-tour, fenwick-tree, subtree-as-range]
relatedLessons: [a12-fenwick, a6-nary-trees, a6-dfs, a2-prefix-suffix, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given a tree with n nodes. Node 1 is the **root**, so the tree hangs down from it. Each node has a value. The **subtree** of a node is this node together with everything below it. You must handle q queries, one after the other:

- `1 s x`: the value of node s becomes x.
- `2 s`: print the sum of all values in the subtree of s, as they are now.

**Example 1** (the CSES example)

- Input: `5 3`, the values `4 2 5 2 1`, the edges `1 2`, `1 3`, `3 4`, `3 5`, then the queries `2 3`, `1 5 3`, `2 3`
- Output: `8` and `10`
- Why: below node 3 are the nodes 4 and 5. The sum is 5 + 2 + 1 = 8. Then node 5 changes from 1 to 3, and the sum is 5 + 2 + 3 = 10.

**Example 2** (an extra example)

- Input: `7 6`, the values `4 2 5 2 1 7 3`, the edges `1 2`, `1 3`, `2 4`, `2 5`, `5 6`, `5 7`, then the queries `2 5`, `1 6 10`, `2 2`, `1 2 1`, `2 1`, `2 3`
- Output: `11`, `18`, `26`, `5`
- Why: at first, the subtree of 5 has 1 + 7 + 3 = 11. Node 6 gets 10, so the subtree of 2 has 2 + 2 + 1 + 10 + 3 = 18. Then node 2 gets 1, and the whole tree has 26. Node 3 has no children, so its sum is its own value 5.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- The edges form a tree, and 1 ≤ a, b, s ≤ n.
- 1 ≤ v_i, x ≤ 10^9 for the old and new values.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The tree is only needed at the beginning. After a clever preparation, the queries don't look at it any more.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Do the six queries of Example 2 by hand.
3. Say two first solutions: one in which a change is cheap, and one in which a question is cheap. What is the worst tree for each of them?
4. Suppose the tree is a line. Then the subtree of a node is everything from this node to the end. Which problem on an array is that?
5. Write a program. Test it with large values, and with two changes of the same node.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Write the seven nodes of Example 2 in a row, in an order you choose. Can you find an order in which every subtree is a block without gaps?

> [!HINT] Hint 2: the kind of tool you need
> Walk through the tree and finish a whole subtree before you go on to the next one. Number the nodes in the order in which you enter them. Now a subtree is a range of an array, and you need a structure that changes one place and adds up a range, both fast. A Fenwick tree does this.

> [!HINT] Hint 3: almost the whole plan
> Give each node its enter number, and store the last number inside its subtree too. Put the values into a Fenwick tree at the enter numbers. A change adds "new value minus old value" at one place. A question is the prefix sum up to the last number, minus the prefix sum before the enter number. Avoid recursion, because the tree can be a line.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 11, 18, 26, 5
- [ ] Two changes of the same node in a row give the right sum afterwards
- [ ] Three nodes with the value 10^9 give 3000000000
- [ ] A line of 200,000 nodes neither crashes nor takes many seconds
- [ ] I can say why a subtree is a range of the enter numbers

## 3. Interview script: understand the problem (≈4 min)

**Me:** A change sets the value. It doesn't add to it, right?

**Interviewer:** Right. x is the new value.

**Me:** Then I have to remember the current value of each node, to know the difference. Are the queries given in advance, or one by one?

**Interviewer:** Handle them in the given order. Each answer uses the values at that moment.

**Me:** The edges have no direction in the input. Node 1 is the root, so the direction follows from that. Let me draw Example 2, with the values.

```mermaid title="Example 2: the subtree of node 2 is the marked part"
flowchart TD
    N1["1: value 4"] --- N2["2: value 2 (marked)"]
    N1 --- N3["3: value 5"]
    N2 --- N4["4: value 2 (marked)"]
    N2 --- N5["5: value 1 (marked)"]
    N5 --- N6["6: value 7 (marked)"]
    N5 --- N7["7: value 3 (marked)"]
```

**Me:** The marked nodes are 2, 4, 5, 6 and 7. The numbers have a gap: 3 is missing. So a subtree is not a range of node numbers. I note that down, because it would be very convenient.

**Interviewer:** What are the extremes?

**Me:** The tree can be a line. Then the subtree of node 1 has 200,000 nodes, and a node can have 199,999 nodes above it. Also, 200,000 values of 10^9 make a sum of 2 · 10^14. So I use `long` for the sums.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | n steps for each query are up to 4 · 10^10 in total. About log n steps per query are fine. |
| 1 ≤ v_i, x ≤ 10^9 | A sum can be 2 · 10^14, so `long`. The difference of two values fits into an `int`. |
| Node 1 is the root | This fixes which nodes are below which. |
| Time limit 1 s | Fast input for up to 1.2 million numbers, and one output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A change replaces the value | I need the old value, to work with the difference. |
| The queries are handled in the given order | Changes and questions are mixed, so I can't compute all sums once and be done. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The shape of the tree never changes | There are only two types of queries. So I may prepare the tree once. |
| A node with a small number can be below a node with a large one | The statement says nothing about the numbering. |
| There may be no question at all | Then the output is empty. |

### Edge cases I will keep in mind

- One node: value 7, ask, change to 1, ask. The answers are 7 and 1.
- Only changes and no question: empty output.
- A change to the same value: nothing changes. Values 5 6, `1 2 6`, then `2 2` gives 6 and `2 1` gives 11.
- A parent with a larger number than its child: the edges `1 3` and `3 2`, values 1 2 4. The subtree of 3 has 4 + 2 = 6.
- A line of 4 nodes with the values 1 2 3 4: `2 1` gives 10, and `2 4` gives 4.
- Large sums: three nodes with 10^9 give 3000000000.
- The largest line: n = q = 200,000.

## 4. Think out loud: from first idea to best solution

> "I can walk through the subtree for each question. Then a change costs nothing and a question may cost n steps. Or I keep all sums ready. Then a question costs nothing, and a change has to correct all nodes above, which may be n again. I want something in between. On an array, I know tools that change one place and add up a range fast. So the question is whether I can turn subtrees into ranges. If I number the nodes in the order of a depth-first walk, I can."

All programs store the tree in three arrays. `to[link]` is the node where a link leads, `head[v]` is the newest link of node v, and `next[link]` is the link of the same node before it, or 0. [[cses-tree-diameter|Tree Diameter]] shows them with all values for a small tree. Walks from the root to the leaves use a BFS order (parents before children) instead of recursion, as in [[cses-subordinates|Subordinates]].

### Approach 1: Walk through the subtree for every question (too slow)

#### What I say out loud

> "I store the current values in an array. A change writes one number. For a question, I start at s, visit everything below it, and add up."

#### Intuition

This is the definition of the subtree sum. To go only downwards, I need to know the parent of each node, so I hang the tree up once at the beginning.

```text
question "2 5" in Example 2:     5 (1)  ->  6 (7)  ->  7 (3)       sum 11
question "2 1":                  all seven nodes                   sum 26
```

Notice that the cost is the size of the subtree. For the root, that is the whole tree, every time.

#### Algorithm

1. BFS from node 1 to get `parent`.
2. `1 s x`: `value[s] = x`.
3. `2 s`: put s on a stack. While the stack is not empty, take a node, add its value, and put its children on the stack (all neighbours apart from the parent).

#### Why it is correct

A node other than s gets on the stack exactly when its parent is taken from it. So the walk reaches the children of s, their children, and so on: the subtree, and nothing else. Each node has one parent, so it is added once. The values are always the current ones, because a change writes them at once.

#### Dry run

Example 2.

| Query | Nodes taken from the stack, with the sum so far | Output |
|---|---|---|
| `2 5` | 5 (1), 6 (8), 7 (11) | 11 |
| `1 6 10` | | |
| `2 2` | 2 (2), 4 (4), 5 (5), 6 (15), 7 (18) | 18 |
| `1 2 1` | | |
| `2 1` | 1 (4), 2 (5), 4 (7), 5 (8), 6 (18), 7 (21), 3 (26) | 26 |
| `2 3` | 3 (5) | 5 |

#### Java code

```java title="Approach 1: walk through the subtree (only for small trees)"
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
        int[] stack = new int[n];

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                value[s] = x;
            } else {
                out.append(walkSubtree(s, value, stack)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Visits every node of the subtree of s and adds up the values. */
    static long walkSubtree(int s, int[] value, int[] stack) {
        long sum = 0;
        int size = 0;
        stack[size++] = s;
        while (size > 0) {
            int node = stack[--size];
            sum += value[node];
            for (int link = head[node]; link != 0; link = next[link]) {
                if (to[link] != parent[node]) stack[size++] = to[link];
            }
        }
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

**O(1) for a change and O(size of the subtree) for a question**, so O(n + q · n) in the worst case. Here n is the number of nodes and q the number of queries. If all 200,000 questions ask for the root, these are 4 · 10^10 visits.

#### Space complexity

**O(n)**: the links, the parents, the values and the stack.

#### The bridge to the next approach

> "If somebody asks for the root twice, I add up everything twice, even if nothing changed in between. The sums are what people ask for, so I should store the sums, not only the values. How does a change of one value affect the stored sums? It changes the sum of every subtree that contains the node. Those are the node itself and all nodes above it."

### Approach 2: Keep all sums ready (too slow for a deep tree)

#### What I say out loud

> "I compute the sum of every subtree once, from the leaves up. A question reads one number. A change adds the difference to the node and to all its ancestors."

#### Intuition

```text
change "1 6 10":   the value of 6 goes from 7 to 10, difference +3

   6  ->  5  ->  2  ->  1          each of these sums grows by 3
```

Notice that 3, 4 and 7 are not on this way. Their subtrees don't contain node 6.

#### Algorithm

1. BFS order from node 1. From the back: add `value[node]` to `sum[node]`, then add `sum[node]` to the sum of the parent.
2. `1 s x`: walk from s to the root and add `x - value[s]` to each `sum`. Then store the new value.
3. `2 s`: print `sum[s]`.

#### Why it is correct

At the start, each sum is complete when it is passed on, because the children stand after their parent in the BFS order. A subtree contains s exactly if its top node is s or an ancestor of s. So the walk upwards corrects all sums that contain s and no other. Each of them changes by the difference.

#### Dry run

Example 2. The sums at the start for the nodes 1 to 7: `24 15 5 2 11 7 3`.

| Query | Difference | Sums that change | Output |
|---|---|---|---|
| `2 5` | | | 11 |
| `1 6 10` | 10 − 7 = 3 | 6: 10, 5: 14, 2: 18, 1: 27 | |
| `2 2` | | | 18 |
| `1 2 1` | 1 − 2 = −1 | 2: 17, 1: 26 | |
| `2 1` | | | 26 |
| `2 3` | | | 5 |

#### Java code

```java title="Approach 2: keep all sums ready (only for small trees)"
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
        int[] order = parentsFirst(n);

        long[] sum = new long[n + 1];                       // sum[v] = total of the subtree of v
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int node = order[i];
            sum[node] += value[node];
            sum[parent[node]] += sum[node];                 // sum[0] is never read
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                addUpwards(s, x - value[s], sum);
                value[s] = x;
            } else {
                out.append(sum[s]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Every subtree that contains s belongs to s or to a node above it. */
    static void addUpwards(int s, int change, long[] sum) {
        for (int v = s; v != 0; v = parent[v]) sum[v] += change;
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

**O(1) for a question and O(depth of s) for a change.** With h for the depth of the tree, the total is O(n + q · h). In a line h is n − 1, so 200,000 changes at the end of the line cost 4 · 10^10 steps. In a tree with small depth, this approach is hard to beat.

#### Space complexity

**O(n)**, with one `long` for each node.

#### The bridge to the next approach

> "Now I have two extremes. One has cheap changes, the other has cheap questions. Both are slow for a line. On a line, though, the problem is an old one: the subtree of a node is everything from its position to the end, a range of an array. For ranges of an array there are good tools. Can every tree be written as an array so that each subtree is a range? The node numbers don't do it, because of the gap in Example 2. But I can choose my own numbers."

### Approach 3: Turn subtrees into ranges, and add up blocks

#### What I say out loud

> "I number the nodes in the order in which a depth-first walk enters them. The walk finishes a whole subtree before it goes on, so a subtree gets consecutive numbers. I write the values into an array in this order. Then I cut the array into blocks of about √n places and keep the sum of each block. A change corrects one place and one block. A question adds up whole blocks, and single places at the two borders."

#### Intuition

**Enter and leave.** A **depth-first search** (DFS) goes down as far as it can before it turns back (see [[a6-dfs|DFS]]). Let `enter[v]` be the number that v gets when the walk comes to it. Let `leave[v]` be the last number given before the walk leaves the subtree of v. All numbers between them were given inside the subtree. This is called an **Euler tour** of the tree, and the two numbers are often called enter and leave times.

```text
place             1     2     3     4     5     6     7
node              1     3     2     5     7     6     4
value             4     5     2     1     3     7     2

subtree of 1    [-----------------------------------------]    1..7
subtree of 3          [---]                                    2..2
subtree of 2                [-----------------------------]    3..7
subtree of 5                      [-----------------]          4..6
subtree of 7                            [---]                  5..5
subtree of 6                                  [---]            6..6
subtree of 4                                        [-----]    7..7
```

Notice that two brackets are either nested or separate. They never overlap by half, because two subtrees don't either.

**The numbers without a walk.** A recursive DFS gives these numbers in two lines, but a line of 200,000 nodes is too deep for it. I can also compute them from the subtree sizes. The subtree of v needs `size[v]` places. If v starts at place p, then v itself takes p. Its first child gets the next `size` places, its second child the places after those, and so on. So I need the sizes (from the leaves up), and then the places (from the root down).

**Blocks.** With blocks of B places, a question reads at most about n/B block sums and 2B single places. For B = √n both are about √n.

#### Algorithm

1. BFS order. From the back: `size` of each subtree.
2. From the front: `free[v]` is the next free place below v. A child gets `enter[child] = free[parent]` and `leave[child] = enter[child] + size[child] - 1`. Then `free[parent]` moves on by `size[child]`.
3. Write the values into `at[enter[v]]` and into the sums of the blocks.
4. `1 s x`: add `x - value[s]` to `at[enter[s]]` and to its block.
5. `2 s`: go from `enter[s]` to `leave[s]`. Where a whole block fits, add its sum and jump over it. Otherwise add one place.

#### Why it is correct

**Every subtree is exactly the range enter..leave.** By induction from the leaves: a leaf has the range of its own place. For a node v, the places are v itself, then the ranges of the children, one directly behind the other. Each child's range has exactly the size of its subtree. So the range of v has `size[v]` places, without gaps, and contains exactly its subtree.

**A parent is always numbered before its children**, because the second loop follows the BFS order. So `free[parent]` is set when a child reads it.

**The range sum** covers each place from `enter[s]` to `leave[s]` once: either alone or inside a whole block that lies completely in the range.

#### Dry run

Example 2, `order` = 1 3 2 5 4 7 6. The numbering, in this order:

| Child | Parent | `size` | `enter` | `leave` | `free[parent]` after |
|---|---|---|---|---|---|
| 3 | 1 | 1 | 2 | 2 | 3 |
| 2 | 1 | 5 | 3 | 7 | 8 |
| 5 | 2 | 3 | 4 | 6 | 7 |
| 4 | 2 | 1 | 7 | 7 | 8 |
| 7 | 5 | 1 | 5 | 5 | 6 |
| 6 | 5 | 1 | 6 | 6 | 7 |

The root has `enter` 1 and `leave` 7. With n = 7, a block has 2 places. Block 0 has only place 1, block 1 has the places 2 and 3, block 2 has 4 and 5, block 3 has 6 and 7. The block sums are `4 7 4 9`.

| Query | Range | What is added | Output |
|---|---|---|---|
| `2 5` | 4..6 | block 2 (4), place 6 (7) | 11 |
| `1 6 10` | place 6 | +3 at place 6 and block 3 | |
| `2 2` | 3..7 | place 3 (2), block 2 (4), block 3 (12) | 18 |
| `1 2 1` | place 3 | −1 at place 3 and block 1 | |
| `2 1` | 1..7 | place 1 (4), blocks 1, 2, 3 (6, 4, 12) | 26 |
| `2 3` | 2..2 | place 2 (5) | 5 |

#### Java code

```java title="Approach 3: subtrees as ranges, sums of blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, enter, leave;                      // subtree of v = places enter[v]..leave[v]
    static int block;                                       // places per block
    static long[] at, blockSum;                             // value at a place, total of a block

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        readTree(n);
        parent = new int[n + 1];
        number(n);

        block = Math.max(1, (int) Math.sqrt(n));
        at = new long[n + 1];
        blockSum = new long[n / block + 1];
        for (int v = 1; v <= n; v++) add(enter[v], value[v]);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                add(enter[s], x - value[s]);
                value[s] = x;
            } else {
                out.append(rangeSum(enter[s], leave[s])).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(int place, int change) {
        at[place] += change;
        blockSum[place / block] += change;
    }

    /** The sum of the places from..to: whole blocks in one step, the rest one by one. */
    static long rangeSum(int from, int to) {
        long sum = 0;
        int place = from;
        while (place <= to) {
            if (place % block == 0 && place + block - 1 <= to) {
                sum += blockSum[place / block];
                place += block;
            } else {
                sum += at[place++];
            }
        }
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

**O(1) for a change and O(√n) for a question**, so O(n + q · √n) in total. For n = 200,000 a block has 447 places. One question adds at most about 450 blocks and 900 single places. With 200,000 questions these are up to 2.7 · 10^8 additions. By the rough guide of 10^8 simple steps per second, that is above one second. The steps are very simple, so it may pass, but I would not rely on it.

#### Space complexity

**O(n)** for the arrays, and O(√n) for the block sums.

#### The bridge to the next approach

> "The numbering solved the tree part. What's left is a pure array question: change a place, add up a range. The blocks all have the same size, so a long range needs many of them. If I also had blocks of 2, 4, 8, 16 places and so on, I could cover a long range with few large blocks. The price is that a change must correct one block of each size. That's log n work for both."

### Approach 4: Subtrees as ranges, and a Fenwick tree (recommended)

#### What I say out loud

> "The numbering stays the same. The array becomes a Fenwick tree. It changes one place and gives the sum of the first p places, each in log n steps. The sum of a subtree is the prefix up to leave minus the prefix before enter."

#### Intuition

A **Fenwick tree** (also called binary indexed tree) is one array `tree` with n + 1 places. Cell i does not hold the value at place i. It holds the sum of a block that **ends at place i**. The length of the block is the largest power of two that divides i.

```text
place            1    2    3    4    5    6    7
value            4    5    2    1    3    7    2

tree[1] = 4    [--]
tree[2] = 9    [-------]                              5 + 4
tree[3] = 2              [--]
tree[4] = 12   [-----------------]                    4 + 5 + 2 + 1
tree[5] = 3                        [--]
tree[6] = 10                       [-------]          3 + 7
tree[7] = 2                                  [--]
```

In binary, the largest power of two that divides i is its lowest 1. For 6 = 110 it is 2. In Java, `i & -i` gives exactly this number.

**A prefix sum** is put together from right to left. For the places 1 to 7: cell 7 covers place 7. Before it comes place 6, and cell 6 covers 5 and 6. Before that comes place 4, and cell 4 covers 1 to 4. Done: 2 + 10 + 12 = 24. The step to the left is `i -= i & -i`: go to the place in front of the block.

**A change** must reach every cell whose block contains the place. For place 6 these are the cells 6 and 8, 16, … as far as they exist. For place 3 they are 3 and 4, then 8, and so on. The step is `i += i & -i`: go to the next larger block that contains this one.

The lesson [[a12-fenwick|Fenwick trees]] explains both loops in more detail.

#### Algorithm

1. Number the nodes as in Approach 3.
2. Start with an empty `tree` and add each `value[v]` at the place `enter[v]`.
3. `1 s x`: `add(enter[s], x - value[s])`, then store x as the value of s.
4. `2 s`: print `prefix(leave[s]) - prefix(enter[s] - 1)`.

#### Why it is correct

- **`prefix(p)`:** cell i covers the places from i − (i & −i) + 1 to i. The next cell of the loop ends directly in front of this block. So the blocks cover 1 to p without gaps and without overlap.
- **`add(p, change)`:** let i be a cell that contains p, with a block of length L = i & −i. The next larger cells that contain p must also contain this whole block, and the first one ends at i + L. Cells between i and i + L have shorter blocks that start after i. So the loop visits all cells with place p and no others.
- **Invariant:** after each query, `tree` describes the current values, and `value[s]` is what is stored for s. So the difference is always right, also when a node changes several times.
- **The question:** the subtree of s is the range `enter[s]` to `leave[s]` (shown in Approach 3). A range sum is the prefix up to its end minus the prefix in front of its start.

**The 30-second version to say to the interviewer:**

> "I number the nodes in depth-first order. A walk finishes a subtree before it leaves it, so each subtree gets consecutive numbers, from enter to leave. Now the tree is gone and I have an array: change one place, add up a range. A Fenwick tree does both in log n. I add the difference at enter for a change, and I subtract two prefix sums for a question."

#### Dry run

Example 2, with the numbers from Approach 3. After the start, `tree[1..7]` is `4 9 2 12 3 10 2`, as in the picture.

| Query | What happens | Output |
|---|---|---|
| `2 5` | prefix(6) = cell 6 + cell 4 = 10 + 12 = 22; prefix(3) = cell 3 + cell 2 = 2 + 9 = 11 | 11 |
| `1 6 10` | place 6, difference +3: cell 6 becomes 13. The next cell is 8, outside | |
| `2 2` | prefix(7) = 2 + 13 + 12 = 27; prefix(2) = cell 2 = 9 | 18 |
| `1 2 1` | place 3, difference −1: cell 3 becomes 1, cell 4 becomes 11 | |
| `2 1` | prefix(7) = 2 + 13 + 11 = 26; prefix(0) = 0 | 26 |
| `2 3` | prefix(2) = 9; prefix(1) = cell 1 = 4 | 5 |

#### Java code

```java title="Approach 4: subtrees as ranges, Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, enter, leave;                      // subtree of v = places enter[v]..leave[v]
    static long[] tree;                                     // Fenwick tree over the places 1..n

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = readInt(), q = readInt();
        int[] value = new int[n + 1];
        for (int v = 1; v <= n; v++) value[v] = readInt();
        readTree(n);
        parent = new int[n + 1];
        number(n);

        tree = new long[n + 1];
        for (int v = 1; v <= n; v++) add(enter[v], value[v]);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                add(enter[s], x - value[s]);
                value[s] = x;
            } else {
                out.append(prefix(leave[s]) - prefix(enter[s] - 1)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Adds change at one place: every cell whose block contains the place gets it. */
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

- The numbering is O(n): one BFS and two loops.
- In `prefix`, each step removes one 1 from the binary form of i. In `add`, each step makes the block at least twice as long. For n = 200,000 < 2^18, both loops have at most 18 steps.
- n additions at the start, and at most two prefix sums per query. That is about 200,000 · 18 + 200,000 · 36, so at most 11 million steps.

By the rough guide this is far below a second, for every shape of the tree.

#### Space complexity

**O(n)**: the links, a handful of `int` arrays, and one `long` array for the Fenwick tree (1.6 MB). There is no recursion.

## 5. Comparison table

n = number of nodes, q = number of queries, h = depth of the tree (up to n − 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk through the subtree | O(1) per change, O(size) per question | O(n + q · n) in total | O(n) |
| 2. Keep all sums ready | O(depth) per change, O(1) per question | O(n + q · h) in total, h up to n − 1 | O(n) |
| 3. Ranges and blocks | O(1) per change, O(√n) per question | O(n + q · √n) in total | O(n) |
| 4. Ranges and Fenwick tree | O(log n) per query | O((n + q) log n) in total | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk through the subtree | Changes cost nothing; very short | Questions near the root visit everything | Many changes, few questions; tests |
| 2. Keep all sums ready | Questions cost nothing | Changes deep down in a line are slow | If the tree is known to be flat |
| 3. Ranges and blocks | No new data structure to remember | About 1,300 steps for a question | If you can't remember a Fenwick tree |
| 4. Ranges and Fenwick tree | Fast for both; two loops of one line | Works by subtraction, so not for a maximum | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the two parts separately: "make subtrees into ranges" and "use a structure for ranges". The first part is the idea of this problem. The second part is a tool.

**Is it optimal?** It is good enough by a wide margin: about 11 million steps. For structures that keep sums under changes, about log n steps per operation is also the best that is known to be possible in general, in the usual model of a computer.

**When another one is better in practice:** Approach 2 for a flat tree, such as the folders of a file system with a depth of 10. If there are no changes at all, compute all sums once in O(n).

**Where to stop:** when Approach 4 is written. The Fenwick tree could be built in O(n) instead of O(n log n), but this saves only a small part of the time.

## 7. Interview script: code it and test it

### What I say while coding

> "First the values, then the edges. The order of the input matters here."

> "`number` does the preparation. The first loop goes from the leaves to the root and computes sizes. The second goes from the root to the leaves and gives out the places."

> "The places start at 1, not at 0. A Fenwick tree needs that, because 0 has no lowest 1, and the loop in `add` would never move."

> "For a change, I add the difference. Then I must store the new value, or the next change of this node uses an old one."

> "`prefix(enter[s] - 1)`: minus one, since the place of s itself belongs to the sum."

> "The tree and all sums are `long`. The input values fit into an `int`, and so does their difference."

### Testing out loud

**A normal case, Example 2:** the range of 5 is 4..6. 22 − 11 = 11. After the changes, the whole tree has 26. It prints 11, 18, 26, 5. Correct.

**Example 1:** node 3 gets the range 2..4. The first answer is prefix(4) − prefix(1) = 12 − 4 = 8. Node 5 has the place 3 and gets +2, so the second answer is 14 − 4 = 10. Correct.

**One node, `2 1`, `1 1 1`, `2 1` with value 7:** the range is 1..1. prefix(1) − prefix(0) = 7. The change adds −6. Then it is 1. Correct.

**Only a change, on a line of 3 nodes:** the tree is updated, and nothing is printed. Correct.

**A change to the same value:** the difference is 0. With the values 5 6, node 2 gives 11 − 5 = 6, and node 1 gives 11. Correct.

**The edges `1 3` and `3 2`, values 1 2 4:** node 3 gets 2..3, node 2 gets 3..3. The sum for node 3 is 7 − 1 = 6. After `1 2 9` it is 14 − 1 = 13. Correct.

**A line of 4 nodes:** the ranges are 1..4, 2..4, 3..4, 4..4. `2 1` gives 10. `2 4` gives 10 − 6 = 4. Correct.

**Three nodes with 10^9 each:** `2 1` gives `3000000000`. After `1 2 1` it gives `2000000001`. Correct.

**The largest line, n = 200,000 with all values 10^9:** the sum for the root is `200000000000000`. After changing the last node to 1, it is `199999000000001`. Correct. My tests also run 200,000 mixed queries on it.

**Official tests:** all four approaches pass the 6 CSES tests stored with this site. They have at most 10 nodes. So the speed is shown only by my own tests.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Set or add, root, size of the sums |
| By hand | 4 min | Example 2; the numbers of a subtree have gaps |
| Two extremes | 5 min | Cheap changes or cheap questions, bad on a line |
| Subtrees as ranges | 8 min | Enter and leave, picture with brackets |
| Range tool | 6 min | Fenwick tree: two loops |
| Code | 10 min | Sizes, places, tree, queries |
| Test | 5 min | Example 1, one node, two changes of one node |
| Questions | 4 min | Maximum, adding to a subtree |

**Where the time should go:** into the picture with the brackets. As soon as a subtree is a range, the rest is known material.

**If you get stuck:**

1. Solve the problem for a line first. Then ask how to give another tree the same property.
2. If you forgot the Fenwick tree, write Approach 3 with blocks. Say that the array part can be replaced by a faster structure.
3. If the numbering without recursion confuses you, write the recursive version on paper, and say aloud that a line of 200,000 nodes needs loops.

## 9. Interviewer challenges

### About the idea

#### Why does BFS order not work as the numbering?

**What they are testing:** whether you know which property of the order you use.

**How to reason:** a subtree must be a block. What does BFS put between a node and its grandchildren?

**What I say:** "BFS goes level by level. In Example 2 the BFS order is 1, 3, 2, 5, 4, 7, 6. The subtree of 5 is 5, 7, 6, and node 4 stands between 5 and 7. So there's a gap. In depth-first order, a subtree is finished before anything else gets a number."

**Nuance:** my code does run a BFS, but only to have parents before children. The places come from the sizes. In BFS order, the children of one node are always next to each other. So for a question about "all direct children", BFS numbers are the better choice.

#### The interviewer changes "sum" to "maximum". What breaks?

**What they are testing:** whether you know that the Fenwick question uses a subtraction.

**How to reason:** can you get the maximum of a range from the maxima of two prefixes?

**What I say:** "The numbering stays. But the maximum of 4..6 can't be computed from the maximum of 1..6 and the maximum of 1..3. There's no way to take something out of a maximum. So I replace the Fenwick tree by a segment tree, which puts a range together from whole blocks, without subtracting. It's still log n per query."

**Nuance:** see [[a12-segment-trees|Segment trees]]. The operation xor does work with a Fenwick tree, because xor with the same value again undoes it.

### About the code

#### What happens on a line of 200,000 nodes if you number the nodes with recursion?

**What they are testing:** whether you think about the depth of the call stack.

**How to reason:** how many calls are open at the deepest point?

**What I say:** "One open call for each node of the line. I tried a small recursive numbering with JDK 17 and default settings: 20,000 nodes worked in three runs, 30,000 ended with a StackOverflowError in all three. So 200,000 is far too deep. That's why I compute the places from the sizes, in loops."

**Nuance:** the limit depends on the machine, the settings and the size of each call. A thread with a larger stack is a common way out in contests. A loop with an own stack also works. The version with sizes needs neither.

#### Why do you keep the array `value`? The Fenwick tree knows the values.

**What they are testing:** whether you see redundancy, and can say what it buys.

**How to reason:** how would you get a single value out of the tree?

**What I say:** "The value at place p is prefix(p) minus prefix(p − 1). So I could compute it in log n steps and drop the array. With the array, it's one read. It costs 0.8 MB, and it makes the code easier to follow. But I have to update it after each change."

**Nuance:** redundant data is a source of mistakes. Without the line `value[s] = x`, both examples still give the right output. Only a second change of the same node shows the mistake.

## 10. Follow-up questions the interviewer might ask

**"Add x to all nodes of a subtree, and ask for the value of one node."**
It is the same range, with the roles swapped: change a range, ask for one place. Store +x at `enter` and −x behind `leave`, and take a prefix sum. O(log n) for each query and O(n) memory. [[cses-path-queries|Path Queries]] uses this idea.

**"Add x to a whole subtree, and ask for the sum of a whole subtree."**
Now both are ranges. A segment tree with delayed additions (lazy propagation) or two Fenwick trees do it. O(log n) for each query and O(n) memory.

**"Ask for the largest value in the subtree."**
Keep the numbering and use a segment tree for the maximum. O(n + q log n) time and O(n) memory.

**"How many different values are in the subtree?"**
A sum of block results is not possible, because the same value can be in two blocks. [[cses-distinct-colors|Distinct Colors]] is about this question, without changes. It takes O(n log n).

**"New leaves are added while the queries run."**
If all queries are known in advance, build the final tree first, number it, and give the missing nodes the value 0. Then a new leaf is a change of its value. O(log n) for each query. If the queries come one by one, the numbers can't be fixed early, and a balanced search tree over the tour is needed.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the node numbers as the range.** The range from s to s + size − 1 is right for Example 1, by luck. In Example 2, the second answer becomes 20 instead of 18, because node 3 is counted and node 7 is not (verified; node 3 has 5 and node 7 has 3).
- **Optimizing only one kind of query.** A test with 200,000 changes breaks Approach 2 on a line, and one with 200,000 questions breaks Approach 1.
- **"The tree is random, so the depth is small."** The statement doesn't say so. A line is allowed.

### Implementation mistakes

> [!MISTAKE] Not storing the new value
> Without `value[s] = x`, both examples are right. With two nodes, the values 5 6, and the changes `1 2 7` and `1 2 9`, the sum for node 2 is 10 instead of 9 (verified). The second change still subtracts the 6.

- **Adding x instead of the difference.** Example 1 prints `8 11` instead of `8 10` (verified).
- **Changing place s instead of `enter[s]`.** Example 1 prints `8 8` (verified).
- **`prefix(enter[s])` without −1.** Then the value of s itself is missing. Example 1 prints `3 5` (verified).
- **`leave` one too large.** `enter + size` without −1 gives `10 12` for Example 1, and an `ArrayIndexOutOfBoundsException` for Example 2 (verified).
- **Places from 0.** `add(0, …)` never ends, because `0 & -0` is 0 (verified: the program had to be stopped).
- **Sums in `int`.** Three nodes with 10^9 give −1294967296 (verified).

## 12. Pattern recognition

**The pattern:** flatten the tree. Number the nodes in depth-first order, so that each subtree is a range, and use an array structure for the range.

**Signals in the problem statement:**

- A rooted tree whose shape does not change, with values that do.
- Questions about "the subtree of s", "all descendants", "everybody below this person".
- n and q around 10^5, with changes and questions mixed.

**Related problems in this list:**

- [[cses-path-queries|Path Queries]]: the same numbers for sums from the root to a node.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the array part alone.
- [[cses-subordinates|Subordinates]]: subtree sizes, without changes.
- [[cses-distinct-colors|Distinct Colors]]: a subtree question where adding up does not work.
- [[cses-company-queries-i|Company Queries I]]: questions that go upwards instead of downwards.

**Takeaway:** first ask how to turn the tree into an array. Then ask which array tool fits.

## 13. 60-second revision card

**Key insight:** in depth-first order, the subtree of s is the range `enter[s]..leave[s]`, with `leave[s] = enter[s] + size[s] - 1`.

**Invariant:** the Fenwick tree holds the current value of each node at its place, and `value[s]` is the value that is stored there.

**Complexity:** O(n log n) to build, O(log n) for each query, O(n) space.

**Code skeleton:**

```java title="Subtree Queries, compact"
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
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = readInt(), s = readInt();
            if (type == 1) {
                int x = readInt();
                add(enter[s], x - value[s]);
                value[s] = x;
            } else {
                out.append(prefix(enter[s] + size[s] - 1) - prefix(enter[s] - 1)).append('\n');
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

- Add the difference, and store the new value.
- Places from 1 to n, never 0.
- `prefix(leave) - prefix(enter - 1)`.
- `long` for the tree and the sums.
- No recursion for the numbering.

**What to say in one breath:** "I number the nodes in depth-first order, so each subtree is a range from enter to leave. The values go into a Fenwick tree at these places. A change adds the difference at one place, a question subtracts two prefix sums, and both take log n steps."
