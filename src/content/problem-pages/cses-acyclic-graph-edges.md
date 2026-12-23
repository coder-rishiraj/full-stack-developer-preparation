---
problemId: cses-acyclic-graph-edges
title: Acyclic Graph Edges
source: cses
sourceUrl: https://cses.fi/problemset/task/1756
difficulty: medium
patterns: [advanced-graphs, topological-sort, constructive]
relatedLessons: [a8-topological-sorting, a8-cycle-detection, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get a graph with n nodes, numbered 1 to n, and m edges without a direction. Choose a direction for every edge. When you are done, it must be impossible to start at a node, follow the directed edges, and come back to it. Print every edge with its direction: first the node where it begins, then the node where it ends.

**Example 1** (the CSES example)

- Input: `3 3`, then the edges `1 2`, `2 3`, `3 1`.
- Output: `1 2`, `3 2`, `3 1`.
- Why: from 3 you get to 1 and 2, from 1 to 2, and from 2 to nowhere. With the directions of the input, 1 to 2 to 3 to 1 would be a circle.

**Example 2** (an extra example)

- Input: `4 5`, then the edges `3 1`, `1 4`, `4 3`, `2 4`, `3 2`.
- Output, for example: `3 1`, `1 4`, `3 4`, `2 4`, `3 2`.
- Why: every way ends at node 4 at the latest, because no edge leaves it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- The two ends of an edge are different nodes.
- You can print any valid solution.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise an answer in words, but it never mentions the case that there is none. You will see why.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The final program is tiny. What an interviewer wants is the reason why it is right, so practise saying that.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Draw Example 2 and choose directions by hand until no circle is left. Then do it again in a different way.
3. Look at your two solutions. Is there a node that no edge leaves? Is there one that no edge enters?
4. Think of a rule that decides each edge without looking at the others.
5. Explain in two sentences why your rule can never create a circle.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A circle always comes back to where it started. Think of walking in the mountains: if every step goes uphill, can you ever come back to your starting point?

> [!HINT] Hint 2: the kind of tool you need
> Give every node a height, all different. Let every edge go from the lower node to the higher one. Which heights could you use?

> [!HINT] Hint 3: almost the whole plan
> The nodes already have different numbers. Direct every edge from the smaller to the larger number. Along any way the numbers grow, so you can never return to a node.

**Check yourself before revealing the walkthrough**

- [ ] My answer is valid for a graph with several separate parts
- [ ] It is valid if the same edge is given twice, once in each direction
- [ ] I can prove that no circle is possible, without an example
- [ ] I know whether an answer always exists

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get edges without a direction and have to give each one a direction, so that there's no directed circle. Do I have to keep the order of the edges in the output?

**Interviewer:** Keep it. Print one line per input edge.

**Me:** Can the same pair of nodes appear twice?

**Interviewer:** Yes, that can happen.

**Me:** Then both copies must have the same direction. One in each direction would already be a circle of length two. Can the graph be in several parts?

**Interviewer:** Yes, it doesn't have to be connected.

**Me:** Is there always an answer?

**Interviewer:** Find out.

**Me:** Let me draw the second example and try something.

```mermaid title="Example 2: four nodes, five edges without a direction"
flowchart LR
    3((3)) --- 1((1))
    1 --- 4((4))
    4 --- 3
    2((2)) --- 4
    3 --- 2
```

**Me:** It has the circles 3-1-4 and 4-3-2. If I let all edges at node 4 go into 4, then no circle can pass through 4, because nobody gets out of it again. What's left is 1-3-2, and that's no circle. So this one works. I suspect that it always does.

A directed graph without directed circles is called a **directed acyclic graph**, or DAG. The word **cycle** is the technical term for a circle. An assignment of directions without a cycle is called an acyclic orientation.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | Testing all combinations of directions is impossible. Even one search through the graph per edge is too much. |
| The ends of an edge are different | An edge from a node to itself would always be a cycle. It cannot occur. |
| Any valid solution | I am free to choose the most convenient rule. |
| Time limit 1 s | Fast input, and one `StringBuilder` for up to 2 · 10^5 lines. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One line per input edge, in the same order | I can print while I read. |
| Repeated edges are possible | All copies must get the same direction. One of the official tests has many copies. |
| Several parts are possible | A rule that starts at node 1 and follows edges must also visit the other parts. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input edges look like `a b`, but the order of a and b has no meaning | They have no direction yet. |

### Edge cases I will keep in mind

- One edge: `2 1` / `1 2`.
- The same edge several times: `2 3` / `1 2` / `2 1` / `1 2`.
- Two parts, one of them a circle: `5 4` / `1 2` / `5 4` / `4 3` / `3 5`.
- A graph without any circle: `3 2` / `3 2` / `2 1`.

## 4. Think out loud: from first idea to best solution

> "The slowest idea is to test all combinations of directions. A better one is to add the edges one after another and to turn an edge around if it would close a cycle. Then I ask why that always works, and find that any fixed order of the nodes gives me all directions at once. And an order of the nodes is already there: their numbers."

### Approach 1: Try all combinations of directions (too slow)

#### What I say out loud

> "Each edge has two possible directions, so there are 2^m combinations. I go through them, and for each one I check whether the directed graph has a cycle. I stop at the first one that has none."

#### Intuition

A combination is a number in binary: bit i says whether edge i is turned around. Counting up from 0 goes through all of them.

To test for a cycle, take away a node that no edge points to. It cannot be on a cycle, because a cycle has an edge into each of its nodes. Then its edges are gone too, and maybe another node is free now. If you can take away all nodes, there is no cycle. If you get stuck, every remaining node has an edge into it from another remaining node, and following these edges backwards must repeat a node: a cycle. This is the idea behind the method in [[a8-cycle-detection|Cycle Detection]].

#### Algorithm

1. Start with the combination 0: all edges as given.
2. Test it: remove nodes without incoming edges, round by round.
3. If nodes are left over, add 1 to the combination and test again.
4. Print the edges with their directions.

#### Why it is correct

- **Only valid answers:** the printed combination has passed the test.
- **It finds one:** all combinations are tried. That at least one of them passes is not proved yet. Approach 2 does that.

#### Dry run

Example 2. The edges are 0: 3-1, 1: 1-4, 2: 4-3, 3: 2-4, 4: 3-2.

| Combination | Edges turned around | Test | Nodes left |
|---|---|---|---|
| 000 | none | no node is free | 4: cycle |
| 001 | edge 0: now 1 to 3 | 1 can go, then nobody | 3: cycle |
| 010 | edge 1: now 4 to 1 | no node is free | 4: cycle |
| 011 | edges 0 and 1 | no node is free | 4: cycle |
| 100 | edge 2: now 3 to 4 | 3, then 1 and 2, then 4 | 0: no cycle |

It prints `3 1`, `1 4`, `3 4`, `2 4`, `3 2` after five tests.

#### Java code

```java title="Approach 1: all combinations of directions (only for small graphs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
        }

        int turned = 0;                                  // bit i set: edge i goes from b to a
        while (!acyclic(n, a, b, turned)) turned++;      // some choice always works, so this ends

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            boolean turn = (turned >> i & 1) == 1;
            out.append(turn ? b[i] : a[i]).append(' ').append(turn ? a[i] : b[i]).append('\n');
        }
        System.out.print(out);
    }

    /** Takes away nodes that no remaining edge points to. Without a cycle, all n nodes go. */
    static boolean acyclic(int n, int[] a, int[] b, int turned) {
        boolean[] gone = new boolean[n + 1];
        int left = n;
        boolean changed = true;
        while (changed) {
            changed = false;
            boolean[] pointedTo = new boolean[n + 1];
            for (int i = 0; i < a.length; i++) {
                boolean turn = (turned >> i & 1) == 1;
                int from = turn ? b[i] : a[i], to = turn ? a[i] : b[i];
                if (!gone[from]) pointedTo[to] = true;
            }
            for (int v = 1; v <= n; v++) {
                if (!gone[v] && !pointedTo[v]) {
                    gone[v] = true;
                    left--;
                    changed = true;
                }
            }
        }
        return left == 0;
    }
}
```

#### Time complexity

**O(2^m · n · (n + m)) in the worst case.** There are 2^m combinations, and a test has up to n rounds with n + m steps each. Most graphs have many good combinations, so the search often stops early, but not always. For separate triangles that are given as circles I counted 74 tests with 9 edges, 4,682 with 15 edges and 37,450 with 18 edges. Three more edges multiply the number by 8. The `int` that stores the combination ends at 31 edges anyway.

#### Space complexity

**O(n + m)** for the edges and two arrays of n marks.

#### The bridge to the next approach

> "When a combination fails, I throw away everything and start again, even if only the last edge was wrong. Better: decide the edges one by one, and make sure that there's never a cycle. A new edge from a to b closes a cycle exactly if there is already a way from b back to a. In that case I turn it around. Could the other direction close a cycle too? Then there would also be a way from a to b. Together with the way from b to a, that would have been a cycle before."

### Approach 2: Add the edges one by one (correct, but too slow)

#### What I say out loud

> "I keep a directed graph that never has a cycle. For each new edge a, b I search whether b can already reach a. If not, a to b is safe. If yes, I use b to a."

#### Intuition

Think of one-way streets that are put up one after another. Before you put up a sign from a to b, you check whether somebody at b can already drive to a. If they can, the new street would let them drive in circles, so you turn the sign around.

This approach also answers the open question: an answer always exists, because one of the two directions is always safe.

#### Algorithm

1. Start without edges.
2. For each edge a, b: search from b along the directed edges. If a is found, swap a and b.
3. Add the edge from a to b and print it.

#### Why it is correct

- **Invariant:** the directed graph has no cycle. At the start there are no edges.
- **If b cannot reach a:** a new cycle would have to use the new edge a to b, and then a way from b to a. There is none.
- **If b can reach a:** the edge b to a is added. A new cycle would need a way from a to b. If that existed, then a to b and b to a together would have been a cycle before, against the invariant.

#### Dry run

Example 2.

| Edge | Can the second node reach the first? | Printed | Directed edges so far |
|---|---|---|---|
| 3 1 | 1 to 3: no | 3 1 | 3→1 |
| 1 4 | 4 to 1: no | 1 4 | 3→1, 1→4 |
| 4 3 | 3 to 4: yes, 3→1→4 | 3 4 | 3→1, 1→4, 3→4 |
| 2 4 | 4 to 2: no | 2 4 | and 2→4 |
| 3 2 | 2 to 3: no, 2 only leads to 4 | 3 2 | and 3→2 |

One edge was turned around. This is the same answer as in Approach 1.

#### Java code

```java title="Approach 2: add the edges one by one (only for small graphs)"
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
        List<List<Integer>> next = new ArrayList<>();    // the edges directed so far
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            if (canReach(b, a, next, n)) {               // a -> b would close a cycle
                int t = a;
                a = b;
                b = t;
            }
            next.get(a).add(b);
            out.append(a).append(' ').append(b).append('\n');
        }
        System.out.print(out);
    }

    /** Is there a way from start to goal along the edges directed so far? */
    static boolean canReach(int start, int goal, List<List<Integer>> next, int n) {
        boolean[] seen = new boolean[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[start] = true;
        queue.add(start);
        while (!queue.isEmpty()) {
            int u = queue.remove();
            if (u == goal) return true;
            for (int v : next.get(u)) {
                if (!seen[v]) {
                    seen[v] = true;
                    queue.add(v);
                }
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(m · (n + m)).** Every edge needs one search, and a search may walk through everything added so far. For a chain whose edges are given from the far end I counted 498,501 steps along edges for n = 1,000 and 1,997,001 for n = 2,000. With m = 2 · 10^5 this can grow to around 10^10 steps, far too many for one second.

#### Space complexity

**O(n + m)** for the directed graph, the marks and the queue.

#### The bridge to the next approach

> "This works for every order of the edges, and it needs a search each time to find out who comes before whom. What if I decide that once, for all nodes, before I look at the edges? I line up the nodes in a row. Every edge goes from the node further left to the node further right. Then I never go left, so I never come back. Which row? Any row. The first one that comes to my mind is the order in which a search visits the nodes."

### Approach 3: Number the nodes in the order of a visit

#### What I say out loud

> "I run a breadth-first search and give each node a ticket when it's found: 1, 2, 3 and so on. When the search ends and some node has no ticket, I start again from there. Every edge goes from the smaller ticket to the larger one."

#### Intuition

Think of the tickets as heights. Every edge goes uphill. A walk that only goes uphill never comes back to its start. How the heights were given out does not matter, as long as no two nodes have the same one.

```text
Example 2: tickets from a search that starts at node 1

node     1   3   4   2
ticket   1   2   3   4

edges:   1 --> 3         (3-1)
         1 ------> 4     (1-4)
             3 --> 4     (4-3)
                 4 --> 2 (2-4)
             3 ------> 2 (3-2)
```

All arrows point to the right. An arrangement like this is a **[[a8-topological-sorting|topological order]]**. Usually the directions are given and one looks for the order. Here we choose the order and get the directions.

#### Algorithm

1. Build the neighbour lists.
2. For each node without a ticket: give it the next ticket, and visit everything that can be reached from it, giving tickets on the way.
3. Print each edge from the smaller to the larger ticket.

#### Why it is correct

- **No cycle:** the tickets grow with every step along a directed edge. After one or more steps you are at a node with a larger ticket than at the start, so it is a different node.
- **Every edge gets a direction:** all nodes have a ticket, and no two have the same one.

#### Dry run

Example 2. The neighbours are 1: `[3, 4]`, 2: `[4, 3]`, 3: `[1, 4, 2]`, 4: `[1, 3, 2]`.

| Taken out | New tickets | Queue after |
|---|---|---|
| start | 1 gets 1 | 1 |
| 1 | 3 gets 2, 4 gets 3 | 3, 4 |
| 3 | 2 gets 4 | 4, 2 |
| 4 | none | 2 |
| 2 | none | empty |

The edges become `1 3`, `1 4`, `3 4`, `4 2`, `3 2`. This is a different valid answer.

#### Java code

```java title="Approach 3: tickets from a breadth-first search"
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
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
        }
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            next.get(a[i]).add(b[i]);
            next.get(b[i]).add(a[i]);
        }

        int[] ticket = new int[n + 1];                   // 1 for the first node found; 0 = not found
        int tickets = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 1; start <= n; start++) {       // the graph can have several parts
            if (ticket[start] != 0) continue;
            ticket[start] = ++tickets;
            queue.add(start);
            while (!queue.isEmpty()) {
                for (int v : next.get(queue.remove())) {
                    if (ticket[v] == 0) {
                        ticket[v] = ++tickets;
                        queue.add(v);
                    }
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            boolean keep = ticket[a[i]] < ticket[b[i]];
            out.append(keep ? a[i] : b[i]).append(' ').append(keep ? b[i] : a[i]).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n + m).** Each node is put into the queue once, and each edge is looked at from both ends. For the largest input that is about half a million steps.

#### Space complexity

**O(n + m)**: 2m entries in the lists, and arrays for the edges, the tickets and the queue.

#### The bridge to the next approach

> "Look at the proof. It uses only that the tickets are different. It never uses that they come from a search. So the whole search is unnecessary, if I already have different numbers for the nodes. And I do: 1 to n."

### Approach 4: From the smaller to the larger number (recommended)

#### What I say out loud

> "The nodes are numbered from 1 to n, and all numbers are different. I direct every edge from the smaller number to the larger one. Along any path the numbers go up, so I can't come back to where I started. I don't need to store the graph at all."

#### Intuition

This is Approach 3 with the tickets that came with the input.

```mermaid title="Example 2: all edges go from the smaller to the larger number"
flowchart LR
    1((1)) --> 3((3))
    1 --> 4((4))
    2((2)) --> 3
    2 --> 4
    3 --> 4
```

Notice that nothing leaves node 4, and nothing enters node 1 or node 2. In every graph the largest number of a part has no outgoing edge, so it is a dead end.

#### Algorithm

For each edge a, b: print the smaller of the two numbers, then the larger.

#### Why it is correct

- **No cycle.** Suppose there were one: v₁ → v₂ → … → v_k → v₁. Every edge goes to a larger number, so v₁ < v₂ < … < v_k < v₁. Then v₁ would be smaller than itself, and that is impossible.
- **Every edge is directed.** The two ends are different, so one of them is smaller.
- **Copies agree.** The direction depends only on the two numbers, so all copies of an edge get the same one.
- **An answer always exists,** because this rule works for every graph.

**The 20-second version to say to the interviewer:**

> "Every edge goes from the smaller to the larger number. If there were a cycle, the numbers would grow all the way around, and at the end I'd be back at the number I started with. A number can't be larger than itself. So there's no cycle, for any graph. One pass over the edges, O(m)."

#### Dry run

Example 2.

| Edge | Smaller | Larger | Printed |
|---|---|---|---|
| 3 1 | 1 | 3 | 1 3 |
| 1 4 | 1 | 4 | 1 4 |
| 4 3 | 3 | 4 | 3 4 |
| 2 4 | 2 | 4 | 2 4 |
| 3 2 | 2 | 3 | 2 3 |

#### Java code

```java title="Approach 4: from the smaller to the larger number (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        st.nextToken();                                  // n is not needed
        int m = Integer.parseInt(st.nextToken());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            out.append(Math.min(a, b)).append(' ').append(Math.max(a, b)).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(m).** One comparison and one line of output per edge, so 2 · 10^5 small steps. Reading and printing take nearly all of the time.

#### Space complexity

**O(1)** besides the output. The output text has O(m) characters times the length of a number. I collect it in a `StringBuilder` only to print it at once.

## 5. Comparison table

n = nodes, m = edges. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All combinations | depends on the order of the edges | O(2^m · n · (n + m)) | O(n + m) |
| 2. Edge by edge | O(m · (n + m)) | O(m · (n + m)) | O(n + m) |
| 3. Tickets from a search | O(n + m) | O(n + m) | O(n + m) |
| 4. Smaller to larger number | O(m) | O(m) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All combinations | No idea needed | Only for about 20 edges | As a reference for tests |
| 2. Edge by edge | Keeps the given direction as long as possible; edges can arrive over time | One search per edge | When given directions should be kept |
| 3. Tickets from a search | Works for nodes without numbers; from the start of the search, every node of its part can be reached | Needs the whole graph in memory | When all ways should lead away from one node |
| 4. Smaller to larger number | One line, no graph | None for this task | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, with its proof. Mention in one sentence that any order of the nodes would do.

**Is it optimal?** Yes. Every edge has to be read and printed, so Ω(m) is a lower bound.

**When another one is better in practice:** Approach 3, if the directions should also have a meaning, for example "away from the main entrance". Each node except the start of its part was found by a neighbour with a smaller ticket, so it can be reached from that start.

**Where to stop:** immediately after the proof. Do not add checks for cycles to the program. The proof has done that work.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n only because it stands in the input. The program doesn't need it."

> "I print while I read. There's no list, no array, no graph."

> "`Math.min` first, then `Math.max`. If both were equal, the edge would be a loop, and the statement excludes that."

### Testing out loud

**Example 1 (normal case):** `1 2`, `2 3`, and `3 1` becomes `1 3`. From 1 you get to 2 and 3, from 2 to 3, from 3 nowhere. This differs from the output in the statement, and both are valid.

**One edge:** `2 1` / `1 2`. Prints `1 2`. Correct.

**The same edge several times:** `2 3` / `1 2` / `2 1` / `1 2`. Prints `1 2` three times. All copies agree, so there is no cycle of length two.

**Two parts, one of them a circle:** `5 4` / `1 2` / `5 4` / `4 3` / `3 5`. Prints `1 2`, `4 5`, `3 4`, `3 5`. The circle 3-4-5 is broken: nothing leaves 5. Correct.

**A graph without any circle:** `3 2` / `3 2` / `2 1`. Prints `2 3` and `1 2`. Correct, any choice would be.

**Official tests:** Approaches 2, 3 and 4 give valid answers for the 4 CSES tests stored with this site. I ran Approach 1 on three of them. The fourth has 100 edges, which is too many for it. My own largest test has n = 10^5 and m = 2 · 10^5.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Copies of edges, several parts, does an answer exist? |
| First ideas | 5 min | All combinations; edge by edge, with the argument that one direction is safe |
| The rule | 4 min | A row of nodes, all edges to the right |
| The proof | 3 min | Numbers grow around a cycle |
| Code and trace | 5 min | One loop, Example 2, copies |
| Challenges and follow-ups | 20 min | This is where the interview takes place |
| Reserve | 6 min | |

**Where the time should go:** into the proof and the follow-ups. The program itself takes two minutes, so expect the interviewer to change the problem.

**If you get stuck:**

1. Look at a finished solution of a small example. Find the node that no edge leaves, remove it, and look again. You are building an order.
2. Ask what a cycle needs. It needs to come back, so look for something that can only grow.

## 9. Interviewer challenges

### About the answer and its proof

#### Your answer differs from the expected output. How do you know it is right?

**What they are testing:** whether you can argue instead of comparing.

**How to reason:** the statement accepts any valid solution. So the answer has to be checked for its properties: the same edges, and no cycle.

**What I say:** "The statement allows any solution. I'd test mine with a checker. It compares each line with the input edge, in either direction, and then runs a topological sort on the directed graph. If all nodes come out, there's no cycle. And for this rule I have a proof."

**Nuance:** a test that compares the text with one fixed output would reject correct programs.

#### Would the levels of a breadth-first search do, instead of tickets?

**What they are testing:** whether you noticed that the values must be different.

**How to reason:** two neighbours can have the same distance from the start. The rule "smaller to larger" says nothing about them.

**What I say:** "Not without a rule for equal levels. Take a node 1 that is connected to 2, 3 and 4, which form a circle. All three have the same level. If I turn around each edge with equal levels, I get 3 to 2, 2 to 4, 4 to 3: a cycle. With the node number as a tie-break it's fine again, because then all pairs (level, number) are different."

**Nuance:** I ran this version, and the cycle does appear.

#### Can every acyclic choice of directions be described by an order of the nodes?

**What they are testing:** the connection between the two ideas.

**How to reason:** one direction is the proof above. For the other, think about what a topological sort does.

**What I say:** "Yes. A directed graph without cycles has a topological order, and in it all edges go to the right. So each valid answer comes from at least one order. Several orders can give the same answer, for example if two nodes are not connected."

**Nuance:** for a graph in which all pairs are connected, each of the n! orders gives a different answer. There are then exactly n! valid answers out of 2^(n(n − 1)/2) combinations.

## 10. Follow-up questions the interviewer might ask

**"Some edges already have a direction. Complete the others."**
Sort the nodes topologically with the given directed edges only. If that fails, there is no answer, because those edges contain a cycle. Otherwise direct the free edges along this order. O(n + m) time and space.

**"Now make the graph strongly connected: everybody can reach everybody."**
That is the opposite wish, and it is not always possible. It works exactly if the graph is connected and has no edge whose removal would split it (a bridge). A depth-first search gives the directions in O(n + m). See [[cses-strongly-connected-edges|Strongly Connected Edges]].

**"Make the longest directed path as short as possible."**
If the nodes can be coloured with k colours so that neighbours differ, direct each edge from the smaller to the larger colour. Then no path has more than k nodes. The best value is the smallest possible number of colours, and finding that is NP-hard in general.

**"The edges arrive one by one, and I want to keep the given direction whenever that is possible."**
That is Approach 2: one reachability search per edge, O(n + m) each. There are better methods that maintain a topological order while edges are added, but they are research topics, not interview code.

**"Count the valid answers."**
For a small graph, count recursively over sets of nodes. In general this is a hard counting problem. For a tree the answer is 2^(n − 1), because no choice creates a cycle.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing the edges as they are given.** Example 1 is a circle in the input and stays one.
- **Looking for the case without a solution.** There is none. If you plan an `IMPOSSIBLE` branch, you have not found the proof yet.
- **Using equal values.** Levels, degrees or colours can be the same for two neighbours. The proof needs different values at the two ends of every edge.

### Implementation mistakes

> [!MISTAKE] Starting a search only from node 1
> If you use Approach 3 without the loop over all start nodes, the nodes of other parts keep the ticket 0. For `5 4` / `1 2` / `5 4` / `4 3` / `3 5` the program then prints `1 2`, `4 5`, `3 4`, `5 3` (verified). The last three lines are a cycle.

- **Dealing with each copy of an edge on its own.** If the direction depends on the order in the input line, `1 2` and `2 1` become a cycle of length two.
- **Printing with `System.out.println` for each edge.** That is up to 2 · 10^5 separate calls. One `StringBuilder` is faster.

## 12. Pattern recognition

**The pattern:** a construction that prevents cycles by giving every node a rank. If every step increases the rank, nobody can come back.

**Signals in the problem statement:**

- "Choose a direction for each edge" and "acyclic".
- "Print any valid solution", and no word about impossible cases.
- Limits so large that only one pass is possible, on a problem that sounds like a search.

**Related problems in this list:**

- [[cses-course-schedule|Course Schedule]]: here the directions are given, and the order is wanted.
- [[cses-strongly-connected-edges|Strongly Connected Edges]]: directions with the opposite goal.
- [[cses-even-outdegree-edges|Even Outdegree Edges]]: directions with a condition on every node.
- [[cses-building-teams|Building Teams]]: another assignment that must be right for every edge, and there it can fail.
- [[cses-longest-flight-route|Longest Flight Route]]: what a graph without cycles is good for.

**Takeaway:** to prove that something has no cycle, find a value that grows with every step.

## 13. 60-second revision card

**Key insight:** direct every edge from the smaller to the larger node number. Any order of the nodes would work, and this one is free.

**Invariant:** along every directed path the node numbers grow.

**Complexity:** O(m) time, O(1) auxiliary space.

**Code skeleton:**

```java title="Acyclic Graph Edges in one pass"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        st.nextToken();
        int m = Integer.parseInt(st.nextToken());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            out.append(Math.min(a, b)).append(' ').append(Math.max(a, b)).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- The proof needs different values at both ends of each edge.
- Copies of an edge must agree.
- If you use a search, start it in every part of the graph.

**What to say in one breath:** "I direct every edge from the smaller number to the larger one. Around a cycle the numbers would have to grow all the time and still end where they started, and that's impossible. So the graph is acyclic, whatever the input is. O(m)."
