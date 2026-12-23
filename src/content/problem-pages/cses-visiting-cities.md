---
problemId: cses-visiting-cities
title: Visiting Cities
source: cses
sourceUrl: https://cses.fi/problemset/task/1203
difficulty: hard
patterns: [advanced-graphs, graphs, intervals]
relatedLessons: [a8-dijkstra, a8-bridges, a8-articulation-points, a8-topological-sorting, a7-priority-queues]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n cities and m one-way flights with prices. A traveller goes from city 1 to city n and picks one of the routes with the lowest total price. You don't know which one. Print the cities that the traveller visits in any case, because they are on every cheapest route. First print how many there are, then the cities in increasing order.

**Example 1** (the CSES example)

- Input: `5 6`, then the flights `1 2 3`, `1 3 4`, `2 3 1`, `2 4 5`, `3 4 1`, `4 5 8`.
- Output: `4`, then `1 3 4 5`.
- Why: the lowest price is 13. The routes 1 → 3 → 4 → 5 and 1 → 2 → 3 → 4 → 5 have it. City 2 is only on one of them.

**Example 2** (an extra example)

- Input: `7 8`, then the flights `1 2 1`, `1 3 1`, `2 5 2`, `3 5 2`, `5 4 1`, `4 7 2`, `5 7 3`, `2 6 4`.
- Output: `3`, then `1 5 7`.
- Why: the lowest price is 6. To get to 5, the traveller uses either 2 or 3. From 5 to 7 there is a direct flight for 3, and a way over 4 for 1 + 2 = 3. City 6 leads nowhere.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n and 1 ≤ c ≤ 10^9 for each flight.
- There is a route from city 1 to city n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. There is a popular solution that uses counting, and an exact one that needs only one picture. Try to find the picture.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2 on a line: put every city at the position of its lowest price from city 1.
3. Draw the flights of the cheapest routes as arcs above the line. What do you see at city 5 that you don't see at city 4?
4. Think of a slow solution first. You need it to check the fast one.
5. Write the code and trace it on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Along a cheapest route the money that was spent grows from 0 to the lowest price. Imagine a slider that moves along with it. For which reason could a route not stop in city v when the slider passes the price of v?

> [!HINT] Hint 2: the kind of tool you need
> Work out the lowest price of every city with Dijkstra's algorithm. Keep only the flights that belong to a cheapest route to city n. Each of them covers an interval on the price line, from the price of its start to the price of its end.

> [!HINT] Hint 3: almost the whole plan
> A city is certain if no interval passes over its price, and if no other city of the cheapest routes has the same price. Go through these cities in order of price and remember the farthest end of all flights so far. If this end is beyond the price of the current city, some flight passes over it. Flights to dead ends must not be included. Find out which cities lead to n by going backwards.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `1 5 7` for Example 2
- [ ] It does not print two cities that have the same price
- [ ] A flight to a dead end does not disturb the result
- [ ] It prints `1` and `1` for n = 1
- [ ] I know whether my solution can ever be wrong, and why

## 3. Interview script: understand the problem (≈4 min)

**Me:** Let me say it in my words. I look at all routes from 1 to n with the lowest price, and I want the cities that all of them have in common.

**Interviewer:** Yes.

**Me:** Then 1 and n are always in the answer. If n is 1, that's one city.

**Interviewer:** Correct.

**Me:** Can the number of cheapest routes be large?

**Interviewer:** As large as you can build it with 200,000 flights.

**Me:** Then it's exponential, and I can't go through them. If two flights have the same cities and the same price, it makes no difference here: both visit the same cities. And the output is sorted by the number of the city, not in the order of the trip?

**Interviewer:** By the number.

**Me:** Good, that's easy to forget. Let me do the second example.

```mermaid title="Example 2: seven cities, eight one-way flights"
flowchart LR
    1((1)) -->|1| 2((2))
    1 -->|1| 3((3))
    2 -->|2| 5((5))
    3 -->|2| 5
    5 -->|1| 4((4))
    4 -->|2| 7((7))
    5 -->|3| 7
    2 -->|4| 6((6))
```

**Me:** All ways lead through 5. Before 5 I can use 2 or 3, after it I can go to 7 directly or over 4. That's 2 times 2, so four cheapest routes, each for 6. What they share is 1, 5 and 7. City 6 is a dead end, so it plays no role.

**Interviewer:** What would change if the flight from 5 to 7 cost 4?

