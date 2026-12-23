---
problemId: cses-road-construction
title: Road Construction
source: cses
sourceUrl: https://cses.fi/problemset/task/1676
difficulty: easy
patterns: [graphs, union-find]
relatedLessons: [a8-union-find, a8-connected-components, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n cities and no roads. Then, on each of m days, one new road is built between two cities. A road can be used in both directions. A **component** is a group of cities that can all reach each other by road. A city without any road is a component of its own. After each day, print two numbers: how many components there are, and how many cities the largest one has.

**Example 1** (the CSES example)

- Input: 5 cities and the roads `1 2`, `1 3`, `4 5`.
- Output: `4 2`, `3 3`, `2 3`.
- Why: after the first day the components are {1, 2}, {3}, {4}, {5}. Then city 3 joins 1 and 2. On the last day 4 and 5 become a pair, so there are two components, and the larger one has 3 cities.

**Example 2** (an extra example)

- Input: 6 cities and the roads `1 2`, `3 4`, `4 5`, `2 5`, `1 3`.
- Output: `5 2`, `4 2`, `3 3`, `2 5`, `2 5`.
- Why: the road `2 5` joins {1, 2} with {3, 4, 5}. The last road, `1 3`, changes nothing, because 1 and 3 could reach each other before. City 6 stays alone.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- The cities have the numbers 1 to n.
- Every road is built between two different cities.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The first solution is easy to find. The question is how to avoid starting from zero every morning.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the six cities of Example 2 and add the roads one by one. After each road, write down the two numbers.
3. For each road, ask: what did I look at to find the new numbers? Did I need the whole map?
4. Say a first solution that is certainly correct, and count its steps for 100,000 cities and 200,000 days.
5. Write the code, then test it with a road that is built twice.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Compare the map before and after one day. How many components can a single road change? What are the only two things that can happen to the number of components?

> [!HINT] Hint 2: the kind of tool you need
> You need a fast answer to "are these two cities in the same component already?", and a cheap way to turn two components into one. Give each component one city that represents it. Two cities belong together when they have the same representative.

> [!HINT] Hint 3: almost the whole plan
> Let each city point to a parent, and let a representative point to itself. To find the representative, walk up. To join two components, let the representative of the smaller one point to the other one, and add up the sizes. Subtract 1 from the counter, and compare the new size with the largest one so far. If both cities have the same representative, print the old numbers again.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives `5 2`, `4 2`, `3 3`, `2 5`, `2 5`
- [ ] A road inside a component changes nothing, but it still prints a line
- [ ] I can say why the largest size never has to be searched for
- [ ] I can explain why a walk up to the representative stays short
- [ ] My program prints 200,000 lines without 200,000 separate writes

## 3. Interview script: understand the problem (≈3 min)

**Me:** I start with n cities and no roads. Every day one road is added, and after each day I print the number of components and the size of the largest one. Are roads ever removed?

**Interviewer:** No. They only get added.

**Me:** Good, then components can only grow together, never fall apart. Do I have to answer a day before I see the next road?

**Interviewer:** The judge gives you the whole input. But imagine that the roads arrive live.

**Me:** Then I look for something that needs only a little work per road. Can the same road be built twice?

**Interviewer:** The statement doesn't exclude it.

**Me:** So I must not count roads. A road only matters if it joins two components. Let me draw the example with six cities, right before the fourth road.

```text
   before 2-5                      after 2-5

   1 --- 2     3 --- 4 --- 5       1 --- 2 --- 5 --- 4 --- 3     6

   6                               components: 3 - 1 = 2
   components: 3, largest: 3       largest:    2 + 3 = 5
```

**Me:** I didn't look at the whole map for this. I only needed three facts: 2 and 5 are in different components, one has 2 cities, and the other has 3. The new component has 5, and there's one component less.

**Interviewer:** And if I now build 1–3?

**Me:** They are in the same component, so I print `2 5` again. The hard part is to know this quickly.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | A new search over the map after every road is about 6 · 10^10 steps. Far too many. |
| One line of output per day | I can't wait for the end and count once. The answer must be kept up to date. |
| Every road joins two different cities | No road from a city to itself. It would do no harm: it is a road inside a component. |
| The cities have the numbers 1 to n | Arrays with n + 1 places, index 0 stays empty. No hash map is needed. |
| Time limit 1 s | Up to 400,000 input numbers and 200,000 output lines. Read with a buffer and print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Roads are never removed | Components only merge. This is what makes a small data structure possible. |
| The same road may appear again | I must test whether a road joins two components, and not count roads. |
| A city without a road counts as a component of size 1 | The counter starts with n and the largest size with 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Roads work in both directions | The statement speaks of a route between any two cities. That needs no direction. |
| It is fine to print all lines together at the end | The judge reads the finished output. A live system would print each line at once, with the same algorithm. |

### Edge cases I will keep in mind

- Two cities and one road: `2 1` with `2 1`.
- The same road three times: `3 3` with `1 2`, `2 1`, `1 2`.
- A ring, and then a new city: `4 4` with `1 2`, `2 3`, `3 1`, `3 4`.
- Roads that never touch: `6 3` with `1 2`, `3 4`, `5 6`.
- A chain that is built from its end: `5 4` with `4 5`, `3 4`, `2 3`, `1 2`.
- The largest inputs: 100,000 cities, as a chain, a star or merged in equal pairs.

## 4. Think out loud: from first idea to best solution

> "Walking over the map every day is correct, but it forgets everything overnight. So I keep the result: every city remembers the name of its component. Then the question 'same component?' is easy, and renaming becomes the expensive part. First I rename fewer cities. Then I ask whether I have to rename them at all."

### Approach 1: Walk through the whole map every day (too slow)

#### What I say out loud

> "After each road, I count the components as if I saw the map for the first time. I go through all cities, and from each one that I haven't seen I search everything that it can reach. Each search is one component, and the number of cities it finds is the size."

#### Intuition

The cities are the **nodes** of a graph, the roads its **edges**. I keep a list of neighbours per city. One breadth-first search visits exactly one component. An outer loop starts a search at each city that no search has seen. This is the standard way to count components, and [[cses-building-roads|Building Roads]] explains it from the start. The lesson is [[a8-connected-components|Connected Components]].

#### Algorithm

1. Start with empty neighbour lists.
2. For each day: add the road to both lists. Then:
   - mark all cities as unseen;
   - for each unseen city, start a search, count its cities, and add 1 to the number of components;
   - remember the largest count, and print both numbers.

#### Why it is correct

It follows the definition. A search from a city follows all roads, so it finds all cities that can be reached and no others. That is one component. The outer loop starts exactly one search in each component. And the lists hold exactly the roads that exist on this day.

#### Dry run

Example 2. Each entry is "start city: number of cities found".

| Day | Road | Searches | Prints |
|---|---|---|---|
| 1 | `1 2` | 1: 2, 3: 1, 4: 1, 5: 1, 6: 1 | `5 2` |
| 2 | `3 4` | 1: 2, 3: 2, 5: 1, 6: 1 | `4 2` |
| 3 | `4 5` | 1: 2, 3: 3, 6: 1 | `3 3` |
| 4 | `2 5` | 1: 5, 6: 1 | `2 5` |
| 5 | `1 3` | 1: 5, 6: 1 | `2 5` |

All six cities are visited on every day. City 6 never got a road, and still it was visited five times.

#### Java code

```java title="Approach 1: walk through the whole map every day (only for small maps)"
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

        StringBuilder out = new StringBuilder();
        for (int day = 0; day < m; day++) {
            int a = nextInt(), b = nextInt();
            roads.get(a).add(b);
            roads.get(b).add(a);
            out.append(survey(n, roads)).append('\n'); // look at the whole map again
        }
        System.out.print(out);
    }

    /** Walks through the whole map. Returns "components largest". */
    static String survey(int n, List<List<Integer>> roads) {
        boolean[] seen = new boolean[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int components = 0, largest = 0;
        for (int start = 1; start <= n; start++) {
            if (seen[start]) continue;
            components++;                              // the first city of a new component
            int cities = 0;
            seen[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int city = queue.remove();
                cities++;
                for (int next : roads.get(city)) {
                    if (!seen[next]) {
                        seen[next] = true;
                        queue.add(next);
                    }
                }
            }
            largest = Math.max(largest, cities);
        }
        return components + " " + largest;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m · (n + m))**, where n is the number of cities and m the number of roads. Each day visits n cities, and it reads every neighbour list once. On day k the lists hold 2k entries.

For the largest input, the cities alone are 2 · 10^5 · 10^5 = 2 · 10^10 visits. The lists add 2 · (1 + 2 + … + m), about 4 · 10^10 entries. Together that is 6 · 10^10 steps. With the rough guide of 10^8 simple steps per second, it would take about ten minutes.

#### Space complexity

**O(n + m)**: two list entries per road, and the marks and the queue with up to n entries.

#### The bridge to the next approach

> "In the last two days of the example, I walked over 1, 2, 3, 4 and 5 twice and learned nothing new. The searches throw away their result: which cities belong together. If I write that down, one road needs only two lookups. So every city gets the name of its component, and I store the size under this name."

### Approach 2: Give every component a name (too slow)

#### What I say out loud

> "Each city stores the name of its component. In the beginning, that's its own number. For a road I compare the two names. If they're equal, nothing changes. If not, I go through all cities and replace one name by the other. The sizes add up, the counter goes down by 1, and the largest size is the old one or the new one."

#### Intuition

One road can do only two things:

- **Its ends are in the same component.** Then nobody reaches a new city. Both numbers stay.
- **Its ends are in different components A and B.** Then everybody in A reaches everybody in B. Two components become one. Its size is size(A) + size(B). All others are untouched.

So the number of components goes down by 1 or stays. And the largest size can only change on this one new component. That gives `largest = max(largest, new size)`. I never have to search for the largest one, because no component ever shrinks.

What is left is the test "same component?". With a name for each component, it is one comparison.

#### Algorithm

1. `name[city] = city`, `size[city] = 1`, `components = n`, `largest = 1`.
2. For each road, look up the names a and b of its ends.
3. If they differ:
   - go through all cities and change the name b to a;
   - add `size[b]` to `size[a]`, subtract 1 from `components`, and update `largest`.
4. Print `components` and `largest`.

#### Why it is correct

**Invariant:** after each day, two cities have the same name exactly when they can reach each other, and `size[x]` is the number of cities with the name x.

At the start there are no roads, and all names are different. If a road joins two components, exactly the cities of these two must get a common name, and that is what the loop does. If the road lies inside a component, no reachability changes, and no name does.

#### Dry run

Example 2.

| Road | Names of its ends | What happens | Names of 1 … 6 | Prints |
|---|---|---|---|---|
| start | | | 1 2 3 4 5 6 | |
| `1 2` | 1, 2 | 2 becomes 1 | 1 1 3 4 5 6 | `5 2` |
| `3 4` | 3, 4 | 4 becomes 3 | 1 1 3 3 5 6 | `4 2` |
| `4 5` | 3, 5 | 5 becomes 3 | 1 1 3 3 3 6 | `3 3` |
| `2 5` | 1, 3 | 3 becomes 1, for three cities | 1 1 1 1 1 6 | `2 5` |
| `1 3` | 1, 1 | same name, nothing to do | 1 1 1 1 1 6 | `2 5` |

The last road costs two lookups. In Approach 1 it cost a walk over the whole map.

#### Java code

```java title="Approach 2: give every component a name (only for small maps)"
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
        int[] name = new int[n + 1];                   // name[city]: which component it is in
        int[] size = new int[n + 1];                   // size[x]: number of cities with the name x
        for (int city = 1; city <= n; city++) {
            name[city] = city;
            size[city] = 1;
        }

        int components = n, largest = 1;
        StringBuilder out = new StringBuilder();
        for (int day = 0; day < m; day++) {
            int a = name[nextInt()], b = name[nextInt()];
            if (a != b) {
                renameEverywhere(name, b, a);
                size[a] += size[b];
                components--;
                largest = Math.max(largest, size[a]);
            }
            out.append(components).append(' ').append(largest).append('\n');
        }
        System.out.print(out);
    }

    /** Every city with the old name gets the new one. Looks at all cities. */
    static void renameEverywhere(int[] name, int oldName, int newName) {
        for (int city = 1; city < name.length; city++) {
            if (name[city] == oldName) name[city] = newName;
        }
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n² + m)** in the worst case. A road inside a component costs O(1). A road that merges costs a loop over all n cities. There can be at most n − 1 merges, because each one lowers the number of components by 1, and it cannot go below 1.

