---
problemId: cses-distinct-routes-ii
title: Distinct Routes II
source: cses
sourceUrl: https://cses.fi/problemset/task/2130
difficulty: hard
patterns: [advanced, min-cost-flow, network-flow, shortest-paths, graphs]
relatedLessons: [a8-max-flow, a8-bellman-ford, a8-dijkstra, a8-graph-representation]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

A game has n rooms and m one-way teleporters. Each day you start in room 1 and must reach room n. Each use of a teleporter costs one coin, and you can use each teleporter at most once in the whole game, not once per day.

You want to play for exactly k days. Print the smallest total number of coins, and then the k routes. For each route, print the number of its rooms and then the rooms. If k days are not possible, print only `-1`. Any set of routes with the smallest total is accepted.

**Example 1** (the CSES example)

- Input: `8 10 2`, then the teleporters `1 2`, `1 3`, `2 5`, `2 4`, `3 5`, `3 6`, `4 8`, `5 8`, `6 7`, `7 8`
- Output: `6`, then the route `1 2 4 8` with 4 rooms and the route `1 3 5 8` with 4 rooms
- Why: each route uses 3 teleporters, and no teleporter appears twice.

**Example 2** (an extra example)

- Input: `9 11 2`, then the teleporters `1 2`, `2 3`, `3 9`, `1 4`, `4 3`, `2 5`, `5 9`, `1 6`, `6 7`, `7 8`, `8 9`
- Output: `6`, then the routes `1 2 5 9` and `1 4 3 9`
- Why: both routes cost 3 coins. The teleporter from 2 to 3 is not used.

**Example 3** (an extra example)

- Input: `3 2 1`, then the teleporters `1 2`, `3 2`
- Output: `-1`
- Why: no teleporter leads into room 3.

**What the problem statement guarantees**

- 2 ≤ n ≤ 500, 1 ≤ m ≤ 1000 and 1 ≤ k ≤ n − 1.
- 1 ≤ a, b ≤ n for each teleporter from a to b.
- No two teleporters have the same start and the same end.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two separate tasks: find the right teleporters, and turn them into routes.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw Example 2. Take the route 1, 2, 3, 9 on the first day. What does the second day cost then?
3. Solve Example 2 for 3 days and for 4 days by hand.
4. Suppose somebody gives you only the set of teleporters that are used, without any order. How do you get k routes out of it?
5. Write a solution that prints the routes, and check that no teleporter appears twice.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The shortest route of the first day can block several good routes of the second day. If a new day makes an earlier day give back a teleporter, how many coins do you get back?

> [!HINT] Hint 2: the kind of tool you need
> Let each new day search a cheapest way in a changed graph: an unused teleporter from a to b costs +1, and a used one may be walked backwards, from b to a, for −1. The search must be able to handle negative costs.

> [!HINT] Hint 3: almost the whole plan
> Repeat k times: find the cheapest way from 1 to n with Bellman-Ford, and flip each teleporter on it between "used" and "unused". Add up the costs. Don't print these ways, since they may contain backward steps. At the end, start k times in room 1 and follow used teleporters to room n, removing each one that you take.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 6 for 2 days, 10 for 3 days and -1 for 4 days
- [ ] I print the number of rooms, which is one more than the number of teleporters
- [ ] Each step of my printed routes is a teleporter from the input, in the right direction
- [ ] For -1, nothing else is printed, even if the first days worked
- [ ] I can say why a route never visits a room twice

## 3. Interview script: understand the problem (≈4 min)

**Me:** A used teleporter is gone for all later days, not only for today?

**Interviewer:** Yes. Each one works once in the whole game.

**Me:** Rooms may be used again on another day?

**Interviewer:** As often as you like.

**Me:** So this is like [[cses-distinct-routes|Distinct Routes]], where I looked for the largest number of days. What's new is that k is given, and that the total length of all routes should be small.

**Interviewer:** Right. Would you take the shortest route on the first day?

**Me:** Let me draw Example 2 and try.

```mermaid title="Example 2"
flowchart LR
    R1["1"] --> R2["2"]
    R2 --> R3["3"]
    R3 --> R9["9"]
    R1 --> R4["4"]
    R4 --> R3
    R2 --> R5["5"]
    R5 --> R9
    R1 --> R6["6"]
    R6 --> R7["7"]
    R7 --> R8["8"]
    R8 --> R9
```

**Me:** If I take 1, 2, 3, 9 on the first day, the route through 4 ends in room 3, because 3 → 9 is used. The route through 5 can't start, because 1 → 2 is used. So the second day must go 1, 6, 7, 8, 9 for 4 coins. That's 7 together. With 1, 2, 5, 9 and 1, 4, 3, 9, I pay only 6.

**Interviewer:** All three short routes have 3 teleporters. Maybe you only picked the wrong one?

**Me:** Here yes. But if I make the two detours longer, 1, 4, 5, 3 and 2, 6, 7, n, then there's only one shortest route, and it belongs to no best plan for two days. So looking only at the current day can't be enough.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n − 1 ≤ 499 | One search per day is fine. That is at most 499 searches. |
| 1 ≤ m ≤ 1000 | Each teleporter is used at most once, so the total is at most 1000 coins. |
| Each teleporter works once | An edge carries 0 or 1. "Used" is a yes-or-no mark. |
| Each use costs one coin | All costs are +1, or −1 when a teleporter is given back. Such small numbers can be exploited. |
| Start and end of two teleporters never both agree | A route written as rooms is unambiguous. |
| Any valid solution is accepted | My routes may differ from the example. |
| Time limit 1 s | Trying all sets of routes is impossible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A used teleporter is gone for the whole game | The days compete with each other. The order of the days does not matter. |
| Rooms can be shared | I mark teleporters, not rooms. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Teleporters from a to b and from b to a may both exist | The statement forbids only two with the same start and the same end. I keep them apart by their numbers. |
| A teleporter from a room to itself is harmless | It is not useful in a cheapest plan, so I need no special case. |
| A day ends when I reach room n for the first time | Going on would only cost more. |

