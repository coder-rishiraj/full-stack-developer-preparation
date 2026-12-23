---
problemId: cses-flight-routes
title: Flight Routes
source: cses
sourceUrl: https://cses.fi/problemset/task/1196
difficulty: medium
patterns: [graphs, heap]
relatedLessons: [a8-dijkstra, a7-priority-queues, a8-bellman-ford, a7-top-k]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n cities and m one-way flights with prices. Look at all routes from city 1 to city n and sort them by total price. Print the prices of the first k. Two different routes with the same price both count, so the same number can be printed more than once. A route may visit a city several times.

**Example 1** (the CSES example)

- Input: `4 6 3`, then the flights `1 2 1`, `1 3 3`, `2 3 2`, `2 4 6`, `3 2 8`, `3 4 1`.
- Output: `4 4 7`
- Why: 1 → 3 → 4 costs 4, 1 → 2 → 3 → 4 costs 4, and 1 → 2 → 4 costs 7.

**Example 2** (an extra example)

- Input: `4 5 3`, then the flights `1 2 1`, `2 3 1`, `3 2 1`, `2 4 3`, `3 4 4`.
- Output: `4 6 6`
- Why: 1 → 2 → 4 costs 4. Then 1 → 2 → 3 → 4 costs 6, and so does 1 → 2 → 3 → 2 → 4, which visits city 2 twice.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 and 1 ≤ k ≤ 10.
- 1 ≤ a, b ≤ n and 1 ≤ c ≤ 10^9 for each flight.
- There are at least k different routes from city 1 to city n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. You probably know how to find the cheapest route. Think about where exactly that method throws the second-cheapest one away.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. List the routes of Example 2 in order of price until you have five of them. How did you make sure that you missed none?
3. Look at your list: in which cities did you arrive more than once, and for which prices?
4. Find a network in which your first idea looks at far too many routes.
5. Write the code and trace it on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose k is 3, and you already know three routes to city 7. Now you find a fourth one that is more expensive than all of them. Can this fourth one ever be a part of the answer?

> [!HINT] Hint 2: the kind of tool you need
> Look at started routes in order of their price, cheapest first. A priority queue does this. The queue holds routes and not cities, so a city may be in it many times.

> [!HINT] Hint 3: almost the whole plan
> Put (price 0, city 1) into the queue. Take out the cheapest entry. Count how often its city has come out. If it has already come out k times before, skip the entry. Otherwise add one new entry for each flight that leaves the city. Each time city n comes out, print the price. Stop after k prices.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `4 6 6` for Example 2, not `4 6 8`
- [ ] Two flights with the same cities and the same price give two routes
- [ ] It goes on after it has reached city n, because a route may come back
- [ ] I can explain why k routes per city are enough
- [ ] I know the largest number of entries in my queue

## 3. Interview script: understand the problem (≈4 min)

**Me:** I need the prices of the k cheapest routes, sorted. If two routes cost the same, do I print the price twice?

**Interviewer:** Yes. We count routes, not prices.

**Me:** And if there are two flights from 1 to 2 with the same price? Are these two routes?

**Interviewer:** Yes, the traveller can pick either flight.

**Me:** You said that cities may repeat. So in a network with a circle there are infinitely many routes. I can't list them all and sort. Can a route pass through city n and come back later?

**Interviewer:** Yes. The route has to end in n, but it may visit n before.

**Me:** Okay, so arriving in n is not the end of the search. Let me do the second example.

```mermaid title="Example 2: cities 2 and 3 form a circle"
flowchart LR
    1((1)) -->|1| 2((2))
    2 -->|1| 3((3))
    3 -->|1| 2
    2 -->|3| 4((4))
    3 -->|4| 4
```

| Route | Price |
|---|---|
| 1 → 2 → 4 | 1 + 3 = 4 |
| 1 → 2 → 3 → 4 | 1 + 1 + 4 = 6 |
| 1 → 2 → 3 → 2 → 4 | 1 + 1 + 1 + 3 = 6 |
| 1 → 2 → 3 → 2 → 3 → 4 | 1 + 1 + 1 + 1 + 4 = 8 |
| 1 → 2 → 3 → 2 → 3 → 2 → 4 | 8 |

**Me:** Each round through the circle costs 2 more. For k = 3 the answer is 4, 6, 6. The third route uses the circle, so I really need repeated cities.

**Interviewer:** Right. And k is at most 10.

**Me:** That is a strong hint that something may happen k times per city.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | One search is fine, and even ten times the work is. |
| 1 ≤ k ≤ 10 | Work in the order of k · m, about 2 · 10^6, is planned for. |
| 1 ≤ c ≤ 10^9 | Every flight makes a route more expensive. So the routes can be handled in order of price. |
| Cities may repeat | I must not mark a city as finished at the first visit. |
| At least k routes exist | The queue never runs empty before I have k answers. |
| Time limit 1 s | Fast reading: `BufferedReader` with `StringTokenizer`. |