For n = 100,000 that is up to 10^10 looks at a name. By the rough guide, that is about 100 seconds. It is much better than before, and still too slow.

#### Space complexity

**O(n)**: two arrays with n + 1 numbers. The roads are not stored any more.

#### The bridge to the next approach

> "For the road `1 2` I looked at all six cities to rename one. If I keep a list of the members, I touch only the cities that really change. And I have a choice: rename A to B, or B to A. On the fourth day I renamed three cities, but renaming the other two would have done the same job. So I always rename the smaller component."

### Approach 3: Rename only the smaller component

#### What I say out loud

> "Each component also has a list of its cities. For a merge, I walk over the list of the smaller component, rename its cities, and append this list to the other one. It looks like a small change. But now a city gets a new name only when its component at least doubles, and that can't happen often."

#### Intuition

The rule is called **small to large**, or **weighted union**. Watch one city. Each time it is renamed, it was in the smaller component, or in one of two equal ones. The new component has at least twice as many cities as its old one.

```text
size of the component of one city, each time this city is renamed

   1  ->  at least 2  ->  at least 4  ->  at least 8  ->  ...  ->  n

   100,000 cities: at most 16 doublings, since 2^17 = 131,072 > 100,000
```

Notice that the picture is about one city, and not about one merge. A single merge can rename 50,000 cities. But then these 50,000 cities have used up one of their 16 chances.

