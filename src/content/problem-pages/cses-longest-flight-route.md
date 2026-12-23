---
problemId: cses-longest-flight-route
title: Longest Flight Route
source: cses
sourceUrl: https://cses.fi/problemset/task/1680
difficulty: medium
patterns: [graphs, topological-sort, dynamic-programming]
relatedLessons: [a8-topological-sorting, a11-1d-dp, a11-memoization, a8-graph-representation, a8-cycle-detection]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n cities, numbered 1 to n, and m one-way flights. A trip starts in city 1 and ends in city n. It should visit as many cities as possible. The flights never lead in a circle: once you have left a city, no sequence of flights brings you back to it. Print the largest possible number of cities on such a trip, both ends included, and then one trip that has this size. If there is no way to get from 1 to n, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `5 5`, then the flights `1 2`, `2 5`, `1 3`, `3 4`, `4 5`.
- Output: `4`, then `1 3 4 5`.
- Why: there are two trips, `1 2 5` with three cities and `1 3 4 5` with four.

**Example 2** (an extra example)

- Input: `6 7`, then the flights `1 6`, `1 2`, `1 4`, `4 2`, `2 6`, `3 5`, `5 4`.
- Output: `4`, then `1 4 2 6`.
- Why: the other trips are `1 6` and `1 2 6`. The flights `3 5 4 2 6` make a chain of five cities, but it does not begin in city 1.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- There are no directed cycles in the flight network.
- If several trips have the largest size, you can print any of them.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The problem looks like a well-known one with "shortest" replaced by "longest". Find out for yourself how much of the well-known solution survives.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 2. Write next to each city the largest number of cities on a trip from 1 to it.
3. Watch your own hand: for which cities could you write the final number at once, and for which did you have to wait?
4. Decide what the number of city 3 should be. Nobody can get there from city 1.
5. Write the code, then trace it on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know the right number for every city that has a flight into city v. Can you work out the number of v without looking at anything else?

> [!HINT] Hint 2: the kind of tool you need
> You need an order in which every city comes after all cities that have a flight into it. No circles means that such an order exists. How do you find a city that has nothing left to wait for?

> [!HINT] Hint 3: almost the whole plan
> Count the incoming flights of every city. Put the cities with count 0 into a queue. Take a city u out. For each flight u to v, improve the number of v to "number of u plus 1" if that is larger, remember u as the city before v, and lower the count of v. When the count is 0, v joins the queue. Only city 1 starts with the number 1. Cities that cannot be reached from 1 go through the queue too, but they must not give their number to anybody.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 4 for Example 2, not 3 and not 5
- [ ] It prints `IMPOSSIBLE` for `3 1` / `2 3`
- [ ] It works when the numbers of the cities have nothing to do with the order of the flights
- [ ] I can say why a number is final when I use it
- [ ] I know what happens on a trip with 100,000 cities

## 3. Interview script: understand the problem (≈3 min)

**Me:** One-way flights, a start and an end, and I want as many cities as possible. Can a trip visit a city twice?

**Interviewer:** Think about it. The network has no directed cycles.

**Me:** Then it can't happen: coming back to a city would be a cycle. That's a big relief. In a general network I would have to remember which cities I've used. Do both ends count?

**Interviewer:** Yes. A direct flight from 1 to n is a trip with two cities.

**Me:** Can there be cities that I can't reach from city 1, but that have flights into my part of the network?

**Interviewer:** Yes. The input is any network without cycles.

**Me:** Good to know, that sounds like a trap. Let me draw the second example.

```mermaid title="Example 2: six cities, seven one-way flights"
flowchart LR
    1((1)) --> 6((6))
    1 --> 2((2))
    1 --> 4((4))
    4 --> 2
    2 --> 6
    3((3)) --> 5((5))
    5 --> 4
```

**Me:** From 1 I can go to 6 directly: two cities. Or 1, 2, 6: three cities. Or 1, 4, 2, 6: four cities. Cities 3 and 5 have a way to 6 as well, but I can't get to them. So the answer is 4.

**Interviewer:** Right. How large does it get?

**Me:** With 100,000 cities and 200,000 flights I want time proportional to the size of the input.

