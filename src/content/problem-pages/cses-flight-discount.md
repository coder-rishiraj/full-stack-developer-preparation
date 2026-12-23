---
problemId: cses-flight-discount
title: Flight Discount
source: cses
sourceUrl: https://cses.fi/problemset/task/1195
difficulty: medium
patterns: [graphs, heap]
relatedLessons: [a8-dijkstra, a7-priority-queues, a8-graph-representation, a11-state-machine-dp]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n cities and m one-way flights, each with a price. You travel from city 1 to city n and want to pay as little as possible. You own one coupon. It halves the price of one flight of your choice, and a half is rounded down: a flight for 9 then costs 4. The coupon works once. Print the lowest total price.

**Example 1** (the CSES example)

- Input: `3 4`, then the flights `1 2 3`, `2 3 1`, `1 3 7`, `2 1 5`.
- Output: `2`
- Why: fly 1 → 2 with the coupon for 1 (3 halved and rounded down), then 2 → 3 for 1. The direct flight costs 3 with the coupon.

**Example 2** (an extra example)

- Input: `4 5`, then the flights `1 2 4`, `2 4 4`, `1 3 1`, `3 4 9`, `2 3 1`.
- Output: `5`
- Why: 1 → 3 costs 1, and 3 → 4 costs 4 with the coupon. Without a coupon the best route would be 1 → 2 → 4 for 8, and the coupon only brings that one down to 6.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n and 1 ≤ c ≤ 10^9 for each flight.
- It is always possible to get from city 1 to city n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Without the coupon it is a standard task. The interesting question is what one extra piece of paper in your pocket does to it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 2 by hand. Write down the price of every route, with the coupon on its best flight.
3. Think of a first solution that you trust, even if it is slow. Estimate its number of steps for the largest input.
4. Ask yourself what somebody who stands in city 3 must know to go on in the best way.
5. Write the code and trace it on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two travellers stand in the same city. One has paid 1 and still has the coupon. The other has paid 0 and has no coupon any more. Can you say which of them is better off?

> [!HINT] Hint 2: the kind of tool you need
> You can't compare the two travellers, so keep both. For every city there are two separate questions: the cheapest way to be here with the coupon, and the cheapest way to be here without it. The usual method for cheapest routes can answer both.

> [!HINT] Hint 3: almost the whole plan
> Store two prices per city, one for "coupon kept" and one for "coupon used". Run Dijkstra's algorithm on pairs (city, coupon). A traveller who still has the coupon has two choices for each flight: pay the full price and keep it, or pay half and lose it. A traveller without it has one choice. The answer is the price of city n with the coupon used.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 5 for Example 2, not 6
- [ ] It prints 3 for a single flight of price 7
- [ ] It can handle a total price of about 10^14
- [ ] I can say why one price per city is not enough
- [ ] I know how many steps my program needs for the largest input

## 3. Interview script: understand the problem (≈3 min)

**Me:** One-way flights with prices, and one coupon. Do I have to use the coupon?

**Interviewer:** You may leave it. Would you ever want to?

**Me:** No. City 1 and city n are different, so there's at least one flight on my route. Every price is at least 1, and half of it, rounded down, is always smaller. So using it always helps. That's nice: I only have to look at routes with a used coupon at the end.

**Interviewer:** Good. What does rounding do for you?

**Me:** A flight for 1 becomes free. So prices of 0 can appear, but never negative ones. That matters for the algorithm I have in mind. May a route visit a city twice?

**Interviewer:** It may. Do you think it could pay off, for example to fly a detour where the coupon saves more?

**Me:** Let me think. Suppose I fly in a circle and use the coupon inside it. Without the circle I'd still have the coupon at that place, and I'd have paid nothing for the circle. So leaving out the circle is at least as good. It isn't needed, but I don't have to forbid it either.

**Me:** Let me do the second example by hand.

```mermaid title="Example 2: four cities, five one-way flights"
flowchart LR
    1((1)) -->|4| 2((2))
    2 -->|4| 4((4))
    1 -->|1| 3((3))
    3 -->|9| 4
    2 -->|1| 3
```

