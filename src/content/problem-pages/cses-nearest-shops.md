---
problemId: cses-nearest-shops
title: Nearest Shops
source: cses
sourceUrl: https://cses.fi/problemset/task/3303
difficulty: hard
patterns: [advanced-graphs, bfs, multi-source-bfs]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a8-graph-representation, a5-queue]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n cities and m two-way roads. k of the cities have a shop. For every city, print the number of roads on the shortest way to a shop in a **different** city. A shop in the city itself does not count. If no other shop can be reached, print −1.

**Example 1**

- Input: `9 6 4`, shops in `2 4 5 7`, roads `1 2`, `1 3`, `1 8`, `2 4`, `3 4`, `5 6`
- Output: `1 1 1 1 -1 1 -1 2 -1`
- Why: city 2 has a shop, but its own does not count. The next one is in city 4, one road away. City 5 has a shop and is joined only to 6, so it cannot reach another shop. City 8 needs two roads to city 2.

**Example 2** (an extra example)

- Input: `5 4 2`, shops in `1 5`, roads `1 2`, `2 3`, `3 4`, `4 5`
- Output: `4 1 2 1 4`
- Why: the cities form a chain with a shop at each end. The city at one end has to go to the other end.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^5 and 0 ≤ m ≤ 2 · 10^5.
- Every road can be used in both directions.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It looks like a well-known exercise with one extra word, "another". That word changes more than it seems. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Forget the word "another" for a moment. How would you find the distance to the nearest shop for all cities at once?
3. Now look at the cities that have a shop. What does your method tell them?
4. Test your idea on Example 2 with pen and paper, before you write code.

> [!HINT] Hint 1: a small nudge
> A city without a shop is easy: its nearest shop is always in another city. Only the cities with a shop are special. They know their own shop too well.

> [!HINT] Hint 2: the kind of tool you need
> A search can start from all shops at the same time. Then every city learns its nearest shop. In Example 2, the news from shop 1 and the news from shop 5 meet in the middle, and both stop there. What would have to be allowed so that the news from shop 5 arrives at city 1?

> [!HINT] Hint 3: almost the whole plan
> Let each city accept news from up to two different shops: the first two that arrive. The entries in the queue are pairs of a city and a shop. A city passes on both pieces of news. In the end, a city with its own shop uses its second entry, and every other city uses its first.

**Check yourself before revealing the walkthrough**

- [ ] My method gives `4 1 2 1 4` for Example 2, not `-1` or `0` at the ends
- [ ] It never stores the same shop twice for one city
- [ ] I can explain why a city may forget the third shop
- [ ] I know how many entries my queue can have at most

## 3. Interview script: understand the problem (≈4 min)

**Me:** For each city I need the distance to the nearest shop, but its own shop doesn't count. For cities without a shop, this is the usual nearest shop?

**Interviewer:** Yes.

**Me:** Distance means the number of roads, all of the same length?

**Interviewer:** Right.

**Me:** And the output always has n numbers, with −1 if there is no other shop that can be reached. That can happen in two ways: no other shop exists, or it lies in a part without a connection.

**Interviewer:** Both can happen. City 7 in the example has no roads at all.

**Me:** How large can it get, and can every city have a shop?

**Interviewer:** 100,000 cities, 200,000 roads, and yes, k can be n.

**Me:** So the special case "city with a shop" can apply to all cities. I must not handle it with something slow. Let me draw the example.

```mermaid title="Example 1: square nodes have a shop"
flowchart LR
    C8((8)) --- C1((1))
    C1 --- C2["2 shop"]
    C1 --- C3((3))
    C2 --- C4["4 shop"]
    C3 --- C4
    C5["5 shop"] --- C6((6))
    C7["7 shop"]
```

**Me:** 2 and 4 are neighbours, so each has the other at distance 1. City 6 goes to 5. City 5 has nobody but 6, so −1.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | One search over the graph is cheap, one search per city can be about 10^10 steps. |
| 1 ≤ k ≤ n | One shop only, or a shop everywhere: both must be fast. |
| m can be 0 | No roads at all is legal. Then every answer is −1. |
| "Another city" | The nearest shop of a shop city is itself, at distance 0. That is not the answer. |
| Time limit 1 s | Read with `StreamTokenizer`, write once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All roads have the same length | A search with a queue gives shortest distances. |
| Shops can lie in different unconnected parts | "No other shop" needs its own value, −1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The k shop cities are all different | The statement says that k cities have a shop. |
| Double roads would do no harm | The statement does not exclude them. The method gives the same distances with them. |

