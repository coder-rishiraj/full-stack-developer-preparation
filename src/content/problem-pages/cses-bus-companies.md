---
problemId: cses-bus-companies
title: Bus Companies
source: cses
sourceUrl: https://cses.fi/problemset/task/3158
difficulty: medium
patterns: [advanced-graphs, graphs, heap]
relatedLessons: [a8-dijkstra, a8-graph-representation, a7-priority-queues, a8-bipartite]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n cities and m bus companies. Each company serves a list of cities and sells one kind of ticket for a fixed price. With a ticket of a company you can travel from any of its cities to any other of its cities. You start in city 1. For every city, print the lowest total price of the tickets that you need to get there.

**Example 1** (the CSES example)

- Input: `5 3`, the ticket prices `4 3 2`, then the companies: `3` cities `1 4 3`, `2` cities `5 1`, `4` cities `2 3 4 5`.
- Output: `0 5 4 4 3`
- Why: cities 3 and 4 need a ticket of the first company for 4, and city 5 one of the second company for 3. For city 2, go to 5 for 3 and then use the third company for 2 more.

**Example 2** (an extra example)

- Input: `6 4`, the ticket prices `5 2 2 1`, then the companies: `3` cities `1 2 3`, `2` cities `1 4`, `3` cities `3 4 5`, `2` cities `3 6`.
- Output: `0 5 4 2 4 5`
- Why: city 3 is served by the first company for 5. But going to 4 for 2 and then on with the third company for 2 costs only 4.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^5 and 1 ≤ c ≤ 10^9 for each ticket price.
- 2 ≤ k ≤ n for the number k of cities of a company, and these cities are distinct.
- The sum of all k is at most 2 · 10^5.
- Every city can be reached from city 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The question sounds like a well-known one. The trap is in the size of what you would build for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 2 by hand. Write down each ticket that you buy, and the total price at that moment.
3. Suppose one company serves 100,000 cities. How many pairs of cities can its ticket be used for?
4. In your solution by hand, did you ever want to buy the ticket of the same company a second time?
5. Write the code and trace it on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A company that serves 1,000 cities gives almost a million possible rides, but they all have the same price and use the same ticket. Which information about the company is enough?

> [!HINT] Hint 2: the kind of tool you need
> Treat a company like a place that you can enter and leave. Entering costs the ticket, leaving is free. Then a ride is two steps, and the number of connections is only the total length of the lists. Lowest prices in such a network can be found with a priority queue.

> [!HINT] Hint 3: almost the whole plan
> Each ticket has to be bought only once, in the cheapest city from which you can use it. Keep the bought tickets in a priority queue, ordered by the total money spent. Take out the cheapest ticket. All its cities that have no price yet get this price. From each of these new cities, buy the tickets of all companies that were not bought before.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `0 5 4 2 4 5` for Example 2
- [ ] It would survive two companies that both serve all 100,000 cities
- [ ] I read the input in the right order: all ticket prices come first
- [ ] I can say why no ticket is needed twice
- [ ] The total price is stored in a type that can hold 10^14

## 3. Interview script: understand the problem (≈4 min)

**Me:** I pay per ticket, not per distance. If I have a ticket, can I use it for several rides?

**Interviewer:** The statement says that it allows travelling between any two cities of the company. Does it matter for the lowest price?

**Me:** Let me see. If I ride from A to B and later from C to D with the same company, all four cities are on its list. So I could have gone from A to D directly with the first ride. A second ride with the same company never helps, whether it's free or not. Good, then I don't have to know.

**Interviewer:** Nice. What about the direction?

**Me:** "Between any two cities" means both directions. And is the order of the cities in a list a route, like stops of a line?

**Interviewer:** No, it's only a list. Each city is connected with each other one.

**Me:** Then a small remark on the input. First come all ticket prices on one line. After that there are two lines per company: the number of cities, and the cities. I have to print a price for every city, also for city 1, which is 0.

**Interviewer:** Yes. Take your second example.

```mermaid title="Example 2: companies as boxes, each connected with its cities"
flowchart LR
    C1((1)) --- A["company 1, ticket 5"]
    C1 --- B["company 2, ticket 2"]
    A --- C2((2))
    A --- C3((3))
    B --- C4((4))
    C4 --- C["company 3, ticket 2"]
    C --- C3
    C --- C5((5))
    C3 --- D["company 4, ticket 1"]
    D --- C6((6))
```