**Me:** Then only the way over 4 is a cheapest one, and 4 becomes certain. So the prices decide, not only the drawing.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | One search per city is too slow. n = 1 needs no route. |
| 1 ≤ m ≤ 2 · 10^5 | One or two searches and some passes over the flights are fine. |
| 1 ≤ c ≤ 10^9 | Prices up to about 10^14, so `long`. And each flight costs something, so prices grow strictly along a cheapest route. The exact solution needs this. |
| There is a route to n | The answer always has at least one city. |
| Sorted output | A sort at the end, or going through the cities by number. |
| Time limit 1 s | Up to 600,000 numbers to read, so `BufferedReader`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only routes with the lowest price matter | Flights that are not on such a route must be left out. |
| 1 and n belong to the answer | They need no special code if the condition is right. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Repeated flights and flights from a city to itself may appear | The statement does not forbid them. Neither changes which cities are certain. |

### Edge cases I will keep in mind

- One city: `1 1` / `1 1 1`.
- Repeated flights: `2 2` / `1 2 3` / `1 2 3`.
- Two cities with the same price: `4 4` / `1 2 1` / `1 3 1` / `2 4 1` / `3 4 1`.
- The numbers are not in the order of the trip: `4 3` / `1 3 1` / `3 2 1` / `2 4 1`.
- A dead end with the same price as a certain city: `4 4` / `1 2 1` / `2 4 1` / `1 3 1` / `1 3 1`.
- Flights that lead out of city n: `4 5` / `1 2 1` / `2 4 1` / `4 3 1` / `3 4 1` / `4 1 1`.

## 4. Think out loud: from first idea to best solution

> "A city is certain if the trip gets more expensive or impossible without it. I can test that directly, with one search per city. That's slow, but it's a safe reference. The common fast idea is counting: a city is certain if all cheapest routes go through it. The numbers are huge, so one calculates modulo a prime, and that can go wrong. So I look for a reason that doesn't need counting, and I find it by drawing the cities on a line."

### Approach 1: Close each city and search again (too slow)

#### What I say out loud

> "I compute the lowest price once. Then I close one city after another and compute the lowest price again. If it stays the same, there's a cheapest route without this city. If it goes up, or if n can't be reached at all, every cheapest route needs the city."

#### Intuition

It is the question turned into an experiment: what happens if this city is closed today?

The price comes from **Dijkstra's algorithm**. In short: always take the city with the smallest price that has not been handled, and improve the prices of its neighbours. The heap can hold **outdated** entries, for cities that got a better price later. They are skipped. The page [[cses-shortest-routes-i|Shortest Routes I]] and the lesson [[a8-dijkstra|Dijkstra's Algorithm]] have the details.

#### Algorithm

1. `best` = lowest price from 1 to n with all cities open.
2. 1 and n are certain.
3. For every other city: compute the lowest price without entering it. If it is not equal to `best`, the city is certain.
4. Go through the cities by number, so the output is sorted.

#### Why it is correct

- If the price stays `best`, the route that was found is a cheapest one and avoids the city. So the city is not certain.
- If the price is different, it can only be higher, since closing a city only removes routes. Then no route with price `best` avoids the city.

#### Dry run

Example 2, `best` = 6.

| Closed city | Lowest price to 7 | Certain? |
|---|---|---|
| 2 | 6, over 3 | no |
| 3 | 6, over 2 | no |
| 4 | 6, direct flight from 5 | no |
| 5 | no route | yes |
| 6 | 6 | no |

With 1 and 7 it prints `3` and `1 5 7`.

#### Java code

```java title="Approach 1: close each city and search again (only for small networks)"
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
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, Integer.parseInt(st.nextToken())});
        }

        long best = cheapestWithout(0, next);            // there is no city 0: nothing is closed
        List<Integer> certain = new ArrayList<>();
        for (int city = 1; city <= n; city++) {
            if (city == 1 || city == n || cheapestWithout(city, next) != best) certain.add(city);
        }
        StringBuilder out = new StringBuilder().append(certain.size()).append('\n');
        for (int city : certain) out.append(city).append(' ');
        System.out.println(out);
    }

    /** Price of the cheapest route from 1 to the last city that stays away from one city. */
    static long cheapestWithout(int closed, List<List<int[]>> next) {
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
                long offer = price[u] + flight[1];
                if (v != closed && offer < price[v]) {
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

**O(n · (n + m) log m).** That is one search with up to m + 1 heap entries for each city. For the largest input it means 10^5 searches with up to 2 · 10^5 flights: 2 · 10^10 looks at a flight, without the heap. At a rough 10^8 simple steps per second that is several minutes.

#### Space complexity

**O(n + m)**: the lists, one price array and one heap at a time.

#### The bridge to the next approach

> "A first saving: only cities on one fixed cheapest route can be certain, so I need to close only those. But that route can have 100,000 cities, so the worst case stays.
>
> The searches are almost the same each time. What I really want to know about a city v is: does every cheapest route contain it? If I knew how many cheapest routes there are in total, and how many go through v, I could compare the two numbers. And the routes through v are easy to count: ways from 1 to v, times ways from v to n."

### Approach 2: Count the routes from both ends (fast, but could be wrong)

#### What I say out loud

> "I count the cheapest routes from 1 to every city and from every city to n. For a city v on a cheapest route, the product is the number of cheapest routes through v. It's certain if the product is equal to the total. The numbers have thousands of digits, so I calculate modulo a prime. Then different numbers can look equal. To make this unlikely, I use two primes, and I pick them at random."

#### Intuition

```text
Example 2: ways from 1 (left number) and ways to 7 (right number)

