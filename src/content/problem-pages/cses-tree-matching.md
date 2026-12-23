---
problemId: cses-tree-matching
title: Tree Matching
source: cses
sourceUrl: https://cses.fi/problemset/task/1130
difficulty: medium
patterns: [trees, tree-dp, greedy, matching]
relatedLessons: [a11-tree-dp, a10-local-vs-global, a6-nary-trees, a6-bfs, a8-graph-representation, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a tree with n nodes: n − 1 edges that connect all nodes, without a circle. Choose as many edges as possible, under one rule: no two chosen edges may share a node. In other words, each node may be an end of at most one chosen edge. Such a choice of edges is called a **matching**. Print the largest possible number of chosen edges.

You can also think of couples: two neighbours may form a pair, and nobody is in two pairs. How many pairs are possible?

**Example 1** (the CSES example)

- Input: `5`, then the edges `1 2`, `1 3`, `3 4`, `3 5`
- Output: `2`
- Why: 1–2 and 3–4 is one possible choice. Three pairs would need six different nodes, and there are only five.

**Example 2** (an extra example)

- Input: `7`, then the edges `1 2`, `1 3`, `2 4`, `2 5`, `3 6`, `6 7`
- Output: `3`
- Why: 1–3, 2–4 and 6–7. If you begin with 1–2 instead, only 3–6 or 6–7 can follow, and you end with 2 pairs.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each edge, and the edges form a tree.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two quite different good solutions. Finding one of them is enough for a start.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 2. Find a choice with 2 edges to which no edge can be added, and then a choice with 3.
3. Compare the two. Which edges near the border of the tree were lost in the smaller one, and why?
4. Say a first solution. How many choices does it look at for a tree with 40 nodes?
5. Write a program for n = 200,000, and test it with both examples and with a long chain.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at a node with only one neighbour. How many possible partners does it have? And how many has the neighbour?

> [!HINT] Hint 2: the kind of tool you need
> Choose a root. Then ask for each node, from the bottom to the top: what is the best result in the part below it, if the node has no partner there, and what is the best result in general? Or go for a rule that decides each pair at once, if you can prove it.

> [!HINT] Hint 3: almost the whole plan
> List the nodes from the root down, parents before children, and read the list backwards. For each node: if it has no partner and its parent has no partner either, make them a pair. To see that this is right, take a best solution without this pair and exchange one edge.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, and Example 2 gives 3
- [ ] n = 1 gives 0
- [ ] A star with 5 nodes gives 1
- [ ] The edges `2 3`, `1 2`, `3 4` in this order give 2, not 1
- [ ] A chain of 200,000 nodes gives 100000 and does not crash

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose edges so that no node is used twice, and I want as many edges as possible. Do I have to use every node?

**Interviewer:** No. Some nodes may stay without a partner.

**Me:** Is the largest number the same as a choice to which nothing can be added?

**Interviewer:** What do you think?

**Me:** Let me test it on a chain of four nodes.

```text
1 --- 2 --- 3 --- 4

choose 2-3 first:       1   [2 === 3]   4       1 pair, and nothing fits
choose the outer ones:  [1 === 2]   [3 === 4]   2 pairs
```

**Me:** So no. With the middle edge I'm stuck at 1, although 2 are possible. Taking edges in any order until nothing fits is not enough. The order matters.

**Interviewer:** Good. Go on.

**Me:** The tree has no root. An edge `a b` doesn't say who is above?

**Interviewer:** Right. The edges have no direction.

**Me:** Then I may choose a root myself. The answer doesn't depend on it. I take node 1. Here is Example 2, hung up at node 1, with a best choice.

```mermaid title="Example 2: the thick edges are a largest matching"
flowchart TD
    N1["1"] --- N2["2"]
    N1 === N3["3"]
    N2 === N4["4"]
    N2 --- N5["5"]
    N3 --- N6["6"]
    N6 === N7["7"]
```

**Me:** Node 5 has no partner. That can't be avoided: 7 nodes give at most 3 pairs. And 4 and 5 both want node 2, their only neighbour.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | The number of possible choices grows exponentially. I need about a fixed amount of work per node. |
| The edges form a tree | Between two nodes there is only one way. After removing a node, the parts can't influence each other. |
| Edges are given as `a b` without direction | I have to store each edge for both ends, and find out the parents myself. |
| Time limit 1 s | Fast input for 400,000 numbers, and no heavy objects per node. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nodes may stay alone | For each node, "no partner" is a legal choice. |
| Only the number is asked | I don't have to store the edges, but I could. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Node 1 is my root | Any root gives the same answer. Node 1 always exists. |
| The tree may be one long chain | The statement does not limit the depth. So a recursion may get 200,000 calls deep. |

### Edge cases I will keep in mind

- One node, no edges: the answer is `0`.
- Two nodes: the answer is `1`.
- A star, where all edges meet in one node: the answer is `1`, however large it is.
- A chain of 4 with the middle edge first in the input: the answer is `2`.
- A chain of 5: one node must stay alone, and the answer is `2`.
- A chain of 200,000 nodes: the answer is `100000`.

## 4. Think out loud: from first idea to best solution

> "Each edge is taken or left. Trying everything is right, but exponential. In a tree, though, the parts below a node don't influence each other, except through this node. So for each node I need two numbers: the best result below when it's still alone, and the best result in general. That's a table, linear time. When I look at the numbers, I see that they differ by at most one. This tells me that a leaf should always take its parent, and then I don't need numbers at all."

If you have not read [[cses-subordinates|Subordinates]] yet, start there. It explains the words root, parent, child, leaf and subtree, and the way to go through a tree without recursion: write the nodes into a list with parents before children, and read it backwards.

### Approach 1: Take or leave each edge (too slow)

#### What I say out loud

> "I go through the edges in the order of the input. For each edge I have two choices. I can leave it out. Or, if both ends are still free, I can take it. I try both, and keep the larger number."

#### Intuition

The choices form a tree of their own. Here are the first two edges of Example 1.

```mermaid title="Example 1: the first two decisions, and the best result below each"
flowchart TD
    R["edge 1-2: best 2"] -->|leave| A["edge 1-3: best 1"]
    R -->|take| B["edge 1-3: best 1 more"]
    A -->|leave| C["edges 3-4, 3-5: best 1"]
    A -->|take| D["3 is used: 0 more"]
    B -->|leave| E["edges 3-4, 3-5: best 1"]
    B -->|take| X["not allowed: 1 is used"]
```

Notice that the boxes "edges 3-4, 3-5" on the left and on the right are the same question. Whether edge 1–2 was taken plays no role for them. The program works them out twice.

#### Algorithm

1. `tryEdges(i)` returns the largest number of edges that can still be taken from the edges i, i + 1, ….
2. If there is no edge left, return 0.
3. Leave edge i out: the result is `tryEdges(i + 1)`.
4. If both ends of edge i are free, mark them as used, compute `1 + tryEdges(i + 1)`, and remove the marks again.
5. Return the larger result.

#### Why it is correct

Every matching is a sequence of "take" and "leave" decisions, one per edge. The recursion goes through all of these sequences, and leaves out only those in which an edge meets a used node. So it looks at each matching exactly once, and returns the size of the largest.

#### Dry run

Example 1. Each row is one finished sequence of decisions, in the order in which the program reaches them.

| 1–2 | 1–3 | 3–4 | 3–5 | Pairs |
|---|---|---|---|---|
| leave | leave | leave | leave | 0 |
| leave | leave | leave | take | 1 |
| leave | leave | take | not allowed, 3 is used | 1 |
| leave | take | not allowed | not allowed | 1 |
| take | not allowed, 1 is used | leave | leave | 1 |
| take | not allowed | leave | take | **2** |
| take | not allowed | take | not allowed | 2 |

After the second row the program returns to edge 3–4, and node 3 must be free again for the third row. That is the job of the line marked "undo". There are 7 matchings and 18 calls. The program prints `2`.

#### Java code

```java title="Approach 1: take or leave each edge (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] a, b;
    static boolean[] used;                                  // used[v] = v belongs to a chosen pair

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        a = new int[n - 1];
        b = new int[n - 1];
        for (int i = 0; i < n - 1; i++) {
            a[i] = read(in);
            b[i] = read(in);
        }
        used = new boolean[n + 1];
        System.out.println(tryEdges(0));
    }

    /** The most edges that can still be chosen from the edges i, i + 1, ... */
    static int tryEdges(int i) {
        if (i == a.length) return 0;
        int most = tryEdges(i + 1);                         // leave edge i out
        if (!used[a[i]] && !used[b[i]]) {
            used[a[i]] = used[b[i]] = true;                 // take edge i
            most = Math.max(most, 1 + tryEdges(i + 1));
            used[a[i]] = used[b[i]] = false;                // undo
        }
        return most;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n)** as an upper bound: each of the n − 1 edges leads to at most two calls.

The real number depends on the tree, since many "take" branches are not allowed. I counted the calls:

| Nodes | Chain | Star |
|---|---|---|
| 11 | 375 | 66 |
| 21 | 46,366 | 231 |
| 31 | 5,702,885 | 496 |
| 41 | 701,408,731 | 861 |

For a chain, ten more nodes mean about 123 times as many calls. A chain of 51 nodes would need about 8.6 · 10^10 calls, which is more than ten minutes at a rough 10^8 per second. A star is harmless, because after one edge everything is blocked.

#### Space complexity

**O(n)** for the edges, the marks and the n open calls.

#### The bridge to the next approach

> "The picture shows the waste. After the decision about edge 1–2, the part below node 3 asks the same question again. What does the part below node 3 need to know about the rest of the tree? Only one thing: whether 3 has got a partner above. And what does the rest need to know about the part below 3? Also only one thing: how good is it, with 3 free and with 3 not necessarily free. So two numbers per node carry everything. To work them out, I have to go along the tree and not along the input."

### Approach 2: Two results per node (too deep for a long chain)

#### What I say out loud

> "I hang the tree up at node 1. For each node v I look only at the part below it, with v. alone[v] is the largest number of pairs there if v has no partner in this part. best[v] is the largest number without this condition. If v stays alone, every child can do its best. If v takes the child c, then c must have been alone, and all other children can still do their best."

#### Intuition

A table with one or more results per node, filled from the leaves to the root, is called **dynamic programming on a tree**. The lesson [[a11-tree-dp|Tree DP]] has more examples. The important question is always: what must a parent know about a child?

```text
        v              v alone:    best[a] + best[b]  + best[c]
     /  |  \
    a   b   c          v with b:   best[a] + alone[b] + best[c]
   / \  |                          + 1 for the pair v-b
  .  .  .
```

Notice that only one term changes when v takes b: `best[b]` becomes `alone[b]`, and one pair is added. So the pair with b is worth `1 + alone[b] - best[b]`. I call the largest such value the **gain** of v. If no child is worth it, the gain is 0.

How large can the difference between `best[b]` and `alone[b]` be? By the same rule, `best[b]` is `alone[b]` plus the gain of b. So:

- For a leaf the gain is 0. Then the parent can win 1 by taking it.
- If the gain of b is 1, taking b wins 1 and loses 1. It is worth 0.

Therefore the gain is always 0 or 1. **It is 1 exactly if some child loses nothing by being alone.**

**The tree in arrays.** Each node needs the list of its neighbours. A list object for each of 200,000 nodes, with an `Integer` object for most numbers, is possible but heavy. Three `int` arrays do the same. Each edge is stored as two **links**, one for each direction.

```text
Example 1, edges 1-2, 1-3, 3-4, 3-5

link e         1   2   3   4   5   6   7   8
to[e]          2   1   3   1   4   3   5   3   where the link leads
next[e]        0   0   1   0   4   0   5   0   next link of the same node

node v         1   2   3   4   5
head[v]        3   2   7   6   8              the first link of v

neighbours of 3:  link 7 -> 5,  link 5 -> 4,  link 4 -> 1,  end (0)
```

Notice that link 7 is the newest link of node 3, and it comes first. New links are always put at the front. The order of the neighbours does not matter here.

#### Algorithm

1. Read the edges into `head`, `next` and `to`.
2. `solve(v, parent)`: for each neighbour c except the parent, call `solve(c, v)`. Then add `best[c]` to `alone[v]`, and let `gain` be the larger of `gain` and `1 + alone[c] - best[c]`.
3. Set `best[v] = alone[v] + gain`.
4. Call `solve(1, 0)` and print `best[1]`.

#### Why it is correct

- **It ends at the leaves:** a leaf has no children, so both results are 0. That is right, since there is no edge in its part.
- **v alone:** then no chosen edge touches v. The parts below the children have no node in common, so each can choose independently, and the best sum is the sum of the best values.
- **v with a partner:** the partner is one child c. In the part of c, the node c must not have another partner, so the best there is `alone[c]`. The other children are free. The table tries all children as c.
- **Nothing is missing:** v is alone or has exactly one partner. There is no third case.

For the root, the part below it is the whole tree. So `best[1]` is the answer.

#### Dry run

Example 2, in the order in which the calls finish.

| Node v | Children | `alone[v]` | Gain | `best[v]` | Reason |
|---|---|---|---|---|---|
| 7 | none | 0 | 0 | 0 | a leaf |
| 6 | 7 | 0 | 1 + 0 − 0 = 1 | 1 | take 7 |
| 3 | 6 | 1 | 1 + 0 − 1 = 0 | 1 | taking 6 would destroy the pair 6–7 |
| 5 | none | 0 | 0 | 0 | a leaf |
| 4 | none | 0 | 0 | 0 | a leaf |
| 2 | 5, 4 | 0 | 1 | 1 | take one of the leaves |
| 1 | 3, 2 | 1 + 1 = 2 | 1 + 1 − 1 = 1 with 3, and 1 + 0 − 1 = 0 with 2 | 3 | take 3, which loses nothing |

The program prints `3`.

#### Java code

```java title="Approach 2: two results per node (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;
    static int[] alone, best;                               // the two results of each node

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

        alone = new int[n + 1];
        best = new int[n + 1];
        solve(1, 0);
        System.out.println(best[1]);
    }

    /** Fills alone[] and best[] for v and everything below it. */
    static void solve(int v, int parent) {
        int gain = 0;
        for (int e = head[v]; e != 0; e = next[e]) {
            int c = to[e];
            if (c == parent) continue;
            solve(c, v);
            alone[v] += best[c];                            // v has no partner below: c may do its best
            gain = Math.max(gain, 1 + alone[c] - best[c]);  // pair v with c: c must be alone below
        }
        best[v] = alone[v] + gain;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** There is one call per node. Each of the 2(n − 1) links is looked at once.

#### Space complexity

**O(n)** for the arrays, plus **O(h) for the call stack**, where h is the number of levels below the root. For a chain with node 1 at its end, h = n.

I tried chains with JDK 17 and default settings on my laptop, four times each. 12,000 nodes worked every time, 15,000 failed once with a `StackOverflowError`, and 20,000 failed every time. The limit depends on the machine and the settings. 200,000 nodes in a chain are allowed, so this program is not safe.

#### The bridge to the next approach

> "The table is right, and it needs only one visit per node. The open calls are the problem. A node needs the results of its children, nothing more. So I need an order in which children come before their parent. I get it as in Subordinates: a list from the root down, read backwards."

### Approach 3: The same table without recursion

#### What I say out loud

> "First I write all nodes into a list, starting with the root. For each node in the list I append its neighbours, except its parent. I store the parents on the way. Then I go through the list from the back. When a node is taken, all of its children have reported. So I can work out its best value, and report to its parent."

#### Intuition

In Approach 2 the parent asks its children. Here each child delivers its two contributions to the parent, without being asked.

```text
list of Example 2:         1  3  2  6  5  4  7
taken from the back:       7  4  5  6  2  3        the root 1 is last

a child v delivers to its parent p:
    alone[p]  grows by  best[v]
    gain[p]   becomes at least  1 + alone[v] - best[v]
```

Notice that `best` needs no array now. It is worked out when the node is taken, delivered, and then forgotten.

#### Algorithm

1. Read the edges into `head`, `next` and `to`.
2. Build `order` and `parent`: start with node 1, and append the neighbours of each node except its parent.
3. For i from n − 1 down to 1, with v = `order[i]` and p = `parent[v]`: `best = alone[v] + gain[v]`. Add it to `alone[p]`, and update `gain[p]`.
4. Print `alone[1] + gain[1]`.

#### Why it is correct

A node is appended to the list when its parent is visited. So it stands further right than its parent, and it is taken earlier on the way back. When v is taken, all children of v have delivered, so `alone[v]` and `gain[v]` have the same values as at the end of the loop in Approach 2. The rest is the same calculation.

#### Dry run

Example 2, the way back.

| v | p | `alone[v]` | `gain[v]` | `best` | Then `alone[p]` | Then `gain[p]` |
|---|---|---|---|---|---|---|
| 7 | 6 | 0 | 0 | 0 | 0 | 1 |
| 4 | 2 | 0 | 0 | 0 | 0 | 1 |
| 5 | 2 | 0 | 0 | 0 | 0 | 1 |
| 6 | 3 | 0 | 1 | 1 | 1 | 0 |
| 2 | 1 | 0 | 1 | 1 | 1 | 0 |
| 3 | 1 | 1 | 0 | 1 | 2 | 1 |

At the end `alone[1] + gain[1]` = 2 + 1, and the program prints `3`.

#### Java code

```java title="Approach 3: the same table without recursion"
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
        int size = 1;
        for (int i = 0; i < n; i++) {                       // parents stand before their children
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;           // the way we came from
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }

        int[] alone = new int[n + 1], gain = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // children before their parent
            int v = order[i], p = parent[v];
            int best = alone[v] + gain[v];                  // all children of v have reported
            alone[p] += best;
            gain[p] = Math.max(gain[p], 1 + alone[v] - best);
        }
        System.out.println(alone[1] + gain[1]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n)**: n − 1 steps for reading, 2(n − 1) links for the list, and n − 1 steps on the way back. For n = 200,000 that is about a million simple operations, for every shape of the tree.

#### Space complexity

**O(n)**: `next` and `to` with 2n places, and `head`, `order`, `parent`, `alone` and `gain` with about n places. That is 9n `int` values, about 7 MB. There is no recursion.

#### The bridge to the next approach

> "This is a complete solution. But look at the column gain: it's always 0 or 1. A gain of 1 means that the node has found a partner below. And the rule for the gain says: take a child that loses nothing, so a child that is still alone. Which child it is doesn't matter. So the numbers are too much. One yes or no per node is enough: has it got a partner? And if a child without a partner meets a parent without a partner, they form a pair."

### Approach 4: From the leaves up, pair whoever is free (recommended)

#### What I say out loud

> "I start at the leaves. A leaf has only one possible partner, its parent. If the parent is free, I make the pair at once. It can't be a mistake: the parent can have only one partner, and the leaf is the partner that is of no use to anybody else. Then I go on upwards in the same way."

#### Intuition

A method that makes a decision at once and never changes it is called **greedy**. Such a method needs a proof, because we have seen a bad greedy already: on a chain of four nodes, taking the middle edge first is wrong.

The difference is the place where we begin. Compare the two ends of an edge between a leaf and its parent.

```text
         x                 The leaf v can only be used by p.
         |                 The parent p can be used by v, w or x.
         p
        / \                Giving p to v costs p,
       v   w               and keeps x free for somebody else.
```

Now the steps for Example 2, in the order `7 4 5 6 2 3`. A star marks a node with a partner.

```text
start             take 7             take 4             take 3
                  pair 7-6           pair 4-2           pair 3-1

    1                 1                  1                  1*
   / \               / \                / \                / \
  2   3             2   3              2*  3              2*  3*
 / \   \           / \   \            / \   \            / \   \
4   5   6         4   5   6*         4*  5   6*         4*  5   6*
         \                 \                  \                  \
          7                 7*                 7*                 7*
```

Notice the nodes that make no pair when they are taken. Node 5 comes too late, since 2 has a partner. And 6 and 2 have partners already.

#### Algorithm

1. Read the edges and build `order` and `parent` as in Approach 3.
2. For i from n − 1 down to 1, with v = `order[i]` and p = `parent[v]`: if neither v nor p has a partner, mark both as used, and count one pair.
3. Print the number of pairs.

#### Why it is correct

**First, a taken node is a leaf of what is left.** Suppose v is taken and is still free. Then none of its children is free: a free child would have made a pair with v when it was taken before. So all neighbours of v below are used up. The only possible partner of v is its parent p.

**Then the exchange.** Look at the nodes that are still free, and at a largest matching M among them. Suppose p is free too. I claim that the pair v–p is as good as anything.

- If M contains v–p, there is nothing to show.
- If M does not contain v–p, then v has no partner in M, since p is the only candidate. If p had no partner either, we could add v–p and get more pairs. That is impossible, because M is a largest one. So p has another partner x. Take the pair p–x out and put v–p in. The number of pairs is the same, and nobody is used twice, as v was free.

```text
M:           x === p     v           after the exchange:   x     p === v
```

So there is always a largest matching that contains v–p. We take this pair, remove both nodes, and have the same problem with fewer nodes. If p is not free, v can't have a partner any more, and skipping it loses nothing.

**The 30-second version to say to the interviewer:**

> "I go from the leaves to the root. When I take a node that has no partner, all of its children are used, so only the parent is left for it. If the parent is free, I pair them. This is safe. Take any best solution. If the parent has another partner there, I exchange this partner for my node, and the number of pairs stays the same. So some best solution contains my pair, and I can go on with the rest."

#### Dry run

Example 2. The list is `1 3 2 6 5 4 7`.

| i | v | p | v used? | p used? | Decision | Pairs |
|---|---|---|---|---|---|---|
| 6 | 7 | 6 | no | no | pair 7–6 | 1 |
| 5 | 4 | 2 | no | no | pair 4–2 | 2 |
| 4 | 5 | 2 | no | yes | 5 stays alone | 2 |
| 3 | 6 | 3 | yes | no | 6 has a partner | 2 |
| 2 | 2 | 1 | yes | no | 2 has a partner | 2 |
| 1 | 3 | 1 | no | no | pair 3–1 | 3 |

The program prints `3`. Compare it with Approach 3: the parents that got a partner from below, 6, 2 and 1, are the nodes with gain 1.

#### Java code

```java title="Approach 4: from the leaves up, pair whoever is free (recommended)"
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
        int size = 1;
        for (int i = 0; i < n; i++) {                       // parents stand before their children
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;           // the way we came from
                parent[to[e]] = v;
                order[size++] = to[e];
            }
        }

        boolean[] used = new boolean[n + 1];                // used[v] = v has a partner
        int pairs = 0;
        for (int i = n - 1; i > 0; i--) {                   // from the bottom up, without the root
            int v = order[i], p = parent[v];
            if (!used[v] && !used[p]) {
                used[v] = used[p] = true;
                pairs++;
            }
        }
        System.out.println(pairs);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** The list needs n rounds and 2(n − 1) links, the way back n − 1 steps with two checks each. It is the same amount of work as in Approach 3, without the arithmetic.

