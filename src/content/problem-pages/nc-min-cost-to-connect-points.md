---
problemId: nc-min-cost-to-connect-points
title: Min Cost to Connect Points
source: neetcode
sourceUrl: https://leetcode.com/problems/min-cost-to-connect-all-points/
difficulty: medium
patterns: [advanced-graphs, minimum-spanning-tree, greedy, union-find, heap]
relatedLessons: [a8-mst-kruskal, a8-union-find, a7-priority-queues, a8-dijkstra]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a list of points with whole-number coordinates. You may connect any two points. A connection costs the **Manhattan distance** of the two points: the horizontal difference plus the vertical difference, |x1 − x2| + |y1 − y2|. Connect all points so that there is exactly one way from each point to each other point, and return the smallest total cost.

**Example 1**

- Input: `points = [[0, 0], [2, 2], [3, 10], [5, 2], [7, 0]]`
- Output: `20`
- Why: with the points numbered from 0, the connections 1–3 (3), 0–1 (4), 3–4 (4) and 1–2 (9) reach every point, and 3 + 4 + 4 + 9 = 20.

**Example 2**

- Input: `points = [[3, 12], [-2, 5], [-4, 1]]`
- Output: `18`
- Why: 0–1 costs 5 + 7 = 12, and 1–2 costs 2 + 4 = 6. The third connection, 0–2, would cost 18 on its own.

**Example 3** (an extra example)

- Input: `points = [[0, 0], [0, 1], [1, 0], [1, 1]]`
- Output: `3`
- Why: the points are the corners of a small square. Any three of its four sides are enough.

**What the problem statement guarantees**

- There are between 1 and 1,000 points.
- Every coordinate is between −10^6 and 10^6.
- All points are different.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. No list of connections is given, and that is the interesting part: every pair of points is a possible connection.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 1 on paper and write down all pairs with their costs. How many are there?
3. How many pairs are there for 1,000 points? How many of them does the answer use?
4. Write any correct method first. Then ask which numbers it computes or stores without ever needing them.
5. Find an upper bound for the answer. Does it fit into an `int`?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Begin with one point as your network. Some connection must lead from it to the other points. Which one would you choose, and why can't it be a mistake?

> [!HINT] Hint 2: the kind of tool you need
> The network always takes in the point that is closest to it. So for every point outside, you want to know one number: its distance to the nearest point of the network. How does this number change when one new point joins?

> [!HINT] Hint 3: almost the whole plan
> Keep an array `best` with this number for every point outside. When a point joins, go through all points outside and lower `best[q]` if the new point is closer. In the same loop, find the smallest entry. Add it to the total and let this point join. That's one loop per point, without sorting and without a heap.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `20`, `18` and `3` for the three examples
- [ ] One single point gives 0
- [ ] I can say why it's enough to compare with the newest point only
- [ ] I can explain why always walking on to the nearest free point is a different method, and a wrong one
- [ ] I have a reason, not a hope, for the type of the total

## 3. Interview script: understand the problem (≈4 min)

**Me:** I may connect any two points, and I pay the Manhattan distance. "Exactly one way between two points" means that there is no ring?

**Interviewer:** Right.

**Me:** Then I need n − 1 connections: each one joins two separate groups, and I go from n groups to one. What about connections that cross in the drawing? Can I switch from one to the other at the crossing?

**Interviewer:** No. Only the given points count.

**Me:** Good. So this is a graph. The points are the nodes, every pair is an edge, and the distance is its weight. I'm looking for the cheapest network that connects all nodes. Let me draw the example and write down the distances.

```text
 y = 10          2
                                       to:   1    2    3    4
                                  from 0     4   13    7    7
                                  from 1          9    3    7
 y = 2         1     3            from 2              10   14
 y = 0     0            4         from 3                    4

 x =       0   2 3   5  7         point 2 is (3, 10)
```

**Interviewer:** What do you notice?

**Me:** Five points already have ten pairs. In general, it's n · (n − 1) / 2. For 1,000 points that's 499,500 pairs, and the answer uses 999 of them. So the input is small, but the graph is as dense as it can be.

**Interviewer:** Does that worry you?

**Me:** Half a million is fine for one pass. But I should be careful with everything that sorts or stores all pairs. And I want to check the result type. One distance can be 4 million, and there are up to 999 of them. That product is about 4 · 10^9, and it doesn't fit into an `int`.

**Interviewer:** The method returns an `int`.

