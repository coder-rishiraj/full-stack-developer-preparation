---
problemId: cses-reachable-nodes
title: Reachable Nodes
source: cses
sourceUrl: https://cses.fi/problemset/task/2138
difficulty: hard
patterns: [advanced, topological-sort, bitset, dynamic-programming]
relatedLessons: [a8-topological-sorting, a13-bitmasking, a13-set-bit, a8-graph-representation, a8-bfs]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get n nodes, numbered 1 to n, and m directed edges. An edge `a b` lets you go from a to b, but not back. There is no way to leave a node and come back to it. For every node, count the nodes that you can reach from it by following edges. The node itself counts too. Print the n numbers.

**Example 1** (the CSES example)

- Input: `5 6`, then the edges `1 2`, `1 3`, `1 4`, `2 3`, `3 5`, `4 5`.
- Output: `5 3 2 2 1`
- Why: from 1 you get everywhere. From 2 you get to 2, 3 and 5. From 5 you get nowhere, so only 5 itself counts.

**Example 2** (an extra example)

- Input: `6 6`, then the edges `4 2`, `4 5`, `2 1`, `5 1`, `1 3`, `6 3`.
- Output: `2 3 1 5 3 2`
- Why: from 4 you get to 4, 2, 5, 1 and 3. There are two ways from 4 to 1, but node 1 counts once.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5 · 10^4 and 1 ≤ m ≤ 10^5.
- The graph is directed and has no cycles.
- The two ends of an edge are different nodes.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The limits are unusual: n is smaller than in most problems of this kind. Ask yourself why.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Compute the answers for Example 2 by hand. Which nodes did you do first?
3. Someone proposes: "The number of a node is 1 plus the numbers of the nodes behind its edges." Test this on Example 2.
4. Compute n · m and n · n for the largest input. Which of them could fit into one second, and which only with a trick?
5. Compute how much memory a table with one yes or no per pair of nodes needs, if you store it as tightly as possible.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A number is not enough to combine two results, because the same node can be in both. What would you have to know about the nodes behind the edges instead of their numbers?

> [!HINT] Hint 2: the kind of tool you need
> Store for every node the *set* of nodes that it reaches. Joining two sets costs up to n steps. But the computer can do 64 yes-or-no decisions in one operation, if you put them into one `long`.

> [!HINT] Hint 3: almost the whole plan
> Sort the nodes so that all edges go forward, and process them from the last to the first. The set of u is u itself, joined with the sets of all nodes that u has an edge to. Store a set as bits and join with `|`. Count the ones with `Long.bitCount`. To save memory, do it in rounds: in each round, look only at 64 target nodes, so that one `long` per node is enough.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 5 for node 4 of Example 2, not 7
- [ ] It works when edges go from larger to smaller numbers
- [ ] It is right for 63, 64, 65 and 66 nodes
- [ ] I can say how much memory it needs for n = 50,000
- [ ] I can say how many steps it needs, and why that fits into one second

## 3. Interview script: understand the problem (≈3 min)

**Me:** For every node I count the nodes that can be reached from it, itself included. The graph has no directed cycles. Can several paths lead to the same node?

**Interviewer:** Yes, and you count nodes, not paths.

**Me:** Is the numbering related to the direction of the edges? In the first example all edges go from a smaller to a larger number.

**Interviewer:** That's not guaranteed.

**Me:** Then I need my own order. Let me draw the second example.

```mermaid title="Example 2: six nodes, six edges"
flowchart LR
    4((4)) --> 2((2))
    4 --> 5((5))
    2 --> 1((1))
    5 --> 1
    1 --> 3((3))
    6((6)) --> 3
```

**Me:** I start on the right. 3 reaches only itself: 1. Node 1 reaches 1 and 3: 2. Node 2 reaches 2, 1, 3: 3. Node 5 the same way: 3. Now node 4. My first thought is 1 + 3 + 3 = 7. But the graph has only 6 nodes. I've counted 1 and 3 twice, once through 2 and once through 5. The answer is 5.

**Interviewer:** So what does that tell you?

