---
problemId: cses-building-roads
title: Building Roads
source: cses
sourceUrl: https://cses.fi/problemset/task/1666
difficulty: easy
patterns: [graphs, dfs, bfs, union-find]
relatedLessons: [a8-connected-components, a8-graph-representation, a8-bfs, a8-union-find, a14-clarifying-requirements]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A country has n cities and m roads. Each road joins two cities and can be used in both directions. At the moment, some cities may not be able to reach each other. Build new roads so that you can travel from every city to every other city. Print the smallest possible number of new roads, and then the roads themselves.

**Example 1** (the CSES example)

- Input: 4 cities and the roads `1 2` and `3 4`.
- Output: `1`, and then `2 3`.
- Why: cities 1 and 2 are joined, and so are 3 and 4. One road between the two halves is enough. `1 3`, `1 4` and `2 4` would be correct as well.

**Example 2** (an extra example)

- Input: 7 cities and the roads `1 4`, `4 6`, `6 1` and `2 5`.
- Output: `3`, and then for example `1 2`, `2 3` and `3 7`.
- Why: city 3 and city 7 have no road at all. The cities 2 and 5 only have each other. All of them must be joined with 1, 4 and 6, and that takes three roads.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- The cities have the numbers 1 to n.
- A road always joins two different cities, and there is at most one road between any two cities.
- Any valid solution is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. The reason why the number is the smallest possible one is worth more than the code.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw the seven cities of Example 2 on paper with their four roads. Then add new roads until everything is joined.
3. Ask yourself: could a person with a cleverer plan need fewer roads than you? Find a reason, not only a feeling.
4. Say a first solution that is certainly correct, and count its steps for 100,000 cities with one road.
5. Write the code, then test it on a long chain of cities.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at your drawing from far away. The single cities do not matter much. What are the "pieces" that you see, and what does one new road do to the number of pieces?

> [!HINT] Hint 2: the kind of tool you need
> Each piece is a connected component. Start a search (depth-first or breadth-first) from a city, and it marks its whole piece. Then the next unmarked city belongs to a piece you have not seen yet.

> [!HINT] Hint 3: almost the whole plan
> Go through the cities 1 to n. If a city is not marked, it is the first one of a new piece: remember it and mark everything it can reach. Join the first cities of the pieces in a row. With c pieces, that makes c − 1 roads.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 3 roads
- [ ] I print `0` and nothing else if everything is joined already
- [ ] I can prove that fewer roads are never enough
- [ ] My program survives a chain of 100,000 cities
- [ ] I know how to test a program when many outputs are correct

## 3. Interview script: understand the problem (≈3 min)

The task is easy to understand. So the first minutes are for the output, and for the word "minimum".

**Me:** I get cities and two-way roads. I add as few roads as possible, so that every city can reach every other one. "Reach" may go through other cities, right?

**Interviewer:** Yes. A route, not a direct road.

**Me:** There will be many correct answers. In your example I could also build `1 4`. Is any of them fine?

**Interviewer:** Any valid one. But the number must be the smallest.

**Me:** So if you check my output, you can't compare it with one text. You have to test it. I'll think about that later, for my own tests. May everything be connected from the start?

**Interviewer:** Yes. Then print 0.

**Me:** Can the roads contain circles, like 1–4–6–1?

**Interviewer:** Sure. The country didn't plan them well.

**Me:** Then the number of given roads tells me little. A road that closes a circle doesn't join anything new. Let me draw the example with seven cities.

```text
   1 --- 4        2        3        7
    \   /         |
      6           5

   piece A      piece B  piece C  piece D
```

**Me:** I see four pieces. A new road can touch two pieces at most, and then these two become one. So each road lowers the number of pieces by one at best. From four pieces to one, I need at least three roads. And three are enough: A to B, B to C, C to D.

**Interviewer:** Which cities do you take for the road from A to B?

