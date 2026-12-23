---
problemId: cses-cycle-finding
title: Cycle Finding
source: cses
sourceUrl: https://cses.fi/problemset/task/1197
difficulty: medium
patterns: [graphs, bellman-ford, cycle-detection]
relatedLessons: [a8-bellman-ford, a8-cycle-detection, a8-floyd-warshall, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A graph has n nodes and m edges. Each edge leads in one direction, from node a to node b, and has a length c, which may be negative. Look for a closed way along the edges, back to its start, whose lengths add up to less than 0. If there is one, print `YES` and then the nodes of one such way in the right order, with the first node again at the end. If there is none, print `NO`.

**Example 1** (the CSES example)

- Input: `4 5`, then the edges `1 2 1`, `2 4 1`, `3 1 1`, `4 1 -3`, `4 3 -2`.
- Output: `YES`, then `1 2 4 1`.
- Why: 1 + 1 − 3 = −1. The output `4 1 2 4` describes the same closed way and is right too.

**Example 2** (an extra example)

- Input: `5 5`, then the edges `2 1 4`, `2 3 1`, `3 4 2`, `4 2 -5`, `4 5 1`.
- Output: `YES`, then `3 4 2 3`.
- Why: 2 − 5 + 1 = −2. Nodes 1 and 5 are not on any closed way, because no edge leaves them.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2500 and 1 ≤ m ≤ 5000.
- 1 ≤ a, b ≤ n, and −10^9 ≤ c ≤ 10^9.
- If there are several such ways, you can print any of them.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Do it in two steps: first only `YES` or `NO`, then the nodes.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw both examples and find the closed ways by hand.
3. In Example 2, node 1 leads nowhere. What does that mean for a program that starts in node 1?
4. Say how you know that a way you print really has a negative sum.
5. Write the code. Test it with `3 3` / `1 2 1` / `2 3 -3` / `3 1 2`, where the sum is exactly 0.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Give each node a number: the length of the shortest way you know that ends there. What happens to these numbers if you can go round a closed way with a negative sum?

> [!HINT] Hint 2: the kind of tool you need
> Go through all edges again and again, and shorten the numbers where an edge allows it. Without a negative closed way, this comes to rest after a known number of rounds. Think about the start values too: the closed way may be anywhere in the graph.

> [!HINT] Hint 3: almost the whole plan
> Start with 0 for every node. Do n rounds over all edges, and store for each node the node before it. If a round changes nothing, print `NO`. If round n still changes some node x, go back n steps from x along the stored nodes. Now you stand on the closed way. Go round it once and print it in reverse order.

**Check yourself before revealing the walkthrough**

- [ ] My way starts and ends with the same node, and every step is an edge in the right direction
- [ ] In Example 2, neither node 1 nor node 5 is printed
- [ ] It prints `NO` when the smallest sum is exactly 0
- [ ] It finds a closed way that node 1 cannot reach
- [ ] It works for an edge from a node to itself, such as `1 1` / `1 1 -1`

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get a directed graph with lengths, and I look for a closed way with a negative sum. Any of them is fine?

**Interviewer:** Any of them.

**Me:** Must it be reachable from node 1?

**Interviewer:** No. The problem names no start node. It can be anywhere.

**Me:** Good to know. Is a sum of exactly 0 negative?

**Interviewer:** No. It must be below 0.

**Me:** Can an edge lead from a node to itself? Then a single edge with a negative length would be an answer, like `1 1`.

**Interviewer:** Yes, that can happen.

**Me:** And if there are several edges from a to b with different lengths? I only print nodes, so you don't see which edge I mean.

**Interviewer:** Then the cheapest one counts.

**Me:** May my closed way pass through the same node twice in the middle?

**Interviewer:** What do you think?

**Me:** I'd rather avoid it. Suppose a way goes 1, 2, 3, 1, 4, 5, 1. Then it consists of two smaller circles that meet in node 1. If the whole sum is negative, at least one of the two sums is negative. So I can always print a circle in which only the start repeats. That is what people usually call a cycle.

**Interviewer:** Fine. Do that.

```mermaid title="Example 2: the numbers on the arrows are lengths"
flowchart LR
    B((2)) -->|4| A((1))
    B -->|1| C((3))
    C -->|2| D((4))
    D -->|"-5"| B
    D -->|1| E((5))
```

**Me:** The circle 2, 3, 4 has the sum 1 + 2 − 5 = −2. Node 1 and node 5 only hang on it. If I started a search in node 1, I would see nothing at all.

Nodes and directed edges form a **directed graph**, see [[a8-graph-representation|Graph Representation]]. A closed way without inner repeats is a **simple cycle**. With a sum below 0 it is a **negative cycle**.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2500, m ≤ 5000 | n · m is 12.5 million, which is fine. n² · m is 3 · 10^10, which is not. |
| −10^9 ≤ c ≤ 10^9 | An `int` is too small for sums. |
| 1 ≤ a, b ≤ n | An edge from a node to itself is possible. |
| Any negative cycle is accepted | I stop at the first one. |
| No start node is given | The method must find a cycle in every part of the graph. |
| Time limit 1 s | I can't start a full search from every node. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A sum of 0 is not negative | I compare with `<`, never with `<=`. |
| The first node is printed again at the end | A cycle over k nodes gives k + 1 numbers. |
| Of several edges a → b, the cheapest counts | I can keep all of them. The shorter one wins by itself. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I print a simple cycle | The statement only says "cycle". A simple one is right under every reading. |

### Edge cases I will keep in mind

- A sum of exactly 0: `3 3` / `1 2 1` / `2 3 -3` / `3 1 2`, answer `NO`.
- An edge from a node to itself: `1 1` / `1 1 -1` gives `YES` and `1 1`; with the length 0 the answer is `NO`.
- A cycle that node 1 cannot reach: `4 3` / `1 2 1` / `3 4 1` / `4 3 -2`.
- Several edges between the same nodes: `2 3` / `1 2 5` / `1 2 1` / `2 1 -2`. Only the cheaper edge makes the sum negative.
- Negative edges without a cycle, in a bad order: `3 2` / `2 3 -1` / `1 2 -1`, answer `NO`.
- Two circles that share a node: `5 6` / `1 2 1` / `2 3 1` / `3 1 1` / `1 4 -2` / `4 5 -2` / `5 1 0`.
- Large numbers: `3 3` with three edges of −10^9 in a circle.

## 4. Think out loud: from first idea to best solution

> "Finding any cycle is easy with a depth-first search, as in [[cses-round-trip-ii|Round Trip II]]. But that finds some cycle, and its sum may be positive. A node can be done for one path and still be needed for another one. So the three states don't help here. I need a method that looks at lengths."

### Approach 1: Try all paths (too slow)

#### What I say out loud

> "I take a start node s and follow the edges in all possible ways. I keep the current path and its length. If an edge leads back to s and the total is below 0, I print the path. When I'm stuck, I take the last node back and try another edge. To save some work, s is the smallest node of the cycle, so I only visit larger nodes."

#### Intuition

A simple cycle has a smallest node. If I start there, I can walk around the cycle and only meet larger nodes on the way. So trying every node as the smallest one finds every simple cycle exactly once.

This is **backtracking**: extend the path, look further, and undo the last step.

#### Algorithm

1. For each node s, start a path with s and the length 0.
2. For each edge from the last node u to v with the length c:
   - v is s, and the length plus c is below 0: print the path and s, and stop.
   - v is larger than s and not on the path: put v on the path and go on from there.
3. If nothing was found from u, take u off the path.
4. If no s works, print `NO`.

#### Why it is correct

- **Only valid cycles:** every step is an edge, no node is twice on the path, and the sum is checked before printing.
- **Misses none:** if a negative closed way exists, then a negative simple cycle exists. Cut the closed way at a repeated node into two closed ways. Their sums add up to a negative number, so one of them is negative. Go on with that one until nothing repeats. This simple cycle has a smallest node s, and the search from s tries all paths over larger nodes. So it also tries this one.

#### Dry run

Example 2.

```text
s = 1:  [1]            no edge leaves node 1, take it back
s = 2:  [2]            2 -> 1 is skipped, 1 is smaller than 2
        [2, 3]         length 1
        [2, 3, 4]      length 3
        4 -> 2         back at s, 3 - 5 = -2 is below 0: found
```

| Step | Path | Length | What happens |
|---|---|---|---|
| 1 | 1 | 0 | no edges: undo node 1 |
| 2 | 2 | 0 | the edge to node 1 is not allowed for s = 2 |
| 3 | 2 3 | 1 | 3 is new, go there |
| 4 | 2 3 4 | 3 | 4 is new, go there |
| 5 | 2 3 4 | 3 − 5 = −2 | the edge leads back to 2 and the sum is negative |

It prints `YES` and `2 3 4 2`. Notice the undo in step 1. In a graph with many ways, most of the work is of this kind.

#### Java code

```java title="Approach 1: try all paths (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static List<List<int[]>> out = new ArrayList<>();       // out.get(a) holds {b, c}
    static boolean[] onPath;
    static List<Integer> path = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        out = new ArrayList<>();
        for (int i = 0; i <= n; i++) out.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            out.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }
        onPath = new boolean[n + 1];
        path = new ArrayList<>();
        for (int s = 1; s <= n; s++) {
            if (extend(s, s, 0)) {
                StringBuilder answer = new StringBuilder("YES\n");
                for (int v : path) answer.append(v).append(' ');
                System.out.println(answer.append(s));
                return;
            }
        }
        System.out.println("NO");
    }

    /** The path goes from s to u and has this length. True if it can be closed to a negative cycle. */
    static boolean extend(int s, int u, long length) {
        path.add(u);
        onPath[u] = true;
        for (int[] e : out.get(u)) {
            int v = e[0];
            if (v == s && length + e[1] < 0) return true;   // closed, and negative
            if (v > s && !onPath[v] && extend(s, v, length + e[1])) return true;
        }
        onPath[u] = false;                                  // take u back and try something else
        path.remove(path.size() - 1);
        return false;
    }
}
```

#### Time complexity

**Exponential.** With an edge between every two nodes in both directions and no negative cycle, I counted 415 calls for 6 nodes, 16,072 for 8 nodes, and 1,112,083 for 10 nodes. Even if all edges lead from smaller to larger nodes, so that no cycle exists, there are 2^n − 1 paths: 1,048,575 calls for 20 nodes.

#### Space complexity

**O(n + m)** for the lists, the path and the marks. The recursion is as deep as the path, up to n calls.

#### The bridge to the next approach

> "The same node is reached by many paths, and I go on from it again for each of them. Do I need all of them? If I look for a small sum, then a shorter way to a node is always at least as good for what comes next. So I'd like to keep one number per node, the shortest length known.
>
> That's a shortest path computation. With negative edges, Dijkstra's algorithm is out, and Bellman-Ford is the tool. And it has the feature that I need: if there is a negative cycle, the distances never come to rest."

### Approach 2: Bellman-Ford from every node (too slow)

#### What I say out loud

> "I choose a start s with the distance 0. All other nodes are not reached. In each round, I go through all edges and shorten distances where possible. A shortest way without a repeated node has at most n − 1 edges. So without a negative cycle, round n changes nothing. If it does change something, I have found a negative cycle that s can reach. I don't know which s is right, so I try all of them."

#### Intuition

The page on [[cses-high-score|High Score]] explains **Bellman-Ford** from the beginning, for the largest sum. The lesson [[a8-bellman-ford|Bellman-Ford]] does it for the smallest sum, as here. The short version: after round k, each distance is at most the length of the shortest way from s with at most k edges.

New on this page is the question *where* the cycle is. For that, each node stores its **parent**: the node from which it got its current distance.

```text
round n improved node 5.         5 got its value from 4
                                 4 got its value from 3
parent:  5 -> 4 -> 3 -> 2 -> 4   3 got its value from 2
              ^         |        2 got its value from 4
              +---------+
```

Notice that node 5 is not on the cycle. It gets shorter all the time only because the cycle in front of it does. So I must not print a cycle "through 5". I have to go back along the parents first, until I am on the cycle for sure.

#### Algorithm

1. For each s: set the distance of s to 0, and all others to infinity.
2. Do up to n rounds. In each one, go through all edges a → b with the length c. If a is reached and `dist[a] + c < dist[b]`, store the new distance, set `parent[b] = a`, and remember b as x.
3. If a round changes nothing, this s reaches no negative cycle. Take the next s.
4. If round n changes a node x, go n steps back along the parents. Then collect nodes until the same node appears again, and print them from back to front.
5. If no s finds anything, print `NO`.

#### Why it is correct

- **`NO` is right:** let there be a negative cycle, and take s on it. Then all its nodes are reached after at most n − 1 rounds. If round n changed nothing, every edge a → b of the cycle would satisfy `dist[b] <= dist[a] + c`. Add this up around the cycle: the distances cancel, and what is left says that the sum is at least 0. That is wrong for a negative cycle.
- **`YES` is right:** without a negative cycle, a shortest way needs at most n − 1 edges, and round n is quiet.
- **Why n steps back lead onto the cycle, and why its sum is negative,** is shown in Approach 3. The argument is the same.

#### Dry run

Example 2. "–" means not reached.

| s | Round | Distances of nodes 1 to 5 | Last changed node x |
|---|---|---|---|
| 1 | 1 | 0, –, –, –, – | none: this start finds nothing |
| 2 | 1 | 4, −2, 1, 3, 4 | 5 |
| 2 | 2 | 2, −4, −1, 1, 2 | 5 |
| 2 | 3 | 0, −6, −3, −1, 0 | 5 |
| 2 | 4 | −2, −8, −5, −3, −2 | 5 |
| 2 | 5 | −4, −10, −7, −5, −4 | 5: this is round n, so there is a cycle |

Every number shrinks by 2 per round. That is the sum of the cycle. Five steps back from node 5 are 4, 3, 2, 4, 3. The cycle through 3 is `3 4 2 3`.

#### Java code

```java title="Approach 2: Bellman-Ford from every node (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long INF = Long.MAX_VALUE;                 // node not reached so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[m], b = new int[m], c = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
            c[i] = Integer.parseInt(st.nextToken());
        }
        int[] parent = new int[n + 1];
        for (int s = 1; s <= n; s++) {
            int x = searchFrom(s, n, a, b, c, parent);
            if (x != 0) {
                System.out.println("YES\n" + cycleBehind(x, n, parent));
                return;
            }
        }
        System.out.println("NO");
    }

    /** Runs n rounds from s. Returns a node that improved in round n, or 0 if there is none. */
    static int searchFrom(int s, int n, int[] a, int[] b, int[] c, int[] parent) {
        long[] dist = new long[n + 1];
        Arrays.fill(dist, INF);
        dist[s] = 0;
        int x = 0;
        for (int round = 1; round <= n; round++) {
            x = 0;
            for (int i = 0; i < a.length; i++) {
                if (dist[a[i]] != INF && dist[a[i]] + c[i] < dist[b[i]]) {
                    dist[b[i]] = dist[a[i]] + c[i];
                    parent[b[i]] = a[i];
                    x = b[i];
                }
            }
            if (x == 0) return 0;
        }
        return x;
    }

    /** Goes n steps back from x, which ends on the cycle, and then once around it. */
    static String cycleBehind(int x, int n, int[] parent) {
        for (int i = 0; i < n; i++) x = parent[x];
        String cycle = "" + x;
        for (int v = parent[x]; v != x; v = parent[v]) cycle = v + " " + cycle;
        return x + " " + cycle;
    }
}
```

#### Time complexity

**O(n² · m) in the worst case**: n starts, n rounds for each, m edges per round.

For a line of nodes, listed from the last edge to the first, I counted the looks at edges: 499,950 for n = 100, 3,999,900 for n = 200, and 31,999,800 for n = 400. Doubling n makes it eight times as much. For n = 2,500 and m = 5,000 this can reach the order of 10^10. By the rough guide of 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n + m)**: three arrays for the edges, the distances and the parents.

