---
problemId: cses-finding-a-centroid
title: Finding a Centroid
source: cses
sourceUrl: https://cses.fi/problemset/task/2079
difficulty: medium
patterns: [trees, dfs, bfs, subtree-sizes]
relatedLessons: [a6-nary-trees, a6-dfs, a6-bfs, a11-tree-dp, a8-graph-representation, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a tree with n nodes: n − 1 edges that connect all nodes, without a circle. Take one node out, together with its edges. The tree falls apart into one part for each neighbour of this node. The node is called a **centroid** if none of these parts has more than n/2 nodes, rounded down.

Print the number of a centroid. If there are several, any of them is accepted.

**Example 1** (the CSES example)

- Input: `5`, then the edges `1 2`, `2 3`, `3 4`, `3 5`
- Output: `3`
- Why: at most 2 nodes are allowed in a part. Without node 3, the parts are {1, 2}, {4} and {5}. Without node 2, one part would be {3, 4, 5}, which is too large.

**Example 2** (an extra example)

- Input: `8`, then the edges `1 6`, `6 3`, `6 8`, `3 4`, `3 5`, `5 2`, `5 7`
- Output: `3`
- Why: at most 4 nodes are allowed. Without node 3, the parts are {1, 6, 8}, {4} and {2, 5, 7}.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each edge, and the edges form a tree.
- Time limit: 1 second (memory limit 512 MB).

The statement says "a centroid: a node such that when it is appointed the root of the tree, each subtree has at most ⌊n/2⌋ nodes". The subtrees meant here are those that hang directly below this root. They are the parts from above.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short, but there is a question behind it that is worth your time: why does such a node always exist?

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 2. Take out node 1, then node 6, then node 3. Write down the sizes of the parts each time.
3. Imagine you stand on node 1 and see one part that is too large. In which direction would you go, and why?
4. Say a first solution. How much work is it for a chain of 200,000 nodes?
5. Write a solution that is fast for every tree, and test it with both examples and with a chain of 6 nodes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a node is not a centroid, exactly one of its parts is too large. What happens to the sizes when you take one step into this part?

> [!HINT] Hint 2: the kind of tool you need
> Choose a root, and work out for each node how many nodes are in its subtree, from the bottom to the top. With these sizes you know all parts of a node: one for each child, and one with everything that is not below the node.

> [!HINT] Hint 3: almost the whole plan
> List the nodes from the root down, parents before children, and read the list backwards while you add up the sizes. Stop at the first node whose subtree has at least half of all nodes. Its children all have less than half, and what is above it is at most half.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 3, and Example 2 gives 3
- [ ] n = 1 gives 1
- [ ] A chain of 3 gives the middle node, not an end
- [ ] For a chain of 6, I can name both correct answers
- [ ] A chain of 200,000 nodes is fast and does not crash

## 3. Interview script: understand the problem (≈4 min)

**Me:** I look for a node that splits the tree into parts of at most n/2 nodes. The statement speaks of subtrees when the node is the root. The subtree of the root itself has n nodes, so that one can't be meant?

**Interviewer:** Right. It's about the subtrees of its children.

**Me:** So the same as: take the node out and look at what remains. For n = 5, n/2 is 2.5. Is it rounded down?

**Interviewer:** Yes, 2. Does it make a difference?

**Me:** Not really. A part has a whole number of nodes, so "at most 2.5" and "at most 2" mean the same. Does the answer always exist?

**Interviewer:** The task asks you to print one. Can you convince yourself?

**Me:** Let me walk through Example 2. The limit is 4.

```mermaid title="Example 2, drawn from node 1"
flowchart TD
    N1["1"] --- N6["6"]
    N6 --- N3["3"]
    N6 --- N8["8"]
    N3 --- N4["4"]
    N3 --- N5["5"]
    N5 --- N2["2"]
    N5 --- N7["7"]
```

```text
stand on 1:   parts with 7 nodes            7 is too large, go to 6
stand on 6:   parts with 1, 5, 1 nodes      5 is too large, go to 3
stand on 3:   parts with 3, 1, 3 nodes      fine
```

**Me:** From 6 to 3, the part behind me has 3 nodes: 1, 6 and 8. In general, if the part in front has more than half, then what's behind has less than half. So I never have to go back. I'll turn that into a proof later.

**Interviewer:** Good. Is there always only one?

**Me:** With two nodes, both are fine: each leaves one part with 1 node, and 1 is allowed. So there can be two.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Measuring all parts for each node anew is up to 4 · 10^10 steps. I need to reuse sizes. |
| The edges form a tree | Taking a node out gives exactly one part per neighbour, and the parts have n − 1 nodes together. |
| At most ⌊n/2⌋ nodes per part | Two parts can't both be too large. So a bad node has exactly one bad direction. |
| Any centroid is accepted | I can stop at the first one that I find. |
| Time limit 1 s | Fast input for 400,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The subtrees are those of the children of the centroid | I compare parts, not the whole tree. |
| n/2 is rounded down | In Java, `n / 2` for `int` does that. I must watch out for the comparison with "at least half", see section 9. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For one node the answer is 1 | Without neighbours there are no parts, so no part is too large. |
| The tree may be one long chain | The statement does not limit the depth. A recursion may get 200,000 calls deep. |

### Edge cases I will keep in mind

- One node: the answer is `1`.
- Two nodes: `1` and `2` are both right.
- A chain of 3: only the middle node `2` is right.
- A chain of 6: `3` and `4` are both right.
- A star whose centre has a large number: the answer is the centre.
- A bunch of leaves with a long tail: the answer is not in the middle of the longest path.
- A chain of 200,000 nodes: `100000` and `100001` are both right.

## 4. Think out loud: from first idea to best solution

> "I can test each node by measuring its parts. That measures the same tree again and again. The parts also tell me where to go: into the part that is too large. This walk shows that a centroid exists, but it still measures everything after each step. So I measure once. With a fixed root, the size of the subtree below each node gives me all parts. And if I add up these sizes from the bottom, the first node with at least half is already the answer."

The words root, parent, child, leaf and subtree are explained in [[cses-subordinates|Subordinates]], together with the way to compute sizes from the bottom up. If the size of a subtree is new to you, read that page first.

### Approach 1: Take out every node and measure (too slow)

#### What I say out loud

> "I try the nodes 1, 2, 3 and so on. For each one, I go into every neighbour and count how many nodes I can reach without coming back through the node. If no count is larger than n/2, I print the node and stop."

#### Intuition

This is the definition as a program. Counting a part is a walk through the graph that must not enter one forbidden node.

```text
take out 3:   1            from 6, without 3:   6, 1, 8    3 nodes
              |            from 4, without 3:   4          1 node
              6 - 8        from 5, without 3:   5, 2, 7    3 nodes
              :
             (3)           3 + 1 + 3 = 7 = n - 1: all except 3
             : :
            4   5 - 7
                |
                2
```

Notice that the parts together always have n − 1 nodes. So one test of a node looks at up to n − 1 nodes.

**The tree in arrays.** Each edge is stored as two links, one for each direction. `head[v]` is the first link of v, `to[e]` is the node to which link e leads, and `next[e]` is the next link of the same node. The value 0 ends a list. [[cses-tree-matching|Tree Matching]] shows these arrays with a picture.

#### Algorithm

1. `count(start, blocked)`: put `start` into a queue. For each node in the queue, append its neighbours, except the one from which it was reached. For `start` this is `blocked`. Return the number of nodes in the queue.
2. `isCentroid(c)`: for each neighbour u of c, if `count(u, c)` is larger than n/2, return false. If all are fine, return true.
3. Try c = 1, 2, … and print the first centroid.

#### Why it is correct

In a tree, there is only one way between two nodes. So from u, without going through c, we reach exactly the nodes whose way to c ends with u. That is the part of u. The program tests the definition for each node, and it prints a node only if the test succeeds. That the loop finds a node at all is shown in Approach 2.

#### Dry run

Example 2, limit 4.

| Node c | Counts | Decision |
|---|---|---|
| 1 | from 6: 7 | 7 > 4, no centroid |
| 2 | from 5: 7 | 7 > 4, no centroid |
| 3 | from 5: 3, from 4: 1, from 6: 3 | all at most 4: print 3 |

The program prints `3`.

#### Java code

```java title="Approach 1: take out every node and measure (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to, queue, from;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }
        queue = new int[n];
        from = new int[n + 1];

        int c = 1;
        while (!isCentroid(c, n)) c++;
        System.out.println(c);
    }

    /** Takes c out and measures every part that is left. */
    static boolean isCentroid(int c, int n) {
        for (int e = head[c]; e != 0; e = next[e]) {
            if (count(to[e], c) > n / 2) return false;
        }
        return true;
    }

    /** The number of nodes that can be reached from start without entering the node blocked. */
    static int count(int start, int blocked) {
        queue[0] = start;
        from[start] = blocked;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[v]) continue;             // the way we came from
                from[to[e]] = v;
                queue[size++] = to[e];
            }
        }
        return size;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. One test costs up to n − 1 steps, and up to n nodes are tested.

A bad case is a star whose centre has the number n. Each of the other nodes has one part with n − 1 nodes. I counted the visited nodes for n = 4,000: 15,996,000, which is n(n − 1). For n = 200,000 that would be about 4 · 10^10, more than six minutes at a rough 10^8 per second. If the centre has the number 1, the program is done after one test. So the numbering decides, and that is not something to rely on.

#### Space complexity

**O(n)** for the links, the queue and the array `from`.

#### The bridge to the next approach

> "In the star, I test all leaves, although the very first test already told me where to look: 'the part of node n is too large'. I ignore this. A part with more than half of all nodes shows the direction. So instead of trying the next number, I should go there."

### Approach 2: Walk into the part that is too large (too slow for long chains)

#### What I say out loud

> "I start at any node and measure its parts. If one has more than n/2 nodes, I step to the neighbour in this part, and measure again. If none is too large, I'm standing on a centroid."

#### Intuition

Look at one step, from v to its neighbour u, because the part of u is too large.

```mermaid title="One step: the part in front has more than half"
flowchart LR
    B["everything behind: fewer than n/2 nodes, with v"] --- V["v"]
    V ==>|step| U["u"]
    U --- P1["part of u"]
    U --- P2["part of u"]
    U --- P3["part of u"]
```

After the step, u has these parts: the one behind, with v in it, and the ones in front. The one behind is what was left over, so it has fewer than n/2 nodes. The ones in front together have one node less than the big part before, because u itself is no longer in it.

Notice two consequences. The walk never turns back, since the part behind is never too large. And the big part gets smaller with every step.

#### Algorithm

1. Start at `at = 1`.
2. For each neighbour u of `at`, compute `count(u, at)`. If it is larger than n/2, set `at = u` and repeat this step.
3. If no part is too large, print `at`.

#### Why it is correct

The program stops only on a node without a part that is too large. So whatever it prints is a centroid. It remains to show that it stops.

**The walk ends, and therefore a centroid always exists.** Let s be the size of the part that is too large, seen from v, and u the next node. From u, the part behind has n − s nodes. Since s > n/2, this is less than n/2, so it's fine. Any other part of u lies inside the old big part and does not contain u, so it has at most s − 1 nodes. The size of the big part therefore drops by at least 1 with every step. As soon as it is at most n/2, we are done. This takes at most about n/2 steps.

This is the usual proof that every tree has a centroid. It says more than "it exists": it says how to find it.

#### Dry run

Example 2, limit 4.

| Standing on | Counts, in the order of the program | Decision |
|---|---|---|
| 1 | from 6: 7 | go to 6 |
| 6 | from 8: 1, from 3: 5 | go to 3 |
| 3 | from 5: 3, from 4: 1, from 6: 3 | all at most 4: print 3 |

At node 6, the part of node 1 was not measured any more, because the big one was found first. The program prints `3`.

#### Java code

```java title="Approach 2: walk into the part that is too large (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to, queue, from;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }
        queue = new int[n];
        from = new int[n + 1];

        int at = 1;
        for (int step = bigPart(at, n); step != 0; step = bigPart(at, n)) at = step;
        System.out.println(at);
    }

    /** The neighbour of v whose part has more than half of all nodes, or 0 if there is none. */
    static int bigPart(int v, int n) {
        for (int e = head[v]; e != 0; e = next[e]) {
            if (count(to[e], v) > n / 2) return to[e];
        }
        return 0;
    }

    /** The number of nodes that can be reached from start without entering the node blocked. */
    static int count(int start, int blocked) {
        queue[0] = start;
        from[start] = blocked;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == from[v]) continue;             // the way we came from
                from[to[e]] = v;
                queue[size++] = to[e];
            }
        }
        return size;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · k)**, where k is the number of nodes on the walk. Each stop costs at most n − 1 visited nodes. In the worst case, k is about n/2, so it is **O(n²)**.