**Me:** Any. Inside a piece, everybody reaches everybody. So I take the first city that I find in each piece.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | A table with n × n entries would have 10^10 cells. I need lists of neighbours. A search per new road can be too slow, because up to 99,998 roads may be missing. |
| 1 ≤ m ≤ 2 · 10^5 | One pass over all roads is cheap. Each road appears in two lists, so 400,000 entries. |
| A road joins two different cities, at most one road per pair | No loops and no double roads. My solution would survive both anyway. |
| You can print any valid solution | I choose the roads that are easiest to produce. My tests need a checker. |
| Time limit 1 s | Up to 400,000 numbers of input: read with a buffer, not with `Scanner`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A route may pass through other cities | One road per pair of pieces next to each other in my row is enough. |
| Roads can be used in both directions | I store each road in the list of both cities. |
| If all cities are joined already, print 0 | The output is one line with `0`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The order of the new roads, and of the two cities in a road, does not matter | The statement says "any valid solution". |
| A new road must not repeat an existing one | It would be useless anyway: it joins two cities of the same piece. My roads always join different pieces. |

### Edge cases I will keep in mind

- Everything is joined already: `2 1` with `1 2`.
- Most cities have no road: `5 1` with `4 5`.
- A circle and a lonely city: `4 3` with `1 2`, `2 3`, `3 1`.
- City 1 is the lonely one: `4 3` with `2 3`, `3 4`, `4 2`.
- One long chain, given backwards: `5 4` with `5 4`, `4 3`, `3 2`, `2 1`.
- The largest chain: 100,000 cities in a row.

## 4. Think out loud: from first idea to best solution

> "The natural way is to repair the map step by step: search, find a city that is missing, build a road, search again. This is right, but it searches the same cities again and again. Then I notice that one pass can find all pieces. For that, each city is visited once."

### Approach 1: Build one road, search again (too slow)

#### What I say out loud

> "I start in city 1 and mark everything I can reach. If a city is missing, I build a road from city 1 to it. Then I search again from the beginning. When nothing is missing any more, I'm done. It's correct, but I repeat a full search for each new road."

#### Intuition

This is what you would do with a pencil. Look where you can get to. Find a city that you cannot reach. Draw a road to it. Look again.

The cities and roads form a **graph**: the cities are its **nodes**, the roads its **edges**. For each city I keep a list of its neighbours, which is called an **adjacency list**; see [[a8-graph-representation|Graph Representation]]. The search is a **breadth-first search** (BFS): a queue of cities whose neighbours I still have to look at. The lesson [[a8-bfs|BFS]] explains it from the start.

#### Algorithm

1. Store the roads as adjacency lists.
2. Search from city 1. Let `city` be the smallest city that was not reached.
3. If there is one: build the road `1 city`, add it to the lists, and go back to step 2.
4. Print the number of roads and the roads.

#### Why it is correct

- **It ends with a connected map.** The loop stops only when a search from city 1 has reached every city. Then any two cities can meet through city 1.
- **It never builds a useless road.** The new road leads to a city that was not reachable. So it always joins two different pieces, and the number of pieces goes down by one.
- **Fewer roads are not possible.** One road has two ends, so it touches at most two pieces. If they are different, two pieces become one. If they are the same piece, nothing changes. So one road lowers the number of pieces by at most 1. From c pieces to 1 piece it takes at least **c − 1** roads. This program uses exactly c − 1.

#### Dry run

Example 2: 7 cities, roads `1 4`, `4 6`, `6 1`, `2 5`.

| Search | Cities reached from 1 | Smallest missing city | New road |
|---|---|---|---|
| 1 | 1, 4, 6 | 2 | `1 2` |
| 2 | 1, 2, 4, 5, 6 | 3 | `1 3` |
| 3 | 1, 2, 3, 4, 5, 6 | 7 | `1 7` |
| 4 | all | none | stop |

Prints `3`, then `1 2`, `1 3`, `1 7`. City 5 came along for free: the road to city 2 brought its whole piece. Cities 1, 4 and 6 were visited four times each.

#### Java code

