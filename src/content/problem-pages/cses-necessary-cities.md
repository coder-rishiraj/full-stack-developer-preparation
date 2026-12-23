---
problemId: cses-necessary-cities
title: Necessary Cities
source: cses
sourceUrl: https://cses.fi/problemset/task/2077
difficulty: hard
patterns: [advanced, graphs, dfs, articulation-points, low-link]
relatedLessons: [a8-articulation-points, a8-bridges, a6-dfs, a8-bfs, a8-connected-components, a5-stack]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n cities and m roads. The roads can be used in both directions, and you can get from every city to every other city.

Now one city is closed, together with all roads that end there. The city is **necessary** if there are then two *other* cities without a route between them. Find all necessary cities. Print how many there are, and on the next line their numbers in any order.

**Example 1** (the CSES example)

- Input: `5 5`, then the roads `1 2`, `1 4`, `2 4`, `3 5`, `4 5`
- Output: `2`, then `4 5`
- Why: without city 4, you can't get from 1 or 2 to 3 or 5. Without city 5, city 3 is cut off. Without any other city, the rest stays connected.

**Example 2** (an extra example)

- Input: `8 9`, then the roads `2 1`, `1 3`, `3 4`, `4 5`, `5 6`, `6 3`, `6 7`, `7 8`, `8 6`
- Output: `3`, then `1 3 6`
- Why: city 2 can only be reached through 1. The cities 1 and 2 are connected to the others only through 3. And 7 and 8 are connected to the others only through 6.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n. Every road connects two different cities, and there is at most one road between two cities.
- There is a route between any two cities.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you know how to find roads that must not be closed, you have a head start. But be careful: two details are different, and both are easy to get wrong.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2. Cover each city with a finger, and look at whether the rest is still in one piece.
3. Say a first solution. How many steps does it need for 100,000 cities?
4. City 6 is necessary, although every road at 6 lies on a round trip. Explain why.
5. Write a fast solution. Test it with a triangle, with two triangles that share a city, and with stars whose centre is city 1 and city 4.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you walk through the map and enter some cities for the first time from city c. When c is closed, how could these cities still get to the cities that you had visited before c?

> [!HINT] Hint 2: the kind of tool you need
> Walk depth first and number the cities in the order in which you enter them. Every road leads up or down along your path, never across to another branch. For each branch below c, find out how far up its roads get.

> [!HINT] Hint 3: almost the whole plan
> For each city v, compute the smallest number to which a road leads from v or from any city entered below v. When v is finished, look at the city c from which you entered it. If the value of v is not smaller than the number of c, then c is necessary. This rule is not valid for the city where you start. The start is necessary exactly if you entered at least two cities directly from it.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4 and 5, Example 2 gives 1, 3 and 6
- [ ] Two cities with one road give `0`
- [ ] A triangle gives `0`, also for the city where the walk starts
- [ ] A star gives only its centre, printed once, whatever its number is
- [ ] A line of 100,000 cities is fast and does not crash

## 3. Interview script: understand the problem (≈3 min)

**Me:** When a city is closed, all roads at this city are gone too. And the question is only about the cities that are left?

**Interviewer:** Yes. The closed city itself doesn't count.

**Me:** Then with two cities, no city is necessary. If I close one, a single city is left, and there's no pair to separate.

**Interviewer:** Correct. What do you print then?

**Me:** `0`, and an empty line for the empty list. Now let me draw Example 2, and see how this differs from closing a road.

```mermaid title="Example 2: the necessary cities are the double circles"
flowchart LR
    C2["2"] --- C1((("1")))
    C1 --- C3((("3")))
    C3 --- C4["4"]
    C4 --- C5["5"]
    C5 --- C6((("6")))
    C6 --- C3
    C6 --- C7["7"]
    C7 --- C8["8"]
    C8 --- C6
```

**Me:** City 6 is interesting. Any single road at 6 can be closed, because each is on a round trip. But both round trips go through 6. So 6 is necessary. And city 2 is the other way round: its only road can't be closed, but the city itself can. Nobody needs 2 as a stop on the way.

**Interviewer:** So can you get the necessary cities from the necessary roads?

**Me:** No, not directly. A city can be necessary without such a road, and a city at the end of such a road can be harmless. I need a condition for the cities themselves.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | One search per city would be up to 4 · 10^10 steps. I need a constant number of passes. |
| There is a route between any two cities | One walk from city 1 visits everything. |
| "Some *other* two cities" | The closed city doesn't count. After closing, n − 1 cities must be found, not n. |
| n ≥ 2 | For n = 2, the answer is always 0. |
| Cities in any order | I can collect marks and print the cities by number. |
| Time limit 1 s | Fast input for up to 400,002 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Closing a city also closes its roads | A search must not enter the closed city at all. |
| The first line is the number of cities, also if it is 0 | I need the count before the list. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each necessary city is listed once | It may separate several parts, and my program may notice it several times. |
| A path may visit all 100,000 cities one after the other | The statement does not limit the shape. I plan without recursion. |

