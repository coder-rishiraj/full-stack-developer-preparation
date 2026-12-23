---
problemId: cses-flight-route-requests
title: Flight Route Requests
source: cses
sourceUrl: https://cses.fi/problemset/task/1699
difficulty: hard
patterns: [advanced-graphs, union-find, topological-sort, cycle-detection]
relatedLessons: [a8-union-find, a8-cycle-detection, a8-topological-sorting, a8-connected-components, a13-bitmasking]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n cities with airports, and no flights yet. You get m requests. The request `a b` says: it must be possible to travel from city a to city b, directly or with changes. You may set up any one-way flights you like. Print the smallest number of flights that fulfils all requests.

**Example 1** (the CSES example)

- Input: `4 5`, then the requests `1 2`, `2 3`, `2 4`, `3 1`, `3 4`.
- Output: `4`
- Why: the flights 1 → 2, 2 → 3, 3 → 1 and 2 → 4 are enough. The request `3 4` needs no flight of its own: you can fly 3 → 1 → 2 → 4.

**Example 2** (an extra example)

- Input: `5 5`, then the requests `1 2`, `1 3`, `2 3`, `4 5`, `5 4`.
- Output: `4`
- Why: 1 → 2 and 2 → 3 fulfil the first three requests, because 1 reaches 3 over 2. The cities 4 and 5 need a flight in each direction.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n.
- Each request is unique.
- Time limit: 1 second (memory limit 512 MB).

You only print the number, not the flights. The statement does not promise that a and b are different. For n = 1 the only request that can be written at all is `1 1`.

## 2. Practice first: try it before reading on

The final program is short. The difficulty is to find a formula and to be sure that it is right. Pen and paper help more than the keyboard here.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve small cases by hand: three cities with the requests 1 to 2 and 2 to 3. Then add 1 to 3. Then add 3 to 1 instead.
3. Write down the number of flights for each case, and look for a rule.
4. Try to prove that fewer flights cannot be enough.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You may build flights that nobody asked for. Take k cities that are tied together by requests. How many flights do you need at least, so that they hang together at all? When can you reach this number?

> [!HINT] Hint 2: the kind of tool you need
> Look at each group of cities that is tied together by requests, without caring about the direction. In some groups the cities can be put into a line so that every request goes forward. In the others that is impossible. What is the reason, and what do these groups cost?

> [!HINT] Hint 3: almost the whole plan
> A group of k cities costs k − 1 flights if its requests contain no directed cycle: put the cities into a topological order and fly along it. Otherwise it costs k: one big circle. So find the groups with union-find, find the cities that are left over after a topological sort, and count the groups without such cities. The answer is n minus this count.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 4 for both examples
- [ ] Cities without any request cost nothing
- [ ] I can prove that a group with a directed cycle needs k flights
- [ ] I can say why joining two groups never saves a flight
- [ ] The requests `1 2`, `1 3`, `2 4`, `3 4` give 3, not 4

## 3. Interview script: understand the problem (≈4 min)

**Me:** A request `a b` is about a route, not about a direct flight. So a request can be fulfilled over other cities. In the first example, there are 5 requests and only 4 flights.

**Interviewer:** Right. That is where you save something.

**Me:** Am I limited to flights between cities of a request? Or can I build a flight that nobody asked for?

**Interviewer:** You can build any flight you like.

**Me:** That gives me a lot of freedom. And is it a problem if some other route becomes possible that nobody requested?

**Interviewer:** No. More routes than requested are fine.

**Me:** Are flights one-way? A request `1 2` doesn't let anybody travel back?

**Interviewer:** Yes, one-way.

**Me:** Then let me try the second example. The requests are arrows.

```mermaid title="Example 2: the requests as arrows"
flowchart LR
    A((1)) --> B((2))
    A --> C((3))
    B --> C
    D((4)) --> E((5))
    E --> D
```

**Me:** On the left, three cities. I need at least two flights to connect three cities at all. And 1 → 2 → 3 does it: the arrow from 1 to 3 comes for free. On the right, 4 must reach 5, and 5 must reach 4. One flight has one direction, so I need two. Together 4.

**Interviewer:** And what about a request like `2 2`?

**Me:** Somebody in city 2 wants to be in city 2. I'd say that needs no flight. The constraints allow a = b, but they don't explain it. Is that reading all right?