**Me:** Then the product must be too pessimistic. The points can't all be 4 million apart from each other. I'll come back to that with an argument.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ points ≤ 1,000 | At most 499,500 pairs. O(n²) is about a million steps. O(n³) is around 10^9 with a small factor. |
| Coordinates from −10^6 to 10^6 | One distance is at most 2 · 10^6 + 2 · 10^6 = 4 · 10^6. |
| All points are different | Every distance is at least 1. My code doesn't need this. |
| Exactly one way between two points | The result is a tree with n − 1 connections. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Connections meet only at the given points | A crossing in the drawing means nothing. No extra points may be invented. |
| Every pair may be connected | The graph is complete, so a solution always exists. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Several pairs can have the same distance | It happens already in Example 1. My proof has to allow it. |
| Only the cost is returned | With equal distances, several networks can be best. Any of them will do. |

**Does the total fit into an `int`?** Yes. I don't need the best network for that. Any network gives an upper bound. Cut the square with side 2 · 10^6 into 10 vertical strips, each 200,000 wide. Walk through all points: up in the first strip, down in the second one, and so on.

- Vertically, I pass each strip at most once: at most 10 · 2 · 10^6 = 2 · 10^7.
- Horizontally, a step inside a strip costs at most 200,000. A step to a later strip costs at most 200,000 more per strip, and that happens for 9 borders. Together at most (999 + 9) · 200,000 < 2.1 · 10^8.

This walk connects all points for less than 2.3 · 10^8, and the best network costs no more than that. An `int` can hold about 2.1 · 10^9. In my runs, the largest total for 1,000 points was 64,451,484, for points on a wide regular grid.

If you don't find this argument in an interview, add up in a `long` and convert at the end. That's a respectable answer, too.

### Edge cases I will keep in mind

- One point: `[[5, -5]]` gives 0.
- The two most distant points: `[[-1000000, -1000000], [1000000, 1000000]]` gives 4000000.
- Points on a line, in mixed order: `[[0, 0], [10, 0], [4, 0], [7, 0]]` gives 10.
- Two groups far apart: `[[0, 0], [1, 0], [10, 0], [11, 0], [10, 1]]` gives 12.
- One point in the middle needs many connections: `[[0, 0], [2, 0], [-2, 0], [0, 2], [0, -2]]` gives 8.
- Equal distances everywhere: the small square gives 3.
- 1,000 points.

## 4. Think out loud: from first idea to best solution

> "A network without a ring that reaches every node is called a spanning tree, and I want the cheapest one, a minimum spanning tree. I could test all trees, but five points already have 125 of them, and the number explodes. So I'll build one tree step by step. The first version compares far too many pairs. Then I sort the pairs once. Then I only look at pairs around my network. And in the end I notice that I need one number per point and not one per pair."

### Approach 1: Compare all pairs in every round (slow)

#### What I say out loud

> "I start with a network that consists of point 0. In each round I look at all pairs with one point inside and one point outside, and I take the shortest one. Its outer point joins. After n − 1 rounds, everything is connected."

#### Intuition

The network has to be connected to the other points at some time. So some connection must leave it. Why not take the shortest one that does? It connects a new point, and it can never close a ring, because its outer end wasn't connected before.

This is **Prim's algorithm** in its most direct form. It is a **greedy** method: it never takes back a decision. So it needs a proof.

#### Algorithm

1. Mark point 0 as inside.
2. Repeat n − 1 times: go through all pairs (p inside, q outside), and remember the shortest one.
3. Add its length to the total, and mark q as inside.

#### Why it is correct

A **cut** divides the points into two sides. Here the sides are "inside my network" and "outside". A connection **crosses** the cut if it has one end on each side.

**Claim:** in every round, some minimum spanning tree contains all my connections. At the start I have none, so it holds.

Now let T be this tree, and let e = p–q be the shortest connection across the cut, which I take next. If T contains e, nothing changes. If not, T connects p and q in another way. This way starts inside and ends outside, so it crosses the cut over some connection f. Since e is a shortest one across the cut, f is at least as long.

Put e into T and take f out. All points stay connected: whoever used f can now go around over e. The number of connections is the same, so it's a tree again. It costs no more than T, and it contains my old connections, since they are all inside and f crosses the cut.

**Equal distances** don't disturb this. If f is as long as e, the total stays the same. In the small square of Example 3, this happens in the first round:

```text
my network: point 0, and all sides of the square cost 1

T, without 0-1          add e = 0-1            take out f = 0-2

  1 --- 3                1 --- 3                1 --- 3
        |                |     |                |     |
  0 --- 2                0 --- 2                0     2

  cost 3                 a ring                 cost 3
```

Notice that T was a best solution and didn't contain my choice. After the swap there's another best solution that does.

After n − 1 rounds, my connections are the whole tree. So the total is the smallest possible one.

#### Dry run

Example 1.

| Round | Inside before | Pairs compared | Shortest pair | Total |
|---|---|---|---|---|
| 1 | 0 | 1 · 4 = 4 | 0–1, length 4 | 4 |
| 2 | 0, 1 | 2 · 3 = 6 | 1–3, length 3 | 7 |
| 3 | 0, 1, 3 | 3 · 2 = 6 | 3–4, length 4 | 11 |
| 4 | 0, 1, 3, 4 | 4 · 1 = 4 | 1–2, length 9 | 20 |

