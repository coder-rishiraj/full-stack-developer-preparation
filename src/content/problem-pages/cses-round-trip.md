---
problemId: cses-round-trip
title: Round Trip
source: cses
sourceUrl: https://cses.fi/problemset/task/1669
difficulty: medium
patterns: [graphs, dfs, union-find]
relatedLessons: [a8-cycle-undirected, a8-cycle-detection, a8-bfs, a8-graph-representation, a8-union-find]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A country has n cities and m two-way roads. Plan a round trip: start in some city, visit at least two other cities, and come back to the start. No city in between may be visited twice. Print how many cities the route lists, and then the route. The start is listed twice, at the beginning and at the end. If no round trip exists, print `IMPOSSIBLE`.

**Example 1**

- Input: `5 6`, then the roads `1 3`, `1 2`, `5 3`, `1 5`, `2 4`, `4 5`
- Output: `4`, then `3 5 1 3`
- Why: there are roads 3–5, 5–1 and 1–3. The route lists four cities, because 3 is there twice.

`1 3 5 1` would be accepted too, and so would the longer trip `1 2 4 5 1`.

**Example 2** (an extra example)

- Input: `4 4`, then the roads `1 2`, `2 3`, `3 4`, `4 2`
- Output: `4`, then `2 3 4 2`
- Why: city 1 has only one road, so it cannot be part of any round trip. The other three cities form one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- Every road joins two different cities, and there is at most one road between any two cities.
- Any valid route is accepted. It does not have to be a short one.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Finding out *whether* a trip exists is one half. Printing the right cities is the other half, and most wrong answers come from there. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw both examples. Mark a round trip in each.
3. Draw a map without any round trip. What do such maps have in common?
4. Write the program. Test it on Example 2, where the first city is not part of the trip.

> [!HINT] Hint 1: a small nudge
> Walk along roads, always into a city you have not seen. At some moment a road leads to a city you have already seen. What does that tell you? Is there one case in which it tells you nothing?

> [!HINT] Hint 2: the kind of tool you need
> The case that tells you nothing is the road you arrived on. Every other road to a known city closes a ring. To print the ring you must know how you got to where you are, so remember the way behind you.

> [!HINT] Hint 3: almost the whole plan
> Search in depth and keep the current path as a list. For the last city of the path, look at its next road. If it leads to the city before it on the path, skip it. If it leads to a new city, append that city. If it leads to any other known city, that city is on the path: print the path from there to the end, and then that city once more. If a city has no roads left, remove it from the path.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `IMPOSSIBLE` for two cities with one road, and not `3` / `1 2 1`
- [ ] It does not print city 1 in Example 2
- [ ] It finds a trip that lies in a part of the map which city 1 cannot reach
- [ ] I know what happens on a chain of 100,000 cities

## 3. Interview script: understand the problem (≈3 min)

**Me:** I need any closed route through at least three different cities, where only the first city is repeated. Do I need the shortest one?

**Interviewer:** No. Any valid one.

**Me:** Going from 1 to 2 and back to 1 is not allowed, I assume?

**Interviewer:** Right. "Two or more other cities", so at least three different ones.

**Me:** So the printed number is at least 4, because the start is counted twice. Can the map consist of several parts that are not connected?

**Interviewer:** Yes, nothing says that it is connected.

**Me:** Then I can't rely on starting at city 1. How large is the map?

**Interviewer:** Up to 100,000 cities and 200,000 roads.

**Me:** Let me draw the first example.

```mermaid title="Example 1: five cities, six roads"
flowchart LR
    C1((1)) === C3((3))
    C1 --- C2((2))
    C5((5)) === C3
    C1 === C5
    C2 --- C4((4))
    C4 --- C5
```

**Me:** The thick roads are one round trip: 1, 3, 5, 1. There are two others: 1, 2, 4, 5, 1 and the outer ring 1, 2, 4, 5, 3, 1.

In graph words: the cities are **vertices**, the roads are **edges**, the graph is **undirected** (roads work both ways), and a round trip is a **cycle**. The lesson [[a8-cycle-undirected|Cycles in Undirected Graphs]] treats cycles in general; [[a8-graph-representation|Graph Representation]] explains how to store a graph.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | Work proportional to n + m is small. One full search per road could take about m · (n + m) steps, which is up to 6 · 10^10. |
| At most one road between two cities, and no road from a city to itself | There is no cycle with one or two cities. To recognise "the road I came on" it is enough to compare city numbers. |
| At least two other cities on the trip | The printed count is at least 4. |
| Any valid solution | I print the first cycle I meet. |
| Time limit 1 s | I read with `StreamTokenizer` and print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The map may have several separate parts | The search has to be started again in every part. |
| The trip need not be short | A search in depth is fine. The shortest one is a different problem, see the follow-ups. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Extra spaces at the end of a line do no harm | CSES compares tokens. |

