---
problemId: cses-investigation
title: Investigation
source: cses
sourceUrl: https://cses.fi/problemset/task/1202
difficulty: medium
patterns: [graphs, heap, dynamic-programming]
relatedLessons: [a8-dijkstra, a8-topological-sorting, a7-priority-queues, a11-1d-dp]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n cities and m one-way flights with prices. You travel from city 1 to city n, and only the routes with the lowest total price are interesting. Answer four questions about them:

1. What is the lowest price?
2. How many different routes have this price? Print the number modulo 10^9 + 7.
3. What is the smallest number of flights on such a route?
4. What is the largest number of flights on such a route?

**Example 1** (the CSES example)

- Input: `4 5`, then the flights `1 4 5`, `1 2 4`, `2 4 5`, `1 3 2`, `3 4 3`.
- Output: `5 2 1 2`
- Why: the direct flight costs 5, and 1 → 3 → 4 costs 2 + 3 = 5. That makes two routes, one with 1 flight and one with 2.

**Example 2** (an extra example)

- Input: `5 7`, then the flights `1 2 2`, `1 3 5`, `2 3 2`, `2 4 3`, `3 4 1`, `3 5 3`, `4 5 2`.
- Output: `7 3 3 4`
- Why: the routes 1 → 2 → 3 → 5, 1 → 2 → 4 → 5 and 1 → 2 → 3 → 4 → 5 all cost 7. Two of them have 3 flights and one has 4. The routes that begin with 1 → 3 cost 8.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n and 1 ≤ c ≤ 10^9 for each flight.
- There is a route from city 1 to city n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The first question is a standard task. The other three can be answered on the way, if you are careful about the moment when you use a number.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 2. Write the lowest price next to each city.
3. Now write the other three answers next to each city as well. Which cities did you need for city 4?
4. City 3 can be reached for 5 and for 4. What happens to the answers that belong to the 5?
5. Write the code and trace it on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know all four answers for every city that has a flight into city v. How do you get the four answers for v? Which of these flights count, and which don't?

> [!HINT] Hint 2: the kind of tool you need
> The answers of a city must be complete before another city uses them. Every flight costs at least 1. So on a cheapest route, the prices of the cities grow from stop to stop. Which well-known method handles the cities in this order?

> [!HINT] Hint 3: almost the whole plan
> Run Dijkstra's algorithm and store four values per city. When city u offers a price to v, there are three cases. Lower than the price of v: replace all four values. Equal: add the number of routes, and update the smallest and the largest number of flights. Higher: do nothing. Make sure that every city passes on its values only once.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `7 3 3 4` for Example 2
- [ ] It prints `0 1 0 0` for n = 1
- [ ] Two equal flights between the same cities count as two routes
- [ ] I can say why the number of routes to a city is complete when I use it
- [ ] I know what goes wrong if a city passes on its values twice

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get flights with prices, and I need four answers about the cheapest routes from 1 to n. The number of flights in questions 3 and 4 is only about cheapest routes, right? Not about all routes?

**Interviewer:** Right. A more expensive route doesn't matter, even if it has only one flight.

**Me:** When are two routes different? If there are two flights from 1 to 2 with the same price?

**Interviewer:** What would you say?

**Me:** I'd count them as two routes, because the traveller can book either one. I'll state it as my assumption. How large can the number of routes get?

**Interviewer:** Very large. That's why you print it modulo 10^9 + 7.

**Me:** So I can't list the routes. The price itself is not taken modulo anything. With 99,999 flights for up to 10^9 it is close to 10^14, so I use `long` for it. Can n be 1?

**Interviewer:** It can. What do you answer then?

**Me:** I'm already there. The price is 0, there's one route, the one without flights, and both numbers of flights are 0. Now the second example.

```mermaid title="Example 2: five cities, seven one-way flights"
flowchart LR
    1((1)) -->|2| 2((2))
    1 -->|5| 3((3))
    2 -->|2| 3
    2 -->|3| 4((4))
    3 -->|1| 4
    3 -->|3| 5((5))
    4 -->|2| 5
```

| City | Lowest price | Cheapest routes to it | Number | Fewest flights | Most flights |
|---|---|---|---|---|---|
| 1 | 0 | 1 | 1 | 0 | 0 |
| 2 | 2 | 1 2 | 1 | 1 | 1 |
| 3 | 4 | 1 2 3 | 1 | 2 | 2 |
| 4 | 5 | 1 2 4 and 1 2 3 4 | 2 | 2 | 3 |
| 5 | 7 | 1 2 3 5, 1 2 4 5 and 1 2 3 4 5 | 3 | 3 | 4 |