city       1       2       3       5       4       7
ways    1 * 4   1 * 2   1 * 2   2 * 2   2 * 1   4 * 1
through    4       2       2       4       2       4

total 4:  1, 5 and 7 are on all of them
```

Counting cheapest routes during Dijkstra's algorithm is explained on the page [[cses-investigation|Investigation]]: a better offer replaces the number, an equal offer adds to it.

#### Algorithm

1. Pick two random primes between 10^9 and 2 · 10^9.
2. Search from 1 over the flights, and from n over the reversed flights. Store prices and numbers of routes, modulo both primes.
3. City v is reported if `fromStart[v] + toEnd[v]` is the lowest price, and if the product of the two counts equals the total for both primes.

#### Why it is correct

Or rather: how far it is correct.

- **It never misses a certain city.** If all routes go through v, the two exact numbers are equal, and so are their remainders.
- **It can report a city too many.** Let D be the number of cheapest routes that avoid v. If D is not 0 but a multiple of the modulus, v looks certain.
- **This really happens.** With D = 1,000,000,007 a program that uses only this modulus is wrong, and such a network needs only about 30 cities. Two of the official CSES tests are built like this. With only 10^9 + 7, my program printed 4 cities instead of 2 for one test, and 175 instead of 8 for another. With the two well-known primes 10^9 + 7 and 998,244,353 together, the first was right, but the second was still wrong.
- **Random primes help,** because nobody can prepare a network for primes that they don't know. D is less than 2^m, since a route is a choice of flights. So D has fewer than 200,000 / 29 ≈ 6,900 prime factors above 10^9. There are about 47 million primes in my range. So for one city the chance that both primes divide D is below 1 in 40 million. For all 10^5 cities together it is below 1 in 400, and that is a very careful bound. For real networks I expect much less, but it is not 0.

#### Dry run

Example 2. The numbers are small, so the modulus doesn't change them.

| City | `fromStart` | `toEnd` | Sum | Ways to it | Ways on from it | Product | Certain? |
|---|---|---|---|---|---|---|---|
| 1 | 0 | 6 | 6 | 1 | 4 | 4 | yes |
| 2 | 1 | 5 | 6 | 1 | 2 | 2 | no |
| 3 | 1 | 5 | 6 | 1 | 2 | 2 | no |
| 4 | 4 | 2 | 6 | 2 | 1 | 2 | no |
| 5 | 3 | 3 | 6 | 2 | 2 | 4 | yes |
| 6 | 5 | none | none | 1 | 0 | 0 | no |
| 7 | 6 | 0 | 6 | 4 | 1 | 4 | yes |

The total is 4, the ways to city 7. It prints `3` and `1 5 7`.

#### Java code

```java title="Approach 2: count from both ends, modulo two random primes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.StringTokenizer;