For the star with the centre n, this is now two stops: 7,998 visited nodes for n = 4,000 instead of almost 16 million. But for a chain with node 1 at the end, the walk goes to the middle. I counted 6,000,999 visited nodes for n = 4,000, and it grows by a factor of 4 when n doubles. For n = 200,000 that is about 1.5 · 10^10, too slow.

#### Space complexity

**O(n)**, as before.

#### The bridge to the next approach

> "The walk itself is short work. The measuring is expensive: after each step I count almost the same parts again. The part of node 5, for instance, has 3 nodes, no matter where I come from, as long as I come from above. If I fix a root, 'from above' is always the same direction. Then each node has one size, the size of its subtree. I can compute all sizes once, and the walk only reads them."

### Approach 3: Measure all subtrees once, then walk down (too deep for a long chain)

#### What I say out loud

> "I hang the tree up at node 1. size[v] is the number of nodes in the subtree of v: 1 plus the sizes of the children. Then I walk from the root. If a child has more than n/2 nodes, I go there. The part above me never needs a check, because I only step into a part with more than half."

#### Intuition

With a root, each node v has one part for each child c, with `size[c]` nodes, and one part above, with `n - size[v]` nodes.

```text
Example 2, limit 4            size
        1                       8
        |
        6                       7     > 4   go on
       / \
      3   8                   5   1   5 > 4 go on
     / \
    4   5                     1   3   both at most 4: stop at 3
       / \
      2   7                   1   1

parts of node 3:   child 4: 1     child 5: 3     above: 8 - 5 = 3
```

