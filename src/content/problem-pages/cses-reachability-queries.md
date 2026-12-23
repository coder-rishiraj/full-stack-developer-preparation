---
problemId: cses-reachability-queries
title: Reachability Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2143
difficulty: hard
patterns: [advanced, strongly-connected-components, bitset, topological-order]
relatedLessons: [a8-scc, a8-topological-sorting, a8-bfs, a13-bitmasking, a13-set-bit]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a directed graph with n nodes and m edges. Each edge can be used in one direction only, from a to b. Then there are q questions of the form "can you get from node a to node b?". You may use as many edges as you like.

Print `YES` or `NO` for each question, in the order of the input.

**Example 1** (the CSES example)

- Input: `4 4 3`, then the edges `1 2`, `2 3`, `3 1`, `4 3`, then the questions `1 3`, `1 4`, `4 1`
- Output: `YES`, `NO`, `YES`
- Why: 1 → 2 → 3 is a way. No edge leads to node 4, so nobody else gets there. From 4 you can go 4 → 3 → 1.

**Example 2** (an extra example)

- Input: `6 7 4`, then the edges `1 2`, `2 1`, `2 3`, `3 4`, `4 3`, `5 4`, `5 6`, then the questions `1 4`, `4 1`, `5 3`, `1 6`
- Output: `YES`, `NO`, `YES`, `NO`
- Why: 1 → 2 → 3 → 4 is a way. From 4 you only get to 3 and back. 5 → 4 → 3 is a way. Only node 5 has an edge to node 6.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5 · 10^4 and 1 ≤ m, q ≤ 10^5.
- The two ends of an edge are different.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say that the edges are all different, so the same edge may appear twice.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question sounds like a basic one. The difficulty is that it is asked 100,000 times.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw Example 2. Write next to each node the full list of nodes that it can reach.
3. Compare these lists. Which nodes have the same list? How could you build one list from others?
4. Say a first solution, and estimate its number of steps for the largest input.
5. How much memory do you need for one yes or no for every pair of nodes? Compute it in megabytes.
6. Write a solution, and test it with both examples and with a line of 70 nodes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> What a node can reach is the node itself, plus everything that its direct neighbours can reach. When does this rule work well, and what goes wrong if there is a circle?

> [!HINT] Hint 2: the kind of tool you need
> Nodes that can reach each other have the same answer to every question, so treat each such group as one node. A yes or no needs only one bit, and a `long` has 64 of them. One operation can join 64 answers.

> [!HINT] Hint 3: almost the whole plan
> Find the strongly connected components, numbered so that edges never lead to a smaller number. Go through them from the last to the first, and join the bits of the direct successors. To save memory, ask only about 64 target groups at a time, with one `long` per group, and answer all questions with these targets before you go on.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right answers
- [ ] The question `3 3` gives YES
- [ ] In a line 1 → 2 → … → 70, the question `40 8` gives NO
- [ ] I know how much memory my solution needs for 50,000 nodes
- [ ] I can say how many steps it takes for the largest input

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get a directed graph and many questions about it. Do I know all questions before I have to answer the first one?

**Interviewer:** You read them from the input. You may read all of them first.

**Me:** Good, that may help me later. The graph never changes between the questions?

**Interviewer:** It doesn't change.

**Me:** What about a question with a = b? I'd say YES, because I am there already.

**Interviewer:** Yes. A way without any edge counts.

**Me:** Let me work out Example 2 by hand, and write down everything that each node reaches.

```mermaid title="Example 2"
flowchart LR
    N1["1"] --> N2["2"]
    N2 --> N1
    N2 --> N3["3"]
    N3 --> N4["4"]
    N4 --> N3
    N5["5"] --> N4
    N5 --> N6["6"]
```

```text
node 1:   1 2 3 4
node 2:   1 2 3 4        the same as node 1
node 3:       3 4
node 4:       3 4        the same as node 3
node 5:       3 4 5 6
node 6:             6
```

**Me:** Nodes 1 and 2 can reach each other, so they have the same list. The same holds for 3 and 4. And the list of node 5 is node 5 itself, the list of 4, and the list of 6. So lists can be built from other lists.

**Interviewer:** How long can the lists get?

**Me:** Up to 50,000 nodes in each of 50,000 lists. That's 2.5 billion entries. As single bits it would be about 312 megabytes. That's a lot, but it's not hopeless.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5 · 10^4 | One bit for each pair is 2.5 · 10^9 bits, about 312 MB. This limit looks chosen for a solution with bits. |
| m, q ≤ 10^5 | One search per question is up to 10^5 · 10^5 = 10^10 steps. |
| Edges have one direction | "a reaches b" does not mean "b reaches a". Merging connected nodes, as in a graph without directions, gives wrong answers. |
| Time limit 1 s | About 10^8 simple steps. n · m / 64 is about 7.8 · 10^7, so 64 answers per step is what I need. |
| Memory limit 512 MB | A full table of bits fits, but I would like to use less. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All questions may be read first | I can answer them in any order, and print them in the right order at the end. |
| The graph doesn't change | I can prepare something once and use it for all questions. |
| a = b is answered with YES | Every node reaches itself. My bits must start with that. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same edge may appear twice | The statement doesn't exclude it. It must not break anything. |

### Edge cases I will keep in mind

- A question with a = b, also for a node without edges.
- The same edge twice.
- Two parts of the graph without a connection.
- One circle through all nodes: every answer is YES.
- A line of 70 nodes: more groups than one `long` has bits.
- A line of 50,000 nodes: the longest path, and the most groups.

## 4. Think out loud: from first idea to best solution