public class Main {
    static final long INF = Long.MAX_VALUE / 4;
    static final long[] MODS = new long[2];              // two random primes

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>(), before = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            next.add(new ArrayList<>());
            before.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            int c = Integer.parseInt(st.nextToken());
            next.get(a).add(new int[] {b, c});
            before.get(b).add(new int[] {a, c});
        }

        Random random = new Random();
        for (int i = 0; i < MODS.length; i++) MODS[i] = randomPrime(random);
        long[] fromStart = new long[n + 1], toEnd = new long[n + 1];
        long[][] waysTo = countRoutes(1, next, fromStart);        // waysTo[i][v]: number modulo MODS[i]
        long[][] waysOn = countRoutes(n, before, toEnd);
        List<Integer> certain = new ArrayList<>();
        for (int city = 1; city <= n; city++) {
            boolean all = fromStart[city] + toEnd[city] == fromStart[n];
            for (int i = 0; i < MODS.length; i++) {
                all &= waysTo[i][city] * waysOn[i][city] % MODS[i] == waysTo[i][n];
            }
            if (all) certain.add(city);
        }
        StringBuilder out = new StringBuilder().append(certain.size()).append('\n');
        for (int city : certain) out.append(city).append(' ');
        System.out.println(out);
    }

    /** Fills price with the cheapest prices from start, and returns the numbers of cheapest routes. */
    static long[][] countRoutes(int start, List<List<int[]>> lists, long[] price) {
        long[][] ways = new long[MODS.length][price.length];
        for (long[] row : ways) row[start] = 1;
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
                if (offer > price[v]) continue;
                if (offer < price[v]) {
                    price[v] = offer;
                    for (long[] row : ways) row[v] = 0;  // the routes counted so far were too expensive
                    heap.add(new long[] {offer, v});
                }
                for (int i = 0; i < MODS.length; i++) ways[i][v] = (ways[i][v] + ways[i][u]) % MODS[i];
            }
        }
        return ways;
    }

    /** A random prime between 10^9 and 2 * 10^9, found by trying divisors up to the square root. */
    static long randomPrime(Random random) {
        while (true) {
            long p = 1_000_000_001 + 2L * random.nextInt(500_000_000);
            long d = 3;
            while (d * d <= p && p % d != 0) d += 2;
            if (d * d > p) return p;
        }
    }
}
```

A product of two remainders is below 4 · 10^18, which fits into a `long`.

#### Time complexity

**O((n + m) log m)**: two searches with at most m + 1 heap entries each, and constant extra work per flight. Finding a random prime tries divisors up to about 45,000, for maybe twenty candidates. That doesn't depend on the input and is a small amount.

#### Space complexity

**O(n + m)**: the flights in both directions, two price arrays and four arrays of counts.

#### The bridge to the next approach

> "It's fast, but I don't like that it could be wrong. With exact numbers it would be right, but they can have up to 200,000 bits, and then each addition is expensive.
>
> I'm computing more than I need. I don't want to know how many routes avoid v, only if there is one. So let me ask: how can a cheapest route avoid v? On the way it passes the price of v. Either it is in another city at that price, or it is in the air. That's something I can see, without counting."

### Approach 3: Look for flights that pass over a city (recommended)

#### What I say out loud

> "I put every city at the position of its lowest price. Each cheapest route starts at 0 and ends at the lowest total price, and it moves to the right all the time. Take a city v at position p. A route that avoids v must pass p somehow: with a flight that starts before p and lands after p, or by stopping in another city that is exactly at p. If neither exists, v is certain. So I go through the cities from left to right and remember how far the flights so far have reached."

#### Intuition

```text
Example 2 on the price line (only cheapest routes to 7)

position   0       1               3       4               6
city       1       2, 3            5       4               7

1 -> 2, 3  *-------*
2, 3 -> 5          *---------------*
5 -> 4                             *-------*
4 -> 7                                     *---------------*
5 -> 7                             *-----------------------*
                                           ^
                                   passes over city 4