### Edge cases I will keep in mind

- Room n cannot be reached: Example 3 gives -1.
- Some days are possible, but fewer than k: Example 2 with k = 4 gives only -1.
- A direct teleporter from 1 to n, next to a longer route.
- Teleporters in both directions between two rooms.
- Teleporters into room 1 and out of room n.
- The largest number of days: k = 499 with n = 500.
- One route through all 500 rooms.

## 4. Think out loud: from first idea to best solution

> "I could try all routes for each day. That's exponential. Taking the shortest free route each day is fast, but it can be wrong. This is a minimum-cost flow: k units go from 1 to n, each edge has one place, and each costs 1. So I add one day at a time on the cheapest way, where used teleporters may be given back. Then a second part splits the used teleporters into routes. And since all costs are +1 or −1, I can even replace the heap of Dijkstra by simple buckets."

[[cses-parcel-delivery|Parcel Delivery]] teaches **minimum-cost flow** from the beginning. The parts that are needed here are repeated below.

### Approach 1: Try every set of routes (too slow)

#### What I say out loud

> "I play day after day. In each room, I try every teleporter that is unused and leads to a room I haven't seen today. In room n, the next day begins. When k days are done, I compare the number of coins with the best plan so far, and copy the plan if it's better."

#### Intuition

This is **backtracking**: go forward with one choice, then take it back and try the next one. The picture shows the choices for Example 2 with k = 2.

```mermaid title="Example 2: all choices for two days"
flowchart TD
    S["day 1"] --> A["1, 2, 3, 9"]
    S --> B["1, 2, 5, 9"]
    S --> C["1, 4, 3, 9"]
    S --> D["1, 6, 7, 8, 9"]
    A --> A1["1, 6, 7, 8, 9: 7 coins"]
    B --> B1["1, 4, 3, 9: 6 coins"]
    B --> B2["1, 6, 7, 8, 9: 7 coins"]
    C --> C1["1, 2, 5, 9: 6 coins"]
    C --> C2["1, 6, 7, 8, 9: 7 coins"]
    D --> D1["three routes: 7, 7, 7 coins"]
```

Notice that the first day's choice 1, 2, 3, 9 never leads to 6 coins. Each plan also appears twice, once for each order of the two days.

#### Algorithm

1. `tryAll(days, room, seen, size, coins)`: today I am in `room`, and `days` days are left, with today. The array `plan` holds the rooms of all days so far.
2. Write `room` into `plan`. If it is n and more days are left, start the next day in room 1. If it was the last day and `coins` is smaller than `best`, copy the plan.
3. Otherwise mark the room as seen. For each unused teleporter from here to an unseen room: mark it as used, go on, and give it back.
4. Print the best plan. Each n in it ends a route. If there is no plan, print -1.

#### Why it is correct

A route that visits a room twice contains a circle. Without the circle, the route is shorter and uses fewer teleporters, so a best plan needs no such route. The program tries every sequence of k routes without repeated rooms and without a repeated teleporter. So it finds a best plan if there is one. And what it prints respects the rules, because used teleporters are skipped.

#### Dry run

Example 2 with k = 2, in the order of the program.

| Day 1 | Day 2 | Coins | `best` |
|---|---|---|---|
| 1, 2, 3, 9 | 1, 4, 3, then stuck: 3 → 9 is used | | |
| 1, 2, 3, 9 | 1, 6, 7, 8, 9 | 7 | 7 |
| 1, 2, 5, 9 | 1, 4, 3, 9 | 6 | 6, copied |
| 1, 2, 5, 9 | 1, 6, 7, 8, 9 | 7 | 6 |
| 1, 4, 3, 9 | 1, 2, 3, then stuck | | 6 |
| 1, 4, 3, 9 | 1, 2, 5, 9, then 1, 6, 7, 8, 9 | 6, 7 | 6 |
| 1, 6, 7, 8, 9 | 1, 2, 3, 9, then 1, 2, 5, 9, then 1, 4, 3, 9 | 7, 7, 7 | 6 |

There are 46 calls and 8 complete plans. It prints `6` and the routes `1 2 5 9` and `1 4 3 9`.

#### Java code