**How large can a price get?** If no circle can be used on the way to n, each route has at most n − 1 flights and costs less than 10^14. If a circle can be used, take a way to it, i rounds, and a way to n, for i = 0 to k − 1. That gives k routes. The two ways cost less than 10^14 each, and a round at most 10^14. So the k-th price is below 2 · 10^14 + 9 · 10^14 = 1.1 · 10^15. I need `long`.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal prices of different routes are printed separately | I must not remove duplicates. |
| Two flights with the same data are two flights | I go through the list of flights, not through a set of neighbours. |
| A route may pass through n | City n gets no special treatment, except that I print its prices. |

The official tests agree with this. In one of them two flights `1 2 1` give the prices 1 and 1. In another one, a program that never leaves city n again prints `4 23 29` instead of `4 22 23`.

### My assumptions

| Assumption | Why I state it |
|---|---|
| There can be flights from a city to itself | The statement allows a = b. Such a flight is a circle with one flight. |

### Edge cases I will keep in mind

- One flight, k = 1: `2 1 1` / `1 2 5`.
- Several flights between two cities: `2 3 3` / `1 2 1` / `1 2 1` / `1 2 2`.
- The only circle goes through city n: `2 2 3` / `1 2 3` / `2 1 4`.
- A flight from city n to itself: `2 2 4` / `1 2 3` / `2 2 1`.
- A flight from city 1 to itself: `2 2 3` / `1 1 2` / `1 2 5`.
- A cheap circle that doesn't lead to n: `4 5 1` / `1 2 1` / `2 3 1` / `3 2 1` / `3 2 1` / `1 4 30`.

## 4. Think out loud: from first idea to best solution

> "There can be infinitely many routes, so I need an order in which I look at them. The order by price is natural: then the first k arrivals in n are the answer. That is correct, but it can look at a huge number of routes. The way out is a small observation about each city: only its k cheapest routes matter. I first use it in a slow, safe way, and then in the right order."

### Approach 1: Look at all routes in order of price (too slow)

#### What I say out loud

> "I keep a heap of started routes. For each one I store the price and the city where it ends at the moment. I take the cheapest one out. If it ends in n, I have found the next answer. Then I extend it by every flight that leaves its city, and put the longer routes back. Longer routes are more expensive, so nothing that I add later can be cheaper than what I took."

#### Intuition

This is like Dijkstra's algorithm ([[a8-dijkstra|lesson]], [[cses-shortest-routes-i|Shortest Routes I]]), but without the rule that a city is finished after its first visit. An entry in the heap stands for a route, not for a city. So different routes to the same city live next to each other.

```text
Example 2, the routes as a tree. Number = price

1:0
 +- 2:1
     +- 3:2
     |   +- 2:3
     |   |   +- 3:4
     |   |   |   +- 2:5 ...
     |   |   |   +- 4:8
     |   |   +- 4:6     <- third answer
     |   +- 4:6         <- second answer
     +- 4:4             <- first answer
```

The tree never ends, because of the circle. But the prices grow along each branch, so the search only opens the part with small prices.

#### Algorithm

1. Put (0, city 1) into a heap that is ordered by price.
2. Take the cheapest entry. If its city is n, print its price and count it.
3. For each flight that leaves this city, add (price + flight, next city).
4. Repeat until k prices are printed.

#### Why it is correct

- **Every route appears once.** Each route has exactly one beginning that is one flight shorter. It is added when this beginning is taken out, once for this flight.
- **The order is right.** Every flight costs at least 1. So everything that is added after an entry was taken out costs more than this entry. The prices come out in increasing order, and the first k arrivals in n are the k cheapest routes.
- **It ends.** There are only finitely many routes below a given price, because each flight costs at least 1.

#### Dry run

Example 2 with k = 3. An entry `4: 3` is a route to city 3 for price 4.

| Taken out | Added | Heap after | Printed so far |
|---|---|---|---|
| 0: 1 | 1: 2 | 1: 2 | |
| 1: 2 | 2: 3, 4: 4 | 2: 3, 4: 4 | |
| 2: 3 | 3: 2, 6: 4 | 3: 2, 4: 4, 6: 4 | |
| 3: 2 | 4: 3, 6: 4 | 4: 3, 4: 4, 6: 4, 6: 4 | |
| 4: 4 | | 4: 3, 6: 4, 6: 4 | 4 |
| 4: 3 | 5: 2, 8: 4 | 5: 2, 6: 4, 6: 4, 8: 4 | 4 |
| 5: 2 | 6: 3, 8: 4 | 6: 3, 6: 4, 6: 4, 8: 4, 8: 4 | 4 |
| 6: 4 | | 6: 3, 6: 4, 8: 4, 8: 4 | 4 6 |
| 6: 3 | 7: 2, 10: 4 | 6: 4, 7: 2, 8: 4, 8: 4, 10: 4 | 4 6 |
| 6: 4 | | 7: 2, 8: 4, 8: 4, 10: 4 | 4 6 6 |