**Me:** That I can't pass on numbers. I have to pass on the sets themselves, or something that tells me what two sets have in common. How large is the input?

**Interviewer:** 50,000 nodes, 100,000 edges, one second, 512 megabytes.

**Me:** The memory limit may matter here. I'll come back to it.

A directed graph without cycles is called a **directed acyclic graph**, or DAG.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5 · 10^4 | n² is 2.5 · 10^9. As yes-or-no values, one bit each, this is 312.5 MB. As `boolean` values it would be 2.5 GB. |
| m ≤ 10^5 | n · m is 5 · 10^9, too much for one second. Divided by 64 it is about 7.8 · 10^7. |
| No cycles | There is an order in which all successors of a node are finished before it. |
| Time limit 1 s, memory limit 512 MB | The tight storage fits, but not by a large margin. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nodes are counted, not paths | Results must be joined as sets. |
| The numbers of the nodes say nothing about the order | I sort the nodes topologically first. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| An edge may be listed twice | One official test does this. Joining the same set twice changes nothing, so it does no harm. |
| A node without edges is possible | Its answer is 1. |

### Edge cases I will keep in mind

- One edge: `2 1` / `1 2`.
- An edge against the numbers: `2 1` / `2 1`.
- A node without edges: `3 1` / `1 2`.
- An edge given twice: `3 3` / `1 2` / `1 2` / `2 3`.
- More than 64 nodes: the chain 65 → 64 → … → 1, where a set no longer fits into one `long`.

## 4. Think out loud: from first idea to best solution

> "One search per node is correct and needs billions of steps. The searches repeat each other, so I'd like to reuse the results of the nodes behind the edges. Numbers can't be reused, but sets can. With one bit per pair of nodes I can join 64 pairs in one step. This fits into the limits, but it needs 300 megabytes. Then I notice that I never need the whole sets at the same time."

### Approach 1: One search per node (too slow)

#### What I say out loud

> "For each node I start a breadth-first search, mark everything that I find, and count it. The marks make sure that a node is counted once, even if two paths lead to it."

#### Intuition

This is the definition, turned into a program. [[a8-bfs|Breadth-first search]] visits everything that can be reached from the start. n nodes need n searches.

```text
the six searches of Example 2: visited nodes in order

from 1:  1  3
from 2:  2  1  3
from 3:  3
from 4:  4  2  5  1  3
from 5:  5  1  3
from 6:  6  3
```

Notice how often the piece `1 3` is found again.

#### Algorithm

1. Build a list of outgoing edges for every node.
2. For each start: clear the marks, put the start into a queue, take nodes out, and add their unmarked successors. Count the nodes that are taken out.
3. Print the counts.

#### Why it is correct

- **Only reachable nodes are counted:** a node enters the queue only over an edge from a node that was reached before.
- **All of them:** if there is a path from the start, then its first node is in the queue, and each node on it brings in the next one.
- **Each once:** a node is marked when it enters the queue.

#### Dry run

Example 2, the search from node 4.

| Taken out | Its successors | Queue after | Count |
|---|---|---|---|
| 4 | 2 and 5 are new | 2, 5 | 1 |
| 2 | 1 is new | 5, 1 | 2 |
| 5 | 1 is marked already | 1 | 3 |
| 1 | 3 is new | 3 | 4 |
| 3 | none | empty | 5 |

The answer for node 4 is 5. The third row is the point where the marks prevent the double count. All six searches together give `2 3 1 5 3 2`.

#### Java code

```java title="Approach 1: one search per node (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
        }

        StringBuilder out = new StringBuilder();
        for (int u = 1; u <= n; u++) out.append(reachable(u, next, n)).append(' ');
        System.out.println(out);
    }

    /** Visits everything that can be reached from start, and counts it. */
    static int reachable(int start, List<List<Integer>> next, int n) {
        boolean[] seen = new boolean[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[start] = true;
        queue.add(start);
        int count = 0;
        while (!queue.isEmpty()) {
            count++;
            for (int v : next.get(queue.remove())) {
                if (!seen[v]) {
                    seen[v] = true;
                    queue.add(v);
                }
            }
        }
        return count;
    }
}
```

