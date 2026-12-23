---
problemId: cses-hamiltonian-flights
title: Hamiltonian Flights
source: cses
sourceUrl: https://cses.fi/problemset/task/1690
difficulty: medium
patterns: [graphs, bitmask-dp, dp, counting, inclusion-exclusion]
relatedLessons: [a11-bitmask-dp, a13-bitmasking, a8-graph-representation, a11-memoization, a11-tabulation]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n cities and m one-way flights. You start in city 1 and want to end in city n. On the way you must visit every city exactly once. Count the possible routes, and print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: 4 cities and the 6 flights `1 2`, `1 3`, `2 3`, `3 2`, `2 4`, `3 4`
- Output: `2`
- Why: the routes are 1 → 2 → 3 → 4 and 1 → 3 → 2 → 4. The route 1 → 2 → 4 does not count, because it leaves out city 3.

**Example 2** (an extra example)

- Input: 5 cities and the 10 flights `1 2`, `1 3`, `2 3`, `2 3`, `3 2`, `2 4`, `3 4`, `4 3`, `4 5`, `3 5`
- Output: `4`
- Why: the orders are 1 2 3 4 5, then 1 2 4 3 5, and 1 3 2 4 5. There are two flights from 2 to 3, and they count as different. So the first order gives 2 routes, and there are 2 + 1 + 1 = 4 in total.

**What the problem statement guarantees**

- 2 ≤ n ≤ 20.
- 1 ≤ m ≤ n².
- 1 ≤ a, b ≤ n for each flight from a to b.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that all flights are different, and it does not forbid a flight from a city to itself. The CSES tests stored with this site contain the same flight several times. There, each of these flights gives its own route.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question sounds like a search through a map, but a plain search is far too slow.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw the map of Example 2 and find all orders by hand.
3. How many orders can there be at most for n = 20, if there is a flight between any two cities?
4. Two travellers are both in city 4 now. One came by 1 → 2 → 3 → 4, the other one by 1 → 3 → 2 → 4. Compare what each of them can still do.
5. Write a solution that can handle n = 20, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Think about the two travellers in step 4. Which facts about the past matter for the rest of the trip? The order of the visited cities is not one of them.

> [!HINT] Hint 2: the kind of tool you need
> Keep one count for each pair of "which cities were visited" and "where am I now". With 20 cities there are about a million sets of cities, so a table is possible. A set can be written as a whole number: bit i says whether city i is in it.

> [!HINT] Hint 3: almost the whole plan
> The count for (set, city) is the number of routes that start in city 1, visit exactly this set, and end in this city. Take the city out of the set. For each city that may have been the one before, multiply its count for the smaller set by the number of flights between the two, and add everything up. Go through the sets in increasing order. Skip sets without city 1, and sets with city n that are not complete. The answer is the count for all cities, ending in city n.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 4, not 3
- [ ] Two cities with two flights `1 2` give 2
- [ ] Two cities with only the flight `2 1` give 0
- [ ] n = 20 with a flight between any two cities gives 660911389, within a second
- [ ] I can say how much memory my table needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count routes from city 1 to city n that visit every city exactly once. So each route has n − 1 flights. May a route pass through city n and come back later?

**Interviewer:** Each city exactly once, and the route ends in city n.

**Me:** So city n can only be the last one, and city 1 only the first one. Then flights into city 1 and out of city n are never used. Are the flights one-way?

**Interviewer:** Yes.

**Me:** Can the same flight be listed twice?

**Interviewer:** The limits don't exclude it. If there are two flights from a to b, count them as two different ways to travel.

**Me:** That changes how I store the map. A yes/no table is not enough, so I'll store the **number** of flights for each pair. And a flight from a city to itself?

**Interviewer:** May appear in the input.

**Me:** It can't be used, since the city would be visited twice. Let me draw Example 2.

```mermaid title="Example 2: five cities"
flowchart LR
    A(("1")) --> B(("2"))
    A --> C(("3"))
    B -->|2 flights| C
    C --> B
    B --> D(("4"))
    C --> D
    D --> C
    D --> E(("5"))
    C --> E
```

**Me:** From 1 to 5 through 2, 3 and 4 in any order. There are 3! = 6 orders to test.

```text
1 2 3 4 5    1·2·1·1 = 2 routes      (two flights from 2 to 3)
1 2 4 3 5    1·1·1·1 = 1 route
1 3 2 4 5    1·1·1·1 = 1 route
1 3 4 2 5    no flight from 4 to 2
1 4 2 3 5    no flight from 1 to 4
1 4 3 2 5    no flight from 1 to 4
                       4 routes
```

**Me:** For n = 20 this method would test 18! orders. That's about 6.4 · 10^15. I need something better.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 20 | There are 2^20 sets of cities. A table over sets is possible, and going through all orders is not. |
| 1 ≤ m ≤ n² | At most 400 flights. A table with n × n numbers is a good way to store them. |
| 1 ≤ a, b ≤ n | a and b may be equal, and a pair may appear again. |
| Print the count modulo 10^9 + 7 | I reduce the sums. A product of two values needs `long`. |
| Time limit 1 s | Sets times cities times cities is at most 4 · 10^8, so I should skip what can't be used. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal flights count separately | I store how many flights there are, and multiply. |
| A flight from a city to itself may appear | It is never used, because its city is already visited. |
| The route ends in city n | A route that reaches city n early is dead. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each flight is on its own line | I read m lines after the first one. |
| In the code, city 1 has index 0 and city n has index n − 1 | Then the cities fit to the bits 0 to n − 1. |

### Edge cases I will keep in mind

- Two cities, no city in between: `2 1` with the flight `1 2`. The answer is 1.
- The same flight twice: `2 2` with `1 2` and `1 2`. The answer is 2.
- Only the wrong direction: `2 1` with `2 1`. The answer is 0.
- A city that can't be visited on the way: 3 cities with the flights `1 3`, `2 2`, `3 1` and `2 1`. The answer is 0.
- The largest input: n = 20 with a flight between any two cities. The answer is 18! modulo 10^9 + 7, which is 660911389.