There are only ten pairs, and the method compared 20. The pair 0–2 was looked at in all four rounds.

#### Java code

```java title="Approach 1: compare all pairs in every round (only for small sets of points)"
class Solution {
    public int minCostConnectPoints(int[][] points) {
        int n = points.length;
        boolean[] inside = new boolean[n];
        inside[0] = true;                                   // the network starts with point 0
        int total = 0;
        for (int round = 1; round < n; round++) {
            int cheapest = Integer.MAX_VALUE, next = -1;
            for (int p = 0; p < n; p++) {
                if (!inside[p]) continue;
                for (int q = 0; q < n; q++) {               // every pair inside, outside
                    if (inside[q]) continue;
                    int d = distance(points[p], points[q]);
                    if (d < cheapest) {
                        cheapest = d;
                        next = q;
                    }
                }
            }
            inside[next] = true;
            total += cheapest;
        }
        return total;
    }

    private static int distance(int[] p, int[] q) {
        return Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]);
    }
}
```

#### Time complexity

**O(n³)**, where n is the number of points. In a round with k points inside, there are k · (n − k) pairs. Added up over all rounds, this is (n³ − n) / 6. For n = 1,000 I counted exactly 166,666,500 pairs.

Each pair costs around ten simple operations, so by the rough guide of 10^8 per second it takes more than ten seconds. Compiled Java is much better at such a loop than the guide says, and it may well pass. But I wouldn't offer it as my last word.

#### Space complexity

**O(n)** for the marks.

#### The bridge to the next approach

> "The pair 0–2 has length 13 in every round. I compute it again and again, and it loses again and again. The lengths never change. So I could compute each one once, sort all of them, and go through the list a single time."

### Approach 2: Sort all pairs (Kruskal)

#### What I say out loud

> "I build all n(n−1)/2 pairs with their lengths and sort them. Then I go from short to long. If the two points of a pair are in different groups, I connect them, otherwise I skip the pair. Union-find tells me who is in which group."

#### Intuition

This is **Kruskal's algorithm**. [[cses-road-reparation|Road Reparation]] derives it in detail, for a map with a given list of roads. Here I have to create the list first. The rest is the same: a pair inside one group would close a ring of pairs that are not longer, so it's useless.

**Union-find** gives every group a representative, and it merges two groups with a single write; see [[a8-union-find|Union-Find]].

One detail keeps the memory small. For 499,500 pairs I don't want 499,500 objects. A `long` has room for everything:

```text
| length, up to 4,000,000 (22 bits) | point i (10 bits) | j (10 bits) |

pair 1-3 with length 3:   3 * 2^20  +  1 * 2^10  +  3
```

The length is in the highest bits, so sorting the numbers sorts by length. Points up to 999 fit into 10 bits, because 2^10 = 1,024.

#### Algorithm

1. For each pair i < j, store length, i and j in one `long`. Sort the array.
2. Every point is its own group.
3. Go through the array until n − 1 pairs are taken: if the roots of i and j differ, join the groups and add the length.

#### Why it is correct

It's the swap from Approach 1 with another cut. When I take a pair between two groups, look at the group of its first point, against all others. Every shorter pair came earlier. If it had crossed this cut, it would have joined the group to something then. So my pair is a shortest one across this cut, and the swap works, with equal lengths as well.

Every pair of points is in the list. So the groups can always be joined, and the loop reaches n − 1.

#### Dry run

Example 1. The sorted list is 3, 4, 4, 7, 7, 7, 9, 10, 13, 14.

| Pair | Length | Same group? | Groups afterwards | Total |
|---|---|---|---|---|
| 1–3 | 3 | no: connect | {0} {1, 3} {2} {4} | 3 |
| 0–1 | 4 | no: connect | {0, 1, 3} {2} {4} | 7 |
| 3–4 | 4 | no: connect | {0, 1, 3, 4} {2} | 11 |
| 0–3 | 7 | yes: skip | {0, 1, 3, 4} {2} | 11 |
| 0–4 | 7 | yes: skip | {0, 1, 3, 4} {2} | 11 |
| 1–4 | 7 | yes: skip | {0, 1, 3, 4} {2} | 11 |
| 1–2 | 9 | no: connect | {0, 1, 2, 3, 4} | 20 |

Four pairs are taken, so the loop stops before 10, 13 and 14.

#### Java code