#### Time complexity

**O(n · (n + m)).** Each search clears n marks and looks at up to m edges. On a graph with the edges i → i + 1 and i → i + 2, I counted 3,996,001 looks at edges for n = 2,000 and 15,992,001 for n = 4,000. For the largest input it can be close to n · (n + m) = 7.5 · 10^9 steps in total. At a rough 10^8 simple steps per second that is more than a minute.

#### Space complexity

**O(n + m)** for the lists, the marks and one queue.

#### The bridge to the next approach

> "Node 2 and node 5 both search the piece behind node 1 again. If I know what node 1 reaches, node 2 only has to add itself. For node 4, I join the results of 2 and 5. The numbers 3 and 3 don't tell me how much they overlap. The sets {2, 1, 3} and {5, 1, 3} do: together with 4 they make {1, 2, 3, 4, 5}.
>
> A set of nodes is n answers to 'is this node in it?'. One answer is one bit. A `long` has 64 of them, and one `|` joins 64 at once. And the order: when I do a node, all nodes behind its edges must be finished. So I sort topologically and go from the end to the beginning."

### Approach 2: A set of bits for every node, from the back

#### What I say out loud

> "I sort the nodes so that all edges go from left to right. Then I go through them from right to left. The set of a node is the node itself, joined with the sets of its direct successors. They stand further right, so their sets are complete. I store each set as an array of `long` and join them word by word. At the end I count the ones."

#### Intuition

Give every node a row of n small boxes, one for each possible target. A box is 1 if the target can be reached. To join two rows, put a 1 wherever at least one of them has a 1. That is what `|` does, for 64 boxes at the same time.

```text
Example 2: rows of bits, the column is the target node

target           6 5 4 3 2 1
set of 2         0 0 0 1 1 1      {1, 2, 3}
set of 5         0 1 0 1 0 1      {1, 3, 5}
4 itself         0 0 1 0 0 0      {4}
                 -----------
joined with |    0 1 1 1 1 1      {1, 2, 3, 4, 5}: five ones
```

Look at the columns 1 and 3. Two rows have a 1 there, and the result still has a single 1. That is why nothing is counted twice.

Storing a set as the bits of a number is explained in [[a13-bitmasking|Bitmasking]]. With more than 64 elements, one uses an array of numbers and calls it a **bitset**. The order comes from a **[[a8-topological-sorting|topological sort]]**.

#### Algorithm

1. Read the edges and sort the nodes topologically: take nodes without open incoming edges, one after another.
2. Go through this order backwards. For node u: create an array of ⌈n / 64⌉ longs, set the bit of u, and join it with the array of each successor.
3. The answer for u is the number of ones, `Long.bitCount` summed over the array.

Node u has the bit number u − 1. It is in word (u − 1) / 64 at position (u − 1) % 64.

#### Why it is correct

- **The formula:** a node t can be reached from u exactly if t = u, or the first step of a path goes to a successor v, and t can be reached from v. So the set of u is {u} joined with the sets of all successors.
- **The order:** in the topological order all successors stand to the right of u. Going from right to left, their sets are finished when u needs them.
- **No double count:** a bit is 1 or 0. Joining the same node twice leaves a single 1.

#### Dry run

Example 2. The topological order is 4, 6, 2, 5, 1, 3. We go through it backwards. The bits are written for the targets 6 5 4 3 2 1.

| Node | Successors | Joined | Set | Count |
|---|---|---|---|---|
| 3 | none | 3 itself | 000100 | 1 |
| 1 | 3 | 000001 and 000100 | 000101 | 2 |
| 5 | 1 | 010000 and 000101 | 010101 | 3 |
| 2 | 1 | 000010 and 000101 | 000111 | 3 |
| 6 | 3 | 100000 and 000100 | 100100 | 2 |
| 4 | 2, 5 | 001000, 000111 and 010101 | 011111 | 5 |

It prints `2 3 1 5 3 2`.

#### Java code