It prints `4 6 6`. Entries with the same price may come out in another order. That doesn't change the printed prices.

#### Java code

```java title="Approach 1: all routes in order of price (only for small networks)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        System.out.println(listRoutes(n, k, next));
    }

    /** Takes routes from the heap, cheapest first, until k of them have ended in city n. */
    static String listRoutes(int n, int k, List<List<int[]>> next) {
        // Every entry {price, city} stands for one route that starts in city 1 and ends in this city.
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        StringBuilder out = new StringBuilder();
        int found = 0;
        while (found < k) {
            long[] route = heap.remove();                // the cheapest route not looked at yet
            int u = (int) route[1];
            if (u == n) {
                out.append(route[0]).append(' ');
                found++;
            }
            for (int[] flight : next.get(u)) {
                heap.add(new long[] {route[0] + flight[1], flight[0]});
            }
        }
        return out.toString();
    }
}
```

#### Time complexity

**Exponential in n in the worst case.** Take a chain of cities where each city has two flights of price 1 to the next one. The number of routes doubles with each city. I counted the entries taken out for k = 1: 16 for n = 5, 512 for n = 10, 16,384 for n = 15 and 524,288 for n = 20. That is 2^(n − 1). For n = 100 this would never finish.

#### Space complexity

**Exponential as well.** The heap holds all routes that were started and not taken out. In the same chain it had up to 524,288 entries for n = 20.

#### The bridge to the next approach

> "In the double chain, thousands of routes to the same city wait in the heap. How many of them can ever matter? Say k is 3, and I know three routes to city u for 10, 11 and 12. A fourth route costs 15. Whatever the traveller does after u, they can do the same after the other three, and it's cheaper each time. So there are already three better complete routes for every one that starts with the 15. I can forget it. For each city, k prices are enough."

### Approach 2: Keep k prices per city and repeat rounds (too slow)

#### What I say out loud

> "For each city I keep a sorted list of at most k prices. First I only allow routes without any flight, then with at most one, at most two, and so on. One round computes the new lists from the old ones: for each flight a → b, every price in the list of a plus the flight is a candidate for b. I keep the k best. When a round changes nothing, I'm done."

#### Intuition

The k best routes to b come from the k best routes to its predecessors. If all predecessors have their lists, b only has to merge them.

I don't know the right order yet, so I repeat the step for all cities. This is the idea of the [[a8-bellman-ford|Bellman-Ford algorithm]], with lists instead of single prices.

```text
Example 2, k = 3: lists after each round (at most r flights)

round   city 1   city 2    city 3    city 4
  1     0        1
  2     0        1         2         4
  3     0        1 3       2         4 6
  4     0        1 3       2 4       4 6 6
  5     0        1 3 5     2 4       4 6 6
  6     0        1 3 5     2 4 6     4 6 6
  7     0        1 3 5     2 4 6     4 6 6    <- no change: stop
```

Notice that city 4 has its final list after round 4, but the program can't know that. The lists of 2 and 3 are still changing.

#### Algorithm

1. Start with the empty lists, except 0 for city 1.
2. Round: build **new** lists. City 1 gets the 0 again, for the route without flights. For each flight a → b and each price p in the old list of a, insert p + c into the new list of b. Only the k smallest stay.
3. If the new lists equal the old ones, stop. Otherwise repeat with the new ones.
4. Print the list of city n.

The new lists must start empty. If I inserted into the old ones, the same route would be counted again in each round.

#### Why it is correct

- **After round r,** each list has the prices of the k cheapest routes with at most r flights. For r = 0 this is true. A route with 1 to r flights is a route with at most r − 1 flights plus one more, so round r builds all candidates.
- **Dropping is safe,** as explained in the bridge: if a route to a has k others that are not more expensive, then so has each longer route that begins with it, with the same rest.
- **Stopping is safe:** the next round would compute the same from the same lists, and so would all later ones.
- **It stops:** longer and longer routes become more expensive, so at some point they can't enter any list.

#### Dry run

Example 2, round 4 in detail. The old lists are 1: `0`, 2: `1 3`, 3: `2`, 4: `4 6`.

| Flight | Old list of a | Inserted into b | New list of b |
|---|---|---|---|
| 1 → 2 (1) | 0 | 1 | 1 |
| 2 → 3 (1) | 1 3 | 2, 4 | 2 4 |
| 3 → 2 (1) | 2 | 3 | 1 3 |
| 2 → 4 (3) | 1 3 | 4, 6 | 4 6 |
| 3 → 4 (4) | 2 | 6 | 4 6 6 |

