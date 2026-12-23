---
problemId: cses-distinct-routes
title: Distinct Routes
source: cses
sourceUrl: https://cses.fi/problemset/task/1711
difficulty: medium
patterns: [graphs, max-flow, edge-disjoint-paths, bfs]
relatedLessons: [a8-max-flow, a8-bfs, a8-graph-representation, a8-euler-path, a6-dfs]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A game has n rooms and m teleporters. A teleporter `a b` brings you from room a to room b, in this direction only. Every day you start in room 1 and must reach room n. Each teleporter works only once in the whole game.

Find the largest number of days that you can play. Print this number, and then a route for each day. A route has two lines: the number of rooms on it, and the rooms in order. If several solutions are right, any of them is accepted.

**Example 1** (the CSES example)

- Input: `6 7`, then the teleporters `1 2`, `1 3`, `2 6`, `3 4`, `3 5`, `4 6`, `5 6`
- Output: `2`, then `3` / `1 2 6`, then `4` / `1 3 4 6`
- Why: only two teleporters leave room 1, so more than two days are impossible. `1 3 5 6` would be right for the second day too.

**Example 2** (an extra example)

- Input: `8 9`, then the teleporters `1 2`, `2 3`, `3 4`, `4 8`, `1 5`, `5 6`, `6 7`, `7 8`, `2 7`
- Output: `2`, then `5` / `1 5 6 7 8`, then `5` / `1 2 3 4 8`
- Why: the two routes have no teleporter in common. The teleporter from 2 to 7 is not used at all.

**What the problem statement guarantees**

- 2 ≤ n ≤ 500 and 1 ≤ m ≤ 1000.
- 1 ≤ a, b ≤ n for each teleporter.
- No two teleporters have the same start and the same end.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two questions: how many days are possible, and how do you get clean routes to print?

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2. Take the shortest route from 1 to 8 for the first day. What is left for the second day?
3. You are now stuck with one day, but two are possible. Which change of the first route helps?
4. Look at the teleporters of the two right routes as a set, without any order. How can you find the routes in this set again?
5. Write a solution, and check its routes teleporter by teleporter.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A good first route can use a teleporter that a better plan leaves out. Don't throw the route away. Let the second route correct it: the two can exchange their second halves.

> [!HINT] Hint 2: the kind of tool you need
> This is a maximum flow in which every teleporter can carry one unit. When a teleporter is used, the search may go over it backwards, and that sets it free again.

> [!HINT] Hint 3: almost the whole plan
> Search routes from 1 to n over free teleporters and backwards over used ones, and switch each step between free and used. Repeat until no route is found, and count the rounds. Only then build the output: start in room 1, follow used teleporters, and remove each one that you follow, until you are in room n. Do this once for each day.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 2 days, not 1
- [ ] Each printed step is a teleporter of the input, in the right direction
- [ ] No teleporter is printed twice, also not on different days
- [ ] The number before each route counts rooms, not teleporters
- [ ] If room n can't be reached, the output is a single `0`

## 3. Interview script: understand the problem (≈4 min)

**Me:** I have to find as many routes as possible. May two routes visit the same room?

**Interviewer:** Yes. Only the teleporters are used up.

**Me:** May one route visit a room twice?

**Interviewer:** What does the statement forbid?

**Me:** Only using a teleporter twice. So a detour through the same room is legal, as long as the teleporters are different. It would be a waste, but not wrong.

**Interviewer:** Agreed.

**Me:** Do the routes have to be short?

**Interviewer:** No. The number of days counts, nothing else.

**Me:** Let me draw Example 2.

```mermaid title="Example 2: the short way uses 1 to 2 and 7 to 8"
flowchart LR
    C1["1"] --> C2["2"]
    C2 --> C3["3"]
    C3 --> C4["4"]
    C4 --> C8["8"]
    C1 --> C5["5"]
    C5 --> C6["6"]
    C6 --> C7["7"]
    C7 --> C8
    C2 -->|"tempting"| C7
```

**Me:** The shortest route is 1, 2, 7, 8. If I take it, 1 → 2 and 7 → 8 are gone. The upper way has lost its beginning, and the lower way has lost its end. So I can't play a second day.

**Interviewer:** But two days are possible.

**Me:** Yes, along the top and along the bottom. So taking short routes first and never changing them is wrong. And I see a limit: two teleporters leave room 1, so there can't be more than two days.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m ≤ 1000 | Trying all sets of routes is impossible. All routes together have at most 1000 steps, so the output is small. |
| 2 ≤ n ≤ 500 | Start and goal are different rooms, so each route has at least one step. |
| Each teleporter works once in the whole game | The limit belongs to teleporters, not to rooms. |
| No two teleporters have the same start and end | A printed step `a b` names one teleporter without doubt. |
| Any valid solution is accepted | I'm free in the choice and the order of the routes. |
| Time limit 1 s | Hundreds of searches with a few thousand steps each are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Rooms may be shared by routes | I don't mark rooms as used. |
| A route may visit a room twice | I don't have to clean up such routes, but I can. |
| Long routes are fine | I maximise the number of days only. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Room n may be unreachable | The statement doesn't exclude it. Then I print `0` and no routes. |
| A teleporter from a room to itself may appear | The statement excludes only two teleporters with the same pair. My search never uses one, since the room is already visited. |

