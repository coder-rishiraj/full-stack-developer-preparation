---
problemId: cses-round-trip-ii
title: Round Trip II
source: cses
sourceUrl: https://cses.fi/problemset/task/1678
difficulty: easy
patterns: [graphs, cycle-detection, dfs]
relatedLessons: [a8-cycle-detection, a8-topological-sorting, a8-graph-representation, a5-stack, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n cities and m flights. A flight goes in one direction only, from a city to another city. Find a round trip: it starts in some city, visits one or more other cities, each at most once, and comes back to the city where it started. Print the number of cities on the route, with the start counted at both ends, and then the route. If there is no round trip anywhere, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `4 5`, then the flights `1 3`, `2 1`, `2 4`, `3 2`, `3 4`.
- Output: `4`, then `2 1 3 2`.
- Why: there are flights from 2 to 1, from 1 to 3 and from 3 to 2. The output `4`, then `1 3 2 1` is right too.

**Example 2** (an extra example)

- Input: `6 7`, then the flights `1 2`, `2 3`, `1 4`, `4 3`, `4 5`, `5 6`, `6 4`.
- Output: `4`, then `4 5 6 4`.
- Why: this is the only round trip. City 1 has flights out, but none comes back to it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n, and every flight goes to another city, so a ≠ b.
- Any valid round trip is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question "is there a round trip?" and the task "print it" are two steps. Do them one after the other.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 2. Walk along the arrows with a finger, starting at city 1. When exactly do you know that you have found a round trip?
3. City 3 can be reached in two ways. Is that a round trip? Say why or why not.
4. Say a slow solution first, and its cost for the largest input.
5. Write the code. Then test it with `4 4` / `1 2` / `1 3` / `2 4` / `3 4`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Walk along the flights and write down the cities you pass. At which moment does your list contain a round trip?

> [!HINT] Hint 2: the kind of tool you need
> Meeting a city for the second time is not enough. It matters whether you are still on the way from it, or whether you have already gone back from it. So a city needs more than "visited" and "not visited".

> [!HINT] Hint 3: almost the whole plan
> Do a depth-first search and keep the current path in an array. Each city is new, on the path, or done. A flight to a city that is on the path closes a round trip: print the path from that city to its end, and the city once more. A flight to a city that is done can be ignored for ever.

**Check yourself before revealing the walkthrough**

- [ ] My program prints a valid route for both examples, with the start at both ends
- [ ] The printed number is the number of printed cities
- [ ] It prints `IMPOSSIBLE` for `4 4` / `1 2` / `1 3` / `2 4` / `3 4`
- [ ] It finds a round trip that cannot be reached from city 1
- [ ] It works with a path of 10^5 cities

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for one closed route along one-way flights. The first number I print counts the start twice, right? In the first example there are three different cities, and the number is 4.

**Interviewer:** Yes, the number of cities as you print them.

**Me:** Is there and back allowed? A flight from 1 to 2 and another one from 2 to 1?

**Interviewer:** Yes. Here these are two different flights, so `1 2 1` is a round trip.

**Me:** That's different from the version with two-way roads, where going back over the same road doesn't count. Must the trip start in city 1?

**Interviewer:** No, anywhere. And the network can have separate parts.

**Me:** Do you want the shortest round trip?

**Interviewer:** Any one.

**Me:** Good, that is much easier. Let me draw the second example.

```mermaid title="Example 2: six cities, seven one-way flights"
flowchart LR
    A((1)) --> B((2))
    B --> C((3))
    A --> D((4))
    D --> C
    D --> E((5))
    E --> F((6))
    F --> D
```

**Me:** From 4 I fly to 5, to 6, and back to 4. That's a round trip. From 1 I can get to 3 over 2 and over 4. The two ways meet in 3, but no flight leaves 3. So that is not a round trip, although it would look like one if I ignored the arrows. This difference will be the main point.

A picture like this is a **directed graph**: the cities are **vertices**, the flights are **edges** with a direction. A round trip is a **directed cycle**. How such a graph is stored is explained in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | One full search per city is too slow. A path can hold 10^5 cities, so I avoid recursion. |
| 1 ≤ m ≤ 2 · 10^5 | Lists of flights per city. Work of n + m steps is tiny. |
| Every flight goes to another city | No round trip consists of a single city. The shortest one is there and back. |
| "Goes through one or more other cities", and all are different | The printed number is at least 3. No city between the ends may repeat. |
| Any valid solution is accepted | I stop at the first round trip I find. |
| Time limit 1 s | `BufferedReader` for the input and one `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The start is printed twice and counted twice | k is the number of different cities plus 1. |
| There and back is a round trip | I must not skip the city I came from. |
| The trip can start anywhere, and the network can have separate parts | I have to start a search from every city that is still new. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same flight can be listed twice | The statement does not rule it out. My solution does not mind. |
| Spaces and line breaks after the route are fine | The checker compares numbers. |

### Edge cases I will keep in mind

- There and back: `2 2` / `1 2` / `2 1`.
- One flight only: `2 1` / `1 2`.
- The same flight twice, which is no way back: `2 2` / `1 2` / `1 2`.
- Two ways that meet: `4 4` / `1 2` / `1 3` / `2 4` / `3 4`.
- A round trip that city 1 cannot reach: `5 4` / `1 2` / `3 4` / `4 5` / `5 3`.
- A way into the round trip and a way out of it: `5 5` / `1 2` / `2 3` / `3 4` / `4 2` / `4 5`.
- All cities on one round trip: `4 4` / `1 2` / `2 3` / `3 4` / `4 1`.

## 4. Think out loud: from first idea to best solution

> "A round trip through city s is a way from s back to s. So I can take each city as s and search. That's right but it searches the same parts again for every s. What can I keep from one search for the next? If I have looked at everything behind a city and found no round trip, I never need to look there again. So the marks should stay. But then I must be careful with marked cities: some of them are finished, and some are still on my way. Only the second kind closes a trip."

### Approach 1: Search for a way back from every city (too slow)

#### What I say out loud

> "I take city 1 and search everything that can be reached from it. For each city I remember where I came from. If I find a flight back to city 1, I follow the memory backwards and have the trip. If not, I forget everything and do the same with city 2, and so on."

#### Intuition

A round trip goes through at least one city s. If I start at the right s, a normal search along the flights must come back to s. I don't know which s is right, so I try all of them.

The memory `from[v]` is the city from which v was found. It has a second job: `from[v] = 0` means that v has not been found in this search.

#### Algorithm

1. For each city s, start with an empty memory and a stack that holds only s.
2. Take a city u from the stack. For each flight from u to v: if v has not been found, set `from[v] = u`.
3. If v is s, stop and build the route: from s backwards along `from`, until s appears again.
4. Otherwise put v on the stack, and go on.
5. If no s leads back to itself, print `IMPOSSIBLE`.

#### Why it is correct

- **Only valid trips:** each step back along `from` is a flight that exists. Every city has only one entry in `from`, and following these entries from s leads back to s. No city can repeat on the way: all entries point back towards the start of the search.
- **Misses none:** if there is a round trip through s, then s can be reached from itself. The search visits everything that can be reached from s, so it finds a flight into s.

#### Dry run

Example 2.

| Start s | Cities found, with where they came from | A flight back to s? |
|---|---|---|
| 1 | 2 from 1, 4 from 1, 3 from 4, 5 from 4, 6 from 5 | no, nothing flies to 1 |
| 2 | 3 from 2 | no |
| 3 | none | no |
| 4 | 3 from 4, 5 from 4, 6 from 5 | yes, from 6 |

The route is built backwards: 4, then `from[4] = 6`, `from[6] = 5`, `from[5] = 4`. In the right direction this is `4 5 6 4`. Notice that the search from 1 had already walked over 4, 5, 6 and seen the flight from 6 to 4. It did not care, because it was looking for a flight to 1.

#### Java code

```java title="Approach 1: search for a way back from every city (only for small inputs)"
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
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);                             // a flight in one direction only
        }

        for (int s = 1; s <= n; s++) {
            List<Integer> trip = tripFrom(s, n, next);
            if (trip != null) {
                StringBuilder out = new StringBuilder().append(trip.size()).append('\n');
                for (int city : trip) out.append(city).append(' ');
                System.out.println(out);
                return;
            }
        }
        System.out.println("IMPOSSIBLE");
    }

    /** A round trip that starts and ends in s, or null if no way leads back to s. */
    static List<Integer> tripFrom(int s, int n, List<List<Integer>> next) {
        int[] from = new int[n + 1];                        // fresh marks; 0 = not reached
        ArrayDeque<Integer> open = new ArrayDeque<>();
        open.push(s);
        while (!open.isEmpty()) {
            int u = open.pop();
            for (int v : next.get(u)) {
                if (from[v] != 0) continue;
                from[v] = u;
                if (v == s) return wayBack(s, from);
                open.push(v);
            }
        }
        return null;
    }

    /** Follows from[] backwards from s until s appears again. */
    static List<Integer> wayBack(int s, int[] from) {
        ArrayDeque<Integer> trip = new ArrayDeque<>();
        trip.addFirst(s);
        for (int u = from[s]; u != s; u = from[u]) trip.addFirst(u);
        trip.addFirst(s);
        return new ArrayList<>(trip);
    }
}
```

#### Time complexity

**O(n · (n + m)) in the worst case.** There are up to n searches. Each one makes a new array with n + 1 entries, visits up to n cities and looks at up to m flights.

For a chain 1 → 2 → … → n without a way back, I counted the looks at flights: 499,500 for n = 1,000 and 1,999,000 for n = 2,000. That is n(n − 1)/2, so about 5 · 10^9 for n = 10^5. With 2 · 10^5 flights it can be four times as many. That is too slow.

#### Space complexity

**O(n + m)**: the lists of flights, and the memory and the stack of one search.

#### The bridge to the next approach

> "In the dry run, the search from city 1 saw the whole round trip 4, 5, 6 and did not notice it. And cities 2 and 3 were searched again from their own starts, although the first search had been there already.
>
> So two things should change. First, I want to notice every round trip, not only one through the start. Second, a city that was searched completely should never be searched again.
>
> For the second point I keep the marks between searches. For the first point I need to know, when I meet a marked city, whether it leads to me. If it is on my current path, it does: the path itself is the way from there to me. If I have already gone back from it, it does not. So there are two kinds of marked cities, and I need three states."

### Approach 2: One depth-first search with three states (recommended)

#### What I say out loud

> "I walk along flights as far as I can, and I keep the current path in an array. A city is new, on the path, or done. If a flight leads to a new city, I add it to the path. If it leads to a city on the path, I have a round trip: the path from that city to the end, and back. If it leads to a done city, I ignore it. When a city has no flights left, it is done, and I go one step back."

#### Intuition

Imagine that you unroll a thread behind you while you walk. When you go back, you roll the thread up again. If you come to a city where your thread is lying, you have walked in a circle, and the thread shows you which one. If you come to a city that you have been in before, but the thread is not there, you only got there on a second way.

This is **[[a8-cycle-detection|cycle detection with three colours]]**, often called white, grey and black. Here they are new, on the path, and done.

```text
Example 2, the path at four moments