The two sixes are different routes: one comes from city 2 and one from city 3. After round 7 the program prints `4 6 6`.

#### Java code

```java title="Approach 2: k prices per city, repeated rounds (only for small networks)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long NONE = Long.MAX_VALUE / 4;         // "there is no such route yet"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[][] flights = new int[m][];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            flights[i] = new int[] {a, b, Integer.parseInt(st.nextToken())};
        }

        // best[v]: the k cheapest routes to v with at most r flights, sorted; r grows by one per round
        long[][] best = emptyLists(n, k);
        while (true) {
            long[][] better = emptyLists(n, k);          // from nothing, so no route is counted twice
            for (int[] f : flights) {
                for (long price : best[f[0]]) {
                    if (price != NONE) insert(better[f[1]], price + f[2]);
                }
            }
            if (same(best, better)) break;
            best = better;
        }

        StringBuilder out = new StringBuilder();
        for (long price : best[n]) out.append(price).append(' ');
        System.out.println(out);
    }

    /** Lists without any route, except the route without flights that stays in city 1. */
    static long[][] emptyLists(int n, int k) {
        long[][] lists = new long[n + 1][k];
        for (long[] list : lists) Arrays.fill(list, NONE);
        lists[1][0] = 0;
        return lists;
    }

    /** Whether every city has the same list in both tables. */
    static boolean same(long[][] a, long[][] b) {
        for (int v = 0; v < a.length; v++) {
            if (!Arrays.equals(a[v], b[v])) return false;
        }
        return true;
    }

    /** Puts the price at its place in the sorted list. The largest one falls out at the end. */
    static void insert(long[] list, long price) {
        int i = list.length - 1;
        if (price >= list[i]) return;
        for (; i > 0 && list[i - 1] > price; i--) list[i] = list[i - 1];
        list[i] = price;
    }
}
```

#### Time complexity

**O(R · (m · k² + n · k))**, where R is the number of rounds. In one round each flight passes on up to k prices, and an insertion moves at most k numbers.

R is one more than the number of flights in the longest route that is needed in some list. That can be a lot. A chain of 300 cities needed 300 rounds. In a circle of 100 cities with k = 10 it was 1,000 rounds, because the tenth route goes around nine times. In general R can grow to about n · k. For n = 10^5 even n rounds with 2 · 10^5 flights each are 2 · 10^10 looks at a flight, which is far too slow.

#### Space complexity

**O(n · k + m)**: two sets of lists with n · k numbers, and the flights.

#### The bridge to the next approach

> "The lists are small now. The waste is somewhere else: in each round every flight passes on all prices again, although most of them haven't changed. A price should be passed on once, at the moment when it's certain that it belongs to the final list.
>
> When is that certain? Approach 1 had the answer: take the routes in order of price. Then the first k routes that come out for a city are its k cheapest ones. So I combine them: the heap for the order, and the limit of k per city."

### Approach 3: Every city leaves the heap at most k times (recommended)

#### What I say out loud

> "I take the search from Approach 1 and add one counter per city: how many routes to this city have come out of the heap? They come out in order of price, so the first k are the k cheapest. If a city comes out for the (k + 1)-th time, I skip the entry and don't extend it. Each time city n comes out, I print the price. For k = 1 this is Dijkstra's algorithm."

#### Intuition

In Dijkstra's algorithm, a city is finished after it has come out once. Here every city has k tickets. Each time it comes out, it uses one. Without a ticket, the entry is thrown away.

```mermaid title="What happens to an entry that comes out of the heap"
flowchart TD
    A["take the cheapest entry (price, u)"] --> B{"has u come out k times before?"}
    B -->|yes| C["skip it"]
    B -->|no| D["count it: taken[u] + 1"]
    D --> E["if u is city n: print the price"]
    E --> F["add (price + c, v) for every flight u to v"]
    C --> A
    F --> A
```

Notice that city n follows the same path as all others. Its flights are used too.

#### Algorithm

1. Put (0, city 1) into the heap. `taken[v] = 0` for all cities.
2. While `taken[n] < k`: take out the cheapest entry (price, u).
3. If `taken[u]` is k, skip it. Otherwise add 1 to `taken[u]`.
4. If u is n, print the price.
5. For each flight u → v with price c, add (price + c, v).

#### Why it is correct

**Claim:** the i-th time that a city u comes out (i ≤ k), its price is the i-th smallest price of all routes to u.

- Prices come out in increasing order, as in Approach 1, because each flight costs at least 1. Each entry is a real route, and no route appears twice. So a wrong result is only possible if a cheap route is missing.
- Can a route R to u be missing? Look at the first city p on R where the program skipped the beginning of R, so that it was never extended. At that moment p had come out k times already, with prices that are not higher.
- Each of these k routes to p can be completed with the rest of R. That gives k different routes to u, and none costs more than R.
- So R isn't needed: there are k routes to u which are at least as good. If one of those is skipped too, somewhere later on the way, repeat the argument with that one. The place of the skip moves closer to u each time, so this ends.