```java title="Approach 1: build one road, search again (only for small maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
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
        List<List<Integer>> roads = new ArrayList<>();
        for (int city = 0; city <= n; city++) roads.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            roads.get(a).add(b);
            roads.get(b).add(a);
        }

        int count = 0;
        StringBuilder built = new StringBuilder();
        int city = firstUnreached(n, roads);
        while (city != 0) {
            roads.get(1).add(city);                    // build the road 1 - city
            roads.get(city).add(1);
            count++;
            built.append(1).append(' ').append(city).append('\n');
            city = firstUnreached(n, roads);           // and start all over again
        }
        System.out.print(count + "\n" + built);
    }

    /** Searches from city 1. Returns the smallest city that cannot be reached, or 0. */
    static int firstUnreached(int n, List<List<Integer>> roads) {
        boolean[] seen = new boolean[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[1] = true;
        queue.add(1);
        while (!queue.isEmpty()) {
            for (int next : roads.get(queue.remove())) {
                if (!seen[next]) {
                    seen[next] = true;
                    queue.add(next);
                }
            }
        }
        for (int city = 1; city <= n; city++) {
            if (!seen[city]) return city;
        }
        return 0;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(c · (n + m))**, where n is the number of cities, m the number of roads and c the number of pieces. There is one search for each new road, and one at the end. A search looks at each reached city once and at each road from both sides.

If the only road is `99999 100000`, there are c = 99,999 pieces. The searches reach 1 city, 2 cities, 3 cities, and so on. That is about n² / 2 = 5 · 10^9 visits. Each search also clears a new `seen` array with n entries, another 10^10 steps. With the rough guide of 10^8 simple steps per second, that is minutes, not one second.

#### Space complexity

**O(n + m)**: the adjacency lists hold two entries per road, and the queue and `seen` hold up to n entries.

#### The bridge to the next approach

> "Look at the second search. It walks through 1, 4 and 6 again, although nothing has changed there. A visited city stays visited: new roads never make a city unreachable. So I should keep the marks. Then I also don't have to build the road before I go on. City 2 is not marked, so it belongs to another piece. I note that a road is needed, start the next search directly in city 2, and never look back."

### Approach 2: One pass over all cities (recommended)

#### What I say out loud

> "I keep one `seen` array for the whole program. I go through the cities from 1 to n. If a city is seen, I skip it. If not, it's the first city of a new piece. I join it with the first city of the piece before, and then I mark its whole piece. At the end I have joined all pieces in a row. Each city is visited once."

#### Intuition

A maximal set of cities that can all reach each other is called a **connected component**. "Maximal" means that no further city can be added. These are the pieces of the drawing. Each city belongs to exactly one of them. The lesson [[a8-connected-components|Connected Components]] is about this pattern.

One search from any city of a component marks exactly this component. So the outer loop meets an unseen city once per component. This city becomes its **representative**: the one that gets the new road.

```mermaid title="Four components become a row (dashed: new roads)"
flowchart LR
    subgraph A["component 1"]
        C1["1"] --- C4["4"]
        C4 --- C6["6"]
        C6 --- C1
    end
    subgraph B["component 2"]
        C2["2"] --- C5["5"]
    end
    C1 -. "new" .- C2
    C2 -. "new" .- C3["3"]
    C3 -. "new" .- C7["7"]
