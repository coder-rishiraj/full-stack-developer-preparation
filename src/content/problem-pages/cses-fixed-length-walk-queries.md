---
problemId: cses-fixed-length-walk-queries
title: Fixed Length Walk Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/3357
difficulty: hard
patterns: [advanced-graphs, bfs, bipartite]
relatedLessons: [a8-bfs, a8-bipartite, a8-graph-representation, a8-multi-source-bfs]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a connected undirected graph with n nodes and m edges. In each turn you must move over an edge to a neighbouring node. Staying is not allowed, but you may use nodes and edges as often as you like. Answer q questions: can you start at node a and be at node b after exactly x turns?

**Example 1**

- Input: `4 5 6`, the edges `1 2`, `2 3`, `1 3`, `2 4`, `3 4`, then the questions `1 2 2`, `1 4 1`, `1 4 5`, `2 2 1`, `2 2 2`, `3 4 8`
- Output: `YES`, `NO`, `YES`, `NO`, `YES`, `YES`
- Why, for some of them: 1 → 3 → 2 takes two turns. 1 and 4 are not neighbours, so one turn is not enough. From 2 you cannot be at 2 after one turn, but you can go away and come back in two.

**Example 2** (an extra example)

- Input: `4 3 4`, the edges `1 2`, `2 3`, `3 4`, then the questions `1 3 1000000000`, `1 3 999999999`, `1 4 1`, `1 4 3`
- Output: `YES`, `NO`, `NO`, `YES`
- Why: on this chain, every turn changes between odd and even node numbers. From 1 you can be at 3 only after an even number of turns.

**What the problem statement guarantees**

- 2 ≤ n ≤ 2500, 1 ≤ m ≤ 5000, 1 ≤ q ≤ 10^5, 0 ≤ x ≤ 10^9.
- The graph is connected, with at most one edge between two nodes and no edge from a node to itself.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The number x can be a billion, so you cannot play the turns one by one. The key is a small observation about what you can do with turns that you do not need. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Take Example 1. For the pair 1 and 4, write down for x = 0, 1, 2, 3, 4, 5 whether the answer is YES.
3. Do the same for Example 2 and the pair 1 and 3. Compare the two rows.
4. Look at the limits for n and q before you decide what to compute once and what per question.

> [!HINT] Hint 1: a small nudge
> You are at b two turns too early. What can you do with the two turns? And what if you are there one turn too early?

> [!HINT] Hint 2: the kind of tool you need
> If x works, then x + 2 works. So for a pair of nodes, two numbers describe everything: the smallest even x that works, and the smallest odd x that works. A search with a queue finds shortest ways. How must you change it so that it treats even and odd separately?

> [!HINT] Hint 3: almost the whole plan
> Split every node into two: "here after an even number of turns" and "here after an odd number of turns". Each edge leads from an even copy to an odd copy, and back. Run one search from the even copy of the start. Keep the result for this start, because there are at most 2500 different starts but 100,000 questions. The answer is YES if the distance of the copy of b with the parity of x exists and is at most x.

**Check yourself before revealing the walkthrough**

- [ ] My program answers `1 3 999999999` on the chain with NO
- [ ] It answers x = 0 correctly, for a = b and for a ≠ b
- [ ] I can say why one shortest distance per pair is not enough
- [ ] I know how many searches I run at most, and how much memory the results need

## 3. Interview script: understand the problem (≈4 min)

**Me:** I must make exactly x moves. I can't wait at a node?

**Interviewer:** Right. Each turn uses an edge.

**Me:** But I may go back over the same edge?

**Interviewer:** Yes, as often as you like.

**Me:** So this is a **walk**, not a path without repeats. And x can be 0?

**Interviewer:** Yes. Then you are still at the start.

**Me:** x goes up to a billion, and there are 100,000 questions. But only 2500 nodes. Is the graph connected?

**Interviewer:** It is connected and simple.

**Me:** With at least two nodes, so every node has a neighbour. That matters: I can always step to a neighbour and back. Let me look at the first example.

```mermaid title="Example 1: two triangles with a common edge"
flowchart LR
    A((1)) --- B((2))
    A --- C((3))
    B --- C
    B --- D((4))
    C --- D
```