### Edge cases I will keep in mind

- One city with a shop: `1 0 1` / `1`. Answer −1.
- No roads: `3 0 2` / `1 3`. All −1.
- One shop only: `3 2 1` / `2` / `1 2` / `2 3`. The others get 1, the shop city gets −1.
- A shop in every city of a triangle: all 1.
- Two shops with cities between them: Example 2.

## 4. Think out loud: from first idea to best solution

> "Slow and safe: one search from every city until it finds another shop. Then I turn it around and search from all shops at once. That solves the cities without a shop. For the others I need the second nearest shop. So I let two pieces of news pass through every city instead of one."

### Approach 1: One search from every city (too slow)

#### What I say out loud

> "For each city I walk outwards in rounds, and stop at the first shop that is not in this city."

#### Intuition

**Breadth-first search** (BFS) visits the cities in the order of their distance from the start. So the first other shop it meets is the nearest. See [[a8-bfs|BFS and DFS]].

#### Algorithm

1. For each city: set all distances to −1, put the city into a queue with distance 0.
2. Take the next city u from the queue. If it has a shop and is not the start, return its distance.
3. Otherwise append its unvisited neighbours with a distance that is one larger.
4. If the queue runs empty, the answer is −1.

#### Why it is correct

BFS takes cities from the queue in the order of their distance. The first one that fulfils the condition has the smallest distance among all that do. If none does, no other shop is connected to the start.

#### Dry run

Example 2, the chain 1–2–3–4–5 with shops in 1 and 5.

| Start | Cities taken from the queue | Answer |
|---|---|---|
| 1 | 1 (own shop, goes on), 2, 3, 4, 5 | 4 |
| 2 | 2, 1 | 1 |
| 3 | 3, 2, 4, 1 | 2 |
| 4 | 4, 3, 5 | 1 |
| 5 | 5 (own shop, goes on), 4, 3, 2, 1 | 4 |

#### Java code

```java title="Approach 1: one search from every city (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), k = next(in);
        boolean[] hasShop = new boolean[n + 1];
        for (int i = 0; i < k; i++) {
            hasShop[next(in)] = true;
        }
        List<List<Integer>> roads = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            int a = next(in), b = next(in);
            roads.get(a).add(b);
            roads.get(b).add(a);
        }
        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) {
            out.append(nearestOtherShop(roads, hasShop, city)).append(' ');
        }
        System.out.println(out);
    }

    /** Breadth-first search from the city until it meets a shop in a different city. */
    static int nearestOtherShop(List<List<Integer>> roads, boolean[] hasShop, int city) {
        int[] dist = new int[roads.size()];
        Arrays.fill(dist, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        dist[city] = 0;
        queue.add(city);
        while (!queue.isEmpty()) {
            int u = queue.poll();
            if (hasShop[u] && u != city) {
                return dist[u];
            }
            for (int v : roads.get(u)) {
                if (dist[v] == -1) {
                    dist[v] = dist[u] + 1;
                    queue.add(v);
                }
            }
        }
        return -1;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m))** in the worst case: n searches, each over the whole map. This happens when shops are rare. On a chain with a single shop at the end, I counted 5,998,998 neighbours for n = 2,000 and 23,997,998 for n = 4,000: about 1.5 · n². For n = 10^5 that is 1.5 · 10^10. Too slow.

#### Space complexity

**O(n + m)**: the neighbour lists and one distance array at a time.

#### The bridge to the next approach

> "Many searches run through the same cities to the same shops. Distances are the same in both directions, so I can search from the shops instead. There may be many shops, but they can all start at the same time in one queue. That is a **multi-source BFS**. Each city takes the first news that arrives and ignores the rest. For cities without a shop, that's exact."

> "But a shop city gets the news from itself, at distance 0. And it's worse than that. In the chain, the news from 1 stops in the middle, where it meets the news from 5. City 1 will never hear about shop 5. I could ask the neighbours of city 1, but city 2 only knows shop 1 as well. So one piece of news per city isn't enough. Would two be?"

### Approach 2: Every city keeps its two nearest shops (recommended)

#### What I say out loud

> "Each city stores up to two entries, from different shops, each with a distance. The queue holds pairs of a city and a shop. All shops start with their own pair. When I take a pair from the queue, I offer the shop to all neighbours. A neighbour accepts if it knows fewer than two shops and doesn't know this one. At the end, a shop city reads its second entry, and all other cities read their first."

#### Intuition

First look at what goes wrong with one entry. The letters show which shop a city knows.

```text
chain         1 ---- 2 ---- 3 ---- 4
shops         *                    *

