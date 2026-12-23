---
problemId: cses-split-into-two-paths
title: Split into Two Paths
source: cses
sourceUrl: https://cses.fi/problemset/task/3358
difficulty: hard
patterns: [advanced-graphs, topological-sort, dynamic-programming, path-cover]
relatedLessons: [a8-topological-sorting, a11-1d-dp, a11-state-machine-dp, a8-graph-representation, a8-bipartite, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

You get a graph with n nodes and m one-way edges. It contains no circle: if you follow edges, you never come back to a node.

Can you form two paths so that every node is in exactly one of them? In a path, there must be an edge from each node to the next one. One of the paths may be empty. Edges may stay unused.

If it is possible, print `YES` and the two paths, each with its number of nodes first. Otherwise print `NO`. Any valid pair of paths is accepted.

**Example 1** (the first CSES example)

- Input: `5 4`, then the edges `1 2`, `1 4`, `3 4`, `4 5`
- Output: `YES`, then `2 1 2` and `3 3 4 5`
- Why: 1 → 2 is a path, and 3 → 4 → 5 is a path. Together they contain all five nodes. The edge 1 → 4 is not needed.

**Example 2** (the second CSES example)

- Input: `5 4`, then the edges `1 2`, `1 3`, `1 4`, `1 5`
- Output: `NO`
- Why: only one of the nodes 2, 3, 4, 5 can come behind node 1. The other three have no edges between them, so they would need three more paths.

**Example 3** (an extra example)

- Input: `7 8`, then the edges `3 5`, `1 3`, `3 4`, `6 7`, `4 6`, `2 7`, `1 4`, `2 3`
- Output: `YES`, then `4 1 4 6 7` and `3 2 3 5`
- Why: 1 → 4 → 6 → 7 and 2 → 3 → 5 use only given edges.

**What the problem statement guarantees**

- 2 ≤ n ≤ 2 · 10^5 and 0 ≤ m ≤ 5 · 10^5.
- The graph has no circle.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This one is hard. The way to a slow solution with a table is manageable, and from there the last step is a matter of looking closely at the table.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. Draw Example 3 so that all edges go from left to right.
3. Try the rule "put each node behind the newest node if possible". Does it work here?
4. Find a solution that takes about n² steps. Write down its table for Example 3.
5. Look at how one row of the table differs from the row before. Then write the fast solution, including the output of the paths.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Put the nodes into an order in which every edge goes from left to right. Now add the nodes one by one to the two paths. What do you need to know about the paths so far in order to add the next node?

> [!HINT] Hint 2: the kind of tool you need
> Only the two last nodes matter. And one of them is always the node that you added last. So a state is one number: where the other path ends. Compute the set of all possible other ends after each node, a kind of dynamic programming.

> [!HINT] Hint 3: almost the whole plan
> Let the set S contain all possible other ends after place i − 1. If there is an edge from place i − 1 to place i, all of S stays possible. If not, S becomes empty. In addition, if place i has an edge from some member of the old S, or the other path is still empty, then i − 1 becomes a member. So S is never copied, only cleared or extended by one. For each place, store the member behind which it was put. With this you can walk back and rebuild both paths.

**Check yourself before revealing the walkthrough**

- [ ] All three examples give a valid answer
- [ ] Two nodes without an edge give `YES`, three give `NO`
- [ ] The node numbers are not in the order of the edges, and it still works
- [ ] My program prints the paths, not only `YES`
- [ ] 200,000 nodes in one long path are fast and don't overflow the call stack
- [ ] I can explain why the number of steps is n + m, and not n²

## 3. Interview script: understand the problem (≈5 min)

**Me:** I have to put every node into exactly one of two paths. Must the paths use all edges?

**Interviewer:** No. Unused edges are fine.

**Me:** And a path has to use real edges between neighbours. If there is an edge from a to b and one from b to c, may I put c right behind a, if b is in the other path?

**Interviewer:** Only if there is an edge from a to c.

**Me:** Good, that's a trap to remember: "c can be reached from a" is not enough. The graph has no circle. So I can draw the nodes in a line, with all edges going to the right. Let me do that for Example 3.

```mermaid title="Example 3: every edge goes from a smaller to a larger number"
flowchart LR
    A["1"] --> C["3"]
    A --> D["4"]
    B["2"] --> C
    B --> G["7"]
    C --> D
    C --> E["5"]
    D --> F["6"]
    F --> G
```

**Me:** Node 5 has only one edge into it, from 3. So 5 must be right behind 3, or it starts a path. If 3 → 4 is used, 5 has to start a path. But then 1 and 2 are the starts of paths too, and that's three. So I need 3 → 5, although 3 → 4 looks natural.

**Interviewer:** So what does this tell you?

**Me:** That I can't decide for each node on the spot. When I'm at node 4, I don't see yet that node 5 needs node 3 at the end of a path. I have to keep several possibilities open. The question is how many.

**Interviewer:** How large can n be?

**Me:** 200,000. So there must be few possibilities, or they must have a structure.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 2 · 10^5 | A table with n² entries is out of the question, in time and in memory. I need about n + m steps. No recursion of depth n. |
| 0 ≤ m ≤ 5 · 10^5 | Fast input for up to a million numbers. There may be no edge at all. |
| The graph has no circle | The nodes can be put into a line so that all edges go to the right. Everything here builds on this. |
| Neighbours on a path need an edge | Being reachable over other nodes doesn't count. |
| Any valid solution is accepted | I don't have to look for a special one. |
| Time limit 1 s | Arrays instead of lists of objects. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Edges may stay unused | I choose edges, I don't have to cover them. |
| One path may be empty | A graph that is one single path is a `YES` too. An empty path is printed as `0`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same edge may appear twice | The statement doesn't exclude it. One of the official tests contains repeated edges. |
| The node numbers don't follow the direction of the edges | An edge from 5 to 2 is possible, so I must compute an order myself. |

### Edge cases I will keep in mind

- Two nodes without an edge: `YES`, with two paths of one node.
- Three nodes without an edge: `NO`.
- One single path against the numbers: `4 3`, `3 2`, `2 1`.
- Two nodes that lead into one, which leads to two others: edges `1 3`, `2 3`, `3 4`, `3 5`. The answer is `NO`.
- Repeated edges: `1 2`, `1 2`, `3 4`, `3 4`, `1 4`.
- One path of 200,000 nodes.

## 4. Think out loud: from first idea to best solution

> "I put the nodes into a line with all edges going right. Then I add them one after the other to one of two paths. Trying both choices each time is exponential. But I only need the two ends of the paths, not their history. And one of the ends is always the newest node. So a state is one number, and a table has about n²/2 entries. That is still too much. Then I look at two neighbouring rows of the table: the new row is a copy of the old one, or it's empty, plus at most one new entry. So I don't need the table. I need one row, and a cheap way to clear it."

### Approach 1: Try both paths for every node (too slow)

#### What I say out loud

> "I order the nodes so that every edge goes to the right. Then I take them from left to right. Each node goes to the end of path 1 or to the end of path 2, if there is an edge from there or the path is empty. I try both. If I get past the last node, I'm done."

#### Intuition

A path follows edges, and all edges go to the right. So both paths visit their nodes from left to right. If I add the nodes in this order, each new node can only come at the **end** of a path. It never has to be inserted in the middle.

An order in which every edge goes from left to right is called a **[[a8-topological-sorting|topological order]]**. It exists for every graph without a circle. From now on, "place i" means the i-th node in this order.

#### Algorithm

1. Build the order: n times, take the smallest node that isn't taken yet and whose predecessors are all taken.
2. `place(i, end1, end2)`: the first i − 1 places are distributed, and the paths end at the nodes `end1` and `end2` (0 = empty).
3. If i is larger than n, report success.
4. If path 1 is empty or has an edge from `end1` to the node at place i, put it there and call `place(i + 1, …)`.
5. If that fails, try the same with path 2. If both fail, report failure.

#### Why it is correct

Take any valid solution. Both of its paths go from left to right in the order. So it is one of the sequences of choices that the program tries, and the program can't miss it. In the other direction, each choice checks for an edge, and each node is put into exactly one path. So whatever is printed is valid.

#### Dry run

Example 3. The order is 1, 2, 3, 4, 5, 6, 7.

| Call | Next node | Ends of the paths | What happens |
|---|---|---|---|
| 1 | 1 | empty, empty | 1 starts path 1 |
| 2 | 2 | 1, empty | no edge 1 → 2, so 2 starts path 2 |
| 3 | 3 | 1, 2 | edge 1 → 3: into path 1 |
| 4 | 4 | 3, 2 | edge 3 → 4: into path 1 |
| 5 | 5 | 4, 2 | no edge from 4 or 2 to 5: go back to node 3 |
| 6 | 4 | 1, 3 | 3 is in path 2 now. Edge 1 → 4: into path 1 |
| 7 | 5 | 4, 3 | edge 3 → 5: into path 2 |
| 8 | 6 | 4, 5 | edge 4 → 6: into path 1 |
| 9 | 7 | 6, 5 | edge 6 → 7: into path 1 |
| 10 | none | 7, 5 | success |

It prints `YES`, `4 1 4 6 7`, `3 2 3 5`. In call 4, node 4 could go behind node 3 only, because 2 has no edge to 4.

#### Java code

```java title="Approach 1: try both paths for every node (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] order, side;                               // side[i] = path (1 or 2) of the node at place i
    static boolean[][] edge;                                // edge[a][b]: there is an edge a -> b

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        edge = new boolean[n + 1][n + 1];
        for (int e = 0; e < m; e++) {
            int a = read(in);
            edge[a][read(in)] = true;
        }
        order = new int[n + 1];                             // order[1..n]: every edge goes from left to right
        boolean[] taken = new boolean[n + 1];
        for (int i = 1; i <= n; i++) {
            int v = 1;
            while (taken[v] || waits(v, taken)) v++;
            order[i] = v;
            taken[v] = true;
        }
        side = new int[n + 1];
        if (!place(1, 0, 0)) {
            System.out.println("NO");
            return;
        }
        StringBuilder out = new StringBuilder("YES\n");
        for (int s = 1; s <= 2; s++) {
            StringBuilder path = new StringBuilder();
            int size = 0;
            for (int i = 1; i <= n; i++) {
                if (side[i] != s) continue;
                path.append(' ').append(order[i]);
                size++;
            }
            out.append(size).append(path).append('\n');
        }
        System.out.print(out);
    }

    /** Does v still have a predecessor that is not in the order yet? */
    static boolean waits(int v, boolean[] taken) {
        for (int a = 1; a <= n; a++) if (edge[a][v] && !taken[a]) return true;
        return false;
    }

    /** The paths end at the nodes end1 and end2 (0 = still empty). Can the places i to n be added? */
    static boolean place(int i, int end1, int end2) {
        if (i > n) return true;
        int v = order[i];
        if (end1 == 0 || edge[end1][v]) {
            side[i] = 1;
            if (place(i + 1, v, end2)) return true;
        }
        if (end2 == 0 || edge[end2][v]) {
            side[i] = 2;
            if (place(i + 1, end1, v)) return true;
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · n)** as an upper bound: every node has at most two choices, and there are n + 1 levels. Building the order in this simple way costs up to O(n³), which doesn't matter for small n.

The bad cases are real. Take k nodes with all edges to the right between them, and three more nodes at the end with edges from all k, but none between the three. The answer is `NO`, but the program tries everything first. I counted 191 calls for 8 nodes, 6,143 for 13, 196,607 for 18 and 6,291,455 for 23. Five more nodes mean 32 times the work.

#### Space complexity

**O(n²)** for the table of edges, and O(n) for the recursion, which is n + 1 calls deep.

#### The bridge to the next approach

> "What repeats here? `place` gets three numbers: i and the two ends. How the paths looked before doesn't matter for the rest. But the program may come to the same three numbers in many ways and work it all out again. So I should remember which combinations are possible.
>
> How many are there? For each i, two ends: that looks like n² per place. But one of the ends is always the node that I placed last, at place i − 1. So only the other end is open. That's one number per place, and n²/2 combinations in total."

### Approach 2: A table of the possible other ends (still too slow)

#### What I say out loud

> "After i places, one path ends at place i. Let `can[i][j]` say whether the other path can end at place j, with j smaller than i, or 0 if it's empty. The next node goes behind place i or behind place j. That gives me the next row. At the end, any true entry in row n means YES."

#### Intuition

This is **dynamic programming**: describe a situation by the few facts that matter, and compute for each situation once whether it is possible. More about the idea is in [[a11-1d-dp|dynamic programming in one dimension]].

What happens when place i is added? Before, the ends were i − 1 and j. There are two moves:

```text
before                 move A: i goes behind i-1     move B: i goes behind j

... --> i-1            ... --> i-1 --> i             ... --> i-1
... --> j              ... --> j                     ... --> j --> i

ends: i-1 and j        ends: i and j                 ends: i and i-1
                       needs an edge i-1 --> i       needs an edge j --> i,
                                                     or j = 0 (empty path)
```

Notice what the other end is afterwards. In move A, it stays j. In move B, it is always i − 1, whatever j was.

For Example 3, the table looks like this. A `1` is a possible other end.

```text
         j = 0  1  2  3  4  5  6
i = 1        1
i = 2        .  1                  2 starts the second path
i = 3        .  1  1               edge 2-->3 copies, 1-->3 adds 2
i = 4        .  1  1  1            edge 3-->4 copies, 1-->4 adds 3
i = 5        .  .  .  .  1         no edge 4-->5; 3-->5 adds 4
i = 6        .  .  .  .  .  1      no edge 5-->6; 4-->6 adds 5
i = 7        .  .  .  .  .  1  .   edge 6-->7 copies; 2-->7 is no use
```

Notice row 7: there is an edge from 2 to 7, but in row 6 the other path can't end at 2 any more.

#### Algorithm

1. Compute a topological order with Kahn's algorithm: count the predecessors of each node that aren't in the order yet, and append a node when its count is 0. `place[v]` is the place of node v.
2. `can[1][0]` is true: place 1 is in one path, and the other one is empty.
3. For each place i from 2 to n, go through the edges into it.
   - An edge from place i − 1 means `follows` = true.
   - An edge from a place p with `can[i − 1][p]` means that move B is possible. Store p in `partner[i]`. If `can[i − 1][0]` is true, `partner[i]` can also be 0.
4. If `follows`, copy row i − 1 into row i. If there's a partner, set `can[i][i − 1]`.
5. If row n has no true entry, print `NO`. Otherwise, pick a true j and walk back to rebuild the paths.

**The walk back.** The ends are i and j. If j is i − 1, the last move was B: place i was put behind `partner[i]`, and before that the ends were i − 1 and `partner[i]`. If j is smaller, the last move was A: place i was put behind i − 1, and j stays. `before[i]` stores the predecessor.

#### Why it is correct

**One of the ends is always the newest place.** The nodes are added from left to right, and each one is put at the end of a path.

**The row is right.** Suppose row i − 1 is right. Place i has exactly two possible positions: behind i − 1 (move A), or behind the other end (move B). Move A keeps each j, and move B leads to i − 1. So row i contains exactly the possible other ends.

**The walk back is unique.** Move A gives an other end smaller than i − 1, move B gives exactly i − 1. So the other end alone says which move was the last one. And `partner[i]` is a true entry of row i − 1, so the walk can go on from there.

**It doesn't matter which partner is stored** if there are several. After move B, the ends are i and i − 1 in any case, so the future is the same.

#### Dry run

Example 3, with the table above.

| i | Edge from i − 1? | Other edges into i | `partner[i]` | Possible other ends |
|---|---|---|---|---|
| 1 | | | | 0 |
| 2 | no | none | 0 (empty path) | 1 |
| 3 | yes | from 1 | 1 | 1, 2 |
| 4 | yes | from 1 | 1 | 1, 2, 3 |
| 5 | no | from 3 | 3 | 4 |
| 6 | no | from 4 | 4 | 5 |
| 7 | yes | from 2, not possible | none | 5 |

Now the walk back, from the ends 7 and 5:

| i | Other end j | Move | `before[i]` | New j |
|---|---|---|---|---|
| 7 | 5 | A | 6 | 5 |
| 6 | 5 = i − 1 | B | 4 | 4 |
| 5 | 4 = i − 1 | B | 3 | 3 |
| 4 | 3 = i − 1 | B | 1 | 1 |
| 3 | 1 | A | 2 | 1 |
| 2 | 1 = i − 1 | B | 0, starts a path | 0 |

From 7 back: 7, 6, 4, 1. From 5 back: 5, 3, 2. It prints `4 1 4 6 7` and `3 2 3 5`.

#### Java code

The edges are stored twice, as linked lists in arrays: `out` and `nextOut` for the edges that leave a node, `into` and `nextInto` for those that arrive. [[cses-flight-routes-check|Flight Routes Check]] has a picture of such lists.

```java title="Approach 2: a table of the possible other ends (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static boolean[][] can;                                 // can[i][j]: places 1..i fit, with the ends i and j

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] start = new int[m + 1], end = new int[m + 1]; // edge e goes from start[e] to end[e]
        int[] out = new int[n + 1], nextOut = new int[m + 1]; // the edges that leave a node, as a linked list
        int[] into = new int[n + 1], nextInto = new int[m + 1]; // the edges that arrive at a node
        int[] waiting = new int[n + 1];                     // number of predecessors not in the order yet
        for (int e = 1; e <= m; e++) {
            int a = start[e] = read(in), b = end[e] = read(in);
            nextOut[e] = out[a];
            out[a] = e;
            nextInto[e] = into[b];
            into[b] = e;
            waiting[b]++;
        }
        int[] order = new int[n + 1], place = new int[n + 1]; // order[1..n]: every edge goes from left to right
        int size = 0;
        for (int v = 1; v <= n; v++) if (waiting[v] == 0) order[++size] = v;
        for (int i = 1; i <= n; i++) {
            place[order[i]] = i;
            for (int e = out[order[i]]; e != 0; e = nextOut[e]) {
                if (--waiting[end[e]] == 0) order[++size] = end[e];
            }
        }

        can = new boolean[n + 1][];
        int[] partner = new int[n + 1];                     // the end j that place i can be appended to
        can[1] = new boolean[] {true};                      // j = 0: the other path is empty
        for (int i = 2; i <= n; i++) {
            can[i] = new boolean[i];
            boolean follows = false;                        // is there an edge from place i - 1 to place i?
            partner[i] = can[i - 1][0] ? 0 : -1;
            for (int e = into[order[i]]; e != 0; e = nextInto[e]) {
                int p = place[start[e]];
                if (p == i - 1) follows = true;
                else if (can[i - 1][p]) partner[i] = p;
            }
            for (int j = 0; follows && j < i - 1; j++) can[i][j] = can[i - 1][j]; // i goes behind i - 1
            can[i][i - 1] = partner[i] >= 0;                // i goes behind the other end
        }
        int j = n - 1;
        while (j >= 0 && !can[n][j]) j--;
        if (j < 0) {
            System.out.println("NO");
            return;
        }

        int[] before = new int[n + 1];                      // the place before place i on its path, 0 = none
        int last = j;
        for (int i = n; i >= 2; i--) {                      // the ends are i and j
            if (j == i - 1) j = before[i] = partner[i];     // i was put behind the other end
            else before[i] = i - 1;
        }
        System.out.print("YES\n" + path(n, before, order) + path(last, before, order));
    }

    /** The path that ends at place i, as a line: its length, then its nodes from the start. */
    static String path(int i, int[] before, int[] order) {
        int length = 0;
        for (int p = i; p != 0; p = before[p]) length++;
        int[] nodes = new int[length];
        for (int p = i, k = length; p != 0; p = before[p]) nodes[--k] = order[p];
        StringBuilder line = new StringBuilder().append(length);
        for (int v : nodes) line.append(' ').append(v);
        return line.append('\n').toString();
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² + m).** Row i has i entries, and copying them costs up to i steps. The edges are looked at twice in total. For n = 200,000, that is up to 2 · 10^10 entries, so minutes instead of one second.