> "One search answers one question. The same search answers all questions with the same start. But 50,000 different starts are still too many. So I look at how the answers of different nodes are related: a node reaches what its neighbours reach. With circles that rule runs in circles too, so I first merge nodes that reach each other. Then I can build the answers from the end to the front, 64 at a time. At last I turn the order of the work around, so that I don't have to keep all of them in memory."

### Approach 1: One search per question (too slow)

#### What I say out loud

> "For each question I start at a and visit everything that I can reach. If I come to b, the answer is YES. If the search ends without b, it's NO."

#### Intuition

This is a [[a8-bfs|breadth-first search]]: a queue holds the nodes that were found, and each one is marked, so that it is put into the queue only once. The marks also make sure that the search ends if there is a circle.

```text
question 4 1 in Example 2

queue:   4            edge 4 -> 3, new
queue:   4 3          edge 3 -> 4, marked already
                      the queue is used up, 1 was not found: NO
```

#### Algorithm

1. Store for each node a list of its edges: `head[v]` is the first edge of v, `next[e]` is the edge after e, and `end[e]` is the node that edge e leads to. The number 0 ends a list.
2. For each question, mark a and put it into the queue.
3. Take the nodes from the queue in order. If the node is b, return true. Otherwise put all its unmarked neighbours into the queue.
4. If the queue is used up, return false.

#### Why it is correct

A node gets into the queue only over an edge from a node that was reached before. So everything in the queue can be reached from a. And nothing is missed: on any way from a to b, take the first node that is not in the queue. The node before it is in the queue, so all its edges were looked at. This is a contradiction.

#### Dry run

Example 2.

| Question | Nodes taken from the queue | Answer |
|---|---|---|
| 1 4 | 1, 2, 3, 4 | YES |
| 4 1 | 4, 3 | NO |
| 5 3 | 5, 6, 4, 3 | YES |
| 1 6 | 1, 2, 3, 4 | NO |

The first and the last question make the same search. The four searches look at 14 edges.

#### Java code

