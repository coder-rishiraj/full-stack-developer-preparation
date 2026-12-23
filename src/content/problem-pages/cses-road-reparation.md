---
problemId: cses-road-reparation
title: Road Reparation
source: cses
sourceUrl: https://cses.fi/problemset/task/1675
difficulty: easy
patterns: [graphs, minimum-spanning-tree, greedy, union-find]
relatedLessons: [a8-mst-kruskal, a8-union-find, a7-priority-queues, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n cities and m broken roads. Each road joins two cities, works in both directions once it is repaired, and has a repair cost. Choose the roads to repair so that every city can reach every other city, possibly through other cities. Print the smallest possible total cost. If even repairing all roads does not connect everything, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: 5 cities and the roads `1 2 3`, `2 3 5`, `2 4 2`, `3 4 8`, `5 1 7`, `5 4 4` (two cities, then the cost).
- Output: `14`.
- Why: the roads 2–4, 1–2, 4–5 and 2–3 connect all cities and cost 2 + 3 + 4 + 5 = 14. The expensive roads 5–1 and 3–4 are not needed.

**Example 2** (an extra example)

- Input: 5 cities and the roads `1 2 1`, `2 3 2`, `1 3 2`, `3 4 5`, `4 5 3`, `2 5 5`.
- Output: `11`.
- Why: 1–2, 4–5, one of the two roads with cost 2, and one of the two roads with cost 5: 1 + 3 + 2 + 5 = 11. There are four ways to do it, and all cost the same.

**Example 3** (an extra example)

- Input: 4 cities and the roads `1 2 4`, `3 4 6`.
- Output: `IMPOSSIBLE`.
- Why: no road leads from the pair {1, 2} to the pair {3, 4}.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- The cities have the numbers 1 to n, and every cost is between 1 and 10^9.
- Every road is between two different cities, and there is at most one road between two cities.
- Time limit: 1 second (memory limit 128 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Many people guess the right method quickly. Saying why it can't go wrong is the real exercise.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw the map of Example 2 and find all four best solutions by hand.
3. Count the repaired roads in each of them. Is it always the same number?
4. Say a method for choosing the roads. Then try to break it with a map in which several roads cost the same.
5. Work out the largest possible answer before you choose a variable type.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose your repaired roads contain a ring. Can you save money? And look at the cheapest road of the whole map: can there be a reason to leave it broken?

> [!HINT] Hint 2: the kind of tool you need
> Go through the roads from the cheapest to the most expensive. For each road there is one question: are its two cities connected already? You need a structure that answers this quickly while groups of cities grow together.

> [!HINT] Hint 3: almost the whole plan
> Sort the roads by cost. Keep the groups in a union-find structure. If the ends of a road are in different groups, repair it, add its cost and join the groups. Otherwise skip it. If you repaired n − 1 roads at the end, print the total, else `IMPOSSIBLE`.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `14`, `11` and `IMPOSSIBLE` for the three examples
- [ ] I can say why a skipped road is never missed later
- [ ] My argument still works when many roads have the same cost
- [ ] The total has a type that can hold almost 10^14
- [ ] I can name a map with m ≥ n − 1 that is still impossible

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose some roads, and afterwards every city must reach every other one. A route may pass through other cities?

**Interviewer:** Yes, any route is fine. It may even be long.

**Me:** So I pay for the repair once, and the length of the routes costs nothing. Then this is not a shortest path problem. What should I print, the roads or only the cost?

**Interviewer:** Only the total cost.

**Me:** Good, then it doesn't matter if several choices are equally cheap. Let me draw my example.

```mermaid title="Example 2: the numbers at the roads are the costs, one best choice is thick"
flowchart LR
    C1(("1")) ===|"1"| C2(("2"))
    C2 ===|"2"| C3(("3"))
    C1 ---|"2"| C3
    C3 ===|"5"| C4(("4"))
    C4 ===|"3"| C5(("5"))
    C2 ---|"5"| C5
```

**Me:** If I repair 1–2, 2–3 and 1–3, I have a ring. I can drop any road of the ring, and the three cities are still connected over the other two. Every road costs at least 1, so a best solution has no ring.

**Interviewer:** How many roads does it have then?

**Me:** I start with n separate groups of cities. A road that closes no ring joins two groups into one. To get from n groups to one, I need exactly n − 1 roads. Here that's four.

**Interviewer:** And if the map can't be connected?

**Me:** Then I never reach n − 1. That gives me the test for `IMPOSSIBLE`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | One search over the map per road would be up to 2 · 10^10 steps. Sorting all roads is fine. |
| 1 ≤ cost ≤ 10^9 | The total can be 99,999 · 10^9, almost 10^14. An `int` ends near 2.1 · 10^9, so I need a `long`. |
| Costs are positive | A ring always wastes money, so the answer has n − 1 roads. |
| Two different cities per road, at most one road between them | No special road types. My code would survive both anyway. |
| `IMPOSSIBLE` if there is no solution | The map may fall apart. I must count the roads that I repair. |
| Time limit 1 s, memory 128 MB | Up to 600,000 numbers to read, so I use buffered input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the total is printed | With equal costs, any best choice will do. |
| The routes may be long | Only the sum of the chosen roads counts, not the distances. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Different roads may have the same cost | The statement doesn't exclude it. My proof has to cover it. |
| One city alone counts as connected, with cost 0 | n = 1 is within the limits, but no legal road exists then, so it can't come together with m ≥ 1. My code prints 0 for it. |

### Edge cases I will keep in mind

- Two separate pairs: `4 2` with `1 2 4`, `3 4 6`.
- Enough roads, but one city is left out: `4 3` with `1 2 1`, `2 3 1`, `1 3 1`.
- One road with the highest cost: `2 1` with `2 1 1000000000`.
- All costs are equal: `4 5` with `1 2 7`, `2 3 7`, `3 4 7`, `4 1 7`, `1 3 7`.
- A total above the `int` range: `4 3` with three roads that cost 10^9 each.
- One city and no road, as a safety check.

## 4. Think out loud: from first idea to best solution

First the words. A set of roads that connects all cities and has no ring is called a **spanning tree**: a tree, because there is exactly one way between any two cities, and spanning, because it reaches all of them. The one with the smallest total cost is a **minimum spanning tree**, short MST. "A" and not "the", because Example 2 has four of them. The lesson is [[a8-mst-kruskal|Minimum Spanning Trees]].

> "So I need n − 1 roads without a ring, as cheap as possible. I could try all selections. That's correct but hopeless. Then I'd build the tree from the cheapest road upwards, and I have to prove that this is right. After that, the only slow part is the question whether two cities are connected."

### Approach 1: Try every selection of n − 1 roads (too slow)

#### What I say out loud

> "The definition gives me an algorithm. I go through all selections of n − 1 roads. If a selection connects all cities, I add up its costs, and I keep the smallest sum."

#### Intuition

A selection of roads is a row of yes/no decisions, one for each road. I can store it as the bits of a number: bit i is 1 if road i is repaired. Counting from 0 to 2^m − 1 gives every selection once.

Only the selections with exactly n − 1 roads are interesting. If such a selection connects everything, it has no ring. With a ring, one of the roads would join nothing, and n − 2 useful roads can't bring n groups down to one.

#### Algorithm

1. For each number from 0 to 2^m − 1, skip it unless it has n − 1 one-bits.
2. Give every city its own name. For each selected road, rename one group, so that both ends share a name.
3. If one group is left, add up the costs and compare with the best total.
4. If no selection worked, print `IMPOSSIBLE`.

#### Why it is correct

It is correct by inspection, since it checks every candidate. A best solution has no ring and connects everything, so it has n − 1 roads, and it is one of the selections.

#### Dry run

Example 2. There are 15 ways to choose 4 of the 6 roads. Here are some of them, in the order in which the program meets them.

| Selection | Connected? | Total | Best so far |
|---|---|---|---|
| 1–2, 2–3, 1–3, 3–4 | no, city 5 is missing | | none |
| 1–2, 2–3, 1–3, 4–5 | no, {1, 2, 3} and {4, 5} | | none |
| 1–2, 2–3, 3–4, 4–5 | yes | 11 | 11 |
| 1–2, 1–3, 3–4, 4–5 | yes | 11 | 11 |
| 2–3, 1–3, 3–4, 4–5 | yes | 12 | 11 |
| … nine more … | | 11 to 14 | 11 |
| 1–3, 3–4, 4–5, 2–5 | yes | 15 | 11 |

11 of the 15 selections connect the map, and four of them cost 11.

#### Java code

```java title="Approach 1: try every selection of n − 1 roads (only for small maps)"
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
        int[] a = new int[m], b = new int[m], cost = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            cost[i] = nextInt();
        }
        long best = tryAllSelections(n, a, b, cost);
        System.out.println(best == Long.MAX_VALUE ? "IMPOSSIBLE" : String.valueOf(best));
    }

    /** Bit i of "chosen" says whether road i is repaired. Works for at most 30 roads. */
    static long tryAllSelections(int n, int[] a, int[] b, int[] cost) {
        long best = Long.MAX_VALUE;
        for (int chosen = 0; chosen < 1 << a.length; chosen++) {
            if (Integer.bitCount(chosen) != n - 1) continue;
            if (!connectsAll(n, a, b, chosen)) continue;
            long total = 0;
            for (int i = 0; i < a.length; i++) {
                if ((chosen >> i & 1) == 1) total += cost[i];
            }
            best = Math.min(best, total);
        }
        return best;
    }

    /** Gives every group of cities one name and counts how often two groups become one. */
    static boolean connectsAll(int n, int[] a, int[] b, int chosen) {
        int[] name = new int[n + 1];
        for (int city = 1; city <= n; city++) name[city] = city;
        int groups = n;
        for (int i = 0; i < a.length; i++) {
            if ((chosen >> i & 1) == 0 || name[a[i]] == name[b[i]]) continue;
            int oldName = name[b[i]], newName = name[a[i]];
            for (int city = 1; city <= n; city++) {
                if (name[city] == oldName) name[city] = newName;
            }
            groups--;
        }
        return groups == 1;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(2^m · m · n)**, where n is the number of cities and m the number of roads. There are 2^m numbers. Testing one selection of n − 1 roads means up to n − 1 renamings with n steps each, and a look at all m bits. The bit count filters many numbers out, but the loop still runs over all of them.

With 20 roads that is about a million numbers, which works. With 40 roads it is a trillion. The limit is 200,000 roads.

#### Space complexity

**O(n + m)** for the names and the list of roads.

#### The bridge to the next approach

> "Look at the first two selections. Both contain the ring 1–2–3. Every selection that contains this ring is lost from the start, and I still test them one by one. So I'd rather build the selection road by road and never close a ring. In which order do I offer the roads? If a ring closes, I want its last road to be the most expensive one, because that's the road I throw away. So: cheapest first."

### Approach 2: Cheapest road first, search for a ring each time (too slow)

#### What I say out loud

> "I sort the roads by cost. I take each road, unless its two cities are connected already by the roads that I've taken. To check that, I run a breadth-first search over the repaired roads. I never take a decision back. That's a greedy method, so I owe you a proof."

#### Intuition

A **greedy** method takes the choice that looks best now, and never changes it. Often that goes wrong. Here it works, because of what "cheapest first" means for a group of cities.

Look at a group that is connected so far. It must be connected to the rest at some point, over one of the roads that leave it. The first such road in sorted order is the cheapest exit of the group. No other exit is cheaper, so there is no reason to wait for another one.

And if both ends are in the same group, the road would close a ring of roads that are all at most as expensive as itself. So it is the one to leave out.

#### Algorithm

1. Sort the roads by cost.
2. For each road a–b, search from a over the repaired roads.
   - If b is found, skip the road.
   - Otherwise repair it, add its cost, and count it.
3. If n − 1 roads were repaired, print the total. Otherwise print `IMPOSSIBLE`.

#### Why it is correct

I need one term. A **cut** divides the cities into two sides, A and the rest. A road **crosses** the cut if it has one end on each side.

**Claim:** at every moment, some minimum spanning tree contains all roads that I have repaired so far.

At the start I have no roads, so every MST will do. Now suppose the claim holds with the tree T, and I repair the road e between a and b.

1. Let A be all cities that a can reach over my repaired roads. The city b is not in A, otherwise I would have skipped e. So e crosses the cut between A and the rest. None of my repaired roads crosses it, by the choice of A.
2. **e is a cheapest road across this cut.** Could a road that came before e in the order cross it? No. If I repaired it, both ends are in one group. If I skipped it, both ends were in one group already. So all roads across the cut come at e or later, and they cost at least as much as e.
3. If T contains e, the claim still holds with T.
4. If not, add e to T. A tree has exactly one way from a to b, and together with e it forms a ring. This ring leaves A over e, so it must come back into A over another road f. The road f crosses the cut, so cost(f) ≥ cost(e). Remove f. A ring without one of its roads still connects its cities, so I have a spanning tree again, and it costs at most as much as T. It is an MST, too. It contains e, and it still contains my older roads, because f crosses the cut and none of them does.

**What about equal costs?** Step 4 uses only "at least as much". If f costs the same as e, the swap changes the tree but not the total. Example 2 shows it. I have repaired 1–2, and now comes 2–3 with cost 2:

```text
my group A = {1, 2}            the rest = {3, 4, 5}

T = 1-2, 1-3, 3-4, 4-5         costs 1 + 2 + 5 + 3 = 11, without 2-3
add  e = 2-3 (cost 2)          ring 1 - 2 - 3 - 1
back into A over f = 1-3       cost 2
T' = 1-2, 2-3, 3-4, 4-5        costs 11 again, and contains 2-3
```

Notice that T was a perfect solution without my road. I did not need T to be wrong. I only needed a solution of the same cost that agrees with my choices.

**Skipping is right as well.** The ends of a skipped road are connected by my repaired roads. The MST of the claim contains those roads. With the skipped road, it would have a ring.

**The end.** If the map is connected, I finish with n − 1 roads: as long as there are two groups, some road leads out of a group, and the first one in the order was repaired. The MST of the claim has n − 1 roads as well and contains mine, so it is my tree. If the map is not connected, I can't reach n − 1 roads.

#### Dry run

Example 2, sorted: 1–2 (1), 2–3 (2), 1–3 (2), 4–5 (3), 3–4 (5), 2–5 (5).

| Road, cost | Cities visited by the search | Decision | Groups afterwards | Total |
|---|---|---|---|---|
| 1–2, 1 | 1 | repair | {1, 2} {3} {4} {5} | 1 |
| 2–3, 2 | 2, 1 | repair | {1, 2, 3} {4} {5} | 3 |
| 1–3, 2 | 1, 2, 3: found | skip | {1, 2, 3} {4} {5} | 3 |
| 4–5, 3 | 4 | repair | {1, 2, 3} {4, 5} | 6 |
| 3–4, 5 | 3, 2, 1 | repair | {1, 2, 3, 4, 5} | 11 |
| 2–5, 5 | 2, 1, 3, 4, 5: found | skip | {1, 2, 3, 4, 5} | 11 |

Four roads are repaired, and n − 1 = 4. The program prints `11`.

#### Java code

```java title="Approach 2: cheapest road first, search for a ring each time (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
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
        int[][] roads = new int[m][];
        for (int i = 0; i < m; i++) roads[i] = new int[] {nextInt(), nextInt(), nextInt()};
        Arrays.sort(roads, (x, y) -> Integer.compare(x[2], y[2]));   // cheapest first

        List<List<Integer>> repaired = new ArrayList<>();            // neighbours over repaired roads
        for (int city = 0; city <= n; city++) repaired.add(new ArrayList<>());
        long total = 0;
        int taken = 0;
        for (int[] road : roads) {
            if (searchFinds(repaired, road[0], road[1])) continue;   // already connected
            repaired.get(road[0]).add(road[1]);
            repaired.get(road[1]).add(road[0]);
            total += road[2];
            taken++;
        }
        System.out.println(taken == n - 1 ? String.valueOf(total) : "IMPOSSIBLE");
    }

    /** Breadth-first search over the repaired roads. */
    static boolean searchFinds(List<List<Integer>> repaired, int from, int to) {
        boolean[] seen = new boolean[repaired.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[from] = true;
        queue.add(from);
        while (!queue.isEmpty()) {
            int city = queue.remove();
            if (city == to) return true;
            for (int next : repaired.get(city)) {
                if (!seen[next]) {
                    seen[next] = true;
                    queue.add(next);
                }
            }
        }
        return false;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m + m · n)**. Sorting takes O(m log m). Then there is one search per road. The repaired roads never contain a ring, so there are fewer than n of them, and one search visits at most n cities.

For the largest input, that is up to 2 · 10^5 · 10^5 = 2 · 10^10 visits. By the rough guide of 10^8 simple steps per second, it takes about 200 seconds. On a random map with 2,000 cities and 4,000 roads I counted 2,556,928 visits.

#### Space complexity

**O(n + m)**: the roads, the neighbour lists, the marks and the queue.

#### The bridge to the next approach

> "The choice of the roads is final. What costs time is the question 'are a and b connected?'. For the road 2–5, the search walked through all five cities and gave me one bit: yes. And it forgot everything else. The groups only ever grow together, two at a time. That is exactly what union-find is made for."

### Approach 3: Kruskal's algorithm, with union-find (recommended)

#### What I say out loud

> "I keep the order and the rule, and I replace the search. Every group of connected cities has a representative. Two cities are connected if they have the same representative. When I repair a road, I join the two groups. This is Kruskal's algorithm."

#### Intuition

**Union-find** in short: every city points to a parent, and following the parents leads to the root of its group. `find(x)` returns this root. To join two groups, the root of the smaller one gets the other root as its parent, so no way to a root is longer than log₂ n steps. Each `find` also shortens the way that it walks. [[cses-road-construction|Road Construction]] builds this structure step by step and proves the bound. The lesson is [[a8-union-find|Union-Find]].

The arrows of union-find are not roads. They only record who belongs together. Here are the groups of Example 2:

```text
after 1-2 (cost 1)     {1, 2}  {3}  {4}  {5}
after 2-3 (cost 2)     {1, 2, 3}  {4}  {5}
      1-3 (cost 2)     1 and 3 have the same root: skip
after 4-5 (cost 3)     {1, 2, 3}  {4, 5}
after 3-4 (cost 5)     {1, 2, 3, 4, 5}      4 roads = n - 1: done
```

Notice the third road. Its cost is as low as that of 2–3, and it is still useless, because the cheaper decisions already connected its ends.

#### Algorithm

1. Read the roads and sort them by cost.
2. Every city is its own group.
3. For each road in this order, until n − 1 roads are repaired:
   - find the roots of both ends;
   - if they are equal, skip the road;
   - otherwise join the groups, add the cost, and count the road.
4. Print the total if n − 1 roads were repaired, otherwise `IMPOSSIBLE`.

#### Why it is correct

The proof of Approach 2 covers the choices. I only have to check that the new test gives the same answers as the search. Two cities have the same root exactly when they are connected by repaired roads: this holds at the start, when each city is alone, and each repair joins exactly the two groups that it connects.

Stopping after n − 1 roads is safe. Then all cities are in one group, and every later road would be skipped.

**Invariant:** the groups are the parts that are connected by repaired roads, and some MST contains all repaired roads.

**The 30-second version to say to the interviewer:**

> "Take the moment when I repair a road from a to b. Look at the group of a. No earlier road leaves this group, otherwise it would have been repaired and the group would be larger. So this road is a cheapest exit. Any best tree must leave the group somewhere. If it uses another exit on the way from a to b, I can swap it for mine, and the tree doesn't get more expensive. So my choices always fit into some best tree. With equal costs, the swap costs nothing, and the argument stays the same."

#### Dry run

Example 2.

| Road, cost | Roots | What happens | parent of 1 … 5 | Total | Repaired |
|---|---|---|---|---|---|
| start | | | 1 2 3 4 5 | 0 | 0 |
| 1–2, 1 | 1, 2 | 2 goes below 1 | 1 1 3 4 5 | 1 | 1 |
| 2–3, 2 | 1, 3 | 3 goes below 1 | 1 1 1 4 5 | 3 | 2 |
| 1–3, 2 | 1, 1 | same root: skip | 1 1 1 4 5 | 3 | 2 |
| 4–5, 3 | 4, 5 | 5 goes below 4 | 1 1 1 4 4 | 6 | 3 |
| 3–4, 5 | 1, 4 | sizes 3 and 2: 4 goes below 1 | 1 1 1 1 4 | 11 | 4 |

Four roads are repaired, so the loop ends. The road 2–5 is not looked at any more.

#### Java code

I sort numbers instead of objects. Each number contains the cost in its high bits and the road number in its low 18 bits (2^18 = 262,144 > 200,000). Sorting these numbers sorts by cost.

```java title="Approach 3: Kruskal's algorithm, with union-find (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;                               // parent[root] == root

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m];
        long[] order = new long[m];                    // cost in the high bits, road number in the low 18
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            order[i] = (long) nextInt() << 18 | i;
        }
        Arrays.sort(order);                            // cheapest road first

        parent = new int[n + 1];
        int[] size = new int[n + 1];
        for (int city = 1; city <= n; city++) {
            parent[city] = city;
            size[city] = 1;
        }
        long total = 0;
        int taken = 0;
        for (int k = 0; k < m && taken < n - 1; k++) {
            int road = (int) (order[k] & (1 << 18) - 1);
            int x = find(a[road]), y = find(b[road]);
            if (x == y) continue;                      // the ends are connected: a ring, skip it
            if (size[x] < size[y]) {
                int t = x;
                x = y;
                y = t;
            }
            parent[y] = x;                             // the smaller tree goes below the larger one
            size[x] += size[y];
            total += order[k] >> 18;
            taken++;
        }
        System.out.println(taken == n - 1 ? String.valueOf(total) : "IMPOSSIBLE");
    }

    /** The root of the group that contains city. Shortens the path on the way up. */
    static int find(int city) {
        while (parent[city] != city) {
            parent[city] = parent[parent[city]];
            city = parent[city];
        }
        return city;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m)**. The sort dominates: about 200,000 · 18 = 3.6 million comparisons as a rough count. After it, there are at most m rounds with two calls of `find` each. With union by size and path halving, all of them together cost O(n + m · α(n)), where α(n) is at most 4 in practice.

A map has less than n² roads, so log m < 2 · log n. That's why you also see O(m log n) for the same bound.

On a random map with 100,000 cities and 200,000 roads, I counted 284,395 steps inside all calls of `find`. That's small compared with reading the input.

`Arrays.sort` for `long[]` is a quicksort variant. Current Java versions switch to heapsort when the recursion gets too deep, which keeps it at O(m log m). This is a detail of the implementation and not a promise of the documentation.

#### Space complexity

**O(n + m)**: three arrays for the roads and two for the groups. The sort works inside the array, apart from small helper memory.

#### The bridge to the next approach

> "Kruskal looks at all roads of the map at once, so it needs the complete list, sorted. There is a second classic method that starts in one city and only looks at the roads around its own area. It has the same bound, so for this input it's a side option and not a step forward. But it's better when I get the neighbours of a city instead of a list of roads."

### Alternative: Prim's algorithm, grow one network with a heap

#### What I say out loud

> "I start in city 1. All roads that leave my network lie in a heap. I take out the cheapest one. If it leads to a new city, this city joins, and its roads go into the heap. After n cities I'm done."

#### Intuition

Kruskal grows many groups and lets them merge. **Prim's algorithm** has only one group, the network, and always buys its cheapest exit.

```text
Kruskal: many groups               Prim: one network from city 1

{1,2}                              {1,2}
{1,2,3}                            {1,2,3}
{1,2,3}  {4,5}                     {1,2,3,4}
{1,2,3,4,5}                        {1,2,3,4,5}
```

Notice the third line. Kruskal takes 4–5 early, because it is cheap. Prim can't see this road before it has reached city 4 or 5. Both end with 11.

A **heap** gives me the smallest element in O(log m); see [[a7-priority-queues|Priority Queues]]. A road can become outdated while it waits: both of its ends are in the network by now. I don't search for such entries. When one comes out, I skip it. This is called **lazy deletion**.

#### Algorithm

1. Build neighbour lists. Put "enter city 1 for 0" into the heap.
2. Take out the cheapest entry. If its city is inside already, skip it.
3. Otherwise the city joins, and I add the cost. For each of its roads to a city outside, put an entry into the heap.
4. Stop after n cities. If the heap runs empty before that, print `IMPOSSIBLE`.

#### Why it is correct

It is the same cut argument, and the cut is always "network against the rest". The heap contains every road that crosses it, because a road was added when its first end joined. The entry that I use is a cheapest one of them. So the swap of Approach 2 applies, also when several roads share the lowest cost. If the heap is empty, no road leaves the network, and the other cities can't be reached.

#### Dry run

Example 2. An entry "5 → 4" means: cost 5, leads to city 4.

| Taken out | What happens | Total | Heap afterwards |
|---|---|---|---|
| 0 → 1 | city 1 joins | 0 | 1 → 2, 2 → 3 |
| 1 → 2 | city 2 joins | 1 | 2 → 3, 2 → 3, 5 → 5 |
| 2 → 3 | city 3 joins | 3 | 2 → 3, 5 → 4, 5 → 5 |
| 2 → 3 | outdated: 3 is inside | 3 | 5 → 4, 5 → 5 |
| 5 → 4 | city 4 joins | 8 | 3 → 5, 5 → 5 |
| 3 → 5 | city 5 joins, done | 11 | 5 → 5 |

In the fifth line there was a tie. If 5 → 5 had come out first, city 4 would have joined over 4–5, and the total would be 11 as well.

#### Java code

```java title="Alternative: Prim's algorithm, grow one network with a heap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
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
        List<List<int[]>> roads = new ArrayList<>();   // roads.get(city): {neighbour, cost}
        for (int city = 0; city <= n; city++) roads.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt(), cost = nextInt();
            roads.get(a).add(new int[] {b, cost});
            roads.get(b).add(new int[] {a, cost});
        }

        boolean[] inside = new boolean[n + 1];
        // Roads that leave the network, as {cost, city outside}. The cheapest one comes out first.
        PriorityQueue<int[]> border = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
        border.add(new int[] {0, 1});                  // enter city 1 for free
        long total = 0;
        int joined = 0;
        while (joined < n && !border.isEmpty()) {
            int[] road = border.poll();
            int city = road[1];
            if (inside[city]) continue;                // outdated: the city joined over another road
            inside[city] = true;
            total += road[0];
            joined++;
            for (int[] next : roads.get(city)) {
                if (!inside[next[0]]) border.add(new int[] {next[1], next[0]});
            }
        }
        System.out.println(joined == n ? String.valueOf(total) : "IMPOSSIBLE");
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m log m)**, the same as O(m log n). A road enters the heap when its first end joins. When the second end joins, the first one is inside already, so the road is not added again. So the heap gets at most m entries, plus the start. Each one costs O(log m) to add and to remove. On the random map from above I counted 200,000 entries, and up to 103,339 of them were in the heap at the same time.