**Me:** I filled this in from top to bottom, by increasing price. City 5 only needed the rows of 3 and 4: 1 + 2 routes. The direct flight from 1 to 3 costs 5, which is more than 4, so it's on no cheapest route.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | City 1 can be the target itself. A search that calls itself once per city can run out of stack. |
| 1 ≤ m ≤ 2 · 10^5 | One pass over the flights with a heap is fine. Listing routes is not. |
| 1 ≤ c ≤ 10^9 | Two effects. Prices up to about 10^14 need `long`. And no flight is free, so a city always has a strictly lower price than the next city on a cheapest route. |
| Modulo 10^9 + 7 | Only the number of routes is reduced. The sum of two reduced numbers is below 2,000,000,014, which still fits into an `int`. |
| There is a route to city n | I never have to report that there is none. |
| Time limit 1 s | Up to 600,000 numbers to read, so `BufferedReader`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Questions 3 and 4 are about cheapest routes only | A better price for a city makes its old answers worthless. |
| For n = 1 the empty route counts | City 1 starts with price 0, one route and 0 flights. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two equal flights count as two routes | The statement doesn't say it. The stored official tests for this task have no repeated flight, so they don't settle it. |

In two related tasks, [[cses-flight-routes|Flight Routes]] and [[cses-game-routes|Game Routes]], the official tests do contain repeated flights, and they count separately there. So this reading is the likely one.

### Edge cases I will keep in mind

- One city, with a flight to itself: `1 1` / `1 1 1`.
- One flight: `2 1` / `1 2 3`.
- Repeated flights and a more expensive one: `2 3` / `1 2 3` / `1 2 3` / `1 2 4`.
- Circles, also through 1 and n: `3 5` / `1 2 1` / `2 1 1` / `2 2 1` / `2 3 1` / `3 2 1`.
- A dead end and a city that can't be reached: `4 3` / `1 4 2` / `1 3 1` / `2 4 1`.
- Large prices: `3 2` / `1 2 1000000000` / `2 3 1000000000`.

## 4. Think out loud: from first idea to best solution

> "I could try all routes and keep the statistics of the cheapest ones. There are too many of them. Then I notice that the four answers of a city can be computed from the answers of the cities before it. For that I need the lowest prices first, and an order. In a first version I compute the prices, sort the cities, and make a second pass. At the end I see that the search already goes through the cities in the right order, so one pass does everything."

### Approach 1: Try every route (too slow)

#### What I say out loud

> "I start in city 1 and try every flight, then go on from there. I never enter a city twice on one route: a circle costs at least 1, so a route with a circle is not a cheapest one. In city n I compare the price with the best one so far. If it's lower, I start the statistics again. If it's equal, I update them."

#### Intuition

Going forward, coming back and trying the next possibility is called **backtracking**. The picture shows all calls for Example 2. The number after the colon is the price so far.

```mermaid title="All calls of extend for Example 2"
flowchart TD
    A["1: 0"] --> B["2: 2"]
    A --> C["3: 5"]
    B --> D["3: 4"]
    B --> E["4: 5"]
    D --> F["4: 5"]
    D --> G["5: 7"]
    F --> H["5: 7"]
    E --> I["5: 7"]
    C --> J["4: 6"]
    C --> K["5: 8"]
    J --> L["5: 8"]
```

City 4 appears three times. Below each of them, the same flight from 4 to 5 is tried again.

#### Algorithm

1. `extend(u, paid, flights)`: if u is n, compare `paid` with the best price and update the statistics.
2. Otherwise mark u, call `extend` for each flight to a city that is not on the route, and remove the mark.
3. Start with `extend(1, 0, 0)`.

#### Why it is correct

- **Misses none:** every route without repeated cities is tried. A cheapest route has no repeated city, because leaving out the circle would make it cheaper by at least 1.
- **The statistics fit the price:** when a lower price appears, number, fewest and most start again. So at the end they are about the lowest price only.

#### Dry run

Example 2. One row per arrival in city 5.