```java title="Approach 2: sort all pairs (Kruskal)"
import java.util.Arrays;

class Solution {
    public int minCostConnectPoints(int[][] points) {
        int n = points.length;
        long[] pairs = new long[n * (n - 1) / 2];
        int count = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {               // distance, then i and j in 10 bits each
                pairs[count++] = (long) distance(points[i], points[j]) << 20 | i << 10 | j;
            }
        }
        Arrays.sort(pairs);                                 // shortest connection first

        int[] parent = new int[n], size = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
            size[i] = 1;
        }
        int total = 0, taken = 0;
        for (int k = 0; taken < n - 1; k++) {
            int x = find(parent, (int) (pairs[k] >> 10 & 1023));
            int y = find(parent, (int) (pairs[k] & 1023));
            if (x == y) continue;                           // connected already
            if (size[x] < size[y]) {
                int t = x;
                x = y;
                y = t;
            }
            parent[y] = x;
            size[x] += size[y];
            total += (int) (pairs[k] >> 20);
            taken++;
        }
        return total;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static int distance(int[] p, int[] q) {
        return Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]);
    }
}
```

#### Time complexity

**O(n² log n)**. There are n(n − 1)/2 pairs. Sorting E elements costs O(E log E), and log(n²) = 2 · log n. For 1,000 points that's 499,500 pairs with about 19 comparisons each, roughly 10 million. The union-find part is small: O(n + E · α(n)) with α(n) at most 4 in practice.

#### Space complexity

**O(n²)** for the list of pairs, about 4 MB with one `long` per pair.

#### The bridge to the next approach

> "I counted how far the loop gets. For 1,000 random points, it stopped after 5,301 pairs. I sorted half a million for that. The long pairs never had a chance. So I don't want a complete order of everything. I only ever need the next shortest connection. That's what a heap is for. And if I go back to one growing network, I only have to add pairs that start there."

### Approach 3: Grow the network with a heap (Prim)

#### What I say out loud

> "When a point joins, I put its connections to all points outside into a heap. The heap gives me the shortest one. If its point is inside already, the entry is outdated and I throw it away. Otherwise the point joins."

#### Intuition

It's the method of Approach 1. But the pairs are not compared again in every round. They wait in a **heap**, a structure that returns the smallest element in logarithmic time; see [[a7-priority-queues|Priority Queues]].

An entry says "point q can be reached with length d". A point can have many entries, one for each point inside. As soon as q joins, all its other entries are useless. Searching for them in the heap would be slow. So they stay, and I skip them when they come out. This is called **lazy deletion**.

It looks like Dijkstra's algorithm, but the key is different: the length of one connection, and not the distance from the start.

#### Algorithm

1. Put (length 0, point 0) into the heap.
2. Take out the shortest entry. If its point is inside, continue with the next one.
3. Otherwise the point joins, and the length is added. For every point q outside, add the entry (distance to q, q).
4. Stop when all n points are inside.

#### Why it is correct

The heap contains every connection from the inside to the outside, because each was added when its inner point joined. Outdated entries are skipped. So the entry that I use is a shortest connection across the cut, and the swap from Approach 1 applies. If several entries have the same length, any of them is a shortest one.

#### Dry run

Example 1. "9 → 2" is an entry with length 9 for point 2.

| Taken out | What happens | Total | Heap afterwards |
|---|---|---|---|
| 0 → 0 | point 0 joins | 0 | 4 → 1, 7 → 3, 7 → 4, 13 → 2 |
| 4 → 1 | point 1 joins | 4 | 3 → 3, 7 → 3, 7 → 4, 7 → 4, 9 → 2, 13 → 2 |
| 3 → 3 | point 3 joins | 7 | 4 → 4, 7 → 3, 7 → 4, 7 → 4, 9 → 2, 10 → 2, 13 → 2 |
| 4 → 4 | point 4 joins | 11 | 7 → 3, 7 → 4, 7 → 4, 9 → 2, 10 → 2, 13 → 2, 14 → 2 |
| 7, 7, 7 | three outdated entries for 3 and 4 | 11 | 9 → 2, 10 → 2, 13 → 2, 14 → 2 |
| 9 → 2 | point 2 joins, done | 20 | 10 → 2, 13 → 2, 14 → 2 |

Look at the fourth line. Point 2 has four entries: 9, 10, 13 and 14. Only the 9 can ever matter.

#### Java code

```java title="Approach 3: grow the network with a heap (Prim)"
import java.util.PriorityQueue;

class Solution {
    public int minCostConnectPoints(int[][] points) {
        int n = points.length;
        boolean[] inside = new boolean[n];
        // Connections that leave the network, as {length, point outside}. The shortest comes out first.
        PriorityQueue<int[]> border = new PriorityQueue<>((x, y) -> Integer.compare(x[0], y[0]));
        border.add(new int[] {0, 0});                       // point 0 joins for free
        int total = 0, joined = 0;
        while (joined < n) {
            int[] connection = border.poll();
            int p = connection[1];
            if (inside[p]) continue;                        // outdated: p joined over a shorter one
            inside[p] = true;
            total += connection[0];
            joined++;
            for (int q = 0; q < n; q++) {
                if (!inside[q]) border.add(new int[] {distance(points[p], points[q]), q});
            }
        }
        return total;
    }

    private static int distance(int[] p, int[] q) {
        return Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]);
    }
}
```