#### The bridge to the next approach

> "All n runs do the same thing. They only differ in the start values: one node has 0, the others have infinity. The start 1 found nothing, since node 1 can't reach the cycle. So what I really want is a start that can reach everything.
>
> I could add a new node 0 with an edge of length 0 to every node. From there, every cycle can be reached. And this new node creates no new cycle, because no edge leads into it. After its edges have been used once, every node has the distance 0. So I don't even need the new node. I start with 0 everywhere."

### Approach 3: One Bellman-Ford run with all distances 0 (recommended)

#### What I say out loud

> "Every node starts with the distance 0. That means: a way may start anywhere. The distance of v is then the shortest length of any way that ends in v, or 0 for the empty way. Without a negative cycle, such a way needs at most n − 1 edges, so round n is quiet. If round n still changes a node x, I go n steps back along the parents. Then I'm on the cycle, I walk around it once, and I print it in reverse order."

#### Intuition

**Why is it allowed to start with 0 everywhere?** I am not asked for distances from one node. I only use the numbers as an alarm. For the alarm I need two things:

1. If there is no negative cycle, the numbers must come to rest.
2. If there is one, they must not come to rest, wherever it is.

Both are true for the start values 0, as shown below. In fact, they are true for any finite start values as far as "ever comes to rest" is concerned. The value 0 gives the simple limit of n − 1 rounds.