```

Notice that each dashed road starts at the representative of one component and ends at the next one. The cities 4, 5 and 6 get no new road. They don't need one, because they reach their representative.

I use a stack of my own for the search. That makes it a kind of **depth-first search** (DFS), which goes on from the city found last. A queue would mark the same cities, in another order. For components the order does not matter.

#### Algorithm

1. Store the roads as adjacency lists. No city is seen.
2. For each city from 1 to n:
   - If it is seen, skip it.
   - If there was a representative before, build the road `previous city`.
   - Set `previous = city`, and mark everything that can be reached from `city`.
3. Print the number of roads and the roads.

Marking: push the start city. While the stack is not empty, pop a city, and push all its unseen neighbours. Mark a city when you push it, not when you pop it.

#### Why it is correct

- **A search marks exactly one component.** It follows only roads, so it cannot leave the component. And it cannot forget a city: take a route from the start to that city. If the city stayed unmarked, there would be a first unmarked city on this route. The city before it is marked, so it was pushed and later popped, and then all its neighbours were marked. That is a contradiction.
- **Each component gets one representative.** When the outer loop meets the smallest city of a component, no search has touched this component yet. Afterwards all its cities are seen.
- **The result is connected.** Any city reaches its representative by the old roads. The representatives are joined in a row. So there is a route between any two cities: to my representative, along the row, and down to the other city.
- **The number is the smallest one.** With c components I build c − 1 roads. One road lowers the number of components by at most 1, so c − 1 are needed by every plan.

**Invariant:** when the loop reaches a city, all components with a smaller city are completely marked, and together with the new roads they form one connected piece that contains `previous`.

**The 30-second version to say to the interviewer:**

> "A road has two ends, so it can join at most two components. With c components you need at least c − 1 roads. And c − 1 are enough: I pick one city per component and join them in a row. To find the components, I go through the cities and start a search at each city that I haven't seen. The search marks its component, so each city and each road is handled once. O(n + m)."

#### Dry run

Example 2. The neighbour lists are in the order of the input: city 1 has 4, 6; city 4 has 1, 6; city 6 has 4, 1.

| City | Seen? | New road | Search: popped, pushed | Seen afterwards |
|---|---|---|---|---|
| 1 | no | none, it is the first | pop 1, push 4 and 6; pop 6; pop 4 | 1, 4, 6 |
| 2 | no | `1 2` | pop 2, push 5; pop 5 | 1, 2, 4, 5, 6 |
| 3 | no | `2 3` | pop 3 | 1 to 6 |
| 4, 5, 6 | yes | none | no search | 1 to 6 |
| 7 | no | `3 7` | pop 7 | all |

Prints `3`, then `1 2`, `2 3`, `3 7`. Each city was pushed once. When 6 is popped, its neighbours 4 and 1 are marked already. That is how the circle 1–4–6 does no harm.

#### Java code

```java title="Approach 2: one pass over all cities (recommended)"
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
        List<List<Integer>> roads = new ArrayList<>();
        for (int city = 0; city <= n; city++) roads.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            roads.get(a).add(b);
            roads.get(b).add(a);
        }

        boolean[] seen = new boolean[n + 1];
        int[] stack = new int[n];                      // each city is pushed at most once
        int previous = 0;                              // representative of the group before this one
        int count = 0;
        StringBuilder built = new StringBuilder();
        for (int city = 1; city <= n; city++) {
            if (seen[city]) continue;                  // belongs to a group we already know
            if (previous != 0) {
                count++;
                built.append(previous).append(' ').append(city).append('\n');
            }
            previous = city;
            markGroup(city, roads, seen, stack);
        }
        System.out.print(count + "\n" + built);
    }

    /** Marks every city that can be reached from start. */
    static void markGroup(int start, List<List<Integer>> roads, boolean[] seen, int[] stack) {
        int size = 0;
        stack[size++] = start;
        seen[start] = true;
        while (size > 0) {
            int city = stack[--size];
            for (int next : roads.get(city)) {
                if (!seen[next]) {
                    seen[next] = true;                 // mark when pushing, so no city is pushed twice
                    stack[size++] = next;
                }
            }
        }
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n + m)**. The outer loop runs n times. Each city is pushed and popped once, because it is marked when it is pushed. When a city is popped, its list is read once. All lists together have 2m entries. For the largest input that is 100,000 cities and 400,000 list entries. By the rough guide, that is a few milliseconds of work. Reading the input takes longer than that.

#### Space complexity

**O(n + m)**: the lists with 2m entries, the `seen` array, and the stack. The stack never needs more than n places. The text of the answer has up to n − 1 lines. It is output, so I don't count it.

#### The bridge to the next approach

> "This is linear, and I can't do better, because I have to read the input. But it needs all roads in memory before it starts. If the roads came one by one, and you asked for the number of missing roads after each of them, I'd need something else: a structure that merges groups."

### Alternative: union-find

This version is useful when roads arrive over time, or when you don't want to store them.

#### What I say out loud

> "At the start, each city is a group of its own. Each road merges the groups of its two cities. If they are in the same group already, the road changes nothing. In the end I count the groups. Then I walk over the cities and merge each one with city 1, if it isn't connected yet. Every successful merge is a new road."