**Interviewer:** Let's say so.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | One search per city is about n² steps. Too slow. I also avoid recursion, because a chain can be 10^5 cities long. |
| 1 ≤ m ≤ 2 · 10^5 | Sparse, so lists and not a table. |
| 1 ≤ a, b ≤ n | a = b is not excluded. |
| Each request is unique | Two equal lines do not occur. My solution would survive them. |
| Time limit 1 s | Up to 400,000 numbers come in, so I use `BufferedReader`. `Scanner` is slow for that. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any flight may be built | I can choose the best shape for a group of cities. |
| Extra routes do no harm | A big circle is allowed, although it connects everybody with everybody. |
| Flights go one way | The direction of the requests matters. |
| `a a` needs no flight | I skip these requests. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A request `a a` does not appear in the judge's tests in a way that needs another reading | None of the 12 official tests stored with this site has one, so I can't check it there. |
| Only the number is wanted | I keep the construction for the proof and for a follow-up. |

### Edge cases I will keep in mind

- One city, which can only have a request to itself: `1 1` / `1 1`.
- A request from a city to itself next to a normal one: `3 2` / `2 2` / `1 2`.
- Two cities in both directions: `2 2` / `1 2` / `2 1`.
- Two ways to the same city, no directed cycle: `4 4` / `1 2` / `1 3` / `2 4` / `3 4`.
- Two separate groups: `4 2` / `1 2` / `3 4`.
- Cities without a request: `5 1` / `2 4`.
- A cycle in the middle of a chain: `4 4` / `1 2` / `2 3` / `3 2` / `3 4`.

## 4. Think out loud: from first idea to best solution

> "I don't know a formula yet. For a handful of cities I could try every set of flights. That gives me numbers I can trust, and maybe a pattern. By hand I see this: k cities tied together cost k − 1 or k, never more. The question is when. If I can prove that, only two things are left to find: the groups, and whether a group has a cycle."

### Approach 1: Try every set of flights (too slow)

#### What I say out loud

> "With n cities there are n times n − 1 possible flights. I try each set of them. For a set I compute which city reaches which one, and check all requests. The smallest set that passes is the answer. This works for five cities at most, but I can use it to test a formula."

#### Intuition

This is the statement turned into code. A set of flights is stored as the bits of a number: bit f is 1 if flight f is built. Counting from 0 to 2^(number of flights) − 1 gives every set once. [[a13-bitmasking|Bitmasking]] explains this.

To know who reaches whom, I use a table `reach[u][v]`. At first it contains the direct flights. Then I allow one more city to change planes at, one after the other: if u reaches `over`, and `over` reaches v, then u reaches v.

#### Algorithm

1. List all n · (n − 1) possible flights. `best` is their number, because all together fulfil everything.
2. For each set of flights with fewer than `best` flights:
   - Compute the table `reach` for this set.
   - If every request `a b` has `reach[a][b]`, set `best` to the size of the set.
3. Print `best`.

#### Why it is correct

It tries every possible solution, checks each one by the definition, and keeps the smallest. Sets that are not smaller than `best` can be skipped, because they cannot improve it.

#### Dry run

Example 2. There are 20 possible flights, so 2^20 = 1,048,576 sets. Only 72,776 of them are smaller than `best` when it is their turn, and need the table. `best` starts at 20. The sets that improve it:

| Set that fulfils everything | Flights | best |
|---|---|---|
| 1→2, 1→3, 1→4, 1→5, 2→1, 4→1, 5→1 | 7 | 7 |
| 1→2, 1→4, 1→5, 2→3, 4→1, 5→1 | 6 | 6 |
| 1→3, 1→4, 2→5, 4→2, 5→1 | 5 | 5 |
| 1→2, 2→3, 4→5, 5→4 | 4 | 4 |

Nothing with 3 flights passes. It prints `4`. Look at the third row: it uses only one group for all five cities, and the circle 1→4→2→5→1. This costs more than two separate groups.

#### Java code

