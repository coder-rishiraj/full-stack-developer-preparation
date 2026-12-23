---
problemId: cses-flight-routes-check
title: Flight Routes Check
source: cses
sourceUrl: https://cses.fi/problemset/task/1682
difficulty: medium
patterns: [graphs, bfs, strongly-connected, reversed-graph]
relatedLessons: [a8-bfs, a8-scc, a8-graph-representation, a8-connected-components, a6-dfs, a5-stack]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n cities and m flights. Every flight goes in one direction only. Can you travel from every city to every other city, with as many changes as you like?

Print `YES` if that is always possible. Otherwise print `NO`, and on the next line two cities a and b such that there is no way to travel from a to b. If several pairs are right, any of them is accepted.

**Example 1** (the CSES example)

- Input: `4 5`, then the flights `1 2`, `2 3`, `3 1`, `1 4`, `3 4`
- Output: `NO`, then `4 1`
- Why: no flight leaves city 4, so you cannot get from 4 to anywhere. The CSES page shows the pair `4 2`. That is right too, and so is `4 3`.

**Example 2** (an extra example)

- Input: `5 6`, then the flights `1 2`, `2 3`, `3 1`, `3 4`, `4 5`, `5 3`
- Output: `YES`
- Why: the cities 1, 2, 3 form a round trip, and so do 3, 4, 5. At city 3 you can change from one round trip to the other.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each flight from a to b.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short. The work is in finding out how few questions you have to ask about the network.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw both examples with arrows. Try to get from 4 to 2 in each of them.
3. Say a first solution. How many steps does it need for one large round trip through 100,000 cities?
4. In Example 2, travel from 5 to 2 and from 4 to 1. Which city do you come through each time?
5. Write a solution that is fast enough, and test the pair that it prints by hand.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Pick one city, for example city 1, as an airport where everybody changes planes. If everyone can get to it, and it can get to everyone, what follows for two arbitrary cities?

> [!HINT] Hint 2: the kind of tool you need
> One search from city 1 finds all cities that city 1 can get to. The other question is "who can get to city 1?". It needs only one search too, if you may change something about the flights first.

> [!HINT] Hint 3: almost the whole plan
> Search from city 1 along the flights. If a city c is missing, print `NO` and `1 c`. Then turn every flight round and search from city 1 again. This finds all cities that can get to city 1 in the real network. If a city c is missing now, print `NO` and `c 1`. Otherwise print `YES`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `NO` with a pair that starts with 4, and Example 2 gives `YES`
- [ ] For `2 1` / `1 2` I print `2 1`, not `1 2`
- [ ] One city with a flight to itself gives `YES`
- [ ] A round trip through 100,000 cities is fast
- [ ] I can say why it is enough to look at city 1

## 3. Interview script: understand the problem (≈3 min)

**Me:** The flights are one-way. So a flight from 1 to 4 doesn't help me to get from 4 to 1?

**Interviewer:** No. You need another way back.

**Me:** And a route may have several flights, and visit a city more than once?

**Interviewer:** As many flights as you like.

**Me:** If the answer is NO, I print a pair a, b. Does the order matter?

**Interviewer:** Yes. It means that there is no route from a to b. The way from b to a may exist.

**Me:** Then I have to be careful there. Let me draw Example 1.

```mermaid title="Example 1: city 4 is a dead end"
flowchart LR
    C1["1"] --> C2["2"]
    C2 --> C3["3"]
    C3 --> C1
    C1 --> C4["4"]
    C3 --> C4
```

**Me:** 1, 2 and 3 can all reach each other. Everybody can get to 4, but nobody can leave it. So `4 1` is a right answer, and `1 4` would be wrong. Must I find the smallest pair?

**Interviewer:** No, any pair.

**Me:** Good, that gives me freedom. Can a flight start and land in the same city?

**Interviewer:** The limits allow it. What would it change?

**Me:** Nothing about which city can reach which. But my program must survive it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | There are up to 10^10 ordered pairs of cities. I can't look at each pair. |
| 1 ≤ m ≤ 2 · 10^5 | One search through the network costs about n + m = 3 · 10^5 steps. A few searches are fine, 10^5 searches are not. |
| 1 ≤ a, b ≤ n | a = b is possible, and so are repeated flights. A search with a "seen" mark handles both. |
| Any correct pair is accepted | I may choose the pair that my method finds first. |
| Time limit 1 s | Fast input for up to 400,002 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Flights are one-way | I store a flight only in the list of its start. Methods for two-way roads don't work here. |
| The pair is ordered: no route from a to b | I must know in which direction the route is missing. |
| Any number of changes | Only reachability counts, not the length of a route. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each city can "reach" itself without a flight | The question is about any *other* city. For n = 1 the answer is `YES`. |
| The network may consist of separate parts | The statement does not promise that it is connected, not even if we ignore the directions. |