```

Notice three things. No line passes over position 3, and only city 5 is there, so 5 is certain. The flight from 5 to 7 passes over city 4, so 4 can be avoided. And at position 1 there are two cities, so each can be avoided by using the other, although no line passes over them.

The flight 2 → 6 is not in the picture. It would go from 1 to 5 and pass over city 5. But nobody on the way to 7 takes it. So flights that don't lead to n must be removed first.

#### Algorithm

1. Dijkstra's algorithm from city 1. Write down the cities in `order`, as they come out with their final price.
2. Go through `order` **backwards**. City n is useful. City u is useful if it has a flight to a useful city v with `price[u] + c == price[v]`. For such flights remember the largest `price[v]` in `farthest[u]`.
3. `stops` = the useful cities in increasing order of price.
4. Go through `stops` **forwards**, with `reach` = the largest `farthest` of all earlier stops. City u is certain if `reach <= price[u]` and the next stop doesn't have the same price.
5. Sort the certain cities by number and print them.

#### Why it is correct

**The flights left are the right ones.** A flight u → v with `price[u] + c == price[v]`, where v is useful, lies on a cheapest route to n: a cheapest way to u, this flight, and the fitting flights that make v useful. The other way round, each flight on a cheapest route to n is of this kind. Going backwards works, because v has a higher price than u and was handled earlier.

**If a city v at position p is not certain, we notice it.** Take a cheapest route without v. It starts at 0 and ends at the price of n. City 1 and city n are on every route, so v lies strictly between them. The route's positions only grow. So there is either a stop at exactly p, which is another useful city at the same position, or a flight from before p to after p. In the second case `reach` is larger than p.

**If we notice something, v is not certain.**

- Suppose a flight passes over p. It lies on a cheapest route. All stops of this route up to the flight are before p, and all stops after it are behind p. So v isn't on it.
- Suppose another useful city w is at position p. It lies on a cheapest route. Positions grow strictly, so this route has only one stop at p, and that is w and not v.

**Why it's enough to look at the next stop for the same price.** Let u and w be neighbours in `stops` with the same price, u first. For u, the test sees w. For w, the test on `reach` fails: u is useful and is not n, so it has a flight that lands behind p, and `farthest[u]` is larger than p. (No other useful city can have the price of n, because it would still need a flight that costs at least 1.)

**The 30-second version to say to the interviewer:**

> "I put the cities on a line by their lowest price. Cheapest routes only move to the right, because every flight costs at least 1. A route can avoid a city only by flying over its position or by stopping in another city at the same position. So a city is certain if no useful flight passes over it and no other useful city is at its position. The largest landing position so far tells me the first, the neighbour in the sorted order tells me the second."

#### Dry run

Example 2. The prices are 1: 0, 2: 1, 3: 1, 4: 4, 5: 3, 6: 5, 7: 6, and `order` is 1, 2, 3, 5, 4, 6, 7.

Backwards:

| City | Fitting flights to useful cities | Useful | `farthest` |
|---|---|---|---|
| 7 | | yes, it is n | 0 |
| 6 | none | no | 0 |
| 4 | 4 → 7 | yes | 6 |
| 5 | 5 → 4, 5 → 7 | yes | 6 |
| 3 | 3 → 5 | yes | 3 |
| 2 | 2 → 5 (2 → 6 leads to a city that is not useful) | yes | 3 |
| 1 | 1 → 2, 1 → 3 | yes | 1 |

Forwards:

| City u | `price[u]` | `reach` before | Next stop has the same price | Certain | `reach` after |
|---|---|---|---|---|---|
| 1 | 0 | 0 | no | yes | 1 |
| 2 | 1 | 1 | yes, city 3 | no | 3 |
| 3 | 1 | 3 | no | no, 3 > 1 | 3 |
| 5 | 3 | 3 | no | yes | 6 |
| 4 | 4 | 6 | no | no, 6 > 4 | 6 |
| 7 | 6 | 6 | no | yes | 6 |

It prints `3` and `1 5 7`.

#### Java code

```java title="Approach 3: flights that pass over a city (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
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

        // 1. Dijkstra from city 1. "order" gets the cities in the order in which their price is final.
        long[] price = new long[n + 1];
        Arrays.fill(price, Long.MAX_VALUE);
        price[1] = 0;
        List<Integer> order = new ArrayList<>();
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            order.add(u);
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                long offer = price[u] + flight[1];
                if (offer < price[v]) {
                    price[v] = offer;
                    heap.add(new long[] {offer, v});
                }
            }
        }

        // 2. Backwards: which cities are on a cheapest route to n, and where is the farthest next stop?
        boolean[] useful = new boolean[n + 1];
        useful[n] = true;
        long[] farthest = new long[n + 1];
        for (int i = order.size() - 1; i >= 0; i--) {
            int u = order.get(i);
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                if (useful[v] && price[u] + flight[1] == price[v]) {
                    useful[u] = true;
                    farthest[u] = Math.max(farthest[u], price[v]);
                }
            }
        }
        List<Integer> stops = new ArrayList<>();         // the useful cities, cheapest first
        for (int u : order) if (useful[u]) stops.add(u);

        // 3. Forwards: a city is certain if no flight passes over its price and no other stop has it.
        List<Integer> certain = new ArrayList<>();
        long reach = 0;                                  // farthest landing of a flight from an earlier stop
        for (int i = 0; i < stops.size(); i++) {
            int u = stops.get(i);
            boolean twin = i + 1 < stops.size() && price[stops.get(i + 1)] == price[u];
            if (reach <= price[u] && !twin) certain.add(u);
            reach = Math.max(reach, farthest[u]);
        }
        Collections.sort(certain);
        StringBuilder out = new StringBuilder().append(certain.size()).append('\n');
        for (int city : certain) out.append(city).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O((n + m) log m).** One run of Dijkstra's algorithm: each city is handled once, and at most m + 1 entries go into the heap, for O(log m) each. The backward pass looks at each flight once more, the forward pass at each city once. Sorting the answer costs O(n log n).

