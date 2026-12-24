---
problemId: cses-graph-coloring
title: Graph Coloring
source: cses
sourceUrl: https://cses.fi/problemset/task/3308
difficulty: hard
patterns: [advanced-graphs, bitmask-dp, subsets, backtracking, graph-coloring]
relatedLessons: [a8-graph-coloring, a11-bitmask-dp, a13-bitmasking, a9-pruning, a8-bipartite]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a graph with n nodes and m edges. Give each node a color, so that the two ends of every edge have different colors. Use as few colors as possible. Print this smallest number k, and then the color of each node as a number from 1 to k. If there are several ways, any of them is accepted.

**Example 1** (the CSES example)

```text
Input        Output         1 --- 2
4 4          2              |     |
1 2          1 2 1 2        4 --- 3
2 3
3 4
4 1
```

Neighbours in the square need different colors, so one color isn't enough. Two colors work: 1 and 3 get the first one, 2 and 4 the second one.

**Example 2** (an extra example)

```text
Input        Output         1 --- 2
4 4          3               \   /
1 2          1 2 3 1           3 --- 4
2 3
1 3
3 4
```

The nodes 1, 2 and 3 are all connected with each other, so they need three colors. Node 4 may have the color of node 1 or of node 2.

**What the problem statement guarantees**

- 1 ≤ n ≤ 16.
- 0 ≤ m ≤ n(n − 1)/2, and the graph is simple: no edge from a node to itself, and no edge twice.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A program that is right for small graphs is short. The question is how to stay fast with 16 nodes, and how to be sure that the number of colors is the smallest.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Color the nodes one after the other with the first free color. Find a graph where this uses too many colors.
3. How many ways are there to give 16 nodes one of 5 colors? Compare this with 10^8.
4. Look at the limit n ≤ 16. What could you store for every possible group of nodes?
5. Test with a graph without edges, and with a graph that has all edges.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the result from the side of the colors. All nodes with color 1 form a group without an edge inside. The same holds for each other color. So you have to split the nodes into as few such groups as possible. How many groups of nodes exist at all?

> [!HINT] Hint 2: the kind of tool you need
> There are only 2^16 = 65,536 sets of nodes, and a set fits into one `int`, one bit per node. Compute the smallest number of colors for every set, from small sets to large ones. To color a set, choose the first color group. What remains is a smaller set, and its answer is known.

> [!HINT] Hint 3: almost the whole plan
> First compute for each set if it has no inner edge. Then, for each set, take its lowest node. This node is in some group. Try every subset that contains this node, lies in the set, and has no inner edge: the cost is 1 plus the answer for the rest. Walk through the subsets with `part = (part - 1) & rest`. Store the best group of each set. At the end, take off the stored groups one by one, and give each a new color.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give 2 and 3 colors
- [ ] A graph without edges gives one color
- [ ] A graph with all edges gives n colors
- [ ] I know how many steps my program needs for n = 16, and it isn't a guess
- [ ] My program also prints the coloring, not only the number

## 3. Interview script: understand the problem (≈4 min)

**Me:** Neighbours must have different colors, and I want the smallest number of colors. Do you also want the coloring itself?

**Interviewer:** Yes, one color per node. Any best coloring is fine.

**Me:** Can the graph fall into several parts?

**Interviewer:** Yes. There may be no edges at all.

**Me:** My first thought is greedy: go through the nodes, and give each one the first color that no neighbour has. Let me test this idea before I trust it. I take eight nodes. Each odd node is connected to all even nodes, except to the one right after it.

```text
odd nodes    1   3   5   7        1 is connected to 4, 6, 8
even nodes   2   4   6   8        3 is connected to 2, 6, 8   and so on

greedy, in the order 1, 2, 3, ...
node         1  2  3  4  5  6  7  8
color        1  1  2  2  3  3  4  4        4 colors

better: all odd nodes color 1, all even nodes color 2
```

**Me:** So greedy can use twice as many colors as needed, only because the order was bad.

**Interviewer:** Is there a rule that always works?

**Me:** For two colors, yes: a search through the graph decides that. For three or more colors, nobody knows a fast method for all graphs. The problem is NP-hard. But n is at most 16, and that number invites a method that looks at all sets of nodes.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 16 | Exponential work is fine, if the base is small. 2^16 = 65,536 sets, 3^16 ≈ 4.3 · 10^7 pairs of a set and a subset. |
| m up to n(n − 1)/2 = 120 | The graph can have all edges. Then every node needs its own color. |
| Simple graph | No node is its own neighbour. So a coloring always exists. |
| Time limit 1 s | k^16 colorings are too many already for k = 4: about 4.3 · 10^9. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The coloring must be printed | I have to remember the choices, not only the numbers. |
| Any best coloring is accepted | I don't care which color a group gets. |
| The graph may have several parts | A solution over sets of nodes needs no special case for this. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Every color from 1 to k is used | Otherwise k would not be the smallest number. |
| Edges are given in no special order | I store them in both directions. |

### Edge cases I will keep in mind