```java title="Approach 1: try every set of flights (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt() - 1;                      // cities from 0 here
            b[i] = nextInt() - 1;
        }
        int[] from = new int[n * (n - 1)], to = new int[n * (n - 1)];
        int flights = 0;                               // every flight that could be built
        for (int u = 0; u < n; u++) {
            for (int v = 0; v < n; v++) {
                if (u == v) continue;
                from[flights] = u;
                to[flights++] = v;
            }
        }

        int best = flights;                            // all flights together fulfil everything
        for (int set = 0; set < 1 << flights; set++) {
            if (Integer.bitCount(set) >= best) continue;
            boolean[][] reach = reachable(n, set, from, to);
            boolean fulfilled = true;
            for (int i = 0; i < m; i++) fulfilled &= reach[a[i]][b[i]];
            if (fulfilled) best = Integer.bitCount(set);
        }
        System.out.println(best);
    }

    /** reach[u][v]: there is a route from u to v that uses only the flights in set. */
    static boolean[][] reachable(int n, int set, int[] from, int[] to) {
        boolean[][] reach = new boolean[n][n];
        for (int c = 0; c < n; c++) reach[c][c] = true;            // you are there already
        for (int f = 0; f < from.length; f++) {
            if ((set >> f & 1) == 1) reach[from[f]][to[f]] = true;
        }
        for (int over = 0; over < n; over++) {
            for (int u = 0; u < n; u++) {
                for (int v = 0; v < n; v++) reach[u][v] |= reach[u][over] && reach[over][v];
            }
        }
        return reach;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(2^(n(n − 1)) · (n³ + m))** in the worst case. For n = 4 there are 4,096 sets, for n = 5 about a million, and for n = 6 already 2^30, about 10^9. From n = 7 on, 42 flights do not even fit into an `int`.

#### Space complexity

**O(n² + m)** for the list of flights, the table and the requests.

#### The bridge to the next approach

> "Now I look at the results, not at the program. Three cities in a line with an extra request 1 to 3: 2 flights. A diamond, 1 to 2, 1 to 3, 2 to 4, 3 to 4: 3 flights for 4 cities, although there are 4 requests. Two cities in both directions: 2. Example 1 with its circle: 4 cities, 4 flights.
>
> It looks as if the number of requests doesn't matter. k cities that belong together cost k − 1. Only when there is a circle, one more. If that's true, I don't have to choose flights at all. I need the groups, and for each group one yes or no. Let me try to prove it."

### Approach 2: k − 1 or k per group, one search per city (too slow)

#### What I say out loud

> "I ignore the directions and split the cities into groups that are tied together by requests. A group of k cities costs k − 1 flights if its requests have no directed cycle, and k if they have one. To find a cycle, I start at every city, follow the arrows, and see whether I come back."

#### Intuition

Two terms first. A **directed cycle** is a way along the arrows that comes back to its start. A group of cities that hangs together when you ignore the directions is called a **weakly connected component**.

**A group without a cycle.** Its cities can be put into a line, so that every request goes from left to right. Such a line is called a **[[a8-topological-sorting|topological order]]**. Then I build one flight from each city to the next one in the line. Whoever wants to go to the right can.

**A group with a cycle.** There is no such line: going around the cycle, you would have to go to the left at some point. But one big circle through all k cities fulfils everything, because everybody reaches everybody.

```text
no cycle: requests 1>2 1>3 2>3         cycle: requests 1>2 2>3 2>4 3>1 3>4

   line      1 --> 2 --> 3                circle    1 --> 2 --> 3 --> 4
                                                    ^                 |
                                                    +-----------------+
   3 cities, 2 flights                    4 cities, 4 flights
   the request 1>3 is free                the requests 2>4 and 3>4 are free