Notice that the sizes along the walk get smaller: 8, 7, 5. We stop at the last node with more than half.

#### Algorithm

1. `measure(v, parent)`: set `size[v] = 1`, add `measure(c, v)` for each child c, and return `size[v]`.
2. Start at `at = 1`. Look for a child of `at` with a size larger than n/2.
3. If there is one, go there and repeat. If not, print `at`.

#### Why it is correct

`size` is correct, because a subtree consists of its top node and the subtrees of the children, which have no node in common.

**Invariant of the walk:** the part above `at` has fewer than n/2 nodes, or it is empty. At the root it is empty. After a step to a child with `size[c]` > n/2, it has `n - size[c]` nodes, which is less than n/2.

When the walk stops, no child is too large, and the part above is fine as well. So all parts are fine. The walk ends at the latest at a leaf.

#### Dry run

Example 2. First the sizes, in the order in which the calls return.

| Node | 8 | 7 | 2 | 5 | 4 | 3 | 6 | 1 |
|---|---|---|---|---|---|---|---|---|
| `size` | 1 | 1 | 1 | 3 | 1 | 5 | 7 | 8 |

Then the walk, limit 4.

| `at` | Sizes of the children | `big` | Part above | Decision |
|---|---|---|---|---|
| 1 | 6: 7 | 6 | empty | go to 6 |
| 6 | 8: 1, 3: 5 | 3 | 8 − 7 = 1 | go to 3 |
| 3 | 5: 3, 4: 1 | none | 8 − 5 = 3 | print 3 |