#### Space complexity

**O(n)**: `head`, `next`, `to`, `order` and `parent` are 7n `int` values, about 5.6 MB, plus n `boolean` values. There is no recursion.

## 5. Comparison table

n = number of nodes, h = number of levels when the tree hangs at node 1 (between 1 and n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take or leave each edge | exponential, except for special trees such as stars | O(2^n) | O(n) |
| 2. Two results per node | O(n) | O(n) | O(n) arrays, calls h deep |
| 3. The table without recursion | O(n) | O(n) | O(n), 9n `int` values |
| 4. Pair from the leaves up | O(n) | O(n) | O(n), 7n `int` values and n marks |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take or leave | Needs no idea about trees, works for every graph | Hopeless from about 45 nodes in a chain | As a reference for tests |
| 2. Two results per node | The reasoning needs no trick; can be extended | Overflows the call stack for a long chain | To explain the table, or if the depth is small |
| 3. Table without recursion | Safe for every shape; also works when edges have values | More to write than Approach 4 | If each edge has a weight |
| 4. From the leaves up | Shortest decision, one mark per node | Needs a proof; only counts pairs, no weights | The answer for this problem |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, together with the exchange argument. The code is short, and the proof takes half a minute.

**If the proof does not come to your mind,** give Approach 3. It is O(n) as well, and it is right because it goes through all cases. A greedy without a reason is a guess. Say so honestly.

**Is it optimal?** Yes, in time. The program must read essentially all n − 1 edges, because one edge can change the answer. So Ω(n) is a lower bound.

**When another one is better in practice:** Approach 3, as soon as the edges have different values. Then a leaf edge may be worth little, and the exchange argument breaks. See the follow-ups.

**Where to stop:** after Approach 4. There is nothing left to win.

## 7. Interview script: code it and test it

### What I say while coding

> "Each edge is stored twice, once for each end. So `next` and `to` need 2(n − 1) places, and I start with link 1, since 0 means the end of a list. 2n places are enough."

> "The list `order` starts with node 1. For each node I append the neighbours, but not the parent. In a tree that is the only neighbour which is in the list already, so I need no array of visited nodes."

> "`parent[1]` stays 0, and there's no node 0. So for the root no neighbour is skipped."

> "Now the way back. The loop stops before the root, because the root has no parent. All pairs are found by the child."

> "I check both ends. v may have found a partner among its children, and p may have been taken by another child."

### Testing out loud

**A normal case, Example 1:** the list is `1 3 2 5 4`. Backwards: 4 and 3 are free, pair 1. Node 5: 3 is used. Node 2 and node 1 are free, pair 2. Node 3 is used. It prints `2`. Correct.

**One node:** there are no edges. The list is `1`, and the loop starts at i = 0, so it doesn't run. It prints `0`. Correct.

**Two nodes:** the list is `1 2`. 2 and 1 are free. It prints `1`. Correct.

**A star with the centre 1 and 5 nodes:** the list is `1 5 4 3 2`. Node 2 gets node 1. For 3, 4 and 5 the parent is used. It prints `1`. Correct.

**The chain of 4 with the edges `2 3`, `1 2`, `3 4`:** the list is `1 2 3 4`. 4 takes 3, node 3 is used, 2 takes 1. It prints `2`. The order of the input has no influence on the decisions. Correct.

**A chain of 5:** 5 takes 4, node 4 is used, 3 takes 2, node 2 is used. Node 1 stays alone. It prints `2`. Correct.

**A chain of 200,000 nodes:** every second node from the end takes its parent. It prints `100000`. There is no recursion, so the depth is harmless. My tests run this case.

**Official tests:** all four approaches pass the 7 CSES tests stored with this site. They have at most 10 nodes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Meaning of matching, a stuck choice is not a largest one |
| First idea | 4 min | Take or leave, why it is exponential |
| Table | 8 min | Two results per node, the rule, depth of the recursion |
| From table to greedy | 5 min | The gain is 0 or 1, a leaf takes its parent |
| Proof | 4 min | The exchange |
| Code | 8 min | Links, list, way back |
| Test | 4 min | n = 1, star, chain of 4 |
| Challenges and follow-ups | 6 min | Weights, other order, printing the pairs |
| Reserve | 2 min | |

**Where the time should go:** into the reason. Many people guess the greedy. The interviewer wants to hear why a pair at the leaves can't be a mistake.

**If you get stuck:**

1. Take a chain of four nodes and make the wrong choice on purpose. Ask what the outer nodes needed.
2. If the table has one number per node and the rule doesn't work out, ask what the parent can't see. The missing fact is whether the child is free.
3. If the greedy feels right, but you can't prove it, run it by hand on two small trees, and compare with the table.

## 9. Interviewer challenges

### About the greedy

#### Would it also work from the root down?

**What they are testing:** whether the direction is a detail or the heart of the method.

**How to reason:** take the root and one of its children as a pair. Who might lose their only partner?

**What I say:** "No. The root has several possible partners, but a leaf has only one. If I pair from the top, I may take away the only partner of a leaf. In Example 1, going down I would pair 3 with 1 first. Then 2, 4 and 5 have nobody left. I tried it: the program prints 1 instead of 2."

**Nuance:** on some trees both directions give the same number, for example on Example 2. So one passing test says nothing about the direction.

#### Two leaves have the same parent. Does it matter which one gets it?

**What they are testing:** whether you understand what the exchange argument says about ties.

**How to reason:** what is different for the rest of the tree after one choice or the other?

**What I say:** "Nothing is different. The parent is used, one leaf has a partner, and the other one stays alone. Both leaves have no other neighbour, so the rest of the tree sees the same situation. The number of pairs is the same, only the list of pairs differs."

**Nuance:** if the output were the list of pairs, there could be several right answers, and a test would have to check the rule instead of comparing texts.

### About the table

#### Why isn't one number per node enough for the table?

**What they are testing:** whether you can find the right state.

**How to reason:** take two parts with the same best value, one where the top node is free and one where it isn't.

**What I say:** "The parent has to know if the child is available. Take node 3 and node 2 in Example 2. Both have the best value 1. But 3 is free in its best solution, and 2 isn't. For the root, 3 is worth one more pair, and 2 is worth nothing. With one number they would look the same."

**Nuance:** since the two numbers differ by at most 1, one number and one yes-or-no mark are enough. That is what the greedy stores: one common counter, and a mark per node.

#### You chose node 1 as the root. Could another root give another answer?

**What they are testing:** whether you separate the problem from your way of solving it.

**How to reason:** does the definition of a matching mention a root?

**What I say:** "The number can't change. The largest matching is a property of the tree, and the root is only my way of ordering the nodes. The proof works for any root. The chosen pairs can be different, though."

**Nuance:** in problems such as [[cses-tree-distances-ii|Tree Distances II]], the question itself changes with the root. There one pass is not enough.

## 10. Follow-up questions the interviewer might ask

**"Each edge has a value. Find the largest total value."**
The greedy fails: in a chain with the values 1, 5, 1 it takes both outer edges for 2, and the best is 5. The table still works. The pair v–c is worth `value + alone[c] - best[c]`, and the gain is the largest of these values, or 0. O(n) time and space, with `long` for large values.

**"Print the pairs."**
In Approach 4, output v and p whenever a pair is made. O(n) time. In Approach 3, store for each node the child that gave the gain, and walk down once from the root.

**"Can all nodes be paired?"**
That is a perfect matching. Run Approach 4, and compare twice the number of pairs with n. You can stop earlier: as soon as a node is free and its parent is used, the answer is no. O(n) time. A tree has at most one perfect matching, because each leaf forces its pair.

**"Choose as many nodes as possible, so that no two of them are neighbours."**
Again from the leaves up: a leaf is always a good choice, and it blocks its parent. O(n) time. For a tree, this number is n minus the size of the largest matching. This follows from a theorem of Kőnig, and my tests use it as a second way to compute the answer.

**"What if the graph is not a tree?"**
Then there may be no leaf, and the greedy has no safe start. If the nodes can be split into two groups, with edges only between the groups, augmenting paths solve it: see [[cses-school-dance|School Dance]]. For general graphs there is Edmonds' blossom algorithm, which I would name and not write in an interview.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking edges in the order of the input.** For the edges `2 3`, `1 2`, `3 4` this gives `1` instead of `2`, and for Example 2 it gives `2` instead of `3` (verified). Nothing can be added at the end, but that is not the same as the largest number.
- **Greedy from the root down.** For Example 1 it gives `1` instead of `2` (verified).
- **Adding the gains of all children.** A node has only one partner. With `gain[p] += …` in Approach 3, a star of 5 nodes gives `4` instead of `1` (verified). Both examples still give the right result, so test a star.
- **Presenting the greedy without a reason.** The interviewer will ask. Have the exchange ready.

### Implementation mistakes

> [!MISTAKE] Letting the way back include the root
> With `i >= 0`, node 1 is taken too, and its parent is the "node" 0, which is always free at that moment. If node 1 is free, a pair with nobody is counted. For n = 1 the program prints `1` instead of `0`, and for a chain of 3 it prints `2` instead of `1` (verified). Both examples hide the mistake, because node 1 has a partner there.

- **Checking only the parent.** Without `!used[v]`, node 6 in Example 2 gets the partner 3, although it is paired with 7. The program prints `4` (verified).
- **Too little space for the links.** Each edge needs two. With `new int[n]` for `next`, Example 1 stops with an `ArrayIndexOutOfBoundsException` for index 5 (verified).
- **Starting with link 0.** The value 0 marks the end of a list, so link 0 would never be found.
- **Forgetting to skip the parent.** Then the parent is appended again as a child of its child, and the list runs over its end.

## 12. Pattern recognition

**The pattern:** decisions on a tree from the bottom to the top. In general with a small table per node (tree DP), and with a greedy rule if an exchange argument shows that a leaf can decide at once.

**Signals in the problem statement:**

- Choose edges or nodes of a tree under a rule that concerns only neighbours.
- "Maximum number" or "minimum number", and no values on the edges.
- A leaf has only one possibility, so it forces something.
- Up to 2 · 10^5 nodes: linear or n log n, and no deep recursion.

**Related problems in this list:**

- [[cses-subordinates|Subordinates]]: the same list and way back, with a sum instead of a decision.
- [[nc-house-robber-iii|House Robber III]]: chooses nodes instead of edges, with two states per node.
- [[cses-creating-offices|Creating Offices]]: another greedy from the deepest nodes up.
- [[cses-school-dance|School Dance]]: the largest matching between two groups, where no leaf helps.
- [[cses-finding-a-centroid|Finding a Centroid]]: also decides on the way back, with sizes.

**Takeaway:** begin where there is no choice. In a tree, that is at the leaves.

## 13. 60-second revision card

**Key insight:** a leaf can only be paired with its parent. Some largest matching contains this pair, so take it at once.

**Invariant:** when a node is taken on the way back and is still free, all of its children are used. Only the parent is left.

**Complexity:** O(n) time, O(n) space, no recursion.

**Code skeleton:**

```java title="Tree Matching from the leaves up"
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
        boolean[] used = new boolean[n + 1];
        int pairs = 0;
        for (int i = n - 1; i > 0; i--) {
            int v = order[i], p = parent[v];
            if (used[v] || used[p]) continue;
            used[v] = used[p] = true;
            pairs++;
        }
        System.out.println(pairs);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- From the leaves up, not from the root down, and not in the order of the input.
- Check that both ends are free.
- Stop before the root: it has no parent.
- Two links per edge, starting with link 1.

**What to say in one breath:** "I list the nodes from the root down and go back from the end. If a node and its parent are both free, I pair them. It's safe, because the node has no other partner left, and in any best solution I could exchange the parent's partner for it. That's linear. If edges had weights, I'd keep two numbers per node instead."