#### Time complexity

**O(n² log n)**. Each pair is added once: when its first point joins, the second one is still outside. When the second one joins, the first is inside already. That makes n(n − 1)/2 = 499,500 entries, and one heap operation costs O(log(n²)) = O(log n).

So the hope of my bridge came true only by half. I take out few entries, 5,302 for the random points from before. But I still put all 499,500 in. The heap is a good choice when a node has few neighbours. Here every node has 999.

#### Space complexity

**O(n²)**: for the same points, the heap grew to 496,031 entries, and each of them is an object. That's more memory than in Approach 2.

#### The bridge to the next approach

> "Point 2 had four entries, and only its shortest one counted. In general, a point outside can have up to n − 1 entries, and I need one number: its distance to the nearest point inside. So I throw away the heap and keep an array with one number per point. When a new point joins, it can lower these numbers. To find the smallest one, I scan the array. A scan sounds slow, but I have to visit all points outside anyway, to update them."

### Approach 4: One best distance per point (recommended)

#### What I say out loud

> "For each point outside I store `best[q]`, the length of its shortest connection to the network. When a point joins, only connections to this new point are new. So I compare `best[q]` with the distance to it. In the same loop I find the smallest entry. That point joins next. It's n rounds with one loop each, so O(n²), without sorting and without a heap."

#### Intuition

Let me show the array in Example 1. A dash means that the point is inside.

```text
point              0    1    2    3    4

0 joined           -    4   13    7    7      smallest: 1, pay 4
1 joined           -    -    9    3    7      smallest: 3, pay 3
3 joined           -    -    9    -    4      smallest: 4, pay 4
4 joined           -    -    9    -    -      smallest: 2, pay 9
                                              total: 20
```

Follow the column of point 2. It starts with 13, its distance to point 0. Point 1 is closer: 9. Points 3 and 4 offer 10 and 14, and they are ignored. These are the same four numbers that were in the heap before. Now three of them are gone as soon as they lose.

**Why is it enough to look at the newest point?** `best[q]` is the minimum over all points inside. When the inside grows by one point, the new minimum is the smaller one of the old minimum and the new distance. The older distances are contained in the old minimum.

**Why is the scan no loss?** Each round has to update up to n numbers, because in a complete graph the new point is a neighbour of everybody. This costs O(n) already. Finding the smallest one in the same loop adds no new order of growth. A heap makes finding cheaper and updating more expensive. With this many neighbours, that's a bad trade.

#### Algorithm

1. `best[q]` is infinite for all points. The newest point is 0, and the total is 0.
2. Repeat n − 1 times:
   - mark the newest point as inside;
   - for each point q outside: lower `best[q]` to the distance to the newest point, if that's smaller, and remember the q with the smallest `best[q]`;
   - add this smallest value to the total. This q is the newest point now.
3. Return the total.

#### Why it is correct

**Invariant:** when the inner loop is done, `best[q]` is the length of a shortest connection from q to the network, for every point q outside.

It holds in the first round, when the network is point 0. In every later round exactly one point is new, and the comparison takes care of it.

So the smallest entry of `best` is a shortest connection across the cut between inside and outside. By the swap from Approach 1, some minimum spanning tree contains it together with all earlier ones. If two points have the same smallest value, either of them is right.

**The 30-second version to say to the interviewer:**

> "My network must be connected to the outside somehow, so some connection leaves it. I take the shortest one. If a best tree uses another one there, I can swap it for mine: the points stay connected and the cost doesn't go up. To find the shortest one fast, I keep one number per outside point: its distance to the network. A new member can only improve this number by its own distance. So each round is one loop."

#### Dry run

Example 1. The value for point 0 is never used, so it stays infinite (∞).

| Round | Newest point | best of 1, 2, 3, 4 after the loop | Next point | Total |
|---|---|---|---|---|
| 1 | 0 | 4, 13, 7, 7 | 1 | 4 |
| 2 | 1 | (4), 9, 3, 7 | 3 | 7 |
| 3 | 3 | (4), 9, (3), 4 | 4 | 11 |
| 4 | 4 | (4), 9, (3), (4) | 2 | 20 |

Values in brackets belong to points that are inside. The code keeps them in the array but never reads them again. If you add up the four values that were paid, you get 4 + 3 + 4 + 9 = 20.

#### Java code

