---
problemId: cses-distinct-colors
title: Distinct Colors
source: cses
sourceUrl: https://cses.fi/problemset/task/1139
difficulty: medium
patterns: [trees, small-to-large, hash-set, subtree-queries]
relatedLessons: [a2-hashing, a6-nary-trees, a8-union-find, a12-fenwick, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given a tree with n nodes. Node 1 is the root, so every other node hangs below some parent. Each node has a color, written as a number. For every node, count how many different colors appear in its **subtree**: the node itself and everything below it. Print the n counts in the order of the nodes.

**Example 1** (the CSES example)

- Input: `5`, the colors `2 3 2 2 1`, then the edges `1 2`, `1 3`, `3 4`, `3 5`
- Output: `3 1 2 1 1`
- Why: the subtree of node 3 has the nodes 3, 4, 5 with the colors 2, 2, 1. These are two different colors.

**Example 2** (an extra example, used on the whole page)

- Input: `8`, the colors `5 7 5 9 7 4 9 6`, then the edges `1 3`, `1 2`, `2 5`, `2 4`, `4 6`, `4 7`, `3 8`
- Output: `5 3 2 2 1 1 1 1`
- Why: below node 2 are the nodes 5, 4, 6, 7. Together with node 2 the colors are 7, 7, 9, 4, 9, so three different ones.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, and the nodes are numbered 1, 2, …, n. Node 1 is the root.
- 1 ≤ a, b ≤ n for each edge, and the edges form a tree.
- 1 ≤ c_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct solution is not hard to find. The interesting part is a small change that makes it fast.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw the tree of Example 2 with the colors. Write the collection of colors next to each node, starting at the bottom.
3. Say a first solution. How many steps does it need if the tree is a line of 200,000 nodes?
4. Look at your drawing again. Which colors did you write down more than once? Which of these copies could you have avoided?
5. Write a program, and test it with a line, with a star, and with a tree where all colors are equal.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The counts of the children are not enough, because two children can share a color. So what must a child tell its parent? And does the child still need this information afterwards?

> [!HINT] Hint 2: the kind of tool you need
> Keep a hash set of colors for each subtree. A parent can take over the set of one child without copying anything. Only the other sets have to be moved. Which set would you like to keep?

> [!HINT] Hint 3: almost the whole plan
> Handle the nodes so that children come before parents. When a node is finished, its set holds all colors of its subtree, and its size is the answer. Then join it with the set that the parent has so far: put the elements of the smaller set into the larger one, and let the parent keep the larger one. A color moves at most about log n times for each node.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 5 3 2 2 1 1 1 1
- [ ] A tree with one node gives 1
- [ ] A tree where all nodes have the same color gives only ones
- [ ] A line of 200,000 nodes with different colors is fast and does not crash
- [ ] I can say why the total work stays small, for every shape of the tree

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each node has a color, and for each node I count the different colors in its subtree. Does the node itself belong to its subtree?

**Interviewer:** Yes. So the smallest answer is 1.

**Me:** The edges come without a direction, right? `1 3` tells me that 1 and 3 are neighbours, and I find out who is the parent by starting at node 1.

**Interviewer:** Right.

**Me:** The colors go up to 10^9. So I can't use a color as an array index without renumbering. Only equality matters. Let me do the example by hand, from the bottom up.

```mermaid title="Example 2: node, color c, and the colors of the subtree"
flowchart TD
    N1["1: c 5 | 4 5 6 7 9"] --> N2["2: c 7 | 4 7 9"]
    N1 --> N3["3: c 5 | 5 6"]
    N2 --> N5["5: c 7 | 7"]
    N2 --> N4["4: c 9 | 4 9"]
    N4 --> N6["6: c 4 | 4"]
    N4 --> N7["7: c 9 | 9"]
    N3 --> N8["8: c 6 | 6"]
```

**Me:** Node 4 has two children with one color each, and its own color. That would make 3. But node 7 has the same color as node 4, so the answer is 2. So I can't add up the counts of the children. A child has to tell its parent *which* colors it has, not only how many.

**Interviewer:** Good. What does that cost?

**Me:** That's the main question. The color 4 of node 6 is written down at the nodes 6, 4, 2 and 1. In a deep tree, each color would be written down very often. I need a way to reuse the collections.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | About n log n steps are fine. n² is 4 · 10^10, which is too much. |
| 1 ≤ c_i ≤ 10^9 | Too large for an array index. I need a hash set, or I renumber the colors. |
| Node 1 is the root | The subtrees are fixed. I find the parents with one search from node 1. |
| Time limit 1 s | Fast input, and one output for all results. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The node itself counts | A leaf has the answer 1. |
| The edges have no direction | I store each edge in both directions and skip the way back to the parent. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A parent can have a larger number than its child | The statement promises nothing about the numbers. So I need an order from a search. |
| The tree can be one long line | The statement does not rule it out. So I avoid recursion over the tree. |
| A space after the last number is accepted | The CSES output shows numbers separated by spaces. |

### Edge cases I will keep in mind

- One node, with the largest color 10^9: the answer is 1.
- All nodes have the same color: only ones.
- A star with 4 different colors: 4 1 1 1.
- A line with repeated colors 1 2 1 2 3: 3 3 3 2 1.
- A parent with a larger number than its child: the edges `1 3` and `3 2`.
- The largest inputs: n = 200,000 as a line and as a full binary tree.

## 4. Think out loud: from first idea to best solution

> "The definition gives a first program: walk through each subtree and collect the colors in a hash set. That repeats a lot, because the subtree of a child is walked again for its parent. So the child should hand its set up. But copying a set into the parent's is expensive too, if a large set is copied again and again on a long line. The way out is small: the parent keeps the larger set and moves only the smaller one. Then a color moves at most 17 times."

A **hash set** stores each value at most once. Adding a value takes O(1) time on average, assuming the hash codes spread well (see [[a2-hashing|Hashing]]).

All programs store the tree in three arrays. Each edge a–b becomes two links, a → b and b → a, with the numbers 1, 2, 3, … `to[link]` is the node where the link leads. `head[v]` is the newest link of node v, and `next[link]` is the link of the same node before it, or 0 at the end. [[cses-subordinates|Subordinates]] explains rooted trees and subtree sizes from the beginning.

### Approach 1: Walk through every subtree (too slow)

#### What I say out loud

> "For each node, I start a search that only goes downwards. I put every color I meet into a new hash set. The size of the set is the answer."

#### Intuition

This is the definition as a program. To go only downwards, I need to know the parent of each node. One **breadth-first search** (BFS, see [[a8-bfs|BFS]]) from node 1 finds all parents: the node from which I first reach v is its parent.

#### Algorithm

1. BFS from node 1. Fill `parent`.
2. For each node `start`: put it into a queue. Take the nodes out one by one, add their colors to `seen`, and put their children into the queue. A neighbour is a child if it is not the parent.
3. The answer for `start` is the size of `seen`.

#### Why it is correct

Every node except the root has one parent, and all its other neighbours are its children. So the queue receives exactly the nodes of the subtree, each of them once. The set keeps one copy of each color.

#### Dry run

Example 2.

| Start | Nodes in the queue, in order | Different colors | Answer |
|---|---|---|---|
| 1 | 1, 2, 3, 4, 5, 8, 7, 6 | 4, 5, 6, 7, 9 | 5 |
| 2 | 2, 4, 5, 7, 6 | 4, 7, 9 | 3 |
| 3 | 3, 8 | 5, 6 | 2 |
| 4 | 4, 7, 6 | 4, 9 | 2 |
| 5 | 5 | 7 | 1 |
| 6 | 6 | 4 | 1 |
| 7 | 7 | 9 | 1 |
| 8 | 8 | 6 | 1 |

The queue uses the newest link first. So node 2 comes before node 3, although the edge `1 3` was read first. The program prints `5 3 2 2 1 1 1 1`.

#### Java code

```java title="Approach 1: walk through every subtree (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read();
        int[] color = new int[n + 1];
        for (int v = 1; v <= n; v++) color[v] = read();
        readTree(n);
        parentsFirst(n);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(colorsBelow(v, n, color)).append(' ');
        System.out.println(out);
    }

    /** Walks through the whole subtree of start and collects its colors. */
    static int colorsBelow(int start, int n, int[] color) {
        Set<Integer> seen = new HashSet<>();
        int[] queue = new int[n];
        int count = 0;
        queue[count++] = start;
        for (int i = 0; i < count; i++) {
            int node = queue[i];
            seen.add(color[node]);
            for (int link = head[node]; link != 0; link = next[link]) {
                if (to[link] != parent[node]) queue[count++] = to[link];        // only downwards
            }
        }
        return seen.size();
    }

    /** The nodes in BFS order from node 1: every parent stands before its children. Fills parent. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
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

**O(n²) expected in the worst case.** One search takes as many steps as the subtree has nodes. In a line, the sizes are n, n − 1, …, 1, which makes n(n + 1)/2, about 2 · 10^10 for n = 200,000. In addition, this program creates a queue with n places for every node, which alone costs n² steps.

"Expected" refers to the hash set.

#### Space complexity

**O(n)** at any moment: the links, the parents, one queue and one set.

#### The bridge to the next approach

> "The walk for node 2 visits the subtree of node 4 again, although the walk for node 4 has already collected its colors. If I handle the children first and keep their sets, the parent can use them. It only has to add its own color. After that, nobody asks for the child's set again, because the child has exactly one parent."

### Approach 2: Pour every set into the parent's set (too slow for deep trees)

#### What I say out loud

> "I go through the nodes from the bottom to the top. Each node has a set. When a node is finished, I write down the size of its set, and pour all its colors into the set of its parent."

#### Intuition

The order is important: a node may be finished only after all its children. The BFS gives a list in which every parent stands before its children. Read backwards, all children come before their parents. So one loop is enough, and no recursion is needed.

```text
node 4 has color 9

   set of 6 {4} ----+
                    +---> {4, 9} + own color 9 ---> {4, 9}: answer 2
   set of 7 {9} ----+
                                 |
                                 v
                       poured into the set of node 2
```

Notice that the color 9 arrives twice, once from node 7 and once from node 4 itself. The set keeps one copy. This is what a plain number could not do.

#### Algorithm

1. BFS from node 1 for `order` and `parent`.
2. Go through `order` backwards. Take the set of the node, or a new one if no child has filled it. Add the node's own color.
3. The size of the set is the answer for this node.
4. Add all elements to the parent's set. Forget the node's own set.

#### Why it is correct

**Invariant:** when it is a node's turn, its set contains exactly the colors of all nodes strictly below it.

- All children stand after the node in the BFS order, so in the backward loop they are finished before.
- Each child has poured in all colors of its own subtree. The subtrees of the children, together, are all nodes strictly below.
- With its own color, the set is complete, and its size is the number of different colors.

The root pours its set into place 0. This place belongs to no node, and nobody reads it.

#### Dry run

Example 2. The BFS order is 1, 2, 3, 4, 5, 8, 7, 6.

| Node | Own color | Set after adding it | Answer | Poured into | Colors moved |
|---|---|---|---|---|---|
| 6 | 4 | {4} | 1 | 4 | 1 |
| 7 | 9 | {9} | 1 | 4 | 1 |
| 8 | 6 | {6} | 1 | 3 | 1 |
| 5 | 7 | {7} | 1 | 2 | 1 |
| 4 | 9 | {4, 9} | 2 | 2 | 2 |
| 3 | 5 | {5, 6} | 2 | 1 | 2 |
| 2 | 7 | {4, 7, 9} | 3 | 1 | 3 |
| 1 | 5 | {4, 5, 6, 7, 9} | 5 | | |

That makes 11 moved colors. It prints `5 3 2 2 1 1 1 1`.

#### Java code

```java title="Approach 2: pour every set into the parent's (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read();
        int[] color = new int[n + 1];
        for (int v = 1; v <= n; v++) color[v] = read();
        readTree(n);
        int[] order = parentsFirst(n);

        int[] answer = new int[n + 1];
        List<Set<Integer>> sets = new ArrayList<>(Collections.nCopies(n + 1, null));
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int node = order[i];
            Set<Integer> mine = sets.get(node);             // what the children have poured in
            if (mine == null) mine = new HashSet<>();       // a leaf
            mine.add(color[node]);
            answer[node] = mine.size();
            pourIntoParent(sets, mine, parent[node]);
            sets.set(node, null);                           // not needed any more
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(answer[v]).append(' ');
        System.out.println(out);
    }

    /** Adds every color of a child's set to the set of its parent. */
    static void pourIntoParent(List<Set<Integer>> sets, Set<Integer> mine, int up) {
        if (sets.get(up) == null) sets.set(up, new HashSet<>());
        sets.get(up).addAll(mine);
    }

    /** The nodes in BFS order from node 1: every parent stands before its children. Fills parent. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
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

**O(n · h) expected**, where h is the depth of the tree. A color can be moved once for each step from its node to the root. For a balanced tree this is fast: for a full binary tree with n = 200,000 and different colors, I counted 3,137,875 moved colors.

For a line, h is n − 1. If all colors differ, the moves are 1 + 2 + … + (n − 1) = 19,999,900,000. So the worst case is **O(n²)** again.

#### Space complexity

**O(n)**. A child's set is dropped after it was poured. So at any moment, all living sets together contain at most one entry for each finished node.

#### The bridge to the next approach

> "Look at a line. A node has one child, and the child has a large set. I create a new set for the parent and copy everything, to add a single color. Then I throw the old set away. That's a waste: the parent could take the child's set itself. With two children, I can take over only one of the two sets and must move the other. Moving costs as much as the set has elements. So I take over the larger one and move the smaller one."

### Approach 3: Merge the smaller set into the larger one (recommended)

#### What I say out loud

> "The parent keeps the largest set it gets, without copying. Whenever two sets meet, I put the elements of the smaller one into the larger one. The number of moves is at most the size of the smaller side. A node on the smaller side is then in a group at least twice as large. That can happen at most 17 times, since 2^18 is more than 200,000."

#### Intuition

This technique is called **small-to-large merging**. The program changes in one place only: the method that joins a set with the parent's.

```text
parent has {7}              child brings {4, 9}

pour the child's set:       4 and 9 move          2 moves
keep the larger one:        only 7 moves          1 move
                            {4, 9, 7} is now the parent's set
```

Notice that the parent does not care which object it holds. Only the content of the set matters. So the two sets may change their roles.

**Why does this small change help so much?** Count for each node how often it is on the smaller side of a merge. I look at the nodes behind the two sets: the nodes whose colors were collected.

```text
smaller group: s nodes          larger group: at least s nodes
             \                   /
              one group with at least 2 * s nodes
```

A node starts in a group of 1. Each time it is on the smaller side, its group at least doubles. A group never has more than n nodes. For n = 200,000, that is at most 17 times.

#### Algorithm

1. BFS order, backward loop, own color, answer: as in Approach 2.
2. Join the set with the parent's:
   - The parent has no set yet: hand the set over.
   - The parent's set is at least as large: add the child's colors to it.
   - Otherwise: add the parent's colors to the child's set, and make it the parent's set.

#### Why it is correct

**The answers.** The union of two sets is the same, no matter which one is poured into the other. So after each merge the parent has the same colors as in Approach 2, and the invariant from there still holds. The size is read before the set is handed over. This matters: afterwards, the same set object belongs to the parent and grows.

**The number of moves.** Let two sets S and L meet, collected from s and t nodes. The program moves the smaller number of colors. A set never has more colors than nodes, so this number is at most s and also at most t. So it is at most the size of the smaller node group. I charge one move to each node of this group. As shown above, a node is charged at most log₂ n times. All merges together move at most n · log₂ n colors.

**The 30-second version to say to the interviewer:**

> "Each subtree has a hash set of its colors, and children are finished before their parents. When two sets meet, I move the smaller one into the larger one. The moves are at most the number of nodes on the smaller side, and for these nodes the group at least doubles. A group can double at most 17 times. So all merges together cost at most n log n set operations, for every shape of the tree. The answer of a node is the size of its set, and I read it before I hand the set up."

#### Dry run

Example 2.

| Node | Set after its own color | Answer | The parent's set so far | What happens | Moves |
|---|---|---|---|---|---|
| 6 | {4} | 1 | 4: none | hand over | 0 |
| 7 | {9} | 1 | 4: {4} | equal size: 9 moves into {4} | 1 |
| 8 | {6} | 1 | 3: none | hand over | 0 |
| 5 | {7} | 1 | 2: none | hand over | 0 |
| 4 | {4, 9} | 2 | 2: {7} | **swap roles**: 7 moves into {4, 9} | 1 |
| 3 | {5, 6} | 2 | 1: none | hand over | 0 |
| 2 | {4, 7, 9} | 3 | 1: {5, 6} | **swap roles**: 5 and 6 move into {4, 7, 9} | 2 |
| 1 | {4, 5, 6, 7, 9} | 5 | | the end | |

There are 4 moves instead of 11. It prints `5 3 2 2 1 1 1 1`.

#### Java code

```java title="Approach 3: merge the smaller set into the larger one (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read();
        int[] color = new int[n + 1];
        for (int v = 1; v <= n; v++) color[v] = read();
        readTree(n);
        int[] order = parentsFirst(n);

        int[] answer = new int[n + 1];
        List<Set<Integer>> sets = new ArrayList<>(Collections.nCopies(n + 1, null));
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            int node = order[i];
            Set<Integer> mine = sets.get(node);             // the merged sets of the children
            if (mine == null) mine = new HashSet<>();       // a leaf
            mine.add(color[node]);
            answer[node] = mine.size();
            mergeIntoParent(sets, mine, parent[node]);
            sets.set(node, null);                           // not needed any more
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(answer[v]).append(' ');
        System.out.println(out);
    }

    /** Merges a child's set into the set of its parent. Only the smaller set is moved. */
    static void mergeIntoParent(List<Set<Integer>> sets, Set<Integer> mine, int up) {
        Set<Integer> other = sets.get(up);
        if (other == null) {
            sets.set(up, mine);                             // the first child hands its set over
        } else if (other.size() >= mine.size()) {
            other.addAll(mine);
        } else {
            mine.addAll(other);
            sets.set(up, mine);                             // the larger set becomes the parent's set
        }
    }

    /** The nodes in BFS order from node 1: every parent stands before its children. Fills parent. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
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

**O(n log n) expected**, assuming the hash codes spread well. There are n insertions for the nodes' own colors, and at most n · log₂ n moves. For n = 200,000 the bound is about 3.5 million moves. I counted them for trees with 200,000 different colors:

| Tree | Moves in Approach 2 | Moves in Approach 3 |
|---|---|---|
| line | 19,999,900,000 (by formula) | 0 |
| caterpillar (a line, each node with one leaf) | 10,000,099,999 (by formula) | 99,999 |
| star | 199,999 | 199,998 |
| full binary tree | 3,137,875 | 1,530,054 |
| random parents | 2,147,863 | 881,216 |

Notice where the work is. The line, the worst tree before, now costs nothing. The full binary tree costs most in this list, because its two sides are always about equal. It took about 0.27 s on my laptop, with JDK 17 and the start of Java included. All other trees in the list were faster.

#### Space complexity

**O(n)**. At any moment, the living sets contain at most n colors together. A `HashSet` needs several times more memory than an `int` array, since every entry is an object. With a limit of 512 MB, that is no problem here. The arrays for the tree need about 5n places. There is no recursion.

#### The bridge to the next approach

> "This is what I'd hand in. Two things can be said against it: the bound relies on hashing, and the sets need objects. There are two other views on the problem. One turns subtrees into stretches of an array and needs only `int` arrays. The other one asks where a color would be counted twice, and subtracts it exactly there."

### Alternative: Depth-first positions and a Fenwick tree (no hashing)

#### What I say out loud

> "I number the nodes in depth-first order. Then every subtree is a stretch of positions without gaps. The question becomes: how many different values are in the stretch from l to r? I go from right to left and mark, for each color, only its leftmost position so far. Then the number of marks up to r is the answer."

#### Intuition

In a **depth-first order**, a node is followed by all nodes of its subtree. So the subtree of v is the stretch from `p` to `p + size[v] - 1`, where p is the position of v. [[cses-subtree-queries|Subtree Queries]] teaches this step.

```text
position    1   2   3   4   5   6   7   8
node        1   2   4   7   6   5   3   8
color       5   7   9   9   4   7   5   6
                |_______________|              subtree of 2: 2..6
                    |_______|                  subtree of 4: 3..5
```

Now look at position 3. From here to the right, the colors are 9, 9, 4, 7, 5, 6. I mark the first 9, the 4, the 7, the 5 and the 6, but not the second 9.

```text
position    3   4   5   6   7   8
color       9   9   4   7   5   6
mark        x   .   x   x   x   x
            |_______|
             2 marks: the answer for node 4
```

A color appears in the stretch exactly if its leftmost mark is not behind the end. So I count marks, and no color counts twice.

The marks change, and I must count them up to a position. A **[[a12-fenwick|Fenwick tree]]** does both in O(log n). It is an array in which place p stores the sum of the last `p & -p` positions up to p. `p & -p` is the lowest one-bit of p.

#### Algorithm

1. BFS order and parents. Sizes with a backward loop.
2. Positions without recursion: go forwards through the BFS order. Each node gets the next free position of its parent, and reserves as many positions as its subtree has nodes.
3. Sort a copy of the colors. The place that `binarySearch` finds is the new number of a color, from 0 to n.
4. Go through the positions from n down to 1. If the color of the node already has a mark, remove it. Set a mark at the current position. The answer is the number of marks up to `p + size - 1`.

#### Why it is correct

- **Positions:** a node reserves one stretch, and its children divide the rest of this stretch among them. So each subtree is one stretch.
- **Color numbers:** `binarySearch` may find any of several equal entries. But it runs in the same way for the same color, so equal colors get the same number, and different colors get different ones.
- **Counting. Invariant:** after the step for p, there is a mark at each position from p on that is the leftmost one of its color, and nowhere else. A color of the stretch p..r has its leftmost position inside the stretch, so it has one mark there. A color that is not in the stretch has its mark behind r or no mark at all.

#### Dry run

Example 2.

| p | Node | Color | Mark removed | Marks after | End of the subtree | Answer |
|---|---|---|---|---|---|---|
| 8 | 8 | 6 | | 8 | 8 | 1 |
| 7 | 3 | 5 | | 7, 8 | 8 | 2 |
| 6 | 5 | 7 | | 6, 7, 8 | 6 | 1 |
| 5 | 6 | 4 | | 5, 6, 7, 8 | 5 | 1 |
| 4 | 7 | 9 | | 4, 5, 6, 7, 8 | 4 | 1 |
| 3 | 4 | 9 | 4 | 3, 5, 6, 7, 8 | 5 | 2 |
| 2 | 2 | 7 | 6 | 2, 3, 5, 7, 8 | 6 | 3 |
| 1 | 1 | 5 | 7 | 1, 2, 3, 5, 8 | 8 | 5 |

The answers belong to the nodes in the second column. In the order of the nodes, the program prints `5 3 2 2 1 1 1 1`.

#### Java code

```java title="Alternative: depth-first positions and a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, size;                              // size[v] = nodes in the subtree of v

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read();
        int[] color = new int[n + 1];
        for (int v = 1; v <= n; v++) color[v] = read();
        readTree(n);
        int[] at = depthFirst(n);

        int[] sorted = color.clone();
        Arrays.sort(sorted);                                // gives every color a number from 0 to n
        int[] first = new int[n + 1];                       // first[c] = leftmost known position of color c
        int[] marks = new int[n + 1];                       // Fenwick tree: 1 at each of these positions
        int[] answer = new int[n + 1];
        for (int p = n; p >= 1; p--) {                      // from right to left
            int node = at[p];
            int c = Arrays.binarySearch(sorted, color[node]);
            if (first[c] != 0) add(marks, first[c], -1);    // no longer the leftmost one
            first[c] = p;
            add(marks, p, 1);
            answer[node] = countUpTo(marks, p + size[node] - 1);
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(answer[v]).append(' ');
        System.out.println(out);
    }

    static void add(int[] marks, int p, int change) {
        for (; p < marks.length; p += p & -p) marks[p] += change;
    }

    /** The number of marks at the positions 1..p. */
    static int countUpTo(int[] marks, int p) {
        int sum = 0;
        for (; p > 0; p -= p & -p) sum += marks[p];
        return sum;
    }

    /** Depth-first positions without recursion: a node, then the subtrees of its children one by one. */
    static int[] depthFirst(int n) {
        int[] order = parentsFirst(n);
        size = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            size[order[i]]++;                               // the node itself
            size[parent[order[i]]] += size[order[i]];
        }
        int[] at = new int[n + 1];                          // at[p] = the node at position p, p = 1..n
        int[] free = new int[n + 1];                        // free[v] = next free position below v
        free[0] = 1;
        for (int node : order) {                            // parents before children
            int place = free[parent[node]];
            free[parent[node]] += size[node];               // the whole subtree is reserved
            at[place] = node;
            free[node] = place + 1;
        }
        return at;
    }

    /** The nodes in BFS order from node 1: every parent stands before its children. Fills parent. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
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

**O(n log n)**: the sort, n binary searches, at most 2n changes and n counts in the Fenwick tree, each with at most 18 steps. There is no hashing. The remaining caveat is `Arrays.sort` for `int` values. The documentation of current Java versions names O(n log n) for all inputs.

#### Space complexity

**O(n)**: the links and ten `int` arrays with one place per node. For n = 200,000 that is about 12 MB, without any objects per node.

#### The bridge to the next approach

> "The Fenwick tree is only needed because marks move. Can I say once and for all where each color is counted twice? Two nodes of the same color are both below their lowest common ancestor. There, and at every node above, one of the two is too many."

### Alternative: Subtract one where two equal colors meet (almost linear)

#### What I say out loud

> "Each node gives plus one to every node above it. Two neighbours of the same color in depth-first order meet at their lowest common ancestor. There I give minus one. Then the sum over a subtree is the number of different colors."

#### Intuition

The **lowest common ancestor** of two nodes is the lowest node that has both in its subtree ([[cses-company-queries-ii|Company Queries II]]). The idea of writing small numbers into single nodes, and adding them up over subtrees at the end, comes from [[cses-counting-paths|Counting Paths]].

In Example 2, there are three pairs of equal colors:

```text
color 9: nodes 4, 7    meet at 4        -1 at node 4
color 7: nodes 2, 5    meet at 2        -1 at node 2
color 5: nodes 1, 3    meet at 1        -1 at node 1

node            1    2    3    4    5    6    7    8
+1 for itself   1    1    1    1    1    1    1    1
-1 for a pair  -1   -1    .   -1    .    .    .    .
sum below       5    3    2    2    1    1    1    1
```

Here, the upper node of each pair is the meeting point itself. In general it can be a third node: two leaves of the same color, in different branches, meet at the node where the branches split.

**Finding the meeting node.** I go through the nodes in depth-first order. A node is **open** as long as I am still inside its subtree. The open nodes are the current node and everything above it. When I leave a subtree, its node becomes finished, and I let it point to its parent. From an earlier node u, I follow these pointers until I reach an open node. This is the lowest node above u that also has the current node below it. The pointers are a **[[a8-union-find|union-find]]** structure, and shortening the ways keeps them fast.

#### Algorithm

1. Compute the depth-first positions as in the first alternative.
2. For each node in this order: let the nodes that were left point to their parents. Give the node +1.
3. If its color was seen before at node `before`: find the open node above `before`, and give it −1. Remember the current node as the last one of its color.
4. Go backwards through the positions, and add each value to the parent.

#### Why it is correct

Look at a subtree and one color that appears k ≥ 1 times in it. In depth-first order, the subtree is one stretch. So its k nodes of this color follow each other in the list of all nodes with this color. They form k − 1 neighbouring pairs, and each of these pairs meets inside the subtree. A pair with one node outside of the subtree meets strictly above it. So the subtree gets k from the nodes and −(k − 1) from the pairs, which makes 1. A color that does not appear gives 0.

#### Dry run

Example 2, in depth-first order.

| p | Node | Nodes finished before it | Color | Node `before` | Meeting node |
|---|---|---|---|---|---|
| 1 | 1 | | 5 | | |
| 2 | 2 | | 7 | | |
| 3 | 4 | | 9 | | |
| 4 | 7 | | 9 | 4 | 4, still open |
| 5 | 6 | 7 | 4 | | |
| 6 | 5 | 6, 4 | 7 | 2 | 2, still open |
| 7 | 3 | 5, 2 | 5 | 1 | 1, still open |
| 8 | 8 | | 6 | | |

The values are then 0, 0, 1, 0, 1, 1, 1, 1 for the nodes 1 to 8. The backward loop adds them up: node 4 gets 0 + 1 + 1 = 2, node 2 gets 0 + 1 + 2 = 3, node 3 gets 1 + 1 = 2, and node 1 gets 0 + 3 + 2 = 5. It prints `5 3 2 2 1 1 1 1`.

#### Java code

```java title="Alternative: subtract one where two equal colors meet"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static StreamTokenizer in;
    static int[] head, next, to;                            // links of v: head[v], next[head[v]], ..., 0
    static int[] parent, size;                              // size[v] = nodes in the subtree of v

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read();
        int[] color = new int[n + 1];
        for (int v = 1; v <= n; v++) color[v] = read();
        readTree(n);
        int[] at = depthFirst(n);

        int[] answer = new int[n + 1];
        int[] group = new int[n + 1];                       // finished nodes point upwards, open ones to themselves
        Map<Integer, Integer> last = new HashMap<>();       // color -> its last node so far
        for (int p = 1; p <= n; p++) {
            int node = at[p];
            for (int v = at[p - 1]; v != parent[node]; v = parent[v]) group[v] = parent[v];     // finished
            group[node] = node;
            answer[node]++;
            Integer before = last.put(color[node], node);
            if (before != null) answer[find(group, before)]--;                  // where the two ways meet
        }
        for (int p = n; p > 1; p--) answer[parent[at[p]]] += answer[at[p]];     // subtree sums

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(answer[v]).append(' ');
        System.out.println(out);
    }

    /** The nearest node above v (or v itself) that is still open. */
    static int find(int[] group, int v) {
        while (group[v] != v) {
            group[v] = group[group[v]];                     // shortens the way for the next time
            v = group[v];
        }
        return v;
    }

    /** Depth-first positions without recursion: a node, then the subtrees of its children one by one. */
    static int[] depthFirst(int n) {
        int[] order = parentsFirst(n);
        size = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {                  // children before parents
            size[order[i]]++;                               // the node itself
            size[parent[order[i]]] += size[order[i]];
        }
        int[] at = new int[n + 1];                          // at[p] = the node at position p, p = 1..n
        int[] free = new int[n + 1];                        // free[v] = next free position below v
        free[0] = 1;
        for (int node : order) {                            // parents before children
            int place = free[parent[node]];
            free[parent[node]] += size[node];               // the whole subtree is reserved
            at[place] = node;
            free[node] = place + 1;
        }
        return at;
    }

    /** The nodes in BFS order from node 1: every parent stands before its children. Fills parent. */
    static int[] parentsFirst(int n) {
        parent = new int[n + 1];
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

**O(n log n) expected in the worst case, and close to linear in practice.** Every node becomes finished at most once. There are at most n calls of `find`. With shortened ways but without joining by size, one call costs O(log n) on average over all calls. The hash map adds O(1) expected for each node.

#### Space complexity

**O(n)** for the arrays and for one map with at most n colors.

## 5. Comparison table

n = number of nodes, h = depth of the tree (up to n − 1). "Expected" assumes that the hash codes spread well. The worst case in the table is over all shapes of the tree, with the same assumption about hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk through every subtree | O(n²) in this program | O(n²) | O(n) |
| 2. Pour every set into the parent's | O(n · h) | O(n²), for a line | O(n) |
| 3. Merge the smaller set into the larger one | O(n log n) | O(n log n) | O(n), with objects |
| Alternative: positions and a Fenwick tree | O(n log n) | O(n log n), without any hashing | O(n), only `int` arrays |
| Alternative: subtract one where equal colors meet | close to O(n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk through every subtree | The definition as a program | About 2 · 10^10 steps for a line | As a reference in tests |
| 2. Pour every set | Short; fine for trees that are not deep | Copies a large set again and again on a line | As a step on the way to Approach 3 |
| 3. Smaller into larger | Two more lines than Approach 2; works for many other questions about subtrees | Many objects; relies on hashing | The answer in an interview |
| Alternative: Fenwick tree | Little memory; no hashing; also answers stretches of an array | Three ideas at once: positions, marks, Fenwick tree | If hashing is not wanted, or if the input is an array |
| Alternative: subtract at the meeting node | The least work | The hardest one to find and to prove; only for counting different values | If n is much larger, or if the interviewer asks for less than n log n |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It grows out of the natural Approach 2 with one small change, and the argument for its speed fits into three sentences.

**Is it optimal?** Any program must read n colors, so O(n) is a lower bound. Approach 3 is a factor log n above it, at most 17 here. The last alternative comes close to linear time.

**When another one is better in practice:** both alternatives were a bit faster in my tests on the full binary tree (about 0.12 s and 0.14 s, against 0.27 s) and need less memory. For n = 200,000 this makes no difference for the result. But the merged sets are more flexible. They still work if the question is about the most frequent color, or about colors that appear at least three times.

**Where to stop:** after Approach 3 and its proof. Offer the Fenwick solution in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "First the BFS. It gives me the parents and an order with every parent before its children. I go through it backwards."

> "`sets` is a list with one place per node. A place is `null` until the first child hands something over."

> "I add the own color, and then I read the size at once. After the merge, this object may belong to the parent."

> "In the merge there are three cases: no set yet, the parent's set is at least as large, or the child's set is larger. In the third case I must store the child's set as the parent's set."

> "The root merges into place 0. That's harmless, and it saves a special case."

### Testing out loud

**A normal case, Example 2:** node 4 gets {4} from node 6 and moves the 9 of node 7 into it. Its own 9 is already there: 2. Node 2 has {7} from node 5. The set {4, 9} is larger, so 7 moves: 3. Node 1 has {5, 6} from node 3 and gets {4, 7, 9}: 5. It prints `5 3 2 2 1 1 1 1`. Correct.

**Example 1:** node 4 hands {2} to node 3, and the 1 of node 5 moves into it. The own color 2 is known: 2. Node 2 hands {3} to node 1. The set {1, 2} is larger, so 3 moves into it, and the own color 2 is known: 3. It prints `3 1 2 1 1`. Correct.

**One node with the color 10^9:** the set is {1000000000}. It prints `1`. Correct.

**Four nodes of the color 7 in a star:** each leaf has {7}. The merges change nothing, since 7 is already there. It prints `1 1 1 1`. Correct.

**A star with the colors 1, 2, 3, 4:** node 1 gets {2}, then 3 and 4, then its own 1. It prints `4 1 1 1`. Correct.

**A line with the colors 1, 2, 1, 2, 3:** one set wanders up: {3}, {2, 3}, {1, 2, 3}, and then nothing new. It prints `3 3 3 2 1`. Correct.

**The edges `1 3` and `3 2`, the colors 1, 2, 3:** the BFS order is 1, 3, 2, so node 2 comes first in the backward loop. The sets are {2}, {2, 3}, {1, 2, 3}. It prints `3 1 2`. Correct.

**The largest inputs:** for a line with 200,000 different colors, the answers are the subtree sizes, and there is not a single move. For the full binary tree, there are about 1.5 million moves. My tests compare lines, stars, binary trees and random trees with a reference that climbs up from each node, one color after the other. Correct.

**Official tests:** all programs on this page pass the 7 CSES tests stored with this site. They have at most 10 nodes, so they say nothing about speed. My own tests cover that.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The node itself counts, edges without direction, colors up to 10^9 |
| By hand | 4 min | Collections of colors from the bottom up, why counts are not enough |
| First ideas | 6 min | Walk for every node; pour the sets up; the line as the bad case |
| Smaller into larger | 7 min | Keep the larger set, the doubling argument |
| Code | 9 min | Links, BFS order, backward loop, merge |
| Test | 5 min | Example 2, one node, equal colors, a line |
| Challenges and follow-ups | 9 min | The proof with equal colors, hashing, other questions |
| Reserve | 2 min | |

**Where the time should go:** into the doubling argument. Without it, the change looks like a small improvement, and the interviewer will ask why it is enough.

**If you get stuck:**

1. Write the sets next to the nodes of a line, and mark what is copied. The waste is visible at once.
2. If you can't see the bound, take the two extreme trees. On a line, one side has a single color. In a full binary tree, both sides are equal, but there are only 17 levels.
3. If the merge gets confusing, write Approach 2 first. It is correct, and only one method has to change.

## 9. Interviewer challenges

### About the idea

#### You say that the set doubles with each move. But with equal colors it doesn't. Is your bound still right?

**What they are testing:** whether your proof covers repeated colors.

**How to reason:** find something that really doubles, and compare the moves with it.

**What I say:** "Right, the set itself may not grow at all. If both sides have the same ten colors, I move ten and the size stays ten. So I don't count set sizes, I count nodes. The number of colors that I move is at most the number of nodes behind either of the two sets. So it's at most the smaller number of nodes. And the groups of nodes never overlap, so for these nodes the group really doubles."

**Nuance:** the program compares the sizes of the sets, not the numbers of nodes. The larger set can belong to the smaller group. The bound holds anyway, because the smaller set has at most as many colors as either group has nodes.

#### Why can't you add up the answers of the children?

**What they are testing:** whether you see why the problem is harder than counting nodes.

**How to reason:** when is the number of different values of a union equal to the sum of the numbers?

**What I say:** "Only if no color appears on two sides. If I add the counts of the children and 1 for the node, I get the sizes of the subtrees: 8 5 2 3 1 1 1 1 in my example, instead of 5 3 2 2 1 1 1 1. The difference is exactly the number of repetitions. The last alternative on this page follows this thought: it subtracts each repetition at the node where it appears first."

**Nuance:** adding does work for questions where each node counts for itself, for example in [[cses-subordinates|Subordinates]].

### About the code

#### Several places in your list may refer to the same set object. Is that dangerous?

**What they are testing:** whether you know what is shared and when it changes.

**How to reason:** who can still read the object after it was handed over?

**What I say:** "I hand the object over, not a copy. After that, the child must not use it. That's why I read the size before the merge, and then set the child's place to null. If I kept the sets and read all sizes at the end, I'd get wrong answers. In my example that prints 5 5 2 5 1 5 1 2."

**Nuance:** if someone needs the finished set of every subtree afterwards, this method can't give it without copies, and copies can have 2 · 10^10 entries in total.

#### What if someone chooses the colors so that they collide in the hash set?

**What they are testing:** whether you know the difference between expected and guaranteed.

**How to reason:** what does one operation cost in a crowded bucket, and is there a way without hashing?

**What I say:** "The O(1) per operation is an average, assuming that the hash codes spread well. Bad colors could make some buckets long. If that is a concern, I use the solution with the Fenwick tree, which has no hashing at all. Or I give the colors new numbers in a random order, so that nobody can prepare bad ones."

**Nuance:** current Java versions turn a very full bucket into a balanced tree, so an operation there takes about O(log n) for `Integer` keys. That is how the implementation behaves, not a promise of the interface.

## 10. Follow-up questions the interviewer might ask

**"For each node, print how often its most frequent color appears in the subtree."**
Use a hash map from color to count instead of a set, and keep the best count next to it. Merge the smaller map into the larger one by adding the counts, and update the best count after each addition. The best count of the larger map stays valid, since counts only grow. O(n log n) expected time, O(n) space.

**"Count only the colors that appear at least k times in the subtree."**
Again maps with counts. Next to each map, keep the number of colors that have reached k. When an addition lifts a color from below k to at least k, increase this number. O(n log n) expected time, O(n) space.

**"There are at most 60 different colors."**
Give each color one bit of a `long`. The set of a subtree is then a single number, and merging is a bitwise OR. The answer is `Long.bitCount`. O(n) time after renumbering, O(n) space. My tests with few colors are of this kind.

**"Count the different colors on the way from the root to each node."**
Go through the tree in depth-first order with one array of counts per color number. Entering a node adds 1 to its color, leaving it subtracts 1. A counter of colors with a count above 0 is the answer. O(n) time after renumbering, O(n) space. Use an explicit stack because of deep trees.

**"The colors change between the questions."**
Use the idea of the last alternative. For each color, keep the depth-first positions of its nodes in an ordered set. If one node changes its color, only a few neighbouring pairs change, so only a few values +1 and −1 move. With a Fenwick tree over the positions, a subtree sum takes O(log n). Finding a meeting node takes O(log n) with jump tables. So each change and each question costs O(log n), with O(n log n) space for the tables.

**"No tree, but an array: how many different values are between l and r?"**
That is the first alternative without the tree. Sort the questions by l and answer them from right to left. O((n + q) log n) time and O(n + q) space. It is the problem [[cses-distinct-values-queries|Distinct Values Queries]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding the counts of the children.** Example 2 gives `8 5 2 3 1 1 1 1`, the subtree sizes (verified).
- **Taking Approach 2 for fast enough.** It is fast for random trees, so a random test does not show the problem. A line with different colors does.
- **Thinking that handing over the first child's set is enough.** If the large set comes second, it is poured into a small one. A line where each node has one more leaf can then cost n² again. The comparison of the sizes is needed.
- **Proving the bound with set sizes.** Sets with equal colors don't double. Count the nodes behind them.

### Implementation mistakes

> [!MISTAKE] Reading the size too late
> If the sets are kept and all sizes are read at the end, Example 2 gives `5 5 2 5 1 5 1 2` (verified). A set that was handed over belongs to the parent and keeps growing.

- **Forgetting to store the larger set as the parent's set.** After `mine.addAll(other)`, the parent still refers to the small set. Example 2 gives `3 1 2 2 1 1 1 1` (verified).
- **Adding the own color after reading the size.** Then the leaves get 0. Example 1 gives `3 0 2 0 0` (verified).
- **Looping over the node numbers from n down to 1.** With the edges `1 3` and `3 2`, node 3 is handled before its child 2. The output is `2 1 1` instead of `3 1 2` (verified). Both examples hide this mistake.
- **An array with the color as index.** A `boolean` array with 10^9 places needs about 1 GB.
- **Recursion.** A recursive version ran a line of 10,000 nodes on my laptop with JDK 17 and default settings, and ended with a `StackOverflowError` for 15,000. The limit depends on the settings, but 200,000 is far beyond it.
- **In the Fenwick solution: not removing the old mark.** Then every node counts, and Example 2 gives `8 5 2 3 1 1 1 1` (verified).
- **In the last alternative: subtracting at the parent of the second node.** Both examples are still right. For the colors `1 2 3 9 9` and the edges `1 2`, `1 3`, `2 4`, `3 5`, it prints `4 1 2 1 1` instead of `4 2 2 1 1` (verified).

## 12. Pattern recognition

**The pattern:** small-to-large merging. Each group has a collection. When two groups join, move the smaller collection into the larger one.

**Signals in the problem statement:**

- "For each node, …" about the whole subtree, where a single number from each child is not enough.
- The information of the children can be thrown away after the merge.
- Different values, most frequent values, or counts per value in a subtree.
- Groups that only grow together and never split.

**Related problems in this list:**

- [[cses-subtree-queries|Subtree Queries]]: subtrees as stretches of an array, the base of the first alternative.
- [[cses-counting-paths|Counting Paths]]: small numbers at single nodes, added up over subtrees, the base of the second one.
- [[cses-fixed-length-paths-i|Fixed-Length Paths I]]: collections per subtree again, where the deeper child keeps its own.
- [[cses-path-queries-ii|Path Queries II]]: the same doubling argument for the steps over light edges.
- [[cses-distinct-values-queries|Distinct Values Queries]]: the same question on an array.
- [[cses-road-construction|Road Construction]]: joining groups by size, the same idea in a union-find structure.

**Takeaway:** never copy the large side. If only the smaller side moves, each element moves at most log n times.

## 13. 60-second revision card

**Key insight:** a child can hand its set of colors to its parent without copying. When two sets meet, move the smaller one into the larger one.

**Invariant:** when it is a node's turn, its set contains exactly the colors of all nodes strictly below it.

**Complexity:** O(n log n) expected time, O(n) space, no recursion.

**Code skeleton:**

```java title="Distinct Colors, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Main {
    static StreamTokenizer in;

    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), links = 0, count = 0;
        int[] color = new int[n + 1], head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int v = 1; v <= n; v++) color[v] = read();
        for (int i = 1; i < n; i++) {
            int a = read(), b = read();
            to[++links] = b; next[links] = head[a]; head[a] = links;
            to[++links] = a; next[links] = head[b]; head[b] = links;
        }
        int[] order = new int[n], parent = new int[n + 1], answer = new int[n + 1];
        order[count++] = 1;
        for (int i = 0; i < count; i++) {
            for (int link = head[order[i]]; link != 0; link = next[link]) {
                if (to[link] == parent[order[i]]) continue;
                parent[to[link]] = order[i];
                order[count++] = to[link];
            }
        }
        List<Set<Integer>> sets = new ArrayList<>(Collections.nCopies(n + 1, null));
        for (int i = n - 1; i >= 0; i--) {
            int node = order[i], up = parent[node];
            Set<Integer> large = sets.get(node) == null ? new HashSet<>() : sets.get(node);
            large.add(color[node]);
            answer[node] = large.size();                    // before the set is handed over
            Set<Integer> small = sets.get(up);
            if (small != null) {
                if (small.size() > large.size()) { Set<Integer> t = small; small = large; large = t; }
                large.addAll(small);
            }
            sets.set(up, large);
            sets.set(node, null);
        }
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(answer[v]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Read the size before the set is handed over.
- After pouring into the child's set, store it as the parent's set.
- Go through the BFS order backwards, not through the node numbers.
- For the proof, count nodes, not colors.

**What to say in one breath:** "Every subtree gets a hash set of its colors, and children are finished before their parents. The parent keeps the larger set and gets the elements of the smaller one. Each time a node is on the smaller side, its group at least doubles, so that happens at most 17 times. That makes n log n moves in total, and the answer of a node is the size of its set before I pass it on."