```mermaid title="Zero everywhere is the same as one extra start node 0"
flowchart LR
    S((0)) -->|0| A((1))
    S -->|0| B((2))
    S -->|0| C((3))
    S -->|0| D((4))
    S -->|0| E((5))
```

Notice that no arrow leads back into node 0. So it lies on no cycle, and it cannot turn a `NO` into a `YES`.

#### Algorithm

1. Set all distances to 0.
2. Do up to n rounds. Set x = 0 (no node) at the start of each round. For each edge a → b with the length c: if `dist[a] + c < dist[b]`, store it, set `parent[b] = a` and x = b.
3. If x is still 0 after a round, print `NO` and stop.
4. After round n: replace x by its parent, n times.
5. Put x into a list. Follow the parents from x and put each node in front of the list, until x comes again. Put x in front too.
6. Print `YES` and the list.

#### Why it is correct

**1. `NO` is right.** After a quiet round, `dist[b] <= dist[a] + c` holds for every edge. Around any cycle, this adds up to "0 ≤ sum of the cycle". So no cycle is negative, wherever it is.

**2. `YES` is right.** Let there be no negative cycle. Every distance is the length of a real way that ends in this node, with any start. After round k, it is at most the length of the shortest one with at most k edges. If a way repeats a node, I can cut out a circle, and the way gets no longer. So the shortest way has at most n − 1 edges, and after round n − 1 no distance can shrink any more. Round n is quiet.