path: 1 2 3        3 has no flight, so 3 is done, then 2 is done
path: 1 4          the flight 4 -> 3 meets 3, which is done: ignore it
path: 1 4 5 6      the flight 6 -> 4 meets 4, which is ON the path
        ^     |
        +-----+    round trip: 4 5 6 4 (without the 1 in front)
```

Notice two things. Meeting 3 again was harmless. And city 1 is on the path, but not on the round trip. So the front part of the path must be cut off.

**Why may I ignore done cities for ever?** When a city x is done, every flight behind it has been followed, and no round trip was found there. If a round trip went through x, the search would have found one before x was done. So x can never be part of one.

**Why are two states not enough?** Take `4 4` / `1 2` / `1 3` / `2 4` / `3 4`. The search goes 1, 2, 4, goes back to 1, and then 3. The flight from 3 to 4 leads to a visited city. With only "visited" as information, this looks the same as a round trip. I tried it: the version that treats every visited city as "on the path" searches for 4 in the path 1, 3, does not find it, and ends with an `ArrayIndexOutOfBoundsException`. A yes/no version would answer yes, which is wrong.

The path can be 10^5 cities long. So the search does not call itself. It uses the path array as its own [[a5-stack|stack]], and `tried[u]` remembers how many flights of u have been used.

#### Algorithm

1. All cities are new. For each city s that is still new, start a path with s.
2. Let u be the last city of the path. If all its flights have been used, u is done. Take it off the path.
3. Otherwise take its next flight, to v:
   - v is new: v is now on the path, at its end.
   - v is on the path: print the part of the path from v to the end, then v again. Stop.
   - v is done: ignore the flight.
4. Repeat steps 2 and 3 until the path is empty, then go to the next s.
5. If all cities are done, print `IMPOSSIBLE`.

#### Why it is correct

**Invariant:** between two neighbours of the path there is always a flight from the first to the second, and a city has the state "on the path" exactly while it is in the path array.

- **Only valid trips:** when a flight from u to v is found and v is on the path, the path contains a way from v to u. All cities on the path are different. The flight closes the circle. Since a flight never goes to its own city, v is not u, so there are at least two different cities.
- **Misses none:** suppose there is a round trip. Let w be its first city that the search enters. At that moment the other cities of the trip are new. The search follows the flights behind w, so before w is done it must also enter the next city of the trip, then the one after it, and so on, or it finds another round trip earlier. The last city before w is visited while w is still on the path. Its flight to w is found.

**The 20-second version to say to the interviewer:**

> "The path array always holds a real way through the network. A flight to a city on the path closes a circle, and I can read the circle out of the array. A city that is done has been searched completely without a result, so nothing behind it can lead into a circle. Each city enters the path once and each flight is used once, so it's O(n + m)."

#### Dry run

Example 2. The states are written as N (new), P (on the path), D (done), for the cities 1 to 6.

| Path | Next flight of the last city | What happens | States after |
|---|---|---|---|
| 1 | 1 → 2 | 2 is new, go there | P P N N N N |
| 1 2 | 2 → 3 | 3 is new, go there | P P P N N N |
| 1 2 3 | none left | 3 is done, go back | P P D N N N |
| 1 2 | none left | 2 is done, go back | P D D N N N |
| 1 | 1 → 4 | 4 is new, go there | P D D P N N |
| 1 4 | 4 → 3 | 3 is done, ignore it | P D D P N N |
| 1 4 | 4 → 5 | 5 is new, go there | P D D P P N |
| 1 4 5 | 5 → 6 | 6 is new, go there | P D D P P P |
| 1 4 5 6 | 6 → 4 | 4 is on the path: found | |

The path is 1 4 5 6, and 4 is its second city. From there to the end there are three cities, plus the 4 at the end. It prints `4` and `4 5 6 4`.

#### Java code

```java title="Approach 2: one depth-first search with three states (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int NEW = 0, ON_PATH = 1, DONE = 2;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);                             // a flight in one direction only
        }

        int[] state = new int[n + 1];
        int[] tried = new int[n + 1];                       // flights of u that have been looked at
        int[] path = new int[n];                            // the cities on the current path
        for (int s = 1; s <= n; s++) {
            if (state[s] != NEW) continue;
            int size = 0;
            path[size++] = s;
            state[s] = ON_PATH;
            while (size > 0) {
                int u = path[size - 1];
                if (tried[u] == next.get(u).size()) {       // no flight left: go one step back
                    state[u] = DONE;
                    size--;
                    continue;
                }
                int v = next.get(u).get(tried[u]++);
                if (state[v] == NEW) {
                    state[v] = ON_PATH;
                    path[size++] = v;
                } else if (state[v] == ON_PATH) {           // the path leads from v to u: a round trip
                    print(path, size, v);
                    return;
                }                                           // DONE: nothing behind v can lead to u
            }
        }
        System.out.println("IMPOSSIBLE");
    }

    /** Prints the path from its city v to the end, and v again. */
    static void print(int[] path, int size, int v) {
        int start = size - 1;
        while (path[start] != v) start--;
        StringBuilder out = new StringBuilder().append(size - start + 1).append('\n');
        for (int i = start; i < size; i++) out.append(path[i]).append(' ');
        System.out.println(out.append(v));
    }
}
```

#### Time complexity

**O(n + m).** A city becomes new → on the path → done, and never goes back. So it is put on the path at most once. `tried[u]` only grows, so each flight is used at most once. The loop over s adds n steps. Cutting out the round trip looks at each path city at most twice, and it happens once. That is at most a few 10^5 steps, a few milliseconds at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)**: m entries in the lists, and three arrays of about n numbers. The path array really can be full: with the flights 1 → 2 → … → n it holds all 10^5 cities. The call stack is not used.

#### The bridge to the next approach

> "This is linear and it's my answer. There is another linear way which I'd like to mention, because it needs no path and no third state. It removes everything that cannot be on a round trip, and looks at what is left."

### Alternative: Remove cities without arrivals, then walk backwards

#### What I say out loud

> "A city where no flight arrives can't be on a round trip. So I remove it, together with its flights. Then other cities may have no arrivals any more, and I remove them too. If everything disappears, there is no round trip. If something is left, every city that is left has an arrival from another city that is left. So I can walk backwards for ever, and that means I walk in a circle."

#### Intuition

This is Kahn's algorithm from [[a8-topological-sorting|Topological Sorting]]. The page on [[cses-course-schedule|Course Schedule]] explains it in full. There it builds an order. Here we want what it leaves over.

The surprise is the direction of the walk. In Example 2 the cities 3, 4, 5 and 6 are left. City 3 is only *behind* the round trip. If I walk forwards from 3, I am stuck at once, because no flight leaves it. Backwards I cannot get stuck: each city that is left still has an arrival from a city that is left. Otherwise it would have been removed.

```mermaid title="Example 2 after the removal: 1 and 2 are gone, and 3 is a dead end"
flowchart LR
    D((4)) --> C((3))
    D --> E((5))
    E --> F((6))
    F --> D