| Route | Full price | Best flight for the coupon | Price with coupon |
|---|---|---|---|
| 1 → 2 → 4 | 8 | either one: 4 becomes 2 | 6 |
| 1 → 3 → 4 | 10 | 3 → 4: 9 becomes 4 | 5 |
| 1 → 2 → 3 → 4 | 14 | 3 → 4: 9 becomes 4 | 9 |

**Me:** Interesting. The cheapest route at full price is not the cheapest one with the coupon. So I can't first find the best route and then use the coupon on it.

**Interviewer:** That's the point of the task. Go on.

A network with prices on the connections is a **weighted directed graph**: cities are vertices, flights are edges, and the price is the weight. How to store one is explained in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | One or two searches over the network are fine. One search per flight is not. |
| 1 ≤ c ≤ 10^9 | No negative prices, so Dijkstra's algorithm works. A cheapest route has at most n − 1 flights, so a price can be close to 10^14. That needs `long`. |
| Half prices are rounded down | `c / 2` with whole numbers does this. A price of 0 is possible. |
| City n can always be reached | I never have to print "impossible". Other cities can still be out of reach. |
| Time limit 1 s | Up to 600,000 numbers to read: `BufferedReader`, not `Scanner`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The coupon may be left unused | It never pays off here, so I only look at the price with the coupon used. |
| Cities may be visited twice | I don't have to remember which cities a route has used. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There can be several flights between the same two cities, and flights from a city to itself | The statement doesn't forbid them. A list of flights per city handles both without extra code. |

### Edge cases I will keep in mind

- One flight for 1, which becomes free: `2 1` / `1 2 1`.
- Several flights between two cities, and a flight to the same city: `2 3` / `1 2 9` / `1 2 4` / `1 1 1`.
- Two answers of equal price: `3 3` / `1 2 3` / `2 3 3` / `1 3 9`.
- A dead end and a city that cannot be reached: `4 3` / `1 4 6` / `2 4 1` / `1 3 1`.
- Large prices: `3 3` / `1 2 1000000000` / `2 3 1000000000` / `1 2 1000000000`.

## 4. Think out loud: from first idea to best solution

> "I know how to find a cheapest route without a coupon. So first I put the coupon on a fixed flight and search, once for every flight. That's correct and too slow. Then I see that these searches repeat the same two pieces, the way to the flight and the way after it. And at the end I look for a way to do it in one search, by treating the coupon as part of where I am."

### Approach 1: A new search for every flight (too slow)

#### What I say out loud

> "Somebody has to decide which flight gets the coupon. I can try all of them. For flight number i, I pretend that its price is already halved, and run a normal cheapest-route search. The smallest result over all i is the answer."

#### Intuition

If the discounted flight is fixed, the coupon is gone from the problem. What is left is the plain question for the cheapest route from 1 to n.

The method for that is **Dijkstra's algorithm**. In short: keep the cheapest known price for every city. Always take the city with the smallest price that has not been handled, and offer "its price plus the flight" to its neighbours. Since no flight has a negative price, nothing that comes later can make the taken city cheaper. A **heap** (priority queue) hands out the smallest price quickly. The page for [[cses-shortest-routes-i|Shortest Routes I]] and the lesson [[a8-dijkstra|Dijkstra's Algorithm]] explain it in full.

#### Algorithm

1. Give every flight a number.
2. For each flight number `coupon`: run Dijkstra's algorithm from city 1, where this flight costs `c / 2` and all others cost `c`.
3. Print the smallest price of city n over all runs.

A heap entry can be **outdated**: the city got a better price after the entry was put in. Such an entry is skipped when it comes out. This is called lazy deletion.

#### Why it is correct

- **Only possible prices:** each run finds the price of a real route, with the coupon on one flight. If the route does not use the marked flight, the price is a full price. It can still be reached or beaten, because the coupon was never needed for it.
- **Misses none:** the best route uses the coupon on some flight i. In run i exactly this route has exactly this price, so the run finds a price that is not higher.

#### Dry run

Example 2. The last columns are the final prices of the four cities in each run.

| Flight with the coupon | Its price | City 1 | City 2 | City 3 | City 4 | Smallest so far |
|---|---|---|---|---|---|---|
| 1 → 2 | 4 → 2 | 0 | 2 | 1 | 6 | 6 |
| 2 → 4 | 4 → 2 | 0 | 4 | 1 | 6 | 6 |
| 1 → 3 | 1 → 0 | 0 | 4 | 0 | 8 | 6 |
| 3 → 4 | 9 → 4 | 0 | 4 | 1 | 5 | 5 |
| 2 → 3 | 1 → 0 | 0 | 4 | 1 | 8 | 5 |