### Edge cases I will keep in mind

- Two cities and one road: `0`.
- One round trip: `0`.
- A line: all cities except the two ends.
- A star whose centre is city 4: only 4, and only once.
- A star whose centre is city 1, where my walk starts: only 1.
- Two round trips that share city 3: only 3.
- Two round trips that share city 1: only 1.
- A line of 100,000 cities, without a crash.

## 4. Think out loud: from first idea to best solution

> "I can close each city and search. To avoid that, I walk through the map once, depth first. When I close a city c, the cities entered below c fall into branches. Each branch either has a road that leads past c, or it is cut off. So the question is how far up the roads of a branch get. First I look that up for each branch. Then I notice that large branches contain small ones, and that one number per city, passed upwards, is enough. City 1 has nothing above it, so it needs its own rule."

In general graph language, a necessary city is an **[[a8-articulation-points|articulation point]]** or **cut vertex**. The page [[cses-necessary-roads|Necessary Roads]] answers the same question for roads, and introduces the tools used here: links in arrays, entry numbers, and `low` values. This page repeats them briefly and spends its time on what is different.

### Approach 1: Close every city and search (too slow)

#### What I say out loud

> "For each city c, I search from some other city and never enter c. If I don't find all n − 1 other cities, c is necessary."

#### Intuition

This is the definition as a program.

```text
Example 2, close 6      start at 1, found: 1, 3, 2, 4, 5         5 of 7
Example 2, close 2      start at 1, found: 1, 3, 6, 4, 8, 7, 5   7 of 7
```

Notice that the goal is 7, not 8. The closed city is never found, and it must not be missed.

Roads are stored as two links each: road r has the links 2r and 2r + 1. `head[c]` is the first link of c, `next[e]` the one after e, and `to[e]` the city where e leads. The value 0 ends a list.

#### Algorithm

1. Read the roads into links.
2. For each city c: choose a start that is not c, namely 1, or 2 if c is 1. Search with a queue, and skip links that lead to c.
3. If fewer than n − 1 cities were found, c is necessary.
4. Print the count and the list.

#### Why it is correct

The search finds exactly the cities that can be reached from the start without c. If one of the other cities is missing, it has no route to the start, so c is necessary. If none is missing, any two of the others are connected through the start.

#### Dry run

Example 1, n − 1 = 4.

| Closed city | Start | Cities found | Decision |
|---|---|---|---|
| 1 | 2 | 2, 4, 5, 3 | 4: not necessary |
| 2 | 1 | 1, 4, 5, 3 | 4: not necessary |
| 3 | 1 | 1, 4, 2, 5 | 4: not necessary |
| 4 | 1 | 1, 2 | 2: necessary |
| 5 | 1 | 1, 4, 2 | 3: necessary |

It prints `2` and `4 5`.

#### Java code

```java title="Approach 1: close every city and search (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                        // head[c] = first link of c, 0 = none
        next = new int[2 * m + 2];                    // next[e] = the link after e in the same list
        to = new int[2 * m + 2];                      // road r has the links 2r and 2r + 1
        for (int e = 2; e < 2 * m + 2; e += 2) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e;      // a -> b
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;      // b -> a
        }
        int k = 0;
        StringBuilder out = new StringBuilder();
        for (int c = 1; c <= n; c++) {
            if (!splitsWithout(c, n)) continue;
            k++;
            out.append(c).append(' ');
        }
        System.out.println(k + "\n" + out);
    }

    /** Is there no route between some two other cities if city c is closed? */
    static boolean splitsWithout(int c, int n) {
        int s = c == 1 ? 2 : 1;                             // any city that is still open
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[s] = true;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (to[e] == c || seen[to[e]]) continue;
                seen[to[e]] = true;
                queue[size++] = to[e];
            }
        }
        return size < n - 1;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m)).** There are n searches, and each one looks at up to n cities and 2m links.

I counted the looks at links for a line of n cities with extra roads from city 1 to all others, so m = 2n − 3: 3,990,006 for n = 1,000 and 15,980,006 for n = 2,000. That is about 2nm. For the largest input it is about 4 · 10^10, which takes minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the links, the marks and the queue.

#### The bridge to the next approach

> "Every search walks through nearly the same map. What changes when c is closed? Only the connections *through* c. So I'd like to have one walk, and to see from it which cities depend on c. In a depth-first walk, some cities are entered below c. They came in through c. The question is whether they also have another way to the rest. That can only be a road from below c to above c. So I can look at the roads of this part of the map, and leave the rest alone."

### Approach 2: One walk, then examine each branch (too slow for deep walks)

#### What I say out loud

> "I walk depth first from city 1, and number the cities as I enter them. For each city v, entered from a city c, I look at all roads of v and of everything below v. If none of them leads higher than c, this branch is cut off when c is closed. For city 1 I count branches: if there are two or more, 1 is necessary."

#### Intuition

A **[[a6-dfs|depth-first walk]]** always goes on from the newest city, and goes back one step only when nothing new is left. The roads used to enter new cities form a tree. This is the tree for Example 2, drawn from city 1:

```text
number   city
  1      1
         |\
  2      3 \                    number 8:  2, the second branch of 1
         |
  3      6
         |\
         | \
  4, 6   8   5                  6 is left, 8 and 5 were entered from it
         |   |
  5, 7   7   4