```

#### Algorithm

1. Count the arriving flights of each city. Put all cities with the count 0 into a queue.
2. Take a city out, mark it as removed, and lower the count of every city it flies to. A count of 0 puts that city into the queue.
3. For every flight a → b with a not removed, remember `before[b] = a`. If there is no such flight, print `IMPOSSIBLE`.
4. Start at any city that is left and go to `before` of it, again and again, until a city comes up a second time. This city is on a round trip.
5. Follow `before` once more from this city until it appears again. Write the cities from back to front.

#### Why it is correct

- **Nothing is removed by mistake:** each city of a round trip has an arrival from its neighbour on the trip. None of them can be the first to lose all arrivals. So a round trip is never removed.
- **What is left contains a round trip:** as shown above, the walk backwards never ends, and there are at most n cities. So a city repeats. Between its two appearances, each step is a flight in the opposite direction.
- **If a → b is a flight and a is left, then b is left too:** the flight still counts as an arrival of b. So `before` never leads outside.

#### Dry run

Example 2. The arrivals are 0, 1, 2, 2, 1, 1 for the cities 1 to 6.

| Step | What happens | State |
|---|---|---|
| 1 | remove 1, the counts of 2 and 4 go down | arrivals 0, 0, 2, 1, 1, 1 |
| 2 | remove 2, the count of 3 goes down | arrivals 0, 0, 1, 1, 1, 1 |
| 3 | nobody has 0 any more, so 3, 4, 5, 6 are left | `before`: 3 ← 4, 4 ← 6, 5 ← 4, 6 ← 5 |
| 4 | walk backwards from 6 | 6, 5, 4, and 6 again |
| 5 | write the circle through 6 from back to front | 6 4 5 6 |

The walk starts at 6, because the last flight in the input whose start is left is 6 → 4. It prints `4` and `6 4 5 6`. This is the same round trip as before with another start.

#### Java code

```java title="Alternative: remove cities without arrivals, then walk backwards"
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
        int[] a = new int[m], b = new int[m];
        List<List<Integer>> next = new ArrayList<>();
        int[] arriving = new int[n + 1];                         // flights that still arrive
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
            next.get(a[i]).add(b[i]);
            arriving[b[i]]++;
        }

        boolean[] removed = new boolean[n + 1];
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int v = 1; v <= n; v++) {
            if (arriving[v] == 0) ready.add(v);
        }
        while (!ready.isEmpty()) {
            int u = ready.remove();
            removed[u] = true;
            for (int v : next.get(u)) {
                if (--arriving[v] == 0) ready.add(v);
            }
        }

        int[] before = new int[n + 1];                      // a city that is left and flies to v
        int city = 0;
        for (int i = 0; i < m; i++) {
            if (!removed[a[i]]) {
                before[b[i]] = a[i];
                city = a[i];
            }
        }
        if (city == 0) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        boolean[] seen = new boolean[n + 1];
        while (!seen[city]) {                               // walk backwards until a city repeats
            seen[city] = true;
            city = before[city];
        }
        ArrayDeque<Integer> trip = new ArrayDeque<>();
        trip.addFirst(city);
        for (int u = before[city]; u != city; u = before[u]) trip.addFirst(u);
        trip.addFirst(city);
        StringBuilder out = new StringBuilder().append(trip.size()).append('\n');
        for (int c : trip) out.append(c).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n + m).** Each city is removed at most once, and its flights are used once then. The loop over all flights is m steps. Each of the two walks visits at most n cities.