For the largest input these are about 4 · 10^5 looks at flights and at most 2 · 10^5 heap insertions with up to 18 levels. That is several million simple steps. It is even less than Approach 2, which needs two searches.

Often this is written as O((n + m) log n). Without repeated flights m is at most n², so log m is at most 2 log n, and the order of growth is the same.

#### Space complexity

**O(n + m)**: the lists, at most m + 1 heap entries, and a few arrays and lists with up to n entries. The reversed network isn't needed.

## 5. Comparison table

n = cities, m = flights.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Close each city | O(n · (n + m) log m) | O(n · (n + m) log m) | O(n + m) |
| 2. Count from both ends | O((n + m) log m) | O((n + m) log m), and a small chance of a wrong answer | O(n + m) |
| 3. Flights that pass over a city | O((n + m) log m) | O((n + m) log m), always right | O(n + m) |

The expected time of Approach 2 assumes the usual number of tries until a random number is prime. In theory this search has no fixed upper limit.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Close each city | Follows the statement word by word | One search per city | As a reference for tests |
| 2. Count from both ends | The idea is easy to find and to explain | Can be wrong; official tests catch fixed well-known primes; needs the reversed network | When the counts are needed anyway |
| 3. Flights that pass over a city | Exact, one search, no modulus | Three conditions to get right: useful, same price, strict comparison | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is exact, and it isn't longer than the counting solution.

If you only find Approach 2 in the interview, give it. But say yourself that it can be wrong, and why. An interviewer will value that more than silence.

**Is it optimal?** In the worst case each correct program has to look at essentially every flight, so Ω(n + m) is a lower bound. What remains is the log factor of the heap.

**When another one is better in practice:** if you also need the number of routes, the counting is done anyway. I'd still decide with Approach 3 whether a city is certain.

**Where to stop:** when Example 2 gives `1 5 7`, and you have checked the case of two cities at the same price.

## 7. Interview script: code it and test it

### What I say while coding

> "In Dijkstra's algorithm I write down the order in which the cities come out. That saves me a sort by price later."

> "The backward pass goes through this order from the end. When I look at u, all cities with a higher price are already decided."

> "`farthest` is only filled for flights to useful cities. This is where the dead ends disappear."

> "`reach <= price[u]`, with equality allowed. A flight that lands exactly in u doesn't pass over it. Usually there is one, or nobody would get to u."

> "I add the flights of u to `reach` after the test, not before. Its own flights start at u and can't pass over it."

> "At the end I sort by number, since the order by price is a different one."

### Testing out loud

**Example 1 (normal case):** the prices are 0, 3, 4, 5, 13. City 1 is certain, `reach` becomes 4 because of the flight to city 3. City 2 at 3: 4 > 3, not certain. City 3 at 4: certain, `reach` 5. City 4 at 5: certain, `reach` 13. City 5: certain. Prints `4` and `1 3 4 5`. Correct.

**One city:** `1 1` / `1 1 1`. City 1 is n, so it is useful. Its flight to itself doesn't fit, because 0 + 1 is not 0. Prints `1` and `1`. Correct.

**Repeated flights:** `2 2` / `1 2 3` / `1 2 3`. Both flights land at 3, `reach` is 3. Prints `2` and `1 2`. Correct.

**Two cities with the same price:** `4 4` / `1 2 1` / `1 3 1` / `2 4 1` / `3 4 1`. City 2 has the next stop 3 at the same price. City 3 sees `reach` = 2, which is more than 1. Prints `2` and `1 4`. Correct.

**Numbers in another order:** `4 3` / `1 3 1` / `3 2 1` / `2 4 1`. The stops are 1, 3, 2, 4, all certain. After sorting it prints `4` and `1 2 3 4`. Correct.

**A dead end with the same price:** `4 4` / `1 2 1` / `2 4 1` / `1 3 1` / `1 3 1`. City 3 has the price 1 like city 2, but it is not useful and not in `stops`. Prints `3` and `1 2 4`. Correct.

**Flights that lead out of n:** `4 5` / `1 2 1` / `2 4 1` / `4 3 1` / `3 4 1` / `4 1 1`. City 3 has the price 3. Its flight back to 4 would make 4, not 2, so it doesn't fit, and 3 is not useful. Prints `3` and `1 2 4`. Correct.

**Official tests:** all three approaches print the expected output for the 6 CSES tests stored with this site, the largest with 204 cities. For Approach 2 this was so in each of my runs, but its primes are random. My own largest tests for the Approaches 2 and 3 have 10^5 cities.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Only cheapest routes, sorted output, n = 1 |
| Naive idea | 3 min | Close a city and search again |
| Counting | 6 min | The product, and why a modulus can fail |
| The line | 8 min | Flights that pass over, cities at the same price, dead ends |
| Code | 12 min | Search with order, backward pass, forward pass |
| Trace | 5 min | Example 2, both passes |
| Challenges and follow-ups | 7 min | Zero prices, flights instead of cities |