### Edge cases I will keep in mind

- The smallest map: `2 1` / `1 2`. No trip, although you can walk there and back.
- A triangle: `3 3` / `1 2` / `2 3` / `3 1`, the smallest trip.
- The start of the search is not on the cycle: Example 2.
- The cycle is in another part of the map: `7 5` / `1 2` / `2 3` / `4 5` / `5 6` / `6 4`. City 7 has no road at all.
- A star, `5 4` / `1 2` / `1 3` / `1 4` / `1 5`: many roads, no trip.
- A chain of 100,000 cities: the longest path a search can build.

## 4. Think out loud: from first idea to best solution

> "A trip that uses the road a–b is this road plus another way from b back to a. So I could test each road: block it and look for a detour. That's correct, but it is one search per road. Then I notice that a single search already walks into a cycle when there is one. I write that first with recursion, and then with my own stack, because a chain of 100,000 cities is too deep for recursion."

### Approach 1: Block each road and look for a detour (too slow)

#### What I say out loud

> "I take a road a–b and forbid it. If I can still get from a to b, then the detour plus the road is a round trip. If no road has a detour, there is no trip at all."

#### Intuition

Imagine that a road is closed for repair. If the traffic can go around, then the closed road and the detour together form a ring.

For the search I use **breadth-first search** (BFS): a queue of cities, starting with a; take the first city, append its unvisited neighbours, repeat. Every city remembers from where it was reached. See [[a8-bfs|BFS and DFS]].

#### Algorithm

1. Store for every city the list of its neighbours (**adjacency list**).
2. For every road a–b: run a BFS from a that may not use this road. `before[v]` is the city from which v was reached.
3. If b was reached: go back from b along `before` until a. Print a, these cities, and a again.
4. If no road worked, print `IMPOSSIBLE`.

#### Why it is correct

- **A printed route is valid.** `before` leads back from b to a over real roads, and no city repeats on it, because every city was reached once. The road a–b is not used, so there is at least one city between a and b. Together with a and b, that makes three.
- **No trip is missed.** If a trip exists, take any of its roads a–b. The rest of the trip is a detour from a to b, so the search for this road succeeds.

#### Dry run

Example 2, with the roads 1–2, 2–3, 3–4, 4–2.

| Road blocked | Cities taken from the queue | `before` for the cities 1, 2, 3, 4 | Result |
|---|---|---|---|
| 1–2 | 1 | 1, –, –, – | 2 was not reached |
| 2–3 | 2, 1, 4 | 2, 2, 4, 2 | 3 was reached: 3 ← 4 ← 2 |

In the second row the program goes back from 3 to 4 to 2 and prints `4` and `2 3 4 2`.

#### Java code