For the member lists I need no list objects. Each city stores the next city of its component, and 0 means "the end". This is a linked list inside an array. If I know the last city of a list, I can append another list in one step.

#### Algorithm

1. As before, plus `next[city] = 0` and `last[city] = city`. The list of component x starts with city x.
2. For a road with different names, let a be the name of the larger component and b the other one.
3. Walk from city b along `next` and give each city the name a.
4. Append the list: `next[last[a]] = b`, `last[a] = last[b]`.
5. Update sizes, counter and largest size as before, and print.

#### Why it is correct

The invariant of Approach 2 holds with the same argument. Which of the two names survives does not matter: after the merge, exactly the cities of both components share it.

The list of component x always starts with city x. This is true at the start. In a merge, the list of a keeps its first city, and the list of b goes behind it. So starting the walk in city b reaches all members of b.

#### Dry run

Example 2.

| Road | Larger, smaller | Renamed | Names of 1 … 6 | List of the merged component | Prints |
|---|---|---|---|---|---|
| `1 2` | 1, 2 | 2 | 1 1 3 4 5 6 | 1, 2 | `5 2` |
| `3 4` | 3, 4 | 4 | 1 1 3 3 5 6 | 3, 4 | `4 2` |
| `4 5` | 3, 5 | 5 | 1 1 3 3 3 6 | 3, 4, 5 | `3 3` |
| `2 5` | 3, 1 | 1, 2 | 3 3 3 3 3 6 | 3, 4, 5, 1, 2 | `2 5` |
| `1 3` | same name 3 | none | 3 3 3 3 3 6 | 3, 4, 5, 1, 2 | `2 5` |