one entry     1:0    1:1    4:1    4:0        (shop:distance)

              city 1 knows only shop 1
              its neighbour, city 2, knows only shop 1
```

Nobody near city 1 knows shop 4, although 1 and 4 are connected. When I ran the rule "one entry per city" on this input, it printed `-1 1 1 -1`. The right answer is `3 1 1 3`.

Now with two entries:

```text
first entry   1:0    1:1    4:1    4:0
second entry  4:3    4:2    1:2    1:3
```

The news from shop 4 passes through city 2, because city 2 has room for a second shop. Then it arrives at city 1.

The plain version with one entry is explained in the lesson [[a8-multi-source-bfs|Multi-Source BFS]] and on the page [[nc-walls-and-gates|Walls and Gates]].

#### Algorithm

1. `shop1`, `dist1`: the first entry of each city. `shop2`, `dist2`: the second. Shop 0 means "empty".
2. For each shop city s: first entry (s, distance 0). Put the pair (s, s) into the queue.
3. Take the next pair: city u, shop s, distance d. For each neighbour v with distance d + 1:
4. If v has no first entry, store s there.
5. Otherwise, if v has no second entry and its first is not s, store s there.
6. Otherwise go on with the next neighbour: nothing new for v.
7. If something was stored, append the pair (v, s).
8. Output for each city: the first entry if it is a shop elsewhere, otherwise the second, otherwise −1.

#### Why it is correct

**The claim:** each city ends with its two nearest different shops, with the right distances. If fewer shops can be reached, it ends with all of them. (If several shops are equally far, any of them may be stored. The distances are the same.)

**Stored distances belong to real ways.** Each entry travelled along roads from its shop, one step at a time.

**Why may a city forget its third shop?** This is the heart of the proof. Let t be a shop, v a city, and u the city before v on a shortest way from t to v. Assume that u does not pass t on, because it already has two other shops, a and b. News arrives in the order of distance, so a and b are at most as far from u as t is. City u offers both a and b to v. So v can reach a and b with at most the length of the way to t.

```text
     a  \
         >-- u ---- v          a and b are not farther from u than t is.
     b  /    |                 One step later, in v, that is still true.
             |                 So v has two shops that are at least as
             t                 good as t. It does not need t.