| Route | Price | What happens | Best so far (price, number, fewest, most) |
|---|---|---|---|
| 1 2 3 4 5 | 7 | first arrival | 7, 1, 4, 4 |
| 1 2 3 5 | 7 | equal | 7, 2, 3, 4 |
| 1 2 4 5 | 7 | equal | 7, 3, 3, 4 |
| 1 3 4 5 | 8 | more expensive | 7, 3, 3, 4 |
| 1 3 5 | 8 | more expensive | 7, 3, 3, 4 |

It prints `7 3 3 4` after 12 calls.

#### Java code

```java title="Approach 1: try every route (only for small networks)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static List<List<int[]>> next;
    static boolean[] onRoute;
    static long cheapest;
    static int ways, fewest, most;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        next = new ArrayList<>();                        // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        onRoute = new boolean[n + 1];
        cheapest = Long.MAX_VALUE;
        extend(1, 0, 0);
        System.out.println(cheapest + " " + ways + " " + fewest + " " + most);
    }

    /** The route has come to city u. It has cost "paid" so far and has used this many flights. */
    static void extend(int u, long paid, int flights) {
        if (u == next.size() - 1) {
            if (paid < cheapest) {                       // a new best price: forget the old answers
                cheapest = paid;
                ways = 0;
                fewest = most = flights;
            }
            if (paid == cheapest) {
                ways = (ways + 1) % MOD;
                fewest = Math.min(fewest, flights);
                most = Math.max(most, flights);
            }
            return;
        }
        onRoute[u] = true;
        for (int[] flight : next.get(u)) {
            if (!onRoute[flight[0]]) extend(flight[0], paid + flight[1], flights + 1);
        }
        onRoute[u] = false;                              // undo
    }
}
```

#### Time complexity

**Exponential in n in the worst case.** Take n cities with a flight from each city to every city with a larger number. Then each of the n − 2 cities in the middle is on the route or not, which gives 2^(n − 2) routes. I counted the calls: 512 for n = 10, 524,288 for n = 20 and 16,777,216 for n = 25.

#### Space complexity

**O(n + m)** for the lists, plus one nested call for each city on the route. With Java's default stack on my machine, a chain of 10,000 cities worked and one of 20,000 ended with a `StackOverflowError`.

#### The bridge to the next approach

> "City 4 is entered again and again, and each time the same rest is searched. Can I summarise what I know about city 4? For the end result it only matters what the cheapest routes to 4 look like: their price, how many there are, and their fewest and most flights. More expensive ways to 4 can't be part of a cheapest route.
>
> So I want four numbers per city. The price is the well-known part. If I had all prices, I could see for each flight whether it's on a cheapest route: price of u plus c must be equal to the price of v."

### Approach 2: First the prices, then a second pass in order of price

#### What I say out loud

> "Step one: Dijkstra's algorithm gives the lowest price of every city. Step two: I sort the cities by this price and go through them. For a flight u → v with price of u plus c equal to price of v, I add the number of routes of u to v, and update fewest and most with the values of u plus 1. When I come to a city, all cities before it on a cheapest route have a smaller price. So its values are complete."

#### Intuition

Keep only the flights that fit the prices. I call them **tight**: `price[u] + c == price[v]`. Each cheapest route consists of tight flights only.

```text
Example 2: cities at their lowest price, only tight flights

price:   0         2         4    5         7

city:    1 ------> 2 ------> 3 -> 4 ------> 5
                   2 -----------> 4
                             3 -----------> 5

not tight:  1 -> 3 for 5, because 0 + 5 is more than 4
```

Notice that all tight flights go to the right. They can't go back or stay at the same place, because each costs at least 1. So they contain no circle, and the order by price is a **[[a8-topological-sorting|topological order]]** for them. What follows is the same counting as in [[cses-game-routes|Game Routes]], with a minimum and a maximum in addition.

#### Algorithm

1. Compute `price` with Dijkstra's algorithm. In short: always take the city with the smallest price that has not been handled, and improve its neighbours. See [[a8-dijkstra|the lesson]] or [[cses-shortest-routes-i|Shortest Routes I]].
2. Sort all reachable cities by price.
3. `ways[1] = 1`, `fewest[1] = most[1] = 0`.
4. For each city u in this order and each tight flight u → v: add `ways[u]` to `ways[v]`, lower `fewest[v]` to `fewest[u] + 1` if that is smaller, and raise `most[v]` to `most[u] + 1` if that is larger.

#### Why it is correct

