---
problemId: nc-network-delay-time
title: Network Delay Time
source: neetcode
sourceUrl: https://leetcode.com/problems/network-delay-time/
difficulty: medium
patterns: [advanced-graphs, shortest-path, heap]
relatedLessons: [a8-dijkstra, a8-bellman-ford, a7-priority-queues, a8-graph-representation]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A network has n nodes with the numbers 1 to n. A list `times` describes the links between them. The entry `[u, v, w]` means: a signal that is at node u reaches node v after w units of time. A link works in this direction only.

At time 0, node k sends out a signal. Every node that receives it passes it on at once over all of its links. Return the time at which the last node has received the signal. If some node never receives it, return −1.

**Example 1**

- Input: `times = [[2, 1, 1], [2, 3, 1], [3, 4, 1]]`, `n = 4`, `k = 2`
- Output: `2`
- Why: nodes 1 and 3 receive the signal at time 1, and node 4 receives it from node 3 at time 2.

**Example 2**

- Input: `times = [[1, 2, 1]]`, `n = 2`, `k = 2`
- Output: `-1`
- Why: the only link leads from 1 to 2. The signal starts in node 2 and can't go backwards.

**Example 3** (an extra example)

- Input: `times = [[3, 1, 6], [3, 4, 1], [4, 1, 2], [1, 2, 1], [4, 2, 7], [2, 5, 0]]`, `n = 5`, `k = 3`
- Output: `4`
- Why: the signal reaches node 4 at time 1, node 1 at time 3, node 2 at time 4, and node 5 also at time 4, because the link from 2 to 5 takes no time.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 100, and there are 1 to 6,000 links.
- Every link joins two different nodes, and 0 ≤ w ≤ 100.
- For two nodes u and v there is at most one link from u to v.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. The numbers in this problem are small, and that is a part of the exercise: use them.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 3 and write next to each node when the signal arrives for the first time.
3. Before you code, read the limits again. How many links can there be? How many pairs of nodes? What do these numbers tell you?
4. Write the code, and test it with the link that takes 0 units of time.
5. Test a network in which one node can't be reached.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The signal takes all ways at the same time. So a node receives it at the time of the fastest way. Which of these times is the answer to the question?

> [!HINT] Hint 2: the kind of tool you need
> You need the shortest travel time from k to every node. No link takes negative time, so the nodes can be finished in the order in which the signal reaches them.

> [!HINT] Hint 3: almost the whole plan
> Store the links in a table with one place per pair of nodes, and a large number where there is no link. Repeat n times: among the nodes without the signal, choose the one with the earliest known arrival. If there is none, return −1. Otherwise this arrival is final: use it to improve the arrivals of all other nodes. The arrival of the last chosen node is the answer.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `2`, `-1` and `4` for the three examples
- [ ] A link that takes 0 units of time is not mistaken for a missing link
- [ ] The unused place with index 0 does not change my answer
- [ ] I can say how large the answer can be
- [ ] I can say how many links a network with 100 nodes could have, and how close 6,000 is to that

## 3. Interview script: understand the problem (≈3 min)

**Me:** The signal goes over all links at the same time? A node doesn't have to choose one?

**Interviewer:** Yes. It's a broadcast.

**Me:** So each node receives the signal several times, and the first arrival counts. The question is when the last node gets its first signal.

**Interviewer:** Right.

**Me:** That means the answer is a maximum over minimums: the fastest way to each node, and of these times the largest one. I must not add them up, because everything happens in parallel. Let me draw the third example.

```mermaid title="Example 3: the signal starts in node 3"
flowchart LR
    N3["3 (start)"] -->|"6"| N1["1"]
    N3 -->|"1"| N4["4"]
    N4 -->|"2"| N1
    N4 -->|"7"| N2["2"]
    N1 -->|"1"| N2
    N2 -->|"0"| N5["5"]
```

**Me:** Node 1 gets the signal directly at time 6, but through node 4 already at time 3. Then node 2 has it at time 4, and node 5 at the same moment.

```text
time   0      1      2      3      4
       |      |      |      |      |
node   3      4             1      2 and 5          answer: 4
```

**Interviewer:** And if a node is never reached?

**Me:** Then I return −1. That's also the case if only one node is missing. A link can take zero time, I see that in the limits. So zero can't be my sign for "no link".