**Me:** From 1, a ticket for 2 brings me to 4. There I buy the ticket of company 3, so for 4 in total I'm in 3 or 5. That's better than the direct ticket to 3 for 5. City 2 is only served by company 1, so it costs 5. City 6 needs company 4, starting in city 3: 4 + 1 = 5.

**Interviewer:** Good. And how large can one company be?

**Me:** It can serve all n cities, and there can be two such companies, since the lists together may have 200,000 entries. That's the case I have to be careful with.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^5 | Work close to linear is needed. |
| Sum of all k ≤ 2 · 10^5 | The lists can be read completely, maybe more than once. But the number of pairs inside a list can be 5 · 10^9. |
| 1 ≤ c ≤ 10^9 | No negative prices. A way can need up to 99,999 tickets, so a price can be close to 10^14, and I use `long`. |
| 2 ≤ k ≤ n | Each company connects something. Since m ≥ 1, n must be at least 2, although the first line of the constraints allows 1. |
| Every city can be reached | No special output for unreachable cities. |
| Time limit 1 s | A line can have 10^5 numbers. `BufferedReader` with `StringTokenizer` handles this. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A ticket works in both directions and between all pairs | The list order has no meaning. |
| Whether a ticket can be used again doesn't matter | I can treat each ride as one purchase. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two companies may serve the same cities for different prices | The statement does not forbid it. The cheaper one then wins by itself. |

### Edge cases I will keep in mind

- The smallest input: `2 1` / `7` / `2` / `2 1`.
- Companies that serve the same cities: `3 3` / `9 2 9` / `3` / `1 2 3` / `3` / `3 2 1` / `2` / `1 3`.
- Two cheap tickets beat one expensive ticket: `3 3` / `10 1 1` / `2` / `1 3` / `2` / `1 2` / `2` / `2 3`.
- Large prices, and two equal companies: `3 3` / `1000000000 1000000000 1000000000` / `2` / `1 2` / `2` / `2 3` / `2` / `2 3`.
- Two companies that each serve all 100,000 cities.

## 4. Think out loud: from first idea to best solution

> "Cities, connections with prices, lowest price from one start: that's Dijkstra's algorithm. The direct way is to connect all pairs of cities of a company. That's correct, but one large company makes billions of connections. So I give each company its own node. Then I look at what the search really does with these nodes, and see that the cities don't need to be in the heap at all."

### Approach 1: Connect all pairs of cities (too slow)

#### What I say out loud

> "For each company, I connect each of its cities with each other one, for the ticket price. Then I have a normal network, and I run Dijkstra's algorithm from city 1."

#### Intuition

A ride from a to b with company c is one connection a → b with the price of c. In short, **Dijkstra's algorithm** always takes the city with the lowest price that has not been handled, and offers "its price plus the connection" to its neighbours. A **heap** gives out the lowest price. A heap entry can be **outdated**, if the city got a better price later. Such an entry is skipped when it comes out, which is called lazy deletion. The page [[cses-shortest-routes-i|Shortest Routes I]] and the lesson [[a8-dijkstra|Dijkstra's Algorithm]] explain why this is right.

```text
Example 2: one connection for each pair

company 1 (5):  1-2  1-3  2-3
company 2 (2):  1-4
company 3 (2):  3-4  3-5  4-5
company 4 (1):  3-6

k cities give k * (k - 1) / 2 pairs:  3 -> 3,  100 -> 4,950,
100,000 -> 4,999,950,000
```

#### Algorithm

1. For each company, for each ordered pair (a, b) of different cities: add b with the ticket price to the list of a.
2. Run Dijkstra's algorithm from city 1.
3. Print the prices of all cities.

#### Why it is correct

- Each way through this network is a series of rides, and its price is the sum of the tickets.
- Each series of rides is such a way. So the lowest prices are the same. Using a ticket for a second ride doesn't give anything new, as I saw while clarifying.

#### Dry run

Example 2. An entry `4: 3` is city 3 for price 4.

| Taken out | Offers that are better | Heap after |
|---|---|---|
| 0: 1 | city 2 for 5, city 3 for 5, city 4 for 2 | 2: 4, 5: 2, 5: 3 |
| 2: 4 | city 3 for 4 (was 5), city 5 for 4 | 4: 3, 4: 5, 5: 2, 5: 3 |
| 4: 3 | city 6 for 5 | 4: 5, 5: 2, 5: 3, 5: 6 |
| 4: 5 | none | 5: 2, 5: 3, 5: 6 |
| 5: 6 | none | 5: 2, 5: 3 |
| 5: 2 | none | 5: 3 |
| 5: 3 | outdated, city 3 has 4 | empty |