```java title="Approach 2: one bitset per node, in reverse topological order"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        int[] waiting = new int[n + 1];                  // edges into the node that are not used yet
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            waiting[b]++;
        }

        int[] order = new int[n];                        // every edge goes from left to right
        int size = 0;
        for (int u = 1; u <= n; u++) if (waiting[u] == 0) order[size++] = u;
        for (int i = 0; i < size; i++) {
            for (int v : next.get(order[i])) if (--waiting[v] == 0) order[size++] = v;
        }

        int words = (n + 63) / 64;                       // 64 nodes fit into one long
        long[][] set = new long[n + 1][];                // the nodes that u can reach, one bit each
        int[] count = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {               // from right to left: successors first
            int u = order[i];
            long[] mine = new long[words];
            mine[(u - 1) / 64] |= 1L << (u - 1) % 64;    // u reaches itself
            for (int v : next.get(u)) {
                long[] theirs = set[v];
                for (int w = 0; w < words; w++) mine[w] |= theirs[w];
            }
            set[u] = mine;
            for (long part : mine) count[u] += Long.bitCount(part);
        }

        StringBuilder out = new StringBuilder();
        for (int u = 1; u <= n; u++) out.append(count[u]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n + m + (n + m) · n / 64).** The sort takes O(n + m). For every edge, two arrays of n / 64 words are joined, and for every node one array is created and counted. For the largest input an array has 782 words. That makes 100,000 · 782 = 7.8 · 10^7 joins, and about the same again for creating and counting. These are very simple operations on neighbouring memory cells. The 64 is a constant, so in O-notation this is still O(n · (n + m)). In practice it is the difference between "minutes" and "a second".

#### Space complexity

**O(n² / 64) words, so n² bits.** For n = 50,000: 2.5 · 10^9 bits are 312.5 MB. My program finished on a random graph of this size with a heap limit of 330 MB, and ran out of memory with 300 MB. So the memory limit of 512 MB is met. But most of it goes into one table, and on a machine with less memory, or for n = 100,000 (1.25 GB), the method fails.

#### The bridge to the next approach

> "Where does the memory go? Into n rows with 782 words each. But look at one join: word 5 of u is computed only from word 5 of the successors. The words never mix. So instead of finishing one node with all its 782 words, I can finish one word for all nodes. Then I count its ones, forget it, and use the same memory for the next word."

### Approach 3: 64 targets per round (recommended)

#### What I say out loud

> "I work in rounds. In the first round I ask only: which of the nodes 1 to 64 can each node reach? The answer is one `long` per node. I go through all edges once, in an order in which the successors are finished first, and join. Then I add up the ones per node. The next round does the nodes 65 to 128, with the same array. That's 782 rounds, and the memory is one long per node."

#### Intuition

The big table has a row for each node and a column for each target. Approach 2 fills it row by row and has to keep all rows, because later rows need them. Here we fill it in vertical strips of 64 columns. A strip only needs itself.

```text
Example 2 with strips of width 3 (the real width is 64)

            round 1          round 2
