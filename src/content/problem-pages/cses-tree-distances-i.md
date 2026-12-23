---
problemId: cses-tree-distances-i
title: Tree Distances I
source: cses
sourceUrl: https://cses.fi/problemset/task/1132
difficulty: medium
patterns: [trees, tree-dp, rerooting, bfs, diameter]
relatedLessons: [a6-diameter, a11-tree-dp, a6-nary-trees, a8-bfs, a2-prefix-suffix]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given a **tree**: n nodes and n − 1 edges, with exactly one way between any two nodes. The distance between two nodes is the number of edges on this way. For every node, find the distance to the node that is farthest away from it. Print these n numbers in the order of the nodes.

**Example 1** (the CSES example)

- Input: `5`, then the edges `1 2`, `1 3`, `3 4`, `3 5`
- Output: `2 3 2 3 3`
- Why: from node 1, the farthest nodes are 4 and 5, two steps away. From node 2, they are three steps away. From node 3, the farthest is 2. From 4 and from 5, it is 2 as well, three steps away.

**Example 2** (an extra example)

- Input: `7`, then the edges `1 2`, `1 3`, `2 4`, `2 5`, `4 6`, `3 7`
- Output: `3 3 4 4 4 5 5`
- Why: the two nodes that are farthest apart are 6 and 7, with the way 6 → 4 → 2 → 1 → 3 → 7. They get a 5. Nodes in the middle get smaller numbers.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n.
- The input is a tree with n − 1 edges, and 1 ≤ a, b ≤ n for each edge.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need one number for each node, and the hard part is not to start from zero for each of them.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the tree of Example 2 with node 1 at the top. Write the answer next to every node.
3. For node 2, look at the three directions in which you can leave it: to 4, to 5 and to 1. How far can you get in each direction?
4. Say a first solution. Estimate how many steps it needs for n = 200,000.
5. Write a program for n = 200,000. Test it with a long line, and with a star (one node connected to all others).

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> In your drawing, also write down which node is the farthest one. How many different nodes appear in this list?

> [!HINT] Hint 2: the kind of tool you need
> Two nodes at the ends of a longest way in the tree are special. Compare the distances to these two nodes with your answers. There is also another way: for each node, separate the longest way that goes down from the longest way that starts upwards.

> [!HINT] Hint 3: almost the whole plan
> A breadth-first search from any node ends at one end a of a longest way. A search from a ends at the other end b, and gives you all distances to a. One more search from b gives you all distances to b. The answer for a node is the larger of its two distances.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 3 3 4 4 4 5 5
- [ ] n = 1 gives 0
- [ ] A star with n = 5 and node 1 in the middle gives 1 2 2 2 2
- [ ] A line of 200,000 nodes and a star of 200,000 nodes both finish within a second
- [ ] I can say why no other node can be farther away than the ones I look at

## 3. Interview script: understand the problem (≈4 min)

**Me:** For each node, I print the distance to its farthest node. In a graph, this number is called the **eccentricity** of the node. Is that right?

**Interviewer:** Yes. All numbers on one line.

**Me:** The statement says "to another node". What if there is only one node?

**Interviewer:** Then print 0.

**Me:** Fine. I'll do Example 2 by hand.

```mermaid title="Example 2, hung up at node 1"
flowchart TD
    N1["1: answer 3"] --> N2["2: answer 3"]
    N1 --> N3["3: answer 4"]
    N2 --> N4["4: answer 4"]
    N2 --> N5["5: answer 4"]
    N3 --> N7["7: answer 5"]
    N4 --> N6["6: answer 5"]
```

**Me:** For node 1, all other nodes are below it, and the deepest one, 6, is three steps down. For node 5, nothing is below it. Its farthest node is 7, and the way goes up first: 5, 2, 1, 3, 7. And node 2 has both kinds: down to 6 are two steps, up and over to 7 are three steps.

**Interviewer:** So which part is difficult?

**Me:** The ways that go up. The depth below a node is easy to compute from its children. But a way that starts upwards can turn down again anywhere. That's what I have to handle without searching the whole tree for each node.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A search from each node needs more than 10^11 steps. All n answers together must be found in about linear time. |
| n = 1 is allowed | No edges, and the answer is 0. |
| The input is a tree | There is one way between two nodes. In a search, the only neighbour to skip is the one I came from. |
| Time limit 1 s | Fast input for up to 400,000 numbers, and one output for all 200,000 results. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A single node has the answer 0 | All arrays start with 0, so no special case is needed. |
| The answers are in the order of the node numbers | I store them in an array and print at the end, since my search visits the nodes in a different order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space after the last number is accepted | The CSES output shows numbers separated by spaces. If it were a problem, I would leave out the last one. |
| Any shape is possible: a long line, or one node with 199,999 neighbours | The line forbids deep recursion. The star forbids looking at all children again for each child. |