It prints `0 5 4 2 4 5`. Entries with the same price can come out in another order. The final prices are the same.

#### Java code

```java title="Approach 1: connect all pairs of cities (only for small companies)"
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
        st = new StringTokenizer(in.readLine());
        int[] ticket = new int[m + 1];
        for (int c = 1; c <= m; c++) ticket[c] = Integer.parseInt(st.nextToken());
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, ticket price}
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int c = 1; c <= m; c++) {
            int k = Integer.parseInt(in.readLine().trim());
            int[] cities = new int[k];
            st = new StringTokenizer(in.readLine());
            for (int i = 0; i < k; i++) cities[i] = Integer.parseInt(st.nextToken());
            addPairs(cities, ticket[c], next);
        }

        long[] price = new long[n + 1];
        Arrays.fill(price, Long.MAX_VALUE);
        price[1] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            for (int[] ride : next.get(u)) {
                long offer = price[u] + ride[1];
                if (offer < price[ride[0]]) {
                    price[ride[0]] = offer;
                    heap.add(new long[] {offer, ride[0]});
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(price[city]).append(' ');
        System.out.println(out);
    }

    /** One ride from every city of a company to every other city of it. */
    static void addPairs(int[] cities, int ticket, List<List<int[]>> next) {
        for (int a : cities) {
            for (int b : cities) {
                if (a != b) next.get(a).add(new int[] {b, ticket});
            }
        }
    }
}
```

#### Time complexity

**O(P log P)**, where P is the number of ordered pairs, the sum of k · (k − 1) over all companies. Each connection is stored, looked at once, and can add a heap entry.

With two companies that serve all 10^5 cities, P is about 2 · 10^10. At a rough 10^8 simple steps per second, building the lists alone would take minutes.

#### Space complexity

**O(P)**. This is the harder limit here: 2 · 10^10 stored pairs would need hundreds of gigabytes. The program runs out of memory long before the time becomes the problem.

#### The bridge to the next approach

> "For a company with k cities, the input has k numbers, and I turn them into about k² connections. All of them say the same: 'with this ticket you can get to any of these cities'. What information do I really need? Which cities can enter the company, and which can be left from it. That's k numbers each.
>
> So I put a node in the middle. Think of the inside of the bus. Getting on costs the ticket. Getting off is free. Then a ride a → b is a → bus → b."

### Approach 2: A node for each company

#### What I say out loud

> "The network gets n + m nodes: the cities and the companies. From each city there's a connection to each company that serves it, for the ticket price. From each company there's a connection to each of its cities, for 0. The number of connections is 2 times the sum of all k, so at most 400,000. No price is negative, so Dijkstra's algorithm works. At the end I print the prices of the cities only."

#### Intuition

```text
A company with 4 cities

all pairs: 6 lines, k * (k - 1) / 2      with a node: 4 lines, k

    1 ------- 2                              1       2
    | \     / |                               \     /
    |   \ /   |                                [bus]
    |   / \   |                               /     \
    | /     \ |                              3       4
    3 ------- 4
```

An extra node for a property that many vertices share is a standard trick. On the page [[nc-gcd-traversal|Greatest Common Divisor Traversal]] the shared property is a prime factor. Here it is a bus company. Each connection leads between a city and a company, never between two cities. A graph with two groups like this is called [[a8-bipartite|bipartite]].

#### Algorithm

1. Cities are the nodes 1 to n. Company c is node n + c.
2. For each city v of company c: add v → n + c for the ticket price, and n + c → v for 0.
3. Run Dijkstra's algorithm from node 1.
4. Print the prices of the nodes 1 to n.

#### Why it is correct

- A ride from a to b with company c is a → n + c → b, and costs the ticket plus 0. So all rides are possible for the right price.
- The other way round, a company node can only be entered for the ticket price and only be left to a city of this company. So the network allows nothing else.
- Connections for 0 are fine for Dijkstra's algorithm. It only needs that no price is negative.

#### Dry run

Example 2. Nodes 1 to 6 are cities. I write `co 1` to `co 4` for the nodes 7 to 10.