#### Space complexity

**O(n + m)**: every road is stored twice in the neighbour lists, and the heap holds up to m entries. That's more memory than the arrays of Kruskal, because each entry is an object.

## 5. Comparison table

n = number of cities (at most 100,000), m = number of roads (at most 200,000). Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every selection | O(2^m · m · n) | O(2^m · m · n) | O(n + m) |
| 2. Cheapest first, with a search | O(m log m + m · n) | O(m log m + m · n), about 2 · 10^10 | O(n + m) |
| 3. Kruskal with union-find | O(m log m) | O(m log m) | O(n + m) |
| Alternative: Prim with a heap | O(m log m) | O(m log m) | O(n + m), with heap objects |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every selection | Follows the definition | Works for about 20 roads | To test the others on small maps |
| 2. Cheapest first, with a search | Contains the whole idea; needs no special structure | Searches the map for every road | As a step in the explanation |
| 3. Kruskal with union-find | Short; takes the list of roads as it comes; notices separate parts | Needs all roads in advance, sorted | The answer |
| Alternative: Prim with a heap | Works on neighbour lists; roads can be found on the way | Heap entries can be outdated; more memory | The graph is given by neighbours, or the roads are computed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The input is a list of roads, and Kruskal starts with a list of roads. Name Prim in one sentence.