```

If u does not pass t on, v does not need it. The argument starts at the shops and can be repeated city by city along the way, so no needed news is lost.

**Why does the order hold?** The queue starts with distance 0. A pair with distance d only appends pairs with distance d + 1. So the pairs leave the queue in the order of their distance, as in a normal BFS. The first two different shops that arrive are the nearest two.

**Why are two enough for the answer?** A city needs the nearest shop that is not its own. Among the two nearest different shops at most one is its own. So the other one is the answer.

**The 30-second version to say to the interviewer:**

> "I start a BFS from all shops at once, and let every city accept its first two different shops. One is not enough, because the news of a shop is then blocked by its neighbours' own shop. Two are enough: if a city on the way doesn't pass a shop on, then it already passes on two others that are no farther. In the end only one of the two entries can be the city's own shop, so the other one is the answer."

#### Dry run

Example 2, the chain 1–2–3–4–5 with shops in 1 and 5.

| Pair taken (city, shop) | Distance | Neighbour: what it does |
|---|---|---|
| (1, 1) | 0 | 2: first entry |
| (5, 5) | 0 | 4: first entry |
| (2, 1) | 1 | 1: knows shop 1, skip; 3: first entry |
| (4, 5) | 1 | 3: second entry; 5: knows shop 5, skip |
| (3, 1) | 2 | 2: skip; 4: second entry |
| (3, 5) | 2 | 2: second entry; 4: skip |
| (4, 1) | 3 | 3: skip; 5: second entry |
| (2, 5) | 3 | 1: second entry; 3: skip |
| (5, 1) | 4 | 4: skip |
| (1, 5) | 4 | 2: skip |

The final entries (shop:distance):

| City | First | Second | Own shop? | Answer |
|---|---|---|---|---|
| 1 | 1:0 | 5:4 | yes, take the second | 4 |
| 2 | 1:1 | 5:3 | no | 1 |
| 3 | 1:2 | 5:2 | no | 2 |
| 4 | 5:1 | 1:3 | no | 1 |
| 5 | 5:0 | 1:4 | yes, take the second | 4 |

#### Java code

```java title="Approach 2: every city keeps its two nearest shops (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), k = next(in);
        // Up to two entries per city: the nearest shop and the nearest different one. shop = 0: empty.
        int[] shop1 = new int[n + 1], dist1 = new int[n + 1];
        int[] shop2 = new int[n + 1], dist2 = new int[n + 1];
        int[] queueCity = new int[2 * n], queueShop = new int[2 * n], queueDist = new int[2 * n];
        int head = 0, tail = 0;
        for (int i = 0; i < k; i++) {
            int s = next(in);
            shop1[s] = s;                        // distance 0 to its own shop
            queueCity[tail] = s;
            queueShop[tail++] = s;
        }
        List<List<Integer>> roads = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            int a = next(in), b = next(in);
            roads.get(a).add(b);
            roads.get(b).add(a);
        }
        while (head < tail) {
            int u = queueCity[head], s = queueShop[head], d = queueDist[head] + 1;
            head++;
            for (int v : roads.get(u)) {
                if (shop1[v] == 0) {
                    shop1[v] = s;
                    dist1[v] = d;
                } else if (shop2[v] == 0 && shop1[v] != s) {
                    shop2[v] = s;
                    dist2[v] = d;
                } else {
                    continue;                    // v knows this shop, or already has two
                }
                queueCity[tail] = v;
                queueShop[tail] = s;
                queueDist[tail++] = d;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int city = 1; city <= n; city++) {
            int answer;
            if (shop1[city] != 0 && shop1[city] != city) {
                answer = dist1[city];            // the nearest shop is in another city
            } else if (shop2[city] != 0) {
                answer = dist2[city];            // the nearest is its own: take the second
            } else {
                answer = -1;
            }
            out.append(answer).append(' ');
        }
        System.out.println(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m)**. Each city stores at most two entries, and each stored entry is put into the queue once. So there are at most 2n pairs. Each pair looks at all neighbours of its city, so each road is looked at at most four times: twice from each end. For the largest input that is at most 200,000 pairs and 800,000 neighbours.

Every correct program has to read all roads in the worst case, so the order of growth is optimal.

#### Space complexity

**O(n + m)**: the lists, four arrays with n + 1 entries, and three queue arrays with 2n entries.

#### The bridge to the next approach

> "This is my answer. I want to mention one more, because it repairs the simple version in a different way. The simple search with one entry divides the map into areas, one per shop. The best way from one shop to another has to cross a border between two areas somewhere. If I look at each border road once, I can compute the answers of the shop cities without second entries."

### Alternative: one entry per city, then look at the border roads

#### What I say out loud

> "First a normal multi-source BFS: every city learns its nearest shop and the distance. That splits the map into areas. A road between two different areas gives a way from one shop to the other: distance on this side, plus one, plus distance on the other side. For each shop I take the smallest such way."

#### Intuition

```text
chain         1 ---- 2 ---- 3 ---- 4 ---- 5
shop          1      1      1      5      5
distance      0      1      2      1      0
                               ^
                          border road 3-4

way from shop 1 to shop 5:   2 + 1 + 1 = 4
```

Notice that a single border road answers both shops.

#### Algorithm

1. BFS from all shops with one entry per city: `shop[v]` and `dist[v]`.
2. A city without its own shop has the answer `dist[v]`, or −1 if it was not reached.
3. For each road u–v with `shop[u] != shop[v]`: use dist[u] + 1 + dist[v] to improve the answer of the shop `shop[u]`. The other direction is handled when the road is looked at from v.
4. A shop without any border road has the answer −1.

#### Why it is correct

**No value is too small:** each value is the length of a real way from `shop[u]` to another shop.

**The best value appears:** let t be the nearest other shop of shop s, at distance L, and walk along a shortest way from s to t. The first city has the entry s, the last one the entry t. So somewhere there is a road from u to v where u has the entry s and v has another entry. Say u is i steps from s. Then dist[u] ≤ i, and dist[v] ≤ L − i − 1, because t is that close to v. So this border road gives at most L. It cannot give less, because no other shop is closer than L.

Both ends of a road are reached or both are not. So the unreached cities, with the entry 0, never form a border.

#### Dry run

Example 1. The BFS gives the areas: shop 2 has the cities 2, 1, 8. Shop 4 has 4, 3. Shop 5 has 5, 6. Shop 7 has 7.

| Border road | dist[u] + 1 + dist[v] | Improves |
|---|---|---|
| 1–3 | 1 + 1 + 1 = 3 | shop 2 to 3 |
| 2–4 | 0 + 1 + 0 = 1 | shop 2 to 1 |
| 3–1 | 3 | shop 4 to 3 |
| 4–2 | 1 | shop 4 to 1 |

Shops 5 and 7 have no border road, so they get −1. The output is `1 1 1 1 -1 1 -1 2 -1`.

#### Java code

```java title="Alternative: one entry per city, then the border roads"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), m = next(in), k = next(in);
        int[] shop = new int[n + 1], dist = new int[n + 1], queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < k; i++) {
            int s = next(in);
            shop[s] = s;
            queue[tail++] = s;
        }
        List<List<Integer>> roads = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            roads.add(new ArrayList<>());
        }
        for (int i = 0; i < m; i++) {
            int a = next(in), b = next(in);
            roads.get(a).add(b);
            roads.get(b).add(a);
        }
        while (head < tail) {                    // every city learns its nearest shop
            int u = queue[head++];
            for (int v : roads.get(u)) {
                if (shop[v] == 0) {
                    shop[v] = shop[u];
                    dist[v] = dist[u] + 1;
                    queue[tail++] = v;
                }
            }
        }
        int[] answer = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            answer[v] = shop[v] == 0 || shop[v] == v ? Integer.MAX_VALUE : dist[v];
        }
        for (int u = 1; u <= n; u++) {
            for (int v : roads.get(u)) {
                if (shop[u] != shop[v]) {        // a border road: it joins the areas of two shops
                    int way = dist[u] + 1 + dist[v];
                    answer[shop[u]] = Math.min(answer[shop[u]], way);
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) {
            out.append(answer[v] == Integer.MAX_VALUE ? -1 : answer[v]).append(' ');
        }
        System.out.println(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m)**: one BFS and one pass over all roads.

#### Space complexity

**O(n + m)**: the lists, and four arrays of size n. That is about half of the arrays of Approach 2.

## 5. Comparison table

n = cities, m = roads. No hashing, no randomness: both time columns agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every city (too slow) | O(n · (n + m)) | O(n · (n + m)) | O(n + m) |
| 2. Two nearest shops per city (recommended) | O(n + m) | O(n + m) | O(n + m) |
| Alternative: border roads | O(n + m) | O(n + m) | O(n + m), smaller arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every city | Follows the statement word for word | About 10^10 steps when shops are rare | For checking small cases |
| 2. Two nearest shops per city | One idea for all cities; can be extended to c shops | Pairs in the queue; "different shop" test | The answer here |
| Alternative: border roads | A plain BFS and one loop | Two kinds of cities are handled differently; the proof is less direct | Memory is tight, or you have the plain BFS already |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. Begin with the plain search from all shops, show with the chain 1–2–3–4 why it fails for shop cities, and then add the second entry. The interviewer sees where the idea comes from.

**Is it optimal?** Yes in the order of growth: O(n + m), the size of the input.

**When is the alternative better?** If you find it first, give it. It has less code in the search. But it only answers "nearest other shop", while two entries also answer questions such as "how far is the second nearest shop" for every city.

**When to stop:** there is nothing left to gain after linear time. Use the remaining minutes for the proof that two entries are enough.

## 7. Interview script: code it and test it

### What I say while coding

> "The queue is three arrays: city, shop, distance. Each city enters at most twice, so 2n places are enough."

> "The order of the two tests: first, is the first entry empty? Then, is the second empty and the first one a different shop? The second test must compare with the first entry, or a city would store the same shop twice."

> "The `continue` jumps over the code that appends. A city passes on only what it stored."

> "In the output there are three cases: first entry is a shop elsewhere, second entry exists, nothing."

### Testing out loud

**Normal case, Example 1:** city 2 stores 2:0 and, from city 4, 4:1. It is a shop city, so the answer is 1. City 8 stores 2:2 and prints 2. City 5 has only its own shop, because 6 can only tell it about shop 5. It prints −1. The whole line is `1 1 1 1 -1 1 -1 2 -1`. Correct.

**One city with a shop:** the queue has one pair and no neighbours. The first entry is its own, there is no second. Output −1. Correct.

**No roads, shops in 1 and 3:** city 1 and city 3 know only themselves, city 2 knows nothing: its first entry is 0. All −1. Correct.

**One shop, in the middle of three:** cities 1 and 3 store 2:1 and print 1. They offer shop 2 back to city 2, which knows it already. City 2 prints −1. Correct.

**Triangle with three shops:** each city stores its own shop, then the first neighbour that offers: 2 and 3 store shop 1, and 1 stores shop 2. All print 1. Correct.

**Shops at both ends, Example 2:** output `4 1 2 1 4`, as in the dry run. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Own shop does not count; −1; k can be n |
| Slow idea | 3 min | One search per city, count the steps |
| Turn it around | 5 min | All shops at once; cities without a shop are done |
| The gap | 6 min | Chain of four cities; why one entry fails |
| Two entries and proof | 8 min | Why the third shop may be forgotten |
| Code | 10 min | Pairs in the queue, two tests |
| Trace | 5 min | Example 2 |
| Follow-ups | 4 min | c nearest shops, weights |

**Where the time should go:** the chain with two shops. It shows the mistake, and the repair follows from it.

**If you get stuck:**

1. Solve the version without the word "another" first, and say so.
2. If shop cities get 0 or −1, draw the chain and write down which shop each city knows.
3. If you want to start one search per shop, ask what happens when all cities have a shop.
4. If two entries feel arbitrary, ask: when would v need a shop that u threw away?

## 9. Interviewer challenges

### About the idea

#### Why isn't it enough to ask the neighbours of a shop city?

**What they are testing:** whether you check a quick repair before you believe it.

**How to reason:** find a case in which all neighbours know only this same shop.

**What I say:** "In the chain 1–2–3–4 with shops at both ends, city 1 has one neighbour, city 2, and its nearest shop is shop 1 again. So asking the neighbours gives nothing, and I would print −1 instead of 3."

**Nuance:** this wrong rule prints the correct answer for the official example. That example has no two connected shops that are more than one road apart.

#### Prove that a city never needs a third shop.

**What they are testing:** the exchange argument.

**How to reason:** compare what u could have passed on with what it did pass on.

**What I say:** "Say u rejects shop t, because it knows a and b. Both arrived earlier, so they are not farther from u than t. Everything that would continue from u with t can continue with a and b, with the same or a shorter length. So every city behind u has two shops at least as good as t."

**Nuance:** a and b must be different from each other. That is why the same shop may not fill both places.

### About the code

#### Can a pair be put into the queue twice?

**What they are testing:** the bound for time and for the size of the queue.

**How to reason:** find the condition under which something is appended.

**What I say:** "No. I append only after storing an entry, and each city has two places that are filled once and never change. So at most 2n pairs."

**Nuance:** with a queue array of size n, Example 2 ends with an `ArrayIndexOutOfBoundsException`.

#### Why not run the plain search twice, the second time without the own shop?

**What they are testing:** whether you see that "own" is different for every shop city.

**How to reason:** the second run would have to leave out a different shop for each start.

**What I say:** "For one shop city I could leave out its shop and search again. But every shop city would need its own run, and there can be 100,000 of them."

**Nuance:** there is a version with about log₂ n runs. Write the shop numbers in binary. For each bit, search once from the shops with a 0 there and once from those with a 1. Two different shops differ in some bit. That is correct, but slower: O((n + m) log n).

## 10. Follow-up questions the interviewer might ask

**"Find the distances to the c nearest other shops."**
Keep c + 1 entries per city, all from different shops. The proof is the same with c + 1 instead of 2. O(c · (n + m)) entries looked at, and each test for "already known" costs up to O(c) with a small list. O(c · n) memory.

**"The roads have different lengths."**
Use Dijkstra's algorithm with a priority queue instead of the BFS, with the same two entries per city: O((n + m) log n) time. The border road alternative works too, with the length of the road instead of 1.

**"New shops open over time."**
When a shop opens, start a search from it that goes on only through cities where it enters one of the two places. This is correct, but one new shop can change many cities, so a single update can cost O(n + m).

**"Which shop is it?"**
The entry stores the number of the shop. Print it instead of the distance. No extra cost. With equal distances, any of them is right, unless the interviewer gives a rule.

**"Find the smallest distance between any two shops."**
The smallest answer among the shop cities, so O(n + m). With the border roads it is the minimum over all of them.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing the plain nearest shop.** Every shop city then gets 0.
- **Trusting the official example.** Several wrong rules pass it. Example 2 is a better test.
- **One search per shop city.** With k = n and long ways, this is as slow as Approach 1.
- **Storing any two entries.** They have to come from different shops.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] One entry per city
> For the chain 1–2–3–4 with shops at both ends, the program prints `-1 1 1 -1` instead of `3 1 1 3`.

> [!MISTAKE] The same shop in both places
> Without the test `shop1[v] != s`, city 1 hears about its own shop from city 2 and stores it as second entry. The chain prints `2 1 1 2`: the way to the neighbour and back.

- **A queue array of size n:** `ArrayIndexOutOfBoundsException` in Example 2.
- **Forgetting that the own shop does not count in the output:** the chain prints `0 1 1 0`.
- **Testing the second place first:** a city would fill it while the first is still empty.

## 12. Pattern recognition

**The pattern:** multi-source BFS with the c best entries per node instead of one. The state is a pair of a node and a source.

**Signals in the problem statement:**

- "For each node, the nearest of a group": start from the whole group.
- "Another", "different", "second nearest": the best entry may be forbidden, so keep a second one.
- Many sources and many nodes: a search per source is too slow.

**Related problems in this list:**

- [[nc-walls-and-gates|Walls and Gates]]: the plain version, one entry per cell.
- [[nc-rotting-oranges|Rotting Oranges]]: all sources start at the same time, and the last arrival counts.
- [[cses-monsters|Monsters]]: a multi-source search that is compared with a second search.
- [[cses-flight-routes|Flight Routes]]: keeps the k best distances per node, with weights.

**Takeaway:** when the best answer may be forbidden, carry the second best along. And ask whether what a node throws away could ever be needed behind it.

## 13. 60-second revision card

**Key insight:** let the news of all shops spread at once, and let every city keep and pass on the first two different shops. At most one of them is its own.

**Invariant:** pairs leave the queue in the order of their distance. The entries of a city are its nearest different shops.

**Complexity:** O(n + m) time and memory. At most 2n pairs in the queue.

**Code skeleton:**

```java title="Multi-source BFS with two entries per city"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt(), k = in.nextInt();
        int[][] shop = new int[2][n + 1], dist = new int[2][n + 1];
        ArrayDeque<int[]> queue = new ArrayDeque<>();        // {city, shop, distance}
        while (k-- > 0) {
            int s = in.nextInt();
            shop[0][s] = s;
            queue.add(new int[] {s, s, 0});
        }
        List<List<Integer>> adj = new ArrayList<>();
        for (int v = 0; v <= n; v++) adj.add(new ArrayList<>());
        while (m-- > 0) {
            int a = in.nextInt(), b = in.nextInt();
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
        while (!queue.isEmpty()) {
            int[] e = queue.poll();
            for (int v : adj.get(e[0])) {
                int slot = shop[0][v] == 0 ? 0 : 1;
                if (shop[slot][v] != 0 || shop[0][v] == e[1]) continue;
                shop[slot][v] = e[1];
                dist[slot][v] = e[2] + 1;
                queue.add(new int[] {v, e[1], e[2] + 1});
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) {
            int slot = shop[0][v] == v ? 1 : 0;              // skip the city's own shop
            out.append(shop[slot][v] == 0 ? -1 : dist[slot][v]).append(' ');
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- One entry is not enough: the news is blocked in the middle.
- The two entries must be different shops.
- The queue needs 2n places.
- A city without any entry prints −1, and so does a shop city without a second one.

**What to say in one breath:** "I search from all shops at once. Every city keeps the first two different shops that reach it and passes both on. A third shop is never needed, because the two that were kept are at least as close for every city behind. A shop city reads its second entry, all others the first. Each city is in the queue at most twice, so it's linear."
