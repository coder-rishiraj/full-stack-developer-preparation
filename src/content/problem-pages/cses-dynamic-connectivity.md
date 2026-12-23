---
problemId: cses-dynamic-connectivity
title: Dynamic Connectivity
source: cses
sourceUrl: https://cses.fi/problemset/task/2133
difficulty: hard
patterns: [advanced, offline-queries, divide-and-conquer, segment-tree, union-find]
relatedLessons: [a12-segment-trees, a8-union-find, a8-connected-components, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 55
---

## 1. Problem restatement

You have a graph with n nodes and m edges. Edges work in both directions, and there is never more than one edge between two nodes. Then k events follow. Each event does one of two things:

- `1 a b`: a new edge between a and b is created.
- `2 a b`: the existing edge between a and b is removed.

A **component** is a group of nodes that are connected with each other, directly or through other nodes, and with nobody else. Print the number of components before the first event, and again after every event. That is k + 1 numbers.

**Example 1** (the CSES example)

```text
Input            Output
5 3 3            2 2 2 1
1 4
2 3
3 5
1 2 5
2 3 5
1 1 2
```

At first, the components are {1, 4} and {2, 3, 5}. The new edge 2–5 lies inside a component and changes nothing. Then the edge 3–5 is removed. Node 5 is still connected, now through 2–5. At last, the edge 1–2 joins the two components.

**Example 2** (an extra example)

- Input: `4 2 7`, the edges `1 2` and `2 3`, then the events `1 3 1`, `2 1 2`, `1 4 1`, `2 3 2`, `1 2 1`, `2 1 4`, `2 1 3`
- Output: `2 2 2 1 2 1 2 3`
- Why: the edge 3–1 closes a circle, so removing 1–2 does no harm. Removing 3–2 cuts off node 2, and the edge 2–1 brings it back. In the last two events, first node 4 and then node 3 is cut off. The edge between 1 and 2 is created, removed and created again, and it is written once as `1 2` and once as `2 1`.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m, k ≤ 10^5.
- 1 ≤ a, b ≤ n.
- A new edge is only created between two nodes without an edge, and only existing edges are removed.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Without removals, this would be a standard exercise. So the whole question is what to do about removals.

**How to practise**

1. Set a timer for 55 minutes and talk out loud.
2. Solve the version in which edges are only added. Which data structure do you use?
3. Explain with a drawing why removing an edge is harder than adding one.
4. The output is printed at the end. What do you know about each edge, if you read the whole input first?
5. Test with both examples, with an edge that is removed and created again, and with a graph that loses all its edges.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Read all events first. Then you know for each edge from when to when it exists. Draw time as a line from left to right, and each edge as a bar above it. For one moment, you need exactly the bars above this moment. Which bars do two neighbouring moments share?

> [!HINT] Hint 2: the kind of tool you need
> Union-find can only add edges. But it can take back the newest one, if you remember what it changed. So you need an order of work in which the newest edge is always the first one that has to go, as in a stack. Think of cutting the time into two halves, again and again.

> [!HINT] Hint 3: almost the whole plan
> Build a segment tree over the times 0 to k. Hang each edge on the few tree nodes that together make up its lifetime. Walk through the tree from the root. On entering a node, join its edges in the union-find and put each change on a stack. At a leaf, the answer is n minus the number of changes on the stack. On leaving a node, take back its changes. Use union by size, but no path compression, so that a change is one single link.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2 2 2 1
- [ ] Example 2 works, where one edge exists in two separate periods
- [ ] `2 5` and `5 2` are the same edge for my program
- [ ] I print k + 1 numbers, not k
- [ ] I can say how many steps one edge costs at most in my solution

## 3. Interview script: understand the problem (≈4 min)

**Me:** So edges come and go, and after each event I need the number of components. Let me think about additions first. I keep groups of nodes. An edge between two groups makes one group out of two, and the number goes down by one. An edge inside a group changes nothing.

**Interviewer:** Right. And removals?

**Me:** They are harder. When an edge is removed, the group may fall apart, or it may not. That depends on whether there is another way around.

```text
remove 2-3 from a line:              remove 2-3 from a ring:

1 --- 2 -x- 3 --- 4                  1 --- 2 -x- 3 --- 4
                                     |                 |
two components                       +-----------------+
                                     still one component
```

**Me:** The groups alone don't tell me which case I have. Union-find forgets which edges made a group. So I can't take out an edge from the middle of the history.

**Interviewer:** Do you have to answer immediately?

**Me:** That's my question for you. The output comes at the end. May I read all events before I answer the first one?

**Interviewer:** Yes, you may.

**Me:** That helps a lot. Then I know the lifetime of every edge in advance. An edge that is created by event 3 and removed by event 7 exists at the times 3, 4, 5 and 6.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m, k ≤ 10^5 | Counting from scratch costs up to 300,000 steps for each of 100,001 times. That is 3 · 10^10, too much. |
| At most one edge between two nodes | A pair of nodes is enough to identify an edge. |
| Only existing edges are removed | Every removal has exactly one matching creation, or an edge from the start. |
| Time limit 1 s | O((m + k) log k · log n) is about 200,000 · 17 · 17 = 5.8 · 10^7 as a careful upper guess. That's possible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All events may be read first | The answers can be worked out in another order. This is called **offline**. |
| A node without edges is a component of its own | With no edges at all, the answer is n. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| An edge may be given as `2 5` and removed as `5 2` | The graph is undirected. I store the smaller node first. |
| The same edge may be created again after a removal | The statement doesn't forbid it. It then has several separate lifetimes. |

### Edge cases I will keep in mind

- Two nodes, and the only edge is removed.
- The same edge is removed and created several times, with its nodes in both orders.
- A removal that doesn't change the number, because there is a way around.
- All edges are gone at the end, so the answer is n.
- Only creations and no removal.

## 4. Think out loud: from first idea to best solution

> "Counting from scratch after each event is correct and slow. Most edges don't change from one event to the next, so I can prepare them once for a whole block of events. That's the first real improvement. Then I ask whether I can do the same on all levels: edges that exist for the whole time, for half of it, for a quarter. For this I need a union-find that can take back its newest changes."

### Approach 1: Count from scratch after every event (too slow)

#### What I say out loud

> "I keep the set of existing edges. After each event, I start with n single nodes and join the ends of every edge. Each join that connects two different groups makes the number smaller by one."

#### Intuition

A removal is hard only if I want to repair an old result. If I throw the old result away, there is nothing to repair.

For the joining I use **union-find**: each node points to a parent, and the node at the top of a group is its root. Two nodes are in the same group if they have the same root. Joining two groups means that one root points to the other. [[cses-road-construction|Road Construction]] and [[a8-union-find|the lesson about union-find]] explain it from the beginning.

#### Algorithm

1. Store the edges in a set. An edge is one number, made of its smaller and its larger node.
2. Count the components and print the result.
3. For each event, add or remove the edge in the set. Count again and print.

To count: start with `components = n`. For each edge, find the two roots. If they are different, join them and subtract 1.

#### Why it is correct

After each event, the set contains exactly the existing edges. An edge between two groups joins them, so there is one component fewer. An edge inside a group changes nothing. After all edges, the groups are exactly the components.

#### Dry run

Example 1.

| Time | Event | Edges in the set | Count |
|---|---|---|---|
| 0 | none | 1–4, 2–3, 3–5 | 5 − 3 = 2 |
| 1 | create 2–5 | 1–4, 2–3, 2–5, 3–5 | 5 − 3 = 2 (one edge closes a circle) |
| 2 | remove 3–5 | 1–4, 2–3, 2–5 | 5 − 3 = 2 |
| 3 | create 1–2 | 1–2, 1–4, 2–3, 2–5 | 5 − 4 = 1 |

The edges 1–4 and 2–3 are joined again in every row.

#### Java code

```java title="Approach 1: count from scratch after every event (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        Set<Long> edges = new HashSet<>();                  // the edges that exist now
        for (int i = 0; i < m; i++) edges.add(key(read(in), read(in)));

        StringBuilder out = new StringBuilder();
        out.append(recount(n, edges));
        for (int i = 1; i <= k; i++) {
            int type = read(in);
            long edge = key(read(in), read(in));
            if (type == 1) edges.add(edge);
            else edges.remove(edge);
            out.append(' ').append(recount(n, edges));
        }
        System.out.println(out);
    }

    /** One number for an edge. The smaller node comes first, so "2 5" and "5 2" are the same edge. */
    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    /** Starts with n single nodes. Each edge that joins two groups makes one group fewer. */
    static int recount(int n, Set<Long> edges) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        int components = n;
        for (long edge : edges) {
            int a = find(parent, (int) (edge / 1_000_000)), b = find(parent, (int) (edge % 1_000_000));
            if (a != b) {
                parent[a] = b;
                components--;
            }
        }
        return components;
    }

    /** The representative of the node's group. */
    static int find(int[] parent, int v) {
        while (parent[v] != v) {
            parent[v] = parent[parent[v]];                  // shorten the way for later calls
            v = parent[v];
        }
        return v;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`key` puts two nodes into one `long`. Node numbers have at most six digits, so the last six digits hold the larger node.

#### Time complexity

**O(k · (n + (m + k) · log n))** in the worst case. For each of the k + 1 times, the program resets n nodes and goes through up to m + k edges. The `log n` is a safe limit for the average cost of a `find` that shortens the ways; in practice it is a few steps. For the largest input this is more than 10^10 steps.

#### Space complexity

**O(n + m + k)** for the set and the parents.

#### The bridge to the next approach

> "Between two neighbouring times, one single edge changes. All other edges are joined again for nothing. So I take a block of some hundred events together. Edges that don't change inside the block can be joined once for all these events. Only the few edges that are touched in the block must be handled for each event."

### Approach 2: Blocks of events

#### What I say out loud

> "I cut the time into blocks. An edge that is touched by an event of the block is busy. All other existing edges stay the same during the whole block. I join these once. Then, for each event in the block, I join only the busy edges that exist at this moment. There are at most as many busy edges as events in the block."

#### Intuition

After the quiet edges are joined, the graph has shrunk to some groups. Only the groups at the ends of the busy edges matter now. There are at most two for each busy edge. I give them the small numbers 1, 2, 3, … Then each event needs only a very small union-find.

```text
Example 1, block with the times 0, 1, 2:   busy edges: 2-5 and 3-5

quiet edges 1-4, 2-3 joined once:    {1 4}   {2 3}   {5}     3 groups
groups at the busy edges:                      1      2      small numbers

time 0    3-5 exists          1-2        3 - 1 = 2
time 1    2-5, 3-5 exist      1-2, 1-2   3 - 1 = 2
time 2    2-5 exists          1-2        3 - 1 = 2
```

Notice that both busy edges look the same after the shrinking: each connects group 1 with group 2.

#### Algorithm

1. Give each pair of nodes that occurs a number, and store for each event the number of its edge.
2. Cut the times 0 to k into blocks of about √(n + number of edges) times.
3. For each block, mark the busy edges. Join all existing edges that are not busy. Let `base` be the number of groups.
4. Give small numbers to the groups at the ends of the busy edges.
5. For each time in the block: switch the edge of the event on or off. Start with `components = base`. Reset the small union-find, and join the busy edges that exist now. Each successful join subtracts 1.

#### Why it is correct

At each time in the block, the existing edges are the quiet ones and those busy ones that exist now. The result doesn't depend on the order in which edges are joined. So I may join the quiet ones first. After that, a busy edge between two nodes acts like an edge between their two groups. The groups without busy edges can't change in this block, and they are counted in `base`.

An edge is quiet only if no event in the block touches it. So its state at the beginning of the block is its state during the whole block.

#### Dry run

Example 1. There are 5 nodes and 5 different edges, so a block has √10 = 3 times, rounded down.

| Block | Quiet edges | Groups (`base`) | Time | Busy edges that exist | Output |
|---|---|---|---|---|---|
| 0 to 2 | 1–4, 2–3 | 3 | 0 | 3–5 | 2 |
| | | | 1 | 2–5, 3–5 | 2 |
| | | | 2 | 2–5 | 2 |
| 3 to 3 | 1–4, 2–3, 2–5 | 2 | 3 | 1–2 | 1 |

In the second block, the edge 2–5 has become a quiet edge.

#### Java code

```java title="Approach 2: blocks of events"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        Map<Long, Integer> ids = new HashMap<>();           // each pair of nodes gets one id
        int[] a = new int[m + k], b = new int[m + k];
        boolean[] exists = new boolean[m + k];
        int[] changed = new int[k + 1];                     // changed[i]: the edge of event i
        for (int i = 1 - m; i <= k; i++) {                  // first the m edges, then the k events
            if (i > 0) read(in);                            // the type: every event flips its edge
            int u = read(in), v = read(in);
            long key = Math.min(u, v) * 1_000_000L + Math.max(u, v);
            Integer id = ids.get(key);
            if (id == null) {
                id = ids.size();
                ids.put(key, id);
                a[id] = u;
                b[id] = v;
            }
            if (i > 0) changed[i] = id;
            else exists[id] = true;
        }

        int edges = ids.size();
        int block = (int) Math.sqrt(n + edges);
        int[] parent = new int[n + 1], number = new int[n + 1], small = new int[2 * block + 1];
        StringBuilder out = new StringBuilder();
        for (int from = 0; from <= k; from += block) {      // the block holds the times from..to
            int to = Math.min(k, from + block - 1);
            boolean[] busy = new boolean[edges];            // edges that change inside this block
            for (int i = Math.max(1, from); i <= to; i++) busy[changed[i]] = true;

            // 1. Join everything that stays the same during the whole block.
            for (int v = 1; v <= n; v++) parent[v] = v;
            int base = n;
            for (int e = 0; e < edges; e++) {
                if (exists[e] && !busy[e] && union(parent, a[e], b[e])) base--;
            }
            // 2. Number the groups that touch a busy edge: 1, 2, 3, ...
            int[] list = new int[block], left = new int[block], right = new int[block];
            int count = 0, groups = 0;
            for (int v = 1; v <= n; v++) number[v] = 0;
            for (int i = Math.max(1, from); i <= to; i++) {
                int e = changed[i];
                if (!busy[e]) continue;                     // this edge is already in the list
                busy[e] = false;
                int u = find(parent, a[e]), v = find(parent, b[e]);
                if (number[u] == 0) number[u] = ++groups;
                if (number[v] == 0) number[v] = ++groups;
                list[count] = e;
                left[count] = number[u];
                right[count++] = number[v];
            }
            // 3. For each time, join only the busy edges, on the small numbers.
            for (int i = from; i <= to; i++) {
                if (i > 0) exists[changed[i]] = !exists[changed[i]];
                for (int g = 1; g <= groups; g++) small[g] = g;
                int components = base;
                for (int j = 0; j < count; j++) {
                    if (exists[list[j]] && union(small, left[j], right[j])) components--;
                }
                out.append(components).append(' ');
            }
        }
        System.out.println(out.toString().trim());
    }

    /** Joins the groups of a and b. Returns false if they were already one group. */
    static boolean union(int[] parent, int a, int b) {
        a = find(parent, a);
        b = find(parent, b);
        parent[a] = b;
        return a != b;
    }

    /** The representative of the node's group. */
    static int find(int[] parent, int v) {
        while (parent[v] != v) {
            parent[v] = parent[parent[v]];                  // shorten the way for later calls
            v = parent[v];
        }
        return v;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The events don't need their type. Every event switches its edge: from existing to not existing, or the other way round.

#### Time complexity

Let E be the number of different edges, at most m + k, and B the length of a block. Each of the k / B blocks costs O(n + E) finds and resets, and each time costs O(B) finds. With B = √(n + E), this is **O((n + E + k) · √(n + E))** finds. One `find` costs O(log n) on average as a safe limit, and usually a few steps.

I counted the calls of `find` in files with n = 65,536 or 100,000 and k = 100,000: between 26 and 45 million. My laptop needed between 0.2 and 0.8 seconds. This is one laptop, and it is close to the limit of 1 second.

#### Space complexity

**O(n + m + k)**.

#### The bridge to the next approach

> "The blocks have one fixed length. An edge that lives through many blocks is joined again in each of them. And a busy edge is joined for each event of the block, although it may live through half of it. I'd like to have long blocks for long lives and short blocks for short lives. So: the whole time is one block, its halves are blocks, their halves too, and so on. When I go from a large block into a smaller one, I keep the edges that are joined already. When I come back, I must remove what I added inside. That's always the newest part, so a stack is enough."

### Approach 3: A segment tree over time, and a union-find with undo (recommended)

#### What I say out loud

> "I read everything and find the lifetime of each edge. I build a segment tree over the times and hang each edge on the nodes that make up its lifetime. Then I walk through this tree. On the way down, I join the edges of the node. At a leaf, all edges that exist at this time are joined, so I can read off the answer. On the way back up, I undo the joins of the node."

#### Intuition

There are two ideas.

**First idea: where an edge hangs.** A [[a12-segment-trees|segment tree]] cuts the times into halves, again and again, until each leaf is one time. An edge gets a place at each node whose times all lie in its lifetime, as high in the tree as possible. In Example 1, there are four times, 0 to 3:

```mermaid title="Example 1: the tree over the times, and the edges that hang on it"
flowchart TD
    A["times 0–3: edges 1–4 and 2–3"] --> B["times 0–1: edge 3–5"]
    A --> C["times 2–3: edge 2–5"]
    B --> D["time 0: no edge"]
    B --> E["time 1: edge 2–5"]
    C --> F["time 2: no edge"]
    C --> G["time 3: edge 1–2"]
```

Take any leaf and go up to the root. The edges on this way are exactly the edges that exist at this time. For time 1 they are 2–5, 3–5, 1–4 and 2–3. The edge 2–5 lives at the times 1, 2 and 3. It hangs on two nodes: "time 1" and "times 2–3".

**Second idea: undo.** When I go from the leaf "time 1" to the leaf "time 2", I leave the left half. The edges 2–5 and 3–5 of the left half must go, but 1–4 and 2–3 stay. The edges that go are the last ones that were joined. So the union-find works like a stack:

```text
joining the roots s (smaller tree) and t:      taking it back:

  parent[s] = t                                  size[t] -= size[s]
  size[t] += size[s]                             parent[s] = s
  push s                                         pop s
```

This works because a join changes only two entries. **Path compression** would change many more entries on the way: it shortens the ways to the root. These shorter links may go over a link that is taken back later. So I leave it out, and only use union by size: the smaller tree goes below the larger one. That alone keeps every way at most log₂ n links long.

And the count is free: at the start there are n components, and each link on the stack made one fewer. So the number of components is always n minus the height of the stack.

#### Algorithm

1. Read the edges and events. Time 0 is before the first event, and time i is after event i.
2. Keep a map from each existing edge to the time since when it exists. A creation at event i stores i. A removal at event i takes it out and gives the lifetime from the stored time to i − 1. Edges that are left at the end live until the last leaf of the tree.
3. Hang each lifetime on the segment tree over 0 to k.
4. Walk through the tree from the root. On entering a node:
   - Remember the height of the stack. Join all edges of the node.
   - At a leaf, the answer for this time is n minus the height of the stack. Otherwise visit the left and then the right child.
   - Undo joins until the stack has the remembered height.

For step 3, the range is climbed from both ends, from the leaves to the root. If the left end is a right child, its node belongs to the range alone, so take it and move on. The right end is treated in the same way, mirrored. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] proves that this gives at most two nodes per level, which together contain each time of the range exactly once.