**Is it optimal?** It is the standard answer, and the sort is its only part above almost linear time. A correct program must read essentially all roads in the worst case, so Ω(m) is a lower bound. Algorithms closer to this bound exist, but they are research results and nobody expects them. If the costs were small whole numbers, counting sort would remove the logarithm.

**When another one is better in practice:** if nearly every pair of cities has a road, Prim with a plain array instead of a heap wins. [[nc-min-cost-to-connect-points|Min Cost to Connect Points]] is about that case.

**When to stop:** when the code is written and the proof is said. Use the rest of the time for equal costs and for `IMPOSSIBLE`.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the ends into two arrays. The cost goes into the high bits of a `long`, and the road number into the low 18 bits. The cast to `long` comes before the shift, otherwise it would overflow."

> "I sort these numbers. Now the cheapest road comes first. Roads with the same cost are ordered by their number, which is as good as any other order."

> "x and y are roots and not cities. If they're equal, the road closes a ring, and I go on."

> "The total is a `long`. In the worst case it's almost 10^14."

> "The loop stops after n − 1 repaired roads. After the loop, the same number tells me whether everything is connected. I don't need a second search."

### Testing out loud

**Normal case:** Example 1. The order is 2–4 (2), 1–2 (3), 5–4 (4), 2–3 (5), 5–1 (7), 3–4 (8). The first four all join different groups: 2, 5, 9, 14. Four roads are enough for five cities. Prints `14`. Correct.