The program prints `3`.

#### Java code

```java title="Approach 3: measure all subtrees once, then walk down (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to, size;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * n];                              // next[e] = the link after e in the same list
        to = new int[2 * n];                                // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }
        size = new int[n + 1];                              // size[v] = nodes in the subtree of v
        measure(1, 0);

        int at = 1, parent = 0;
        while (true) {
            int big = 0;                                    // the child with more than half of all nodes
            for (int e = head[at]; e != 0; e = next[e]) {
                if (to[e] != parent && size[to[e]] > n / 2) big = to[e];
            }
            if (big == 0) break;
            parent = at;
            at = big;
        }
        System.out.println(at);
    }

    /** Fills size[] for v and everything below it, and returns size[v]. */
    static int measure(int v, int parent) {
        size[v] = 1;
        for (int e = head[v]; e != 0; e = next[e]) {
            if (to[e] != parent) size[v] += measure(to[e], v);
        }
        return size[v];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** `measure` is called once per node, and looks at each of the 2(n − 1) links once. The walk visits each node at most once, and looks at its links once more.

#### Space complexity

**O(n)** for the arrays, plus **O(h) for the call stack**, where h is the number of levels below node 1.

For a chain with node 1 at its end, h = n. I tried it with JDK 17 and default settings on my laptop, four times each. 15,000 nodes worked every time, and 20,000 ended with a `StackOverflowError` every time. The exact limit depends on the machine and the settings. The statement allows a chain of 200,000 nodes, so this program is not safe.

#### The bridge to the next approach

> "Two things to improve. The recursion has to go. I replace it by a list from the root down, which I read backwards, so that children come before their parents. And then I look at the second part, the walk down. It searches for the last node with more than half. But when I add up the sizes from the bottom, I come past the large subtrees anyway. The first time I see a subtree with at least half, its children were all smaller. That's what I'm looking for. So I can stop right there."

### Approach 4: Add up from the bottom, stop at half (recommended)

#### What I say out loud

> "I list the nodes from the root down and go through the list backwards. For each node, I know how many nodes are below it, since its children came before. If it has less than half of all nodes, with itself, I pass its size on to the parent. The first one that has at least half is a centroid."

#### Intuition

Why is the first large subtree the right one? Look at the node v at which we stop.

```text
                 above v:   n - size[v]     at most half, because
                   |                        size[v] is at least half
                   v
                 / | \
                a  b  c     each has less than half, because
                            we would have stopped there before