| Taken out | Offers that are better | Heap after |
|---|---|---|
| 0: city 1 | co 1 for 5, co 2 for 2 | 2: co 2, 5: co 1 |
| 2: co 2 | city 4 for 2 | 2: city 4, 5: co 1 |
| 2: city 4 | co 3 for 4 | 4: co 3, 5: co 1 |
| 4: co 3 | city 3 for 4, city 5 for 4 | 4: city 3, 4: city 5, 5: co 1 |
| 4: city 3 | co 4 for 5 (co 1 for 9 is not better) | 4: city 5, 5: co 1, 5: co 4 |
| 4: city 5 | none | 5: co 1, 5: co 4 |
| 5: co 4 | city 6 for 5 | 5: co 1, 5: city 6 |
| 5: co 1 | city 2 for 5 | 5: city 6, 5: city 2 |
| 5: city 6 | none | 5: city 2 |
| 5: city 2 | none | empty |

It prints `0 5 4 2 4 5`. There were 10 entries for 10 nodes, and none was outdated.

#### Java code

```java title="Approach 2: a node for each company"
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
        st = new StringTokenizer(in.readLine());
        int[] ticket = new int[m + 1];
        for (int c = 1; c <= m; c++) ticket[c] = Integer.parseInt(st.nextToken());
        // Nodes 1..n are the cities, node n + c is the inside of a bus of company c.
        List<List<int[]>> next = new ArrayList<>();      // next.get(a) holds pairs {b, price}
        for (int i = 0; i <= n + m; i++) next.add(new ArrayList<>());
        for (int c = 1; c <= m; c++) {
            int k = Integer.parseInt(in.readLine().trim());
            st = new StringTokenizer(in.readLine());
            for (int i = 0; i < k; i++) {
                int city = Integer.parseInt(st.nextToken());
                next.get(city).add(new int[] {n + c, ticket[c]});    // get on: buy the ticket
                next.get(n + c).add(new int[] {city, 0});            // get off: free
            }
        }

        long[] price = new long[n + m + 1];
        Arrays.fill(price, Long.MAX_VALUE);
        price[1] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            int u = (int) top[1];
            if (top[0] > price[u]) continue;             // outdated entry
            for (int[] step : next.get(u)) {
                long offer = price[u] + step[1];
                if (offer < price[step[0]]) {
                    price[step[0]] = offer;
                    heap.add(new long[] {offer, step[0]});
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(price[city]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

Let S be the sum of all k, at most 2 · 10^5. **O(S + (n + m) log(n + m)).**

- The network has 2S connections, and each is looked at once.
- In this network each node enters the heap only once. All ways into a company cost the same ticket, and cities come out in order of price. So the first city that offers a price to a company makes the best offer. In the same way the first company that reaches a city is the best one, since leaving is free.
- So there are n + m entries, for O(log(n + m)) each. In general Dijkstra's algorithm could have one entry per connection. That would give O((n + m + S) log S), which would be fast enough as well.

For the largest input that is 400,000 looks at connections and at most 200,000 heap entries with up to 18 levels: several million simple steps.

#### Space complexity

**O(n + m + S)**: the lists have 2S entries, the price array and the heap at most n + m.

#### The bridge to the next approach

> "This is a good solution, and I could give it. But the dry run shows something. After company 2 came out for 2, city 4 went into the heap for 2 and came out at once. That's always so: leaving is free, so a city has the same price as its company, and nothing in the heap is cheaper. Putting the cities into the heap tells me nothing new.
>
> So when a company comes out, its new cities are already final. I can handle them right there, in the same step. Then only companies are in the heap."

### Approach 3: Only tickets in the heap (recommended)

#### What I say out loud

> "The heap holds bought tickets, ordered by all money spent so far, this ticket included. I take out the cheapest one. All its cities without a price get this price, and it's final. In each of these new cities I buy the tickets of all companies that I don't have yet, for the current price plus the ticket. Each ticket is bought once, each list is read once."

#### Intuition

Imagine many travellers who start in city 1 and do everything possible, in order of money spent. When the first of them gets to a city, nobody can get there for less later. This traveller buys every ticket that nobody has bought before. A ticket that somebody has already was bought in a city that was at least as cheap, so buying it again is a waste.

```text
Example 2: the tickets in the order in which they are used