extra roads:   7 up to 6        4 up to 3
```

Two facts about this tree are needed:

- **Extra roads lead only up or down, never across.** While a city is on the path, all its roads are tried. So the other end of each road is entered below it, or was above it already. [[cses-necessary-roads|Necessary Roads]] shows this in detail.
- **The part of v**, which means v and everything entered below it, has consecutive numbers. The part of 6 has the numbers 3 to 7. Everything entered between the start and the end of v belongs to v.

Now close city 6. The tree falls apart into a piece above (3, 1, 2) and two branches: {8, 7} and {5, 4}.

- The branch {5, 4} has a road from 4 to 3, which is above 6. It stays connected.
- The branch {8, 7} has roads to 6 only, and 6 is closed. It is cut off. So 6 is necessary.

Notice that one branch without a way out is enough. The other branches don't matter.

#### Algorithm

1. Walk depth first from city 1 with an explicit path. Store the numbers in `enter`, the city with number i in `order[i]`, the city from which v was entered in `above[v]`, and the largest number in the part of v in `last[v]`.
2. For each city v other than 1:
   - If v was entered from city 1, count one more branch of city 1.
   - Otherwise compute `highest(v)`: the smallest number to which a road leads from the part of v. If it is not smaller than the number of `above[v]`, then `above[v]` is necessary.
3. City 1 is necessary if it has at least two branches.
4. Print the marked cities.

#### Why it is correct

**A city c other than 1.** When c is closed, the cities outside the part of c are still connected along the tree. This rest is not empty, because it contains city 1. Take one branch, the part of some v entered from c. It is connected in itself. Its roads to the outside lead up only: to c, or to a city above c. There is no road across to another branch.

- If some road leads above c, the branch is connected to the rest.
- If not, the branch has no way out. Then c is necessary, since v and city 1 have no route.

So c is necessary exactly if at least one branch has no road to a number smaller than `enter[c]`.

**City 1.** Nothing is above it. Its branches are not connected with each other, because no road leads across. With two or more branches, 1 is necessary. With one branch, everything that is left is this branch, and it is connected in itself.

The road from v back to c is included in `highest(v)`. That is fine: it leads to c itself, and the comparison asks for something *smaller* than the number of c.

#### Dry run

Example 2. The numbers are: 1 has 1, 3 has 2, 6 has 3, 8 has 4, 7 has 5, 5 has 6, 4 has 7, 2 has 8.

| v | Above it | Part of v | `highest(v)` | Decision |
|---|---|---|---|---|
| 3 | 1 | | | first branch of city 1 |
| 6 | 3, number 2 | 6, 8, 7, 5, 4 | 2 (city 3) | 2 ≥ 2: 3 is necessary |
| 8 | 6, number 3 | 8, 7 | 3 (city 6) | 3 ≥ 3: 6 is necessary |
| 7 | 8, number 4 | 7 | 3 (city 6) | 3 < 4: a way past 8 |
| 5 | 6, number 3 | 5, 4 | 2 (city 3) | 2 < 3: a way past 6 |
| 4 | 5, number 6 | 4 | 2 (city 3) | 2 < 6: a way past 5 |
| 2 | 1 | | | second branch of city 1: 1 is necessary |

It prints `3` and `1 3 6`.

#### Java code

```java title="Approach 2: one walk, then examine each branch (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to;
    static int[] enter, last, order;                        // order[i] = the city with the number i

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                        // head[c] = first link of c, 0 = none
        next = new int[2 * m + 2];                    // next[e] = the link after e in the same list
        to = new int[2 * m + 2];                      // road r has the links 2r and 2r + 1
        for (int e = 2; e < 2 * m + 2; e += 2) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e;      // a -> b
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;      // b -> a
        }

        enter = new int[n + 1];                             // 1 for the first city entered, 0 = new
        last = new int[n + 1];                              // the largest number in the part of the city
        order = new int[n + 1];
        int[] above = new int[n + 1];                       // the city from which it was entered
        int[] use = head.clone();                           // use[c] = first unused link of c
        int[] path = new int[n];
        int size = 0, entered = 0;
        path[size++] = 1;
        enter[1] = ++entered;
        order[1] = 1;
        while (size > 0) {
            int v = path[size - 1], e = use[v];
            if (e == 0) {                                   // v is finished
                last[v] = entered;
                size--;
                continue;
            }
            use[v] = next[e];
            int w = to[e];
            if (enter[w] != 0) continue;
            above[w] = v;
            enter[w] = ++entered;
            order[entered] = w;
            path[size++] = w;
        }

        boolean[] necessary = new boolean[n + 1];
        int branches = 0;                                   // cities entered directly from city 1
        for (int i = 2; i <= n; i++) {
            int v = order[i];
            if (above[v] == 1) branches++;
            else if (highest(v) >= enter[above[v]]) necessary[above[v]] = true;
        }
        necessary[1] = branches > 1;
        int k = 0;
        StringBuilder out = new StringBuilder();
        for (int c = 1; c <= n; c++) {
            if (!necessary[c]) continue;
            k++;
            out.append(c).append(' ');
        }
        System.out.println(k + "\n" + out);
    }

    /** The smallest number to which a road leads from the part of v, that is, from v or a city below it. */
    static int highest(int v) {
        int best = enter[v];
        for (int i = enter[v]; i <= last[v]; i++) {
            for (int e = head[order[i]]; e != 0; e = next[e]) {
                best = Math.min(best, enter[to[e]]);
            }
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m) for the walk, plus the total size of all parts with their roads.** A city lies in its own part and in the part of each city above it. So the second step costs at most the depth of the tree for each link: **O(n · m)** in the worst case.

If the walk stays shallow, as in a star, this is fast. For a line it is not. I counted 996,004 looks at links for n = 1,000 and 3,992,004 for n = 2,000, about n². For n = 10^5 that is about 10^10.

#### Space complexity

**O(n + m)** for the links and seven arrays with about n places.

#### The bridge to the next approach

> "The part of 6 contains the part of 8, and that contains the part of 7. I read the roads of 7 for each of them. But when I know the smallest number for the part of 7, I don't need its roads again. The smallest number for the part of 8 is the minimum of the roads of 8 itself and the result for 7. So each city can compute its value from its own roads and from the values below it. In a depth-first walk, the cities below are finished first. So I can do that during the walk, and compare right away."

### Approach 3: Pass the smallest number upwards (recommended)

#### What I say out loud

> "low of v is the smallest number to which a road leads from the part of v. I update it when I use a road, and when v is finished, I pass it on to the city above. At that moment I also compare: if low of v isn't smaller than the number of the city above, that city is necessary. For city 1, I count the branches instead."

#### Intuition

`low[v]` is the same value as `highest(v)`, but it is collected step by step instead of being searched for. These are the values for Example 2:

```text
city        1   3   6   8   7   5   4   2
number      1   2   3   4   5   6   7   8
low         1   1   2   3   3   2   2   1
above it    -   1   3   6   8   6   5   1
its number  -   1   2   3   4   3   6   1
low >= ?    -  (1)  yes yes no  no  no (1)

(1) entered from city 1: counts as a branch, no comparison
```

Notice the two "yes": 6 marks the city above it, which is 3, and 8 marks the city above it, which is 6. A city never marks itself.

**The difference to roads.** Compare what is closed, and what `low[v] == enter[up]` means:

| | Road between `up` and v is closed | City `up` is closed |
|---|---|---|
| An extra road from the part of v leads to `up` | a detour, the road is not necessary | no help, `up` is gone |
| Condition for "necessary" | `low[v] > enter[up]` | `low[v] >= enter[up]` |
| The road on which v was entered | must be ignored, since it is the closed one | may be counted, it leads to `up` only |
| The start of the walk | no special rule | needs its own rule |

#### Algorithm

1. Read the roads into links.
2. Put city 1 on the path, with `enter[1] = low[1] = 1`.
3. Look at the last city v of the path. If it has an unused link to w, use it:
   - w is new: give it the next number, set `low[w] = enter[w]`, and append it to the path.
   - w has a number: `low[v]` becomes the smaller one of `low[v]` and `enter[w]`.
4. If v has no unused link, remove it from the path. If the path is empty now, stop. Otherwise let `up` be the last city of the path:
   - `low[up]` becomes the smaller one of `low[up]` and `low[v]`.
   - If `up` is city 1, count a branch. If not, and `low[v] >= enter[up]`, mark `up` as necessary.
5. City 1 is necessary if it has more than one branch.
6. Count the marks and print the marked cities.

#### Why it is correct

**`low[v]` is right when v is finished.** Every link of v was used. If it led to a city with a number, this number was taken into account. If it led to a new city w, then w has a larger number than v, so it doesn't matter for the minimum. And w was finished before v and has passed on its value. Together these are all roads of the part of v. The start value `enter[v]` doesn't change any decision: it is larger than the number of the city above.

**The decisions are the same as in Approach 2,** and there I showed that they are right: a city other than 1 is necessary exactly if one of its branches has no road to a smaller number, and city 1 exactly if it has two branches.

**The 30-second version to say to the interviewer:**

> "I walk depth first, so every road leads up or down the current path, never across. If I close a city c, the branches below it can only survive through a road that leads above c. low of v is the smallest number that the branch of v gets to. If it isn't smaller than the number of c, the branch is cut off, and c is necessary. Equal means the road ends in c itself, and c is closed. The start has nothing above it, so it's necessary exactly if it has two branches. Everything happens in one walk."

#### Dry run

Example 2. The columns `low` show the values after the step.

| Path after the step | Step | `low` of cities 1 to 8 |
|---|---|---|
| 1, 3 | 3 is new, number 2 | `1 - 2 - - - - -` |
| 1, 3, 6 | 6 is new, number 3 | `1 - 2 - - 3 - -` |
| 1, 3, 6, 8 | 8 is new, number 4 | `1 - 2 - - 3 - 4` |
| 1, 3, 6, 8 | 8–6, the road back: 3 | `1 - 2 - - 3 - 3` |
| 1, 3, 6, 8, 7 | 7 is new, number 5 | `1 - 2 - - 3 5 3` |
| 1, 3, 6, 8, 7 | 7–8: 4, then 7–6: 3 | `1 - 2 - - 3 3 3` |
| 1, 3, 6, 8 | 7 is finished: 3 < 4, fine for 8 | `1 - 2 - - 3 3 3` |
| 1, 3, 6 | 8 is finished: 3 ≥ 3, **6 is necessary** | `1 - 2 - - 3 3 3` |
| 1, 3, 6 | 6–7: number 5, no change; 6–3: 2 | `1 - 2 - - 2 3 3` |
| 1, 3, 6, 5 | 5 is new, number 6; 5–6: 3 | `1 - 2 - 3 2 3 3` |
| 1, 3, 6, 5, 4 | 4 is new, number 7; 4–5: 6, then 4–3: 2 | `1 - 2 2 3 2 3 3` |
| 1, 3, 6, 5 | 4 is finished: 2 < 6, pass 2 on to 5 | `1 - 2 2 2 2 3 3` |
| 1, 3, 6 | 5 is finished: 2 < 3, fine for 6 | `1 - 2 2 2 2 3 3` |
| 1, 3 | 6 is finished: 2 ≥ 2, **3 is necessary** | `1 - 2 2 2 2 3 3` |
| 1, 3 | 3–4: no change; 3–1: 1 | `1 - 1 2 2 2 3 3` |
| 1 | 3 is finished: first branch of city 1 | `1 - 1 2 2 2 3 3` |
| 1, 2 | 2 is new, number 8; 2–1: 1 | `1 1 1 2 2 2 3 3` |
| 1 | 2 is finished: second branch, **1 is necessary** | `1 1 1 2 2 2 3 3` |

Notice that 6 was marked while its second branch had not even been entered. That second branch would not have marked it. The program prints `3` and `1 3 6`.

#### Java code

```java title="Approach 3: pass the smallest number upwards (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];                        // head[c] = first link of c, 0 = none
        int[] next = new int[2 * m + 2];                    // next[e] = the link after e in the same list
        int[] to = new int[2 * m + 2];                      // road r has the links 2r and 2r + 1
        for (int e = 2; e < 2 * m + 2; e += 2) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e;      // a -> b
            to[e + 1] = a; next[e + 1] = head[b]; head[b] = e + 1;      // b -> a
        }

        int[] enter = new int[n + 1];                       // 1 for the first city entered, 0 = new
        int[] low = new int[n + 1];                         // smallest number that the part of the city gets to
        boolean[] necessary = new boolean[n + 1];
        int[] path = new int[n];
        int size = 0, entered = 0, branches = 0;            // branches = cities entered directly from city 1
        path[size++] = 1;
        enter[1] = low[1] = ++entered;
        while (true) {
            int v = path[size - 1], e = head[v];
            if (e != 0) {
                head[v] = next[e];                          // e is used now
                int w = to[e];
                if (enter[w] == 0) {                        // new: go there
                    enter[w] = low[w] = ++entered;
                    path[size++] = w;
                } else {                                    // the road back is included, it does no harm
                    low[v] = Math.min(low[v], enter[w]);
                }
                continue;
            }
            size--;                                         // v is finished
            if (size == 0) break;                           // it was city 1
            int up = path[size - 1];
            low[up] = Math.min(low[up], low[v]);
            if (up == 1) branches++;                        // the first city has its own rule
            else if (low[v] >= enter[up]) necessary[up] = true;     // the part of v never gets past up
        }
        necessary[1] = branches > 1;

        int k = 0;
        StringBuilder out = new StringBuilder();
        for (int c = 1; c <= n; c++) {
            if (!necessary[c]) continue;
            k++;
            out.append(c).append(' ');
        }
        System.out.println(k + "\n" + out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each city enters and leaves the path once, and each of the 2m links is used once. The list at the end takes n steps. For the largest input that is about 700,000 steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `next` and `to` with 2m + 2 places, four `int` arrays and one `boolean` array with about n places. There is no recursion.

## 5. Comparison table

n = number of cities, m = number of roads, h = the depth of the walk (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Close every city | O(n · (n + m)) | O(n · (n + m)) | O(n + m) |
| 2. Examine each branch | O(n + h · m) | O(n · m) | O(n + m) |
| 3. Pass numbers upwards | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Close every city | The definition; hard to get wrong | Up to 4 · 10^10 steps | As a reference for tests |
| 2. Examine each branch | Shows the branches and the condition separately | Reads the same roads for every city above them | To develop the idea, or if the walk is known to be shallow |
| 3. Pass numbers upwards | Linear, one walk | The start needs its own rule; `>=` must be right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 1 in one sentence. Then explain the branches with a drawing, and state the condition in words before you write `low`.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all roads: in one large round trip, no city is necessary, and with one road less, nearly all are. So Ω(n + m) is a lower bound.

**When another one is better in practice:** Approach 1 for a few hundred cities. If you want both the necessary roads and the necessary cities, extend Approach 3: one walk can answer both, if you treat the road back separately for the roads.

**Where to stop:** after Approach 3. The growth can't get better.

## 7. Interview script: code it and test it

### What I say while coding

> "Two links for each road, the numbers start at 2, and 0 ends a list. `head[v]` moves forwards when a link is used, so I can continue after coming back."

> "I don't skip the road back to the city above. It gives `low[v]` the number of that city, and the comparison is `>=`. So it makes no difference here. For necessary *roads*, I'd have to skip it."

> "When v is finished, I look at the city above, `up`. The mark goes to `up`, not to v."

> "If `up` is city 1, I only count. The comparison would always be true there, because 1 is the smallest number."

> "I use a boolean mark and count at the end. A city may be marked by several branches, and must be printed once."

### Testing out loud

**A normal case, Example 1:** the path goes 1, 4, 5, 3. City 3 is finished with low 3, the number of 5: mark 5. City 5 is finished with low 2, the number of 4: mark 4. Then 2 is entered from 4 and has a road to 1: low 1, no mark. City 1 has one branch. It prints `2` and `4 5`. Correct.

**Two cities, `2 1` / `1 2`:** one branch, no marks. It prints `0` and an empty line. Correct.

**A round trip, `3 3` / `1 2` / `2 3` / `3 1`:** the path is 1, 3, 2. City 2 has low 1, which is smaller than the number of 3. City 1 has one branch, although it has two roads. It prints `0`. Correct.

**A line, `4 3` / `1 2` / `2 3` / `3 4`:** 4 has low 3, the number of 3: mark 3. City 3 has low 2, the number of 2: mark 2. City 1 has one branch. It prints `2` and `2 3`. Correct.

**A star with the centre 4, `4 3` / `4 1` / `4 2` / `4 3`:** 4 has the number 2. The cities 3 and 2 both have low 2, and both mark 4. It prints `1` and `4`, once. Correct.

**A star with the centre 1, `4 3` / `1 2` / `1 3` / `1 4`:** three branches. It prints `1` and `1`. Correct.

**Two round trips that share city 3, `5 6` / `1 2` / `2 3` / `3 1` / `3 4` / `4 5` / `5 3`:** 3 has the number 2, and the branch {5, 4} has low 2: mark 3. The branch of 2 has low 1. It prints `1` and `3`. Correct.

**Two round trips that share city 1, `5 6` / `1 2` / `2 3` / `3 1` / `1 4` / `4 5` / `5 1`:** city 1 has four roads, but two branches. It prints `1` and `1`. Correct.

**A line of 100,000 cities:** the path is an array with 100,000 entries. All cities from 2 to 99,999 are printed, without recursion.

**Official tests:** all three approaches pass the 6 CSES tests stored with this site, which have at most 30 cities. The order of the cities differs from the stored output, so my test compares them as sets.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | "Other two cities", n = 2, any order |
| First idea | 3 min | Close and search |
| Branches | 8 min | Draw a depth-first tree, close one city, say when a branch survives |
| The start | 3 min | Why it needs its own rule |
| Code | 10 min | Path, `low`, two cases when a city is finished |
| Test | 7 min | Triangle, both stars, two round trips that share a city |
| Challenges and follow-ups | 9 min | Compare with roads, number of parts |
| Reserve | 2 min | |

**Where the time should go:** into the drawing with one closed city and its branches. Both the condition and the rule for the start can be read from it.

**If you get stuck:**

1. If you know the solution for roads, say it, and then ask for each step: "what changes if the city is gone, and not only the road?"
2. If the condition is unclear, take two triangles that share a city. Every road has a detour, but the city is necessary. That settles `>=`.
3. If `low` doesn't come to you, code Approach 2 with a separate method for a branch. Then replace the method by passing values up.

## 9. Interviewer challenges

### About the condition

#### Why does the start of the walk need a different rule?

**What they are testing:** whether you know which step of the argument fails for the start.

**How to reason:** for a normal city c, a branch without a way out is cut off from the cities *above* c. What is above the start?

**What I say:** "Nothing. For any other city, there is at least city 1 on the other side. A branch that can't get past c is cut off from it. At the start, no branch can get past, because there's no smaller number. So the comparison is always true. If I drop the special rule, the program reports city 1 every time: for Example 1 it prints 1, 4 and 5. What matters at the start is whether there are two branches, because branches are never connected with each other."

**Nuance:** two *roads* at the start are not enough. In a triangle, city 1 has two roads but only one branch, because the walk reaches the second neighbour through the first. If I count roads instead of branches, the program prints city 1 for a triangle, which is wrong.

#### When I find a road to a visited city w, may I use `low[w]` instead of `enter[w]`?

**What they are testing:** the exact meaning of `low`.

**How to reason:** `low[w]` may describe a way that starts at w. Is w still open when you use the value?

**What I say:** "No. low of v says how far the branch gets with *one* road out of it. With low of w, I would chain a second one behind it, and this chain goes through w. If w is the closed city, the chain is broken. I tried it: in Example 1, the program finds city 4 and loses city 5."

**Nuance:** for necessary *roads*, the same replacement does no harm in my tests, since a closed road doesn't stop anyone from passing through a city. That's one more reason to keep the clean definition: it works in both cases.

### About the program

#### Could you find the necessary cities from the necessary roads?

**What they are testing:** whether you see the two problems as different.

**How to reason:** look for a necessary city without a necessary road, and for a necessary road with a harmless end.

**What I say:** "Not completely. If a road is necessary, then an end that has another road is a necessary city. An end without another road isn't. But there are more: in two triangles that share a city, no road is necessary, and the shared city is. So I'd miss that one."

**Nuance:** one walk can compute both. For the roads, the link back must be ignored, and the comparison is `>`. For the cities, `>=` and the rule for the start.

#### Why don't you count the necessary cities directly when you mark them?

**What they are testing:** attention to a small trap.

**How to reason:** how many branches can mark the same city?

**What I say:** "Because several branches can mark the same city. In the star with the centre 4, both 3 and 2 mark it. If I increased a counter at the mark, the first line would be 2, although only city 4 is in the list. I tried that. So I count the marks at the end."

**Nuance:** one can count when the mark changes from false to true. Then the order of the output is the order of finding. Both are fine, since any order is accepted.

## 10. Follow-up questions the interviewer might ask

**"Into how many parts does the map fall if city c is closed?"**
Count the branches with `low[v] >= enter[c]`, and add 1 for the part above c. For the start, it is the number of its branches. With one counter per city, this is still O(n + m) time and space.

**"How many pairs of cities are separated by closing c?"**
Also compute the size of each part during the walk. The cut-off branches have sizes s₁, s₂, …, and the rest has n − 1 − (their sum) cities. Go through these sizes, and add each one times the sum of those before it. O(n + m) in total, and the result needs a `long`.

**"Answer many questions: can I get from a to b without city c?"**
A search for each question costs O(q · (n + m)). With the entry numbers and `low` values from this page, one can decide in which branch below c the cities a and b lie, and whether this branch gets past c. That takes O(log n) per question after O(n log n) preparation. See [[cses-forbidden-cities|Forbidden Cities]].

**"The roads are one-way. Which cities lie on every route from 1 to n?"**
In a directed graph, roads across between branches exist, so the argument from this page fails. The question needs another method, which can also be O(n + m). See [[cses-critical-cities|Critical Cities]].

**"Which groups of cities stay connected if any one city is closed?"**
These groups are called biconnected components. Keep a second stack of roads during the walk. Whenever a branch does not get past `up`, the roads on the stack since the branch was entered are one group. Two groups share at most one city, and shared cities are necessary. O(n + m) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking both ends of every necessary road.** City 2 in Example 2 has a necessary road, but nobody passes through it.
- **"A city whose roads are all on round trips is safe."** Two round trips may share this one city. In Example 2, that is city 6.
- **Taking the city with the most roads.** In a round trip with all possible extra roads, every city has many roads, and none is necessary.
- **Forgetting that the closed city doesn't count.** In Approach 1, comparing with n instead of n − 1 makes every city necessary: Example 1 gives 5 (verified).

### Implementation mistakes

> [!MISTAKE] The comparison for roads, used for cities
> With `low[v] > enter[up]`, Example 1 gives `0`, and Example 2 gives only city 1 (verified). In this program, `low[v]` includes the road back to `up`, so it can never be larger than `enter[up]`.

- **No rule for the start.** Then city 1 is always in the list. For two cities with one road, the output is `1` and `1` instead of `0` (verified).
- **Counting the roads of the start instead of its branches.** A triangle then gives city 1 (verified).
- **`low[w]` instead of `enter[w]`.** Example 1 gives only city 4 (verified).
- **Marking v instead of `up`.** The branch of v is cut off, but it is the city above that cuts it off.
- **Printing a city once per branch.** Collect marks first, then print.
- **Recursion.** The path can have 100,000 cities. On [[cses-necessary-roads|Necessary Roads]], a similar recursive version failed at 20,000 cities with default settings.

## 12. Pattern recognition

**The pattern:** a depth-first walk with entry numbers and `low` values, asked about cities. Close a city and look at the branches below it: each one either has a road that leads past the city, or it is cut off.

**Signals in the problem statement:**

- "If this place fails, are the others still connected?"
- An undirected graph and a yes or no for every node.
- "Must every route from a to b go through c?"
- Words like "hub", "critical", "single point of failure".

**Related problems in this list:**

- [[cses-necessary-roads|Necessary Roads]]: the same walk for roads. Do both on the same day and compare.
- [[cses-forbidden-cities|Forbidden Cities]]: many questions with a closed city.
- [[cses-critical-cities|Critical Cities]]: cities on every route in a directed graph.
- [[cses-network-renovation|Network Renovation]]: repairs a network with weak connections.
- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: `low` values for directed graphs.

**Takeaway:** for a road, a way back to the city above is good enough. For a city, the way must lead past it. That is the whole difference between `>` and `>=`.

## 13. 60-second revision card

**Key insight:** in a depth-first walk, no road leads across between branches. So a city c other than the start is necessary exactly if some branch below it has no road to a city above c. The start is necessary exactly if it has two branches.

**Invariant:** when v is finished, `low[v]` is the smallest number to which a road leads from v or from below v.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Necessary Cities with entry numbers and low values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2];
        for (int e = 2; e < 2 * m + 2; e++) {               // links e and e ^ 1 are one road
            to[e ^ 1] = read(in);
            next[e] = head[to[e ^ 1]];
            head[to[e ^ 1]] = e;
        }
        int[] enter = new int[n + 1], low = new int[n + 1], path = new int[n];
        boolean[] necessary = new boolean[n + 1];
        int size = 1, entered = 1, branches = 0;
        path[0] = enter[1] = low[1] = 1;
        while (true) {
            int v = path[size - 1], e = head[v];
            if (e != 0) {
                head[v] = next[e];
                int w = to[e];
                if (enter[w] == 0) {
                    enter[w] = low[w] = ++entered;
                    path[size++] = w;
                } else low[v] = Math.min(low[v], enter[w]);
                continue;
            }
            if (--size == 0) break;
            int up = path[size - 1];
            low[up] = Math.min(low[up], low[v]);
            if (up == 1) branches++;
            else if (low[v] >= enter[up]) necessary[up] = true;
        }
        necessary[1] = branches > 1;
        int k = 0;
        StringBuilder out = new StringBuilder();
        for (int c = 1; c <= n; c++) {
            if (!necessary[c]) continue;
            k++;
            out.append(c).append(' ');
        }
        System.out.println(k + "\n" + out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `low[v] >= enter[up]`, and the mark goes to `up`.
- The start: count branches, not roads.
- `enter[w]` for a visited city, never `low[w]`.
- Mark first, count and print at the end.

**What to say in one breath:** "One depth-first walk with numbers. low is the smallest number that a branch gets to. If a branch doesn't get to a smaller number than the city above it, that city is necessary. The start has nothing above it, so it's necessary if it has two branches. Each road is used twice, so it's linear, and the path is an array."