```java title="Approach 1: block each road (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        List<List<Integer>> roads = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
        }
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = next(in);
            b[i] = next(in);
            roads.get(a[i]).add(b[i]);
            roads.get(b[i]).add(a[i]);
        }
        for (int i = 0; i < m; i++) {
            int[] before = searchWithoutRoad(roads, a[i], b[i]);
            if (before[b[i]] != 0) {             // b is still reachable: a detour exists
                StringBuilder route = new StringBuilder().append(a[i]);
                int cities = 1;
                for (int v = b[i]; v != a[i]; v = before[v]) {
                    route.append(' ').append(v);
                    cities++;
                }
                route.append(' ').append(a[i]);
                System.out.println((cities + 1) + "\n" + route);
                return;
            }
        }
        System.out.println("IMPOSSIBLE");
    }

    /** Breadth-first search from a that may not use the road a-b. before[v] = the city from which v was reached, 0 = never. */
    static int[] searchWithoutRoad(List<List<Integer>> roads, int a, int b) {
        int[] before = new int[roads.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        before[a] = a;
        queue.add(a);
        while (!queue.isEmpty() && before[b] == 0) {
            int u = queue.poll();
            for (int v : roads.get(u)) {
                boolean removed = u == a && v == b;
                if (!removed && before[v] == 0) {
                    before[v] = u;
                    queue.add(v);
                }
            }
        }
        return before;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · (n + m))** in the worst case, where n is the number of cities and m the number of roads. There are up to m searches. A search takes every city at most once from the queue and looks at every road at most twice.

The bad case is a map without a cycle, because then no search ends the loop. On a chain I counted the neighbours that were looked at: 998,001 for n = 1,000, and 3,996,001 for n = 2,000. That is about n². For n = 10^5 it would be about 10^10, far too much for one second under the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(n + m)**: the neighbour lists hold every road twice. The queue and `before` have at most n + 1 entries.

#### The bridge to the next approach

> "On a chain, every search walks over the same roads again to learn the same thing: there is no detour. Do I need a separate search per road? Suppose one search walks through the whole map and marks what it has seen. If it meets a marked city over a new road, then there are two different ways to that city, so there is a ring. One search sees every road, so one search is enough."

### Approach 2: One search with recursion (risk of stack overflow)

#### What I say out loud

> "I go into a city, mark it, and go on to its first unmarked neighbour. When I look at a road that leads to a marked city, I have closed a ring. There is one exception: the road I came on. For every city I store its parent, the city I came from. With the parents I can walk back and print the ring."

#### Intuition

This is **depth-first search** (DFS): always go on from the newest city, and go back only when it has nothing new to offer.

Think of a thread that you unroll behind you. The thread shows the path from the start to where you stand. If you meet a city that the thread touches, the ring is the thread from that city to you, plus the road you are looking at.

```text
Example 2, search from 1

1 --- 2 --- 3 --- 4          the thread
      ^           |
      +-----------+          4 has a road to 2, and 2 is on the thread

ring: 2, 3, 4, and back to 2.     City 1 is on the thread, not in the ring.
```

Notice the end of the picture: the start of the search does not have to be part of the ring.

#### Algorithm

1. `parent[v]` is 0 for unvisited cities. The start of a search gets the parent −1.
2. `findsCycle(u, from)`: set `parent[u] = from`. Look at every neighbour v of u.
3. If v is `from`, skip it.
4. If v has been visited, store the road u–v and return true.
5. Otherwise call `findsCycle(v, u)`. If it returns true, return true at once.
6. Start the search from every city that is still unvisited.
7. If a cycle was found: go from u along the parents until v, and print.

#### Why it is correct

**A found road closes a ring on the thread.** Say the search stands at u and sees a visited city v that is not its parent. Is v really on the current path? Every visited city is either on the path or finished. Suppose v were finished. Then v has looked at all its roads, including the one to u. At that moment u was either unvisited, and then u would have been visited from v and would have finished before v. Or u was visited, and then v would have reported a cycle and stopped the search, unless u was v's parent. But if u is v's parent, then u looked at the road to v only once, to go there. So v is on the path, and the parents lead from u to v.

**The ring has at least three cities.** v is not u, and v is not the parent of u, so at least one city lies between them.

**No cycle is missed.** Assume the search ends without a report. Then every road it looked at led to the parent or to a new city. A new city means one road per new city, so the roads that were used form a **tree** in each part of the map: a connected graph without cycles. Every road has been looked at, so there are no others.

#### Dry run

Example 2.

| Call | Neighbours looked at | What happens |
|---|---|---|
| `findsCycle(1, -1)` | 2 | new, so call it |
| `findsCycle(2, 1)` | 1, 3 | 1 is the parent, skip; 3 is new, call it |
| `findsCycle(3, 2)` | 2, 4 | 2 is the parent, skip; 4 is new, call it |
| `findsCycle(4, 3)` | 3, 2 | 3 is the parent, skip; 2 is visited: found |

Now `first = 2` and `last = 4`. The program prints 2, then goes 4 → 3 along the parents, and then prints 2 again: `2 4 3 2`. That is the same ring as before, walked in the other direction.

#### Java code

```java title="Approach 2: recursive search (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static List<List<Integer>> roads;
    static int[] parent;                         // parent[v]: the city we came from; 0 = not visited
    static int last, first;                      // the road last-first closes the trip

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        roads = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            int a = next(in), b = next(in);
            roads.get(a).add(b);
            roads.get(b).add(a);
        }
        parent = new int[n + 1];
        for (int s = 1; s <= n; s++) {
            if (parent[s] == 0 && findsCycle(s, -1)) {
                StringBuilder route = new StringBuilder().append(first);
                int cities = 1;
                for (int v = last; v != first; v = parent[v]) {
                    route.append(' ').append(v);
                    cities++;
                }
                route.append(' ').append(first);
                System.out.println((cities + 1) + "\n" + route);
                return;
            }
        }
        System.out.println("IMPOSSIBLE");
    }

    /** Visits u, coming from "from". Returns true as soon as a road leads back to a visited city. */
    static boolean findsCycle(int u, int from) {
        parent[u] = from;
        for (int v : roads.get(u)) {
            if (v == from) {
                continue;                        // the road we came on
            }
            if (parent[v] != 0) {
                last = u;
                first = v;
                return true;
            }
            if (findsCycle(v, u)) {
                return true;
            }
        }
        return false;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m)**. Every city gets at most one call, and the loops of all calls look at each road at most twice, once from each end. For the largest input that is at most 100,000 calls and 400,000 neighbours.