## 4. Think out loud: from first idea to best solution

> "I start with a search that follows every flight to a city that was not visited yet. It counts the routes one by one. Then I compare two routes that have visited the same cities and are in the same city now. Their future is the same, so I store the number of ways to finish. Next, I turn this around and fill a table from small sets to large ones. In the end I look at what is stored and never used, and make the table much smaller."

### Approach 1: Follow every route (too slow)

#### What I say out loud

> "I stand in a city and mark it as visited. I try each city that isn't visited yet and has a flight from here. When I arrive in city n, the route counts if all n cities were visited. If there are two flights to the next city, everything after it counts twice."

#### Intuition

This is a depth-first search with an undo step, also called **[[a9-constraint-backtracking|backtracking]]**. A route that visits every node of a graph exactly once is called a **Hamiltonian path**, which explains the title of the problem. Here is the whole search for Example 2.

```text
1
├── 2
│   ├── 3                 (2 flights: everything below counts twice)
│   │   ├── 4
│   │   │   └── 5         complete: 1 way, times 2
│   │   └── 5             city 4 is missing: 0
│   └── 4
│       ├── 3
│       │   └── 5         complete: 1 way
│       └── 5             city 3 is missing: 0
└── 3
    ├── 2
    │   └── 4
    │       └── 5         complete: 1 way
    ├── 4
    │   └── 5             city 2 is missing: 0
    └── 5                 cities 2 and 4 are missing: 0
```

Notice how many branches end in city 5 too early. The search only finds out at the end that a city is missing.

#### Algorithm

1. Read the flights into a table: `flights[a][b]` is the number of flights from a to b.
2. `travel(city, count)`: in city n, return 1 if `count` is n, else 0.
3. Otherwise, for each city `next` that is not visited and has a flight: mark it, add `flights[city][next]` times the result of `travel(next, count + 1)`, and unmark it.
4. Print `travel` for city 1 with one visited city.

#### Why it is correct

- **Only valid routes count:** a visited city is never entered again, and at the end all n cities must be done.
- **None is missed and none is counted twice:** a route is a sequence of flights. The search splits by the next city, and the factor counts which of the equal flights is taken.
- **Stopping in city n is right:** a route that goes on from there would have to come back to city n.

#### Dry run

Example 2. The table shows each arrival in city 5.

| Route | Cities visited | `count` | Returns | Factor on the way | Added to the answer |
|---|---|---|---|---|---|
| 1 2 3 4 5 | all | 5 | 1 | 2 | 2 |
| 1 2 3 5 | 4 is missing | 4 | 0 | 2 | 0 |
| 1 2 4 3 5 | all | 5 | 1 | 1 | 1 |
| 1 2 4 5 | 3 is missing | 4 | 0 | 1 | 0 |
| 1 3 2 4 5 | all | 5 | 1 | 1 | 1 |
| 1 3 4 5 | 2 is missing | 4 | 0 | 1 | 0 |
| 1 3 5 | 2 and 4 are missing | 3 | 0 | 1 | 0 |

**The undo step:** after the first row the search goes back from 5 to 4 and then to 3, and unmarks 5 and 4. Only then can it try the flight 3 → 5. In total there are 17 calls. The program prints `4`.

#### Java code

```java title="Approach 1: follow every route (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static int n;
    static int[][] flights;
    static boolean[] visited;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        n = Integer.parseInt(line.nextToken());
        int m = Integer.parseInt(line.nextToken());
        flights = new int[n][n];                            // flights[a][b] = number of flights from a to b
        for (int i = 0; i < m; i++) {
            line = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(line.nextToken()) - 1; // city 1 is index 0, city n is index n - 1
            int b = Integer.parseInt(line.nextToken()) - 1;
            flights[a][b]++;
        }

        visited = new boolean[n];
        visited[0] = true;
        System.out.println(travel(0, 1));
    }

    /** The number of ways to finish a route that is in `city` and has visited `count` cities. */
    static long travel(int city, int count) {
        if (city == n - 1) return count == n ? 1 : 0;       // the last city: every city must be done
        long ways = 0;
        for (int next = 0; next < n; next++) {
            if (visited[next] || flights[city][next] == 0) continue;
            visited[next] = true;
            ways += flights[city][next] * travel(next, count + 1) % MOD;
            visited[next] = false;                          // undo
        }
        return ways % MOD;
    }
}
```

#### Time complexity

**O((n − 2)! · n) in the worst case.** With a flight between any two cities, there are (n − 2)! complete routes, and the number of calls is a small multiple of this. Each call has a loop over n cities.

I counted 3,914 calls for n = 8 and 219,202 calls for n = 10. For n = 20 there are 18! ≈ 6.4 · 10^15 routes. At a rough 10^8 per second, that's about two years.

#### Space complexity

**O(n)** for the marks and the open calls, plus O(n²) for the table of flights.

#### The bridge to the next approach

> "In the picture, the box '4 and then 5' appears more than once. After 1 → 2 → 3 → 4 and after 1 → 3 → 2 → 4, I've visited the same cities and I'm in the same city. What remains is the same. The order of the past doesn't matter any more. So the number of ways to finish depends on two things only: the set of visited cities, and the current city."

### Approach 2: Remember the set and the city

#### What I say out loud

> "finish(city, set) is the number of ways to go on from this city, if exactly the cities in the set have been visited. I store each result. The set is a whole number whose bits say which cities are in it."

#### Intuition

What I must know about the past is called a **state**. Storing the result for each state is called **memoization**. The page [[cses-dice-combinations|Dice Combinations]] introduces both slowly, and [[cses-elevator-rides|Elevator Rides]] shows how a set becomes the index of an array. In short: each city gets one binary digit, and 1 means "visited". Such a number is a **bitmask**.