**3. n steps back are always possible.** Say that a node "has round r" if its last change was in round r. Let p be the parent of v, and let v have round r. Then p has at least round r − 1. Why? If p had not changed since round r − 2, then the edge p → v would have been used with the same value in round r − 1 already, and it could not have improved v in round r. So the rounds along the parents go down by at most 1 per step: x has round n, its parent at least n − 1, and so on. The nodes after 0, 1, …, n − 1 steps have at least the rounds n, n − 1, …, 1. All of them have changed at some time, so all of them have a parent.

**4. After n steps, I stand on a cycle.** Going back n steps from x visits n + 1 nodes, counting x. There are only n different ones. So a node repeats, and from its first visit on, I go round in a circle, because each node has only one parent.

**5. This cycle is negative.** At the moment when `parent[v] = p` is set, `dist[v]` equals `dist[p] + c`. Later, `dist[p]` can only shrink. So `dist[v] >= dist[p] + c` holds as long as p is the parent. Now look at the moment when the last edge p → v of the circle was set. Right before it, `dist[v]` was strictly larger than `dist[p] + c`. For all other edges of the circle we have "larger or equal". Add up all of them: the distances cancel, and 0 is strictly larger than the sum.

**6. It is simple.** I stop at the first repeat of x, and each node has one parent. So no other node can appear twice.