#### Why it is correct

**Each leaf sees the right edges.** The nodes of a lifetime contain each of its times exactly once, and no other time. So for a time t, an edge hangs on the way from the root to the leaf t exactly if it exists at time t, and then exactly once.

**The union-find has the right edges.** Invariant: when the walk has entered a node and joined its edges, the union-find contains exactly the edges on the way from the root to this node. It is true at the root. On entering a child, its edges are added. On leaving a node, the joins of this node are taken back. All joins of deeper nodes have been taken back before, so the joins of this node are on top of the stack.

**Undo restores the state exactly.** A join sets the parent of s and adds the size of s to t. When this join is on top of the stack, everything later has been taken back already. So `size[s]` has the same value as at the time of the join, and `parent[s]` is still t. Subtracting and resetting gives back the old state.

**The count is right.** An edge inside a group is skipped and pushes nothing. Every other join connects two groups and makes one component fewer. So at a leaf, the number of components is n minus the height of the stack.

**The 30-second version to say to the interviewer:**

> "I read all events, so I know when each edge exists. I put each lifetime on a segment tree over time, that's O(log k) nodes per edge. Then I go through the tree depth-first with a union-find. Entering a node joins its edges, leaving it undoes them. At the leaf for time t, exactly the edges of time t are joined, and the answer is n minus the number of joins on the stack. For the undo, I use union by size without path compression. So each join costs O(log n), and the total is O((m + k) log k log n)."