```text
city           5   4   3   2   1
value of bit  16   8   4   2   1

{1, 2, 3}      0   0   1   1   1    =  7
{1, 2, 3, 4}   0   1   1   1   1    = 15
all cities     1   1   1   1   1    = 31
```

The index of a city is its number minus 1, so city 1 has bit 0. These expressions are used below:

| Java | In words |
|---|---|
| `1 << i` | the set with only the city of index i |
| `(set & (1 << i)) != 0` | is this city in the set? |
| `set \| (1 << i)` | the set together with this city |
| `set ^ (1 << i)` | the set without this city, if it was in it |

Here is where two paths of Example 2 meet. Dead ends are left out.

```mermaid title="States (visited set, current city) of Example 2"
flowchart LR
    S["{1}, in 1: 4 ways"] --> A["{1,2}, in 2: 3 ways"]
    S --> B["{1,3}, in 3: 1 way"]
    A -->|2 flights| C["{1,2,3}, in 3: 1 way"]
    A --> D["{1,2,4}, in 4: 1 way"]
    B --> E["{1,2,3}, in 2: 1 way"]
    C --> F["{1,2,3,4}, in 4: 1 way"]
    E --> F
    D --> G["{1,2,3,4}, in 3: 1 way"]
    F --> H["all, in 5: finished"]
    G --> H
```

Notice the two boxes with the set {1,2,3}. The set is the same, but the city is not, so they are different states. And notice {1,2,3,4} in city 4: two arrows lead to it. The second time, its result is read.

#### Algorithm

1. Make a table `memo[city][set]`, filled with −1 for "not known yet".
2. `finish(city, set)`: in city n, return 1 if the set contains all cities, else 0.
3. If the result is stored, return it.
4. Otherwise add up `flights[city][next] * finish(next, set with next)` over all cities `next` outside the set. Store the sum modulo 10^9 + 7.
5. Print `finish(city 1, {city 1})`.

#### Why it is correct

It adds up the same numbers as Approach 1. A stored result may be reused, because the calculation uses only the city, the set and the flights. How the route got here plays no role. The set grows with each call, so the calls end.

#### Dry run

Example 2. The rows show the moments at which a result is stored or read.

| Moment | State | Sum | Result |
|---|---|---|---|
| store | in 4, {1,2,3,4} | 1 way from city 5 | 1 |
| store | in 3, {1,2,3} | 1 from city 4, 0 from city 5 | 1 |
| store | in 3, {1,2,3,4} | 1 way from city 5 | 1 |
| store | in 4, {1,2,4} | 1 from city 3, 0 from city 5 | 1 |
| store | in 2, {1,2} | **2 · 1** from city 3, 1 from city 4 | 3 |
| **read** | in 4, {1,2,3,4} | | 1 |
| store | in 2, {1,2,3} | 1 from city 4 | 1 |
| store | in 4, {1,3,4} | 0 from city 5 | 0 |
| store | in 3, {1,3} | 1 from city 2, 0 from 4, 0 from 5 | 1 |
| store | in 1, {1} | 3 from city 2, 1 from city 3 | 4 |

There are 16 calls instead of 17. The gain is tiny here, but it grows quickly: for n = 10 with all flights it's 4,618 calls instead of 219,202. The program prints `4`.

#### Java code

```java title="Approach 2: remember the set and the city"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int UNKNOWN = -1;
    static int n;
    static int[][] flights;
    static int[][] memo;                                    // memo[city][set]

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        n = Integer.parseInt(line.nextToken());
        int m = Integer.parseInt(line.nextToken());
        flights = new int[n][n];                            // flights[a][b] = number of flights from a to b
        for (int i = 0; i < m; i++) {
            line = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(line.nextToken()) - 1; // city 1 is index 0, city n is index n - 1
            int b = Integer.parseInt(line.nextToken()) - 1;
            flights[a][b]++;
        }

        memo = new int[n][1 << n];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        System.out.println(finish(0, 1));                   // in city 1; the set holds only city 1
    }

    /** The number of ways to finish a route that is in `city` and has visited the cities in `set`. */
    static int finish(int city, int set) {
        if (city == n - 1) return set == (1 << n) - 1 ? 1 : 0;
        if (memo[city][set] != UNKNOWN) return memo[city][set];
        long ways = 0;
        for (int next = 0; next < n; next++) {
            if ((set & (1 << next)) != 0 || flights[city][next] == 0) continue;
            ways += (long) flights[city][next] * finish(next, set | (1 << next));
        }
        return memo[city][set] = (int) (ways % MOD);
    }
}
```

#### Time complexity

**O(2^n · n²).** There are at most 2^n · n states, and each one is worked out once with a loop over n cities.

Not all states can occur: city 1 is always in the set, and city n never is before the end. For n = 20 with all flights I counted 2,359,297 stored results and 22,413,332 calls. The loops make about 2,359,297 · 20 ≈ 47 million steps. At a rough 10^8 per second that is inside the limit.

#### Space complexity

**O(2^n · n)**: the table has 20 · 2^20 = 20,971,520 places of type `int`. That's 83,886,080 bytes, about 84 MB. The limit is 512 MB, so it fits. The recursion is at most n calls deep, because each call adds a city, so the call stack is no danger here.

#### The bridge to the next approach

> "This is already fast enough. But I can do it without recursion. Each call goes to a larger set, and a larger set is a larger number. So if I turn the question around and count the routes that lead **to** a state, I can go through the sets in the order 1, 2, 3, and so on. I also see directly which sets I can skip."

### Approach 3: Fill a table over sets (recommended)

#### What I say out loud

> "routes[city][set] is the number of routes that start in city 1, visit exactly the cities in the set, and end in this city. The last flight came from some city before. So I take the last city out of the set, and add up the counts of all possible cities before, each times the number of flights."

#### Intuition

Now the table looks at the past, not at the future. Take the state "visited {1,2,3,4}, now in city 4". Before the last flight, the traveller had visited {1,2,3} and was in one of these cities.