**The 30-second version to say to the interviewer:**

> "With 0 everywhere, a way can start at any node. Without a negative cycle, the shortest way that ends in a node has at most n minus 1 edges, so round n is quiet. With one, no round is ever quiet, because the inequalities around the cycle would add up to a contradiction. The parents always lead back at least n steps from a node that changed in round n. So some node repeats, and that circle of parents is a negative cycle."

#### Dry run

Example 2. The edges are used in the order of the input: 2 → 1 (4), 2 → 3 (1), 3 → 4 (2), 4 → 2 (−5), 4 → 5 (1).

| Round | Improvements, in order | Distances of nodes 1 to 5 | x |
|---|---|---|---|
| 1 | 4 → 2 gives −5 | 0, −5, 0, 0, 0 | 2 |
| 2 | 1 gets −1, 3 gets −4, 4 gets −2, 2 gets −7, 5 gets −1 | −1, −7, −4, −2, −1 | 5 |
| 3 | the same nodes, 2 less each | −3, −9, −6, −4, −3 | 5 |
| 4 | the same nodes, 2 less each | −5, −11, −8, −6, −5 | 5 |
| 5 | the same nodes, 2 less each | −7, −13, −10, −8, −7 | 5 |

The parents of the nodes 1 to 5 are 2, 4, 2, 3, 4. Now go back from x = 5:

| Step | Node | What it means |
|---|---|---|
| start | 5 | changed in round 5, but it is not on the cycle |
| 1 | 4 | parent of 5 |
| 2 | 3 | parent of 4 |
| 3 | 2 | parent of 3 |
| 4 | 4 | parent of 2; a node repeats, as promised |
| 5 | 3 | n steps are done, so this node is on the cycle |

From 3, the parents are 2, then 4, then 3 again. In front of each other, this gives `3 4 2 3`. The program does not check whether step 4 was a repeat. It does not need to know that.

#### Java code

```java title="Approach 3: one Bellman-Ford run with all distances 0 (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[m], b = new int[m], c = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
            c[i] = Integer.parseInt(st.nextToken());
        }

        long[] dist = new long[n + 1];                      // all 0: a path may start at any node
        int[] parent = new int[n + 1];
        int x = 0;
        for (int round = 1; round <= n; round++) {
            x = 0;                                          // the last node improved in this round
            for (int i = 0; i < m; i++) {
                if (dist[a[i]] + c[i] < dist[b[i]]) {
                    dist[b[i]] = dist[a[i]] + c[i];
                    parent[b[i]] = a[i];
                    x = b[i];
                }
            }
            if (x == 0) {                                   // a quiet round: no negative cycle
                System.out.println("NO");
                return;
            }
        }

        for (int i = 0; i < n; i++) x = parent[x];          // now x is on the cycle for sure
        ArrayDeque<Integer> cycle = new ArrayDeque<>();
        cycle.addFirst(x);
        for (int v = parent[x]; v != x; v = parent[v]) cycle.addFirst(v);
        cycle.addFirst(x);

        StringBuilder out = new StringBuilder("YES\n");
        for (int v : cycle) out.append(v).append(' ');
        System.out.println(out);
    }
}
```

**How small can the numbers get?** In this problem we let a negative cycle run on purpose, so this needs care. One improvement lowers the smallest distance by at most 10^9. There are at most n rounds with m edges each. So no distance goes below −n · m · 10^9 = −1.25 · 10^16. This is no exaggeration: with 5,000 edges `1 1 -1000000000` and n = 2,500, I got exactly −12,500,000,000,000,000. A `long` goes down to about −9.2 · 10^18, so there is room. An `int` fails after three edges.