**Two separate pairs:** `1 2 4`, `3 4 6`. Both are repaired, that makes 2 and not 3. Prints `IMPOSSIBLE`. Correct.

**Enough roads, one city left out:** `1 2 1`, `2 3 1`, `1 3 1` with n = 4. The first two are repaired, the third one closes a ring. 2 is not 3. Prints `IMPOSSIBLE`. Correct.

**One road with the highest cost:** repaired, 1 = n − 1. Prints `1000000000`. Correct.

**All costs equal:** five roads with cost 7. The first three, 1–2, 2–3 and 3–4, connect everything. The loop stops. Prints `21`. Correct.

**A total above the int range:** three roads with 10^9. Prints `3000000000`. Correct.

**One city, no road:** n − 1 is 0. The loop doesn't start, and 0 equals 0. Prints `0`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Only the total, routes may be long, separate parts |
| Structure of the answer | 3 min | No ring, n − 1 roads |
| First idea and greedy order | 4 min | All selections, then cheapest first |
| Proof | 6 min | Cut, cheapest exit, swap, equal costs |
| Code | 8 min | Sort, union-find, count |
| Trace | 4 min | Example 2 with the skipped road; an impossible map |
| Challenges and follow-ups | the rest, about 17 min | Prim, ties, print the roads |