For u = n the claim says that the program prints the right prices.

**The 25-second version to say to the interviewer:**

> "The heap gives me routes in order of price. If a route to some city is only the (k + 1)-th cheapest there, then any trip that starts with it has k rivals: the same trip with a cheaper beginning. So I can drop it. That limits each city to k extensions and each flight to k heap entries. With k = 1 it is exactly Dijkstra's algorithm."

#### Dry run

Example 2 with k = 3. `taken` is shown for the cities 1, 2, 3, 4.

| Taken out | `taken` after | Added | Printed so far |
|---|---|---|---|
| 0: 1 | 1 0 0 0 | 1: 2 | |
| 1: 2 | 1 1 0 0 | 2: 3, 4: 4 | |
| 2: 3 | 1 1 1 0 | 3: 2, 6: 4 | |
| 3: 2 | 1 2 1 0 | 4: 3, 6: 4 | |
| 4: 4 | 1 2 1 1 | | 4 |
| 4: 3 | 1 2 2 1 | 5: 2, 8: 4 | 4 |
| 5: 2 | 1 3 2 1 | 6: 3, 8: 4 | 4 |
| 6: 4 | 1 3 2 2 | | 4 6 |
| 6: 3 | 1 3 3 2 | 7: 2, 10: 4 | 4 6 |
| 6: 4 | 1 3 3 3 | | 4 6 6 |

It prints `4 6 6`. The steps are the same as in Approach 1, because no city came out a fourth time. The next entry would have been 7: 2, and city 2 has used its three tickets. In the double chain the difference is large: for n = 20 and k = 1, this program takes out 38 entries instead of 524,288.

#### Java code

```java title="Approach 3: every city leaves the heap at most k times (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        // Every entry {price, city} stands for one route that starts in city 1 and ends in this city.
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        int[] taken = new int[n + 1];                    // how many routes to this city came out already
        StringBuilder out = new StringBuilder();
        while (taken[n] < k) {
            long[] route = heap.remove();
            int u = (int) route[1];
            if (taken[u] == k) continue;                 // k cheaper routes to u are enough
            taken[u]++;
            if (u == n) out.append(route[0]).append(' ');
            for (int[] flight : next.get(u)) {
                heap.add(new long[] {route[0] + flight[1], flight[0]});
            }
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(k · (n + m) · log(k · m)).** Each city is extended at most k times. So each flight adds at most k entries, and the heap gets at most k · m + 1 entries in total. Each one is added once and taken out at most once, for O(log(k · m)).

In numbers: up to 2 · 10^6 entries, each going in and out through up to 21 levels. That is on the order of 10^8 simple steps, by a rough guide about a second in the very worst case. Most steps in a heap end earlier than that. It is the reason why I don't want to waste entries, and why reading the input must be fast.

#### Space complexity

**O(n + k · m)**. In the worst case the heap could hold up to k · m entries at the same time. An entry is an array of two `long` values, which takes about 32 bytes with its header on a typical JVM, plus a reference. So 2 · 10^6 entries are below 100 MB, and the limit is 512 MB. In my tests the heap was much smaller: on a chain with 10^5 cities and doubled flights, 1,999,931 entries were added over time, but never more than 30 were in the heap together.

#### The bridge to the alternative

> "Many entries are added only to be skipped later. Could I see earlier that they're useless? If I already know k offers for a city that are at least as cheap as the new one, the new one will never be needed. This doesn't change the worst case, but it can save many entries."

### Alternative: Refuse offers that come too late

#### What I say out loud

> "I also keep the k best offers for every city in a small sorted array, as in Approach 2. Before I add an entry to the heap, I check this array. If it's full and the new price is not smaller than the last one, I refuse the entry."

#### Intuition

In Approach 3 a city decides when an entry comes out. Here it also looks at the entry when it wants to go in. The list has k places. A new price either takes a place, and the most expensive one falls out, or it is sent away.

```text
Example 2, k = 3: offers for city 4