- One node.
- No edges.
- All edges: n colors.
- Several parts, with single nodes among them.
- A graph with two colors where greedy fails, as above.
- A ring with an odd number of nodes: it needs 3 colors, although it has no triangle if it has 5 or more nodes.
- n = 16.

## 4. Think out loud: from first idea to best solution

> "Greedy is wrong, so I start with trying everything. Then I look at the waste: many colorings are the same up to the names of the colors, and many are wrong after two nodes. A search with undo removes both. It's fast on the graphs that I tried, but I can't promise a good bound. So I ask what a color is: a group without inner edges. And I compute the best split for every set of nodes."

### Approach 1: Try all colorings (too slow)

#### What I say out loud

> "I try k = 1, 2, 3 and so on. For each k, I go through all k^n ways to color the nodes, and check all edges. The first valid coloring uses the fewest colors."

#### Intuition

A coloring with k colors is like a number with n digits, and each digit goes from 0 to k − 1. So I can count through all of them, like the counter in an old car.

#### Algorithm

1. Start with k = 1.
2. Start with the color 0 for all nodes.
3. If no edge has equal colors, print the coloring.
4. Otherwise count up: raise the last digit. If it was k − 1, set it to 0 and raise the digit before it.
5. If the counter runs over, take the next k.

#### Why it is correct

The counter visits every coloring with k colors once. So if the program moves on to k + 1, no coloring with k colors is valid. The first k with a valid coloring is therefore the smallest. It ends at k = n at the latest, where all nodes can be different.

#### Dry run

Example 2, the triangle 1-2-3 with node 4 at node 3. The digits are the colors of the nodes 1 to 4.

| k | Colorings tried | Result |
|---|---|---|
| 1 | `0000` | edge 1-2 has equal ends; the counter runs over |
| 2 | `0000`, `0001`, `0010`, …, `1111` | all 16 are invalid |
| 3 | `0000`, `0001`, `0002`, `0010`, …, `0112` | 15 invalid ones |
| 3 | `0120` | valid, the 16th try |

The program prints 3 and `1 2 3 1`, since it adds 1 to each digit.

#### Java code

```java title="Approach 1: try all colorings (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] near = new int[n];                            // near[v]: bit u is set if u and v are connected
        for (int i = 0; i < m; i++) {
            in.nextToken();
            int a = (int) in.nval - 1;
            in.nextToken();
            int b = (int) in.nval - 1;
            near[a] |= 1 << b;
            near[b] |= 1 << a;
        }
        int k = 1;
        int[] color = tryAll(near, k);
        while (color == null) color = tryAll(near, ++k);
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int c : color) out.append(c + 1).append(' ');
        System.out.println(out);
    }

    /** Goes through all k^n colorings, like a counter with n digits from 0 to k - 1. */
    static int[] tryAll(int[] near, int k) {
        int n = near.length;
        int[] color = new int[n];
        while (true) {
            if (valid(near, color)) return color;
            int v = n - 1;
            while (v >= 0 && color[v] == k - 1) color[v--] = 0;
            if (v < 0) return null;                         // that was the last coloring
            color[v]++;
        }
    }

    static boolean valid(int[] near, int[] color) {
        for (int v = 0; v < color.length; v++) {
            for (int u = 0; u < v; u++) {
                if (color[u] == color[v] && (near[v] >> u & 1) == 1) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n² · (1^n + 2^n + … + k^n))**, where k is the answer. The check looks at up to n(n − 1)/2 pairs of nodes, but it often stops early. With 16 nodes, k = 4 alone has 4.3 · 10^9 colorings, and k = 8 has 2.8 · 10^14.

#### Space complexity

**O(n)** for the coloring. The graph is stored as one `int` per node.

#### The bridge to the next approach

> "If the nodes 1 and 2 are connected and both have color 0, the other 14 nodes don't matter. But I still go through all their colors. I also try `0120` and `1201`, although only the names of the colors are different. Both can be avoided if I color node by node."

### Approach 2: Node by node with undo (no good bound)

#### What I say out loud

> "I color the nodes in order. A node may get a color that is already used, if no neighbour has it. Or it gets one new color. All new colors are equal in value, so I try only the first of them. If a node has no possible color, I go back."

#### Intuition

This is backtracking with two kinds of **pruning**, which means cutting off branches early. See [[a9-pruning|Pruning]]. The first cut: stop at the first conflict. The second cut: at most one new color.

A ring of 5 nodes with k = 2 and k = 3 colors:

```mermaid title="Ring 1-2-3-4-5-1: k = 2 ends in a dead end, k = 3 works"
flowchart TD
    A["k = 2"] --> B["node 1: color 1"]
    B --> C["node 2: color 2"]
    C --> D["node 3: color 1"]
    D --> E["node 4: color 2"]
    E --> F["node 5: neighbours have 1 and 2: dead end"]
    G["k = 3"] --> H["node 1: color 1"]
    H --> I["node 2: color 2"]
    I --> J["node 3: color 1"]
    J --> K["node 4: color 2"]
    K --> L["node 5: new color 3"]