#### Space complexity

**O(n + m)**: the lists, two arrays for the flights, and a few arrays with one entry per city.

## 5. Comparison table

n = cities, m = flights. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search for a way back from every city | O(n · (n + m)) | O(n · (n + m)), 5 · 10^9 looks and more | O(n + m) |
| 2. One search with three states | O(n + m) | O(n + m) | O(n + m) |
| Alternative: remove, then walk backwards | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search for a way back from every city | Easy to believe; can find a shortest trip with a breadth-first search | Searches the same cities up to n times | Small networks, or if the trip must be the shortest one |
| 2. One search with three states | Linear; the trip lies ready in the path array | Own stack and three states need care | The answer |
| Alternative: remove, then walk backwards | No path, no third state; also tells which cities can't be on a trip | Two phases; the walk must go backwards | If Kahn's algorithm is already written |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The path is there anyway, so printing the trip costs three lines.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every flight before it may print `IMPOSSIBLE`, because the last one could close a circle. So Ω(n + m) is a lower bound for that answer.

**When another one is better in practice:** if a topological order is needed anyway, the removal gives both at once. For short paths a recursive search is shorter to write.

**Where to stop:** when the front part of the path is cut off and the number fits the route. Looking for the *shortest* round trip is another problem, and a harder one.

## 7. Interview script: code it and test it