#### Space complexity

**O(n + m)** for the lists. The dangerous part is the call stack: it can hold one call per city, so up to **n nested calls**. On a chain, my run with the default settings of OpenJDK 17 passed with 20,000 cities and ended with a `StackOverflowError` with 30,000. The exact limit depends on the machine and the settings. The problem allows 100,000.

#### The bridge to the next approach

> "The idea is right and the time is right. Only the place where I remember the path is wrong: Java's call stack is small. What does a waiting call remember? Its city, and how far it has come in its list of neighbours. I can store both myself: the path in an array, and one counter per city. An array of 100,000 ints is nothing."

### Approach 3: One search with your own stack (recommended)

#### What I say out loud

> "I keep the current path in an array. The last city on it is where I stand. Each city has a counter that says how many of its roads I have tried. In each step I look at the next road of the last city. It leads to the city before it, then I skip it. Or to a new city, then I append it. Or to another known city, then that one is on my path and I print the ring. If there is no road left, I remove the last city."

#### Intuition

The path array is the thread from the last picture. It is a **stack**: cities are added and removed only at its end.

```text
Example 1

path             next road of the last city     action
1                1 - 3                          3 is new: append
1 3              3 - 1                          1 is before 3: skip
1 3              3 - 5                          5 is new: append
1 3 5            5 - 3                          3 is before 5: skip
1 3 5            5 - 1                          1 is known: ring found
^
the ring starts where city 1 stands on the path
```

Notice that no parent array is needed. The parent of a city is the entry to its left.

#### Algorithm

1. For each unvisited city s: mark it and make it the only entry of the path.
2. While the path is not empty, let u be its last city.
3. If all roads of u have been tried, remove u from the path.
4. Otherwise take its next road, to v, and count it as tried.
5. If v is the city before u on the path, do nothing.
6. If v is unvisited, mark it and append it.
7. Otherwise find v on the path, and print the path from v to u, then v again.
8. If all cities are done, print `IMPOSSIBLE`.

#### Why it is correct

**The invariant:** the path contains exactly the cities that are visited and not finished, and neighbours on the path are joined by roads.

The program does the same steps in the same order as the recursion, so the argument of Approach 2 holds: a visited city that is not the parent must be on the path. Therefore the loop in `describe` always finds v. The part of the path from v to u consists of different cities joined by roads, and the road u–v closes it. It has at least three cities, because the city directly before u was skipped.

**The 25-second version to say to the interviewer:**

> "I do a depth-first search and keep the path. When a road leads to a visited city that is not the previous one, that city must still be on the path: a finished city has already looked at all its roads and would have reported the cycle first. So the path from that city to me, plus this road, is a simple cycle. If the search never sees such a road, all roads form trees, and there is no cycle."

#### Dry run

Example 2, where the search does not start on the ring.

| Path | u | Road tried | What it means |
|---|---|---|---|
| 1 | 1 | 1–2 | 2 is new, append |
| 1 2 | 2 | 2–1 | 1 is the previous city, skip |
| 1 2 | 2 | 2–3 | 3 is new, append |
| 1 2 3 | 3 | 3–2 | 2 is the previous city, skip |
| 1 2 3 | 3 | 3–4 | 4 is new, append |
| 1 2 3 4 | 4 | 4–3 | 3 is the previous city, skip |
| 1 2 3 4 | 4 | 4–2 | 2 is visited: ring |

`describe` goes back from position 3 to position 1, where city 2 stands. It prints 3 − 1 + 2 = 4 and `2 3 4 2`. (`size` is 4 and `start` is 1, so `size - start + 1` is 4.)