```

Notice that the left side has no second branch at all. Every node except the last one had exactly one possible color, so k = 2 is refuted after 5 calls instead of 32 colorings.

#### Algorithm

`color(v, used, k)` colors the nodes from v on, if `used` colors are in use:

1. If all nodes are colored, return true.
2. For each old color, and for one new color if fewer than k are used: skip it if a neighbour of v has it. Otherwise give it to v and go on with the next node.
3. If this fails, take the color away again and try the next one.
4. If no color works, return false.

`group[c]` holds the nodes with color c as bits. So the test for a conflict is one step: `group[c] & near[v]`.

#### Why it is correct

**Only valid colorings:** each node is compared with all neighbours that were colored before it. So every edge is checked when its second end gets a color.

**No coloring is missed:** take any valid coloring with at most k colors. Rename its colors in the order in which they first appear. The result is also valid, and in it, each node has an old color or the next new one. The search visits exactly such colorings. So if it returns false, k colors are not enough.

#### Dry run

Example 2. The groups are written as sets of nodes.

| k | Node | Groups before | Possible colors | Choice |
|---|---|---|---|---|
| 1 | 1 | none | 1 (new) | 1 |
| 1 | 2 | {1} | none: neighbour 1 has color 1 | back, k = 1 fails |
| 2 | 1 | none | 1 (new) | 1 |
| 2 | 2 | {1} | 2 (new) | 2 |
| 2 | 3 | {1}, {2} | none | back, k = 2 fails |
| 3 | 1 | none | 1 (new) | 1 |
| 3 | 2 | {1} | 2 (new) | 2 |
| 3 | 3 | {1}, {2} | 3 (new) | 3 |
| 3 | 4 | {1}, {2}, {3} | 1 or 2 | 1, all nodes are colored |

It prints 3 and `1 2 3 1`. Color 2 for node 4 is never tried, because color 1 worked.

#### Java code

```java title="Approach 2: node by node with undo"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] near = new int[n];                            // near[v]: bit u is set if u and v are connected
        for (int i = 0; i < m; i++) {
            in.nextToken();
            int a = (int) in.nval - 1;
            in.nextToken();
            int b = (int) in.nval - 1;
            near[a] |= 1 << b;
            near[b] |= 1 << a;
        }
        int k = 1;
        int[] group = new int[n];                           // group[c]: the nodes with color c, as bits
        while (!color(0, 0, k, near, group)) k++;
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int v = 0; v < n; v++) {
            int c = 0;
            while ((group[c] >> v & 1) == 0) c++;
            out.append(c + 1).append(' ');
        }
        System.out.println(out);
    }

    /** Colors the nodes from v on. The colors 0 to used - 1 are in use, and k colors are allowed. */
    static boolean color(int v, int used, int k, int[] near, int[] group) {
        if (v == near.length) return true;
        for (int c = 0; c <= used && c < k; c++) {          // the old colors and at most one new color
            if ((group[c] & near[v]) != 0) continue;        // a neighbour has this color
            group[c] |= 1 << v;
            if (color(v + 1, Math.max(used, c + 1), k, near, group)) return true;
            group[c] ^= 1 << v;                             // take the color back
        }
        return false;
    }
}
```

#### Time complexity

**Exponential.** Without edges to cut branches, the search could go through all ways to split n nodes into groups. For n = 16 there are 10,480,142,147 of them (the Bell number). But a graph without edges is finished at once with k = 1, and edges cut branches. So the real worst case is smaller, and I don't know a good formula for it.

I looked for bad graphs with 16 nodes by a program that changes edges at random and keeps the changes that need more calls. The worst one that I found needed 24,121,766 calls. That's well below a second. So this program is probably fast enough, but I can't prove it.

#### Space complexity

**O(n)** for the groups and for the recursion, which is at most 17 calls deep.

#### The bridge to the next approach

> "In practice this would pass. But if you ask me for a guarantee, I have none. What work is repeated? After ten nodes, only the split into groups counts, and the same rest of the graph is colored again and again. So I turn the view around: I don't assign colors to nodes. I choose complete color groups, and I remember the best result for each set of nodes."

### Approach 3: Best answer for every set of nodes (recommended)

#### What I say out loud

> "Let `fewest[set]` be the smallest number of colors for the nodes in this set. The lowest node of the set belongs to some color group. I try all groups without inner edges that contain it. The rest is a smaller set, which I've solved already. There are 3^16 / 2, about 21.5 million, pairs of a set and a group. That's a guarantee."

#### Intuition

A set of nodes is stored as a number with one bit per node, a **bitmask** ([[a13-bitmasking|Bitmasking]]). An answer for every set, computed from smaller sets, is **bitmask DP** ([[a11-bitmask-dp|Bitmask DP]]).

For all four nodes of Example 2, the last step looks like this:

```text
set {1,2,3,4}: which group does node 1 belong to?

