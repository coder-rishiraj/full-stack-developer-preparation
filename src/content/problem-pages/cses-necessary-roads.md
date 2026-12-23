---
problemId: cses-necessary-roads
title: Necessary Roads
source: cses
sourceUrl: https://cses.fi/problemset/task/2076
difficulty: hard
patterns: [advanced, graphs, dfs, bridges, low-link]
relatedLessons: [a8-bridges, a6-dfs, a8-bfs, a8-connected-components, a8-graph-representation, a5-stack]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n cities and m roads. The roads can be used in both directions, and you can get from every city to every other city.

A road is **necessary** if this is no longer true when the road is closed: then there are two cities without a route between them. Find all necessary roads. Print how many there are, and then the roads, one per line, as the two cities at their ends. The order of the roads is free.

**Example 1** (the CSES example)

- Input: `5 5`, then the roads `1 2`, `1 4`, `2 4`, `3 5`, `4 5`
- Output: `2`, then `3 5` and `4 5`
- Why: without the road 4–5, the cities 3 and 5 are cut off. Without 3–5, city 3 is cut off. If one of the other three is closed, you can go round the other way through 1, 2 and 4.

**Example 2** (an extra example)

- Input: `8 9`, then the roads `1 2`, `2 3`, `3 1`, `3 4`, `4 5`, `5 6`, `6 7`, `7 4`, `6 8`
- Output: `2`, then `3 4` and `6 8`
- Why: 1, 2, 3 form a round trip, and so do 4, 5, 6, 7. Only the road between the two round trips and the road to city 8 have no detour.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n. Every road connects two different cities, and there is at most one road between two cities.
- There is a route between any two cities.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say which end of a road comes first. In the official test data, some roads are printed the other way round than in the input. So both ways are accepted here.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct slow solution takes a few minutes. The fast one rests on one idea that is worth finding yourself.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2 and mark the necessary roads. Say for each other road what the detour is.
3. Write down a first solution. How many steps does it need for 100,000 cities and 200,000 roads?
4. Take a pencil and walk through your drawing without lifting it, always to a new city if there is one, otherwise one step back. Which roads did you never use to enter a new city? Where do they lead?
5. Write a fast solution. Test it with both examples and with a line of 100,000 cities.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a road has a detour, the road and the detour together form a round trip. So which roads are you looking for, in terms of round trips?

> [!HINT] Hint 2: the kind of tool you need
> Walk through the cities depth first and number them in the order in which you enter them. Every road that does not lead to a new city leads back to a city on your current path. How far up do such roads get you?

> [!HINT] Hint 3: almost the whole plan
> For each city v, compute the smallest number that can be reached from v or from any city entered below v, by using one single extra road. Do not count the road on which you came to v. When v is finished, compare this value with the number of the city before v on the path. If it is larger, the road between the two is necessary. Avoid recursion, since a path may have 100,000 cities.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2 roads, Example 2 gives 2 roads
- [ ] Two cities with one road give 1 road
- [ ] A round trip through all cities gives 0
- [ ] In a line, every road is necessary
- [ ] A line of 100,000 cities is fast and does not crash

## 3. Interview script: understand the problem (≈3 min)

**Me:** The roads can be used in both directions, and at the start everything is connected. I close one road at a time, and it's open again before I close the next?

**Interviewer:** Yes. Each road is judged alone.

**Me:** So two roads that are harmless one by one may be a problem together, but that's not asked?

**Interviewer:** Not asked.

**Me:** "No route between some two cities": must I find these cities?

**Interviewer:** No, only the roads.

**Me:** It's enough to look at the two ends of the closed road, I think. If there's still a route between the ends, then every trip that used the road can take this route instead. Let me draw Example 2.

```mermaid title="Example 2: the two necessary roads are thick"
flowchart LR
    C1["1"] --- C2["2"]
    C2 --- C3["3"]
    C3 --- C1
    C3 ===|necessary| C4["4"]
    C4 --- C5["5"]
    C5 --- C6["6"]
    C6 --- C7["7"]
    C7 --- C4
    C6 ===|necessary| C8["8"]
```

**Me:** If 5–6 is closed, I go from 5 over 4 and 7 to 6. That's a detour, and together with the road it's a round trip. For 3–4 there's nothing like that. So a road is necessary exactly if no round trip uses it.

**Interviewer:** Good. Does the order of the output matter?

**Me:** The statement says any order. What about the two cities in a line?