```java title="Approach 4: one best distance per point (recommended)"
import java.util.Arrays;

class Solution {
    public int minCostConnectPoints(int[][] points) {
        int n = points.length;
        boolean[] inside = new boolean[n];
        int[] best = new int[n];                            // best[q]: shortest connection from q to the network
        Arrays.fill(best, Integer.MAX_VALUE);
        int total = 0, newest = 0;                          // the network starts with point 0
        for (int round = 1; round < n; round++) {
            inside[newest] = true;
            int next = -1;
            for (int q = 0; q < n; q++) {
                if (inside[q]) continue;
                best[q] = Math.min(best[q], distance(points[newest], points[q]));
                if (next == -1 || best[q] < best[next]) next = q;
            }
            total += best[next];
            newest = next;
        }
        return total;
    }

    private static int distance(int[] p, int[] q) {
        return Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]);
    }
}
```

#### Time complexity

**O(n²)**. There are n − 1 rounds, and each one has a loop over n points. For n = 1,000 that's about a million looks at `inside`. A distance is computed only for points outside, so 999 + 998 + … + 1 = 499,500 times. Each pair is computed exactly once and never stored. By the rough guide, this is a small part of a second.

#### Space complexity

**O(n)**: two arrays with n entries. The pairs are never written down.

## 5. Comparison table

n = number of points (at most 1,000), so there are n(n − 1)/2 pairs (at most 499,500). Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all pairs in every round | O(n³) | O(n³), 1.7 · 10^8 pairs | O(n) |
| 2. Sort all pairs (Kruskal) | O(n² log n) | O(n² log n) | O(n²) |
| 3. Network with a heap (Prim) | O(n² log n) | O(n² log n) | O(n²), as objects |
| 4. One best distance per point | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all pairs in every round | A few lines; little memory | Compares the same pairs up to n times | As a first correct version |
| 2. Sort all pairs (Kruskal) | Well known; also shows the groups on the way | Stores and sorts every pair | The list of connections is given and short |
| 3. Network with a heap (Prim) | The standard for graphs with few neighbours | On a complete graph, the heap gets every pair | Each node has few neighbours |
| 4. One best distance per point | Shortest code, fastest, O(n) memory | Its scan is wasteful if there are few connections | The answer; any dense graph |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is the fastest and also the shortest one. Mention Kruskal first, because the interviewer probably expects the name, and say why you don't choose it: the graph is complete.

**Is it optimal?** If the costs of all pairs were arbitrary numbers, then yes. Any pair could be the cheapest one, so a correct algorithm must look at essentially all n(n − 1)/2 of them in the worst case. But Manhattan distances are not arbitrary. For points in the plane, most pairs can be excluded in advance, and O(n log n) is possible. The follow-up questions sketch it. For 1,000 points it's not worth the code.

**When another one is better in practice:** with a short list of possible connections, use Kruskal or the heap. For a graph with 100,000 nodes and 200,000 edges, the O(n²) scan would need 10^10 steps.

**When to stop:** after Approach 4. Use the remaining time for the proof and for the result type.

## 7. Interview script: code it and test it

### What I say while coding

> "`best` starts with the largest `int`. I never add anything to these values, I only compare them, so there's no overflow."

> "`newest` is the point that joined last. In the beginning it's point 0. The choice doesn't matter, since every point has to be in the network."

> "In the loop, I first lower `best[q]`, and then compare it with the smallest one so far. The order is important, because the improved value must take part."

> "`next` starts with −1, which means 'none yet'. There's always a point outside in these rounds, so after the loop it's a real index."

> "There are n − 1 rounds, because point 0 is free. With one point, the loop doesn't run, and the answer is 0."

> "The total stays below 2.3 · 10^8, so an `int` is enough."

### Testing out loud

**Normal case:** Example 2. Point 0 joined: `best` is 12 for point 1 and 18 for point 2. Pay 12. Point 1 joined: point 2 improves to 6. Pay 6. Returns `18`. Correct.

**One point:** no round. Returns `0`. Correct.

**The two most distant points:** one round with `best[1]` = 2,000,000 + 2,000,000. Returns `4000000`. Correct.

**Points on a line in mixed order:** x = 0, 10, 4, 7. From 0, the values are 10, 4, 7. The point at 4 joins, and the others improve to 6 and 3. The point at 7 joins, and the point at 10 improves to 3. Total 4 + 3 + 3 = `10`. Correct: it's the length of the line.

**Two groups:** x = 0, 1 and the group around 10. Pay 1. Then the nearest outside point is at distance 9. After that, the last two points cost 1 each. Returns `12`. Correct, the gap is paid only once.

**One point in the middle:** all four outer points have `best` = 2 from the start. The outer points are 4 apart from each other, so nothing improves. Returns `8`. Correct.

**The small square:** the values are 1, 1, 2 at first. Point 1 joins, and point 3 improves to 1. Then points 2 and 3 join for 1 each. Returns `3`. Correct.