A network of points with one-way connections is a **directed graph**. The points are **vertices**, and the connections are **edges**. Without cycles it is called a **directed acyclic graph**, or DAG for short. How to store one is explained in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 10^5 | Start and end are different cities. A trip can have 10^5 cities, so a method that calls itself once per city can run out of stack. |
| 1 ≤ m ≤ 2 · 10^5 | Work in the order of n + m is tiny. Trying all trips is out of the question. |
| No directed cycles | Every trip visits a city at most once by itself. And there is an order of the cities in which all flights go forward. |
| Any valid solution | Between two trips of equal size I can keep the first one that I find. |
| Time limit 1 s | Reading up to 400,000 numbers with `Scanner` is slow. I use `BufferedReader` and one `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both ends count | City 1 starts with the number 1. |
| Some cities may not be reachable from city 1 | I need a value for "not reachable", and it must not be mixed up with a small number. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same flight may be listed twice | The statement does not forbid it. The solution must count it twice when it is added and twice when it is removed. |
| The numbers of the cities say nothing about the order | A flight can go from 5 to 4. I may not process the cities as 1, 2, 3, … |

### Edge cases I will keep in mind

- The smallest network: `2 1` / `1 2`.
- The only flight goes the wrong way: `2 1` / `2 1`.
- City n has no incoming flight: `3 1` / `1 2`.
- A chain that cannot be reached from 1 leads into n: `4 3` / `2 3` / `3 4` / `1 4`.
- City n has outgoing flights: `4 3` / `1 4` / `4 2` / `2 3`.
- Two trips of the same size: `4 4` / `1 2` / `1 3` / `2 4` / `3 4`.
- Flights listed twice: `3 5` / `1 3` / `1 3` / `1 2` / `2 3` / `2 3`.

## 4. Think out loud: from first idea to best solution

> "I could try every trip. That is correct and far too slow. Then I notice that the best way on from a city doesn't depend on how I came there, so I can store one number per city. That is fast, but as a recursion it can go 100,000 calls deep. So at the end I compute the same numbers with a loop, in an order in which everything I need is already known."

### Approach 1: Try every trip (too slow)

#### What I say out loud

> "I start in city 1 and take the first flight, then go on from there. When I arrive in n, I compare the number of cities with the best trip so far. Then I go one step back and take the next flight. I don't need marks for visited cities, because without cycles I can never meet a city twice."

#### Intuition

Going forward, going back and trying the next possibility is called **backtracking**. The picture shows all calls for Example 2.

```mermaid title="All calls of extend for Example 2"
flowchart TD
    A["1"] --> B["6: trip 1 6"]
    A --> C["2"]
    A --> D["4"]
    C --> E["6: trip 1 2 6"]
    D --> F["2"]
    F --> G["6: trip 1 4 2 6 (best)"]
