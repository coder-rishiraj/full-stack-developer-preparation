---
problemId: cses-high-score
title: High Score
source: cses
sourceUrl: https://cses.fi/problemset/task/1673
difficulty: medium
patterns: [graphs, bellman-ford, shortest-paths]
relatedLessons: [a8-bellman-ford, a8-dijkstra, a8-cycle-detection, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A game has n rooms and m one-way tunnels. You start in room 1 with the score 0. Each tunnel leads from a room a to a room b and changes your score by x, which may be positive or negative. You may use a tunnel as often as you like. You want to be in room n at the end. Print the largest score you can have there. If there is no largest score, because you can get as many points as you want, print `-1`.

**Example 1** (the CSES example)

- Input: `4 5`, then the tunnels `1 2 3`, `2 4 -1`, `1 3 -2`, `3 4 7`, `1 4 4`.
- Output: `5`
- Why: the way 1, 3, 4 gives −2 + 7 = 5. The way 1, 2, 4 gives 2, and the direct tunnel gives 4.

**Example 2** (an extra example)

- Input: `6 7`, then the tunnels `4 6 3`, `2 4 -1`, `1 2 4`, `1 3 5`, `3 2 1`, `2 5 2`, `5 5 1`.
- Output: `8`
- Why: the way 1, 3, 2, 4, 6 gives 5 + 1 − 1 + 3 = 8. In room 5 you can collect points for ever, but no tunnel leads out of it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2500 and 1 ≤ m ≤ 5000.
- 1 ≤ a, b ≤ n, and −10^9 ≤ x ≤ 10^9.
- It is possible to get from room 1 to room n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The number itself is one half of the task. The other half is the question when the answer is `-1`.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 2 with a pencil. Write the best score you know next to each room, and correct it when you find a better one.
3. Say exactly when points without limit are possible. Room 5 in Example 2 should not fool you.
4. Find out how large a score can get. Which Java type do you need?
5. Write the code. Test it with `4 4` / `1 2 -3` / `2 3 2` / `3 2 -1` / `2 4 1`, where the answer is `-1`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If going round in circles never pays, how many tunnels does a best way need at most? What does it mean if a longer way is still better?

> [!HINT] Hint 2: the kind of tool you need
> Keep the best known score of each room. A tunnel from a to b makes an offer: "score of a, plus x". Go through all tunnels and accept every better offer. Then do the same again. How many times is enough?

> [!HINT] Hint 3: almost the whole plan
> First mark all rooms from which room n can be reached, and ignore the others. Room 1 has the score 0, all other rooms have "not reached". Go through all tunnels up to n times. If one round changes nothing, print the score of room n. If round n still changes something, there is a circle that gains points, so print `-1`.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 5 and 8 for the two examples
- [ ] It ignores a gaining circle that cannot lead to room n
- [ ] It ignores a gaining circle that cannot be reached from room 1
- [ ] It prints `-5` for `2 1` / `1 2 -5`, not `0`
- [ ] It works when the best score is 2,499 · 10^9

## 3. Interview script: understand the problem (≈4 min)

**Me:** I walk from room 1 to room n along one-way tunnels, and I want the largest sum. May I visit a room several times, also room n?

**Interviewer:** Yes. The walk only has to end in room n.

**Me:** So if there is a circle that gains points, I can go round it as often as I want. Then I print −1?

**Interviewer:** If you can get an arbitrarily large score, yes. Be careful with that condition.

**Me:** You mean that the circle has to be useful. I must be able to get to it from room 1, and I must be able to get from it to room n. Otherwise it doesn't help me.

**Interviewer:** Exactly.

**Me:** What if the best score is −1? Then the output looks the same.

**Interviewer:** Then you print −1 as well. The output does not tell the two cases apart.

**Me:** Fine. Can a tunnel lead from a room to the same room?

**Interviewer:** The input format allows it.

**Me:** Let me draw the second example.

```mermaid title="Example 2: the numbers on the arrows are points"
flowchart LR
    A((1)) -->|4| B((2))
    A -->|5| C((3))
    C -->|1| B
    B -->|"-1"| D((4))
    D -->|3| F((6))
    B -->|2| E((5))
    E -->|1| E
```

**Me:** From 1 to 2 I have two ways: directly for 4, or over 3 for 6. So the longer way is better. Then −1 and +3 give 8. Room 5 has a tunnel to itself with +1. I could stay there and collect points for ever, but I'd never get to room 6. So the answer is 8.

Rooms with one-way tunnels are a **directed graph**. The rooms are its **vertices** and the tunnels are its **edges**. The number x is the **weight** of an edge. A walk that comes back to its start is a **cycle**. A cycle whose weights add up to more than 0 is a **positive cycle**. [[a8-graph-representation|Graph Representation]] explains the basics.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2500, m ≤ 5000 | n · m is 12.5 million. A method that looks at every tunnel n times is fast enough. |
| −10^9 ≤ x ≤ 10^9 | Negative values are the difficulty. Sums do not fit into an `int`. |
| 1 ≤ a, b ≤ n | a = b is possible, and so are several tunnels between the same rooms. |
| A tunnel can be used several times | Circles matter. The best score may not exist. |
| Room n can be reached from room 1 | There is always an answer. I need no output for "impossible". |
| Time limit 1 s | Trying all ways is not possible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Room n may be visited in the middle of the walk | Tunnels out of room n count too. |
| Only useful circles make the score unlimited | I have to check two directions: reached from room 1, and leading to room n. |
| A best score of −1 is printed as `-1` too | I don't need a special case for it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For n = 1, staying in room 1 with the score 0 is a legal walk | The statement does not discuss it. The official tests agree: `1 1` / `1 1 -1` has the answer 0. |

### Edge cases I will keep in mind

- A gaining circle on the way: `4 4` / `1 2 -3` / `2 3 2` / `3 2 -1` / `2 4 1`, answer −1.
- A gaining circle that does not lead to room n: `4 4` / `1 4 5` / `1 2 1` / `2 3 1` / `3 2 1`, answer 5.
- A gaining circle that room 1 cannot reach: `4 4` / `1 4 5` / `2 3 1` / `3 2 1` / `3 4 1`, answer 5.
- A circle through room n itself: `2 2` / `1 2 3` / `2 1 -2`, answer −1.
- A circle with the sum 0: `3 3` / `1 2 4` / `2 2 0` / `2 3 1`, answer 5.
- Only one room: `1 1` / `1 1 5` gives −1, and `1 1` / `1 1 -5` gives 0.
- A negative best score: `2 1` / `1 2 -5`, answer −5.
- Large numbers: `5 4` with four tunnels of 10^9 in a line, answer 4,000,000,000.

## 4. Think out loud: from first idea to best solution

> "I want the best walk. Some walks go in circles, and there are infinitely many walks. So first I ask: do I need the circles? If a circle gains nothing, I can leave it out. If it gains something, the answer is −1. So for the number itself, I only need walks without a repeated room, and they have at most n − 1 tunnels. That is the key to everything here."

### Approach 1: Try all routes (too slow)

#### What I say out loud

> "I stand in room 1 with the score 0 and try every tunnel. I never enter a room twice on the same route. Each time I'm in room n, I compare my score with the best one. And if a tunnel leads back to a room on my route, I've found a circle. Then I compare: is my score now larger than when I was there the first time? If so, the circle gains points."

#### Intuition

A route without a repeated room can be written down completely by trying out all choices. The circles show up on their own: a circle is closed by a tunnel back to a room on the current route.

One thing must be checked before. A circle, or a whole region, may be a dead end that never leads to room n. So I mark the **useful** rooms first: those from which room n can be reached. I find them by walking backwards from room n. All other rooms are ignored.

#### Algorithm

1. Search backwards from room n and mark all useful rooms.
2. Start in room 1 with the score 0. Note the room and the score at which it was entered.
3. In room n, update the best score. The route may still go on from there.
4. For each tunnel to a useful room v: if v is not on the route, go there. If it is, compare the new score with the score noted for v. If the new one is larger, the answer is −1.
5. When all tunnels of a room are tried, take the room off the route and go back.

#### Why it is correct

- **The best score, if there is no gaining circle:** take any walk to room n. If it visits a room twice, cut out the part in between. That part is a circle with a sum of at most 0, so the score does not get smaller. In the end there is a route without a repeated room which is at least as good. All of those are tried.
- **No gaining circle is missed:** take a useful gaining circle that can be reached, without inner repeats. Some route from room 1 meets it for the first time in a room w. The search tries this route, and from w it tries to go round the circle, until the last tunnel leads back to w. There the score is larger than before.
- **No false alarm:** the search only enters useful rooms that it has really reached. So each circle it finds can be repeated and then left towards room n.

#### Dry run

Example 2. Rooms 1, 2, 3, 4, 6 are useful. Room 5 is not.

```text
1 (0)
|-- 2 (4)
|   |-- 4 (3)
|   |   `-- 6 (6)      best = 6, then take back 6, 4 and 2
|   `-- 5              not useful, never entered
`-- 3 (5)
    `-- 2 (6)          room 2 again, on a new route, with a better score
        `-- 4 (5)
            `-- 6 (8)  best = 8
```

| Step | Route | Score | What happens |
|---|---|---|---|
| 1 | 1 | 0 | start |
| 2 | 1 2 | 4 | the first tunnel of room 1 |
| 3 | 1 2 4 | 3 | |
| 4 | 1 2 4 6 | 6 | room n: best = 6 |
| 5 | 1 | 0 | rooms 6, 4 and 2 are taken off the route again |
| 6 | 1 3 | 5 | the second tunnel of room 1 |
| 7 | 1 3 2 | 6 | room 2 is free again, so it may be entered |
| 8 | 1 3 2 4 | 5 | |
| 9 | 1 3 2 4 6 | 8 | room n: best = 8 |

Notice steps 3 and 8: the part from room 2 to room 6 is walked twice.

#### Java code

```java title="Approach 1: try all routes (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static List<List<int[]>> out = new ArrayList<>();       // out.get(a) holds {b, x}
    static boolean[] useful, onRoute;
    static long[] scoreAt;                                  // score when the route entered the room
    static long best;
    static boolean unlimited;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        out = new ArrayList<>();
        List<List<Integer>> into = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            out.add(new ArrayList<>());
            into.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            out.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
            into.get(b).add(a);
        }
        useful = leadingTo(n, into);
        onRoute = new boolean[n + 1];
        scoreAt = new long[n + 1];
        best = Long.MIN_VALUE;
        unlimited = false;
        tryRoutes(1, 0, n);
        System.out.println(unlimited ? -1 : best);
    }

    /** Stands in room u with this score and tries every way to go on. */
    static void tryRoutes(int u, long score, int n) {
        onRoute[u] = true;
        scoreAt[u] = score;
        if (u == n) best = Math.max(best, score);
        for (int[] t : out.get(u)) {
            int v = t[0];
            if (unlimited || !useful[v]) continue;
            if (!onRoute[v]) {
                tryRoutes(v, score + t[1], n);
            } else if (score + t[1] > scoreAt[v]) {         // a loop that gains something
                unlimited = true;
            }
        }
        onRoute[u] = false;                                 // free the room for other routes
    }

    /** Marks the rooms from which room n can be reached. */
    static boolean[] leadingTo(int n, List<List<Integer>> into) {
        boolean[] marked = new boolean[n + 1];
        ArrayDeque<Integer> open = new ArrayDeque<>();
        marked[n] = true;
        open.add(n);
        while (!open.isEmpty()) {
            for (int a : into.get(open.remove())) {
                if (!marked[a]) {
                    marked[a] = true;
                    open.add(a);
                }
            }
        }
        return marked;
    }
}
```

#### Time complexity

**Exponential in n.** Take rooms with a tunnel from every room to every later room. Then each of the n − 2 rooms in the middle is on the route or not, which gives 2^(n−2) routes. I counted the calls: 512 for 10 rooms, 524,288 for 20 rooms, 8,388,608 for 24 rooms. So it doubles with every room. With circles in the graph it can be even more. For 2,500 rooms this is hopeless.

#### Space complexity

**O(n + m)** for the lists of tunnels. The recursion is as deep as the longest route, up to n calls. That adds O(n).

#### The bridge to the next approach

> "In the dry run, I walked from room 2 to room 6 twice, first with 4 points and then with 6 points. The second time, the way was the same. Only the start value was better. So the ways themselves are not interesting. What matters is the best score with which I can be in a room.
>
> Can I compute 'the best score of room v' directly? It depends on the best scores of the rooms before v. But with circles, there is no order in which one room comes before the other. For flights without circles, such an order exists, as in [[cses-longest-flight-route|Longest Flight Route]]. Here I need something else that grows.
>
> The number of tunnels grows. The best score with at most 3 tunnels depends only on the best scores with at most 2 tunnels. And I know where to stop: n − 1 tunnels are enough if circles don't pay."

### Approach 2: Best scores with at most k tunnels

#### What I say out loud

> "I keep one number per room: the best score with at most k tunnels. For k = 0 only room 1 has one, and it is 0. To go from k − 1 to k, I copy the numbers and look at every tunnel once. If I could be in a with at most k − 1 tunnels, then I can be in b with at most k. After n − 1 rounds, all routes without a repeated room are covered. Then I do one more round. If something still gets better, a walk with n tunnels beats all shorter ones. That is only possible with a gaining circle."

#### Intuition

This is dynamic programming over the number of tunnels. The table for Example 2, with one row per k:

```text
          room 1   2    3    4    5    6
k = 0          0   -    -    -    -    -
k = 1          0   4    5    -    -    -
k = 2          0   6    5    3    -    -
k = 3          0   6    5    5    -    6
k = 4          0   6    5    5    -    8
k = 5          0   6    5    5    -    8
k = 6          0   6    5    5    -    8      same as k = 5: no gain
```

Notice room 6. It first gets 6 points, over 1, 2, 4. One round later it gets 8, because the better way needs one tunnel more. The improvement in room 2 moves forward by one tunnel per round.

Room 5 stays empty since it is not useful. If it took part, it would get 6, 8, 9, 10 and so on, and never stop.

#### Algorithm

1. Mark the useful rooms, from which room n can be reached.
2. Set `before[1] = 0`, and all others to "none".
3. For k from 1 to n: copy `before` to `now`. For each tunnel a → b with x, where a has a score and b is useful, set `now[b]` to the larger one of `now[b]` and `before[a] + x`.
4. If k is n and `now` differs from `before`, print −1.
5. After the last round, print the score of room n.

#### Why it is correct

- **After round k, each number is the best score with at most k tunnels.** This is true for k = 0. The last tunnel of a walk with at most k tunnels goes from some a to b, and the part before it has at most k − 1 tunnels. Its best score is in `before[a]`. The loop tries every tunnel as the last one. Nothing is lost by ignoring other rooms: a walk that ends in a useful room only visits useful rooms, since each of them leads on to the end.
- **Without a useful gaining circle, round n changes nothing.** Each walk can be cut down to at most n − 1 tunnels without losing points.
- **With one, round n changes something.** Suppose nothing changed. Then for every tunnel a → b on the circle, the score of b is at least the score of a plus x. Add this up around the circle. Every score appears once on both sides, so they cancel. What remains says that the sum of the circle is at most 0. But it is larger than 0. So this cannot be.

#### Dry run

Example 2. Room 5 is left out.

| k | Better offers in this round | Scores of rooms 1, 2, 3, 4, 6 |
|---|---|---|
| 1 | 1 → 2 gives 4, 1 → 3 gives 5 | 0, 4, 5, none, none |
| 2 | 2 → 4 gives 3, 3 → 2 gives 6 | 0, 6, 5, 3, none |
| 3 | 4 → 6 gives 6, 2 → 4 gives 5 | 0, 6, 5, 5, 6 |
| 4 | 4 → 6 gives 8 | 0, 6, 5, 5, 8 |
| 5 | none | 0, 6, 5, 5, 8 |
| 6 | none, so no gaining circle | 0, 6, 5, 5, 8 |

In round 2, the tunnel 2 → 4 is offered with the old score 4 of room 2, although room 2 gets 6 in the same round. That is the meaning of the copy. It prints 8.

#### Java code

```java title="Approach 2: best scores with at most k tunnels"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MIN_VALUE;                // no walk to this room is known

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[m], b = new int[m], x = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
            x[i] = Integer.parseInt(st.nextToken());
        }
        boolean[] useful = leadingTo(n, a, b);

        long[] before = new long[n + 1];                    // best scores with at most k - 1 tunnels
        Arrays.fill(before, NONE);
        before[1] = 0;
        for (int k = 1; k <= n; k++) {
            long[] now = before.clone();                    // best scores with at most k tunnels
            for (int i = 0; i < m; i++) {
                if (before[a[i]] == NONE || !useful[b[i]]) continue;
                now[b[i]] = Math.max(now[b[i]], before[a[i]] + x[i]);
            }
            if (k == n && !Arrays.equals(before, now)) {    // n tunnels are better than n - 1
                System.out.println(-1);
                return;
            }
            before = now;
        }
        System.out.println(before[n]);
    }

    /** Marks the rooms from which room n can be reached. */
    static boolean[] leadingTo(int n, int[] a, int[] b) {
        boolean[] marked = new boolean[n + 1];
        marked[n] = true;
        boolean changed = true;
        while (changed) {                                   // at most n sweeps: each marks a new room
            changed = false;
            for (int i = 0; i < a.length; i++) {
                if (marked[b[i]] && !marked[a[i]]) {
                    marked[a[i]] = true;
                    changed = true;
                }
            }
        }
        return marked;
    }
}
```

#### Time complexity

**O(n · m + n²).** There are n rounds. Each one looks at m tunnels and copies n + 1 numbers. For the largest input that is 12.5 million looks at tunnels and about 6.25 million copied numbers. Marking the useful rooms takes at most n sweeps over m tunnels, so again at most 12.5 million. With a rough 10^8 simple steps per second, all this is well below one second.

#### Space complexity

**O(n + m)**: three arrays for the tunnels and two arrays of scores. The whole table is never stored, only its last two rows.

#### The bridge to the next approach

> "This is already fast enough. But two things look wasteful. In the dry run, nothing changed in round 5, and I still did round 6. If a round changes nothing, the next one sees the same numbers and can't change anything either. So I can stop.
>
> And do I need the copy? In round 2, I offered 4 − 1 to room 4, although I already knew that room 2 has 6. The copy keeps the numbers exact for 'at most k tunnels'. But I don't want the best score for k tunnels. I want the best score at all. If a number is a little ahead of its round, that is fine, as long as it belongs to a real walk. So one array is enough."

### Approach 3: Bellman-Ford with one array (recommended)

#### What I say out loud

> "I keep one score per room, the best one I know so far. In each round I go through all tunnels. If the score of a plus x is better than the score of b, I write it down at once. If a round changes nothing, I'm done. Without gaining circles, that happens after at most n rounds. So if round n still changes something, there is a gaining circle, and I print −1."

#### Intuition

Think of the rooms as people who tell each other news. Every room knows a best score. Each tunnel carries the news "you can have my score plus x". In every round, all tunnels deliver once. Good news travels at least one tunnel per round. If the tunnels are listed in a lucky order, it travels several tunnels in one round.

This is the **Bellman-Ford algorithm**. The step "offer a better value over one edge" is called **relaxing** the edge. The lesson [[a8-bellman-ford|Bellman-Ford]] uses it for *shortest* paths, with the smallest sum. Here everything is turned round: we want the largest sum, "not reached" is minus infinity, and the danger is a positive cycle and not a negative one. Changing the sign of every x would turn one problem into the other.

**Why not Dijkstra?** [[a8-dijkstra|Dijkstra's algorithm]] fixes one room after the other and never looks at it again. That needs a rule such as "going further never improves the value". Here a tunnel can add points, so a room that looks finished can still get better: room 2 had 4 points and got 6 over room 3.

```mermaid title="Which gaining circles count?"
flowchart TD
    A{"Can room 1 reach the circle?"}
    A -->|no| X["ignore: its rooms never get a score"]
    A -->|yes| B{"Can the circle reach room n?"}
    B -->|no| Y["ignore: its rooms are not marked as useful"]
    B -->|yes| Z["the score is unlimited: print -1"]
```

Notice that the two "no" cases are handled by two different things in the code: the value `NONE`, and the array `useful`.

#### Algorithm

1. Mark the useful rooms: mark room n, and go through the tunnels until no new room a gets marked over a marked b.
2. Set `best[1] = 0`, and all others to `NONE`.
3. Repeat up to n times: for each tunnel a → b with x, skip it if a has no score or b is not useful. If `best[a] + x > best[b]`, write it to `best[b]` and remember that something changed.
4. If a round changes nothing, print `best[n]` and stop.
5. If all n rounds changed something, print −1.

#### Why it is correct

**Invariant:** every number in `best` is the score of a real walk from room 1 to that room. After round k, `best[v]` is at least the best score of a walk to v with at most k tunnels.

- **The first part** holds because each new value is the score of a walk to a, extended by one tunnel.
- **The second part** holds as in Approach 2. A value that is ahead of its round can only be larger.
- **A printed score is right.** A quiet round means that no tunnel can improve anything. Then there is no gaining circle among the reached useful rooms: adding up around the circle would show that its sum is at most 0. And without one, the best walk is a route without repeats. If a score were still too small somewhere on that route, some tunnel of the route could improve it. So `best[n]` is the best score.
- **A printed −1 is right.** If there is no useful gaining circle, then after n − 1 rounds all scores are at least as good as the best routes. They belong to real walks, so they are not better either. Round n is quiet. So if round n changes something, there is a gaining circle. It was reached, and its rooms are useful. Go to it, go round as often as you like, and walk to room n.

**The 30-second version to say to the interviewer:**

> "Each score belongs to a real walk, so it's never too good. After k rounds it's at least as good as every walk with k tunnels. If circles don't pay, n minus 1 tunnels are enough, so round n must be quiet. If it isn't, there is a circle that gains points. I only let rooms take part that I can reach and that lead to room n, so this circle is a useful one, and the score is unlimited."

#### Dry run

Example 2, with the tunnels in the order of the input: 4 → 6 (3), 2 → 4 (−1), 1 → 2 (4), 1 → 3 (5), 3 → 2 (1), 2 → 5 (2), 5 → 5 (1).

| Round | Accepted offers, in order | Scores of rooms 1, 2, 3, 4, 6 after it |
|---|---|---|
| 1 | 1 → 2 gives 4, 1 → 3 gives 5, 3 → 2 gives 6 | 0, 6, 5, none, none |
| 2 | 2 → 4 gives 5 | 0, 6, 5, 5, none |
| 3 | 4 → 6 gives 8 | 0, 6, 5, 5, 8 |
| 4 | none: stop | 0, 6, 5, 5, 8 |

Compare round 1 with Approach 2. Here room 2 gets 6 in the first round already, because 1 → 3 comes before 3 → 2 in the list. The tunnel 4 → 6 is the first in the list, and it has to wait for round 3. So the order of the input changes the number of rounds, but not the result. The offers from room 2 to room 5 are skipped in every round.

#### Java code

```java title="Approach 3: Bellman-Ford with one array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MIN_VALUE;                // room not reached from room 1 so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[m], b = new int[m], x = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
            x[i] = Integer.parseInt(st.nextToken());
        }
        boolean[] useful = leadingTo(n, a, b);

        long[] best = new long[n + 1];
        Arrays.fill(best, NONE);
        best[1] = 0;
        for (int round = 1; round <= n; round++) {
            boolean changed = false;
            for (int i = 0; i < m; i++) {
                if (best[a[i]] == NONE || !useful[b[i]]) continue;
                if (best[a[i]] + x[i] > best[b[i]]) {
                    best[b[i]] = best[a[i]] + x[i];
                    changed = true;
                }
            }
            if (!changed) {                                 // nothing can change any more
                System.out.println(best[n]);
                return;
            }
        }
        System.out.println(-1);                             // round n still found something better
    }

    /** Marks the rooms from which room n can be reached. */
    static boolean[] leadingTo(int n, int[] a, int[] b) {
        boolean[] marked = new boolean[n + 1];
        marked[n] = true;
        boolean changed = true;
        while (changed) {                                   // at most n sweeps: each marks a new room
            changed = false;
            for (int i = 0; i < a.length; i++) {
                if (marked[b[i]] && !marked[a[i]]) {
                    marked[a[i]] = true;
                    changed = true;
                }
            }
        }
        return marked;
    }
}
```

**How large can the numbers get?** This decides about `int` or `long`, and about infinity.

- Without a useful gaining circle, a score belongs to a walk that is no better than a route with at most 2,499 tunnels. So it is at most 2,499 · 10^9, about 2.5 · 10^12. It is not below −2.5 · 10^12 either: the first score of a room comes over a chain of at most 2,499 first visits, and after that scores only grow.
- With a gaining circle, the scores grow until round n. One accepted offer raises the largest score by at most 10^9. There are at most n · m = 1.25 · 10^7 offers. So no score gets above 1.25 · 10^16. A `long` holds up to about 9.2 · 10^18.
- An `int` ends at about 2.1 · 10^9. Three tunnels are enough to break it.

**The trap with infinity:** `NONE` is `Long.MIN_VALUE`. If I add a negative x to it, the result wraps around to a huge positive number. So I ask `best[a] == NONE` before I add anything.

#### Time complexity

**O(n · m) in the worst case.** There are at most n rounds with m tunnels each, 12.5 million looks at most. Marking the useful rooms has the same bound.

The worst case is real. If the tunnels form a line and are listed from the last to the first, the news travels only one tunnel per round. I counted 2,500 rounds for 2,500 rooms. The same line in forward order needed 2 rounds.

#### Space complexity

**O(n + m)**: three arrays for the tunnels and two arrays with n + 1 entries. No lists of neighbours are needed, because each round looks at all tunnels anyway.

#### The bridge to the next approach

> "In the bad case, almost every look is useless. The line in backward order has 2,499 tunnels, and only one of them has news in each round. A tunnel can only make a better offer if the score of its start has changed. So I could keep a list of the rooms with news and look only at their tunnels. That doesn't improve the worst case, so I treat it as an option and not as the next step."

### Alternative: Only rooms with news, in a queue

#### What I say out loud

> "I put room 1 into a queue. I take a room out and offer its score over its tunnels. If a room accepts, it has news, so it goes into the queue, unless it's already waiting there. For the gaining circles I also store how many tunnels the walk behind each score has. If this number reaches n, the walk has visited some room twice, and the second time with a higher score."

#### Intuition

This is Bellman-Ford without the useless looks. It is often called **SPFA**, "shortest path faster algorithm". The name promises too much, because the worst case is the same. The lesson [[a8-bellman-ford|Bellman-Ford]] discusses this.

There are no rounds here, so "round n" cannot serve as an alarm. The length of the walk replaces it.

#### Algorithm

1. Mark the useful rooms with a search backwards from room n.
2. Put room 1 with the score 0 into the queue.
3. Take a room u out. For each tunnel to a useful room v: if `best[u] + x > best[v]`, store the new score, and set `tunnels[v] = tunnels[u] + 1`.
4. If `tunnels[v]` is n or more, print −1 and stop.
5. If v is not in the queue, add it.
6. When the queue is empty, print `best[n]`.

#### Why it is correct

- **An empty queue means a quiet round.** Every room whose score changed was in the queue afterwards and has offered its last score. So no tunnel can improve anything. The rest is the same as in Approach 3.
- **The alarm is right.** `best[v]` is the score of a walk with exactly `tunnels[v]` tunnels. A walk with n tunnels visits n + 1 rooms, so some room w appears twice. The scores along the walk are values that these rooms really had, one after the other. The score of a room only grows. So the second score of w is larger than the first, and the circle between them gains points.
- **It always stops.** With a gaining circle, the queue can't become empty, and the scores keep growing. Only finitely many walks have fewer than n tunnels, so at some point a walk with n tunnels appears.

#### Dry run

Example 2.

| Room taken | Accepted offers | Scores of rooms 1, 2, 3, 4, 6 | Queue |
|---|---|---|---|
| 1 | 2 gets 4, 3 gets 5 | 0, 4, 5, none, none | 2, 3 |
| 2 | 4 gets 3 | 0, 4, 5, 3, none | 3, 4 |
| 3 | 2 gets 6 | 0, 6, 5, 3, none | 4, 2 |
| 4 | 6 gets 6 | 0, 6, 5, 3, 6 | 2, 6 |
| 2 | 4 gets 5 | 0, 6, 5, 5, 6 | 6, 4 |
| 6 | none | 0, 6, 5, 5, 6 | 4 |
| 4 | 6 gets 8 | 0, 6, 5, 5, 8 | 6 |
| 6 | none | 0, 6, 5, 5, 8 | empty |

Rooms 2, 4 and 6 are taken out twice, because they got better news later. The program prints 8.

#### Java code

```java title="Alternative: only rooms with news, in a queue"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MIN_VALUE;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> out = new ArrayList<>();          // out.get(a) holds {b, x}
        List<List<Integer>> into = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            out.add(new ArrayList<>());
            into.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            out.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
            into.get(b).add(a);
        }

        boolean[] useful = new boolean[n + 1];              // rooms from which n can be reached
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        useful[n] = true;
        queue.add(n);
        while (!queue.isEmpty()) {
            for (int a : into.get(queue.remove())) {
                if (!useful[a]) {
                    useful[a] = true;
                    queue.add(a);
                }
            }
        }

        long[] best = new long[n + 1];
        int[] tunnels = new int[n + 1];                     // length of the walk behind best[v]
        boolean[] waiting = new boolean[n + 1];
        Arrays.fill(best, NONE);
        best[1] = 0;
        queue.add(1);
        waiting[1] = true;
        while (!queue.isEmpty()) {
            int u = queue.remove();
            waiting[u] = false;
            for (int[] t : out.get(u)) {
                int v = t[0];
                if (!useful[v] || best[u] + t[1] <= best[v]) continue;
                best[v] = best[u] + t[1];
                tunnels[v] = tunnels[u] + 1;
                if (tunnels[v] >= n) {                      // a room repeats, with a higher score
                    System.out.println(-1);
                    return;
                }
                if (!waiting[v]) {
                    waiting[v] = true;
                    queue.add(v);
                }
            }
        }
        System.out.println(best[n]);
    }
}
```

#### Time complexity

**O(n · m) in the worst case.** The queue works in waves. A wave contains the rooms that got news in the wave before, and it uses each tunnel at most once. The walks behind the scores get longer, and no walk may have n tunnels. So there are at most about n waves.

On a random input with 2,500 rooms and 5,000 tunnels without circles, I counted 522,434 looks at tunnels here, and 3,325,000 in Approach 3. For the backward line with 5,000 tunnels it was 5,000 looks against 12.5 million.

#### Space complexity

**O(n + m)**: the lists of tunnels, four arrays, and a queue with at most n rooms.

## 5. Comparison table

n = rooms, m = tunnels. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all routes | exponential | exponential, 2^(n−2) routes and more | O(n + m) |
| 2. Best scores with at most k tunnels | O(n · m + n²) | O(n · m + n²) | O(n + m) |
| 3. Bellman-Ford with one array | depends on the order, at most O(n · m) | O(n · m) | O(n + m) |
| Alternative: queue of rooms with news | often far below O(n · m) | O(n · m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all routes | Shows what a gaining circle is | Impossible for more than about 25 rooms | To check a faster program on small inputs |
| 2. Best scores with at most k tunnels | Exact meaning for each k; easy to prove | A copy per round; always n rounds | If the number of tunnels is limited |
| 3. Bellman-Ford with one array | Shortest code; stops early | Many useless looks on a bad order | The answer |
| Alternative: queue of rooms with news | Few looks on typical inputs | More code; another alarm for circles; same worst case | Large sparse inputs without a hostile order |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is one loop inside another loop, and the two filters take one line.

**Is it optimal?** It is fast enough by a wide margin: at most 25 million steps including the marking. In theory there are faster algorithms for negative weights, but they are research results and not interview material. The input alone needs Ω(m) time in the worst case, because every tunnel can matter.

**When another one is better in practice:** if the walk may have at most k tunnels, Approach 2 is needed, since its copy keeps the count exact. That is the problem [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]. If the graph has no circles, one pass in topological order is enough, in O(n + m).

**Where to stop:** when both directions of "useful" are handled and the numbers are `long`.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the tunnels in three arrays. Bellman-Ford never asks for the neighbours of a room, so I need no lists."

> "First I mark the rooms that lead to room n. I go through the tunnels and pull the mark from b back to a, until nothing changes. That's a small Bellman-Ford itself."

> "Not reached is `Long.MIN_VALUE`. I compare with it before I add, or a negative x would wrap around to a huge number."

> "The outer loop runs to n, not to n minus 1. The first n minus 1 rounds do the work. Round n is the test."

> "If a round is quiet, I print and return. So if I ever get behind the loop, round n was not quiet, and the answer is −1."

### Testing out loud

**Example 1 (normal case):** round 1: room 2 gets 3, room 4 gets 2, room 3 gets −2, and then room 4 gets 5. The direct tunnel offers 4, which is not better. Round 2 is quiet. It prints 5. Correct.

**A gaining circle on the way:** `4 4` / `1 2 -3` / `2 3 2` / `3 2 -1` / `2 4 1`. The circle 2, 3, 2 has the sum +1. After the four rounds, room 4 has −1, 0, 1 and 2. Round 4 still changes something. It prints −1. Correct.

**A circle that does not lead to room n:** `4 4` / `1 4 5` / `1 2 1` / `2 3 1` / `3 2 1`. Rooms 2 and 3 are not useful. Round 1 gives room 4 the score 5, round 2 is quiet. It prints 5. Correct.

**A circle that room 1 cannot reach:** `4 4` / `1 4 5` / `2 3 1` / `3 2 1` / `3 4 1`. Rooms 2 and 3 are useful, but they have no score, so they make no offers. It prints 5. Correct.

**A circle through room n:** `2 2` / `1 2 3` / `2 1 -2`. After round 1, room 1 has 1 and room 2 has 3. In round 2 they get 2 and 4. It prints −1. Correct.

**A circle with the sum 0:** `3 3` / `1 2 4` / `2 2 0` / `2 3 1`. The offer 4 + 0 is not better than 4. Round 2 is quiet. It prints 5. Correct.

**One room:** for `1 1` / `1 1 5`, n is 1, so round 1 is already the test. It changes something: −1. For `1 1` / `1 1 -5` round 1 is quiet, and it prints 0. Correct.

**A negative best score:** `2 1` / `1 2 -5`. Room 2 gets −5, because it had no score before. It prints −5. Correct.

**Large numbers:** four tunnels of 10^9, listed from the last to the first. The rounds 1 to 4 each change one room, and round 5 is quiet. It prints 4000000000. Correct.

**Official tests:** all four programs give the right answer for the 12 CSES tests stored with this site, which are small ones. My own largest tests have 2,500 rooms and 5,000 tunnels: the line in backward order with +10^9 and −10^9, the same line with one gaining circle, and 5,000 tunnels where the scores grow as fast as possible.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What −1 means; which circles count |
| Naive idea | 4 min | All routes; at most n − 1 tunnels are needed |
| Rounds | 9 min | Best score with at most k tunnels; why round n is the test |
| Code | 11 min | Marks, rounds, early stop |
| Trace | 5 min | Example 2, one gaining circle |
| Challenges and follow-ups | 10 min | Bounds, Dijkstra, printing the walk |
| Reserve | 2 min | |

**Where the time should go:** into the two arguments "n − 1 tunnels are enough" and "a change in round n proves a circle". The code follows from them.

**If you get stuck:**

1. Forget the circles first. Solve the problem for a graph without gaining circles, then ask what goes wrong with one.
2. If the marking is not clear, draw the two bad circles: one before which nothing leads in, and one after which nothing leads out.
3. If you don't remember the algorithm, derive it from the table "at most k tunnels". It is Approach 2, and it is a complete solution.

## 9. Interviewer challenges

### About the circles

#### Why isn't it enough to check whether round n improves room n?

**What they are testing:** whether you know what the alarm in round n really says.

**How to reason:** the alarm says that some tunnel can still improve something. The news may need more rounds until it reaches room n.

**What I say:** "With a gaining circle, some score changes in every round, but not necessarily the score of room n. Take the tunnels `3 1 0`, `2 3 1`, `1 2 0` with n = 3. The circle through all three rooms has the sum 1. In round 3, the scores of rooms 1 and 2 rise from 0 to 1, and room 3 keeps its 1. I tried it: a version that looks only at room n prints 1 instead of −1. Since all my rooms lead to room n, any change is enough for the alarm."

**Nuance:** the other way round is a real alternative. Do not filter the rooms, take all rooms that change in round n, and search forwards from them. If room n is found, print −1.

#### What exactly goes wrong if you leave out the two filters?

**What they are testing:** if you can name the difference between the two directions.

**How to reason:** take each filter away and find a small example.

**What I say:** "Without `useful`, the circle in room 5 of Example 2 grows for ever, and my program prints −1 instead of 8. Without the check for `NONE`, a room that was never reached makes offers. In the example with an unreachable circle, the program prints −1 instead of 5. And with a negative x the sum wraps around: Example 2 then prints −9223372036854775805."

**Nuance:** a smaller infinity such as `Long.MIN_VALUE / 4` avoids the wrap-around, but not the wrong −1. The unreachable circle still grows.

### About the algorithm

#### Why can't you use Dijkstra, perhaps after adding a constant to every tunnel?

**What they are testing:** whether you know the condition behind Dijkstra's algorithm.

**How to reason:** adding a constant changes long walks more than short ones.

**What I say:** "Dijkstra fixes a room for ever. That is only right if a longer way can't be better. For the largest score, this would need all x to be 0 or negative. If I subtract the same number from every tunnel to get there, a walk with four tunnels loses four times as much as a direct one. So the order of the walks changes. In Example 2, I would subtract 5: the way over room 3 to room 2 gets 6 − 10 = −4, and the direct tunnel gets 4 − 5 = −1. Now the wrong one wins."

**Nuance:** there is a correct way to change the weights, with a different number per room. This is Johnson's algorithm, and it needs one run of Bellman-Ford first.

#### Is it a problem that you use new values in the same round?

**What they are testing:** if you know the difference between "best walk" and "best walk with k tunnels".

**How to reason:** ask which promise is broken. Is it still a real walk?

**What I say:** "Not here. A value from the same round still belongs to a real walk. It is ahead of the plan, so the algorithm can only get faster. After round k, the score is at least as good as the best walk with k tunnels, and that's all I use in the proof. It would be a mistake if the number of tunnels were limited."

**Nuance:** the limit is the difference to [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]. There, the same shortcut gives wrong answers.

#### Is `long` large enough when a circle keeps growing?

**What they are testing:** whether you bound the numbers also in the bad case.

**How to reason:** count the accepted offers, and what one offer can add.

**What I say:** "Yes. Each accepted offer raises the largest score by at most 10^9, and there are at most 2,500 rounds with 5,000 offers. So the maximum is 1.25 · 10^16, and `long` goes up to about 9.2 · 10^18. This is because I stop after n rounds."

**Nuance:** the bound can nearly be reached: put about 5,000 tunnels with +10^9 from room 1 to itself. Then every round adds almost 5 · 10^12.

## 10. Follow-up questions the interviewer might ask

**"Print the best walk too."**
Store for each room the start of the last accepted tunnel. If the answer is not −1, follow these entries back from room n to room 1 and reverse them. Without a gaining circle, they can't form a loop. O(n) more time and space.

**"Print a circle that gains points."**
Go back n steps along the stored entries from a room that changed in round n. Then you stand on a circle. [[cses-cycle-finding|Cycle Finding]] is this task with opposite signs. O(n · m) time, O(n + m) space.

**"The tunnels never lead in a circle."**
Then the rooms have a topological order. Go through them in this order and offer each score once. O(n + m) time and space, as in [[cses-longest-flight-route|Longest Flight Route]].

**"You may use at most k tunnels."**
Approach 2 with k rounds, and without the test for circles, since a limited walk is always finite. O(k · (n + m)) time, O(n + m) space.

**"Each tunnel may be used only once."**
Then circles are limited too, and the problem becomes much harder. The best score no longer depends only on the room and the number of steps, but on the set of used tunnels. In general, no polynomial algorithm is known: the longest path problem can be hidden in it.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing −1 for every gaining circle.** It must be reachable from room 1 and lead to room n. Without the second condition, Example 2 gives −1 instead of 8 (verified).
- **Believing that a better score of room n in round n is the test.** The news may still be on its way (see the challenge above).
- **Taking the best route without repeats and forgetting the circles.** For `4 4` / `1 2 -3` / `2 3 2` / `3 2 -1` / `2 4 1` a version without the test prints 1, a number that depends on when it stopped (verified).
- **Using Dijkstra with a heap for the largest value.** It fixes rooms too early as soon as a positive x is involved.
- **Thinking that n − 1 rounds always do the work of a test.** They compute the scores. Whether the scores are final is shown by the next round.

### Implementation mistakes

> [!MISTAKE] Testing in round n − 1
> With the loop `round < n` and "still changed, so −1", the program gives a wrong alarm if the last useful round is round n − 1. For five rooms in a line, listed backwards, with 10^9 on each tunnel, it prints −1 instead of 4000000000 (verified). In both examples the mistake does not show.

- **Starting with 0 for every room.** Then `2 1` / `1 2 -5` gives 0 instead of −5, and Example 1 gives 7, as if the walk could start in room 3 (verified).
- **Adding to `Long.MIN_VALUE`.** A negative x wraps around to a huge positive number. Example 2 prints −9223372036854775805 (verified).
- **Using `int`.** Four tunnels of 10^9 give −294967296 (verified).
- **Skipping tunnels that start in room n.** The walk may pass room n and come back. For `2 2` / `1 2 3` / `2 1 -2` the answer is −1.

## 12. Pattern recognition

**The pattern:** best value along a walk with weights of both signs. Offer every edge n − 1 times, and use one more round to find a cycle that makes the answer unlimited.

**Signals in the problem statement:**

- Weights can be negative, or you want the largest sum.
- "Arbitrarily large", "infinitely often", "as low as you want".
- n · m is around 10^7 or 10^8, not 10^10.
- "At most k steps": the same rounds, with a copy.

**Related problems in this list:**

- [[cses-cycle-finding|Cycle Finding]]: a negative cycle anywhere in the graph, and you have to print it.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: the rounds are the limit itself.
- [[cses-shortest-routes-i|Shortest Routes I]]: no negative lengths, so Dijkstra's algorithm works, for much larger inputs.
- [[cses-longest-flight-route|Longest Flight Route]]: the largest value without circles, in one pass.

**Takeaway:** if circles don't pay, n − 1 steps are enough. If step n still helps, a circle pays.

## 13. 60-second revision card

**Key insight:** a best walk without gaining circles has at most n − 1 tunnels. So a better score in round n proves a gaining circle.

**Invariant:** each score belongs to a real walk, and after round k it is at least as good as every walk with at most k tunnels.

**Complexity:** O(n · m) time, O(n + m) space.

**Code skeleton:**

```java title="High Score with Bellman-Ford"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // use a faster reader for large inputs
        int n = in.nextInt(), m = in.nextInt();
        int[][] t = new int[m][];
        for (int i = 0; i < m; i++) t[i] = new int[] {in.nextInt(), in.nextInt(), in.nextInt()};
        in.close();

        boolean[] useful = new boolean[n + 1];
        useful[n] = true;
        for (int round = 1; round < n; round++) {
            for (int[] e : t) useful[e[0]] |= useful[e[1]];
        }
        long[] best = new long[n + 1];
        Arrays.fill(best, Long.MIN_VALUE);
        best[1] = 0;
        boolean changed = true;
        for (int round = 1; round <= n && changed; round++) {
            changed = false;
            for (int[] e : t) {
                if (best[e[0]] == Long.MIN_VALUE || !useful[e[1]]) continue;
                if (best[e[0]] + e[2] > best[e[1]]) {
                    best[e[1]] = best[e[0]] + e[2];
                    changed = true;
                }
            }
        }
        System.out.println(changed ? -1 : best[n]);
    }
}
```

**Main traps:**

- Only circles that room 1 reaches and that lead to room n count.
- n rounds, and the last one is the test.
- Check "not reached" before adding.
- `long`, not `int`.
- The start value is 0 for room 1 only.

**What to say in one breath:** "I mark the rooms that lead to room n. Then I run Bellman-Ford for the largest score: n rounds over all tunnels, each score belongs to a real walk. If a round is quiet, the score of room n is the answer. If round n still changes something, a useful circle gains points, and I print −1. O(n · m)."
