---
problemId: cses-coin-collector
title: Coin Collector
source: cses
sourceUrl: https://cses.fi/problemset/task/1686
difficulty: medium
patterns: [graphs, strongly-connected-components, dp, topological-sort]
relatedLessons: [a8-scc, a8-topological-sorting, a11-1d-dp, a8-graph-representation, a6-dfs, a11-memoization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A game has n rooms and m tunnels. You can walk through a tunnel in one direction only. Room i contains k_i coins. You choose a room to start in, walk through as many tunnels as you like, and stop wherever you want. In each room you visit, you take the coins. What is the largest number of coins you can collect?

**Example 1** (the CSES example)

- Input: `4 4`, then the coins `4 5 2 7`, then the tunnels `1 2`, `2 1`, `1 3`, `2 4`
- Output: `16`
- Why: start in room 1, go to room 2 and then to room 4. That gives 4 + 5 + 7 = 16. Room 3 can't be included, because no tunnel leaves the rooms 3 and 4.

**Example 2** (an extra example)

- Input: `7 8`, then the coins `3 1 1 6 2 4 6`, then the tunnels `5 1`, `1 2`, `2 1`, `2 4`, `1 3`, `3 6`, `6 7`, `7 6`
- Output: `17`
- Why: the walk 5, 1, 2, 1, 3, 6, 7 gives 2 + 3 + 1 + 0 + 1 + 4 + 6 = 17. Room 1 is visited twice, but its coins are there only once.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ k_i ≤ 10^9 for each room.
- 1 ≤ a, b ≤ n for each tunnel from a to b.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The difficulty is that you may come back to a room. Find out what this means for the coins, and the rest gets much easier.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2 with the coins next to the rooms. Find the best walk by hand.
3. Why does the best walk go into room 2, although it must turn round there? Which other rooms behave like this?
4. Say a first solution. What does it have to remember while it walks?
5. Write a fast solution. Test it with both examples and with three rooms of 10^9 coins in a line.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you can get from room a to room b and back again, is there ever a reason to take the coins of only one of them?

> [!HINT] Hint 2: the kind of tool you need
> Merge all rooms that can reach each other into one big room with the sum of their coins. Between the big rooms, there is no way back. So a value for each big room can be built from the values of the ones before it.

> [!HINT] Hint 3: almost the whole plan
> Find the groups with a depth-first search that lists the rooms as they are finished, and backward searches from the last to the first. The groups come out in an order in which tunnels only lead to later groups. For each group, store: its own coins, plus the largest stored value among the groups with a tunnel into it. Print the largest value of all, as a `long`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 16, Example 2 gives 17
- [ ] Coins of a room are counted once, even if I come through it again
- [ ] Three rooms with 10^9 coins in a line give 3000000000
- [ ] A line of 100,000 rooms is fast and does not crash
- [ ] The best walk may start and end anywhere

## 3. Interview script: understand the problem (≈4 min)

**Me:** I walk through one-way tunnels and collect coins. If I come into a room a second time, are there coins again?

**Interviewer:** No. A room is empty after the first visit.

**Me:** But I'm allowed to walk through it again?

**Interviewer:** Yes, as often as you like. Tunnels don't wear out.

**Me:** So the length of the walk doesn't matter, only the set of rooms that I've been in. Can I leave coins behind on purpose?

**Interviewer:** You could. Why would you?

**Me:** There's no reason. Every room has at least one coin, and more coins are better. Let me draw Example 2, with the coins in brackets.

```mermaid title="Example 2: room and coins"
flowchart LR
    R5["5 (2)"] --> R1["1 (3)"]
    R1 --> R2["2 (1)"]
    R2 --> R1
    R2 --> R4["4 (6)"]
    R1 --> R3["3 (1)"]
    R3 --> R6["6 (4)"]
    R6 --> R7["7 (6)"]
    R7 --> R6
```

**Me:** I start in 5, since nobody leads there. In 1, I can make a detour to 2 and come back, for one more coin. Then I have to decide: room 4 has 6 coins, and room 3 has only 1. But behind 3 there are 4 + 6 more. So I go to 3 and get 17. With room 4 it would be 12.

**Interviewer:** So taking the richer room next is not a good rule.

**Me:** Right. And the detour to 2 shows something else: 1 and 2 belong together. If I'm in one, I can take both.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | I can't remember sets of rooms. I need one number per room or group. |
| 1 ≤ m ≤ 2 · 10^5 | A few passes over all tunnels are fine. |
| 1 ≤ k_i ≤ 10^9 | The answer can be 10^5 · 10^9 = 10^14. That needs `long`. |
| All k_i are positive | A longer walk is never worse. |
| 1 ≤ a, b ≤ n | A tunnel may lead back to its own room, and may be listed twice. |
| Time limit 1 s | Fast input for up to 500,002 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Coins of a room count once | I add up rooms, not visits. |
| Rooms and tunnels can be used again | A walk may turn round inside a circle. A path without repeated rooms is not enough. |
| Start and end are free | The answer is the maximum over all rooms, not the value of one fixed room. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rooms may form separate parts | The statement doesn't promise a connection. I must look at all rooms. |
| A walk may consist of the starting room only | Then I collect its coins. For n = 1 this is the answer. |

### Edge cases I will keep in mind

- One room with a tunnel to itself: its coins, once.
- A room without any tunnel that is the richest: the answer is this room.
- One circle through all rooms: the sum of all coins.
- A line against the numbering, 3 → 2 → 1: also the sum of all.
- The same tunnel twice, and a tunnel to its own room: no coins twice.
- Three rooms with 10^9 coins in a line: 3000000000, too large for `int`.
- 100,000 rooms with 10^9 coins in a line: 10^14, without a crash.

## 4. Think out loud: from first idea to best solution

> "If I follow walks, I must remember which rooms are empty, and there are far too many such sets. But inside a group of rooms that can all reach each other, I can take everything. So I merge each group. After that, I can never come back to a group that I've left, and a single number per group is enough: the best sum of a walk that ends there. The only question is the order of the computation. And the method that finds the groups delivers it for free."

### Approach 1: Try all walks (too slow)

#### What I say out loud

> "I start in every room and follow every tunnel. The situation is: the room where I stand, and the set of rooms that I've emptied. If I get into a situation that I had before, I stop, because it can't lead to anything new."

#### Intuition

A walk can go round in a circle for ever. So I need a rule for when to stop. The number of coins I have depends only on the set of emptied rooms. And what I can still do depends on where I stand and on this set. So the pair (room, set) describes everything.

These are all situations of Example 1 that begin in room 1:

```mermaid title="Example 1 from room 1: room, emptied rooms, coins"
flowchart TD
    A["in 1, {1}: 4"] --> B["in 2, {1,2}: 9"]
    A --> C["in 3, {1,3}: 6"]
    B --> D["in 1, {1,2}: 9"]
    B --> E["in 4, {1,2,4}: 16"]
    D --> F["in 3, {1,2,3}: 11"]
    D -.->|"known: stop"| B
```

Notice that room 1 appears twice, with different sets. After the detour to 2, it is a new situation. The dashed arrow leads to a situation that was tried before, and there the walk stops.

A set of rooms is stored in one `int`. Bit x is 1 if room x is empty. `1 << x` is a number in which only bit x is 1. `emptied & 1 << x` tests this bit, and `emptied | 1 << x` switches it on. The rooms are numbered from 0 for this.

#### Algorithm

1. For each room s, call `walk(s, {s}, coins of s)`.
2. `walk(r, emptied, sum)`: if this pair of r and `emptied` was tried, return. Otherwise mark it, and compare `sum` with the best sum.
3. For each tunnel from r to a room q: call `walk` for q, with q added to the set. If q was not empty, add its coins.
4. Print the best sum.

#### Why it is correct

Every call stands for a real walk, and `sum` is the number of coins in the emptied rooms. In the other direction, take any walk. Each of its steps leads to a situation that is either tried now, or was tried before with the same room, the same set, and therefore the same sum. So the sum of every walk is compared with the best one.

It ends, because there are only finitely many situations.

#### Dry run

Example 1, all situations in the order of the program.

| Start | Room | Emptied | `sum` | `best` |
|---|---|---|---|---|
| 1 | 1 | 1 | 4 | 4 |
| | 2 | 1, 2 | 9 | 9 |
| | 1 | 1, 2 | 9 | 9 |
| | 3 | 1, 2, 3 | 11 | 11 |
| | 4 | 1, 2, 4 | 16 | 16 |
| | 3 | 1, 3 | 6 | 16 |
| 2 | 2 | 2 | 5 | 16 |
| | 4 | 2, 4 | 12 | 16 |
| 3 | 3 | 3 | 2 | 16 |
| 4 | 4 | 4 | 7 | 16 |

The start in room 2 stops early in one direction: going to room 1 leads to "room 1, emptied 1, 2", which is known. It prints `16`. There are 10 situations. Example 2 already has 36.

#### Java code

```java title="Approach 1: try all walks (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] coins, a, b;
    static boolean[][] seen;                                // seen[set][r] = this situation was tried
    static long best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        coins = new int[n];
        for (int r = 0; r < n; r++) coins[r] = read(in);
        a = new int[m];
        b = new int[m];
        for (int t = 0; t < m; t++) {
            a[t] = read(in) - 1;                            // rooms 0 to n - 1, to use them as bits
            b[t] = read(in) - 1;
        }
        seen = new boolean[1 << n][n];
        best = 0;
        for (int s = 0; s < n; s++) walk(s, 1 << s, coins[s]);
        System.out.println(best);
    }

    /** I stand in room r. Bit x of emptied says that the coins of room x are already mine. */
    static void walk(int r, int emptied, long sum) {
        if (seen[emptied][r]) return;
        seen[emptied][r] = true;
        best = Math.max(best, sum);
        for (int t = 0; t < a.length; t++) {
            if (a[t] != r) continue;
            boolean empty = (emptied & 1 << b[t]) != 0;
            walk(b[t], emptied | 1 << b[t], empty ? sum : sum + coins[b[t]]);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · n · m)** in the worst case. There are at most 2^n sets and n rooms, and for each situation the program goes through all m tunnels. With n = 10, that is little. With n = 30, it can be more than 3 · 10^10 situations. For n = 10^5 it is out of the question.

#### Space complexity

**O(2^n · n)** for the marks. The calls can be nested as deep as there are situations on one walk: in at most n different sets, up to n rooms each, so O(n²).

#### The bridge to the next approach

> "The set is the problem. When do I need it? Only to know whether a room is empty when I come back to it. And I can come back only if there's a way there and a way back. So I put all rooms that can reach each other into one group. If I enter a group, I can walk through all of its rooms, take everything, and leave through any tunnel I like. If I leave it, I never come back. So for a group, there is no set to remember: it's either untouched or completely empty."

### Approach 2: Merge the groups, then repeat until nothing improves (too slow in a bad order)

#### What I say out loud

> "First I find the groups. Each gets the sum of its coins. total[g] is the best sum of a walk that ends in group g. It starts with the coins of g. Then I go through all tunnels. If a tunnel leads from group g to another group h, then total[g] plus the coins of h may be better than total[h]. I repeat that until nothing changes."

#### Intuition

A group of rooms that can all reach each other is a **[[a8-scc|strongly connected component]]**. [[cses-planets-and-kingdoms|Planets and Kingdoms]] finds them step by step, with a proof. In short: a depth-first search lists the rooms as they are finished. Then I go through this list from the last to the first room. From each room without a group, a search against the tunnels collects one group.

```mermaid title="Example 2 with merged groups: number and coins"
flowchart LR
    G1["group 1: room 5, 2 coins"] --> G2["group 2: rooms 1, 2, 4 coins"]
    G2 --> G3["group 3: room 4, 6 coins"]
    G2 --> G4["group 4: room 3, 1 coin"]
    G4 --> G5["group 5: rooms 6, 7, 10 coins"]
```

Notice that this picture has no circle. If it had one, all groups on the circle could reach each other, and they would be one group. So a walk through this picture never sees a group twice, and nothing has to be remembered.

#### Algorithm

1. `findGroups`: give each room its group number.
2. Add up the coins of each group in `sum`. Start with `total[g] = sum[g]`.
3. Go through all tunnels a → b with different groups g and h. If `total[g] + sum[h]` is larger than `total[h]`, store it.
4. Repeat step 3 until a whole round changes nothing.
5. Print the largest `total`.

#### Why it is correct

**Merging loses nothing.** Take a walk through the rooms. The groups that it enters, one after the other, form a path in the merged picture. Its coins are at most the coins of these groups. In the other direction, each path of groups can be walked: enter a group, visit all of its rooms, go to the room where the next tunnel starts, and leave. All these ways exist, because the rooms of a group can reach each other. So the best walk has the same number of coins as the best path of groups.

**The values are right at the end.** Each `total[h]` is always the sum of a real path that ends in h. When a round changes nothing, `total[h] ≥ total[g] + sum[h]` holds for every tunnel from g to h. Follow any path from its first group, and use this for every step: the `total` of its last group is at least the sum of the path. So `total` is the best possible value.

**It ends:** a path without repeated groups has at most as many groups as there are. After round i, the best paths with up to i + 1 groups are included.

#### Dry run

Example 2. The groups are {5}, {1, 2}, {4}, {3}, {6, 7}, with the coins 2, 4, 6, 1, 10.

| Round | Tunnel | Groups | New value | `total` after |
|---|---|---|---|---|
| start | | | | `2 4 6 1 10` |
| 1 | 5 → 1 | 1 → 2 | 2 + 4 = 6 | `2 6 6 1 10` |
| 1 | 2 → 4 | 2 → 3 | 6 + 6 = 12 | `2 6 12 1 10` |
| 1 | 1 → 3 | 2 → 4 | 6 + 1 = 7 | `2 6 12 7 10` |
| 1 | 3 → 6 | 4 → 5 | 7 + 10 = 17 | `2 6 12 7 17` |
| 2 | all | | no change | `2 6 12 7 17` |

It prints `17`. Here the tunnels have a lucky order in the input: each value was final before it was used. So one round was enough, and the second one only confirmed it.

#### Java code

```java title="Approach 2: merge the groups, then repeat until nothing improves (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] coins = new int[n + 1];
        for (int r = 1; r <= n; r++) coins[r] = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // tunnel t goes from a[t] to b[t]
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
        }
        int[] group = new int[n + 1];
        int groups = findGroups(n, a, b, group);

        long[] sum = new long[groups + 1];                  // all coins of a group
        for (int r = 1; r <= n; r++) sum[group[r]] += coins[r];
        long[] total = sum.clone();                         // best known sum of a walk that ends in the group
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int t = 1; t <= m; t++) {
                int from = group[a[t]], to = group[b[t]];
                if (from != to && total[from] + sum[to] > total[to]) {
                    total[to] = total[from] + sum[to];
                    changed = true;
                }
            }
        }
        long best = 0;
        for (long x : total) best = Math.max(best, x);
        System.out.println(best);
    }

    /** Writes the group number of each room into group, and returns the number of groups. */
    static int findGroups(int n, int[] a, int[] b, int[] group) {
        int[] order = finishOrder(n, a, b);
        int[] head = new int[n + 1];
        int[] next = lists(b, head);                        // the tunnels that ARRIVE at a room
        int[] queue = new int[n];
        int groups = 0, size = 0;
        for (int k = n - 1; k >= 0; k--) {                  // the room that finished last comes first
            if (group[order[k]] != 0) continue;
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int t = head[queue[i]]; t != 0; t = next[t]) {
                    if (group[a[t]] != 0) continue;
                    group[a[t]] = groups;
                    queue[size++] = a[t];
                }
            }
        }
        return groups;
    }

    /** Walks through the tunnels as deep as possible. Lists the rooms in the order they are finished. */
    static int[] finishOrder(int n, int[] a, int[] b) {
        int[] head = new int[n + 1];                        // head[r] = first UNUSED tunnel of r
        int[] next = lists(a, head);
        boolean[] seen = new boolean[n + 1];
        int[] path = new int[n], order = new int[n];
        int finished = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int r = path[size - 1], t = head[r];
                if (t == 0) {                               // nothing left to try: r is finished
                    order[finished++] = r;
                    size--;
                    continue;
                }
                head[r] = next[t];                          // t is used now
                if (!seen[b[t]]) {
                    seen[b[t]] = true;
                    path[size++] = b[t];
                }
            }
        }
        return order;
    }

    /** next[t] = the tunnel after t in the list of the room start[t]. Fills head with the first ones. */
    static int[] lists(int[] start, int[] head) {
        int[] next = new int[start.length];
        for (int t = 1; t < start.length; t++) {
            next[t] = head[start[t]];
            head[start[t]] = t;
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

**O(n + m)** for the groups, and **O(r · m)** for r rounds. r can be as large as the number of groups, so the worst case is **O(n · m)**.

The bad case is a line of rooms whose tunnels are listed from the last to the first. Then each round moves the right values one group further. I counted 1,000 rounds for n = 1,000 and 2,000 for n = 2,000. With the tunnels in the good order, it was 2 rounds. For n = 10^5 the bad order costs about 10^10 steps, too slow.

#### Space complexity

**O(n + m)** for the lists, the groups and the sums.

#### The bridge to the next approach

> "A round is wasted if I use a value that isn't final yet. When is total[g] final? When all tunnels into g have been used, with final values. So I should count for each group how many tunnels into it are still unused, and take a group only when this number is 0. Because the merged picture has no circle, there's always such a group."

### Approach 3: Merge the groups, then take each one when it is ready

#### What I say out loud

> "waiting[g] is the number of unused tunnels that lead into g from other groups. Groups with 0 go into a queue. I take one out, its total is final, and I pass it on through its tunnels. Each tunnel lowers a counter, and when a counter gets to 0, that group is ready."

#### Intuition

An order in which every tunnel leads from an earlier to a later group is called a **[[a8-topological-sorting|topological order]]**. Computing it with counters is known as Kahn's algorithm. [[cses-course-schedule|Course Schedule]] explains it, and [[cses-longest-flight-route|Longest Flight Route]] uses it for a best path. Here, the points have weights instead of the edges.

```text
Example 2        group      1    2    3    4    5
                 coins      2    4    6    1   10
start            waiting    0    1    1    1    1     ready: 1
take 1 (2)       waiting    0    0    1    1    1     ready: 2
take 2 (6)       waiting    0    0    0    0    1     ready: 4, 3
take 4 (7)       waiting    0    0    0    0    0     ready: 3, 5
take 3 (12)
take 5 (17)
```

The number in brackets is the final `total` of the group. Notice that group 5 becomes ready only after group 4, the last one that leads into it.

#### Algorithm

1. Find the groups and their sums, as in Approach 2.
2. For each tunnel between different groups, increase `waiting` of the group where it ends.
3. Put all groups with `waiting = 0` into the queue `ready`.
4. Take a group g out. `total = before[g] + sum[g]`. Update the best value.
5. For each tunnel from g to another group h: `before[h]` becomes the larger one of `before[h]` and `total`. Lower `waiting[h]`. If it is 0 now, append h to the queue.
6. When the queue is empty, print the best value.

#### Why it is correct

- **Every group is taken.** Suppose that some groups are never ready. Each of them has a tunnel from another group that was never taken. Going back from group to group like this never ends, so a group must repeat. That would be a circle of groups, which is impossible.
- **`total` is final when a group is taken.** The best path that ends in g is g alone, or it comes from a group with a tunnel to g. All of these groups have been taken before, with final values, and `before[g]` is the largest one, or 0 if there are none.

If two tunnels connect the same two groups, both are counted in `waiting` and both are used. So the counter still ends at 0.

#### Dry run

Example 2.

| Group taken | `before` | `sum` | `total` | Passed on to | `waiting` of groups 1 to 5 | `best` |
|---|---|---|---|---|---|---|
| 1 | 0 | 2 | 2 | 2 | `0 0 1 1 1` | 2 |
| 2 | 2 | 4 | 6 | 4 and 3 | `0 0 0 0 1` | 6 |
| 4 | 6 | 1 | 7 | 5 | `0 0 0 0 0` | 7 |
| 3 | 6 | 6 | 12 | nobody | `0 0 0 0 0` | 12 |
| 5 | 7 | 10 | 17 | nobody | `0 0 0 0 0` | 17 |

It prints `17`.

#### Java code

```java title="Approach 3: merge the groups, then take each one when it is ready"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] coins = new int[n + 1];
        for (int r = 1; r <= n; r++) coins[r] = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // tunnel t goes from a[t] to b[t]
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
        }
        int[] group = new int[n + 1];
        int groups = findGroups(n, a, b, group);

        long[] sum = new long[groups + 1];                  // all coins of a group
        for (int r = 1; r <= n; r++) sum[group[r]] += coins[r];
        int[] from = new int[m + 1], waiting = new int[groups + 1];
        for (int t = 1; t <= m; t++) {
            from[t] = group[a[t]];
            if (group[a[t]] != group[b[t]]) waiting[group[b[t]]]++;     // unused tunnels into the group
        }
        int[] head = new int[groups + 1];
        int[] next = lists(from, head);                     // the tunnels that leave a group

        long[] before = new long[groups + 1];               // best total of a group with a tunnel to here
        int[] ready = new int[groups];
        int size = 0;
        for (int g = 1; g <= groups; g++) if (waiting[g] == 0) ready[size++] = g;
        long best = 0;
        for (int i = 0; i < size; i++) {
            int g = ready[i];
            long total = before[g] + sum[g];                // final: all tunnels into g are used
            best = Math.max(best, total);
            for (int t = head[g]; t != 0; t = next[t]) {
                int to = group[b[t]];
                if (to == g) continue;
                before[to] = Math.max(before[to], total);
                if (--waiting[to] == 0) ready[size++] = to;
            }
        }
        System.out.println(best);
    }

    /** Writes the group number of each room into group, and returns the number of groups. */
    static int findGroups(int n, int[] a, int[] b, int[] group) {
        int[] order = finishOrder(n, a, b);
        int[] head = new int[n + 1];
        int[] next = lists(b, head);                        // the tunnels that ARRIVE at a room
        int[] queue = new int[n];
        int groups = 0, size = 0;
        for (int k = n - 1; k >= 0; k--) {                  // the room that finished last comes first
            if (group[order[k]] != 0) continue;
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int t = head[queue[i]]; t != 0; t = next[t]) {
                    if (group[a[t]] != 0) continue;
                    group[a[t]] = groups;
                    queue[size++] = a[t];
                }
            }
        }
        return groups;
    }

    /** Walks through the tunnels as deep as possible. Lists the rooms in the order they are finished. */
    static int[] finishOrder(int n, int[] a, int[] b) {
        int[] head = new int[n + 1];                        // head[r] = first UNUSED tunnel of r
        int[] next = lists(a, head);
        boolean[] seen = new boolean[n + 1];
        int[] path = new int[n], order = new int[n];
        int finished = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int r = path[size - 1], t = head[r];
                if (t == 0) {                               // nothing left to try: r is finished
                    order[finished++] = r;
                    size--;
                    continue;
                }
                head[r] = next[t];                          // t is used now
                if (!seen[b[t]]) {
                    seen[b[t]] = true;
                    path[size++] = b[t];
                }
            }
        }
        return order;
    }

    /** next[t] = the tunnel after t in the list of the room start[t]. Fills head with the first ones. */
    static int[] lists(int[] start, int[] head) {
        int[] next = new int[start.length];
        for (int t = 1; t < start.length; t++) {
            next[t] = head[start[t]];
            head[start[t]] = t;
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

**O(n + m).** Finding the groups is linear. Then each group is taken once, and each tunnel is used once.

#### Space complexity

**O(n + m)**: the lists for the two searches, one more set of lists for the groups, and a few arrays with at most n places.

#### The bridge to the next approach

> "This is linear and correct. But look at the numbers of the groups: 1 to 2, 2 to 3, 2 to 4, 4 to 5. Every tunnel leads from a smaller number to a larger one. Is that luck? The groups are collected from the rooms that are finished last to those finished first. And if group C leads to group D, then C has a room that is finished later than all of D. So C gets its number first, always. Then I have a topological order already, and I don't need counters. Even better: when I collect a group, I look at all tunnels that arrive there. The groups on their other ends are complete. So I can compute the total right there."

### Approach 4: Compute the totals while collecting the groups (recommended)

#### What I say out loud

> "First pass: a depth-first search that lists the rooms as they are finished. Second pass: from the last to the first room, I collect groups by walking against the tunnels. While I collect a group, I add up its coins. If a tunnel arrives from a room that already belongs to an earlier group, I look at that group's total, and remember the largest one. At the end, the total of my group is its coins plus this largest value."

#### Intuition

A backward search from a group sees exactly two kinds of rooms: rooms of the same group, and rooms of groups that lead into it. The second kind has been finished with already. So where the search for groups says "ignore this room", I ask one more question: how many coins can I have when I arrive from there?

```text
Example 2, collecting the group of room 6

   group 4            group 5
   total 7
  [ room 3 ] ------> [ room 6 ] <-----> [ room 7 ]
                        4 coins            6 coins

at room 6:   tunnel from 7:   no group yet   -> collect 7
             tunnel from 3:   group 4        -> before = 7
at room 7:   tunnel from 6:   same group     -> nothing
             total = 7 + (4 + 6) = 17
```

Notice the three cases for the other end of a tunnel: no group, an earlier group, or the same group. "A later group" can't happen.

This is [[a11-1d-dp|dynamic programming]]: `total[g]` is the best sum of a walk that ends in group g. It is computed from smaller, finished answers.

#### Algorithm

1. Read the coins and the tunnels.
2. `finishOrder`: walk depth first from every room, without recursion, and list the rooms as they are finished.
3. Build the lists of the tunnels that arrive at a room.
4. Go through the list from the last to the first room. If the room has no group, open the next group g with `sum = 0` and `before = 0`, and put the room into the queue.
5. For each room r of the queue: add its coins to `sum`. For each tunnel that arrives from a room x:
   - x has no group: it belongs to g. Append it to the queue.
   - x is in another group: `before` becomes the larger one of `before` and the total of that group.
   - x is in g: nothing.
6. When the queue is used up, `total[g] = before + sum`. Update the best value.

#### Why it is correct

**The groups are right, and earlier groups come first.** If group C leads to group D, then C has a room that is finished after all of D. The reason in short: if the walk enters C first, it finishes that first room only after everything behind it, which includes D. If it enters D first, it can't get to C, so D is finished before C is even entered. The full version is on [[cses-planets-and-kingdoms|Planets and Kingdoms]]. The second pass goes from the last finished room to the first. So when it opens D, all groups that lead into D have been collected and have their totals. The backward search can't leave D.

**The totals are right.** The best walk that ends in g takes all coins of g. Before that, it either starts in g, or comes through a tunnel from another group x. In the second case it can have at most `total[x]` coins on arrival, and it can really have that many. All tunnels into g end in a room of g, and the search looks at all tunnels of all these rooms. So `before` is the largest `total[x]`, or 0.

**The answer:** the best walk ends in some group, so it is the largest of all totals.

**The 30-second version to say to the interviewer:**

> "Rooms that can reach each other form a group, and I can always take all coins of a group. Between groups there's no way back, so the best sum ending in a group is its coins plus the best sum of a group that leads into it. Kosaraju's algorithm collects the groups so that the ones leading in come first. So I compute these sums while I collect. Two passes over the graph, linear time, and long for the sums."

#### Dry run

Example 2. The first pass finishes the rooms in the order 7, 6, 3, 4, 2, 1, 5. The second pass reads this from right to left.

| Group | Room taken | Tunnel from | What it means | `sum` | `before` |
|---|---|---|---|---|---|
| 1 | 5 | none | | 2 | 0 |
| | | | `total[1]` = 2, `best` = 2 | | |
| 2 | 1 | 2 | no group: collect 2 | 3 | 0 |
| | | 5 | group 1, total 2 | 3 | 2 |
| | 2 | 1 | same group | 4 | 2 |
| | | | `total[2]` = 6, `best` = 6 | | |
| 3 | 4 | 2 | group 2, total 6 | 6 | 6 |
| | | | `total[3]` = 12, `best` = 12 | | |
| 4 | 3 | 1 | group 2, total 6 | 1 | 6 |
| | | | `total[4]` = 7, `best` = 12 | | |
| 5 | 6 | 7 | no group: collect 7 | 4 | 0 |
| | | 3 | group 4, total 7 | 4 | 7 |
| | 7 | 6 | same group | 10 | 7 |
| | | | `total[5]` = 17, `best` = 17 | | |

It prints `17`.

#### Java code

```java title="Approach 4: compute the totals while collecting the groups (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] coins = new int[n + 1];
        for (int r = 1; r <= n; r++) coins[r] = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // tunnel t goes from a[t] to b[t]
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
        }
        int[] order = finishOrder(n, a, b);

        int[] head = new int[n + 1];
        int[] next = lists(b, head);                        // now the tunnels that ARRIVE at a room
        int[] group = new int[n + 1];                       // 0 = no group yet
        long[] total = new long[n + 1];                     // best sum of a walk that ends in the group
        int[] queue = new int[n];
        int groups = 0, size = 0;
        long best = 0;
        for (int k = n - 1; k >= 0; k--) {                  // the room that finished last comes first
            if (group[order[k]] != 0) continue;
            long sum = 0, before = 0;                       // coins in this group, best total before it
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                sum += coins[queue[i]];
                for (int t = head[queue[i]]; t != 0; t = next[t]) {
                    if (group[a[t]] == 0) {                 // a new room of this group
                        group[a[t]] = groups;
                        queue[size++] = a[t];
                    } else if (group[a[t]] != groups) {     // an earlier group, its total is final
                        before = Math.max(before, total[group[a[t]]]);
                    }
                }
            }
            total[groups] = before + sum;
            best = Math.max(best, total[groups]);
        }
        System.out.println(best);
    }

    /** Walks through the tunnels as deep as possible. Lists the rooms in the order they are finished. */
    static int[] finishOrder(int n, int[] a, int[] b) {
        int[] head = new int[n + 1];                        // head[r] = first UNUSED tunnel of r
        int[] next = lists(a, head);
        boolean[] seen = new boolean[n + 1];
        int[] path = new int[n], order = new int[n];
        int finished = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int r = path[size - 1], t = head[r];
                if (t == 0) {                               // nothing left to try: r is finished
                    order[finished++] = r;
                    size--;
                    continue;
                }
                head[r] = next[t];                          // t is used now
                if (!seen[b[t]]) {
                    seen[b[t]] = true;
                    path[size++] = b[t];
                }
            }
        }
        return order;
    }

    /** next[t] = the tunnel after t in the list of the room start[t]. Fills head with the first ones. */
    static int[] lists(int[] start, int[] head) {
        int[] next = new int[start.length];
        for (int t = 1; t < start.length; t++) {
            next[t] = head[start[t]];
            head[start[t]] = t;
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

**O(n + m).** The first pass puts each room on the path once and uses each tunnel once. The second pass puts each room into the queue once and looks at each tunnel once, at the room where it ends. The totals add one comparison per tunnel. For the largest input this is one or two million simple steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `a`, `b` and two `next` arrays with m + 1 places, and a few arrays with about n places. `total` holds `long` values, 8 bytes each, about 0.8 MB. There is no recursion.

## 5. Comparison table

n = number of rooms, m = number of tunnels, r = number of rounds (at most the number of groups + 1). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all walks | exponential in n | O(2^n · n · m) | O(2^n · n) |
| 2. Groups, repeat until nothing improves | O(n + r · m) | O(n · m) | O(n + m) |
| 3. Groups, each one when it is ready | O(n + m) | O(n + m) | O(n + m) |
| 4. Totals while collecting | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all walks | Follows the rules of the game directly | Only for about 20 rooms | As a reference for tests |
| 2. Repeat until nothing improves | No thought about an order | Slow if the tunnels come in a bad order | As a first correct version after the merging idea |
| 3. Each one when it is ready | The steps are separate: groups, order, best path; works with any method for the groups | More code, counters, and a third set of lists | If you get the groups from a library, or want to explain each part alone |
| 4. Totals while collecting | Shortest of the fast ones; no counters | You must know why the order is right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it in the order "merge, best sum per group, order for free". If you are not sure about the order of the groups, say so and use the counters of Approach 3. It has the same running time, and it does not depend on a property that you can't prove at the moment.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all coins and all tunnels, because each of them can change the answer. So Ω(n + m) is a lower bound.

**When another one is better in practice:** Approach 3, if the groups come from somewhere else, and their numbers have no known order.

**Where to stop:** after Approach 4. Finding groups in one pass instead of two is possible (see section 9), but it doesn't change the growth.

## 7. Interview script: code it and test it

### What I say while coding

> "The coins fit into `int`, but the sums don't. So `sum`, `before`, `total` and `best` are `long`."

> "`finishOrder` is a depth-first search with its own path array. `head[r]` always points to the next unused tunnel of r. A recursion could be 100,000 calls deep."

> "For the second pass, I build the lists by the end of a tunnel. So `a[t]` is now the room that I walk to."

> "`sum` and `before` start at 0 for each group. I declare them inside the loop, so that I can't forget to reset them."

> "I add the coins when I take a room from the queue. Each room is in the queue once, so its coins count once."

> "The answer is the maximum over all groups. The last group doesn't have to be the best one."

### Testing out loud

**A normal case, Example 1:** finished in the order 3, 4, 2, 1. Group 1 is {1, 2} with 9 coins. Group 2 is room 4: 9 + 7 = 16. Group 3 is room 3: 9 + 2 = 11. It prints `16`. Correct. The best group is not the last one.

**One room, `1 1` / `7` / `1 1`:** the tunnel arrives from the same group. It prints `7`. Correct.

**A rich room without tunnels, `3 1` / `1 9 3` / `1 3`:** the totals are 9 for room 2, 1 for room 1, and 1 + 3 = 4 for room 3. It prints `9`. Correct.

**A circle, `3 3` / `1 2 3` / `1 2` / `2 3` / `3 1`:** one group with 6 coins. It prints `6`. Correct.

**A line against the numbering, `3 2` / `1 2 3` / `3 2` / `2 1`:** finished in the order 1, 2, 3. So room 3 is collected first, total 3, then room 2 with 5, then room 1 with 6. It prints `6`. Correct.

**A repeated tunnel and one to its own room, `2 3` / `1 2` / `1 2` / `1 2` / `2 2`:** room 1 has the total 1. For room 2, the group of room 1 is looked at twice, and the largest value stays 1. It prints `3`. Correct.

**Large numbers, `3 2` / three times 10^9 / `1 2` / `2 3`:** the totals are 10^9, 2 · 10^9 and 3 · 10^9. It prints `3000000000`. Correct.

**100,000 rooms with 10^9 coins in a line:** it prints `100000000000000`, which is 10^14. The path is an array, so its length is harmless.

**Official tests:** all four programs pass the 8 CSES tests stored with this site. They have at most 10 rooms, so even Approach 1 can finish them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Coins once, rooms again and again, free start and end |
| By hand | 4 min | A detour that pays, the richer room as a trap |
| Merging | 6 min | Why all coins of a group, why no way back |
| Best sum per group | 5 min | What `total` means, which order is needed |
| Code | 12 min | Two passes, `long` |
| Test | 5 min | Circle, line, rich single room |
| Challenges and follow-ups | 7 min | The order, the actual walk |
| Reserve | 2 min | |

**Where the time should go:** into the two halves "inside a group I can take everything" and "between groups there is no way back". They turn a game with circles into a path without circles.

**If you get stuck:**

1. Solve the problem first for a graph without circles. That is a best path with one number per room.
2. Then add one circle to the drawing and ask what changes. This leads to the merging.
3. If you can't remember how to find the groups quickly, use two searches per group, forwards and backwards, and name the cost. The second half of the solution stays the same.

## 9. Interviewer challenges

### About the idea

#### Why can't I run a "longest path" search on the rooms directly?

**What they are testing:** whether you see what circles do to a best-path computation.

**How to reason:** what would the value of a room be? In a circle, room 1 would need the value of room 2, and room 2 the value of room 1.

**What I say:** "With circles, there's no first value to start from. And if I forbid visiting a room twice, I get a different problem. Take a room 1 with tunnels to 2 and 3 and back, and one tunnel from 1 to 4, one coin each. The best walk is 2, 1, 3, 1, 4 with four coins. A path that visits each room once gets at most three."

**Nuance:** the best path without repeated rooms, in a graph with circles, is a hard problem: no fast method is known for large inputs. The permission to walk through a room again is what makes this problem solvable in linear time.

#### How do you know that the groups come out in the right order?

**What they are testing:** the main step of the recommended solution. An answer like "that's how the algorithm works" isn't enough.

**How to reason:** take a tunnel from group C to group D. Compare the last finished rooms of both.

**What I say:** "I look at the first room of C and D that the walk enters. If it's in C, everything in D is behind it, so this room is finished after all of D. If it's in D, the walk can't get to C from there, so D is finished before C is entered. In both cases, C has the later last room. The second pass starts with the last ones, so C is collected before D."

**Nuance:** with Tarjan's method, which finds the groups in one pass, the order is the opposite: a group is closed after all groups that it leads to. Then `total` should mean the best walk that *starts* in the group, and I would take the largest total among the groups behind it. Both work, but mixing them up gives wrong results.

### About the details

#### Do you need the check for the same group?

**What they are testing:** if you know what every line of your program does.

**How to reason:** what would the program read without the check? `total` of the current group. Which value does it have at that moment?

**What I say:** "For the result, no. `total[g]` is still 0 while the group is being collected, so the maximum wouldn't change. I tried both examples without it, and the results are the same. I keep the check because it says what I mean. Without it, the program is right only because an array happens to be zero at that time."

**Nuance:** in Approach 2 the check is necessary. There, `total[g]` starts with the coins of the group. A tunnel inside the group would add them again in every round, and the loop would never end.

#### Two different groups lead into the current one. Why do you take the maximum and not the sum?

**What they are testing:** the meaning of `before`.

**How to reason:** a walk arrives through one tunnel. Can it have been in both groups?

**What I say:** "The walk comes from one of the two. If one of them leads to the other, a walk through both is already contained in the total of the later one. If I added them, I'd count two walks at once. With rooms 1 to 2 and 3, both to 4, and one coin each, adding gives 5 coins, although there are only 4 rooms."

**Nuance:** the sum is right for a different question. To *count* the walks into a group, you add up all the ways to arrive. "Best" needs the maximum, "how many" needs the sum.

## 10. Follow-up questions the interviewer might ask

**"Print a walk with the largest number of coins."**
Store for each group the tunnel that gave the largest `before`. Go back from the best group to get the path of groups. Inside a group, search a way from the room where you enter to each room in turn, and at the end to the room where you leave. The number of steps can be quadratic for a large group, since a tour through all its rooms may have to go round again and again. The path of groups alone costs O(n + m).

**"The start is fixed: room 1."**
Only walks from group(1) count. Set all totals to "not reachable", except for the group of room 1. A group is only computed from reachable groups. O(n + m) time and space.

**"Some rooms have negative coins, a fee that you must pay once if you enter."**
Then taking all rooms of a group is no longer always the best choice, and the merging breaks down. If a room is needed only as a passage, you pay for it. In general this is a much harder problem, and I would ask for small limits, and use sets as in Approach 1: O(2^n · n · m).

**"At the end, you must be back in the room where you started."**
Then you can never leave the group of the start, because there is no way back into it. The answer is the largest sum of coins of a single group, and no best path is needed. O(n + m) time and space.

**"What is the largest number of coins for each starting room?"**
Do the same computation on the reversed graph. Then `total[g]` is the best sum of a walk that starts in g, and all rooms of a group have the same answer. O(n + m) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding up everything that can be reached.** In Example 1, room 1 can reach all rooms, with 18 coins. But no walk contains both 3 and 4. The right answer is 16.
- **Always going to the richest next room.** In Example 2 this leads into room 4, a dead end, and gives 12 instead of 17.
- **Allowing each room only once.** In Example 2 the best path without repeated rooms is 5, 1, 3, 6, 7 with 16 coins (verified), one less than the best walk.
- **Expecting that the best walk ends in the last group.** With `total` of the last group as the answer, Example 1 gives 11 instead of 16 (verified). Example 2 doesn't show the mistake.

### Implementation mistakes

> [!MISTAKE] Sums in an `int`
> The coins of one room fit into `int`, but their sum doesn't. With `int` for `sum` and `total`, three rooms with 10^9 coins in a line give `2000000000` instead of `3000000000` (verified). The third total overflows to a negative number, and the maximum ignores it, so the output looks harmless.

- **Adding instead of taking the maximum.** For `4 4` / `1 1 1 1` / `1 2` / `1 3` / `2 4` / `3 4`, the program with `before += …` prints `5` (verified). Neither example shows it.
- **Adding the coins at each tunnel.** Add them once per room, when it is taken from the queue.
- **Using `total` with group numbers in the wrong direction.** The order fits walks that *end* in a group. For walks that start there, go through the groups from the last to the first.
- **A recursive depth-first search.** It works for the examples and can overflow the call stack for a line of 100,000 rooms.

## 12. Pattern recognition

**The pattern:** merge the strongly connected components, then do dynamic programming in topological order on what is left.

**Signals in the problem statement:**

- A directed graph in which vertices may be visited again, but count only once.
- "The most", "the best", or "how many different" along a walk.
- The problem would be a known best-path problem if there were no circles.
- n and m around 10^5, so sets are impossible.

**Related problems in this list:**

- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: the first half, finding the groups, with the full proof.
- [[cses-longest-flight-route|Longest Flight Route]]: the second half, a best path in a graph without circles.
- [[cses-game-routes|Game Routes]]: the same order, with sums instead of maxima.
- [[cses-reachability-queries|Reachability Queries]]: also merges first, and then passes sets on from group to group.
- [[cses-new-flight-routes|New Flight Routes]]: a question about the merged graph alone.

**Takeaway:** circles are not an obstacle if you may walk through them freely. Merge each into one point, and the order of the merging does the rest.

## 13. 60-second revision card

**Key insight:** in a group of rooms that can reach each other, you take all coins. Between groups there is no way back. So `total[g]` = coins of g + the largest total of a group that leads into g.

**Invariant:** when a group is collected in the second pass, all groups that lead into it are complete, with final totals.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Coin Collector with two passes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] coins = new int[n + 1], firstOut = new int[n + 1], firstBack = new int[n + 1];
        for (int r = 1; r <= n; r++) coins[r] = read(in);
        int[] a = new int[m + 1], b = new int[m + 1], out = new int[m + 1], back = new int[m + 1];
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
            out[t] = firstOut[a[t]]; firstOut[a[t]] = t;
            back[t] = firstBack[b[t]]; firstBack[b[t]] = t;
        }
        int[] order = new int[n], stack = new int[n], group = new int[n + 1];
        boolean[] seen = new boolean[n + 1];
        for (int s = 1, done = 0; s <= n; s++) {            // pass 1: order of finishing
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            stack[size++] = s;
            while (size > 0) {
                int r = stack[size - 1], t = firstOut[r];
                if (t == 0) {
                    order[done++] = r;
                    size--;
                } else {
                    firstOut[r] = out[t];
                    if (!seen[b[t]]) {
                        seen[b[t]] = true;
                        stack[size++] = b[t];
                    }
                }
            }
        }
        long[] total = new long[n + 1];
        long best = 0;
        for (int k = n - 1, g = 0; k >= 0; k--) {           // pass 2: groups, earlier ones first
            if (group[order[k]] != 0) continue;
            long sum = 0, before = 0;
            int size = 0;
            group[order[k]] = ++g;
            stack[size++] = order[k];
            while (size > 0) {
                int r = stack[--size];
                sum += coins[r];
                for (int t = firstBack[r]; t != 0; t = back[t]) {
                    if (group[a[t]] == 0) {
                        group[a[t]] = g;
                        stack[size++] = a[t];
                    } else if (group[a[t]] != g) {
                        before = Math.max(before, total[group[a[t]]]);
                    }
                }
            }
            total[g] = before + sum;
            best = Math.max(best, total[g]);
        }
        System.out.println(best);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `long` for every sum.
- Maximum over the arriving groups, not the sum.
- The answer is the best total of all groups, not the last one.
- Coins count once per room.

**What to say in one breath:** "I merge rooms that can reach each other, because there I can take everything. The merged graph has no circles. Kosaraju's second pass gives me the groups in an order where all groups leading into the current one are finished. So each total is the group's coins plus the largest total arriving, and the answer is the maximum. Linear time, with long."