**Where the time should go:** into the proof. Many candidates know the algorithm by name. Few can say why the cheapest road is safe.

**If you get stuck:**

1. Draw a ring and ask which of its roads you would remove. That gives you the order.
2. If the proof doesn't come, look at one group and ask how it gets connected to the rest.
3. If you forgot union-find, write the search of Approach 2 and say its cost. Or rename the smaller group, which is fast enough as well.

## 9. Interviewer challenges

### About the proof

#### What happens if several roads have the same cost? Does the order matter?

**What they are testing:** whether your proof silently needs different costs.

**How to reason:** go to the step where two costs are compared, and look for < or ≤.

**What I say:** "The chosen roads can differ, the total can't. In the proof I swap a road f of the best tree for my road e, and I only use that f costs at least as much. If they're equal, the total stays. So every order among equal roads ends with a minimum spanning tree. In my example, four different trees cost 11."

**Nuance:** this changes when the question is about single roads: "is this road in some best tree, or in all of them?" Then equal costs are the whole difficulty. [[nc-find-critical-pseudo-edges-mst|Find Critical/Pseudo Edges MST]] asks that.

#### Why not repair the cheapest road at every city?

**What they are testing:** whether you can tell a correct first step from a complete algorithm.

**How to reason:** try it on the example, and count the groups.