### What I say while coding

> "I use three named states. With `true` and `false` I would mix up 'visited' and 'on the path'."

> "The outer loop starts at every city that is still new. Otherwise I would miss round trips that can't be reached from city 1."

> "`tried[u]` is where the search goes on when it comes back to u. In a recursive version, the loop variable would do that."

> "When a city has no flights left, I set it to done and take it off the path in the same step. State and path must always say the same."

> "For the output I look for v from the end of the path. The part in front of v only leads into the circle and isn't printed."

### Testing out loud

**Example 1 (normal case):** the path goes 1, 3, 2. The first flight of 2 leads to 1, which is on the path at the first position. It prints `4` and `1 3 2 1`. The statement shows `2 1 3 2`, the same circle with another start.

**There and back:** `2 2` / `1 2` / `2 1`. The path is 1, 2, and 2 flies to 1. It prints `3` and `1 2 1`. Correct.

**One flight only:** `2 1` / `1 2`. 2 has no flights and is done, then 1. `IMPOSSIBLE`. Correct.

**The same flight twice:** `2 2` / `1 2` / `1 2`. After the first flight, 2 is done. The second flight meets a done city and is ignored. `IMPOSSIBLE`. Correct.

**Two ways that meet:** `4 4` / `1 2` / `1 3` / `2 4` / `3 4`. 4 is done when 3 comes to it. `IMPOSSIBLE`. Correct.