There is no infinity in this version, so nothing can go wrong with "infinity plus c".

#### Time complexity

**O(n · m).** At most n rounds with m looks each, which is 12.5 million for the largest input. The line in backward order with 5,000 edges really needs all of them: I counted 12,500,000. Going back takes n steps, and collecting the cycle at most n more. That is far below one second by the rough guide.

#### Space complexity

**O(n + m)**: three arrays for the edges, two arrays with n + 1 entries, and the cycle with at most n + 1 nodes. There is no recursion.

## 5. Comparison table

n = nodes, m = edges. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all paths | exponential | exponential | O(n + m) |
| 2. Bellman-Ford from every node | O(n² · m) | O(n² · m), the order of 10^10 looks | O(n + m) |
| 3. One run with all distances 0 | O(n · m) | O(n · m), 12.5 million looks | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all paths | The output is checked by construction | Only for about 10 to 20 nodes | To check a faster program on small graphs |
| 2. Bellman-Ford from every node | Tells which start nodes reach a negative cycle | n runs that repeat each other | If the question is about one given start: then take one of its runs |
| 3. One run with all distances 0 | One run finds a cycle anywhere; no infinity | The distances themselves mean little | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Compared with a normal Bellman-Ford, it even has one check less.

**Is it optimal?** O(n · m) is the standard bound for this problem, and it fits the limits easily. Faster methods exist in research papers for special cases. In an interview, nobody expects them. A lower bound is Ω(n + m) for the answer `NO`, because in the worst case each edge could be the one that makes a cycle negative.

**When another one is better in practice:** if n is small, about 400 or less, and all pairs of distances are needed anyway, [[a8-floyd-warshall|Floyd-Warshall]] shows a negative cycle as a negative number on the diagonal. For n = 2,500 it needs 1.6 · 10^10 steps.

**Where to stop:** when the printed cycle is right on Example 2, where x is not on it. If there is time, mention the early check for a loop of parents (see section 9).

## 7. Interview script: code it and test it

### What I say while coding

> "All distances start at 0. Java does this for me in a new array. I write a comment, because it's a decision and not an accident."

> "I use `long`. The numbers can go down to about −10^16 before I stop."

> "x is set back to 0 in every round. After the loop it holds a node that changed in the last round, not in some earlier one."

> "Now n steps back. I don't check whether I'm on the cycle already. After n steps I am, and extra steps only move me around the cycle."

> "The parents lead backwards, against the edges. So I add each node at the front. Then the order is right."

### Testing out loud

**Example 1 (normal case):** after four rounds x is 3. Node 3 only hangs on the cycle: its parent is 4. Four steps back are 4, 2, 1, 4. The cycle through 4 is `4 1 2 4`, with −3 + 1 + 1 = −1. Correct, and the statement shows the same cycle with another start.

**A sum of exactly 0:** `3 3` / `1 2 1` / `2 3 -3` / `3 1 2`. Round 1 gives 3 the distance −3 and 1 the distance −1. In round 2, the edge 1 → 2 offers 0, which is not better. The round is quiet: `NO`. Correct.

**An edge to itself:** `1 1` / `1 1 -1`. n is 1, so there is one round. It improves node 1, and the parent of 1 is 1. It prints `YES` and `1 1`. With the length 0, nothing improves: `NO`. Correct.

**A cycle that node 1 cannot reach:** `4 3` / `1 2 1` / `3 4 1` / `4 3 -2`. In round 1, node 3 gets −2. All four rounds change something. It prints `3 4 3`. Correct.

**Several edges:** `2 3` / `1 2 5` / `1 2 1` / `2 1 -2`. Round 1 gives node 1 the distance −2. In round 2, node 2 is offered 3 and then −1, and takes −1. It prints `1 2 1`, with 1 − 2 = −1. Correct.

**Negative edges without a cycle:** `3 2` / `2 3 -1` / `1 2 -1`. Round 1 gives both 2 and 3 the distance −1. Round 2 gives 3 the distance −2. Round 3 is quiet: `NO`. Here the last change is in round n − 1, so round n is really needed as the test. Correct.

**Two circles that share a node:** the edges are `1 2 1`, `2 3 1`, `3 1 1` with the sum 3, and `1 4 -2`, `4 5 -2`, `5 1 0` with the sum −4. The program prints only the second circle: `4 5 1 4`. Correct.

**Large numbers:** three edges of −10^9 in a circle. After three rounds, the smallest distance is −9 · 10^9, which fits into a `long`. It prints `1 2 3 1`. Correct.