- **Tight flights are the right ones.** A route is a cheapest one to v exactly if it is a cheapest one to its last stop u, followed by a tight flight u → v. If u was reached for more than its lowest price, the route could be made cheaper.
- **Nothing is counted twice or missed.** Different last flights give different routes, and each tight flight is used once.
- **The order fits.** When u is used, all its tight predecessors were used already, because their price is smaller. So its three values are complete.

#### Dry run

Example 2. The prices are 0, 2, 4, 5, 7 for the cities 1 to 5, and the order is 1, 2, 3, 4, 5.

| City u | Flight | Tight? | Values of the target after (number, fewest, most) |
|---|---|---|---|
| 1 | 1 → 2 (2) | 0 + 2 = 2, yes | city 2: 1, 1, 1 |
| 1 | 1 → 3 (5) | 0 + 5 > 4, no | |
| 2 | 2 → 3 (2) | 2 + 2 = 4, yes | city 3: 1, 2, 2 |
| 2 | 2 → 4 (3) | 2 + 3 = 5, yes | city 4: 1, 2, 2 |
| 3 | 3 → 4 (1) | 4 + 1 = 5, yes | city 4: 2, 2, 3 |
| 3 | 3 → 5 (3) | 4 + 3 = 7, yes | city 5: 1, 3, 3 |
| 4 | 4 → 5 (2) | 5 + 2 = 7, yes | city 5: 3, 3, 4 |

It prints `7 3 3 4`.

#### Java code

```java title="Approach 2: prices first, then a second pass in order of price"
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
    static final int MOD = 1_000_000_007;
    static final long INF = Long.MAX_VALUE / 4;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        long[] price = cheapestPrices(n, next);
        List<Integer> order = new ArrayList<>();         // reachable cities, cheapest first
        for (int city = 1; city <= n; city++) if (price[city] < INF) order.add(city);
        order.sort(Comparator.comparingLong(city -> price[city]));

        int[] ways = new int[n + 1], fewest = new int[n + 1], most = new int[n + 1];
        Arrays.fill(fewest, Integer.MAX_VALUE);
        ways[1] = 1;
        fewest[1] = 0;
        for (int u : order) {
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                if (price[u] + flight[1] != price[v]) continue;      // not on a cheapest route to v
                ways[v] = (ways[v] + ways[u]) % MOD;
                fewest[v] = Math.min(fewest[v], fewest[u] + 1);
                most[v] = Math.max(most[v], most[u] + 1);
            }
        }
        System.out.println(price[n] + " " + ways[n] + " " + fewest[n] + " " + most[n]);
    }

    /** Dijkstra's algorithm from city 1. */
    static long[] cheapestPrices(int n, List<List<int[]>> next) {
        long[] price = new long[n + 1];
        Arrays.fill(price, INF);
        price[1] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            for (int[] flight : next.get(u)) {
                long offer = price[u] + flight[1];
                if (offer < price[flight[0]]) {
                    price[flight[0]] = offer;
                    heap.add(new long[] {offer, flight[0]});
                }
            }
        }
        return price;
    }
}
```

Two cities with the same price can be sorted in either order. There is never a tight flight between them, so the result is the same.

#### Time complexity

**O((n + m) log m).** Dijkstra's algorithm puts at most m + 1 entries into the heap, for O(log m) each. Sorting takes O(n log n), and the second pass looks at each flight once. For the largest input that is several million simple steps, well within a second by the rough guide of 10^8 per second.

#### Space complexity

**O(n + m)**: the lists, up to m + 1 heap entries, four arrays and the sorted list of cities.

#### The bridge to the next approach

> "This is fast enough. But look at what the sort does: it puts the cities into the order of their price. Dijkstra's algorithm takes the cities out of the heap in exactly this order. And when it takes one out, it goes through its flights anyway. So I can keep the other three values during the search. The only new thing is that prices still change during the search, so I have to decide what happens to the other values when a price gets better."

### Approach 3: All four answers in one pass (recommended)

#### What I say out loud

> "I run Dijkstra's algorithm with four values per city. City u is taken out and offers price of u plus c to v. If this is lower than the price of v, everything that I knew about v was about routes that are too expensive. I replace it: the number of routes of u, fewest plus 1, most plus 1. If the offer is equal, the routes over u are further cheapest routes: I add the number and update fewest and most. If it's higher, I ignore it."

#### Intuition

Think of a notice board in every city: "lowest price 5, one route, 1 flight". Then somebody arrives with a way for 4. The old notice is taken down completely, and a new one is written. If somebody arrives with another way for 4, the notice stays, and the new routes are added to it.