**A round trip that city 1 cannot reach:** `5 4` / `1 2` / `3 4` / `4 5` / `5 3`. The start 1 finishes 1 and 2. The start 3 has the path 3, 4, 5 and finds the flight to 3. It prints `4` and `3 4 5 3`. Correct.

**A way in and a way out:** `5 5` / `1 2` / `2 3` / `3 4` / `4 2` / `4 5`. The path is 1, 2, 3, 4, and 4 flies to 2. The 1 is cut off. It prints `4` and `2 3 4 2`. City 5 is never visited. Correct.

**All cities on one round trip:** `4 4` / `1 2` / `2 3` / `3 4` / `4 1`. It prints `5` and `1 2 3 4 1`. Correct.

**Official tests:** all three programs print a valid answer for the 12 CSES tests stored with this site, which are small ones. My own largest tests for the two linear programs have 10^5 cities: a chain, a ring through all cities, a long way that ends in a small circle, and 2 · 10^5 random flights with and without a round trip.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Start counted twice, there and back is allowed, separate parts |
| Slow idea | 4 min | A search from every city, and what it repeats |
| Three states | 8 min | Path, done, the example where two ways meet |
| Code | 11 min | Lists, own stack, cutting out the trip |
| Trace | 5 min | Example 2, there and back |
| Challenges and follow-ups | 11 min | Two states, undirected version, shortest trip |
| Reserve | 2 min | |

