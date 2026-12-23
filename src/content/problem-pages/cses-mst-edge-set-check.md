---
problemId: cses-mst-edge-set-check
title: MST Edge Set Check
source: cses
sourceUrl: https://cses.fi/problemset/task/3408
difficulty: hard
patterns: [advanced-graphs, union-find, sorting, greedy]
relatedLessons: [a8-mst-kruskal, a8-union-find, a8-cycle-detection, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a connected graph with n nodes and m edges. Each edge has a weight and works in both directions. The edges have the numbers 1 to m, in input order.

A **spanning tree** is a choice of n − 1 edges that connects all nodes. A **minimum spanning tree** (MST) is one with the smallest possible sum of weights. There can be several of them.

Then you get q sets of edges. For each set, print `YES` if there is one minimum spanning tree that contains all edges of the set. Otherwise print `NO`.

**Example 1** (the CSES example)

- Input: 5 nodes and the edges 1: `1 2 4`, 2: `1 3 2`, 3: `2 4 2`, 4: `3 4 1`, 5: `3 5 3`, 6: `4 5 3`. The sets are {2, 3, 4}, {1}, {2, 6} and {5, 6}.
- Output: `YES`, `NO`, `YES`, `NO`.
- Why: there are two minimum spanning trees, both of cost 8: {2, 3, 4, 5} and {2, 3, 4, 6}. The first set is in both. Edge 1 is in none. The set {2, 6} is in the second tree. The edges 5 and 6 are never together in one tree.

**Example 2** (an extra example)

- Input: 5 nodes and the edges 1: `1 2 1`, 2: `3 4 1`, 3: `2 3 2`, 4: `4 5 2`, 5: `5 1 2`, 6: `1 4 2`, 7: `2 5 3`. The sets are {3, 4}, {3, 4, 5} and {2, 7}.
- Output: `YES`, `NO`, `NO`.
- Why: every minimum spanning tree has the edges 1 and 2, and two edges of weight 2. So three edges of weight 2 are too many. Edge 7 is in no minimum spanning tree.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m, q ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n and 1 ≤ w ≤ 10^9.
- The graph is connected and simple, and each edge appears at most once.
- Each set comes in two lines: its size, and then its edges.
- The total number of edges in all sets is at most m.
- Time limit: 1 second (memory limit 512 MB).

One of these lines needs care. The example of the statement itself has 3 + 1 + 2 + 2 = 8 edges in its sets, and m is only 6. So the guarantee "at most m" doesn't hold there. I use it to estimate the running time, but no array should depend on it.

## 2. Practice first: try it before reading on

You may know how to decide this for one edge. A set is harder than the sum of its edges. Find out why before you write code.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Take a triangle with three equal weights. Which sets of its edges get a `YES`?
3. Look at Example 2. Find out why {3, 4} is fine and {3, 4, 5} is not, although no node has all three edges.
4. Then think about 100,000 sets with one or two edges each. What can you prepare once for all of them?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at one weight only, for example all edges of weight 2 in the set. Everything lighter has been decided before them. Which nodes are connected by lighter edges already? Treat each such group as one big node. What must the edges of weight 2 not do between the big nodes?

> [!HINT] Hint 2: the kind of tool you need
> For each weight, the edges of the set must not close a cycle between the components of the strictly lighter edges. The components are the same for all sets. Only the cycle check belongs to the set. How can you do a small check on top of a big structure, and leave no traces?

> [!HINT] Hint 3: almost the whole plan
> Go through the weights in ascending order with a union-find. Before you merge the edges of a weight, store for each of them the two roots of its ends. These are the names of its components. For a set, sort its edges by weight. For each weight, connect the stored names in a second, small union-find. If two names are connected already, the answer is `NO`. After each weight, reset only the names that you touched.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 prints `YES NO YES NO`, and Example 2 prints `YES NO NO`
- [ ] A triangle with equal weights: any two edges are `YES`, all three are `NO`
- [ ] I can explain why each weight can be checked without looking at the others
- [ ] The work for a set depends on its size, not on n
- [ ] No array has the length m only because the statement promises it for the sets

## 3. Interview script: understand the problem (≈5 min)

**Me:** For each set, I need one tree that contains all of its edges at the same time. It's not enough that each edge is in some tree. Is that right?

**Interviewer:** Yes. All together, in one minimum spanning tree.

**Me:** So let me look at the last set of the example, the edges 5 and 6. They connect node 5 with 3 and with 4, both with weight 3. Each of them alone is fine. Together they would close a cycle over the edge between 3 and 4.

**Interviewer:** And that edge isn't in the set.

**Me:** Right. But it's lighter. Leaving it out would cost more than the minimum. So the lighter edges are somehow there already, although the set doesn't mention them. Let me draw the second example that way. I put the nodes that lighter edges connect into one box, and I draw only the edges with weight 2.

```mermaid title="Example 2, weight 2: boxes are connected by lighter edges"
flowchart LR
    A["1, 2"] ---|"edge 3"| B["3, 4"]
    B ---|"edge 4"| C["5"]
    C ---|"edge 5"| A
    A ---|"edge 6"| B
```

**Me:** The edges 3, 4 and 5 form a triangle between the boxes. In the graph itself they are `2 3`, `4 5`, `5 1`. They don't even touch at every corner, so in the set alone I see no cycle. Between the boxes there is one.

**Interviewer:** Good observation. What about the sets, any questions?

**Me:** Is an edge possibly listed twice in one set? And can a set be empty?

**Interviewer:** The statement says "set". What do you conclude?

**Me:** A set has no duplicates. About empty sets it says nothing. If one comes, I'd print `YES`, because every tree contains it. I'd make sure that an empty line doesn't confuse my input.

**Me:** And I see that the example has 8 edges in its sets, but m is 6. The statement promises at most m.

**Interviewer:** Then don't rely on it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m, q ≤ 2 · 10^5 | One pass over the graph per set is up to 2 · 10^5 · 3 · 10^5 = 6 · 10^10 steps. The graph must be prepared once. |
| All sets together have at most m edges | Work that depends on the size of a set is fine. Work of size n per set is not. |
| 1 ≤ w ≤ 10^9 | A weight fits into an `int`. A total of up to 99,999 · 10^9, about 10^14, needs a `long`. |
| Equal weights are not excluded | Without them, there is only one minimum spanning tree, and I'd look up each edge. Equal weights are the whole difficulty. |
| The graph is connected and simple | A spanning tree exists. No edge goes from a node to itself. |
| Time limit 1 s | Up to 600,000 numbers for the graph, and up to 400,000 for the sets. Read with a buffer, print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One tree must contain the whole set | I must look for conflicts between edges of the set. |
| I should not rely on "at most m" for the size of arrays | I size arrays by what I really read. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No edge appears twice in one set | The statement calls it a set, but doesn't say it in the format. With a repeated edge, my program sees a cycle and prints `NO`. If repeated edges were possible, I would skip equal neighbours after sorting. |
| An empty set, if there is one, gets `YES` | The statement doesn't give a minimum size. Every tree contains the empty set. I read number by number, so an empty line does no harm. |
| n is at least 2 in practice | The constraints allow n = 1. But a simple graph with one node has no edge, and m is at least 1. |

The four official tests stored with this site have no repeated edge and no empty set. So I can't check these two assumptions there.

### Edge cases I will keep in mind

- One edge and one set: `2 1 1` / `2 1 1000000000` / the set {1}.
- All three edges of a triangle with equal weights: {1, 2, 3} in `1 2 1` / `2 3 1` / `1 3 1`.
- Two edges that are parallel after merging lighter ones: `1 2 1`, `1 3 2`, `2 3 2`, `4 5 1`, `4 6 2`, `5 6 2`, `3 6 5` with the set {2, 3}.
- The same graph with sets over several weights: {2, 5} and {1, 4, 2, 6, 7}.
- The same edge in different sets: {6}, {6}, {5} in Example 1. The sets must not influence each other.
- Empty sets around a normal one: {}, {1}, {} in Example 1.
- The graph is a tree and the set contains all of it, in mixed order: {3, 1, 2} in `1 2 7` / `2 3 1` / `3 4 5`.
- The largest inputs: 200,000 sets with one edge each, or one set with 99,999 edges.

## 4. Think out loud: from first idea to best solution

> "The direct way: force the whole set into a tree and compare the cost. That's one run over the graph per set. Then I look for the reason why a set fails. It always fails at one weight, because of a cycle between components of lighter edges. If each weight can be checked alone, I can sort the questions into the sweep over the weights. And in the end I notice that a question needs only two names per edge, and these I can store."

### Approach 1: Force the set into a tree (too slow)

#### What I say out loud

> "For each set, I take its edges first. If they already contain a cycle, the answer is `NO`. Then I run Kruskal's algorithm for the rest. If the total equals the normal minimum, the answer is `YES`. That is correct by definition, but it's one run over all edges per set."

#### Intuition

A short recap. **Kruskal's algorithm** goes through the edges from the lightest to the heaviest, and takes each edge whose ends are not connected yet. The connected groups are kept in a **union-find**: each group has one representative, the root, and `find` returns the root of a node. [[cses-road-reparation|Road Reparation]] explains the algorithm and proves it. The lesson [[a8-union-find|Union-Find]] explains the structure.

Taking the set first means: its edges are paid and connected before the algorithm starts. The algorithm then adds the cheapest rest.

#### Algorithm

1. Sort the edges and run Kruskal's algorithm once. The total is `best`.
2. For each set:
   - Every node is alone. Take the edges of the set. If the two ends of one of them are connected already, print `NO`.
   - Run Kruskal's algorithm with all other edges on top.
   - Print `YES` if the total is `best`, otherwise `NO`.

#### Why it is correct

A set with a cycle is in no tree. Otherwise, glue the nodes together that the set connects. A spanning tree that contains the set becomes a spanning tree of this smaller graph, and the costs differ by the cost of the set. Kruskal's algorithm finds the cheapest one. So the run gives the cheapest tree that contains the set. This tree is a minimum spanning tree exactly if it costs `best`.

#### Dry run

Example 1. The normal run gives `best` = 8.

| Set | Edges of the set, with the running total | Taken after them | Total | Answer |
|---|---|---|---|---|
| {2, 3, 4} | 2 (2), 3 (4), 4 (5) | 5 (8) | 8 | `YES` |
| {1} | 1 (4) | 4 (5), 2 (7), 5 (10) | 10 | `NO` |
| {2, 6} | 2 (2), 6 (5) | 4 (6), 3 (8) | 8 | `YES` |
| {5, 6} | 5 (3), 6 (6) | 2 (8), 3 (10) | 10 | `NO` |

In the last row, edge 4 with weight 1 is missing. The set connects 3 and 4 over node 5, so edge 4 would close a cycle. The tree has to do without its cheapest edge.

#### Java code

```java title="Approach 1: force the set into a tree (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), q = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        int[] order = sortedByWeight(w);
        long best = cheapestWith(new int[0], n, a, b, w, order);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < q; s++) {
            int[] set = new int[nextInt()];
            for (int i = 0; i < set.length; i++) set[i] = nextInt() - 1;
            out.append(cheapestWith(set, n, a, b, w, order) == best ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** The total of a cheapest spanning tree that contains the whole set, or -1 if there is none. */
    static long cheapestWith(int[] set, int n, int[] a, int[] b, int[] w, int[] order) {
        int[] parent = singles(n);
        long total = 0;
        for (int e : set) {                            // take the set before all others
            int ra = find(parent, a[e]), rb = find(parent, b[e]);
            if (ra == rb) return -1;                   // the set contains a cycle
            parent[ra] = rb;
            total += w[e];
        }
        for (int e : order) {
            int ra = find(parent, a[e]), rb = find(parent, b[e]);
            if (ra == rb) continue;
            parent[ra] = rb;
            total += w[e];
        }
        return total;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];             // shortens the path on the way
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

Weight and edge number are packed into one `long` for sorting. The weight is in the upper bits, so it decides. 18 bits are enough for an edge number, because 2^18 = 262,144.

#### Time complexity

**O(m log m + q · (n + m) · log n)**, where n is the number of nodes, m the number of edges and q the number of sets. Each set costs a new union-find with n nodes and two `find` calls for each of the m edges. This `find` shortens paths and costs O(log n) on average over many calls. For 200,000 sets with one edge each, that is at least 6 · 10^10 steps. With the rough guide of 10^8 simple steps per second, it takes around ten minutes.

#### Space complexity

**O(n + m)** for the edges, the order and one parent array per run.

#### The bridge to the next approach

> "The total tells me *that* a set fails, but not *why*. Let me look at the two failures. {1} fails because edge 1 has weight 4, and lighter edges connect its ends already. {5, 6} fails because both have weight 3 and lead from node 5 to the same group {1, 2, 3, 4}, which lighter edges have built.
>
> Both times, the reason sits at one weight. It is a conflict between edges of this weight and the components of the lighter edges. The heavier edges play no role. So maybe I can check each weight alone, without any total. If that's true, I don't need a complete tree per set."

### Approach 2: Check each weight alone (too slow)

#### What I say out loud

> "For each weight in the set, I merge all edges of the graph that are strictly lighter. Then I add the set's edges of this weight, one by one. If one of them connects two nodes that are connected already, the set fails. If no weight has a conflict, the set is fine."

#### Intuition

Think of Kruskal's algorithm at the moment when it is about to start with weight w. It has handled everything lighter. The nodes are grouped into components. Here is the important fact: **these components are always the same**, no matter which of the lighter edges were taken. Whenever an edge is skipped, its ends are connected anyway. So after all edges below w, two nodes are in the same component exactly if edges below w connect them in the graph.

So the edges of weight w in the set are placed between fixed components. If they form no cycle there, all of them can be taken.

```text
Example 2, the set {3, 4, 5}, weight 2

boxes made by weight 1:     [1 2]      [3 4]      [5]

edge 3 (2-3):   [1 2]---[3 4]      [5]           fine
edge 4 (4-5):   [1 2]---[3 4]------[5]           fine
edge 5 (5-1):   [1 2]---[3 4]------[5]
                  +------------------+           closes a cycle: NO
```

Any two of these three edges are fine. Only all three together fail. So it is not enough to check the edges alone, and not even to check them in pairs.

#### Algorithm

For each set, and for each edge of the set, let w be its weight:

1. Start with single nodes. Merge all edges of the graph with a weight below w.
2. Go through the edges of the set with weight w. If both ends have the same root, the answer is `NO`. Otherwise merge them.

If no check fails, the answer is `YES`. If a set has several edges of the same weight, the same check runs several times. That does no harm.

#### Why it is correct

The claim: **a set F is part of one minimum spanning tree exactly if, for each weight w, the edges of F with weight w form no cycle between the components of the strictly lighter edges.** An edge that lies inside of one component counts as a cycle too.

**If every weight is fine, there is such a tree.** Run Kruskal's algorithm. The order among equal weights is free, so let the edges of F come first within their weight. When weight w starts, the components are the ones made by all lighter edges. As shown above, they don't depend on what F contains among the lighter edges. *This is why each weight can be checked alone.* The edges of F with weight w form no cycle between these components, so none of them is skipped. This holds for each weight, so the algorithm takes all of F. And its result is a minimum spanning tree.

**If some weight has a cycle, there is no such tree.** First a word: a **cut** is a split of all nodes into two groups, and an edge **crosses** it if its ends are in different groups. Suppose a spanning tree T contains F, and the edges e₁, …, eₖ of F, all with weight w, form a cycle between the components.

1. Take e₁ out of T. The tree falls into two parts. That is a cut, and the ends of e₁ are on different sides.
2. Go around the cycle from one end of e₁ to the other, without e₁: through a component over lighter edges, then e₂, then through the next component, and so on. This route starts on one side and ends on the other. So one of its edges crosses the cut.
3. It isn't one of e₂, …, eₖ. They are still in T, so their ends are on the same side. So it is one of the lighter edges, f.
4. Put f into the tree. Everything is connected again, with n − 1 edges, and the cost has gone down by w − w(f) > 0. So T was not minimal.

For k = 1 this is the case of a single edge whose ends are connected by lighter ones. Equal weights are covered, because the edge f that comes in is strictly lighter.

#### Dry run

Example 1. "Roots" are the roots of the two ends before the edge is merged. For a repeated weight, I show the check once.

| Set | Weight | Merged before | Edges of the set | Roots | Result |
|---|---|---|---|---|---|
| {2, 3, 4} | 2 | edge 4: {3, 4} | 2, then 3 | 1 and 4, then 2 and 4 | fine |
| | 1 | nothing | 4 | 3 and 4 | fine: `YES` |
| {1} | 4 | all others: {1, 2, 3, 4, 5} | 1 | 5 and 5 | cycle: `NO` |
| {2, 6} | 2 | edge 4: {3, 4} | 2 | 1 and 4 | fine |
| | 3 | edges 4, 2, 3: {1, 2, 3, 4} | 6 | 4 and 5 | fine: `YES` |
| {5, 6} | 3 | edges 4, 2, 3: {1, 2, 3, 4} | 5, then 6 | 4 and 5, then 5 and 5 | cycle: `NO` |

Look at the column "Merged before". The components for weight 3 were built twice, for two different sets, and they are the same.

#### Java code

```java title="Approach 2: check each weight alone (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), q = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        int[] order = sortedByWeight(w);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < q; s++) {
            int[] set = new int[nextInt()];
            for (int i = 0; i < set.length; i++) set[i] = nextInt() - 1;
            boolean possible = true;
            for (int e : set) {
                if (possible) possible = levelFits(w[e], set, n, a, b, w, order);
            }
            out.append(possible ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Merge all lighter edges. Do the set's edges of this weight then join different components? */
    static boolean levelFits(int weight, int[] set, int n, int[] a, int[] b, int[] w, int[] order) {
        int[] parent = singles(n);
        for (int e : order) {
            if (w[e] >= weight) break;
            parent[find(parent, a[e])] = find(parent, b[e]);
        }
        for (int e : set) {
            if (w[e] != weight) continue;
            int ra = find(parent, a[e]), rb = find(parent, b[e]);
            if (ra == rb) return false;                // e closes a cycle
            parent[ra] = rb;
        }
        return true;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];             // shortens the path on the way
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m + K · (n + m) · log n)**, where K is the number of edges in all sets together. Each edge of a set can start one check. A check sets up n nodes, merges up to m edges, and looks at the set once. By the statement, K ≤ m, so this is up to about 6 · 10^10 steps again. It is not faster than Approach 1. What I gained is the condition.

#### Space complexity

**O(n + m)**: the edges, the order, one parent array and one set at a time.

#### The bridge to the next approach

> "The expensive part is building the components of the lighter edges, again and again. They depend only on the weight, not on the set. And from one weight to the next, they only grow.
>
> So I turn the loops around. I go through the weights once, from small to large, and keep one union-find. When it has reached weight w, I answer the part 'weight w' of every set that has edges of this weight. The proof allows this, because the weights don't depend on each other. In the end a set is fine if none of its parts failed.
>
> One problem is left. The check itself merges edges. The next set must not see these merges. So I have to take them back."

### Approach 3: Sweep over the weights, and undo each check

#### What I say out loud

> "I collect all questions first: which set has which edge. I sort them by weight, and then by set. Then I sweep over the weights. Before a weight is checked, I merge all lighter edges for good. For each set, I merge its edges of this weight on trial, look for a cycle, and undo the merges. For undoing, the union-find must not shorten paths. With union by size it is still fast."

#### Intuition

A union changes only two numbers: the parent of one root, and the size of the other. If I remember which root got a parent, I can take the union back. This works as long as nothing else has changed since. So I undo in reverse order, like taking plates off a pile.

Shortening paths changes many parents, at times that are hard to follow. So I leave it out. Then **union by size** must keep the paths short: the smaller group always goes below the larger one. A node gets one level deeper only if its group at least doubles, so no path is longer than log₂ n.

```text
Example 1: what happens at weight 3

for good     4 has {1, 2, 3, 4}, 5 is alone     (edges 4, 2, 3)

set {2, 6}   try edge 6: 5 goes below 4         fine
             undo:       5 is alone again

set {5, 6}   try edge 5: 5 goes below 4         fine
             try edge 6: 4 and 4                cycle, the set fails
             undo:       5 is alone again
```

Without the first undo, the set {5, 6} would already fail at edge 5. And a set {6} after it would fail too, although it is fine.

All questions are collected before the first one is answered. That is called working **offline**.

#### Algorithm

1. Sort the edges by weight. Give each weight a **level**: 0 for the smallest, 1 for the next one, and so on.
2. Read all sets. For each edge in a set, store level, set and edge number in one `long`. Sort these numbers. Now the questions are grouped by level, and within a level by set.
3. For each group (one level of one set):
   - Merge all edges with a smaller level for good.
   - Merge the edges of the group on trial. Remember each root that got a parent. If an edge finds two equal roots, mark the set as impossible.
   - Undo the trial merges in reverse order.
4. Print `NO` for the marked sets, `YES` for the others.

#### Why it is correct

**Invariant:** before a group is checked, the union-find contains exactly the edges with a smaller level.

The groups come in ascending order of their level, so no edge is merged too early. And after each group the trial merges are gone, so none of them is left when the next group starts. With the invariant, the check is the same as in Approach 2. A set is marked if at least one of its weights has a cycle, and that is the condition proved there.

#### Dry run

Example 1. The weights 1, 2, 3, 4 have the levels 0, 1, 2, 3. `parent` is shown for the nodes 1 to 5.

| Level, set | Step | `parent` after it |
|---|---|---|
| 0, {2, 3, 4} | try 4: 3 below 4 | 1 2 4 4 5 |
| | undo 3 | 1 2 3 4 5 |
| 1 | for good: edge 4 | 1 2 4 4 5 |
| 1, {2, 3, 4} | try 2: 1 below 4 | 4 2 4 4 5 |
| | try 3: 2 below 4 | 4 4 4 4 5 |
| | undo 2 | 4 2 4 4 5 |
| | undo 1 | 1 2 4 4 5 |
| 1, {2, 6} | try 2: 1 below 4 | 4 2 4 4 5 |
| | undo 1 | 1 2 4 4 5 |
| 2 | for good: edges 2 and 3 | 4 4 4 4 5 |
| 2, {2, 6} | try 6: 5 below 4 | 4 4 4 4 4 |
| | undo 5 | 4 4 4 4 5 |
| 2, {5, 6} | try 5: 5 below 4 | 4 4 4 4 4 |
| | try 6: roots 4 and 4, **the set fails** | 4 4 4 4 4 |
| | undo 5 | 4 4 4 4 5 |
| 3 | for good: edges 5 and 6 | 4 4 4 4 4 |
| 3, {1} | try 1: roots 4 and 4, **the set fails** | 4 4 4 4 4 |

It prints `YES NO YES NO`.

#### Java code

```java title="Approach 3: sweep over the weights, and undo each check"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int MASK = (1 << 18) - 1;             // 18 bits: enough for 200,000 numbers

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), q = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        int[] order = sortedByWeight(w);
        int[] level = new int[m];                      // 0 for the smallest weight, then 1, 2, ...
        for (int i = 1; i < m; i++) {
            level[order[i]] = level[order[i - 1]] + (w[order[i]] > w[order[i - 1]] ? 1 : 0);
        }

        long[] asked = new long[m];                    // level, set and edge in one number
        int count = 0;
        for (int s = 0; s < q; s++) {
            for (int k = nextInt(); k > 0; k--) {
                int e = nextInt() - 1;
                if (count == asked.length) asked = Arrays.copyOf(asked, 2 * count);        // see the example
                asked[count++] = (long) level[e] << 36 | (long) s << 18 | e;
            }
        }
        Arrays.sort(asked, 0, count);

        int[] parent = singles(n), size = new int[n + 1];
        Arrays.fill(size, 1);
        int[] undo = new int[n];                       // roots that got a parent on trial
        boolean[] impossible = new boolean[q];
        int merged = 0;
        for (int i = 0; i < count; ) {
            long group = asked[i] >> 18;               // one level of one set
            while (level[order[merged]] < group >> 18) {                       // lighter edges, for good
                int e = order[merged++];
                union(parent, size, find(parent, a[e]), find(parent, b[e]));
            }
            int trials = 0;
            for (; i < count && asked[i] >> 18 == group; i++) {
                int e = (int) (asked[i] & MASK);
                int below = union(parent, size, find(parent, a[e]), find(parent, b[e]));
                if (below == 0) impossible[(int) (group & MASK)] = true;       // e closes a cycle
                else undo[trials++] = below;
            }
            while (trials > 0) {                       // take the trial back, the last link first
                int below = undo[--trials];
                size[parent[below]] -= size[below];
                parent[below] = below;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < q; s++) out.append(impossible[s] ? "NO\n" : "YES\n");
        System.out.print(out);
    }

    /** Joins two roots, the smaller tree below the larger one. Returns the lower root, 0 if they are equal. */
    static int union(int[] parent, int[] size, int ra, int rb) {
        if (ra == rb) return 0;
        if (size[ra] > size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[ra] = rb;
        size[rb] += size[ra];
        return ra;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & MASK);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    /** No path compression here: undoing a union must restore every arrow. */
    static int find(int[] parent, int x) {
        while (parent[x] != x) x = parent[x];
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

A level is below 2^18, and so are the set and the edge number. Together they need 54 bits, so one `long` is enough. With the weight itself instead of the level, it would be 30 + 18 + 18 = 66 bits, too many.

#### Time complexity

**O(m log m + K log K + (m + K) · log n)**, where K is the number of edges in all sets. With K ≤ m this is O(m log m). The two sorts cost O(m log m) and O(K log K). Each edge is merged for good at most once. Each question is tried once and undone at most once. A `find` walks at most log₂ n arrows, 16 for n = 10^5. For the largest input, that is at most 4 · 2 · 10^5 `find` calls with 16 steps, about 13 million.

#### Space complexity

**O(n + m + K + q)**: the edges, all questions, the union-find, the list for undoing and one mark per set.

#### The bridge to the next approach

> "This is fast enough. But look at what the undo is for. The checks and the real merges share one structure, so I have to clean up after each check. And I have to know all sets before I can start.
>
> What does a check read from the big structure? For each edge of the set, the roots of its two ends at the moment when its weight begins. Nothing else. These two roots don't depend on the set at all.
>
> So I can write them down. One pass over the graph gives each edge its two names. After that the big union-find is finished. A set then only asks: do these pairs of names contain a cycle? For that a second, small union-find is enough."

### Approach 4: Rename the ends once, then check each set alone (recommended)

#### What I say out loud

> "I run through the weights once. Before I merge the edges of a weight, I replace the ends of each of these edges by the roots of their components. After that, each edge knows which two components it connects. For a set, I sort its edges by weight. For each weight, I connect the stored roots in a second union-find. If two are connected already, that's a cycle. Then I reset the entries I touched."

#### Intuition

The root of a component is a **name** for it. For the check at weight w, I don't care about the nodes inside of a component. I only need its name.

```text
Example 2: the edges before and after renaming

edge   ends    weight   components before this weight     names
 1     1 2       1      {1} {2} {3} {4} {5}                1 2
 2     3 4       1      {1} {2} {3} {4} {5}                3 4
 3     2 3       2      {1,2}=2  {3,4}=4  {5}=5            2 4
 4     4 5       2                                         4 5
 5     5 1       2                                         5 2
 6     1 4       2                                         2 4
 7     2 5       3      {1,2,3,4,5}=5                      5 5

set {3, 4, 5}:  2-4, 4-5, 5-2      a cycle:  NO
set {2, 7}:     3-4   and   5-5    5-5 is a cycle alone:  NO
```

Notice how the triangle appears. In the graph, the edges 3, 4 and 5 are `2 3`, `4 5` and `5 1`. With the names, the cycle 2, 4, 5 is visible without looking at any other edge.

The small union-find has n + 1 entries, so I must not create or clear it for each set. I create it once. After each weight I reset the names that the edges of this weight use. No other entry has changed.

#### Algorithm

1. Sort the edges by weight. Go through them in groups of equal weight:
   - For each edge of the group: replace both ends by their roots.
   - For each edge of the group: merge the two components.
2. Create a second union-find `trial`, where every node is alone.
3. For each set: read its edges and sort them by weight. For each weight:
   - Connect the two names of each edge in `trial`. If they are connected already, the set is impossible.
   - Reset the entries of all names used by these edges.
4. Print the answer of the set.

#### Why it is correct

When a group is renamed, exactly the strictly lighter edges are merged. So two ends get the same name exactly if lighter edges connect them. The names stand for the components from the claim in Approach 2. An edge is a line between two names, and `trial` finds a cycle as soon as an edge connects two names that are connected already. So each weight is checked as the claim demands.

**Invariant:** at the start of each weight, `trial` has every node alone. The check changes only entries of roots that it reaches from the names. All of these are names of this weight themselves, and all of them are reset.

**The 30-second version to say to the interviewer:**

> "A set fits into one minimum spanning tree exactly if, for each weight, its edges of that weight form no cycle between the components of the lighter edges. If there is no cycle, I let Kruskal's algorithm prefer the edges of the set among equal weights, and it takes them all. The components at the start of a weight are always the same, so the weights don't influence each other. If there is a cycle, I can swap one of its edges for a strictly lighter one, so the tree wasn't minimal. In the code, I store for each edge the roots of its ends before its weight is merged. Then each set needs only a small cycle check on these roots."

#### Dry run

Example 1. First the renaming. `parent` is shown for the nodes 1 to 5, after the merges.

| Weight | Edge | Ends | Names | `parent` after the group |
|---|---|---|---|---|
| 1 | 4 | 3 4 | 3 4 | 1 2 4 4 5 |
| 2 | 2 | 1 3 | 1 4 | |
| | 3 | 2 4 | 2 4 | 4 4 4 4 5 |
| 3 | 5 | 3 5 | 4 5 | |
| | 6 | 4 5 | 4 5 | 4 4 4 5 5 |
| 4 | 1 | 1 2 | 5 5 | nothing to merge |

Then the sets. "Roots" are the roots of the two names in `trial`.

| Set | Weight | Edge | Names | Roots | What happens |
|---|---|---|---|---|---|
| {2, 3, 4} | 1 | 4 | 3 4 | 3 and 4 | connect, then reset 3 and 4 |
| | 2 | 2 | 1 4 | 1 and 4 | connect |
| | | 3 | 2 4 | 2 and 4 | connect, then reset 1, 2, 4: `YES` |
| {1} | 4 | 1 | 5 5 | 5 and 5 | equal: `NO` |
| {2, 6} | 2 | 2 | 1 4 | 1 and 4 | connect, then reset 1 and 4 |
| | 3 | 6 | 4 5 | 4 and 5 | connect, then reset 4 and 5: `YES` |
| {5, 6} | 3 | 5 | 4 5 | 4 and 5 | connect |
| | | 6 | 4 5 | 5 and 5 | equal: `NO`, then reset 4 and 5 |

Edges 5 and 6 have the same two names. That makes the conflict visible at once.

#### Java code

```java title="Approach 4: rename the ends once, then check each set alone (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), q = nextInt();
        int[] a = new int[m], b = new int[m], w = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            w[i] = nextInt();
        }
        // Rename the ends of every edge: the components made of strictly lighter edges.
        int[] order = sortedByWeight(w);
        int[] parent = singles(n);
        for (int from = 0, to; from < m; from = to) {
            to = from;
            while (to < m && w[order[to]] == w[order[from]]) to++;             // one group of equal weights
            for (int i = from; i < to; i++) {
                int e = order[i];
                a[e] = find(parent, a[e]);
                b[e] = find(parent, b[e]);
            }
            for (int i = from; i < to; i++) {
                int e = order[i];
                parent[find(parent, a[e])] = find(parent, b[e]);
            }
        }

        int[] trial = singles(n);                      // between two questions: all nodes single
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < q; s++) {
            long[] set = new long[nextInt()];
            for (int i = 0; i < set.length; i++) {
                int e = nextInt() - 1;
                set[i] = (long) w[e] << 18 | e;
            }
            out.append(fits(set, a, b, trial) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Is there no weight whose edges in the set close a cycle between the components? */
    static boolean fits(long[] set, int[] a, int[] b, int[] trial) {
        Arrays.sort(set);                              // equal weights next to each other
        boolean possible = true;
        for (int from = 0, to; from < set.length; from = to) {
            for (to = from; to < set.length && set[to] >> 18 == set[from] >> 18; to++) {
                int e = (int) (set[to] & (1 << 18) - 1);
                int ra = find(trial, a[e]), rb = find(trial, b[e]);
                if (ra == rb) possible = false;        // e closes a cycle
                trial[ra] = rb;
            }
            for (int i = from; i < to; i++) {          // clean up what this weight has touched
                int e = (int) (set[i] & (1 << 18) - 1);
                trial[a[e]] = a[e];
                trial[b[e]] = b[e];
            }
        }
        return possible;
    }

    /** The numbers of the edges, from the lightest to the heaviest. */
    static int[] sortedByWeight(int[] w) {
        long[] keys = new long[w.length];
        for (int i = 0; i < w.length; i++) keys[i] = (long) w[i] << 18 | i;    // 2^18 > 200,000
        Arrays.sort(keys);
        int[] order = new int[w.length];
        for (int i = 0; i < w.length; i++) order[i] = (int) (keys[i] & (1 << 18) - 1);
        return order;
    }

    /** Every node is a component of its own. */
    static int[] singles(int n) {
        int[] parent = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = v;
        return parent;
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];             // shortens the path on the way
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m + K log K + (m + K) · log n)**, with K ≤ m this is O(m log m). The preparation sorts m edges and makes four `find` calls per edge. A set with k edges costs O(k log k) for its sort and two `find` calls per edge, plus the reset of 2k entries. Path shortening alone gives O(log n) per `find` on average over many calls. In practice it is close to constant, and the sorts and the input take most of the time. The work for a set doesn't depend on n or m.

#### Space complexity

**O(n + m)**: the edges, two union-finds, and one set at a time. The questions are not collected.

## 5. Comparison table

n = nodes, m = edges, q = sets, K = edges in all sets together (at most m by the statement). Nothing here depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Force the set into a tree | O(q · (n + m) · log n) | O(q · (n + m) · log n), at least 6 · 10^10 steps | O(n + m) |
| 2. Check each weight alone | O(K · (n + m) · log n) | O(K · (n + m) · log n) | O(n + m) |
| 3. Sweep and undo | O(m log m + K log K) | O(m log m + K log K) | O(n + m + K + q) |
| 4. Rename once, check each set | O(m log m + K log K) | O(m log m + K log K) | O(n + m) |

For Approaches 3 and 4, the union-find work of O((m + K) · log n) is not larger than the sorts for K ≤ m.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Force the set into a tree | Follows the definition | One pass over the graph per set | To test the others |
| 2. Check each weight alone | Shows the condition and why weights are independent | Builds the same components again and again | As the step where you prove the condition |
| 3. Sweep and undo | One structure; the undo idea is useful elsewhere | All sets must be known in advance; no path shortening allowed | If a check needs more of the structure than two roots |
| 4. Rename once, check each set | Short, answers sets one by one, no undo list | You must see that two names per edge are enough | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the condition with its proof, and then Approach 4. If you find Approach 3 first, that is fine. It has the same running time. Say then that a check reads only two roots per edge, and move on to Approach 4 if there is time.

**Is it optimal?** In the worst case, a correct program must read essentially the whole graph and all sets, so Ω(m + K + q) is a lower bound. The sort adds a logarithm when only comparisons are used. After that, the work is nearly linear.

**When another one is better in practice:** the undo of Approach 3 pays off if a question changes the structure in a way that can't be reduced to a few names. This happens when edges can also be removed, as in [[cses-dynamic-connectivity|Dynamic Connectivity]].

**Where to stop:** when a set costs only as much as its own size, apart from the logarithm.

## 7. Interview script: code it and test it

### What I say while coding

> "I overwrite `a` and `b` with the names. From here on I don't need the original ends any more."

> "There are two loops per weight. The first one only renames, the second one only merges. If I merged inside of the first loop, the second edge of a weight would get names that already contain the first one."

> "`trial` is created once, outside of the loop over the sets. Creating it inside would cost n steps per set, and that's 2 · 10^10."

> "I pack weight and edge number into one `long`, so that sorting a set brings equal weights together. The input order in a set can be anything."

> "I reset by going over the same edges again. `trial[a[e]] = a[e]` makes the name a single node again. I don't stop at the first conflict, so the reset always covers everything that was touched."

> "I read number by number, not line by line. Then an empty line for an empty set is skipped."

### Testing out loud

**Example 1 (normal case):** see the dry run. `YES NO YES NO`. Correct.

**Example 2:** the names of the edges 3, 4, 5 are 2 4, 4 5 and 5 2. {3, 4}: both connect, `YES`. {3, 4, 5}: the third edge finds the root 5 twice, `NO`. {2, 7}: edge 2 connects 3 and 4. Edge 7 has the names 5 5, `NO`. Correct.

**One edge and one set:** the names are 2 1, two different roots. `YES`. Correct.

**A triangle with equal weights, all three edges:** the names are the nodes, because nothing is lighter. 1 2 and 2 3 connect. 1 3 finds the root 3 twice: `NO`. Correct.

**Two parallel edges:** in the graph with 6 nodes, edge 1 connects 1 and 2 first. The edges 2 and 3 both get the names 2 3. The second one finds equal roots: `NO`. Correct.

**Several weights:** {2, 5} has the names 2 3 and 5 6, both of weight 2, `YES`. {1, 4, 2, 6, 7}: weight 1 connects 1 2 and 4 5, then reset. Weight 2 connects 2 3 and 5 6, then reset. Weight 5 connects 3 6. `YES`. Correct, these five edges are a minimum spanning tree.

**The same edge in different sets:** {6}, {6}, {5}. The names are 4 5 each time. The roots are 4 and 5 each time, because of the reset. `YES YES YES`. Correct.

**Empty sets:** the array has length 0, no loop runs, `YES`. The set {1} in between finds 5 and 5, `NO`. The output is `YES NO YES`, as I assumed.

**A tree in mixed order:** {3, 1, 2} is sorted to 2, 3, 1. The names are 2 3, 3 4 and 1 4, one per weight. `YES`. Correct.

**The largest inputs:** 200,000 sets with one edge each cost one small check each. One set with 99,999 edges of equal weight that form a line gives `YES`.

**Official tests:** CSES has 9 tests for this problem. Four of them are stored with this site, and all programs on this page pass them. I also compared them with a list of all spanning trees for 700 small random graphs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | One tree for the whole set, empty sets, the odd example |
| First idea and its cost | 3 min | Force the set, one run per set, 6 · 10^10 steps |
| Find the condition | 7 min | Triangle, boxes of lighter edges, no cycle per weight |
| Prove it | 8 min | Kruskal prefers the set; one swap for the other direction |
| From sweep to names | 5 min | What does a check read? Two roots per edge |
| Code | 9 min | Rename, merge, check, reset |
| Trace | 3 min | Example 1, the last set |
| Challenges and follow-ups | 5 min | Independence of the weights, reset |

**Where the time should go:** into the condition and the reason why weights are independent. If you have that, there are several ways to write the program.

**If you get stuck:**

1. Solve it for a triangle, and for a triangle whose corners are groups of nodes. The second one is the general case.
2. Ask the question for one edge first, as in [[cses-mst-edge-check|MST Edge Check]]. Then ask what can go wrong between two edges that are fine alone.
3. If renaming doesn't come to your mind, write the sweep with undo. It has the same running time.

## 9. Interviewer challenges

### About the condition

#### Each edge of the set can be in some minimum spanning tree. Isn't that enough?

**What they are testing:** whether you see the step from single edges to sets.

**How to reason:** look for the smallest case where edges compete with each other.

**What I say:** "No. Take a triangle with three equal weights. Each edge is in some minimum spanning tree, and even any two of them together. But all three form a cycle, so no tree contains them. If I check only single edges, I print `YES` there. In the CSES example, the last set {5, 6} would also become `YES`."

**Nuance:** checking all pairs isn't enough either, as the triangle shows. The conflict is a cycle, and a cycle can have any length.

#### Why may you check each weight without looking at the others?

**What they are testing:** the heart of the proof.

**How to reason:** ask what a choice at a smaller weight can change for a larger one.

**What I say:** "At weight w, only the components matter. When all lighter edges have been handled, two nodes are in the same component exactly if lighter edges connect them. That's a fact about the graph. It doesn't depend on which lighter edges were taken, because an edge is skipped only if its ends are connected already. So a choice at weight 2 can't make anything better or worse at weight 3."

**Nuance:** this is also why all minimum spanning trees of a graph have the same number of edges of each weight. That number is how many merges the weight makes.

#### The set has no cycle in the graph. How can it still fail?

**What they are testing:** whether you check the right graph.

**How to reason:** find an edge that closes a cycle only together with lighter edges.

**What I say:** "The set {1} in the first example is one edge, so there's no cycle in it. But lighter edges connect its ends over 3 and 4. A minimum tree would swap the edge for one of them. So I look for cycles between the components, not between the nodes. If I only looked for cycles in the set itself, both examples would print `YES` everywhere."

**Nuance:** the other direction is safe. A cycle in the set itself always shows up in the check, at its largest weight: the lighter edges of the cycle lie inside of components, and what is left is a cycle between them.

### About the code

#### Do you really have to separate the weights inside a set, and reset after each one?

**What they are testing:** whether you can simplify without breaking the proof.

**How to reason:** ask whether names from different weights can form a false cycle together.

**What I say:** "The proof is easiest with separate weights, so I write it that way. But one check over the whole set is enough, even without sorting it. Suppose the names of all edges form a cycle, and w is the largest weight in it. A piece of the cycle with smaller weights stays inside one component of level w. That component has only one name at level w, so the piece would start and end at the same name. In a simple cycle that can't happen, unless the piece is empty. So all edges of the cycle have weight w, and it's a real conflict."

**Nuance:** I ran this shorter version against all tests of this page, and it passes. It saves the sort of each set. But it needs this extra argument, and you should only use it if you can give it.

## 10. Follow-up questions the interviewer might ask

**"The sets arrive one by one, and each must be answered at once."**
Approach 4 does that already. The preparation needs only the graph. A set with k edges takes O(k log k) for the sort plus the `find` calls. Approach 3 can't do it, because it sorts all questions first.

**"If the answer is YES, print such a tree."**
Run Kruskal's algorithm with the edges of the set first within each weight. In the sort key, one extra bit between weight and edge number does that. O(m log m) time and O(n + m) space per set. The output has n − 1 edges, so this can't be done quickly for many sets.

**"If the answer is NO: how many edges must leave the set at least?"**
Count the edges that find equal roots in `trial`. For each weight, the edges that connect something form a largest possible choice without a cycle, no matter in which order they come. And the weights are independent. So the counter is the minimum. The time doesn't change.

**"What is the cost of the cheapest tree that contains the set?"**
Take one minimum spanning tree, and run Kruskal's algorithm with the set first, and then only the n − 1 tree edges in sorted order. Edges outside of both are never needed. O((n + k) · log n) per set. For a single edge there is a faster way with the heaviest edge on a path, see [[cses-mst-edge-cost|MST Edge Cost]].

**"Edges are added to a set one after the other, and I want the answer each time."**
Keep one union-find per set and connect the names of the new edge. By the argument in the last challenge, all weights can share it. The first conflict makes the set impossible for good. With names stored in a hash map, a set with k edges needs O(k) space, and each new edge costs O(log k) expected.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only single edges.** Example 1 then prints `YES NO YES YES`, and the triangle with equal weights prints `YES` (verified). The right last answer is `NO` in both.
- **Looking for cycles only in the set.** Both examples then print `YES` for every set (verified). The lighter edges of the graph must be merged first.
- **Merging equal weights too.** If the components at weight w already contain the edges of weight w, every edge is inside of a component. Every set of both examples gets `NO` (verified).
- **Trusting the total "at most m" for an array.** The example of the statement has 8 edges in its sets and m = 6. An array with m entries gives an `ArrayIndexOutOfBoundsException` there (verified).

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Forgetting the reset
> Without the reset in `trial`, a set sees the edges of the sets before it. Example 1 prints `YES NO NO NO` instead of `YES NO YES NO`. The set {2, 6} fails because edge 2 was connected by the first set already.

> [!MISTAKE] Undoing in a union-find that shortens paths
> In Approach 3 with path shortening, `parent` changes in places that the undo list doesn't know. Take the edges `4 1 2`, `2 3 2`, `1 2 4`, `3 4 4` and the sets {1, 4, 3} and {4}. The program prints `NO NO` instead of `NO YES`.

- **Undoing in the wrong order.** The parents come out right, but the sizes don't. With the edges `4 5 1`, `5 6 1`, `1 2 2`, `2 6 2`, `3 6 9`, `4 6 9` and the set {3, 4}, the root 5 has the size 4 afterwards instead of 3. The answers stay right, but the sizes no longer keep the paths short.
- **Creating `trial` for each set.** That is n steps per set. With 200,000 sets of one edge it is 2 · 10^10 steps.
- **Weight, set and edge in one `long`.** They need 66 bits. Use the level instead of the weight, as in Approach 3.
- **Reading line by line.** If a set is empty, its second line is empty or may be missing. Reading number by number avoids the question.

## 12. Pattern recognition

**The pattern:** many small questions on top of one structure that grows. Sort by the threshold, find out what a question really reads, and store exactly that.

**Signals in the problem statement:**

- "Can all of these be in one optimal solution?", for many sets.
- The sizes of all sets together are bounded. So each set may cost its own size, but not n.
- Equal values create the choice, and different values decide themselves.
- A set can fail although each of its elements is fine. Look for cycles.

**Related problems in this list:**

- [[cses-mst-edge-check|MST Edge Check]]: the same question for single edges. A good first step.
- [[cses-mst-edge-cost|MST Edge Cost]]: how much a single edge costs extra.
- [[cses-road-reparation|Road Reparation]]: Kruskal's algorithm and its proof.
- [[nc-find-critical-pseudo-edges-mst|Find Critical and Pseudo-Critical Edges]]: which edges are in all, some or no minimum spanning trees.
- [[nc-redundant-connection|Redundant Connection]]: find the edge that closes a cycle.
- [[cses-dynamic-connectivity|Dynamic Connectivity]]: a union-find that must undo, for real.

**Takeaway:** for each weight, the lighter edges have already decided who belongs together. Give these groups names, and the rest is a cycle check.

## 13. 60-second revision card

**Key insight:** a set fits into one minimum spanning tree exactly if, for each weight, its edges of this weight form no cycle between the components of the strictly lighter edges.

**Invariant:** each edge stores the roots of its ends from the moment before its own weight was merged. Between two checks, `trial` has every node alone.

**Complexity:** O(m log m + K log K) time for K edges in all sets, O(n + m) space.

**Code skeleton:**

```java title="MST Edge Set Check"
import java.io.*;
import java.util.*;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), q = next(in);
        int[] a = new int[m], b = new int[m], w = new int[m];
        long[] keys = new long[m];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            w[i] = next(in);
            keys[i] = (long) w[i] << 18 | i;           // sorts by weight, remembers the edge
        }
        Arrays.sort(keys);
        int[] parent = new int[n + 1], trial = new int[n + 1];
        for (int v = 1; v <= n; v++) parent[v] = trial[v] = v;
        for (int from = 0, to; from < m; from = to) {
            for (to = from; to < m && keys[to] >> 18 == keys[from] >> 18; to++) {
                int e = (int) (keys[to] & (1 << 18) - 1);
                a[e] = find(parent, a[e]);             // the component made of lighter edges
                b[e] = find(parent, b[e]);
            }
            for (int i = from; i < to; i++) {
                int e = (int) (keys[i] & (1 << 18) - 1);
                parent[find(parent, a[e])] = find(parent, b[e]);
            }
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            long[] set = new long[next(in)];
            for (int i = 0; i < set.length; i++) {
                int e = next(in) - 1;
                set[i] = (long) w[e] << 18 | e;
            }
            Arrays.sort(set);
            boolean possible = true;
            for (int from = 0, to; from < set.length; from = to) {
                for (to = from; to < set.length && set[to] >> 18 == set[from] >> 18; to++) {
                    int e = (int) (set[to] & (1 << 18) - 1);
                    int x = find(trial, a[e]), y = find(trial, b[e]);
                    possible &= x != y;                // equal: a cycle
                    trial[x] = y;
                }
                for (int i = from; i < to; i++) {
                    int e = (int) (set[i] & (1 << 18) - 1);
                    trial[a[e]] = a[e];
                    trial[b[e]] = b[e];
                }
            }
            out.append(possible ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    static int find(int[] parent, int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Single edges can be fine while the set is not.
- Rename the whole weight first, then merge it.
- Reset only the names that you touched, but all of them.
- Don't size an array by the promised total.
- Undo works only without path shortening.

**What to say in one breath:** "For each weight, the edges of the set must not close a cycle between the components of the lighter edges. The components are the same for every set, so I store the two component roots of each edge once. Then each set needs a small union-find over these roots, and I reset what I touched."