**The largest inputs:** 1,000 points on a grid with steps of 64,516 return `64451484`, which is 999 · 64,516.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | No ring, crossings, number of pairs, result type |
| Name the problem | 2 min | Minimum spanning tree of a complete graph |
| First method and its proof | 7 min | Shortest exit, swap, equal distances |
| Compare the variants | 6 min | Sorting all pairs, heap, one number per point |
| Code | 6 min | Two arrays, one double loop |
| Trace | 4 min | Example 1; one point |
| Challenges and follow-ups | the rest, about 16 min | Newest point, dense or sparse, many points |

**Where the time should go:** into the comparison of the variants. It shows that you look at the shape of the graph before you choose. The code itself is about fifteen lines.

**If you get stuck:**

1. Write Approach 1. It's correct, and it contains the main idea.
2. If you know only Kruskal, write it. Half a million pairs are fine. Then say what it sorts without need.
3. If the total is wrong, print `best` in each round and compare it with your own table of distances.

## 9. Interviewer challenges

### About the method

#### Why is it enough to compare with the newest point?

**What they are testing:** whether you understand what the array stores, or copied the loop.

**How to reason:** write `best[q]` as a minimum, and ask what a new member adds to it.

**What I say:** "`best[q]` is the smallest distance from q to all points inside. When one point joins, this set has one more distance. The minimum over the larger set is the smaller one of the old minimum and the new distance. All older distances were compared before, and points don't move."

**Nuance:** if points could leave the network or move, this would break. A minimum can be updated easily when something is added, but not when something is removed.

#### Isn't that the same as walking to the nearest free point each time?

**What they are testing:** the most common wrong version of this solution.

**How to reason:** ask from where the next connection may start.

**What I say:** "No. The walk continues from the last point only. My method may start from any point inside. In Example 1, the walk goes 0, 1, 3, 4, and from there it must pay 14 to reach point 2. That gives 25. My network goes back to point 1 and pays 9. So it's 20."

**Nuance:** the two codes differ in one place: `best[q] = distance` instead of the minimum of `best[q]` and the distance. With points on a line in good order, both give the same result, so test with a case that needs a branch.

#### Why not Kruskal? It's what most people would write.

**What they are testing:** whether you can compare algorithms for this graph, and not only in general.

**How to reason:** write both bounds with E for the number of edges, and then set E to n²/2.

**What I say:** "Kruskal costs O(E log E). For a graph with few edges that's great. Here E is n(n−1)/2, so it's O(n² log n) time and O(n²) memory. My version needs O(n²) time and O(n) memory. For 1,000 points, both are fast enough. But mine is also shorter, since it needs no union-find."

**Nuance:** heap or array, sorted or not: these are all the same proof. What differs is only the way to find the shortest exit.

### About the details

#### Are you sure that the total fits into an int?

**What they are testing:** whether you check the types with a bound, and how you react if the first bound is too large.

**How to reason:** the first bound is (number of connections) · (longest distance). If it doesn't fit, look for any cheap network.

**What I say:** "999 times 4 million is 4 · 10^9, so this bound doesn't help. But any network is an upper bound for the best one. I cut the square into 10 strips and walk through them like mowing a lawn, up and down. This costs at most 2 · 10^7 vertically and 2.1 · 10^8 horizontally. So the best network is below 2.3 · 10^8, and that fits."

**Nuance:** adding up in a `long` avoids the discussion. If you choose that, still say why the conversion back to `int` is safe.

## 10. Follow-up questions the interviewer might ask

**"Now there are 100,000 points."**
Then n² is 10^10, too much. But most pairs are useless. Divide the plane around a point p into 8 sectors of 45 degrees. In each sector, only the nearest point (by Manhattan distance) can be needed. The reason: if q is the nearest one in a sector and r is another one, then r is closer to q than to p. So p–r can be swapped for p–q or q–r. (The borders between the sectors need a fixed rule, so that this also holds for equal distances.) That leaves at most 8 · n pairs. A sweep with a Fenwick tree finds them in O(n log n), and Kruskal does the rest: O(n log n) time and O(n) space.

**"Return the connections, not only the cost."**
Keep a second array `from[q]`. Set it to the newest point whenever `best[q]` improves. When q joins, the connection is q–`from[q]`. O(n) more space, the same time.

**"Some points are connected already, for free."**
Give these pairs the cost 0. In Approach 4, that means a different distance function, with a table of the free pairs. Or join their groups before the loop of Kruskal. The bounds stay O(n²) or O(n² log n).

**"A point can also be supplied by its own well, at a given price. Every group needs at least one well."**
Imagine an extra node, the ground water. A well is a connection to it. Then all points and this node must be connected. In the code, start with the ground water as the network: `best[q]` begins with the price of the well at q. O(n²) time and O(n) space. The same trick helps whenever "buy it locally" is an option.