#### Space complexity

**O(n² + m).** The table has n(n + 1)/2 entries of one byte each. For n = 200,000 that is about 20 GB, and the limit is 512 MB. Even one bit per entry would need 2.5 GB. For n = 3,000 it is only 4.5 MB.

#### The bridge to the next approach

> "Most of the work is copying rows. Let me look at what really changes from row to row. If there's an edge from i − 1 to i, the whole row stays. If not, the whole row is gone. And in both cases, at most one entry is new, at i − 1. So all rows are the same row, which grows at its end and is wiped from time to time.
>
> The walk back doesn't need the table either. It uses only `partner`, and one true entry of the last row.
>
> The remaining problem is the wiping. If I set 100,000 entries to false each time, it can be slow. But the new entries always come at the end. So after a wipe at place i, only entries from i − 1 on are valid. One number is enough: the first valid place."

### Approach 3: One row that is only extended or wiped (recommended)

#### What I say out loud

> "I keep one array `other` and a number `first`. Place j is a possible other end if `other[j]` is true and j is at least `first`. If there is no edge from i − 1 to i, I set `first` to i − 1, and this wipes everything older. If place i has an edge from a possible other end, I set `other[i − 1]`. If neither works, the answer is NO."

#### Intuition

Think of the possible other ends as one growing list. An edge between two neighbours in the order keeps the list alive. A missing edge cuts it off.

