---
problemId: cses-tree-isomorphism-ii
title: Tree Isomorphism II
source: cses
sourceUrl: https://cses.fi/problemset/task/1701
difficulty: hard
patterns: [advanced-graphs, trees, hashing, bfs]
relatedLessons: [a6-diameter, a6-serialization, a6-nary-trees, a6-bfs, a2-hashing, a8-topological-sorting]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get two trees with n nodes each. A tree here is only a set of nodes and edges: connected, without cycles, and **without a root**. Decide whether the two trees have the same shape.

"Same shape" means: you can rename the nodes of the first tree so that you get exactly the edges of the second tree. The formal word is **isomorphic**.

The input contains several tests. Print `YES` or `NO` for each one.

**Example 1** (the CSES example, two tests)

- Test 1: n = 3. First tree: edges `1 2`, `2 3`. Second tree: edges `1 2`, `1 3`.
- Output: `YES`. Both are paths of three nodes. The middle is node 2 in one tree and node 1 in the other.
- Test 2: n = 3. First tree: edges `1 2`, `2 3`. Second tree: edges `1 3`, `3 2`.
- Output: `YES`, for the same reason.

**Example 2** (an extra example, two tests)

- Test 1: n = 7. First tree: `1 2`, `2 3`, `3 4`, `4 5`, `5 6`, `2 7`. Second tree: `1 2`, `2 3`, `3 4`, `4 7`, `1 5`, `1 6`.
- Output: `YES`. Both are a path of six nodes with one more node attached to the second node of the path.
- Test 2: n = 6. First tree: `1 2`, `2 3`, `3 4`, `4 5`, `2 6`. Second tree: `1 2`, `2 3`, `3 4`, `4 5`, `3 6`.
- Output: `NO`. Both are a path of five nodes with one more node. In the first tree it is attached to the second node of the path, in the second tree to the middle.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000 tests, and 2 ≤ n ≤ 10^5 in each.
- The sum of all values of n is at most 10^5.
- Both trees of a test have the same number of nodes. Each is given by n − 1 edges.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. If you know the version of this problem in which node 1 is the root of both trees, use it: you may take a program for that version as given. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the trees of Example 2, test 1, without looking at the labels. Convince yourself that they match.
3. Ask: if I knew one pair of nodes that belong together, what would be left to do?
4. Write a slow version that is correct.
5. Then look for nodes that you can recognise in any drawing of the tree.

> [!HINT] Hint 1: a small nudge
> If somebody told you which node of the second tree belongs to node 1 of the first tree, you could hang both trees from these nodes. The rest would be a problem with fixed roots. How many candidates are there, and which starting node would leave you fewer candidates?

> [!HINT] Hint 2: the kind of tool you need
> Choose a node that is special because of the shape alone, not because of its label. Renaming must not move it. Think of the middle of the tree: the nodes whose largest distance to any other node is as small as possible. There are only one or two of them.

> [!HINT] Hint 3: almost the whole plan
> Find the middle by taking away all leaves at once, again and again, until one or two nodes are left. Hang the first tree from one of its middle nodes. Hang the second tree from each of its middle nodes. Give every rooted shape a number: the sorted list of the children's numbers, looked up in a hash map that both trees share. If one of the roots of the second tree gets the same number as the root of the first, print `YES`.

**Check yourself before revealing the walkthrough**

- [ ] My program says `YES` for both tests of Example 1
- [ ] It says `YES` for Example 2, test 1, also when the two trees change places
- [ ] It works for n = 2
- [ ] I can explain why the starting nodes I chose must belong together
- [ ] It handles a path of 100,000 nodes in time and without a stack overflow

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two trees, same number of nodes, and no root this time. I may rename the nodes. The question is whether the edges can be made equal. Is that right?

**Interviewer:** Yes. One renaming for the whole tree, of course.

**Me:** So in the first example test, a path with the middle node 2 and a path with the middle node 1 are the same. With node 1 as a fixed root they'd be different.

**Interviewer:** Exactly. That's the difference to the rooted version.

**Me:** May I use the rooted version as a building block? I know how to compare two trees whose roots are fixed.

**Interviewer:** Yes, but I'd like you to explain it. And tell me what's new here.

**Me:** What's new is that I don't know where to start. In the rooted version, root goes to root, and everything else follows from the top down. Here I first need one pair of nodes that belong together. Let me draw the first pair of Example 2.

```text
first tree                        second tree

1                                 5
 \                                 \
  2 - 3 - 4 - 5 - 6                 1 - 2 - 3 - 4 - 7
 /                                 /
7                                 6

  2 goes to 1,  3 goes to 2,  4 goes to 3,  5 goes to 4,  6 goes to 7
  1 and 7 go to 5 and 6, in any order
```

**Me:** In this drawing it's easy to see: `YES`. I started with node 2, because it's the only node with three neighbours. In the second tree, that's node 1.

**Interviewer:** Would that work in general, starting with a node of a rare degree?