```

City 2 appears twice, and both times the search below it is the same. Here that costs one extra call. In a larger network the copies multiply.

#### Algorithm

1. Build a list of outgoing flights for every city.
2. `extend(u)`: add u to the trip. If u is n, keep a copy if the trip is longer than the best one. Otherwise call `extend(v)` for every flight u to v.
3. Before `extend(u)` returns, take u off the trip.
4. Print the best trip, or `IMPOSSIBLE` if there is none.

#### Why it is correct

- **Only valid trips:** each step uses a flight, and only trips that end in n are kept.
- **Misses none:** at every city, every flight is tried. A trip never needs to go on after n, because it could not come back to n.
- **It ends:** without cycles no trip has more than n cities.

#### Dry run

Example 2. The flights are 1: `[6, 2, 4]`, 2: `[6]`, 4: `[2]`.

| Step | Trip | What happens | Best so far |
|---|---|---|---|
| 1 | 1 | first flight goes to 6 | none |
| 2 | 1 6 | arrived | 1 6 |
| 3 | 1 | undo 6, next flight goes to 2 | 1 6 |
| 4 | 1 2 | fly to 6 | 1 6 |
| 5 | 1 2 6 | arrived, longer | 1 2 6 |
| 6 | 1 | undo 6 and 2, next flight goes to 4 | 1 2 6 |
| 7 | 1 4 | fly to 2 | 1 2 6 |
| 8 | 1 4 2 | fly to 6 | 1 2 6 |
| 9 | 1 4 2 6 | arrived, longer | 1 4 2 6 |

The method was called 7 times. It prints `4` and `1 4 2 6`. Cities 3 and 5 were never touched, because the search starts in city 1.

#### Java code

```java title="Approach 1: try every trip (only for small networks)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static List<List<Integer>> next = new ArrayList<>();
    static List<Integer> route = new ArrayList<>();   // the route being tried
    static List<Integer> best;                        // the longest complete route so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        next.clear();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
        }

        best = null;
        extend(1, n);

        if (best == null) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder().append(best.size()).append('\n');
        for (int city : best) out.append(city).append(' ');
        System.out.println(out);
    }

    /** Puts city u at the end of the route, tries every flight from it, and takes u away again. */
    static void extend(int u, int n) {
        route.add(u);
        if (u == n) {
            if (best == null || route.size() > best.size()) best = new ArrayList<>(route);
        } else {
            for (int v : next.get(u)) extend(v, n);
        }
        route.remove(route.size() - 1);               // undo
    }
}
```

#### Time complexity

**Exponential in n in the worst case.** Take n cities with a flight from every city to every city with a larger number. Then each of the n − 2 cities in the middle can be on the trip or not, so there are 2^(n − 2) trips. I counted the calls on such networks: 512 for n = 10, 524,288 for n = 20 and 16,777,216 for n = 25. Each further city doubles the work.

#### Space complexity

**O(n + m)** for the lists. The trip and the nested calls take up to n more.

#### The bridge to the next approach

> "In the picture, everything below city 2 is searched twice. The question asked there is always the same: what is the longest way from 2 to the end? The answer doesn't depend on how I came to 2, and since there are no cycles, the earlier part of the trip can't get in the way either. So I store the answer for a city when I have it, and look it up the next time."

### Approach 2: Remember the best way on from each city (correct, but the recursion can get too deep)

#### What I say out loud

> "I ask: what is the largest number of cities on a trip from u to n? For n itself it's 1. For another city I ask all cities that I can fly to, take the largest answer and add 1. If none of them can get to n, then u can't either. Each city computes its answer once and keeps it."

#### Intuition

You stand in a city and ask for the longest way to the end. The city does not know. It asks each neighbour city the same question. When all answers are in, it takes the best one, adds itself, and writes the result on a board. The next time somebody asks, it reads the board.

Storing the answers of a recursive method like this is called [[a11-memoization|memoization]].

```text
Example 2: the board, filled from the end of the network