spent 0   start:      new city 1         buys co 1 (5), co 2 (2)
spent 2   company 2:  new city 4         buys co 3 (2 + 2 = 4)
spent 4   company 3:  new cities 3, 5    city 3 buys co 4 (4 + 1 = 5)
spent 5   company 1:  new city 2         nothing left to buy
spent 5   company 4:  new city 6         nothing left to buy
```

Notice that each company appears in one line and each city is new in one line. So the total work is the length of the lists.

#### Algorithm

1. Store the cities of each company, and the companies of each city.
2. To start without a special case: company 0 is a pretended company that serves only city 1, for free. Put (0, company 0) into the heap.
3. Take out the entry (spent, company) with the smallest `spent`.
4. For each city of this company that has no price yet: its price is `spent`. For each company c of this city that is not bought yet: mark it as bought and add (spent + ticket of c, c).
5. When the heap is empty, print all prices.

#### Why it is correct

- **Entries come out in increasing order of `spent`.** A new entry costs at least 1 more than the one that is being handled.
- **Invariant:** when a city gets its price, this is its lowest price. The proof goes in the order of the prices. Take a city v and its cheapest series of tickets, with the total T. The last ticket is from company c and was bought in a city u, with price T minus the ticket, which is less than T. By the invariant u got this price earlier. At that moment ticket c was bought, or it had been bought already in a city that was not more expensive. So c is in the heap with at most T. When it comes out, v has a price or gets one, and it is at most T. It can't be less than T, because each price in this program is paid by a real series of tickets.
- **Buying once is enough.** The first city that buys c has the lowest price of all cities of c, since cities get their prices in increasing order.
- **Every city gets a price,** since all can be reached.

**The 25-second version to say to the interviewer:**

> "I process tickets in order of total money spent. The first ticket that brings me to a city is the cheapest way there. A company's ticket only has to be bought once, in its cheapest city, and this is the first one that gets a price. So the heap has one entry per company, each list is read once, and the time is the sum of the lists plus m log m."

#### Dry run

Example 2.

| Taken out | New cities and their price | Tickets bought | Heap after |
|---|---|---|---|
| 0: company 0 | city 1 for 0 | co 1 for 5, co 2 for 2 | 2: co 2, 5: co 1 |
| 2: company 2 | city 4 for 2 (city 1 has a price) | co 3 for 4 | 4: co 3, 5: co 1 |
| 4: company 3 | cities 3 and 5 for 4 (city 4 has a price) | co 4 for 5 | 5: co 1, 5: co 4 |
| 5: company 1 | city 2 for 5 (1 and 3 have a price) | none | 5: co 4 |
| 5: company 4 | city 6 for 5 (city 3 has a price) | none | empty |

It prints `0 5 4 2 4 5`. There were 5 entries instead of 10. City 3 did not get the 5 of company 1, because company 3 came first. The last two rows could also come in the other order, with the same result.

#### Java code

```java title="Approach 3: only tickets in the heap (recommended)"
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
    static final long UNKNOWN = -1;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        st = new StringTokenizer(in.readLine());
        int[] ticket = new int[m + 1];
        for (int c = 1; c <= m; c++) ticket[c] = Integer.parseInt(st.nextToken());
        int[][] cities = new int[m + 1][];
        List<List<Integer>> companies = new ArrayList<>();           // companies that serve each city
        for (int i = 0; i <= n; i++) companies.add(new ArrayList<>());
        for (int c = 1; c <= m; c++) {
            cities[c] = new int[Integer.parseInt(in.readLine().trim())];
            st = new StringTokenizer(in.readLine());
            for (int i = 0; i < cities[c].length; i++) {
                cities[c][i] = Integer.parseInt(st.nextToken());
                companies.get(cities[c][i]).add(c);
            }
        }
        cities[0] = new int[] {1};                       // a pretended free company that brings us to city 1

        long[] price = new long[n + 1];
        Arrays.fill(price, UNKNOWN);
        boolean[] bought = new boolean[m + 1];
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 0});                     // {all money spent, this ticket included; company}
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            for (int city : cities[(int) top[1]]) {
                if (price[city] != UNKNOWN) continue;    // somebody cheaper was here before
                price[city] = top[0];
                for (int c : companies.get(city)) {
                    if (bought[c]) continue;             // bought in a city that is at least as cheap
                    bought[c] = true;
                    heap.add(new long[] {top[0] + ticket[c], c});
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(price[city]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n + S + m log m)**, where S is the sum of all k.

- Each company goes into the heap once, so there are m + 1 entries, for O(log m) each.
- Each list of cities is read once, when its company comes out: S steps in total.
- Each city gets its price once and then goes through its companies. All these lists together have S entries as well.

For the largest input that is about 4 · 10^5 list steps and 10^5 heap entries with up to 17 levels: a few million simple steps. Reading the input takes a similar amount of work.

#### Space complexity

**O(n + m + S)**: the lists in both directions, the price array, the marks, and at most m heap entries. No entry is ever outdated.

## 5. Comparison table

n = cities, m = companies, S = sum of the lengths of all city lists, P = number of ordered pairs of cities within the companies. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Connect all pairs | O(P log P) | O(P log P), P up to 2 · 10^10 | O(P) |
| 2. A node for each company | O(S + (n + m) log(n + m)) | O(S + (n + m) log(n + m)) | O(n + m + S) |
| 3. Only tickets in the heap | O(n + S + m log m) | O(n + S + m log m) | O(n + m + S) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Connect all pairs | A normal network, no new idea | Too much memory for one large company | When all companies are small |
| 2. A node for each company | Standard search on a cleverly built network; works also if getting on or off has its own price | Twice as many heap entries; numbers of nodes to keep apart | When the rules may change |
| 3. Only tickets in the heap | Short loop, one entry per company, no outdated entries | Uses that all rides of a company cost the same | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, if you can explain why a ticket is bought once. Approach 2 is an equally acceptable answer. It is easier to defend, because it is the standard algorithm on a different network.

**Is it optimal?** In the worst case a correct program has to read essentially the whole input, so Ω(n + m + S) is a lower bound. What remains is the sorting of tickets by price, with its log factor.

**When another one is better in practice:** if a ride has its own price besides the ticket, for example a fee for leaving in a certain city, only Approach 2 still fits directly.

**Where to stop:** when one of the two gives `0 5 4 2 4 5`, and you have said why two companies with all cities are no problem.

## 7. Interview script: code it and test it

### What I say while coding

> "The ticket prices come first, all in one line. I store them from index 1, so that company c has index c."

> "I store the lists in both directions: cities per company, and companies per city. Each number of the input is stored twice, so it stays linear."

> "Company 0 is a small trick. It serves only city 1 and costs nothing. So the start is an entry like any other, and I don't have to write the inner loop twice."

> "A price of −1 means that the city has no price yet. I can't use 0, because that's the real price of city 1."

> "I mark a ticket as bought when it goes into the heap. The first time is the best time, so there's no need to compare prices later."

### Testing out loud

**Example 1 (normal case):** city 1 buys company 1 for 4 and company 2 for 3. Company 2 comes out: city 5 gets 3 and buys company 3 for 5. Company 1 comes out with 4: cities 4 and 3 get 4. Company 3 comes out with 5: city 2 gets 5, the others have a price. Prints `0 5 4 4 3`. Correct.

**The smallest input:** `2 1` / `7` / `2` / `2 1`. City 1 buys the ticket for 7. City 2 gets 7, and city 1 keeps its 0. Prints `0 7`. Correct.

**Companies with the same cities:** `3 3` / `9 2 9` / `3` / `1 2 3` / `3` / `3 2 1` / `2` / `1 3`. City 1 buys all three. The second company comes out first, with 2, and gives a price to the cities 3 and 2. The other two find no city without a price. Prints `0 2 2`. Correct.

**Two cheap tickets:** `3 3` / `10 1 1` / `2` / `1 3` / `2` / `1 2` / `2` / `2 3`. City 1 buys company 1 for 10 and company 2 for 1. City 2 gets 1 and buys company 3 for 2. City 3 gets 2. Company 1 comes out last and changes nothing. Prints `0 1 2`. Correct.

**Large prices and equal companies:** `3 3` / `1000000000 1000000000 1000000000` / `2` / `1 2` / `2` / `2 3` / `2` / `2 3`. City 2 gets 10^9 and buys both other tickets for 2 · 10^9. One of them reaches city 3, the other one finds nothing new. Prints `0 1000000000 2000000000`. Correct.

**Two companies with all 100,000 cities:** both tickets are bought in city 1. The cheaper one gives a price to all other cities, the other one reads its list in vain. That's 200,000 steps. This case is in my tests, with the tickets 8 and 5: all cities but the first print 5.

**Official tests:** all three approaches print the expected output for the 4 CSES tests stored with this site, the largest with 100 cities and 100 companies.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What a ticket allows, order of the input, output for all cities |
| Naive idea | 4 min | All pairs, and the size of one large company |
| Company as a node | 6 min | Pay when getting on, free when getting off |
| Shortening it | 5 min | Cities don't need the heap, tickets are bought once |
| Code | 11 min | Lists in both directions, the loop |
| Trace | 5 min | Example 2 |
| Challenges and follow-ups | 10 min | Both directions, changed prices, printing the way |

**Where the time should go:** into the step from pairs to a node. Say the numbers: 100,000 cities in one list, 5 billion pairs.

**If you get stuck:**

1. Write down what the input really says about a company: one price and one list. Try to store no more than that.
2. If Approach 3 feels risky, code Approach 2. It's a normal search, and only the network is new.
3. If all prices are twice too large, look at the price for getting off.

## 9. Interviewer challenges

### About the idea

#### Why does the company node have the price only on one side?

**What they are testing:** whether you can design a network with a purpose.

**How to reason:** one ride passes the node once: in and out. The sum of both must be the ticket.

**What I say:** "A ride goes city, company, city. If I pay for getting on and for getting off, each ride costs double. If I pay for neither, everything is free. So one side has the full price. I could also split it in halves, but the prices can be odd, and then I'd have to double everything."

**Nuance:** paying when getting off gives the same prices for the cities. But then all companies of a city cost the same as the city itself, and a city can get many different offers. Paying first is better, because each node gets its best offer at once.

#### Why is the first purchase of a ticket always the best one?

**What they are testing:** the argument that replaces the check for better prices.

**How to reason:** compare two cities of the same company by their price and by the time they get it.

**What I say:** "The ticket costs the same everywhere. So the best place to buy it is the city with the lowest price. Cities get their prices in increasing order. So the first city of a company that gets a price is the cheapest one, and all later purchases would cost at least as much."

**Nuance:** if the ticket price depended on the city where you buy it, this would be wrong. Then I'd use Approach 2, where each connection into the company can have its own price.

#### Is this still Dijkstra's algorithm?

**What they are testing:** whether you see the connection or have two separate tricks in mind.

**How to reason:** compare with Approach 2, step by step.

**What I say:** "Yes. It's Dijkstra's algorithm on the network with company nodes. The cities are left out of the heap, because the connection from a company to a city costs 0. A city would come out with the same price before anything more expensive."

**Nuance:** seen from the other side, it's a search over companies: two companies are neighbours if they share a city. Building those neighbour pairs would again be too much. The lists per city avoid it.

### About the details

#### What happens if you give a city its price when the ticket is bought?

**What they are testing:** the difference between "found" and "final".

**How to reason:** a ticket that is bought early can be expensive.

**What I say:** "That's too early. In the test with the tickets 10, 1, 1, city 1 buys the ticket for 10 at once, and city 3 would get the price 10. The way over city 2 costs only 2, but it's found later. I tried it, and the program printed `0 1 10`. A price is final when the ticket comes out of the heap."

**Nuance:** in [[a8-bfs|breadth-first search]] the first discovery is final, because each step costs the same. With different prices, only the order of the heap is safe.

## 10. Follow-up questions the interviewer might ask

**"Print the tickets to buy for a certain city."**
Store for each company the city where its ticket was bought, and for each city the company that gave it its price. Go back from the city to city 1. O(n + m) more space.

**"Count the fewest tickets instead of the lowest price."**
All tickets cost 1. Then a normal queue replaces the heap, and the time is O(n + m + S). This is the well-known task about bus routes with the fewest changes.

**"You have a voucher that makes one ticket cost half."**
Take the network of Approach 2 twice: one copy with the voucher, one without it. Getting on for half the price leads from the first copy to the second, as in [[cses-flight-discount|Flight Discount]]. In the second copy a company can now get offers at full and at half price, so prices have to be compared as usual. O((n + m + S) log S).

**"A company closes. Which prices change?"**
The simple answer is a new run without it, in O(n + S + m log m). Updating only the changed part is a hard problem in general. If many closings are asked for one by one, first find out which companies gave a price to some city. If the closed company gave none, nothing changes.

**"The start is not fixed: many questions with two cities each."**
One run for each different start. For small n, a table of all pairs as in [[cses-shortest-routes-ii|Shortest Routes II]] works, with O(n³) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Judging the size by S.** "The lists have only 200,000 entries, so it's small" is true for the input, but not for the pairs. One company with 10^5 cities has about 5 · 10^9 pairs.
- **Connecting only neighbours in the list.** Then a ride from the first to the third city of a list costs two tickets. For Example 1, the way 1 → 4 → 3 would cost 8 instead of 4.
- **Fixing a price at the purchase.** For the tickets 10, 1, 1 above, the program prints `0 1 10` instead of `0 1 2` (verified).

### Implementation mistakes

> [!MISTAKE] The ticket price on both sides of the company node
> In an undirected drawing it is easy to give both directions the same price. Then each ride costs two tickets. Example 2 prints `0 10 8 4 8 10` instead of `0 5 4 2 4 5` (verified).

- **Company nodes without the offset n.** City 3 and company 3 then share one node.
- **`int` for the price.** Three tickets in a row for 10^9 each give `-1294967296` instead of `3000000000` (verified).
- **Reading the prices company by company.** They are all in the second line, before the lists.
- **Going through the list of a company again for each of its cities.** Without the mark `bought`, a large company enters the heap once for each of its cities. The result is still right, but the work can grow to P steps again.

## 12. Pattern recognition

**The pattern:** a group of vertices where each is connected with each other one for the same price. Replace the pairs by one extra vertex, and run a normal search. Then use the special prices to shorten it.

**Signals in the problem statement:**

- "Between any two of them", for a group that is given as a list.
- The limit is on the total length of the lists, not on the number of connections.
- A price per group and not per connection.
- Lowest price from one start to all others.

**Related problems in this list:**

- [[cses-shortest-routes-i|Shortest Routes I]]: the search on a normal network.
- [[nc-gcd-traversal|Greatest Common Divisor Traversal]]: extra nodes for shared prime factors.
- [[nc-accounts-merge|Accounts Merge]]: groups that belong together because they share an entry.
- [[nc-word-ladder|Word Ladder]]: words that share a pattern, connected through this pattern.
- [[cses-flight-discount|Flight Discount]]: extra nodes for a coupon.

**Takeaway:** if a list of k things means "each with each", store the list once and give it a node. Never write out the k² pairs.

## 13. 60-second revision card

**Key insight:** a company is one node: pay to get on, get off for free. Since getting off is free, only the tickets need the heap, and each is bought once.

**Invariant:** tickets come out in order of the money spent. The first one that serves a city gives this city its lowest price.

**Complexity:** O(n + S + m log m) time, O(n + m + S) space, where S is the total length of the lists.

**Code skeleton:**

```java title="Bus Companies with one heap entry per ticket"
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
    static final long UNKNOWN = -1;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        st = new StringTokenizer(in.readLine());
        int[] ticket = new int[m + 1];
        for (int c = 1; c <= m; c++) ticket[c] = Integer.parseInt(st.nextToken());
        int[][] cities = new int[m + 1][];
        List<List<Integer>> companies = new ArrayList<>();
        for (int i = 0; i <= n; i++) companies.add(new ArrayList<>());
        for (int c = 1; c <= m; c++) {
            cities[c] = new int[Integer.parseInt(in.readLine().trim())];
            st = new StringTokenizer(in.readLine());
            for (int i = 0; i < cities[c].length; i++) {
                cities[c][i] = Integer.parseInt(st.nextToken());
                companies.get(cities[c][i]).add(c);
            }
        }
        cities[0] = new int[] {1};
        long[] price = new long[n + 1];
        Arrays.fill(price, UNKNOWN);
        boolean[] bought = new boolean[m + 1];
        PriorityQueue<long[]> heap = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
        heap.add(new long[] {0, 0});
        while (!heap.isEmpty()) {
            long[] top = heap.remove();
            for (int city : cities[(int) top[1]]) {
                if (price[city] != UNKNOWN) continue;
                price[city] = top[0];
                for (int c : companies.get(city)) {
                    if (bought[c]) continue;
                    bought[c] = true;
                    heap.add(new long[] {top[0] + ticket[c], c});
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(price[city]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- No pairs of cities.
- The price counts once per ride, not on both sides.
- A city is final when a ticket comes out of the heap, not when it is bought.
- `long` for prices, and all ticket prices are read first.

**What to say in one breath:** "A company with k cities is a list, not k squared connections. I keep bought tickets in a heap, ordered by the money spent. The cheapest one gives its price to all its cities that have none yet, and from each new city I buy the tickets that nobody has bought before. Each ticket is bought once and each list is read once."