**Official tests:** all three programs give a valid answer for the 12 CSES tests stored with this site, which are small ones. My own largest tests have 2,500 nodes and 5,000 edges: a line in backward order, one ring through all nodes with the sum 0 and then with the sum −1, a long way into a small cycle, the edges with the fastest shrinking numbers, and random edges without a cycle. For these I only ran Approach 3. Approach 2 got the same shapes with 100 nodes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Anywhere in the graph, below 0, simple cycle |
| Naive idea | 3 min | All paths, and why it repeats work |
| YES or NO | 9 min | Rounds, all distances 0, round n as the test |
| Finding the cycle | 6 min | Parents, n steps back, reverse order |
| Code | 10 min | One loop, two short walks |
| Trace and challenges | 11 min | Example 2, overflow, the proof of the n steps |
| Reserve | 2 min | |

**Where the time should go:** into finding the cycle. The yes or no part is standard. Most wrong programs fail when they print.

**If you get stuck:**

1. Solve yes or no from node 1 first. Then ask what is missing if the cycle is somewhere else.
2. If the printed way is wrong, write down the parent array for Example 2 and follow it with a finger.
3. If you can't prove the n steps, say what you know: x changed in the last round, so its value comes from a long chain. A chain with n steps must repeat a node.

## 9. Interviewer challenges

### About the start values

#### Why may you start with 0 everywhere? These are not real distances.

**What they are testing:** whether you know what the numbers mean, or only copy a recipe.

**How to reason:** say what each number stands for, then check the two directions of the alarm.

**What I say:** "The number of v is the length of the shortest way that ends in v and starts anywhere. The empty way has the length 0, so 0 is a correct start value. It's the same as adding a node with edges of length 0 to all others. No edge leads into this node, so it's on no cycle. If I start with infinity and only node 1 at 0, Example 2 gives `NO`, because node 1 can't reach the cycle."

**Nuance:** for [[cses-high-score|High Score]] this trick would be wrong. There the start is fixed, and a circle that room 1 can't reach must not count.

### About finding the cycle

#### Why do you go back n steps? You could follow the parents from x until x appears again.

**What they are testing:** the most common bug in this problem.

**How to reason:** find a node that changes in every round but is not on the cycle.

**What I say:** "x may not be on the cycle. In Example 2, x is node 5, which only hangs on the cycle. No node has 5 as its parent on the way back, so I would never see 5 again. I tried it: the loop never ends, and the list grows until the memory is full. After n steps back, I'm on the cycle for sure, since n + 1 nodes can't all be different."

**Nuance:** you can also mark visited nodes and stop at the first repeat. Then you must cut off the part before the cycle. If you forget that, you print `4 2 3 4 5` for Example 2, which is not closed.

#### Can the walk along the parents fall off, at a node without a parent?

**What they are testing:** whether you can defend the n steps.

**How to reason:** look at the round in which each node changed for the last time.

**What I say:** "No. If x changed in round n, its parent changed in round n − 1 or later. Otherwise the same offer would have come one round earlier. So each step back loses at most one round, and the first n nodes have all changed at least once. Every node that has changed has a parent."

**Nuance:** this needs all n rounds. If I stop after n − 1 rounds, it breaks: for `3 2` / `2 3 -1` / `1 2 -1`, that version prints `YES` and `0 0`.

### About the numbers and the limits

#### Can the distances overflow?

**What they are testing:** if you think about the numbers in the bad case, where they shrink without end.

**How to reason:** number of improvements times the largest change.

**What I say:** "They stay above −1.25 · 10^16. There are at most 2,500 rounds with 5,000 edges, and each improvement lowers the minimum by at most 10^9. That fits into a `long`. With `int` it goes wrong very early: for three edges of −10^9 in a circle, the values wrap around, and the program prints `NO`."

**Nuance:** Floyd-Warshall is more dangerous here. It adds two table entries to each other, so with negative cycles the values can grow exponentially.

#### Can you stop earlier if there is a negative cycle?

**What they are testing:** whether you see that n rounds are only the worst case.

**How to reason:** the proof says that every loop of parents is negative. So as soon as there is a loop, the work is done.

**What I say:** "Yes. After each round I can check whether the parents contain a loop, in O(n). If they do, this loop is a negative cycle. In Example 2, the loop is there after round 2. For 12 random graphs with 2,500 nodes, 5,000 edges and random lengths, it was there after round 1 or 2."

**Nuance:** the worst case stays O(n · m), and the check costs O(n) per round, which is O(n²) in total. For these limits I would leave it out.

## 10. Follow-up questions the interviewer might ask

**"Is there a negative cycle that node s can reach?"**
One run of Approach 2 for this s, with infinity for all other nodes. O(n · m) time, O(n + m) space.

**"Which nodes have no shortest distance from s?"**
Run n rounds from s, collect all nodes that change in round n, and mark everything that can be reached from them. O(n · m) time, O(n + m) space.