group            inner edge?     rest         1 + fewest[rest]
{1,2,3,4}        1-2             -            -
{1,3,4}          1-3             -            -
{1,2,4}          1-2             -            -
{1,4}            none            {2,3}        1 + 2 = 3
{1,2,3}          1-2             -            -
{1,3}            1-3             -            -
{1,2}            1-2             -            -
{1}              none            {2,3,4}      1 + 2 = 3
```

Notice that I ask only for the group of node 1. Every coloring has exactly one such group, so nothing is lost, and the groups without node 1 don't have to be tried.

**Why isn't it enough to take the largest group first?** That's a tempting shortcut, and it's wrong. In the next graph, the largest group without inner edges is {3, 4, 5, 6}. The rest, 1 and 2, are connected, so this gives 3 colors. But {1, 3, 4} and {2, 5, 6} need only 2.

```text
    3       5
     \     /
      2---1
     /     \
    4       6
```

#### Algorithm

1. Compute `free[set]`: there is no edge inside the set. Take out the lowest node v. The set is free if the rest is free and v has no neighbour in the rest.
2. `fewest[0] = 0`. Go through all sets in increasing order of their number.
3. For each set, let `low` be its lowest node, and `rest` the others. For each subset `part` of `rest`: if `part` with `low` is free, compare `fewest[set without this group] + 1` with the best value. Remember the best group in `first[set]`.
4. Start with all nodes. Take off the group `first[set]`, give it the next color, and repeat with the rest.

**How to visit all subsets of `rest`:** start with `part = rest`. The next one is `(part - 1) & rest`. The minus one changes the lowest set bit to 0 and all bits below it to 1. The `&` keeps only the bits that belong to `rest`. So this is the next smaller number that uses only bits of `rest`. The last one is 0, the empty subset, and it must be visited too: then `low` is alone in its group.

#### Why it is correct

By induction over the sets, `fewest[set]` is the smallest number of colors:

- **Not too small:** each value comes from a real group without inner edges, plus a valid coloring of the rest. The group gets a color of its own, so the edges between the group and the rest are fine.
- **Not too large:** take a best coloring of the set, with k colors. The group of the lowest node has no inner edge, and the loop tries it. The rest is colored with k − 1 colors, so `fewest[rest]` is at most k − 1.
- **The order works:** the rest has fewer bits than the set, and only bits of the set. So its number is smaller, and it was computed before.

**The 30-second version for the interviewer:** "A coloring is a split into groups without inner edges. The lowest node is in one of them. I try every possible group for it, and add the best answer for the rest, which is a smaller number and already known. So I look at every possible split, but each rest is solved only once."

#### Dry run

Example 2. All 15 sets in the order of the program:

| Set (number) | Free groups with the lowest node | `fewest` | `first` |
|---|---|---|---|
| {1} (1) | {1} | 1 | {1} |
| {2} (2) | {2} | 1 | {2} |
| {1,2} (3) | {1} | 2 | {1} |
| {3} (4) | {3} | 1 | {3} |
| {1,3} (5) | {1} | 2 | {1} |
| {2,3} (6) | {2} | 2 | {2} |
| {1,2,3} (7) | {1} | 3 | {1} |
| {4} (8) | {4} | 1 | {4} |
| {1,4} (9) | {1,4}, {1} | 1 | {1,4} |
| {2,4} (10) | {2,4}, {2} | 1 | {2,4} |
| {1,2,4} (11) | {1,4}, {1} | 2 | {1,4} |
| {3,4} (12) | {3} | 2 | {3} |
| {1,3,4} (13) | {1,4}, {1} | 2 | {1,4} |
| {2,3,4} (14) | {2,4}, {2} | 2 | {2,4} |
| {1,2,3,4} (15) | {1,4}, {1} | 3 | {1,4} |

Then the groups are taken off: {1, 4} gets color 1, the rest is {2, 3}. {2} gets color 2, and {3} gets color 3. The output is 3 and `1 2 3 1`.

#### Java code

```java title="Approach 3: best answer for every set of nodes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] near = new int[n];                            // near[v]: bit u is set if u and v are connected
        for (int i = 0; i < m; i++) {
            in.nextToken();
            int a = (int) in.nval - 1;
            in.nextToken();
            int b = (int) in.nval - 1;
            near[a] |= 1 << b;
            near[b] |= 1 << a;
        }
        int all = (1 << n) - 1;
        boolean[] free = freeSets(near);
        int[] fewest = new int[all + 1], first = new int[all + 1];
        for (int set = 1; set <= all; set++) {
            int low = set & -set, rest = set ^ low;         // the lowest node of the set, and the others
            fewest[set] = n + 1;
            for (int part = rest; ; part = (part - 1) & rest) {
                int group = part | low;                     // a possible color group of the lowest node
                if (free[group] && fewest[set ^ group] + 1 < fewest[set]) {
                    fewest[set] = fewest[set ^ group] + 1;
                    first[set] = group;
                }
                if (part == 0) break;
            }
        }

        int[] color = new int[n];
        int k = 0;
        for (int set = all; set != 0; set ^= first[set]) {
            k++;
            for (int v = 0; v < n; v++) if ((first[set] >> v & 1) == 1) color[v] = k;
        }
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int c : color) out.append(c).append(' ');
        System.out.println(out);
    }

    /** free[set]: there is no edge inside the set. */
    static boolean[] freeSets(int[] near) {
        boolean[] free = new boolean[1 << near.length];
        free[0] = true;
        for (int set = 1; set < free.length; set++) {
            int v = Integer.numberOfTrailingZeros(set);
            int rest = set & (set - 1);                     // the set without v
            free[set] = free[rest] && (near[v] & rest) == 0;
        }
        return free;
    }
}
```

#### Time complexity

**O(3^n)**. For each set, the inner loop visits all subsets of the set without its lowest node. Count the pairs: each node is outside the set, in the set but not in the group, or in the group. That gives 3^n pairs. Fixing the lowest node in the group halves this: (3^n − 1)/2 = 21,523,360 passes for n = 16. This number is the same for every graph.

Each pass is a few array accesses. By the rough rule of 10^8 simple steps per second, that's about a quarter of a second.

#### Space complexity

**O(2^n)**: two `int` arrays and one `boolean` array with 65,536 entries. That is less than 1 MB.

### Alternative: Count covers with plus and minus signs

#### What I say out loud

> "If n were 20, 3^n would be too slow. There is a method with 2^n steps per test. It only answers 'are k colors enough?'. It counts lists of k groups that together contain all nodes, with a formula of plus and minus signs. To get the coloring, I add edges as long as k colors stay enough."

#### Intuition

Let `inside[S]` be the number of groups without inner edges that use only nodes of S, with the empty group. Then `inside[S]^k` is the number of lists of k such groups. These lists may leave out some nodes. I want only the lists that cover all nodes. The formula is

```text
covers(k)  =  sum over all sets S of  sign(S) * inside[S]^k