**Interviewer:** Good point.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | A table of n · n numbers has 10,000 places. Even n³ is only 10^6 steps. |
| Up to 6,000 links | Out of at most 100 · 99 = 9,900 possible ones. The network can be **dense**. That matters for the choice between two versions. |
| 0 ≤ w ≤ 100 | No negative times. But 0 is allowed, so 0 can't mean "no link". |
| At most one link from u to v | The table needs one number per pair, and nothing gets lost. |
| Nodes are numbered from 1 | Arrays get n + 1 places, and index 0 must stay out of the result. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The signal uses all links at the same time | The answer is the largest of the arrival times and not their sum. |
| One unreachable node is enough for −1 | I have to count the reached nodes, or check for a missing time. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Passing on the signal takes no time inside a node | The statement gives times for links only. |
| I must not change `times` | It costs nothing to leave the input as it is. |

### Edge cases I will keep in mind

- Links that take no time: `[[1, 2, 0], [2, 3, 0]]`, n = 3, k = 1. The answer is 0.
- A node that has links but can't be reached: `[[1, 2, 5], [2, 1, 5], [3, 1, 1]]`, n = 3, k = 1. The answer is −1.
- A ring: `[[1, 2, 1], [2, 3, 2], [3, 1, 4]]`, n = 3, k = 1. The answer is 3.
- Two nodes that are reached last at the same time: `[[1, 2, 2], [1, 3, 2]]`, n = 3, k = 1. The answer is 2.
- The largest answer: a chain of 100 nodes with 100 units per link gives 9,900.

## 4. Think out loud: from first idea to best solution

> "I need the shortest time from one node to all others, and then the maximum. The first idea is to play the signal: walk along all links, and whenever I come to a node earlier than before, go on from there. That repeats work. Then I can improve in rounds. Then I can work in the order of arrival. And in the end I ask what the small, dense network means for the choice of the data structure."

### Approach 1: Follow the signal along every way

#### What I say out loud

> "I write one recursive function: the signal arrives at this node at this time. If the node already had it at the same time or earlier, nothing new happens. Otherwise I note the time, and send the signal over all links of the node."

#### Intuition

This is the statement translated into code. The important line is the first one: a late signal is ignored. Without it, the recursion would run around a ring forever.

But the recursion goes deep before it goes wide. It follows the first link to the end, although the signal on another link would be earlier. Then it has to come back and correct everything behind that node. The picture shows this for Example 3:

```mermaid title="The calls of arrive for Example 3 (node @ time)"
flowchart TD
    A["3 @ 0"] --> B["1 @ 6"]
    A --> C["4 @ 1"]
    B --> D["2 @ 7"]
    D --> E["5 @ 7"]
    C --> F["1 @ 3"]
    C --> G["2 @ 8: too late, ignored"]
    F --> H["2 @ 4"]
    H --> I["5 @ 4"]
```

Notice the two chains 1, 2, 5. The left one was computed with the slow link 3 → 1. All three nodes are visited again when the fast way through node 4 is found.

#### Algorithm

1. Build a list of links for each node. `first[node]` is infinity for all nodes.
2. Call `arrive(k, 0)`. The function `arrive(node, time)`:
   - returns if `time` is not smaller than `first[node]`;
   - stores the time;
   - calls `arrive(v, time + w)` for each link from the node to v.
3. Return the largest entry of `first[1 … n]`, or −1 if one of them is still infinity.

#### Why it is correct

- Every time that is stored belongs to a real way of the signal. So it is never too early.
- Take the fastest way to a node: k → a → b → … When the final time of k is stored, the function calls a with the time of this way. So `first[a]` ends with at most this value, and at that moment its links are used. The same holds for b, and so on.
- It ends. The recursion never goes around a ring, because times are not negative, so coming back to a node of the current chain is never earlier. So a chain of calls contains each node at most once, plus one ignored arrival.

#### Dry run

Example 3.

| Arrival | Before | Decision | first of 1 … 5 |
|---|---|---|---|
| 3 at 0 | ∞ | new | ∞ ∞ 0 ∞ ∞ |
| 1 at 6 | ∞ | new | 6 ∞ 0 ∞ ∞ |
| 2 at 7 | ∞ | new | 6 7 0 ∞ ∞ |
| 5 at 7 | ∞ | new | 6 7 0 ∞ 7 |
| 4 at 1 | ∞ | new | 6 7 0 1 7 |
| 1 at 3 | 6 | earlier | 3 7 0 1 7 |
| 2 at 4 | 7 | earlier | 3 4 0 1 7 |
| 5 at 4 | 7 | earlier | 3 4 0 1 4 |
| 2 at 8 | 4 | too late, ignore | 3 4 0 1 4 |

The largest time is 4. There were nine arrivals for five nodes, and three nodes were handled twice.

#### Java code