**Me:** From 1 to 4: 2 turns work, over 2. Three turns work too: 1, 2, 3, 4. So four turns work, with one step back and forth, and five, and so on. In a chain, three turns from 1 to 3 would not work. The difference seems to be the triangle.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| x ≤ 10^9 | Playing the turns is out. The answer must follow from something that is computed once. |
| q ≤ 10^5, n ≤ 2500 | Many questions share a start. There are at most 2500 different ones. |
| m ≤ 5000 | A search over the graph is cheap: at most about 25,000 steps with doubled nodes. |
| The graph is connected and n ≥ 2 | Every node has a neighbour, so two spare turns can always be used up. |
| x ≥ 0 | With x = 0 the answer is YES only for a = b. |
| Memory limit 512 MB | A table with 2 · 2500 · 2500 = 12.5 million `int` values needs 50 MB. That fits. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Waiting is not allowed | "Already there, but too early" is a real problem. |
| Edges may be used again | Two spare turns: go to a neighbour and come back. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Questions may repeat, and a = b is allowed | Example 1 contains the question `2 2 1`. |
| Answers are wanted in the order of the questions | Then I collect them in one text. |

### Edge cases I will keep in mind

- x = 0, with a = b and with a ≠ b.
- The smallest graph, `1 2`: you go back and forth. After 10^9 turns from 1 you are at 1, never at 2.
- a = b with an odd x: possible in Example 1 (from 1, three turns), impossible on a chain.
- x smaller than the distance: `1 4 1`.
- A graph in which one parity never works: Example 2.

## 4. Think out loud: from first idea to best solution

> "First I play the turns: keep the set of nodes where I could be. That's correct and hopeless for a billion. Then the observation: two spare turns can always be wasted. So I need only the smallest even and the smallest odd number of turns. A search on doubled nodes finds both. And because there are only 2500 starts, I keep the results."

### Approach 1: Play the turns one by one (too slow)

#### What I say out loud

> "I keep the set of nodes where I can be now. In each turn, the new set is the set of all neighbours. After x turns I look whether b is in the set."

#### Intuition

This is a small **dynamic programming** solution: the set after t + 1 turns follows from the set after t turns.

```text
Example 1, start at 1          Example 2 (chain 1-2-3-4), start at 1

turn 0    1                    turn 0    1
turn 1    2 3                  turn 1    2
turn 2    1 2 3 4              turn 2    1 3
turn 3    1 2 3 4              turn 3    2 4
turn 4    1 2 3 4              turn 4    1 3
```

Notice the difference. On the left, after two turns every node is possible, and it stays that way. On the right, the set jumps between two halves forever.

#### Algorithm

1. `now` contains only a.
2. Repeat x times: `after` = all neighbours of all nodes in `now`. Then `now = after`.
3. The answer is YES if b is in `now`.

#### Why it is correct

By induction over the turns: a node can be reached after t + 1 turns exactly when one of its neighbours can be reached after t turns.

#### Dry run

Example 1, question `1 4 5`.

| turn | Nodes in `now` |
|---|---|
| 0 | 1 |
| 1 | 2, 3 |
| 2 | 1, 2, 3, 4 |
| 3 | 1, 2, 3, 4 |
| 4 | 1, 2, 3, 4 |
| 5 | 1, 2, 3, 4 |

Node 4 is in the last set: YES.

#### Java code