toEnd(6) = 1
toEnd(2) = 1 + toEnd(6)                          = 2
toEnd(4) = 1 + toEnd(2)                          = 3
toEnd(1) = 1 + max(toEnd(6), toEnd(2), toEnd(4)) = 4
```

Notice that the line for city 1 needs the three lines above it. City 2 has its own line only once, although two cities ask for it.

#### Algorithm

1. `toEnd[n] = 1`. All others are unknown.
2. `longestFrom(u)`: if the answer is known, return it. Otherwise ask every city v that u has a flight to. Keep the largest answer plus 1, and remember this v in `then[u]`.
3. If no v can get to n, the answer is `NO_WAY`. Store this too.
4. Call `longestFrom(1)`. Print `IMPOSSIBLE` or follow `then` from city 1.

#### Why it is correct

- **The formula:** a longest trip from u starts with some flight u to v, and the rest is a trip from v to n. This rest must be a longest one from v, or a longer one could replace it. No city can appear twice after the replacement, because there are no cycles.
- **It ends:** a call only asks for cities further along the flights. Without cycles it can never ask for itself.
- **Not reachable is not small:** `NO_WAY` is checked before 1 is added, so a dead end never looks like a short trip.

#### Dry run

Example 2.

| Call | Asks | Answers | Stored |
|---|---|---|---|
| longestFrom(1) | 6 | 1 (known from the start) | best so far 2, via 6 |
| longestFrom(2), asked by 1 | 6 | 1 | `toEnd[2] = 2`, then 6 |
| back in 1 | | 2 has 2 | best so far 3, via 2 |
| longestFrom(4), asked by 1 | 2 | 2 (from the board) | `toEnd[4] = 3`, then 2 |
| back in 1 | | 4 has 3 | `toEnd[1] = 4`, then 4 |

Following `then` from 1 gives 1, 4, 2, 6. It prints `4` and `1 4 2 6`. City 2 was computed once and looked up once.

#### Java code

```java title="Approach 2: remember the best way on from each city (deep recursion)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int UNKNOWN = 0, NO_WAY = -1;
    static List<List<Integer>> next = new ArrayList<>();
    static int[] toEnd;                      // most cities on a route from u to n
    static int[] then;                       // where such a route goes after u

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        next.clear();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
        }

        toEnd = new int[n + 1];
        then = new int[n + 1];
        toEnd[n] = 1;
        if (longestFrom(1) == NO_WAY) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder().append(toEnd[1]).append('\n');
        for (int city = 1; city != 0; city = then[city]) out.append(city).append(' ');
        System.out.println(out);
    }

    /** Most cities on a route from u to city n, u included, or NO_WAY. Computed once per city. */
    static int longestFrom(int u) {
        if (toEnd[u] != UNKNOWN) return toEnd[u];
        int most = NO_WAY;
        for (int v : next.get(u)) {
            int rest = longestFrom(v);
            if (rest != NO_WAY && rest + 1 > most) {
                most = rest + 1;
                then[u] = v;
            }
        }
        return toEnd[u] = most;
    }
}
```

#### Time complexity

**O(n + m).** Each city goes through its list once, and each flight causes one call. On the network with all forward flights and n = 25, it made 301 calls instead of 16,777,216. That is one per flight (300) and one for city 1.

#### Space complexity

**O(n + m)** for the lists and the two arrays, plus the nested calls: up to n of them on a long chain. That is the problem. I ran it with Java's default stack on chains. A chain of 10,000 cities worked. A chain of 20,000 ended with a `StackOverflowError`. The exact limit depends on the machine and its settings, but the statement allows 100,000.

#### The bridge to the next approach

> "The numbers are right and there are only n of them. What hurts is that the recursion has to walk to the far end of the network before it can compute anything. If I knew an order in which the cities can be computed one after another, a loop would do.
>
> Let me also turn the question around: the longest trip from 1 *to* v. Then v needs the numbers of all cities that have a flight into v. So v is ready when all its incoming flights have been used. I can count those."

### Approach 3: Use the cities in flight order (recommended)

#### What I say out loud

> "For each city I count the incoming flights that I haven't used yet. A city with count 0 has nothing left to wait for, so its number is final. I take it, use all its flights to improve the cities behind them, and lower their counts. City 1 starts with 1. All others start with 0, which means that they can't be reached from 1, and a city with 0 doesn't improve anybody. When a city improves another one, it is remembered as the city before it, so I can read the trip backwards."

#### Intuition

Think of tasks that depend on each other. You can only do a task when everything before it is done. An order that respects this is called a **[[a8-topological-sorting|topological order]]**. Drawn in this order, all arrows go from left to right:

```text
Example 2 in topological order

city:    1     3     5     4     2     6

flights: 1 --------------------------> 6
         1 --------------------> 2
         1 --------------> 4
               3 --> 5 --> 4 --> 2 --> 6