#### Dry run

Example 1. The lifetimes are 3–5 from 0 to 1, 2–5 from 1 to 3, 1–2 only at 3, and 1–4 and 2–3 from 0 to 3. The stack is written from the bottom to the top, and "Parents" are those of the nodes 1 to 5.

| Step | Edges of the node | Stack after joining | Parents | Answer |
|---|---|---|---|---|
| enter times 0–3 | 2–3, 1–4 | 2, 1 | 4, 3, 3, 4, 5 | |
| enter times 0–1 | 3–5 | 2, 1, 5 | 4, 3, 3, 4, 3 | |
| enter time 0 | none | 2, 1, 5 | 4, 3, 3, 4, 3 | 5 − 3 = 2 |
| enter time 1 | 2–5 (same root 3, skipped) | 2, 1, 5 | 4, 3, 3, 4, 3 | 5 − 3 = 2 |
| leave times 0–1 | undo 5 | 2, 1 | 4, 3, 3, 4, 5 | |
| enter times 2–3 | 2–5 | 2, 1, 5 | 4, 3, 3, 4, 3 | |
| enter time 2 | none | 2, 1, 5 | 4, 3, 3, 4, 3 | 5 − 3 = 2 |
| enter time 3 | 1–2 | 2, 1, 5, 4 | 4, 3, 3, 3, 3 | 5 − 4 = 1 |
| leave time 3 | undo 4 | 2, 1, 5 | 4, 3, 3, 4, 3 | |
| leave times 2–3 | undo 5 | 2, 1 | 4, 3, 3, 4, 5 | |
| leave times 0–3 | undo 1, then 2 | empty | 1, 2, 3, 4, 5 | |

