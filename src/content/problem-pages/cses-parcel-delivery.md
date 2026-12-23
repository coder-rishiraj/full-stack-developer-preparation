---
problemId: cses-parcel-delivery
title: Parcel Delivery
source: cses
sourceUrl: https://cses.fi/problemset/task/2121
difficulty: hard
patterns: [advanced, min-cost-flow, network-flow, shortest-paths, graphs]
relatedLessons: [a8-max-flow, a8-bellman-ford, a8-dijkstra, a8-graph-representation]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

There are n cities and m one-way routes between them. For each route you know two things: how many parcels it can carry at most, and what one parcel costs on it.

You want to send k parcels from city 1 (Syrjälä) to city n (Lehmälä). The parcels may take different ways. Print the smallest possible total cost, or `-1` if the routes cannot carry all k parcels.

**Example 1** (the CSES example)

- Input: `4 5 3`, then the routes `1 2 5 100`, `1 3 10 50`, `1 4 7 500`, `2 4 8 350`, `3 4 2 100`
- Output: `750`
- Why: two parcels go 1 → 3 → 4 for 150 each. The route from 3 to 4 is full then. The third parcel goes 1 → 2 → 4 for 450. That is 300 + 450.

**Example 2** (an extra example)

- Input: `4 6 2`, then the routes `1 2 1 1`, `2 3 1 1`, `3 4 1 1`, `1 3 1 5`, `2 4 1 5`, `1 4 1 20`
- Output: `12`
- Why: each route carries only one parcel. One parcel goes 1 → 2 → 4, the other one 1 → 3 → 4. Each pays 6.

**Example 3** (an extra example)

- Input: `2 1 2`, then the route `1 2 1 5`
- Output: `-1`
- Why: the only route carries one parcel, and there are two.

**What the problem statement guarantees**

- 2 ≤ n ≤ 500, 1 ≤ m ≤ 1000 and 1 ≤ k ≤ 100.
- Each route goes from a to b, with 1 ≤ a, b ≤ n.
- Each route carries at most r parcels and costs c for each of them, with 1 ≤ r, c ≤ 1000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Example 2 is small, but it contains the whole difficulty.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw Example 2. Send the first parcel on its cheapest way. Then send the second one. What do you pay in total?
3. Compare with the answer 12. Which decision of the first parcel must change, and what does the change save?
4. Say a first solution that is right, even if it is very slow.
5. Write a solution for 1000 routes and 100 parcels.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A cheap way for the first parcel can block two routes that others need. So you must be able to change an earlier decision. If a parcel no longer uses a route, what happens to the money you paid for it?

> [!HINT] Hint 2: the kind of tool you need
> For every route from a to b that carries parcels, allow a step from b to a. It takes one parcel off the route, and its cost is the negative cost of the route. Now a new parcel can change the plan on its way. Look for the cheapest way in this network. Some costs are negative, so choose a method that allows this.

> [!HINT] Hint 3: almost the whole plan
> Store each route twice: forwards with r places and cost c, and backwards with 0 places and cost −c. Repeat until k parcels are sent: find the cheapest way from 1 to n over all entries with free places, send as many parcels as fit, and move that many places from each entry to its partner. If there is no way before k parcels are sent, print -1.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 12, not 23 and not -1
- [ ] Example 2 with k = 3 gives 32, and with k = 4 gives -1
- [ ] Two routes between the same two cities both count
- [ ] I can say why no other plan is cheaper than mine
- [ ] I know the largest possible answer, and that it fits in my number type

## 3. Interview script: understand the problem (≈5 min)

**Me:** Must all parcels travel together, or may each one take its own way?

**Interviewer:** Each one may take its own way.

**Me:** And the limit r counts all parcels on that route together. So if two parcels meet in city 3 and only one place is left from 3 to 4, one of them must do something else.

**Interviewer:** Right. What do you pay for a route that carries four parcels?

**Me:** Four times c. There is no fee for opening a route. Let me draw Example 2. Each arrow shows "places, cost".

```mermaid title="Example 2: every route has one place"
flowchart LR
    A["1"] -->|"1 place, cost 1"| B["2"]
    B -->|"1 place, cost 1"| C["3"]
    C -->|"1 place, cost 1"| D["4"]
    A -->|"1 place, cost 5"| C
    B -->|"1 place, cost 5"| D
    A -->|"1 place, cost 20"| D
```

**Me:** The cheapest way is 1, 2, 3, 4 for 3. If the first parcel takes it, the ways through 2 and through 3 are both blocked. The second parcel has only the direct route for 20. That makes 23.

**Interviewer:** Is that the best plan?

**Me:** No. If one parcel goes 1, 2, 4 and the other 1, 3, 4, I pay 6 + 6 = 12. So the cheapest way for one parcel isn't part of the cheapest plan for two. That's the hard part here.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ 100 | I may do a search of the whole network for each parcel. That is at most 100 searches. |
| 2 ≤ n ≤ 500, 1 ≤ m ≤ 1000 | A search with n · m steps is about 10^6 steps, so 100 of them are about 10^8. That is close to the limit, but possible. |
| 1 ≤ r ≤ 1000 | A route may have more places than there are parcels. Several parcels can go at once. |
| 1 ≤ c ≤ 1000 | All costs are positive. A parcel never gains from going round in a circle. |
| 1 ≤ a, b ≤ n | A route may lead from a city to itself, into city 1, or out of city n. |
| Time limit 1 s | Trying all plans is impossible. |

**The largest answer.** A sensible way visits no city twice, so it has at most 499 routes. The total is at most 100 · 499 · 1000 = 49,900,000. That fits in an `int`.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each parcel may take its own way | The plan is a number of parcels for each route, not one path. |
| The cost is per parcel, without a fixed fee | The total is the sum of (parcels · c) over all routes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two routes between the same two cities may both exist | The statement does not exclude it. I keep them apart by their numbers. |
| All k parcels must arrive, otherwise the answer is -1 | The statement says "-1 if there are no solutions". A partial delivery is not a solution. |

### Edge cases I will keep in mind