**Where the time should go:** into the drawing on the line. After it, both passes are short loops.

**If you get stuck:**

1. Code the counting solution, and say what its weakness is. It is a working answer for almost all networks.
2. To find the exact idea, ask: "Show me a cheapest route that avoids v. Where is it when it has spent exactly the price of v?"
3. If a certain city is missing from your output, print all flights that pass over it. Often one of them leads to a dead end.

## 9. Interviewer challenges

### About the idea

#### Is the counting solution correct?

**What they are testing:** whether you know the difference between "accepted" and "correct".

**How to reason:** equal numbers have equal remainders, but equal remainders don't mean equal numbers.

**What I say:** "Not with certainty. If the number of routes that avoid a city is a multiple of the modulus, the city is reported by mistake. For a fixed prime, one can build such a network with about 30 cities by doubling the routes step by step. I built one for the product of two well-known primes as well, with 64 cities, and the program with these two primes failed on it. Random primes make it very unlikely. The solution with the line doesn't have the problem at all."

**Nuance:** the same doubt applies to all solutions that compare hashes. Often a tiny chance is acceptable. But if an exact solution costs the same, there's no reason to take the risk.

#### What changes if flights can cost 0?

**What they are testing:** whether you know where "at least 1" is used.

**How to reason:** with 0, several cities of one route can be at the same position.

**What I say:** "Then two cities at the same position could both be certain: 1 → 2 for 1, 2 → 3 for 0, 3 → 4 for 1. My test would reject both. The idea can be saved if the position is not the price but the place in a topological order of the useful flights. Every flight then goes strictly to the right again, and no two cities share a position."

**Nuance:** a topological order exists only if no circle costs 0. That version would work here too: each city has its own position, and the test for the same price disappears.

#### This looks like critical points of a graph. Can you use that?

**What they are testing:** whether you connect it with a known technique.

**How to reason:** a certain city cuts the useful network into a part before it and a part after it.

**What I say:** "Yes. If I take only the useful flights and forget their direction, a city between 1 and n is certain exactly if removing it separates 1 from n. That's an articulation point, and it can be found with one depth-first search. If v is certain, all other useful cities are strictly before or strictly behind it, and no flight connects the two sides. If it isn't certain, some route avoids it and still connects 1 and n. But the depth-first search needs low values and maybe an own stack for deep networks. The line is easier."

**Nuance:** see [[a8-articulation-points|the lesson on articulation points]] and [[a8-bridges|the one on bridges]]. An articulation point has to separate 1 from n, and not only some other city. In directed graphs in general, such vertices are called dominators, and the general algorithm is more complicated.

### About the details

#### Why the backward pass? Isn't "the price fits" enough?

**What they are testing:** the most frequent mistake in the exact solution.

**How to reason:** a flight can fit the prices and still lead away from n.

**What I say:** "It isn't enough. The flight 2 → 6 in Example 2 fits: 1 + 4 = 5. It goes from position 1 to 5 and passes over city 5. Without the backward pass, my program prints only 1 and 7. City 5 is missing."

**Nuance:** a second search from n over the reversed flights would do the same job: a flight is useful if price from 1, plus c, plus price to n is the lowest price. That's fine too, but it needs the reversed lists and a second heap.

## 10. Follow-up questions the interviewer might ask

**"Which flights are certainly used?"**
A useful flight u → v is certain if no other useful flight overlaps its interval on the line. Then u and v are both certain, they are neighbours among the stops, and there is only one useful flight between them. One more pass over the stops. Two equal flights exclude each other. O((n + m) log m) in total.

**"Which cities may be visited on a cheapest route?"**
That is the list `stops`. It is ready after the backward pass.

**"For each city, print if closing it makes the trip more expensive, and by how much."**
The first part is the same question. The second part needs the cheapest route that avoids the city, which can use flights that don't fit. For the cities of one cheapest route this is the replacement paths problem, and it is much harder in directed networks. The safe answer is one search for each certain city.

**"The network is undirected."**
Store each flight in both directions. The rest stays the same: only one direction of a flight can fit the prices, because the price grows strictly.