```text
Example 2: the notice in city 3 and in city 4

city 3:  price 5, 1 route,  flights 1..1      from city 1
         price 4, 1 route,  flights 2..2      from city 2, replaced

city 4:  price 5, 1 route,  flights 2..2      from city 2
         price 5, 2 routes, flights 2..3      from city 3, added
```

When a city is taken out of the heap, its notice is final. This is also the only moment when it is read.

#### Algorithm

1. `price[1] = 0`, `ways[1] = 1`, `fewest[1] = most[1] = 0`. All other prices are the largest `long`. Put (0, city 1) into the heap.
2. Take the entry with the smallest price. If it's **outdated** (larger than the stored price of its city), skip it.
3. For each flight u → v with price c, let `offer = price[u] + c`.
   - `offer < price[v]`: store the price, `ways[u]`, `fewest[u] + 1` and `most[u] + 1` for v. Add an entry to the heap.
   - `offer == price[v]`: add `ways[u]` modulo 10^9 + 7, and update `fewest[v]` and `most[v]`. Add **no** entry.
4. Print the four values of city n.

#### Why it is correct

**Invariant:** when u is taken out and is not outdated, all four values of u are final and right.

- For the price, this is the usual argument for Dijkstra's algorithm.
- For the others: take any city p with a tight flight to u. Since the flight costs at least 1, `price[p] < price[u]`. So p came out before u. At that time its values were final, and it offered them to u.
- Offers for a higher price than the final one were replaced at the latest when the first offer with the final price came. After that only equal offers changed the values. So u has the sum, minimum and maximum over exactly its tight predecessors.
- **Each city offers once.** An entry goes into the heap only when the price gets strictly better. So there is only one entry of u with its final price, and the outdated ones are skipped. If u offered twice, its routes would be counted twice.

**Why "at least 1" matters.** Suppose flights for 0 were allowed. Then p and u can have the same price, and the heap may give out u first. City u passes on its number before p has added its routes. Section 9 shows a network where this really happens.

**The 25-second version to say to the interviewer:**

> "Dijkstra takes the cities out in order of price. Every flight costs at least 1, so all cities before u on a cheapest route have a smaller price and came out earlier. So when u comes out, its count, minimum and maximum are complete, and it passes them on once. A better offer replaces the values, an equal offer is added."

#### Dry run

Example 2. The values are written as price: number, fewest, most.

| Taken out | Offer | Compared with | Values after | Heap after the row |
|---|---|---|---|---|
| 0: city 1 | city 2 for 2 | none | 2: 1, 1, 1 | 2: 2 |
| | city 3 for 5 | none | 5: 1, 1, 1 | 2: 2, 5: 3 |
| 2: city 2 | city 3 for 4 | 5, lower: replace | 4: 1, 2, 2 | 4: 3, 5: 3 |
| | city 4 for 5 | none | 5: 1, 2, 2 | 4: 3, 5: 3, 5: 4 |
| 4: city 3 | city 4 for 5 | 5, equal: add | 5: 2, 2, 3 | 5: 3, 5: 4 |
| | city 5 for 7 | none | 7: 1, 3, 3 | 5: 3, 5: 4, 7: 5 |
| 5: city 4 | city 5 for 7 | 7, equal: add | 7: 3, 3, 4 | 5: 3, 7: 5 |
| 5: city 3 | outdated, city 3 has price 4 | | | 7: 5 |
| 7: city 5 | no flights | | | empty |

It prints `7 3 3 4`. The two entries with price 5 may come out in either order. One of them is outdated, so it changes nothing.

#### Java code

```java title="Approach 3: four answers in one pass (recommended)"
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
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        long[] price = new long[n + 1];                  // cheapest price from 1 found so far
        int[] ways = new int[n + 1], fewest = new int[n + 1], most = new int[n + 1];   // for that price
        Arrays.fill(price, Long.MAX_VALUE);
        price[1] = 0;
        ways[1] = 1;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            for (int[] flight : next.get(u)) {           // all four answers of u are final
                int v = flight[0];
                long offer = price[u] + flight[1];
                if (offer < price[v]) {                  // better: v starts again with the answers of u
                    price[v] = offer;
                    ways[v] = ways[u];
                    fewest[v] = fewest[u] + 1;
                    most[v] = most[u] + 1;
                    heap.add(new long[] {offer, v});
                } else if (offer == price[v]) {          // equally good: add these routes, no new entry
                    ways[v] = (ways[v] + ways[u]) % MOD;
                    fewest[v] = Math.min(fewest[v], fewest[u] + 1);
                    most[v] = Math.max(most[v], most[u] + 1);
                }
            }
        }
        System.out.println(price[n] + " " + ways[n] + " " + fewest[n] + " " + most[n]);
    }
}
```