**What I say:** "Each of these roads is a good one, because it's the cheapest exit of a group with one city. But together they may not connect everything. In Example 2, cities 1 and 2 choose the road 1–2. City 3 chooses a road with cost 2. Cities 4 and 5 choose 4–5. That leaves the two groups {1, 2, 3} and {4, 5}. I'd have to repeat the step with the groups."

**Nuance:** repeating it is a real algorithm, by Borůvka. Each round at least halves the number of groups, so it takes O(m log n). It needs one more rule for equal costs, for example "the lower road number wins". Otherwise three groups could choose three equal roads that form a ring.

### About the method

#### Could you use Dijkstra from city 1 and repair the roads of its routes?

**What they are testing:** the difference between a cheap network and short routes.

**How to reason:** ask what is paid once, and what is paid for every trip.

**What I say:** "No. Dijkstra makes each route from city 1 short. In Example 2 that needs 1–2, 1–3, 3–4 and 2–5, with a total of 13. The best network costs 11. It reaches city 5 over 4, which is a longer trip but uses a cheaper road."

**Nuance:** the codes of Prim and Dijkstra look alike. The difference is the key in the heap: the cost of one road, or the distance from the start.

#### When would you use Prim instead?

**What they are testing:** whether you choose by the form of the input.

**How to reason:** ask what each method needs before it can start.

