---
problemId: cses-shortest-routes-i
title: Shortest Routes I
source: cses
sourceUrl: https://cses.fi/problemset/task/1671
difficulty: medium
patterns: [graphs, shortest-path, heap]
relatedLessons: [a8-dijkstra, a7-priority-queues, a8-bellman-ford, a8-graph-representation]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n cities, numbered from 1 to n, and m flights. A flight goes in one direction only, from city a to city b, and it has a length c. The length of a route is the sum of the lengths of its flights. Starting in city 1, find the length of the shortest route to every city, and print the n numbers in one line.

**Example 1** (the CSES example)

- Input: 3 cities and the flights `1 2 6`, `1 3 2`, `3 2 3`, `1 3 4`.
- Output: `0 5 2`
- Why: the direct flight to city 2 has length 6. Going through city 3 costs 2 + 3 = 5, which is shorter, although it takes two flights. There are two flights from 1 to 3, and the one with length 2 is better. City 1 has distance 0, because you are already there.

**Example 2** (an extra example)

- Input: 5 cities and the flights `4 5 4`, `2 4 1`, `3 2 5`, `3 4 9`, `1 2 10`, `1 3 2`, `1 3 4`, `5 3 1`.
- Output: `0 7 2 8 12`
- Why: the best route to city 5 is 1 → 3 → 2 → 4 → 5 with 2 + 5 + 1 + 4 = 12. It visits all the cities.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- Every length is between 1 and 10^9.
- Every city can be reached from city 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This problem is the base of a whole family. The time you spend on it now pays off several times.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the five cities of Example 2 with arrows, and write the length on each arrow.
3. Write 0 next to city 1. Then write down the numbers of the other cities as you find routes. Cross a number out when you find a shorter route.
4. After each step, ask: which number can no longer change? How do I know?
5. Count the steps of your first solution for 100,000 cities and 200,000 flights.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at all flights that leave city 1, and take the shortest one. Can there be a shorter route to the city where it lands? Such a route would have to start with another flight from city 1.

> [!HINT] Hint 2: the kind of tool you need
> The same argument works again and again: among the cities whose number may still change, the one with the smallest number is finished. So you repeatedly need the smallest of many numbers, while new numbers arrive. There is a data structure for exactly this.

> [!HINT] Hint 3: almost the whole plan
> Keep an array with the best distance so far, and a heap with pairs (distance, city). Take out the smallest pair. If its distance is larger than the one in the array, it is outdated, so throw it away. Otherwise this city is finished: look at its flights once, and whenever one gives a shorter distance, update the array and put a new pair into the heap.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `0 5 2` and `0 7 2 8 12` for the two examples
- [ ] I can explain why the city with the smallest open number is finished
- [ ] I can point to the place in this argument where a negative length would break it
- [ ] I know the largest possible distance, and my number type can hold it
- [ ] I can say what happens to a pair in the heap when a shorter route is found later

## 3. Interview script: understand the problem (≈4 min)

**Me:** The flights are one-way, and a route may use as many flights as it wants? Only the total length counts?

**Interviewer:** Yes. The number of flights doesn't matter.

**Me:** So a breadth-first search isn't enough. It finds the route with the fewest flights. In the first example, the direct flight to city 2 has length 6, and the route with two flights has length 5.

**Interviewer:** Right.

**Me:** Can there be several flights between the same two cities?

**Interviewer:** Yes, the example has two from 1 to 3.

**Me:** Then I keep all of them, and the shorter one will win. What about a flight from a city to itself?

**Interviewer:** The statement doesn't exclude it.

**Me:** It can never help, because its length is positive. And are all lengths positive?

**Interviewer:** Between 1 and 10^9.

**Me:** That's important, I'll come back to it. A route has at most n − 1 flights, because visiting a city twice only adds length. So the largest distance is 99,999 · 10^9, about 10^14. That needs a `long`. Let me draw the second example.

```mermaid title="Example 2: five cities, eight flights"
flowchart LR
    C1["1"] -->|"2"| C3["3"]
    C1 -->|"4"| C3
    C1 -->|"10"| C2["2"]
    C3 -->|"5"| C2
    C3 -->|"9"| C4["4"]
    C2 -->|"1"| C4
    C4 -->|"4"| C5["5"]
    C5 -->|"1"| C3
```

**Me:** From city 1, I can fly to 3 with length 2, and to 2 with length 10. City 3 is at 2, and nothing can beat that, since any other way out of city 1 already costs more. Through 3, city 2 costs 7 instead of 10. Then city 4 costs 8, and city 5 costs 12.