**Where the time should go:** into the difference between "visited" and "on the path". If this is clear, the code follows from it.

**If you get stuck:**

1. Write the recursive version first: enter, loop over the flights, leave. Then replace the calls by the array.
2. Solve yes or no first. Printing the trip comes afterwards.
3. If you get a wrong route, print the path array at the moment when the trip is found.

## 9. Interviewer challenges

### About the states

#### Why can't you do it with one boolean per city?

**What they are testing:** the central idea, with an example.

**How to reason:** look for a network without a round trip in which a city is reached twice.

**What I say:** "Because 'visited' covers two different things. In `1 2, 1 3, 2 4, 3 4`, city 4 is visited from 2 and then again from 3. There is no round trip. The second visit is harmless, because the search has already gone back from 4. Only a city that is still on the path leads to where I am."

**Nuance:** two booleans, visited and on the path, are fine. They are the three states in another form.

#### What if you clear the mark when you go back, instead of setting it to done?

**What they are testing:** whether you know why the third state is there.

**How to reason:** the answer stays right, since the mark then means "on the path". Ask how often a city can be entered.

**What I say:** "It would still be correct, but very slow. A city could be entered once for every way that leads to it. I tried networks where the ways split and meet again k times. With k = 10 the version without a done state finishes cities 16,299 times, and with k = 20 already 16,777,061 times. With the done state it is 61 times for k = 20."

**Nuance:** so 'on the path' makes the answer correct, and 'done' makes it fast.

### About the variants

#### How is this different from the version with two-way roads?

**What they are testing:** whether you know which rule belongs to which kind of graph.

**How to reason:** think of a single connection between 1 and 2, once as a road and once as two flights.

**What I say:** "With two-way roads, every visited city other than the one I came from closes a circle, so one mark and the previous city are enough. With one-way flights, this rule fails in both directions. It would report two ways that meet as a circle. And it would skip the city I came from, so it would miss there and back: for `1 2, 2 1` that version prints `IMPOSSIBLE`."

**Nuance:** in the two-way version the search meets no done city at all from the current path. That is why [[cses-round-trip|Round Trip]] doesn't need the third state.

#### Why must the walk in the alternative go backwards?

**What they are testing:** whether you know what the removal guarantees.

**How to reason:** cities are removed when nothing arrives any more. So what does every remaining city have?

**What I say:** "An arrival from a remaining city. A departure isn't guaranteed: in Example 2, city 3 is left over and has no flight out. So only the walk backwards never stops."

**Nuance:** if I remove cities without departures instead, the walk goes forwards. That is the same method on the network with all arrows turned round.

## 10. Follow-up questions the interviewer might ask

**"Find the shortest round trip."**
Run a breadth-first search from every city, and stop each one when it gets back to its start. O(n · (n + m)) time, O(n + m) space. For n = 10^5 that is too slow. For two-way roads the task is [[cses-graph-girth|Graph Girth]], where n is at most 2,500.

**"Print all cities that are on some round trip."**
A city is on a round trip exactly when it belongs to a group of at least two cities that can all reach each other. These groups are the [[a8-scc|strongly connected components]]. O(n + m) time and space.

**"Every city has exactly one flight out."**
Then no choice is left. Walk from any city and mark the steps, and the walk must end in a circle. This is a **functional graph**, as in [[cses-planets-cycles|Planets Cycles]]. O(n) time and space.

**"Each flight has a price, and you look for a round trip with a negative sum."**
Then one circle is not enough, it must be the right one. The Bellman-Ford method finds it in O(n · m). See [[cses-cycle-finding|Cycle Finding]].