### Edge cases I will keep in mind

- The smallest game with a route, `2 1` / `1 2`: one day.
- A teleporter in the wrong direction, `2 1` / `2 1`: 0 days.
- Room n can't be reached: `0`.
- Teleporters that lead into room 1 or out of room n.
- A teleporter from a room to itself.
- A teleporter directly from 1 to n, next to longer routes.
- A solution in which a route visits a room twice.

## 4. Think out loud: from first idea to best solution

> "I could list all routes and choose a largest set without a common teleporter. That explodes. Taking the shortest route again and again is fast, but one bad route can cost a day. If later routes may take back steps of earlier ones, the number becomes right. But then the routes that my search found aren't the routes to print, because they contain backward steps. So I look at the used teleporters as a set, and take the routes out of it at the end."

Routes without a common edge are called **edge-disjoint**. The lesson [[a8-max-flow|Maximum flow]] has more background.

### Approach 1: Try every set of routes (too slow)

#### What I say out loud

> "I list all routes from 1 to n that visit no room twice. Then I go through the list. For each route, I either take it, if its teleporters are still unused, or I leave it. The largest set wins."

#### Intuition

A route that visits a room twice can be shortened by leaving out the part in between. So routes without a repeated room are enough. For Example 2, there are three:

```mermaid title="Example 2: take or leave each route (some branches)"
flowchart TD
    A["start"] -->|"take 1 2 3 4 8"| B["1 day"]
    A -->|"leave it"| C["0 days"]
    B -->|"1 2 7 8: not possible, 1 to 2 is used"| D["1 day"]
    D -->|"take 1 5 6 7 8"| E["2 days: best"]
    C -->|"take 1 2 7 8"| F["1 day"]
    F -->|"1 5 6 7 8: not possible, 7 to 8 is used"| G["1 day"]
```

Notice the right part. As soon as 1 2 7 8 is chosen, both other routes are blocked.

#### Algorithm

1. `collect`: extend a route from room 1 by every teleporter to a room not yet on it. In room n, store the route.
2. `choose(i)`: if all routes are decided, compare the chosen set with the best one.
3. If no teleporter of route i is used, take it: mark its teleporters, call `choose(i + 1)`, and remove the marks.
4. In any case, call `choose(i + 1)` without route i.

#### Why it is correct

Take any best solution, and shorten its routes so that no room repeats. They still have no teleporter in common, and their number is the same. All these routes are in the list. The program tries every set of routes from the list that has no common teleporter, so it also tries this one.

#### Dry run

Example 2. A is `1 2 3 4 8`, B is `1 2 7 8`, C is `1 5 6 7 8`.

| Decision on A | on B | on C | Days | Best so far |
|---|---|---|---|---|
| take | not possible | take | 2 | {A, C} |
| take | not possible | leave | 1 | {A, C} |
| leave | take | not possible | 1 | {A, C} |
| leave | leave | take | 1 | {A, C} |
| leave | leave | leave | 0 | {A, C} |

`choose` is called 11 times. The program prints `2`, then `5` / `1 2 3 4 8` and `5` / `1 5 6 7 8`.

#### Java code

```java title="Approach 1: try every set of routes (only for small games)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static int n, m;
    static int[] from, to;
    static boolean[] visited, used;
    static int[] path;
    static final List<int[]> ROUTES = new ArrayList<>(), CHOSEN = new ArrayList<>(), BEST = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        from = new int[m + 1];
        to = new int[m + 1];
        for (int s = 1; s <= m; s++) {
            from[s] = read(in);
            to[s] = read(in);
        }
        visited = new boolean[n + 1];
        used = new boolean[m + 1];
        path = new int[n];
        ROUTES.clear();
        CHOSEN.clear();
        BEST.clear();
        collect(1, 0);
        choose(0);
        StringBuilder out = new StringBuilder().append(BEST.size()).append('\n');
        for (int[] route : BEST) {
            out.append(route.length + 1).append("\n1");
            for (int s : route) out.append(' ').append(to[s]);
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Stores every route from room v to room n that visits no room twice. path[0..length-1] leads to v. */
    static void collect(int v, int length) {
        if (v == n) {
            int[] route = new int[length];
            System.arraycopy(path, 0, route, 0, length);
            ROUTES.add(route);
            return;
        }
        visited[v] = true;
        for (int s = 1; s <= m; s++) {
            if (from[s] != v || visited[to[s]]) continue;
            path[length] = s;
            collect(to[s], length + 1);
        }
        visited[v] = false;
    }

    /** Decides for route i and all later ones whether to take them. */
    static void choose(int i) {
        if (i == ROUTES.size()) {
            if (CHOSEN.size() > BEST.size()) {
                BEST.clear();
                BEST.addAll(CHOSEN);
            }
            return;
        }
        int[] route = ROUTES.get(i);
        boolean possible = true;
        for (int s : route) possible &= !used[s];
        if (possible) {
            for (int s : route) used[s] = true;
            CHOSEN.add(route);
            choose(i + 1);
            CHOSEN.remove(CHOSEN.size() - 1);
            for (int s : route) used[s] = false;
        }
        choose(i + 1);                                      // without route i
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential, twice.** With R routes, there can be up to 2^R sets, and R itself can be exponential in n. A grid of 20 times 25 rooms, with teleporters to the right and downwards, has only 955 teleporters. But it has 800,472,431,850 routes from corner to corner.

#### Space complexity

**O(R · n)** for the list of routes, and up to R + n nested calls.

#### The bridge to the next approach

> "I can't even list all routes, so I must choose one without knowing the others. Which one? A short route uses up few teleporters and leaves more for the other days. That sounds reasonable. So: take the shortest route, remove its teleporters, and repeat."

### Approach 2: Take the shortest route and never look back (fast, but can be too few)

#### What I say out loud

> "Breadth-first search finds the route with the fewest teleporters. I print it, remove its teleporters, and search again. I already have a bad feeling because of the drawing, so I'll test Example 2 right away."

#### Intuition

This is a **greedy** method. It looks only at the length of a route, and not at what the route takes away from others.

```text
Example 2 after the first day (1 2 7 8)