- Too few places: Example 3 gives -1.
- City n cannot be reached at all: -1.
- Exactly as many parcels as the network can carry: Example 2 with k = 3 gives 32.
- Two routes between the same cities with different costs.
- Useless routes: from a city to itself, or from n back to 1.
- The largest total: a line of 499 routes, 100 parcels, cost 1000 each.

## 4. Think out loud: from first idea to best solution

> "I could try all ways for each parcel. That explodes. Sending each parcel on the cheapest free way is fast but wrong, as Example 2 shows. What's missing is a way to change an earlier decision. So I allow taking parcels back, and I get the money back too. With that, I can take any plan and repair it until nothing gets cheaper. Better still: I build the plan so that it never needs a repair. Each time I send parcels on the cheapest way, where taking back is allowed. At the end, I look at how to find these ways faster."

This task is called **minimum-cost flow**. A **flow** is a plan that says how many parcels each route carries, where every city between the start and the goal sends on exactly what it receives. [[cses-download-speed|Download Speed]] explains flows without costs from the beginning. Everything needed from there is repeated here in short.

### Approach 1: Try every plan (too slow)

#### What I say out loud

> "I deliver the parcels one after another. The current parcel stands in some city, and I try each route that has a free place and leads to a city it hasn't visited. When it arrives in city n, the next parcel starts. When all have arrived, I compare the cost with the best plan so far."

#### Intuition

This is **backtracking**: make a choice, go on, and undo the choice afterwards. For Example 2, the first parcel has four ways to choose from.

```mermaid title="Example 2: all choices for two parcels"
flowchart TD
    S["parcel 1"] --> A["1, 2, 3, 4 for 3"]
    S --> B["1, 2, 4 for 6"]
    S --> C["1, 3, 4 for 6"]
    S --> D["1, 4 for 20"]
    A --> A1["1, 4: total 23"]
    B --> B1["1, 3, 4: total 12"]
    B --> B2["1, 4: total 26"]
    C --> C1["1, 2, 4: total 12"]
    C --> C2["1, 4: total 26"]
    D --> D1["three ways: 23, 26, 26"]
```

Notice the left branch. It begins with the cheapest way of all, and still its best total is 23. The total 12 appears twice, because exchanging the two parcels gives the same plan.

#### Algorithm

1. `tryAll(left, city, seen, paid)`: the current parcel is in `city`, and `left` parcels are not delivered, including this one.
2. If `city` is n, the parcel has arrived. If it was the last one, compare `paid` with `best`. Otherwise start the next parcel in city 1.
3. If not, mark the city as seen. For each route from here with a free place that leads to an unseen city: take one place, call the method for the next city, and give the place back.
4. If no plan was completed, print -1.

#### Why it is correct

Every plan consists of k ways from 1 to n. A way that visits a city twice contains a circle. Cutting the circle out saves money and frees places, so the cheapest plan has no such way. The program tries all combinations of k ways without repeated cities that respect the places. So it meets the cheapest plan. It never counts a plan with too many parcels on a route, because it checks the free places at each step.

#### Dry run

Example 2, in the order of the program.

| Way of parcel 1 | Way of parcel 2 | Total | `best` |
|---|---|---|---|
| 1, 2, 3, 4 | 1, 3, then stuck: route 3 → 4 is full | | |
| 1, 2, 3, 4 | 1, 4 | 23 | 23 |
| 1, 2, 4 | 1, 3, 4 | 12 | 12 |
| 1, 2, 4 | 1, 4 | 26 | 12 |
| 1, 3, 4 | 1, 2, 3, then stuck | | 12 |
| 1, 3, 4 | 1, 2, 4 | 12 | 12 |
| 1, 3, 4 | 1, 4 | 26 | 12 |
| 1, 4 | 1, 2, 3, 4, then 1, 2, 4, then 1, 3, 4 | 23, 26, 26 | 12 |

There are 27 calls and 8 complete plans. It prints `12`.

#### Java code

```java title="Approach 1: try every plan (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n, m;
    static int[] from, to, room, cost;
    static int best;                                        // the cheapest complete plan so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        int k = read(in);
        from = new int[m];
        to = new int[m];
        room = new int[m];                                  // room[e] = how many more parcels fit on route e
        cost = new int[m];
        for (int e = 0; e < m; e++) {
            from[e] = read(in);
            to[e] = read(in);
            room[e] = read(in);
            cost[e] = read(in);
        }
        best = Integer.MAX_VALUE;                           // no plan found yet
        tryAll(k, 1, new boolean[n + 1], 0);
        System.out.println(best == Integer.MAX_VALUE ? -1 : best);
    }

    /** `left` parcels are not delivered yet. The current one is in `city` and has seen the cities in `seen`. */
    static void tryAll(int left, int city, boolean[] seen, int paid) {
        if (city == n) {                                    // delivered: the next parcel starts in city 1
            if (left == 1) best = Math.min(best, paid);
            else tryAll(left - 1, 1, new boolean[n + 1], paid);
            return;
        }
        seen[city] = true;
        for (int e = 0; e < m; e++) {
            if (from[e] != city || room[e] == 0 || seen[to[e]]) continue;
            room[e]--;
            tryAll(left, to[e], seen, paid + cost[e]);
            room[e]++;                                      // take the parcel back and try another route
        }
        seen[city] = false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in k.** With w different ways that always have room, there are w^k combinations. In the graph of Example 1 there are 3 ways. I gave each route 100 places and counted the calls: 78 for k = 3, 177,144 for k = 10, and 43,046,718 for k = 15. For k = 100, the count has 48 digits. And in a larger graph, the number of ways w is itself exponential in n in the worst case.

#### Space complexity

**O(m + k · n).** Up to k parcels are on their way through the recursion at once, each with its own `seen` array, and the recursion is up to k · n calls deep. Two of the official tests, with 100 parcels each, end with a `StackOverflowError` for that reason.

#### The bridge to the next approach

> "The program tries every parcel order and every combination. Could I take the cheapest free way for each parcel instead? I tried that on Example 2: 3 + 20 = 23 instead of 12. And with k = 3, it even says -1, because the first parcel blocks the others, although the answer is 32. So a fixed decision is a problem. But a full restart is too expensive. What about small changes? In Example 2, the first parcel should leave the route 2 → 3. If I can describe such a change as a step in a graph, I can search for good changes."

### Approach 2: Take any plan and repair it (slow in the worst case)

#### What I say out loud

> "First I find any plan that delivers k parcels, without looking at the costs. Then I look for changes that save money. A change moves parcels off some routes and onto others, so that every city still sends on what it gets. That's a circle in a second graph, where I may also walk routes backwards. I repeat until no circle saves money."

#### Intuition

**Free places in both directions.** Suppose that a route from a to b with r places and cost c carries x parcels. Then there are two possible changes:

- send up to r − x more parcels from a to b, for c each,
- take up to x parcels back. This is a step from b to a, and it costs −c: the money is returned.

The graph of all these possible changes is called the **residual network**. In the code, every route i has two entries: 2i forwards and 2i + 1 backwards. `room[e]` is the number of places in entry e. Pushing u parcels along e moves u places from `room[e]` to `room[e ^ 1]`. The expression `e ^ 1` flips the last bit, so it switches between 2i and 2i + 1.

**A circle is a change.** Walk along entries with room and return to where you started. Every city on the circle gets one more parcel and gives one more away, or loses one on each side. So the plan stays valid, and city n still gets k parcels.

Take the plan 1 → 4 and 1 → 2 → 4 for Example 2. It costs 20 + 6 = 26.

```text
entries with room          cost
4 -> 1  (take back)         -20
1 -> 3  (free)               +5
3 -> 4  (free)               +1
                            ----