**Interviewer:** Take either order here.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | One search per road would be up to 6 · 10^10 steps. I need a constant number of passes. |
| There is a route between any two cities | One walk from city 1 visits everything. |
| At most one road between two cities, no road from a city to itself | A second road between the same cities would be a detour. That can't happen here. |
| n ≥ 2, m ≥ 1 | There is always at least one road. |
| Roads in any order | I can print a road as soon as I know that it is necessary. |
| Time limit 1 s | Fast input for up to 400,002 numbers, one `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One road is closed at a time | Each road gets its own yes or no. |
| Either end of a road may be printed first | I don't have to remember how the road was given. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If no road is necessary, I print `0` and nothing else | The first line is the number of roads, and no roads follow. |
| A path may visit all 100,000 cities one after the other | The statement does not limit the shape. I plan without recursion. |

### Edge cases I will keep in mind

- Two cities and one road: this road is necessary.
- One round trip: no necessary road.
- A line: all roads.
- A star whose centre is not city 1: all roads.
- Two round trips that share a city: none.
- Two round trips joined by one road that starts at city 1: only this road.
- A line of 100,000 cities, without a crash.

## 4. Think out loud: from first idea to best solution

> "I can close each road and search. That's n plus m steps for each road. Then I see that most roads are not even candidates: if I fix a set of roads that connects everyone, all others are superfluous. Among the fixed ones, a road is saved if some extra road leads around it. If I build the fixed set with a depth-first walk, all extra roads lead straight up. Then I only need to know, for each city, how far up the part below it gets. One number per city is enough."

In general graph language, a necessary road is a **[[a8-bridges|bridge]]**: an edge whose removal splits the graph. This fact is used in every approach:

**A road is necessary exactly if it lies on no round trip.** Here, a round trip uses no road twice. If there is a detour between the two ends of a road, the detour and the road form a round trip. And if a round trip contains the road, the rest of the trip is a detour. With a detour, every trip that used the road is still possible. Without one, the two ends of the road themselves are cut off from each other.

### Approach 1: Close every road and search (too slow)

#### What I say out loud

> "For each road, I search from city 1 and ignore that road. If I don't find all n cities, the road is necessary."

#### Intuition

This is the definition as a program.

```text
Example 2, close 3-4           found: 1, 3, 2                       3 of 8
Example 2, close 4-5           found: 1, 3, 2, 4, 7, 6, 8, 5        8 of 8
                                       5 is found over 7 and 6
```

Notice that one search from city 1 is enough. If all cities are found from city 1, then any two cities are connected through city 1.

**The roads in arrays.** Each road is stored as two links, one for each direction. Road r has the links 2r and 2r + 1. So link e belongs to the road e / 2, and `e ^ 1` is the same road in the other direction: `^ 1` flips the last bit, which turns 6 into 7 and 7 into 6. `head[c]` is the first link of city c, `next[e]` the link after e in the same list, and `to[e]` the city where e leads. The value 0 ends a list, and for that reason the roads are numbered from 1.

#### Algorithm

1. Read the roads into links.
2. For each road, search from city 1 with a queue. Skip both links of the closed road.
3. If fewer than n cities were found, write down the road.
4. Print the number of roads and the roads.

#### Why it is correct

The search finds exactly the cities that can be reached without the closed road. If one is missing, there is no route between it and city 1, so the road is necessary. If none is missing, every pair of cities is connected through city 1.

#### Dry run

Example 1.

| Closed road | Cities found, in order | Decision |
|---|---|---|
| 1–2 | 1, 4, 5, 2, 3 | all 5: not necessary |
| 1–4 | 1, 2, 4, 5, 3 | all 5: not necessary |
| 2–4 | 1, 4, 2, 5, 3 | all 5: not necessary |
| 3–5 | 1, 4, 2, 5 | 3 is missing: necessary |
| 4–5 | 1, 4, 2 | 3 and 5 are missing: necessary |

It prints `2`, `3 5` and `4 5`.

#### Java code

```java title="Approach 1: close every road and search (only for small inputs)"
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
        for (int road = 1; road <= m; road++) {
            if (connectedWithout(road, n)) continue;
            k++;
            out.append(to[2 * road + 1]).append(' ').append(to[2 * road]).append('\n');
        }
        System.out.print(k + "\n" + out);
    }

    /** Can city 1 still reach all n cities if the given road is closed? */
    static boolean connectedWithout(int road, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[1] = true;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (e / 2 == road || seen[to[e]]) continue;
                seen[to[e]] = true;
                queue[size++] = to[e];
            }
        }
        return size == n;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · (n + m)).** There are m searches, and each one looks at up to n cities and 2m links.

I counted the looks at links for a line of n cities with extra roads from city 1 to all others, so m = 2n − 3: 7,976,018 for n = 1,000, and 31,952,018 for n = 2,000. That is about 2m². For m = 2 · 10^5 it is 8 · 10^10, many minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the links, the marks and the queue.

#### The bridge to the next approach

> "In Example 2, I close 2–3 and find that everything still works. Did I need a search for that? My search from city 1 never needed 2–3 in the first place: it had found 2 and 3 on other roads before. The roads on which a search finds new cities connect everyone, and there are only n − 1 of them. If I close any other road, these n − 1 are still there. So only they can be necessary."

### Approach 2: Test only the roads of a tree (still too slow)

#### What I say out loud

> "I search once from city 1 and remember the road on which each other city was found. These n − 1 roads form a tree. A road outside the tree can't be necessary. For each tree road, I search as before."

#### Intuition

A **tree** is a set of roads that connects everything without a round trip. A tree that contains all cities is called a **spanning tree**. The other roads are called **extra roads** on this page.

```mermaid title="Example 2: tree of the first search (thick), extra roads dotted"
flowchart TD
    C1["1"] === C3["3"]
    C1 === C2["2"]
    C3 === C4["4"]
    C4 === C7["7"]
    C4 === C5["5"]
    C7 === C6["6"]
    C6 === C8["8"]
    C2 -.- C3
    C5 -.- C6
```