### Edge cases I will keep in mind

- One city with a flight to itself: `YES`.
- Two cities, one flight `1 2`: `NO` and `2 1`.
- Two cities, one flight `2 1`: `NO` and `1 2`.
- Two separate pairs that fly to and fro: `NO`, for example `1 3`.
- No flight leaves city 1, although the others are well connected: `NO` with a pair that starts with 1.
- Repeated flights and flights to the same city: they must not disturb.
- One round trip through 100,000 cities: `YES`, and fast.

## 4. Think out loud: from first idea to best solution

> "I can search from every city and see if anything is missing. That is right, but far too slow. Then I notice that I don't need a direct answer for each pair. If everybody can get to city 1, and city 1 can get to everybody, then every pair has a route through city 1. That's one search from city 1, and the question 'can s reach city 1?' for each s. The second part is still slow. But if I turn all flights round, it becomes one search as well."

A network in which every city can reach every other one is called **strongly connected**. The word "strongly" says that the directions count.

### Approach 1: Search from every city (too slow)

#### What I say out loud

> "For each city s, I search everything that can be reached from s. If a city c is missing, there's no route from s to c, and I print this pair. If no search misses anything, the answer is YES."

#### Intuition

The question is about all pairs. One search from s answers it for all pairs that begin with s. So n searches answer everything.

The search is a [[a8-bfs|breadth-first search]]: a queue of cities that have been found, and a mark `seen`. I take the cities from the queue one after another and append the ones they fly to, if they are new.

**The flights in arrays.** `head[c]` is the first flight that leaves city c, `end[f]` is the city where flight f lands, and `next[f]` is the next flight that leaves the same city. The value 0 ends a list. These are the lists of Example 1:

```text
flight f     1      2      3      4      5
             1->2   2->3   3->1   1->4   3->4

city 1:  head[1] = 4  --next-->  1  --next-->  0     lands in 4, 2
city 2:  head[2] = 2  --next-->  0                   lands in 3
city 3:  head[3] = 5  --next-->  3  --next-->  0     lands in 4, 1
city 4:  head[4] = 0                                 no flights
```

Notice that each list has the newest flight first, since a new flight is put in front. The order plays no role for the answer.

#### Algorithm

1. Read the flights into `head`, `next` and `end`.
2. For s = 1, 2, …, n: search from s. Then go through all cities and return the first one that is not marked.
3. If there is a missing city c, print `NO` and `s c`, and stop.
4. If no search has a missing city, print `YES`.

#### Why it is correct

The search marks exactly the cities that can be reached from s. A city is only marked at the end of a flight from a marked city, so there is a route to it. And if there is a route from s to c, then each city on it gets marked, one after the other, because every marked city is taken from the queue and all its flights are used.

So a printed pair has no route. And `YES` is printed only after all starts have been tested.

#### Dry run

Example 1.

| s | Queue at the end | Missing | Decision |
|---|---|---|---|
| 1 | 1, 4, 2, 3 | none | go on |
| 2 | 2, 3, 4, 1 | none | go on |
| 3 | 3, 4, 1, 2 | none | go on |
| 4 | 4 | 1, 2, 3 | print `NO` and `4 1` |

The first missing city is 1, so the pair is `4 1`.

#### Java code

```java title="Approach 1: search from every city (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first flight that leaves c, 0 = none
        next = new int[m + 1];                              // next[f] = the flight after f in the same list
        end = new int[m + 1];                               // end[f] = the city where flight f lands
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }
        for (int s = 1; s <= n; s++) {
            int c = firstMissing(s, n);
            if (c != 0) {
                System.out.println("NO\n" + s + " " + c);
                return;
            }
        }
        System.out.println("YES");
    }

    /** The smallest city that cannot be reached from s, or 0 if every city can be reached. */
    static int firstMissing(int s, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[s] = true;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (seen[end[f]]) continue;
                seen[end[f]] = true;
                queue[size++] = end[f];
            }
        }
        for (int c = 1; c <= n; c++) if (!seen[c]) return c;
        return 0;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m))** in the worst case. One search looks at each city and each flight at most once, and there can be n searches.

The worst case is an input with the answer `YES`, since nothing stops the loop early. For one round trip through n cities, I counted the looks at flights: 1,000,000 for n = 1,000 and 4,000,000 for n = 2,000, which is n². With n = 10^5 and m = 2 · 10^5 it is n · m = 2 · 10^10. At a rough 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n + m)**: the lists of flights, plus `seen` and `queue` for the current search.

#### The bridge to the next approach

> "Look at Example 2. The search from 1 finds everything. Then I search from 2, and as soon as I get to 1, I know the rest: from 1, I can go anywhere. I still walk through the whole network again. So the search from city s has to answer only one question: can s reach city 1? That saves work, and it also gives me the main idea: all routes can go through one city."

### Approach 2: Use city 1 as a hub (still too slow)

#### What I say out loud

> "First I search from city 1. If a city is missing, I'm done. If not, I test every other city: can it reach city 1? I stop such a search as soon as city 1 is found. If a city can't get to 1, that's the pair. If all can, any two cities a and b are connected by the route a to 1 to b."

#### Intuition

An airport where everybody changes planes is called a **hub**. A route through the hub may be a long detour. That's fine, because nobody asked for a short route.

```mermaid title="Any city a gets to any city b through the hub"
flowchart LR
    A["a"] -->|"second check: a reaches 1"| H["1 (hub)"]
    H -->|"first check: 1 reaches b"| B["b"]