circle 4 -> 1 -> 3 -> 4     -14        new total: 26 - 14 = 12
```

Notice what the circle means. The parcel on the direct route is taken back, which returns 20. It goes through city 3 instead, which costs 6.

#### Algorithm

1. Store the routes as pairs of entries.
2. Until k parcels are sent: find any way with room from 1 to n by [[cses-message-route|breadth-first search]], and send as many parcels as fit. If there is none, print -1.
3. Search a circle with a negative total cost. For this, set `dist` to 0 for every city, and go n times through all entries. If an entry with room makes `dist[b]` smaller, store it, and remember the entry in `via[b]`.
4. If a pass changes nothing, there is no negative circle: print the total.
5. If something still changes in pass n, go back n steps along `via`. This leads onto a negative circle. Push as many parcels as fit around it, and go to step 3.

Step 3 is the Bellman-Ford method. [[cses-cycle-finding|Cycle Finding]] explains why n passes are enough, and why n steps back lead onto the circle.

#### Why it is correct

**Every plan on the way is valid.** A push along a way or around a circle keeps the balance in each city between 1 and n, and `room` never gets negative.

**If part 1 finds no way, k parcels are impossible.** This is the central result about flows: if no way with room is left in the residual network, then the flow is as large as possible. [[cses-download-speed|Download Speed]] proves it.

**No negative circle means that the plan is the cheapest.** Suppose that my plan P is not the cheapest, and Q is cheaper with the same k. For each route, compare the two. If Q has more parcels there, draw that many arrows forwards. If Q has fewer, draw that many arrows backwards.

- All these arrows are entries with room for P, because Q respects the limits, and P's parcels can be taken back.
- In each city, as many arrows arrive as leave, since P and Q both deliver k parcels from 1 to n. So I can start at any arrow and walk on until I meet a city again. That gives a circle. I remove it, and the rest is still balanced. In the end, all arrows are divided into circles.
- The costs of all circles together are cost(Q) − cost(P), which is negative. So at least one of the circles has a negative cost.

So as long as P is not the cheapest, there is a negative circle that the program can find.

**It ends**, because each circle makes the total at least 1 smaller.

#### Dry run

Example 2.

| Step | Way or circle | Parcels | Cost | Total |
|---|---|---|---|---|
| any way | 1, 4 | 1 | 20 | 20 |
| any way | 1, 2, 4 | 1 | 6 | 26 |
| circle | 4, 1, 3, 4 | 1 | −20 + 5 + 1 = −14 | 12 |
| search | a pass changes nothing | | | print 12 |

Breadth-first search takes the way with the fewest routes, and that is the most expensive one here. The circle repairs it.

#### Java code

```java title="Approach 2: take any plan and repair it"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n, m;
    static int[] to, room, cost, via;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        int k = read(in);
        to = new int[2 * m];                                // entry 2i is route i, entry 2i + 1 is its way back
        room = new int[2 * m];                              // room[e] = how many parcels can still go along entry e
        cost = new int[2 * m];
        via = new int[n + 1];                               // via[v] = the entry by which v was reached
        for (int e = 0; e < 2 * m; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            room[e] = read(in);
            cost[e] = read(in);
            cost[e + 1] = -cost[e];                         // taking a parcel back returns the money
        }

        int left = k, total = 0;
        while (left > 0) {                                  // part 1: any plan that delivers k parcels
            if (!findWay()) {
                System.out.println(-1);
                return;
            }
            int units = Math.min(left, narrowest(n, 1));
            total += push(n, 1, units);
            left -= units;
        }
        for (int c = findCircle(); c != 0; c = findCircle()) {   // part 2: improve it as long as possible
            total += push(c, c, narrowest(c, c));
        }
        System.out.println(total);
    }

    /** Looks for any way with room from city 1 to city n (breadth-first). */
    static boolean findWay() {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 1;
        queue[0] = 1;
        seen[1] = true;
        for (int i = 0; i < size; i++) {
            for (int e = 0; e < 2 * m; e++) {
                if (to[e ^ 1] != queue[i] || room[e] == 0 || seen[to[e]]) continue;
                seen[to[e]] = true;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        return seen[n];
    }

    /** Returns a city on a circle with room and a negative cost, or 0 if there is none. */
    static int findCircle() {
        int[] dist = new int[n + 1];                        // 0 for all: a circle may be anywhere
        int changed = 0;
        for (int pass = 1; pass <= n; pass++) {
            changed = 0;
            for (int e = 0; e < 2 * m; e++) {
                int a = to[e ^ 1], b = to[e];
                if (room[e] > 0 && dist[a] + cost[e] < dist[b]) {
                    dist[b] = dist[a] + cost[e];
                    via[b] = e;
                    changed = b;
                }
            }
            if (changed == 0) return 0;
        }
        for (int i = 0; i < n; i++) changed = to[via[changed] ^ 1];   // go back until we are surely on the circle
        return changed;
    }

    /** The smallest room on the way that ends in `last`, followed back until `first`. */
    static int narrowest(int last, int first) {
        int units = Integer.MAX_VALUE, v = last;
        do {
            units = Math.min(units, room[via[v]]);
            v = to[via[v] ^ 1];
        } while (v != first);
        return units;
    }

    /** Sends parcels along the same way and returns what that costs. */
    static int push(int last, int first, int units) {
        int price = 0, v = last;
        do {
            int e = via[v];
            room[e] -= units;
            room[e ^ 1] += units;
            price += units * cost[e];
            v = to[e ^ 1];
        } while (v != first);
        return price;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · n · m + S · n · m)**, where S is the number of circles.

- `findWay` looks at all 2m entries for each city, and is called at most k + 1 times.
- `findCircle` has at most n passes over 2m entries: at most 500 · 2000 = 10^6 looks.
- Each circle saves at least 1. So S is at most the difference between the first plan and the best one. The first plan has at most k parcels on each route, so it costs at most 100 · 1000 · 1000 = 10^8. That is the only general limit for S that I can give here, and it depends on the size of the costs.

In practice there are few circles, but not always. In an official test with 998 routes and 100 parcels, the program needs 499 circles and 250,000 passes, which is about 5 · 10^8 looks at entries. Close to a second limit, this is a risk.

#### Space complexity

**O(n + m)** for the entries, `dist`, `via` and the queue. There is no recursion.

#### The bridge to the next approach

> "The number of repairs is the weak point. It depends on how bad my first plan is, and I chose that one without looking at costs. The proof tells me what I want: a plan without a negative circle. For zero parcels, the empty plan has this property, because all costs are positive and nothing can be taken back. So I start there. Can I add parcels so that no negative circle ever appears? If I add them on an expensive way, a circle appears: the exchange of this way for a cheaper one. So let me try the cheapest way each time, with taking back allowed."

### Approach 3: Always the cheapest way, taking back allowed (recommended)

#### What I say out loud

> "I start with no parcels. In each round, I look for the cheapest way from 1 to n among all entries with room. Backward entries have negative costs, so I use Bellman-Ford and not a plain Dijkstra. Then I send as many parcels as fit on this way, and add their cost. If there's no way before all parcels are sent, I print -1. That needs at most k rounds."

#### Intuition

Here is Example 2 after the first parcel went 1, 2, 3, 4 for 3. Its three routes are full and can only be walked backwards.

```mermaid title="Example 2 after round 1: entries with room"
flowchart LR
    B["2"] -->|"-1, back"| A["1"]
    C["3"] -->|"-1, back"| B
    D["4"] -->|"-1, back"| C
    A -->|"5"| C
    B -->|"5"| D
    A -->|"20"| D
```

The cheapest way from 1 to 4 is now 1 → 3 → 2 → 4 for 5 − 1 + 5 = 9. Notice the step from 3 to 2. No parcel travels there. It means: "take the parcel off the route from 2 to 3".

```text
round 1            1 ---> 2 ---> 3 ---> 4                   cost 3
round 2            1 -----------> 3  ~~> 2 -----------> 4   cost 9
                                 take back

parcels then       1 ---> 2 -----------> 4                  cost 6
                   1 -----------> 3 ---> 4                  cost 6
```

The new parcel arrives in 3 and takes over the end of the old way, 3 → 4. The old parcel, which is in city 2, gets a new end, 2 → 4. The total is 3 + 9 = 12 in both views.

#### Algorithm

1. Store each route as two entries, forwards with r places and cost c, backwards with 0 places and cost −c.
2. While parcels are left:
   - Set `dist[1] = 0`, and all other distances to "not reached". Go through all entries again and again. If an entry with room gives a smaller `dist[b]`, store it, and set `via[b]`. Stop after a pass without a change.
   - If n is not reached, print -1 and stop.
   - Go back from n to 1 along `via`, and find the smallest room on the way. Send that many parcels, but not more than are left.
   - Subtract them from each entry on the way, and add them to the partner. Add parcels · `dist[n]` to the total.
3. Print the total.

#### Why it is correct

By Approach 2, a plan without a negative circle is the cheapest for its number of parcels. So this is what I have to show.

**Invariant:** at the start of each round, the entries with room contain no circle with a negative cost.

- **At the beginning** only forward entries have room, and their costs are positive.
- **A round keeps it.** Let d[v] be the cheapest cost from city 1 to v, found in this round. The network has no negative circle, so these values exist, and the passes end. For each entry from a to b with room, d[b] ≤ d[a] + cost. Otherwise d[b] could be made smaller. In other words, **cost ≥ d[b] − d[a]**.
- On the cheapest way, this is an equality: cost = d[b] − d[a]. After the push, the partners from b to a may get room. Their cost is −cost = d[a] − d[b], so the rule holds for them too, again as an equality.
- Now walk round any circle after the push. Its cost is at least the sum of the differences d[b] − d[a]. In this sum, each city's value appears once with plus and once with minus, so the sum is 0. **The circle costs at least 0.**
- Cities that are not reached have no d. No entry with room leads from a reached city to one of them, and the push touches only reached cities. So a circle lies completely among the reached cities, or completely among the others, where nothing has changed.

**The number of parcels.** A round sends at least one parcel. If no way is left, no larger flow exists, as in Approach 2, so -1 is right. If the last round sends fewer parcels than would fit, nothing in the proof changes.

**The 20-second version to say to the interviewer:**

> "A plan is the cheapest for its number of parcels exactly if no circle of changes saves money. I start with the empty plan, which has no such circle. If I always add parcels on a cheapest way, then every entry costs at least the difference of the two distances, and the new backward entries match it exactly. Around a circle, the differences add up to zero. So no circle ever gets negative, and the plan is the cheapest after every round."

#### Dry run

Example 2. The columns show `dist` at the end of the search in each round.

| Round | `dist` for 1, 2, 3, 4 | Way | Cost | Parcels | Total |
|---|---|---|---|---|---|
| 1 | 0, 1, 2, 3 | 1, 2, 3, 4 | 3 | 1 | 3 |
| 2 | 0, 4, 5, 9 | 1, 3, 2, 4 | 5 − 1 + 5 = 9 | 1 | 12 |

It prints `12`. The search in round 2 needs three passes:

| Pass | What gets smaller | Why |
|---|---|---|
| 1 | `dist[3] = 5`, `dist[4] = 20` | direct from city 1; the entry 2 → 4 comes too early, city 2 is not reached yet |
| 2 | `dist[2] = 4`, `dist[4] = 9` | 3 → 2 takes a parcel back for −1, then 2 → 4 costs 5 |
| 3 | nothing | the search ends |

Example 1 shows a round with several parcels:

| Round | Way | Smallest room | Parcels left | Sent | Total |
|---|---|---|---|---|---|
| 1 | 1, 3, 4 for 150 | min(10, 2) = 2 | 3 | 2 | 300 |
| 2 | 1, 2, 4 for 450 | min(5, 8) = 5 | 1 | 1 | 750 |

#### Java code

```java title="Approach 3: always the cheapest way, with Bellman-Ford (recommended)"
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
        int[] to = new int[2 * m];                          // entry 2i is route i, entry 2i + 1 is its way back
        int[] room = new int[2 * m];                        // room[e] = how many parcels can still go along entry e
        int[] cost = new int[2 * m];
        for (int e = 0; e < 2 * m; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            room[e] = read(in);
            cost[e] = read(in);
            cost[e + 1] = -cost[e];                         // taking a parcel back returns the money
        }

        int[] dist = new int[n + 1], via = new int[n + 1];
        int left = k, total = 0;
        while (left > 0) {
            // 1. The cheapest way from city 1 to every city, over all entries with room.
            Arrays.fill(dist, FAR);
            dist[1] = 0;
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int e = 0; e < 2 * m; e++) {
                    int a = to[e ^ 1], b = to[e];
                    if (room[e] > 0 && dist[a] != FAR && dist[a] + cost[e] < dist[b]) {
                        dist[b] = dist[a] + cost[e];
                        via[b] = e;
                        changed = true;
                    }
                }
            }
            if (dist[n] == FAR) {                           // no way is left, but parcels are
                System.out.println(-1);
                return;
            }
            // 2. Send as many parcels as fit on this way.
            int units = left;
            for (int v = n; v != 1; v = to[via[v] ^ 1]) units = Math.min(units, room[via[v]]);
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]] -= units;
                room[via[v] ^ 1] += units;                  // these parcels can be taken back later
            }
            left -= units;
            total += units * dist[n];
        }
        System.out.println(total);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · n · m).** Each round sends at least one parcel, so there are at most k successful rounds. A cheapest way has at most n − 1 entries, so a search ends after at most n passes. Each pass looks at 2m entries.

With the limits this is 100 · 500 · 2000 = 10^8 looks. At a rough 10^8 simple steps per second, that is about one second. This is a limit from above, and real inputs stay far below it: the most expensive official test needs 100 rounds with 200 passes in total.

I also built a bad input: 498 routes in a line, listed from the last to the first, and then 502 routes with one place each. There the program needs 49,900 passes, about 10^8 looks. It is a plain loop over arrays, and it finished without a problem in my tests.

#### Space complexity

**O(n + m)**: three arrays with 2m places, and two with n + 1.

#### The bridge to the next approach

> "Each round costs up to n passes. If all costs were positive, Dijkstra would find the cheapest way in O(m log m). The backward entries spoil that. But the proof has given me something useful: each entry costs at least d[b] − d[a]. So cost + d[a] − d[b] is never negative. If I use these numbers as costs, Dijkstra is allowed. I only have to check that the cheapest way stays the same."

### Approach 4: Dijkstra with adjusted costs (fastest)

#### What I say out loud

> "I give each city a level: its distance from the round before. An entry from a to b gets the adjusted cost: cost plus level of a minus level of b. These are never negative, so I can run Dijkstra with a heap. On any way from 1 to v, the levels in the middle cancel out. So all ways to v change by the same amount, and the cheapest one stays the cheapest."

#### Intuition

The levels are often called **potentials**. Here are the entries of Example 2 after round 1, with the levels 0, 1, 2 and 3 of the cities 1, 2, 3 and 4.

```text
entry      cost   + level of a   - level of b   = adjusted
2 -> 1      -1        + 1            - 0             0
3 -> 2      -1        + 2            - 1             0
4 -> 3      -1        + 3            - 2             0
1 -> 3       5        + 0            - 2             3
2 -> 4       5        + 1            - 3             3
1 -> 4      20        + 0            - 3            17
```

Notice that all negative costs are gone. The way 1, 3, 2, 4 now costs 3 + 0 + 3 = 6, and the direct route 17. The difference between the two is 11, and it was 20 − 9 = 11 before.

What do the levels do along a way? Take 1, 3, 2, 4. The sum contains +level(3) and −level(3), and the same for city 2. What is left is level(1) − level(4) = 0 − 3. So the real cost is 6 + 3 = 9.

#### Algorithm

1. Store the entries, and a list of entries for each city. Set all levels to 0. This is allowed at the start, because all entries with room have positive costs.
2. While parcels are left:
   - Run Dijkstra from city 1 with the adjusted costs. The heap holds one number for each candidate: distance · 1000 + city. If a candidate taken from the heap is larger than `dist` of its city, it is outdated, and I skip it.
   - If n is not reached, print -1 and stop.
   - Add `dist[v]` to `level[v]` for each reached city. Now `level[v]` is the real cheapest cost to v.
   - Send the parcels along `via` as before. Each one costs `level[n]`.
3. Print the total.

#### Why it is correct

**The adjusted costs are not negative.** After a round, `level` holds the distances d of this round. Approach 3 has shown that every entry with room between reached cities satisfies cost ≥ d[b] − d[a], also after the push. That is the same as cost + d[a] − d[b] ≥ 0. So the levels are right for the next round.

**The cheapest way is the same.** On every way from 1 to v, the adjusted cost is the real cost + level(1) − level(v). This difference is the same for all ways to v. Level(1) is always 0. So the real distance is `dist[v]` + `level[v]`, which is exactly the new level.

**Cities that are not reached** can be ignored for good. The push creates new entries only between reached cities. So a city that is not reached in one round is not reached in any later round, and its level is never used again.

#### Dry run

Example 2.

| Round | Adjusted `dist` for 1, 2, 3, 4 | New levels | Way | Pays per parcel | Total |
|---|---|---|---|---|---|
| 1 | 0, 1, 2, 3 | 0, 1, 2, 3 | 1, 2, 3, 4 | 3 | 3 |
| 2 | 0, 3, 3, 6 | 0, 4, 5, 9 | 1, 3, 2, 4 | 9 | 12 |

The new levels are the same numbers as `dist` in Approach 3. The heap in round 2, as pairs (distance, city):

| Taken from the heap | What happens | Heap afterwards |
|---|---|---|
| (0, 1) | reaches 3 for 3 and 4 for 17 | (3, 3), (17, 4) |
| (3, 3) | takes back 2 → 3 for 0, reaches 2 for 3 | (3, 2), (17, 4) |
| (3, 2) | reaches 4 for 3 + 3 = 6 | (6, 4), (17, 4) |
| (6, 4) | nothing gets smaller | (17, 4) |
| (17, 4) | outdated, 17 > 6: skipped | empty |

#### Java code

```java title="Approach 4: Dijkstra with adjusted costs"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.PriorityQueue;

public class Main {
    static final int FAR = Integer.MAX_VALUE;               // "not reached"

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        int[] to = new int[2 * m];                          // entry 2i is route i, entry 2i + 1 is its way back
        int[] room = new int[2 * m];                        // room[e] = how many parcels can still go along entry e
        int[] cost = new int[2 * m];
        int[] head = new int[n + 1], next = new int[2 * m]; // the entries that leave each city, as linked lists
        Arrays.fill(head, -1);
        for (int e = 0; e < 2 * m; e += 2) {
            int a = read(in), b = read(in);
            to[e + 1] = a;
            to[e] = b;
            room[e] = read(in);
            cost[e] = read(in);
            cost[e + 1] = -cost[e];                         // taking a parcel back returns the money
            next[e] = head[a];
            head[a] = e;
            next[e + 1] = head[b];
            head[b] = e + 1;
        }

        int[] level = new int[n + 1];                       // level[v] = cheapest way to v in the round before
        int[] dist = new int[n + 1], via = new int[n + 1];
        int left = k, total = 0;
        while (left > 0) {
            // 1. Dijkstra with the adjusted costs cost[e] + level[a] - level[b], which are never negative.
            Arrays.fill(dist, FAR);
            dist[1] = 0;
            PriorityQueue<Long> heap = new PriorityQueue<>();
            heap.add(1L);                                   // distance * 1000 + city: equal distances go by city
            while (!heap.isEmpty()) {
                long top = heap.poll();
                int a = (int) (top % 1000);
                if (top / 1000 > dist[a]) continue;         // an old entry: a was reached more cheaply since
                for (int e = head[a]; e != -1; e = next[e]) {
                    int b = to[e], d = dist[a] + cost[e] + level[a] - level[b];
                    if (room[e] > 0 && d < dist[b]) {
                        dist[b] = d;
                        via[b] = e;
                        heap.add(d * 1000L + b);
                    }
                }
            }
            if (dist[n] == FAR) {                           // no way is left, but parcels are
                System.out.println(-1);
                return;
            }
            for (int v = 1; v <= n; v++) if (dist[v] != FAR) level[v] += dist[v];
            // 2. Send as many parcels as fit on this way.
            int units = left;
            for (int v = n; v != 1; v = to[via[v] ^ 1]) units = Math.min(units, room[via[v]]);
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]] -= units;
                room[via[v] ^ 1] += units;                  // these parcels can be taken back later
            }
            left -= units;
            total += units * level[n];                      // level[n] is the real cost of the way
        }
        System.out.println(total);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · m log m).** In one round, each city is processed once, because outdated candidates are skipped. So each of the 2m entries is looked at once and adds at most one candidate to the heap. A heap operation costs O(log m). For the largest input, that is 100 rounds with 2000 looks and at most 2001 candidates.