number:  1     0     0     2     3     4
```

Cities 3 and 5 stand between 1 and 4 in this order. They have to be handled, because 4 is waiting for the flight from 5. But their number is 0: nobody who starts in 1 gets there.

Notice that every number only depends on numbers further to the left. So one pass from left to right is enough. Building an answer from smaller answers, each computed once in a fixed order, is called [[a11-1d-dp|dynamic programming]]. The method that finds the order by counting incoming edges is **Kahn's algorithm**.

#### Algorithm

1. Build the lists of outgoing flights. `waiting[v]` is the number of flights into v.
2. Put every city with `waiting` 0 into a queue, also those that cannot be reached from 1.
3. `count[1] = 1`, all others 0.
4. Take a city u out of the queue. For each flight u to v: if `count[u] > 0` and `count[u] + 1 > count[v]`, set `count[v] = count[u] + 1` and `from[v] = u`. In any case lower `waiting[v]`, and if it is 0 now, add v to the queue.
5. If `count[n]` is 0, print `IMPOSSIBLE`. Otherwise fill an array from the back: n, `from[n]`, and so on.

#### Why it is correct

- **Every city gets its turn.** Suppose some cities were never taken out. Each of them still waits for a flight from another such city. Going back along these flights again and again must repeat a city at some point, and that would be a cycle. There is none.
- **Invariant:** when a city u is taken out, `count[u]` is the largest number of cities on a trip from 1 to u, or 0 if there is no trip.
  - For the first cities this holds: they have no incoming flights, so only city 1 can have a trip, and it has the number 1.
  - For a later city u, the last flight of any trip to u comes from a city p. All such p were taken out before u, with right numbers. Each of them offered `count[p] + 1`, and u kept the largest offer. A p with 0 offered nothing.
- **City 1 keeps its 1.** If there are flights into city 1, they come from cities that cannot be reached from 1, or there would be a cycle. Those have 0 and offer nothing.
- **The trip is right.** `count[from[v]]` was final when it was used, so going back lowers the number by exactly 1 per step. After `count[n]` cities we stand at the only city with the number 1.

**The 20-second version to say to the interviewer:**

> "I process a city only when all its incoming flights have been used. At that moment its number is final, because every trip to it ends with one of those flights. Then I offer number plus one to the next cities. Unreachable cities are processed as well, because others wait for them, but they offer nothing. Every city and every flight is handled once, so it's O(n + m)."

#### Dry run

Example 2. At the start `waiting` is 1: 0, 2: 2, 3: 0, 4: 2, 5: 1, 6: 2, and the queue is `1, 3`.

| Taken out u | `count[u]` | Offers | Waiting after | Queue after |
|---|---|---|---|---|
| 1 | 1 | 6, 2 and 4 all get 2, from 1 | 2: 1, 4: 1, 5: 1, 6: 1 | 3 |
| 3 | 0 | nothing for 5 | 2: 1, 4: 1, 6: 1 | 5 |
| 5 | 0 | nothing for 4 | 2: 1, 6: 1 | 4 |
| 4 | 2 | 2 improves from 2 to 3, from 4 | 6: 1 | 2 |
| 2 | 3 | 6 improves from 2 to 4, from 2 | none | 6 |
| 6 | 4 | no flights | none | empty |

Going back from 6: `from[6] = 2`, `from[2] = 4`, `from[4] = 1`. It prints `4` and `1 4 2 6`. City 6 first had the number 2 and city 2 did as well. Neither was used before it was final.

#### Java code

```java title="Approach 3: longest trips in topological order (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        int[] waiting = new int[n + 1];          // flights into the city that are not used yet
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            waiting[b]++;
        }

        int[] count = new int[n + 1];            // most cities on a route from 1; 0 = not reachable
        int[] from = new int[n + 1];             // the city before this one on that route
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int city = 1; city <= n; city++) if (waiting[city] == 0) ready.add(city);
        count[1] = 1;
        while (!ready.isEmpty()) {
            int u = ready.remove();              // every flight into u is used: count[u] is final
            for (int v : next.get(u)) {
                if (count[u] > 0 && count[u] + 1 > count[v]) {
                    count[v] = count[u] + 1;
                    from[v] = u;
                }
                if (--waiting[v] == 0) ready.add(v);
            }
        }

        if (count[n] == 0) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] route = new int[count[n]];
        for (int i = route.length - 1, u = n; i >= 0; i--, u = from[u]) route[i] = u;   // backwards
        StringBuilder out = new StringBuilder().append(route.length).append('\n');
        for (int city : route) out.append(city).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n + m).** Every city enters the queue once, when its count becomes 0. When it is taken out, its list is read once, and all lists together have m entries. That makes about 3 · 10^5 small steps for the largest input. At a rough 10^8 steps per second that is a few milliseconds. Reading the input costs more.

#### Space complexity

**O(n + m)**: m entries in the lists, and up to n in each of the three arrays and the queue. There is no recursion.

## 5. Comparison table