It prints `5`. Look down the columns: cities 2 and 3 hardly change from run to run.

#### Java code

```java title="Approach 1: a new search for every flight (only for small networks)"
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
    static final long INF = Long.MAX_VALUE / 4;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds {b, price, flight number}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken()), i});
        }

        long best = INF;
        for (int coupon = 0; coupon < m; coupon++) {
            best = Math.min(best, cheapestWith(coupon, next));
        }
        System.out.println(best);
    }

    /** Price of the cheapest route from 1 to the last city when flight number "coupon" costs half. */
    static long cheapestWith(int coupon, List<List<int[]>> next) {
        long[] price = new long[next.size()];
        Arrays.fill(price, INF);
        price[1] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                long offer = price[u] + (flight[2] == coupon ? flight[1] / 2 : flight[1]);
                if (offer < price[v]) {
                    price[v] = offer;
                    heap.add(new long[] {offer, v});
                }
            }
        }
        return price[price.length - 1];
    }
}
```

#### Time complexity

**O(m · (n + m) log m).** There are m runs. One run handles each city once and looks at each flight at most once. Every look can add one heap entry, so there are at most m + 1 entries, and one heap operation costs O(log m).

For the largest input that is 2 · 10^5 runs with up to 2 · 10^5 flights each: about 4 · 10^10 looks at a flight, before counting the heap. At a rough 10^8 simple steps per second, that takes several minutes. The limit is one second.

#### Space complexity

**O(n + m)**: the lists hold m flights, the price array n + 1 numbers and the heap at most m + 1 entries. Each run throws its arrays away.

#### The bridge to the next approach

> "Most of the work is the same in every run. Take a route with the coupon on flight a → b. It has three parts: a way from 1 to a at full price, the flight for half, and a way from b to n at full price. The first and the last part have nothing to do with the coupon. If I knew the cheapest full price from 1 to every city, and from every city to n, then each flight would need one addition instead of one search."

### Approach 2: One search from each end

#### What I say out loud

> "I compute two tables. The first has the cheapest price from city 1 to every city. The second has the cheapest price from every city to city n. For the second one I turn all flights around and search from n: a way from b to n is a way from n to b in the turned network. Then I go over all flights, and the price with the coupon on a → b is first table at a, plus half of c, plus second table at b."

#### Intuition

```text
Example 2, coupon on the flight 3 -> 4

city 1 ---- cheapest way ----> 3 ==== 9/2 = 4 ====> 4 -- nothing left --> 4
            fromStart[3] = 1                            toEnd[4] = 0

total 1 + 4 + 0 = 5
```

The two ends are independent of each other. Whatever I choose on the left does not change the right side. That is why two tables are enough for all m flights.

#### Algorithm

1. Build `next` (flights out of a city) and `before` (flights into a city, read backwards).
2. `fromStart` = Dijkstra from 1 over `next`. `toEnd` = Dijkstra from n over `before`.
3. For each flight (a, b, c): the candidate is `fromStart[a] + c / 2 + toEnd[b]`. Print the smallest one.

A city that can't be reached keeps the price INF. I choose INF as a quarter of the largest `long`. The sum of two of them and a flight still fits, and it is far larger than any real price.

#### Why it is correct

- **Reversed flights:** each way from b to n, read backwards, is a way from n to b in the turned network, with the same price. So `toEnd[b]` is right.
- **Only possible prices:** a candidate below INF consists of a real way to a, the flight, and a real way from b.
- **Misses none:** take the best route and the flight a → b on which it uses the coupon. Its first part costs at least `fromStart[a]`, its last part at least `toEnd[b]`. So the candidate of this flight is not larger than the price of the route.

#### Dry run

Example 2. The two searches give:

| City | 1 | 2 | 3 | 4 |
|---|---|---|---|---|
| `fromStart` | 0 | 4 | 1 | 8 |
| `toEnd` | 8 | 4 | 9 | 0 |