```

Notice that the circle for Example 1 is not the set of flights from the statement. It has 4 flights too. There are several best solutions, and I only need the number.

#### Algorithm

1. Store the requests twice: as arrows, and without a direction. Skip `a a`.
2. For each city that belongs to no group yet: collect its group with a search that ignores the directions.
3. For each city of the group: search along the arrows. If some city found this way has an arrow back to the start, the group has a cycle.
4. Add k or k − 1 to the answer.

#### Why it is correct

The constructions above show that the formula is **enough**. Now I show that **fewer flights are not possible**. I compare with any set of flights F that fulfils all requests. Draw F without directions. It falls into connected pieces.

1. **A request never leaves a piece.** If a reaches b, both are in the same piece of F. So each group of requests lies completely in one piece.
2. **A piece with K cities has at least K − 1 flights.** At the beginning, K cities are K separate parts. Each flight joins at most two parts.
3. **A piece that contains a cycle of requests has at least K flights.** The cities of this cycle can all reach each other, so F has a directed cycle as well. Suppose the piece had only K − 1 flights. Then each of them would have been needed to join two parts, as in step 2. But the flight that closes a cycle joins two cities that hang together already. So there must be at least one more.
4. **Joining groups in one piece saves nothing.** Let a piece contain j groups with the sizes k₁, …, kⱼ. The formula gives the sum of the sizes, minus 1 for each group without a cycle. If no group has a cycle, that is K − j, and the piece has at least K − 1 flights. If some group has a cycle, the formula gives at most K, and the piece has at least K flights. In both cases, F is not cheaper.

Cities without requests are groups with k = 1 and cost 0.

#### Dry run

Example 2.

| Group | Search from | Cities reached | One of them leads back? | Cost |
|---|---|---|---|---|
| {1, 2, 3} | 1 | 1, 2, 3 | no | |
| | 2 | 2, 3 | no | |
| | 3 | 3 | no | no cycle: 3 − 1 = 2 |
| {4, 5} | 4 | 4, 5 | yes, 5 | |
| | 5 | 5, 4 | yes, 4 | cycle: 2 |

2 + 2 = 4. It prints `4`.

#### Java code

```java title="Approach 2: k - 1 or k per group, one search per city (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        List<List<Integer>> next = new ArrayList<>();  // the requests as arrows
        List<List<Integer>> near = new ArrayList<>();  // the same without a direction
        for (int c = 0; c <= n; c++) {
            next.add(new ArrayList<>());
            near.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            if (a == b) continue;                      // no flight is needed for this
            next.get(a).add(b);
            near.get(a).add(b);
            near.get(b).add(a);
        }

        boolean[] grouped = new boolean[n + 1];
        int answer = 0;
        for (int c = 1; c <= n; c++) {
            if (grouped[c]) continue;
            List<Integer> group = visit(c, near, grouped);         // c and all cities tied to it
            boolean cycle = false;
            for (int city : group) cycle |= comesBack(city, next, n);
            answer += cycle ? group.size() : group.size() - 1;
        }
        System.out.println(answer);
    }

    /** Can we leave the city along the arrows and return to it? */
    static boolean comesBack(int city, List<List<Integer>> next, int n) {
        for (int c : visit(city, next, new boolean[n + 1])) {
            if (next.get(c).contains(city)) return true;           // c is reachable and leads back
        }
        return false;
    }

    /** All cities that can be reached from start, start included. */
    static List<Integer> visit(int start, List<List<Integer>> edges, boolean[] seen) {
        List<Integer> found = new ArrayList<>();
        found.add(start);
        seen[start] = true;
        for (int i = 0; i < found.size(); i++) {       // the list is also the queue
            for (int c : edges.get(found.get(i))) {
                if (seen[c]) continue;
                seen[c] = true;
                found.add(c);
            }
        }
        return found;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · (n + m)).** Finding the groups visits every city once. But the search for a cycle starts at each city, and each search can visit up to n cities and m arrows. For a chain of n cities, I counted 501,500 visits for n = 1,000 and 2,003,000 for n = 2,000. For n = 10^5 that would be about 5 · 10^9.

#### Space complexity

**O(n + m)** for the lists and one search at a time.

#### The bridge to the next approach

> "The formula is right, now I only have to compute it faster. In a chain, the search from city 1 sees all cities, the search from city 2 sees nearly all of them again, and each of them asks the same thing: is there a cycle here?
>
> I need one answer per group, not one per city. There is a linear method that finds out for all cities at once: remove cities that no arrow points to, again and again. What can't be removed is on a cycle or behind one. So a group has a cycle exactly if something of it is left over.
>
> And the groups? They ignore the direction, and I can build them while reading the requests: union-find."

### Approach 3: One topological sort for all groups, and union-find (recommended)

#### What I say out loud

> "While reading, I merge the two cities of each request with union-find and count the arrows that point to each city. Then I run a topological sort over the whole graph. Cities that are left over belong to groups with a cycle, so I mark the roots of these groups. The answer is n, minus one for each group that is not marked."

#### Intuition

Two tools look at the same requests, and each one answers one question:

- **Union-find** ignores the direction. It answers: which cities belong together? Every city points to a parent, and the city at the top of a group, the **root**, is the name of the group. [[cses-road-construction|Road Construction]] and the lesson [[a8-union-find|Union-Find]] explain it in full.
- **Kahn's algorithm** uses the direction. It answers: which cities can be put into a line? It takes out cities that no arrow points to. [[cses-course-schedule|Course Schedule]] is about it.

Can union-find alone find the cycle? No. `union` tells me when a request joins two cities of the same group. That is a circle in the drawing *without* directions. In Example 2, the request `2 3` is such a case, because 1–2–3 is a triangle. But there is no directed cycle.

The formula also gets simpler. Each group costs k, or k − 1. The sizes of all groups add up to n. So the total is **n minus the number of groups without a cycle**. I don't need the sizes for the answer.

```text
Example 2                      open = arrows that point to the city

city                    1   2   3   4   5
open at the start       0   1   2   1   1
take out 1              -   0   1   1   1     1>2 and 1>3 are gone
take out 2              -   -   0   1   1     2>3 is gone
take out 3              -   -   -   1   1
                                    left over: 4 and 5

groups                 {1, 2, 3}   {4, 5}
left over?              nothing     yes: cycle
answer                 5 cities - 1 group without a cycle = 4
```