n = cities, m = flights. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every trip | exponential on dense networks | exponential, 2^(n − 2) trips | O(n + m) |
| 2. Remember the best way on | O(n + m) | O(n + m) | O(n + m), with up to n nested calls |
| 3. Topological order | O(n + m) | O(n + m) | O(n + m), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every trip | Needs no theory; can list all trips | Hopeless from about 30 well-connected cities | As a reference for tests |
| 2. Remember the best way on | Short; looks only at cities that 1 can reach; prints the trip forwards | Stack overflow on long chains | Small or shallow networks |
| 3. Topological order | A plain loop; finds a cycle too, if there is one | Must treat unreachable cities with care | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you find Approach 2 first, say it. It has the right idea, and the step to Approach 3 is a question of the order.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program has to look at essentially every flight, because the one it skips could be part of the only longest trip. That gives an Ω(n + m) lower bound.

**When another one is better in practice:** if the network is shallow, Approach 2 is less code. If the program must also work on networks with cycles, neither works: the longest trip without repeated cities is a very hard problem there (see the challenges).

**Where to stop:** when the number and the trip are right for Example 2. The next gain could only come from faster input reading.

## 7. Interview script: code it and test it

### What I say while coding

> "`waiting` counts incoming flights. I fill it while I read the input. If a flight is listed twice, it is counted twice and also removed twice."

> "All cities with count 0 go into the queue, not only city 1. City 4 waits for city 5, and city 5 can't be reached. If I never process 5, then 4 never gets its turn."

> "Zero means 'can't be reached from 1'. So I check `count[u] > 0` before I offer anything. The count of incoming flights goes down in either case."

> "I compare with `>` and keep the first of several equal trips. Any of them is accepted."

> "I know the length, so I fill the route from the back, in a loop."

### Testing out loud

**Example 1 (normal case):** 1 gives 2 to the cities 2 and 3. City 2 offers 3 to city 5. City 3 gives 3 to city 4, and city 4 gives 4 to city 5. Back: 5, 4, 3, 1. Prints `4` and `1 3 4 5`. Correct.

**The smallest network:** `2 1` / `1 2`. City 1 gives 2 to city 2. Prints `2` and `1 2`. Correct.

**The wrong direction:** `2 1` / `2 1`. City 2 has no incoming flight and is taken out first, with 0. It offers nothing. City 1 comes next and has no flights. `count[2]` is 0, so it prints `IMPOSSIBLE`. Correct.

**n has no incoming flight:** `3 1` / `1 2`. The queue starts with 1 and 3. City 3 stays at 0. Prints `IMPOSSIBLE`. Correct.

**A chain that cannot be reached:** `4 3` / `2 3` / `3 4` / `1 4`. City 1 gives 2 to city 4. City 2 and then city 3 are taken out with 0 and offer nothing. City 4 is taken out last with 2. Prints `2` and `1 4`. Correct.

**n has outgoing flights:** `4 3` / `1 4` / `4 2` / `2 3`. City 4 gets 2 and passes 3 to city 2, which passes 4 to city 3. Only `count[4]` matters. Prints `2` and `1 4`. Correct.

**Two trips of the same size:** `4 4` / `1 2` / `1 3` / `2 4` / `3 4`. City 2 gives 3 to city 4. City 3 offers 3 as well, and that is not larger. Prints `3` and `1 2 4`.

**Flights listed twice:** `3 5` / `1 3` / `1 3` / `1 2` / `2 3` / `2 3`. City 3 starts with a count of 4. City 1 lowers it by 2 and city 2 by 2, so it is ready after city 2. Prints `3` and `1 2 3`. Correct.

**Official tests:** all three approaches print a valid answer for the 12 CSES tests stored with this site. These are the small ones. My own largest tests for Approach 3, with n = 10^5, include two chains and a network with 199,997 flights.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One-way flights, no cycles, both ends count, unreachable cities |
| Naive ideas | 5 min | All trips; why "nearest first" thinking does not work here |
| One number per city | 6 min | The formula, and why cycles would break it |
| The order | 5 min | Counting incoming flights, what 0 means |
| Code | 11 min | Lists and counts, the loop, the way back |
| Trace | 5 min | Example 2, and a network without a trip |
| Challenges and follow-ups | 10 min | Greedy choices, cycles, weights |