### Edge cases I will keep in mind

- One node: `1`. The answer is 0.
- Two nodes: the answers are 1 1.
- A line of 5 nodes: 4 3 2 3 4.
- A star with 5 nodes: 1 2 2 2 2. There are many longest ways here.
- A node whose neighbour towards node 1 has a larger number: the edges `1 3` and `3 2` give 2 2 1.
- The largest line and the largest star, with n = 200,000.

## 4. Think out loud: from first idea to best solution

> "A search from each node is correct and too slow. So I hang the tree up at node 1. The way down is easy. For the way up, I ask the parent: how far can you get without coming back to me? A first version looks at all brothers and sisters, and a star breaks it. With the best and the second best branch stored, it's fast. Then I look at the answers again, and see that the farthest node is always one of the same two. So three searches are enough."

All programs store the tree in three arrays. Each edge a–b becomes two links, a → b and b → a, with the numbers 1, 2, 3, … `to[link]` is the node where the link leads. `head[v]` is the newest link of node v, and `next[link]` is the link of the same node before it, or 0 at the end. Three `int` arrays take less memory than 200,000 list objects. [[cses-tree-diameter|Tree Diameter]] shows them with all values for a small tree.

### Approach 1: Search from every node (too slow)

#### What I say out loud

> "One breadth-first search gives me the distances from one node. The largest of them is the answer for this node. I do it for each node."

#### Intuition

A **breadth-first search** (BFS) uses a queue and visits the nodes in the order of their distance. So the last node in the queue is a farthest one. More about it is in the lesson [[a8-bfs|BFS]].

In a tree, I don't need marks for visited nodes. I remember for each node from which neighbour I came, and skip this neighbour. All others are new.

#### Algorithm

1. For each node `start` from 1 to n: run a BFS with a queue, a `parent` array and a `distance` array.
2. Write down the distance of the last node in the queue.

#### Why it is correct

BFS finds the exact distances, and the queue is ordered by distance. So the last entry is the maximum, which is what the problem asks for.

#### Dry run

Example 2. A row shows the distances from one start to all nodes.

| Start | to 1 | to 2 | to 3 | to 4 | to 5 | to 6 | to 7 | Answer |
|---|---|---|---|---|---|---|---|---|
| 1 | 0 | 1 | 1 | 2 | 2 | **3** | 2 | 3 |
| 2 | 1 | 0 | 2 | 1 | 1 | 2 | **3** | 3 |
| 3 | 1 | 2 | 0 | 3 | 3 | **4** | 1 | 4 |
| 4 | 2 | 1 | 3 | 0 | 2 | 1 | **4** | 4 |
| 5 | 2 | 1 | 3 | 2 | 0 | 3 | **4** | 4 |
| 6 | 3 | 2 | 4 | 1 | 3 | 0 | **5** | 5 |
| 7 | 2 | 3 | 1 | 4 | 4 | **5** | 0 | 5 |

It prints `3 3 4 4 4 5 5`. All bold numbers are in the columns of 6 and 7. Keep that in mind for the last approach.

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
        StringBuilder out = new StringBuilder();
        for (int start = 1; start <= n; start++) {
            out.append(farthestFrom(start, n)).append(' ');
        }
        System.out.println(out);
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

**O(n²)**, where n is the number of nodes. There are n searches, and each handles n nodes and 2(n − 1) links. For n = 200,000 these are about 1.2 · 10^11 steps, or about 20 minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)**: about 5n places for the links and 3n for one search. The output text needs O(n) characters more.

#### The bridge to the next approach

> "Two starts that are neighbours see almost the same tree. From 2 and from 4, the way to 7 is the same except for the first step. But I compute it from the beginning each time. If a node could ask its neighbours for their results, one step would be added and nothing repeated. I have to be careful with the direction: node 4 may ask node 2 only for ways that don't lead back into 4."

### Approach 2: Longest way down and longest way up, looking at all siblings (too slow for a star)

#### What I say out loud

> "I choose node 1 as the root. down[v] is the longest way from v into its own subtree. up[v] is the longest way from v that starts with the step to the parent. Every way starts in one of these two directions, so the answer is the larger number. For up[v], I go to the parent. From there I can go further up, or down into another child."

#### Intuition