upper way    1  x  2 -> 3 -> 4 -> 8       the beginning is missing
lower way    1 -> 5 -> 6 -> 7  x  8       the end is missing
```

Notice that both rests are intact. If I could join the beginning of the lower way to the end of the upper way, I'd have a second route.

#### Algorithm

1. Store for each room the list of its teleporters: `head[v]` is the first one, `next[e]` the one after e.
2. Search the shortest route from 1 to n over unused teleporters. `via[v]` is the teleporter that led to v.
3. If there is none, stop.
4. Walk back from n to 1 along `via`. Mark the teleporters as used, and write down the rooms.
5. Repeat from step 2.

#### Why it is correct

It isn't. The routes it prints are valid, because each search uses unused teleporters only. So the number is never too large. But it can be too small. In Example 2, it finds 1 day instead of 2.

It stays in the list because the next approach keeps nearly all of its code.

#### Dry run

Example 2.

| Day | Rooms reached by the search, in order | Route | Used afterwards |
|---|---|---|---|
| 1 | 1, 5, 2, 6, 7, 3, 8 | 1, 2, 7, 8 | 1→2, 2→7, 7→8 |
| 2 | 1, 5, 6, 7 | none, 7 → 8 is used | |

It prints `1`, then `4` / `1 2 7 8`.

#### Java code

```java title="Approach 2: shortest routes, never changed (can be too few)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] head, next, from, to;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first teleporter in room v, 0 = none
        next = new int[m + 1];                              // next[e] = the teleporter after e in the same room
        from = new int[m + 1];
        to = new int[m + 1];
        used = new boolean[m + 1];
        for (int e = 1; e <= m; e++) {
            from[e] = read(in);
            to[e] = read(in);
            next[e] = head[from[e]];
            head[from[e]] = e;
        }
        int days = 0;
        int[] via = new int[n + 1];
        StringBuilder out = new StringBuilder();
        while (takeShortest(via)) {
            int size = 1;
            String route = "" + n;
            for (int v = n; v != 1; v = from[via[v]]) {
                used[via[v]] = true;                        // gone for good
                route = from[via[v]] + " " + route;
                size++;
            }
            out.append(size).append('\n').append(route).append('\n');
            days++;
        }
        System.out.print(days + "\n" + out);
    }

    /** Looks for a route with the fewest teleporters. via[v] = the teleporter that led to v. */
    static boolean takeShortest(int[] via) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 1;
        queue[0] = 1;
        seen[1] = true;
        for (int i = 0; i < size && !seen[n]; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (used[e] || seen[to[e]]) continue;
                seen[to[e]] = true;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        return seen[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · (n + m))** for k ≥ 1 found routes. Each day needs one search, and one more search fails. Building the text of a route by putting rooms in front of it costs up to the square of its length. All routes together have at most m steps, so that is at most about n · m characters.

#### Space complexity

**O(n + m)** for the lists, the marks and the output.

#### The bridge to the next approach

> "The second search was stuck in room 7. The teleporter from 7 to 8 is used by the first route, which came to 7 from room 2. Suppose the second player takes over from here: the second route goes on from 7 to 8. Then the first player is in room 2 and needs another way to 8. From 2, there is one: 3, 4, 8. So the search went from 7 back to 2, and set the teleporter 2 → 7 free. If I allow this backward step, the search finds the second day by itself."

### Approach 3: Take steps back, then collect the routes (recommended)

#### What I say out loud

> "A used teleporter may be walked backwards in the search, which sets it free. Each successful search adds one day. The routes of the searches are not the final routes. So at the end, I start in room 1 and follow used teleporters to room n, removing each one that I follow. I do that once per day."

#### Intuition

**Recap of the flow idea.** Each teleporter gets a partner entry in the other direction. At first, only the teleporter is free. When the search uses it, it becomes blocked, and its partner becomes free. When no search succeeds any more, the number of routes is the largest possible. [[cses-download-speed|Download Speed]] explains and proves this from the beginning. Here, every capacity is 1, so a `boolean` is enough.

What happens to the routes when a step is taken back? They exchange their second halves:

```text
search 1:    1   2 | 7   8
search 2:    1   5   6   7 | (back to) 2 | 3   4   8

room 2:      the first route now goes on as search 2 does:   1  2  3  4  8
room 7:      the second route now goes on as search 1 did:   1  5  6  7  8
```

Notice that 2 → 7 has disappeared. It was used by search 1, and set free by search 2.

I don't have to do these exchanges in the program. At the end, I have a set of used teleporters:

```mermaid title="Example 2: the used teleporters after two searches"
flowchart LR
    C1["1"] --> C2["2"] --> C3["3"] --> C4["4"] --> C8["8"]
    C1 --> C5["5"] --> C6["6"] --> C7["7"] --> C8
```

Notice that every room between start and goal has as many used arrows in as out. So whoever enters a room can also leave it.

#### Algorithm

1. Teleporter s gets the entries 2s (free) and 2s + 1 (its way back, not free). The partner of e is `e ^ 1`.
2. While breadth-first search finds a way from 1 to n over free entries: block each entry on the way, free its partner, and count a day.
3. For each day: start in room 1. In room v, go through its list until there is a used teleporter. That is an even entry that isn't free. Follow it, and drop it and everything before it from the list. Stop in room n.
4. Print the length and the rooms of each route.

#### Why it is correct

**The number of days is the largest possible.** When the last search fails, let S be the set of rooms that it reached. Every teleporter that leaves S is used, or the search would have followed it. No teleporter that enters S is used, or the search could have walked it backwards. So each used teleporter over the border leads out of S, and there are exactly as many of them as days. And no plan can have more days, because each day needs its own teleporter out of S.

**The balance.** A search changes the used teleporters so that for each room except 1 and n, the number of used teleporters in equals the number out. This follows step by step, as in [[cses-download-speed|Download Speed]]. In room 1, as many go out as there are days, and none come in, because no search returns to room 1. In the same way, no used teleporter leaves room n.

**Collecting never gets stuck.** Before each day, all rooms in between are balanced. When I enter a room v that isn't n, I have used up one more teleporter into v than out of v. So one used teleporter out of v is left. The walk ends, since each teleporter is taken only once, and it can only end in room n. After the walk, the rooms are balanced again.

**The routes share no teleporter,** because each one is dropped from its list when it is followed.

**The 20-second version to say to the interviewer:**

> "Each successful search adds one day, and may set earlier teleporters free by walking them backwards. When the search fails, all teleporters out of the reached rooms are used, one per day, so more days are impossible. In the set of used teleporters, each room has as many in as out. So I can start in room 1 and follow them, and I can only stop in room n. I remove what I follow, and repeat for each day."

#### Dry run

Example 2, first the searches.

| Search | Way | Newly used | Set free | Days |
|---|---|---|---|---|
| 1 | 1, 2, 7, 8 | 1→2, 2→7, 7→8 | | 1 |
| 2 | 1, 5, 6, 7, back to 2, 3, 4, 8 | 1→5, 5→6, 6→7, 2→3, 3→4, 4→8 | 2→7 | 2 |
| 3 | none, room 1 has no free entry | | | 2 |

Now the routes are collected.

| Day | Room | What the list of the room offers | Go to |
|---|---|---|---|
| 1 | 1 | 1→5 is used | 5 |
| 1 | 5, 6 | 5→6 and 6→7 are used | 6, 7 |
| 1 | 7 | first the way back of 2→7: skip it. Then 7→8 is used | 8 |
| 2 | 1 | 1→5 is gone from the list, 1→2 is used | 2 |
| 2 | 2 | 2→7 is free, so not used: skip it. Then 2→3 is used | 3 |
| 2 | 3, 4 | 3→4 and 4→8 are used | 4, 8 |

It prints `2`, then `5` / `1 5 6 7 8` and `5` / `1 2 3 4 8`.

#### Java code

```java title="Approach 3: take steps back, then collect the routes (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] head, next, to;
    static boolean[] free;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of room v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the room where entry e leads
        free = new boolean[2 * m + 2];                      // free[e] = may the search use entry e?
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b, true);                         // the teleporter
            add(2 * s + 1, b, a, false);                    // its way back: nothing to take back yet
        }
        int days = 0;
        int[] via = new int[n + 1];
        while (shortest(via)) {
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                free[via[v]] = false;
                free[via[v] ^ 1] = true;                    // a later search may take this step back
            }
            days++;
        }
        System.out.print(routes(days));
    }

    /** Looks for a route with the fewest teleporters. via[v] = the entry that led to v. */
    static boolean shortest(int[] via) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 1;
        queue[0] = 1;
        seen[1] = true;
        for (int i = 0; i < size && !seen[n]; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (!free[e] || seen[to[e]]) continue;
                seen[to[e]] = true;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        return seen[n];
    }

    /** Follows the used teleporters from room 1, once for each day. */
    static String routes(int days) {
        StringBuilder out = new StringBuilder().append(days).append('\n');
        int[] route = new int[to.length];
        for (int day = 1; day <= days; day++) {
            int size = 0, v = 1;
            route[size++] = v;
            while (v != n) {
                int e = head[v];
                while (e % 2 == 1 || free[e]) e = next[e];  // skip ways back and unused teleporters
                head[v] = next[e];                          // each teleporter is taken from the list for good
                v = to[e];
                route[size++] = v;
            }
            out.append(size).append('\n');
            for (int i = 0; i < size; i++) out.append(route[i]).append(i + 1 < size ? ' ' : '\n');
        }
        return out.toString();
    }

    static void add(int e, int from, int end, boolean usable) {
        to[e] = end;
        free[e] = usable;
        next[e] = head[from];
        head[from] = e;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · (n + m))** for k ≥ 1, and one search if k = 0. There are k + 1 searches, and each looks at up to 2m entries. Collecting the routes costs O(n + m) in total, because each list entry is passed once.

How large is k? At most one route is the direct teleporter, and all others need at least two teleporters. So k is at most 500. I counted for a game with 997 teleporters and 499 days: 500 searches and 250,496 looks at entries. At a rough 10^8 simple steps per second, that is a small part of the time limit.

#### Space complexity

**O(n + m)**: the entry arrays have 2m + 2 places, and so has `route`. The output has at most m + k room numbers.

#### The bridge to the next approach

> "The limits here are small, so I could stop. But in the game with 499 days, almost every search gives a route of length 2, and I start over 499 times. One search could tell me the distance of all rooms. Then I can take many routes of the same length before I search again."

### Approach 4: Many routes per search (Dinic)

#### What I say out loud

> "I measure the distance of each room from room 1, which I call its level. Then I collect as many routes as possible that go up one level per step, and skip dead ends for good. Then I measure again. The output part stays the same."

#### Intuition

This is Dinic's algorithm. [[cses-download-speed|Download Speed]] shows the levels and the pointers `at` in detail. Here is what is special if every teleporter works once: after a teleporter is used, it is of no more use in this phase. So a whole phase looks at each entry only once.

```text
Example 2          room     1   2   3   4   5   6   7   8
levels, phase 1             0   1   2   3   1   2   2   3
levels, phase 2             0   4   5   6   1   2   3   7
levels, phase 3             0   -   -   -   -   -   -   -
```

Notice room 2 in phase 2. The direct teleporter is used, so it's now reached through 5, 6, 7 and the backward step. The distance of room 8 grew from 3 to 7.

#### Algorithm

1. `measure`: breadth-first search over free entries that stores the levels. If n has none, stop.
2. `sendAll`: go up one level per step. In room n, switch the entries of the route and start again. At a dead end, go back one step and skip the entry that led there.
3. Repeat from step 1. Then collect the routes as in Approach 3.

#### Why it is correct

`sendAll` takes ways over free entries only, so the balance in each room stays right. The program ends when a complete search doesn't reach n. Then the argument with the set S holds. The part that collects the routes needs only the balance, so it doesn't matter how the searches were done.

#### Dry run

Example 2.

| Phase | What happens | Used afterwards | Days |
|---|---|---|---|
| 1 | 1, 5, 6: room 7 is on the same level as 6. Dead ends 6 and 5 | | 0 |
| 1 | 1, 2, 7, 8 is a route | 1→2, 2→7, 7→8 | 1 |
| 2 | 1, 5, 6, 7, back to 2, 3, 4, 8 is a route | all except 2→7 | 2 |
| 3 | room 8 has no level: stop | | 2 |

The routes are collected as before. It prints `2`, then `5` / `1 5 6 7 8` and `5` / `1 2 3 4 8`.

#### Java code

```java title="Approach 4: many routes per search (Dinic)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n;
    static int[] head, next, to;
    static boolean[] free;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of room v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the room where entry e leads
        free = new boolean[2 * m + 2];                      // free[e] = may the search use entry e?
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b, true);                         // the teleporter
            add(2 * s + 1, b, a, false);                    // its way back: nothing to take back yet
        }
        int days = 0;
        int[] level = new int[n + 1];
        while (measure(level)) days += sendAll(level);
        System.out.print(routes(days));
    }

    /** level[v] = the number of steps from 1 to v along free entries, or -1. False if n is out of reach. */
    static boolean measure(int[] level) {
        int[] queue = new int[n];
        int size = 1;
        Arrays.fill(level, -1);
        queue[0] = 1;
        level[1] = 0;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (!free[e] || level[to[e]] != -1) continue;
                level[to[e]] = level[v] + 1;
                queue[size++] = to[e];
            }
        }
        return level[n] != -1;
    }

    /** Sends along routes that go up one level with each step, until no such route is left. */
    static int sendAll(int[] level) {
        int sent = 0;
        int[] at = head.clone();                            // at[v] = first entry of v that may still be useful
        int[] path = new int[n];                            // the entries from 1 to v
        int size = 0, v = 1;
        while (true) {
            if (v == n) {                                   // a complete route: use it and start again at 1
                for (int i = 0; i < size; i++) {
                    free[path[i]] = false;
                    free[path[i] ^ 1] = true;
                }
                sent++;
                size = 0;
                v = 1;
                continue;
            }
            while (at[v] != 0 && (!free[at[v]] || level[to[at[v]]] != level[v] + 1)) at[v] = next[at[v]];
            if (at[v] != 0) {                               // one level up
                path[size++] = at[v];
                v = to[at[v]];
            } else if (size == 0) {
                return sent;
            } else {                                        // dead end: go back and drop the entry that led here
                v = to[path[--size] ^ 1];
                at[v] = next[at[v]];
            }
        }
    }

    /** Follows the used teleporters from room 1, once for each day. */
    static String routes(int days) {
        StringBuilder out = new StringBuilder().append(days).append('\n');
        int[] route = new int[to.length];
        for (int day = 1; day <= days; day++) {
            int size = 0, v = 1;
            route[size++] = v;
            while (v != n) {
                int e = head[v];
                while (e % 2 == 1 || free[e]) e = next[e];  // skip ways back and unused teleporters
                head[v] = next[e];                          // each teleporter is taken from the list for good
                v = to[e];
                route[size++] = v;
            }
            out.append(size).append('\n');
            for (int i = 0; i < size; i++) out.append(route[i]).append(i + 1 < size ? ' ' : '\n');
        }
        return out.toString();
    }

    static void add(int e, int from, int end, boolean usable) {
        to[e] = end;
        free[e] = usable;
        next[e] = head[from];
        head[from] = e;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · √m)**, if n is at most about 2m. One phase costs O(n + m): each entry is skipped or used once. Why are there only about 2 · √m phases?