targets     3 2 1            6 5 4         ones
node 1      1 0 1            0 0 0         2 + 0 = 2
node 2      1 1 1            0 0 0         3 + 0 = 3
node 3      1 0 0            0 0 0         1 + 0 = 1
node 4      1 1 1            0 1 1         3 + 2 = 5
node 5      1 0 1            0 1 0         2 + 1 = 3
node 6      1 0 0            1 0 0         1 + 1 = 2
```

Only one of the two strips is in memory at a time.

#### Algorithm

1. Sort the nodes topologically.
2. Write all edges into two arrays `from` and `to`. The edges of the last node in the order come first.
3. For the targets first, first + 1, …, first + 63: set all `hit[u]` to 0, then give each target t its own bit in `hit[t]`.
4. Go through the edges once: `hit[from] |= hit[to]`.
5. Add `Long.bitCount(hit[u])` to the count of every node. Go to the next 64 targets.

#### Why it is correct

- **Invariant within a round:** when the edges of node u begin, `hit[v]` is final for every successor v of u. All edges of v come earlier in the array, because v stands further right in the topological order.
- **After the round,** bit i of `hit[u]` is 1 exactly if u can reach the target first + i. It is the same formula as in Approach 2, for 64 of the targets.
- **The rounds together** cover each target exactly once. So the sum of the ones is the number of reachable nodes.

**The 20-second version to say to the interviewer:**

> "What a node reaches is itself plus everything that its successors reach. I join these sets as bits, successors first, so nothing is counted twice. The question for one target is independent of the other targets. So I handle 64 targets at a time with one `long` per node, and go over the edges once per round. That's n over 64 rounds times m edges, about 80 million joins, with linear memory."

#### Dry run

Example 2 with the real width of 64: all six targets fit into the first round. The topological order is 4, 6, 2, 5, 1, 3, so the edges are sorted as 1→3, 5→1, 2→1, 6→3, 4→2, 4→5. At the start each node has only its own bit. The bits are written for the targets 6 5 4 3 2 1.

| Edge | `hit` of the first node before | `hit` of the second node | After the join |
|---|---|---|---|
| 1 → 3 | 000001 | 000100 | 000101 |
| 5 → 1 | 010000 | 000101 | 010101 |
| 2 → 1 | 000010 | 000101 | 000111 |
| 6 → 3 | 100000 | 000100 | 100100 |
| 4 → 2 | 001000 | 000111 | 001111 |
| 4 → 5 | 001111 | 010101 | 011111 |

The ones per node are 2, 3, 1, 5, 3, 2. It prints `2 3 1 5 3 2`. In the last row the bits 1 and 3 were already set, and stayed as they were.

#### Java code

```java title="Approach 3: 64 targets per round (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int WIDTH = 64;                         // targets per round: the bits of a long

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        int[] waiting = new int[n + 1];                  // edges into the node that are not used yet
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            waiting[b]++;
        }

        int[] order = new int[n];                        // every edge goes from left to right
        int size = 0;
        for (int u = 1; u <= n; u++) if (waiting[u] == 0) order[size++] = u;
        for (int i = 0; i < size; i++) {
            for (int v : next.get(order[i])) if (--waiting[v] == 0) order[size++] = v;
        }

        // All edges in one array, the edges of the last node in the order first.
        int[] from = new int[m], to = new int[m];
        int e = 0;
        for (int i = n - 1; i >= 0; i--) {
            for (int v : next.get(order[i])) {
                from[e] = order[i];
                to[e++] = v;
            }
        }

        int[] count = new int[n + 1];
        long[] hit = new long[n + 1];                    // which targets of this round u can reach
        for (int first = 1; first <= n; first += WIDTH) {
            Arrays.fill(hit, 0);
            for (int t = first; t < first + WIDTH && t <= n; t++) hit[t] = 1L << (t - first);
            for (int i = 0; i < m; i++) hit[from[i]] |= hit[to[i]];
            for (int u = 1; u <= n; u++) count[u] += Long.bitCount(hit[u]);
        }

        StringBuilder out = new StringBuilder();
        for (int u = 1; u <= n; u++) out.append(count[u]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n + m + (n + m) · n / 64)**, as in Approach 2. There are ⌈50,000 / 64⌉ = 782 rounds. I counted 78,200,000 joins for m = 100,000. Clearing and counting adds 2 · 50,000 steps per round, so 7.8 · 10^7 more. By the rough guide of 10^8 simple steps per second that would be between one and two seconds, but these steps are simpler than average: no objects, no branches, arrays of 400 KB that stay close to the processor. On my laptop the whole program, with the start of Java and reading the input, took about 0.3 seconds for a random graph of the largest size (three runs with Java 17, measured from outside the program, while other programs were running). Take this as a hint that it fits, not as a benchmark.

#### Space complexity

**O(n + m).** One `long` and one `int` per node, two `int` per edge, and the lists for the sort. The program finished the same random graph with a heap limit of 16 MB, instead of more than 300.

## 5. Comparison table