**"Visit every city exactly once and come back."**
That is the Hamiltonian cycle problem. No algorithm with polynomial time is known for it. For about 20 cities, dynamic programming over subsets works: O(2^n · n²) time and O(2^n · n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking every visited city as a round trip.** See above: on Example 2 this version finds the flight from 4 to 3 first. City 3 is not on the path, and the program crashes with an `ArrayIndexOutOfBoundsException` (verified).
- **Skipping the city you came from.** That rule belongs to two-way roads. For `2 2` / `1 2` / `2 1` it prints `IMPOSSIBLE` (verified).
- **Reading the flights in the wrong direction.** Example 1 then gives `4` and `1 2 3 1`, but there is no flight from 1 to 2 (verified). `IMPOSSIBLE` is still printed correctly, because a circle stays a circle if all arrows are turned round. So test the route, not only the first line.
- **Entering each flight in both directions.** Then even `2 1` / `1 2` has a "round trip" `1 2 1` (verified).

### Implementation mistakes

> [!MISTAKE] Printing the whole path
> The path starts where the search started, not where the circle starts. Without the cut, Example 2 prints `5` and `1 4 5 6 4` (verified). It begins in 1 and ends in 4. In Example 1 the mistake does not show, because there the circle starts at the first city of the path.

- **Searching only from city 1.** For the edge case with cities 3, 4, 5 it prints `IMPOSSIBLE` (verified).
- **Forgetting the closing city, or forgetting it in the number.** The route needs the start twice, and k counts both.
- **Not setting the state to done.** Then a finished city still counts as on the path. The program crashes on the example with the two ways that meet (verified).
- **Recursion.** A path of 10^5 cities means 10^5 nested calls, which can end in a `StackOverflowError`.

## 12. Pattern recognition

**The pattern:** find a directed cycle and print it. Keep the path, and separate "on the path" from "done".

**Signals in the problem statement:**

- One-way connections, and a route that comes back to its start.
- "Waits for", "depends on", "imports": a circle is an error, and somebody wants to see it.
- Any circle is fine, not the shortest.

**Related problems in this list:**

- [[cses-course-schedule|Course Schedule]]: the opposite question. An order exists exactly when there is no cycle.
- [[nc-course-schedule|Course Schedule (LeetCode)]]: the same three states, but only yes or no.
- [[cses-round-trip|Round Trip]]: two-way roads, where another rule holds.
- [[cses-cycle-finding|Cycle Finding]]: a circle with a negative sum.
- [[cses-planets-cycles|Planets Cycles]]: one way out of every place.

**Takeaway:** "seen before" is not a circle. "Seen before, and I am still on my way from there" is one.

## 13. 60-second revision card

**Key insight:** a flight to a city on the current path closes a round trip, and the path array contains it.

**Invariant:** the path is always a real way through the network, and exactly its cities have the state "on the path". Nothing that is done lies on a round trip.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Round Trip II with three states and an own stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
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
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
        }
        int[] state = new int[n + 1], tried = new int[n + 1], path = new int[n];   // 0 new, 1 on path, 2 done
        for (int s = 1; s <= n; s++) {
            if (state[s] != 0) continue;
            int size = 0;
            path[size++] = s;
            state[s] = 1;
            while (size > 0) {
                int u = path[size - 1];
                if (tried[u] == next.get(u).size()) {
                    state[u] = 2;
                    size--;
                    continue;
                }
                int v = next.get(u).get(tried[u]++);
                if (state[v] == 0) {
                    state[v] = 1;
                    path[size++] = v;
                } else if (state[v] == 1) {
                    int start = size - 1;
                    while (path[start] != v) start--;
                    StringBuilder out = new StringBuilder().append(size - start + 1).append('\n');
                    for (int i = start; i < size; i++) out.append(path[i]).append(' ');
                    System.out.println(out.append(v));
                    return;
                }
            }
        }
        System.out.println("IMPOSSIBLE");
    }
}
```

**Main traps:**

- Three states, not two.
- Start from every new city.
- Cut off the part of the path in front of the circle.
- The start is printed twice, and k counts it twice.
- There and back counts as a round trip.
- No recursion for 10^5 cities.

**What to say in one breath:** "I do one depth-first search and keep the path in an array. A flight to a city on the path closes a round trip, and I print the path from that city on, plus the city again. A done city can be ignored, because everything behind it has been searched. I start from every new city. O(n + m)."