```

Notice that there are two different checks, one for each half of the route. In Example 2, the route from 5 to 2 is 5, 3, 1, 2. The first half is 5, 3, 1, and the second half is 1, 2.

Why city 1? Any other city would work as well. City 1 always exists, because n is at least 1.

#### Algorithm

1. Search from city 1. If a city c is not found, print `NO` and `1 c`, and stop.
2. For s = 2, 3, …, n: search from s until city 1 is found.
3. If a search ends without city 1, print `NO` and `s 1`, and stop.
4. Print `YES`.

A detail about the marks: `seenBy[c]` stores the number of the last search that found c. So I don't have to clear an array before each search.

#### Why it is correct

- **`NO` is right:** the pair `1 c` or `s 1` comes from a complete search that did not find its goal.
- **`YES` is right:** take any two cities a and b. There is a route from a to 1 (second check, or a = 1), and one from 1 to b (first check, or b = 1). One after the other, they are a route from a to b.
- **No other case:** if the network is not strongly connected, at least one of the checks must fail. If none failed, the point above would give a route for every pair.

#### Dry run

Example 1.

| Search from | Looking for | Queue at the end | Result |
|---|---|---|---|
| 1 | everything | 1, 4, 2, 3 | all four found |
| 2 | 1 | 2, 3, 4 | found by a flight from 3 |
| 3 | 1 | 3, 4 | found by a flight from 3 |
| 4 | 1 | 4 | not found: print `NO` and `4 1` |

The searches from 2 and 3 stop before their queue is empty. City 1 itself isn't put into the queue any more.

#### Java code

```java title="Approach 2: use city 1 as a hub (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end, queue, seenBy;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first flight that leaves c, 0 = none
        next = new int[m + 1];                              // next[f] = the flight after f in the same list
        end = new int[m + 1];                               // end[f] = the city where flight f lands
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }
        queue = new int[n];
        seenBy = new int[n + 1];                            // seenBy[c] = the last search that found c

        canReach(1, 0);                                     // city 0 does not exist: a complete search from 1
        for (int c = 1; c <= n; c++) {
            if (seenBy[c] != 1) {
                System.out.println("NO\n1 " + c);
                return;
            }
        }
        for (int s = 2; s <= n; s++) {
            if (!canReach(s, 1)) {
                System.out.println("NO\n" + s + " 1");
                return;
            }
        }
        System.out.println("YES");
    }

    /** Searches from s, and stops as soon as the city target is found. */
    static boolean canReach(int s, int target) {
        int size = 0;
        seenBy[s] = s;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (end[f] == target) return true;
                if (seenBy[end[f]] == s) continue;
                seenBy[end[f]] = s;
                queue[size++] = end[f];
            }
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m))** in the worst case. Stopping early helps on many inputs, but not on all.

For the round trip 1 → 2 → … → n → 1, the search from city s needs n − s + 1 flights to come back to 1. I counted 500,500 looks for n = 1,000 and 2,001,000 for n = 2,000. That is n(n + 1)/2: half of Approach 1, and it still grows by a factor of 4 when n doubles. For n = 10^5, it is about 5 · 10^9.

#### Space complexity

**O(n + m)**, as before.

#### The bridge to the next approach

> "The first check is one search. The second one is n − 1 searches, and they all have the same goal: city 1. In the round trip, the search from 5 walks along 5, 6, 7 and so on. The search from 6 walks the same way again. Many starts and one goal is the wrong way round for a search. I want one start and many goals. What if I start at city 1 and walk against the flights? From 1, I go to the cities that fly to 1, then to the cities that fly to those. That finds everyone who can get to city 1, in one search."

### Approach 3: Two searches from city 1, with and against the flights (recommended)