#### Algorithm

1. Read the requests. Skip `a a`. For `a b`: store the arrow, add 1 to `open[b]`, and `union(a, b)`.
2. Put all cities with `open` = 0 into a queue. Take them out one by one, and lower `open` for the cities behind their arrows. If one becomes 0, add it to the queue.
3. For each city with `open` > 0: mark the root of its group.
4. Start with n. Subtract 1 for each root that is not marked. Print the result.

#### Why it is correct

The formula was proved in Approach 2. What is left is to show that a group is marked exactly if it has a directed cycle.

- **A cycle leads to a mark.** No city of a cycle can be the first one to be taken out, because the city before it in the cycle is still there. So all of them are left over, and the root is marked.
- **A mark comes from a cycle.** Take a city that is left over. An arrow from another left-over city points to it. Go backwards along such arrows. There are finitely many cities, so one comes up twice, and that is a cycle. All these cities are connected by requests, so the cycle is in the same group.

Left-over cities need not be on the cycle themselves. They may be behind it. For the mark this makes no difference.

**The 30-second version to say to the interviewer:**

> "Cities tied together by requests form a group. To connect k cities I need at least k − 1 flights. If the requests have no directed cycle, a topological order gives me a line with k − 1 flights that fulfils everything. If there is a cycle, the flights need a cycle too. A connected drawing with k − 1 edges has none, so I need k, and one big circle is enough. So the answer is n minus the number of groups without a cycle. Union-find gives the groups, and what a topological sort leaves over shows the cycles. All of that is linear in practice."

#### Dry run

Example 2. While reading:

| Request | `open` changes | Roots | Merged? |
|---|---|---|---|
| `1 2` | `open[2]` = 1 | 1 and 2 | yes, 2 goes below 1 |
| `1 3` | `open[3]` = 1 | 1 and 3 | yes, 3 goes below 1 |
| `2 3` | `open[3]` = 2 | 1 and 1 | no, one group already |
| `4 5` | `open[5]` = 1 | 4 and 5 | yes, 5 goes below 4 |
| `5 4` | `open[4]` = 1 | 4 and 4 | no |

The topological sort:

| Taken out | What changes | Queue so far | `open` of 1 … 5 |
|---|---|---|---|
| start | only city 1 has 0 | 1 | 0, 1, 2, 1, 1 |
| 1 | `open[2]` → 0, add 2; `open[3]` → 1 | 1, 2 | 0, 0, 1, 1, 1 |
| 2 | `open[3]` → 0, add 3 | 1, 2, 3 | 0, 0, 0, 1, 1 |
| 3 | no arrows | 1, 2, 3 | 0, 0, 0, 1, 1 |

Left over are 4 and 5. Both have the root 4, so `cycle[4]` is true. The roots are 1 and 4. Root 1 is not marked, so the answer is 5 − 1 = 4. It prints `4`.

#### Java code