```java title="Approach 1: try every set of routes (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n, m;
    static int[] from, to;
    static boolean[] used;                                  // used[t] = teleporter t belongs to one of the routes
    static int[] plan, bestPlan;                            // the rooms of all routes, one route after the other
    static int best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        int k = read(in);
        from = new int[m];
        to = new int[m];
        for (int t = 0; t < m; t++) {
            from[t] = read(in);
            to[t] = read(in);
        }
        used = new boolean[m];
        plan = new int[m + k + 1];
        bestPlan = null;
        best = Integer.MAX_VALUE;
        tryAll(k, 1, new boolean[n + 1], 0, 0);
        if (bestPlan == null) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder().append(best).append('\n');
        int start = 0;
        for (int i = 0; i < best + k; i++) {
            if (bestPlan[i] != n) continue;                 // room n ends a route
            out.append(i - start + 1).append('\n');
            for (int j = start; j <= i; j++) out.append(bestPlan[j]).append(' ');
            out.append('\n');
            start = i + 1;
        }
        System.out.print(out);
    }

    /** `days` days are left, today included. I am in `room`, and `size` rooms and `coins` coins are behind me. */
    static void tryAll(int days, int room, boolean[] seen, int size, int coins) {
        plan[size++] = room;
        if (room == n) {
            if (days > 1) {
                tryAll(days - 1, 1, new boolean[n + 1], size, coins);
            } else if (coins < best) {
                best = coins;
                bestPlan = Arrays.copyOf(plan, size);
            }
            return;
        }
        seen[room] = true;
        for (int t = 0; t < m; t++) {
            if (from[t] != room || used[t] || seen[to[t]]) continue;
            used[t] = true;
            tryAll(days, to[t], seen, size, coins + 1);
            used[t] = false;                                // give the teleporter back and try another one
        }
        seen[room] = false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential.** Take w routes that share no teleporter, and k = w. Then the program tries them in every order, which is w! complete plans. I counted the calls for routes with one room in the middle: 36,058 for w = 7, 288,481 for w = 8, and 2,596,348 for w = 9. The official tests have up to 450 days.

#### Space complexity

**O(m + k · n)**: up to k days are open at the same time, each with its own `seen` array. The recursion is as deep as the plan is long, at most m + k rooms.

#### The bridge to the next approach

> "The order of the days doesn't matter, but the program tries all of them. I'd like to add the days one by one and never go back to an old plan. The shortest unused route each day isn't right: Example 2 gives 3 + 4 = 7. What stops me is that day 1 keeps its teleporters. So let the new day take one away. If day 2 comes to room 3 through room 4, it can use 3 → 9 in place of day 1. Then day 1 doesn't need 2 → 3 any more, and it continues from room 2 in another way. One teleporter is given back, and one coin is returned."

### Approach 2: One cheapest way per day, then split into routes (recommended)

#### What I say out loud

> "I treat it as a minimum-cost flow. An unused teleporter costs +1, forwards. A used one costs −1, backwards, which means giving it back. For each day, I find the cheapest way from 1 to n with Bellman-Ford, and flip every teleporter on it. If there's no way, it's -1. After k days I know which teleporters are used. Then I follow them from room 1 to room n, k times, and remove each one I take."

#### Intuition

**Part 1: which teleporters?** After day 1 took 1, 2, 3, 9 in Example 2, the cheapest way for day 2 has a backward step:

```text
way of day 2     1 ----> 4 ----> 3 ~~~~> 2 ----> 5 ----> 9
coins               +1      +1      -1      +1      +1        = 3

used before      1-2  2-3  3-9
now used         1-2       3-9  1-4  4-3  2-5  5-9            6 coins
```

Notice that 2 → 3 is gone from the list. The way of day 2 is not a route that anybody walks. It is a list of changes: four teleporters are added, and one is given back.

**Part 2: which routes?** The used teleporters form this graph:

```mermaid title="Example 2: the teleporters in use after two days"
flowchart LR
    R1["1"] --> R2["2"]
    R2 --> R5["5"]
    R5 --> R9["9"]
    R1 --> R4["4"]
    R4 --> R3["3"]
    R3 --> R9