| Flight | `fromStart[a]` | `c / 2` | `toEnd[b]` | Sum | Smallest so far |
|---|---|---|---|---|---|
| 1 → 2 (4) | 0 | 2 | 4 | 6 | 6 |
| 2 → 4 (4) | 4 | 2 | 0 | 6 | 6 |
| 1 → 3 (1) | 0 | 0 | 9 | 9 | 6 |
| 3 → 4 (9) | 1 | 4 | 0 | 5 | 5 |
| 2 → 3 (1) | 4 | 0 | 9 | 13 | 5 |

It prints `5`. The numbers can be larger than in Approach 1: for 1 → 3 the sum is 9, but the run there found 8. The difference is that here the route must really use the marked flight. The minimum over all flights is the same.

#### Java code

```java title="Approach 2: one search from each end"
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
    static final long INF = Long.MAX_VALUE / 4;          // two of these and a price still fit into a long

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>(), before = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            next.add(new ArrayList<>());
            before.add(new ArrayList<>());
        }
        int[][] flights = new int[m][];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            int c = Integer.parseInt(st.nextToken());
            flights[i] = new int[] {a, b, c};
            next.get(a).add(new int[] {b, c});
            before.get(b).add(new int[] {a, c});         // the same flight, read backwards
        }

        long[] fromStart = pricesFrom(1, next);
        long[] toEnd = pricesFrom(n, before);
        long best = INF;
        for (int[] f : flights) {                        // f gets the coupon
            best = Math.min(best, fromStart[f[0]] + f[2] / 2 + toEnd[f[1]]);
        }
        System.out.println(best);
    }

    /** Cheapest price from city start to every city along the given lists; INF if there is no way. */
    static long[] pricesFrom(int start, List<List<int[]>> lists) {
        long[] price = new long[lists.size()];
        Arrays.fill(price, INF);
        price[start] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, start});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            for (int[] flight : lists.get(u)) {
                int v = flight[0];
                long offer = price[u] + flight[1];
                if (offer < price[v]) {
                    price[v] = offer;
                    heap.add(new long[] {offer, v});
                }
            }
        }
        return price;
    }
}
```

#### Time complexity

**O((n + m) log m).** Two searches, and one pass over the flights. In one search every city is handled once, and there are at most m + 1 heap entries. Many books write O((n + m) log n). It is the same order of growth, because without repeated flights m is at most n², so log m is at most 2 log n.

For the largest input the two searches look at 4 · 10^5 flights together, with up to 18 levels in the heap. That is several million simple steps, far below a second.

#### Space complexity

**O(n + m)**: every flight is stored three times (in both lists and in the array), plus two price tables and one heap at a time.

#### The bridge to the next approach

> "This is fast enough, and I could stop here. Two things bother me. I need the turned network, and the solution is built around exactly one coupon. With two coupons I'd have three parts, and with the middle part I'm stuck.
>
> So let me go back to one traveller who starts in city 1. When is a price for a city final? I compared travellers by city only. But a traveller who still has the coupon is in a different situation. What if I make the coupon part of the position?"

### Approach 3: Search over pairs of city and coupon (recommended)

#### What I say out loud

> "A state is a city together with the information whether the coupon is still there. For every flight, a traveller with the coupon has two options: pay the full price and keep it, or pay half and be without it from then on. A traveller without the coupon can only pay the full price. These are normal steps with prices that are not negative, so normal Dijkstra works on the states. I start in city 1 with the coupon. The answer is the price of city n without it."

#### Intuition

Imagine two copies of the network, one above the other. On the upper floor you still have the coupon. Every flight exists on both floors for its full price. In addition, every flight also leads from the upper floor down to the lower floor, for half the price. There is no way up again.

```mermaid title="Example 2 with two floors (flight 2 to 3 left out to keep it readable)"
flowchart LR
    subgraph K["coupon kept"]
        A1["1"] -->|4| A2["2"]
        A2 -->|4| A4["4"]
        A1 -->|1| A3["3"]
        A3 -->|9| A4
    end
    subgraph U["coupon used"]
        B2["2"] -->|4| B4["4"]
        B3["3"] -->|9| B4
    end
    A1 -.->|2| B2
    A2 -.->|2| B4
    A1 -.->|0| B3
    A3 -.->|4| B4
```