#### Time complexity

**O((n + m) log m).** Every city is handled once as current, and every flight is looked at once, with a constant number of extra steps for the three new values. At most m + 1 entries go into the heap, each for O(log m). That is at most 200,001 insertions and as many removals, with up to 18 levels each: several million simple steps. Often this is written as O((n + m) log n). It is the same order of growth as long as m is at most a power of n.

#### Space complexity

**O(n + m)**: the lists, four arrays of n + 1 values, and up to m + 1 heap entries.

## 5. Comparison table

n = cities, m = flights. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every route | exponential on dense networks | exponential, 2^(n − 2) routes | O(n + m), with up to n nested calls |
| 2. Prices, then a second pass | O((n + m) log m) | O((n + m) log m) | O(n + m) |
| 3. All four answers in one pass | O((n + m) log m) | O((n + m) log m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every route | Can print the routes themselves | Hopeless for large networks; deep recursion | As a reference for tests |
| 2. Prices, then a second pass | Two simple steps that can be tested separately; no replacing of values | A sort and a second loop | When you feel unsure about updating values during the search |
| 3. All four answers in one pass | Short; every flight is looked at once | Each city must pass on its values only once; easy to get wrong | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you are nervous, Approach 2 is safe and has the same complexity. Then mention that the sort can be left out, because the heap already gives the order.

**Is it optimal?** In the worst case a program has to look at essentially every flight, so Ω(n + m) is a lower bound. The heap adds a log factor, which is normal for this kind of task.

**When another one is better in practice:** Approach 2 separates "find the prices" from "ask something about cheapest routes". If more questions come later, only the second pass changes.

**Where to stop:** when Example 2 gives `7 3 3 4` and you have explained why no city passes on its values twice.

## 7. Interview script: code it and test it

### What I say while coding

> "Four arrays instead of an object per city. The price is `long`, the others are `int`."

> "City 1 gets one route: the one without flights. If I forget this, all counts stay 0."

> "In the case 'equal' I don't add an entry to the heap. The city is waiting there already with this price."

> "The check for outdated entries is important here. In a normal shortest-route program it only saves time. Here a second visit would add the same routes once more."

> "I reduce the count after each addition. Fewest and most are normal small numbers, at most n − 1."

### Testing out loud

**Example 1 (normal case):** city 1 gives city 4 the price 5 with one route and 1 flight, and gives city 3 the price 2. City 3 comes out and offers 5 to city 4: equal, so two routes, 1 to 2 flights. City 2 offers 9, which is ignored. Prints `5 2 1 2`. Correct.

**One city:** `1 1` / `1 1 1`. City 1 comes out with 0. Its flight to itself offers 1, which is more than 0. Prints `0 1 0 0`. Correct.

**One flight:** `2 1` / `1 2 3`. Prints `3 1 1 1`. Correct.

**Repeated flights:** `2 3` / `1 2 3` / `1 2 3` / `1 2 4`. The first offer sets 3 with one route. The second is equal and makes it two. The third is higher. Prints `3 2 1 1`. Correct.

**Circles:** `3 5` / `1 2 1` / `2 1 1` / `2 2 1` / `2 3 1` / `3 2 1`. City 2 offers 2 to city 1, which has 0, and 2 to itself, which has 1. City 3 offers 3 to city 2. All are higher and ignored. Prints `2 1 2 2`. Correct.

**A dead end and an unreachable city:** `4 3` / `1 4 2` / `1 3 1` / `2 4 1`. City 3 comes out and has no flights. City 2 never enters the heap, so its flight to 4 is never used. Prints `2 1 1 1`. Correct.

**Large prices:** `3 2` / `1 2 1000000000` / `2 3 1000000000`. Prints `2000000000 1 2 2`. This still fits into an `int`, but with one more such flight it would not.

**Official tests:** all three approaches print the expected output for the 3 CSES tests stored with this site. They are small, with at most 10 cities. My own tests go up to 10^5 cities and 199,998 flights. In one of them all flights of a chain are doubled, which gives 2^99,999 routes, checked modulo 10^9 + 7.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Cheapest routes only, equal flights, n = 1 |
| Naive idea | 4 min | All routes, and why they are too many |
| Four values per city | 7 min | Which flights count, the order by price |
| One pass | 5 min | Replace, add or ignore |
| Code | 11 min | Reading, the loop with three cases |
| Trace | 6 min | Example 2, with the better price for city 3 |
| Challenges and follow-ups | 9 min | Flights for 0, outdated entries, listing routes |

**Where the time should go:** into the reason why the values of a city are final when it comes out. It needs "at least 1", and the interviewer will ask for it.

**If you get stuck:**

1. Do only the price first. Then add the number of routes, then fewest and most. They all follow the same three cases.
2. If the number is too large, look for a city that passes on its values twice.
3. If the one-pass version confuses you, write the second pass over the sorted cities.

## 9. Interviewer challenges

### About the idea

#### What breaks if flights can cost 0?

**What they are testing:** whether you know why your order is safe.

**How to reason:** the values of u must be complete when u comes out. That needs a strictly smaller price for all cities before it.

**What I say:** "The price is still right, but the other three answers can be wrong. Take 1 → 3 for 1, 1 → 2 for 1, 2 → 3 for 0 and 3 → 4 for 1. Cities 2 and 3 both have the price 1. When 3 came out first, my program printed `2 1 2 2`. The right answer is `2 2 2 3`, since 1, 2, 3, 4 also costs 2. When I listed 1 → 2 before 1 → 3, the same program printed the right answer. So the result depends on luck."

**Nuance:** without circles of flights for 0, you can repair it. Compute the prices first, and then use a topological order of the tight flights, found by counting incoming flights. With a circle that costs 0, the number of cheapest routes is infinite.

#### Can you find the fewest flights with a breadth-first search?

**What they are testing:** whether you mix up two different "shortest" measures.

**How to reason:** breadth-first search on all flights ignores prices.

**What I say:** "Not on the whole network. In Example 2 the route 1, 3, 5 has only two flights, but it costs 8. The answer is 3. A breadth-first search would be right on the tight flights only. But for that I need the prices first, and it doesn't give me the most flights."

**Nuance:** you can also get price and fewest flights with one comparison: order the heap by price, then by number of flights. The number of routes and the most flights still need the three cases.

### About the details

#### Is the check for outdated entries only there for speed?

**What they are testing:** whether you copied the pattern or understood it.

**How to reason:** follow an outdated entry through the three cases. The code uses `price[u]`, the current price. So the offers are the same as at the first visit. They are equal to the stored prices.

**What I say:** "No. Without it, city 3 in Example 2 would be handled twice. The second time, its offers are equal to what the neighbours have, so its routes are added again. I tried it: the program prints 4 routes instead of 3. In a normal shortest-route program the second visit does no harm, because an equal offer is ignored there."

**Nuance:** if the code used the price of the entry instead of `price[u]`, the offers of an outdated entry would be too high and would be ignored. I'd still keep the check, because it says what I mean.

#### Can the count be 0 although there are routes?

**What they are testing:** whether you use a reduced number for a decision.

**How to reason:** a number of routes that is a multiple of 10^9 + 7 becomes 0.

**What I say:** "Yes, after the reduction it can be 0. So I never use `ways` to decide whether a city has been reached. I use the price for that."

**Nuance:** the same trap returns in [[cses-visiting-cities|Visiting Cities]], where comparing reduced counts can give wrong answers.

## 10. Follow-up questions the interviewer might ask

**"Print one cheapest route with the fewest flights."**
Store for each city the city that gave it its `fewest` value: on "lower" always, on "equal" only if `fewest[u] + 1` is smaller. Go back from n. O(n) more space.

**"Which flights are on at least one cheapest route?"**
Run a second search from n over the reversed flights. The flight u → v is on such a route exactly if price from 1 to u, plus c, plus price from v to n is the lowest price. O((n + m) log m).

**"Which cities are on every cheapest route?"**
That is [[cses-visiting-cities|Visiting Cities]]. It can be done with counts from both ends, or exactly, by looking at which flights jump over a city.

**"What is the average number of flights over all cheapest routes?"**
Keep the sum of the flight numbers as a fifth value: `sum[v] += sum[u] + ways[u]`. The average is sum divided by number. These values must be exact, not reduced, so they need big numbers in general. The number of steps stays the same, but each addition can take up to O(n) time, because the numbers can have about n bits.

**"Answer the four questions for every city, not only for n."**
Nothing to do. After the run, all arrays are filled. Cities that can't be reached still have the largest `long` as price.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Keeping the old number when a better price comes.** With `ways[v] += ways[u]` in the case "lower", Example 2 prints `7 5 3 4` (verified): the way to city 3 for 5 is counted as well.
- **Keeping the old minimum of flights.** If `fewest` isn't replaced, Example 2 prints `7 3 2 4` (verified). The 2 comes from the direct flight to city 3, which is too expensive.
- **Thinking that the minimum over all routes and over cheapest routes is the same.**

### Implementation mistakes

> [!MISTAKE] Adding a heap entry for an equal offer
> With `<=` instead of `<` for the heap entry, a city is in the heap several times with its final price. None of these entries is outdated, so it passes on its routes several times. Example 2 prints `7 5 3 4` instead of `7 3 3 4` (verified). Example 1 still comes out right, because the only city with an equal offer there is city n.

- **Leaving out the check for outdated entries.** Example 2 prints `7 4 3 4` (verified), and Example 1 is right again.
- **Reducing the price modulo 10^9 + 7.** Only the number of routes is reduced.
- **Starting with `ways[1] = 0`.** Then all counts are 0.
- **Overflow of the starting value.** `price[u] + c` is safe, because only cities with a real price come out of the heap. In a loop over all flights, "largest `long` plus c" would become negative.

## 12. Pattern recognition

**The pattern:** cheapest paths plus statistics about them. The flights that fit the final prices form a graph without cycles, and the order of the prices is its topological order. So counting, minimum and maximum can be passed along during the search.

**Signals in the problem statement:**

- "How many shortest paths", "the fewest edges among the cheapest".
- An answer modulo 10^9 + 7 next to an exact price.
- All weights are at least 1.
- Several questions about the same set of best routes.

**Related problems in this list:**

- [[cses-shortest-routes-i|Shortest Routes I]]: only the price.
- [[cses-game-routes|Game Routes]]: only the counting, on a network without cycles.
- [[cses-longest-flight-route|Longest Flight Route]]: only the maximum, on a network without cycles.
- [[cses-visiting-cities|Visiting Cities]]: one more question about the same routes.
- [[cses-flight-routes|Flight Routes]]: the k cheapest routes, also the ones that are not the best.

**Takeaway:** when a vertex leaves the heap, everything about its best paths is known, as long as every step costs more than 0.

## 13. 60-second revision card

**Key insight:** four values per city. A lower offer replaces them, an equal offer is added, a higher offer is ignored.

**Invariant:** when a city is taken out and is not outdated, all four values are final, because every city before it on a cheapest route has a strictly smaller price.

**Complexity:** O((n + m) log m) time, O(n + m) space.

**Code skeleton:**

```java title="Investigation in one pass"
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
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }
        long[] price = new long[n + 1];
        int[] ways = new int[n + 1], fewest = new int[n + 1], most = new int[n + 1];
        Arrays.fill(price, Long.MAX_VALUE);
        price[1] = 0;
        ways[1] = 1;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                long offer = price[u] + flight[1];
                if (offer < price[v]) {
                    price[v] = offer;
                    ways[v] = ways[u];
                    fewest[v] = fewest[u] + 1;
                    most[v] = most[u] + 1;
                    heap.add(new long[] {offer, v});
                } else if (offer == price[v]) {
                    ways[v] = (ways[v] + ways[u]) % MOD;
                    fewest[v] = Math.min(fewest[v], fewest[u] + 1);
                    most[v] = Math.max(most[v], most[u] + 1);
                }
            }
        }
        System.out.println(price[n] + " " + ways[n] + " " + fewest[n] + " " + most[n]);
    }
}
```

**Main traps:**

- Every city passes on its values exactly once: no entry for an equal offer, skip outdated entries.
- Replace all values when the price gets better.
- `long` price, reduced number.
- n = 1 gives `0 1 0 0`.

**What to say in one breath:** "I run Dijkstra's algorithm with four values per city. A better offer replaces all of them, an equal one adds its routes and updates the fewest and most flights. Each flight costs at least 1, so all predecessors on cheapest routes come out earlier, and the values are complete when a city passes them on, once. O((n + m) log m)."