```text
routes to   {1,2,3,4}, in 4
          = routes to {1,2,3}, in 1  ·  flights 1→4       0 · 0
          + routes to {1,2,3}, in 2  ·  flights 2→4       1 · 1
          + routes to {1,2,3}, in 3  ·  flights 3→4       2 · 1
                                                          -----
                                                            3
```

Notice that all three summands belong to the same smaller set. Taking away a city makes the number of the set smaller, because a 1 becomes a 0. So this set was finished earlier. The loop over the numbers is a correct order without any sorting.

Two kinds of sets can be skipped:

- **Sets without city 1.** Each route starts there. City 1 has bit 0, so these are the even numbers.
- **Sets with city n that are not complete.** Such a route has reached the end too early. City n has the highest bit, so these are the numbers from 2^(n−1) up to the one before the full set.

Of 2^20 sets, 2^18 + 1 remain: a quarter, and the full set.

#### Algorithm

1. `routes[city 1][{city 1}] = 1`: the route that has not left yet.
2. Go through the odd numbers `set` from 3 to 2^n − 1. Skip a set that contains city n, unless it is the full set.
3. For each city in the set except city 1: let `before` be the set without this city. Add up `routes[prev][before] * flights[prev][city]` over all cities `prev`. Store the sum modulo 10^9 + 7.
4. Print `routes[city n][all cities]`.

#### Why it is correct

**Invariant:** when the loop has finished a set, `routes[city][set]` is the exact number of routes (modulo 10^9 + 7) for each city in it.

- **Nothing is missing:** a route with at least two cities has a last flight. Without it, it's a route through the set without the last city, and it is counted there.
- **Nothing is counted twice:** a route has only one city before the last one. For the same city before, different beginnings or different flights give different routes.
- **Cities outside the set do no harm:** if `prev` is not in `before`, its entry was never written and is 0. This also covers a flight from the city to itself, because `before` no longer contains the city.
- **Skipping is safe:** a skipped entry stays 0. A set without city 1 has no routes. A set with city n that isn't complete can't be the beginning of a valid route.

**In 30 seconds:** "The state is the set of visited cities and the city I'm in. To get the count for a state, I remove the current city and ask where I came from. Each route has exactly one answer to that, so all routes are counted once. Removing a city gives a smaller number, so I fill the table in increasing order. The answer is the entry for all cities, ending in city n."

#### Dry run

Example 2. City 1 is in every set. For the summands I write "count · flights", and leave out those that are 0.

| Set | Binary, cities 5 4 3 2 1 | Last city | Sum | `routes` |
|---|---|---|---|---|
| {1} | `00001` | 1 | start value | 1 |
| {1,2} | `00011` | 2 | from 1: 1·1 | 1 |
| {1,3} | `00101` | 3 | from 1: 1·1 | 1 |
| {1,2,3} | `00111` | 2 | from 3: 1·1 | 1 |
| | | 3 | from 2: 1·2 | 2 |
| {1,4} | `01001` | 4 | no flight 1 → 4 | 0 |
| {1,2,4} | `01011` | 2 | nothing | 0 |
| | | 4 | from 2: 1·1 | 1 |
| {1,3,4} | `01101` | 3 | nothing | 0 |
| | | 4 | from 3: 1·1 | 1 |
| {1,2,3,4} | `01111` | 2 | nothing | 0 |
| | | 3 | from 4: 1·1 | 1 |
| | | 4 | from 2: 1·1, from 3: 2·1 | 3 |
| `10001` to `11101` | | | skipped: city 5 too early | |
| all | `11111` | 2, 3, 4 | nothing | 0 |
| | | 5 | from 3: 1·1, from 4: 3·1 | 4 |

It prints `4`.

#### Java code

```java title="Approach 3: fill a table over sets"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        int m = Integer.parseInt(line.nextToken());
        int[][] flights = new int[n][n];                    // flights[a][b] = number of flights from a to b
        for (int i = 0; i < m; i++) {
            line = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(line.nextToken()) - 1; // city 1 is index 0, city n is index n - 1
            int b = Integer.parseInt(line.nextToken()) - 1;
            flights[a][b]++;
        }

        int all = (1 << n) - 1;                             // the set of all cities
        int[][] routes = new int[n][1 << n];                // routes[city][set]: from city 1, through the set, to city
        routes[0][1] = 1;                                   // the route that has not left city 1
        for (int set = 3; set <= all; set += 2) {           // odd numbers: city 1 is always in the set
            if (set >= 1 << (n - 1) && set != all) continue; // city n is reached too early
            for (int city = 1; city < n; city++) {
                if ((set & (1 << city)) == 0) continue;     // the route cannot end here
                int before = set ^ (1 << city);             // the set without its last city
                long ways = 0;
                for (int prev = 0; prev < n; prev++) {      // the city before the last one
                    ways += (long) routes[prev][before] * flights[prev][city];
                }
                routes[city][set] = (int) (ways % MOD);
            }
        }
        System.out.println(routes[n - 1][all]);
    }
}
```

#### Time complexity

**O(2^n · n²).** For each set there is a loop over the last city, and for each member a loop over the city before.

With the skipped sets the exact number is much smaller than 2^20 · 400. For n = 20 there are 2^18 sets of interest. On average 9 of the 18 middle cities are in such a set, and each one costs 20 steps. That's 2^18 · 9 · 20 ≈ 47 million, and the full set adds a few hundred. I counted 47,186,300 steps. At a rough 10^8 steps per second, this is about half of the time limit. The number of flights m doesn't change it, apart from O(m) for reading.

#### Space complexity

**O(2^n · n)**, the same 84 MB as in Approach 2. The index order `[city][set]` gives 20 long arrays. With `[set][city]` there would be a million short arrays, and each Java array needs some extra bytes for itself.

#### The bridge to the next approach