```

Notice how the two halves of the argument use the same moment. "At least half" is good for the part above. "The first" is good for the parts below.

#### Algorithm

1. Read the edges into `head`, `next` and `to`.
2. Build the list `order` from node 1, parents before children, and store `parent`.
3. `below[v]` counts the nodes in the subtrees of the children of v, and starts at 0.
4. Start with i = n − 1. While the size `below[v] + 1` of v = `order[i]` is less than half of n, add this size to `below[parent[v]]` and go to i − 1.
5. Print `order[i]`.

"Less than half" is written as `2 * size < n`. This avoids a division with rounding.

#### Why it is correct

**The sizes are right:** all children of v stand behind v in the list. So they were taken before, and each has added its size to `below[v]`.

**The parts below v:** each child c was taken before v, and the loop went on. So 2 · size(c) < n, which means that c has less than n/2 nodes.

**The part above v:** at v the loop stops, so 2 · size(v) ≥ n. Above are n − size(v) ≤ n/2 nodes.

All sizes are whole numbers, so "at most n/2" is the same as "at most n/2, rounded down". Therefore v is a centroid.

**The loop ends:** the root has the size n, and 2n ≥ n. So the loop stops at i = 0 at the latest, and the index never gets negative. This is a second proof that a centroid exists.

**The 25-second version to say to the interviewer:**

> "I add up subtree sizes from the leaves to the root, and stop at the first node with at least half of all nodes. Its children were all below half, or I'd have stopped earlier. And since it has at least half itself, at most half is left above it. So no part is larger than half. The root always has all n nodes, so I certainly stop somewhere. One pass, linear time."

#### Dry run

Example 2, n = 8. The list is `1 6 8 3 5 4 7 2`.

| i | v | `below[v] + 1` | Twice the size | Decision |
|---|---|---|---|---|
| 7 | 2 | 1 | 2 < 8 | pass 1 to node 5: `below[5]` = 1 |
| 6 | 7 | 1 | 2 < 8 | pass 1 to node 5: `below[5]` = 2 |
| 5 | 4 | 1 | 2 < 8 | pass 1 to node 3: `below[3]` = 1 |
| 4 | 5 | 3 | 6 < 8 | pass 3 to node 3: `below[3]` = 4 |
| 3 | 3 | 5 | 10 ≥ 8 | stop, print 3 |

The nodes 8, 6 and 1 were not looked at on the way back. The program prints `3`.

#### Java code

```java title="Approach 4: add up from the bottom, stop at half (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] head = new int[n + 1];                        // head[v] = first link of v, 0 = none
        int[] next = new int[2 * n];                        // next[e] = the link after e in the same list
        int[] to = new int[2 * n];                          // to[e] = the node that link e leads to
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }

        int[] order = new int[n], parent = new int[n + 1];  // parent[1] stays 0
        order[0] = 1;
        int found = 1;
        for (int i = 0; i < n; i++) {                       // parents stand before their children
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;           // the way we came from
                parent[to[e]] = v;
                order[found++] = to[e];
            }
        }

        int[] below = new int[n + 1];                       // below[v] = nodes in finished child subtrees
        int i = n - 1;
        while (2 * (below[order[i]] + 1) < n) {             // less than half: pass it on to the parent
            below[parent[order[i]]] += below[order[i]] + 1;
            i--;
        }
        System.out.println(order[i]);                       // the first subtree with at least half
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** Building the list looks at each node once and at each of the 2(n − 1) links once. The way back has at most n steps. For n = 200,000 that is about a million simple operations, far below one second at a rough 10^8 per second, for every shape of the tree.

#### Space complexity

**O(n)**: `next` and `to` with 2n places, and `head`, `order`, `parent` and `below` with about n places. That is 8n `int` values, about 6.4 MB. There is no recursion.

## 5. Comparison table