offer 4  ->  4          accepted
offer 6  ->  4 6        accepted
offer 6  ->  4 6 6      accepted (another route, same price)
offer 8  ->  4 6 6      refused: three offers are at least as good
```

#### Algorithm

1. As Approach 3, with an array `offers[v]` of k prices for each city. Unused places hold the largest `long`. `offers[1]` starts with 0.
2. Before adding (price, v): if `price >= offers[v][k - 1]`, refuse. Otherwise insert it at its sorted place and add the entry to the heap.
3. The counter `taken` stays. An accepted offer can be pushed out of the array later, but its entry is still in the heap.

#### Why it is correct

When a price is refused, there are k offers for v that are not higher. They stand for k different routes to v. By the argument of Approach 3, the new route isn't needed. Prices that fell out of the array have k smaller or equal ones in the heap or taken out already. So they come out after those, when `taken[v]` is k, or they have the same price as one of them, and then it doesn't matter which of the two is used.

#### Dry run

Example 2 with k = 3, only the offers:

| Taken out | Offers | Array of the city after | Added? |
|---|---|---|---|
| 0: 1 | city 2 for 1 | 1 | yes |
| 1: 2 | city 3 for 2 | 2 | yes |
| | city 4 for 4 | 4 | yes |
| 2: 3 | city 2 for 3 | 1 3 | yes |
| | city 4 for 6 | 4 6 | yes |
| 3: 2 | city 3 for 4 | 2 4 | yes |
| | city 4 for 6 | 4 6 6 | yes |
| 4: 4 | none | | prints 4 |
| 4: 3 | city 2 for 5 | 1 3 5 | yes |
| | city 4 for 8 | 4 6 6 | no |
| 5: 2 | city 3 for 6 | 2 4 6 | yes |
| | city 4 for 8 | 4 6 6 | no |
| 6: 4 | none | | prints 6 |
| 6: 3 | city 2 for 7 | 1 3 5 | no |
| | city 4 for 10 | 4 6 6 | no |
| 6: 4 | none | | prints 6 |

It prints `4 6 6`. 10 entries were added, with the first one, instead of 14.

#### Java code

```java title="Alternative: refuse offers that come too late"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        long[][] offers = new long[n + 1][k];            // the k cheapest routes seen for each city, sorted
        for (long[] list : offers) Arrays.fill(list, Long.MAX_VALUE);
        offers[1][0] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        int[] taken = new int[n + 1];
        StringBuilder out = new StringBuilder();
        while (taken[n] < k) {
            long[] route = heap.remove();
            int u = (int) route[1];
            if (taken[u] == k) continue;
            taken[u]++;
            if (u == n) out.append(route[0]).append(' ');
            for (int[] flight : next.get(u)) {
                long price = route[0] + flight[1];
                if (accept(offers[flight[0]], price)) heap.add(new long[] {price, flight[0]});
            }
        }
        System.out.println(out);
    }

    /** Puts the price into the sorted list, or says no if the list has only prices as good as this one. */
    static boolean accept(long[] list, long price) {
        int i = list.length - 1;
        if (price >= list[i]) return false;
        for (; i > 0 && list[i - 1] > price; i--) list[i] = list[i - 1];
        list[i] = price;
        return true;
    }
}
```

#### Time complexity

**O(k · (n + m) · log(k · m) + k² · m)** in the worst case. The second part is the insertion into the small arrays: at most k · m offers, and each moves at most k numbers. The number of heap entries is still limited only by k · m + 1, but it is often smaller. In my network with 40,000 cities and five flights per city, 400,008 entries were added instead of 1,999,681. On the doubled chain it was 999,975 instead of 1,999,931.

#### Space complexity

**O(n · k + k · m)**: the arrays have n · k numbers, 8 MB for the largest input. The heap has the same worst-case limit as before.

## 5. Comparison table

n = cities, m = flights, k = wanted routes, R = rounds of Approach 2 (up to about n · k). Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All routes in order of price | exponential on some networks | exponential, 2^(n − 1) entries on a double chain | exponential |
| 2. Rounds with k prices per city | O(R · (m · k² + n · k)) | O(R · (m · k² + n · k)) | O(n · k + m) |
| 3. At most k times per city | O(k · (n + m) · log(k · m)) | O(k · (n + m) · log(k · m)) | O(n + k · m) |
| Alternative: refuse late offers | O(k · (n + m) · log(k · m) + k² · m) | O(k · (n + m) · log(k · m) + k² · m) | O(n · k + k · m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All routes in order of price | Shortest code; correct by a short argument | Explodes when many routes lead to the same cities | Tiny networks, or as a first step to say out loud |
| 2. Rounds with k prices per city | No heap; shows that k prices are enough | Repeats all work in each round | As an independent check of the fast program |
| 3. At most k times per city | One counter more than Approach 1 | Up to k · m entries in the heap | The answer |
| Alternative: refuse late offers | Often far fewer heap entries | A second data structure; more to explain | When memory or time is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is a few lines, and the only difficult part is the sentence that explains why k times is enough.

**Is it optimal?** Not in theory. There is an algorithm by David Eppstein that finds the k shortest routes with repeated cities in about O(m + n log n + k) time, after which the prices still have to be sorted. It needs a complicated structure of linked heaps. For k ≤ 10 nobody expects it. A program must look at essentially every flight in the worst case, so Ω(n + m) is a lower bound, and we are a factor of k and a logarithm away from it.

**When another one is better in practice:** the alternative, if profiling shows that the heap is the problem.

**Where to stop:** when Approach 3 gives `4 6 6` for Example 2 and you have said how large the heap can get.

## 7. Interview script: code it and test it

### What I say while coding

> "One entry is one route. There is no array of best prices, and therefore no check for outdated entries. The counter `taken` takes over this job."

> "I check the counter when an entry comes out, not when it goes in. The first k entries that go in are not always the cheapest."

> "I print the price when n comes out, and then I still go through the flights of n. A route may pass through n and come back."

> "The loop runs until n has come out k times. The statement promises k routes, so the heap can't be empty before."

> "Prices are `long`, because the tenth route can cost about 10^15."

### Testing out loud

**Example 1 (normal case):** the entries for city 3 come out twice for 3, once from 1 → 3 and once from 1 → 2 → 3. Each adds city 4 for 4. Then 7 comes out for 1 → 2 → 4. Prints `4 4 7`. Correct.

**One flight:** `2 1 1` / `1 2 5`. Takes 0: 1, then 5: 2. Prints `5`. Correct.

**Several flights between two cities:** `2 3 3` / `1 2 1` / `1 2 1` / `1 2 2`. City 1 adds three entries for city 2. Prints `1 1 2`. Correct.

**A circle through n:** `2 2 3` / `1 2 3` / `2 1 4`. The entries are 0: 1, 3: 2, 7: 1, 10: 2, 14: 1, 17: 2. Prints `3 10 17`. Correct.

**A flight from n to itself:** `2 2 4` / `1 2 3` / `2 2 1`. City 2 comes out for 3, 4, 5 and 6. Prints `3 4 5 6`. Correct.

**A flight from city 1 to itself:** `2 2 3` / `1 1 2` / `1 2 5`. City 1 comes out for 0, 2 and 4, and each time adds city 2: for 5, 7 and 9. Its fourth entry, for 6, is skipped. Prints `5 7 9`. Correct.

**A cheap circle that doesn't lead to n:** `4 5 1` / `1 2 1` / `2 3 1` / `3 2 1` / `3 2 1` / `1 4 30`. With k = 1, city 2 comes out for 1 and city 3 for 2. City 3 adds two entries for city 2, for 3 each, and both are skipped. Then 30: 4 comes out. Prints `30`. Approach 1 would double the number of routes in this circle again and again until it reaches the price 30.

**Official tests:** all programs on this page print the expected output for the 6 CSES tests stored with this site. These are small. My largest tests for Approach 3 and the alternative have 10^5 cities, 199,998 flights and k = 10.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Equal prices, repeated cities, passing through n |
| Routes in a heap | 5 min | Why prices come out in order, and where it explodes |
| The key observation | 7 min | k routes per city are enough, with the exchange argument |
| Code | 9 min | Reading, the loop with the counter |
| Trace | 6 min | Example 2, and a circle through n |
| Complexity | 4 min | k · m entries, memory |
| Challenges and follow-ups | 10 min | Routes without repeated cities, larger k |

**Where the time should go:** into the exchange argument. The code is shorter than that of the usual shortest-route program.

**If you get stuck:**

1. Solve k = 1 with a counter instead of an array of best prices. Then ask what happens if the counter may go to 2.
2. If you are not sure that k times is enough, take a city with k cheap routes and one expensive one, and draw a rest of the trip.
3. If your output has the wrong duplicates, print every entry that comes out together with its city.

## 9. Interviewer challenges

### About the idea

#### Why is it enough to extend each city k times?

**What they are testing:** the heart of the solution.

**How to reason:** exchange the beginning of a route and keep its end.

**What I say:** "Take a route that is only number k + 1 in city u. There are k cheaper or equally cheap ways to u. I can put the same rest behind each of them. That makes k complete routes that are at least as good. So the k best prices can be reached without this route."

**Nuance:** the k complete routes are different because their beginnings are different. And the argument needs that cities may repeat. The rest could visit a city that is also in the new beginning.

#### What if routes must not repeat a city?

**What they are testing:** whether you see that the exchange argument breaks.

**How to reason:** the cheaper beginning may use a city that the rest needs as well. Then the exchange gives a forbidden route.

**What I say:** "Then this solution is wrong. In Example 2 it would count 1, 2, 3, 2, 4, which visits city 2 twice. The standard method is Yen's algorithm. It takes the best route, and for each city on it, it searches for the best way to leave the route there, with some flights blocked. It needs about k · n shortest-route searches."

**Nuance:** for large n this is much slower. It's one of the cases where the stricter task is much harder.

#### Why does the prices' order never go down?

**What they are testing:** whether you know which property of the input you use.

**How to reason:** compare an entry with the ones it adds.

**What I say:** "Each entry adds entries that cost at least 1 more. So when the smallest one is taken, everything in the heap and everything that comes later is at least as large. With negative prices this would fail, and with a circle of negative total price there would be no cheapest route at all."

**Nuance:** flights for 0 would still be fine for the order. A circle that costs 0 would give infinitely many routes with the same price, but the counter per city keeps the program finite.

### About the details

#### How much memory does the heap need?

**What they are testing:** an honest estimate, not only a formula.

**How to reason:** count how often each flight can add an entry.

**What I say:** "Each flight adds an entry only when its start city is extended, so at most k times. That's 2 million entries over the whole run. If all of them were in the heap together, it would be somewhere below 100 megabytes. Usually many have left before the others come. If it was a problem, I'd refuse offers that already have k better ones."

**Nuance:** you could also store prices and cities in two plain arrays with your own heap. It saves the objects, but costs time in an interview.

## 10. Follow-up questions the interviewer might ask

**"Print the routes, not only the prices."**
Let each entry remember the entry it was extended from. When n comes out, follow these links back to city 1. The entries must then stay in memory: O(k · m) space, plus the length of the printed routes.

**"Only the k-th different price counts."**
Keep different prices per city: skip an entry if its city came out with the same price before. Prices come out in order, so comparing with the last price of the city is enough. Each city is then extended at most k times, for different prices. Same complexity. The guarantee must then promise k different prices.

**"I ask for the k cheapest routes from 1 to every city."**
Run the loop until the heap is empty, and store all prices that come out. Every city gets up to k prices. Same time, and O(n · k) more space for the answers.

**"k can be 10^5, but n and m are small."**
The bound k · m becomes large. Then an algorithm like Eppstein's is worth it, because its cost for each further route is almost constant.

**"Each route may have at most L flights."**
The price is no longer enough to compare two routes to the same city: one can be cheaper and longer. Use pairs (city, number of flights) as vertices, as in [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]. Every pair may come out k times: O(k · L · m · log(k · L · m)) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Removing equal prices.** A program that skips a second arrival with the same price prints `4 7 14` for Example 1 and `4 6 8` for Example 2 (verified).
- **Stopping at city n.** If the flights out of n are not used, routes that pass through n are lost. For `2 2 3` / `1 2 3` / `2 1 4` the heap gets empty after the first answer, and Java throws a `NoSuchElementException` (verified).
- **Running a normal search k times and removing the best route in between.** It isn't clear what to remove: a flight of the best route can also belong to the second-best one.

### Implementation mistakes

> [!MISTAKE] Counting when an entry goes into the heap
> If only the first k entries for a city are allowed in, an expensive early offer can take the place of a cheap late one. For `3 3 1` / `1 3 10` / `1 2 1` / `2 3 1` such a program prints `10` instead of `2` (verified). Both examples of this page still come out right, so they don't show the bug.

- **Updating the lists of Approach 2 in place.** The same route is then inserted again in every round. Both examples print `4 4 4` (verified).
- **`int` for the prices.** The tenth price can be close to 10^15.
- **Keeping the check `price > best[u]` from Dijkstra's algorithm.** It throws away exactly the second and third route that this task asks for.

## 12. Pattern recognition

**The pattern:** the k best paths instead of the best one. Let every vertex be finished k times instead of once.

**Signals in the problem statement:**

- "The k shortest", "the second cheapest", with a small k.
- Vertices may be visited again.
- Equal values are counted separately.
- All weights are positive.

**Related problems in this list:**

- [[cses-shortest-routes-i|Shortest Routes I]]: the case k = 1, for all cities.
- [[cses-flight-discount|Flight Discount]]: two prices per city, for two different situations.
- [[cses-investigation|Investigation]]: how many routes have the best price, without listing them.
- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: keeping only the k best values, without a network.

**Takeaway:** if two beginnings can be followed by the same rest, only the k best beginnings matter.

## 13. 60-second revision card

**Key insight:** a route that is only number k + 1 at some city has k better rivals with the same rest. So every city needs to be extended at most k times.

**Invariant:** the i-th time a city comes out of the heap, it comes with its i-th smallest price.

**Complexity:** O(k · (n + m) · log(k · m)) time. Up to k · m + 1 heap entries.

**Code skeleton:**

```java title="Flight Routes with a counter per city"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        int[] taken = new int[n + 1];
        StringBuilder out = new StringBuilder();
        while (taken[n] < k) {
            long[] route = heap.remove();
            int u = (int) route[1];
            if (taken[u] == k) continue;
            taken[u]++;
            if (u == n) out.append(route[0]).append(' ');
            for (int[] flight : next.get(u)) {
                heap.add(new long[] {route[0] + flight[1], flight[0]});
            }
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- Count when an entry comes out, not when it goes in.
- City n is extended like every other city.
- Equal prices are printed separately.
- `long` for prices.

**What to say in one breath:** "I keep started routes in a heap, ordered by price. Each city may come out k times. The first k times are its k cheapest routes, and later ones can't be needed, because the same rest of the trip fits behind the k better ones. Whenever city n comes out I print the price. At most k entries per flight, so O(k m log(k m))."