```

Two teleporters leave room 1, two arrive in room 9, and in every other room as many arrive as leave. So I can start in room 1 and follow any used teleporter. In each room on the way, there is one that leads on.

**How it is stored.** Teleporter t has two entries: 2t forwards, and 2t + 1 backwards. `open[e]` says whether entry e may be used now. Exactly one of the two is open at any time. `e ^ 1` is the partner of e. So a teleporter is in use exactly if its backward entry is open.

#### Algorithm

1. Open all forward entries, and close all backward ones.
2. For each of the k days:
   - Set `dist[1] = 0` and all other distances to "not reached". Go through all entries again and again. If an open entry gives a smaller distance, store it, and remember the entry in `via`. Stop after a pass without a change.
   - If room n is not reached, print -1 and stop.
   - Add `dist[n]` to the coins. Go back from n to 1 along `via`. Close each entry on the way, and open its partner.
3. For each of the k days, start in room 1. Until room n is reached, find a used teleporter that starts in the current room, mark it as not used, and go to its end.
4. Print the coins, and then for each route its number of rooms and the rooms.

#### Why it is correct

**The coins are the smallest possible.** This is the rule from Parcel Delivery, with one place per edge. In short:

- A plan for a fixed number of days is the cheapest exactly if the open entries contain no circle with a negative cost. A cheaper plan would differ from mine by a set of circles, and one of them would have to be negative.
- At the start, all open entries cost +1, so there is no negative circle.
- Let d be the distances found on one day. Each open entry from a to b costs at least d[b] − d[a], and on the cheapest way it costs exactly that. So the partners that are opened cost exactly the difference as well. Around a circle, the differences add up to 0. So no circle is negative on the next day.

**-1 is right.** If no way with open entries is left, no larger number of days is possible. [[cses-download-speed|Download Speed]] has the proof.

**The used teleporters contain no circle.** If there were a circle of used teleporters, all their backward entries would be open. Walking the circle backwards would cost −1 per step, which is a negative circle. There is none.

**Splitting works.**

- *I never get stuck.* In each room except 1 and n, as many used teleporters arrive as leave. When I enter such a room, I use up one that arrives, so one that leaves is still there. After a complete route is removed, the numbers are balanced again, and one less leaves room 1. So room 1 has a teleporter for each of the k days.
- *I don't run in circles.* There are no circles, so a route never visits a room twice. It has at most n rooms and ends in n.
- *Nothing is left over.* After k routes, every room is balanced. If a teleporter were left, I could follow used ones for ever, and that needs a circle. So the lengths of the routes add up to the number of coins.

**The 20-second version to say to the interviewer:**

> "It's a minimum-cost flow with one place per teleporter. Each day takes the cheapest way, where a used teleporter can be given back for minus one. This never creates a negative circle, so the plan is the cheapest after every day. The used teleporters are balanced in every room and contain no circle. So I can peel off k routes by following them from room 1."

#### Dry run

Example 2 with k = 3. The table shows part 1.

| Day | `dist` for rooms 1 to 9 | Way | Coins | Total |
|---|---|---|---|---|
| 1 | 0, 1, 2, 1, 2, 1, 2, 3, 3 | 1, 2, 3, 9 | 3 | 3 |
| 2 | 0, 1, 2, 1, 2, 1, 2, 3, 3 | 1, 4, 3, 2, 5, 9 | 1 + 1 − 1 + 1 + 1 = 3 | 6 |
| 3 | 0, 2, 3, 2, 3, 1, 2, 3, 4 | 1, 6, 7, 8, 9 | 4 | 10 |

Look at room 4 on day 3. Its distance is 2, although 1 → 4 is used. The search goes 1, 6, 7, 8, 9 for 4 coins, then back to 3 and back to 4 for −1 each.

Part 2 takes the first used teleporter in the order of the input. 2 → 3 is not used.

| Day | Teleporters taken | Route | Printed |
|---|---|---|---|
| 1 | 1 → 2, 2 → 5, 5 → 9 | 1, 2, 5, 9 | `4` / `1 2 5 9` |
| 2 | 1 → 4, 4 → 3, 3 → 9 | 1, 4, 3, 9 | `4` / `1 4 3 9` |
| 3 | 1 → 6, 6 → 7, 7 → 8, 8 → 9 | 1, 6, 7, 8, 9 | `5` / `1 6 7 8 9` |

With k = 2, the program stops after the second line of both tables and prints `6` with the first two routes. With k = 4, a fourth search does not reach room 9, and it prints only `-1`.

#### Java code

```java title="Approach 2: one cheapest way per day, then split into routes (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = Integer.MAX_VALUE;               // "not reached"

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        int[] to = new int[2 * m];                          // entry 2t is teleporter t, entry 2t + 1 is its way back
        boolean[] open = new boolean[2 * m];                // open[e] = entry e may be used now
        for (int e = 0; e < 2 * m; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            open[e] = true;
        }

        int[] dist = new int[n + 1], via = new int[n + 1];
        int coins = 0;
        for (int day = 1; day <= k; day++) {
            // The cheapest way from room 1 to every room: +1 for a teleporter, -1 for giving one back.
            Arrays.fill(dist, FAR);
            dist[1] = 0;
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int e = 0; e < 2 * m; e++) {
                    int a = to[e ^ 1], b = to[e], cost = e % 2 == 0 ? 1 : -1;
                    if (open[e] && dist[a] != FAR && dist[a] + cost < dist[b]) {
                        dist[b] = dist[a] + cost;
                        via[b] = e;
                        changed = true;
                    }
                }
            }
            if (dist[n] == FAR) {
                System.out.println(-1);
                return;
            }
            coins += dist[n];
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                open[via[v]] = false;
                open[via[v] ^ 1] = true;
            }
        }

        // Teleporter t is in use if its way back is open. Follow such teleporters from room 1, once per day.
        StringBuilder out = new StringBuilder().append(coins).append('\n');
        int[] route = new int[n];
        for (int day = 1; day <= k; day++) {
            int size = 1, room = 1;
            route[0] = 1;
            while (room != n) {
                int e = 0;
                while (to[e + 1] != room || !open[e + 1]) e += 2;
                open[e + 1] = false;                        // this teleporter now belongs to today's route
                room = to[e];
                route[size++] = room;
            }
            out.append(size).append('\n');
            for (int i = 0; i < size; i++) out.append(route[i]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · n · m)** for part 1. A cheapest way has at most n − 1 entries, so each search ends after at most n passes, and a pass looks at 2m entries. With the limits, that is 499 · 500 · 2000, about 5 · 10^8 looks. By the rough guide of 10^8 simple steps per second, this bound alone does not promise one second. So I counted what really happens:

| Input | Days | Passes | Looks at entries |
|---|---|---|---|
| official test with the most days | 450 | 1,349 | 2.7 · 10^6 |
| a bad input that I built | 290 | 60,900 | 1.2 · 10^8 |

In the bad input, a dead end of 209 teleporters is listed from its end to its start. So each search needs 210 passes. The bound can't be reached completely: many days need many teleporters, and then few are left for a long line.

**Part 2** looks at up to m teleporters for each step of a route. All routes together have at most m steps, so this is O(m²), at most 10^6.

#### Space complexity

**O(n + m)**: two arrays with 2m places, and three with about n. The output is not counted. It has at most m + k rooms.

#### The bridge to the next approach

> "Each day pays for up to n passes, because of the negative costs. In Parcel Delivery, the distances of the day before turned all costs into non-negative ones, so that Dijkstra worked. That's possible here too. But there is more: all numbers are small. No distance is larger than n − 1. Dijkstra needs a heap to find the smallest distance. If there are only n possible distances, I can use one bucket for each and go through them in order."

### Approach 3: Buckets instead of passes (fastest)

#### What I say out loud

> "Each room gets a level: its distance on the day before. The adjusted cost of an entry is plus or minus one, plus the level of its start, minus the level of its end. That's never negative. Then I run Dijkstra, but with one bucket per distance and no heap. One day costs O(n + m), whatever the graph looks like. For splitting the routes, I use the entry lists and move the start of each list forward."

#### Intuition

After day 2 in Example 2, the levels are the distances of day 2. Here are some open entries and their adjusted costs for day 3.

```text
entry               cost   + level of a   - level of b   = adjusted
1 -> 6  (unused)     +1        + 0            - 1             0
8 -> 9  (unused)     +1        + 3            - 3             1
9 -> 3  (give back)  -1        + 3            - 2             0
2 -> 3  (unused)     +1        + 1            - 2             0
```

Notice that giving back costs 0 now, not −1. On any way from room 1 to a room v, the levels in the middle cancel out. So all ways to v change by the same amount, −level(v), and the cheapest one stays the cheapest.

The search puts a note with the room into the bucket of its distance, and goes through the buckets from 0 upwards:

```text
day 3
bucket 0:   1  6  7  8          no more coins than the level says
bucket 1:   9  3  4  5  2       one coin more than on day 2
```

Room 9 is in bucket 1, and its level was 3. So the way of day 3 costs 3 + 1 = 4.

#### Algorithm

1. Store the entries, and for each room a linked list of the entries that leave it. Set all levels to 0.
2. For each day:
   - Put room 1 into bucket 0. For d = 0 to n − 1, take notes out of bucket d until it is empty. If `dist` of the room is not d, the note is outdated: skip it. Otherwise look at all open entries of the room. If one makes a distance smaller, store it and put a note into the new bucket.
   - If room n is not reached, print -1 and stop.
   - Add `dist[v]` to `level[v]` for each reached room. Add `level[n]` to the coins.
   - Flip the entries on the way, as before.
3. Split into routes. In each room, move `head[room]` forward to the first used teleporter, take it, and set `head[room]` behind it.

A bucket is a linked list as well: `first[d]` is its newest note, and `below[x]` is the note under note x.

#### Why it is correct

**No adjusted cost is negative.** Approach 2 has shown that each open entry costs at least d[b] − d[a], also after the flip, where d are the distances of the day before. These are the levels. For the first day, all levels are 0, and all open entries cost +1.

**The buckets are a correct Dijkstra.** An entry with an adjusted cost of 0 or more leads into the same bucket or a later one. So when bucket d is empty and the loop moves on, no note can come into it again. The rooms are finished in the order of their distances, which is all that [[cses-shortest-routes-i|Dijkstra's method]] needs.

**n buckets are enough.** A way that visits no room twice has at most n − 1 steps, and each costs at most 1. So the real distance is at most n − 1. The levels are never negative, because the distances start with 0 or more and never go down. So the adjusted distance is at most n − 1 too. A larger sum on the way to it is not a cheapest one and is dropped, because `dist` starts with n.

**Rooms that are not reached** stay unreachable on all later days. The flip opens entries only between reached rooms. So their levels don't matter any more.

**The shorter search in part 2:** an entry that is skipped in a list is not in use, and it never comes into use again, because teleporters are only removed. So the start of the list may move behind it for good.

#### Dry run

Example 2 with k = 3.

| Day | Bucket 0 | Bucket 1 | Bucket 2 | Bucket 3 | Way | `level[9]` | Total |
|---|---|---|---|---|---|---|---|
| 1 | 1 | 2, 4, 6 | 7, 3, 5 | 9, 8 | 1, 2, 3, 9 | 0 + 3 = 3 | 3 |
| 2 | 1, 4, 3, 2, 5, 9, 6, 7, 8 | | | | 1, 4, 3, 2, 5, 9 | 3 + 0 = 3 | 6 |
| 3 | 1, 6, 7, 8 | 9, 3, 4, 5, 2 | | | 1, 6, 7, 8, 9 | 3 + 1 = 4 | 10 |

The rooms are listed in the order in which they are taken out. On day 2, all rooms are in bucket 0, because no distance has grown.

The lists begin with the newest entry. So this program finds the routes in another order: `1 6 7 8 9`, then `1 4 3 9`, then `1 2 5 9`. That is right as well.

#### Java code

```java title="Approach 3: buckets instead of passes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n, m;
    static int[] to, head, next;
    static boolean[] open;                                  // open[e] = entry e may be used now
    static int[] level, dist, via;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        int k = read(in);
        to = new int[2 * m];                                // entry 2t is teleporter t, entry 2t + 1 is its way back
        open = new boolean[2 * m];
        head = new int[n + 1];                              // the entries that leave each room, as linked lists
        next = new int[2 * m];
        Arrays.fill(head, -1);
        for (int e = 0; e < 2 * m; e += 2) {
            int a = read(in), b = read(in);
            to[e + 1] = a;
            to[e] = b;
            open[e] = true;
            next[e] = head[a];
            head[a] = e;
            next[e + 1] = head[b];
            head[b] = e + 1;
        }

        level = new int[n + 1];                             // level[v] = cheapest way to v on the day before
        dist = new int[n + 1];
        via = new int[n + 1];
        int coins = 0;
        for (int day = 1; day <= k; day++) {
            search();
            if (dist[n] == n) {                             // room n was not reached
                System.out.println(-1);
                return;
            }
            for (int v = 1; v <= n; v++) if (dist[v] < n) level[v] += dist[v];
            coins += level[n];
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                open[via[v]] = false;
                open[via[v] ^ 1] = true;
            }
        }

        StringBuilder out = new StringBuilder().append(coins).append('\n');
        int[] route = new int[n];
        for (int day = 1; day <= k; day++) {
            int size = 1, room = 1;
            route[0] = 1;
            while (room != n) {
                int e = head[room];
                while (e % 2 != 0 || !open[e + 1]) e = next[e];   // the way back is open: teleporter e is in use
                open[e + 1] = false;                        // now it belongs to today's route
                head[room] = next[e];                       // entries before it are not needed any more
                room = to[e];
                route[size++] = room;
            }
            out.append(size).append('\n');
            for (int i = 0; i < size; i++) out.append(route[i]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Dijkstra with one bucket for each distance 0 to n - 1. dist[v] = n means "not reached". */
    static void search() {
        int[] first = new int[n];                           // first[d] = newest note in bucket d, -1 = empty
        int[] below = new int[2 * m + 1], room = new int[2 * m + 1];
        int notes = 1;
        Arrays.fill(first, -1);
        Arrays.fill(dist, n);
        dist[1] = 0;
        room[0] = 1;
        below[0] = -1;
        first[0] = 0;
        for (int d = 0; d < n; d++) {
            while (first[d] != -1) {
                int a = room[first[d]];
                first[d] = below[first[d]];
                if (dist[a] != d) continue;                 // an old note: a was reached more cheaply since
                for (int e = head[a]; e != -1; e = next[e]) {
                    int b = to[e], sum = d + (e % 2 == 0 ? 1 : -1) + level[a] - level[b];
                    if (!open[e] || sum >= dist[b]) continue;
                    dist[b] = sum;
                    via[b] = e;
                    room[notes] = b;
                    below[notes] = first[sum];
                    first[sum] = notes++;
                }
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · (n + m)).** On one day, each room is processed once, since an outdated note is skipped. So each of the 2m entries is looked at once and writes at most one note. The loop over the buckets adds n steps. For the largest limits, that is about 499 · 2500, so 1.25 · 10^6 steps. Splitting costs O(n + m) in total, because the list starts only move forward.

For the bad input from Approach 2, I counted 580,000 looks instead of 1.2 · 10^8. For the official test with 450 days, it is 896,400 instead of 2.7 · 10^6.

#### Space complexity

**O(n + m)**: the entries, the lists, the levels, n buckets, and at most 2m + 1 notes.

## 5. Comparison table

n = number of rooms, m = number of teleporters, k = number of days. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every set of routes | exponential | exponential, at least k! for k separate routes | O(m + k · n), calls up to m + k deep |
| 2. One cheapest way per day | O(k · n · m), usually far less | O(k · n · m) | O(n + m) |
| 3. Buckets instead of passes | O(k · (n + m)) | O(k · (n + m)) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every set of routes | Follows the task word by word | Hopeless from about 10 days on | As a reference for tests |
| 2. One cheapest way per day | Short, no lists, no levels | The bound for the time looks bad | The answer in an interview |
| 3. Buckets instead of passes | A small, safe time bound | More arrays; levels and buckets must be explained | If the interviewer insists on the worst case, or if the graph is larger |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It consists of two parts that can be explained separately: the cheapest set of teleporters, and the splitting. Say openly that the bound of 5 · 10^8 is far from what happens, and offer Approach 3.

**Is it optimal?** No. Approach 3 is faster in the worst case. I don't claim that Approach 3 is the best possible, either. But every correct program must read essentially all m teleporters in the worst case, and 1.25 million steps leave nothing to gain here.

**When another one is better in practice:** Approach 3, as soon as n or m grows. Its code is about 30 lines longer.

**Where to stop:** after Approach 2 with tested output. In this problem, wrong routes are a greater danger than a slow search.

## 7. Interview script: code it and test it

### What I say while coding

> "Entry 2t is the teleporter, and 2t + 1 is giving it back. The cost follows from the number: even is +1, odd is −1."

> "`open` is a boolean, because each teleporter has one place. Flipping means: close this entry, and open its partner."

> "I must not print the ways of the search. The way of day 2 contains a step from 3 to 2, and there's no such teleporter."

> "In the second part, `open[e + 1]` means: teleporter e is in use. I close it when I take it, so that no other day can take it."

> "I collect the output, and print it at the end. For -1, I return before anything is written."

### Testing out loud

**A normal case, Example 1:** day 1 finds 1, 2, 4, 8, and day 2 finds 1, 3, 5, 8, both for 3 coins. It prints `6`, `4`, `1 2 4 8`, `4`, `1 3 5 8`. Correct.

**Example 2 with k = 2:** 3 coins, then 3 coins with one teleporter given back. The routes are `1 2 5 9` and `1 4 3 9`. Six different teleporters, all from the input. Correct.

**Room n cannot be reached, Example 3:** the first search reaches only room 2. It prints `-1`. Correct.

**Fewer than k days, Example 2 with k = 4:** three days succeed, and the fourth search doesn't reach room 9. It prints only `-1`. Correct.

**A direct teleporter, `3 3 2` / `1 2` / `2 3` / `1 3`:** day 1 takes 1, 3 for 1 coin, and day 2 takes 1, 2, 3 for 2 coins. It prints `3` and the routes `1 2 3` and `1 3`. Correct.

**Both directions, `4 5 2` / `1 2` / `2 3` / `3 2` / `3 4` / `1 4`:** 1 coin and 3 coins. It prints `4` with `1 2 3 4` and `1 4`. The teleporter from 3 to 2 is not used. Correct.

**Into room 1 and out of room n, `3 4 1` / `1 2` / `2 1` / `2 3` / `3 1`:** it prints `2` and `1 2 3`. Correct.

**The largest number of days:** 498 routes over one room each and a direct teleporter, with n = 500 and k = 499. The total is 997 coins, and all routes are valid. Correct.

**One route through all 500 rooms:** 499 coins, and 500 rooms in one line. With k = 2 it is `-1`. Correct.

**Official tests:** Approaches 2 and 3 pass all 10 CSES tests stored with this site. Approach 1 solves the first two, which have 2 and 3 days, and is too slow for the others. Since other routes are right too, my test walks each printed route on the input.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Once per game, rooms may repeat, -1 |
| By hand | 4 min | Example 2: 7 against 6 |
| First idea | 3 min | All routes, and why that explodes |
| Giving back | 7 min | +1 and −1, the way 1, 4, 3, 2, 5, 9 |
| Splitting | 5 min | Balanced rooms, no circles |
| Code | 10 min | Search, flip, follow |
| Test | 5 min | k = 2, 3 and 4 on Example 2 |
| Challenges and follow-ups | 7 min | Worst case, levels, buckets |

**Where the time should go:** into Example 2. The step from 3 to 2 explains both why the coins are right and why the ways of the search are not the routes.

**If you get stuck:**

1. If the greedy plan fails and you don't see how to repair it, write both plans below each other. Mark which teleporters are new and which are gone. That list is the way with the backward step.
2. If you can compute the number of coins, but not the routes, write down the used teleporters and count arriving and leaving ones for each room.
3. If you forget the cheapest-way rule, solve [[cses-distinct-routes|Distinct Routes]] first, for any k routes. The program has the same structure, and only the search changes.

## 9. Interviewer challenges

### About the idea

#### A breadth-first search also finds a way with the fewest steps. Why not use it?

**What they are testing:** whether you see that a backward step is not one step more, but one coin less.

**How to reason:** compare the two candidates of day 2 in Example 2, once by the number of steps and once by coins.

**What I say:** "The way 1, 4, 3, 2, 5, 9 has five steps, and 1, 6, 7, 8, 9 has four. A breadth-first search takes the second one. But the first one costs only 3 coins, because one step gives a coin back. I tried it: counting each step as +1 gives 7 coins instead of 6."

**Nuance:** for the question "how many days are possible", breadth-first search is fine, because any way with open entries adds a day. It is wrong only when the coins matter.

#### Can a printed route visit the same room twice?

**What they are testing:** whether you can connect "cheapest" with the shape of the routes.

**How to reason:** a repeated room means a circle of used teleporters. What would that say about the cost?

**What I say:** "No. A circle of used teleporters would be wasted coins. In terms of the algorithm, walking it backwards would be a negative circle among the open entries, and there's never one. So the used teleporters have no circle at all, and each route visits different rooms. Two different routes may share a room, though."

**Nuance:** in the version without costs, a flow can contain circles, and there one has to think about them. Here the small total removes them for free.

### About the program

#### Which day gets which route? Is the first printed route the way of the first day?

**What they are testing:** whether you mix up the rounds of the search and the days of the game.

**How to reason:** follow Example 2. Which way does the first round find, and which routes are printed?

**What I say:** "No. Round 1 finds 1, 2, 3, 9, and this route isn't printed at all for k = 2. Round 2 changes it. Only the set of used teleporters counts at the end. The game doesn't care about the order of the days, so I may print the routes in any order."

**Nuance:** if two routes meet in a room, there are several ways to split. All of them use the same teleporters, so all have the same total.

#### Your bound is 5 · 10^8. Would you submit this for a limit of one second?

**What they are testing:** whether you can deal honestly with a bound that is too pessimistic.

**How to reason:** what would be needed for the bound: 499 days *and* 500 passes on each day. Can both happen with 1000 teleporters?

**What I say:** "Yes, but I'd say why. For many passes on each day, the search must follow a long chain of rooms. For many days, I need many separate routes. Both need teleporters, and there are only 1000. The worst input I tried has about 1.25 · 10^8 cheap steps, and it finished in time on my computer. If I needed a guarantee, I would use Approach 3 with about 1.25 · 10^6 steps."

**Nuance:** my worst input is not a proof that nothing is worse. The proven bound for Approach 2 is still O(k · n · m).

## 10. Follow-up questions the interviewer might ask

**"What does each number of days cost, from 1 up to the largest possible one?"**
Print the running total after each round. The plan is the cheapest after every round, so one run answers all of them. In Example 2, the totals are 3, 6 and 10. The time stays O(k · n · m), or O(k · (n + m)) with buckets.

**"The teleporters have different prices."**
Give each entry its price, and the partner the negative price. Approach 2 needs no other change. For Approach 3, there may be too many different distances for buckets, so use a heap: O(k · m log m), as in [[cses-parcel-delivery|Parcel Delivery]].

**"Each room, except the first and the last, may be used only once as well."**
Split each room into an entrance and an exit with one edge between them, which has one place and costs nothing. Teleporters lead from exits to entrances. The number of nodes doubles, and the bounds stay the same. In Approach 3, an edge can now cost 0, which the buckets allow.

**"I have a fixed number of coins. How many days can I play?"**
Run the rounds, and stop before the total gets larger than the budget. The cost of a round never goes down, so no later day is cheaper. O(k · n · m) time for the k days that fit.

**"Make the longest of the k routes as short as possible, not the sum."**
That is a different problem, and a hard one: it is NP-hard already for two routes. The sum can be split over single teleporters, which is why circles of changes work. The maximum can't. For small inputs, a search over all routes with a limit would work.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the shortest unused route each day.** Example 2 gives `7` for two days, and `-1` for three days, although three days are possible for 10 coins (verified).
- **Counting a backward step as +1.** Then Example 2 gives `7` for k = 2 and `12` for k = 3 (verified). In the second case, even the routes are right, and only the total is wrong.
- **Printing the ways of the search.** The second way in Example 2 is 1, 4, 3, 2, 5, 9, and there is no teleporter from 3 to 2.
- **Printing a partial answer.** If only 3 of 4 days are possible, the output is `-1` and nothing else.

### Implementation mistakes

> [!MISTAKE] Not removing teleporters while splitting
> If `open[e + 1] = false` is missing in part 2, each day follows the same teleporters. Example 2 prints the total 6, and then the route `1 2 5 9` twice (verified). The first line is right, so a test that compares only the number does not notice it.

- **Printing the number of teleporters.** The example shows `4` before `1 2 4 8`. That is the number of rooms.
- **Opening the partner, but not closing the entry.** Then a teleporter is used and unused at the same time. The program stops with an `ArrayIndexOutOfBoundsException` on Example 2 while splitting (verified).
- **`level[v] = dist[v]` instead of `+=`** in Approach 3. Example 2 with k = 3 then gives `7` instead of `10`, with correct routes (verified).
- **Adding ±1 to "not reached".** With `Integer.MAX_VALUE`, adding 1 gives a huge negative number. Without the check, Example 2 prints `-2147483645` as its total (verified).

## 12. Pattern recognition

**The pattern:** minimum-cost flow with one place per edge, followed by splitting the flow into routes.

**Signals in the problem statement:**

- "At most once" for edges, and several trips between the same two places.
- The number of trips is given, and the *total* length or price should be small.
- The best single trip can hurt the other trips.
- The routes must be printed, not only the total.
- A few hundred nodes and about a thousand edges.

**Related problems in this list:**

- [[cses-distinct-routes|Distinct Routes]]: the same rooms, but the largest number of days, without costs.
- [[cses-parcel-delivery|Parcel Delivery]]: any number of places and any price per edge, and only the total is printed.
- [[cses-task-assignment|Task Assignment]]: a cheapest set of pairs, which is a flow with two layers.
- [[cses-grid-puzzle-ii|Grid Puzzle II]]: the same method for rows and columns of a grid.
- [[cses-shortest-routes-i|Shortest Routes I]]: one traveller. This is the case k = 1 with prices.

**Takeaway:** search for changes, not for routes. The routes come at the end, from the set of edges that are used.

## 13. 60-second revision card

**Key insight:** a new day may take a teleporter away from an old one and gets a coin back. So search the cheapest way with +1 for unused teleporters and −1 for used ones, walked backwards.

**Invariant:** after each day, the open entries contain no negative circle. So the plan is the cheapest for this number of days, and the used teleporters contain no circle.

**Complexity:** O(k · n · m) time with Bellman-Ford, O(k · (n + m)) with levels and buckets. O(n + m) space.

**Code skeleton:**

```java title="Distinct Routes II with Bellman-Ford and splitting"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in), far = 1_000_000, coins = 0;
        int[] to = new int[2 * m], dist = new int[n + 1], via = new int[n + 1];
        boolean[] open = new boolean[2 * m];
        for (int e = 0; e < 2 * m; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            open[e] = true;
        }
        for (int day = 0; day < k; day++) {
            Arrays.fill(dist, far);
            dist[1] = 0;
            for (boolean changed = true; changed; ) {
                changed = false;
                for (int e = 0; e < 2 * m; e++) {
                    int d = dist[to[e ^ 1]] + (e % 2 == 0 ? 1 : -1);
                    if (!open[e] || dist[to[e ^ 1]] == far || d >= dist[to[e]]) continue;
                    dist[to[e]] = d;
                    via[to[e]] = e;
                    changed = true;
                }
            }
            if (dist[n] == far) {
                System.out.println(-1);
                return;
            }
            coins += dist[n];
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                open[via[v]] = false;
                open[via[v] ^ 1] = true;
            }
        }
        StringBuilder out = new StringBuilder().append(coins).append('\n');
        for (int day = 0; day < k; day++) {
            StringBuilder route = new StringBuilder("1 ");
            int size = 1;
            for (int room = 1; room != n; size++) {
                int e = 0;
                while (to[e + 1] != room || !open[e + 1]) e += 2;
                open[e + 1] = false;
                room = to[e];
                route.append(room).append(' ');
            }
            out.append(size).append('\n').append(route).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Backward steps cost −1, so no breadth-first search.
- Don't print the ways of the search. Split the used teleporters.
- Remove each teleporter when it is taken.
- Print the number of rooms, and only `-1` if a day fails.

**What to say in one breath:** "This is a minimum-cost flow with one place per teleporter. For each day I find the cheapest way with Bellman-Ford, where a used teleporter can be walked backwards for minus one coin, and I flip all teleporters on it. If a day finds no way, it's -1. At the end, the used teleporters are balanced and have no circle, so I follow them k times from room 1 to room n and remove what I take."