**Me:** Not always. In a long path, almost all nodes have degree 2. In other trees, thousands of nodes may have degree 3. I need something that singles out one node, or at most a few, in every tree. I'll start with the slow way, which tries all of them.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n up to 10^5 | Trying all n starting nodes, each with a full comparison, is about 10^10 steps. Too slow. |
| Sum of all n ≤ 10^5 | About n log n steps for one large tree is the budget for the whole input. |
| t up to 1000 | The work per test must depend on its own n only. |
| No limit on the shape | A path has 100,000 nodes in a row. Recursion could overflow the stack. |
| Both trees have n nodes | No need to compare the sizes. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No node is special | Label 1 means nothing. I may choose the roots myself, but I must choose them by shape. |
| One renaming for all edges | Local agreement is not enough. The whole structure must fit. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Edges can be given in either direction | They have no direction in the statement, so I store both. |
| The rooted comparison should be exact | I use numbers from a dictionary instead of random hashes, so there is no chance of a wrong `YES`. |

### Edge cases I will keep in mind

- n = 2: one edge. Both nodes are leaves and both are the middle. Always `YES`.
- A path with an even number of nodes, such as `1 2`, `2 3`, `3 4` against `3 1`, `1 4`, `4 2`: two middle nodes that are alike.
- Two middle nodes that are not alike: Example 2, test 1.
- Two stars with different middle labels: `YES`.
- A star against a path, n = 4: one middle node against two. `NO`.
- The same degrees, but a different shape: Example 2, test 2.

## 4. Think out loud: from first idea to best solution

> "The definition says: rename the nodes so that the edges agree. The first version tries renamings. Then I use the rooted problem: fix node 1 of the first tree as the root and try every node of the second tree as its partner. That is n comparisons. To need fewer, I look for a root that the shape itself determines. That's the centre, and a tree has at most two."

### Approach 1: Try every way to rename the nodes (only for tiny trees)

#### What I say out loud

> "I give the nodes 1, 2, 3 and so on a partner in the second tree, one after the other. For each new pair, I check the edges to all nodes that already have a partner. If they don't agree, I try the next partner. If I run out of partners, I go back one step."

#### Intuition

A renaming is a list: which node of the second tree does each node of the first tree get? There are n! such lists. But most of them fail early. When node 2 gets a partner, the edge between 1 and 2 can be checked at once. This is **backtracking** with an early test.

Here is the start of the search for Example 2, test 1. In the first tree, 1–2 is an edge, so the partner of 2 must be a neighbour of the partner of 1.

```mermaid title="The first branches of the search: node 1 gets the partner 1"
flowchart TD
    R["start"] --> A["1 gets 1"]
    A --> B["2 gets 2"]
    A --> F["2 gets 5"]
    A --> G["2 gets 6"]
    B --> C["3 gets 3"]
    C --> D["4 gets 4"]
    D --> E["5 gets 7"]
    E --> X["X: nobody is left for 6"]
    F --> Y["X: 5 has no other neighbour for 3"]
    G --> Z["X: 6 has no other neighbour for 3"]
```

Notice the long branch. It goes wrong at the first step already, because node 1 is a leaf in the first tree and has three neighbours in the second. The program only finds out at node 6.

#### Algorithm

1. Store both trees as tables: `joined[a][b]` says whether a and b are neighbours.
2. `rename(v, …)`: if all nodes have a partner, return true.
3. Otherwise try each unused node w as the partner of v. It fits if, for each earlier node u, "u and v are neighbours" agrees with "the partner of u and w are neighbours".
4. If it fits, go on with v + 1. If that fails, undo the choice.

#### Why it is correct

It tries all renamings, except those with a wrong pair at the beginning, which cannot be completed. When every node has a partner, all pairs of nodes have been compared, so the edges agree completely.

#### Dry run

Example 2, test 1. The full run makes 35 placements. These are the main stations:

| Partner of node 1 | How far the search gets | Why it ends |
|---|---|---|
| 1 | 1→1, 2→2, 3→3, 4→4, 5→7 | 7 has no other neighbour for node 6: undo everything |
| 2 | 1→2, 2→3, 3→4, 4→7 | 7 has no other neighbour for node 5: undo |
| 3 | 1→3, 2→2, 3→1, 4→5, then 4→6 | 5 and 6 have no other neighbour: undo |
| 4 | 1→4, 2→3, 3→2, 4→1, 5→5, then 5→6 | the same: undo |
| 5 | 1→5, 2→1, 3→2, 4→3, 5→4, 6→7, 7→6 | all seven nodes have a partner: `YES` |

(Within each row, shorter side branches are left out.)

#### Java code