n = nodes, m = edges. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One search per node | O(n · (n + m)) | O(n · (n + m)), about 7.5 · 10^9 | O(n + m) |
| 2. One bitset per node | O((n + m) · n / 64) | O((n + m) · n / 64) | n² bits, 312.5 MB |
| 3. 64 targets per round | O((n + m) · n / 64) | O((n + m) · n / 64) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One search per node | Works with cycles too; no sorting | Too slow above some thousand nodes | Few nodes, or the question for a single node |
| 2. One bitset per node | Keeps the sets, so "can u reach t?" can be answered later in O(1) | The memory grows with n² | If the sets themselves are needed |
| 3. 64 targets per round | Same speed, little memory, rounds can run in parallel | The sets are gone after each round | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell the way there: Approach 2 is the idea, and Approach 3 is the same computation in a different order. If time is short, Approach 2 also meets the limits.

**Is it optimal?** I know of no exact algorithm that is much faster on all sparse graphs. Dividing by 64 is a gain in practice, not in the O-notation. That is normal for this problem, and it explains why n is only 50,000.

**When another one is better in practice:** if many questions "can u reach t?" follow, keep the sets of Approach 2. If an estimate is enough, a random method is nearly linear (see the follow-ups).

**Where to stop:** after Approach 3. More than one `long` per node and round would use the memory system better, but it does not change the idea.

## 7. Interview script: code it and test it

### What I say while coding

> "`order` is the queue and the result of the sort at the same time. `i` is the front, `size` is the back."

> "I put the edges into two plain arrays, in the order in which I need them. Then every round is one simple loop over m edges, without any lists."

> "The edges of the last node come first. So when I use `hit[to]`, it's final."

> "`1L`, with the L. With a plain 1, Java shifts an `int`, and the shift distance is taken modulo 32."

> "`first` goes 1, 65, 129. The last round may have fewer than 64 targets, so I check `t <= n`."

### Testing out loud

**Example 1 (normal case):** the order is 1, 2, 4, 3, 5. The edges are used as 3→5, 4→5, 2→3, then those of node 1. Node 3 and node 4 have two bits, node 2 has three, node 1 has five. Prints `5 3 2 2 1`. Correct.

**Example 2:** see the dry run. Node 4 gets 5, although two paths lead to node 1. Correct.

**One edge:** `2 1` / `1 2`. Node 1 has the bits of 1 and 2. Prints `2 1`. Correct.

**An edge against the numbers:** `2 1` / `2 1`. The order is 2, 1. Node 2 gets the bit of 1. Prints `1 2`. Correct.

**A node without edges:** `3 1` / `1 2`. Node 3 keeps its own bit. Prints `2 1 1`. Correct.

**An edge given twice:** `3 3` / `1 2` / `1 2` / `2 3`. Node 1 is joined with node 2 twice, and the second time changes nothing. Prints `3 2 1`. Correct.

**More than 64 nodes:** the chain 65 → 64 → … → 1. The first round has the targets 1 to 64, the second only target 65. Node 65 gets 64 ones in the first round and 1 in the second. The output ends with `63 64 65`. Correct.

**Official tests:** all three approaches pass the one CSES test stored with this site. It has 6 nodes. My own tests go up to n = 50,000 with 99,997 edges for Approaches 2 and 3, and up to n = 2,000 for Approach 1.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Nodes, not paths; the numbering means nothing |
| Naive ideas | 5 min | n searches; why adding numbers fails |
| Sets as bits | 7 min | The formula, the order, 64 at once, 312.5 MB |
| Rounds | 5 min | Words never mix, one long per node |
| Code | 11 min | Sort, edge arrays, rounds |
| Trace | 4 min | Example 2, and more than 64 nodes |
| Challenges and follow-ups | 10 min | Cycles, estimates, parallel work |

**Where the time should go:** into the counterexample for adding numbers, and into the two calculations: steps and memory. They decide which solution is possible.

**If you get stuck:**

1. Write the version with a `boolean` table and the topological order. It is correct for small n. Then ask how to store it more tightly.
2. If the sort gives you trouble, use a recursive depth-first search with stored sets, and mention that the recursion can get deep.
3. If you do not see the rounds, give Approach 2 and state its memory. Then the interviewer can decide.