sign(S) = +1 if an even number of nodes is missing in S, -1 if odd
```

This is called **inclusion–exclusion**. Why does it work? Take one list, and let U be the nodes that it covers. The list is counted in every S that contains U. If U is everything, that's one time, with a plus. If some node is missing in U, the sets S come in pairs, one with this node and one without it, with opposite signs. They cancel.

If some list covers all nodes, k colors are enough: a node in several groups takes one of their colors.

**From yes/no to a coloring:** try to add each missing edge. If k colors are still enough, keep the edge. At the end, no more edge can be added. Then two nodes without an edge must have the same color in each valid coloring. If they could differ, the edge between them would have been possible.

#### Algorithm

1. Compute `inside[S]` for all S with the lowest node v: the groups without v, plus the groups with v. The second number is `inside` of the rest without the neighbours of v.
2. Compute the sum above modulo a prime number P. If it isn't 0, k colors are enough. Find the smallest such k.
3. For each pair without an edge: add the edge, test again, and remove it if the test says no.
4. Give the same color to nodes without an edge between them.

#### Why it is correct

The count is a whole number, and it is above 0 exactly if k colors are enough. One gap remains: the program computes it modulo P. If the true count is above 0 but a multiple of P, the program answers "no" wrongly. I have no proof that this never happens with one prime. The count is at most (2^16)^16 = 2^256. So nine different primes above 2^29 would close the gap: a number above 0 that they all divide would be larger than 2^256.

In the tests for this page, one prime gave the right number each time, among them all graphs with up to 5 nodes.

#### Dry run

Example 2. The values of `inside`, with the sets written as in Approach 3:

| Set | {} | {1} | {2} | {1,2} | {3} | {1,3} | {2,3} | {1,2,3} |
|---|---|---|---|---|---|---|---|---|
| `inside` | 1 | 2 | 2 | 3 | 2 | 3 | 3 | 4 |
| the same with node 4 | 2 | 4 | 4 | 6 | 3 | 5 | 5 | 7 |

| Test | Count | Decision |
|---|---|---|
| k = 1 | 0 | not enough |
| k = 2 | 0 | not enough |
| k = 3 | 18 | enough, so the answer is 3 |
| add the edge 1-4 | 6 | still enough: keep it |
| add the edge 2-4 | 0 | not enough: remove it, so 2 and 4 get the same color |

The output is 3 and `1 2 3 2`. That's another best coloring than before.

#### Java code

```java title="Alternative: count covers with plus and minus signs"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] near = new int[n];                            // near[v]: bit u is set if u and v are connected
        for (int i = 0; i < m; i++) {
            in.nextToken();
            int a = (int) in.nval - 1;
            in.nextToken();
            int b = (int) in.nval - 1;
            near[a] |= 1 << b;
            near[b] |= 1 << a;
        }
        int k = 1;
        while (!enough(near, k)) k++;
        for (int v = 0; v < n; v++) {
            for (int u = 0; u < v; u++) {
                if ((near[v] >> u & 1) == 1) continue;
                near[v] |= 1 << u;                          // try to add the edge u-v
                near[u] |= 1 << v;
                if (!enough(near, k)) {
                    near[v] ^= 1 << u;                      // no: u and v need the same color
                    near[u] ^= 1 << v;
                }
            }
        }
        int[] color = new int[n];
        int used = 0;
        for (int v = 0; v < n; v++) {
            for (int u = 0; u < v; u++) if ((near[v] >> u & 1) == 0) color[v] = color[u];
            if (color[v] == 0) color[v] = ++used;
        }
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int c : color) out.append(c).append(' ');
        System.out.println(out);
    }

    /** Can k groups without inner edges cover all nodes? Counts the lists of k groups that do, modulo P. */
    static boolean enough(int[] near, int k) {
        int n = near.length;
        int[] inside = new int[1 << n];                     // how many groups without inner edges fit into the set
        inside[0] = 1;                                      // the empty group
        long count = 0;
        for (int set = 0; set < 1 << n; set++) {
            if (set > 0) {
                int v = Integer.numberOfTrailingZeros(set), rest = set & (set - 1);
                inside[set] = inside[rest] + inside[rest & ~near[v]];       // without v, with v
            }
            long lists = power(inside[set], k);
            count += (n - Integer.bitCount(set)) % 2 == 0 ? lists : P - lists;
        }
        return count % P != 0;
    }

    static long power(long base, int exponent) {
        long result = 1;
        for (; exponent > 0; exponent >>= 1) {
            if ((exponent & 1) == 1) result = result * base % P;
            base = base * base % P;
        }
        return result;
    }
}
```

#### Time complexity

**O(n² · 2^n · log n)**. One test goes through 2^n sets and computes one power for each, with O(log k) multiplications. There are at most n tests for k and n(n − 1)/2 tests for edges. For n = 16 that's at most 136 tests with 65,536 sets, about 9 million powers. For n = 20, it would be 210 tests with a million sets, about 2.2 · 10^8 powers, while Approach 3 would need 1.7 · 10^9 passes.

#### Space complexity

**O(2^n)** for `inside`.

## 5. Comparison table

n = number of nodes, k = the smallest number of colors. No approach uses random choices.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All colorings | exponential | O(n² · k^(n+1)) | O(n) |
| 2. Node by node with undo | far below the worst case on the graphs I tried | exponential, at most all splits into groups for each k | O(n) |
| 3. Best answer per set | (3^n − 1)/2 passes, always | O(3^n) | O(2^n) |
| Alternative: count covers | O(n² · 2^n · log n) | O(n² · 2^n · log n) | O(2^n) |

The graph itself needs one `int` per node and is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All colorings | Very easy to check | Too slow for 4 colors and 16 nodes | To test other programs on tiny graphs |
| 2. Node by node with undo | Little memory, often very fast, also for larger sparse graphs | No useful guarantee | In practice, or as a first complete answer |
| 3. Best answer per set | Fixed number of steps, short code, gives the coloring | 3^n: hard limit near n = 18 | The answer in an interview for n ≤ 16 |
| Alternative: count covers | Only 2^n per test | Needs a formula that is hard to find alone, and care with the prime | If n is about 20 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The limit n ≤ 16 fits 3^n exactly, and the running time doesn't depend on the graph.

**Mention Approach 2 first.** It's the natural first complete solution. Say openly that it would probably pass, but that you can't give a bound. Then an interviewer sees that you know the difference between "fast in my tests" and "guaranteed".

**Is it optimal?** No. The alternative needs about 2^n steps per test, and that is better for larger n. For n = 16, the difference doesn't matter. Nobody knows a polynomial method, since the problem is NP-hard.

**When another one is better in practice:** real programs for this problem, for example for assigning registers in a compiler, work with hundreds of nodes. They use greedy with a good order, or a search like Approach 2 with better cuts, and often accept a few colors too many.

**Where to stop:** after Approach 3 with the reconstruction. Name inclusion–exclusion in one sentence if you're asked for more.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the neighbours of each node as bits in one `int`. So 'does this node have a neighbour in this set' is one AND."

> "First the table of sets without inner edges. Each set uses the result of the set without its lowest node."

> "Now the main loop. The sets go up in numbers, so every smaller set is finished. I fix the lowest node of the set in the group. The loop goes over the subsets of the others."

> "This loop must also handle the empty subset. So I check for 0 at the end of the body, not in the loop condition."

> "I remember the best group per set. At the end, I start with all nodes and take off one group after the other."

### Testing out loud

**A normal case, Example 1, the square:** the set {1, 3} is free, so its value is 1, and the same holds for {2, 4}. For all nodes, the group {1, 3} leaves {2, 4}: 1 + 1 = 2. It prints 2 and `1 2 1 2`. Correct.

**One node:** the only set has the group {1}. It prints 1 and `1`. Correct.

**No edges, n = 5:** the first subset is already the full set, and it is free. It prints 1 and `1 1 1 1 1`. Correct.

**All edges, n = 4:** only single nodes are free. It prints 4 and `1 2 3 4`. Correct.

**Several parts, a triangle 1-2-3, an edge 5-6, and the single nodes 4 and 7:** it prints 3 and `1 2 3 1 2 1 1`. The parts share the colors. Correct.

**The graph where greedy fails, with 8 nodes:** it prints 2 and `1 2 1 2 1 2 1 2`. Correct.

**A ring with 5 nodes:** no free group has 3 nodes, so 2 colors can cover only 4 nodes. It prints 3 and `1 2 3 1 2`. Correct.

**n = 16:** the number of passes is always 21,523,360. The tests contain 16 nodes with no edge, with all edges, and with five groups that are completely connected with each other. All are correct.

**Official tests:** Approaches 2 and 3 and the alternative pass all 12 CSES tests stored with this site. Approach 1 passes 9 of them. I stopped it after 6 seconds on the other three, which need 5, 8 and 12 colors. The tests for this page also contain all graphs with up to 5 nodes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Print the coloring, several parts, limit 16 |
| Greedy and its counterexample | 4 min | Eight nodes, 4 colors instead of 2 |
| Search with undo | 6 min | One new color at most, no guarantee |
| The idea of groups | 8 min | Lowest node, subsets, count 3^n |
| Code | 12 min | `free`, main loop, reconstruction |
| Test | 5 min | Both examples, no edges, all edges |
| Challenges and follow-ups | 5 min | Why 3^n, two colors, larger n |
| Reserve | 1 min | |

**Where the time should go:** into the step from "a color per node" to "a group per color". After that, the code follows a known form.

**If you get stuck:**

1. Look at the limit. n ≤ 16 suggests something per set of nodes. Ask what one number per set would be useful.
2. If you forget the loop over subsets, loop over all sets and skip those that aren't subsets. That is 4^n, too slow for 16, but right. Then improve it.
3. If the reconstruction confuses you, compute only the number first. Then add one array that stores the best group.

## 9. Interviewer challenges

### About the running time

#### You have two nested loops over sets. Why isn't that 4^n?

**What they are testing:** whether you can count the pairs of a set and a subset.

**How to reason:** look at one node and ask what can happen to it.

**What I say:** "The inner loop visits only subsets of the current set, not all sets. For each node there are three cases: not in the set, in the set but not in the group, or in the group. Three choices for each of n nodes give 3^n pairs. For 16 nodes, that's 43 million, while 4^n would be 4.3 billion. Since I fix the lowest node, I need only half of the 43 million."

**Nuance:** this needs the step `(part - 1) & rest`, which jumps from one subset to the next. A loop over all numbers with an `if` for "is it a subset?" would do 4^n tests.

#### Your search with undo is fast on all tests. Why do you want the other one?

**What they are testing:** how you argue about a worst case that you don't know.

**How to reason:** separate what is proved from what was observed.

**What I say:** "I tried to build bad graphs with 16 nodes, and the worst one needed 24 million calls. So I expect it to pass. But that's a search for bad cases, not a proof. The table has the same number of steps for each graph, and I can write it down. For a fixed limit of 16, I prefer the guarantee."

**Nuance:** for sparse graphs with 40 nodes, it's the other way round. The table would need 2^40 entries, and the search still has a chance.

### About correctness

#### Why may you fix the lowest node in the group? Don't you lose colorings?

**What they are testing:** whether you see that the order of the colors has no meaning.

**How to reason:** take any coloring and look for the group with the lowest node.

**What I say:** "Each coloring of the set has exactly one group that contains the lowest node. I can always take off this group first. If I allowed every group as the first one, I'd find the same colorings again in another order of the colors."

**Nuance:** without this trick, the program is still right. It then does about 3^n passes instead of half of them.

#### Could you take the largest group without inner edges first?

**What they are testing:** whether you test a greedy idea before you use it.

**How to reason:** the largest group can take nodes from both groups of the best solution.

**What I say:** "No. Take an edge 1-2, where 2 has two more neighbours, 3 and 4, and 1 has two more neighbours, 5 and 6. The largest group is 3, 4, 5, 6. Then 1 and 2 are left and need two more colors. The best answer is 2: the nodes 1, 3, 4 and the nodes 2, 5, 6."

**Nuance:** you may restrict the groups to those that can't be extended by another node of the set, because a larger group never hurts the rest. This gives fewer passes, but you need an extra test for each group.

## 10. Follow-up questions the interviewer might ask

**"Only decide whether two colors are enough."**
Give one node color 1, its neighbours color 2, their neighbours color 1, and so on. If an edge has equal ends, the answer is no. [[cses-building-teams|Building Teams]] does this in O(n + m) time and O(n) space.

**"How many colorings with exactly these k colors are there?"**
Let `ways[c][set]` be the number of ways to color the set with c colors, where each color is used. Add over all free groups of the lowest node, and multiply by c, because the group can have any of the c colors. O(k · 3^n) time, O(k · 2^n) space.

**"The colors have prices: each node with color c costs c."**
Then the order of the groups matters. Use `best[c][set]`: the lowest cost if the set gets the colors from c on. The group of color c may be any free subset, so the lowest node isn't fixed. O(n · 3^n) time, O(n · 2^n) space.

**"n is 20."**
3^20 is 3.5 · 10^9, so half of it is still slow. Use the count with plus and minus signs: O(2^n) per test. Or use the search with undo and hope for a friendly graph.

**"Each node gives a list of allowed colors."**
Then the colors are not interchangeable. Go through the colors one by one, and store which sets can be colored with the first c colors. For each set, try all free subsets whose nodes all allow color c. O(c · 3^n) time, O(2^n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting greedy.** "First free color" uses 4 colors on the graph with 8 nodes from section 3, but 2 are enough (verified).
- **Believing that no triangle means two colors.** A ring of 5 nodes has no triangle and needs 3.
- **Taking the largest free group first.** See the counterexample with 6 nodes above.
- **Calling 3^n too slow without computing it.** 3^16 is 43 million.

### Implementation mistakes

> [!MISTAKE] Leaving out the empty subset
> With `for (part = rest; part > 0; …)`, the lowest node is never alone in its group. A set with one node then gets no group at all, and `first[set]` stays 0. For Example 2, the program never ends, because it takes off an empty group again and again (verified: I stopped it).

- **Storing each edge in one direction only.** The table of free sets asks only the lowest node for its neighbours. For 3 nodes with the edges `2 1` and `3 1`, stored only at the first node, the program prints 1 color (verified). Example 1 is still right by luck.
- **Not taking the color back in the search.** If the line with the undo is missing, the greedy counterexample gives 4 colors instead of 2 (verified). Both examples from section 1 don't show it.
- **Trying every unused color in the search.** The result is right, but the same split is visited many times. For 9 nodes with all edges, the search gave a node a color 125,673 times instead of 45 times.
- **Forgetting that the output starts with color 1.** Array indices start with 0.
- **Reading edges until the input ends, without m.** With m = 0 there is no further line.

## 12. Pattern recognition

**The pattern:** split a small set into groups with a property. Compute the best split for every subset, and always choose the group of the lowest element next.

**Signals in the problem statement:**

- n is at most about 16 to 18. This suggests 2^n or 3^n.
- "As few groups as possible", where each group must satisfy a condition.
- A greedy idea fails on small examples.
- The value of a group depends only on its elements, not on the other groups.

**Related problems in this list:**

- [[cses-elevator-rides|Elevator Rides]]: also splits a small set into as few groups as possible, but there one element per step is enough.
- [[cses-building-teams|Building Teams]]: the case with two colors, which is easy.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: one value for each set of nodes and last node.
- [[cses-grid-coloring-i|Grid Coloring I]]: a coloring where greedy does work, because each square has few neighbours.
- [[cses-school-excursion|School Excursion]]: groups of nodes, combined with sums.

**Takeaway:** a color is a group. If n is tiny, ask for the best answer for every set, and fix the lowest element so that nothing is counted twice.

## 13. 60-second revision card

**Key insight:** a coloring is a split into groups without inner edges. The lowest node of a set is in exactly one group, so try all groups for it.

**Invariant:** when the program works on a set, `fewest` is final for all sets with a smaller number, and that includes all its subsets.

**Complexity:** O(3^n) time, with (3^n − 1)/2 = 21,523,360 passes for n = 16. O(2^n) space.

**Code skeleton:**

```java title="Graph Coloring over all sets of nodes"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt(), all = (1 << n) - 1;
        int[] near = new int[n], fewest = new int[all + 1], first = new int[all + 1];
        for (int i = 0; i < m; i++) {
            int a = in.nextInt() - 1, b = in.nextInt() - 1;
            near[a] |= 1 << b;
            near[b] |= 1 << a;
        }
        boolean[] free = new boolean[all + 1];
        free[0] = true;
        for (int set = 1; set <= all; set++) {
            int v = Integer.numberOfTrailingZeros(set), rest = set & (set - 1);
            free[set] = free[rest] && (near[v] & rest) == 0;
            fewest[set] = n + 1;
            for (int part = rest; ; part = (part - 1) & rest) {
                int group = part | 1 << v;                  // smaller than or equal to set, so free[group] is known
                if (free[group] && fewest[set ^ group] + 1 < fewest[set]) {
                    fewest[set] = fewest[set ^ group] + 1;
                    first[set] = group;
                }
                if (part == 0) break;
            }
        }
        int[] color = new int[n];
        for (int set = all, k = 1; set != 0; set ^= first[set], k++) {
            for (int v = 0; v < n; v++) if ((first[set] >> v & 1) == 1) color[v] = k;
        }
        StringBuilder out = new StringBuilder().append(fewest[all]).append('\n');
        for (int c : color) out.append(c).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- The empty subset must be visited: `low` may be alone.
- Store each edge in both directions.
- Greedy and "largest group first" are wrong.
- Remember the chosen group for the output.

**What to say in one breath:** "Each color is a group of nodes without an inner edge. For every set of nodes, I compute the fewest colors: the lowest node is in some group, I try all valid groups inside the set, and add one to the answer for the rest. The pairs of set and group are 3 to the n, about 43 million for 16 nodes, and fixing the lowest node halves that. I store the best group, so I can print the colors."