```java title="Approach 1: play the turns (only for small x)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), q = next(in);
        int[][] adj = readGraph(in, n, m);
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), x = next(in);
            out.append(possibleNodes(adj, n, a, x)[b] ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Marks every node on which a walk of exactly x turns from a can end. */
    static boolean[] possibleNodes(int[][] adj, int n, int a, int x) {
        boolean[] now = new boolean[n + 1];
        now[a] = true;                           // after 0 turns: only the start
        for (int turn = 1; turn <= x; turn++) {
            boolean[] after = new boolean[n + 1];
            for (int u = 1; u <= n; u++) {
                if (now[u]) {
                    for (int v : adj[u]) {
                        after[v] = true;
                    }
                }
            }
            now = after;
        }
        return now;
    }

    /** Reads m edges. Returns, for every node, the array of its neighbours. */
    static int[][] readGraph(StreamTokenizer in, int n, int m) throws IOException {
        int[] a = new int[m], b = new int[m], degree = new int[n + 1];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            degree[a[i]]++;
            degree[b[i]]++;
        }
        int[][] adj = new int[n + 1][];
        for (int v = 0; v <= n; v++) {
            adj[v] = new int[degree[v]];
        }
        for (int i = 0; i < m; i++) {
            adj[a[i]][--degree[a[i]]] = b[i];
            adj[b[i]][--degree[b[i]]] = a[i];
        }
        return adj;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q · x · (n + m))** in the worst case. One turn looks at every node and at every edge from both ends, up to 12,500 steps. With x = 10^9, a single question would take about 10^13 steps.

#### Space complexity

**O(n + m)**: two sets of nodes and the neighbour lists.

#### The bridge to the next approach

> "The sets repeat: after a few turns nothing new happens. Why? Suppose I can be at b after t turns. Then I can also be there after t + 2: I step to a neighbour of b and come back. b always has a neighbour. So the numbers that work for b are: some smallest even number and all even numbers after it, and some smallest odd number and all odd numbers after it. One of the two may not exist. So I need two shortest ways per node, not a billion turns."

### Approach 2: One search per question, with even and odd apart (too slow)

#### What I say out loud

> "I search for shortest ways, but a state is now a pair: the node, and whether the number of turns so far is even or odd. Each turn flips the parity. The search gives me for b the smallest even and the smallest odd number of turns. I take the one with the parity of x and compare it with x."

#### Intuition

Make two copies of the graph's nodes. In the even copy you are after 0, 2, 4, … turns, in the odd copy after 1, 3, 5, … turns. Each turn changes the copy.

```mermaid title="Example 1 with doubled nodes. The search starts at 1 even"
flowchart LR
    A0["1 even: 0"] --> B1["2 odd: 1"]
    A0 --> C1["3 odd: 1"]
    B1 --> C0["3 even: 2"]
    C1 --> B0["2 even: 2"]
    C1 --> D0["4 even: 2"]
    B0 --> A1["1 odd: 3"]
    B0 --> D1["4 odd: 3"]
```

The arrows show how the search first reached each pair. The number is the smallest number of turns. Notice "1 odd: 3": that is the walk 1, 3, 2, 1 around a triangle. In a chain this pair would never be reached.

A normal **breadth-first search** (BFS) on these pairs is enough, because every turn costs 1. See [[a8-bfs|BFS and DFS]].

**When does one parity never work?** When the nodes can be split into two groups so that every edge joins different groups. Such a graph is called **bipartite**. Then each turn changes the group, and the parity of x decides on which side you are. A graph has this property exactly when it has no cycle of odd length. See [[a8-bipartite|Bipartite Graphs]] and [[cses-building-teams|Building Teams]]. The program does not need to test it: the unreachable pairs keep the value −1.

#### Algorithm

1. Give the pair (v, p) the number 2 · v + p, with p = 0 for even and 1 for odd.
2. BFS from (a, even) with distance 0. From (u, p) go to (v, 1 − p) for each neighbour v.
3. For the question: take `dist` of (b, x mod 2).
4. If it exists and is at most x, answer YES, otherwise NO.

#### Why it is correct

**YES is right.** Let d be the stored distance. There is a walk with d turns. d and x have the same parity and d ≤ x, so x − d is even. Go back and forth between b and one of its neighbours (x − d) / 2 times. That makes exactly x turns.

**NO is right.** Suppose there were a walk with x turns. It would pass through the doubled graph from (a, even) to (b, x mod 2). So the search would find this pair with a distance of at most x.

#### Dry run

Example 1 from node 1.

| Taken from the queue | Distance | New pairs |
|---|---|---|
| (1, even) | 0 | (3, odd) and (2, odd) with 1 |
| (3, odd) | 1 | (4, even) and (2, even) with 2 |
| (2, odd) | 1 | (3, even) with 2 |
| (4, even) | 2 | none |
| (2, even) | 2 | (4, odd) and (1, odd) with 3 |
| (3, even), (4, odd), (1, odd) | 2, 3, 3 | none |

The questions that start at 1:

| Question | Pair | Smallest number | Answer |
|---|---|---|---|
| 1 2 2 | (2, even) | 2 ≤ 2 | YES |
| 1 4 1 | (4, odd) | 3 > 1 | NO |
| 1 4 5 | (4, odd) | 3 ≤ 5 | YES |

#### Java code

```java title="Approach 2: one search per question (only for small q)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), q = next(in);
        int[][] adj = readGraph(in, n, m);
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), x = next(in);
            out.append(possible(adj, a, b, x) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    static boolean possible(int[][] adj, int a, int b, int x) {
        int shortest = shortestByParity(adj, a)[2 * b + x % 2];
        return shortest != -1 && shortest <= x;
    }

    /** dist[2 * v + p]: the fewest turns from a to v among the walks whose length has parity p, or -1. */
    static int[] shortestByParity(int[][] adj, int a) {
        int[] dist = new int[2 * adj.length];
        Arrays.fill(dist, -1);
        int[] queue = new int[dist.length];
        int head = 0, tail = 0;
        dist[2 * a] = 0;                         // 0 turns: at a, and 0 is even
        queue[tail++] = 2 * a;
        while (head < tail) {
            int state = queue[head++];
            int u = state / 2, other = 1 - state % 2;
            for (int v : adj[u]) {
                int next = 2 * v + other;        // one more turn changes the parity
                if (dist[next] == -1) {
                    dist[next] = dist[state] + 1;
                    queue[tail++] = next;
                }
            }
        }
        return dist;
    }

    /** Reads m edges. Returns, for every node, the array of its neighbours. */
    static int[][] readGraph(StreamTokenizer in, int n, int m) throws IOException {
        int[] a = new int[m], b = new int[m], degree = new int[n + 1];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            degree[a[i]]++;
            degree[b[i]]++;
        }
        int[][] adj = new int[n + 1][];
        for (int v = 0; v <= n; v++) {
            adj[v] = new int[degree[v]];
        }
        for (int i = 0; i < m; i++) {
            adj[a[i]][--degree[a[i]]] = b[i];
            adj[b[i]][--degree[b[i]]] = a[i];
        }
        return adj;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q · (n + m))**. A search takes at most 2n pairs from the queue and looks at 4m neighbours: each of the 2m list entries once per parity. That is at most 5,000 + 20,000 = 25,000 steps. For 100,000 questions it is 2.5 · 10^9 steps, too many for one second under the rough guide of 10^8 per second. The size of x no longer matters.