**Interviewer:** You said "nothing can beat that". Keep this sentence in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | n · m = 2 · 10^10 and n² = 10^10 are both too many steps. I need about (n + m) · log. |
| 1 ≤ c ≤ 10^9 | No negative lengths, so a route never gets shorter by going on. Sums do not fit into an `int`. |
| Every city can be reached from city 1 | I don't need a special output for unreachable cities. |
| Flights are one-way | Each flight goes into one list only, the one of its start. |
| Time limit 1 s | 600,000 numbers to read: use a buffered reader and one `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Several flights between the same cities are possible | I store all of them in a list. A table with one number per pair would lose one. |
| A flight from a city to itself is possible | It changes nothing: the new distance is larger than the old one. No special case. |
| The number of flights on a route does not matter | Plain breadth-first search gives wrong answers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space after the last number is fine | The judge compares numbers. |
| The distance to city 1 is 0, even if there is a round trip | The empty route has length 0, and no flight has a negative length. |

### Edge cases I will keep in mind

- One city with a flight to itself: `1 1` with `1 1 1`.
- Three flights between the same cities: `2 3` with `1 2 7`, `1 2 3`, `1 2 5`.
- A flight to itself and a way back: `3 4` with `1 2 4`, `2 2 1`, `2 1 1`, `2 3 1`.
- Two routes with the same length: `4 4` with `1 2 1`, `1 3 1`, `2 4 1`, `3 4 1`.
- Long flights in a row: `4 3` with `1 2 1000000000`, `2 3 1000000000`, `3 4 1000000000`. The last distance is above the limit of `int`.
- The largest inputs: 100,000 cities in a chain, and a city that gets a better distance 50,000 times.

## 4. Think out loud: from first idea to best solution

> "I start with an array of distances and improve it with every flight, until nothing changes. That is correct, but it looks at the same flights many times, often too early. If I handled a city only when its distance is final, each flight would be needed once. So the question becomes: which city is final next? And then: how do I find it fast?"

### Approach 1: Try every flight until nothing changes (too slow)

#### What I say out loud

> "Each city gets a number: the shortest route I know so far. City 1 has 0, all others have infinity. Then I go through all flights. If the flight from a to b gives a shorter route to b, I write it down. I repeat this until a whole pass changes nothing."

#### Intuition

Suppose I know a route to city a with length 7, and there is a flight from a to b with length 1. Then I also know a route to b with length 8. If the number at b is larger than 8, I replace it. This step is called **relaxing** the flight. All solutions on this page consist of it. They differ only in the order.

One pass over the flights may not be enough. In Example 2, the flight 4 → 5 comes first in the input. At that moment nobody knows a route to 4, so the flight is useless. It becomes useful later.

The idea with repeated passes is known as the **Bellman-Ford algorithm**. The lesson [[a8-bellman-ford|Bellman-Ford]] treats it in detail.

#### Algorithm

1. `dist[1] = 0`, and all others are infinity.
2. Go through all flights a → b with length c. If `dist[a]` is known and `dist[a] + c < dist[b]`, set `dist[b] = dist[a] + c`.
3. If something changed in this pass, do another one.
4. Print the distances.

#### Why it is correct

- **No number is ever too small.** Every number is the length of a real route: a known route plus one more flight.
- **At the end no number is too large.** Take a shortest route to some city: 1 → x → y → … When a pass changes nothing, no flight on this route gives an improvement. So `dist[x]` is at most the length of the first flight, `dist[y]` is at most the length of the first two flights, and so on up to the end.
- **It ends.** After pass k, all cities whose shortest route has at most k flights are right. A shortest route never needs more than n − 1 flights. So after at most n − 1 passes everything is right, and one more pass sees no change.

#### Dry run

Example 2, with the flights in the order of the input.

| Pass | Improvements, in this order | dist of 1 … 5 |
|---|---|---|
| start | | 0 ∞ ∞ ∞ ∞ |
| 1 | 2 = 10 (from 1), 3 = 2 (from 1) | 0 10 2 ∞ ∞ |
| 2 | 4 = 11 (from 2), 2 = 7 (from 3) | 0 7 2 11 ∞ |
| 3 | 5 = 15 (from 4), 4 = 8 (from 2) | 0 7 2 8 15 |
| 4 | 5 = 12 (from 4) | 0 7 2 8 12 |
| 5 | none | 0 7 2 8 12, stop |

Look at city 4 in pass 2. It got 11, because city 2 still had the bad number 10. This wrong number went on to city 5 in pass 3. Both had to be repaired later.

#### Java code

```java title="Approach 1: try every flight until nothing changes (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long INF = Long.MAX_VALUE;            // "no route known yet"
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] from = new int[m], to = new int[m], length = new int[m];
        for (int i = 0; i < m; i++) {
            from[i] = nextInt();
            to[i] = nextInt();
            length[i] = nextInt();
        }
        long[] dist = new long[n + 1];
        Arrays.fill(dist, INF);
        dist[1] = 0;
        while (relaxAll(from, to, length, dist)) { }   // stop after a pass without a change

        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(dist[city]).append(' ');
        System.out.println(out);
    }

    /** Tries every flight once. Returns whether some distance became smaller. */
    static boolean relaxAll(int[] from, int[] to, int[] length, long[] dist) {
        boolean changed = false;
        for (int i = 0; i < from.length; i++) {
            if (dist[from[i]] == INF) continue;        // INF + length would overflow
            long d = dist[from[i]] + length[i];
            if (d < dist[to[i]]) {
                dist[to[i]] = d;
                changed = true;
            }
        }
        return changed;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · m)** in the worst case, where n is the number of cities and m the number of flights. Each pass looks at m flights, and there are at most n passes.