**"Points arrive one by one, and I want the cost after each of them."**
The new best tree uses only old tree connections and connections of the new point, since a pair that was useless stays useless. That's at most (n − 1) + n candidates. Sort them and run Kruskal: O(n log n) time per point, O(n) space.

**"Use the straight-line distance instead."**
Compare the squared distances, which are whole numbers. The order is the same, so the same connections are chosen. Take the square root only when you add to the total. The largest square is 8 · 10^12, so `best` needs a `long`. O(n²) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Building a path instead of a tree.** A point may have many connections. For the point in the middle with four neighbours, always walking on costs 14 instead of 8.
- **Mixing it up with Dijkstra.** The key is the length of one connection, not the way back to the start. If you add `best[newest]`, Example 1 gives 31.
- **Choosing the heap out of habit.** In a complete graph it receives every pair, and it is the variant with the most memory here.
- **Trusting the type without a bound.** The first estimate is above the range of `int`. You need the second argument, or a `long`.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Forgetting the minimum
> With `best[q] = distance(newest, q)`, the program walks to the nearest free point each time. Example 1 returns `25` instead of `20`. Examples 2 and 3 are still right, so they don't show the mistake.

> [!MISTAKE] One round too many
> With `round = 0`, the last round finds no point outside, and `next` stays −1. The result is an `ArrayIndexOutOfBoundsException` with index −1.

> [!MISTAKE] Packing without the cast to long
> In Approach 2, `distance << 20` as an `int` overflows for lengths from 2,048 on. The two most distant points then return `-1792` instead of `4000000`. All three examples are still right.

- **Forgetting to skip points inside.** Then the newest point finds itself at distance 0, stays the nearest one forever, and the result is `0`.
- **Marking a point as inside when it enters the heap.** In Approach 3, a shorter connection may still come. Mark it when it is taken out.
- **Creating 499,500 small arrays for Kruskal.** It works, but one `long` per pair takes much less memory and sorts without a comparator.

## 12. Pattern recognition

**The pattern:** a minimum spanning tree in a **dense** graph. Grow one network, and keep one number for each node outside: its cheapest connection to the network.

**Signals in the problem statement:**

- "Connect all points with minimum total cost."
- No list of edges. Every pair is allowed, and the cost is computed from the two points.
- n is around 1,000. That's a hint that O(n²) is welcome.

**Related problems in this list:**

- [[cses-road-reparation|Road Reparation]]: a given list with few roads. There Kruskal is the better choice.
- [[nc-find-critical-pseudo-edges-mst|Find Critical/Pseudo Edges MST]]: which edges belong to every best tree?
- [[nc-network-delay-time|Network Delay Time]]: a loop of the same form, but with distances from the start as keys.
- [[nc-swim-in-rising-water|Swim In Rising Water]]: also grows an area over its cheapest border.
- [[cses-road-construction|Road Construction]]: union-find, the helper of Approach 2.

**Takeaway:** count the edges before you choose the algorithm. If every pair is an edge, one number per node beats a sorted list of all pairs.

## 13. 60-second revision card

**Key insight:** the shortest connection that leaves the network is always safe. And for each outside point, only its shortest connection to the network matters.

**Invariant:** `best[q]` is the distance from q to the nearest point inside, and some minimum spanning tree contains all connections so far.

**Complexity:** O(n²) time, O(n) space. Kruskal would be O(n² log n) time and O(n²) space here.

**Code skeleton:**

```java title="Min Cost to Connect Points: the core" fragment="public int minCostConnectPoints(int[][] points)"
int n = points.length, total = 0, newest = 0;
boolean[] inside = new boolean[n];
int[] best = new int[n];
Arrays.fill(best, Integer.MAX_VALUE);
for (int round = 1; round < n; round++) {
    inside[newest] = true;
    int next = -1;
    for (int q = 0; q < n; q++) {
        if (inside[q]) continue;
        int d = Math.abs(points[newest][0] - points[q][0]) + Math.abs(points[newest][1] - points[q][1]);
        best[q] = Math.min(best[q], d);                 // only the newest point can improve it
        if (next == -1 || best[q] < best[next]) next = q;
    }
    total += best[next];
    newest = next;
}
return total;
```

**Main traps:**

- Take the minimum of the old value and the new distance.
- n − 1 rounds, not n.
- The key is one connection, not the distance from the start.
- 999 · 4,000,000 is above the `int` range. Know why the real total isn't.

**What to say in one breath:** "Every pair of points is an edge, so the graph is complete, and I want its minimum spanning tree. I grow one network. For each point outside, I keep its distance to the network. In each round the nearest point joins, and its distances may improve the others. The nearest exit is safe by a swap argument. That's n rounds with one loop, O(n²) time and O(n) space."