For the bad input of Approach 3, I counted 200,000 looks at entries instead of about 10^8.

#### Space complexity

**O(n + m)**: the entries, the lists, the levels, and a heap with at most 2m + 1 candidates.

## 5. Comparison table

n = number of cities, m = number of routes, k = number of parcels, S = number of circles that are repaired. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every plan | exponential in k | exponential in k and n | O(m + k · n), calls up to k · n deep |
| 2. Take any plan and repair it | O((k + S) · n · m), S is usually small | O((k + S) · n · m), S only bounded by the money that can be saved | O(n + m) |
| 3. Always the cheapest way | O(k · n · m), usually far less | O(k · n · m) | O(n + m) |
| 4. Dijkstra with adjusted costs | O(k · m log m) | O(k · m log m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every plan | Needs no theory | Hopeless from about 15 parcels on | As a reference for tests |
| 2. Take any plan and repair it | Shows why a plan is the cheapest; can improve an existing plan | The number of repairs depends on the costs | If you already have a plan and the costs have changed |
| 3. Always the cheapest way | Short; easy to explain; negative costs are no problem | Many passes for long ways | The answer in an interview |
| 4. Dijkstra with adjusted costs | Fast for large graphs and many parcels | Levels, lists and a heap: more places for mistakes | If n, m or k are ten times larger |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Begin with the picture of Example 2, because it shows why a parcel must be taken back. Then the program is Bellman-Ford in a loop.

**Is it optimal?** Not in theory: Approach 4 is faster, and research has found faster methods still. For these limits, the bound of 10^8 steps is rarely approached, and Approach 3 is enough.

**When another one is better in practice:** Approach 4, if the network is larger. Approach 2, if a good plan exists already and only a few costs have changed.

**Where to stop:** after Approach 3, with one sentence about Approach 4: "The distances of one round make all costs non-negative for the next one, so I could use Dijkstra." Write it only if you're asked to.

## 7. Interview script: code it and test it

### What I say while coding

> "Each route gets two entries, 2i and 2i + 1. `e ^ 1` is the partner. The backward entry starts with no room and has the negative cost."

> "I don't need lists of neighbours for Bellman-Ford. It goes through all entries anyway. The start of an entry is the end of its partner, `to[e ^ 1]`."

> "Before I add a cost to `dist[a]`, I check that a is reached. Otherwise I would add to the largest `int`, and with a positive cost it would overflow and look very cheap."

> "`units` starts with the parcels that are left, not with infinity. I must not send more than k."

> "I pay `units * dist[n]`. The negative steps are already in `dist[n]`."

### Testing out loud

**A normal case, Example 1:** round 1 finds 1, 3, 4 for 150 and sends 2 parcels. Round 2 finds 1, 2, 4 for 450 and sends 1. 300 + 450 = 750. It prints `750`. Correct.

**Example 2:** 3, then 9 with the step back from 3 to 2. It prints `12`. Correct.

**Too few places, Example 3:** round 1 sends one parcel for 5. In round 2, only the entry 2 → 1 has room, and city 2 is not reached. It prints `-1`, and not the 5 of the first parcel. Correct.

**City n cannot be reached, `3 2 1` / `1 2 5 5` / `3 2 5 5`:** the second route leads out of city 3. The first search reaches only 1 and 2. It prints `-1`. Correct.

**Exactly full, Example 2 with k = 3:** rounds with the costs 3, 9 and 20. It prints `32`. With k = 4, a fourth round finds no way, and it prints `-1`. Correct.

**Two routes between the same cities, `2 2 6` / `1 2 2 10` / `1 2 5 3`:** first 5 parcels for 3 each, then 1 parcel for 10. It prints `25`. Correct.

**Useless routes, `3 4 1` / `2 2 1 1` / `1 2 1 4` / `2 3 1 4` / `3 1 1 1`:** the route from 2 to itself makes nothing smaller, and the way back to 1 costs more than 0. The way is 1, 2, 3. It prints `8`. Correct.

**The largest total, a line of 499 routes with cost 1000 and 100 parcels:** one round sends all of them. It prints `49900000`. Correct.

**Official tests:** Approaches 2, 3 and 4 pass all 12 CSES tests stored with this site. Approach 1 solves the last two, which have 3 and 2 parcels. On the others it is far too slow or runs out of call stack.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Each parcel has its own way, places are shared, -1 |
| By hand | 4 min | Example 2: 23 against 12 |
| First idea | 3 min | All plans, and why that explodes |
| Taking back | 7 min | Two entries per route, negative cost |
| Cheapest way per round | 6 min | Which method, and why no negative circle appears |
| Code | 9 min | Reading, search, push |
| Test | 5 min | Example 2 with k = 2, 3 and 4 |
| Challenges and follow-ups | 7 min | Levels, printing the plan |

**Where the time should go:** into the step backwards. If you can explain "3 → 2 for −1" with parcels, the rest is a known shortest-path program.

**If you get stuck:**

1. Draw Example 2, write down the greedy plan and the right plan, and compare them route by route. The difference shows the step back.
2. If you don't trust the negative costs, use Bellman-Ford. It only needs that no circle is negative.
3. If you can't prove the cheapest-way rule, present Approach 2. "As long as a circle saves money, use it" is easy to defend, and it is right.

## 9. Interviewer challenges

### About the idea

#### There are negative costs. Why can't a way run around a circle for ever?

**What they are testing:** whether you know the condition under which shortest ways exist, and can show that it holds here.

**How to reason:** a negative cost is harmless, a negative circle is not. Where could such a circle come from?

**What I say:** "At the start all costs with room are positive. After I've pushed along a cheapest way, each entry costs at least the difference of the two distances, and the new backward entries cost exactly that. Around a circle, these differences add up to zero. So a circle can cost zero, but never less. Bellman-Ford ends in every round."

**Nuance:** this depends on pushing along a *cheapest* way. If I pushed the first parcel of Example 2 along the direct route for 20, the circle 4 → 1 → 2 → 3 → 4 with −20 + 3 = −17 would appear, and the next search would not end.

#### Is the total right after each round, or only at the end?

**What they are testing:** whether you see that the method solves more than one question.

**How to reason:** the invariant holds after every round. What does "no negative circle" say about the current plan?

**What I say:** "After each round, the plan is the cheapest one for the number of parcels sent so far. In Example 2, I get 3 for one parcel, 12 for two, and 32 for three. Also, the cost of the ways never goes down from round to round: 3, 9, 20."

**Nuance:** the costs of single parcels are not fixed, though. The first parcel pays 3 after round 1, and 6 after round 2.

### About the program

#### Why not run Dijkstra directly on the network with negative costs?

**What they are testing:** whether you know what Dijkstra relies on.

**How to reason:** Dijkstra finishes a city when it is taken from the heap. What if a later entry has a negative cost?

**What I say:** "The version that marks a city as finished can be wrong. A negative step can make a finished city cheaper. I tested it on `4 7 2` with the routes `2 4 1 1`, `3 2 1 6`, `1 3 1 5`, `3 4 1 6`, `1 3 1 2`, `3 2 1 2`, `1 2 1 6`. It gives 16, and the right answer is 15. With adjusted costs, no step is negative, and Dijkstra is right."

**Nuance:** a version that puts a city back into the heap whenever it gets cheaper still gives the right distances, since there is no negative circle. But then a city can be processed many times, and the good time bound is lost.

#### Your bound is 10^8 for a limit of one second. Is that safe?

**What they are testing:** whether you can judge a worst-case bound honestly.

**How to reason:** which inputs need all rounds *and* all passes? What does one step cost?

**What I say:** "The bound needs 100 rounds, each with 500 passes. In the official tests, the most is 100 rounds with 200 passes in total. I built an input that gets close to the bound, with a long line listed backwards, and it still finished in time on my computer. If it weren't enough, I'd switch to Approach 4, which needs 200,000 looks at entries there."

**Nuance:** a common middle way is Bellman-Ford with a queue: only cities whose distance has changed are looked at again. This is often faster, but its worst-case bound is the same.

## 10. Follow-up questions the interviewer might ask

**"Print the plan, not only the cost."**
The number of parcels on route i is `room[2 * i + 1]`, the places in the backward entry. To get a way for each parcel, walk from 1 along routes that carry parcels, and take one off each. [[cses-distinct-routes-ii|Distinct Routes II]] does this. O(m) for the plan, and O(k · n) more for the ways.

**"I have a budget. How many parcels can I send?"**
Run the same rounds, but stop when the next parcel does not fit in the budget. This is right because the plan is the cheapest after each round, and the cost per additional parcel never goes down. In a round, send at most (money left) / `dist[n]` parcels. The time stays O(F · n · m) for F parcels.

**"Some routes pay you for a parcel, so their cost is negative."**
Approach 3 still works if no circle of routes has a negative cost at the start. For Approach 4, the first levels must come from one Bellman-Ford run, because Dijkstra is not allowed at first. If there is a negative circle, use Approach 2, which removes it. The bounds per round stay the same.

**"There are several start cities, each with its own number of parcels."**
Add a new city 0 with a route to each start city: as many places as it has parcels, and cost 0. Then send from city 0. The same works for several goals. O(k · n · m) time, where k is the number of all parcels.

**"The first parcels on a route are cheap, and later ones cost more."**
Split the route into several with rising costs, for example 3 places for 10 and 4 places for 15. The cheapest way takes the cheap ones first by itself. If later parcels got *cheaper*, this would fail, because the program would use the later places first. The time grows with the number of parts.

**"Opening a route costs a fixed fee, no matter how many parcels use it."**
Then the cost of a plan is no longer a sum over single parcels, and none of the arguments with circles hold. This version is NP-hard in general, so no polynomial method is known. For small inputs, I would try which routes to open.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sending each parcel on the cheapest free way, for good.** Without backward entries, Example 2 gives `23` instead of `12`, and with k = 3 it gives `-1` instead of `32` (verified).
- **Taking a parcel back, but paying for it.** With `cost[e + 1] = cost[e]`, the program can change its plan, but it judges the change wrongly. Example 2 gives `14` (verified).
- **Printing the cost of a partial delivery.** If the ways run out, the answer is -1, whatever has been paid.
- **Thinking that k rounds are always needed.** One round sends as many parcels as fit. In Example 1, two rounds deliver three parcels.

### Implementation mistakes

> [!MISTAKE] Adding a cost to "not reached"
> Without the check `dist[a] != FAR`, the sum `Integer.MAX_VALUE + 1` becomes a very small negative number. In Example 2, the search then never ends (verified). Check first, or choose a "far" value that leaves space for the addition.

- **Not limiting the parcels by `left`.** In Example 1, round 2 then sends 5 parcels instead of 1, and the program prints `2550` (verified).
- **Forgetting `room[e] > 0`.** Then full routes are used again. In round 2 of Example 1, the search finds 1, 3, 4 once more and sends 0 parcels, and so on for ever (verified).
- **`level[v] = dist[v]` instead of `+=`** in Approach 4. The adjusted distance is only the change. Example 2 then gives `9` (verified).
- **Finding the partner by its cities.** Two routes can join the same cities. `e ^ 1` always finds the right one.

## 12. Pattern recognition

**The pattern:** minimum-cost flow. Send units through a network with limits, always on the cheapest way, where earlier decisions may be taken back.

**Signals in the problem statement:**

- Several equal things go from one place to another, and each connection has a limit *and* a price.
- "Cheapest way to do it k times", and the repetitions compete for the same places.
- Pairs are formed (people and tasks, rows and columns), each pair has a cost, and each side has a limit.
- A greedy choice fails in a small example, but a small change repairs it.
- The limits are small: a few hundred nodes and about a thousand edges.

**Related problems in this list:**

- [[cses-distinct-routes-ii|Distinct Routes II]]: the same method, every edge has one place and cost 1, and the ways must be printed.
- [[cses-task-assignment|Task Assignment]]: people and tasks as the two sides of the network.
- [[cses-grid-puzzle-ii|Grid Puzzle II]]: choose squares so that all row and column sums fit, with the largest value.
- [[cses-download-speed|Download Speed]]: only limits, no costs.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: only costs, no limits, one traveller.

**Takeaway:** let a step backwards undo an earlier decision and return its cost. Then "always the cheapest way" becomes right.

## 13. 60-second revision card

**Key insight:** a plan is the cheapest for its number of parcels exactly if no circle of changes has a negative cost. Pushing along a cheapest way never creates such a circle.

**Invariant:** after each round, every entry with room costs at least the difference of the distances of its two ends.

**Complexity:** O(k · n · m) time with Bellman-Ford, O(k · m log m) with Dijkstra and levels. O(n + m) space.

**Code skeleton:**

```java title="Parcel Delivery with Bellman-Ford rounds"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), left = read(in), total = 0;
        int[] to = new int[2 * m], room = new int[2 * m], cost = new int[2 * m];
        for (int e = 0; e < 2 * m; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            room[e] = read(in);
            cost[e] = read(in);
            cost[e + 1] = -cost[e];
        }
        int[] dist = new int[n + 1], via = new int[n + 1];
        while (left > 0) {
            Arrays.fill(dist, Integer.MAX_VALUE);
            dist[1] = 0;
            for (boolean changed = true; changed; ) {
                changed = false;
                for (int e = 0; e < 2 * m; e++) {
                    int a = to[e ^ 1], b = to[e];
                    if (room[e] == 0 || dist[a] == Integer.MAX_VALUE || dist[a] + cost[e] >= dist[b]) continue;
                    dist[b] = dist[a] + cost[e];
                    via[b] = e;
                    changed = true;
                }
            }
            if (dist[n] == Integer.MAX_VALUE) break;
            int units = left;
            for (int v = n; v != 1; v = to[via[v] ^ 1]) units = Math.min(units, room[via[v]]);
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]] -= units;
                room[via[v] ^ 1] += units;
            }
            left -= units;
            total += units * dist[n];
        }
        System.out.println(left > 0 ? -1 : total);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Backward entries: no room at first, negative cost.
- Check "not reached" before adding.
- Not more parcels than are left.
- -1 if the ways run out, even if some parcels are delivered.

**What to say in one breath:** "Each route gets a backward entry with the negative cost, so that parcels can be taken back. I start with an empty plan and always send as many parcels as fit on the cheapest way, found with Bellman-Ford because of the negative costs. No negative circle can appear, so the plan is the cheapest after each round. If there's no way before k parcels are sent, the answer is -1."