```java title="Approach 1: try every renaming (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            boolean[][] first = readTree(in, n);
            boolean[][] second = readTree(in, n);
            boolean same = rename(1, new int[n + 1], new boolean[n + 1], first, second);
            out.append(same ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Nodes 1, …, v - 1 of the first tree have partners in the second. Can the rest get some too? */
    static boolean rename(int v, int[] partner, boolean[] used, boolean[][] first, boolean[][] second) {
        if (v == partner.length) {
            return true;
        }
        for (int w = 1; w < partner.length; w++) {
            if (!used[w] && fits(v, w, partner, first, second)) {
                used[w] = true;                  // choose w as the partner of v
                partner[v] = w;
                if (rename(v + 1, partner, used, first, second)) {
                    return true;
                }
                used[w] = false;                 // undo, try another partner
            }
        }
        return false;
    }

    /** Is v joined to exactly those earlier nodes whose partners are joined to w? */
    static boolean fits(int v, int w, int[] partner, boolean[][] first, boolean[][] second) {
        for (int u = 1; u < v; u++) {
            if (first[u][v] != second[partner[u]][w]) {
                return false;
            }
        }
        return true;
    }

    /** joined[a][b] says whether there is an edge between a and b. */
    static boolean[][] readTree(StreamTokenizer in, int n) throws IOException {
        boolean[][] joined = new boolean[n + 1][n + 1];
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            joined[a][b] = true;
            joined[b][a] = true;
        }
        return joined;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Factorial in the worst case.** A node with many leaves around it gives very many equal choices. I took one node with n − 2 neighbours and hung the last node behind one of them. I compared it with a similar tree: n − 3 neighbours, and two nodes behind one of them. I counted the calls of `rename`: 13,733 for n = 10, 109,636 for n = 11, 986,447 for n = 12. Each further node multiplies the work by 8 or 9 here, and the factor grows with n.

#### Space complexity

**O(n²) auxiliary space** for the two tables, plus a recursion of depth n. The tables alone rule it out for large n: 10^5 · 10^5 entries.

#### The bridge to the next approach

> "Look at what happens after the first pair. Once node 1 has a partner, its neighbours must go to the neighbours of this partner, their neighbours to the next ones, and so on. So the first pair fixes the two roots. What remains is the comparison of two rooted trees, and that is fast. So I only need to guess the first pair, and there are n candidates."

### Approach 2: Try every root of the second tree (too slow for large trees)

#### What I say out loud

> "I hang the first tree from node 1. If a renaming exists, node 1 goes to some node r of the second tree. Then the second tree, hung from r, has the same rooted shape. So I try every r. To compare rooted shapes, I give each shape a number: the sorted list of the children's numbers is the key in a map."

#### Intuition

**Comparing rooted trees.** This is the method of [[cses-tree-isomorphism-i|Tree Isomorphism I]], in short:

- Go from the leaves to the root.
- For each node, collect the numbers of its children and sort them, because their order does not matter.
- Look this list up in a map. A known list gives the known number, a new list gets the next free number.

Two nodes get the same number exactly when the trees below them have the same shape. This holds across different trees too, as long as they all use the same map.

**Trying the roots.** The same tree looks different from different nodes:

```text
Second tree of Example 2, test 1, hung from different nodes:

from 5            from 1                from 3

5                 1                     3
|                 +- 5                  +- 2
1                 +- 6                  |  +- 1
+- 6              +- 2                  |     +- 5
+- 2                 +- 3               |     +- 6
   +- 3                 +- 4            +- 4
      +- 4                 +- 7            +- 7
         +- 7