```text
Example 3, with the edges between neighbours in the order

place       1      2 ---> 3 ---> 4      5      6 ---> 7

i = 2       first = 1     ends: 1
i = 3       first = 1     ends: 1 2
i = 4       first = 1     ends: 1 2 3
i = 5       first = 4     ends:       4            4-->5 missing: wiped
i = 6       first = 5     ends:         5          5-->6 missing: wiped
i = 7       first = 5     ends:         5
```

Notice that the list changes in only two ways: it gets one new member at the right, or everything except this new member disappears.

Why does a missing edge wipe everything? If place i can't go behind i − 1, it must go behind the other end. Then the path that ends at i − 1 stays where it is, and i − 1 is the other end. There's no choice left. So a missing edge fixes the situation completely: the ends are i and i − 1.

#### Algorithm

1. Read the edges, build both kinds of lists, and compute the topological order.
2. Start with `first` = 0 and `other[0]` = true: the second path is empty.
3. For each place i from 2 to n:
   - `partner[i]` is 0 if `first` is 0, otherwise −1 for "none".
   - Go through the edges into place i, each coming from some place p. If p is i − 1, set `follows`. Otherwise, if p ≥ `first` and `other[p]` is true, set `partner[i]` = p.
   - If `follows` is false, set `first` = i − 1.
   - If there is a partner, set `other[i − 1]` = true.
   - If there is neither, print `NO` and stop.