**"You get exchange rates. Can you make money by changing it in a circle?"**
A circle pays if the product of the rates is above 1. Use −log(rate) as the length. Then the product becomes a sum, and a profit becomes a negative cycle. For n currencies with all pairs, that is O(n³) time. Rounding errors need a small tolerance.

**"Find the cycle with the smallest average length per edge."**
This is the minimum mean cycle. Karp's algorithm solves it in O(n · m) time with a table of n + 1 rounds, so O(n²) space. See [[a8-floyd-warshall|Floyd-Warshall]].

**"Find the simple cycle with the smallest sum."**
Without negative cycles, it takes shortest paths between all pairs. With negative cycles, it is a hard problem: a method for it could find a Hamiltonian cycle. That is why the task here asks for any negative cycle.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting only from node 1.** Example 2 then gives `NO` (verified).
- **Finding any cycle with a depth-first search and checking its sum.** The first cycle may have a positive sum while another one is negative. After it, the nodes are "done" and never searched again.
- **Believing that the node that changed last is on the cycle.** In both examples it is not.
- **Accepting a sum of 0.** With `<=` in the comparison, a circle with the sum 0 never comes to rest.

### Implementation mistakes

> [!MISTAKE] Printing the nodes in the order of the parents
> The parents lead against the direction of the edges. Without reversing, Example 2 prints `3 2 4 3` (verified), but there is no edge from 3 to 2. The first line `YES` is still right, so a test that only looks at the first line does not notice it.

- **Skipping the n steps back.** The program runs until the memory is full on both examples (verified).
- **Only n − 1 rounds.** For `3 2` / `2 3 -1` / `1 2 -1` it prints `YES` and `0 0` (verified).
- **Not setting x back in each round.** Then x keeps an old value, and a quiet round after the first change is not noticed. The program goes looking for a cycle that does not exist.
- **Using `int`.** Three edges of −10^9 in a circle give `NO` (verified).
- **Forgetting the first node at the end.** The cycle has to be closed in the output.

## 12. Pattern recognition

**The pattern:** find a negative cycle with n rounds of Bellman-Ford, and read it from the parents.

**Signals in the problem statement:**

- Gains and losses along a way, and the question whether you can go round for ever.
- Arbitrage with currencies.
- Rules such as "x must be at least 3 later than y": they can be satisfied together exactly if a certain graph has no negative cycle.
- n · m is about 10^7.

**Related problems in this list:**

- [[cses-high-score|High Score]]: the same rounds, but with a fixed start and end, and only useful circles count.
- [[cses-round-trip-ii|Round Trip II]]: any directed cycle, without lengths. A depth-first search is enough.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: Bellman-Ford with a limited number of rounds.
- [[cses-shortest-routes-ii|Shortest Routes II]]: all pairs of distances with Floyd-Warshall.

**Takeaway:** the last node that changed only tells you that a cycle exists. Go back n steps, and you stand on it.

## 13. 60-second revision card

**Key insight:** if round n still shortens a distance, there is a negative cycle, and n steps back along the parents end on it.

**Invariant:** each distance is the length of a real way that ends in the node and starts anywhere. After round k, it is at most the length of the shortest one with k edges.

**Complexity:** O(n · m) time, O(n + m) space.

**Code skeleton:**

```java title="Cycle Finding with one Bellman-Ford run"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // use a faster reader for large inputs
        int n = in.nextInt(), m = in.nextInt();
        int[][] edges = new int[m][];
        for (int i = 0; i < m; i++) edges[i] = new int[] {in.nextInt(), in.nextInt(), in.nextInt()};
        in.close();

        long[] dist = new long[n + 1];                      // all 0
        int[] parent = new int[n + 1];
        int x = -1;
        for (int round = 1; round <= n && x != 0; round++) {
            x = 0;
            for (int[] e : edges) {
                if (dist[e[0]] + e[2] < dist[e[1]]) {
                    dist[e[1]] = dist[e[0]] + e[2];
                    parent[e[1]] = e[0];
                    x = e[1];
                }
            }
        }
        if (x == 0) {
            System.out.println("NO");
            return;
        }
        for (int i = 0; i < n; i++) x = parent[x];          // onto the cycle
        StringBuilder cycle = new StringBuilder().append(x);
        for (int v = parent[x]; v != x; v = parent[v]) cycle.insert(0, v + " ");
        System.out.println("YES\n" + x + " " + cycle);
    }
}
```

**Main traps:**

- All distances start at 0, not only one.
- n rounds, and x is set back in each round.
- n steps back before collecting.
- Reverse the order.
- `long`: the values go down to −1.25 · 10^16.
- A sum of 0 is not negative.

**What to say in one breath:** "I run Bellman-Ford with all distances 0, so a way can start anywhere. If a round is quiet, there is no negative cycle. If round n still changes a node, I go n steps back along the parents, which puts me on a negative cycle, and I print it in reverse. O(n · m)."