> "Time is fine. But I use 84 MB, and most of the table stays 0, because I skip three quarters of the sets. City 1 is in every set that matters, and city n is in none except the last one. So their two bits tell me nothing. If I number only the cities in between, the table is four times smaller. And for the city before, I can visit only the cities that have a flight, with one bit operation."

### Approach 4: Store only the cities in between

#### What I say out loud

> "The first and the last city are fixed. So my sets contain only the k = n − 2 middle cities. For each city I store a set `into`: the cities with a flight to it. Then `before & into[c]` is exactly the list of cities I have to look at."

#### Intuition

For Example 2 the middle cities are 2, 3 and 4, with the bits 0, 1 and 2.

```text
city                  4  3  2
into[city 2]          0  1  0        only from 3
into[city 3]          1  0  1        from 2 and 4
into[city 4]          0  1  1        from 2 and 3

state: set {2,3,4}, now in city 4
before              0  1  1          {2,3}
into[city 4]        0  1  1
before & into       0  1  1          look at cities 2 and 3
```

Notice that city 1 has disappeared from the sets. It comes back at one place only: if `before` is empty, the traveller came directly from city 1.

#### Algorithm

1. If n is 2, there is no middle city: print the number of flights from 1 to 2.
2. For each middle city c, build `into[c]`.
3. For each non-empty set of middle cities and each city c in it: if c is alone, start with the flights from city 1 to c. Otherwise go through the cities in `before & into[c]` and add up count times flights.
4. At the end, add the last flight: for each middle city c, the count for the full set ending in c, times the flights from c to city n.

The loop over a set works like this: `Integer.numberOfTrailingZeros(rest)` is the index of the lowest 1 digit, and `rest & (rest - 1)` removes this digit.

#### Why it is correct

Each set in Approach 3 that matters is "city 1 plus some middle cities", so the two tables have the same entries. A city that is in `before` but not in `into[c]` has 0 flights to c, so leaving it out does not change the sum. The full set with city n appears only once, at the very end, and step 4 is this one entry.

#### Dry run

Example 2.

| Set | Bits 4 3 2 | Last city | `before` | Cities looked at | Sum |
|---|---|---|---|---|---|
| {2} | `001` | 2 | empty | from 1 | 1 |
| {3} | `010` | 3 | empty | from 1 | 1 |
| {2,3} | `011` | 2 | {3} | 3 | 1 |
| | | 3 | {2} | 2 (two flights) | 2 |
| {4} | `100` | 4 | empty | from 1, no flight | 0 |
| {2,4} | `101` | 2 | {4} | none | 0 |
| | | 4 | {2} | 2 | 1 |
| {3,4} | `110` | 3 | {4} | 4 (count 0) | 0 |
| | | 4 | {3} | 3 | 1 |
| {2,3,4} | `111` | 2 | {3,4} | 3 (count 0) | 0 |
| | | 3 | {2,4} | 2 (count 0), 4 | 1 |
| | | 4 | {2,3} | 2, 3 | 3 |

The last flight: city 2 has no flight to 5, city 3 gives 1 · 1, and city 4 gives 3 · 1. It prints `4`. The inner loop made 10 steps, and in Approach 3 it was 80.

#### Java code

```java title="Approach 4: store only the cities in between"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        int m = Integer.parseInt(line.nextToken());
        int[][] flights = new int[n][n];                    // flights[a][b] = number of flights from a to b
        for (int i = 0; i < m; i++) {
            line = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(line.nextToken()) - 1; // city 1 is index 0, city n is index n - 1
            int b = Integer.parseInt(line.nextToken()) - 1;
            flights[a][b]++;
        }
        if (n == 2) {                                       // no city in between
            System.out.println(flights[0][1]);
            return;
        }

        int k = n - 2;                                      // middle cities: bit i is the city with index i + 1
        int[] into = new int[k];                            // into[c] = set of middle cities with a flight to c
        for (int c = 0; c < k; c++) {
            for (int p = 0; p < k; p++) if (flights[p + 1][c + 1] > 0) into[c] |= 1 << p;
        }
        int[] routes = new int[k << k];                     // place set * k + c: the route ends in c
        for (int set = 1; set < 1 << k; set++) {
            for (int c = 0; c < k; c++) {
                if ((set & (1 << c)) == 0) continue;
                int before = set ^ (1 << c);
                long ways = before == 0 ? flights[0][c + 1] : 0; // the first flight, out of city 1
                for (int rest = before & into[c]; rest != 0; rest &= rest - 1) {
                    int p = Integer.numberOfTrailingZeros(rest);
                    ways += (long) routes[before * k + p] * flights[p + 1][c + 1];
                }
                routes[set * k + c] = (int) (ways % MOD);
            }
        }
        long answer = 0;
        int full = (1 << k) - 1;
        for (int c = 0; c < k; c++) answer += (long) routes[full * k + c] * flights[c + 1][n - 1];
        System.out.println(answer % MOD);
    }
}
```

#### Time complexity

**O(2^n · n²)** with a small factor. With all flights present, a set with s cities needs s · (s − 1) steps. The sum over all sets is k · (k − 1) · 2^(k−2) for k = n − 2. For n = 20 that's 18 · 17 · 65,536 = 20,054,016, and I counted the same number. With fewer flights, it's less.

#### Space complexity

**O(2^n · n)**: 18 · 2^18 = 4,718,592 places of type `int`. That's 18,874,368 bytes, about 19 MB instead of 84 MB.

#### The bridge to the alternative

> "All my solutions so far pay for speed with a large table. Is the table needed at all? There's a completely different way to count, which needs almost no memory. I'd only mention it if the interviewer asks about memory."

### Alternative: count too much and subtract (almost no memory)

#### What I say out loud

> "It's hard to count routes that visit every city exactly once. It's easy to count walks with n − 2 stops that may visit a city again. A walk with n − 2 stops misses no middle city exactly if it visits each of them once. So I count all walks, and remove those that miss at least one city."