#### What I say out loud

> "I do the same search twice from city 1. The first time along the flights: it finds all cities that 1 can reach. The second time I swap start and end of every flight: it finds all cities that can reach 1. If the first search misses c, I print 1 c. If the second one misses c, I print c 1. If nothing is missing, it's YES."

#### Intuition

Turn every arrow of a route from a to 1 round, and you get a route from 1 to a. The network with all arrows turned round is called the **reversed graph** (or transpose).

```text
Example 1 as it is                  Example 1 reversed

  1 --> 2 --> 3 --> 1                 1 --> 3 --> 2 --> 1
  1 --> 4,  3 --> 4                   4 --> 1,  4 --> 3

search from 1: 1 4 2 3              search from 1: 1 3 2
"1 can get to all of them"          "1, 3, 2 can get to 1, but 4 can't"
```

Notice city 4. In the real network, it can be reached but not left. In the reversed one, it can be left but not reached. So the second search misses it.

The search doesn't have to know which of the two networks it is working on. It gets two arrays, the starts and the ends. For the second call, I swap the two.

#### Algorithm

1. Read all flights into two arrays, `a` for the starts and `b` for the ends.
2. `firstMissing(n, start, end)`: build the lists of the flights by their start. Search from city 1. Return the first city that was not found, or 0.
3. c = `firstMissing(n, a, b)`. If c is not 0, print `NO` and `1 c`, and stop.
4. c = `firstMissing(n, b, a)`. If c is not 0, print `NO` and `c 1`. Otherwise print `YES`.

#### Why it is correct

**The second search finds the right cities.** A city c is found in the reversed network exactly if there is a chain of reversed flights 1 → x → y → … → c. Read from right to left, this is a chain of real flights c → … → y → x → 1. So c is found exactly if c can reach 1.

**The printed pair is right.** If the first search misses c, there is no route from 1 to c: the pair is `1 c`. If the second search misses c, there is no route from c to 1: the pair is `c 1`. The city comes first this time, because it is the start of the missing route.

**`YES` is right.** If both searches find everything, each a can reach 1, and 1 can reach each b. So there is a route from a to b through 1.

**The 20-second version to say to the interviewer:**

> "I use city 1 as a hub. A search along the flights shows whom city 1 can reach. The same search with all flights turned round shows who can reach city 1. If someone is missing, that city and city 1 are my pair, in the direction that failed. If nobody is missing, any two cities are connected through city 1. Two searches, linear time."

#### Dry run

Example 1. First along the flights.

| City taken | New cities | Queue |
|---|---|---|
| 1 | 4, 2 | 1, 4, 2 |
| 4 | none, it has no flights | 1, 4, 2 |
| 2 | 3 | 1, 4, 2, 3 |
| 3 | none, 4 and 1 are marked | 1, 4, 2, 3 |

Nothing is missing. Then against the flights.

| City taken | Who flies to it? | New cities | Queue |
|---|---|---|---|
| 1 | 3 | 3 | 1, 3 |
| 3 | 2 | 2 | 1, 3, 2 |
| 2 | 1 | none, 1 is marked | 1, 3, 2 |

City 4 is missing. The program prints `NO` and `4 1`.

In Example 2, the queues are 1, 2, 3, 4, 5 and 1, 3, 5, 2, 4. Both are complete, so it prints `YES`.

#### Java code