## 9. Interviewer challenges

### About the idea

#### Why can't you add the numbers of the successors?

**What they are testing:** the trap of the problem.

**How to reason:** find two successors that share a target.

**What I say:** "Because the sets of two successors can overlap. In my second example, 2 and 5 both reach 1 and 3. Adding gives 1 + 3 + 3 = 7 for node 4, and the graph has only 6 nodes. The right number is 5. For counting paths, adding is right: there, two ways to node 1 are two paths."

**Nuance:** if every node can be reached in at most one way from any other, for example in a tree with edges away from the root, adding is right. That is the size of a subtree.

#### Is dividing by 64 a real improvement? It disappears in the O-notation.

**What they are testing:** whether you can judge constants honestly.

**How to reason:** compare the two numbers with the time limit.

**What I say:** "You're right, the growth is the same: twice the nodes and edges, four times the work. But 5 · 10^9 joins of single bits don't fit into a second, and 7.8 · 10^7 joins of `long` values do. I'd say 'quadratic, with a small constant', and I wouldn't use it for a million nodes."

**Nuance:** some write O(n · m / w) with w for the word size of the machine. That keeps the factor visible.

### About the details

#### Why is the order of the edges important within a round?

**What they are testing:** whether you know where the topological sort is used.

**How to reason:** imagine that `hit[to]` still changes after it was used.

**What I say:** "Each edge is used once per round. If I use 4 → 2 before 2 → 1, then node 4 gets only the bit of 2, and never hears of 1 and 3. With the edges in the opposite order, Example 2 prints `2 2 1 3 2 2`. I tried it."

**Nuance:** without a good order you would have to repeat the loop until nothing changes. On a long chain that means up to n repetitions.

#### What would you do if the graph had cycles?

**What they are testing:** whether you know the general form of the problem.

**How to reason:** all nodes of a cycle reach the same nodes. So they can be treated as one.

**What I say:** "I'd find the strongly connected components first, which are groups of nodes that can all reach each other. Each group becomes one node, and the graph of groups has no cycles. Then I use the same method. A target group doesn't count 1 but the number of its nodes."

**Nuance:** with different weights `Long.bitCount` is not enough. It is easier to keep one bit per original node: give a group the bits of all its members.

## 10. Follow-up questions the interviewer might ask

**"Only a few nodes are asked for."**
Then one search per question is best: O(n + m) each. For k questions this beats the rounds as long as k is much smaller than n / 64.

**"Count the nodes that can reach u, not those that u can reach."**
Turn all edges around and run the same program. Same complexity.

**"Count only special nodes, for example nodes with a red mark."**
Give bits only to these nodes. With r special nodes there are ⌈r / 64⌉ rounds: O(n + m + (n + m) · r / 64) time.

**"An estimate is enough, but there are ten million nodes."**
Give each node a random number between 0 and 1. For every node compute the smallest number that it can reach. This is a minimum, and minimums can be passed on without a double count, in O(n + m). A node that reaches s nodes has an expected minimum of 1 / (s + 1), so a small minimum means a large set. One run is very rough. Averaging over k independent runs makes it better, at O(k · (n + m)) time.

