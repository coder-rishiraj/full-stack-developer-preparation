---
problemId: nc-cheapest-flights-within-k-stops
title: Cheapest Flights Within K Stops
source: neetcode
sourceUrl: https://leetcode.com/problems/cheapest-flights-within-k-stops/
difficulty: medium
patterns: [advanced-graphs, graphs, bellman-ford, shortest-paths]
relatedLessons: [a8-bellman-ford, a8-dijkstra, a8-bfs, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are `n` cities with the numbers 0 to `n - 1`. Each entry `[from, to, price]` in `flights` is a one-way flight. You want to travel from the city `src` to the city `dst` and change planes at most `k` times. Return the lowest total price of such a trip, or `-1` if there is none.

**Example 1**

- Input: `n = 4`, `flights = [[0, 1, 100], [1, 2, 100], [2, 0, 100], [1, 3, 600], [2, 3, 200]]`, `src = 0`, `dst = 3`, `k = 1`
- Output: `700`
- Why: the trip 0, 1, 3 has one stop and costs 700. The trip 0, 1, 2, 3 costs only 400, but it has two stops.

**Example 2**

- Input: `n = 3`, `flights = [[0, 1, 100], [1, 2, 100], [0, 2, 500]]`, `src = 0`, `dst = 2`, `k = 1`
- Output: `200`

**Example 3**

- Input: the same flights, `src = 0`, `dst = 2`, `k = 0`
- Output: `500`
- Why: without a stop, only the direct flight is left.

**Example 4** (an extra example)

- Input: `n = 5`, `flights = [[0, 1, 100], [1, 2, 100], [2, 3, 100], [0, 2, 500], [3, 4, 100], [2, 4, 300]]`, `src = 0`, `dst = 4`, `k = 2`
- Output: `500`
- Why: the trip 0, 1, 2, 4 has two stops and costs 100 + 100 + 300. The trip over all five cities costs 400, but it has three stops. With `k = 1` the answer would be 800, for the trip 0, 2, 4.

**What the problem statement guarantees**

- 2 ≤ n ≤ 100, and 0 ≤ flights.length ≤ n · (n − 1) / 2.
- 0 ≤ from, to < n, from ≠ to, and 1 ≤ price ≤ 10^4.
- There are never several flights from one city to the same other city.
- 0 ≤ src, dst, k < n, and src ≠ dst.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Without the limit on the stops, this would be a well-known task. Find out what the limit changes.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 4 by hand for k = 0, 1, 2 and 3. Write down all four answers.
3. City 2 can be reached for 500 or for 200. Is the cheaper way always the better one?
4. Say how many flights a trip with k stops has.
5. Write the code, then test it with Example 1. If you get 400, find out why.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Count flights, not stops. Suppose you know the cheapest price to every city with at most two flights. How do you get the prices for at most three?

> [!HINT] Hint 2: the kind of tool you need
> Work in rounds. In each round, every trip may get one flight longer. You need only one price per city. But be careful which prices a round may read.

> [!HINT] Hint 3: almost the whole plan
> Keep an array with the cheapest price of every city, 0 for `src` and "none" for the others. Repeat k + 1 times: copy the array, go through all flights, and for a flight from u to v improve the price of v in the copy, using the price of u in the old array. Then the copy becomes the new array.

**Check yourself before revealing the walkthrough**

- [ ] My code returns 700, 200, 500 and 500 for the four examples
- [ ] The result does not change if I list the flights in another order
- [ ] It returns `-1` for an empty list of flights
- [ ] I can say why the cheapest way to a city in the middle is not always the right one
- [ ] I counted the steps of my solution for the largest input

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for the cheapest trip from `src` to `dst` with at most k stops. Do the start and the goal count as stops?

**Interviewer:** No, only the cities in between.

**Me:** So a direct flight has 0 stops, and k stops mean k + 1 flights. I'll count flights from now on, because that's what the code will do.

**Interviewer:** Good.

**Me:** Is it "exactly k" or "at most k"?

**Interviewer:** At most.

**Me:** Can the flights go in circles? In the first example there is a way 0, 1, 2, 0.

**Interviewer:** Yes. Circles are possible.

**Me:** They can't help here, since every price is positive. A circle costs money and uses up flights. But my program has to survive them. How large are the inputs?

**Interviewer:** At most 100 cities. Prices are up to 10,000.

**Me:** Let me draw an example where the cheapest way and the shortest way are different.

```mermaid title="Example 4: the numbers on the arrows are prices"
flowchart LR
    A((0)) -->|100| B((1))
    B -->|100| C((2))
    A -->|500| C
    C -->|100| D((3))
    D -->|100| E((4))
    C -->|300| E
```

**Me:** With at most 3 flights, I can take 0, 1, 2, 4 for 500, or 0, 2, 3, 4 for 700, or 0, 2, 4 for 800. The cheapest is 500. Now with at most 2 flights. City 2 is cheap over city 1, for 200. But then I have used both flights and I'm not in city 4. The expensive direct flight to 2 is the right one, and the answer is 800. So there is no single best way to city 2. It depends on how many flights are left.

Cities and one-way flights form a **directed graph** with **weights**. The cities are its **vertices**, the flights are its **edges**. See [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100, k < n | At most 100 rounds. |
| At most n(n − 1)/2 flights | At most 4,950. All rounds together are at most 495,000 looks at flights. |
| 1 ≤ price ≤ 10^4 | No trip costs more than 100 · 10^4 = 10^6 here. An `int` is enough. Prices are positive, so circles never help. |
| No two flights with the same start and goal | I don't need to choose between them. My code would work anyway. |
| src ≠ dst | The answer is never 0. |
| The list of flights can be empty | Then the answer is `-1`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Stops are the cities in between | At most k stops are at most k + 1 flights. |
| "At most", not "exactly" | A trip with fewer flights stays valid in later rounds. |
| Circles are possible | A search without a limit might never end. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I must not change the array of flights | The statement says nothing about it. I only read it. |

### Edge cases I will keep in mind

- No stop allowed: Example 3, answer 500.
- No flights at all: `n = 2`, `flights = []`, `src = 0`, `dst = 1`, `k = 0`, answer −1.
- The only flight goes the wrong way: `n = 2`, `flights = [[1, 0, 5]]`, `src = 0`, `dst = 1`, `k = 1`, answer −1.
- The goal can be reached, but only with too many stops: Example 4 with `k = 0`, answer −1.
- More stops allowed than needed: Example 4 with `k = 4`, answer 400.
- A circle: `n = 3`, `flights = [[0, 1, 1], [1, 0, 1], [1, 2, 1]]`, `src = 0`, `dst = 2`, `k = 2`, answer 2.

## 4. Think out loud: from first idea to best solution

> "The limit is on the number of flights. So it is natural to build trips flight by flight. The first idea is to try all of them. Then I look at what these trips share. Two trips that are in the same city after the same number of flights have the same future. So I only need the cheaper one."

### Approach 1: Try all routes (too slow)

#### What I say out loud

> "I write a function: what is the cheapest price from city u to the goal, if I have so many flights left? If I'm there, it's 0. If no flight is left, there is no way. Otherwise I try each flight out of u, ask the same question for the next city with one flight less, and add the price."

#### Intuition

A trip is a chain of decisions: which flight comes next? I try all of them. The number of flights left makes sure that the recursion ends, even if there are circles.

```mermaid title="Example 4: city (flights left), and what each call returns"
flowchart TD
    A["0 (3): 500"] --> B["1 (2): 400"]
    A --> C["2 (2): 200"]
    B --> D["2 (1): 300"]
    D --> E["3 (0): none"]
    D --> F["4 (0): goal, 0"]
    C --> G["3 (1): 100"]
    C --> H["4 (1): goal, 0"]
    G --> I["4 (0): goal, 0"]
```

Notice that city 2 appears twice with different answers: 300 with one flight left, and 200 with two flights left. With two flights left, it can afford the way over city 3.

#### Algorithm

1. Build a list of flights for each city.
2. `tryRoutes(u, flightsLeft)`: if u is the goal, return 0. If no flight is left, return "none".
3. For each flight from u to v: ask `tryRoutes(v, flightsLeft - 1)`. If there is an answer, add the price and keep the minimum.
4. Start with `src` and k + 1 flights. Turn "none" into −1.

#### Why it is correct

The call for u promises to return the cheapest price from u to the goal with at most `flightsLeft` flights. Each trip from u starts with one of its flights, and the rest is a trip with one flight less. All first flights are tried, and the calls for the rest keep the same promise. Stopping in the goal is right, because going on and coming back only costs money.

#### Dry run

Example 4. The calls return in this order:

| City | Flights left | What is compared | Returns |
|---|---|---|---|
| 2 | 1 | 3 gives none, 4 gives 300 + 0 | 300 |
| 1 | 2 | 2 gives 100 + 300 | 400 |
| 3 | 1 | 4 gives 100 + 0 | 100 |
| 2 | 2 | 3 gives 100 + 100, 4 gives 300 + 0 | 200 |
| 0 | 3 | 1 gives 100 + 400, 2 gives 500 + 200 | 500 |

It returns 500.

#### Java code

```java title="Approach 1: try all routes (only for small inputs)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int NONE = Integer.MAX_VALUE;

    public int findCheapestPrice(int n, int[][] flights, int src, int dst, int k) {
        List<List<int[]>> out = new ArrayList<>();          // out.get(u) holds {v, price}
        for (int i = 0; i < n; i++) out.add(new ArrayList<>());
        for (int[] f : flights) out.get(f[0]).add(new int[] {f[1], f[2]});
        int best = tryRoutes(src, dst, k + 1, out);         // k stops = k + 1 flights
        return best == NONE ? -1 : best;
    }

    /** The cheapest price from u to dst with at most flightsLeft flights, or NONE. */
    private int tryRoutes(int u, int dst, int flightsLeft, List<List<int[]>> out) {
        if (u == dst) return 0;
        if (flightsLeft == 0) return NONE;
        int best = NONE;
        for (int[] f : out.get(u)) {
            int rest = tryRoutes(f[0], dst, flightsLeft - 1, out);
            if (rest != NONE) best = Math.min(best, f[1] + rest);
        }
        return best;
    }
}
```

#### Time complexity

Let n be the number of cities and m the number of flights.

**Exponential in k**, up to about d^(k+1) calls if d flights leave each city. I counted the calls for a network with a flight from every city to every city with a larger number: 512 for 10 cities and 524,288 for 20 cities, without a real limit on the stops. For 100 cities it is 3,926,176 calls with k = 3 and already 75,449,320 with k = 4. The limits allow k = 99.

#### Space complexity

**O(n + m)** for the lists, and O(k) for the recursion, because each call uses up one flight. That is at most 101 nested calls.

#### The bridge to the next approach

> "The answer of a call depends only on two numbers: the city and the flights left. There are at most 100 · 101 such pairs, but millions of calls. So the same questions are asked again and again. I could store the answers.
>
> I can also turn it round and start from `src`: which cities can I be in after one flight, after two flights, and for which price? If I'm in the same city twice after the same number of flights, I keep the cheaper price. And if I'm there with more flights than before and for no less money, I can forget it. So level by level, I only go on from cities that got cheaper."

### Approach 2: Search level by level

#### What I say out loud

> "I go through the network in levels. Level f contains the cities that got a cheaper price with their f-th flight. For each of them, I take all flights and check whether the next city gets cheaper. After k + 1 levels I stop. One thing is important: a city must fly on with the price it had when the level began, not with a price that was found during this level."

#### Intuition

This is a [[a8-bfs|breadth-first search]], but with a change. In a normal one, a city is finished when it is seen for the first time. Here, a later visit can be cheaper: city 2 is reached for 500 with one flight, and for 200 with two flights. So a city may enter a level again, whenever its price has dropped.

```text
Example 4, k = 2           {city, price}

start     {0, 0}
flight 1  {1, 100}  {2, 500}
flight 2  {2, 200}  {3, 600}  {4, 800}
flight 3  {3, 300}  {4, 500}             limit reached: 4 costs 500
flight 4  would give {4, 400}, but it is not allowed
```

Notice city 4: its price drops from 800 to 500 with the third flight, and it would drop again with a fourth one.

#### Algorithm

1. Build a list of flights for each city. Set `best[src] = 0` and all others to "none". The first level is `{src, 0}`.
2. Repeat up to k + 1 times, while the level is not empty:
3. For each entry `{u, price}` and each flight from u to v: if `price` plus the flight is below `best[v]`, store it in `best[v]` and mark v as cheaper.
4. The next level consists of all marked cities with their prices at the end of this level.
5. Return `best[dst]`, or −1.

#### Why it is correct

**Invariant:** after f levels, `best[v]` is the cheapest price of a trip from `src` to v with at most f flights.

- It is true for f = 0. A trip with at most f + 1 flights ends with a flight from some u to v. Before that, it is a trip to u with at most f flights, and the cheapest one costs `best[u]`.
- If the price of u dropped in level f, then u is in the current level with this price, and the flight is tried now. If it did not drop, the same price was used in an earlier level already, and `best[v]` knows the result.
- No price is too low, since an entry carries the price from the beginning of the level. So a new price always belongs to a trip with one flight more.

#### Dry run

Example 4, k = 2.

| Flight | Entries of the level | Offers | Next level |
|---|---|---|---|
| 1 | {0, 0} | 1 for 100, 2 for 500 | {1, 100}, {2, 500} |
| 2 | {1, 100}, {2, 500} | 2 for 200, 3 for 600, 4 for 800 | {2, 200}, {3, 600}, {4, 800} |
| 3 | {2, 200}, {3, 600}, {4, 800} | 3 for 300, 4 for 500, then 4 for 700 from city 3 | {3, 300}, {4, 500} |

In the second row, city 1 lowers the price of city 2 to 200. Right after that, city 2 is processed, but with 500. In the third row, the offer of 700 comes from the entry {3, 600} and is refused, because city 4 has 500 already. It returns 500.

#### Java code

```java title="Approach 2: search level by level"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    private static final int NONE = Integer.MAX_VALUE;

    public int findCheapestPrice(int n, int[][] flights, int src, int dst, int k) {
        List<List<int[]>> out = new ArrayList<>();          // out.get(u) holds {v, price}
        for (int i = 0; i < n; i++) out.add(new ArrayList<>());
        for (int[] f : flights) out.get(f[0]).add(new int[] {f[1], f[2]});

        int[] best = new int[n];                            // cheapest price so far
        Arrays.fill(best, NONE);
        best[src] = 0;
        List<int[]> level = new ArrayList<>();              // {city, price when the level began}
        level.add(new int[] {src, 0});
        for (int used = 1; used <= k + 1 && !level.isEmpty(); used++) {
            boolean[] cheaper = new boolean[n];
            for (int[] from : level) {
                for (int[] f : out.get(from[0])) {
                    if (from[1] + f[1] < best[f[0]]) {
                        best[f[0]] = from[1] + f[1];
                        cheaper[f[0]] = true;
                    }
                }
            }
            level = new ArrayList<>();                      // only these can improve others
            for (int v = 0; v < n; v++) {
                if (cheaper[v]) level.add(new int[] {v, best[v]});
            }
        }
        return best[dst] == NONE ? -1 : best[dst];
    }
}
```

#### Time complexity

**O(k · (n + m)).** There are at most k + 1 levels. A city is in each level at most once, so each flight is used at most once per level. Building the next level takes n steps.

For 100 cities with 4,950 flights and k = 99, that is at most 495,000 looks at flights. With random prices I counted 9,512, because most prices settle early.

#### Space complexity

**O(n + m)**: the lists of flights, the prices, the marks, and a level with at most n entries.

#### The bridge to the next approach

> "This is fast enough. What remains is the amount of code: lists per city, a level with pairs, a second array for the marks. Which of this do I need?
>
> The level only tells me which cities are worth looking at. If I look at all flights in every round, I do some useless work, but the result is the same. There are at most 4,950 flights and 100 rounds, so that's nothing. Then I don't need the lists or the marks. What I must keep is the one important rule: read only prices from the beginning of the round. I can get that with a copy of the price array."

### Approach 3: k + 1 rounds with a copied array (recommended)

#### What I say out loud

> "I have an array with the cheapest price of every city. I do k + 1 rounds. In each round I copy the array, go through all flights, and improve the copy. I read from the old array and write to the new one. So each round makes the trips longer by exactly one flight. After k + 1 rounds, the price of the goal is the answer."

#### Intuition

This is the **[[a8-bellman-ford|Bellman-Ford algorithm]]** with a different number of rounds. The page [[cses-high-score|High Score]] explains it in full. Normally it does n − 1 rounds, because a best way needs no more edges. Here the number of rounds *is* the limit from the problem.

The table for Example 4. Row f is the array after round f:

```text
              city 0     1     2     3     4
start              0     -     -     -     -
round 1            0   100   500     -     -
round 2            0   100   200   600   800
round 3            0   100   200   300   500      k = 2: stop here
round 4            0   100   200   300   400      only for k = 3
```

Notice the last column. It contains the answers for k = 1, 2 and 3: 800, 500 and 400.

**Why the copy?** Look at round 1 without it. The flights are listed as 0 → 1, 1 → 2, 2 → 3 and so on. The first one sets city 1 to 100. The next one reads this 100 and sets city 2 to 200. The next one sets city 3 to 300, and then city 4 gets 400. After one round, city 4 has a price that needs four flights:

```text
round 1 with one array only, flights in the order of the input

0->1   city 1 = 100     1 flight
1->2   city 2 = 200     2 flights, but this is round 1
2->3   city 3 = 300     3 flights
3->4   city 4 = 400     4 flights: wrong for k = 2
```

I ran this version. It returns 400 for Example 4, and 400 instead of 700 for Example 1. If the flights are listed in the opposite order, it returns the correct 500 for Example 4. So a test can pass by luck.

#### Algorithm

1. Fill `before` with "none", and set `before[src] = 0`.
2. Repeat k + 1 times:
   - Copy `before` to `now`.
   - For each flight from u to v: if `before[u]` is not "none", set `now[v]` to the smaller one of `now[v]` and `before[u] + price`.
   - `now` becomes `before`.
3. Return `before[dst]`, or −1 if it is "none".

#### Why it is correct

**Invariant:** after round f, the array holds for each city the cheapest price of a trip from `src` with at most f flights.

- **Start:** with 0 flights, only `src` can be reached, for 0.
- **Never too cheap:** a new value is `before[u] + price`. That is a trip with at most f − 1 flights and one more. This is where the copy is needed.
- **Never too expensive:** the cheapest trip with at most f flights either has at most f − 1 flights, and then the copy has its price already. Or it ends with some flight from u to v. All flights are tried, and the part before it costs at least `before[u]`.

At most k stops means at most k + 1 flights. So after round k + 1, the array holds the answer.

**The 20-second version to say to the interviewer:**

> "After round f, each price is the best one with at most f flights. A round extends every trip by one flight, because I read only the prices from before the round. k stops are k + 1 flights, so I do k + 1 rounds. That's O(k · m) time and O(n) space."

#### Dry run

Example 4, k = 2, so 3 rounds. `before` is the array on the left side of each offer.

| Round | Offers that improve `now`, in order | `now` at the end |
|---|---|---|
| 1 | city 1: 0 + 100 = 100, city 2: 0 + 500 = 500 | 0, 100, 500, none, none |
| 2 | city 2: 100 + 100 = 200, city 3: 500 + 100 = 600, city 4: 500 + 300 = 800 | 0, 100, 200, 600, 800 |
| 3 | city 3: 200 + 100 = 300, city 4: 600 + 100 = 700, then 200 + 300 = 500 | 0, 100, 200, 300, 500 |

In round 2, city 3 gets 600 and not 300. City 2 has the price 200 in `now`, but `before` still says 500. In round 3, city 4 gets 700 first and then the better 500. It returns 500.

#### Java code

```java title="Approach 3: k + 1 rounds with a copied array (recommended)"
import java.util.Arrays;

class Solution {
    public int findCheapestPrice(int n, int[][] flights, int src, int dst, int k) {
        final int NONE = Integer.MAX_VALUE;
        int[] before = new int[n];                          // cheapest prices with fewer flights
        Arrays.fill(before, NONE);
        before[src] = 0;
        for (int round = 1; round <= k + 1; round++) {      // k stops = k + 1 flights
            int[] now = before.clone();
            for (int[] f : flights) {
                int u = f[0], v = f[1], price = f[2];
                if (before[u] == NONE) continue;            // NONE + price would overflow
                now[v] = Math.min(now[v], before[u] + price);
            }
            before = now;
        }
        return before[dst] == NONE ? -1 : before[dst];
    }
}
```

**The trap with infinity:** "none" is `Integer.MAX_VALUE`. Adding 100 to it wraps around to −2,147,483,549. Then a city that was never reached would make the cheapest offer of all. So I skip such cities before I add. Another way is a smaller value such as 10^9, which is larger than every real price and leaves room for one addition.

#### Time complexity

**O(k · (n + m)).** There are k + 1 rounds. Each one copies n numbers and looks at m flights. For the largest input that is 100 · 4,950 = 495,000 looks at flights, plus 10,000 copied numbers. By the rough guide of 10^8 simple steps per second, this is a few milliseconds.

#### Space complexity

**O(n)**: two arrays. The rounds make k + 1 copies in total, but only two of them are needed at a time. No lists are built.

#### The bridge to the next approach

> "This is my answer. But the interviewer may ask: isn't this a job for Dijkstra's algorithm? All prices are positive. It works, if I change what it remembers. That is worth a look, because the usual version is wrong here."

### Alternative: Dijkstra with the number of flights

#### What I say out loud

> "I use a priority queue with entries of price, flights used, and city. The cheapest entry comes out first. If it is the goal, I'm done. The difference to the normal algorithm is when I skip an entry. Normally I skip a city that came out before. Here I skip it only if it came out before with no more flights than now. A more expensive way with fewer flights is still useful."

#### Intuition

[[a8-dijkstra|Dijkstra's algorithm]] takes out the cheapest way first and then forgets all other ways to the same city. The page [[cses-shortest-routes-i|Shortest Routes I]] explains it in full. Its argument is: a more expensive way to the same place can't lead to anything better. With a limit on the flights, this argument breaks.

```text
Example 4 with k = 1: at most 2 flights

to city 2 for 200, 2 flights used    cheaper, but no flight left
to city 2 for 500, 1 flight used     expensive, but it can still go to 4
```

A version with one price per city keeps only the first line and returns −1. The right answer is 800 (I ran it). So a state is not a city but a pair: **(city, flights used)**.

I don't need to store all pairs. The entries come out with growing prices. So for each city, a later entry is worth something only if it has *fewer* flights than all earlier ones. One number per city is enough: the fewest flights so far.

#### Algorithm

1. Build a list of flights for each city. Put (price 0, 0 flights, `src`) into the heap.
2. Take out the cheapest entry. If prices are equal, the one with fewer flights comes first.
3. If its city is the goal, return the price.
4. If the city came out before with the same number of flights or fewer, skip the entry.
5. Otherwise store its number of flights. If a flight is left, add an entry for each flight from this city.
6. If the heap is empty, return −1.

#### Why it is correct

- **Skipping is safe:** the earlier entry was not more expensive and used no more flights. Whatever the skipped entry could reach, the earlier one can reach for no more money.
- **The first entry of the goal is the best one:** prices are positive, so all entries that come later, and all entries made from them, cost at least as much.
- **The limit is kept:** entries with k + 1 flights are never extended.
- **Ties don't matter:** two entries with the same price give the same result, whichever comes first.

#### Dry run

Example 4 with k = 1, so at most 2 flights.

| Taken out: price, flights, city | What happens |
|---|---|
| 0, 0, city 0 | add (100, 1, city 1) and (500, 1, city 2) |
| 100, 1, city 1 | add (200, 2, city 2) |
| 200, 2, city 2 | first time for city 2, but no flight is left |
| 500, 1, city 2 | city 2 again, with fewer flights: add (600, 2, city 3) and (800, 2, city 4) |
| 600, 2, city 3 | no flight is left |
| 800, 2, city 4 | the goal: return 800 |

The fourth row is the important one. A normal Dijkstra would skip it.

#### Java code

```java title="Alternative: Dijkstra with the number of flights"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

class Solution {
    public int findCheapestPrice(int n, int[][] flights, int src, int dst, int k) {
        List<List<int[]>> out = new ArrayList<>();          // out.get(u) holds {v, price}
        for (int i = 0; i < n; i++) out.add(new ArrayList<>());
        for (int[] f : flights) out.get(f[0]).add(new int[] {f[1], f[2]});

        int[] fewest = new int[n];                          // fewest flights among the entries used
        Arrays.fill(fewest, Integer.MAX_VALUE);
        PriorityQueue<int[]> heap = new PriorityQueue<>((p, q) ->      // {price, flights, city}
                p[0] != q[0] ? Integer.compare(p[0], q[0]) : Integer.compare(p[1], q[1]));
        heap.add(new int[] {0, 0, src});
        while (!heap.isEmpty()) {
            int[] top = heap.remove();
            int price = top[0], used = top[1], u = top[2];
            if (u == dst) return price;                     // no later entry is cheaper
            if (used >= fewest[u]) continue;                // cheaper before, with no more flights
            fewest[u] = used;
            if (used == k + 1) continue;                    // no flight left
            for (int[] f : out.get(u)) {
                heap.add(new int[] {price + f[1], used + 1, f[0]});
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(k · m · log(k · m)) in the worst case.** The number of flights stored for a city gets smaller each time, so a city flies on at most k + 1 times. So at most (k + 1) · m entries go into the heap, and each costs a logarithm.

With the largest network, k = 99 and random prices, I counted only 639 entries. With prices where long flights are expensive, so that detours pay, it was 78,075. Approach 3 always makes 495,000 looks, but they are much cheaper than heap operations.

#### Space complexity

**O(n + k · m)**: the heap can hold up to (k + 1) · m entries. The lists take n + m.

## 5. Comparison table

n = cities, m = flights, k = allowed stops. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all routes | exponential in k | exponential in k | O(n + m + k) |
| 2. Search level by level | O(k · (n + m)) | O(k · (n + m)) | O(n + m) |
| 3. k + 1 rounds with a copied array | O(k · (n + m)) | O(k · (n + m)) | O(n) |
| Alternative: Dijkstra with flights | often much less | O(k · m · log(k · m)) | O(n + k · m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all routes | Direct translation of the statement | Hopeless for k above 4 in a dense network | As a first idea, and to check others |
| 2. Search level by level | Looks only at cities that got cheaper; stops when nothing changes | More code; easy to read a price that is too new | Sparse networks, or if you think in levels |
| 3. k + 1 rounds with a copied array | Very short; no lists, no heap | Looks at every flight in every round | The answer |
| Alternative: Dijkstra with flights | Can stop early at the goal | The skip rule is easy to get wrong; larger heap | Large networks where the goal is cheap to reach |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is about ten lines, and its invariant is one sentence.

**Is it optimal?** For these limits it is more than fast enough: about half a million steps. In the worst case, a correct program must look at every flight at least once, so Ω(m) is a lower bound. I don't claim that O(k · m) is the best possible.

**When another one is better in practice:** in a network with millions of flights and a small k, Approach 2 looks only at the part around `src`. If the goal is often near and cheap, the alternative stops early.

**Where to stop:** after the copy is in place and explained. One small addition is allowed: stop when a round changes nothing.

## 7. Interview script: code it and test it

### What I say while coding

> "`before` holds the prices with fewer flights, `now` gets the prices of this round. The names help me not to mix them up."

> "The loop runs k + 1 times. I write `round <= k + 1` with a comment, because forgetting the plus one is the classic mistake."

> "I clone the array at the start of the round. This keeps cheaper trips with fewer flights, so 'at most' works by itself."

> "I skip cities without a price. `Integer.MAX_VALUE` plus something is negative."

> "At the end I translate 'none' into −1."

### Testing out loud

**Example 1 (normal case):** k = 1, so two rounds. Round 1: city 1 costs 100. Round 2: city 2 costs 200, city 3 costs 700. It returns 700. The 400 would need round 3. Correct.

**Example 2:** round 1 gives 100 and 500, round 2 lowers city 2 to 200. Correct.

**No stop allowed:** Example 3 has one round. City 1 costs 100, city 2 costs 500. The flight 1 → 2 is skipped, because `before[1]` is "none". It returns 500. Correct.

**No flights:** the inner loop does nothing, and city 1 stays "none". It returns −1. Correct.

**The wrong way:** the flight 1 → 0 starts in a city without a price. It returns −1 after two rounds. Correct.

**Too many stops needed:** Example 4 with k = 0. After one round, city 4 is still "none". It returns −1. Correct.

**More stops than needed:** Example 4 with k = 4. After round 4, city 4 costs 400. Round 5 changes nothing. It returns 400. Correct.

**A circle:** the flight 1 → 0 offers 1 + 1 = 2 for city 0, which has 0. It is refused. City 2 gets 2 in the second round. It returns 2. Correct.

**The extremes:** I also ran a chain of 100 cities with the price 10,000 for each flight. For k = 98 the result is 990,000, the largest possible answer. For k = 97 it is −1.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | k stops = k + 1 flights; "at most"; circles |
| Naive idea | 4 min | All routes; the state is city and flights left |
| Rounds | 8 min | The invariant, and why the copy is needed |
| Code | 8 min | About ten lines |
| Trace | 5 min | Example 1 or 4, k = 0 |
| Alternative and challenges | 14 min | Dijkstra and why one price per city fails |
| Reserve | 3 min | |

**Where the time should go:** into the copy and into the comparison with Dijkstra. These are the two points that interviewers ask about.

**If you get stuck:**

1. Write the recursion with "city" and "flights left". Add a table for the answers. That is a correct solution in O(k · m).
2. If you started with Dijkstra and the result is −1 or too expensive, ask what your program forgets when a city comes out of the heap.
3. If your rounds give a price that is too low, print the array after round 1. More than one flight in it shows the missing copy.

## 9. Interviewer challenges

### About the rounds

#### What happens if you update one array in place?

**What they are testing:** whether you know why the copy is there.

**How to reason:** follow one round with the flights in a helpful order.

**What I say:** "Then one round can chain several flights. In Example 1, round 1 sets city 1 to 100, city 2 to 200, and then city 3 to 700 and to 400. The result is 400 instead of 700. It depends on the order of the flights, which makes the bug hard to see."

**Nuance:** in the normal Bellman-Ford algorithm, this is welcome, because there is no limit and it saves rounds. That is how [[cses-high-score|High Score]] does it.

#### Why is one price per city enough here, when Dijkstra needs the number of flights as well?

**What they are testing:** if you see that the number of flights is in both solutions.

**How to reason:** ask where the number of flights is stored in each of them.

**What I say:** "The rounds go through the number of flights in order. In round f, all prices belong to at most f flights, so the round number is the second part of the state. I only need the last row of the table. Dijkstra goes through the prices in order, and then the numbers of flights are mixed. So each entry has to carry its own."

**Nuance:** the full table with k + 2 rows and n columns is the dynamic programming view of the same solution. Keeping two rows is the usual way to save space.

### About Dijkstra

#### Show me an input where the usual Dijkstra fails.

**What they are testing:** a concrete counterexample, not a general remark.

**How to reason:** make a cheap way that uses too many flights, to a city in the middle.

**What I say:** "Example 4 with k = 1. City 2 costs 200 over city 1, with two flights. The usual version keeps this price and throws away the entry with 500 and one flight. But from the cheap one, no flight is left. So it returns −1, and the right answer is 800."

**Nuance:** with k = 2 the same wrong version returns the correct 500. So this one test is not enough to trust it.

#### Would a breadth-first search with visited marks work?

**What they are testing:** the difference between few flights and a low price.

**How to reason:** the first visit has the fewest flights, but it need not be the cheapest.

**What I say:** "No. In Example 2, city 2 is visited first by the direct flight for 500. If I mark it as finished, I never see the 200 over city 1. I tried it, and it returns 500 instead of 200. A city may come again if its price has dropped."

**Nuance:** if all flights had the same price, the first visit would be the cheapest one, and the marks would be right.

## 10. Follow-up questions the interviewer might ask

**"Return the route, not only the price."**
Keep the full table of k + 2 rows, and for each improvement the city before it. Then go back from the goal, one row per flight. O(k · (n + m)) time, O(k · n) space. One entry per city is not enough, because the city before it may have changed its own route later.

**"Exactly k stops."**
Start each round with an empty array instead of a copy. Then row f holds the prices with exactly f flights. O(k · (n + m)) time, O(n) space.

**"There is no limit on the stops."**
Then use the normal Dijkstra algorithm. O((n + m) log m) time with a heap, O(n + m) space. See [[nc-network-delay-time|Network Delay Time]].

**"Some flights give money back: the price can be negative."**
Approach 3 works without a change, because its invariant never uses positive prices. The number of flights is limited, so even a circle with a negative sum is no problem. The alternative with the heap would be wrong.

**"Many queries (src, dst) with the same k."**
Run Approach 3 once per different `src` and keep the final array. For all n starts that is O(n · k · (n + m)) time and O(n²) space. For 100 cities it is about 5 · 10^7 steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for the cheapest trip first and counting its stops afterwards.** The cheapest trip of all may have too many stops, while another one is allowed.
- **One price per city in Dijkstra's algorithm.** For Example 4 with k = 1 it returns −1 instead of 800 (verified).
- **Marking a city as finished at its first visit.** Example 2 gives 500 instead of 200 (verified).
- **Thinking that circles need special care.** The number of rounds is limited, and positive prices make a circle useless.

### Implementation mistakes

> [!MISTAKE] Doing k rounds
> k stops are k + 1 flights. With only k rounds, Example 4 gives 800 instead of 500, and Example 3 gives −1 instead of 500 (verified).

- **Updating in place.** Example 1 gives 400 instead of 700 (verified).
- **Adding to `Integer.MAX_VALUE`.** Without the check, Example 1 returns −2147483449 (verified).
- **Reading the current price in the level search.** If a city flies on with `best[u]` instead of the price from the start of the level, Example 4 gives 400 (verified). It is the same bug as the missing copy.
- **Returning the "none" value.** The caller expects −1.

## 12. Pattern recognition

**The pattern:** cheapest way with a limited number of steps. One round per step, and each round reads only the results of the round before.

**Signals in the problem statement:**

- "At most k stops", "within k moves", "using at most k edges".
- A price and a second quantity that is limited.
- Small n, m and k, so that k · m is no problem.

**Related problems in this list:**

- [[cses-high-score|High Score]]: Bellman-Ford without a limit, where one array is enough.
- [[nc-network-delay-time|Network Delay Time]]: no limit on the edges, so Dijkstra with one distance per node works.
- [[cses-flight-discount|Flight Discount]]: Dijkstra where the state is the city and whether the coupon has been used.
- [[cses-cycle-finding|Cycle Finding]]: the rounds as an alarm for a negative cycle.

**Takeaway:** if a second quantity is limited, it belongs to the state. Here the round number carries it.

## 13. 60-second revision card

**Key insight:** k stops are k + 1 flights, and each round of Bellman-Ford with a copied array makes trips longer by exactly one flight.

**Invariant:** after round f, each price is the cheapest one with at most f flights.

**Complexity:** O(k · (n + m)) time, O(n) space.

**Code skeleton:**

```java title="Cheapest price within k stops" fragment="public int findCheapestPrice(int n, int[][] flights, int src, int dst, int k)"
int[] before = new int[n];
Arrays.fill(before, Integer.MAX_VALUE);
before[src] = 0;
for (int round = 1; round <= k + 1; round++) {
    int[] now = before.clone();
    for (int[] f : flights) {
        if (before[f[0]] == Integer.MAX_VALUE) continue;
        now[f[1]] = Math.min(now[f[1]], before[f[0]] + f[2]);
    }
    before = now;
}
return before[dst] == Integer.MAX_VALUE ? -1 : before[dst];
```

**Main traps:**

- k + 1 rounds.
- Read from the old array, write to the copy.
- Never add to "none".
- Dijkstra needs the number of flights in its state.

**What to say in one breath:** "k stops are k + 1 flights. I do k + 1 rounds of Bellman-Ford. Each round copies the prices and reads only the old ones, so after round f I have the cheapest prices with at most f flights. O(k · m) time, O(n) space."