```java title="Approach 1: follow the signal along every way"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    private static final int NEVER = Integer.MAX_VALUE;

    public int networkDelayTime(int[][] times, int n, int k) {
        List<List<int[]>> links = new ArrayList<>();        // links.get(u): the pairs {v, w}
        for (int node = 0; node <= n; node++) links.add(new ArrayList<>());
        for (int[] t : times) links.get(t[0]).add(new int[] {t[1], t[2]});

        int[] first = new int[n + 1];                       // earliest arrival found so far
        Arrays.fill(first, NEVER);
        arrive(links, first, k, 0);

        int last = 0;
        for (int node = 1; node <= n; node++) last = Math.max(last, first[node]);
        return last == NEVER ? -1 : last;
    }

    private static void arrive(List<List<int[]>> links, int[] first, int node, int time) {
        if (time >= first[node]) return;                    // not earlier: nothing new
        first[node] = time;
        for (int[] link : links.get(node)) arrive(links, first, link[0], time + link[1]);
    }
}
```

#### Time complexity

Let n be the number of nodes and m the number of links. In a network with arbitrary times, the number of calls can grow **exponentially** with n, because a node can improve again and again, and each time everything behind it is repeated.

In this problem there is a second limit. All times are whole numbers, and a way without repeated nodes takes at most 99 · 100 = 9,900 units. So a node can improve at most 9,901 times, and each time it uses its links once. That gives at most **9,901 · m** calls, about 6 · 10^7.

I counted the calls for one random network with 78 nodes and 6,000 links: 5,399,107. That is acceptable, but only because the numbers are small. The next approaches need far less.

#### Space complexity

**O(n + m)** for the lists and the times. The recursion is at most n + 1 calls deep, here 101.

#### The bridge to the next approach

> "The depth is the problem: I correct node 1, and then I have to run behind it and correct 2 and 5. What if I don't run at all? I can go through the list of links again and again, and improve what can be improved. The corrections then travel by themselves, at least one link further per round. And I know how many rounds I need at most, since a fastest way has at most n − 1 links."

### Approach 2: Improve all arrival times in rounds

#### What I say out loud

> "I don't even need lists per node. In each round I go through `times` once. If the signal can reach v earlier through u, I store it. After n − 1 rounds everything is right. If a round changes nothing, I stop earlier."

#### Intuition

This is the **Bellman-Ford algorithm**; see [[a8-bellman-ford|Bellman-Ford]]. After round r, all nodes whose fastest way has at most r links have their final time. A fastest way never has to visit a node twice, so it has at most n − 1 links.

The limits make this attractive here: 99 rounds with 6,000 links are fewer than 600,000 steps. On a large network it would be too slow, as [[cses-shortest-routes-i|Shortest Routes I]] shows. Here it is a full solution.

#### Algorithm

1. `first[k] = 0`, all others are "never", a number larger than any real time.
2. Repeat at most n − 1 times: for each link `[u, v, w]`, if u has a time and `first[u] + w` is smaller than `first[v]`, store it. Stop if a round changes nothing.
3. Return the largest entry of `first[1 … n]`, or −1 if one of them is "never".

#### Why it is correct

- A stored time always belongs to a real way, so it is never too small.
- By induction over the rounds: let the fastest way to v have r links, and let u be the node before v. After round r − 1, `first[u]` is final. In round r, the link from u to v is used, and `first[v]` becomes final.
- If a round changes nothing, the next one would see the same numbers and change nothing either. So stopping is safe.

#### Dry run

Example 3, with the links in the order of the input.

| Round | Improvements, in this order | first of 1 … 5 |
|---|---|---|
| start | | ∞ ∞ 0 ∞ ∞ |
| 1 | 1 = 6, 4 = 1, 1 = 3, 2 = 4, 5 = 4 | 3 4 0 1 4 |
| 2 | none | 3 4 0 1 4, stop |

The input has a lucky order here. The link 4 → 1 comes before 1 → 2, and that one before 2 → 5. So one round did all the work. In another order, each round may finish only one more node.

#### Java code

```java title="Approach 2: improve all arrival times in rounds"
import java.util.Arrays;

class Solution {
    private static final int NEVER = 1_000_000;             // later than any real time (9,900)

    public int networkDelayTime(int[][] times, int n, int k) {
        int[] first = new int[n + 1];
        Arrays.fill(first, NEVER);
        first[k] = 0;
        for (int round = 1; round < n; round++) {           // a fastest way has at most n - 1 links
            boolean changed = false;
            for (int[] t : times) {
                int time = first[t[0]] + t[2];
                if (first[t[0]] != NEVER && time < first[t[1]]) {
                    first[t[1]] = time;
                    changed = true;
                }
            }
            if (!changed) break;
        }

        int last = 0;
        for (int node = 1; node <= n; node++) last = Math.max(last, first[node]);
        return last == NEVER ? -1 : last;
    }
}
```