#### Space complexity

**O(n + m)**: the lists, and two arrays with about 2n entries.

#### The bridge to the next approach

> "The search depends only on a. b and x are used after it. With 100,000 questions and 2500 nodes, there must be many questions with the same start, and I run the same search again for each. So I keep the result per start. Is there enough memory? 2500 starts times 5000 pairs are 12.5 million ints, so 50 megabytes. That's fine."

### Approach 3: Keep the result for every start (recommended)

#### What I say out loud

> "I have a table with one row per start. When a question comes with a start that I haven't seen, I run the search and store the row. After that, each question is one lookup and one comparison."

#### Intuition

Computing something when it is needed for the first time and keeping it is called **memoization**, or a cache.

```text
from[a][pair]          1e 1o   2e 2o   3e 3o   4e 4o      (e even, o odd)

from[1]                0  3    2  1    2  1    2  3
from[2]                2  1    0  3    2  1    2  1
from[3]                2  1    2  1    0  3    2  1
from[4]                not needed: no question starts at 4
```

Notice that the table is symmetric: from 1 to 4 costs the same as from 4 to 1. The program does not use that.

#### Algorithm

1. `from[a]` is empty for every node at the beginning.
2. For each question (a, b, x): if `from[a]` is empty, run the search of Approach 2 from a and store the array.
3. Look up `from[a][2 · b + x mod 2]`. YES if it exists and is at most x.

#### Why it is correct

The result of the search depends only on the graph and on a, and the graph never changes. So a stored row is the same as a new one. The rule for the answer was proved in Approach 2.

**The 30-second version to say to the interviewer:**

> "If I can be at b after t turns, then also after t + 2, because I can step to a neighbour and back. So for each pair of nodes, only the smallest even and the smallest odd length matter. I get both from one BFS on pairs of node and parity, where each edge flips the parity. There are at most 2500 different starts, so I store the result per start: about 62 million steps in total, and constant time per question."

#### Dry run

Example 1, all six questions.

| Question | Search needed? | Pair | Stored value | Answer |
|---|---|---|---|---|
| 1 2 2 | yes, from 1 | (2, even) | 2 | YES |
| 1 4 1 | no | (4, odd) | 3 | NO |
| 1 4 5 | no | (4, odd) | 3 | YES |
| 2 2 1 | yes, from 2 | (2, odd) | 3 | NO |
| 2 2 2 | no | (2, even) | 0 | YES |
| 3 4 8 | yes, from 3 | (4, even) | 2 | YES |