```java title="Approach 3: two searches from city 1, with and against the flights (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // flight f goes from a[f] to b[f]
        for (int f = 1; f <= m; f++) {
            a[f] = read(in);
            b[f] = read(in);
        }
        int c = firstMissing(n, a, b);                      // along the flights
        if (c != 0) {
            System.out.println("NO\n1 " + c);
            return;
        }
        c = firstMissing(n, b, a);                          // against the flights
        System.out.println(c == 0 ? "YES" : "NO\n" + c + " 1");
    }

    /** Searches from city 1 with flights start[f] -> end[f]. Returns a city that is not found, or 0. */
    static int firstMissing(int n, int[] start, int[] end) {
        int[] head = new int[n + 1];                        // head[c] = first flight that leaves c, 0 = none
        int[] next = new int[end.length];                   // next[f] = the flight after f in the same list
        for (int f = 1; f < end.length; f++) {
            next[f] = head[start[f]];
            head[start[f]] = f;
        }
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[1] = true;
        queue[size++] = 1;
        for (int i = 0; i < size; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (seen[end[f]]) continue;
                seen[end[f]] = true;
                queue[size++] = end[f];
            }
        }
        for (int c = 1; c <= n; c++) if (!seen[c]) return c;
        return 0;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each of the two calls builds the lists in m steps, takes each city from the queue at most once, and looks at each flight at most once. For the largest input, one call takes about 2 · 10^5 + 10^5 + 2 · 10^5 steps, so both take about 10^6 simple steps, far below one second at a rough 10^8 per second. Reading 400,002 numbers takes more time than the searches.

#### Space complexity

**O(n + m)**: the arrays `a`, `b` and `next` with m + 1 places, and `head`, `queue` and `seen` with about n places. A few megabytes. There is no recursion, so a route through 100,000 cities is harmless.

### Alternative: One depth-first search with entry numbers

#### What I say out loud

> "If I can only ask 'which flights leave this city?', I can't walk backwards. Then I use one depth-first search from city 1. Each city gets a number when I enter it. For each city, I compute the smallest number that I can get back to. If a city can't get back to anything earlier than itself, it can't get back to city 1."

#### Intuition

In a depth-first search, I always go on from the newest city. The cities between the start and the place where I stand form a **path**. When all flights of a city are used, the city is finished, and I go one step back.

Number the cities in the order in which they are entered. City 1 gets the number 1. Suppose that every other city has some way to a city with a *smaller* number. Then I can go to a smaller number again and again, and I must end at number 1. So everybody can reach city 1.

`low[u]` is the smallest number that I have found on a way from u. This is the idea of **low values**. [[cses-planets-and-kingdoms|Planets and Kingdoms]] uses them for a harder question, and also shows step by step how such a search works without recursion.

```text
Example 2, all flights:  1->2  2->3  3->1  3->4  4->5  5->3

path      1 ---> 2 ---> 3 ---> 4 ---> 5
enter     1      2      3      4      5
low       1      1      1      3      3
          ^             |^            |
          +-------------++------------+
          3 flies to 1    5 flies to 3
```

Notice cities 4 and 5. They don't get back to 1 directly. They get back to 3, which is earlier, and 3 gets back to 1.

#### Algorithm

1. Enter city 1. Give it the number 1. `path` holds the cities from 1 to the current one.
2. Take the next unused flight u → v of the last city u on the path:
   - v is new: enter it and append it to the path. At first, `low[v]` is its own number.
   - v has a number: `low[u]` becomes the smaller one of `low[u]` and `enter[v]`.
3. If u has no unused flight, u is finished. Take it off the path.
   - If u is not city 1 and `low[u]` is still `enter[u]`, print `NO` and `u 1`, and stop.
   - Otherwise pass `low[u]` on to the city before it on the path.
4. If a city was never entered, print `NO` and `1 c`. Otherwise print `YES`.

#### Why it is correct

**If the program stops at u, there is no route from u to 1.** Between entering and finishing u, the search enters everything new that can be reached from u. Call these cities, with u itself, the group of u. They have the numbers from `enter[u]` upwards. When u is finished, all flights that leave a city of this group have been used. If one of them led to a smaller number, this number would have been passed on step by step to `low[u]`. But `low[u]` is `enter[u]`. So every flight from the group ends in the group. City 1 isn't in the group, and therefore cannot be reached.

**If the program doesn't stop, every entered city can reach 1.** Each city u except 1 has a `low[u]` smaller than `enter[u]`. This value is the number of a real city that can be reached from u. From there, the same argument leads to an even smaller number, and so on down to 1.

**Not entered** means not reachable from 1, as in every search. With both points, `YES` is right because of the hub argument.

#### Dry run

Example 2. Each row shows one turn of the loop, with the values after it. `low` is listed for the cities 1 to 5, and `-` means not entered.

| Path | Flight | What happens | `low` after |
|---|---|---|---|
| 1 | 1 → 2 | enter 2 | `1 2 - - -` |
| 1 2 | 2 → 3 | enter 3 | `1 2 3 - -` |
| 1 2 3 | 3 → 4 | enter 4 | `1 2 3 4 -` |
| 1 2 3 4 | 4 → 5 | enter 5 | `1 2 3 4 5` |
| 1 2 3 4 5 | 5 → 3 | 3 has the number 3 | `1 2 3 4 3` |
| 1 2 3 4 5 | none left | 5 finished, 3 < 5, pass it to 4 | `1 2 3 3 3` |
| 1 2 3 4 | none left | 4 finished, 3 < 4, pass it to 3 | `1 2 3 3 3` |
| 1 2 3 | 3 → 1 | 1 has the number 1 | `1 2 1 3 3` |
| 1 2 3 | none left | 3 finished, 1 < 3, pass it to 2 | `1 1 1 3 3` |
| 1 2 | none left | 2 finished, 1 < 2, pass it to 1 | `1 1 1 3 3` |
| 1 | none left | the path is empty | `1 1 1 3 3` |

All five cities were entered. It prints `YES`. In Example 1, city 4 is entered first, has no flights, and is finished with `low` = `enter` = 2. The program prints `NO` and `4 1` at once.

#### Java code

```java title="Alternative: one depth-first search with entry numbers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];                        // head[c] = first unused flight of c, 0 = none left
        int[] next = new int[m + 1];                        // next[f] = the flight after f in the same list
        int[] end = new int[m + 1];                         // end[f] = the city where flight f lands
        for (int f = 1; f <= m; f++) {
            int a = read(in);
            end[f] = read(in);
            next[f] = head[a];
            head[a] = f;
        }

        int[] enter = new int[n + 1];                       // 1 for the first city entered, 0 = not entered yet
        int[] low = new int[n + 1];                         // smallest number known to be reachable
        int[] path = new int[n];
        int size = 0, entered = 0;
        path[size++] = 1;
        enter[1] = low[1] = ++entered;
        while (size > 0) {
            int u = path[size - 1], f = head[u];
            if (f != 0) {
                head[u] = next[f];                          // flight f is used now
                int v = end[f];
                if (enter[v] == 0) {
                    enter[v] = low[v] = ++entered;
                    path[size++] = v;
                } else {
                    low[u] = Math.min(low[u], enter[v]);
                }
                continue;
            }
            size--;                                         // u is finished
            if (size == 0) break;
            if (low[u] == enter[u]) {                       // no way from u to an earlier city
                System.out.println("NO\n" + u + " 1");
                return;
            }
            low[path[size - 1]] = Math.min(low[path[size - 1]], low[u]);
        }
        for (int c = 1; c <= n; c++) {
            if (enter[c] == 0) {
                System.out.println("NO\n1 " + c);
                return;
            }
        }
        System.out.println("YES");
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each flight is used once: `head[u]` moves on and never goes back. Each city is put on the path at most once and taken off at most once.