**Where the time should go:** into two sentences. "A number is final when all incoming flights are used", and "unreachable cities are processed but offer nothing". The rest is a standard loop.

**If you get stuck:**

1. Fill in the numbers of a drawing by hand, and say which city you do next and why.
2. Write the recursive version with stored answers. It solves the problem for short trips and shows that you have the formula.
3. If only the number comes out right, check when `from` is set. It must be set together with the number.

## 9. Interviewer challenges

### About the idea

#### Why not breadth-first search?

**What they are testing:** whether you know what that search promises.

**How to reason:** it finds every city by the way with the fewest flights, and fixes the number at that moment.

**What I say:** "Breadth-first search gives the fewest cities. In my second example it reaches city 6 directly from city 1 and reports 2, but the answer is 4. For the longest trip I can't fix a number at the first arrival. A longer way may come later. I have to wait until the last flight into the city has been used."

**Nuance:** the loop looks almost the same as the one in [[cses-message-route|Message Route]]. The difference is when a city joins the queue: at the first arrival there, at the last one here.

#### Could you always continue with the city that has the largest number, like Dijkstra with "largest"?

**What they are testing:** whether you see why greedy choices work for shortest ways and fail for longest ones.

**How to reason:** for shortest ways, a detour can only make things worse, so the smallest number is final. For longest ways, a detour makes things better. The largest number is not final at all.

**What I say:** "No. In Example 2, after city 1, the cities 2, 4 and 6 all have the number 2. If I take 2 and fix it, 6 gets 3 and is fixed too. Then 4 comes, but the better way 1, 4, 2 is too late. The result is 3 instead of 4. I ran it to be sure."