Three searches for six questions. The value 3 for (2, odd) says: from 2 back to 2 with an odd number of turns takes at least three, once around a triangle.

#### Java code

```java title="Approach 3: keep the result for every start (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), q = next(in);
        int[][] adj = readGraph(in, n, m);
        int[][] from = new int[n + 1][];         // from[a]: the result of the search from a, once needed
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), x = next(in);
            if (from[a] == null) {
                from[a] = shortestByParity(adj, a);
            }
            int shortest = from[a][2 * b + x % 2];
            out.append(shortest != -1 && shortest <= x ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** dist[2 * v + p]: the fewest turns from a to v among the walks whose length has parity p, or -1. */
    static int[] shortestByParity(int[][] adj, int a) {
        int[] dist = new int[2 * adj.length];
        Arrays.fill(dist, -1);
        int[] queue = new int[dist.length];
        int head = 0, tail = 0;
        dist[2 * a] = 0;                         // 0 turns: at a, and 0 is even
        queue[tail++] = 2 * a;
        while (head < tail) {
            int state = queue[head++];
            int u = state / 2, other = 1 - state % 2;
            for (int v : adj[u]) {
                int next = 2 * v + other;        // one more turn changes the parity
                if (dist[next] == -1) {
                    dist[next] = dist[state] + 1;
                    queue[tail++] = next;
                }
            }
        }
        return dist;
    }

    /** Reads m edges. Returns, for every node, the array of its neighbours. */
    static int[][] readGraph(StreamTokenizer in, int n, int m) throws IOException {
        int[] a = new int[m], b = new int[m], degree = new int[n + 1];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            degree[a[i]]++;
            degree[b[i]]++;
        }
        int[][] adj = new int[n + 1][];
        for (int v = 0; v <= n; v++) {
            adj[v] = new int[degree[v]];
        }
        for (int i = 0; i < m; i++) {
            adj[a[i]][--degree[a[i]]] = b[i];
            adj[b[i]][--degree[b[i]]] = a[i];
        }
        return adj;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(s · (n + m) + q)**, where s ≤ min(n, q) is the number of different starts. For the largest input: 2500 · 25,000 = 62.5 million simple steps for the searches, and 100,000 lookups. This fits by the rough guide.

#### Space complexity

**O(s · n + m)**: one row of about 2n `int` values per start. That is at most 2500 · 5002 values, about 50 MB. The limit is 512 MB.

## 5. Comparison table

n = nodes, m = edges, q = questions, s = different starts (at most n). Nothing is random.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play the turns (too slow) | O(q · x · (n + m)) | O(q · x · (n + m)) | O(n + m) |
| 2. Search per question (too slow) | O(q · (n + m)) | O(q · (n + m)) | O(n + m) |
| 3. Keep the result per start (recommended) | O(s · (n + m) + q) | O(s · (n + m) + q) | O(s · n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play the turns | No idea needed; good for finding the pattern | Hopeless for large x | To test the others |
| 2. Search per question | Little memory; x does not matter | Repeats the same search | Few questions, or a very large graph |
| 3. Keep the result per start | Constant time per question | Memory grows with n² | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. In the interview, derive it in two steps: first the parity idea, then the table. The parity idea is the difficult one, and it should not get mixed up with the memory question.

**Is it optimal?** For one start, the search is linear in the graph, which is the best one can expect. I do not know a method that answers all pairs with much less work on a sparse graph like this one, and the limits do not ask for it.

**Less memory:** read all questions first and group them by start. Then one row is enough at a time: O(n + m + q). Or store the values as `short`. A distance here is smaller than 2n = 5000, so it fits.

**When to stop:** when each question is a lookup. The searches cost 62.5 million steps, and reading the input is a relevant part of the time by then.

## 7. Interview script: code it and test it

### What I say while coding

> "A pair (v, p) becomes the number 2v + p. Then the node is `state / 2` and the parity is `state % 2`. One array is enough."

> "`other = 1 - state % 2`: every turn flips the parity."

> "The start has distance 0 only for even. The odd copy of the start is an ordinary pair that has to be reached."

> "In the answer I test for −1 first. Without this test, −1 ≤ x would be true, and I'd print YES for something impossible."

### Testing out loud

**Normal case, Example 1:** the table above gives YES, NO, YES, NO, YES, YES. Correct.

**x = 0, smallest graph `1 2`:** the question `1 1 0` looks at (1, even) with 0 ≤ 0: YES. The question `1 2 0` looks at (2, even), which was never reached: NO. Correct.

**Smallest graph, large x:** from 1 the search reaches (1, even) with 0 and (2, odd) with 1. `1 1 1000000000` gives YES, `1 2 1000000000` gives NO, `1 2 999999999` gives YES. Correct.

**a = b with an odd x:** in Example 1, `1 1 3` looks at (1, odd) with 3: YES. On the chain, (1, odd) is −1, so every odd x gives NO. Correct.

**x smaller than the distance:** `1 4 1` has the right parity, but 3 > 1: NO. Correct.

**One parity never works, Example 2:** from 1 the search reaches (2, odd) with 1, (3, even) with 2, (4, odd) with 3. The question `1 3 1000000000` is YES, `1 3 999999999` is NO. Then `1 4 1` is NO because 3 > 1, and `1 4 3` is YES. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Exactly x; no waiting; edges may repeat |
| Play the turns | 5 min | Two small tables, see the pattern |
| The observation | 6 min | t works, so t + 2 works; even and odd |
| Doubled nodes | 6 min | BFS on (node, parity) |
| Limits | 3 min | Searches per start, memory |
| Code | 10 min | Lists, search, lookup |
| Trace | 6 min | Example 1, the chain, x = 0 |
| Follow-ups | 5 min | Directed graph, not connected |

**Where the time should go:** the two small tables of Approach 1. Everything else follows from comparing them.

**If you get stuck:**

1. Write the sets for x = 0 to 5 for a triangle and for a chain.
2. Ask what you can do when you arrive too early.
3. If you have one distance per pair and wrong answers, test a graph with a triangle.
4. If the program is too slow, count how many different starts there are.

## 9. Interviewer challenges

### About correctness

#### Isn't it enough to store the shortest distance d, and to test d ≤ x and the parity of x − d?

**What they are testing:** whether you know why two numbers per pair are needed.

**How to reason:** look for a pair with a longer walk of the other parity.

**What I say:** "That's right for graphs without odd cycles. In Example 1, the shortest way from 1 to 2 is one turn, and the question asks for two. The parities differ, so this rule says NO. But 1, 3, 2 has two turns."

**Nuance:** I ran this rule on Example 1. It prints NO, NO, NO, NO, YES, NO instead of YES, NO, YES, NO, YES, YES.

#### You waste two turns by going to a neighbour and back. What if there is no neighbour?

**What they are testing:** whether you noticed which guarantee you use.

**How to reason:** find a node without neighbours, and check whether it can exist.

**What I say:** "The graph is connected and has at least two nodes, so every node has a neighbour. Without this guarantee, a node on its own would be special: only x = 0 with a = b would be possible there."

**Nuance:** if the distance to b is positive, then b has a neighbour in any case: the node before it on the walk. So only a = b at an isolated node would need a special test.

### About efficiency

#### Why can the odd distance be larger than n? How large can it get?

**What they are testing:** whether you understand the doubled graph.

**How to reason:** count its nodes.

**What I say:** "A shortest walk visits each pair of node and parity at most once. There are 2n pairs, so its length is at most 2n − 1. It can be larger than n: with a long tail and a triangle at its end, you have to go to the triangle, around it, and back."

**Nuance:** that is also why storing the values as `short` is safe here.

#### Can you avoid the 50 MB?

**What they are testing:** time and memory trade-offs.

**How to reason:** ask which rows are needed at the same moment.

**What I say:** "If I may read all questions first, I group them by start. Then I search from one start, answer its questions, and reuse the array. The answers are stored by the number of the question and printed at the end."

**Nuance:** this needs all questions in advance. If they arrive one by one and must be answered at once, the table is the right choice.

## 10. Follow-up questions the interviewer might ask

**"The edges are directed."**
Then going back is not possible, and the even–odd rule breaks. You can use matrices with true and false: A^x tells for all pairs whether a walk of length x exists. For one x this costs O(n³ · log x) by repeated squaring, and less with bit sets. That works for a few hundred nodes, not for 2500 with many different x.

**"How many walks of length x are there?"**
Count instead of storing true or false: O(x · (n + m)) turn by turn, or O(n³ · log x) with matrix powers, usually modulo a prime. See [[cses-graph-paths-i|Graph Paths I]].

**"The graph is not connected."**
Pairs in other parts keep −1, so they answer NO without any change. Only an isolated node needs care: with a = b and x > 0 the answer is NO. The program would answer YES for even x. O(1) more per question.

**"You may also stay at a node."**
Then arriving early is never a problem: YES exactly when the shortest distance is at most x. A normal BFS per start is enough: O(s · (n + m) + q).

**"Edges are added over time."**
A new edge can shorten many distances. For each new edge and each stored start, the search can be continued from its two ends. In the worst case this costs O(n · (n + m)) for one edge.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only comparing x with the shortest distance.** On the chain, `1 3 5` would become YES.
- **One distance per pair and its parity.** Wrong as soon as there is an odd cycle.
- **A search per question.** Correct, but 100,000 searches.
- **Reading "walk" as "path without repeats".** Then the problem would be a different and much harder one.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Forgetting the test for −1
> On the chain 1–2–3–4, the question `1 3 5` then prints `YES`. The stored value is −1, and −1 ≤ 5 is true.

> [!MISTAKE] Not flipping the parity
> If a turn keeps the parity, Example 1 prints `NO` for the question `1 4 5`. No odd pair is ever reached.

- **`shortest < x` instead of `<=`:** the first question of Example 1, `1 2 2`, prints `NO`.
- **`shortest == x`:** the question `1 4 5` prints `NO`, although two spare turns are no problem.
- **Marking the odd copy of the start as reached at the beginning:** then `2 2 1` would look possible.

## 12. Pattern recognition

**The pattern:** BFS on an extended state. If the place alone does not decide what is possible later, add what is missing: here the parity of the number of turns.

**Signals in the problem statement:**

- "Exactly x moves" with a huge x, in an undirected graph: spare moves can be used up in pairs.
- The answer depends on something with few values, such as even or odd, or a remainder.
- Many questions, few nodes: compute once per start.

**Related problems in this list:**

- [[cses-building-teams|Building Teams]]: tests whether the graph is bipartite, the case where one parity never works.
- [[cses-graph-girth|Graph Girth]]: also one search from every node, with the same limits.
- [[cses-message-route|Message Route]]: the BFS without the extra parity.
- [[cses-graph-paths-i|Graph Paths I]]: counts walks of a fixed length in a directed graph.

**Takeaway:** when "exactly" makes a shortest path problem difficult, ask how you can waste moves. What cannot be wasted belongs into the state.

## 13. 60-second revision card

**Key insight:** if t turns work, t + 2 turns work. So only the smallest even and the smallest odd number of turns matter for each pair of nodes.

**Invariant:** `dist[2v + p]` is the length of the shortest walk from a to v with parity p, or −1.

**Complexity:** at most n searches with O(n + m) each, about 62.5 million steps, then O(1) per question. About 50 MB for the table.

**Code skeleton:**

```java title="BFS on (node, parity), one row per start"
import java.io.*;
import java.util.*;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), q = next(in);
        List<List<Integer>> adj = new ArrayList<>();
        for (int v = 0; v <= n; v++) adj.add(new ArrayList<>());
        while (m-- > 0) {
            int a = next(in), b = next(in);
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
        int[][] from = new int[n + 1][];
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), x = next(in);
            if (from[a] == null) from[a] = bfs(adj, a);
            int d = from[a][2 * b + x % 2];
            out.append(d != -1 && d <= x ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** State 2 * v + p: at node v after a number of turns with parity p. */
    static int[] bfs(List<List<Integer>> adj, int a) {
        int[] dist = new int[2 * adj.size()], queue = new int[2 * adj.size()];
        Arrays.fill(dist, -1);
        dist[2 * a] = 0;
        queue[0] = 2 * a;
        for (int head = 0, tail = 1; head < tail; head++) {
            int state = queue[head];
            for (int v : adj.get(state / 2)) {
                int next = 2 * v + 1 - state % 2;
                if (dist[next] == -1) {
                    dist[next] = dist[state] + 1;
                    queue[tail++] = next;
                }
            }
        }
        return dist;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Test for −1 before you compare with x.
- One distance per pair is not enough.
- x = 0 needs no special case if the start is stored as even with distance 0.
- One search per start, not per question.

**What to say in one breath:** "Two spare turns can always be used up by stepping to a neighbour and back. So I need the shortest even and the shortest odd walk. A BFS on pairs of node and parity gives both, and I keep the result for each start. The answer is yes if the walk with the parity of x exists and is not longer than x."