#### Time complexity

**O(n · m)** in the worst case: at most n − 1 rounds with m links each. For n = 100 and m = 6,000 that is at most 594,000 steps, less than a hundredth of a second by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(n)**: one array. The links are read from the input.

#### The bridge to the next approach

> "This would already pass. But it looks at links whose start has no final time yet, or no time at all. The signal itself never does that. It arrives at the nodes in the order of time. If I work in the same order, each link is needed exactly once. So I need a tool that tells me which arrival comes next."

### Approach 3: Handle the arrivals in the order of time, with a heap

#### What I say out loud

> "I keep a list of planned arrivals: this node, at this time. The earliest one comes out first. If the node had the signal before, I ignore the arrival. If not, this is its first arrival, and I plan the arrivals for all its links. When all n nodes have the signal, the current time is the answer."

#### Intuition

This is a simulation with events. The heap is the calendar. The time only goes forward, since a new arrival is never planned before the current one: w is at least 0.

In this form I don't even need an array of times. The first arrival of a node that comes out of the heap is the earliest one, because everything that comes later has a time at least as large. The answer needs no maximum at the end: the last first arrival is the largest one.

The general algorithm is **Dijkstra's algorithm**. [[cses-shortest-routes-i|Shortest Routes I]] explains and proves it step by step, and the lesson is [[a8-dijkstra|Dijkstra]]. An arrival that is ignored is an outdated heap entry. Skipping it when it comes out is called lazy deletion.

#### Algorithm

1. Build the lists of links. Plan the arrival (0, k). `missing = n`.
2. While there are planned arrivals, take out the earliest one.
   - If the node already has the signal, skip it.
   - Otherwise mark the node and subtract 1 from `missing`. If `missing` is 0, return the current time.
   - For each link to a node without the signal, plan the arrival (time + w, v).
3. If no arrivals are left, return −1.

#### Why it is correct

- Suppose a node comes out for the first time, at time t. Every other way of the signal to this node has to leave the marked nodes at some point. The first unmarked node on it has a planned arrival in the heap, and that arrival is not before t. The rest of the way does not take negative time. So no way is faster than t.
- The times come out in non-decreasing order. So the first arrival of the last node is the largest of all first arrivals.
- If the heap is empty and nodes are missing, no marked node has a link to them. So the signal never gets there, and −1 is right.

#### Dry run

Example 3.

| Taken out (time, node) | First arrival? | missing | Newly planned | Heap afterwards |
|---|---|---|---|---|
| (0, 3) | yes | 4 | (6, 1), (1, 4) | (1, 4) (6, 1) |
| (1, 4) | yes | 3 | (3, 1), (8, 2) | (3, 1) (6, 1) (8, 2) |
| (3, 1) | yes | 2 | (4, 2) | (4, 2) (6, 1) (8, 2) |
| (4, 2) | yes | 1 | (4, 5) | (4, 5) (6, 1) (8, 2) |
| (4, 5) | yes | 0 | | return `4` |

The arrivals (6, 1) and (8, 2) are outdated. The program ends before they come out.

#### Java code