Notice that the seven thick roads already connect all eight cities. Closing 2–3 or 5–6 changes nothing for them.

#### Algorithm

1. Search from city 1. Whenever a city is found for the first time, store the road.
2. For each of the n − 1 stored roads, do the same test as in Approach 1.
3. Print the roads that failed.

#### Why it is correct

If an extra road is closed, all tree roads are still open, and they connect all cities. So extra roads are never necessary, and it is right to leave them out. Tree roads are tested by the definition.

#### Dry run

Example 2. The tree roads are tested in the order in which the first search used them.

| Closed road | Cities found, in order | Decision |
|---|---|---|
| 3–1 | 1, 2, 3, 4, 7, 5, 6, 8 | not necessary |
| 1–2 | 1, 3, 4, 2, 7, 5, 6, 8 | not necessary |
| 3–4 | 1, 3, 2 | necessary |
| 7–4 | 1, 3, 2, 4, 5, 6, 8, 7 | not necessary |
| 4–5 | 1, 3, 2, 4, 7, 6, 8, 5 | not necessary |
| 6–7 | 1, 3, 2, 4, 7, 5, 6, 8 | not necessary |
| 6–8 | 1, 3, 2, 4, 7, 5, 6 | necessary |

It prints `2`, `3 4` and `6 8`. The roads 2–3 and 5–6 were not tested.

#### Java code

```java title="Approach 2: test only the roads of a tree (only for small inputs)"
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
        for (int road : treeRoads(n)) {
            if (connectedWithout(road, n)) continue;
            k++;
            out.append(to[2 * road + 1]).append(' ').append(to[2 * road]).append('\n');
        }
        System.out.print(k + "\n" + out);
    }

    /** The n - 1 roads on which a search from city 1 finds the other cities. They connect everyone. */
    static int[] treeRoads(int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n], roads = new int[n - 1];
        int size = 0;
        seen[1] = true;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (seen[to[e]]) continue;
                seen[to[e]] = true;
                roads[size - 1] = e / 2;
                queue[size++] = to[e];
            }
        }
        return roads;
    }

    /** Can city 1 still reach all n cities if the given road is closed? */
    static boolean connectedWithout(int road, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[1] = true;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (e / 2 == road || seen[to[e]]) continue;
                seen[to[e]] = true;
                queue[size++] = to[e];
            }
        }
        return size == n;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m)).** There are n − 1 searches instead of m. For the graph from Approach 1, I counted 3,990,006 looks for n = 1,000 and 15,980,006 for n = 2,000. That is half of the work before, and still grows with n². For the largest input it is about 10^5 · 4 · 10^5 = 4 · 10^10.

#### Space complexity

**O(n + m)**, as before.

#### The bridge to the next approach

> "Now I know the candidates. But I still ask each one with a full search, 'is there a detour?'. Let me turn the question round and ask the extra roads. An extra road between a and b, together with the tree route from a to b, is a round trip. So this extra road saves all tree roads on that route. If I mark them for every extra road, the unmarked ones are necessary. The route between two cities in a tree can go up and down again, which is a bit of work. Can I choose the tree so that it only goes up?"

### Approach 3: Let every extra road save the roads around it (too slow for long routes)

#### What I say out loud

> "I build the tree with a depth-first walk. Then every extra road leads from a city to one that is above it on the current path. When I meet such a road, I walk up the path and mark all roads in between as saved. In the end, the tree roads without a mark are necessary."

#### Intuition

A **[[a6-dfs|depth-first search]]** goes on from the newest city as long as there is an unused road to a new city. Only when nothing is left does it go one step back. The current path always leads from city 1 to the city where I stand.

**Extra roads only lead up or down, never across.** Take an extra road between v and w, and let v be the one that was entered first. While v is on the path, all roads of v are tried, including the one to w. So w is entered at the latest then, somewhere below v. This means that v is on the path from city 1 to w.

```text
Example 2, depth-first walk from city 1

        1
        |   \                        2-1 is an extra road:
        3    :                       saves the roads above 2 and 3
       / \   :
      |   2..:
      |
      4 ......                       5-4 is an extra road:
      |      :                       saves the roads above 5, 6 and 7
      7      :
      |      :
      6      :
     / \     :
    8   5 ...:                       not saved: above 4, above 8