```java title="Approach 3: one topological sort and union-find (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;
    static int[] size;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        parent = new int[n + 1];
        size = new int[n + 1];
        List<List<Integer>> next = new ArrayList<>();
        for (int c = 0; c <= n; c++) {
            parent[c] = c;
            size[c] = 1;
            next.add(new ArrayList<>());
        }
        int[] open = new int[n + 1];                   // arrows that point to a city
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            if (a == b) continue;                      // no flight is needed for this
            next.get(a).add(b);
            open[b]++;
            union(a, b);                               // the group ignores the direction
        }

        int[] queue = new int[n];
        int removed = 0;                               // cities that are in the queue or have left it
        for (int c = 1; c <= n; c++) if (open[c] == 0) queue[removed++] = c;
        for (int i = 0; i < removed; i++) {
            for (int c : next.get(queue[i])) if (--open[c] == 0) queue[removed++] = c;
        }

        boolean[] cycle = new boolean[n + 1];          // cycle[root]: this group contains a cycle
        for (int c = 1; c <= n; c++) if (open[c] > 0) cycle[find(c)] = true;
        int answer = n;                                // one flight per city ...
        for (int c = 1; c <= n; c++) {
            if (parent[c] == c && !cycle[c]) answer--; // ... minus one for every group without a cycle
        }
        System.out.println(answer);
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;                          // one group already, or a == b
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((n + m) · α(n)).** Each request causes one `union` and one list entry. In the sort, each city enters the queue at most once, and each arrow is used at most once. The last two loops visit each city once. α is the inverse Ackermann function, at most 4 in practice. For the largest input that is around a million steps, far below the rough 10^8 per second. Reading the input costs the most.

#### Space complexity

**O(n + m)**: lists with m entries and a few arrays with n + 1 entries. There is no recursion, so a chain of 100,000 cities is no problem.

## 5. Comparison table

n = cities, m = requests. α is the inverse Ackermann function. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every set of flights | O(2^(n(n − 1)) · (n³ + m)) | the same | O(n² + m) |
| 2. One search per city | O(n · (n + m)) | O(n · (n + m)), about 5 · 10^9 for a chain | O(n + m) |
| 3. Topological sort and union-find | O((n + m) · α(n)) | O((n + m) · α(n)) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every set of flights | Needs no insight and no proof | Ends at five cities | To find the rule, and to test the others |
| 2. One search per city | Shows the formula with basic tools | Asks the same question from every city | As a step in the explanation |
| 3. Topological sort and union-find | Practically linear, no recursion | Two tools that must not be mixed up | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, together with the proof of the formula. Without the proof it looks like a guess.

**Is it optimal?** Up to the factor α(n), yes. In the worst case a correct program must read essentially every request, because a single one can close a cycle. So Ω(m) is a lower bound.

**When another one is better in practice:** the groups can also be found with a search over the requests without direction. That is strictly linear, but it needs a second set of lists. Both are fine.

**Where to stop:** when both bounds are proved. The code can't be made much shorter.

## 7. Interview script: code it and test it

### What I say while coding

> "I skip `a == b` before anything else. Otherwise `open[a]` could never become 0, and the city would look like a cycle."

> "`next` and `open` use the direction. `union` doesn't. I write the three lines next to each other, so that I can check them."

> "The queue is a plain array. `removed` counts how many cities have entered it."

> "I mark `cycle[find(c)]`, not `cycle[c]`. The information belongs to the group, and a left-over city need not be the root."

> "I start with n and subtract 1 for each root without a mark. A city without requests is its own root and is not marked. It adds 1 and subtracts 1, so it costs nothing."

### Testing out loud

**Example 1 (normal case):** `open` is 1, 1, 1, 2. No city has 0, so all four are left over. One group, marked. 4 − 0 = 4. Correct.

**Example 2:** see the dry run. 5 − 1 = 4. Correct.

**One city:** `1 1` / `1 1`. The request is skipped. City 1 is a root without a mark. 1 − 1 = 0. Correct under my assumption.

**A request to itself next to a normal one:** `3 2` / `2 2` / `1 2`. `2 2` is skipped. The groups are {1, 2} and {3}, no marks. 3 − 2 = 1. Correct.

**Two cities in both directions:** both have `open` = 1, so nothing is taken out. One marked group. 2 − 0 = 2. Correct.

**Two ways to the same city:** `4 4` / `1 2` / `1 3` / `2 4` / `3 4`. All four cities are taken out: 1, 2, 3, 4. One group without a mark. 4 − 1 = 3. Correct, for example with the line 1 → 2 → 3 → 4.

**Two separate groups:** `4 2`. 4 − 2 = 2. Correct.

**Cities without a request:** `5 1` / `2 4`. The groups are {1}, {2, 4}, {3}, {5}. 5 − 4 = 1. Correct.

**A cycle in the middle of a chain:** `4 4` / `1 2` / `2 3` / `3 2` / `3 4`. 1 is taken out, and 2, 3, 4 are left over. City 4 is only behind the cycle. The root is 1, and it is marked. 4 − 0 = 4. Correct.

**Official tests:** Approaches 2 and 3 give the right answers for all 12 CSES tests stored with this site. Approach 1 can do the 9 tests with at most 5 cities. I also compared all three with a table of the true minimum for every possible set of requests between 2, 3 and 4 cities. That is a strong check of the formula.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Routes, not flights; any flight allowed; one-way; `a a` |
| Small cases | 7 min | Line, diamond, two directions; find the rule |
| Proof | 8 min | k − 1 is needed, a cycle needs k, both constructions |
| Code | 10 min | Arrows, counts, union-find, sort, marks |
| Trace | 5 min | Example 2 and the diamond |
| Challenges and follow-ups | 11 min | Joining groups, printing the flights, two-way flights |

**Where the time should go:** into small cases and the proof. Nobody is surprised by the code. The interviewer wants to see how you get from pictures to a rule, and how you make sure of it.

**If you get stuck:**

1. Draw two, three and four cities, and count the flights. Write the numbers into a small table: cities, requests, flights.
2. Ask what the smallest number of flights is that connects k cities at all, without any direction. That is half of the answer.
3. If you have the rule but no proof, say so, and give the argument for the constructions first. They are easier than the lower bound.

## 9. Interviewer challenges

### About the proof

#### Could it be cheaper to connect two groups, so that they share flights?

**What they are testing:** whether your lower bound covers all solutions, or only the ones you thought of.

**How to reason:** count the cost of one joined piece and compare it with the separate groups.

**What I say:** "No. Say the groups have k₁ and k₂ cities. A joined piece has k₁ + k₂ cities, so it needs at least k₁ + k₂ − 1 flights. Apart, two groups without cycles cost k₁ + k₂ − 2, which is one less. If one of them has a cycle, the piece needs at least k₁ + k₂, and apart they cost k₁ + k₂ − 1. If both have cycles, it's the same. So joining is never better."

**Nuance:** if both have cycles, one circle through all cities is equally good. So the best solution is not unique, but the number is.

#### Why does a cycle need the k-th flight? Maybe a clever choice avoids it.

**What they are testing:** the lower bound for the case with a cycle.

**How to reason:** ask what the flights must contain if a reaches b and b reaches a.

**What I say:** "On a cycle of requests, all cities must reach each other. So there is a route from a to b and one back. Together they form a round trip of flights. Now build up the group flight by flight. To connect k cities, k − 1 flights must each join two separate parts. The flight that closes the round trip joins two cities that are connected already. So it's an extra one."

**Nuance:** this also works for the shortest round trip, a → b and b → a. Without directions, these are two edges between the same two cities, and the second one joins nothing new.

#### Isn't one circle through the whole group wasteful, if only two cities are on the cycle?

**What they are testing:** whether you trust your own formula.

**How to reason:** take the chain 1, 2, 3, 4 with a cycle between 2 and 3. Build the solution that looks natural.

**What I say:** "The natural flights are 1 → 2, 2 → 3, 3 → 2 and 3 → 4. That's four. The circle through four cities has four as well. The first city in a group is free, and each other city needs one flight. The cycle costs one more, once, and it doesn't matter how long it is. Even several separate cycles in one group cost only one extra flight."

**Nuance:** the natural solution can become more expensive than the circle. If a group has two separate cycles of requests, following the requests closes two cycles and costs k + 1. The circle still costs k.

### About the code

#### Why do you need Kahn's algorithm? Union-find already tells you when a request closes a circle.

**What they are testing:** the difference between directed and undirected cycles.

**How to reason:** find a picture that has a circle without directions, but no way around along the arrows.

**What I say:** "Union-find forgets the direction. The diamond, 1 to 2, 1 to 3, 2 to 4, 3 to 4, closes a circle in the drawing. But no arrow leads back to 1, so 3 flights are enough. With union-find as the test, I'd print 4. I tried it. In Example 2 it gives 5 instead of 4."

**Nuance:** in the other direction it is safe: if union-find never finds a closed circle in a group, there is no directed cycle either. So it can say 'surely no cycle', but not 'surely a cycle'.

## 10. Follow-up questions the interviewer might ask

**"Print the flights, too."**
The order in which Kahn's algorithm takes out the cities is a topological order. For each group without a mark, connect its cities in this order. For a marked group, connect them in any order and close the circle. Remember the last city seen per root, so one pass is enough. O((n + m) · α(n)) time, O(n + m) space.

**"What if flights go in both directions?"**
Then a cycle costs nothing extra: k − 1 flights connect the group, and everybody reaches everybody. The answer is n minus the number of groups. Union-find alone is enough: O((n + m) · α(n)) time, O(n) space.

**"You may only build flights that were requested."**
That is a different problem. Without cycles there is one best answer: remove every request that is fulfilled by a longer route. This is called the transitive reduction. A direct way computes reachability with bitsets, as in [[cses-reachable-nodes|Reachable Nodes]], in O(n · m / 64) time and O(n² / 64) words of space. With cycles it becomes hard: a strongly connected group with k cities needs only k flights exactly if there is a round trip through all cities, and this question is NP-complete.

**"Requests arrive one by one, and you print the number after each one."**
Union-find handles the groups, and a marked group stays marked. The hard part is to notice the first cycle. The easy way: if a and b are in the same unmarked group, search along the arrows from b for a. O(n + m) per request in the worst case, O(n + m) space. If a and b are in different groups, the new request cannot close a cycle, and the merged group is marked if one of the two was marked.

**"Every flight has a price that depends on the two cities."**
Then the shape matters, not only the number. The formula is of no use, and finding the cheapest set is a hard optimization problem. Already the cheapest circle through all cities of a group with a cycle resembles the travelling salesman problem.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting requests.** The number of requests plays no role. Example 1 has 5 requests and needs 4 flights. Example 2 needs 4 as well.
- **Treating an undirected circle as a cycle.** The diamond then costs 4 instead of 3 (verified).
- **Asking once for the whole map whether there is a cycle.** Each group must be judged alone. If one cycle marks everything, Example 2 gives 5 instead of 4 (verified).
- **Proving only one half.** "A line is enough" doesn't show that fewer flights are impossible. The interviewer will ask for the other half.

### Implementation mistakes

> [!MISTAKE] Marking the city instead of its group
> With `cycle[c] = true` instead of `cycle[find(c)] = true`, the chain with a cycle in the middle, `1 2`, `2 3`, `3 2`, `3 4`, gives 3 instead of 4. The root is city 1. It is not on the cycle, so it never gets a mark. Both examples still give the right answer (all verified).

- **Not skipping `a a`.** The city then waits for itself and is never taken out. `3 2` / `2 2` / `1 2` gives 2 instead of 1 (verified).
- **Starting the answer with m instead of n.** `5 1` / `2 4` gives −3 (verified).
- **Recursion.** A depth-first search that calls itself can be nested 10^5 deep in a chain. This can end in a `StackOverflowError`.

## 12. Pattern recognition

**The pattern:** find out how much each connected group costs, prove a lower bound from "connected needs k − 1", and look for the one property that costs extra.

**Signals in the problem statement:**

- "The minimum number of connections so that …", with free choice of the connections.
- Only the number is asked for. That hints at a formula.
- Routes with a direction, so directed cycles are special.
- n around 10^5, so nothing can be tried out.

**Related problems in this list:**

- [[cses-building-roads|Building Roads]]: the same lower bound without directions, c − 1 roads for c components.
- [[cses-course-schedule|Course Schedule]]: Kahn's algorithm and the left-over cities.
- [[cses-round-trip-ii|Round Trip II]]: find a directed cycle and print it.
- [[cses-road-construction|Road Construction]]: union-find in full.
- [[cses-new-flight-routes|New Flight Routes]]: add as few flights as possible, so that everybody reaches everybody.

**Takeaway:** if you can build anything, ask what every solution must have. Then find a shape that has nothing more.

## 13. 60-second revision card

**Key insight:** a group of k cities tied together by requests costs k − 1 flights (a line in topological order), or k if its requests contain a directed cycle (one circle). So the answer is n minus the number of groups without a cycle.

**Invariant:** in the topological sort, `open[c]` is the number of arrows to c from cities that have not been taken out.

**Complexity:** O((n + m) · α(n)) time, O(n + m) space.

**Code skeleton:**

```java title="Flight Route Requests"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static int[] parent, size;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        parent = new int[n + 1];
        size = new int[n + 1];
        List<List<Integer>> next = new ArrayList<>();
        for (int c = 0; c <= n; c++) {
            parent[c] = c;
            size[c] = 1;
            next.add(new ArrayList<>());
        }
        int[] open = new int[n + 1];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            if (a == b) continue;
            next.get(a).add(b);
            open[b]++;
            union(a, b);
        }
        int[] queue = new int[n];
        int removed = 0;
        for (int c = 1; c <= n; c++) if (open[c] == 0) queue[removed++] = c;
        for (int i = 0; i < removed; i++) {
            for (int c : next.get(queue[i])) if (--open[c] == 0) queue[removed++] = c;
        }
        boolean[] cycle = new boolean[n + 1];
        for (int c = 1; c <= n; c++) if (open[c] > 0) cycle[find(c)] = true;
        int answer = n;
        for (int c = 1; c <= n; c++) if (parent[c] == c && !cycle[c]) answer--;
        System.out.println(answer);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }

    static void union(int a, int b) {
        a = find(a);
        b = find(b);
        if (a == b) return;
        if (size[a] < size[b]) { int t = a; a = b; b = t; }
        parent[b] = a;
        size[a] += size[b];
    }
}
```

**Main traps:**

- Union-find ignores directions. It finds groups, not directed cycles.
- Mark the root of the group, not the left-over city.
- Skip requests from a city to itself.
- Start with n, not with m.
- Judge each group alone.

**What to say in one breath:** "Cities tied together by requests form a group. k cities need at least k − 1 flights, and a line in topological order reaches that. A directed cycle forces one more, and a circle through all k cities is enough then. So I count the groups whose cities can all be removed by a topological sort, and subtract this number from n."