The edges 1–4 and 2–3 are joined only once for all four times. That is the gain. Leaving a node without joins changes nothing, so I left these steps out.

#### Java code

```java title="Approach 3: a segment tree over time, and a union-find with undo (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class Main {
    int k, leaves = 1;                                      // the times are 0..k
    int[] a, b;                                             // the two nodes of each stored edge
    int edges = 0;
    int[] first, next, edge;                                // the list of edges of each tree node
    int entries = 0;
    int[] parent, size;                                     // union-find
    int[] joined;                                           // a stack: the roots that got a parent
    int links = 0;
    int[] answer;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        Main solver = new Main(n, m, k);
        Map<Long, Integer> since = new HashMap<>();         // edges that exist now -> first time
        for (int i = 1 - m; i <= k; i++) {                  // first the m edges, then the k events
            int type = i > 0 ? read(in) : 1;
            int u = read(in), v = read(in);
            long key = Math.min(u, v) * 1_000_000L + Math.max(u, v);
            if (type == 1) since.put(key, Math.max(i, 0));
            else solver.store(key, since.remove(key), i - 1);
        }
        for (Map.Entry<Long, Integer> e : since.entrySet()) {
            solver.store(e.getKey(), e.getValue(), solver.leaves - 1);  // never removed
        }
        solver.walk(1, 0, solver.leaves - 1);
        StringBuilder out = new StringBuilder();
        for (int components : solver.answer) out.append(components).append(' ');
        System.out.println(out.toString().trim());
    }

    Main(int n, int m, int k) {
        this.k = k;
        while (leaves < k + 1) leaves *= 2;
        a = new int[m + k];
        b = new int[m + k];
        first = new int[2 * leaves];
        Arrays.fill(first, -1);
        next = new int[1024];
        edge = new int[1024];
        parent = new int[n + 1];
        size = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            parent[v] = v;
            size[v] = 1;
        }
        joined = new int[n];
        answer = new int[k + 1];
    }

    /** This edge exists at the times from..to. Hang it on the tree nodes that make up this range. */
    void store(long key, int from, int to) {
        a[edges] = (int) (key / 1_000_000);
        b[edges] = (int) (key % 1_000_000);
        for (int l = from + leaves, r = to + leaves + 1; l < r; l /= 2, r /= 2) {
            if (l % 2 == 1) hang(l++);
            if (r % 2 == 1) hang(--r);
        }
        edges++;
    }

    void hang(int node) {
        if (entries == next.length) {
            next = Arrays.copyOf(next, 2 * entries);
            edge = Arrays.copyOf(edge, 2 * entries);
        }
        edge[entries] = edges;
        next[entries] = first[node];
        first[node] = entries++;
    }

    /** Enters the tree node for the times from..to. All edges of the nodes above are joined already. */
    void walk(int node, int from, int to) {
        if (from > k) return;                               // no such times
        int before = links;
        for (int e = first[node]; e != -1; e = next[e]) join(a[edge[e]], b[edge[e]]);
        if (from == to) {
            answer[from] = parent.length - 1 - links;       // n minus the number of links
        } else {
            int middle = (from + to) / 2;
            walk(2 * node, from, middle);
            walk(2 * node + 1, middle + 1, to);
        }
        while (links > before) undo();
    }

    void join(int u, int v) {
        while (parent[u] != u) u = parent[u];               // no shortening: undo needs the old links
        while (parent[v] != v) v = parent[v];
        if (u == v) return;
        int small = size[u] <= size[v] ? u : v, large = small == u ? v : u;
        parent[small] = large;
        size[large] += size[small];
        joined[links++] = small;
    }

    /** Takes back the newest link. */
    void undo() {
        int small = joined[--links];
        size[parent[small]] -= size[small];
        parent[small] = small;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The number of leaves is rounded up to a power of two. The times above k don't exist, so `walk` returns at once there. An edge that is never removed may therefore live until the last leaf instead of k. This does no harm, and it needs fewer tree nodes: an edge that always exists hangs on the root alone. The edges of a tree node form a linked list in three arrays, `first`, `next` and `edge`. This needs less memory than a list object per node.

#### Time complexity

**O(n + (m + k) · log k · log n)** in the worst case. There are at most m + k lifetimes. Each one hangs on at most two nodes per level, so on O(log k) nodes. Each of these entries is joined once and undone at most once. A join climbs two ways of at most log₂ n links. The map adds O(m + k) expected steps, assuming that the hash codes spread well.

The real numbers are smaller. An edge that lives from the start to the end hangs on one single node, the root. In my files with k = 100,000, there were between 778,748 and 875,606 entries. All joins together climbed between 0.7 and 3 million links, and the longest climb was 8 links. My laptop needed between 0.09 and 0.14 seconds.

#### Space complexity

**O(n + (m + k) · log k)** for the entries on the tree. The method `walk` calls itself, but only as deep as the tree: 18 levels for k = 100,000.

#### The bridge to the next approach

> "In an interview I'd stop here. But one thing could still be better: an edge is joined on up to about 2 log k nodes. In theory, each edge can be handled once. For that, I keep a forest of edges, and prefer the edges that live longest. Then a removal never needs a replacement. The price is a much more difficult data structure."

### Alternative: Keep the edges that live longest (link-cut tree)

#### What I say out loud

> "I walk through the events in their real order. I keep a forest: as few edges as possible that still connect everything that is connected. A new edge that closes a circle makes one edge of this circle unnecessary. I know when each edge will be removed, so I throw out the one that ends first. When an edge of the forest is removed later, there is no edge left that could replace it. So the number of components grows by one."

#### Intuition

Why was a removal hard? Because another edge might take over. With the rule "throw out the edge that ends first", this can't happen: an edge outside of the forest always ends before the edges that it could replace.

```text
Example 1, event 1 creates 2-5 (never removed):

    2 ------- 3            circle 2-3-5
     \       /             2-3   never removed
      \     /              3-5   removed by event 2   <- ends first, out
       \   /               2-5   never removed
         5