- After √m phases, room n is more than √m steps away, since the distance grows with each phase.
- All days that are still missing could be added as ways without a common entry in the current network. At each moment, a teleporter offers one free entry, so there are m free entries. Each missing day needs more than √m of them. So fewer than √m days are missing.
- Each further phase finds at least one of them.

For m = 1000, that is at most about 64 phases. For the game with 499 days, I counted 2 phases and 6,481 looks, instead of 250,496.

It isn't faster for every input. I built a game with 30 separate routes of the lengths 1 to 30. Each phase finds only one of them, and the program looks at 45,940 entries. Approach 3 needs 9,920 there, because its searches stop as soon as they reach room n.

#### Space complexity

**O(n + m)**, as before.

## 5. Comparison table

n = number of rooms, m = number of teleporters, k = number of days, R = number of routes without a repeated room. For the bounds, rooms without any teleporter are ignored. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every set of routes | exponential | O(2^R · n), and more to list the routes | O(R · n) |
| 2. Shortest routes, never changed | O(k · m) | O(n · m), but it can find too few days | O(n + m) |
| 3. Take steps back, then collect | O(k · m) | O(k · m) | O(n + m) |
| 4. Many routes per search | O(m · √m) | O(m · √m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every set of routes | The definition as a program | Too slow as soon as there are 30 routes or so | To check another program on small games |
| 2. Shortest routes, never changed | Short, and the routes can be printed directly | Wrong for Example 2 | Never as an answer; as the step before Approach 3 |
| 3. Take steps back, then collect | One search method and a short loop for the output | One search for each day | The answer in an interview |
| 4. Many routes per search | A better bound for large k | More code; no gain if k is small | For 10^5 teleporters and many days |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Show the trap of Example 2 first. Then say that the output is built in a second step.

**Is it optimal?** The number of days is, by the argument with the set S. The time O(k · m) is not the best known bound. But with at most about 500 searches of 2,000 looks each, it's around 10^6 steps. In the worst case, any correct program must read essentially all teleporters, so Ω(m) is a lower bound.

**When another one is better in practice:** Approach 4 for large inputs with many days. If the days are few, it brings nothing.

**Where to stop:** after Approach 3. Shorter routes are not asked for. If they were, it would be another problem: [[cses-distinct-routes-ii|Distinct Routes II]].

## 7. Interview script: code it and test it

### What I say while coding

> "Teleporter s has the entries 2s and 2s + 1. `free` says whether the search may use an entry. The teleporter starts free, and its way back doesn't."

> "After a search, I switch both entries of each step. I don't write down the route here, because a later search may change it."

> "For the output, a teleporter counts as used if its even entry is not free. I must skip the odd entries. An odd entry that is not free is a way back that was never opened or was closed again, and says nothing about a used teleporter."

> "I set `head[v]` to the entry after the one I followed. So nothing is followed twice, and the whole collection is linear."

> "The array for a route has 2m + 2 places. A route can't have more than m + 1 rooms."

### Testing out loud

**A normal case, Example 2:** the searches find 1, 2, 7, 8 and then 1, 5, 6, 7, back to 2, 3, 4, 8. It prints `2`, `5` / `1 5 6 7 8`, `5` / `1 2 3 4 8`. Nine teleporters exist, eight are printed, none twice. Correct.

**Example 1:** the searches find 1, 2, 6 and 1, 3, 5, 6. It prints `2`, `4` / `1 3 5 6`, `3` / `1 2 6`. Correct, although the order differs from the CSES page.

**The smallest game, `2 1` / `1 2`:** it prints `1`, `2` / `1 2`. Correct.

**The wrong direction, `2 1` / `2 1`:** room 1 has only a way back that isn't free. It prints `0`. Correct.

**No route, `4 2` / `1 2` / `3 4`:** the search reaches 1 and 2. It prints `0`. Correct.

**Teleporters into 1 and out of n, `3 5` / `3 1` / `2 1` / `1 2` / `2 3` / `3 2`:** one search finds 1, 2, 3. The other teleporters are never used. It prints `1`, `3` / `1 2 3`. Correct.

**A teleporter from a room to itself, `3 3` / `2 2` / `1 2` / `2 3`:** it is skipped, because room 2 is already visited. It prints `1`, `3` / `1 2 3`. Correct.

**A direct teleporter, `5 6` / `1 2` / `1 3` / `2 4` / `3 4` / `4 5` / `1 5`:** the searches find 1, 5 and 1, 3, 4, 5. Then 4 → 5 is used up. It prints `2`, `2` / `1 5`, `4` / `1 3 4 5`. Correct.

**A route that visits a room twice, `6 8` / `5 6` / `2 5` / `3 6` / `1 4` / `2 3` / `4 3` / `3 2` / `1 2`:** the searches find 1, 2, 3, 6 and 1, 4, 3, 2, 5, 6. It prints `2`, `6` / `1 2 3 2 5 6`, `4` / `1 4 3 6`. The first route visits room 2 twice, but no teleporter twice. Correct.

**Official tests:** Approaches 3 and 4 pass the 12 CSES tests stored with this site. Approach 1 passes 11, and the one with 199 teleporters is too large for it. Approach 2 finds too few days in 3 of the 12. Since other routes are right too, my test walks each printed route on the input.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Rooms may repeat, teleporters may not |
| Slow and greedy ideas | 6 min | All sets, then shortest first, and Example 2 |
| Steps back | 8 min | Exchange of the second halves |
| Why it is the maximum | 5 min | The set S of the last search |
| Collecting the routes | 5 min | Balance in each room, follow and remove |
| Code | 9 min | Entries, search, output |
| Test | 4 min | Example 2, no route |
| Challenges and follow-ups | 4 min | Circles, rooms used once |

**Where the time should go:** into the two halves of the solution, and the border between them. First the set of used teleporters, then the routes.

**If you get stuck:**

1. If a bad first route blocks everything, draw the good solution next to it. Look for the place where the two could exchange their ends.
2. If you have the number but no routes, mark the used teleporters in the drawing and forget how you found them. Then walk.
3. If you are short of time, print the number first and explain the walk in words. The number is the harder part.

## 9. Interviewer challenges

### About the idea

#### Why don't you print the routes that the searches found?

**What they are testing:** whether you see that a search way is a change, not a route.

**How to reason:** look at a way with a backward step.

**What I say:** "The second way in Example 2 is 1, 5, 6, 7, 2, 3, 4, 8. There is no teleporter from 7 to 2. This step means that an earlier route gives up 2 → 7. So a way only describes how the set of used teleporters changes. The routes come from the final set."

**Nuance:** if no search had to step back, the ways would be right routes. That happens in Example 1, so this example doesn't reveal the mistake.

#### Can your output contain a route with a circle? Would you remove it?

**What they are testing:** whether you know the properties of your own output.

**How to reason:** find out whether the set of used teleporters can contain a circle, and what the task says about it.

**What I say:** "Yes, that can happen. In my test with 8 teleporters, the first route is 1 2 3 2 5 6. It's allowed, because no teleporter is used twice. If you want clean routes, I remember for each room its place on the current route. When I enter a room again, I cut the route back to the first visit. The result is 1 2 5 6."

**Nuance:** I tried this change, and it prints 1 2 5 6. A circle can also lie away from all routes in the set. Then it is never visited, and some used teleporters aren't printed. That's harmless.

### About the program

#### How do you know that the walk in the output part doesn't end in the wrong room?

**What they are testing:** the balance argument.

**How to reason:** count used teleporters into and out of the current room.

**What I say:** "In every room except 1 and n, the number of used teleporters in equals the number out. If I walk into a room, I've used up one of the incoming ones. So there's still an outgoing one for me. Only room n has more in than out. So the walk can only end there."

**Nuance:** it's the same argument as for round trips in [[cses-mail-delivery|Mail Delivery]]. There, a walk gets stuck only at its start.

#### Isn't O(k · m) worse than the bound of the general algorithm?

**What they are testing:** whether you can use the special structure in the analysis.

**How to reason:** which quantity limits the number of searches here?

**What I say:** "No, it's better here. In general, breadth-first search gives about n · m rounds, with O(m) each. But here each round adds one day, and there are at most 500 days. So I need at most 501 searches."

**Nuance:** this bound doesn't depend on the kind of search. Depth-first search would also need k + 1 rounds. BFS has the advantage that its queue needs no recursion.

## 10. Follow-up questions the interviewer might ask

**"Each room may be used only once, too."**
Split every room except 1 and n into an "in" and an "out" room, joined by one teleporter. Teleporters lead from "out" to "in". Then a room can carry only one route. There are up to 2n rooms and n + m teleporters. O(k · (n + m)) time and O(n + m) space.

**"You want to play exactly k days, and use as few teleporters as possible."**
Now the length counts. Take the cheapest way in each round, where a backward step gives one teleporter back, so it costs −1. See [[cses-distinct-routes-ii|Distinct Routes II]].

**"Which teleporters should be repaired to win another day?"**
After the last search, look at the used teleporters that lead from a reached room to a room from which n can still be reached. If one of them could be used a second time, another way would exist. Two searches after the flow, O(n + m).

**"The teleporters work in both directions, but only once in total."**
Let both entries start free. If two routes use a teleporter in opposite directions, the uses cancel. [[cses-police-chase|Police Chase]] explains this. For the output, a teleporter with both entries free is unused. Otherwise, the blocked entry shows the direction. The time bounds stay the same.

**"Teleporter i works c_i times."**
Store numbers instead of booleans, and send the smallest room of each way at once, as in [[cses-download-speed|Download Speed]]. For the output, a teleporter that carries x units may be followed x times. The number of days can then be huge, so print each different route with its number of repetitions.

**"Split all teleporters into as few walks as possible, not only from 1 to n."**
That's no flow problem any more, but one about degrees. In a connected graph with more teleporters out than in at some rooms, the number of walks is the sum of these surpluses, and at least 1. The walks come from Euler paths, see [[cses-teleporters-path|Teleporters Path]]. O(n + m) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Shortest routes, never changed.** For Example 2, it finds 1 day instead of 2 (verified, it is Approach 2). For the CSES example, it gives the right number.
- **Counting the teleporters at room 1 and room n.** The smaller of the two numbers is only an upper limit. For `8 9` / `1 2` / `1 3` / `2 4` / `3 4` / `4 5` / `5 6` / `5 7` / `6 8` / `7 8`, both numbers are 2, but only 1 day is possible. All routes need the teleporter from 4 to 5.
- **Marking rooms as used for the whole game.** Routes may share rooms. Only one search visits each room at most once.

### Implementation mistakes

> [!MISTAKE] Printing the ways of the searches
> For Example 2, this prints `4` / `1 2 7 8` and `8` / `1 5 6 7 2 3 4 8` (verified). The second line contains a step from 7 to 2, and there is no such teleporter. Collect the routes from the used teleporters after the last search.

- **Not skipping the ways back in the output.** Without the check `e % 2 == 1`, the program follows blocked partner entries. For Example 2, it runs in a circle until it leaves its array: `ArrayIndexOutOfBoundsException` (verified).
- **Not removing what was followed.** If `head[v]` isn't moved, Example 2 prints `1 5 6 7 8` for both days (verified).
- **Printing the number of teleporters.** The first line of a route is the number of rooms, which is one more.
- **Setting the partner free before the search is complete.** Switch the entries only after the search has reached room n.

## 12. Pattern recognition

**The pattern:** edge-disjoint routes as a flow with capacity 1. Find the set of used edges first, and then take the routes out of it.

**Signals in the problem statement:**

- "Each road / teleporter / cable can be used at most once", and you want as many routes as possible.
- "How many independent connections are there between A and B?"
- The routes must be printed, and any valid answer is accepted.
- The first good route can block two others.

**Related problems in this list:**

- [[cses-download-speed|Download Speed]]: the general flow with speeds, and the proof.
- [[cses-police-chase|Police Chase]]: the same number from the other side, as the fewest streets to close.
- [[cses-school-dance|School Dance]]: pairs instead of routes, also with capacity 1.
- [[cses-distinct-routes-ii|Distinct Routes II]]: a fixed number of routes with the smallest total length.
- [[cses-mail-delivery|Mail Delivery]]: follow and remove edges with the same balance argument.

**Takeaway:** the search decides which edges are used. The routes come afterwards, by walking along them.

## 13. 60-second revision card

**Key insight:** a search may walk used teleporters backwards and set them free. The final set of used teleporters is balanced in every room, so it falls apart into routes from 1 to n.

**Invariant:** in each room except 1 and n, as many used teleporters come in as go out. From room 1, there go out as many as there are days.

**Complexity:** O(k · (n + m)) time for k ≥ 1, O(n + m) space. With Dinic's algorithm: O(m · √m).

**Code skeleton:**

```java title="Distinct Routes with BFS"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), days = 0;
        int[] head = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2];
        boolean[] free = new boolean[2 * m + 2];
        for (int e = 2; e < 2 * m + 2; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            free[e] = true;
            for (int x = e; x <= e + 1; x++) {              // entry x leads from to[x ^ 1] to to[x]
                next[x] = head[to[x ^ 1]];
                head[to[x ^ 1]] = x;
            }
        }
        while (true) {
            int[] via = new int[n + 1], queue = new int[n];
            int size = 1;
            queue[0] = 1;
            for (int i = 0; i < size; i++) {
                for (int e = head[queue[i]]; e != 0; e = next[e]) {
                    if (!free[e] || to[e] == 1 || via[to[e]] != 0) continue;
                    via[to[e]] = e;
                    queue[size++] = to[e];
                }
            }
            if (via[n] == 0) break;
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                free[via[v]] = false;
                free[via[v] ^ 1] = true;
            }
            days++;
        }
        StringBuilder out = new StringBuilder().append(days).append('\n');
        for (int day = 0; day < days; day++) {
            StringBuilder route = new StringBuilder("1");
            int size = 1;
            for (int v = 1; v != n; size++) {
                int e = head[v];
                while (e % 2 == 1 || free[e]) e = next[e];  // find a used teleporter
                head[v] = next[e];                          // and drop it from the list
                v = to[e];
                route.append(' ').append(v);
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

- Don't print the ways of the searches.
- Used means: even entry, not free.
- Drop each teleporter from the list when it is followed.
- The length of a route is its number of rooms.

**What to say in one breath:** "Every teleporter carries one route. I search ways from 1 to n, and used teleporters may be walked backwards to free them. When no way is left, I have the largest number of days. Then I walk from room 1 along used teleporters, remove them, and get one route per day."