The worst case is easy to build: a chain 1 → 2 → 3 → …, with the last flight first in the input. Then every pass finishes only one more city. With 5,000 cities I counted 5,000 passes. With 100,000 cities and 200,000 flights, this can mean 2 · 10^10 looks at a flight. With the rough guide of 10^8 simple steps per second, that is minutes and not one second.

On random maps it is much better. For 100,000 cities and 200,000 random flights I counted 15 passes. But the judge can choose the order.

#### Space complexity

**O(n + m)**: the three arrays of flights and one array of distances.

#### The bridge to the next approach

> "The waste comes from flights that I used too early. I passed on the number 10 of city 2, and it was wrong. If I use the flights of a city only when its number is final, I use every flight once. So which number can I trust? In the drawing I trusted city 3 at once, because it had the smallest number. Let me check whether this always works."

### Approach 2: Always finish the nearest open city (too slow)

#### What I say out loud

> "I call a city closed when its distance is final. All others are open. In each round I look at all open cities and take the one with the smallest number. I claim that this number is final. So I close the city and relax its flights, once and for all. After n rounds, everything is closed."

#### Intuition

Imagine water that starts in city 1 and runs through all flights at the same speed. A flight of length 5 takes 5 seconds. The moment when a city gets wet is its shortest distance. The cities get wet in the order of their distances, the nearest one first.

I don't have to watch every second. I can jump from one event to the next. The next city to get wet is the open one with the smallest number. This is **Dijkstra's algorithm**, and the lesson is [[a8-dijkstra|Dijkstra]].

#### Algorithm

1. `dist[1] = 0`, all others are infinity. All cities are open.
2. Repeat n times:
   - look at all cities, and choose the open one with the smallest distance;
   - close it;
   - relax all flights that leave it.
3. Print the distances.

#### Why it is correct

**The claim:** when a city u is chosen, `dist[u]` is the length of the shortest route to u.

`dist[u]` is the length of a real route, so it can't be too small. I have to show that no other route is shorter. Take any route from 1 to u. City 1 is closed and u is still open. So somewhere on this route there is a first open city. Call it y, and call the closed city before it x.

```text
   closed cities        |   open cities
                        |
   1 --> ... --> x -----|--> y --> ... --> u
                        |
   \______________________/   \____________/
     at least dist[y]          at least 0
```

Read the picture from left to right:

1. When x was closed, its flights were relaxed. So `dist[y]` is at most `dist[x]` plus this flight. And `dist[x]` was final. So the part of the route up to y is **at least** `dist[y]` long.
2. The rest, from y to u, has a length of at least 0. **This is the only place where I use that no length is negative.**
3. So the whole route is at least `dist[y]` long. And `dist[y] ≥ dist[u]`, because both are open and I chose the smallest one.

Together: every route to u is at least `dist[u]` long. The claim is true. It is also possible that y is u itself. Then the rest is empty, and the argument still holds.

If a flight from y to u could have length −100, step 2 would fail. A route that looks bad at y could become the best one at u. Then Dijkstra closes u too early.

#### Dry run

Example 2. The row shows the distances before the choice.

| Round | dist of 1 … 5 | Closed before | Chosen | Relaxed flights |
|---|---|---|---|---|
| 1 | 0 ∞ ∞ ∞ ∞ | none | 1 | 2 = 10, 3 = 2, the other flight to 3 gives 4: no |
| 2 | 0 10 2 ∞ ∞ | 1 | 3 | 2 = 7, 4 = 11 |
| 3 | 0 7 2 11 ∞ | 1, 3 | 2 | 4 = 8 |
| 4 | 0 7 2 8 ∞ | 1, 3, 2 | 4 | 5 = 12 |
| 5 | 0 7 2 8 12 | 1, 3, 2, 4 | 5 | to 3: 13 is not better than 2 |

The chosen cities have the distances 0, 2, 7, 8, 12. They never go down. And each of the eight flights was used once. City 2 waited until its number was right, so the 10 was never passed on.

#### Java code