When the tree hangs from a root, each node has a parent above it, children below it, and a **subtree**: itself and everything below. Children of the same parent are **siblings**. ([[cses-subordinates|Subordinates]] introduces these words with pictures.)

Look at node 2 of Example 2.

```text
            1            at the parent 1 of node 2:
          /   \            further up:            up[1]       = 0
         2     3           into the sibling 3:    down[3] + 1 = 2
        / \     \
       4   5     7       up[2]    = 1 + max(0, 2) = 3    2-1-3-7
       |                 down[2]  = 2                    2-4-6
       6                 answer   = max(2, 3)     = 3
```

At the parent 1, the branch back to node 2 is not allowed. That branch would be the longest one, but its nodes are already counted in `down[2]`, and going up to 1 and back to 2 uses an edge twice.

The order of the work matters:

- `down` needs the children first. So I go from the leaves to the root.
- `up` needs the parent first, and all values of `down`. So this is a second round, from the root to the leaves.

A BFS from node 1 gives an order in which each parent stands before its children. Read backwards, it is the order for `down`. Read forwards, it is the order for `up`. And there is no recursion that could get 200,000 calls deep.

#### Algorithm

1. BFS from node 1: the array `order` and the parents.
2. From the end of `order` to the beginning, without the root: `down[parent] = max(down[parent], down[child] + 1)`.
3. From the beginning to the end, without the root: `up[child] = 1 + longestWithout(child)`.
4. `longestWithout(child)`: the maximum of `up[parent]` and `down[sibling] + 1` over all siblings.
5. The answer for v is `max(down[v], up[v])`.

#### Why it is correct

- **`down`:** a way from v into its subtree has length 0, or its first step goes to a child and it continues inside the subtree of this child. When v's value is read, all its children have reported, because they stand after v in the order.
- **`up`:** a way that starts with the step to the parent p goes on from p in one of three ways. It stops at p, it goes on above p (`up[p]`), or it goes down into a sibling. It cannot go back into v. `up[p]` is ready, because p stands before v.
- **Together:** the first step from v leads to a child or to the parent. So nothing is missing. For the root there is no parent, and `up` stays 0.

#### Dry run

Example 2, `order` = 1 3 2 7 5 4 6. First the round from the back, which fills `down`:

| Child | 6 | 4 | 5 | 7 | 2 | 3 |
|---|---|---|---|---|---|---|
| Parent | 4 | 2 | 2 | 3 | 1 | 1 |
| `down[parent]` after | 1 | 2 | 2 | 1 | 3 | 3 |

Then the round from the front:

| Child | `down` | Parent p | `up[p]` | Siblings, `down + 1` | `up[child]` | Answer |
|---|---|---|---|---|---|---|
| 1 | 3 | none | | | 0 | 3 |
| 3 | 1 | 1 | 0 | node 2: 3 | 1 + 3 = 4 | 4 |
| 2 | 2 | 1 | 0 | node 3: 2 | 1 + 2 = 3 | 3 |
| 7 | 0 | 3 | 4 | none | 1 + 4 = 5 | 5 |
| 5 | 0 | 2 | 3 | node 4: 2 | 1 + 3 = 4 | 4 |
| 4 | 1 | 2 | 3 | node 5: 1 | 1 + 3 = 4 | 4 |
| 6 | 0 | 4 | 4 | none | 1 + 4 = 5 | 5 |

It prints `3 3 4 4 4 5 5`.

#### Java code

```java title="Approach 2: longest way down and up, looking at all siblings (only for small degrees)"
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

        int[] down = new int[n + 1];                        // down[v] = longest way from v into its subtree
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i], top = parent[child];
            down[top] = Math.max(down[top], down[child] + 1);
        }
        int[] up = new int[n + 1];                          // up[v] = longest way that starts towards the parent
        for (int i = 1; i < n; i++) {                       // parents before children
            up[order[i]] = 1 + longestWithout(order[i], parent, down, up);
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(Math.max(down[v], up[v])).append(' ');
        System.out.println(out);
    }

    /** The longest way that starts at the parent of child and does not enter the subtree of child. */
    static int longestWithout(int child, int[] parent, int[] down, int[] up) {
        int top = parent[child];
        int longest = up[top];
        for (int link = head[top]; link != 0; link = next[link]) {
            int sibling = to[link];
            if (sibling == child || sibling == parent[top]) continue;
            longest = Math.max(longest, down[sibling] + 1);
        }
        return longest;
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

**O(n²)** in the worst case. The method `longestWithout` reads all links of the parent, and it is called for each child of this parent. A node with c children costs about c² steps.

For a line that is nothing: I counted 399,997 links in total for n = 200,000. For a random tree of the same size it was 799,696. But for a star with n = 20,000 it was already 399,960,001, exactly (n − 1)². For n = 200,000 that would be 4 · 10^10, which is minutes instead of a second.

#### Space complexity

**O(n)**: the links, and the arrays `parent`, `order`, `down` and `up`.

#### The bridge to the next approach

> "In a star, 199,999 children each ask the same parent, and the parent goes through all children for each of them. The question is always 'what is your best branch, except mine?'. For almost all children, the answer is the same: the best branch of all. Only the child that owns the best branch needs another answer, and that's the second best. So two numbers per node are enough."

### Approach 3: Keep the best and the second best branch

#### What I say out loud

> "On the way from the leaves to the root, each node keeps its two longest branches through different children. On the way back down, a child asks its parent. If the child itself is the best branch, it gets the second best. Otherwise it gets the best. That's one comparison per child."

#### Intuition

```text
star, node 1 in the middle, with one longer arm

            1          branches of node 1:  through 2: 2
          / | \                             through 3: 1
         2  3  4                            through 4: 1
         |
         5             best = 2 (belongs to 2), second = 1