**Nuance:** the same kind of failure happens to [[a8-dijkstra|Dijkstra's algorithm]] with negative edge costs, and for the same reason: a later detour can still improve a fixed number.

#### What if the network had cycles?

**What they are testing:** whether you know which part of the solution depends on the guarantee.

**How to reason:** two things break. The order does not exist, and the formula is wrong, because the best rest of the trip could use a city that was already visited.

**What I say:** "Then my loop would leave the cities on a cycle waiting forever, so I'd notice it: fewer than n cities come out of the queue. But I couldn't solve the task. The longest route without repeated cities in a general graph is NP-hard. No algorithm is known that is fast on every input."

**Nuance:** for up to about 20 cities you can use a table over sets of visited cities, as in [[cses-hamiltonian-flights|Hamiltonian Flights]].

### About the details

#### Why do you process cities that nobody can reach?

**What they are testing:** the most frequent mistake in this solution.

**How to reason:** such a city can have a flight into the reachable part. That flight is included in the count of the city behind it.

**What I say:** "Because reachable cities wait for them. If I start with only city 1 in the queue, Example 2 prints `2` and `1 6`. City 4 waits for city 5 forever, so the better trip is never found. The other way is to first mark what city 1 can reach, and to count only flights that start in a marked city."

**Nuance:** this is one more reason to test with a network that has a second entrance.

## 10. Follow-up questions the interviewer might ask

**"Each flight has a length. Find the trip with the largest total length."**
Offer `length[u] + w` instead of `count[u] + 1`. If lengths can be negative, 0 no longer means "not reachable": use a separate mark. Totals can pass the range of `int`, so use `long`. O(n + m) time and space.

**"How many different trips from 1 to n are there?"**
Same order, but add instead of taking the maximum: `ways[v] += ways[u]`, with `ways[1] = 1`. The numbers get huge, so they are asked modulo a prime. That is [[cses-game-routes|Game Routes]]. O(n + m).

**"The trip may start and end anywhere."**
Let every city start with the number 1, and take the largest number at the end. Then the chain 3, 5, 4, 2, 6 with five cities is the answer for Example 2. O(n + m).

**"Answer many questions: the longest trip from 1 to x."**
One pass gives `count` for every city. After that a question is O(1), or O(length) if the trip is printed.

**"What if you may pay for only k flights?"**
Keep a number for every city and every number of flights used, up to k. For "exactly d flights" the state is (city, d), and d grows with each step, so it even works with cycles if cities may repeat. O(k · (n + m)) time, O(k · n) space for the way back.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Giving every city the number 1 at the start.** Then a trip can begin anywhere. Example 2 prints `5` and `3 5 4 2 6` (verified).
- **Processing the cities as 1, 2, 3, ….** In Example 2 city 2 passes its number on before city 4 has improved it. The program prints `3`, and going back gives `4 2 6`, which does not even start in city 1 (verified).
- **Fixing the number at the first arrival.** Breadth-first search prints `2` and `1 6` for Example 2 (verified).

### Implementation mistakes

> [!MISTAKE] Leaving out the check `count[u] > 0`
> An unreachable city then offers 0 + 1. The network `3 1` / `2 3` prints `1` and `3` instead of `IMPOSSIBLE`. With `5 4` / `2 3` / `3 4` / `4 5` / `1 5` it prints `3` and `3 4 5` instead of `2` and `1 5` (both verified). Example 2 does not show this bug: it still prints the right answer there.

- **Putting only city 1 into the queue.** Example 2 prints `2` and `1 6` (verified).
- **Lowering `waiting[v]` only when v was improved.** Then some cities never become ready: Example 2 prints `2` and `1 6` (verified). The two steps have nothing to do with each other.
- **Setting `from[v]` without improving `count[v]`.** The number and the trip then no longer fit together.
- **Recursion for a chain of 10^5 cities.** On my machine 20,000 were already too many for the default stack.

## 12. Pattern recognition

**The pattern:** a best value over all paths in a directed graph without cycles. Take the vertices in topological order, and let each one pass its finished value on.

**Signals in the problem statement:**

- "There are no directed cycles", or a dependency that can only go one way.
- "Longest", "maximum number of", or "how many ways" on a directed graph.
- The value of a vertex can be written with the values of the vertices before it.
- n and m around 10^5.

**Related problems in this list:**

- [[cses-game-routes|Game Routes]]: count the trips instead of finding the longest.
- [[cses-course-schedule|Course Schedule]]: only the order itself is asked for.
- [[cses-message-route|Message Route]]: the fewest cities instead of the most, where cycles do no harm.
- [[cses-investigation|Investigation]]: several values at once, passed on in the order of the distance.
- [[cses-reachable-nodes|Reachable Nodes]]: a value that can't be passed on as one number.

**Takeaway:** in a graph without cycles, "longest" is as easy as "shortest", if every vertex waits for all its incoming edges.

## 13. 60-second revision card

**Key insight:** a city's number is final when all flights into it have been used. Counting the unused ones gives the order for free.

**Invariant:** when a city is taken out of the queue, `count` is the largest number of cities on a trip from 1 to it, or 0 if there is none.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Longest Flight Route with Kahn's algorithm"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        int[] waiting = new int[n + 1], count = new int[n + 1], from = new int[n + 1];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            waiting[b]++;
        }
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int city = 1; city <= n; city++) if (waiting[city] == 0) ready.add(city);
        count[1] = 1;
        while (!ready.isEmpty()) {
            int u = ready.remove();
            for (int v : next.get(u)) {
                if (count[u] > 0 && count[u] + 1 > count[v]) {
                    count[v] = count[u] + 1;
                    from[v] = u;
                }
                if (--waiting[v] == 0) ready.add(v);
            }
        }
        if (count[n] == 0) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] route = new int[count[n]];
        for (int i = route.length - 1, u = n; i >= 0; i--, u = from[u]) route[i] = u;
        StringBuilder out = new StringBuilder().append(route.length).append('\n');
        for (int city : route) out.append(city).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- All cities without incoming flights go into the queue.
- `count[u] > 0` before an offer; `waiting[v]` goes down in any case.
- Only city 1 starts with 1.
- Not in the order of the city numbers, and not with deep recursion.

**What to say in one breath:** "No cycles means there is an order in which all flights go forward. I get it by counting incoming flights. In that order each city offers its number plus one to the next ones, and remembers where the best offer came from. Unreachable cities have zero and offer nothing. Then I read the trip backwards from n. O(n + m)."