```java title="Approach 3: arrivals in the order of time, with a heap"
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

class Solution {
    public int networkDelayTime(int[][] times, int n, int k) {
        List<List<int[]>> links = new ArrayList<>();        // links.get(u): the pairs {v, w}
        for (int node = 0; node <= n; node++) links.add(new ArrayList<>());
        for (int[] t : times) links.get(t[0]).add(new int[] {t[1], t[2]});

        boolean[] reached = new boolean[n + 1];
        int missing = n;                                    // nodes without the signal
        // Entries are {arrival time, node}. The earliest arrival comes out first.
        PriorityQueue<int[]> arrivals = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
        arrivals.add(new int[] {0, k});
        while (!arrivals.isEmpty()) {
            int[] next = arrivals.poll();
            int time = next[0], node = next[1];
            if (reached[node]) continue;                    // it had the signal before
            reached[node] = true;
            if (--missing == 0) return time;                // this was the last node
            for (int[] link : links.get(node)) {
                if (!reached[link[0]]) arrivals.add(new int[] {time + link[1], link[0]});
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O((n + m) log m)**. Each link is used at most once, when its start node gets the signal. So at most m + 1 arrivals enter the heap. Each one costs O(log m) to add and to remove. Since there is at most one link per ordered pair, m < n², so log m is at most 2 · log n, and O((n + m) log n) means the same.

For m = 6,000 that is up to 6,001 additions and as many removals, with up to 13 steps each. That makes at most about 150,000 steps.

#### Space complexity

**O(n + m)**: the lists of links, and a heap with up to m + 1 arrivals.

#### The bridge to the next approach

> "This is the textbook answer. But let me look at the numbers again. 6,000 links and 100 nodes means that a node has 60 links on average. I plan thousands of arrivals to find 100 first ones. The heap is there to avoid a look at all nodes. But a look at all nodes costs only 100 steps, and I do it 100 times. That's 10,000. In a network this dense, the simple search is cheaper than the clever one."

### Approach 4: Find the next arrival with a scan (recommended)

#### What I say out loud

> "I store the links in a table of n by n. Then I repeat n times: go through all nodes without the signal and take the one with the earliest known arrival. If there is none, I return −1. Otherwise its time is final. Then I go through its row in the table and improve the others."

#### Intuition

It is the same algorithm, with the same order of nodes. Only the question "who is next?" is answered by looking at everybody.

| | Heap | Scan |
|---|---|---|
| Find the next node | cheap | n steps |
| Improve an arrival | log m steps | 1 step |
| Total | (n + m) · log m | n² + m |

The heap pays per link, the scan pays per node. If m is close to n², the links are the larger part, and the scan wins. If m is close to n, the heap wins. For n = 100 and m = 6,000, the scan needs 100 · 100 looks for the choice and 100 · 100 for the rows: 20,000 steps, against up to 150,000 with the heap.

The table needs a sign for "no link". Zero is taken, because a link may take 0 units. So I use a number that is larger than any real time: 1,000,000. The largest real time is 9,900. And the sum of two such numbers still fits into an `int`.

#### Algorithm

1. Fill the table with "never", and enter the links.
2. `first[k] = 0`, all others are "never". No node has the signal.
3. Repeat n times:
   - choose the node without the signal that has the smallest `first`;
   - if it would be "never", return −1;
   - mark it, and set `time` to its arrival;
   - for every node v, set `first[v]` to the smaller one of `first[v]` and `time + delay[node][v]`.
4. Return `time`.

#### Why it is correct

- **The chosen time is final.** Any other way to this node passes a first node without the signal. The arrival at that node is at least as late as the smallest one, and the rest of the way takes at least 0. This is the only place that needs w ≥ 0.
- **The last chosen time is the maximum.** After choosing a node with the time t, all improved arrivals are t + w ≥ t, and all others were ≥ t before. So the chosen times never go down.
- **−1 is right.** If only "never" is left, no node with the signal has a link to the rest.

**Invariant:** after each round, the marked nodes have their final arrival times, none of the other nodes can be reached before `time`, and `first` contains the best arrival over marked nodes.

**The 30-second version to say to the interviewer:**

> "The signal reaches the nodes in the order of their distance. So in every round I take the node with the earliest known arrival. Nothing can reach it earlier, because all other ways go through nodes that are later, and links don't take negative time. I update its neighbours. After n rounds, the last time I chose is the answer. Because the network is dense and has only 100 nodes, a scan is cheaper than a heap."

#### Dry run

Example 3. The row shows `first` before the choice.

| Round | first of 1 … 5 | Without the signal | Chosen, time | Improvements |
|---|---|---|---|---|
| 1 | ∞ ∞ 0 ∞ ∞ | 1, 2, 3, 4, 5 | 3 at 0 | 1 = 6, 4 = 1 |
| 2 | 6 ∞ 0 1 ∞ | 1, 2, 4, 5 | 4 at 1 | 1 = 3, 2 = 8 |
| 3 | 3 8 0 1 ∞ | 1, 2, 5 | 1 at 3 | 2 = 4 |
| 4 | 3 4 0 1 ∞ | 2, 5 | 2 at 4 | 5 = 4 |
| 5 | 3 4 0 1 4 | 5 | 5 at 4 | none |

The last time is 4. There are no outdated entries: a better arrival overwrites the old one.

#### Java code

```java title="Approach 4: find the next arrival with a scan (recommended)"
import java.util.Arrays;

class Solution {
    private static final int NEVER = 1_000_000;             // later than any real time (9,900)