#### Space complexity

**O(n + m)**: the lists of flights and four arrays with about n places. The flights are stored in one direction only.

## 5. Comparison table

n = number of cities, m = number of flights. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every city | O(n · (n + m)) for `YES`, less if a pair is found early | O(n · (n + m)) | O(n + m) |
| 2. City 1 as a hub | between O(n + m) and O(n · (n + m)) | O(n · (n + m)) | O(n + m) |
| 3. Two searches | O(n + m) | O(n + m) | O(n + m) |
| Alternative: entry numbers | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every city | The definition as a program | 2 · 10^10 steps for the largest input | As a reference for tests |
| 2. City 1 as a hub | Contains the main idea; needs only outgoing flights | Many searches for the same goal | As a step on the way to Approach 3 |
| 3. Two searches | One short method, called twice; the proof is two sentences | Needs the flights in both directions | The answer in an interview |
| Alternative: entry numbers | One pass; no reversed flights | More states, and a longer proof | If you can only ask for outgoing links |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The idea fits into one sentence, and the same method does both halves.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all flights: in a round trip through all cities, every single flight is needed, and leaving one out turns `YES` into `NO`. So Ω(n + m) is a lower bound.

**When another one is better in practice:** the alternative, if the graph is only available through a question like "which links leave this page?". For web pages, for example, you know the outgoing links of a page, but not who links to it.

**Where to stop:** after Approach 3. You could save an array or two, but the time to read the input stays the same. If the interviewer asks for the groups of cities that can reach each other, that is a new problem, see section 10.

## 7. Interview script: code it and test it

### What I say while coding

> "I keep the flights in two arrays, a and b. That way I can hand them over in both orders."

> "Flight numbers start at 1, because 0 means the end of a list."

> "`firstMissing` always starts at city 1. It returns a city, or 0 if nothing is missing. City numbers start at 1, so 0 is free."

> "`seen` and `queue` are created in the method. The second call must begin with empty marks."

> "Now the output. After the first call the pair is '1 c', after the second one 'c 1'. I say the sentence 'there's no route from … to …' for each, so that I don't mix them up."

### Testing out loud

**A normal case, Example 1:** the first search finds 1, 4, 2, 3. The second one finds 1, 3, 2. City 4 is missing, so it prints `NO` and `4 1`. Correct.

**One city, `1 1` / `1 1`:** the flight leads to a marked city. Both queues are 1. It prints `YES`. Correct.

**Two cities, flight `1 2`:** the first search finds 1 and 2. The second one finds only 1. It prints `NO` and `2 1`. Correct: nobody can leave city 2.

**Two cities, flight `2 1`:** the first search finds only 1. It prints `NO` and `1 2`. The second search isn't needed. Correct.

**Two separate pairs, `4 4` / `1 2` / `2 1` / `3 4` / `4 3`:** the first search finds 1 and 2. It prints `NO` and `1 3`. Correct.