Notice the dotted arrows. Each way from the upper 1 to the lower 4 uses exactly one of them, and that is the flight with the coupon. The cheapest one is 1 → 3 upstairs for 1, then down to 4 for 4.

Making a rule of the task a part of the vertex is called a **state graph** or a layered graph. The same trick appears in [[a11-state-machine-dp|state machines]].

#### Algorithm

1. `price[KEPT][v]` and `price[USED][v]` start at INF, and `price[KEPT][1] = 0`.
2. Take the entry (paid, u, coupon) with the smallest price from the heap. Skip it if it is outdated.
3. For every flight u → v with price c: offer `paid + c` to (v, same coupon state). If the coupon is kept, also offer `paid + c / 2` to (v, USED).
4. An offer that is better than the stored price is stored and put into the heap.
5. When the heap is empty, print `price[USED][n]`.

#### Why it is correct

- **States and trips match.** Each path through the states is a trip in which the coupon is used at most once, and its price is what the trip costs. The other way round, each trip with a decision about the coupon is such a path.
- **The order is safe.** All steps cost 0 or more. So when a state is taken out with its stored price, no state that comes later can offer it less. This is the usual argument for Dijkstra's algorithm. Steps for 0 are allowed, because it only needs "not negative".
- **Looking at USED is enough.** The best trip has at least one flight. If the coupon is unused at the end, using it on this flight makes the trip cheaper, because c ≥ 1 means that c / 2 rounded down is less than c.

**The 25-second version to say to the interviewer:**

> "I search over pairs of city and coupon state. With the coupon, each flight gives two moves: full price and keep it, or half price and lose it. Without it there's one move. That's a normal graph with 2n vertices and at most 3m edges, and no price is negative, so Dijkstra's algorithm is correct on it. The answer is city n with the coupon used, because using it always saves something."

#### Dry run

Example 2. K means kept, U means used. An entry `4: 2K` is city 2 with the coupon for price 4.

| Taken out | Offers that are better | Offers that are not | Heap after |
|---|---|---|---|
| 0: 1K | 2K = 4, 2U = 2, 3K = 1, 3U = 0 | none | 0: 3U, 1: 3K, 2: 2U, 4: 2K |
| 0: 3U | 4U = 9 | none | 1: 3K, 2: 2U, 4: 2K, 9: 4U |
| 1: 3K | 4K = 10, 4U = 5 (was 9) | none | 2: 2U, 4: 2K, 5: 4U, 9: 4U, 10: 4K |
| 2: 2U | none | 4U for 6, 3U for 3 | 4: 2K, 5: 4U, 9: 4U, 10: 4K |
| 4: 2K | 4K = 8 (was 10) | 4U for 6, 3K for 5, 3U for 4 | 5: 4U, 8: 4K, 9: 4U, 10: 4K |
| 5: 4U | no flights | | 8: 4K, 9: 4U, 10: 4K |
| 8: 4K | no flights | | 9: 4U, 10: 4K |
| 9: 4U | outdated, 4U has 5 | | 10: 4K |
| 10: 4K | outdated, 4K has 8 | | empty |

It prints `5`. City 3 was taken out twice as current: first without the coupon for 0, then with it for 1. The second visit, the more expensive one, led to the answer.

#### Java code

```java title="Approach 3: Dijkstra on pairs of city and coupon (recommended)"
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
    static final int KEPT = 0, USED = 1;                 // the coupon is still there, or it is gone
    static final long INF = Long.MAX_VALUE;
    static long[][] price;                               // price[coupon][city]
    static PriorityQueue<long[]> heap;                   // entries {price, city, coupon}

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

        price = new long[2][n + 1];
        for (long[] row : price) Arrays.fill(row, INF);
        heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        offer(0, 1, KEPT);
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            long paid = top[0];
            int u = (int) top[1], coupon = (int) top[2];
            if (paid > price[coupon][u]) continue;       // outdated entry
            for (int[] flight : next.get(u)) {
                offer(paid + flight[1], flight[0], coupon);
                if (coupon == KEPT) offer(paid + flight[1] / 2, flight[0], USED);
            }
        }
        System.out.println(price[USED][n]);              // every route has a flight to use it on
    }

    /** Records that this city can be reached for this price, if that is news. */
    static void offer(long paid, int city, int coupon) {
        if (paid < price[coupon][city]) {
            price[coupon][city] = paid;
            heap.add(new long[] {paid, city, coupon});
        }
    }
}
```