**What I say:** "Kruskal needs the complete list of roads. Prim needs only the neighbours of the city that joined. So I use Prim for neighbour lists, or when roads are computed on demand. With a road between almost every pair, I replace the heap by an array and get O(n²) without any sorting. Here I have a list with 200,000 roads, so Kruskal fits."

**Nuance:** on a map with separate parts, Prim sees only the part of its first city. Kruskal gives the best network for every part at once.

## 10. Follow-up questions the interviewer might ask

**"Print the repaired roads as well."**
Store the road number whenever two groups are joined, and print the list at the end. With equal costs there can be several right answers, so the judge needs a checker. O(n) more space, the same time.

**"Some roads are in good condition already."**
Join their ends in the union-find structure first, without any cost. Then run the same loop and count the groups instead of the roads. The cut argument starts from these roads instead of from nothing. O(m log m) time and O(n + m) space.

**"It's enough if the country falls into at most k connected regions."**
Stop as soon as k groups are left, that is after n − k repaired roads. The first roads of Kruskal are the best choice for every number of groups. This is also a way to divide points into k clusters. O(m log m) time, O(n + m) space.

**"After the repair, a new road with cost c is offered."**
Find the way between its ends in the tree, and the most expensive road on it. If that one costs more than c, swap them. O(n) time per new road, with the tree stored in O(n) space. For many such questions on a fixed map there are faster structures; [[cses-mst-edge-cost|MST Edge Cost]] needs one.

