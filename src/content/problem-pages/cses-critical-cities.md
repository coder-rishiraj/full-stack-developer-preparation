---
problemId: cses-critical-cities
title: Critical Cities
source: cses
sourceUrl: https://cses.fi/problemset/task/1703
difficulty: hard
patterns: [advanced-graphs, bfs, dominators, reachability, two-pointers]
relatedLessons: [a8-bfs, a8-articulation-points, a8-graph-representation, a5-queue, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n cities and m one-way flights. City 1 is Syrjälä, and city n is Lehmälä. A city is **critical** if it appears on every route from city 1 to city n.

Print how many critical cities there are, and then the critical cities in increasing order.

**Example 1** (the CSES example)

- Input: `5 5`, then the flights `1 2`, `2 3`, `2 4`, `3 5`, `4 5`
- Output: `3`, then `1 2 5`
- Why: there are two routes: 1, 2, 3, 5 and 1, 2, 4, 5. Both visit 1, 2 and 5. City 3 is missing on the second route, and city 4 on the first.

**Example 2** (an extra example)

- Input: `10 12`, then the flights `1 5`, `5 6`, `6 2`, `2 3`, `3 10`, `5 4`, `4 7`, `7 2`, `6 8`, `8 9`, `9 3`, `3 5`
- Output: `4`, then `1 3 5 10`
- Why: from 5 one can fly over 6 or over 4. City 2 can be avoided by 6, 8, 9, 3. City 6 can be avoided by 5, 4, 7, 2. But every route visits 5 and 3.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each flight from a to b.
- There is a route from city 1 to city n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A slow solution is quickly found. The fast one needs no special algorithm, only a good look at the right picture.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2 with the cities 1, 5, 6, 2, 3, 10 in one line, and the other cities above it.
3. How can you test one single city? What does this cost for all cities?
4. Which cities can you rule out without a test?
5. Write a fast solution, and test it with both examples and with a long chain.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Find one route from city 1 to city n, any one. What do you know about a city that is not on it?

> [!HINT] Hint 2: the kind of tool you need
> Number the places on this route. A city on the route is not critical exactly if there is a detour around it: it leaves the route at an earlier place, visits only cities beside the route, and comes back at a later place. Ask how far ahead such detours can bring you.

> [!HINT] Hint 3: almost the whole plan
> Go along the route from its start and remember the farthest place that can be reached with a detour, or with one step, from the places before. If this farthest place is the current place, the city is critical. After the test, search from the current city through cities beside the route that were not visited yet, and update the farthest place each time you come back to the route. No city is visited twice.

**Check yourself before revealing the walkthrough**

- [ ] Both examples are right
- [ ] City 1 and city n are always in the answer
- [ ] In Example 2, city 2 is not critical, although two different detours are involved
- [ ] A direct flight from 1 to n leaves only two critical cities
- [ ] A chain of 100,000 cities is fast

## 3. Interview script: understand the problem (≈4 min)

**Me:** I look for the cities that every route from 1 to n has in common. Do the start and the end count?

**Interviewer:** Look at the example.

**Me:** The answer is 1, 2, 5 for n = 5, so yes. They are on every route by definition. May a route visit a city twice?

**Interviewer:** Would it change anything?

**Me:** Let me think. If a route goes in a circle, I can leave out the circle, and the route visits fewer cities. So circles can't make another city critical. And they can't save one either: the short version visits only cities of the long one. So the answer is the same.

**Interviewer:** Good. But the network can contain circles.

**Me:** Then I can't count on an order of the cities. In Example 2, there's a flight back from 3 to 5. Let me draw it. I put one route into a line.

```text
             +---> 4 ---> 7 ----+
             |                  |
             |                  v
     1 ----> 5 ----> 6 -------> 2 ----> 3 ----> 10
                     |                  ^
                     |                  |
                     +---> 8 ---> 9 ----+

     and one flight back from 3 to 5
```

**Me:** 6 can be avoided by the way above, and 2 by the way below. Over 5 there is no way, and over 3 there isn't one either. The flight back from 3 to 5 doesn't help: I'd have to be at 3 already.

**Interviewer:** Can you avoid 6 and 2 at the same time?

**Me:** No: the way above ends in 2, and the way below starts in 6. But each city only needs its own detour. So neither is critical.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | One search through the network is about 3 · 10^5 steps. One search per city is 3 · 10^10, which is too slow. |
| All flights are one-way | The algorithms for cut cities in two-way networks don't apply. |
| There is a route from 1 to n | I can always find one route and work with it. City 1 and city n are critical, so k is at least 2. |
| The cities must be printed in increasing order | The order on the route is a different one. |
| Time limit 1 s | Fast input for up to 400,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| City 1 and city n count | I don't need a special case, if my test gives this result by itself. |
| The network can contain circles | No order of the cities can be assumed, so counting routes by an order fails. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A flight can appear twice, and can lead from a city to itself | The statement doesn't exclude it. Neither of them helps to avoid a city. |
| Some cities can't be reached from 1, or can't reach n | They are on no route, so they are not critical. |

### Edge cases I will keep in mind

- Two cities with one flight: both are critical.
- A direct flight from 1 to n next to a longer route: only 1 and n are critical.
- A chain: all cities are critical.
- Flights backwards, also into city 1.
- A side trip that comes back to the same city, or that ends nowhere.
- A route whose cities are not in increasing order.
- A chain of 100,000 cities.

## 4. Think out loud: from first idea to best solution

> "To test a city, I take it out and search. That is right, but it's one search per city. Then I see that a critical city must be on every route, so also on the one that I found first. This leaves fewer cities to test. For a long route, it's still too slow. So I look at the route as a line. A city on the line isn't critical exactly if a detour jumps over it. And I can find out in one walk along the line how far the detours from the earlier cities reach."

### Approach 1: Take out every city (too slow)

#### What I say out loud

> "For each city c, I search from city 1 and never enter c. If I can still get to city n, then c isn't critical. If I can't, it is."

#### Intuition

"On every route" is hard to test directly, because there can be a huge number of routes. The opposite is easy: is there **one** route without c? That is one search, a [[a8-bfs|breadth-first search]] with one forbidden city.

The flights are stored in the arrays `head`, `next` and `end`: `head[c]` is the first flight that leaves c, `end[f]` is the city where flight f lands, and `next[f]` is the next flight that leaves the same city. [[cses-flight-routes-check|Flight Routes Check]] shows a picture of these lists.

#### Algorithm

1. Read the flights.
2. For each city c from 1 to n, call `reaches(n, c)`: search from city 1 without entering c, and return whether city n was found. If c is city 1, return false at once.
3. If the result is false, c is critical.
4. Print the number of critical cities, and then the cities in increasing order.

#### Why it is correct

The search finds all cities that can be reached from 1 without c. If n is among them, there is a route without c. If it isn't, every route visits c. For c = 1 and c = n, no route is possible without c, and the program returns false in both cases: n itself is never entered if it is forbidden.

#### Dry run

Example 1.

| c taken out | Cities found | Is 5 found? | Decision |
|---|---|---|---|
| 1 | none | no | critical |
| 2 | 1 | no | critical |
| 3 | 1, 2, 4, 5 | yes | not critical |
| 4 | 1, 2, 3, 5 | yes | not critical |
| 5 | 1, 2, 4, 3 | no | critical |

It prints `3` and `1 2 5`.

#### Java code

```java title="Approach 1: take out every city (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end, queue;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first flight that leaves c, 0 = none
        next = new int[m + 1];                              // next[f] = the flight after f in the same list
        end = new int[m + 1];                               // end[f] = the city where flight f lands
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }
        queue = new int[n];
        boolean[] critical = new boolean[n + 1];
        int count = 0;
        for (int c = 1; c <= n; c++) {
            critical[c] = !reaches(n, c);
            if (critical[c]) count++;
        }
        StringBuilder out = new StringBuilder().append(count).append('\n');
        for (int c = 1; c <= n; c++) if (critical[c]) out.append(c).append(' ');
        System.out.println(out);
    }

    /** Searches from city 1 without entering the city blocked. Returns true if city n is found. */
    static boolean reaches(int n, int blocked) {
        if (blocked == 1) return false;
        boolean[] seen = new boolean[n + 1];
        int size = 0;
        queue[size++] = 1;
        seen[1] = true;
        for (int i = 0; i < size; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (end[f] == blocked || seen[end[f]]) continue;
                seen[end[f]] = true;
                queue[size++] = end[f];
            }
        }
        return seen[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m)).** There are n searches, and each one looks at each city and each flight at most once.

I counted the looks at flights for a chain: 499,500 for n = 1,000 and 1,999,000 for n = 2,000. That is n(n − 1)/2, because the search stops at the missing city. In networks with many flights, it can be close to n · m = 2 · 10^10 for the largest input. At a rough 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n + m)** for the flights, the queue and the marks.

#### The bridge to the next approach

> "In Example 2, I test cities 4, 7, 8 and 9. But I know a route that doesn't visit them: 1, 5, 6, 2, 3, 10. That one route is the proof that these four aren't critical. So one search, which finds one route, saves me all tests of cities beside it."

### Approach 2: Test only the cities on one route (still too slow)

#### What I say out loud

> "A critical city is on every route. So it's on the route that my first search finds. I store for each city from where it was found, walk back from n to 1, and test only the cities on this route."

#### Intuition

One route is a complete list of candidates. The breadth-first search gives a route with the fewest flights, so the list is as short as possible.

```text
Example 2

route:            1   5   6   2   3   10        6 candidates, 6 tests
beside it:        4   7   8   9                 ruled out without a test
```

Notice what the route does and doesn't prove. A city beside it is not critical. A city on it may or may not be critical.

#### Algorithm

1. Read the flights and run one complete search from city 1. `from[c]` is the city from which c was found.
2. Follow `from` from city n back to city 1. This gives the route.
3. For each city c on the route: c is critical if `reaches(n, c)` is false.
4. Print the critical cities in increasing order.

#### Why it is correct

If a city is not on the route, there is a route without it, so it isn't critical. All other cities get the same test as in Approach 1.

The route is stored before the first test. That's necessary, because the tests overwrite `from`.

#### Dry run

Example 2. The route, from the end to the start, is 10, 3, 2, 6, 5, 1.

| c taken out | Cities found | Is 10 found? | Decision |
|---|---|---|---|
| 10 | 1, 5, 4, 6, 7, 8, 2, 9, 3 | no | critical |
| 3 | 1, 5, 4, 6, 7, 8, 2, 9 | no | critical |
| 2 | 1, 5, 4, 6, 7, 8, 9, 3, 10 | yes | not critical |
| 6 | 1, 5, 4, 7, 2, 3, 10 | yes | not critical |
| 5 | 1 | no | critical |
| 1 | none | no | critical |

It prints `4` and `1 3 5 10`. These are 7 searches with 54 looks at flights. Approach 1 needs 84.

#### Java code

```java title="Approach 2: test only the cities on one route (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end, queue, from;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first flight that leaves c, 0 = none
        next = new int[m + 1];                              // next[f] = the flight after f in the same list
        end = new int[m + 1];                               // end[f] = the city where flight f lands
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }
        queue = new int[n];
        from = new int[n + 1];                              // from[c] = the city before c in the last search
        reaches(n, 0);                                      // city 0 does not exist: a complete search
        int[] route = new int[n];                           // one route, from city n back to city 1
        int length = 0;
        for (int c = n; c != 0; c = from[c]) route[length++] = c;

        boolean[] critical = new boolean[n + 1];
        int count = 0;
        for (int i = 0; i < length; i++) {
            critical[route[i]] = !reaches(n, route[i]);
            if (critical[route[i]]) count++;
        }
        StringBuilder out = new StringBuilder().append(count).append('\n');
        for (int c = 1; c <= n; c++) if (critical[c]) out.append(c).append(' ');
        System.out.println(out);
    }

    /** Searches from city 1 without entering the city blocked. Returns true if city n is found. */
    static boolean reaches(int n, int blocked) {
        if (blocked == 1) return false;
        boolean[] seen = new boolean[n + 1];
        int size = 0;
        queue[size++] = 1;
        seen[1] = true;
        for (int i = 0; i < size; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (end[f] == blocked || seen[end[f]]) continue;
                seen[end[f]] = true;
                from[end[f]] = queue[i];
                queue[size++] = end[f];
            }
        }
        return seen[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(L · (n + m))**, where L is the number of cities on the route. If the route is short, this is fast. In the worst case L = n: for a chain, I counted 500,499 looks for n = 1,000 and 2,000,999 for n = 2,000. That is even one search more than in Approach 1. A long route with many extra flights backwards can give about 10^10 looks for the largest input.

#### Space complexity

**O(n + m)**, as before, plus the route.

#### The bridge to the next approach

> "All tests search the same network from the start. When I take out the city at place 5, I walk through the places 1 to 4 again, and through all the cities beside them. I did the same for place 4. So what do I really want to know at place 5? Only this: is there a way from one of the places 1 to 4 to a place after 5, without touching the route in between? When I go on to place 6, the old ways are still there, and only the ways that start at place 5 are new. So I can keep one number, the farthest place that I can jump to, and update it."

### Approach 3: Walk along one route and keep the farthest jump (recommended)

#### What I say out loud

> "I number the places on the route. I go from place to place and remember `reach`, the farthest place that I can get to from the places before the current one. If `reach` is the current place, nothing jumps over it, so the city is critical. Then I search from this city through new cities beside the route. Each time I come back to the route, I update `reach`. Every city beside the route is visited only once in the whole program."

#### Intuition

Let a **jump** be a way that leaves the route at some place, visits only cities beside the route, and comes back to the route at another place. A direct flight from one place to the next is the smallest jump.

A city at place p can be avoided exactly if some jump starts before p and ends after p.

```text
place      1       2       3       4       5       6
city       1 ----> 5 ----> 6 ----> 2 ----> 3 ---> 10

jumps              |===============>                   5, 4, 7, 2
                           |===============>           6, 8, 9, 3

reach
before     1       2       4       5       5       6
           =       =       >       >       =       =
        critical critical                critical critical
```

Notice the last two lines. `reach` is compared with the place. If they are equal, no jump goes over this place. If `reach` is larger, there is one.

Why is one number enough? For place p, it only matters whether some jump from before lands behind p. The one that lands farthest decides that. Where it started doesn't matter, as long as it was before p.

Why may each city beside the route be visited only once? Suppose the search from place 2 has been in city 7. Then everything that can be reached from 7 beside the route has been seen, and its landing places are in `reach` already. If a later search comes to 7 again, it can't find anything new.

#### Algorithm

1. Read the flights. Search from city 1 until city n is found, and store `from`.
2. Build `route` from `from`. `place[c]` is the number of c on the route, starting with 1. It is 0 for cities beside the route.
3. Set `reach` to 1. For each place p from 1 to the end:
   - If `reach` is p, the city is critical.
   - Search from this city. A flight to a city on the route updates `reach` if its place is larger. A flight to a new city beside the route puts it into the queue.
4. Print the critical cities in increasing order.

The first search and the later ones use the same array `queue`, one after another.

#### Why it is correct

**Invariant:** before the test at place p, `reach` is the farthest place that a jump from the places 1 to p − 1 can land on. (For p = 1, there is no place before, and `reach` is 1.)

It holds, because the search from each place follows all ways beside the route and looks at each landing. Ways through cities that were visited before are left out, but their landings are counted already.

**`reach` is at least p.** The route itself has a flight from place p − 1 to place p. So `reach` can only be equal to p, or larger.

**If `reach` is larger than p, the city is not critical.** There is a jump from a place i < p to a place j > p. Take the route from city 1 to place i, then the jump, then the route from place j to city n. This way doesn't visit place p.

**If the city is not critical, `reach` is larger than p.** Take a way from city 1 to city n that avoids place p. It begins at place 1, which is before p, and ends at the last place, which is after p. Look at its last city that is on the route before p. The next city of the way that is on the route must be after p, because p is avoided. Between the two, the way visits only cities beside the route. So this is a jump over p, and it starts before p.

This argument doesn't use an order of the cities or the length of the route. So circles, flights backwards, and any choice of the first route are fine.

**City 1 and city n** come out right by themselves. At p = 1, `reach` is 1. At the last place, `reach` can't be larger than p, because no place is larger.

**The 30-second version to say to the interviewer:**

> "A critical city is on every route, so it's on the one that I find first. On this route, a city can be avoided only if a detour leaves the route before it and comes back after it. I walk along the route and keep the farthest place where a detour from earlier cities comes back. If that's the current place, the city is critical. The detour searches never visit a city twice, because a visited city has already reported all its landing places. So everything is linear."

#### Dry run

Example 2. The route is 1, 5, 6, 2, 3, 10, with the places 1 to 6.

| p | City | `reach` before | Decision | Search beside the route | Landings | `reach` after |
|---|---|---|---|---|---|---|
| 1 | 1 | 1 | equal: critical | none | 5 at place 2 | 2 |
| 2 | 5 | 2 | equal: critical | 4, 7 | 6 at place 3, 2 at place 4 | 4 |
| 3 | 6 | 4 | 4 > 3: not critical | 8, 9 | 2 at place 4, 3 at place 5 | 5 |
| 4 | 2 | 5 | 5 > 4: not critical | none | 3 at place 5 | 5 |
| 5 | 3 | 5 | equal: critical | none | 10 at place 6, 5 at place 2 | 6 |
| 6 | 10 | 6 | equal: critical | none | none | 6 |

At p = 5, the flight back to place 2 doesn't change anything. The critical cities are 1, 5, 3, 10 in the order of the route. The program prints `4` and `1 3 5 10`.

In Example 1, the route is 1, 2, 4, 5. At place 2, the search visits city 3, which lands on city 5 at place 4. So city 4 at place 3 is not critical, and the output is `3` and `1 2 5`.

#### Java code

```java title="Approach 3: walk along one route and keep the farthest jump (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];                        // head[c] = first flight that leaves c, 0 = none
        int[] next = new int[m + 1];                        // next[f] = the flight after f in the same list
        int[] end = new int[m + 1];                         // end[f] = the city where flight f lands
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }

        int[] queue = new int[n], from = new int[n + 1];    // from[c] = the city before c, 0 = not found
        int size = 0;
        queue[size++] = 1;
        for (int i = 0; from[n] == 0; i++) {                // until city n is found
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (end[f] == 1 || from[end[f]] != 0) continue;
                from[end[f]] = queue[i];
                queue[size++] = end[f];
            }
        }
        int length = 0;
        for (int c = n; c != 0; c = from[c]) length++;
        int[] route = new int[length], place = new int[n + 1];
        for (int c = n, i = length; c != 0; c = from[c]) {
            route[--i] = c;
            place[c] = i + 1;                               // 1 for city 1, 0 = not on the route
        }

        boolean[] critical = new boolean[n + 1], seen = new boolean[n + 1];
        int count = 0, reach = 1;                           // reach = the farthest place found so far
        for (int p = 1; p <= length; p++) {
            if (reach == p) {                               // no way around this place
                critical[route[p - 1]] = true;
                count++;
            }
            size = 0;
            queue[size++] = route[p - 1];
            for (int i = 0; i < size; i++) {
                for (int f = head[queue[i]]; f != 0; f = next[f]) {
                    int c = end[f];
                    if (place[c] != 0) {
                        reach = Math.max(reach, place[c]);  // back on the route
                    } else if (!seen[c]) {
                        seen[c] = true;                     // a new city beside the route
                        queue[size++] = c;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder().append(count).append('\n');
        for (int c = 1; c <= n; c++) if (critical[c]) out.append(c).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** The first search looks at each flight at most once. In the walk, a city on the route is taken once, at its own place. A city beside the route enters the queue at most once, because of `seen`. So each flight is looked at most once more. There are two loops around this in the code, and a third one inside, but the total is what counts.

For the largest input, that is about 400,000 looks at flights and a few passes over 100,000 cities. That is far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `next` and `end` with m places, five `int` arrays with about n places, and two `boolean` arrays. That is about 3.8 MB for the largest input. There is no recursion.

## 5. Comparison table

n = number of cities, m = number of flights, L = number of cities on the first route (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take out every city | O(n · (n + m)) | O(n · (n + m)) | O(n + m) |
| 2. Only the cities on one route | O(L · (n + m)) | O(n · (n + m)) | O(n + m) |
| 3. Farthest jump | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take out every city | The definition as a program | 2 · 10^10 steps for the largest input | As a reference for tests |
| 2. Only the cities on one route | One small idea, and often much faster | Still quadratic for long routes | If routes are short, for example in a dense network |
| 3. Farthest jump | Linear, and only plain searches | The proof needs care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 1 in one sentence, use Approach 2 as the first improvement, and then draw the route as a line.

**Is it optimal?** Yes, up to constant factors. In the worst case, a correct program must read essentially all flights, because a single flight can be the detour that makes a city uncritical.

**When another one is better in practice:** if you need the critical cities not only for city n but for every goal, there is a structure called the **dominator tree**, see section 10. For a single goal, it is more than you need.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "The first search stops when city n has an entry in `from`. The statement guarantees a route, so the queue can't run empty before that."

> "City 1 has no entry in `from`, so I exclude it by hand. Otherwise a flight back to city 1 would give it a predecessor, and my walk back would never end."

> "`place` starts with 1, so 0 can mean 'beside the route'."

> "First the test, then the search from the current city. The other way round, the city's own flight to the next place would always look like a jump."

> "When a flight lands on the route, I only update `reach`. I don't continue the search from there. That city gets its own turn when I come to its place."

> "I mark the critical cities in an array and print them by number. So I don't need to sort."

### Testing out loud

**A normal case, Example 1:** the route is 1, 2, 4, 5, and `reach` before each place is 1, 2, 4, 4. The places 1, 2 and 4 are equal: cities 1, 2 and 5. Correct.

**Two cities, one flight:** the route is 1, 2. `reach` is 1, then 2. It prints `2` and `1 2`. Correct.

**A direct flight:** the flights are `1 2`, `2 3`, `3 4`, `1 4`. The first search finds the route 1, 4. The search from city 1 visits 2 and 3 beside it, and lands at place 2. It prints `2` and `1 4`. Correct.

**A chain, 1–3–2–4, with flights backwards:** the flights are `1 3`, `3 2`, `2 4`, `2 1`, `4 3`. The route is 1, 3, 2, 4. `reach` is always equal to the place, since 2 → 1 and 4 → 3 land on earlier places. It prints `4` and `1 2 3 4`, in increasing order. Correct.

**A side trip:** the flights are `1 2`, `2 5`, `2 3`, `3 4`, `4 2`. From city 2, the search visits 3 and 4, and lands on 2 itself, at place 2. That is not a jump over anything. It prints `3` and `1 2 5`. Correct.

**A chain of 100,000 cities:** the route has 100,000 places, and each search beside it is empty. All cities are critical. The program is linear, so this is fast.

**Official tests:** all three approaches pass the 6 CSES tests stored with this site. The largest of these have 100 cities and 200 flights.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Start and end count, circles, the order of the output |
| Slow solution | 4 min | Take out each city, O(n · (n + m)) |
| One route | 4 min | Why all other cities are ruled out |
| Jumps | 10 min | Drawing, `reach`, why one visit is enough |
| Code | 9 min | First search, route, walk |
| Test | 5 min | Example 2, direct flight, flights backwards |
| Challenges and follow-ups | 7 min | Two-way methods, all goals |
| Reserve | 2 min | |

**Where the time should go:** into the drawing of the route with the jumps above it. Do it with an example that has two overlapping jumps.

**If you get stuck:**

1. Go back to the slow test, and ask what you can rule out without testing. One route is enough.
2. Draw the route as a line and ask how a city on the line can be avoided.
3. If you worry about the visited cities, first write the version that clears the marks before each search. It is correct, but slower. Then argue why clearing isn't necessary.

## 9. Interviewer challenges

### About the idea

#### Could you use the algorithm for cut cities, as in Necessary Cities?

**What they are testing:** whether you check the conditions of a method you know.

**How to reason:** that algorithm ignores directions. Find a network in which the direction is what makes a city critical.

**What I say:** "No. Take the flights 1 → 2, 2 → 3 and 3 → 1, and n = 3. The only route from 1 to 3 is 1, 2, 3, so city 2 is critical. Without the directions, 1 and 3 are neighbours, and city 2 isn't a cut city. The cut-city method also needs the fact that extra roads only go up in the search tree, and one-way flights don't have this property."

**Nuance:** in a two-way network, it would work: there, the critical cities are cut cities on the way from 1 to n in the search tree. See [[cses-necessary-cities|Necessary Cities]].

#### You keep the marks from one search to the next. Couldn't you miss a jump?

**What they are testing:** the heart of the linear running time.

**How to reason:** say city x was visited from an earlier place. What can a later search still learn from x?

**What I say:** "No. When x was visited, the search went on from x to everything beside the route, and all landings were put into `reach`. `reach` never gets smaller. So the later search has nothing to add. And the start of the jump doesn't matter: an earlier start is even better, since the jump then goes over more places."

**Nuance:** this only works because I walk from the start to the end of the route. In the other direction, the marks would hide the starts that matter.

#### Does the first route have to be a shortest one?

**What they are testing:** whether you know which properties your proof uses.

**How to reason:** go through the proof and look for the word "shortest".

**What I say:** "No. Any route without repeated cities works. The proof uses only that each place has a flight to the next one. With a breadth-first search, I get a shortest route for free, and a depth-first search would give another one. The places would be different, but the critical cities are the same."

**Nuance:** with a shortest route, no direct flight can skip a place. So all real jumps go through cities beside the route. The program doesn't rely on it, and handles direct flights over several places as well.

### About other methods

#### Can't you count the routes: all routes, and those through each city?

**What they are testing:** whether you see the limits of a popular trick.

**How to reason:** in which networks is the number of routes finite and easy to compute?

**What I say:** "Without circles, yes. The routes through c are the routes from 1 to c times the routes from c to n. If that equals the number of all routes, c is critical. But this network can have circles, and then the number of routes isn't finite. And even without circles, the numbers are huge, so I'd have to calculate with remainders, and could be wrong by bad luck."

**Nuance:** counting routes in a network without circles is the task of [[cses-game-routes|Game Routes]].

## 10. Follow-up questions the interviewer might ask

**"Which flights are on every route?"**
Put a new city in the middle of each flight: a → b becomes a → x → b. A flight is critical exactly if its middle city is. The new network has n + m cities and 2m flights, so it is still O(n + m) time and space.

**"Find the critical cities for every goal, not only for city n."**
For every city x that can be reached from 1, the critical cities are its ancestors in the **dominator tree**. The parent of x in this tree is the last critical city before x. The tree can be built in O(m log n) with the algorithm of Lengauer and Tarjan. Without knowing it, run Approach 3 for each goal: O(n · (n + m)).

**"The flights can be used in both directions."**
Approach 3 still works, if each flight is stored twice. O(n + m). If there are many questions "is c on every route from a to b?", use [[cses-forbidden-cities|Forbidden Cities]] with O(log n) per question.

**"How many cities must be closed, so that nobody gets from 1 to n?"**
If there is a critical city other than 1 and n, one is enough. Otherwise, at least two are needed, or it is impossible because of a direct flight. The general answer is a smallest cut: split each city into an entrance and an exit, and compute a maximum flow, as in [[cses-police-chase|Police Chase]].

**"A route must be printed that avoids a given uncritical city."**
Run one search without this city and print the route with `from`. O(n + m) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing two routes only.** In Example 2, the routes 1, 5, 6, 2, 3, 10 and 1, 5, 4, 7, 2, 3, 10 have city 2 in common. But city 2 isn't critical, because of a third route. Two routes can rule out cities, but they can't prove that a city is critical.
- **Looking for one detour that avoids everything.** 6 and 2 in Example 2 are avoided by two different detours. No route avoids both.
- **Ignoring the directions.** See the network 1 → 2 → 3 → 1 in section 9.
- **Assuming an order of the cities.** Circles are allowed, and a flight can lead to a smaller number.

### Implementation mistakes

> [!MISTAKE] Searching before the test
> If the search from place p runs before `reach == p` is tested, the flight to the next place already counts as a jump. Example 2 then gives only `10`, and Example 1 only `5` (verified).

- **Going on from a city on the route.** If the search doesn't stop at landings, it runs along the route to the end. In Example 2, only 1 and 10 are left, and 3 and 5 are lost (verified).
- **Forgetting that city 1 must not get an entry in `from`.** With the flights `1 2`, `2 3`, `2 1`, the walk back from 3 goes 2, 1, 2, 1, … and doesn't end by itself. In a version with the test removed, my program crashed with an `ArrayIndexOutOfBoundsException` (verified).
- **Setting `reach` without taking the maximum.** A flight backwards then makes it smaller. For the flights `1 2`, `2 1`, `3 4`, `2 3`, the program loses city 3 and prints `3` and `1 2 4` (verified).
- **Clearing `seen` for each place.** The result is right, but the time is quadratic again if many places lead to the same large region beside the route.
- **Printing in the order of the route.** Example 2 would give `1 5 3 10`.

## 12. Pattern recognition

**The pattern:** fix one solution, and ask what can go around its parts. The route gives a line, and the rest of the network turns into jumps over this line. Then a walk with "the farthest place so far" is enough, as in problems with intervals.

**Signals in the problem statement:**

- "Appears on every route" from one fixed start to one fixed goal.
- One-way connections, possibly with circles.
- The existence of at least one route is guaranteed.
- Taking out each element would be right, but there are 10^5 of them.

**Related problems in this list:**

- [[cses-forbidden-cities|Forbidden Cities]]: many starts, goals and forbidden cities, in a two-way network.
- [[cses-necessary-cities|Necessary Cities]]: cities whose loss splits a two-way network.
- [[nc-jump-game|Jump Game]]: the same "farthest place so far" on an array.
- [[cses-flight-routes-check|Flight Routes Check]]: also replaces many searches by a few.
- [[cses-police-chase|Police Chase]]: the smallest number of streets that separate two places.

**Takeaway:** one example of a solution is a strong filter. Everything that all solutions have in common must be in it.

## 13. 60-second revision card

**Key insight:** all critical cities are on any one route. A city on the route is critical exactly if no detour leaves the route before it and comes back after it.

**Invariant:** before place p is tested, `reach` is the farthest place where a detour or a flight from the places before p lands.

**Complexity:** O(n + m) time and space. Each city beside the route is visited once.

**Code skeleton:**

```java title="Critical Cities with the farthest jump"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];
        int[] next = new int[m + 1];
        int[] end = new int[m + 1];
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }

        int[] queue = new int[n], from = new int[n + 1];
        int size = 0;
        queue[size++] = 1;
        for (int i = 0; from[n] == 0; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (end[f] == 1 || from[end[f]] != 0) continue;
                from[end[f]] = queue[i];
                queue[size++] = end[f];
            }
        }
        int length = 0;
        for (int c = n; c != 0; c = from[c]) length++;
        int[] route = new int[length], place = new int[n + 1];
        for (int c = n, i = length; c != 0; c = from[c]) {
            route[--i] = c;
            place[c] = i + 1;
        }

        boolean[] critical = new boolean[n + 1], seen = new boolean[n + 1];
        int count = 0, reach = 1;
        for (int p = 1; p <= length; p++) {
            if (reach == p) {
                critical[route[p - 1]] = true;
                count++;
            }
            size = 0;
            queue[size++] = route[p - 1];
            for (int i = 0; i < size; i++) {
                for (int f = head[queue[i]]; f != 0; f = next[f]) {
                    int c = end[f];
                    if (place[c] != 0) {
                        reach = Math.max(reach, place[c]);
                    } else if (!seen[c]) {
                        seen[c] = true;
                        queue[size++] = c;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder().append(count).append('\n');
        for (int c = 1; c <= n; c++) if (critical[c]) out.append(c).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Test first, then search from the city.
- Stop the search at cities on the route.
- City 1 gets no predecessor.
- Print by number, not in the order of the route.

**What to say in one breath:** "Every critical city is on the first route I find. I walk along this route and keep the farthest place that detours from earlier cities come back to. If that is the current place, nothing goes around it, so it's critical. The detour searches share their marks, so each city and each flight is used once. Linear time, and it works with circles and one-way flights."