#### Intuition

The structure is called **union-find**, or disjoint set union. Each group is a small tree. Every city points to a parent, and the city at the top points to itself. This top city is the **root**. Two cities are in the same group exactly when they have the same root.

- `find(x)` walks up to the root.
- `union(a, b)` finds both roots. If they differ, it hangs the smaller tree below the larger one.

I describe it only briefly here. [[nc-number-of-connected-components|Number of Connected Components]] builds it up step by step with all arrays, and the lesson [[a8-union-find|Union-Find]] has the proofs.

The nice point for this problem: building a new road is the same operation as reading an old one. `union` returns `true` if the road was useful.

#### Algorithm

1. Every city is its own parent. `groups = n`.
2. For each given road: `union(a, b)`. If it merged two groups, subtract 1 from `groups`.
3. Print `groups − 1`.
4. For each city from 2 to n: if `union(1, city)` merges two groups, print the road `1 city`.

#### Why it is correct

After step 2, two cities have the same root exactly when a chain of roads joins them. So `groups` is the number of components. In step 4, a road is printed only if it joins two different groups. Each of these roads lowers the number of groups by 1, and at the end every city is in the group of city 1. So there are exactly `groups − 1` of them. The number can therefore be printed before the roads.

#### Dry run

Example 2. The parents are written for the cities 1 to 7.

| Step | Merged? | groups | Parents of 1 … 7 |
|---|---|---|---|
| start | | 7 | 1, 2, 3, 4, 5, 6, 7 |
| road `1 4` | yes | 6 | 1, 2, 3, 1, 5, 6, 7 |
| road `4 6` | yes | 5 | 1, 2, 3, 1, 5, 1, 7 |
| road `6 1` | no, same root 1 | 5 | unchanged |
| road `2 5` | yes | 4 | 1, 2, 3, 1, 2, 1, 7 |
| city 2 | yes, print `1 2` | | 1, 1, 3, 1, 2, 1, 7 |
| city 3 | yes, print `1 3` | | 1, 1, 1, 1, 2, 1, 7 |
| cities 4, 5, 6 | no | | parent of 5 becomes 1 |
| city 7 | yes, print `1 7` | | all 1 |

Before the last block, it prints `3`. In the row of the cities 4 to 6, `find(5)` walks over 2 to 1. On the way it lets 5 point directly to 1.

#### Java code