**No flight leaves city 1, `4 4` / `2 1` / `2 3` / `3 4` / `4 2`:** the first search finds only 1. It prints `NO` and `1 2`. Correct.

**Repeated flights and a flight to itself, `2 4` / `1 2` / `1 2` / `2 1` / `2 2`:** both queues are 1, 2. It prints `YES`. Correct.

**A round trip through 100,000 cities:** each search follows the circle once, one of them forwards and one backwards. It prints `YES`. The queue is an array, so the length is no problem.

**Official tests:** all four programs pass the 12 CSES tests stored with this site. They have at most 10 cities. For `NO`, the printed pair may differ from the stored one, so my test searches for a route between the two printed cities.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One-way flights, the order of the pair, any pair |
| First idea | 4 min | A search from every city, 2 · 10^10 steps |
| The hub | 6 min | Why one city is enough |
| Reversing | 6 min | From many searches to one |
| Code | 8 min | One method, two calls |
| Test | 5 min | `1 2`, `2 1`, two separate pairs |
| Challenges and follow-ups | 11 min | The pair, one-pass version, groups |
| Reserve | 2 min | |

**Where the time should go:** into the step from "every pair" to "every city with city 1". After that, the program is a search that you know.

**If you get stuck:**

1. Take a small network with the answer `YES` and write down the routes between some pairs. Look for a city that you could always go through.
2. If you have the hub, but not the second search, write down the question for the second half: "who can get to 1?" Draw the cities that fly directly to 1, and then those that fly to these.
3. If reversing does not come to you, code Approach 2 and say what it costs. A correct program with a known weakness is a good basis for the next step.

## 9. Interviewer challenges

### About the idea

#### Why is it enough to look at city 1? What if city 1 is a bad choice?

**What they are testing:** whether you understand that the hub is an argument about all pairs, not a lucky guess.

**How to reason:** think of both answers. For `YES`, build a route for any pair. For `NO`, ask what follows if city 1 passes both checks.

**What I say:** "No city is a bad choice. If the network is strongly connected, every city passes both checks, city 1 too. If it isn't, city 1 has to fail one of them. Otherwise, I could go from any a to 1 and from 1 to any b, and that would make the network strongly connected."

**Nuance:** the choice does change the printed pair. City 1 is always in it. If the interviewer wanted a pair without city 1, this method could not promise one, and such a pair may not exist: with only two cities, it can't.

#### Could you check instead that every city has at least one arriving and one departing flight?

**What they are testing:** whether you accept a plausible shortcut without testing it.

**How to reason:** the condition is necessary for n ≥ 2. Is it also enough? Try to build two groups that are each fine on their own.

**What I say:** "That's necessary, but not enough. Take 1 and 2 flying to and fro, 3 and 4 flying to and fro, and one flight from 2 to 3. Every city has an arrival and a departure. But from 3, there is no way back to 1."

**Nuance:** counting only says something about single cities. The question is about whole routes, so some kind of search is needed.

### About the program

#### Do you really need to build the reversed lists? Memory is tight.

**What they are testing:** if you know what the reversed graph is needed for, and what it costs.

**How to reason:** separate the question from the tool. What must I know about the second half? Can I learn it from outgoing flights?

**What I say:** "The two sets of lists are never needed at the same time. After the first call, its lists can be thrown away, and the flights themselves are stored only once, in a and b. So the extra cost is small. If I can't get the arriving flights at all, I use one depth-first search with entry numbers. A city that can't get back to an earlier city can't get back to city 1."

**Nuance:** the depth-first version must not be recursive here. A round trip through 100,000 cities would need 100,000 nested calls, and I'd expect a `StackOverflowError` with Java's default settings. The version on this page uses an array as its path.

#### How would you convince me that the printed pair is right?

**What they are testing:** testing skills for a problem with many right answers.

**How to reason:** a fixed expected output is useless here. What can be checked instead?

**What I say:** "I'd check the claim itself. Search from the first printed city, and make sure that the second one isn't found. For `YES`, I compare with a table of all pairs on small random networks. I would also make large networks where I know the answer, because I put them together from circles."

**Nuance:** the test should use its own search, not the one from the solution. Otherwise a mistake in the search would confirm itself.

## 10. Follow-up questions the interviewer might ask

**"Which cities can reach each other? Give me the groups."**
These are the strongly connected components. The two searches from city 1 already give one group: the cities found by both. Repeating that for each group can be slow. An ordering by a depth-first search makes it O(n + m), see [[cses-planets-and-kingdoms|Planets and Kingdoms]].