event 2 removes 3-5:  it is not in the forest, so nothing changes
```

For each new edge, I must find the edge with the earliest end on the way between two nodes of a forest that changes all the time. A **link-cut tree** does this in O(log n) steps on average. It cuts the forest into paths, and stores each path in a **splay tree**. This is a binary search tree that moves the used node to its top by rotations. The order from left to right in a splay tree is the order along the path.

I treat this structure mostly as a tool here, with four operations:

- `makeRoot(x)`: turn the tree of the forest around, so that x is on top.
- `expose(x)`: put exactly the path from the root to x into one splay tree.
- `link(x, y)` and `cut(x, y)`: add or remove a connection.
- `weakest[x]`: after `expose(x)`, the element with the earliest end on this path.

An edge must carry a value, its end. So each edge is a node of its own: the edge a–b becomes the path a, x, b with a new node x.

#### Algorithm

1. Read all lines. For each creation, note the line on which this edge is removed. If it is never removed, the end is "infinite".
2. Go through the lines in order, first the m edges and then the k events.
3. Creation of an edge between a and b: look for the weakest edge on the way from a to b.
   - No way: link the new edge. One component fewer.
   - The weakest edge ends before the new one: cut it out and link the new one. The number stays.
   - Otherwise leave the new edge out.
4. Removal: if the edge is in the forest, cut it. One component more. If it was left out or thrown out, nothing changes.
5. Print the number before the first event and after each event.

#### Why it is correct

**Invariant:** the forest connects exactly the components of the graph. And for each existing edge outside of the forest, all edges on the way between its two nodes end at the same time or later.

- **Creation without a circle:** the new edge connects two components. The ways of all other edges stay the same.
- **Creation with a circle:** let w be the edge of the circle that ends first, and let it be thrown out. The rest of the circle still connects everything, and all its edges end no earlier than w. Now take another outside edge g whose way used w. By the invariant, g ends no later than w. Its new way uses the rest of the circle instead of w. All these edges end no earlier than w, so no earlier than g.
- **Removal of a forest edge f:** suppose an outside edge g still exists and its way contains f. By the invariant, f ends no earlier than g. But f ends now, and g goes on existing. This is a contradiction, because each event removes only one edge. So no such edge exists, and the component really falls into two parts.
- **Removal of an outside edge:** the forest doesn't use it, so it stays as it is.

#### Dry run

Example 1. The lines are counted from 0, so the three events are the lines 3, 4 and 5. The number in brackets is the line of the removal, and ∞ means never.

| Line | What happens | Forest after it | Components |
|---|---|---|---|
| 0: create 1–4 | no way from 1 to 4: link | 1–4 (∞) | 4 |
| 1: create 2–3 | no way: link | 1–4 (∞), 2–3 (∞) | 3 |
| 2: create 3–5 | no way: link | 1–4 (∞), 2–3 (∞), 3–5 (4) | 2, printed |
| 3: create 2–5 | way 2, 3, 5; the weakest is 3–5 (4): exchange | 1–4 (∞), 2–3 (∞), 2–5 (∞) | 2, printed |
| 4: remove 3–5 | not in the forest | the same | 2, printed |
| 5: create 1–2 | no way: link | 1–4 (∞), 2–3 (∞), 2–5 (∞), 1–2 (∞) | 1, printed |

#### Java code

```java title="Alternative: keep the edges that live longest (link-cut tree)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class Main {
    int[] parent, child;                                    // children of x: child[2x] and child[2x + 1]
    boolean[] flipped;                                      // the two sides below x must be exchanged
    int[] end;                                              // when it is removed; nodes of the graph: never
    int[] weakest;                                          // the one with the smallest end below x
    int[] way;                                              // helper for splay

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        int[] type = new int[m + k], u = new int[m + k], v = new int[m + k], partner = new int[m + k];
        Main forest = new Main(n + m + k + 1);
        Map<Long, Integer> open = new HashMap<>();          // edges that exist now -> line that made them
        for (int i = 0; i < m + k; i++) {
            type[i] = i < m ? 1 : read(in);
            u[i] = read(in);
            v[i] = read(in);
            long key = Math.min(u[i], v[i]) * 1_000_000L + Math.max(u[i], v[i]);
            if (type[i] == 1) {
                open.put(key, i);
            } else {
                partner[i] = open.remove(key);
                forest.end[n + 1 + partner[i]] = i;         // now I know when that edge ends
            }
        }

        boolean[] used = new boolean[m + k];                // is this edge in the forest?
        int components = n;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m + k; i++) {
            if (i == m) out.append(components);
            if (type[i] == 1) {
                int x = n + 1 + i, weak = forest.weakestBetween(u[i], v[i]);
                if (weak == 0) {                            // not connected yet
                    components--;
                } else if (forest.end[weak] < forest.end[x]) {
                    used[weak - n - 1] = false;             // the new edge lives longer
                    forest.cut(weak, u[weak - n - 1]);
                    forest.cut(weak, v[weak - n - 1]);
                    weak = 0;
                }
                if (weak == 0) {
                    used[i] = true;
                    forest.link(x, u[i]);
                    forest.link(x, v[i]);
                }
            } else {
                if (used[partner[i]]) {
                    int x = n + 1 + partner[i];
                    forest.cut(x, u[i]);
                    forest.cut(x, v[i]);
                    components++;
                }
            }
            if (i >= m) out.append(' ').append(components);
        }
        System.out.println(out);
    }

    Main(int count) {
        parent = new int[count];
        child = new int[2 * count];
        flipped = new boolean[count];
        end = new int[count];
        Arrays.fill(end, Integer.MAX_VALUE);
        weakest = new int[count];
        for (int x = 1; x < count; x++) weakest[x] = x;
        way = new int[count];
    }

    /** The member of the path from a to b that ends first, or 0 if there is no path. */
    int weakestBetween(int a, int b) {
        makeRoot(a);
        expose(b);
        return parent[a] == 0 ? 0 : weakest[b];             // no path: a is still alone at its top
    }

    void link(int x, int y) {
        makeRoot(x);
        parent[x] = y;
    }

    void cut(int x, int y) {
        makeRoot(x);
        expose(y);                                          // the path is now x, y and nothing else
        parent[x] = 0;
        child[2 * y] = 0;
        update(y);
    }

    /** Turns the tree of the forest around, so that x is its root. */
    void makeRoot(int x) {
        expose(x);
        flip(x);
    }

    /** Puts exactly the path from the root to x into one splay tree, with x on top. */
    void expose(int x) {
        int below = 0;
        for (int y = x; y != 0; y = parent[y]) {
            splay(y);
            child[2 * y + 1] = below;
            update(y);
            below = y;
        }
        splay(x);
    }

    /** Is x the top of its splay tree? Then its parent does not know it as a child. */
    boolean isTop(int x) {
        int p = parent[x];
        return p == 0 || child[2 * p] != x && child[2 * p + 1] != x;
    }

    /** Rotates x to the top of its splay tree. */
    void splay(int x) {
        int count = 0;
        way[count++] = x;
        for (int y = x; !isTop(y); y = parent[y]) way[count++] = parent[y];
        while (count > 0) push(way[--count]);               // flips first, from the top down
        while (!isTop(x)) {
            int p = parent[x], g = parent[p];
            if (!isTop(p)) rotate((child[2 * p] == x) == (child[2 * g] == p) ? p : x);
            rotate(x);
        }
    }

    /** Exchanges x and its parent; the order from left to right stays the same. */
    void rotate(int x) {
        int p = parent[x], g = parent[p];
        int side = child[2 * p] == x ? 0 : 1;
        int middle = child[2 * x + 1 - side];
        if (!isTop(p)) child[child[2 * g] == p ? 2 * g : 2 * g + 1] = x;
        parent[x] = g;
        child[2 * p + side] = middle;
        if (middle != 0) parent[middle] = p;
        child[2 * x + 1 - side] = p;
        parent[p] = x;
        update(p);
        update(x);
    }

    void flip(int x) {
        if (x == 0) return;
        flipped[x] = !flipped[x];
        int h = child[2 * x];
        child[2 * x] = child[2 * x + 1];
        child[2 * x + 1] = h;
    }

    void push(int x) {
        if (!flipped[x]) return;
        flip(child[2 * x]);
        flip(child[2 * x + 1]);
        flipped[x] = false;
    }

    void update(int x) {
        int best = x, l = weakest[child[2 * x]], r = weakest[child[2 * x + 1]];
        if (l != 0 && end[l] < end[best]) best = l;
        if (r != 0 && end[r] < end[best]) best = r;
        weakest[x] = best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The numbers 1 to n are the nodes of the graph, and n + 1 + i is the edge of line i. The number 0 means "nothing". `flipped` turns a whole path around without touching all its nodes: the exchange of left and right is passed on only when a node is visited.

#### Time complexity

**O(n + (m + k) · log(n + m + k))** in the worst case for the whole input, plus O(m + k) expected steps for the map. Each line needs a constant number of `expose` calls. One call can be slow, but on average over all calls it takes O(log(n + m + k)) steps. This is a known result for link-cut trees with splay trees, and I don't prove it here.

In my files, there were between 0.5 and 3.8 million rotations. The program needed 0.12 to 0.34 seconds on my laptop, somewhat more than Approach 3. So the better bound doesn't pay off at this size.

#### Space complexity

**O(n + m + k)**: a few arrays with one or two entries per node and per edge.

## 5. Comparison table

n = number of nodes, m = number of edges at the start, k = number of events, E = number of different edges, at most m + k. Approaches 1, 2, 3 and the alternative use a hash structure to recognise edges. Its cost is O(1) per access on average, assuming hash codes spread well. In the column for the worst case, this assumption is kept.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count from scratch | O(k · (n + (m + k) · log n)) | O(k · (n + (m + k) · log n)) | O(n + m + k) |
| 2. Blocks of events | O((n + E + k) · √(n + E) · log n) | O((n + E + k) · √(n + E) · log n) | O(n + m + k) |
| 3. Segment tree over time | O(n + (m + k) · log k · log n) | O(n + (m + k) · log k · log n) | O(n + (m + k) · log k) |
| Alternative: link-cut tree | O(n + (m + k) · log(n + m + k)) | O(n + (m + k) · log(n + m + k)) | O(n + m + k) |

If many keys collided, a `HashMap` in current Java versions turns a full bucket into a balanced tree. For `Long` keys, that limits an access to about O(log(m + k)). This is behaviour of the implementation, not a promise of the interface.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count from scratch | Very short; answers each event at once | More than 10^10 steps | If there are only some hundred events |
| 2. Blocks of events | Only the normal union-find; no undo | Close to the time limit; three phases to get right | If you don't find the tree over time |
| 3. Segment tree over time | Short parts that can be tested one by one; works for other questions too | All events must be known | The answer in an interview |
| Alternative: link-cut tree | Best bound; each event is handled in order | Long and difficult code; still needs the removal times | If the memory for the tree entries is a problem |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It consists of three parts that you can explain one after the other: lifetimes, the tree over time, and the union-find with undo. Each part is short.

**Is it optimal?** Not in theory: the alternative saves a factor of log n. For k = 100,000 you can't see the difference, and the code is about twice as hard to get right. In the worst case, any correct program must read essentially the whole input, so Ω(m + k) is a lower bound.

**When another one is better in practice:** if the answers are needed immediately, while the events arrive, none of the fast solutions here works, because they all need the removal times. For small graphs, counting from scratch is then the honest answer.

**Where to stop:** after Approach 3. Mention the idea of the alternative in two sentences: a forest of the longest living edges. Don't start to write a link-cut tree in an interview.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the m edges and the k events in one loop, with i from 1 − m to k. The starting edges get the time 0. A map stores since when an edge exists."

> "When event i removes an edge, its last time is i − 1. After reading, everything that is still in the map is never removed. I let it live until the last leaf."

> "`store` hangs a lifetime on the tree. I climb from the leaves on both sides, as in the normal range query of a segment tree. But instead of reading a node, I put the edge on its list."

> "`join` climbs without path compression. If the roots are equal, it returns without pushing anything. That's important for the count."

> "In `walk`, I remember the height of the stack before joining. At the end I undo until this height. So I never have to know how many of the edges were skipped."

> "At a leaf, the answer is n minus the height of the stack."

### Testing out loud

**A normal case, Example 2:** there are the times 0 to 7. The edge 1–2 has two lifetimes, 0 to 1 and 5 to 7. The left half has 2–3 for all its times. At time 3, the stack is 2, 1, 4, so the answer is 4 − 3 = 1. After the left half, the stack is empty. In the right half, time 5 has three joins and gives 1, and time 7 has only 1–2 and gives 3. It prints `2 2 2 1 2 1 2 3`. Correct.

**The only edge is removed, `2 1 1` with the edge `1 2` and the event `2 1 2`:** the lifetime is only time 0. There is one join at time 0. Then it is undone, and at time 1 the stack is empty. It prints `1 2`. Correct.

**The same edge again and again, `2 1 4` with the edge `1 2` and the events `2 2 1`, `1 1 2`, `2 1 2`, `1 2 1`:** the lifetimes are 0, 2 and 4, each with one single time. The map finds the edge in both directions, because the smaller node comes first in the key. It prints `1 2 1 2 1`. Correct.

**A ring falls apart, `3 3 3` with the edges `1 2`, `2 3`, `3 1`, which are removed in this order:** at time 0, three edges are on the way to the leaf, but one of them joins nothing. The stack has the height 2. At time 1, there are still two edges, so nothing changes. It prints `1 1 2 3`. The last number is n, because no edge is left. Correct.

**Only creations, `6 1 4` with the edge `1 2` and the events `1 3 4`, `1 5 6`, `1 2 3`, `1 4 5`:** no lifetime is closed by a removal. All of them come from the map at the end. It prints `5 4 3 2 1`. Correct.

**Official tests:** this site stores two small CSES tests, with 10 and 8 events. All programs on this page pass both. So I also compared the programs with a slow flood fill on 1,500 random small graphs. All except Approach 1 ran the largest sizes too, on trees, lines, rings and a hub for which I know the answers. Approach 1 got 100,000 nodes only with a few events.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | k + 1 numbers, offline allowed, edges in both directions |
| Why removals are hard | 4 min | Line and ring; counting from scratch |
| Lifetimes and blocks | 6 min | Edges as bars over time; shared edges |
| Tree over time, undo | 9 min | Drawing for 4 times, stack, no path compression |
| Code | 13 min | Lifetimes, `store`, `walk`, `join`, `undo` |
| Test | 4 min | Example 1, an edge that comes back |
| Challenges and follow-ups | 4 min | Path compression, online version |
| Reserve | 1 min | |

**Where the time should go:** into the drawing of the tree over time. If the interviewer understands which edges are joined at a leaf, the rest is a stack.

**If you get stuck:**

1. Solve "only creations" and say it. This gives you the union-find and the counting.
2. If you don't see the tree, build the blocks of events. This is a complete solution, and its idea leads to the tree.
3. If the climbing in `store` is not clear, pass the list of edges down in the recursion. At each part of the time, join the edges that exist during the whole part, and give the others to both halves. The skeleton in section 13 does this.

## 9. Interviewer challenges

### About the undo

#### Why is path compression forbidden here?

**What they are testing:** whether you know what exactly is taken back.

**How to reason:** path compression lets a node point to a higher node. What if the link between them is removed later?

**What I say:** "Say 2 points to 1, and in a deeper part of the tree over time, 1 is hung below 3. Path compression would now let 2 point directly to 3. When I leave this part, I undo the link from 1 to 3. But 2 still points to 3, although they are not connected any more. I could record these changes too, but then an undo has more work, and I gain nothing for the worst case."

**Nuance:** both examples of this page still come out right with this mistake. With 4 nodes, the edges 1–2, 1–3, 2–4 and the events `1 1 4`, `2 1 2`, `1 1 2`, the right answer is `1 1 1 1`. The version with path compression printed `1 1 2 2` (verified).

#### Why does the undo have to go backwards?

**What they are testing:** whether you see which values depend on each other.

**How to reason:** look at two joins, where the second one hangs the result of the first one below something else.

**What I say:** "First s goes below t, and then t goes below u. The size of u grew by the size of t, and this included s. If I take back the first join first, the size of t gets smaller. Then I subtract too little from u. So I go backwards: first u gives back the full size of t, then t gives back s."

**Nuance:** in this program, the parents would be right in any order, because each of them is set back to itself. Only the sizes would be wrong. Then the answers stay right at first, but the trees may get deep. Such a bug costs time and doesn't show up as a wrong answer.

### About the tree over time

#### How many tree nodes does one edge get?

**What they are testing:** whether you can prove the log k and don't only quote it.

**How to reason:** go through the levels of the tree. How many nodes of one level can be complete parts of a range, but with a parent that isn't?

**What I say:** "At most two per level, one at each end of the range. If there were a third one between them, its parent would lie completely inside the range too, and I'd have taken the parent. With 17 levels below the root, that's at most 34. In practice there are fewer: a lifetime that starts at time 0, or that never ends, has only one inner end, so it gets at most one node per level."

**Nuance:** this explains why the m starting edges are cheap. An edge that never changes hangs on the root alone.

#### Can you do it without knowing the future?

**What they are testing:** whether you know the limits of the method.

**How to reason:** which step uses the removal times?

**What I say:** "Not with this method: the lifetimes need the removals. There are algorithms for the online version, called fully dynamic connectivity. They keep spanning forests on about log n levels, and need about log² n steps per event on average. I know the idea, but I wouldn't write that in an interview. For moderate sizes, I would count again only the component in which an edge was removed."

**Nuance:** if only creations come online, normal union-find is enough. If only removals come and all are known, you can read the events backwards, and removals become creations.

## 10. Follow-up questions the interviewer might ask

**"Some events ask: are a and b connected now?"**
Store the question at the leaf of its time. When the walk reaches this leaf, compare the two roots. O(log n) per question, no other change.

**"Edges are only removed, never created."**
Read everything, start with the edges that are left at the end, and go backwards. Then each removal is a creation, and the normal union-find with path compression is enough. O(n + (m + k) · α(n)) time besides the hash map, where α(n) is at most 4 in practice, and O(n + m + k) space.

**"Print the size of the largest component after each event."**
Keep the largest size next to the union-find. A join can only make it larger. Push the old value on the stack together with the join, and restore it on undo. The time and space stay the same.

**"After each event, is the graph bipartite?"**
Two colours must be enough, so that each edge connects different colours. Store for each node whether its colour is equal to the one of its parent, and combine this on the climb. An edge inside a group with equal colours makes the graph not bipartite for all times below this tree node. Undo works as before. The bounds stay the same.

**"Every edge has a weight. What is the weight of the minimum spanning forest after each event?"**
This is harder, because the best edges change when an edge comes or goes. The tree over time still helps: in each part of the time, some edges are surely in the forest and some are surely out, so the graph gets smaller on each level. Known solutions need about O((m + k) log² k) time. I would explain the idea and not write it down.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding 1 for each removal.** A removal splits a component only if there is no other way around. In Example 1, the event `2 3 5` changes nothing.
- **Trying to delete from a normal union-find.** The links don't correspond to single edges. A link stands for two whole groups.
- **Using path compression with undo.** See the challenge above.
- **In the alternative: keeping the old edge when a circle closes.** The old edge may end earlier, and then its replacement is missing. Example 1 gives `2 2 3 2` instead of `2 2 2 1` (verified).

### Implementation mistakes

> [!MISTAKE] Letting an edge live until i instead of i − 1
> The edge that event i removes doesn't exist at time i any more. Example 1 is still right, because there is a way around. Example 2 gives `2 2 2 1 1 1 1 2` instead of `2 2 2 1 2 1 2 3` (verified).

- **Forgetting the edges that are never removed.** Example 1 gives `4 4 5 5` (verified).
- **Using `a b` and `b a` as different edges.** In Example 2, the removal `2 3 2` doesn't find the edge `2 3`, and the program stops with a `NullPointerException` (verified).
- **Building the key with `int`.** The product a · 1,000,000 doesn't fit for a > 2,147. For the edge 99999–100000, the program stopped with an `ArrayIndexOutOfBoundsException` (verified). Small tests don't show it.
- **Not undoing at all.** Example 1 is right by luck. Example 2 gives `2 2 2 1 1 1 1 1` (verified).
- **Undoing only one join per node.** A node can have many edges. Example 2 gives `2 2 2 1 2 1 2 2` (verified).
- **Pushing something for a skipped edge.** Then the height of the stack is wrong. Without the check for equal roots, Example 1 gives `2 1 2 1` (verified).

## 12. Pattern recognition

**The pattern:** a structure can add, but not remove. If all events are known, turn each object into a lifetime, put the lifetimes on a segment tree over time, and walk through it with undo. This is often called **offline divide and conquer over time**.

**Signals in the problem statement:**

- Things are added and removed, and a question follows after each change.
- Without the removals, you would know the solution at once.
- The structure can take back its newest change cheaply.
- The whole input is known before the first answer is printed.

**Related problems in this list:**

- [[cses-road-construction|Road Construction]]: only creations. Start there if union-find is new to you.
- [[cses-new-roads-queries|New Roads Queries]]: only creations too, with questions about the past. It also uses union by size without path compression.
- [[cses-range-queries-and-copies|Range Queries and Copies]]: one of its solutions walks through a tree of versions and undoes changes on the way back.
- [[cses-distinct-values-queries|Distinct Values Queries]]: another problem that gets easier when all questions are read first.
- [[cses-necessary-roads|Necessary Roads]]: which single edges would split a component if they were removed?

**Takeaway:** if removing is hard, don't remove. Arrange the work so that you only add and take back the newest thing.

## 13. 60-second revision card

**Key insight:** every edge has a lifetime. On a segment tree over time, it hangs on O(log k) nodes, and the way to the leaf t contains exactly the edges of time t.

**Invariant:** at each tree node, the union-find contains exactly the edges on the way from the root to this node. The number of components is n minus the height of the stack.

**Complexity:** O(n + (m + k) · log k · log n) time, O(n + (m + k) · log k) space.

**Code skeleton:**

```java title="Dynamic Connectivity: divide the time, join and undo"
import java.util.*;
import java.io.*;

public class Main {
    static int[] parent, size, joined, answer;
    static int links;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        List<int[]> all = new ArrayList<>();                // {u, v, first time, last time}
        Map<Long, int[]> open = new HashMap<>();
        for (int i = 1 - m; i <= k; i++) {
            int type = i > 0 ? read(in) : 1, u = read(in), v = read(in);
            long key = Math.min(u, v) * 1_000_000L + Math.max(u, v);
            if (type == 1) {
                int[] edge = {u, v, Math.max(i, 0), k};
                all.add(edge);
                open.put(key, edge);
            } else {
                open.remove(key)[3] = i - 1;
            }
        }
        parent = new int[n + 1];
        size = new int[n + 1];
        joined = new int[n];
        answer = new int[k + 1];
        links = 0;
        for (int v = 1; v <= n; v++) {
            parent[v] = v;
            size[v] = 1;
        }
        solve(all, 0, k);
        StringBuilder out = new StringBuilder();
        for (int x : answer) out.append(x).append(' ');
        System.out.println(out.toString().trim());
    }

    /** edges: everything that exists at some of the times from..to and is not joined yet. */
    static void solve(List<int[]> edges, int from, int to) {
        int before = links;
        List<int[]> rest = new ArrayList<>();
        for (int[] e : edges) {
            if (e[2] <= from && to <= e[3]) join(e[0], e[1]);           // exists all the time
            else if (e[2] <= to && from <= e[3]) rest.add(e);           // exists some of the time
        }
        if (from == to) {
            answer[from] = parent.length - 1 - links;
        } else {
            int middle = (from + to) / 2;
            solve(rest, from, middle);
            solve(rest, middle + 1, to);
        }
        while (links > before) {
            int small = joined[--links];
            size[parent[small]] -= size[small];
            parent[small] = small;
        }
    }

    static void join(int u, int v) {
        while (parent[u] != u) u = parent[u];               // no shortening
        while (parent[v] != v) v = parent[v];
        if (u == v) return;
        int small = size[u] <= size[v] ? u : v, large = small == u ? v : u;
        parent[small] = large;
        size[large] += size[small];
        joined[links++] = small;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The skeleton has no tree in memory. The recursion passes the list of edges down: an edge that exists in the whole part is joined, and an edge that exists in a part of it goes on to both halves. The work and the order are the same as in Approach 3.

**Main traps:**

- The last time of a removed edge is i − 1, and edges that are never removed live until k.
- Smaller node first in the key, and `long` for the key.
- Union by size, no path compression, undo in reverse order.
- An edge inside a group pushes nothing.

**What to say in one breath:** "Union-find can't delete, but it can undo its newest link. I read all events, so each edge has a lifetime. I hang it on O(log k) nodes of a segment tree over time and walk through the tree. Entering a node joins its edges, leaving it undoes them. At the leaf of a time, exactly the right edges are joined, and the answer is n minus the links on the stack. Union by size without path compression makes each join log n."