**"Every road brings a profit, and we want a network without rings with the highest total."**
Sort in falling order. The proof stays the same with "most expensive" in place of "cheapest". O(m log m) time and O(n + m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the n − 1 cheapest roads.** They can form a ring. In Example 2 the four cheapest cost 8, but cities 4 and 5 are cut off.
- **Concluding from m ≥ n − 1 that a solution exists.** The ring 1–2–3 with an extra city 4 has three roads and no solution.
- **Proving it only for different costs.** Say what happens in the swap when both roads cost the same.
- **Mixing it up with shortest routes.** The network with the shortest routes from city 1 costs 13 in Example 2.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] An int for the total
> Three roads with cost 10^9 print `-1294967296` instead of `3000000000`.

> [!MISTAKE] No test at the end
> Without the comparison with n − 1, the two separate pairs of Example 3 print `10` instead of `IMPOSSIBLE`.

> [!MISTAKE] Shifting an int
> `nextInt() << 18 | i` without the cast overflows for costs from 8,192 on. The roads `1 2 10000`, `2 3 1`, `1 3 2` then print `-6383` instead of `3`. The small examples are still right.

> [!MISTAKE] Linking cities instead of roots
> With `parent[b] = a` for the ends themselves, the roads `1 3 1`, `2 3 2`, `1 2 3`, `3 4 4` with n = 4 print `6` instead of `7`. City 3 forgets city 1, and the ring 1–2–3 is not noticed.

- **Comparing `parent[a]` with `parent[b]`.** The parent is not always the root. The roads `1 2 1`, `3 4 1`, `1 3 2`, `2 4 3`, `4 5 9` with n = 5 then print `7` instead of `13`.
- **Distances as keys in Prim.** If the heap contains "total so far on this route plus the road", Example 2 prints `16`. The key is the cost of the one road.
- **Marking cities in Prim when they are seen.** A cheaper road may come later. With early marks, Example 2 prints `13`.
- **`Scanner` for 600,000 numbers.** Use a buffered reader.

## 12. Pattern recognition

**The pattern:** connect everything as cheaply as possible. Sort the connections, and take each one that joins two groups.

**Signals in the problem statement:**

- "Connect all …" with "minimum total cost", and each connection is paid once.
- Any route is good enough. Nobody asks how long it is.
- Two-way connections with a weight.
- "Print IMPOSSIBLE if it can't be done": count the connections or the groups.

**Related problems in this list:**

- [[cses-road-construction|Road Construction]]: the same union-find, without costs.
- [[nc-min-cost-to-connect-points|Min Cost to Connect Points]]: every pair of points is a possible connection, so the list is very long.
- [[nc-find-critical-pseudo-edges-mst|Find Critical/Pseudo Edges MST]]: which edges are in all best trees, and which only in some?
- [[cses-mst-edge-check|MST Edge Check]]: the same question for up to 200,000 edges.
- [[nc-redundant-connection|Redundant Connection]]: find the road that closes a ring.
- [[cses-shortest-routes-i|Shortest Routes I]]: the contrast, where each trip has to be short.

**Takeaway:** a group must be connected to the rest somehow, so its cheapest exit is always safe. Kruskal applies this to all groups, in the order of the costs.

## 13. 60-second revision card

**Key insight:** when a road is the first one in sorted order that leaves a group, it is the group's cheapest exit. Any best tree can be changed to contain it, without extra cost.

**Invariant:** some minimum spanning tree contains all roads repaired so far.

**Complexity:** O(m log m) time for sorting, O(n + m) space. The total needs a `long`.

**Code skeleton:**

```java title="Road Reparation: the core"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static int[] parent;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);           // use fast input when you submit
        int n = in.nextInt(), m = in.nextInt();
        int[][] roads = new int[m][];
        for (int i = 0; i < m; i++) roads[i] = new int[] {in.nextInt(), in.nextInt(), in.nextInt()};
        Arrays.sort(roads, (x, y) -> Integer.compare(x[2], y[2]));
        parent = new int[n + 1];
        int[] size = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            parent[i] = i;
            size[i] = 1;
        }
        long total = 0;
        int taken = 0;
        for (int[] road : roads) {
            int x = find(road[0]), y = find(road[1]);
            if (x == y) continue;                      // would close a ring
            if (size[x] < size[y]) { int t = x; x = y; y = t; }
            parent[y] = x;
            size[x] += size[y];
            total += road[2];
            taken++;
        }
        System.out.println(taken == n - 1 ? String.valueOf(total) : "IMPOSSIBLE");
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- `long` for the total, up to 99,999 · 10^9.
- Compare and link roots, not cities.
- Count the repaired roads: n − 1 or `IMPOSSIBLE`.
- Equal costs are allowed. The total doesn't depend on their order.

**What to say in one breath:** "A best network has no ring, so it's a tree with n − 1 roads. I sort the roads and take each one whose ends are in different groups, with union-find. That's safe, because it's the cheapest exit of its group, and any other exit in a best tree can be swapped for it. If I don't reach n − 1 roads, it's impossible."