4. Take a possible other end j for place n, for example the largest one. Walk back as in Approach 2, and print both paths.

#### Why it is correct

**Invariant:** after place i is handled, the places j with j ≥ `first` and `other[j]` = true are exactly the possible other ends, that is, row i of the table in Approach 2.

- For i = 1, only 0 is possible. That is the start.
- **With an edge from i − 1 to i,** row i is row i − 1, plus i − 1 if there is a partner. The program leaves the old entries and adds i − 1 in this case.
- **Without this edge,** row i contains at most i − 1. Setting `first` = i − 1 removes all smaller places. `other[i − 1]` is true only if there is a partner.
- If the row is empty, no way to split the first i places exists. Then the whole graph can't be split either: cutting two paths off after place i would give a split of the first i places.

All old entries are smaller than i − 1, since the other end is always before the newest place. So `first` = i − 1 can never remove too little or too much.

The walk back is the one from Approach 2. It needs that `partner[i]` was a possible other end before place i was added. That is what the program checked.

**The 30-second version to say to the interviewer:**

> "In topological order, every new node goes to the end of a path. So one end is always the newest node, and the state is only the other end. If there is an edge from the previous node to the new one, all other ends stay possible. If not, the new node must go behind the other end, and the previous node becomes the only possible other end. In both cases at most one new end appears. So I keep one list, which I extend or wipe in constant time, and each edge is looked at a constant number of times."

#### Dry run

Example 3.

| i | Edges into i come from | `follows` | `partner[i]` | `first` | Possible other ends | Reason |
|---|---|---|---|---|---|---|
| 2 | none | no | 0 | 1 | 1 | 2 starts the second path |
| 3 | 1, 2 | yes | 1 | 1 | 1, 2 | 3 can go behind 2 or behind 1 |
| 4 | 1, 3 | yes | 1 | 1 | 1, 2, 3 | 4 can go behind 3 or behind 1 |
| 5 | 3 | no | 3 | 4 | 4 | 5 must go behind 3, so 4 is the other end |
| 6 | 4 | no | 4 | 5 | 5 | 6 must go behind 4 |
| 7 | 2, 6 | yes | none | 5 | 5 | 2 < `first`: not possible. 7 goes behind 6 |

The largest possible other end is 5. The walk back is the same as in Approach 2, and the output is `YES`, `4 1 4 6 7`, `3 2 3 5`.

In Example 2, the order is 1, 5, 4, 3, 2. Node 5 can go behind 1 or start a path. Node 4 has no edge from 5, so `first` becomes 2, and node 5 is the only other end. Node 3 has an edge only from 1. That is neither the previous node nor a possible other end. It prints `NO`.

#### Java code