```java title="Approach 2: Dijkstra, scanning for the nearest open city (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        List<List<int[]>> flights = new ArrayList<>(); // flights.get(a): the pairs {b, length}
        for (int city = 0; city <= n; city++) flights.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt(), length = nextInt();
            flights.get(a).add(new int[] {b, length});
        }
        long[] dist = new long[n + 1];
        Arrays.fill(dist, Long.MAX_VALUE);
        dist[1] = 0;
        boolean[] closed = new boolean[n + 1];
        for (int round = 0; round < n; round++) {
            int city = nearestOpen(dist, closed);
            closed[city] = true;                       // dist[city] is final now
            for (int[] f : flights.get(city)) {
                dist[f[0]] = Math.min(dist[f[0]], dist[city] + f[1]);
            }
        }

        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(dist[city]).append(' ');
        System.out.println(out);
    }

    /** The open city with the smallest distance. Looks at all cities. */
    static int nearestOpen(long[] dist, boolean[] closed) {
        int best = 0;                                  // dist[0] stays at the maximum
        for (int city = 1; city < dist.length; city++) {
            if (!closed[city] && dist[city] < dist[best]) best = city;
        }
        return best;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n² + m)**. There are n rounds, and each one looks at n cities. The flights cost O(m) in total, because each one belongs to one city, and each city is closed once.

For n = 100,000 the scans alone are 10^10 looks. That is again far too slow. Note that the flights are no problem any more: 200,000 relaxations are nothing. All the time goes into the search for the smallest number.

#### Space complexity

**O(n + m)**: the lists of flights, the distances and the marks.

#### The bridge to the next approach

> "The order is right now, and the relaxations are cheap. What is slow is the question 'which open city has the smallest number?'. I ask it n times, and between two questions only a few numbers change. A sorted list would make the question fast, but changes slow. A heap gives me both: insert and remove the smallest in logarithmic time. One detail remains. When a number becomes smaller, the pair in the heap is wrong. I have to think about that."

### Approach 3: Dijkstra with a heap (recommended)

#### What I say out loud

> "I put pairs of distance and city into a heap. The smallest one comes out first. When I find a shorter route to a city, I don't search for its old pair. I add a new one. The new pair is smaller, so it comes out earlier. When the old one comes out later, I see that its distance is larger than the one in my array, and I skip it."

#### Intuition

A **heap**, in Java a `PriorityQueue`, returns the smallest element. Adding and removing cost O(log size). The lesson is [[a7-priority-queues|Priority Queues]].

The difficulty: Java's `PriorityQueue` can't change an element that is already inside. `remove(Object)` exists, but it searches through the whole heap. So I leave the old pair where it is, and I add a better one. This trick is called **lazy deletion**. An outdated entry is not deleted when it becomes wrong. It is skipped when it comes out.

This is the heap of Example 2 right after city 4 was handled:

```text
heap:   (10, 2)     (11, 4)     (12, 5)

dist:   city 2 = 7  city 4 = 8  city 5 = 12

        10 > 7      11 > 8      12 = 12
        outdated    outdated    valid