n = number of nodes, h = number of levels when the tree hangs at node 1 (between 1 and n), k = number of nodes on the walk (at most about n/2 + 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take out every node | O(n · number of the first centroid) | O(n²) | O(n) |
| 2. Walk into the large part | O(n · k) | O(n²) for a chain | O(n) |
| 3. Measure once, walk down | O(n) | O(n) | O(n) arrays, calls h deep |
| 4. Stop at half | O(n) | O(n) | O(n), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take out every node | The definition as a program | Up to 4 · 10^10 steps | As a reference for tests |
| 2. Walk into the large part | Contains the proof that a centroid exists | Measures again after each step | To explain the idea, or for trees with few levels |
| 3. Measure once, walk down | Two clear steps; the sizes can be used again | Overflows the call stack for a long chain | If all sizes are needed anyway and the depth is small |
| 4. Stop at half | One pass, one comparison, safe for every shape | You have to explain why the first one is right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Begin with the walk of Approach 2 as the reason why an answer exists. Then say that sizes from the bottom up make the walk unnecessary.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all edges, since moving one large branch to another place can change the centroid. So Ω(n) is a lower bound.

**When another one is better in practice:** the second half of Approach 3, the walk with sizes that are already known. Some algorithms look for centroids again and again in smaller parts of the tree. If you like the walk better, you can combine it with the loop version of the sizes. That is as good as Approach 4, with a few more lines.

**Where to stop:** after Approach 4. There is no faster way, and the memory is small.

## 7. Interview script: code it and test it

### What I say while coding

> "Each edge becomes two links. Link numbers start at 1, because 0 means the end of a list."

> "`order` is the list and the queue at the same time. I append all neighbours except the parent. `parent[1]` stays 0."

> "`below[v]` doesn't contain v itself. So the size is `below[v] + 1`. I have to write it that way in both places."

> "I compare with `2 * size < n`, not with `n / 2`. For odd n, the division rounds, and that's where mistakes happen."

> "The loop has no condition for i. It isn't needed: at the root, the size is n, and the loop stops. I say that in the interview, so that it doesn't look forgotten."

### Testing out loud

**A normal case, Example 1:** the list is `1 2 3 5 4`. Node 4 has the size 1, and 2 < 5, so node 3 gets 1. Node 5 is the same, and node 3 gets 1 more. Node 3 has the size 3, and 6 ≥ 5. It prints `3`. Correct.

**One node:** the list is `1`. The size is 1, and 2 ≥ 1, so it stops at once. It prints `1`. Correct.

**Two nodes:** the list is `1 2`. Node 2 has the size 1, and 2 ≥ 2. It prints `2`. Without node 2, one part with 1 node is left, and 1 is allowed. Correct. Approaches 1 to 3 print `1`, which is right too.

**A chain of 3:** the list is `1 2 3`. Node 3 has the size 1, and 2 < 3. Node 2 has the size 2, and 4 ≥ 3. It prints `2`. Correct. This is the smallest case in which rounding could go wrong.

**A chain of 6:** node 6 has the size 1, node 5 the size 2. Node 4 has the size 3, and 6 ≥ 6. It prints `4`. The parts are {5, 6} and {1, 2, 3}, and 3 is allowed. Correct. Approaches 1 to 3 print `3`, the other centroid.

**A star with 6 nodes and the centre 6:** the list is `1 6 5 4 3 2`. The nodes 2, 3, 4 and 5 each pass 1 to node 6. Node 6 has the size 5, and 10 ≥ 6. It prints `6`. Correct.

**Leaves with a tail:** node 1 has the leaves 2, 3, 4, 5, and the tail 1–6–7–8. The list is `1 6 5 4 3 2 7 8`. The tail passes 1, 2 and then 3 nodes up to node 1, and the four leaves pass 1 each. All of them have less than half. Node 1 has the size 8 and stops the loop. Node 1 has the parts 1, 1, 1, 1 and 3, and 4 are allowed. It prints `1`. Correct. The longest path goes from a leaf over 1, 6 and 7 to 8, and its middle is node 6. That is no centroid: without it, the part {1, 2, 3, 4, 5} has 5 nodes.

**A chain of 200,000 nodes:** with the edges 1–2, 2–3 and so on, the way back stops at the first node with 100,000 nodes in its subtree. It prints `100001`. There is no recursion, so the depth is harmless.

**Official tests:** all four approaches pass the 10 CSES tests stored with this site. They have at most 10 nodes. For even n, the printed node may differ from the stored one, so my test measures the parts instead of comparing numbers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Which subtrees are meant, rounding, any answer |
| First idea | 4 min | Take out each node, O(n²) |
| The walk | 6 min | Go into the large part, why the way back is fine |
| Sizes | 5 min | One root, the part above is n − size |
| Stop at half | 5 min | Why the first node is right |
| Code | 8 min | Links, list, way back |
| Test | 5 min | n = 1, 2, 3, chain of 6 |
| Challenges and follow-ups | 6 min | Two centroids, middle of the longest path |
| Reserve | 2 min | |

**Where the time should go:** into the two sentences "the children are below half" and "above is at most half". They are the whole proof.

**If you get stuck:**

1. Stand on a node of a small example and write the sizes of all parts next to it. Move one step and compare.
2. If you know the sizes but not the rule, mark all nodes with at least half. They form a line from the root downwards. The lowest one is the answer.
3. If the version with the early stop feels unsafe, compute all sizes first and then search. It is still O(n).

## 9. Interviewer challenges

### About the centroid

#### How many centroids can a tree have?

**What they are testing:** whether you can argue about the definition, away from the code.

**How to reason:** suppose c and d are both centroids. Look at the part of c that contains d, and at the part of d that contains c. Which nodes are in neither of them?

**What I say:** "At most two. Take the part of c that contains d, and the part of d that contains c. Every node of the tree is in at least one of them. Each has at most n/2 nodes, and together they must cover n. So each has exactly n/2, and they have no node in common. If there were a node between c and d, it would be in both. So c and d are neighbours, and n is even."

**Nuance:** for odd n, the centroid is therefore unique. For even n there can be one or two: a star with 4 nodes has one, and a chain of 4 has two.

#### Is the centroid the same as the middle of the longest path?

**What they are testing:** whether you mix up two kinds of "middle".

**How to reason:** one is about the number of nodes, the other about distances. Build a tree in which they pull in different directions.

**What I say:** "No. Take a node with four leaves and a tail of three nodes. The centroid is the node with the leaves, since most nodes are there. The middle of the longest path is one step into the tail. The centroid balances the number of nodes, the centre balances distances."

**Nuance:** the middle of the longest path is called the **centre** of the tree. It is the best root if the height should be small, see [[nc-minimum-height-trees|Minimum Height Trees]].

### About the program

#### You never check the part above the node. Why is that allowed?

**What they are testing:** whether the missing check is a proof or an oversight.

**How to reason:** express the size of the part above with the size of the subtree, and use the condition at which the loop stops.

**What I say:** "The part above has n minus size nodes. I stop only if twice the size is at least n. So n minus size is at most n/2. The stop condition is the check for the part above. And the parts below were checked when the loop went past the children."

**Nuance:** this depends on "the first node on the way back". If I went from the root down and took the first node with at least half, I would take the root itself, and it's usually wrong.

#### Would `size < n / 2` do the same as `2 * size < n`?

**What they are testing:** care with integer division.

**How to reason:** try the smallest odd case, n = 3. What is n / 2 in Java?

**What I say:** "No. For n = 3, `n / 2` is 1. An end of the chain has the size 1, and 1 < 1 is false, so the loop would stop at a leaf. I tried it: for a chain of 3 the program prints 3, and without node 3, two nodes are left in one part. Only 1 is allowed. For even n both forms are the same, so examples with even n don't show the mistake."

**Nuance:** in Approach 3 the comparison `size > n / 2` is right, because there the question is whether a part is too large, and the allowed limit really is n/2 rounded down. The two programs ask different questions.

## 10. Follow-up questions the interviewer might ask

**"Print all centroids."**
Find v with Approach 4. A second one exists only if the size of v is exactly n/2. Then the parent of v is a centroid too, because its part below, the subtree of v, has n/2 nodes, and all its other parts have at most n/2 − 1. O(n) time and space.

**"Each node has a weight. No part may have more than half of the total weight."**
The same program with `weight[v]` instead of 1, and the total weight instead of n. The argument doesn't change, as long as no weight is negative. The sum may need a `long`. O(n) time and space.

**"Find the node with the smallest sum of distances to all others."**
It is a centroid. A step from v to a neighbour u, whose part has s nodes, brings s nodes one step closer and n − s nodes one step further away. So the sum changes by n − 2s. This is an improvement only if s is more than half. At a centroid there is no such neighbour, and further steps can't help either, since the parts get smaller. O(n) time. To get the sums for all nodes, see [[cses-tree-distances-ii|Tree Distances II]].

**"Cut one edge so that the two halves are as equal as possible."**
Compute all sizes. Cutting the edge above v gives parts with `size[v]` and `n - size[v]` nodes. Take the v with the smallest difference. O(n) time and space.

**"What are centroids good for?"**
For dividing a tree. Take out a centroid, and do the same in each part. The parts at least halve each time, so each node belongs to at most about log₂ n + 1 parts on the way down. This is called **centroid decomposition**. It counts, for example, all paths with a given length in O(n log n), as in [[cses-fixed-length-paths-i|Fixed-Length Paths I]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the node with the most neighbours.** Hang a tail of six nodes on a node with three leaves (n = 10). The node with the leaves has four neighbours, but the part of the tail has 6 nodes, and only 5 are allowed. The centroid is the first node of the tail.
- **Taking the middle of the longest path.** That is the centre. In the tree "leaves with a tail" it is node 6, and the centroid is node 1.
- **Forgetting the part above.** If only the children are checked, every leaf passes, because it has none. In Example 2, node 2 would be accepted (verified).
- **Expecting one fixed answer.** For a chain of 6, 3 and 4 are both right. Do not "repair" a program because it prints the other one.

### Implementation mistakes

> [!MISTAKE] Comparing with a rounded half
> With `below[order[i]] + 1 < n / 2` the program stops too early for odd n. A chain of 3 gives `3` instead of `2` (verified). Both examples on this page still give the right result.

- **Using `>=` in the walk.** With `size > n / 2` replaced by `size >= n / 2`, Approach 3 also gives `3` for a chain of 3 (verified). A part of exactly n/2 nodes is allowed.
- **Forgetting the node itself.** With `2 * below[v] < n`, Example 1 gives `2` instead of `3`, and for n = 1 the program stops with an `ArrayIndexOutOfBoundsException` for index −1 (verified). The loop has no other condition that would stop it.
- **Recursion for the sizes.** It passes all small tests and fails for a long chain.
- **Reading the list forwards.** Then each node is taken before its children, and has the size 1 at that moment.

## 12. Pattern recognition

**The pattern:** sizes of subtrees, collected from the bottom to the top. With one root, each part of the tree next to a node is either a subtree of a child, or everything that is not in the node's own subtree.

**Signals in the problem statement:**

- "Take a node out" or "make a node the root", and a condition on the sizes of the parts.
- A limit of half of all nodes.
- A question for the best place in a tree without a root.
- Something should be divided evenly, so that a method can halve the problem each time.

**Related problems in this list:**

- [[cses-subordinates|Subordinates]]: computes the same sizes, for a tree with a given root.
- [[cses-tree-distances-ii|Tree Distances II]]: the sum of distances from each node. It is smallest at a centroid.
- [[cses-fixed-length-paths-i|Fixed-Length Paths I]]: uses centroids to divide the tree.
- [[cses-tree-isomorphism-ii|Tree Isomorphism II]]: compares two trees without roots, and needs a middle as the root.
- [[nc-minimum-height-trees|Minimum Height Trees]]: looks for the other middle, the centre.

**Takeaway:** more than half can be in one direction only. So either you know where to go, or you have arrived.

## 13. 60-second revision card

**Key insight:** the lowest subtree with at least half of all nodes has a centroid at its top. Its children are below half, and what is above is at most half.

**Invariant:** on the way back, every node that was passed has a subtree with less than n/2 nodes, and has added its size to its parent.

**Complexity:** O(n) time, O(n) space, no recursion.

**Code skeleton:**

```java title="Finding a Centroid with sizes from the bottom up"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n];
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }
        int[] order = new int[n], parent = new int[n + 1];
        order[0] = 1;
        for (int i = 0, size = 1; i < n; i++) {
            for (int e = head[order[i]]; e != 0; e = next[e]) {
                if (to[e] == parent[order[i]]) continue;
                parent[to[e]] = order[i];
                order[size++] = to[e];
            }
        }
        int[] below = new int[n + 1];
        int i = n - 1;
        while (2 * (below[order[i]] + 1) < n) {
            below[parent[order[i]]] += below[order[i]] + 1;
            i--;
        }
        System.out.println(order[i]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Compare `2 * size` with n. Don't round.
- The size includes the node itself.
- The part above has n − size nodes. Don't forget it in the argument.
- Two answers are possible for even n.

**What to say in one breath:** "I add up subtree sizes from the leaves and stop at the first node with at least half of all nodes. Its children have less than half, since I would have stopped there. Above it is at most half. So it's a centroid, and since the root has all nodes, I always find one. Linear time, and no recursion."