On day 4, the name 3 survives, because its component has three cities and the other one has two. Five cities were renamed in total.

#### Java code

```java title="Approach 3: rename only the smaller component"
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
        int[] name = new int[n + 1];
        int[] size = new int[n + 1];
        int[] next = new int[n + 1];                   // member list: the city after this one, 0 = end
        int[] last = new int[n + 1];                   // last[x]: the end of the list of component x
        for (int city = 1; city <= n; city++) {
            name[city] = city;                         // the list of component x starts with city x
            size[city] = 1;
            last[city] = city;
        }

        int components = n, largest = 1;
        StringBuilder out = new StringBuilder();
        for (int day = 0; day < m; day++) {
            int a = name[nextInt()], b = name[nextInt()];
            if (a != b) {
                if (size[a] < size[b]) {               // a keeps its name: it must be the larger one
                    int t = a;
                    a = b;
                    b = t;
                }
                for (int city = b; city != 0; city = next[city]) name[city] = a;
                next[last[a]] = b;                     // append the list of b to the list of a
                last[a] = last[b];
                size[a] += size[b];
                components--;
                largest = Math.max(largest, size[a]);
            }
            out.append(components).append(' ').append(largest).append('\n');
        }
        System.out.print(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m + n log n)**. Each road costs two lookups. All renamings together are at most n · log₂ n, because each city is renamed at most log₂ n times. For n = 100,000 that is below 1.7 · 10^6.

How bad can it get? If equal components are merged again and again, half of the cities are renamed in each round. With 65,536 cities I counted 524,288 renamings, which is n / 2 · log₂ n. With 200,000 random roads between 100,000 cities, it was 200,740. This fits into one second without any trouble.

#### Space complexity

**O(n)**: four arrays with n + 1 numbers.

#### The bridge to the next approach

> "This already solves the problem. But look at the merge of day 4 again. I went to city 1 and to city 2 and wrote '3' into both. City 2 used to say 'my name is 1'. What if I leave that as it is, and only city 1 learns something new: 'ask 3'? Then city 2 asks 1, and 1 says 3. A merge writes one number. The price is that a lookup may take several steps, so I have to keep these ways short."

### Approach 4: Union-find (recommended)

#### What I say out loud

> "Every city points to a parent in the same component, and one city, the root, points to itself. The root represents the component. To test a road, I walk up from both ends and compare the roots. To merge, the root of the smaller component gets the other root as its parent. That's one write. The trees stay flat for two reasons: the smaller one always goes below the larger one, and every walk shortens its own path."

#### Intuition

Think of a company with many small teams. You ask a colleague: "Who is your boss?" You ask that person the same question, and so on, until someone says "I am my own boss". Two people are in the same team if you end at the same person. If team B joins team A, only the boss of B has to be told. All others keep their old answer, and it still leads to the right person.

This structure is called **union-find** or **disjoint set union** (DSU). "Disjoint" means that no city is in two groups. It has two operations:

- **find(x)** walks from x to the root.
- **union(a, b)** joins the groups of a and b.

It needs one array: `parent[x]`. A city x is a **root** when `parent[x] == x`.

```mermaid title="Example 2 before the road 2-5, and after it (arrows go to the parent)"
flowchart BT
    subgraph before["before: roots 1, 3 and 6"]
        B2["2"] --> B1["1, size 2"]
        B4["4"] --> B3["3, size 3"]
        B5["5"] --> B3
        B6["6, size 1"]
    end
    subgraph after["after: root 1 hangs below root 3"]
        A2["2"] --> A1["1"]
        A1 --> A3["3, size 5"]
        A4["4"] --> A3
        A5["5"] --> A3
        A6["6, size 1"]
    end
```

Notice the new arrow. The road is between 2 and 5, but the arrow goes from **root 1 to root 3**. If city 2 pointed to 5 instead, city 1 would stay behind, although it belongs to the group.

**Rule 1: union by size.** A tree could become a long chain. Then `find` would walk over all cities. To avoid that, the root of the smaller tree goes below the root of the larger one. The argument is the one of Approach 3, read in another way. There, a city in the smaller component got a new name. Here, it gets **one step further away from its root**. Both happen only when its component at least doubles. So no city is ever more than log₂ n steps from its root. For 100,000 cities that is 16.

This picture shows the worst case for 8 cities. Equal trees are merged each time: `1 2`, `3 4`, `5 6`, `7 8`, then `1 3`, `5 7`, then `1 5`.

```mermaid title="The deepest possible tree with 8 cities: city 8 is 3 steps from the root"
flowchart BT
    C2["2"] --> C1["1"]
    C3["3"] --> C1
    C5["5"] --> C1
    C4["4"] --> C3
    C6["6"] --> C5
    C7["7"] --> C5
    C8["8"] --> C7