**"Use eight processor cores."**
The rounds do not depend on each other. Each core gets its own rounds, its own `hit` array and its own counts, and the counts are added at the end. The time is about an eighth plus the sort, if the memory can deliver the data fast enough. Space O(m + 8 · n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

> [!MISTAKE] Adding the counts of the successors
> Example 1 then prints `8 3 2 2 1` instead of `5 3 2 2 1`: 8 reachable nodes in a graph with 5. Example 2 prints 7 instead of 5 for node 4 (both verified).

- **Processing the nodes as n, n − 1, …, 1.** This works for Example 1, because all its edges go from smaller to larger numbers. In Example 2, node 5 comes before its successor 1, and the set of node 1 does not exist yet: Approach 2 stops with a `NullPointerException`. If you skip missing sets, it prints `2 1 1 2 1 1` instead of `2 3 1 5 3 2` (both verified).
- **Taking `boolean[n][n]`.** Java's current implementations use one byte per value in such an array. That is 2.5 GB for n = 50,000.

### Implementation mistakes

- **`1 <<` instead of `1L <<`.** For 40 nodes and the single edge 39 → 40, node 39 should have 2 and all others 1. With the plain 1, node 32 gets 33: its bit is the sign bit of the `int`, and it is copied into the upper half when the value becomes a `long` (verified). Graphs with fewer than 32 nodes do not show this.
- **Forgetting to clear `hit` before a round.** On the chain 1 → 2 → … → 66, node 1 then gets 128 instead of 66 (verified). With up to 64 nodes there is only one round, so small tests do not find it.
- **Forgetting the node itself.** Then no bit is ever set, and Approach 2 prints `0 0 0 0 0 0` for Example 2 (verified).
- **Creating a new array for every join.** One array per node is enough: join each successor into it.

## 12. Pattern recognition

**The pattern:** dynamic programming over a graph without cycles, where the value of a node is a set. If sets are too expensive, pack them into machine words. If the packed table is too large, process it in strips.

**Signals in the problem statement:**

- "For each node, count the nodes that …", and results that can overlap.
- n around 5 · 10^4, too small for a linear solution and too large for a plain quadratic one.
- No cycles.
- An unusual memory limit, or a table that fits barely.

**Related problems in this list:**

- [[cses-longest-flight-route|Longest Flight Route]]: a value per node that is one number, passed on in topological order.
- [[cses-game-routes|Game Routes]]: here adding is right, because paths are counted.
- [[nc-course-schedule-iv|Course Schedule IV]]: "is a before b?" for many pairs, with small n.
- [[cses-corner-subgrid-count|Corner Subgrid Count]]: rows as bitsets, 64 columns per step.
- [[cses-hamming-distance|Hamming Distance]]: strings packed into numbers and compared at once.

**Takeaway:** before you pass a value from node to node, ask whether two values can overlap. If they can, pass on the set.

## 13. 60-second revision card

**Key insight:** what a node reaches is itself plus the union of what its successors reach. Different targets are independent, so 64 of them fit into one `long` per node and round.

**Invariant:** in a round, `hit[v]` is final before it is used, because the edges are ordered from the end of the topological order to its beginning.

**Complexity:** O((n + m) · n / 64) time, O(n + m) space.

**Code skeleton:**

```java title="Reachable Nodes with 64 targets per round"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        int[] waiting = new int[n + 1];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            waiting[b]++;
        }
        int[] order = new int[n];
        int size = 0;
        for (int u = 1; u <= n; u++) if (waiting[u] == 0) order[size++] = u;
        for (int i = 0; i < size; i++) {
            for (int v : next.get(order[i])) if (--waiting[v] == 0) order[size++] = v;
        }
        int[] from = new int[m], to = new int[m];
        int e = 0;
        for (int i = n - 1; i >= 0; i--) {
            for (int v : next.get(order[i])) {
                from[e] = order[i];
                to[e++] = v;
            }
        }
        int[] count = new int[n + 1];
        long[] hit = new long[n + 1];
        for (int first = 1; first <= n; first += 64) {
            Arrays.fill(hit, 0);
            for (int t = first; t < first + 64 && t <= n; t++) hit[t] = 1L << (t - first);
            for (int i = 0; i < m; i++) hit[from[i]] |= hit[to[i]];
            for (int u = 1; u <= n; u++) count[u] += Long.bitCount(hit[u]);
        }
        StringBuilder out = new StringBuilder();
        for (int u = 1; u <= n; u++) out.append(count[u]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Never add counts.
- Do not trust the numbering; sort topologically.
- `1L`, and clear `hit` in every round.
- One bitset per node needs n² bits, 312.5 MB here.

**What to say in one breath:** "Counts of successors can overlap, so I join sets instead of adding numbers. A set is a row of bits, and 64 bits are joined in one step, in reverse topological order. Since targets are independent, I do 64 targets per round and need only one long per node. That's about 80 million joins for the largest input, with linear memory."