#### Java code

```java title="Approach 3: one search with your own stack (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        List<List<Integer>> roads = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            int a = next(in), b = next(in);
            roads.get(a).add(b);
            roads.get(b).add(a);
        }
        System.out.println(roundTrip(n, roads));
    }

    static String roundTrip(int n, List<List<Integer>> roads) {
        boolean[] visited = new boolean[n + 1];
        int[] tried = new int[n + 1];            // tried[v]: how many roads of v have been looked at
        int[] path = new int[n + 1];             // path[0..size-1]: the current path, last city on top
        for (int s = 1; s <= n; s++) {
            if (visited[s]) {
                continue;                        // this part of the map is finished
            }
            visited[s] = true;
            path[0] = s;
            int size = 1;
            while (size > 0) {
                int u = path[size - 1];
                if (tried[u] == roads.get(u).size()) {
                    size--;                      // nothing left to try: go back one city
                    continue;
                }
                int v = roads.get(u).get(tried[u]++);
                if (size > 1 && v == path[size - 2]) {
                    continue;                    // the road we came on
                }
                if (visited[v]) {
                    return describe(path, size, v);
                }
                visited[v] = true;
                path[size++] = v;
            }
        }
        return "IMPOSSIBLE";
    }

    /** The path from v to its end, and then back to v. */
    static String describe(int[] path, int size, int v) {
        int start = size - 1;
        while (path[start] != v) {
            start--;
        }
        StringBuilder out = new StringBuilder();
        out.append(size - start + 1).append('\n');
        for (int i = start; i < size; i++) {
            out.append(path[i]).append(' ');
        }
        return out.append(v).toString();
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m)**, also in the worst case. Each pass of the inner loop either tries a road or removes a city. There are 2m entries in the neighbour lists and at most n removals. On a chain of 100,000 cities, the program tried 199,998 entries.

You cannot do better in general: to print `IMPOSSIBLE` you must have looked at essentially every road, because an unseen one could close a cycle.

#### Space complexity

**O(n + m)**: the lists, and three arrays with n + 1 entries. The program has no recursion.

#### The bridge to the next approach

> "This is my answer. There is one other way that I'd mention, because it fits a different situation. Suppose the roads are built one after the other, and I want to know which one closes the first ring. Then I don't need a search for the decision. I only need to know whether the two ends were already connected."

### Alternative: union-find

#### What I say out loud

> "I keep groups of connected cities. For each new road I ask whether its ends are in the same group. If not, I merge the two groups. If yes, there was already a way between them, and this road closes a ring."

#### Intuition

**Union-find** is a structure that stores groups. Each group has a leader, and each city points to another member, until you arrive at the leader. Two cities are in the same group when they have the same leader. See [[a8-union-find|Union-Find]].

The roads that merged two groups never contain a ring. So between two cities of a group there is exactly one way over these roads, and one BFS finds it.

#### Algorithm

1. In the beginning each city is its own leader.
2. For each road a–b, find both leaders.
3. If they differ, let one point to the other and keep the road.
4. If they are equal, find the way from a to b over the kept roads, print it, and close it with a.
5. If no road has equal leaders, print `IMPOSSIBLE`.

#### Why it is correct

If the leaders are equal, a and b are connected by kept roads that do not include a–b. So the way between them has at least one more city, and together with a–b it is a ring. If the leaders always differ, each road joins two separate groups. Such a road cannot close a ring at that moment. A ring would need a last road that is added to it, and that road would have found its ends connected.

#### Dry run

Example 1.

| Road | Leaders of its ends | Action |
|---|---|---|
| 1–3 | 1, 3 | merge |
| 1–2 | 3, 2 | merge |
| 5–3 | 5, 2 | merge |
| 1–5 | 2, 2 | the same: ring |

The way from 1 to 5 over the kept roads is 1, 3, 5. The program goes back from 5 and prints `4` and `1 5 3 1`. The roads 2–4 and 4–5 are never read.

#### Java code

```java title="Alternative: union-find"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static int[] boss;                           // union-find: follow boss[] to the group's leader

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in);
        List<List<Integer>> roads = new ArrayList<>();
        boss = new int[n + 1];
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
            boss[v] = v;
        }
        for (int i = 0; i < m; i++) {
            int a = next(in), b = next(in);
            int x = leader(a), y = leader(b);
            if (x == y) {                        // a and b were connected before: this road closes a cycle
                System.out.println(tripThrough(n, roads, a, b));
                return;
            }
            boss[x] = y;
            roads.get(a).add(b);                 // only roads that join two groups are kept
            roads.get(b).add(a);
        }
        System.out.println("IMPOSSIBLE");
    }

    static int leader(int v) {
        while (boss[v] != v) {
            boss[v] = boss[boss[v]];             // shorten the way for later calls
            v = boss[v];
        }
        return v;
    }

    /** The kept roads contain one path from a to b. Prints it, closed by the road b-a. */
    static String tripThrough(int n, List<List<Integer>> roads, int a, int b) {
        int[] before = new int[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        before[a] = a;
        queue.add(a);
        while (before[b] == 0) {
            int u = queue.poll();
            for (int v : roads.get(u)) {
                if (before[v] == 0) {
                    before[v] = u;
                    queue.add(v);
                }
            }
        }
        StringBuilder route = new StringBuilder().append(a);
        int cities = 1;
        for (int v = b; v != a; v = before[v]) {
            route.append(' ').append(v);
            cities++;
        }
        return (cities + 1) + "\n" + route.append(' ').append(a);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m log n + n)** as written: with path shortening but without merging by size, a series of operations costs O(log n) each on average. The search at the end is O(n), because fewer than n roads are kept. With merging by size as well, the groups cost almost constant time per road.

#### Space complexity

**O(n)** for the groups and the kept roads. The roads that were rejected do not have to be stored, and the first one ends the program.

## 5. Comparison table

n = cities, m = roads. There is no hashing and no randomness, so the expected time is the worst-case time over all inputs of that size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Block each road (too slow) | O(m · (n + m)) | O(m · (n + m)) | O(n + m) |
| 2. Recursive search (risk of stack overflow) | O(n + m) | O(n + m) | O(n + m), with up to n nested calls |
| 3. Own stack (recommended) | O(n + m) | O(n + m) | O(n + m) |
| Alternative: union-find | O(m log n + n) | O(m log n + n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Block each road | Easy to prove; finds the shortest ring through a road | One search per road | As a first idea, and to test the others |
| 2. Recursive search | Short; the path comes for free | Overflows on long chains | Depth is known to be small |
| 3. Own stack | Linear; safe for every shape | A counter per city has to be managed | The answer here |
| Alternative: union-find | Can stop in the middle of the input | Needs a second step to print the ring | Roads arrive one by one |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you are more at ease with recursion, write Approach 2 first, say that a chain of 100,000 cities will overflow the stack, and then replace the calls by the array.

**Is it optimal?** Yes, up to constant factors. In the worst case every correct program has to look at essentially all roads.

**What about BFS?** It detects cycles equally well, and it has no deep recursion. But the two ends of the closing road can be on different branches. You then have to climb from both ends until the branches meet. With DFS the ring is one piece of the path. That is why I prefer DFS here.

**When to stop:** when the ring is printed correctly for a search that starts outside of it. There is nothing to gain by looking for a shorter ring.

## 7. Interview script: code it and test it

### What I say while coding

> "I store each road in both lists. `tried[u]` is the position in u's list, so that I continue where I stopped when I come back to u."

> "The parent is `path[size - 2]`. I check `size > 1` first, because the start has no parent."

> "The order of the tests matters. First the parent, then visited. The parent is visited too, so if I asked in the other order, every road would look like a ring."

> "When I found the ring I search v from the end of the path. I print from there, not from the beginning."

### Testing out loud

**Normal case, Example 1:** the path grows to 1, 3, 5. The road 5–1 leads to a visited city that is not 3. City 1 is at position 0. Output `4` and `1 3 5 1`. The roads 1–3, 3–5 and 5–1 exist. Correct.

**Smallest map, `2 1` / `1 2`:** the path is 1, then 1 2. The road 2–1 leads to the previous city and is skipped. 2 has no road left and is removed, then 1. Output `IMPOSSIBLE`. Correct.

**Triangle:** the path is 1, 2, 3. The road 3–2 is skipped, the road 3–1 finds a visited city. Output `4` and `1 2 3 1`. Correct.

**Start outside the ring, Example 2:** output `2 3 4 2`, as in the dry run. City 1 is not printed. Correct.

**Ring in another part:** the search from 1 visits 2 and 3, removes all of them, and ends. The loop skips 2 and 3, because they are visited. It starts again at 4, builds 4, 5, 6 and finds the road 6–4. Output `4` and `4 5 6 4`. Correct.

**Star:** each of 2, 3, 4 and 5 is appended after 1, finds only the road back, and is removed. Output `IMPOSSIBLE`. Correct.

**Chain of 100,000 cities:** the path grows to 100,000 entries, one per city, which is exactly the size that the array can hold. Then everything is removed. Output `IMPOSSIBLE`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Three different cities at least; several parts; any ring |
| Slow idea | 4 min | Block a road, look for a detour |
| The search | 8 min | When does a visited city prove a ring? The parent |
| Code | 12 min | Lists, path, counter, printing |
| Trace | 6 min | Example 2 |
| Stack depth | 3 min | Chain of 100,000 cities |
| The rest | 9 min | Union-find, follow-ups |

**Where the time should go:** the question why the visited city must be on the path. If you can explain that, printing the ring is easy.

**If you get stuck:**

1. Go back to "block a road". It gives you a correct program and a proof.
2. If your program reports a ring everywhere, look at the road you came on.
3. If the printed route is wrong, draw the path and mark the city where the ring starts.
4. If the loop with a counter is confusing, write the recursion and say what each call remembers.

## 9. Interviewer challenges

### About correctness

#### You meet a visited city. Why can you be sure that it is on the current path?

**What they are testing:** whether your parent chain can end in the wrong place.

**How to reason:** a visited city is on the path or finished. Look at what a finished city must have done.

**What I say:** "A finished city has looked at all its roads, also at the one to me. If I was unvisited then, I would have been visited from there and finished earlier. If I was visited, it would have reported the ring. So the search can't still be running. That leaves only cities on the path."

**Nuance:** this is a property of undirected graphs. In a directed graph a road can lead to a finished city without any cycle, so there you need three states. See [[a8-cycle-detection|Cycle Detection]] and [[cses-round-trip-ii|Round Trip II]].

#### Can I replace your loop with "take a city from a stack and push all its unvisited neighbours"?

**What they are testing:** whether you know that this popular loop is not a depth-first search in the strict sense.

**How to reason:** if neighbours are marked when they are pushed, several of them wait on the stack at the same time. They are visited, but they are not on one path.

**What I say:** "It can still detect a cycle, but the parents no longer lead from one end of the road to the other. In Example 2, that version stands at 4, sees that 3 is visited, and follows the parents 4, 2, 1. It never meets 3. If I print that chain I get 3 4 2 1 3, and there is no road between 1 and 3."

**Nuance:** you can repair it by climbing from both ends to their meeting point, as with BFS. In Example 1 the broken version prints a correct ring by luck, so one passing test proves little.

### About the choice

#### Why is comparing with the parent city enough? Don't you have to compare roads?

**What they are testing:** whether you noticed the guarantee about double roads.

**How to reason:** ask when two different roads lead to the same parent.

**What I say:** "There is at most one road between two cities. So a road from u to its parent is the road I came on. With double roads I would compare road numbers instead."

**Nuance:** with double roads, 1–2 and 2–1 would form a ring of two cities. This problem would still not accept it, because it asks for two other cities.

#### Could you decide from n and m alone whether a trip exists?

**What they are testing:** the link between trees and cycles.

**How to reason:** a part of the map with c cities and no ring has exactly c − 1 roads.

**What I say:** "Partly. If m ≥ n, there must be a ring. If m is smaller, I need the number of separate parts p: there is a ring exactly when m > n − p. That answers yes or no in linear time, but it doesn't give me the cities."

**Nuance:** the tests for this page use that formula as an independent check of `IMPOSSIBLE`.

## 10. Follow-up questions the interviewer might ask

**"Find the shortest round trip."**
Depth-first search does not help, because the first ring can be long. Run a BFS from every city: O(n · (n + m)). See [[cses-graph-girth|Graph Girth]].

**"The roads are one-way."**
Then the test needs three states: unvisited, on the path, finished. Only a road to a city on the path closes a cycle. O(n + m). That is [[cses-round-trip-ii|Round Trip II]].

**"The roads are built one after the other. Which road closes the first ring?"**
Union-find, and stop at the first road with equal leaders. Almost constant time per road with merging by size, O(n) memory. See [[nc-redundant-connection|Redundant Connection]].

**"Remove as few roads as possible so that no round trip is left."**
Keep a road only if it joins two groups. The other m − (n − p) roads have to go, where p is the number of separate parts. O(m log n) with the union-find above.

**"Print the trip that uses a given road."**
One search of Approach 1: block that road and look for a detour. O(n + m) time and memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"Visited means ring."** Not for the road you came on.
- **"The ring contains the start of the search."** Only if you are lucky. Example 2 is made for this.
- **"If city 1 finds nothing, there is nothing."** The map can have several parts.
- **Trying to print a shortest ring.** Nobody asks for it, and it costs far more time.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Forgetting the parent
> Without the test for the previous city, Example 1 prints `3` / `1 3 1`, and the map with a single road prints `3` / `1 2 1` instead of `IMPOSSIBLE`.

> [!MISTAKE] Printing the whole path
> If you print from the beginning of the path instead of from v, Example 2 gives `5` / `1 2 3 4 2`. The trip starts in 1 and ends in 2.

- **Starting only at city 1:** the map with the ring 4, 5, 6 prints `IMPOSSIBLE`.
- **Forgetting the city at the end in the count:** Example 1 prints `3` / `1 3 5 1`, four cities under the number 3.
- **Pushing all neighbours at once** and then following parents: in Example 2 the chain is 4, 2, 1 and never meets 3.
- **Recursion without thinking about depth:** a chain of 30,000 cities ended in a `StackOverflowError` in my run.

## 12. Pattern recognition

**The pattern:** depth-first search with the current path in hand. A road to a visited city that is not the parent closes a cycle, and the cycle is a piece of the path.

**Signals in the problem statement:**

- "Return to the start", "ring", "loop", "no repeated cities".
- Undirected roads and "print any": the first cycle is good enough.
- Large n: think about the depth before you write a recursion.

**Related problems in this list:**

- [[cses-building-roads|Building Roads]]: the same search, used to count the separate parts.
- [[cses-building-teams|Building Teams]]: here only rings with an odd number of cities matter.
- [[nc-graph-valid-tree|Graph Valid Tree]]: connected and without a ring.
- [[cses-round-trip-ii|Round Trip II]]: one-way roads.
- [[cses-graph-girth|Graph Girth]]: the length of the shortest ring.

**Takeaway:** in an undirected graph, ask two questions about a known neighbour: is it the one I came from, and where is it on my path?

## 13. 60-second revision card

**Key insight:** in a depth-first search of an undirected graph, a road to a visited city that is not the parent always leads to a city on the current path. The ring is the path from there, closed by this road.

**Invariant:** the path holds exactly the visited cities that are not finished, and neighbours on it are joined by roads.

**Complexity:** O(n + m) time and memory. No recursion.

**Code skeleton:**

```java title="Depth-first search with the path as a stack"
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        List<List<Integer>> adj = new ArrayList<>();
        for (int v = 0; v <= n; v++) adj.add(new ArrayList<>());
        while (m-- > 0) {
            int a = in.nextInt(), b = in.nextInt();
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
        boolean[] visited = new boolean[n + 1];
        int[] tried = new int[n + 1], path = new int[n + 1];
        for (int s = 1; s <= n; s++) {
            if (visited[s]) continue;
            visited[s] = true;
            path[0] = s;
            for (int size = 1; size > 0; ) {
                int u = path[size - 1];
                if (tried[u] == adj.get(u).size()) { size--; continue; }
                int v = adj.get(u).get(tried[u]++);
                if (size > 1 && v == path[size - 2]) continue;   // the road we came on
                if (visited[v]) {                                // v is on the path
                    int i = size - 1;
                    while (path[i] != v) i--;
                    StringBuilder out = new StringBuilder().append(size - i + 1).append('\n');
                    for (; i < size; i++) out.append(path[i]).append(' ');
                    System.out.println(out.append(v));
                    return;
                }
                visited[v] = true;
                path[size++] = v;
            }
        }
        System.out.println("IMPOSSIBLE");
    }
}
```

**Main traps:**

- Skip the road to the previous city, before you test "visited".
- Print from v, not from the start of the search.
- Start again in every unvisited city.
- The count includes the first city twice.
- A chain of 100,000 cities is too deep for recursion.

**What to say in one breath:** "I search in depth and keep the path. The previous city I skip, a new city I append, and any other visited city must still be on the path, because finished cities have looked at all their roads. So I print the path from that city to the end and close it. If that never happens, the roads form trees and the trip is impossible. Linear time, and my own stack because the path can have 100,000 cities."