```

Notice that I can see from the pair alone whether it is outdated. I compare it with `dist`. I need no extra mark.

I do not need an array for "closed" either. A new pair is added only when the distance gets smaller. So all pairs of one city have different distances, and exactly one of them has the final distance. That pair closes the city.

#### Algorithm

1. `dist[1] = 0`, all others are infinity. The heap contains (0, city 1).
2. While the heap is not empty, take out the pair (d, city) with the smallest d.
   - If d is larger than `dist[city]`, skip it.
   - Otherwise, for each flight from this city to b with length c: if d + c is smaller than `dist[b]`, store it, and add the pair (d + c, b).
3. Print the distances.

#### Why it is correct

It makes the same choices as Approach 2, so the proof is the same. I only have to check that the heap gives me the nearest open city.

- Every open city with a known distance has a pair with its current distance in the heap. The pair was added at the moment when the distance was written.
- So the smallest pair that is not outdated belongs to the open city with the smallest distance.
- Skipping an outdated pair loses nothing. The same city had a smaller pair, which came out before.

When two pairs have the same distance, the heap may return them in any order. That changes the order of the work and not the distances, because the proof allows any of the smallest cities.

**Invariant:** the distances come out of the heap in non-decreasing order. Every city that came out with a valid pair has its final distance.

**The 30-second version to say to the interviewer:**

> "I always finish the open city with the smallest known distance. Any other route to it would have to leave the finished area through another open city. That city is at least as far away, and the rest of the route can't be negative. So the distance is final, and I need the flights of each city only once. The heap finds the next city. Outdated entries are skipped when they come out."

#### Dry run

Example 2.

| Taken out | Valid? | Changes | Heap afterwards | dist of 1 … 5 |
|---|---|---|---|---|
| (0, 1) | yes | 2 = 10, 3 = 2 | (2, 3) (10, 2) | 0 10 2 ∞ ∞ |
| (2, 3) | yes | 2 = 7, 4 = 11 | (7, 2) (10, 2) (11, 4) | 0 7 2 11 ∞ |
| (7, 2) | yes | 4 = 8 | (8, 4) (10, 2) (11, 4) | 0 7 2 8 ∞ |
| (8, 4) | yes | 5 = 12 | (10, 2) (11, 4) (12, 5) | 0 7 2 8 12 |
| (10, 2) | no, 10 > 7 | skip | (11, 4) (12, 5) | 0 7 2 8 12 |
| (11, 4) | no, 11 > 8 | skip | (12, 5) | 0 7 2 8 12 |
| (12, 5) | yes | to 3: 13 is not better | empty | 0 7 2 8 12 |

The cities come out in the order 1, 3, 2, 4, 5, the same as in Approach 2. Seven pairs were added for five cities. The two extra ones are the two improvements.

#### Java code

```java title="Approach 3: Dijkstra with a heap (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        List<List<int[]>> flights = new ArrayList<>(); // flights.get(a): the pairs {b, length}
        for (int city = 0; city <= n; city++) flights.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt(), length = nextInt();
            flights.get(a).add(new int[] {b, length});
        }
        long[] dist = new long[n + 1];
        Arrays.fill(dist, Long.MAX_VALUE);
        dist[1] = 0;
        // Entries are {distance, city}. The smallest distance comes out first.
        PriorityQueue<long[]> heap = new PriorityQueue<>((x, y) -> Long.compare(x[0], y[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] entry = heap.poll();
            int city = (int) entry[1];
            if (entry[0] > dist[city]) continue;       // outdated: a shorter route came later
            for (int[] f : flights.get(city)) {        // dist[city] is final now
                long d = entry[0] + f[1];
                if (d < dist[f[0]]) {
                    dist[f[0]] = d;
                    heap.add(new long[] {d, f[0]});    // the older entry stays in the heap
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(dist[city]).append(' ');
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((n + m) log m)**, where n is the number of cities and m the number of flights.

- Each city is handled once, with its one valid pair. So each flight is looked at once.
- Each look adds at most one pair. Together with the start, at most m + 1 pairs enter the heap, and each one leaves it once.
- One heap operation costs O(log(size)), and the size is at most m + 1.

You often read O(m log n) or O((n + m) log n) instead. This is the same order of growth when no two flights connect the same pair of cities in the same direction. Then m ≤ n², so log m ≤ 2 · log n. With parallel flights m could be larger than n² in theory. Here, log₂ m is below 18 in any case.

For the largest input that is up to 200,001 pairs in and out, with about 18 steps each: a few million steps. I counted two inputs with n = 100,000:

| Input | Pairs added | Skipped | Largest heap |
|---|---|---|---|
| 200,000 random flights | 108,342 | 8,342 | 25,612 |
| one city that improves 50,000 times | 149,999 | 49,999 | 99,998 |

#### Space complexity

**O(n + m)**: the lists hold m flights, `dist` holds n numbers, and the heap holds up to m + 1 pairs. The heap can be larger than the number of cities, because of the outdated pairs.

#### The bridge to the alternative

> "Lazy deletion keeps old pairs. If I want at most one entry per city, I need a structure that can also remove a given element quickly. A balanced search tree can do that."

### Alternative: One entry per city in a TreeSet

#### What I say out loud

> "I use a sorted set of cities, ordered by their distance. When a distance gets smaller, I take the city out, change the number, and put it back. The set never contains an outdated entry, and it never has more than n elements."

#### Intuition

A `TreeSet` is a balanced search tree. It finds, removes and inserts any element in O(log size). So "make this key smaller", an operation called **decrease-key**, becomes remove plus add.

There are two traps:

- The set finds a city by comparing distances. If I change `dist[b]` while b is inside, the set searches in the wrong place. So the order must be: remove, change, add.
- A set keeps only one of two elements that compare as equal. Two cities with the same distance are not the same city. So the comparison needs the city number as a tie-breaker.

#### Algorithm

1. `dist[1] = 0`. The set contains city 1. It is ordered by distance and then by number.
2. While the set is not empty, take out the first city.
3. For each of its flights that gives a shorter distance to b: remove b from the set, store the distance, and add b.

#### Why it is correct

The set contains exactly the open cities with a known distance, each with its current distance. Its first element is the nearest open city. The rest is the proof of Approach 2. A closed city never comes back, because its distance can't get smaller any more.

#### Dry run

Example 2. The set is shown before the first city is taken out.

| Set, nearest city first | dist of 1 … 5 | Taken out | Changes |
|---|---|---|---|
| 1 | 0 ∞ ∞ ∞ ∞ | 1 | 2 = 10, 3 = 2 |
| 3, 2 | 0 10 2 ∞ ∞ | 3 | 2 = 7, 4 = 11 |
| 2, 4 | 0 7 2 11 ∞ | 2 | 4 = 8 |
| 4 | 0 7 2 8 ∞ | 4 | 5 = 12 |
| 5 | 0 7 2 8 12 | 5 | none |

Five rounds for five cities, and no skipped entry.

#### Java code

```java title="Alternative: one entry per city in a TreeSet"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        List<List<int[]>> flights = new ArrayList<>(); // flights.get(a): the pairs {b, length}
        for (int city = 0; city <= n; city++) flights.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt(), length = nextInt();
            flights.get(a).add(new int[] {b, length});
        }
        long[] dist = new long[n + 1];
        Arrays.fill(dist, Long.MAX_VALUE);
        dist[1] = 0;
        // Sorted by distance. Equal distances are sorted by number, or one city would be lost.
        TreeSet<Integer> open = new TreeSet<>((x, y) ->
                dist[x] != dist[y] ? Long.compare(dist[x], dist[y]) : Integer.compare(x, y));
        open.add(1);
        while (!open.isEmpty()) {
            int city = open.pollFirst();               // dist[city] is final now
            for (int[] f : flights.get(city)) {
                long d = dist[city] + f[1];
                if (d < dist[f[0]]) {
                    open.remove(f[0]);                 // take it out before its key changes
                    dist[f[0]] = d;
                    open.add(f[0]);
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) out.append(dist[city]).append(' ');
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((n + m) log n)**. There are at most m updates with one remove and one add each, and n times the first element is taken. Each operation costs O(log n), since the set has at most n elements.

#### Space complexity

**O(n + m)** for the lists of flights, but the set itself has at most n elements instead of m + 1. Each element is a tree node with several references, so in memory it is not smaller in every case.

## 5. Comparison table

n = number of cities (at most 100,000), m = number of flights (at most 200,000). Nothing here depends on chance, so both time columns are equal. The space contains the lists of flights.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every flight until nothing changes | O(n · m) | O(n · m), about 2 · 10^10 | O(n + m) |
| 2. Dijkstra with a scan | O(n² + m) | O(n² + m), about 10^10 | O(n + m) |
| 3. Dijkstra with a heap | O((n + m) log m) | O((n + m) log m) | O(n + m), heap up to m + 1 pairs |
| Alternative: TreeSet | O((n + m) log n) | O((n + m) log n) | O(n + m), set up to n cities |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every flight until nothing changes | Very short; allows negative lengths | Depends on the order of the flights; up to n passes | Negative lengths, or a small input |
| 2. Dijkstra with a scan | No heap; O(n²) whatever m is | Looks at all cities in every round | Dense maps, where m is close to n² |
| 3. Dijkstra with a heap | Fast on sparse maps; short code | Outdated entries need a check | The answer |
| Alternative: TreeSet | No outdated entries; at most n elements | Two traps with the order; more work per step in Java | You must limit the size of the queue |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Name Approach 1 as the simple correct idea. Then spend your time on the claim "the nearest open city is final". The heap is only the tool that finds this city quickly.

**Is it optimal?** It is the standard answer, and it is fast enough by a wide margin. In the worst case a correct program must look at essentially every flight, so Ω(n + m) is a lower bound, and the heap adds a logarithmic factor. In theory there are better bounds: a Fibonacci heap gives O(m + n log n). Nobody expects it in an interview, and it is rarely faster in practice.

**When another one is better in practice:** if almost every pair of cities has a flight, Approach 2 is better, since n² is then about m, and the logarithm disappears. [[nc-network-delay-time|Network Delay Time]] is such a case.

**When to stop:** when the outdated entries are skipped and the distances are `long`. Do not try to delete old entries from the heap.

## 7. Interview script: code it and test it

### What I say while coding

> "I read with a `BufferedReader`. There are up to 600,000 numbers, and `Scanner` would use up a good part of the second."

> "The flights go into a list per start city. Two flights between the same cities are two entries. I don't have to compare them."

> "`dist` is a `long` array. The largest distance is about 10^14. Infinity is `Long.MAX_VALUE`. I never add anything to infinity, because only cities with a known distance enter the heap."

> "The comparator uses `Long.compare` and no subtraction. A difference of two such numbers doesn't fit into the `int` that a comparator returns."

> "This line is the lazy deletion: if the pair is larger than the array, it's outdated, so continue."

> "I compare with a strict 'smaller'. With 'smaller or equal', routes of the same length would add useless pairs."

### Testing out loud

**Normal case:** the CSES example. (0, 1) gives 2 = 6 and 3 = 2, and the flight with length 4 is not better. (2, 3) gives 2 = 5. (5, 2) has no flights. (6, 2) is outdated. Prints `0 5 2`. Correct.

**One city:** `1 1 1`. The flight to itself gives 1, which is not smaller than 0. Prints `0`. Correct.

**Three flights between the same cities:** lengths 7, 3, 5. The first one writes 7, the second one 3, and 5 is not better. (3, 2) is valid, (7, 2) is outdated. Prints `0 3`. Correct.

**A flight to itself and a way back:** (4, 2) tries 2 with 5, 1 with 5, and 3 with 5. Only city 3 improves. Prints `0 4 5`. Correct.

**Two routes with the same length:** cities 2 and 3 both have distance 1. The first of them writes 4 = 2. The second one finds 2 again, which is not smaller, so nothing is added. Prints `0 1 1 2`, whichever comes first. Correct.

**Long flights in a row:** the distances are 10^9, 2 · 10^9 and 3 · 10^9. Prints `0 1000000000 2000000000 3000000000`. Correct, thanks to `long`.

**The largest inputs:** in a chain of 100,000 cities with the length 10^9, the heap never has more than one pair, and the last distance is 99,999,000,000,000. If one city improves 50,000 times, there are 49,999 outdated pairs. Each of them costs one removal and one comparison.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One-way, positive lengths, several flights, the largest sum |
| First idea and its cost | 4 min | Relaxing in passes, n · m |
| The claim and its proof | 8 min | Why the nearest open city is final |
| From the scan to the heap | 4 min | What is slow, lazy deletion |
| Code | 9 min | Lists, `dist`, heap, output |
| Trace | 5 min | Example 2 with an outdated pair |
| Challenges and follow-ups | the rest, about 11 min | Negative lengths, heap size, printing the route |

**Where the time should go:** into the proof. Many candidates know the code by heart. Few can say where the non-negative lengths are needed.

**If you get stuck:**

1. Write Approach 1. It is a correct solution in ten lines, and it contains the relaxation that you need later.
2. Ask which number on your drawing can no longer change. That leads to the nearest open city.
3. If you don't remember how to update a heap, say so, and add a second pair. That is the solution.

## 9. Interviewer challenges

### About the idea

#### What happens if one flight has a negative length?

**What they are testing:** whether you know which step of the proof needs the assumption.

**How to reason:** look for a route that is bad in the middle and good at the end.

**What I say:** "The proof says that the rest of a route can't be negative. Take the flights 1 → 2 with 2, 1 → 3 with 3, 3 → 2 with −2, and 2 → 4 with 1. The scan version closes city 2 at distance 2, and then uses its flight to city 4: 3. Later city 3 improves city 2 to 1, but city 2 is closed, so city 4 keeps 3. The right answer is 2. For negative lengths I'd use Bellman-Ford."

**Nuance:** I ran this example. Approach 2 prints `0 1 3 3`. Approach 3 prints `0 1 3 2`, which is right, because it has no closed marks: a better distance adds a new pair, and the city is handled again. So it repairs itself, as long as no round trip has a negative length. But a city can then be handled many times, in bad cases exponentially often. Don't sell this as a solution.

#### Why can't you mark a city as finished when it enters the heap?

**What they are testing:** whether you see the difference to breadth-first search.

**How to reason:** in BFS, the first route to a city is a shortest one. Ask whether that is true here.

**What I say:** "In BFS every step costs the same, so the first discovery is the best one. Here the first discovery can be a long direct flight. In the CSES example, city 2 is discovered with 6, and the route through 3 gives 5. If I mark it at the discovery, the output is `0 6 2`. A city is finished when it leaves the heap with a valid pair."

**Nuance:** there are problems in which marking at the entry is correct. It works when the cost of entering a place does not depend on where you come from. [[nc-swim-in-rising-water|Swim in Rising Water]] is one.

### About the heap

#### Is the check for outdated pairs needed for correctness?

**What they are testing:** whether you can separate correctness from running time.

**How to reason:** ask what an outdated pair would do if you handled it.

**What I say:** "Without the check, the result is still right. The pair carries a larger distance, so it can't improve anything that the smaller pair didn't improve before. But the city's flights are read again, once per outdated pair. If one city improves 50,000 times and has 50,000 flights, that hurts."

**Nuance:** I counted it on that map with 100,000 cities. With the check, the program looks at 149,998 flights. Without it, 2,500,049,999. The output is the same.

#### How large can the heap get, and does it matter?

**What they are testing:** whether you say n when it should be m.

**How to reason:** count the additions. There is at most one per flight.

**What I say:** "Each flight is relaxed once, and it adds at most one pair. So the heap has at most m + 1 pairs, and here that's 200,001. It costs memory, but the time per operation hardly changes: log₂ of 200,000 is about 18, and log₂ of 100,000 is about 17."

**Nuance:** if memory is tight, use the `TreeSet`, or a hand-written heap that knows the position of every city and can move it up. Both have at most n entries.

### About the numbers

#### Why `long`, if every length fits into an `int`?

**What they are testing:** whether you check sums and not only inputs.

**How to reason:** multiply the largest number of flights on a route by the largest length.

**What I say:** "A shortest route has up to 99,999 flights of length up to 10^9. That's about 10^14, and `int` ends at about 2.1 · 10^9. Already three flights are too many. With `int`, my test with three long flights prints −1294967296 for the last city."

**Nuance:** infinity has its own trap. `Long.MAX_VALUE` plus any positive length is negative, and a negative number looks like a very short route. In Approach 3 this can't happen. In Approach 1 it can, and so it has the extra check.

## 10. Follow-up questions the interviewer might ask

**"Print the route to a city, and not only its length."**
Store for each city the city that gave it its last improvement. At the end, follow these links back from the target to city 1, and reverse the list. O(n) more space, and O(length of the route) time for each route.

**"I only need the distance to one city."**
Stop when this city comes out of the heap with a valid pair. Its distance is final at that moment. Not earlier: when it enters the heap, a better route may still follow. The worst case stays O((n + m) log m).

**"How many shortest routes are there?"**
Keep a counter per city. A strict improvement copies the counter of the previous city, and an equal distance adds it. Since every length is positive, a city's counter is final when the city comes out. The same O((n + m) log m) time and O(n + m) space. [[cses-investigation|Investigation]] asks for this and more.

**"You have one coupon that halves the price of a flight."**
Then a state is a city plus the information whether the coupon is used. That gives 2n states and 3m flights between them, and the same algorithm runs on them in O((n + m) log m). See [[cses-flight-discount|Flight Discount]].

**"I want the distances between all pairs of cities."**
Run the algorithm from every city: O(n · (n + m) log m) time, and n² numbers of output. For small n, a table that allows one more city as a stop in each round is shorter: O(n³) time and O(n²) space. That is [[cses-shortest-routes-ii|Shortest Routes II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using breadth-first search.** It finds the fewest flights. In the CSES example it would take the direct flight with length 6 to city 2.
- **Saying "the nearest city is final" without a reason.** The reason is that the rest of a route is never negative. If you can't name it, you can't answer the first challenge.
- **Relaxing the shortest flight next.** The order is given by the distance from city 1, not by the length of a single flight. In Example 2, the flight 5 → 3 has length 1, and it is never useful.
- **Giving the heap size as n.** With lazy deletion it is up to m + 1.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Distances as `int`
> Three flights of length 10^9 in a row give `0 1000000000 2000000000 -1294967296`.

> [!MISTAKE] Marking a city when it enters the heap
> Example 2 then prints `0 10 2 11 15` instead of `0 7 2 8 12`. The first discovery of city 2 was the direct flight, and it was never corrected.

> [!MISTAKE] Adding a length to infinity in Approach 1
> Without the check, the flights `2 3 5`, `1 2 5` with n = 3 give `0 5 -9223372036854775804`. The sum of `Long.MAX_VALUE` and 5 is negative, and that number is never replaced.

> [!MISTAKE] A `TreeSet` that compares only the distances
> With the flights `1 2 1`, `1 3 1`, `3 4 1`, city 3 is refused by the set, because city 2 has the same distance. So its flight is never used, and city 4 stays at 9223372036854775807.

- **Treating the flights as two-way.** Example 2 then gives `0 7 2 7 3`, because the flight 5 → 3 is used backwards.
- **Keeping only the last of several flights.** If a later flight overwrites an earlier one, the CSES example gives `0 6 4`.
- **Comparing by subtraction.** `(int) (x[0] - y[0])` loses digits when the difference is large, and then the heap returns pairs in a wrong order. Use `Long.compare`.
- **Changing the distance before removing the city from the `TreeSet`.** The set searches with the new distance and may not find the old place.

## 12. Pattern recognition

**The pattern:** shortest paths from one start with non-negative costs. Finish the places in the order of their distance, and let a heap find the next one.

**Signals in the problem statement:**

- Connections have different costs, and the costs of a route are added.
- One fixed start, and distances to one or to all places.
- No cost is negative.
- n and m are around 10^5, so a solution with a logarithm is expected.

**Related problems in this list:**

- [[cses-message-route|Message Route]]: every connection costs the same, so a plain queue is enough.
- [[nc-network-delay-time|Network Delay Time]]: the same distances on a small dense network, and the question is about the largest one.
- [[nc-path-with-minimum-effort|Path with Minimum Effort]]: the cost of a route is its largest step instead of the sum.
- [[cses-flight-discount|Flight Discount]]: the state is more than the city.
- [[cses-high-score|High Score]]: negative numbers, so this algorithm is not allowed.
- [[cses-flight-routes|Flight Routes]]: the k shortest routes instead of the best one.

**Takeaway:** the open place with the smallest distance is final, because every other way to it passes a place that is at least as far away.

## 13. 60-second revision card

**Key insight:** among all open cities, the one with the smallest known distance is finished. So each flight is needed only once.

**Invariant:** valid pairs leave the heap in non-decreasing order of distance, and a city that left with a valid pair has its final distance.

**Complexity:** O((n + m) log m) time, O(n + m) space. The heap has up to m + 1 pairs.

**Code skeleton:**

```java title="Shortest Routes I: the core"
import java.util.*;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);           // use fast input when you submit
        int n = in.nextInt(), m = in.nextInt();
        List<List<int[]>> flights = new ArrayList<>();
        for (int i = 0; i <= n; i++) flights.add(new ArrayList<>());
        while (m-- > 0) flights.get(in.nextInt()).add(new int[] {in.nextInt(), in.nextInt()});
        long[] dist = new long[n + 1];
        Arrays.fill(dist, Long.MAX_VALUE);
        dist[1] = 0;
        PriorityQueue<long[]> heap = new PriorityQueue<>((x, y) -> Long.compare(x[0], y[0]));
        heap.add(new long[] {0, 1});
        while (!heap.isEmpty()) {
            long[] e = heap.poll();
            if (e[0] > dist[(int) e[1]]) continue;     // outdated
            for (int[] f : flights.get((int) e[1])) {
                long d = e[0] + f[1];
                if (d < dist[f[0]]) {
                    dist[f[0]] = d;
                    heap.add(new long[] {d, f[0]});
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= n; i++) out.append(dist[i]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- `long` for distances: the largest one is about 10^14.
- Skip a pair that is larger than `dist`.
- A city is finished when it leaves the heap, not when it enters.
- No negative lengths.

**What to say in one breath:** "I keep the best known distance per city and a heap of pairs. The smallest valid pair belongs to a city that is finished, because every other route to it would first reach an open city that is at least as far away, and lengths aren't negative. I relax its flights once, add a new pair for each improvement, and skip outdated pairs when they come out. That's O((n + m) log m)."