```java title="Approach 1: one search per question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        head = new int[n + 1];                              // head[v] = first edge that leaves v, 0 = none
        next = new int[m + 1];                              // next[e] = the edge after e in the same list
        end = new int[m + 1];                               // end[e] = the node that edge e leads to
        for (int e = 1; e <= m; e++) {
            int a = read(in);
            end[e] = read(in);
            next[e] = head[a];
            head[a] = e;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) out.append(canReach(read(in), read(in), n) ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    static boolean canReach(int a, int b, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[a] = true;
        queue[size++] = a;
        for (int i = 0; i < size; i++) {
            if (queue[i] == b) return true;
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (seen[end[e]]) continue;
                seen[end[e]] = true;
                queue[size++] = end[e];
            }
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

**O(q · (n + m))** in the worst case. A question with the answer NO has to look at everything that a can reach.

I counted the edges for a graph in which 999 nodes all reach each other, and all questions ask for a node that can't be reached. With n = 1,000, m = 1,998 and q = 2,000, the program looks at 3,996,000 edges, which is q · m. With all three numbers about twice as large, it is 15,992,000. For the largest input this grows to about 10^10, more than a minute at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the lists of edges, the marks and the queue. The output takes O(q) more.

#### The bridge to the next approach

> "The questions 1 4 and 1 6 both start at node 1. My second search finds the same nodes as the first one. The marks of one search already contain the answer for every target. So I should sort the questions by their start, and search once for each start."

### Approach 2: One search per start (too slow)

#### What I say out loud

> "I read all questions first, and collect those with the same start in a list. For each start that somebody asks about, I search once without stopping early. Then I look up all targets in the marks."

#### Intuition

This works because I may answer the questions in any order, as long as I print them in the original order. Answering in an order of my own choice is called working **offline**.

```text
start 1:   questions 1 and 4     one search:   1 2 3 4     4 yes, 6 no
start 4:   question 2            one search:   4 3         1 no
start 5:   question 3            one search:   5 6 4 3     3 yes
```

#### Algorithm

1. Read the edges and all questions. `firstQuery[a]` and `nextQuery[i]` form a list of the questions with the start a.
2. For each node a with at least one question: mark all nodes that can be reached from a.
3. For each question i in the list of a: `yes[i]` is the mark of `target[i]`.
4. Print the answers in the order of the input.

#### Why it is correct

The search is the one from Approach 1, without the early stop. So at its end, a node is marked exactly if it can be reached from a. Each question is in the list of its start, so each one gets an answer.

#### Dry run

Example 2.

| Start | Marked nodes, in the order found | Questions of this start | Answers |
|---|---|---|---|
| 1 | 1, 2, 3, 4 | `1 6` and `1 4` | NO, YES |
| 4 | 4, 3 | `4 1` | NO |
| 5 | 5, 6, 4, 3 | `5 3` | YES |

The three searches look at 11 edges instead of 14. The program prints `YES`, `NO`, `YES`, `NO`.

#### Java code

```java title="Approach 2: one search per start (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        head = new int[n + 1];                              // head[v] = first edge that leaves v, 0 = none
        next = new int[m + 1];                              // next[e] = the edge after e in the same list
        end = new int[m + 1];                               // end[e] = the node that edge e leads to
        for (int e = 1; e <= m; e++) {
            int a = read(in);
            end[e] = read(in);
            next[e] = head[a];
            head[a] = e;
        }
        int[] firstQuery = new int[n + 1], nextQuery = new int[q + 1], target = new int[q + 1];
        for (int i = 1; i <= q; i++) {                      // one list of queries for each start
            int a = read(in);
            target[i] = read(in);
            nextQuery[i] = firstQuery[a];
            firstQuery[a] = i;
        }
        boolean[] yes = new boolean[q + 1];
        for (int a = 1; a <= n; a++) {
            if (firstQuery[a] == 0) continue;               // nobody asks about this start
            boolean[] seen = reachableFrom(a, n);
            for (int i = firstQuery[a]; i != 0; i = nextQuery[i]) yes[i] = seen[target[i]];
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(yes[i] ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Marks a and every node that can be reached from a. */
    static boolean[] reachableFrom(int a, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[a] = true;
        queue[size++] = a;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (seen[end[e]]) continue;
                seen[end[e]] = true;
                queue[size++] = end[e];
            }
        }
        return seen;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(s · (n + m) + q)**, where s is the number of different starts. It is at most the smaller one of n and q.

This helps if many questions share a start. In the worst case, s is 50,000, and the searches look at up to 5 · 10^4 · 10^5 = 5 · 10^9 edges. That is only half of Approach 1. In my test with n = 1,000 and 2,000 questions with random starts, it was 1,736,262 edges instead of 3,996,000.

#### Space complexity

**O(n + m + q)** for the edges, the questions and the marks of one search at a time.

#### The bridge to the next approach

> "The searches from different starts still repeat work. In Example 2, the search from 1 and the search from 5 both walk through 3 and 4. If I knew what 4 can reach, I could copy it. A set of nodes can be stored as bits, and joining two sets is then one OR operation for 64 nodes. The only problem is the order: I need the finished set of 4 before I start with 5. In a circle there is no such order, since 3 needs 4 and 4 needs 3. But nodes on a circle have the same set anyway. So I merge them first."

### Approach 3: A set of bits for each group (fast, but needs much memory)

#### What I say out loud

> "I compute the strongly connected components and give them numbers along the edges, so an edge never leads to a smaller number. Then I go through the groups from the largest number down. The set of a group is the group itself, joined with the sets of all groups that it has an edge to. Those are finished already. A question is then a look at one bit."

#### Intuition

**Merging.** A strongly connected component is a largest group of nodes that can all reach each other. If a can reach one node of a group, it can reach all of them. So the question "does a reach b" becomes "does the group of a reach the group of b". [[cses-planets-and-kingdoms|Planets and Kingdoms]] explains the groups and the method with two passes (Kosaraju's algorithm). In short:

- Pass 1 follows the edges as deep as possible, and writes down each node when nothing is left to try from it.
- Pass 2 takes the nodes in the opposite order, and searches against the edges. Each search gives one group.
- The groups are found in an order in which edges between groups lead only from earlier to later ones. [[cses-coin-collector|Coin Collector]] uses the same fact.

**Joining.** After the merge there is no circle left. So the last group has no edge to another group, and I can work from the back to the front.

```mermaid title="Example 2 after the merge: every edge leads to a larger number"
flowchart LR
    G1["group 1: node 5"] --> G2["group 2: node 6"]
    G1 --> G4["group 4: nodes 3, 4"]
    G3["group 3: nodes 1, 2"] --> G4
```

```text
bit for group     4 3 2 1
reach[4]          1 0 0 0       itself
reach[3]          1 1 0 0       itself, and all of reach[4]
reach[2]          0 0 1 0       itself
reach[1]          1 0 1 1       itself, reach[2] and reach[4]
```

Notice that every row is built from rows that are already there. Bit 3 is missing in `reach[1]`: node 5 can't reach the nodes 1 and 2.

**Bits.** A set of up to 50,000 groups is an array of `long` values with 64 bits each. `1L << i` is the number in which only bit i is 1. `x | y` has a 1 wherever x or y has one, so it joins 64 yes-or-no values in one step. `x >> i & 1` reads bit i. Such an array is called a **bitset**.

#### Algorithm

1. Find the groups. `finishOrder` is pass 1 and `findGroups` is pass 2.
2. Make a list of the edges that leave each group.
3. For c from the last group down to 1: create `reach[c]`, and set bit c.
4. For each edge from c to a group d: if bit d is set already, skip the edge. Otherwise join `reach[d]` into `reach[c]`.
5. For each question, read the bit of the group of b in the row of the group of a.

#### Why it is correct

**All rows that are read are finished.** An edge from c to another group d has d > c, and larger numbers are done first.

**The row is right.** From c, I can stay in c, or take a first edge that leaves c and go on from its end. So c reaches itself, and what the groups at the ends of its edges reach. Nothing else is possible.

**The skip is right.** If bit d is set in `reach[c]`, it came from c itself (then the edge stays inside the group), or from the row of some group that reaches d. This row contains everything that d reaches, and it was joined completely.

**A question about nodes is answered by the groups:** if a reaches b, the group of a reaches the group of b. The other way round, the way between the groups can be completed inside the groups, since everybody reaches everybody there.

#### Dry run

Example 2. Pass 1 finishes the nodes in the order 4, 3, 2, 1, 6, 5. Pass 2 starts with node 5 and finds the groups 1: {5}, 2: {6}, 3: {1, 2} and 4: {3, 4}. The bits are written for the groups 4 3 2 1.

| Group c | Edge | Group d | What happens | `reach[c]` |
|---|---|---|---|---|
| 4 | | | own bit | 1000 |
| 4 | 4 → 3 and 3 → 4 | 4 | bit 4 is set: skip | 1000 |
| 3 | | | own bit | 0100 |
| 3 | 2 → 3 | 4 | join 1000 | 1100 |
| 3 | 2 → 1 and 1 → 2 | 3 | bit 3 is set: skip | 1100 |
| 2 | | | own bit | 0010 |
| 1 | | | own bit | 0001 |
| 1 | 5 → 6 | 2 | join 0010 | 0011 |
| 1 | 5 → 4 | 4 | join 1000 | 1011 |

| Question | Groups | Bit | Answer |
|---|---|---|---|
| 1 4 | 3 and 4 | bit 4 of 1100 | YES |
| 4 1 | 4 and 3 | bit 3 of 1000 | NO |
| 5 3 | 1 and 4 | bit 4 of 1011 | YES |
| 1 6 | 3 and 2 | bit 2 of 1100 | NO |

#### Java code

```java title="Approach 3: a set of bits for each group"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // edge e goes from a[e] to b[e]
        for (int e = 1; e <= m; e++) {
            a[e] = read(in);
            b[e] = read(in);
        }
        int[] group = new int[n + 1];
        int groups = findGroups(n, a, b, group);

        int[] from = new int[m + 1], head = new int[groups + 1];
        for (int e = 1; e <= m; e++) from[e] = group[a[e]];
        int[] next = lists(from, head);                     // the edges that leave a group
        long[][] reach = new long[groups + 1][];            // bit d of reach[c]: group c can reach group d
        for (int c = groups; c >= 1; c--) {                 // larger numbers are finished already
            reach[c] = new long[groups / 64 + 1];
            reach[c][c / 64] |= 1L << (c % 64);
            for (int e = head[c]; e != 0; e = next[e]) {
                int d = group[b[e]];
                if (has(reach[c], d)) continue;             // d is known, and so is all that d reaches
                for (int w = 0; w < reach[c].length; w++) reach[c][w] |= reach[d][w];
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int x = group[read(in)], y = group[read(in)];
            out.append(has(reach[x], y) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    static boolean has(long[] bits, int d) {
        return (bits[d / 64] >> (d % 64) & 1) == 1;
    }

    /** Numbers the strongly connected components 1, 2, ... so that no edge leads to a smaller number. */
    static int findGroups(int n, int[] a, int[] b, int[] group) {
        int[] order = finishOrder(n, a, b);
        int[] head = new int[n + 1];
        int[] next = lists(b, head);                        // the edges that ARRIVE at a node
        int[] queue = new int[n];
        int groups = 0, size = 0;
        for (int k = n - 1; k >= 0; k--) {                  // the node that finished last comes first
            if (group[order[k]] != 0) continue;
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int e = head[queue[i]]; e != 0; e = next[e]) {
                    if (group[a[e]] != 0) continue;
                    group[a[e]] = groups;
                    queue[size++] = a[e];
                }
            }
        }
        return groups;
    }

    /** Follows the edges as deep as possible. Lists the nodes in the order they are finished. */
    static int[] finishOrder(int n, int[] a, int[] b) {
        int[] unused = new int[n + 1];                      // unused[v] = the next edge of v to try
        int[] next = lists(a, unused);
        boolean[] seen = new boolean[n + 1];
        int[] path = new int[n], order = new int[n];
        int finished = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int v = path[size - 1], e = unused[v];
                if (e == 0) {                               // nothing left to try: v is finished
                    order[finished++] = v;
                    size--;
                    continue;
                }
                unused[v] = next[e];
                if (!seen[b[e]]) {
                    seen[b[e]] = true;
                    path[size++] = b[e];
                }
            }
        }
        return order;
    }

    /** next[i] = the item after i in the list of key[i]. Fills head with the first items. */
    static int[] lists(int[] key, int[] head) {
        int[] next = new int[key.length];
        for (int i = 1; i < key.length; i++) {
            next[i] = head[key[i]];
            head[key[i]] = i;
        }
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m + g · (g + m) / 64 + q)**, where g is the number of groups, at most n. Creating the rows takes g²/64 steps, and each edge joins at most one row of g/64 values.

For the largest input a row has 782 values. With 100,000 edges, that is at most about 7.8 · 10^7 joins. In a test with 50,000 groups and 99,997 edges I counted 78,197,654. This fits into one second, at a rough 10^8 simple steps per second, but without much reserve.

#### Space complexity

**O(g² / 64) `long` values** for the rows, plus O(n + m). For 50,000 groups that is 50,000 · 782 · 8 bytes, about 313 MB. The limit is 512 MB. So it fits, but it is by far the largest part. If the interviewer allows only 256 MB, this program fails.

#### The bridge to the next approach

> "Time is fine, memory is the weak point. Why do I keep all rows? Because a group further to the front may need any of them, and because the questions come at the end. But look at one column of the table: 'who reaches group 7?'. It's computed only from the same column of other rows. The columns don't need each other. So I can compute 64 columns, answer all questions about these 64 targets, and use the same memory for the next 64."

### Approach 4: 64 target groups per round (recommended)

#### What I say out loud

> "I work in rounds. In the first round, the targets are the groups 1 to 64. Each group gets one `long` that says which of these targets it can reach. I fill it from the back to the front, as before. Then I answer all questions whose target is in this round. The next round takes the groups 65 to 128, with the same array."

#### Intuition

Here is the table of Example 2 again, cut into strips of two columns. The real strips have 64 columns.

```text
                 round 1         round 2
targets            2 1             4 3
group 4            . .             1 0
group 3            . .             1 1
group 2            1 0             0 0
group 1            1 1             1 0

questions        1 6             1 4,  4 1,  5 3
```

Notice the dots in round 1. Edges never lead to a smaller number, so the groups 3 and 4 can't reach the targets 1 and 2. Their value is 0, and I don't have to compute it. So a round starts with its last target and not with the last group. On average this saves half of the work.

[[cses-reachable-nodes|Reachable Nodes]] uses the same strips to count how many nodes each node reaches, in a graph without circles.

#### Algorithm

1. Find the groups as in Approach 3.
2. Write the edges between different groups into one array `to`, sorted by the group in which they start. The edges of group c are at the places `start[c]` to `start[c + 1] - 1`.
3. Turn each question into two groups x and y. Its round is `(y - 1) / 64`. Collect the questions of each round in a list.
4. For each round that has a question, with the targets `first` to `last`:
   - For c from `last` down to 1: begin with the own bit `c - first` if c is a target, and with 0 if not. Join `hit[d]` for each edge from c to d. Store the result in `hit[c]`.
   - For each question of the round: the answer is bit `y - first` of `hit[x]`.
5. Print the answers in the order of the input.

#### Why it is correct

**Invariant inside a round:** when group c is computed, `hit[d]` is final for all d > c. For d up to `last` this holds because the loop goes downwards. For d after `last`, the right value is 0. Is it really 0 there? The rounds go upwards, so earlier rounds have only written to smaller numbers. These places have never been written, and Java fills a new array with zeros.

**The formula is the one from Approach 3,** for 64 of the columns. So bit i of `hit[c]` is 1 exactly if group c reaches the group `first + i`.

**Each question** belongs to one round, the one of its target. If a round has no question, it is skipped. No later round needs its values, because each round computes all groups up to `last` again.

**The 30-second version to say to the interviewer:**

> "Nodes that reach each other have the same answers, so I merge them. The merged graph has no circle, and its groups are numbered along the edges. What a group reaches is itself plus what its successors reach, so I go from the back to the front. I do that for 64 targets at a time, with one `long` per group, and answer the questions for these targets before I go on. That's n over 64 rounds times m edges, below 80 million joins, with linear memory."

#### Dry run

Example 2. There are four groups, so one round with `first` = 1 and `last` = 4 is enough. The edges between groups are 3 → 4, 1 → 2 and 1 → 4. The bits are written for the groups 4 3 2 1.

| Group c | Own bit | Joined | `hit[c]` |
|---|---|---|---|
| 4 | 1000 | | 1000 |
| 3 | 0100 | `hit[4]` = 1000 | 1100 |
| 2 | 0010 | | 0010 |
| 1 | 0001 | `hit[2]` = 0010, `hit[4]` = 1000 | 1011 |

| Question | x | y | Bit `y - 1` of `hit[x]` | Answer |
|---|---|---|---|---|
| 1 4 | 3 | 4 | bit 3 of 1100 | YES |
| 4 1 | 4 | 3 | bit 2 of 1000 | NO |
| 5 3 | 1 | 4 | bit 3 of 1011 | YES |
| 1 6 | 3 | 2 | bit 1 of 1100 | NO |

The program prints `YES`, `NO`, `YES`, `NO`. To see several rounds, I also ran it with strips of width 2. Then the values are those of the picture above.

#### Java code

```java title="Approach 4: 64 target groups per round (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int WIDTH = 64;                            // targets per round: the bits of a long

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // edge e goes from a[e] to b[e]
        for (int e = 1; e <= m; e++) {
            a[e] = read(in);
            b[e] = read(in);
        }
        int[] group = new int[n + 1];
        int groups = findGroups(n, a, b, group);

        // The edges between different groups, sorted by the group where they start.
        int[] from = new int[m + 1], head = new int[groups + 1];
        for (int e = 1; e <= m; e++) from[e] = group[a[e]];
        int[] next = lists(from, head);
        int[] start = new int[groups + 2], to = new int[m];
        int size = 0;
        for (int c = 1; c <= groups; c++) {
            start[c] = size;                                // the edges of c are to[start[c] .. start[c + 1] - 1]
            for (int e = head[c]; e != 0; e = next[e]) if (group[b[e]] != c) to[size++] = group[b[e]];
        }
        start[groups + 1] = size;

        int[] x = new int[q + 1], y = new int[q + 1], round = new int[q + 1];
        for (int i = 1; i <= q; i++) {                      // can group x[i] reach group y[i]?
            x[i] = group[read(in)];
            y[i] = group[read(in)];
            round[i] = (y[i] - 1) / WIDTH;
        }
        int rounds = (groups - 1) / WIDTH + 1;
        int[] firstQuery = new int[rounds];
        int[] nextQuery = lists(round, firstQuery);

        boolean[] yes = new boolean[q + 1];
        long[] hit = new long[groups + 1];                  // which targets of this round a group can reach
        for (int r = 0; r < rounds; r++) {
            if (firstQuery[r] == 0) continue;               // nobody asks for these targets
            int first = r * WIDTH + 1, last = Math.min(first + WIDTH - 1, groups);
            for (int c = last; c >= 1; c--) {               // groups after last cannot reach any target
                long bits = c >= first ? 1L << (c - first) : 0;
                for (int i = start[c]; i < start[c + 1]; i++) bits |= hit[to[i]];
                hit[c] = bits;
            }
            for (int i = firstQuery[r]; i != 0; i = nextQuery[i]) {
                yes[i] = (hit[x[i]] >> (y[i] - first) & 1) == 1;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(yes[i] ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Numbers the strongly connected components 1, 2, ... so that no edge leads to a smaller number. */
    static int findGroups(int n, int[] a, int[] b, int[] group) {
        int[] order = finishOrder(n, a, b);
        int[] head = new int[n + 1];
        int[] next = lists(b, head);                        // the edges that ARRIVE at a node
        int[] queue = new int[n];
        int groups = 0, size = 0;
        for (int k = n - 1; k >= 0; k--) {                  // the node that finished last comes first
            if (group[order[k]] != 0) continue;
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int e = head[queue[i]]; e != 0; e = next[e]) {
                    if (group[a[e]] != 0) continue;
                    group[a[e]] = groups;
                    queue[size++] = a[e];
                }
            }
        }
        return groups;
    }

    /** Follows the edges as deep as possible. Lists the nodes in the order they are finished. */
    static int[] finishOrder(int n, int[] a, int[] b) {
        int[] unused = new int[n + 1];                      // unused[v] = the next edge of v to try
        int[] next = lists(a, unused);
        boolean[] seen = new boolean[n + 1];
        int[] path = new int[n], order = new int[n];
        int finished = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int v = path[size - 1], e = unused[v];
                if (e == 0) {                               // nothing left to try: v is finished
                    order[finished++] = v;
                    size--;
                    continue;
                }
                unused[v] = next[e];
                if (!seen[b[e]]) {
                    seen[b[e]] = true;
                    path[size++] = b[e];
                }
            }
        }
        return order;
    }

    /** next[i] = the item after i in the list of key[i]. Fills head with the first items. */
    static int[] lists(int[] key, int[] head) {
        int[] next = new int[key.length];
        for (int i = 1; i < key.length; i++) {
            next[i] = head[key[i]];
            head[key[i]] = i;
        }
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m + q + (g / 64) · (g + m))** in the worst case, with g groups. There are at most g/64 + 1 rounds, and each one looks at every group and every edge at most once.

For g = 50,000 there are 782 rounds. With m = 100,000 this gives at most about 1.2 · 10^8 steps. In fact it is less, since a round only goes up to its last target. I counted three graphs with 50,000 groups and about 100,000 edges: 39 to 44 million joins, and 19.6 million values written. At a rough 10^8 simple steps per second, that fits into one second.

#### Space complexity

**O(n + m + q).** The array `hit` has one `long` per group, at most 400 KB. The edges, the groups and the questions take a few megabytes. There is no recursion, so a line of 50,000 nodes is harmless.

## 5. Comparison table

n = nodes, m = edges, q = questions, s = number of different starts (at most the smaller one of n and q), g = number of groups (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One search per question | O(q · (n + m)), less if targets are near | O(q · (n + m)) | O(n + m) |
| 2. One search per start | O(s · (n + m) + q) | O(s · (n + m) + q) | O(n + m + q) |
| 3. A set of bits per group | O(n + m + g · (g + m) / 64 + q) | the same with g = n | O(n + m + g² / 64) |
| 4. 64 targets per round | O(n + m + q + (g / 64) · (g + m)) | the same with g = n | O(n + m + q) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One search per question | Short; needs no preparation | Up to 10^10 steps | For a few questions |
| 2. One search per start | Easy step from Approach 1 | Still up to 5 · 10^9 steps | If only a few different starts occur |
| 3. A set of bits per group | Answers each question at once, in any order | About 313 MB for 50,000 groups | If questions must be answered immediately |
| 4. 64 targets per round | Same speed, a few megabytes | All questions must be known in advance | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain Approach 3 on the way, since it contains the idea. If you are short of time, write Approach 3 and say how you would reduce the memory. It fits into the limits.

**Is it optimal?** It is not linear. No method is known to me that prepares every directed graph in about linear time and memory, and then answers each such question quickly. The factor 1/64 is what makes the quadratic work possible here. That also explains why n is only 50,000, and not 200,000 as in many other graph problems.

**When another one is better in practice:** Approach 3, if the questions arrive one after the other. Approach 1, if there are only a few questions.

**Where to stop:** after Approach 4. You could also use several threads, one for each part of the rounds, because the rounds are independent. That is not needed here.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all edges into the arrays a and b first, because pass 2 needs them in the other direction."

> "The two passes are the usual ones for strongly connected components. I use an explicit path, not recursion."

> "The groups are numbered from 1, along the edges. I write that down as a comment, because the direction of the main loop depends on it."

> "I leave out edges inside a group, and put the others into one array, sorted by their start. The main loop goes over them up to 782 times, so I want to read them one after the other in memory."

> "`1L`, not `1`. With an `int`, a shift by 40 is a shift by 8, and I'd mix up the targets."

> "In the loop, c starts at `last`. The groups after it can't reach any target of this round, and their value is still 0."

> "The answers go into `yes`, and I print them at the end in one piece."

### Testing out loud

**A normal case, Example 1:** the groups are 1: {4} and 2: {1, 2, 3}. The only edge between groups is 1 → 2. `hit[2]` is 10, and `hit[1]` is 11. Question 1 3: group 2 to group 2, YES. Question 1 4: group 2 to group 1, NO. Question 4 1: group 1 to group 2, YES. Correct.

**A question with a = b:** with the one edge 1 → 2, the questions `1 1` and `2 2` give YES, because each group starts with its own bit. `1 2` gives YES, and `2 1` gives NO. Correct.

**The same edge twice:** with 1 → 2 twice and n = 3, the array `to` contains the edge twice. The second join changes nothing. `1 2` gives YES, `1 3` gives NO, and `3 3` gives YES, although node 3 has no edge. Correct.

**Two parts without a connection, 1 → 2 and 3 → 4:** the groups are 1: {3}, 2: {4}, 3: {1}, 4: {2}. For the question `1 4`, x is 3 and y is 2. `hit[3]` is 1100, so bit 1 is 0: NO. `3 4` gives YES. Correct.

**One circle, 1 → 2 → 3 → 1:** there is one group, and no edge between groups. Every question asks for the group itself. All answers are YES. Correct.

**A line of 70 nodes, 1 → 2 → … → 70:** every node is its own group, with the same number. There are two rounds, for the targets 1 to 64 and 65 to 70. The question `1 70` belongs to the second round. The bit of group 70 is passed on down to group 1: YES. The question `70 1` belongs to the first round. The loop starts at 64, so `hit[70]` is still 0: NO. Correct.

**A line of 50,000 nodes:** 782 rounds. The path in pass 1 holds all 50,000 nodes, and the array has room for them. My tests run it in both directions, with 100,000 questions.

**Official tests:** only 2 CSES tests are stored with this site, with 10 and 9 nodes. All four approaches pass both. The first one contains the question `4 4`, with the answer YES. So my tests also compare with a table of all pairs for more than 1,500 random graphs, and use lines, circles and trees of the largest size.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | All questions known, a = b, no changes |
| First ideas | 4 min | One search per question, one per start |
| Merge and join | 7 min | Same answers in a circle, order from the back |
| Bits and memory | 6 min | 313 MB, then strips of 64 targets |
| Code | 13 min | Two passes, edges between groups, rounds |
| Test | 4 min | Example 2, a = b |
| Challenges and follow-ups | 5 min | Direction of the loops, questions one by one |
| Reserve | 2 min | |

**Where the time should go:** first say the plan of the rounds completely, with one small table. Then the code is a loop over groups inside a loop over rounds. The two passes for the groups should be something you can write without much thinking.

**If you get stuck:**

1. Write the list of reachable nodes next to each node of a small graph. Nodes with the same list show you the groups.
2. If you don't get the groups done, solve the task for a graph without circles first. Say that you would merge the circles before.
3. If the rounds confuse you, write Approach 3 with a full table. The change to rounds is small afterwards.

## 9. Interviewer challenges

### About the idea

#### Why do you have to merge the circles? Could you join the sets of the neighbours directly, with a memory for nodes that are done?

**What they are testing:** whether you see that the rule needs an order.

**How to reason:** take the circle 3 → 4 → 3 and start at 3. What is known about 3 when 4 asks for it?

**What I say:** "The first node of a circle asks the second one, and in the end, the last one asks the first one, which isn't finished. If I take its unfinished set, the last node stores a set that is too small, and it stays wrong. In a circle all nodes have the same set. So I compute it once for the whole circle, and then there's always a finished successor."

**Nuance:** you could repeat all joins until nothing changes. That gives the right result, but it may need many rounds over all edges, for example if the edges of a long line come in a bad order.

#### Does this work if the questions come one at a time, and each must be answered before the next one is known?

**What they are testing:** whether you know which part depends on having all questions.

**How to reason:** in which order does Approach 4 answer the questions?

**What I say:** "Approach 4 doesn't work then, since it answers them in the order of their target groups. I'd use Approach 3 and keep the whole table. Every answer is then one look at a bit. The price is about 313 MB. I can halve that: group c only reaches groups with numbers from c on, so the front part of each row is always 0 and need not be stored."

**Nuance:** if memory is tight and only a few targets are interesting, one search against the edges from each of these targets is enough.

### About the program

#### Your rounds have 64 targets. Could they have 64 starts instead?

**What they are testing:** whether you understand the symmetry of the problem.

**How to reason:** turn all edges round. What does the question "can a reach b" become?

**What I say:** "Yes. Then each group stores which of the 64 starts can reach it. I'd go from the first group to the last one, and push the bits along the edges to the successors. The work is the same. I could even choose the side with fewer different groups in the questions, and collect only those in the rounds. Then the number of rounds is the number of different targets divided by 64."

**Nuance:** in the version on this page, a round takes 64 consecutive groups. That's simpler, and the loop can start at the last target of the round. If only a few targets occur, choosing them freely gives fewer rounds.

## 10. Follow-up questions the interviewer might ask

**"What if the edges have no direction?"**
Then "reaches" works both ways, and the question is only whether a and b are in the same connected part. One pass over all nodes gives each part a number, and each question compares two numbers. O(n + m + q) time and O(n + m) space. If edges are added between the questions, use [[cses-road-construction|union-find]].

**"How many nodes can each node reach?"**
Use the same rounds. After each round, add up the sizes of the target groups whose bits are set. If each group has one node, this is the number of ones in `hit[c]`, as in [[cses-reachable-nodes|Reachable Nodes]]. O((g / 64) · (g + m)) for the joins, and with groups of several nodes up to O(g²) for adding up the sizes. O(n + m) space.

**"All questions have the same target."**
One search from the target against the edges marks all nodes that can reach it. O(n + m + q) time, O(n + m) space.

**"Print a way from a to b, not only YES."**
The bits don't contain the way. For one question, search from a and store for each node where it was found from. Then walk back from b. O(n + m) time and space per question. For many questions with short ways this is fine. In general, the output alone can be very long.

**"New edges are added between the questions."**
Adding the edge u → v means: every node that reaches u now also reaches everything that v reaches. With a full table of bits for all nodes, go through all nodes that reach u and don't reach v yet, and join the row of v into theirs. That is O(n² / 64) per new edge in the worst case, with O(n² / 64) space. Circles need no merging in this version, because the rows stay complete after each step.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using union-find.** It forgets the directions. In Example 1 it would say YES for the question `1 4`.
- **Joining sets in a graph with circles.** Some sets are then used before they are complete.
- **Not computing the memory.** A `boolean` table for 50,000 nodes takes about 2.5 GB, because a `boolean` in an array usually takes one byte. As bits it is 313 MB.
- **Thinking that a faster search is enough.** Ten billion steps don't get small by better marks or a better queue.

### Implementation mistakes

> [!MISTAKE] Shifting an int
> `1 << i` works with 32 bits, and the shift uses only the last five binary digits of i. In the line of 70 nodes, the questions `40 8` and `40 33` then give `YES` instead of `NO` (verified). Both examples on this page still give the right answers, because they have fewer than 32 groups.

- **Going through the groups in the wrong direction.** With c from 1 up to `last`, all four answers of Example 2 become `NO` (verified). Each group reads successors that aren't computed yet.
- **Forgetting the own bit.** Without it, no bit is ever set, and every answer is `NO` (verified in Approach 3).
- **Using the node number as the bit.** After the merge, the bits stand for groups. Translate both ends of each question.
- **Printing the answers in the order of the rounds.** Store them, and print them in the order of the input.
- **Creating new marks for 50,000 searches.** Even creating the arrays costs 50,000 · 50,000 = 2.5 · 10^9 steps.

## 12. Pattern recognition

**The pattern:** merge the strongly connected components, then combine results from the back to the front in a graph without circles. The results are sets, stored as bits, so that 64 of them are combined in one step.

**Signals in the problem statement:**

- Many questions of the type "can a reach b" in a directed graph.
- n is at most about 50,000, which is unusually small for a graph problem. n²/64 is then possible.
- A large memory limit.
- The graph may contain circles, but the answer is the same for all nodes of a circle.

**Related problems in this list:**

- [[cses-reachable-nodes|Reachable Nodes]]: the same bits in a graph without circles, to count.
- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: how to find the components.
- [[cses-coin-collector|Coin Collector]]: merges in the same way, and then computes a best sum instead of a set.
- [[cses-flight-routes-check|Flight Routes Check]]: only asks whether everybody reaches everybody.
- [[nc-course-schedule-iv|Course Schedule IV]]: the same question for a small graph, where a table of all pairs is enough.

**Takeaway:** when many yes-or-no results are combined in the same way, put 64 of them into one `long`. And if they don't depend on each other, compute them in strips, so that you never store the whole table.

## 13. 60-second revision card

**Key insight:** a group reaches itself and what its successors reach. With the groups numbered along the edges, go from the back to the front, for 64 targets at a time.

**Invariant:** when group c is computed, `hit[d]` is final for every d > c.

**Complexity:** O(n + m + q + (g / 64) · (g + m)) time with g groups, O(n + m + q) space.

**Code skeleton:**

```java title="Reachability Queries with 64 targets per round"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];
        for (int e = 1; e <= m; e++) { a[e] = read(in); b[e] = read(in); }
        int[] group = new int[n + 1];
        int groups = findGroups(n, a, b, group);
        int[] from = new int[m + 1], x = new int[q + 1], y = new int[q + 1], round = new int[q + 1];
        for (int e = 1; e <= m; e++) from[e] = group[a[e]];
        for (int i = 1; i <= q; i++) {
            x[i] = group[read(in)];
            y[i] = group[read(in)];
            round[i] = (y[i] - 1) / 64;
        }
        int[] head = new int[groups + 1], firstQuery = new int[(groups - 1) / 64 + 1];
        int[] next = lists(from, head), nextQuery = lists(round, firstQuery);
        boolean[] yes = new boolean[q + 1];
        long[] hit = new long[groups + 1];
        for (int r = 0; r < firstQuery.length; r++) {
            if (firstQuery[r] == 0) continue;
            int first = 64 * r + 1;
            for (int c = Math.min(first + 63, groups); c >= 1; c--) {
                hit[c] = c >= first ? 1L << (c - first) : 0;
                for (int e = head[c]; e != 0; e = next[e]) hit[c] |= hit[group[b[e]]];
            }
            for (int i = firstQuery[r]; i != 0; i = nextQuery[i]) yes[i] = (hit[x[i]] >> (y[i] - first) & 1) == 1;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(yes[i] ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Components, numbered along the edges. */
    static int findGroups(int n, int[] a, int[] b, int[] group) {
        int[] unused = new int[n + 1], back = new int[n + 1], stack = new int[n], order = new int[n];
        int[] next = lists(a, unused), nextBack = lists(b, back);
        boolean[] seen = new boolean[n + 1];
        int finished = 0, groups = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[stack[size++] = s] = true;
            while (size > 0) {
                int v = stack[size - 1], e = unused[v];
                if (e == 0) { order[finished++] = v; size--; continue; }
                unused[v] = next[e];
                if (!seen[b[e]]) seen[stack[size++] = b[e]] = true;
            }
        }
        for (int k = n - 1; k >= 0; k--) {
            if (group[order[k]] != 0) continue;
            int size = 0;
            group[stack[size++] = order[k]] = ++groups;
            while (size > 0) {
                for (int e = back[stack[--size]]; e != 0; e = nextBack[e]) {
                    if (group[a[e]] == 0) group[stack[size++] = a[e]] = groups;
                }
            }
        }
        return groups;
    }

    static int[] lists(int[] key, int[] head) {
        int[] next = new int[key.length];
        for (int i = 1; i < key.length; i++) { next[i] = head[key[i]]; head[key[i]] = i; }
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Merge circles first, and translate both ends of each question.
- `1L << i`, not `1 << i`.
- Go downwards over the groups and upwards over the rounds.
- Every group reaches itself.

**What to say in one breath:** "I merge the strongly connected components and number them along the edges. Then what a group reaches is itself plus what its successors reach. I compute that for 64 target groups at a time, with one long per group, from the last group to the first, and answer the questions for these targets. That's m times n over 64, about 80 million steps at most for the joins, with linear memory."