#### Intuition

The tool is **inclusion–exclusion**. Suppose there are three middle cities. Take all walks with three stops. Subtract the walks that avoid city 2, those that avoid city 3 and those that avoid city 4. A walk that avoids two cities was subtracted twice, so add those walks back once. And so on.

```text
Example 2, walks from 1 to 5 with 3 stops

stops allowed in     walks    sign
{2,3,4}                7       +
{2,3}                  2       −      1 3 2 3 5, with two flights 2→3
{2,4}                  0       −
{3,4}                  1       −      1 3 4 3 5
{2} {3} {4}            0       +
{ }                    0       −
                     7 − 2 − 0 − 1 = 4
```

Notice that the walks here don't need to remember which cities they visited. That's why no large table is needed.

#### Algorithm

1. For each set `allowed` of middle cities, count the walks from city 1 to city n with exactly n − 2 stops, all in `allowed`. Do this stop by stop, with one number per city.
2. Add the count if an even number of cities is forbidden, and subtract it if the number is odd.
3. Print the sum modulo 10^9 + 7. Adding `MOD - walks` instead of subtracting keeps the sum from getting negative.

#### Why it is correct

Take a walk with n − 2 stops, and let q be the number of middle cities that it misses. It is counted for each `allowed` set that contains all its stops. In such a set, any part of the q missed cities may be forbidden.

- If q = 0, only the full set counts it, with a plus. The walk has k stops and visits all k cities, so it visits each one exactly once: it's a valid route.
- If q ≥ 1, exactly half of the possible parts have an even size and half have an odd size. The plus and minus signs cancel, and the walk adds 0.

#### Dry run

Example 2. The bits stand for the cities 4 3 2.

| `allowed` | Bits | Walks | Sign | Sum so far |
|---|---|---|---|---|
| { } | `000` | 0 | − | 0 |
| {2} | `001` | 0 | + | 0 |
| {3} | `010` | 0 | + | 0 |
| {2,3} | `011` | 2 | − | −2 |
| {4} | `100` | 0 | + | −2 |
| {2,4} | `101` | 0 | − | −2 |
| {3,4} | `110` | 1 | − | −3 |
| {2,3,4} | `111` | 7 | + | 4 |

The code keeps the sum positive by adding 10^9 + 7 for each minus, and removes this at the end. It prints `4`.

#### Java code

```java title="Alternative: count too much and subtract (only for small n in the browser)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        int m = Integer.parseInt(line.nextToken());
        int[][] flights = new int[n][n];                    // flights[a][b] = number of flights from a to b
        for (int i = 0; i < m; i++) {
            line = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(line.nextToken()) - 1; // city 1 is index 0, city n is index n - 1
            int b = Integer.parseInt(line.nextToken()) - 1;
            flights[a][b]++;
        }

        int k = n - 2;                                      // the number of middle cities
        long answer = 0;
        for (int allowed = 0; allowed < 1 << k; allowed++) {
            long walks = walks(flights, n, allowed);
            boolean subtract = (k - Integer.bitCount(allowed)) % 2 == 1;
            answer += subtract ? MOD - walks : walks;
        }
        System.out.println(answer % MOD);
    }

    /** Walks from city 1 to city n with n - 2 stops, all of them in `allowed`; a city may be used again. */
    static long walks(int[][] flights, int n, int allowed) {
        int size = 0;
        int[] city = new int[n];                            // the allowed cities as a list
        for (int i = 0; i < n - 2; i++) if ((allowed & (1 << i)) != 0) city[size++] = i + 1;
        if (n == 2) return flights[0][1];
        long[] ways = new long[size];                       // ways[i]: walks that are in city[i] now
        for (int i = 0; i < size; i++) ways[i] = flights[0][city[i]];
        for (int stop = 2; stop <= n - 2; stop++) {
            long[] after = new long[size];
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) after[j] += ways[i] * flights[city[i]][city[j]];
            }
            for (int j = 0; j < size; j++) after[j] %= MOD;
            ways = after;
        }
        long sum = 0;
        for (int i = 0; i < size; i++) sum += ways[i] * flights[city[i]][n - 1];
        return sum % MOD;
    }
}
```

#### Time complexity

**O(2^n · n³).** For each of the 2^k sets there are k − 1 further stops, and each stop costs |allowed|² products. For n = 20 I counted 381,026,304 products, about 19 times as many as in Approach 4. At a rough 10^8 per second, this isn't safe for one second. All official tests stored with this site passed on my laptop, but I wouldn't rely on that.

#### Space complexity

**O(n)** besides the table of flights: a few arrays with at most 20 numbers.

## 5. Comparison table

n = the number of cities. The m flights add O(m) for reading and O(n²) for the table of flights in each row. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow every route | depends on the flights | O((n − 2)! · n) | O(n) |
| 2. Remember the set and the city | O(2^n · n²) | O(2^n · n²) | O(2^n · n), 84 MB for n = 20 |
| 3. Fill a table over sets | O(2^n · n²) | O(2^n · n²) | O(2^n · n), 84 MB |
| 4. Only the cities in between | O(2^n · n²) | O(2^n · n²), about 20 million steps | O(2^n · n), 19 MB |
| Alternative: count too much and subtract | O(2^n · n³) | O(2^n · n³) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow every route | Short; can print the routes | Hopeless from about n = 14 with many flights | To explain the problem, and to test the others |
| 2. Remember the set and the city | One step from Approach 1; visits only states that can occur | Recursion; the table must be filled with −1 first | If you think in recursion, or there are few flights |
| 3. Fill a table over sets | No recursion; short; easy to explain | Three quarters of the table stay empty | The answer in an interview |
| 4. Only the cities in between | Four times less memory, fewer steps | Two kinds of indexes; n = 2 is a special case | If memory or time is tight |
| Alternative: count too much and subtract | Almost no memory | Slower; it can only count, not find a best route | If the table doesn't fit into memory |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you find the recursion easier, Approach 2 is equally good, since the recursion is only n calls deep.