```java title="Approach 3: one row that is only extended or wiped (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] start = new int[m + 1], end = new int[m + 1]; // edge e goes from start[e] to end[e]
        int[] out = new int[n + 1], nextOut = new int[m + 1]; // the edges that leave a node, as a linked list
        int[] into = new int[n + 1], nextInto = new int[m + 1]; // the edges that arrive at a node
        int[] waiting = new int[n + 1];                     // number of predecessors not in the order yet
        for (int e = 1; e <= m; e++) {
            int a = start[e] = read(in), b = end[e] = read(in);
            nextOut[e] = out[a];
            out[a] = e;
            nextInto[e] = into[b];
            into[b] = e;
            waiting[b]++;
        }
        int[] order = new int[n + 1], place = new int[n + 1]; // order[1..n]: every edge goes from left to right
        int size = 0;
        for (int v = 1; v <= n; v++) if (waiting[v] == 0) order[++size] = v;
        for (int i = 1; i <= n; i++) {
            place[order[i]] = i;
            for (int e = out[order[i]]; e != 0; e = nextOut[e]) {
                if (--waiting[end[e]] == 0) order[++size] = end[e];
            }
        }

        boolean[] other = new boolean[n + 1];               // other[j] and j >= first: the other path can end at j
        int[] partner = new int[n + 1];                     // the end j that place i can be appended to
        int first = 0;                                      // smaller places are no possible ends any more
        other[0] = true;                                    // place 0: the other path is empty
        for (int i = 2; i <= n; i++) {
            boolean follows = false;                        // is there an edge from place i - 1 to place i?
            partner[i] = first == 0 ? 0 : -1;
            for (int e = into[order[i]]; e != 0; e = nextInto[e]) {
                int p = place[start[e]];
                if (p == i - 1) follows = true;
                else if (p >= first && other[p]) partner[i] = p;
            }
            if (!follows) first = i - 1;                    // i can't go behind i - 1: all old ends are lost
            if (partner[i] >= 0) other[i - 1] = true;       // i goes behind the other end, so i - 1 is an end
            else if (!follows) {
                System.out.println("NO");
                return;
            }
        }
        int j = n - 1;
        while (!other[j]) j--;                              // any possible end is fine

        int[] before = new int[n + 1];                      // the place before place i on its path, 0 = none
        int last = j;
        for (int i = n; i >= 2; i--) {                      // the ends are i and j
            if (j == i - 1) j = before[i] = partner[i];     // i was put behind the other end
            else before[i] = i - 1;
        }
        System.out.print("YES\n" + path(n, before, order) + path(last, before, order));
    }

    /** The path that ends at place i, as a line: its length, then its nodes from the start. */
    static String path(int i, int[] before, int[] order) {
        int length = 0;
        for (int p = i; p != 0; p = before[p]) length++;
        int[] nodes = new int[length];
        for (int p = i, k = length; p != 0; p = before[p]) nodes[--k] = order[p];
        StringBuilder line = new StringBuilder().append(length);
        for (int v : nodes) line.append(' ').append(v);
        return line.append('\n').toString();
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Kahn's algorithm looks at each edge once from its start. The main loop looks at each edge once from its end. Wiping is one assignment. The search for j, the walk back and the output take O(n) steps.

For the largest input, that is a million looks at edges and a few passes over 200,000 places. This is far below the rough 10^8 simple steps per second. Reading a million numbers takes most of the time.

#### Space complexity

**O(n + m)**: four `int` arrays with m entries and a handful with n entries. For the largest input that is about 14 MB. The text of the output comes on top. There is no recursion.

#### The bridge to the next approach

> "This is the best solution for two paths. It depends on the number two: the state is one number only because one end is known. For three paths, two numbers would be open, and the row would become a table. If the interviewer asks for k paths, I need a different idea: don't build the paths, choose the edges."

### Alternative: Choose as many edges as possible (path cover by matching)

#### What I say out loud

> "Forget the order. A set of paths is a choice of edges in which every node has at most one successor and at most one predecessor. With c chosen edges, n nodes form n − c paths. So I need at least n − 2 chosen edges. Finding the largest choice is a matching problem."

#### Intuition

Start with n separate nodes, which are n paths of length 1. Each chosen edge joins two paths into one. In a graph without a circle, a path can't be joined with itself. So c edges leave n − c paths.

Write each node twice: on the left as "looks for a successor", on the right as "looks for a predecessor". Each edge a → b joins a on the left with b on the right. We choose edges so that no node is used twice on its side. This is a **matching** in a [[a8-bipartite|bipartite graph]], a graph with two sides.

A greedy choice can block a better one. Then somebody has to switch. Take the edges `1 4`, `1 3`, `2 3`:

```text
greedy:   1 --> 3          2 also wants 3, and has no other edge
                           1 edge, 3 paths:  1 3 | 2 | 4

switch:   2 asks for 3,  1 gives it up and takes 4
          1 --> 4   2 --> 3
                           2 edges, 2 paths:  1 4 | 2 3