**"How many flights must be added so that the answer is YES?"**
Merge each group into one point. Count the points without arriving flights and the points without departing flights. If there is more than one point, the answer is the larger of the two numbers. [[cses-new-flight-routes|New Flight Routes]] also asks for the flights. O(n + m) time and space.

**"The connections work in both directions."**
Then one search from any city is enough, because every route also works backwards. Or use union-find. O(n + m) time, see [[cses-building-roads|Building Roads]].

**"There are two-way roads, and you may decide on a direction for each."**
A new question: can the directions be chosen so that everyone reaches everyone? It works exactly if the network is connected and has no road whose loss would cut it into two parts. See [[cses-strongly-connected-edges|Strongly Connected Edges]]. O(n + m) time and space.

**"Flights are added one by one. Tell me after which one the answer becomes YES."**
Adding a flight can only help, so `NO` changes to `YES` at most once. Use binary search on the number of flights, with the two searches as the test. O((n + m) log m) time, O(n + m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only searching forwards.** "City 1 reaches everybody" is half of the condition. For Example 1, such a program prints `YES` (verified), although city 4 is a dead end.
- **Ignoring the directions.** With union-find or a search in both directions, Example 1 is one connected piece. That answers a different question.
- **Trusting local counts.** An arrival and a departure for every city is not enough, see section 9.
- **Searching for a missing pair among all pairs.** A pair with city 1 always exists if the answer is `NO`. There is no need to look further.

### Implementation mistakes

> [!MISTAKE] The pair in the wrong order
> After the second search, the missing city c cannot reach 1. The pair is `c 1`. With `1 c`, Example 1 gives `NO` and `1 4` (verified). But there is a direct flight from 1 to 4.

- **Using the same `seen` array for both searches.** After the first search, everything is marked, so the second one can't miss anything. Example 1 gives `YES` (verified).
- **Storing each flight in both lists.** That is right for two-way roads. Here it makes every flight work in both directions.
- **A recursive depth-first search.** It passes the small tests, and a long chain of cities can end it with a `StackOverflowError`.
- **Link number 0.** If the first flight has the number 0, it looks like the end of a list and gets lost. Start with 1.

## 12. Pattern recognition

**The pattern:** choose one vertex as a hub, and search twice: on the graph and on the reversed graph. "Who can reach x?" is the same question as "whom can x reach?" with all edges turned round.

**Signals in the problem statement:**

- Edges with a direction, and "from any … to any other …".
- Many starts and one goal. Reversing makes it one start and many goals.
- Only reachability matters, not the length of the way.
- A counterexample is wanted, and any one will do.

**Related problems in this list:**

- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: find all groups in which everybody can reach everybody.
- [[cses-new-flight-routes|New Flight Routes]]: repair a network with the answer `NO`.
- [[cses-coin-collector|Coin Collector]]: use the groups to find the best walk.
- [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]]: the same trick, a search against the flow from a single goal.
- [[cses-building-roads|Building Roads]]: the version where all connections work both ways.

**Takeaway:** you don't have to check every pair. Check everybody against one hub, in both directions.

## 13. 60-second revision card

**Key insight:** every city can reach every other one exactly if city 1 can reach all cities and all cities can reach city 1. The second half is a search on the reversed flights.

**Invariant:** the queue contains exactly the cities found so far, and each of them has a route from city 1 (first search) or to city 1 (second search).

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Flight Routes Check with two searches"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];
        for (int f = 1; f <= m; f++) {
            a[f] = read(in);
            b[f] = read(in);
        }
        int there = missing(n, a, b), back = missing(n, b, a);
        System.out.println(there != 0 ? "NO\n1 " + there : back != 0 ? "NO\n" + back + " 1" : "YES");
    }

    static int missing(int n, int[] start, int[] end) {
        int[] head = new int[n + 1], next = new int[end.length], queue = new int[n];
        for (int f = 1; f < end.length; f++) {
            next[f] = head[start[f]];
            head[start[f]] = f;
        }
        boolean[] seen = new boolean[n + 1];
        seen[1] = true;
        queue[0] = 1;
        for (int i = 0, size = 1; i < size; i++) {
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (seen[end[f]]) continue;
                seen[end[f]] = true;
                queue[size++] = end[f];
            }
        }
        for (int c = 1; c <= n; c++) if (!seen[c]) return c;
        return 0;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The pair after the second search is `c 1`, not `1 c`.
- Fresh marks for the second search.
- A flight goes into one list only.
- No recursion for 100,000 cities.

**What to say in one breath:** "City 1 is my hub. I search from it along the flights and then with all flights reversed. If a city is missing, there's no route from 1 to it, or from it to 1, and that's the pair I print. If none is missing, any two cities are connected through city 1. Linear time."