**Is it optimal?** It's the usual method, and good enough for n = 20. Deciding whether even one such route exists is a famous NP-complete problem, so nobody expects an algorithm that is polynomial in n. I don't claim that 2^n · n² is the best possible.

**When another one is better in practice:** Approach 4, as soon as n grows by one or two. Each new city doubles the table. With n = 24, Approach 3 would need 24 · 2^24 `int` values, about 1.6 GB, and Approach 4 about 370 MB.

**Where to stop:** after explaining which sets are skipped. Offer the smaller table in one sentence, and write it only if you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "`flights[a][b]++`, not `= true`. Equal flights are different ways to travel."

> "I subtract 1 from each city, so that city 1 has bit 0."

> "`routes[0][1] = 1`: in city 1, and the set has the number 1, which is only city 1."

> "The set starts at 3 and goes up by 2. All odd numbers contain city 1."

> "If the set contains city n and isn't full, I skip it. City n has the highest bit, so `set >= 1 << (n - 1)` is the test."

> "The product needs `long`. The count can be up to 10^9 + 6, and there can be hundreds of equal flights. The sum over 20 cities stays below 10^9 times 400, because there are at most 400 flights in total. That's 4 · 10^11, so one remainder after the loop is enough."

### Testing out loud

**A normal case, Example 1:** {1,2} and {1,3} have one route each. {1,2,3} has one route ending in 2 and one ending in 3. Both have a flight to city 4: 1 + 1. It prints `2`. Correct.

**Double flight, Example 2:** the table above ends with 1 + 3 = 4. It prints `4`. Correct.

**Two cities, `1 2`:** the first set is 3, which is the full set. City 2 comes from city 1: 1 · 1. It prints `1`. Correct.

**The same flight twice, `1 2` and `1 2`:** 1 · 2. It prints `2`. Correct.

**Wrong direction, `2 1`:** `flights[1][0]` is 1, but the sum reads `flights[0][1]`, which is 0. It prints `0`. Correct.

**A city that can't be visited, `1 3`, `2 2`, `3 1`, `2 1`:** nothing leads to city 2 except the flight from 2 itself. For the set {1,2} the city before must be 1, and there's no such flight. So the full set gets 0. It prints `0`. Correct.

**The largest input, n = 20 with all flights:** each order of the 18 middle cities is a route. 18! = 6,402,373,705,728,000, and the remainder is 660,911,389. The program prints `660911389`. Correct.

**Official tests:** Approaches 2, 3 and 4 and the alternative pass all 12 CSES tests stored with this site. Approach 1 passes the ten with n ≤ 10. It did not finish the two with n = 20 in 8 seconds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One-way, equal flights, end only in city n |
| By hand | 3 min | Example 2, the number of orders for n = 20 |
| Slow search | 4 min | Say it, give 18! |
| Finding the state | 7 min | Two travellers, same set, same city |
| Table | 8 min | Meaning, last flight, order of the sets, skipped sets |
| Code | 8 min | Reading, three loops |
| Test | 5 min | n = 2, double flight, Example 1 |
| Questions | 6 min | Memory, best route instead of count |

**Where the time should go:** into the sentence "routes from city 1 that visit exactly this set and end in this city". When it's on the board, the three loops follow from it.

**If you get stuck:**

1. Write down two partial routes with the same cities in a different order, and compare what can still happen.
2. If you only have the set as a state, ask which flights are possible next. You can't answer without the current city, so it belongs to the state.
3. If the table feels hard, write the recursion of Approach 1, replace the marks by a number, and add the stored results. That's a complete solution.

## 9. Interviewer challenges

### About the state

#### Why do you need the current city? Isn't the set enough?

**What they are testing:** whether you can say what the future depends on.

**How to reason:** take one set and two different last cities. Are the next steps the same?

**What I say:** "No. In Example 2, {1,2,3} can end in city 2 or in city 3. From 3 I can fly to 5, from 2 I can't. So with the set alone I wouldn't know which flights come next. The other way round, the current city alone isn't enough either, because I'd visit cities twice."

**Nuance:** the set can't be replaced by the number of visited cities. That would be 20 · 20 states only, but it would count walks that visit a city twice and miss another one.

#### In which order are the states filled, and why is that allowed?

**What they are testing:** whether you check that every value is ready when it is read.

**How to reason:** which set does an entry read from, and is its number smaller?

**What I say:** "Each entry for a set reads only entries of the set without one city. Removing a 1 digit makes the number smaller. So increasing numbers work. The loop over the sets must be outside. I tried the swapped loops, city outside and set inside: Example 2 then gives 2 instead of 4, because routes that go from a high city back to a lower one are missing."

**Nuance:** another valid order is by the size of the set. It needs extra work to list the sets, and gains nothing here.

### About the skipped sets

#### What happens if you don't skip the sets that contain city n too early?

**What they are testing:** whether you can separate a speed-up from a correctness rule.

**How to reason:** follow a route that passes through city n and goes on. Can it end up in the answer?

**What I say:** "The answer stays the same. The answer is the entry that ends in city n with all cities visited. A route that was in city n before would have to enter it twice, and the set doesn't allow that. So the rule only saves work: about half of the sets that contain city 1."

**Nuance:** in the recursive version the rule is different. There, `finish` stops in city n, and this stop is needed for the check that all cities were visited. If it returns 1 for every arrival, Example 1 gives 4 instead of 2.

#### How would you reduce the memory further, without the counting trick?

**What they are testing:** whether you see the layers in the table.

**How to reason:** an entry for a set with s cities reads only sets with s − 1 cities. What can be thrown away?

**What I say:** "I could go by the size of the set and keep only two layers. For 18 middle cities the largest layer has 48,620 sets, so two layers are far less than 262,144. But then I need a way to turn a set into its position inside a layer. The code gets longer, so I'd do it only if memory were the real problem."