```

Notice that nobody loses a successor by switching. Node 1 gets another one, and node 2 gets one in addition. Such a chain of switches is called an **augmenting path**.

The algorithm of **Hopcroft and Karp** finds many of them in one round. It first computes with a breadth-first search how many switches are needed from each node. Then it follows only edges to the next level. [[cses-school-dance|School Dance]] is the basic matching problem of this list.

#### Algorithm

1. `after[v]` and `before[v]` are the chosen successor and predecessor, 0 for none.
2. A round: `buildLevels` gives level 0 to all nodes without a successor. If v could take b, but b belongs to w, then w gets the next level. If no free b is found at all, stop.
3. For each node without a successor, `improve` walks along the levels until it finds a free b. Then all nodes on this walk switch.
4. Repeat until n − 2 edges are chosen, or no round helps.
5. With fewer than n − 2 edges, print `NO`. Otherwise start at each node without a predecessor and follow `after`. If there's only one path, print `0` for the second one.

#### Why it is correct

Every split into p paths uses n − p edges, one for each node that isn't the first of its path. In the other direction, c chosen edges with at most one successor and one predecessor per node form paths, because there are no circles. There are n − c of them. So two paths, or one, are possible exactly if n − 2 edges can be chosen.

That a choice is the largest if no chain of switches helps is a well-known theorem of Berge. The code stops with `NO` only when the breadth-first search finds no such chain.

#### Dry run

The small example with the edges `1 4`, `1 3`, `2 3` and n = 4. At least 2 edges are needed.

| Round | Node | What happens | Chosen edges |
|---|---|---|---|
| 1 | 1 | takes the free 3 | 1 → 3 |
| 1 | 2 | 3 belongs to 1, and 1 has the same level: no | 1 → 3 |
| 1 | 3, 4 | have no edges | 1 → 3 |
| 2 | 2 | asks for 3. 1 is one level higher, switches to 4 | 1 → 4, 2 → 3 |
| 2 | 3, 4 | have no edges | 1 → 4, 2 → 3 |

Two edges are chosen. It prints `YES`, `2 1 4`, `2 2 3`. In Example 3, the first round already finds 1 → 4, 2 → 3, 3 → 5, 4 → 6 and 6 → 7, without any switch.

#### Java code

```java title="Alternative: path cover by matching (Hopcroft-Karp)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n;
    static int[] out, nextOut, end;                         // the edges that leave a node, as a linked list
    static int[] after, before;                             // chosen successor and predecessor, 0 = none
    static int[] level, queue, edge, stack;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        out = new int[n + 1];
        nextOut = new int[m + 1];
        end = new int[m + 1];
        for (int e = 1; e <= m; e++) {
            int a = read(in);
            end[e] = read(in);
            nextOut[e] = out[a];
            out[a] = e;
        }
        after = new int[n + 1];
        before = new int[n + 1];
        level = new int[n + 1];
        queue = new int[n];
        edge = new int[n + 1];
        stack = new int[n + 1];
        int chosen = 0;
        while (chosen < n - 2 && buildLevels()) {
            System.arraycopy(out, 0, edge, 0, n + 1);       // edge[v] = the next edge to try at v
            for (int v = 1; v <= n; v++) if (after[v] == 0 && improve(v)) chosen++;
        }
        if (chosen < n - 2) {                               // n - chosen paths are needed, more than 2
            System.out.println("NO");
            return;
        }
        StringBuilder text = new StringBuilder("YES\n");
        int paths = 0;
        for (int v = 1; v <= n; v++) {
            if (before[v] != 0) continue;                   // only the first node of a path has no predecessor
            int length = 0;
            for (int w = v; w != 0; w = after[w]) length++;
            text.append(length);
            for (int w = v; w != 0; w = after[w]) text.append(' ').append(w);
            text.append('\n');
            paths++;
        }
        if (paths == 1) text.append("0\n");
        System.out.print(text);
    }

    /** Numbers the nodes by their distance from the nodes without a successor. False: nothing can be improved. */
    static boolean buildLevels() {
        Arrays.fill(level, -1);
        int size = 0;
        boolean found = false;
        for (int v = 1; v <= n; v++) {
            if (after[v] != 0) continue;
            level[v] = 0;
            queue[size++] = v;
        }
        for (int i = 0; i < size; i++) {
            for (int e = out[queue[i]]; e != 0; e = nextOut[e]) {
                int w = before[end[e]];                     // the node that has this successor now
                if (w == 0) found = true;
                else if (level[w] < 0) {
                    level[w] = level[queue[i]] + 1;
                    queue[size++] = w;
                }
            }
        }
        return found;
    }

    /** Gives node s a successor. Nodes on the way may have to change theirs. */
    static boolean improve(int s) {
        int top = 0;
        stack[0] = s;
        while (top >= 0) {
            int v = stack[top], e = edge[v];
            if (e == 0) {                                   // no edge left: v can't help
                level[v] = -1;
                if (--top >= 0) edge[stack[top]] = nextOut[edge[stack[top]]];
                continue;
            }
            int w = before[end[e]];
            if (w == 0) {                                   // a free successor: everyone on the stack switches
                for (int k = top; k >= 0; k--) {
                    after[stack[k]] = end[edge[stack[k]]];
                    before[after[stack[k]]] = stack[k];
                }
                return true;
            }
            if (level[w] == level[v] + 1) stack[++top] = w;
            else edge[v] = nextOut[e];
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · √n)** in the worst case. One round costs O(n + m), and a known theorem says that O(√n) rounds are enough. For the largest input, the bound is about 5 · 10^5 · 447 ≈ 2.2 · 10^8 steps. In three random graphs with 200,000 nodes, I counted 4, 24 and 4 rounds.

#### Space complexity

**O(n + m)** for the edges and seven arrays with about n entries. The walk uses its own stack, so there is no recursion.

## 5. Comparison table

n = number of nodes, m = number of edges. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both paths | O(2^n · n) | O(2^n · n) | O(n²) |
| 2. Table of other ends | O(n² + m) | O(n² + m) | O(n² + m), 20 GB for the largest n |
| 3. One row | O(n + m) | O(n + m) | O(n + m) |
| Alternative: matching | O(m · √n) | O(m · √n) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both paths | Shows the order and the choices | Exponential | As a reference for tests with up to 20 nodes |
| 2. Table of other ends | The step where the state is found; easy to check by hand | Too much time and memory | On the way to Approach 3, or for a few thousand nodes |
| 3. One row | Linear; short main loop | Works only for two paths | The answer in an interview |
| Alternative: matching | Works for any number of paths | More code; slower bound | If the question is "how many paths are needed?" |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Get there through the table: say what a state is, draw the rows for a small example, and let the interviewer see that a row is copied or wiped.

**Is it optimal?** Yes, up to constant factors. The paths themselves have n nodes, so the output needs Ω(n) steps. And in the worst case, a correct program must read essentially all edges, because a single edge can decide between `YES` and `NO`.

**When another one is better in practice:** if you know matching well and have a library for it, the alternative is a correct answer with little thinking. It also answers the question for k paths. But writing Hopcroft–Karp from memory under time pressure is risky.

**Where to stop:** after Approach 3. Constant factors in reading the input are the only thing left.

## 7. Interview script: code it and test it

### What I say while coding

> "I store places, not nodes, in `other`, `partner` and `before`. Only at the output do I go back to node numbers with `order`."

> "I need the edges from both sides: the outgoing ones for the topological order, and the incoming ones for the main loop."

> "`first == 0` means that there was no wipe so far. Then the second path can still be empty, and place i can start it."

> "I check the edges into place i *before* I change `first`. The question is what was possible after place i − 1."

> "I don't treat the edge from i − 1 as a partner. That is move A, not move B."

> "For the walk back: if the other end is i − 1, the last move was B. Otherwise it was A. I don't look at `partner` in the second case, even if there is one."

> "Both paths come out backwards. I count the length first, and then fill an array from its end."

### Testing out loud

**A normal case, Example 3:** the possible ends grow to 1, 2, 3, then they are wiped to 4 and to 5. The output is `4 1 4 6 7` and `3 2 3 5`. All seven nodes, only given edges. Correct.

**Example 1:** the order is 1, 3, 2, 4, 5. There is no edge between the first four neighbours: each time the row is wiped. At the end, 5 follows 4, and the other end is place 3, which is node 2. The output is `3 3 4 5` and `2 1 2`. This is the sample answer with the paths swapped. Correct.

**Example 2:** the loop finds no position for the fourth node of the order. `NO`. Correct.

**Two nodes without an edge:** place 2 starts the second path. The output is `1 2` and `1 1`. Correct.

**Three nodes without an edge:** after place 2, `first` is 1, so the second path isn't empty any more. Place 3 has no incoming edges. `NO`. Correct.

**A path against the numbers:** the order is 4, 3, 2, 1. Each place follows the one before, and `first` stays 0. So 0, 1, 2, 3 are all possible ends. The program takes the largest, place 3, and prints `1 1` and `3 4 3 2`. That is valid, although one path would be enough. Correct.

**Two into one into two:** the edges are `1 3`, `2 3`, `3 4`, `3 5`, and the order is 1, 2, 3, 5, 4. Node 5 can go behind 3. Node 4 can't go behind 5, and 3 isn't an end any more. `NO`. Correct.

**Repeated edges:** the output is `2 3 4` and `2 1 2`. Kahn's algorithm counts each copy up once and down once. Correct.

**200,000 nodes in one path:** there are only loops, so nothing overflows. My tests include it.

**Official tests:** Approaches 2 and 3 and the alternative pass all 4 CSES tests stored with this site. Approach 1 passes three of them. It didn't finish the fourth, a graph with 200 nodes and the answer `NO`, within 20 seconds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Edges between neighbours, unused edges, empty path, output |
| Order and choices | 6 min | Topological order, why nodes are only appended |
| The state | 8 min | One end is the newest node, the two moves, the table for a small example |
| One row | 6 min | Copy or wipe, `first` |
| Code | 11 min | Lists, order, main loop, walk back |
| Test | 4 min | Example 3, three nodes without edges |
| Follow-ups | 4 min | k paths, shared nodes |
| Reserve | 2 min | |

**Where the time should go:** into the picture with the two moves. Once "move B always leaves i − 1 as the other end" is on the board, the rest follows from it.

**If you get stuck:**

1. Forget about the output at first. Decide only between YES and NO, and add `partner` later.
2. Write the table of Approach 2 for six or seven nodes by hand, and compare neighbouring rows.
3. If the state doesn't come to you, ask: "Two people have built different paths for the first i nodes. When does the rest look the same for both?"

## 9. Interviewer challenges

### About the state

#### Why is it enough to know the other end? You throw away the whole history of the paths.

**What they are testing:** whether you can justify a state.

**How to reason:** list what the next move looks at.

**What I say:** "The next node looks only at the last nodes of the two paths: is there an edge or not? What came before can't be changed any more and is never asked again. And I know one of the two ends for free, because the newest node is always at the end of its path."

**Nuance:** for the output I need the history. But I don't store it for each state. One partner per place is enough, because the other end says which move was the last.

#### If several other ends have an edge to the new node, which one do you take?

**What they are testing:** whether you see that the choice has no influence.

**How to reason:** compare the situation after both choices.

**What I say:** "Any of them. After the move, the ends are the new node and the previous node, no matter where the new node was attached. So the future is the same. My code keeps the last one that it finds in the list."

**Nuance:** the choice does change the printed paths. That's fine, because every valid answer is accepted.

### About shortcuts

#### Isn't the answer NO exactly if there are three nodes without a route between them?

**What they are testing:** whether you mix up "edge" and "reachable".

**How to reason:** three such nodes surely make it impossible. Is the other direction true as well?

**What I say:** "No. Take the edges 1 → 3, 2 → 3, 3 → 4 and 3 → 5. Of any three nodes, two are connected by a route. But 4 and 5 both need node 3 right before them, or start their own path. Together with the starts 1 and 2, that's at least three paths. So the answer is NO."

**Nuance:** the claim is true if the paths may share nodes. Then node 3 could be used twice. This is Dilworth's theorem, see section 10.

#### Can you find a longest path first, and check whether the rest is a path?

**What they are testing:** whether you test greedy ideas with small examples.

**How to reason:** look for a graph in which the longest path takes the wrong nodes.

**What I say:** "It can fail. Take the edges 1 → 2, 2 → 3, 2 → 5, 4 → 5 and 5 → 6. The longest path is 1, 2, 5, 6. Then 3 and 4 are left, with no edge between them. But 1, 2, 3 and 4, 5, 6 is a solution."

**Nuance:** I searched all graphs by program, and there is no counterexample with fewer than 6 nodes. So a few hand-made tests can easily miss this mistake.

#### Does your result depend on which topological order you get?

**What they are testing:** whether the proof used something special about the order.

**How to reason:** find the property of the order that the proof uses.

**What I say:** "The answer YES or NO doesn't. The proof only uses that all edges go to the right. The table looks different for another order, and so can the printed paths."

**Nuance:** the order also decides how often the row is wiped. For the time it makes no difference, since wiping is one assignment.

## 10. Follow-up questions the interviewer might ask

**"How many paths are needed at least?"**
Use the matching of the alternative without stopping early. The answer is n minus the size of the largest matching. O(m · √n) time, O(n + m) space.

**"What if the paths may share nodes, so that each node is in at least one path?"**
Then being reachable is enough, since a path may run through nodes of the other one. Compute which nodes can be reached from which, and solve the first question on this larger graph. The reachability needs O(n · m / 64) time and n²/8 bytes with bits, as in [[cses-reachable-nodes|Reachable Nodes]]. So this works for tens of thousands of nodes, not for 200,000. The graph 1 → 3, 2 → 3, 3 → 4, 3 → 5 then gets the answer YES.

**"Count the ways to split the graph."**
Store a number of ways for each possible other end instead of true or false. An edge from i − 1 to i keeps all numbers. A missing edge wipes them. The new number for i − 1 is the sum over all partners, including the empty path. Each edge is still used once, so it's O(n + m) time and space, with a modulus for the large numbers.

**"Every edge has a length. Find the split with the smallest total length."**
Store the smallest total for each other end. Move A adds the length of the edge i − 1 → i to *all* entries. Keep this as one common extra number instead of changing each entry. Move B takes the minimum over the partners. O(n + m) time and space.

**"What if the graph can contain circles?"**
Then the problem is NP-hard: no algorithm with polynomial time is known. Add one separate node to any graph. Two paths exist now exactly if one path through all old nodes exists, and this is the Hamiltonian path problem. For about 20 nodes, use sets as bits as in [[cses-hamiltonian-flights|Hamiltonian Flights]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Putting each node behind the newest one whenever there is an edge.** Example 3 then gives `NO` (verified): 3 goes behind 2, 4 behind 3, and 5 finds no place. Both CSES examples still pass, so they don't show the mistake.
- **Using reachability instead of edges.** The graph with 1 → 3, 2 → 3, 3 → 4, 3 → 5 looks fine then, but the answer is NO.
- **Taking the node numbers as the order.** For the path 4 → 3 → 2 → 1, the program then prints `NO` (verified).
- **Storing both ends as a pair.** It isn't wrong, but it hides that one of them is known, and with it the way to a linear solution.

### Implementation mistakes

> [!MISTAKE] Forgetting to wipe the old ends
> Without the line that sets `first`, Example 2 gives `YES`, `2 1 2`, `3 5 4 3` (verified). There is no edge from 5 to 4. The place i was put behind i − 1 in the walk back, although nothing allows it.

- **Setting `first`, but not checking it.** With the test `other[p]` alone, Example 1 prints the paths `1 4 5` and `3 2` (verified). There's no edge from 3 to 2.
- **Mixing up nodes and places.** With `start[e]` instead of `place[start[e]]`, Example 1 gives `4 1 2 4 5` and `1 3` (verified), but there is no edge from 2 to 4. Example 3 is still right, because its nodes happen to be in order.
- **Using `partner[i]` in the walk back whenever there is one.** For Example 3, this gives `4 1 4 6 7` and `3 1 3 5` (verified): node 1 appears twice, and node 2 is missing. The partner counts only if the other end is i − 1.
- **Never opening the second path.** If `partner[i]` starts with −1 even while `first` is 0, two nodes without an edge give `NO` (verified).
- **Printing nothing for an empty path.** The format asks for two lines, so an empty path is the line `0`. In Approach 3 this never happens, because for n ≥ 2 it always finds two non-empty paths. In the alternative it does happen.
- **A recursive walk back or depth-first search.** A path can have 200,000 nodes.

## 12. Pattern recognition

**The pattern:** go through a graph without circles in topological order and keep only what the future needs. Then compare neighbouring rows of the table: if most entries are only copied, keep one row.

**Signals in the problem statement:**

- "Acyclic directed graph": there is an order, and it's the key to nearly everything.
- "Each node in exactly one of the paths": a split into a fixed small number of paths.
- "Any solution": a state only has to be possible or not.
- n is too large for a table over pairs, but the state seems to need a pair.

**Related problems in this list:**

- [[cses-longest-flight-route|Longest Flight Route]]: one path in a graph without circles, also with a walk back.
- [[cses-game-routes|Game Routes]]: counting in topological order.
- [[cses-course-schedule|Course Schedule]]: the topological order itself, with Kahn's algorithm.
- [[cses-school-dance|School Dance]]: matching, the tool for k paths.
- [[cses-teleporters-path|Teleporters Path]]: one path that uses every *edge* once. There, counting degrees is enough.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: one path through every node, in a graph that may have circles.

**Takeaway:** a state with two numbers may have only one free number. And if a row of a table is only copied or wiped, you don't need the table.

## 13. 60-second revision card

**Key insight:** in topological order, one path always ends at the newest node. A missing edge between neighbours in the order leaves only one possible other end.

**Invariant:** the places j ≥ `first` with `other[j]` = true are exactly the possible ends of the other path.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Split into Two Paths with one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] start = new int[m + 1], end = new int[m + 1];
        int[] out = new int[n + 1], nextOut = new int[m + 1];
        int[] into = new int[n + 1], nextInto = new int[m + 1];
        int[] waiting = new int[n + 1];
        for (int e = 1; e <= m; e++) {
            int a = start[e] = read(in), b = end[e] = read(in);
            nextOut[e] = out[a];
            out[a] = e;
            nextInto[e] = into[b];
            into[b] = e;
            waiting[b]++;
        }
        int[] order = new int[n + 1], place = new int[n + 1];
        int size = 0;
        for (int v = 1; v <= n; v++) if (waiting[v] == 0) order[++size] = v;
        for (int i = 1; i <= n; i++) {
            place[order[i]] = i;
            for (int e = out[order[i]]; e != 0; e = nextOut[e]) {
                if (--waiting[end[e]] == 0) order[++size] = end[e];
            }
        }

        boolean[] other = new boolean[n + 1];
        int[] partner = new int[n + 1];
        int first = 0;
        other[0] = true;
        for (int i = 2; i <= n; i++) {
            boolean follows = false;
            partner[i] = first == 0 ? 0 : -1;
            for (int e = into[order[i]]; e != 0; e = nextInto[e]) {
                int p = place[start[e]];
                if (p == i - 1) follows = true;
                else if (p >= first && other[p]) partner[i] = p;
            }
            if (!follows) first = i - 1;
            if (partner[i] >= 0) other[i - 1] = true;
            else if (!follows) {
                System.out.println("NO");
                return;
            }
        }
        int j = n - 1;
        while (!other[j]) j--;

        int[] before = new int[n + 1];
        int last = j;
        for (int i = n; i >= 2; i--) {
            if (j == i - 1) j = before[i] = partner[i];
            else before[i] = i - 1;
        }
        System.out.print("YES\n" + path(n, before, order) + path(last, before, order));
    }

    static String path(int i, int[] before, int[] order) {
        int length = 0;
        for (int p = i; p != 0; p = before[p]) length++;
        int[] nodes = new int[length];
        for (int p = i, k = length; p != 0; p = before[p]) nodes[--k] = order[p];
        StringBuilder line = new StringBuilder().append(length);
        for (int v : nodes) line.append(' ').append(v);
        return line.append('\n').toString();
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- An edge is needed, being reachable is not enough.
- No edge from i − 1 to i: all old ends are gone.
- Places and node numbers are different things.
- In the walk back, use the partner only if the other end is i − 1.
- No recursion.

**What to say in one breath:** "I sort the nodes topologically and append them one by one to one of two paths. One end is always the newest node, so the state is the other end. If the previous node has an edge to the new one, all states stay. If not, the new node must go behind the other end, and the previous node becomes the only state. A new state appears only at the previous node. So one row with a wipe marker is enough, plus one partner per node to rebuild the paths. That's linear."