**"All flights cost the same."**
Then breadth-first search replaces the heap, and the position is the number of flights. A flight always goes exactly one step to the right, so it can't pass over a city. City v is certain if it is the only useful city with its distance. O(n + m).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing the cities of one cheapest route.** It contains all certain cities, but maybe others too. In Example 2 it would include 2 or 3.
- **Forgetting the dead ends.** Example 2 then gives `2` and `1 7` (verified).
- **Trusting one modulus.** With 10^9 + 7 alone, two of the six stored official tests fail (verified).

### Implementation mistakes

> [!MISTAKE] No check for two cities at the same price
> If only `reach` is tested, the first of the two cities is reported, because nothing passes over it. The diamond `4 4` / `1 2 1` / `1 3 1` / `2 4 1` / `3 4 1` gives `3` and `1 2 4` instead of `2` and `1 4` (verified). Example 1 does not contain two such cities, so it can't show this bug.

- **`reach < price[u]` instead of `<=`.** Then each city that a flight lands in is rejected, and also city 1 with 0 < 0. Both examples print `0` (verified).
- **No sorting at the end.** For `4 3` / `1 3 1` / `3 2 1` / `2 4 1` the program prints `1 3 2 4` (verified). Both examples of this page come out sorted by chance.
- **Comparing prices without checking that the city can be reached.** Going only through `order` avoids this: it contains only reachable cities, so "largest `long` plus c" is never computed.
- **`int` for `reach` or `farthest`.** They are prices, so they need `long`.

## 12. Pattern recognition

**The pattern:** "on every best path" on a graph whose best paths have a common order. Put the vertices on a line by distance, treat edges as intervals, and look for positions that nothing passes over.

**Signals in the problem statement:**

- "Certainly", "in any case", "on all shortest paths".
- The number of best paths can be exponential.
- All weights are positive, so distances grow strictly along a path.
- A count could be compared, but only modulo something.

**Related problems in this list:**

- [[cses-investigation|Investigation]]: other questions about all cheapest routes.
- [[cses-shortest-routes-i|Shortest Routes I]]: the search that gives the positions.
- [[cses-necessary-cities|Necessary Cities]]: cities that cut a network apart, without prices.
- [[nc-partition-labels|Partition Labels]]: the same sweep with "farthest end so far" on a string.
- [[nc-merge-intervals|Merge Intervals]]: intervals on a line, and the gaps between them.

**Takeaway:** to find out if a path can avoid a point, don't count the paths. Ask what a path that avoids it would look like.

## 13. 60-second revision card

**Key insight:** put cities at the position of their lowest price. A route avoids v only by flying over its position or by stopping in another city at the same position.

**Invariant:** before stop u is tested, `reach` is the farthest landing position of all useful flights that start at earlier stops.

**Complexity:** O((n + m) log m) time, O(n + m) space, one search and two passes.

**Code skeleton:**

```java title="Visiting Cities with a sweep over the price line"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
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
        Arrays.fill(price, Long.MAX_VALUE);
        price[1] = 0;
        List<Integer> order = new ArrayList<>();
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;
            order.add(u);
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                long offer = price[u] + flight[1];
                if (offer < price[v]) {
                    price[v] = offer;
                    heap.add(new long[] {offer, v});
                }
            }
        }
        boolean[] useful = new boolean[n + 1];
        useful[n] = true;
        long[] farthest = new long[n + 1];
        for (int i = order.size() - 1; i >= 0; i--) {
            int u = order.get(i);
            for (int[] flight : next.get(u)) {
                int v = flight[0];
                if (useful[v] && price[u] + flight[1] == price[v]) {
                    useful[u] = true;
                    farthest[u] = Math.max(farthest[u], price[v]);
                }
            }
        }
        List<Integer> stops = new ArrayList<>();
        for (int u : order) if (useful[u]) stops.add(u);
        List<Integer> certain = new ArrayList<>();
        long reach = 0;
        for (int i = 0; i < stops.size(); i++) {
            int u = stops.get(i);
            boolean twin = i + 1 < stops.size() && price[stops.get(i + 1)] == price[u];
            if (reach <= price[u] && !twin) certain.add(u);
            reach = Math.max(reach, farthest[u]);
        }
        Collections.sort(certain);
        StringBuilder out = new StringBuilder().append(certain.size()).append('\n');
        for (int city : certain) out.append(city).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Leave out flights that don't lead to n.
- Two useful cities at the same price: neither is certain.
- `reach <= price`, and update `reach` after the test.
- Sort the output by city number.

**What to say in one breath:** "Dijkstra gives every city a position on a line. Going backwards I mark the cities that lead to n on a cheapest route. Then I go from left to right with the farthest landing so far. A city is certain if no useful flight passes over it and no other useful city has its price. It's exact, in O((n + m) log m)."