**Nuance:** 48,620 is the number of ways to choose 9 of 18. The layers are much smaller at the beginning and at the end.

## 10. Follow-up questions the interviewer might ask

**"Each flight has a price. Find the cheapest route."**
Keep the same states, and store the smallest price instead of a count. Use a minimum instead of a sum, and price plus stored value instead of a product. Equal flights: keep the cheapest one. O(2^n · n²) time and O(2^n · n) space. This is the method of Held and Karp for the travelling salesman problem, explained in [[a11-bitmask-dp|Bitmask DP]].

**"Print one of the routes."**
Fill the table, and go back from the last entry. In city c with a set, look for a city `prev` whose count for the smaller set isn't 0 and which has a flight to c. This costs O(n²) in total. One warning: a count can be 0 modulo 10^9 + 7 although routes exist. So store an extra bit "a route exists" for this purpose.

**"The route may start and end in any city."**
Give each set with a single city the count 1, and add up the entries of the full set over all last cities. No set can be skipped now, so there are 2^n · n states. O(2^n · n²) time and O(2^n · n) space.

**"Cities may be visited more than once, and the route has exactly k flights."**
Then the set isn't needed. The state is the current city and the number of flights so far. O(k · n²) time and O(n) space. For a very large k, use powers of the flight table with O(n³ · log k) time.

**"What if there are 1000 cities, but no way to fly in a circle?"**
In a graph without cycles, the cities can be put in an order in which all flights go forward. A route through all cities must follow this order exactly. So there is at most one order. The answer is the product of the number of flights between neighbours in it, if city 1 is first and city n is last. O(n + m) time and space. See [[cses-longest-flight-route|Longest Flight Route]] for this kind of order.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating equal flights as one.** With `flights[a][b] = 1` instead of `++`, Example 2 gives `3` instead of `4` (verified). The CSES example has no equal flights, so it doesn't show the mistake.
- **Counting each arrival in city n.** If the program returns 1 without checking that all cities were visited, Example 1 gives `4` instead of `2` (verified).
- **Leaving the current city out of the state.** The set alone doesn't tell which flights are possible.
- **Giving up because of 2^20 · 20 · 20.** That's 4 · 10^8 on paper. With the skipped sets it's 47 million.

### Implementation mistakes

> [!MISTAKE] Multiplying in `int`
> `routes[prev][before] * flights[prev][city]` without the cast to `long` can overflow. It needs large counts together with equal flights, so small tests don't show it. With 15 cities, one flight between any two cities, and 5 flights from 14 to 15, the program prints 848059883 instead of 143027144 (verified).

- **Reading the table of flights in the wrong direction.** With `flights[city][prev]`, all flights go backwards. Example 1 gives `0` (verified).
- **Putting the loop over the cities outside.** Example 2 gives `2` instead of `4` (verified).
- **Forgetting the undo step** in Approach 1. A visited mark that stays blocks later routes. Example 1 gives `1` (verified).
- **Mixing up city numbers and bits.** City n has the bit n − 1. With `1 << n` for city n, the table is too small.

## 12. Pattern recognition

**The pattern:** dynamic programming over subsets with the last element as an extra part of the state. The set says what is used, and the last element says what is possible next.

**Signals in the problem statement:**

- n is at most about 20.
- Every item must be used exactly once, in some order.
- Whether an item may come next, or what it costs, depends on the item before.
- The question asks for the number of orders, or for the best order.

**Related problems in this list:**

- [[cses-elevator-rides|Elevator Rides]]: also a table over sets, where the extra part is the weight in the last ride.
- [[cses-game-routes|Game Routes]]: counting routes without the rule "visit every city", in a graph without cycles.
- [[cses-counting-tilings|Counting Tilings]]: the set describes covered cells at the border of a grid.
- [[nc-permutations|Permutations]]: how to go through all orders, which is the slow search here.
- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: a table over sets where the order inside a group doesn't matter.

**Takeaway:** if two histories used the same items and end in the same item, their futures are equal. So count per (set, last item), not per order.

## 13. 60-second revision card

**Key insight:** the rest of a route depends only on the set of visited cities and the current city. Order the sets by their number, and each entry needs only smaller sets.

**Invariant:** when a set is finished, `routes[city][set]` is the number of routes from city 1 through exactly this set, ending in this city.

**Complexity:** O(2^n · n²) time, about 47 million steps for n = 20 with the skipped sets. O(2^n · n) space: 84 MB, or 19 MB with only the middle cities.

**Code skeleton:**

```java title="Hamiltonian Flights with a table over sets"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer t = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(t.nextToken()), m = Integer.parseInt(t.nextToken()), all = (1 << n) - 1;
        int[][] flights = new int[n][n], routes = new int[n][1 << n];
        while (m-- > 0) {
            t = new StringTokenizer(in.readLine());
            flights[Integer.parseInt(t.nextToken()) - 1][Integer.parseInt(t.nextToken()) - 1]++;
        }
        routes[0][1] = 1;
        for (int set = 3; set <= all; set += 2) {
            if (set >= 1 << (n - 1) && set != all) continue;
            for (int city = 1; city < n; city++) {
                if ((set & (1 << city)) == 0) continue;
                long ways = 0;
                for (int p = 0; p < n; p++) ways += (long) routes[p][set ^ (1 << city)] * flights[p][city];
                routes[city][set] = (int) (ways % 1_000_000_007);
            }
        }
        System.out.println(routes[n - 1][all]);
    }
}
```

**Main traps:**

- Count equal flights, don't only mark them.
- Sets outside, cities inside.
- `long` for the product.
- The route may not reach city n before the end.

**What to say in one breath:** "Two routes with the same visited cities and the same current city have the same future. So I count routes per set and last city. I take the last city out, and add up over the city before, times the number of flights. Sets are numbers, and I fill the table in increasing order. Sets without city 1, or with city n too early, are skipped. That's 47 million steps for 20 cities."