    public int networkDelayTime(int[][] times, int n, int k) {
        int[][] delay = new int[n + 1][n + 1];              // delay[u][v], or NEVER without a link
        for (int[] row : delay) Arrays.fill(row, NEVER);
        for (int[] t : times) delay[t[0]][t[1]] = t[2];

        int[] first = new int[n + 1];                       // earliest arrival found so far
        Arrays.fill(first, NEVER);
        first[k] = 0;
        boolean[] reached = new boolean[n + 1];
        int time = 0;
        for (int round = 0; round < n; round++) {
            int node = 0;                                   // the next node that gets the signal
            for (int v = 1; v <= n; v++) {
                if (!reached[v] && first[v] < first[node]) node = v;
            }
            if (node == 0) return -1;                       // nobody else can be reached
            reached[node] = true;
            time = first[node];
            for (int v = 1; v <= n; v++) first[v] = Math.min(first[v], time + delay[node][v]);
        }
        return time;                                        // the arrival at the last node
    }
}
```

#### Time complexity

**O(n² + m)**, and since m < n², this is **O(n²)**. Filling the table costs (n + 1)² steps and m entries. Each of the n rounds goes twice over n nodes.

For n = 100 that is about 36,000 steps in total. The number of links has almost no influence.

#### Space complexity

**O(n²)** for the table, about 10,000 numbers. The lists of Approach 3 would hold up to 6,000 links with one small array each. So in this problem the table is not a waste.

## 5. Comparison table

n = number of nodes (at most 100), m = number of links (at most 6,000). Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow the signal along every way | Exponential in general; at most 9,901 · m here | The same, about 6 · 10^7 | O(n + m), recursion up to n + 1 deep |
| 2. Improve in rounds | O(n · m) | O(n · m), at most 594,000 | O(n) |
| 3. Heap | O((n + m) log m) | O((n + m) log m), about 150,000 | O(n + m) |
| 4. Scan | O(n²) | O(n²), about 36,000 | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow the signal along every way | Reads like the statement | Repeats whole parts of the network | To explain what goes wrong without an order |
| 2. Improve in rounds | Shortest code, no graph structure, least memory | More steps than needed | You want no risk, or negative times appear |
| 3. Heap | Fast on large networks with few links | More code; outdated entries | n is large and m is far below n² |
| 4. Scan | Fewest steps on this input; no heap, no lists | Table grows with n² | Dense networks, small n |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, together with the reason. Say first that the heap version is the usual one. Then show with the numbers 100 and 6,000 why the scan is better here. That shows judgement and not only knowledge.

**If the interviewer wants the heap,** write Approach 3. Many expect it, and it is also a complete answer. The choice between the two is worth one minute, and not ten.

**Is it optimal?** In the worst case, a correct algorithm must look at essentially all links. In a dense network, m is of the order n², so O(n²) can't be improved there except for constant factors. On a sparse network it is not optimal, and the heap version is better.

**When another one is better in practice:** for 100,000 nodes, the table would need 10^10 numbers. Then only the heap version is possible.

**When to stop:** after the comparison. All four versions finish this input quickly. Correct handling of −1, of index 0 and of links with time 0 matters more than the last factor.

## 7. Interview script: code it and test it

### What I say while coding

> "The nodes start at 1, so the arrays have n + 1 places. I use the place 0 for something: `first[0]` stays 'never'. It is the starting value of my search for the minimum."

> "The table is filled with 'never' first. Zero is a legal time, so I can't rely on the default value."

> "`NEVER` is one million. The largest possible answer is 99 times 100, that's 9,900. And `time + NEVER` doesn't overflow. With `Integer.MAX_VALUE`, it would."

> "The comparison is strict, `first[v] < first[node]`. If all that's left is 'never', the node stays 0, and I return −1."

> "I don't need the maximum at the end. The chosen times never go down, so the last one is the largest."

### Testing out loud

**Normal case:** Example 1, k = 2. Chosen: 2 at 0, 1 at 1, 3 at 1, 4 at 2. Returns `2`. Correct.

**Not reachable:** Example 2, k = 2. Node 2 is chosen at 0 and has no links. In round 2 only node 1 is left, with "never". Returns `-1`. Correct.

**Links that take no time:** `[[1, 2, 0], [2, 3, 0]]`. Chosen: 1, 2, 3, all at 0. Returns `0`. Correct.

**A node with links that can't be reached:** `[[1, 2, 5], [2, 1, 5], [3, 1, 1]]`, k = 1. Chosen: 1 at 0, 2 at 5. Node 3 stays at "never". Returns `-1`. Correct.

**A ring:** `[[1, 2, 1], [2, 3, 2], [3, 1, 4]]`, k = 1. Chosen: 1 at 0, 2 at 1, 3 at 3. The link back to 1 gives 7, and 0 stays. Returns `3`. Correct.

**Two nodes last at the same time:** `[[1, 2, 2], [1, 3, 2]]`, k = 1. Chosen: 1 at 0, 2 at 2, 3 at 2. Returns `2`. Correct.

**The largest answer:** the chain with 100 nodes returns `9900` from its first node, and `-1` from its second one.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Broadcast, one-way, time 0, −1 |
| From the story to the task | 3 min | Shortest time to each node, then the largest |
| First ideas | 5 min | Recursion or rounds, with their cost |
| Order of arrival | 6 min | Why the earliest open node is final |
| Heap or scan | 2 min | 6,000 links, 100 nodes |
| Code | 7 min | Table, rounds, −1 |
| Trace | 4 min | Example 3, one unreachable node |
| Challenges and follow-ups | the rest, about 15 min | Overflow, zero, other start nodes |

**Where the time should go:** into the sentence "the answer is the largest of the shortest times" and into the proof that the earliest open node is final. The code is short.

**If you get stuck:**

1. Write Approach 2. It has one loop inside another, it needs no data structure, and it is fast enough for these limits.
2. If you mix up maximum and minimum, go back to the time line in section 3: first arrival per node, last node overall.
3. If the result is always −1, check whether index 0 is part of your maximum.

## 9. Interviewer challenges

### About the choice

#### Everybody uses a heap here. Why don't you?

**What they are testing:** whether you choose a data structure by numbers or by habit.

**How to reason:** write both costs with the limits of this problem.

**What I say:** "The heap costs about m times log m, and the scan costs n squared. With 6,000 links and 100 nodes, that's up to 150,000 against about 36,000 steps, including the table. The network can have 60 percent of all possible links. The heap wins when each node has only a few links. For a road map with 100,000 crossings, I'd use the heap without discussion."

**Nuance:** these are upper limits. The program with the heap can stop early, when all nodes have the signal. In a random network with 78 nodes and 6,000 links, 3,002 arrivals were added, and only 183 were taken out before the end. So don't claim that the scan is always several times faster. Both are fast here.

#### Why is the answer the largest time and not the sum?

**What they are testing:** whether you read the story and not only the graph.

**How to reason:** ask what happens at the same time.

**What I say:** "The signal travels over all links in parallel. In Example 1, nodes 1 and 3 both receive it at time 1, and node 4 at time 2. After 2 units everybody has it. The sum of the times would be 4, but no node waits for another branch."

**Nuance:** a similar question is "how much cable do I need to connect all nodes?". There the lengths are added, and it is a different problem: [[nc-min-cost-to-connect-points|Min Cost to Connect All Points]].

### About the details

#### What changes because a link can take 0 units of time?

**What they are testing:** whether you notice the lower limit of w.

**How to reason:** check the proof first, then the code.

**What I say:** "The proof needs that the rest of a way isn't negative, and 0 is fine. The order among nodes with the same time doesn't matter. But the code is in danger. A new `int` table contains zeros. If I read zero as 'no link', then Example 3 returns −1, because the link from 2 to 5 disappears. So the table is filled with 'never'."

**Nuance:** with zeros, two nodes can have the same final time, and one of them is reached through the other. A rule like "all entries with the current time are finished" would need care. The code avoids this, since it chooses one node per round.

#### Can your sum overflow?

**What they are testing:** whether the sign for infinity was a conscious choice.

**How to reason:** find the largest sum that the code can compute.

**What I say:** "The largest real time is 9,900, because a fastest way has at most 99 links. The row update adds `time` and `NEVER`, so at most 1,009,900. That's far below the limit of `int`. With `Integer.MAX_VALUE` as infinity, the sum becomes negative, and a negative time looks like a very early arrival."

**Nuance:** I tried it: with `Integer.MAX_VALUE`, the code returns −2147483648 for Example 1.

## 10. Follow-up questions the interviewer might ask

**"From which node should the signal start, so that the last node gets it as early as possible?"**
Compute the times between all pairs with Floyd-Warshall: O(n³) time, here 10^6 steps, and O(n²) space. Then take the row with the smallest maximum. [[cses-shortest-routes-ii|Shortest Routes II]] explains the table.

**"There are 100,000 nodes and 200,000 links."**
Then the table is impossible, and Approach 3 is the answer: O((n + m) log m) time and O(n + m) space. That is [[cses-shortest-routes-i|Shortest Routes I]].

**"Every link takes the same time."**
Then the arrivals are planned in the order of time anyway. A plain queue replaces the heap: O(n + m) time and O(n + m) space with neighbour lists. The solution becomes a breadth-first search, as in [[nc-rotting-oranges|Rotting Oranges]].

**"The signal starts in several nodes at the same time."**
Set `first` to 0 for all of them. Nothing else changes, because the proof doesn't need a single start. The time stays O(n²).

**"The signal may use at most h links."**
Then the arrival time alone is not enough, since a slower way with fewer links can be better later. Use the rounds of Approach 2, with a copy of the array per round, and stop after h rounds: O(h · m) time and O(n) space. That is the idea behind [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding the arrival times.** Example 1 then gives 4 instead of 2.
- **Marking a node when its arrival is planned.** The first planned arrival is not always the earliest. In Example 3, node 1 would keep time 6, and node 2 time 8. The result is then 8 instead of 4.
- **Returning −1 only if no node can be reached.** One missing node is enough.
- **Choosing the heap without looking at the limits.** It is not wrong, but you miss the point that the interviewer can ask about.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Zero as the sign for "no link"
> Example 3 then returns `-1` instead of `4`. The link from 2 to 5 takes 0 units and is treated as missing.

> [!MISTAKE] Including index 0 in the maximum
> There is no node 0, so `first[0]` stays at "never". In Approach 2, the loop over all entries then returns `-1` for Example 1, and for every other input as well.

> [!MISTAKE] `Integer.MAX_VALUE` as infinity in the table
> `time + delay` overflows. Example 1 returns `-2147483648`, and Example 3 returns `-1`.

- **Arrays of length n.** For `[[1, 2, 1]]` with n = 2, the index 2 gives an `ArrayIndexOutOfBoundsException`.
- **Stopping the rounds without a return of −1.** If the code leaves the loop when no node can be chosen, and then returns `time`, Example 2 gives `0`.
- **Forgetting the direction.** `delay[v][u]` must not be filled. The signal can't go backwards.

## 12. Pattern recognition

**The pattern:** shortest times from one start, and then one question about all of them: here, the largest.

**Signals in the problem statement:**

- Something spreads from one place over connections with different times.
- "How long until everyone has it?" asks for the largest of the shortest times.
- Small n and many connections point to a table and a scan.
- A special result for "not everyone".

**Related problems in this list:**

- [[cses-shortest-routes-i|Shortest Routes I]]: the same distances on a large map with few flights, so the heap is needed.
- [[nc-rotting-oranges|Rotting Oranges]]: also "how long until all are reached", but every step takes one minute.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: the number of links is limited.
- [[nc-path-with-minimum-effort|Path with Minimum Effort]]: the same order of work with another cost of a way.
- [[cses-shortest-routes-ii|Shortest Routes II]]: the times between all pairs.

**Takeaway:** the algorithm is always the same, "finish the earliest open node". How you find this node depends on the number of links per node.

## 13. 60-second revision card

**Key insight:** each node gets the signal at the time of its fastest way, and the answer is the largest of these times. The nodes can be finished in the order of time.

**Invariant:** the marked nodes have final times, and no other node can be reached before the current time.

**Complexity:** O(n²) time and space with a table and a scan. O((n + m) log m) time with a heap.

**Code skeleton:**

```java title="Network Delay Time: the core" fragment="public int networkDelayTime(int[][] times, int n, int k)"
int[][] delay = new int[n + 1][n + 1];
for (int[] row : delay) Arrays.fill(row, 1_000_000);
for (int[] t : times) delay[t[0]][t[1]] = t[2];
int[] first = new int[n + 1];
Arrays.fill(first, 1_000_000);
first[k] = 0;
boolean[] reached = new boolean[n + 1];
int time = 0;
for (int round = 0; round < n; round++) {
    int node = 0;
    for (int v = 1; v <= n; v++) if (!reached[v] && first[v] < first[node]) node = v;
    if (node == 0) return -1;
    reached[node] = true;
    time = first[node];
    for (int v = 1; v <= n; v++) first[v] = Math.min(first[v], time + delay[node][v]);
}
return time;
```

**Main traps:**

- 0 is a legal time, so fill the table with a large number.
- Index 0 is no node.
- "Infinity + w" must not overflow.
- One node without the signal means −1.

**What to say in one breath:** "I need the shortest time to every node and then the largest of them. In each round I take the node with the earliest known arrival. It's final, because every other way goes through a later node and no link takes negative time. I update its neighbours from the table. If nobody can be chosen, it's −1. With 100 nodes and up to 6,000 links, scanning is cheaper than a heap."