#### Time complexity

**O((n + m) log m).** There are 2n states, and each is handled once as current. A flight is looked at from both floors and gives at most three offers, so at most 3m + 1 = 600,001 entries go into the heap. Each heap operation costs O(log m).

That is up to 600,000 heap insertions and as many removals, each with at most 20 levels: on the order of 10^7 simple steps, which should take a fraction of a second.

This is the same order as Approach 2, not better.

#### Space complexity

**O(n + m)**: m list entries, 2(n + 1) prices, and up to 3m + 1 heap entries. An entry has three `long` values.

## 5. Comparison table

n = cities, m = flights. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. A new search for every flight | O(m · (n + m) log m) | O(m · (n + m) log m) | O(n + m) |
| 2. One search from each end | O((n + m) log m) | O((n + m) log m) | O(n + m) |
| 3. Pairs of city and coupon | O((n + m) log m) | O((n + m) log m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. A new search for every flight | Needs no new idea | Hours or minutes on large inputs | As a reference for tests |
| 2. One search from each end | Standard searches only; also gives the best price for every choice of the discounted flight | Needs the reversed network; works for one coupon only | When the interviewer asks about a flight that must be used |
| 3. Pairs of city and coupon | One search, no reversed network; easy to extend to more coupons or other rules | Up to three offers per flight; the coupon state is easy to forget somewhere | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It changes little in an algorithm that you know, and most follow-up questions only change the states.

Approach 2 is an equally good answer in speed. If you find it first, code it and mention the state idea afterwards. Don't throw away a working solution.

**Is it optimal?** In the worst case a program must look at essentially every flight, so Ω(n + m) is a lower bound. The heap adds a log factor. There are more complicated methods that lower it, but nobody expects them here.

**When another one is better in practice:** Approach 2 can answer "what would the trip cost if the coupon went on this flight?" for every flight at once.

**Where to stop:** when Example 2 gives 5 and the prices are `long`.

## 7. Interview script: code it and test it

### What I say while coding

> "I name the two states KEPT and USED, so that nobody has to remember what 0 and 1 mean."

> "All changes of a price go through one method, `offer`. It compares, stores and puts the entry into the heap. So I can't forget one of the three."

> "Prices are `long`. A route can have 99,999 flights for 10^9 each, which is close to 10^14. INF is never added to anything here, because I only go on from states that came out of the heap with a real price."

> "I compare heap entries with `comparingLong`. A subtraction cast to `int` would overflow."

> "Two entries with the same price can come out in either order. The result doesn't depend on it, since I only print the final price."

### Testing out loud

**Example 1 (normal case):** city 1 offers 2K = 3, 2U = 1, 3K = 7, 3U = 3. Then 2U comes out with 1 and offers 3U = 2. All later offers for 3U are 3 or more. Prints `2`. Correct.

**A flight that becomes free:** `2 1` / `1 2 1`. City 1 offers 2K = 1 and 2U = 0. Prints `0`. Correct.

**Several flights between two cities, and one to the same city:** `2 3` / `1 2 9` / `1 2 4` / `1 1 1`. For 2U the first flight offers 4 and the second one 2. The flight from 1 to 1 gives the new state 1U with price 0. From there, 2U is offered 9 and 4, which is no improvement. Prints `2`. Correct.

**Two answers of equal price:** `3 3` / `1 2 3` / `2 3 3` / `1 3 9`. The direct flight offers 3U = 4. City 2 with the used coupon has 1 and offers 4 as well, and 2K has 3 and offers 3 + 1 = 4. Neither is smaller. Prints `4`. Correct.

**A dead end and a city that can't be reached:** `4 3` / `1 4 6` / `2 4 1` / `1 3 1`. 4U gets 3. City 3 has no flights, and city 2 never enters the heap. Prints `3`. Correct.

**Large prices:** two flights in a row for 10^9 each, and the first one listed twice. 2U has 500,000,000 and offers 3U = 1,500,000,000. Prints `1500000000`. Correct.

**Official tests:** all three approaches print the expected output for the 12 CSES tests stored with this site. These are small. My own largest tests for the Approaches 2 and 3 have 100,000 cities and 199,998 flights, and one has a chain of 99,999 flights for 10^9 each.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One coupon, rounding, using it always helps |
| Naive idea | 4 min | One search per flight, and why it is too slow |
| Wrong shortcut | 3 min | Show with a small network that "best route first, coupon later" fails |
| Main idea | 7 min | Three parts of a route, then the state with the coupon |
| Code | 12 min | Reading, `offer`, the loop |
| Trace | 6 min | Example 2, with the two visits to city 3 |
| Challenges and follow-ups | 10 min | More coupons, rounding, why Dijkstra still works |

**Where the time should go:** into the sentence "a traveller with the coupon and one without it can't be compared". Once that is said, the code is a normal search.

**If you get stuck:**

1. Say what a traveller must know to decide about the next flight. The answer is the city and the coupon. Those are your states.
2. If states feel strange, go for Approach 2. It uses two normal searches and one loop.
3. If the result is too large, trace which offer should have given the right price, and look for the state that was thrown away.

## 9. Interviewer challenges

### About the idea

#### Why not take the cheapest route and halve its most expensive flight?

**What they are testing:** whether you check a tempting shortcut.

**How to reason:** the coupon saves about half of one flight. A route with one very expensive flight profits a lot from it, although its full price is higher.

**What I say:** "Example 2 shows that it fails. The cheapest route costs 8 and has two flights for 4, so the coupon brings it to 6. The other route costs 10, but its flight for 9 drops to 4, and the total is 5. The choice of the route depends on the coupon."

**Nuance:** halving the most expensive flight is right once the route is fixed. The mistake is only the order of the two decisions.

#### Why do you need two prices for one city? Isn't the smaller one better?

**What they are testing:** whether you understand when one state may replace another.

**How to reason:** you may throw away a traveller only if another one in the same city is at least as good in every respect: price and coupon.

**What I say:** "In Example 2 you can be in city 3 for 0 without the coupon, or for 1 with it. If I keep only the 0, the best way on costs 9. With the 1 it costs 1 + 4 = 5. With one price per city, my program printed 6 for this example."

**Nuance:** one direction does work. If the price with the coupon is not higher than the price without it, the state without it is useless. That is a possible shortcut, but it isn't needed.

#### Does Dijkstra's algorithm still work with flights for 0?

**What they are testing:** whether you know the exact condition.

**How to reason:** the proof needs that a longer path is never cheaper than its beginning. With 0 it is equal, and that is fine.

**What I say:** "Yes. The condition is that no price is negative. A flight for 1 with the coupon costs 0. When a state is taken out, later states have a price that is at least as high, and adding 0 or more can't bring it below."

**Nuance:** if you also count routes, prices of 0 do cause trouble. [[cses-investigation|Investigation]] shows why.

### About the details

#### Can you stop as soon as city n is taken out for the first time?

**What they are testing:** whether you can shorten the search without breaking it.

**How to reason:** entries come out in order of price. The first entry of city n is the cheapest state of city n.

**What I say:** "Yes. The first time that city n comes out, it's in the state USED. For any trip that arrives with the coupon kept, using it on the last flight gives a strictly smaller price, so the USED state comes out earlier. I could return at that moment."

**Nuance:** it doesn't change the worst case, because city n can be the last one. I'd leave it out unless asked, or add it with a comment.

## 10. Follow-up questions the interviewer might ask

**"You have k coupons, and each can be used on a different flight."**
The state is (city, number of coupons used), from 0 to k. From each state there are two moves per flight as long as coupons are left. The answer is the smallest price of city n over all states. O(k · (n + m) log(k · m)) time and O(k · (n + m)) space. For small k that is fine.

**"The coupon makes a flight free instead of half the price."**
Offer `paid` instead of `paid + c / 2`. Nothing else changes. Same time and space.

**"Print the route too, and say where to use the coupon."**
Store for each state the state it was improved from. Going back from (n, USED), the flight where the coupon state changes is the discounted one. O(n) more space.

**"The coupon is only valid for flights below a certain price."**
Make the second offer only if c is small enough. Now it can happen that no flight on the route allows it, so take the smaller one of `price[KEPT][n]` and `price[USED][n]`. Same complexity.

**"There are many questions: the price from 1 to x with one coupon."**
The search has computed `price[USED][x]` for every x. After one run each question is O(1). Only for x = 1 the answer is 0, without any flight.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Best route first, coupon afterwards.** Example 2 then gives 6 instead of 5.
- **One price per city.** Then a cheap state without the coupon hides a slightly more expensive one that still has it. My version of this bug prints `6` for Example 2, and the right answer `2` for Example 1 (both verified). So the official example does not show it.
- **Letting the coupon be used again.** If the offer for half price is also made in the state USED, Example 1 prints `1` and Example 2 prints `4` (verified).

### Implementation mistakes

> [!MISTAKE] INF that overflows in the two-sided solution
> With INF = `Long.MAX_VALUE`, the sum for a flight from a city that can't be reached becomes negative. For `4 3` / `1 4 6` / `2 4 5` / `1 3 1` the program prints `-9223372036854775807` instead of `3` (verified). A smaller INF, such as a quarter of the maximum, has room for the additions.

- **`int` for the price.** Three flights in a row for 10^9 each cost 2,500,000,000 with the coupon. With `int` my program printed `-1794967296` (verified).
- **Rounding up.** With `(c + 1) / 2` Example 1 prints `3` (verified). For positive whole numbers, `c / 2` rounds down.
- **Printing `price[KEPT][n]`.** That is the price without any discount, 8 in Example 2.
- **Comparing with `price[u]` of the wrong floor** in the check for outdated entries. The check must use the coupon state of the entry.

## 12. Pattern recognition

**The pattern:** a cheapest route with a special action that is available only a limited number of times. Put "how often have I used it?" into the vertex, and run the normal algorithm on the larger graph.

**Signals in the problem statement:**

- "You can only use it once", "at most k times", "one free move".
- The best decision for the next step depends on something besides the place.
- Without the special rule, the task would be a standard one.
- The special rule has few possible states, here two.

**Related problems in this list:**

- [[cses-shortest-routes-i|Shortest Routes I]]: the same search without a coupon.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: the number of flights used limits the route.
- [[cses-flight-routes|Flight Routes]]: also several prices per city, but there because k answers are wanted.
- [[nc-open-the-lock|Open the Lock]]: the vertex is a state of a machine and not a place.
- [[cses-investigation|Investigation]]: more information per city, without more states.

**Takeaway:** two situations may share one stored price only if they have the same possibilities from here on. If not, they are different vertices.

## 13. 60-second revision card

**Key insight:** "in city v with the coupon" and "in city v without it" are two different places. With this, it is a normal cheapest-route problem.

**Invariant:** when a state is taken out and is not outdated, its price is the lowest one for this city and this coupon state.

**Complexity:** O((n + m) log m) time, O(n + m) space. 2n states, at most 3m + 1 heap entries.

**Code skeleton:**

```java title="Flight Discount with Dijkstra on (city, coupon)"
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
    static final int KEPT = 0, USED = 1;
    static final long INF = Long.MAX_VALUE;
    static long[][] price;
    static PriorityQueue<long[]> heap;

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
        price = new long[2][n + 1];
        for (long[] row : price) Arrays.fill(row, INF);
        heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        offer(0, 1, KEPT);
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            long paid = top[0];
            int u = (int) top[1], coupon = (int) top[2];
            if (paid > price[coupon][u]) continue;
            for (int[] flight : next.get(u)) {
                offer(paid + flight[1], flight[0], coupon);
                if (coupon == KEPT) offer(paid + flight[1] / 2, flight[0], USED);
            }
        }
        System.out.println(price[USED][n]);
    }

    static void offer(long paid, int city, int coupon) {
        if (paid < price[coupon][city]) {
            price[coupon][city] = paid;
            heap.add(new long[] {paid, city, coupon});
        }
    }
}
```

**Main traps:**

- Best route first, coupon later: wrong.
- One price per city: wrong, although Example 1 passes.
- `long` for prices, and an INF with room if you add to it.
- The half price moves to USED, and there is no way back.

**What to say in one breath:** "I run Dijkstra's algorithm on pairs of city and coupon state. With the coupon, each flight can be bought for the full price, or for half the price and then the coupon is gone. All steps cost zero or more, so the algorithm is correct. The answer is city n with the coupon used. O((n + m) log m)."