```java title="Alternative: union-find"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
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
        for (int city = 1; city <= n; city++) {
            parent[city] = city;                       // every city is its own group
            size[city] = 1;
        }
        int groups = n;
        for (int i = 0; i < m; i++) {
            boolean merged = union(nextInt(), nextInt());
            if (merged) groups--;
        }

        StringBuilder out = new StringBuilder();
        out.append(groups - 1).append('\n');
        for (int city = 2; city <= n; city++) {
            if (union(1, city)) {                      // not connected with city 1 yet
                out.append(1).append(' ').append(city).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    /** Joins the groups of a and b. Returns false if they are the same group already. */
    static boolean union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return false;
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
        return true;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((n + m) · α(n))**, where α is the inverse Ackermann function. It grows so slowly that it is at most 4 for every input that fits into a computer. So this is linear in practice. The bound needs both tricks: the smaller tree goes below the larger one, and `find` shortens the paths.

#### Space complexity

**O(n)**: two arrays with n + 1 numbers. The roads are not stored. That is less than Approach 2 needs.

## 5. Comparison table

n = number of cities (at most 100,000), m = number of roads (at most 200,000), c = number of components. α is the inverse Ackermann function, at most 4 in practice. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build one road, search again | O(c · (n + m)) | O(c · (n + m)), up to about 10^10 steps | O(n + m) |
| 2. One pass over all cities | O(n + m) | O(n + m) | O(n + m) |
| Alt. Union-find | O((n + m) · α(n)) | O((n + m) · α(n)) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build one road, search again | Follows the pencil method; the proof is short | Visits the same cities again and again | Few cities, or as the stated baseline |
| 2. One pass over all cities | Linear; basic tools only | Must store all roads first | The answer |
| Alt. Union-find | Needs no neighbour lists; works while roads arrive | A second data structure to explain | Roads arrive one by one, or memory is short |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It has one loop and one search, and every interviewer knows the pattern.

**Is it optimal?** Yes, up to constant factors. In the worst case a correct program must read essentially all roads, since a single road can change the answer. So there is an Ω(n + m) lower bound.

**When another one is better in practice:** union-find, if the program should answer "how many roads are missing now?" after each new road. It is also shorter if you have the structure in a library.

**When to stop:** after the proof with "one road joins at most two components". Do not spend time on a clever choice of the cities. Every choice is equally good here.

## 7. Interview script: code it and test it

### What I say while coding

> "The cities start at 1. So I make the lists and the `seen` array one larger, and I leave index 0 empty."

> "Each road goes into two lists. If I forget the second one, the search can't walk back over it."

> "I use my own stack, an `int` array. A recursive search would be shorter. But a chain of 100,000 cities makes it 100,000 calls deep, and Java's default stack is too small for that on most machines."

> "I mark a city when I push it. So each city is pushed at most once, and an array of length n is large enough."

> "The answer starts with the number of roads, and I know it only at the end. So I collect the roads in a `StringBuilder` and print the number first."

### Testing out loud

**Normal case:** the CSES example, `1 2` and `3 4`. City 1 is new and marks 1 and 2. City 2 is seen. City 3 is new: road `1 3`, and it marks 3 and 4. Prints `1` and `1 3`. The expected output says `2 3`, but both are valid.

**Joined already:** `2 1`, road `1 2`. City 1 marks both. No road. Prints `0`. Correct.

**Most cities alone:** `5 1`, road `4 5`. The new cities are 1, 2, 3 and 4. Roads `1 2`, `2 3`, `3 4`. City 5 is seen. Prints `3` and the roads. Four components, three roads. Correct.

**A circle and a lonely city:** `1 2`, `2 3`, `3 1`, n = 4. City 1 pushes 2 and 3. Both find only seen neighbours. City 4 is new: road `1 4`. Prints `1`. Correct.

**City 1 is lonely:** `2 3`, `3 4`, `4 2`. City 1 marks only itself. City 2 is new: road `1 2`, and it marks 3 and 4. Prints `1`. Correct.

**A chain, given backwards:** `5 4`, `4 3`, `3 2`, `2 1`. City 1 marks 2, then 3, 4 and 5. Prints `0`. The order of the input does not matter.

**The largest chain:** 100,000 cities in a row. The stack holds one city at a time, because each city has only one unseen neighbour. Prints `0`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Two-way roads, any valid answer, print 0 |
| Drawing and proof | 5 min | Components, c − 1 is needed, c − 1 is enough |
| First version | 2 min | Search again after each road; its cost with one road |
| Code | 8 min | Lists, outer loop, own stack, output |
| Trace | 4 min | Circle, lonely city, everything joined |
| Challenges and follow-ups | the rest, about 20 min | Recursion depth, testing, roads that arrive over time |

**Where the time should go:** into the lower bound. "I found a solution with 3 roads" is not yet "3 is the minimum". The one sentence about the two ends of a road closes this gap.

**If you get stuck:**

1. Write the version that searches again after each road. It is correct, and it shows you the marks that should be kept.
2. If you don't see the minimum, count the pieces before and after one new road. Do it three times.
3. If you are not sure which cities to join, ask whether the choice changes anything inside a component.

## 9. Interviewer challenges

### About correctness

#### How do you know that nobody can do it with fewer roads?

**What they are testing:** whether you can prove a lower bound, not only show a solution.

**How to reason:** find a number that every plan must bring down, and check how much one step can lower it.

**What I say:** "The number is the count of components. One new road has two ends. If both are in the same component, the count stays. If they are in different ones, these two become one, and the count goes down by 1. It never goes down by more. The target is 1 component. So from c components, every plan needs at least c − 1 roads. My plan uses c − 1."

**Nuance:** the argument needs no assumption about where the roads go. It also shows that every plan with the minimum number has a special form: no road is wasted, so the components and the new roads form a tree.

#### Many outputs are correct. How do you test your program?

**What they are testing:** whether you can say precisely what a correct output is.

**How to reason:** list the conditions, and find an independent way to check each of them.

**What I say:** "I check four things. The first number must be the number of components minus 1, counted by another method. There must be exactly that many roads after it. Each road must join two different cities with numbers from 1 to n. And the old roads together with the new ones must connect everything. For small maps I also try all sets of new roads, to confirm that the minimum is right."

**Nuance:** if the count is right and everything is connected, then no new road can be a repeated one. A repeated road joins nothing, and the count would be too small to connect the rest. So this condition follows from the others.

### About the implementation

#### Why do you not use a recursive search?

**What they are testing:** whether you think about the worst input, not only about the typical one.

**How to reason:** ask how deep the calls get. In a chain, each city calls the next one, so the depth is the number of cities.

**What I say:** "In a chain of 100,000 cities the recursion would be 100,000 calls deep. I tried it with Java 17 on my laptop with the default stack. It stopped with a `StackOverflowError` after about 24,000 calls. This number depends on the machine, the Java version and the size of each call. So I don't rely on it, and I keep the stack in my own array."

**Nuance:** a thread with a larger stack is another way out: `new Thread(null, task, "main", 1 << 28)`. The Java documentation calls this size a hint that a platform may ignore. My own stack has no such uncertainty.

#### What happens if you mark a city when you pop it?

**What they are testing:** whether "each city is pushed once" is a decision or luck.

**How to reason:** a city with several marked neighbours can then be pushed several times before it is popped.

**What I say:** "The result is still right if I skip marked cities when popping. But then the stack can hold a city several times, up to 2m entries. My array has n places. With five cities that are all joined to each other, it breaks with an `ArrayIndexOutOfBoundsException`. So I mark when pushing."

**Nuance:** marking when pushing visits cities in an order that is not always a true depth-first order. For components this has no effect. For problems that need the real order, for example finding cycles in directed graphs, it does.

## 10. Follow-up questions the interviewer might ask

**"After each given road, tell me how many roads are still missing."**
Union-find. Start with `groups = n`, and subtract 1 for each road that merges two groups. After each road, print `groups − 1`. O(α(n)) per road, O(n) space. The search would have to start again each time. [[cses-road-construction|Road Construction]] asks for the number of components in this way.

**"Every possible road has a price. Connect everything as cheaply as possible."**
Now the choice of the cities matters. Sort the possible roads by price, and take each one that joins two different groups. This is Kruskal's algorithm for a **minimum spanning tree**; see [[a8-mst-kruskal|Kruskal]]. With p possible roads it takes O(p log p) time and O(n) space. [[cses-road-reparation|Road Reparation]] is this problem.

**"The new roads should not make the longest route longer than needed."**
Join the representatives in a star instead of a row: `1 2`, `1 3`, `1 7`. The number of roads is the same. In a row of 50,000 components, a route can have 50,000 new roads. In a star, it has at most two. To get the best result, choose the most central city of each component, too.

**"One road may fail. The map must stay connected anyway."**
Then a row is not enough, since each of its roads is critical. Such a critical edge is called a **bridge**; see [[a8-bridges|Bridges]]. First the parts without a bridge are merged into single nodes, which leaves a forest. Then the leaves of this forest are paired up. The search itself is O(n + m), but the counting needs more care.

**"The roads are one-way."**
Then "a can reach b" does not mean that b can reach a. The pieces are now strongly connected components, and the count of missing roads follows other rules. See [[a8-scc|Strongly Connected Components]] and the CSES problem Flight Routes Check. It is still O(n + m).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Computing n − 1 − m.** A connected map without circles has n − 1 roads. But given roads can lie in circles. In Example 2 the formula gives 7 − 1 − 4 = 2, and the right number is 3. The road `6 1` was wasted.
- **Counting only the cities without a road.** In Example 2 these are 3 and 7. The piece with 2 and 5 is missing in this count.
- **Showing a solution and calling it minimal.** Without the lower bound you have only shown that c − 1 roads are enough.
- **Comparing with the sample output.** `1 3` is as good as `2 3`. A program that prints it is not wrong.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Storing each road in one list only
> With the roads `3 1` and `2 3`, the program then prints `1` and `1 2`. Everything was connected already, so the answer is `0`. The search could not walk from 1 to 3, because only the list of city 3 knew about the road.

> [!MISTAKE] In union-find: linking the cities instead of their roots
> With `parent[b] = a` instead of `parent[rootB] = rootA`, the roads `1 2`, `3 2`, `4 2` give `0` and then three roads. City 2 forgets its old parent each time, and its group falls apart.

- **Printing the number of components.** For the CSES example that gives 2 instead of 1.
- **Searching only from city 1.** That finds one component. The outer loop over all cities is needed.
- **Arrays of length n with cities from 1 to n.** City n is then out of range. Use n + 1 or subtract 1 while reading.
- **A recursive search on a long chain.** It fails only on large tests, so small examples do not warn you.
- **Printing each road with `System.out.println`.** Up to 99,998 separate prints are slow. Collect them first.

## 12. Pattern recognition

**The pattern:** count the connected components with one outer loop and one search per unseen node. Use the first node of each component as its representative.

**Signals in the problem statement:**

- Things are joined in pairs, and the relation works in both directions.
- The question is who can reach whom, not how far it is.
- "Connect everything with as few new links as possible."
- Any choice inside a group is equally good.

**Related problems in this list:**

- [[nc-number-of-connected-components|Number of Connected Components]]: only the number is asked. Union-find is explained there in full.
- [[cses-building-teams|Building Teams]]: the same outer loop, but each component also has to be split into two teams.
- [[cses-counting-rooms|Counting Rooms]]: components in a grid, where the neighbours are not listed but computed.
- [[cses-road-construction|Road Construction]]: the roads arrive one by one.
- [[cses-road-reparation|Road Reparation]]: the roads have prices.
- [[nc-graph-valid-tree|Graph Valid Tree]]: is the map connected without any wasted road?

**Takeaway:** a road can join at most two components. So c components need c − 1 new roads, and a row of representatives does it.

## 13. 60-second revision card

**Key insight:** only the components matter. Each new road lowers their number by at most one, and joining one city of each component in a row reaches this bound.

**Invariant:** when the loop meets an unseen city, all earlier components are completely marked and joined in one row that ends at `previous`.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Building Roads: the core"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);           // use fast input when you submit
        int n = in.nextInt(), m = in.nextInt();
        List<List<Integer>> roads = new ArrayList<>();
        for (int i = 0; i <= n; i++) roads.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = in.nextInt(), b = in.nextInt();
            roads.get(a).add(b);
            roads.get(b).add(a);
        }
        boolean[] seen = new boolean[n + 1];
        ArrayDeque<Integer> stack = new ArrayDeque<>();
        int previous = 0, count = 0;
        StringBuilder built = new StringBuilder();
        for (int city = 1; city <= n; city++) {
            if (seen[city]) continue;
            if (previous != 0) {                       // a second, third, ... group: one new road
                count++;
                built.append(previous).append(' ').append(city).append('\n');
            }
            previous = city;
            seen[city] = true;
            stack.push(city);
            while (!stack.isEmpty()) {
                for (int next : roads.get(stack.pop())) {
                    if (!seen[next]) {
                        seen[next] = true;
                        stack.push(next);
                    }
                }
            }
        }
        System.out.print(count + "\n" + built);
    }
}
```

**Main traps:**

- Put each road into both lists.
- Use your own stack: a chain of 100,000 cities is too deep for recursion with the default stack.
- Mark when pushing, not when popping.
- c − 1 roads, not c. Zero is a possible answer.
- n − 1 − m is wrong as soon as there is a circle.

**What to say in one breath:** "One road joins at most two components, so c components need at least c − 1 roads. I go through the cities, start a search at each unseen one to mark its component, and join its first city with the first city of the component before. That's exactly c − 1 roads, in O(n + m)."