```

Notice that the first picture is what you get when you hang the first tree from node 1: one child, below it a leaf and a chain of four nodes.

#### Algorithm

1. Create one map. Compute the number of the first tree with root 1: `wanted`.
2. For each node r of the second tree, compute the number of the tree with root r. If it is `wanted`, answer `YES`.
3. If no r fits, answer `NO`.

#### Why it is correct

- **A `YES` is right:** equal rooted shapes give a renaming of all nodes that keeps the edges.
- **No `YES` is missed:** if a renaming exists, it sends node 1 to some node r. It keeps neighbours, so it also sends the children of 1 to the neighbours of r, and so on downwards. So the second tree with root r has the same rooted shape. The loop tries this r.

#### Dry run

Example 2, test 1. The map is shared by all runs.

| Tree | Root | Number of the root | Result |
|---|---|---|---|
| first | 1 | 5 | `wanted` = 5 |
| second | 1 | 6 | different |
| second | 2 | 8 | different |
| second | 3 | 10 | different |
| second | 4 | 12 | different |
| second | 5 | 5 | equal: `YES` |

For test 2 of the example, `wanted` is 4. The six roots of the second tree give 7, 8, 9, 8, 7, 11. None is 4, so the answer is `NO` after all six runs.

#### Java code

```java title="Approach 2: every root of the second tree (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            List<List<Integer>> first = readTree(in, n), second = readTree(in, n);
            out.append(sameFromSomeRoot(first, second) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Hangs the first tree from node 1 and the second tree from every node in turn. */
    static boolean sameFromSomeRoot(List<List<Integer>> first, List<List<Integer>> second) {
        Map<List<Integer>, Integer> ids = new HashMap<>();   // one map for all of them
        int wanted = rootId(first, 1, ids);
        for (int root = 1; root < second.size(); root++) {
            if (rootId(second, root, ids) == wanted) {
                return true;
            }
        }
        return false;
    }

    /** The number of the tree's shape when it hangs from root. Equal shapes get equal numbers. */
    static int rootId(List<List<Integer>> neighbours, int root, Map<List<Integer>, Integer> ids) {
        int n = neighbours.size() - 1;
        int[] order = new int[n];                // parents before their children
        int[] parent = new int[n + 1];           // 0 for the root
        order[0] = root;
        int filled = 1;
        for (int i = 0; i < n; i++) {
            for (int w : neighbours.get(order[i])) {
                if (w != parent[order[i]]) {
                    parent[w] = order[i];
                    order[filled++] = w;
                }
            }
        }
        int[] id = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {       // children before their parents
            int v = order[i];
            List<Integer> key = new ArrayList<>();
            for (int w : neighbours.get(v)) {
                if (w != parent[v]) {
                    key.add(id[w]);
                }
            }
            Collections.sort(key);               // the order of the children must not matter
            Integer known = ids.get(key);
            if (known == null) {
                known = ids.size();              // a new shape gets the next free number
                ids.put(key, known);
            }
            id[v] = known;
        }
        return id[root];
    }

    /** Reads n - 1 edges and returns the list of neighbours of every node. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            neighbours.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            neighbours.get(a).add(b);
            neighbours.get(b).add(a);
        }
        return neighbours;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² log n) expected in the worst case**, assuming hash codes spread well. One root costs O(n log n) at most: all lists of children together have n − 1 entries, and sorting them costs at most n log n. For a `NO`, all n roots are tried. For two such trees with n = 1000, I counted 1,001,000 handled nodes, which is n · (n + 1). For n = 10^5 that would be 10^10 nodes, far over the limit.

#### Space complexity

**O(n) auxiliary space.** The map stays small, although there are n roots. A subtree is fixed by an edge and the side it hangs on, so there are at most 2(n − 1) different ones per tree, plus the n whole trees. For n = 1000, I counted 2998 entries.

#### The bridge to the next approach

> "Node 1 was an arbitrary choice, and that's why every node of the second tree is a candidate. I should choose the root of the first tree so that only a few nodes can be its partner. A renaming doesn't change distances. So a node that is special because of its distances must go to a node that is special in the same way. The middle of the tree is such a node: its farthest node is as near as possible. How many nodes can be in the middle?"

### Approach 3: Hang both trees from their centres (recommended)

#### What I say out loud

> "A tree has one or two centres. I find them by taking away all leaves, round by round, until one or two nodes are left. A renaming must map centres to centres. So I hang the first tree from one centre, and the second tree from each of its centres, at most two. I compare the numbers of the rooted shapes. That's at most three runs instead of n + 1."

#### Intuition

The **eccentricity** of a node is its distance to the farthest other node. The **centres** are the nodes with the smallest eccentricity. In a path they are in the middle: one node if the number of nodes is odd, two if it is even.

**How do I find them?** Take away all leaves at once. What happens to the eccentricities? The farthest node from any node is always a leaf: from any other node you could go one step further. So if all leaves disappear, every remaining node loses exactly 1 from its eccentricity. All of them lose the same amount, so the smallest stays the smallest. The centres do not change. Repeat until one or two nodes are left.

```text
start: 7 nodes left              leaves: 1, 6, 7

1
 \
  2 - 3 - 4 - 5 - 6
 /
7

after round 1: 4 nodes left      leaves: 5, 2

  2 - 3 - 4 - 5

after round 2: 2 nodes left      centres: 4, 3

      3 - 4
```

This is called **peeling**. It works like Kahn's algorithm for a [[a8-topological-sorting|topological order]]: remove what is free, lower the counters of the neighbours, and see what becomes free.

**Why two centres need care.** In this tree the centres 3 and 4 are not alike. A fork hangs behind 3, a single node behind 4. So the tree looks different from 3 and from 4:

```text
hung from 3                  hung from 4

3                            4
+- 2                         +- 3
|  +- 1                      |  +- 2
|  +- 7                      |     +- 1
+- 4                         |     +- 7
   +- 5                      +- 5
      +- 6                      +- 6
```

If I hang the first tree from 4, I must also try both centres of the second tree. Only one of them fits.

#### Algorithm

1. Find the centres of a tree:
   - Compute the degrees. All nodes with degree 1 form the first round.
   - While more than two nodes are left: subtract the number of leaves. Lower the degree of each neighbour of each leaf. A neighbour that now has degree 1 belongs to the next round.
   - The last round contains the centres.
2. For each test, create one map. Hang the first tree from its first centre and compute its number: `wanted`.
3. Hang the second tree from each of its centres and compute the number. If one of them is `wanted`, print `YES`, otherwise `NO`.

#### Why it is correct

- **Peeling finds the centres.** With at least three nodes, each leaf has a neighbour that is not a leaf. The neighbour is one step closer than the leaf to every other node, so a leaf is never a centre. All other nodes lose 1 from their eccentricity, as shown above. So the smaller tree has the same centres. At the end, with one or two nodes, all of them are centres. This also proves that there are one or two.
- **A renaming maps centres to centres.** It keeps neighbours, so it keeps paths and their lengths. So it keeps all distances, and with them each node's eccentricity. A node with the smallest one goes to a node with the smallest one.
- **No `YES` is missed.** If a renaming exists, it sends the chosen centre of the first tree to some centre of the second. I try all of them. For the right one, the rooted shapes agree, as in Approach 2.
- **A `YES` is right:** equal rooted shapes are a renaming.

One centre of the first tree is enough. If a renaming exists, it has to send this centre somewhere. There is no need to compare all four combinations.

**The 25-second version to say to the interviewer:**

> "A renaming keeps all distances, so the centre of one tree goes to a centre of the other. There are only one or two centres, and I find them by peeling off leaves. I hang the first tree from one centre and the second from each of its centres. Then I compare rooted shapes: each node gets a number from the sorted numbers of its children, with one map for both trees. At most three passes, so O(n log n)."

#### Dry run

Example 2, test 1. First the peeling:

| Tree | Nodes left | Leaves of this round | Which neighbours become leaves |
|---|---|---|---|
| first | 7 | 1, 6, 7 | 5 (after 6), 2 (after 1 and 7) |
| first | 4 | 5, 2 | 4, 3 |
| first | 2 | 4, 3 | stop: centres 4 and 3 |
| second | 7 | 5, 6, 7 | 1 (after 5 and 6), 4 (after 7) |
| second | 4 | 1, 4 | 2, 3 |
| second | 2 | 2, 3 | stop: centres 2 and 3 |

Then the numbers. The first tree hangs from 4.

| Tree, root | Node | Sorted key | Number |
|---|---|---|---|
| first, 4 | 7, 1, 6 | [] | 0 (new) |
| first, 4 | 2 | [0, 0] | 1 (new) |
| first, 4 | 5 | [0] | 2 (new) |
| first, 4 | 3 | [1] | 3 (new) |
| first, 4 | 4 | [2, 3] | 4 (new): `wanted` |
| second, 2 | 7, 6, 5 | [] | 0 |
| second, 2 | 4 | [0] | 2 |
| second, 2 | 3 | [2] | 5 (new) |
| second, 2 | 1 | [0, 0] | 1 |
| second, 2 | 2 | [1, 5] | 6 (new): not `wanted` |
| second, 3 | 6, 5, 7 | [] | 0 |
| second, 3 | 1 | [0, 0] | 1 |
| second, 3 | 4 | [0] | 2 |
| second, 3 | 2 | [1] | 3 |
| second, 3 | 3 | [2, 3] | 4: equal to `wanted` |

The answer is `YES`. The first centre of the second tree fails and the second one fits. So trying only one of them would give a wrong `NO`.

#### Java code

```java title="Approach 3: hang both trees from their centres (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            List<List<Integer>> first = readTree(in, n), second = readTree(in, n);
            Map<List<Integer>, Integer> ids = new HashMap<>();   // one map for both trees
            int wanted = rootId(first, centres(first).get(0), ids);
            boolean same = false;
            for (int centre : centres(second)) { // one or two
                same |= rootId(second, centre, ids) == wanted;
            }
            out.append(same ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Takes all leaves away, round after round, until one or two nodes are left. */
    static List<Integer> centres(List<List<Integer>> neighbours) {
        int n = neighbours.size() - 1;
        int[] degree = new int[n + 1];
        List<Integer> leaves = new ArrayList<>();
        for (int v = 1; v <= n; v++) {
            degree[v] = neighbours.get(v).size();
            if (degree[v] == 1) {
                leaves.add(v);
            }
        }
        int left = n;
        while (left > 2) {
            left -= leaves.size();
            List<Integer> next = new ArrayList<>();
            for (int leaf : leaves) {
                for (int w : neighbours.get(leaf)) {
                    degree[w]--;                 // w loses this leaf
                    if (degree[w] == 1) {
                        next.add(w);             // and is a leaf of the smaller tree
                    }
                }
            }
            leaves = next;
        }
        return leaves;
    }

    /** The number of the tree's shape when it hangs from root. Equal shapes get equal numbers. */
    static int rootId(List<List<Integer>> neighbours, int root, Map<List<Integer>, Integer> ids) {
        int n = neighbours.size() - 1;
        int[] order = new int[n];                // parents before their children
        int[] parent = new int[n + 1];           // 0 for the root
        order[0] = root;
        int filled = 1;
        for (int i = 0; i < n; i++) {
            for (int w : neighbours.get(order[i])) {
                if (w != parent[order[i]]) {
                    parent[w] = order[i];
                    order[filled++] = w;
                }
            }
        }
        int[] id = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {       // children before their parents
            int v = order[i];
            List<Integer> key = new ArrayList<>();
            for (int w : neighbours.get(v)) {
                if (w != parent[v]) {
                    key.add(id[w]);
                }
            }
            Collections.sort(key);               // the order of the children must not matter
            Integer known = ids.get(key);
            if (known == null) {
                known = ids.size();              // a new shape gets the next free number
                ids.put(key, known);
            }
            id[v] = known;
        }
        return id[root];
    }

    /** Reads n - 1 edges and returns the list of neighbours of every node. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> neighbours = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            neighbours.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            neighbours.get(a).add(b);
            neighbours.get(b).add(a);
        }
        return neighbours;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n) expected per test, assuming hash codes spread well.**

- Peeling is O(n). Each node is in at most one round, and its neighbours are read once. All neighbour lists together have 2(n − 1) entries. The number of rounds can be n / 2 for a path, but an empty round never happens, and the work is counted per node, not per round.
- One rooted pass is O(n log n) at most: the lists of children have n − 1 entries in total, and a list with d entries costs d log d to sort.
- There are two or three passes.

For n = 10^5 that is about 3 · 1.7 · 10^6 steps in the sorting part, far below 10^8.

**Worst case:** if all keys in the map had the same hash code, each lookup could compare its list with many others. This gives a bound of O(n²). The result would still be correct, because the map compares the lists themselves.

#### Space complexity

**O(n) auxiliary space**: the neighbour lists, a few arrays, and the map with O(n) short lists. No recursion.

## 5. Comparison table

n is the number of nodes of one tree. "Expected" refers to the hash map.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every renaming | factorial for bad shapes | factorial; 986,447 calls at n = 12 | O(n²), recursion O(n) |
| 2. Every root of the second tree | O(n² log n) for a `NO` | O(n³) if all hash codes collide | O(n) |
| 3. Centres as roots | O(n log n) | O(n²) if all hash codes collide | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every renaming | The definition as code; works for any small graph, not only for trees | Unusable from about 15 nodes on | To check other programs |
| 2. Every root of the second tree | Needs no theory about centres | n passes for each `NO` | Up to a few thousand nodes; as a step in the explanation |
| 3. Centres as roots | At most three passes; exact | Needs the centre argument, and care with two centres | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It reduces the new problem to the rooted one with a short, provable argument.

**Is it optimal?** Up to the log factor of the sort. In the worst case, a correct program must read essentially all edges, so Ω(n) is a lower bound. With a counting sort level by level instead of the map, O(n) is possible. For n = 10^5 this makes no difference that matters.

**When another one is better in practice:** if somebody gives you the trees with a natural root, such as a company with its boss, do not throw the root away. Then one rooted pass is enough. For tiny graphs that are not trees, Approach 1 still works and the others do not.

**Where to stop:** when the centre version is written and traced for a tree with two different centres. Quick checks, such as comparing the sorted degrees first, are optional. They speed up some `NO` answers and prove nothing about `YES`.

## 7. Interview script: code it and test it

### What I say while coding

> "I store neighbours in both directions. The trees have no root, so the lists stay as they are, and the root is a parameter."

> "`centres`: the list `leaves` is the current round. `left` counts the remaining nodes. I subtract the round first, then I lower the degrees of its neighbours. A neighbour with degree exactly 1 goes into the next round."

> "A leaf's list also contains neighbours that were removed before. Their degree goes from 1 to 0 or lower, never to 1 again. So the test for exactly 1 is safe."

> "The loop condition is `left > 2`. With two nodes left, both are leaves of each other. One more round would remove both."

> "`rootId` gets the root. It skips the parent when it walks down and also when it builds the key."

> "In `main`, one map per test. The first tree gets one root, the second one or two. I collect the result with `|=`, so a match with the first centre isn't overwritten by the second."

### Testing out loud

**Example 2, test 1 (normal case):** traced in section 4: `YES`, found with the second centre.

**Example 2, test 2, same degrees:** both trees have the degrees 3, 2, 2, 1, 1, 1. The leaves of the first tree are 1, 5, 6. Then 4 and 2 become leaves, and 3 is left. For the second tree, 3 is left too.

| Tree | Node | Sorted key | Number |
|---|---|---|---|
| first | 5, 6, 1 | [] | 0 |
| first | 4 | [0] | 1 |
| first | 2 | [0, 0] | 2 |
| first | 3 | [1, 2] | 3 |
| second | 5, 1, 6 | [] | 0 |
| second | 4, 2 | [0] | 1 |
| second | 3 | [0, 1, 1] | 4 (new) |

3 against 4: `NO`.

**Example 1:** the centres are 2 and 1 in test 1, and 2 and 3 in test 2. Each centre has two leaves, so the key is [0, 0] every time: `YES`, `YES`.

**n = 2:** both nodes have degree 1, and `left` is 2, so the loop does not run. Both nodes are centres. The root's key is [0] in each case: `YES`.

**A path with 4 nodes:** `1 2`, `2 3`, `3 4` against `3 1`, `1 4`, `4 2`. After one round, the centres are 2 and 3 in the first tree and 4 and 1 in the second. The key of each centre is [0, 1], so all have the number 2: `YES`.

**Two stars:** `1 2`, `1 3`, `1 4` against `4 1`, `4 2`, `4 3`. The centres are 1 and 4. Both keys are [0, 0, 0]: `YES`.

**A star against a path, n = 4:** the star has the centre 1 with the key [0, 0, 0] and the number 1. The path has the centres 2 and 3. Both get the key [0, 2] and the number 3. `NO`. I did not have to compare the numbers of centres: the shapes differ anyway.

**Large inputs:** my tests run Approach 3 with n = 100,000 for a path, a star, a broom (a path with a star at its end), a complete binary tree, a path with a leaf at each node, and random trees. One input has 1000 tests with n = 100. The path of 100,000 nodes needs almost 50,000 rounds of peeling, and that is no problem, since each round removes only two nodes.

**Official tests:** all three approaches print the expected answers on the 3 official CSES tests stored with this site. Those trees are small (n ≤ 15).

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | No root, one renaming, several tests |
| Example by hand | 3 min | A tree with two middle nodes that are not alike |
| Every root | 5 min | Reduce to the rooted problem, O(n) candidates |
| Rooted comparison | 6 min | Sorted lists of numbers, one shared map |
| Centres | 8 min | Distances stay the same, peeling, one or two centres |
| Code | 10 min | Reading, peeling, rooted pass, main |
| Test | 5 min | Two centres, n = 2, star against path |
| Follow-ups | 5 min | Centroids, many trees |

**Where the time should go:** the reason why a centre must go to a centre. The interviewer will ask for it. The code for the rooted part is longer, but it is routine.

**If you get stuck:**

1. If you do not see how to get rid of the root, solve the rooted version first and write it as a method with the root as a parameter. Trying all roots is then a loop of four lines, and you have a correct program.
2. Ask what a renaming can't change: degrees, distances, the longest path. Then look for a node that is defined by these things only.
3. If you can't remember peeling, find a longest path with two searches and take its middle. That gives the same nodes.
4. If you are unsure about two centres, draw a path with 4 nodes and attach one leaf to the second node.

## 9. Interviewer challenges

### About the centre

#### Why must a centre go to a centre?

**What they are testing:** the main argument, in your own words.

**How to reason:** say what a renaming keeps, step by step.

**What I say:** "A renaming keeps edges, so a path stays a path of the same length. In a tree, there's only one path between two nodes, so all distances stay the same. The centre is the node whose farthest node is as near as possible. That's a statement about distances only. So the partner of a centre is a centre."

**Nuance:** the argument works for every property that does not mention labels. "The node with the smallest label among those with degree 3" does mention labels, so it fails.

#### How do you know that there are at most two centres?

**What they are testing:** whether you can prove it, or have only seen it.

**How to reason:** use the peeling, or look at the middle of a longest path.

**What I say:** "While at least three nodes are left, at least one of them is not a leaf, so peeling always leaves something. And peeling doesn't change the centres. So I can go on until one or two nodes are left, and these are the centres. If there are two, they are neighbours, because what remains is a tree."

**Nuance:** you can see the number from the longest path. If it has an even number of edges, there is one middle node. If it has an odd number, there are two.

#### Could you use the centroid instead?

**What they are testing:** whether you know the difference between two similar words, and what you need from the root.

**How to reason:** ask whether a renaming keeps the property, and how many such nodes exist.

**What I say:** "Yes. A centroid is a node whose removal leaves no part with more than n/2 nodes. That's about sizes, not about distances, but a renaming keeps it as well. There are also one or two of them. So the rest of the program would be the same."

**Nuance:** centre and centroid can be different nodes. Take a long path with a big star at one end: the centroid is in the star, the centre is near the middle of the path. So use the same kind of node in both trees. I prefer the centre here, because peeling needs no subtree sizes.

### About the recommended approach

#### You use one centre of the first tree but both of the second. Isn't that unfair?

**What they are testing:** whether you compare exactly the needed pairs.

**How to reason:** follow a given renaming and see where it sends the chosen centre.

**What I say:** "A renaming has to send my chosen centre to one of the at most two centres of the other tree. I try both. So if a renaming exists, I find it. The other centre of the first tree then takes care of itself. Trying only one on each side would be wrong: for Example 2, test 1, it prints `NO` instead of `YES`."

**Nuance:** there is a trick that avoids the question. If a tree has two centres, put a new node into the middle of the edge between them and use it as the root. Then each tree has exactly one root. But a tree with a new node must not be compared with one without it, so the numbers of centres must agree first.

#### Aren't the sorted degrees enough? They're much easier to compare.

**What they are testing:** whether you look for a counterexample.

**How to reason:** take two trees with the same degrees and move one node.

**What I say:** "No. A path of five nodes with an extra leaf at its second node, and the same path with the leaf in the middle: both have the degrees 3, 2, 2, 1, 1, 1. But in the first tree, the node with degree 3 has two leaves as neighbours, and in the second only one."

**Nuance:** different sorted degrees do prove a `NO`. It is a fast first check, but the worst case stays the same.

## 10. Follow-up questions the interviewer might ask

**"There are many trees. Group them by shape."**
Give each tree one name that does not depend on the labels: the smaller of the numbers of its one or two centres, all from one map. Equal trees have the same pair of numbers, so the smaller one agrees too. O(N log N) expected time for N nodes in total.

**"The nodes have colours, and colours must match."**
Put the colour at the beginning of the key. A renaming still keeps distances, so the centres work as before. Same complexity.

**"One node of each tree is marked, and marked must go to marked."**
Then the marked nodes are the roots. No centres are needed: one rooted comparison, O(n log n) expected.

**"Print the renaming, not only `YES`."**
Start with the two matching roots. Sort the children of both nodes by their numbers and pair them in this order. Equal positions have equal numbers. Repeat for each pair with a queue. O(n log n) time, O(n) space.

**"The graphs are not trees."**
Then the answer is much harder. No algorithm is known that is guaranteed to take polynomial time for all graphs. Peeling still removes the parts that look like trees, but the rest needs other methods.

**"Leaves are added one at a time, and after each step the centre is asked."**
Keep the two ends of a longest path. A new leaf can only extend the path from one of these ends, so two distance queries per step are enough. With the technique from [[cses-distance-queries|Distance Queries]], that is O(log n) per step if the final tree is known in advance. The centre is the middle of this path.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the solution of the rooted version as it is.** With node 1 as the root in both trees, the first test of the official example prints `NO` instead of `YES` (verified).
- **Choosing the root by something that is not unique,** such as "a node of the largest degree". Thousands of nodes can have it. Then all of them must be tried.
- **Thinking that two centres are always alike.** They are in a path. In Example 2, test 1, they are not.
- **Counting the rounds of peeling as O(n) each.** A round costs as much as its leaves and their neighbours. Each node is a leaf in at most one round.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Comparing only the first centre of each tree
> Example 2, test 1 prints `NO` instead of `YES`. The official example passes, because its trees have one centre each.

> [!MISTAKE] A separate map for each tree
> The numbers then have different meanings. For `1 2`, `1 3`, `1 4`, `3 5` against `1 2`, `1 3`, `3 4`, `4 5`, the program prints `YES`, although only the second tree is a path. Both examples of this page still pass.

- **`while (left > 1)`.** With two centres, one round too many removes both. For n = 2 the list is then empty, and `get(0)` ends with an `IndexOutOfBoundsException`. The official example passes.
- **Forgetting to lower `left`.** The loop then never ends. I stopped it after 8 seconds on the official example.
- **Recursion for the rooted pass.** From a centre, the depth is only half of the longest path, but that is still 50,000 for a path of 100,000 nodes. Do not rely on the stack.
- **An array of size 100,001 per test.** With 1000 tests, that is 10^8 steps only for setting it to zero. Use arrays of size n + 1.

## 12. Pattern recognition

**The pattern:** reduce a problem without a root to one with a root, by choosing a root that the shape determines. Then compare canonical names.

**Signals in the problem statement:**

- "Not rooted", "can be drawn so that they look the same".
- A question about renaming: look for things that a renaming cannot change (they are called **invariants**).
- You can solve the problem if one pair is known, and there are too many candidates for this pair.

**Related problems in this list:**

- [[cses-tree-isomorphism-i|Tree Isomorphism I]]: the rooted version, with the numbering explained in detail.
- [[cses-tree-diameter|Tree Diameter]]: the longest path, whose middle is the centre.
- [[cses-tree-distances-i|Tree Distances I]]: the eccentricity of every node.
- [[cses-finding-a-centroid|Finding a Centroid]]: the other kind of middle, defined by sizes.
- [[cses-pr-fer-code|Prüfer Code]]: also removes leaves from a tree, but one at a time.

The lesson [[a6-diameter|Diameter]] explains how the longest path and the centre belong together.

**Takeaway:** when there are too many ways to begin, look for a place that every solution must respect. In a tree without a root, that place is the centre.

## 13. 60-second revision card

**Key insight:** a renaming keeps distances, so centres go to centres. A tree has one or two centres.

**Invariant of the peeling:** after each round, the remaining tree has the same centres as the whole tree.

**Complexity:** O(n log n) expected time, O(n) space. Trying all roots: O(n² log n).

**Code skeleton:**

```java title="Tree Isomorphism II: centres and numbers for shapes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        for (int t = next(); t > 0; t--) {
            int n = next();
            List<List<Integer>> a = read(n), b = read(n);
            Map<List<Integer>, Integer> ids = new HashMap<>();
            int wanted = rootId(a, centres(a).get(0), ids);
            boolean same = false;
            for (int c : centres(b)) same |= rootId(b, c, ids) == wanted;
            System.out.println(same ? "YES" : "NO");
        }
    }

    static List<Integer> centres(List<List<Integer>> near) {
        int left = near.size() - 1;
        int[] degree = new int[left + 1];
        List<Integer> leaves = new ArrayList<>();
        for (int v = 1; v < degree.length; v++) {
            degree[v] = near.get(v).size();
            if (degree[v] == 1) leaves.add(v);
        }
        while (left > 2) {
            left -= leaves.size();
            List<Integer> next = new ArrayList<>();
            for (int leaf : leaves) {
                for (int w : near.get(leaf)) if (--degree[w] == 1) next.add(w);
            }
            leaves = next;
        }
        return leaves;
    }

    static int rootId(List<List<Integer>> near, int root, Map<List<Integer>, Integer> ids) {
        int n = near.size() - 1, id = 0;
        int[] order = new int[n], parent = new int[n + 1];
        List<List<Integer>> keys = new ArrayList<>();
        for (int v = 0; v <= n; v++) keys.add(new ArrayList<>());
        order[0] = root;
        for (int i = 0, filled = 1; i < n; i++) {
            for (int w : near.get(order[i])) {
                if (w == parent[order[i]]) continue;
                parent[w] = order[i];
                order[filled++] = w;
            }
        }
        for (int i = n - 1; i >= 0; i--) {       // children first
            List<Integer> key = keys.get(order[i]);
            key.sort(null);
            ids.putIfAbsent(key, ids.size());
            id = ids.get(key);
            keys.get(parent[order[i]]).add(id);
        }
        return id;                               // the root comes last
    }

    static List<List<Integer>> read(int n) throws IOException {
        List<List<Integer>> near = new ArrayList<>();
        for (int v = 0; v <= n; v++) near.add(new ArrayList<>());
        for (int e = 1; e < n; e++) {
            int a = next(), b = next();
            near.get(a).add(b);
            near.get(b).add(a);
        }
        return near;
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Try both centres of the second tree.
- Stop peeling at two nodes, not at one.
- One map for both trees, a new one per test.
- Skip the parent when you collect the children.

**What to say in one breath:** "I peel off leaves until one or two nodes are left: the centres. Any renaming keeps distances, so it maps centres to centres. I hang the first tree from one centre and the second from each of its centres. Each node gets a number for the sorted list of its children's numbers, from one map for both trees. If the roots get the same number, the answer is YES. That's O(n log n)."