```

8 = 2^3, and the depth is 3. To get depth 4, you would need 16 cities.

**Rule 2: path compression.** When I walk up from a city, I learn something about every city on the way: they all have the same root. So I may let them point higher, and the next walk is shorter. The full version lets all of them point to the root. That takes a second walk. My code uses a variant that needs only one loop, called **path halving**: each city that I stop at gets its grandparent as its new parent, and I continue there.

```text
find(8) in the tree above, first call

   before:   8 -> 7 -> 5 -> 1
   step 1:   parent[8] = 5, go to 5
   step 2:   parent[5] = 1 (as before), go to 1, the root
   after:    8 -> 5 -> 1        and   7 -> 5 -> 1

second call:

   step 1:   parent[8] = 1, go to 1
   after:    8 -> 1
```

The path went from 3 arrows to 2, and then to 1. City 7 was skipped, and it still points to 5. No city ever leaves its group, because a grandparent is in the same tree.

**How much do the rules save?** I counted the steps in all calls of `find` with 100,000 cities. The first column uses the roads `2 1`, `3 1`, `4 1`, …, `100000 1`. The second one uses 200,000 random roads.

| Version | Star: all steps (longest walk) | Random: all steps (longest walk) |
|---|---|---|
| no rule: the first city's root always goes on top | 4,999,850,001 (99,998) | 2,128,575,000 (16,990) |
| only path halving | 99,998 (1) | 748,736 (9) |
| only union by size | 99,998 (1) | 573,655 (7) |
| both | 99,998 (1) | 291,450 (3) |

Each rule alone removes nearly all of the work. Both together are the standard.

#### Algorithm

1. `parent[city] = city` and `size[city] = 1` for all cities. `components = n`, `largest = 1`.
2. For each road, set a and b to the roots of its ends.
3. If a and b differ:
   - swap them if a has the smaller tree;
   - set `parent[b] = a` and add `size[b]` to `size[a]`;
   - subtract 1 from `components` and update `largest` with `size[a]`.
4. Print `components` and `largest`.

`find(city)`: while the city is not its own parent, let it point to its grandparent, and go there.

#### Why it is correct

- **A walk always ends.** Only a root gets a new parent in a merge, and that parent is the root of another tree. So the arrows never form a circle. Halving moves an arrow further up on the same path, so it creates no circle either.
- **Same root means same component.** At the start, each city is alone. A road between two trees merges exactly the two components that it connects. A road inside a tree changes nothing, and it changes nothing on the map either.
- **The sizes of the roots are right.** After a merge, the root a stands for both groups, and its size is the sum. The old entry of b is never read again, because b is no root any more.
- **The two printed numbers are right.** `components` goes down by 1 exactly when two components become one. Components never shrink, so the maximum of all sizes that ever existed is also the maximum of today.

**Invariant:** after each day, the trees are exactly the components, `size[root]` is the number of cities in the tree, `components` is the number of roots, and `largest` is the largest of these sizes.

**The 30-second version to say to the interviewer:**

> "Each component is a tree of parent pointers, and its root represents it. For a road, I find both roots. If they're equal, the road is inside a component and the answer stays. If not, I hang the smaller tree below the larger root, add the sizes, subtract one component, and compare the new size with the maximum. A city gets deeper only when its component doubles, so no walk is longer than log n. And the walks shorten the paths, so in total it's almost linear."

#### Dry run

Example 2.

| Road | Roots | What happens | parent of 1 … 6 | size of the roots | Prints |
|---|---|---|---|---|---|
| start | | | 1 2 3 4 5 6 | all 1 | |
| `1 2` | 1, 2 | sizes 1 and 1: 2 goes below 1 | 1 1 3 4 5 6 | 1: 2 | `5 2` |
| `3 4` | 3, 4 | sizes 1 and 1: 4 goes below 3 | 1 1 3 3 5 6 | 1: 2, 3: 2 | `4 2` |
| `4 5` | 3, 5 | sizes 2 and 1: 5 goes below 3 | 1 1 3 3 3 6 | 1: 2, 3: 3 | `3 3` |
| `2 5` | 1, 3 | sizes 2 and 3: swap, 1 goes below 3 | 3 1 3 3 3 6 | 3: 5 | `2 5` |
| `1 3` | 3, 3 | same root, nothing to do | 3 1 3 3 3 6 | 3: 5 | `2 5` |

In the size column, the roots with size 1 are left out. Compare day 4 with Approach 3. There, cities 1 and 2 got a new name. Here, only `parent[1]` changed. City 2 still points to 1, and from there the way leads to 3.

#### Java code

```java title="Approach 4: union-find (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;                               // parent[root] == root

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        parent = new int[n + 1];
        int[] size = new int[n + 1];                   // only the entries of roots are up to date
        for (int city = 1; city <= n; city++) {
            parent[city] = city;                       // every city is a tree of its own
            size[city] = 1;
        }

        int components = n, largest = 1;
        StringBuilder out = new StringBuilder();
        for (int day = 0; day < m; day++) {
            int a = find(nextInt()), b = find(nextInt());
            if (a != b) {                              // the road joins two components
                if (size[a] < size[b]) {
                    int t = a;
                    a = b;
                    b = t;
                }
                parent[b] = a;                         // the smaller tree goes below the larger root
                size[a] += size[b];
                components--;
                largest = Math.max(largest, size[a]);
            }
            out.append(components).append(' ').append(largest).append('\n');
        }
        System.out.print(out);
    }

    /** The root of the tree that contains city. Shortens the path on the way up. */
    static int find(int city) {
        while (parent[city] != city) {
            parent[city] = parent[parent[city]];       // skip one: point to the grandparent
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

**O(n + m · α(n))** in total. Here α is the inverse Ackermann function. It grows so slowly that it is at most 4 for every n that fits into a computer.

Let me be precise about what this means:

- The bound is **amortised**. It is about all calls together. One single `find` can take more steps.
- A single `find` never takes more than log₂ n steps. That is 16 here, and union by size alone guarantees it. I proved this part above.
- I did not prove the part with α. It is a known theorem by Tarjan, and it holds for path halving as well, if you combine it with union by size. The lesson [[a8-union-find|Union-Find]] says more about it.

In an interview, "O(log n) per road by union by size, and almost constant with path compression" is a complete answer.

For the largest input there are 400,000 calls of `find`. On random roads I counted 291,450 steps in them, less than one step per call. Reading the input and printing 200,000 lines takes longer than that.

#### Space complexity

**O(n)**: two arrays with n + 1 numbers. The output text has up to 200,000 lines. It is output, so I don't count it. If each line is sent at once, it needs no memory.

## 5. Comparison table

n = number of cities (at most 100,000), m = number of roads (at most 200,000). α is the inverse Ackermann function, at most 4 in practice. Nothing here depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk through the whole map every day | O(m · (n + m)) | O(m · (n + m)), about 6 · 10^10 | O(n + m) |
| 2. Give every component a name | O(n² + m) | O(n² + m), about 10^10 | O(n) |
| 3. Rename only the smaller component | O(m + n log n) | O(m + n log n) | O(n), four arrays |
| 4. Union-find | O(n + m · α(n)) | O(n + m · α(n)) | O(n), two arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk through the whole map every day | Follows the definition | Starts from zero each day | To test the others on small maps |
| 2. Give every component a name | One lookup per question; the idea behind all later ones | Looks at all cities for every merge | As a step in the explanation |
| 3. Rename only the smaller component | Fast enough; a lookup is always one step; the members can be listed | One merge can take n / 2 steps; four arrays | You also need the list of members |
| 4. Union-find | Short; a merge writes one arrow; no step is expensive | The members of a group are not listed; roads can't be removed | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say Approach 1 in one sentence, then derive the names, and go from there to the parent pointers. That shows that you understand the structure and did not only memorise it.

**Is it optimal?** For practical purposes, yes. A correct program must read essentially all roads in the worst case and print m lines, so Ω(n + m) is a lower bound for an input where all cities appear. Union-find is above that only by the factor α(n) ≤ 4.

**When another one is better in practice:** if the task also asks "print all cities of this component", take Approach 3. It keeps the member lists, and it is a respected solution in its own right.

**When to stop:** after union by size and one form of path compression. Do not spend time on the choice between size and rank, or between full compression and halving. They have the same bounds. Here, size is the natural choice, because you have to print it anyway.

## 7. Interview script: code it and test it

### What I say while coding

> "The cities start at 1, so the arrays have n + 1 places. Every city is its own parent and has size 1."

> "`components` starts with n and `largest` with 1. That's the map without roads."

> "I call `find` for both numbers right away. After this line, a and b are roots, and I never use the cities themselves again. That way I can't link the wrong ones by accident."

> "The swap makes sure that a is the root of the larger tree. Then there's one line that links and one line that adds."

> "`find` is a loop and not a recursion. With union by size, a recursion would be at most 17 calls deep, so it would be fine. But if I forgot the size rule, a chain of 100,000 cities could overflow the stack. The loop has no such risk."

> "The print line is outside of the `if`. A road that changes nothing still needs its line."

> "I collect the lines in a `StringBuilder` and print once. 200,000 separate prints would be slow."

### Testing out loud

**Normal case:** the CSES example, `1 2`, `1 3`, `4 5`. City 2 goes below 1: `4 2`. City 3 goes below 1, size 3: `3 3`. City 5 goes below 4, size 2, the largest stays 3: `2 3`. Correct.

**Two cities:** n = 2, road `2 1`. Equal sizes, so 1 goes below 2. Prints `1 2`. Correct.

**The same road three times:** n = 3, `1 2`, `2 1`, `1 2`. The first one merges: `2 2`. The others find root 1 on both sides. Prints `2 2` three times. Correct.

**A ring and a new city:** `1 2`, `2 3`, `3 1`, `3 4`. Prints `3 2` and `2 3`. The road `3 1` finds root 1 twice: `2 3` again. City 4 goes below 1: `1 4`. Correct.

**Roads that never touch:** `1 2`, `3 4`, `5 6`. Three merges with sizes 1 and 1. Prints `5 2`, `4 2`, `3 2`. The largest stays 2. Correct.

**A chain from its end:** `4 5`, `3 4`, `2 3`, `1 2`. City 5 goes below 4. Then 3, 2 and 1 are always the smaller tree, so each goes directly below 4. Parents 4 4 4 4 4, no chain. Prints `4 2`, `3 3`, `2 4`, `1 5`. Correct.

**The largest inputs:** a chain and a star with 100,000 cities both end with `1 100000`. If components are merged in equal pairs, no walk can be longer than 16 steps.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Roads are never removed, repeated roads, single cities |
| First idea and its cost | 3 min | New search each day, 6 · 10^10 steps |
| What one road can change | 4 min | Same component or not; counter and maximum |
| From names to parent pointers | 7 min | Rename the smaller one, then only the root |
| Code | 7 min | Two arrays, `find`, merge, output |
| Trace | 4 min | Example 2 with the swap; a repeated road |
| Challenges and follow-ups | the rest, about 17 min | Depth, removal of roads, members |

**Where the time should go:** into the step from names to parent pointers, and into the argument with the doubling. The code has about ten lines that matter.

**If you get stuck:**

1. Write down what one road can change. The two cases already give you the counter and the maximum.
2. If you don't remember union-find, write Approach 3. It is fast enough, and it uses nothing but arrays.
3. If a test fails, print `parent` after each road, and check that only roots got a new parent.

## 9. Interviewer challenges

### About the structure

#### Why is a walk never longer than log n?

**What they are testing:** whether you know the reason, or only the name of the rule.

**How to reason:** follow one city and ask when its distance to the root grows.

**What I say:** "The distance of a city grows by 1 only when its root gets a parent. With union by size, that happens only if its tree is the smaller one, or if both are equal. So its new tree is at least twice as large. Starting with 1, it can double at most log₂ n times. For 100,000 cities that's 16."

**Nuance:** the bound is reached. If you always merge equal trees, 2^k cities give a tree of depth k. With path compression, the trees are usually much flatter, but the worst case of one single call stays logarithmic.

#### What does each of the two rules give you alone?

**What they are testing:** whether you can separate a worst case from an amortised bound.

**How to reason:** ask what the rule guarantees for one call, and what for many calls.

**What I say:** "Union by size alone gives at most log n steps for every single call. Path compression alone gives no such promise: one call can still walk over a long chain. But that walk repairs the chain, so many calls together cost O(log n) each on average. Both together give the α bound, on average over all calls."

**Nuance:** say "amortised" and not "expected". Nothing here is random. The average is over the calls of one run, and it holds for every input.

#### Would you write `find` recursively?

**What they are testing:** whether you connect the depth of the tree with the call stack.

**How to reason:** the recursion is as deep as the path is long. So ask how long a path can get.

**What I say:** "With union by size it's safe, because paths have at most 16 steps. Without it, it's not. I built a chain with the roads `2 1`, `3 2`, `4 3` and so on, without the size rule, and then asked for the root of city 1. With Java 17 on my laptop, 20,000 cities worked, and 50,000 gave a `StackOverflowError`. So I write the loop. It's as short as the recursion."

**Nuance:** the limit depends on the machine and the stack size. Do not rely on a number. The point is that the loop has no limit at all.

### About the answer

#### How do you know the largest component without searching for it?

**What they are testing:** whether you see that this works only because components never shrink.

**How to reason:** ask which sizes changed on this day.

**What I say:** "Only one component is new, and it's larger than the two it was made of. All others kept their size. So the maximum is the old maximum or this new size. One comparison is enough."

**Nuance:** if roads could be removed, the largest component could fall apart, and the maximum would have to go down. Then I would need a structure with all sizes, for example a `TreeMap` from size to count.

## 10. Follow-up questions the interviewer might ask

**"Roads break down instead of being built. All breakdowns are known in advance."**
Read them backwards. Start with the map after the last breakdown, and add the roads in reverse order. A removal becomes a merge. Store the answers and print them in reverse. O(n + (m + k) · α(n)) time with k breakdowns, O(n + m + k) space. [[cses-network-breakdown|Network Breakdown]] is this problem.

**"On which day did cities a and b become connected for the first time?"**
Use union by size without compression, and store with each arrow the day on which it was made. On the way up the days only grow. So walk from both cities, always from the one with the earlier arrow, until they meet. The last day used is the answer. O(log n) per question, O(n) space. [[cses-new-roads-queries|New Roads Queries]] asks this.

**"How many pairs of cities can reach each other after each day?"**
Keep a sum. A merge of the sizes s and t adds s · t new pairs. Use `long`: with 100,000 cities there are almost 5 · 10^9 pairs. Still O(α(n)) amortised per day. The same product appears in [[cses-transfer-speeds-sum|Transfer Speeds Sum]].

**"Print all cities of the component of x."**
Union-find alone can't list them without a walk over all n cities. Add the `next` and `last` arrays of Approach 3 to it. Then the list takes O(size) time, and a merge stays O(1) after the two finds. Space O(n).

**"The roads are one-way."**
Then "a reaches b" does not mean that b reaches a, and groups with a common root don't describe it any more. If a component should mean "all can reach each other", you need strongly connected components; see [[a8-scc|Strongly Connected Components]]. For a fixed map that is O(n + m).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting roads: components = n − number of roads.** This is right only if no road closes a ring. In Example 2 it gives 6 − 5 = 1 after the last day, and the right number is 2.
- **Claiming O(1) for each `find`.** The bound is amortised, and it is α(n), not a constant. One call can take up to log₂ n steps.
- **Believing that compression updates everything.** It changes only the cities on the path that was walked. Others can still be two or more steps away. So `parent[x]` is not always the root.
- **Thinking that the depth of the tree says something about the map.** The arrows are not roads. In Example 2, city 1 points to 3, long before the road `1 3` is built.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Linking the cities instead of their roots
> With `parent[y] = x` for the road `x y`, the roads `1 3`, `2 3`, `1 2` with n = 4 print `3 2`, `2 3`, `1 4`. City 3 forgets city 1 when it gets the new parent 2. The third road then looks like a merge, and the largest component has 4 cities, although city 4 has no road.

> [!MISTAKE] Comparing `parent[a]` and `parent[b]`
> The parent is not always the root. With n = 4 and the roads `1 2`, `3 4`, `1 3`, `2 4`, the program prints `0 6` at the end: no components, and one with 6 cities. The parents of 2 and 4 are 1 and 3, although both cities have the root 1.

> [!MISTAKE] Counting down for every road
> If `components--` is outside of the `if`, the same road three times with n = 3 gives `2 2`, `1 2`, `0 2`.

- **`largest = size[a]` without the maximum.** For the roads `1 2`, `2 3`, `4 5` with n = 5, the last line is then `2 2` instead of `2 3`.
- **Forgetting `last[a] = last[b]` in Approach 3.** The next append then overwrites a link, and cities drop out of the list. Example 2 still prints the right numbers. The roads `1 2`, `1 3`, `4 5`, `4 6`, `4 7`, `1 4`, `2 4` show it: the last line is then `0 10` instead of `1 7`.
- **Arrays of length n.** City n is out of range. With n = 4 and the road `2 4`, it is an `ArrayIndexOutOfBoundsException`.
- **Printing only when something changed.** The output must have m lines.
- **`Scanner` and `println`.** With 400,000 numbers and 200,000 lines, use a buffered reader and one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** groups that only grow together. Keep one representative per group, and store the facts about the group (its size) at the representative.

**Signals in the problem statement:**

- Connections are added one by one, and a question follows after each of them.
- "Are these two in the same group?", "how many groups?", "how large is the largest group?"
- Nothing is ever removed, or all removals are known in advance.
- Nobody asks for the route itself.

**Related problems in this list:**

- [[nc-number-of-connected-components|Number of Connected Components]]: the same structure, but only one answer at the end.
- [[nc-redundant-connection|Redundant Connection]]: find the edge for which both roots are equal.
- [[nc-accounts-merge|Accounts Merge]]: the groups are people, and a shared email is the road.
- [[cses-network-breakdown|Network Breakdown]]: connections disappear, so read them backwards.
- [[cses-school-excursion|School Excursion]]: the sizes of the groups are the input for a second problem.
- [[cses-road-reparation|Road Reparation]]: roads with prices, added from the cheapest to the most expensive.

**Takeaway:** if groups only merge, don't recompute them. Let one representative per group carry the answer, and update it on a merge.

## 13. 60-second revision card

**Key insight:** a road either lies inside a component, and nothing changes, or it turns two components into one. A merge only needs one new arrow between the two roots.

**Invariant:** the trees are the components, `size[root]` is the number of cities, `components` is the number of roots, and `largest` is the maximum of the sizes.

**Complexity:** O(n + m · α(n)) amortised, O(n) space. One `find` takes at most log₂ n steps.

**Code skeleton:**

```java title="Road Construction: the core"
import java.util.Scanner;

public class Main {
    static int[] parent;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);           // use fast input when you submit
        int n = in.nextInt(), m = in.nextInt();
        parent = new int[n + 1];
        int[] size = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            parent[i] = i;
            size[i] = 1;
        }
        int components = n, largest = 1;
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            int a = find(in.nextInt()), b = find(in.nextInt());
            if (a != b) {
                if (size[a] < size[b]) { int t = a; a = b; b = t; }
                parent[b] = a;                         // smaller root below larger root
                size[a] += size[b];
                components--;
                largest = Math.max(largest, size[a]);
            }
            out.append(components).append(' ').append(largest).append('\n');
        }
        System.out.print(out);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- Link roots, not cities. Compare roots, not parents.
- Count down only for a real merge, but print a line for every road.
- `size` is valid only at a root.
- Use a loop for `find`, or be sure about the union by size.

**What to say in one breath:** "Every component is a tree of parent pointers. For each road I find both roots. If they differ, the smaller tree goes below the larger one, the sizes add up, there's one component less, and the maximum is updated with the new size. Union by size keeps every walk below log n, path compression makes it almost constant."