```

Notice that the two dotted roads only connect a city with one above it on the same line. Compare that with the tree in Approach 2: there, the extra road 5–6 connected two different branches.

"The road above v" is the tree road on which v was entered. So one mark per city is enough.

#### Algorithm

1. Walk depth first from city 1 with an explicit path. `head[v]` is the first *unused* link of v, so that I can go on where I stopped when I come back to v.
2. For the next unused link from v to w:
   - w is new: number it in `enter`, store the link in `arrive[w]`, and append w to the path.
   - It is the link back on the road on which I came: ignore it.
   - w was entered before v: this is an extra road up to w. Go from v up to w, and set `saved` for each city on the way, except w.
   - w was entered after v: this extra road was handled from the other end already.
3. If v has no unused link, remove it from the path.
4. For each city from 2 to n without the mark `saved`, print the road above it.

#### Why it is correct

- **Saved roads are not necessary:** the tree roads between v and w and the extra road form a round trip.
- **Unsaved roads are necessary:** suppose that the road above x has a detour. The detour starts at x and leads to the city above x, so at some point it leaves the part of the tree that hangs below x (with x itself). It doesn't use the road above x, so it leaves on an extra road. Extra roads lead only up or down. So this one goes from a city below x to a city above x. Then the program marked all roads in between, and the road above x is one of them.

#### Dry run

Example 2. The path is written from city 1 on.

| Path | Road | What happens | New marks |
|---|---|---|---|
| 1, 3, 4, 7, 6 | 6–8 | 8 is new, and is finished at once | |
| 1, 3, 4, 7, 6, 5 | 5–4 | extra road up to 4 | 5, 6, 7 |
| 1, 3, 2 | 2–1 | extra road up to 1 | 2, 3 |

The cities 4 and 8 have no mark. The program prints `2`, `3 4` and `6 8`.

#### Java code

```java title="Approach 3: let every extra road save the roads around it (only for small inputs)"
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
        int[] arrive = new int[n + 1];                      // the link on which the city was entered
        boolean[] saved = new boolean[n + 1];               // the road above this city lies on a round trip
        int[] path = new int[n];
        int size = 0, entered = 0;
        path[size++] = 1;
        enter[1] = ++entered;
        while (size > 0) {
            int v = path[size - 1], e = head[v];
            if (e == 0) {                                   // v is finished
                size--;
                continue;
            }
            head[v] = next[e];                              // e is used now
            int w = to[e];
            if (enter[w] == 0) {                            // new: go there
                enter[w] = ++entered;
                arrive[w] = e;
                path[size++] = w;
            } else if (e != (arrive[v] ^ 1) && enter[w] < enter[v]) {   // an extra road up to w
                markUp(v, w, to, arrive, saved);
            }
        }
        int k = 0;
        StringBuilder out = new StringBuilder();
        for (int v = 2; v <= n; v++) {
            if (saved[v]) continue;
            k++;
            out.append(to[arrive[v] ^ 1]).append(' ').append(v).append('\n');
        }
        System.out.print(k + "\n" + out);
    }

    /** Every tree road between v and the higher city w is on a round trip with the extra road v - w. */
    static void markUp(int v, int w, int[] to, int[] arrive, boolean[] saved) {
        for (int x = v; x != w; x = to[arrive[x] ^ 1]) {
            saved[x] = true;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m)** in the worst case. The walk itself takes O(n + m): each city is on the path once, and each link is used once. But each extra road can mark up to n − 1 roads.

A bad case: a line of n cities, and n/4 extra roads from the first quarter to the last quarter. Each one marks 3n/4 roads. I counted 187,500 marks for n = 1,000, 750,000 for n = 2,000 and 3,000,000 for n = 4,000. For n = 10^5 that would be about 1.9 · 10^9. With more extra roads it gets worse.

#### Space complexity

**O(n + m)** for the links and four arrays with n places. No recursion.

#### The bridge to the next approach

> "In the bad case, the same roads are marked again and again. What do I need for one tree road, the one above v? Only a yes or no: does some extra road lead from the part below v to a city above v? If several do, the one that gets highest is enough. And 'highest' means the smallest entry number. So each city should know one number: how high its part gets. The part below v consists of v and the parts of the cities entered from v. So I can compute this number from theirs, when v is finished. Then no extra road has to walk at all."

### Approach 4: Remember how far up each part gets (recommended)

#### What I say out loud

> "Each city gets a number when I enter it. low of v is the smallest number that I can get to from v or from below v with one extra road. When v is finished, I pass its low value to the city before it on the path. And if low of v is larger than the number of that city, nothing below v gets around the road between them. So that road is necessary."

#### Intuition

Two numbers for each city v:

- `enter[v]`: when was v entered? City 1 has 1, the next city 2, and so on. On a path, the numbers grow from top to bottom. So "higher up" means "smaller number".
- `low[v]`: the smallest `enter` value among v, all cities below v, and all cities to which an extra road leads from v or from below v.

The value `low[v]` answers the question from the bridge. Look at the road between `up` and v:

```text
   up       enter = 5
    |  <--- is this road necessary?
    v       enter = 6
   / \
  .   .     the part below v, with the numbers 6, 7, 8, ...

low[v] = 6 or more    no extra road leaves the part         necessary
low[v] = 5            an extra road leads to "up" itself    a detour
low[v] < 5            an extra road leads even higher       a detour
```

Notice the middle case. If an extra road leads exactly to `up`, that is already a detour. So the condition for "necessary" is `low[v] > enter[up]`, and not `>=`.

These are the final values for Example 2:

```text
city       1   3   4   7   6   8   5   2
enter      1   2   3   4   5   6   7   8
low        1   1   3   3   3   6   3   1
above it   -   1   3   4   7   6   6   3      the city before it on the path
enter      -   1   2   3   4   5   5   2      of that city
                   ^           ^
                   3 > 2       6 > 5          the roads 3-4 and 6-8
```

Notice how the value 3 travels up. Only city 5 has the extra road to 4. But 6 and 7 have the same `low`, because 5 is below them.

#### Algorithm

1. Read the roads into links, two for each road.
2. Put city 1 on the path, with `enter[1] = low[1] = 1`.
3. While the path is not empty, look at its last city v.
4. If v has an unused link to a city w, use it:
   - It is the road on which I came to v: ignore it.
   - w is new: give it the next number, set `low[w] = enter[w]`, and append w to the path.
   - w has a number: `low[v]` becomes the smaller one of `low[v]` and `enter[w]`.
5. If v has no unused link, it is finished. Remove it from the path. Let `up` be the last city of the path now.
   - `low[up]` becomes the smaller one of `low[up]` and `low[v]`.
   - If `low[v] > enter[up]`, the road between `up` and v is necessary.

An extra road is seen twice, once from each end. From the lower end, it leads up and may lower `low`. From the upper end, it leads to a city with a larger number, and changes nothing.

#### Why it is correct

**`low` is right when a city is finished.** By then, all roads of v were used, so every extra road at v was counted. Every city entered from v is finished too and has passed on its value. Together with `enter[v]`, the value from the start, that is everything in the definition.

**The condition is right.** Let v be entered from `up`, and call v with everything below it the part of v.

- Suppose `low[v] <= enter[up]`. All cities in the part of v were entered after `up`, so they have larger numbers. Therefore the small value comes from an extra road that leads from the part of v to a city outside. Extra roads lead only up or down, as shown in Approach 3. So the target is on the path to v: it is `up` or a city above it. From there, one gets to `up` along the tree without the road in question. That is a detour, and the road is not necessary.
- Suppose `low[v] > enter[up]`. A detour would have to leave the part of v on an extra road, to `up` or to a city above it. Such a city has a number of at most `enter[up]`, and `low[v]` would be at most that. So there is no detour, and the road is necessary.

**No other road is necessary,** since extra roads never are.

**The 30-second version to say to the interviewer:**

> "A road is necessary exactly if it's on no round trip. I walk depth first, so every road that doesn't enter a new city leads to a city above me on the path. For each city, low is the highest point that can be reached from its part with one such road. When a city is finished, I compare its low value with the number of the city before it. If it's larger, no road leaves the part except the one I came on. So that road is necessary. Each road is used twice, so it's linear."

#### Dry run

Example 2. The columns `low` show the values after the step.

| Path after the step | Step | `low` of cities 1 to 8 |
|---|---|---|
| 1, 3 | 3 is new, number 2 | `1 - 2 - - - - -` |
| 1, 3, 4 | 4 is new, number 3 | `1 - 2 3 - - - -` |
| 1, 3, 4, 7 | 7 is new, number 4 | `1 - 2 3 - - 4 -` |
| 1, 3, 4, 7, 6 | 6 is new, number 5 | `1 - 2 3 - 5 4 -` |
| 1, 3, 4, 7, 6, 8 | 8 is new, number 6 | `1 - 2 3 - 5 4 6` |
| 1, 3, 4, 7, 6 | 8 is finished: 6 > 5, **6–8 is necessary** | `1 - 2 3 - 5 4 6` |
| 1, 3, 4, 7, 6, 5 | 5 is new, number 7 | `1 - 2 3 7 5 4 6` |
| 1, 3, 4, 7, 6, 5 | 5–4 is an extra road, 4 has the number 3 | `1 - 2 3 3 5 4 6` |
| 1, 3, 4, 7, 6 | 5 is finished: 3 ≤ 5, pass 3 on to 6 | `1 - 2 3 3 3 4 6` |
| 1, 3, 4, 7 | 6 is finished: 3 ≤ 4, pass 3 on to 7 | `1 - 2 3 3 3 3 6` |
| 1, 3, 4 | 7 is finished: 3 ≤ 3, a detour ends in 4 itself | `1 - 2 3 3 3 3 6` |
| 1, 3, 4 | 4–5 seen from above, number 7: no change | `1 - 2 3 3 3 3 6` |
| 1, 3 | 4 is finished: 3 > 2, **3–4 is necessary** | `1 - 2 3 3 3 3 6` |
| 1, 3, 2 | 2 is new, number 8 | `1 8 2 3 3 3 3 6` |
| 1, 3, 2 | 2–1 is an extra road, 1 has the number 1 | `1 1 2 3 3 3 3 6` |
| 1, 3 | 2 is finished: 1 ≤ 2, pass 1 on to 3 | `1 1 1 3 3 3 3 6` |
| 1 | 3 is finished: 1 ≤ 1 | `1 1 1 3 3 3 3 6` |
| 1 | 1–2 seen from above: no change | `1 1 1 3 3 3 3 6` |
| empty | 1 is finished, nothing is above it: stop | `1 1 1 3 3 3 3 6` |

The steps in which the road back is ignored are left out. The program prints `2`, `6 8` and `3 4`.

#### Java code

```java title="Approach 4: remember how far up each part gets (recommended)"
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
        int[] low = new int[n + 1];                         // see the text: how far up the part below v gets
        int[] arrive = new int[n + 1];                      // the link on which the city was entered
        int[] path = new int[n];
        int size = 0, entered = 0, k = 0;
        StringBuilder out = new StringBuilder();
        path[size++] = 1;
        enter[1] = low[1] = ++entered;
        while (size > 0) {
            int v = path[size - 1], e = head[v];
            if (e != 0) {
                head[v] = next[e];                          // e is used now
                int w = to[e];
                if (e == (arrive[v] ^ 1)) continue;         // the road on which we came
                if (enter[w] == 0) {                        // new: go there
                    arrive[w] = e;
                    enter[w] = low[w] = ++entered;
                    path[size++] = w;
                } else {                                    // an extra road: a way up to w
                    low[v] = Math.min(low[v], enter[w]);
                }
                continue;
            }
            size--;                                         // v is finished
            if (size == 0) break;                           // it was city 1
            int up = path[size - 1];
            low[up] = Math.min(low[up], low[v]);
            if (low[v] > enter[up]) {                       // nothing below gets past this road
                k++;
                out.append(up).append(' ').append(v).append('\n');
            }
        }
        System.out.print(k + "\n" + out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each city is appended to the path once and removed once. Each of the 2m links is used once, because `head[v]` only moves forwards. Each step costs a constant number of operations. For the largest input that is about 600,000 steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `next` and `to` with 2m + 2 places, and five arrays with about n places. For the largest input, that is about 1.3 million `int` values, or about 5 MB. There is no recursion.

## 5. Comparison table

n = number of cities, m = number of roads. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Close every road | O(m · (n + m)) | O(m · (n + m)) | O(n + m) |
| 2. Only tree roads | O(n · (n + m)) | O(n · (n + m)) | O(n + m) |
| 3. Extra roads save tree roads | O(n + m + total length of the routes) | O(n · m) | O(n + m) |
| 4. How far up each part gets | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Close every road | The definition; an ordinary search | Up to 8 · 10^10 steps | As a reference for tests |
| 2. Only tree roads | A small change with a useful insight | Still quadratic | As a step on the way, or if m is much larger than n and n is small |
| 3. Extra roads save tree roads | No `low` values; easy to picture | Marks the same roads again and again | If the walk never gets deep |
| 4. How far up each part gets | Linear, one walk | The conditions must be exactly right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Mention Approach 1 in one sentence. Then say "necessary means: on no round trip", and that in a depth-first walk all other roads lead up. From there, `low` is a small step.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all roads: in one large round trip, every road is needed to know that no road is necessary. So Ω(n + m) is a lower bound.

**When another one is better in practice:** for a few hundred cities, Approach 1 is fine, and it is hard to get wrong. It is also the best test for Approach 4.

**Where to stop:** after Approach 4. Some versions use one array less, but the growth stays the same.

## 7. Interview script: code it and test it

### What I say while coding

> "Each road becomes two links with the numbers 2r and 2r + 1. So the other direction of link e is `e ^ 1`. I start at 2, because 0 means the end of a list."

> "`head[v]` moves forwards when I use a link. When I come back to v, I go on with the next one. That replaces the position that a recursive call would remember."

> "I ignore the link back on the road on which I came. For city 1, `arrive` is 0, and `0 ^ 1` is 1. No link has the number 1, so nothing is ignored there."

> "For a city that has a number, I take `enter[w]`. I also do that when w is below v. That's harmless, because its number is larger than mine."

> "When v is finished, there are two actions: pass `low` on, and compare. City 1 has nobody above it, so there I stop."

### Testing out loud

**A normal case, Example 1:** the path goes 1, 4, 5, 3. City 3 is finished with low 4, and 5 has the number 3: 4 > 3, so 5–3 is necessary. City 5 has low 3, and 4 has the number 2: 3 > 2, so 4–5 is necessary. Then 2 is entered from 4 and finds the extra road to 1, so its low is 1. City 4 gets 1 as well. It prints `2`, `5 3`, `4 5`. Correct.

**Two cities, `2 1` / `1 2`:** 2 is finished with low 2, and 2 > 1. It prints `1` and `1 2`. Correct.

**A round trip, `3 3` / `1 2` / `2 3` / `3 1`:** the path is 1, 3, 2. City 2 finds the extra road to 1. All low values become 1. It prints `0`. Correct.

**A line, `4 3` / `1 2` / `2 3` / `3 4`:** no extra roads, so each low value is the city's own number, which is larger than the one above. It prints `3`, then `3 4`, `2 3`, `1 2`. Correct.

**A star with the centre 3, `4 3` / `3 1` / `3 2` / `3 4`:** 4 and 2 are entered from 3, and 3 from 1. It prints `3`, then `3 4`, `3 2`, `1 3`. Correct.

**Two round trips that share city 3, `5 6` / `1 2` / `2 3` / `3 1` / `3 4` / `4 5` / `5 3`:** city 4 finds the extra road to 3, which has the number 2. So 4 and 5 have low 2. For 5, the city above is 3: 2 > 2 is false. That is the case "equal". It prints `0`. Correct.

**Two round trips joined by a road, `6 7` / `1 2` / `2 3` / `3 1` / `4 5` / `5 6` / `6 4` / `1 4`:** 4 is finished with low 2, and city 1 has the number 1: 2 > 1. It prints `1` and `1 4`. Correct.

**A line of 100,000 cities:** the path is an array with 100,000 entries. It prints all 99,999 roads, without recursion.

**Official tests:** all four approaches pass the 3 CSES tests stored with this site. They have 10 to 13 cities. The roads come in another order than in the stored output, so my test compares them as sets.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One road at a time, any order, connected at the start |
| First idea | 4 min | Close and search; necessary means on no round trip |
| The tree | 5 min | Only tree roads; depth-first walk, extra roads lead up |
| `low` | 7 min | Definition, how to compute it, the comparison |
| Code | 10 min | Links in pairs, path, two actions at the end of a city |
| Test | 6 min | Two cities, a round trip, two round trips that share a city |
| Challenges and follow-ups | 8 min | `>` or `>=`, the road back, cities instead of roads |
| Reserve | 2 min | |

**Where the time should go:** into the definition of `low`. Write it on the board as a sentence. Every line of the code can be checked against it.

**If you get stuck:**

1. Draw the tree of a depth-first walk with the extra roads as dotted lines. Ask for one tree road which dotted line goes around it.
2. If you can't get to `low`, code Approach 3. It is correct, and the step from "mark all" to "only the highest one counts" often comes while coding.
3. If you don't remember whether it is `>` or `>=`, take a triangle. City 3 is entered from 1, city 2 from 3, and 2 has a road to 1. For the road 1–3: low is 1 and the number above is 1. The road is not necessary, so equal means "not necessary".

## 9. Interviewer challenges

### About the idea

#### Why must the walk be depth first? Could you use the tree of a breadth-first search?

**What they are testing:** whether you know which property of the walk your proof needs.

**How to reason:** the proof uses that extra roads only lead up or down. Look at a triangle and search breadth first from city 1.

**What I say:** "In a triangle, the breadth-first tree has the roads 1–2 and 1–3, and the extra road 2–3 connects two branches. Its ends are not above each other. For city 2, the smallest number would be its own, 2, and that is larger than 1. So the comparison would call 1–2 necessary, which is wrong. In a depth-first walk, 3 is entered from 2 or 2 from 3, so there is no road across."

**Nuance:** Approach 3 does work with any tree if one marks the whole tree route between the two ends. And a method that counts, for each tree road, how many extra roads go around it also works with any tree. See the follow-up questions.

#### In `low[v] > enter[up]`, why is equality not enough?

**What they are testing:** if the condition is learnt by heart or understood.

**How to reason:** equality means that the highest place reached from the part of v is `up` itself. Is that good enough when a road is closed?

**What I say:** "If low of v equals the number of `up`, then an extra road leads from the part of v directly to `up`. If I close the road between them, I can still use that one. So the road is not necessary. With `>=`, I would report it. For Example 1 the program with `>=` prints 3 roads, with 1–4 as the wrong one."

**Nuance:** when a *city* is closed instead of a road, equality flips: then `up` itself is gone, and a road to `up` doesn't help. That is the main difference to [[cses-necessary-cities|Necessary Cities]].

### About the program

#### What if there could be two roads between the same two cities?

**What they are testing:** whether your code ignores the road back, or the *city* it came from.

**How to reason:** with two roads between a and b, none of the two is necessary. What does the walk see when it stands on b?

**What I say:** "My code already handles that. I ignore one link, the partner of the link on which I came. The second road has another number. So from b, it counts as an extra road to a, low becomes the number of a, and the road isn't reported. If I had written 'ignore the city that I came from', both roads would be skipped, and I would report a road that has a twin."

**Nuance:** the statement excludes double roads, so both versions pass here. A road from a city to itself is harmless as well: it leads to a city with a number, and that number is not smaller than `low`.

#### Can you write it recursively? It would be shorter.

**What they are testing:** whether you connect the limits with the call stack.

**How to reason:** the recursion is as deep as the path. What is the longest path here?

**What I say:** "It's about ten lines shorter, and it's fine for shallow graphs. But for a line of 100,000 cities, it would be 100,000 calls deep. I tried a recursive version with JDK 17 and default settings, four runs for each size: 15,000 cities worked every time, 20,000 ended with a `StackOverflowError` every time. So I keep the path in an array."

**Nuance:** the exact limit depends on the machine, the JVM and its settings. In an interview you can write the recursive version first, if you name this limit and say how you would change it.

## 10. Follow-up questions the interviewer might ask

**"Which cities are necessary?"**
The same walk with another comparison: a city `up` other than the start is necessary if some v entered from it has `low[v] >= enter[up]`. The start needs its own rule. O(n + m) time and space, see [[cses-necessary-cities|Necessary Cities]].

**"Into which groups does the map fall if all necessary roads are closed?"**
Find the necessary roads and mark them. Then search from each city without entering marked roads. Each search gives one group. Inside a group, every two cities stay connected if any one road is closed. O(n + m) time and space.

**"Build as few new roads as possible, so that no road is necessary."**
Merge each of these groups into one point. The necessary roads then form a tree, and the answer depends on the number of leaves: (leaves + 1) / 2, rounded down, if there are at least two groups. [[cses-network-renovation|Network Renovation]] solves it for a tree. O(n + m).

**"For each road, how many cities are cut off?"**
Also count, for each city v, how many cities were entered in its part, v included. If the road above v is necessary, it cuts off exactly these cities from the other n − size(v). O(n + m) time and space.

**"How many extra roads go around each tree road?"**
For each extra road from v up to w, add 1 at v and subtract 1 at w. The sum over the part of x is the number of extra roads that go around the road above x. If it is 0, the road is necessary. This is the counting method of [[cses-counting-paths|Counting Paths]], and with the depth-first tree it is O(n + m). It can replace the `low` values.

**"New roads are added over time. How many necessary roads are left after each?"**
Merge cities with union-find. A new road between two cities in different merged groups goes around all tree roads on the route between them. Merge these groups along the route. Each tree road disappears only once. If all cities are connected at the start, q additions cost O((n + m + q) · log n) at most, with path compression.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"A road is necessary if one end has no other road."** That finds only dead ends. In Example 2, 3–4 is necessary, although both cities have other roads.
- **Taking all tree roads as necessary.** They are only the candidates. In a round trip of n cities there are n − 1 tree roads, and none is necessary.
- **Thinking that `low[v]` allows several extra roads in a row.** The definition uses a single one. That is enough, since one road out of the part of v is already a detour.
- **Using a breadth-first tree with the same comparison.** Extra roads then lead across, see section 9.

### Implementation mistakes

> [!MISTAKE] Not ignoring the road on which you came
> Then every city seems to have an extra road to the city above it, and `low` is never larger than that number. The program prints `0` for both examples (verified). Ignoring the wrong link, `arrive[v]` instead of `arrive[v] ^ 1`, has the same effect (verified).

- **`>=` instead of `>`.** Example 1 gives 3 roads instead of 2, Example 2 gives 4 instead of 2 (verified).
- **Not passing `low` on to the city above.** Then only the city with the extra road itself knows about it. Example 2 gives 5 roads instead of 2 (verified).
- **Numbering the links from 0 or 1.** Then the two links of a road are not partners under `^ 1`, or a link has the number 0, which ends a list.
- **Comparing before the city is finished.** `low[v]` may still get smaller.
- **Recursion.** It passes the small tests and fails for a long line.

## 12. Pattern recognition

**The pattern:** a depth-first walk with entry numbers and `low` values. The tree gives the candidates, and the `low` value of a city tells whether its part has a second way out.

**Signals in the problem statement:**

- "If this one connection fails, is everything still connected?"
- An undirected graph and a question about round trips or detours for every edge.
- A test per edge or per node would be easy, but there are too many of them.
- Words like "critical", "necessary", "single point of failure".

**Related problems in this list:**

- [[cses-necessary-cities|Necessary Cities]]: the same walk for cities, with a different comparison.
- [[cses-strongly-connected-edges|Strongly Connected Edges]]: one-way streets are possible exactly if there is no necessary road.
- [[cses-network-renovation|Network Renovation]]: add connections until no single one is necessary.
- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: `low` values in a directed graph, with a second stack.
- [[cses-forbidden-cities|Forbidden Cities]]: many questions about routes that avoid one city.
- [[cses-round-trip|Round Trip]]: finds a single round trip.

**Takeaway:** don't close anything. Walk once, and ask for each part how far up it can get without the road on which you entered it.

## 13. 60-second revision card

**Key insight:** a road is necessary exactly if it is on no round trip. In a depth-first tree, all other roads lead up. So the road above v is necessary exactly if no extra road leads from the part of v to the city above v or higher.

**Invariant:** when v is finished, `low[v]` is the smallest entry number in its part or at the other end of an extra road from its part.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Necessary Roads with entry numbers and low values"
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
        int[] enter = new int[n + 1], low = new int[n + 1], arrive = new int[n + 1], path = new int[n];
        int size = 1, entered = 1, k = 0;
        StringBuilder out = new StringBuilder();
        path[0] = enter[1] = low[1] = 1;
        while (true) {
            int v = path[size - 1], e = head[v];
            if (e != 0) {
                head[v] = next[e];
                if (e == (arrive[v] ^ 1)) continue;
                int w = to[e];
                if (enter[w] == 0) {
                    arrive[w] = e;
                    enter[w] = low[w] = ++entered;
                    path[size++] = w;
                } else low[v] = Math.min(low[v], enter[w]);
                continue;
            }
            if (--size == 0) break;
            int up = path[size - 1];
            low[up] = Math.min(low[up], low[v]);
            if (low[v] > enter[up]) {
                k++;
                out.append(up).append(' ').append(v).append('\n');
            }
        }
        System.out.print(k + "\n" + out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Ignore the link back on the same road, `arrive[v] ^ 1`.
- `low[v] > enter[up]`, strictly larger.
- Pass `low[v]` on to the city above.
- Start the links at 2.

**What to say in one breath:** "One depth-first walk numbers the cities. For each city, low is the smallest number that its part gets to with one extra road. When a city is finished, I pass low up. If it is larger than the number of the city above, there's no detour, and the road between them is necessary. Linear time, with the path in an array."