node 3 asks:  not the owner of the best  ->  2,  up[3] = 1 + 2 = 3
node 4 asks:  not the owner of the best  ->  2,  up[4] = 1 + 2 = 3
node 2 asks:  the owner of the best      ->  1,  up[2] = 1 + 1 = 2
```

To find out whether a child owns the best branch, I compare lengths: `best[child] + 1 == best[parent]`. What if two children both have the best length? Then `second` is equal to `best`, so it makes no difference which one a child gets.

This technique, "first compute everything for one root, then pass the results over each edge to get the answers for all other roots", is called **rerooting**. The page [[cses-tree-distances-ii|Tree Distances II]] uses it with sums, and there the step over an edge is explained as moving the root.

#### Algorithm

1. BFS order from node 1, as before.
2. From the back: `way = best[child] + 1`. If it is larger than `best[parent]`, the old best becomes the second best, and `way` becomes the best. Otherwise, if it is larger than `second[parent]`, it becomes the second best.
3. From the front: `other` is `second[parent]` if the child has the best length, else `best[parent]`. Then `up[child] = 1 + max(up[parent], other)`.
4. The answer for v is `max(best[v], up[v])`.

#### Why it is correct

`best` is the same as `down` in Approach 2. What remains to show is that `other` is the longest branch of the parent without this child.

- The child's branch is shorter than the best one: then the best one belongs to another child, and `other = best` is right.
- The child's branch has the best length: the longest branch among the others is the second entry of the list of all branches, sorted by length. That is `second`. It may be equal to `best`.
- There is no other child: `second` is 0, which stands for "stop at the parent".

#### Dry run

Example 2. The round from the back:

| Child | Parent | `way` | `best` / `second` of the parent after | Comment |
|---|---|---|---|---|
| 6 | 4 | 1 | 1 / 0 | |
| 4 | 2 | 2 | 2 / 0 | |
| 5 | 2 | 1 | 2 / 1 | not the best, but the second best |
| 7 | 3 | 1 | 1 / 0 | |
| 2 | 1 | 3 | 3 / 0 | |
| 3 | 1 | 2 | 3 / 2 | |

The round from the front:

| Child | Parent | Has the best length? | `other` | `up[parent]` | `up[child]` | Answer |
|---|---|---|---|---|---|---|
| 3 | 1 | no | 3 | 0 | 4 | max(1, 4) = 4 |
| 2 | 1 | yes | 2 | 0 | 3 | max(2, 3) = 3 |
| 7 | 3 | yes | 0 | 4 | 5 | 5 |
| 5 | 2 | no | 2 | 3 | 4 | 4 |
| 4 | 2 | yes | 1 | 3 | 4 | max(1, 4) = 4 |
| 6 | 4 | yes | 0 | 4 | 5 | 5 |

The root gets `best[1]` = 3. It prints `3 3 4 4 4 5 5`.

#### Java code

```java title="Approach 3: keep the best and the second best branch"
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

        int[] best = new int[n + 1];                        // the longest way down from v
        int[] second = new int[n + 1];                      // the longest one through another child
        for (int i = n - 1; i > 0; i--) {                   // children before parents
            int child = order[i], top = parent[child];
            int way = best[child] + 1;
            if (way > best[top]) {
                second[top] = best[top];
                best[top] = way;
            } else if (way > second[top]) {
                second[top] = way;
            }
        }
        int[] up = new int[n + 1];                          // up[v] = longest way that starts towards the parent
        for (int i = 1; i < n; i++) {                       // parents before children
            int child = order[i], top = parent[child];
            boolean usesChild = best[child] + 1 == best[top];
            int other = usesChild ? second[top] : best[top];
            up[child] = 1 + Math.max(up[top], other);
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(Math.max(best[v], up[v])).append(' ');
        System.out.println(out);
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

**O(n)** for every shape of the tree. The BFS handles n nodes and 2(n − 1) links. After it, there are two rounds of n − 1 children, with a fixed number of steps for each child. For n = 200,000 that is around one million steps.

#### Space complexity

**O(n)**: about 5n places for the links, and five arrays with n places each.

#### The bridge to the next approach

> "This is linear and works for every tree. It has three passes with different rules, though, and the part with the second best is easy to get wrong. Let me look once more at the table of Approach 1. All the largest numbers were in two columns, 6 and 7. These are the two ends of the longest way in the tree. If the farthest node is always one of two ends, I don't need `up` and `down` at all. I need only the distances from these two nodes."

### Approach 4: Distances from the two ends of a longest way (recommended)

#### What I say out loud

> "Let a and b be the ends of a longest way. For every node, a farthest node is a or b. So the answer is the larger of the distances to a and to b. I find a and b as in Tree Diameter: search from any node, the last one is a. Search from a, the last one is b. That second search also gives me all distances to a. One more search from b, and I'm done."

#### Intuition

Think of the longest way as a long road, and of the rest of the tree as side roads. A side road that leaves the main road at a node q can't be longer than the shorter part of the main road, seen from q. Otherwise there would be a longer way in the tree. So, if I stand anywhere and want to get as far away as possible, it never pays off to turn into a side road. I follow the main road to one of its ends.

```text
main road of Example 2, with the side road to 5

 6 ----- 4 ----- 2 ----- 1 ----- 3 ----- 7
                 |
                 5

node         6    4    2    1    3    7    5
to a = 6     0    1    2    3    4    5    3
to b = 7     5    4    3    2    1    0    4
larger       5    4    3    3    4    5    4
```

Notice how the larger number falls towards the middle of the road and rises again. At the side road it grows by one with each step away from the main road.

#### Algorithm

1. `walk(start)`: a BFS that fills an array with distances and returns the last node of the queue.
2. `a = walk(1)`. These distances are not needed any more.
3. `b = walk(a)`, with the distances in `fromA`.
4. `walk(b)`, with the distances in `fromB`.
5. The answer for v is `max(fromA[v], fromB[v])`.

#### Why it is correct

**Why a and b are the ends of a longest way** is proved on [[cses-tree-diameter|Tree Diameter]]. In short: if a node a is farthest from the start, then it can replace one end of any longest way without making it shorter. So a is an end, and the farthest node b from a is the other one.

**Why no node is farther from x than a and b.** Take any node x and any other node z. Let p be the node where the route from x enters the main road, and q the node where the route from z enters it.

```text
            x                 z
            |                 |
            |                 |
 a ---------p-----------------q--------- b
```

1. dist(q, z) ≤ dist(q, b). Otherwise the way from a over q to z would be longer than the main road. For the same reason, dist(q, z) ≤ dist(q, a).
2. Suppose q lies on the side of b, seen from p, or q = p. Then dist(x, z) ≤ dist(x, p) + dist(p, q) + dist(q, z).
3. By step 1, this is at most dist(x, p) + dist(p, q) + dist(q, b), and that is exactly dist(x, b).
4. If q lies on the side of a, the same argument gives dist(x, z) ≤ dist(x, a).

In step 2, "≤" is needed because x and z may hang on the same side road. Then the direct route between them is even shorter.

So the larger of dist(x, a) and dist(x, b) is at least as large as every other distance. And it is a real distance to a real node. So it is the answer.

**The 30-second version to say to the interviewer:**

> "Take a longest way with the ends a and b. A side branch that leaves it at a node q can't be longer than the rest of the way from q to a or from q to b, or else the longest way could be made longer. So from any node, instead of turning into a side branch, I can go on to a or to b and get at least as far. So the farthest distance is the maximum of the distances to a and b. Three searches: one to find a, one from a, one from b."

#### Dry run

Example 2.

| Walk | Queue | Returned | Distances for the nodes 1 to 7 |
|---|---|---|---|
| from 1 | 1 3 2 7 5 4 6 | a = 6 | 0 1 1 2 2 3 2 (overwritten) |
| from 6 | 6 4 2 5 1 3 7 | b = 7 | `fromA` = 3 2 4 1 3 0 5 |
| from 7 | 7 3 1 2 5 4 6 | 6 | `fromB` = 2 3 1 4 4 5 0 |
| larger of both | | | **3 3 4 4 4 5 5** |

#### Java code

```java title="Approach 4: distances from the two ends of a longest way (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0

    public static void main(String[] args) throws IOException {
        int n = readTree();
        int[] fromA = new int[n + 1];
        int[] fromB = new int[n + 1];
        int a = walk(1, n, fromA);                          // one end of a longest path
        int b = walk(a, n, fromA);                          // the other end; fromA = distances from a
        walk(b, n, fromB);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(Math.max(fromA[v], fromB[v])).append(' ');
        System.out.println(out);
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

**O(n).** Three searches, each with n nodes and 2(n − 1) links: about 1.8 million steps for n = 200,000. Writing the output takes O(n) as well. This is optimal, because n numbers have to be printed.

#### Space complexity

**O(n)**: about 5n places for the links, two distance arrays, and two arrays for each walk. The `StringBuilder` holds at most 7 characters for each node here, because the distances have at most 6 digits.

## 5. Comparison table

n = number of nodes, c = the largest number of children of a node. No approach depends on chance. The two time columns of Approach 2 differ because of the shape of the tree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every node | O(n²) | O(n²) | O(n) |
| 2. Down and up, all siblings | O(n · c), fast if no node has many children | O(n²) for a star | O(n) |
| 3. Best and second best branch | O(n) | O(n) | O(n) |
| 4. Two ends of a longest way | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every node | The definition as a program | About 10^11 steps for the largest input | As a reference in tests |
| 2. Down and up, all siblings | Shows the idea of rerooting without extra bookkeeping | Fails for a star | If each node has only a few children, such as in a binary tree |
| 3. Best and second best branch | The general method: also for sums, counts or the smallest value | Two rounds with different rules; the second best is easy to forget | If the question is not about the farthest node |
| 4. Two ends | One method, called three times | Works only for the largest distance; needs a proof | The answer for this problem |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If you have solved Tree Diameter, only one more search and one `max` are new. There is no root, no parent-child bookkeeping, and no special case.

**If the two ends don't come to your mind:** Approach 3 is a full answer with the same running time. It is also the more general tool. An interviewer who wants to see rerooting may ask for it directly.

**Is it optimal?** Yes. The output has n numbers, so no program can be faster than O(n).

**When another one is better in practice:** Approach 3, as soon as the question changes to the sum of the distances, the nearest leaf, or the number of farthest nodes. The two ends say nothing about these.

**Where to stop:** after three searches. It is possible to reuse arrays and save some memory, but 512 MB are allowed and only a few are used.

## 7. Interview script: code it and test it

### What I say while coding

> "`walk` is a BFS. It fills the array that I give it, and returns the last node of the queue, which is a farthest one."

> "I use `fromA` for the first walk too. Its content isn't needed later, and the second walk overwrites every entry."

> "The start gets distance 0 explicitly. In the second walk, the array still holds an old value at this place."

> "The third walk returns a node as well. I ignore it."

> "I collect all results in a `StringBuilder` and print once. 200,000 separate prints would be slow."

### Testing out loud

**A normal case, Example 2:** a = 6, b = 7. For node 5 the distances are 3 and 4, so 4. For node 1 they are 3 and 2, so 3. It prints `3 3 4 4 4 5 5`. Correct.

**Example 1:** the walk from 1 ends at 4. The walk from 4 ends at 2. `fromA` is 2 3 1 0 2, `fromB` is 1 0 2 3 3. It prints `2 3 2 3 3`. Correct.

**One node:** a = b = 1, all distances are 0. It prints `0`. Correct.

**Two nodes:** a = 2, b = 1. It prints `1 1`. Correct.

**A line of 5 nodes:** a = 5, b = 1. The pairs are 4/0, 3/1, 2/2, 1/3, 0/4. It prints `4 3 2 3 4`. Correct.

**A star with 5 nodes:** a = 2, b = 3. For the middle, both distances are 1. For the leaves 4 and 5, both are 2. It prints `1 2 2 2 2`. The leaves 4 and 5 are not ends of the way that I use, and their answers are still right. Correct.

**The edges `1 3` and `3 2`:** a = 2, b = 1. Node 3 is in the middle. It prints `2 2 1`. Correct.

**A line with 200,000 nodes:** node v has the answer max(v − 1, n − v), so the output starts with `199999`. A star with 200,000 nodes gives a 1 and then only 2s. My tests compare both with these formulas. Correct.

**Official tests:** all four approaches pass the 7 CSES tests stored with this site. They have at most 10 nodes. The large lines, stars and random trees in my own tests ran with Approaches 3 and 4. Approach 2 ran on those without a node of very high degree.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One number per node, n = 1, output format |
| By hand | 5 min | Example 2, with the farthest node of each node |
| First idea | 3 min | n searches, 10^11 steps |
| Down and up | 8 min | What the parent may answer, star, second best |
| Two ends | 8 min | Observation, then the proof with the main road |
| Code | 7 min | Reading the links, `walk`, three calls |
| Test | 5 min | Example 2, one node, star |
| Challenges and follow-ups | 6 min | Several longest ways, sums, nearest leaf |

**Where the time should go:** decide after the first idea which of the two ways you follow. If you know the diameter with two searches, go directly to the two ends, and spend the time on the proof.

**If you get stuck:**

1. Write the farthest node, not only the distance, next to each node. Then the two ends become visible.
2. If you follow down and up, draw one node with its parent and one sibling, and mark the one branch that is not allowed.
3. If your answers are too large, check whether a child gets its own branch back from the parent.

## 9. Interviewer challenges

### About the two ends

#### There can be many longest ways. Does it matter which one you find?

**What they are testing:** whether your proof depends on luck.

**How to reason:** did the proof use any special property of a and b, apart from being the ends of some longest way?

**What I say:** "No. The proof only needs that no way is longer than the one from a to b. In a star with 200,000 nodes, there are about 2 · 10^10 longest ways, one for each pair of leaves. I use one of them. A third leaf has distance 2 to both of my ends, and its true answer is 2 as well."

**Nuance:** what can change is the node, not the distance. If the interviewer asks for the farthest node with the smallest number, two ends are not enough. Then I need rerooting with pairs of distance and number.

#### Why do you need b? Isn't the distance to a enough, or the distances to a and to node 1?

**What they are testing:** whether you know what each search is for.

**How to reason:** what does a itself get as an answer? And what do nodes near a get?

**What I say:** "With a alone, node a would get 0. In Example 1 the result would be 2 3 1 0 2. With a and the start node 1, I'd get 2 3 1 2 2, which is wrong for 3, 4 and 5. Node 1 is an arbitrary node. The proof needs both ends of a longest way."

**Nuance:** if node 1 happens to be an end of a longest way, the version with a and node 1 is right. For a line that starts at node 1, this bug stays hidden.

### About the rerooting

#### In Approach 3, why are two branches enough? A node can have thousands of children.

**What they are testing:** whether you understand the question that a child asks.

**How to reason:** how many branches are excluded in one question?

**What I say:** "A child excludes exactly one branch, its own. If I remove one element from a list, the largest remaining one is the first or the second largest of the full list. So the third is never needed. If a question excluded two branches, I'd keep three."

**Nuance:** this works because the maximum depends on one branch only. For a sum, it's even easier: I take the total and subtract my own part. For operations without such a trick, there are prefix and suffix results over the children: "everything before me" and "everything after me" ([[a2-prefix-suffix|Prefix and Suffix]]).

#### What if I forget the second best, and always use the best?

**What they are testing:** whether you can predict the effect of a bug.

**How to reason:** follow the child that owns the best branch.

**What I say:** "Then this child goes up to the parent and comes back into its own subtree. The way uses one edge twice, and the number is too large. For Example 2, the output would be 3 4 4 5 5 6 5. Node 6 would get a 6, although no two nodes in the tree have a larger distance than 5."

**Nuance:** this gives a quick check for any program: the largest answer is the diameter, and the smallest one is half of it, rounded up.

## 10. Follow-up questions the interviewer might ask

**"Print the sum of the distances to all nodes, not the largest distance."**
That is [[cses-tree-distances-ii|Tree Distances II]]. The two ends don't help, and rerooting does: O(n) time and O(n) space.

**"Which node has the smallest answer?"**
The middle of the longest way, or one of the two in the middle. Follow the parents of the second walk from b, half of the way. O(n) time and O(n) space. [[nc-minimum-height-trees|Minimum Height Trees]] asks exactly this and also shows how to peel the tree from the outside.

**"The edges have lengths that are not negative."**
Add the length instead of 1, and remember the node with the largest distance during the walk, since the last node in the queue is not always the farthest one any more. The proof stays the same. O(n) time and O(n) space.

**"For each node, how far is the nearest leaf?"**
The two ends are useless here. Start one BFS with all leaves in the queue at distance 0 (a multi-source BFS). O(n) time and O(n) space.

**"Only some nodes are marked. For each node, how far is the farthest marked node?"**
The same idea with a small change: a is the marked node farthest from any start, and b is the marked node farthest from a. The answer is again the larger of the two distances. I checked this against a brute force on 3,000 small random trees. O(n) time and O(n) space.

**"How many nodes have the largest distance, for each node?"**
Rerooting with pairs (length, count). When two branches have the same length, add their counts. A child that owns a best branch now has to subtract its own count, or use the second best length if no other branch has the best one. O(n) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only downwards.** With `best[v]` alone, Example 2 gives `3 2 1 1 0 0 0` (verified). Only the root is right.
- **Looking only at siblings for the way up.** Without `up[parent]`, Example 2 gives `3 3 4 2 3 1 1` (verified). A way can go up more than one level.
- **Using node 1 as one of the two ends.** Example 2 then gives `3 2 4 2 3 3 5` (verified).
- **Adding the two distances.** `fromA + fromB` is something else: for all nodes on the longest way it is the diameter (Example 2 gives `5 5 5 5 7 5 5`, verified).
- **Thinking that Approach 2 is linear because it loops over neighbours.** That is true if each list is read once. Here, the list of the parent is read once for each child.

### Implementation mistakes

> [!MISTAKE] Losing the old best
> When a new best branch arrives, the old best must become the second best. Without this line, Example 1 gives `2 3 1 2 2` instead of `2 3 2 3 3`. Example 2 is still right by luck, because there the longest branch of each node arrives first (both verified).

- **Never updating `second` on its own.** If the `else if` branch is missing, Example 1 is right, and Example 2 gives `3 2 4 2 3 3 5` (verified). Test with both.
- **Comparing without the step to the parent.** `best[child] == best[parent]` is never true, so each child gets the best branch. Example 2 gives `3 4 4 5 5 6 5` (verified).
- **Filling `up` from the back of the order.** Then `up[parent]` is still 0 when it is read (verified: `3 3 4 2 3 1 1` for Example 2).
- **Not setting the start distance to 0.** The second walk uses an array with old values. Example 2 gives `6 5 7 4 6 5 8` (verified).
- **Printing without spaces.** Example 1 becomes `23233`, one number.

## 12. Pattern recognition

**The pattern:** an answer for every node of a tree, in linear time. Two tools: special nodes that answer for all (the ends of a longest way), or rerooting, where each node gets its result from its children and from its parent. The lesson [[a11-tree-dp|Tree DP]] shows the first half of rerooting, from the children to the parent.

**Signals in the problem statement:**

- "For each node 1, 2, …, n" together with a tree, and n around 10^5.
- The answer for one node is easy with one search.
- Neighbouring nodes have almost the same answer.
- "Maximum distance" or "farthest": think of the two ends first.

**Related problems in this list:**

- [[cses-tree-diameter|Tree Diameter]]: the largest of all these answers, and the proof for the two ends.
- [[cses-tree-distances-ii|Tree Distances II]]: sums instead of maxima, so rerooting is needed.
- [[nc-minimum-height-trees|Minimum Height Trees]]: the nodes with the smallest answer.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: joining the two deepest branches at each node.
- [[cses-tree-isomorphism-ii|Tree Isomorphism II]]: uses the middle of the tree as a root that does not depend on the numbering.

**Takeaway:** from every node of a tree, the farthest node is an end of a longest way. Find the two ends, and you know all n answers.

## 13. 60-second revision card

**Key insight:** let a and b be the ends of a longest way. The answer for v is the larger of dist(v, a) and dist(v, b).

**Invariant:** no side branch that leaves the longest way at q is longer than the way from q to a, or from q to b.

**Complexity:** O(n) time, three searches. O(n) space, no recursion.

**Code skeleton:**

```java title="Tree Distances I, compact"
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
        int[] fromA = new int[n + 1], fromB = new int[n + 1];
        int a = walk(1, n, fromA);
        int b = walk(a, n, fromA);
        walk(b, n, fromB);
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(Math.max(fromA[v], fromB[v])).append(' ');
        System.out.println(out);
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

- Three searches: find a, measure from a, measure from b.
- Reset the start distance to 0 in each walk.
- With rerooting: the owner of the best branch gets the second best.
- Reading all siblings for each child is quadratic for a star.

**What to say in one breath:** "The farthest node from anywhere is an end of a longest way, because a side branch can't be longer than the rest of that way. So I find the two ends a and b with two searches, and measure the distances from both. For each node I print the larger one. That's three BFS runs, linear time, no recursion."
