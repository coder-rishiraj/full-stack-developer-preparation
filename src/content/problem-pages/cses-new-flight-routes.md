---
problemId: cses-new-flight-routes
title: New Flight Routes
source: cses
sourceUrl: https://cses.fi/problemset/task/1685
difficulty: hard
patterns: [advanced-graphs, graphs, strongly-connected-components, dfs, matching]
relatedLessons: [a8-scc, a6-dfs, a8-bfs, a8-graph-representation, a8-topological-sorting, a5-stack]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

There are n cities and m flights. Each flight goes in one direction only. You may add new one-way flights between any cities you like. Add as few as possible, so that afterwards you can travel from every city to every other city, with as many changes as you need.

Print the number k of new flights, and then the k flights, one per line, as "from to". If several lists are right, any of them is accepted.

**Example 1** (the CSES example)

- Input: `4 5`, then the flights `1 2`, `2 3`, `3 1`, `1 4`, `3 4`
- Output: `1`, then for example `4 1`
- Why: 1, 2 and 3 can reach each other, and they can get to 4. Only the way back from 4 is missing. The CSES page shows `4 2`, which is right too.

**Example 2** (an extra example)

- Input: `8 7`, then the flights `7 8`, `8 7`, `8 3`, `3 5`, `3 4`, `1 4`, `2 4`
- Output: `4`, then for example `4 6`, `6 7`, `5 2`, `4 1`
- Why: nothing arrives at 1, at 2, at 6, or at the pair 7 and 8 from outside. Each of these four places needs a new flight that arrives there, so 4 is the least possible. With the four flights above, everybody can reach everybody.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each flight from a to b.
- Any valid solution is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Finding the *number* k is much easier than finding the flights. Do it in this order, and be content if you get the number alone.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw Example 2. Mark the places where no flight arrives from outside, and the places from which no flight leads away.
3. Work out the smallest k for a few small drawings of your own. Compare it with the two numbers from step 2.
4. Take the four cities with the flights `1 2` and `3 4`. Which two new flights work? Which two look good and don't work?
5. Write a program that prints the flights. Test its output with a second small program that adds them and searches.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Cities that can already reach each other can be treated as one place. What does the map look like if you draw only these places? Which of them *must* get a new flight?

> [!HINT] Hint 2: the kind of tool you need
> Compute the strongly connected components, and count those that nobody enters and those that nobody leaves. The larger number is the answer, except when everything is one component already. For the flights themselves, try to find for each start an end that it can reach, such that no end is used twice.

> [!HINT] Hint 3: almost the whole plan
> Walk depth first from each start until you meet an end without a partner, then stop. Keep the marks of all walks, so that no city is entered twice. Now connect the pairs in a ring: from the end of each pair to the start of the next pair. Then connect each end that is left over to a start that is left over. If only one kind is left, connect it to any pair.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1 flight, Example 2 gives 4
- [ ] A round trip through all cities gives 0, and so does a single city
- [ ] Two cities, each with a flight to itself only, give 2 flights
- [ ] My output for `1 2` and `3 4` connects all four cities, not only two and two
- [ ] A line of 100,000 cities is fast and does not crash

## 3. Interview script: understand the problem (≈4 min)

**Me:** All flights are one-way, the old and the new ones. And I want everyone to be able to reach everyone, possibly with many changes?

**Interviewer:** Yes. With as few new flights as possible.

**Me:** May I connect any two cities? No distances, no prices?

**Interviewer:** Any two. Each new flight counts as one.

**Me:** Let me draw Example 2, and put cities that already reach each other into one bubble.

```mermaid title="Example 2: four places without an arrival, three without a departure"
flowchart LR
    A(["7 and 8: start"]) --> C3["3"]
    C3 --> C5["5: end"]
    C3 --> C4["4: end"]
    C1["1: start"] --> C4
    C2["2: start"] --> C4
    C6["6: start and end"]
```

**Me:** Nobody can get to 1 now. So some new flight must land in 1. The same goes for 2, for 6, and for 7 or 8. One flight lands in one place only, so I need at least 4. On the other side, 4, 5 and 6 have no way out. They need at least 3 departures.

**Interviewer:** So the answer is at least 4. Is it 4?

**Me:** One flight can help on both sides, if it goes from a place without a way out to a place without a way in. If I choose these flights well, I hope that the larger number is enough. That's a guess so far. I'll have to prove it.

**Interviewer:** What could go wrong?

**Me:** Take 1 → 2 and 3 → 4. If I add 2 → 1 and 4 → 3, every city has an arrival and a departure. But I get two separate round trips. So it matters which end I connect to which start.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | A few passes over all flights are fine. A full search for each of up to 10^5 places is not. |
| 1 ≤ a, b ≤ n | A flight may land where it started, and flights may be repeated. Such flights must not count as an arrival from outside. |
| Print the smallest number and one valid list | I need a construction, not only a formula. |
| Any valid solution is accepted | I'm free to choose pairs in the order that is easiest. |
| Time limit 1 s | Fast input, and one `StringBuilder` for up to 10^5 lines of output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any two cities may be connected | Only the shape of the network counts. |
| Routes may have many changes | One big ring through many cities is allowed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If everyone reaches everyone already, I print `0` and nothing else | "The required number of new flights" is then 0. |
| The network may consist of separate parts | The statement does not promise anything else. A city may have no useful flight at all. |

### Edge cases I will keep in mind

- One city with a flight to itself: `0`.
- One round trip through all cities: `0`.
- Two cities, one flight: `1`.
- Two cities, each with a flight to itself only: `2`.
- Two separate lines, `1 2` and `3 4`: `2`, and the ring must go through both.
- More places without an arrival than without a departure, and the other way round.
- A line of 100,000 cities: `1`, without a crash.
- 100,000 cities without a useful flight: 100,000 new flights.

## 4. Think out loud: from first idea to best solution

> "I can always try all sets of new flights. That's hopeless for real sizes, but it tells me the right number for small cases. Then I merge cities that reach each other. Some groups have no arrival, some have no departure, and the larger count is a lower bound. To reach it, I pair starts with ends that they can reach, and connect the pairs in a ring. The slow part is then finding the partners, because each start searches the network again. If all searches share their marks, it becomes linear, but I have to show that this is allowed."

**Words used on this page.** A largest set of cities in which everyone can reach everyone is a **[[a8-scc|strongly connected component]]**. I call it a **group** here. If each group is drawn as one point, the drawing has no circle, because a circle would merge its groups into one. [[cses-planets-and-kingdoms|Planets and Kingdoms]] explains groups, and how to find them in linear time with two passes. This page uses its method without change.

- A **start** is a group that no flight enters from another group.
- An **end** is a group that no flight leaves to another group.
- A group without any connection to others is both a start and an end.

From any city you can walk forwards from group to group until you are in an end. Since there is no circle, this must stop. In the same way, walking backwards leads to a start. So **every group lies on some route from a start to an end.**

### Approach 1: Try all sets of new flights (too slow)

#### What I say out loud

> "I try zero new flights, then every single flight, then every set of two, and so on. For each set, I test whether everyone reaches everyone. The first set that works has the smallest size."

#### Intuition

The question asks for the smallest set with a certain property. The most direct way is to list sets by size and to test the property.

The test uses city 1 as a meeting point: if city 1 reaches everyone, and everyone reaches city 1, then any trip is possible through city 1. [[cses-flight-routes-check|Flight Routes Check]] explains this. It takes one search along the flights and one against them.

```text
4 cities 1 -> 2, 3 -> 4                        12 pairs, 2 are used
k = 0   { }                                    fails
k = 1   {1->3}  {1->4}  {2->1} ... {4->3}      10 sets, all fail
k = 2   {1->3, 1->4}  {1->3, 2->1} ...         up to 45 sets
        {2->3, 4->1}                           works, stop
```

Notice how fast the number of sets grows with k. The answer k can be as large as n.

#### Algorithm

1. Store the flights in a table `flight[a][b]`.
2. For k = 0, 1, 2, …: call `place`, which chooses k pairs of cities in all possible ways. The pairs of a set are chosen in increasing order, so that no set comes twice.
3. When k pairs are chosen, test the network with two searches from the first city.
4. Print the first set that passes.

#### Why it is correct

All sets of size k are tested before any set of size k + 1. So the first one that passes has the smallest possible size. A set that works exists at the latest for k = n, since a round trip through all cities connects everyone. Flights that exist already are skipped, because adding them again changes nothing.

#### Dry run

The two lines from the interview, `4 2` / `1 2` / `3 4`.

| k | Sets tested | Result |
|---|---|---|
| 0 | the empty set | 1 cannot reach 3: fails |
| 1 | all 10 single flights | each of them fails |
| 2 | {1→3, 1→4}, {1→3, 2→1}, … | the first set that passes is {2→3, 4→1} |

It prints `2`, `2 3` and `4 1`. For Example 2, the program tests 33,733 sets and prints `4`.

#### Java code

```java title="Approach 1: try all sets of new flights (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static boolean[][] flight;                              // flight[a][b] = there is a flight from a to b
    static int[] chosen;                                    // the new flights, as numbers of pairs

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        flight = new boolean[n][n];                         // cities are 0 to n - 1 in here
        for (int f = 0; f < m; f++) flight[read(in) - 1][read(in) - 1] = true;
        chosen = new int[n];
        int k = 0;
        while (!place(0, k, 0)) k++;                        // no set of k flights works: allow one more
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int i = 0; i < k; i++) out.append(chosen[i] / n + 1).append(' ').append(chosen[i] % n + 1).append('\n');
        System.out.print(out);
    }

    /** Adds flights number placed, ..., k - 1. Pair p means the flight from p / n to p % n. */
    static boolean place(int placed, int k, int firstPair) {
        if (placed == k) return allReached(true) && allReached(false);
        for (int p = firstPair; p < n * n; p++) {
            int a = p / n, b = p % n;
            if (a == b || flight[a][b]) continue;
            flight[a][b] = true;
            chosen[placed] = p;
            if (place(placed + 1, k, p + 1)) return true;
            flight[a][b] = false;                           // take it back, try the next pair
        }
        return false;
    }

    /** Can city 0 reach every city (forwards), or can every city reach city 0 (not forwards)? */
    static boolean allReached(boolean forwards) {
        boolean[] seen = new boolean[n];
        int[] queue = new int[n];
        int size = 0;
        seen[0] = true;
        queue[size++] = 0;
        for (int i = 0; i < size; i++) {
            for (int c = 0; c < n; c++) {
                if (seen[c] || !(forwards ? flight[queue[i]][c] : flight[c][queue[i]])) continue;
                seen[c] = true;
                queue[size++] = c;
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

**O(n² · C(n², k))** for the answer k, where C(n², k) is the number of ways to choose k out of about n² pairs. It counts the sets of size k, and there are fewer smaller sets as long as k is small compared with n². One test costs O(n²), because the table is searched row by row.

This is exponential in k. For a network without any useful flight, the answer is n. I counted the tested sets: 424 for n = 4, 8,978 for n = 5, 256,984 for n = 6, and 9,286,371 for n = 7.

#### Space complexity

**O(n²)** for the table, plus O(n) for the chosen flights, the search, and up to n nested calls.

#### The bridge to the next approach

> "Most sets fail for the same reason: some group still has no arrival or no departure. A flight inside a group is wasted as well. So I should not choose from all pairs. New flights should go from ends to starts. I know the lower bound now: the larger of the two counts. What I need is a plan that reaches it. The failure with two separate round trips tells me what to look for. If I know a route from each start to its own end, I can chain these routes into one ring, and nothing falls apart."

### Approach 2: Pair starts with ends, a fresh search each time (too slow for many starts)

#### What I say out loud

> "I find the groups and mark the starts and the ends. For each start, I search the network for an end that has no partner yet. If I find one, they are a pair. Then I build a ring: from the end of each pair to the start of the next one. What has no partner is attached to the ring. The number of flights is exactly the larger count."

#### Intuition

**The ring.** Suppose I have pairs, and in each pair the start can reach its end. A flight from the end of the first pair to the start of the second one continues the trip, and so on. The last end flies to the first start.

```mermaid title="Example 2 with the four new flights (thick)"
flowchart LR
    S1(["7 and 8"]) -->|"over 3"| E1["4"]
    E1 ==>|new| M["6"]
    M ==>|new| S1
    S1 -->|"over 3"| E5["5"]
    E5 ==>|new| S2["2"]
    S2 --> E1
    E1 ==>|new| C1["1"]
    C1 --> E1
```

The pairs are 7 with 4, and 6 with itself. City 6 is a group of its own, both a start and an end.

**The rest.** The starts 2 and 1 and the end 5 have no partner. Notice how 5 and 2 are attached. The ring can get to 5. The new flight goes from 5 to 2. And from 2 there is a way back into the ring. So this is a loop that leaves the ring and comes back, and it costs one flight for one start *and* one end. Start 1 is then left alone and gets a flight from the ring.

For this to work, two things must be true for the groups without a partner:

- **(A)** Each start without a partner can reach an end that has a partner. This is its way into the ring.
- **(B)** Each end without a partner can be reached from a start that has a partner. This is the way out of the ring.

#### Algorithm

1. Find the groups. `group[c]` is the number of the group of c, and `first[g]` is one city of group g. If there is only one group, print `0`.
2. For each flight between two different groups, note that the first is no end and the second is no start.
3. For each start: search from its city, with fresh marks, until a city of a free end is found. If there is one, store the pair, and the end is not free any more.
4. Write all pairs to the front of the lists `starts` and `ends`. Append the starts and the ends without a partner behind them.
5. With p pairs, S starts and T ends, print max(S, T) and these flights:
   - for the p pairs: from `ends[i]` to `starts[i + 1]`, and from the last end to the first start,
   - for the places after p that exist in both lists: from `ends[i]` to `starts[i]`,
   - for starts that are left over: from `ends[0]` to `starts[i]`; for ends that are left over: from `ends[i]` to `starts[0]`.

There is always at least one pair: the first start finds an end, because all ends are free at that time.

#### Why it is correct

**Fewer flights cannot work.** With more than one group, each start needs a new flight that arrives there from outside, or else nobody could get into it. A flight arrives in one group only. So at least S flights are needed. In the same way, each end needs a departure, so at least T are needed.

**Property (A).** Take a start whose search found no free end. It reaches at least one end. This end was not free, so it has a partner.

**Property (B).** Take an end E that is still free after all searches. Some start reaches E. When this start searched, E was free. So the search found a free end, maybe another one, and the start has a partner.

**The flights connect everyone.** The ring flights and the known routes from each start to its partner form one round trip through all pairs.

- Take a new flight from an end x to a start y, both without a partner. By (B), the ring reaches x. The new flight leads to y. By (A), y gets back into the ring.
- A start y that is left over gets its flight from the ring, and by (A) it gets back.
- An end x that is left over is reached from the ring by (B), and its flight leads into the ring.

So all starts and all ends can reach each other. Every other group lies on a route from a start to an end. So it can be reached, and it can reach the others.

**The count** is p for the ring, and one for each further place in the longer list. Together, that is max(S, T).

#### Dry run

Example 2. The groups get the numbers 1 to 7 in this order: {7, 8}, {6}, {3}, {5}, {2}, {1}, {4}. The groups 1, 2, 5 and 6 are starts, and 2, 4 and 7 are ends.

| Search from | Cities in the queue, in order | Free ends before | Found | Pairs |
|---|---|---|---|---|
| 7 | 7, 8, 3, 4, 5 | 6, 5, 4 | 4 | 7–4 |
| 6 | 6 | 6, 5 | 6 | 7–4, 6–6 |
| 2 | 2, 4 | 5 | none | 7–4, 6–6 |
| 1 | 1, 4 | 5 | none | 7–4, 6–6 |

The lists are `starts = 7 6 2 1` and `ends = 4 6 5`, with p = 2.

| i | Kind | New flight |
|---|---|---|
| 0 | ring | 4 → 6 |
| 1 | ring, last end to first start | 6 → 7 |
| 2 | both without a partner | 5 → 2 |
| 3 | only a start is left | `ends[0]` → 1, that is 4 → 1 |

It prints `4` and these four flights.

#### Java code

```java title="Approach 2: pair starts with ends, a fresh search each time (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] a, b;                                      // flight f goes from a[f] to b[f]
    static int[] group;                                     // group[c] = number of the group of city c
    static boolean[] freeEnd;                               // no flight leaves this group, and it has no partner
    static int[] head, next, seenBy, queue;                 // seenBy[c] = the last search that found c

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        a = new int[m + 1];
        b = new int[m + 1];
        for (int f = 1; f <= m; f++) {
            a[f] = read(in);
            b[f] = read(in);
        }
        group = new int[n + 1];
        int[] first = new int[n + 1];
        int count = findGroups(n, a, b, group, first);
        if (count == 1) {                                   // everyone reaches everyone already
            System.out.println(0);
            return;
        }
        boolean[] isStart = new boolean[count + 1];         // no flight arrives from another group
        freeEnd = new boolean[count + 1];
        Arrays.fill(isStart, true);
        Arrays.fill(freeEnd, true);
        for (int f = 1; f <= m; f++) {
            if (group[a[f]] == group[b[f]]) continue;
            freeEnd[group[a[f]]] = false;
            isStart[group[b[f]]] = false;
        }

        head = new int[n + 1];
        next = lists(a, head);
        seenBy = new int[n + 1];
        queue = new int[n];
        int[] starts = new int[count], ends = new int[count];
        int pairs = 0;
        for (int g = 1; g <= count; g++) {
            if (!isStart[g]) continue;
            int end = findEnd(first[g]);
            if (end == 0) continue;
            isStart[g] = false;                             // both have a partner now
            freeEnd[group[end]] = false;
            starts[pairs] = first[g];
            ends[pairs++] = end;
        }
        int s = pairs, t = pairs;                           // behind the pairs: the ones without a partner
        for (int g = 1; g <= count; g++) {
            if (isStart[g]) starts[s++] = first[g];
            if (freeEnd[g]) ends[t++] = first[g];
        }
        StringBuilder out = new StringBuilder().append(Math.max(s, t)).append('\n');
        for (int i = 0; i < Math.max(s, t); i++) {
            int from = i < t ? ends[i] : ends[0];
            int to = i < pairs ? starts[(i + 1) % pairs] : i < s ? starts[i] : starts[0];
            out.append(from).append(' ').append(to).append('\n');
        }
        System.out.print(out);
    }

    /** Searches from city s, with fresh marks. Returns a city of a free end group, or 0. */
    static int findEnd(int s) {
        int size = 0;
        seenBy[s] = s;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            if (freeEnd[group[queue[i]]]) return queue[i];
            for (int f = head[queue[i]]; f != 0; f = next[f]) {
                if (seenBy[b[f]] == s) continue;
                seenBy[b[f]] = s;
                queue[size++] = b[f];
            }
        }
        return 0;
    }

    /** Fills group[c] and first[g], the city that opens group g. Returns the number of groups. */
    static int findGroups(int n, int[] a, int[] b, int[] group, int[] first) {
        int[] head = new int[n + 1], next = lists(a, head);
        int[] order = new int[n], path = new int[n];
        boolean[] seen = new boolean[n + 1];
        for (int s = 1, finished = 0; s <= n; s++) {        // pass 1: list the cities as they are finished
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int c = path[size - 1], f = head[c];
                if (f == 0) {
                    order[finished++] = c;
                    size--;
                    continue;
                }
                head[c] = next[f];
                if (!seen[b[f]]) {
                    seen[b[f]] = true;
                    path[size++] = b[f];
                }
            }
        }
        int[] headIn = new int[n + 1], nextIn = lists(b, headIn);
        int count = 0;
        for (int k = n - 1, size = 0; k >= 0; k--) {        // pass 2: backwards, last finished first
            if (group[order[k]] != 0) continue;
            int i = size;
            first[++count] = order[k];
            group[order[k]] = count;
            path[size++] = order[k];                        // path is only a queue now
            for (; i < size; i++) {
                for (int f = headIn[path[i]]; f != 0; f = nextIn[f]) {
                    if (group[a[f]] != 0) continue;
                    group[a[f]] = count;
                    path[size++] = a[f];
                }
            }
        }
        return count;
    }

    /** next[f] = the flight after f in the list of the city key[f]. Fills head with the first ones. */
    static int[] lists(int[] key, int[] head) {
        int[] next = new int[key.length];
        for (int f = 1; f < key.length; f++) {
            next[f] = head[key[f]];
            head[key[f]] = f;
        }
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(S · (n + m))**, where S is the number of starts. Everything else is O(n + m). For S close to n, this is O(n · (n + m)).

A bad case: half of the cities all fly to the first city of one long line. The first start gets the only end. All others walk down the whole line and find nothing. I counted the flights that the searches looked at: 999,999 for n = 2,000, and 3,999,999 for n = 4,000. That is about n²/4. For n = 10^5 it is about 2.5 · 10^9, too much for one second at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the flights, the lists and a few arrays.

#### The bridge to the next approach

> "In the bad case, the second start walks down the same line as the first one. But the first walk already used the only end there. Walking there again can't help. So I'd like to keep the marks: a city that some walk has seen is never entered again. Then all walks together cost O(n + m). But is that allowed? A walk stops as soon as it finds an end. If it has marked cities without looking behind them, a later start may be sent away although there is a free end. So I need a walk in which every city that is left half done lies on the way to the end that was found. A depth-first walk has this property."

### Approach 3: One depth-first walk with shared marks (recommended)

#### What I say out loud

> "Same plan, but the marks are never cleared. From each start I walk depth first into cities that nobody has seen, and I stop at the first free end. Each flight is used at most once in all walks together. A start that finds nothing has run into cities that lead to an end with a partner, and that's all I need for it."

#### Intuition

A depth-first walk keeps the current path. When it stands on a city of a free end and stops, there are two kinds of seen cities:

```text
path when the walk stops:   7   8   3   4      4 is a free end: stop
                                    |
                                    5          3 -> 5 was not tried yet

on the path:    leads to the end that was found, along the path
not on it:      finished before; all its flights were tried
```

Notice city 3. Its flight to 5 was never tried. If a later start arrives at 3, it is turned away, although 5 is still free. Is that bad? No: 3 leads to 4, and 4 has a partner. So the later start gets into the ring through 3 and 4. And the free end 5 can be reached from 7, which has a partner. These are exactly (A) and (B). So we may miss a possible pair. But the plan never needed the largest number of pairs. It needs only (A) and (B).

A city that was finished and is not on a path has no unused flight. Nothing is hidden behind it.

#### Algorithm

Steps 1, 2, 4 and 5 are the same as in Approach 2. Step 3 changes:

1. `seen` is one array for all walks. `head[c]` is the first *unused* flight of c, also for all walks.
2. For each start, put its city on the path. Repeat with the last city c of the path:
   - If c belongs to a free end, return c. The path is given up as it is.
   - If c has an unused flight, use it. If it leads to a city that nobody has seen, mark that city and append it to the path.
   - If c has no unused flight, remove it from the path.
3. If the path becomes empty, this start gets no partner.

The walk goes from city to city, not from group to group. So the flights between groups need no lists of their own.

#### Why it is correct

The construction from Approach 2 needs (A) and (B), and nothing else. I show both for the walks with shared marks.

**Fact 1:** when the first city of an end is seen, this end has a partner from then on. The city becomes the last one of the path, and the next thing the walk does is to test it. If the end is free, it becomes the partner. If it isn't, it has one already.

**Fact 2:** if a flight leads from a seen city x to an unseen city, after all walks, then x was on the path when a walk stopped at an end. Otherwise x would have been removed from the path, and that happens only after all its flights were used. So x leads to an end that has a partner. And x can be reached from the start of that walk, which has a partner as well.

**(A):** take a start without a partner. Its city is seen, because its walk began there. Follow any route from it to an end E.

- If all cities on this route are seen, then a city of E is seen. By fact 1, E has a partner.
- Otherwise, some flight on the route goes from a seen city x to an unseen one. By fact 2, x leads to an end with a partner. And our start reaches x.

**(B):** take a free end E, and a start that reaches it. The city of the start is seen. No city of E is seen, by fact 1. So the route has a flight from a seen city x to an unseen one. By fact 2, x can be reached from a start with a partner. From x, the route goes on to E.

The first pair exists as before: the first walk meets only unseen cities and does not stop before it finds an end. So p ≥ 1.

**The 40-second version to say to the interviewer:**

> "Every start needs an arrival and every end a departure, so the larger count is a lower bound. I reach it with a ring. Each start walks depth first to a free end, and the pairs are chained into one round trip. A start that finds no free end has run into cities that lead to an end with a partner, so it can always get into the ring. An end that nobody found can be reached from the ring, because some walk stopped before trying the way to it. So I can attach leftover ends to leftover starts, one flight for both. All walks share their marks, so it's linear."

#### Dry run

Example 2, the walks. The lists of the cities hold the newest flight first.

| Start | Path | Flight | What happens |
|---|---|---|---|
| 7 | 7 | 7 → 8 | 8 is new |
| | 7 8 | 8 → 3 | 3 is new |
| | 7 8 3 | 3 → 4 | 4 is new |
| | 7 8 3 4 | | 4 is a free end: pair 7–4, stop |
| 6 | 6 | | 6 is a free end itself: pair 6–6, stop |
| 2 | 2 | 2 → 4 | 4 is seen |
| | 2 | none left | go back, the path is empty: no partner |
| 1 | 1 | 1 → 4 | 4 is seen |
| | 1 | none left | go back, the path is empty: no partner |

`starts = 7 6 2 1`, `ends = 4 6 5`, p = 2. The flights are the same as in Approach 2: `4 6`, `6 7`, `5 2`, `4 1`. The walks used 5 flights, and the fresh searches looked at 7.

#### Java code

```java title="Approach 3: one depth-first walk with shared marks (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] a, b;                                      // flight f goes from a[f] to b[f]
    static int[] group;                                     // group[c] = number of the group of city c
    static boolean[] freeEnd;                               // no flight leaves this group, and it has no partner
    static int[] head, next, path;                          // head[c] = first UNUSED flight of c
    static boolean[] seen;                                  // by any search so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        a = new int[m + 1];
        b = new int[m + 1];
        for (int f = 1; f <= m; f++) {
            a[f] = read(in);
            b[f] = read(in);
        }
        group = new int[n + 1];
        int[] first = new int[n + 1];
        int count = findGroups(n, a, b, group, first);
        if (count == 1) {                                   // everyone reaches everyone already
            System.out.println(0);
            return;
        }
        boolean[] isStart = new boolean[count + 1];         // no flight arrives from another group
        freeEnd = new boolean[count + 1];
        Arrays.fill(isStart, true);
        Arrays.fill(freeEnd, true);
        for (int f = 1; f <= m; f++) {
            if (group[a[f]] == group[b[f]]) continue;
            freeEnd[group[a[f]]] = false;
            isStart[group[b[f]]] = false;
        }

        head = new int[n + 1];
        next = lists(a, head);
        seen = new boolean[n + 1];
        path = new int[n];
        int[] starts = new int[count], ends = new int[count];
        int pairs = 0;
        for (int g = 1; g <= count; g++) {
            if (!isStart[g]) continue;
            int end = findEnd(first[g]);
            if (end == 0) continue;
            isStart[g] = false;                             // both have a partner now
            freeEnd[group[end]] = false;
            starts[pairs] = first[g];
            ends[pairs++] = end;
        }
        int s = pairs, t = pairs;                           // behind the pairs: the ones without a partner
        for (int g = 1; g <= count; g++) {
            if (isStart[g]) starts[s++] = first[g];
            if (freeEnd[g]) ends[t++] = first[g];
        }
        StringBuilder out = new StringBuilder().append(Math.max(s, t)).append('\n');
        for (int i = 0; i < Math.max(s, t); i++) {
            int from = i < t ? ends[i] : ends[0];
            int to = i < pairs ? starts[(i + 1) % pairs] : i < s ? starts[i] : starts[0];
            out.append(from).append(' ').append(to).append('\n');
        }
        System.out.print(out);
    }

    /** Walks on from city s, only into cities that no walk has seen. Returns a city of a free end group, or 0. */
    static int findEnd(int s) {
        int size = 0;
        seen[s] = true;
        path[size++] = s;
        while (size > 0) {
            int c = path[size - 1], f = head[c];
            if (freeEnd[group[c]]) return c;                // stop at once, the rest of the path stays unused
            if (f == 0) {                                   // c leads to nothing new: one step back
                size--;
                continue;
            }
            head[c] = next[f];
            if (!seen[b[f]]) {
                seen[b[f]] = true;
                path[size++] = b[f];
            }
        }
        return 0;
    }

    /** Fills group[c] and first[g], the city that opens group g. Returns the number of groups. */
    static int findGroups(int n, int[] a, int[] b, int[] group, int[] first) {
        int[] head = new int[n + 1], next = lists(a, head);
        int[] order = new int[n], path = new int[n];
        boolean[] seen = new boolean[n + 1];
        for (int s = 1, finished = 0; s <= n; s++) {        // pass 1: list the cities as they are finished
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int c = path[size - 1], f = head[c];
                if (f == 0) {
                    order[finished++] = c;
                    size--;
                    continue;
                }
                head[c] = next[f];
                if (!seen[b[f]]) {
                    seen[b[f]] = true;
                    path[size++] = b[f];
                }
            }
        }
        int[] headIn = new int[n + 1], nextIn = lists(b, headIn);
        int count = 0;
        for (int k = n - 1, size = 0; k >= 0; k--) {        // pass 2: backwards, last finished first
            if (group[order[k]] != 0) continue;
            int i = size;
            first[++count] = order[k];
            group[order[k]] = count;
            path[size++] = order[k];                        // path is only a queue now
            for (; i < size; i++) {
                for (int f = headIn[path[i]]; f != 0; f = nextIn[f]) {
                    if (group[a[f]] != 0) continue;
                    group[a[f]] = count;
                    path[size++] = a[f];
                }
            }
        }
        return count;
    }

    /** next[f] = the flight after f in the list of the city key[f]. Fills head with the first ones. */
    static int[] lists(int[] key, int[] head) {
        int[] next = new int[key.length];
        for (int f = 1; f < key.length; f++) {
            next[f] = head[key[f]];
            head[key[f]] = f;
        }
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Finding the groups takes two passes. In the walks, each city is put on a path at most once, and each flight is used at most once, because `head[c]` only moves forwards. The construction takes O(n) steps. For the bad case of Approach 2, the walks used 1,999 flights for n = 2,000 and 3,999 for n = 4,000. For the largest input, the whole program does a few million simple steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `a`, `b` and up to three `next` arrays with m + 1 places, and about a dozen arrays with n or fewer places. There is no recursion.

## 5. Comparison table

n = number of cities, m = number of flights, k = the answer, S = number of starts (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all sets | O(n² · C(n², k)) | exponential, k can be n | O(n²) |
| 2. Fresh search per start | O(S · (n + m)) | O(n · (n + m)) | O(n + m) |
| 3. Shared marks | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all sets | No theory; surely the smallest number | Hopeless from about 7 cities on | To check the formula and as a reference for tests |
| 2. Fresh search per start | The proof is short; any kind of search works | Quadratic for many starts | If there are few starts, or as a step towards Approach 3 |
| 3. Shared marks | Linear | Needs a depth-first walk and a more careful proof | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But tell it in the order of this page: lower bound, ring, leftovers, fresh searches. Then replace the fresh searches by shared marks. The interviewer can follow each step, and if time runs out, Approach 2 is already a correct program.

**Is it optimal?** Yes. The number of flights is the smallest possible, by the lower bound. The time O(n + m) is optimal too: in the worst case, a correct program must read essentially all flights, since in a round trip each single one decides whether the answer is 0 or 1.

**When another one is better in practice:** Approach 2 if there are only a handful of starts. It needs no argument about half-finished cities, so there is less that can go wrong.

**Where to stop:** after Approach 3. A method that finds the largest possible number of pairs would be more work, and the answer would not get better.

## 7. Interview script: code it and test it

### What I say while coding

> "First the groups: a depth-first walk that lists the cities as they are finished, then backward searches from the last one to the first. I write that as one method, and I also keep one city of each group in `first`."

> "If there's one group, I print 0 and stop. The formula would say 1 here, because this group is a start and an end."

> "Flights inside a group are skipped when I mark starts and ends. That also takes care of flights that land where they started."

> "`findEnd` tests the city on top of the path first. So a start that is an end itself is found at once, as its own partner."

> "When `findEnd` returns, I leave the path as it is. I must not reset `seen` or `head`."

> "The pairs go to the front of both lists. So index i below `pairs` means ring, and everything after it means leftovers."

### Testing out loud

**A normal case, Example 1:** the groups are {1, 2, 3} and {4}. The walk from 1 uses 1 → 4 and stops. One pair, and the ring has one flight: from 4 to 1. It prints `1` and `4 1`. Correct.

**One city, `1 1` / `1 1`:** one group. It prints `0`. Correct.

**A round trip, `3 3` / `1 2` / `2 3` / `3 1`:** one group. It prints `0`. Correct.

**Two cities, `2 1` / `1 2`:** 1 is the start, 2 the end. It prints `1` and `2 1`. Correct.

**Flights to the own city only, `2 2` / `1 1` / `2 2`:** both cities are a start and an end. The pairs are 2–2 and 1–1. The ring is 2 → 1 → 2. It prints `2`, `2 1`, `1 2`. Correct.

**Two lines, `4 2` / `1 2` / `3 4`:** the pairs are 3–4 and 1–2. It prints `2`, `4 1`, `2 3`. The round trip is 3, 4, 1, 2, 3. Correct.

**More starts, `4 3` / `1 4` / `2 4` / `3 4`:** 3 gets the end 4. The starts 2 and 1 find 4 seen. It prints `3`, `4 3`, `4 2`, `4 1`. Correct.

**More ends, `4 3` / `1 2` / `1 3` / `1 4`:** 1 gets the end 4. The ends 2 and 3 are left over and fly to the first start. It prints `3`, `4 1`, `2 1`, `3 1`. Correct.

**A line of 100,000 cities:** one start and one end. The path has 100,000 entries in an array, without recursion. It prints `1` and `100000 1`.

**100,000 cities with the only flight `1 1`:** each city is its own pair. The ring goes through all of them, with 100,000 new flights. The output begins with `100000`, `100000 99999`, `99999 99998`.

**Official tests:** all three approaches pass the 12 CSES tests stored with this site. They have at most 10 cities. The printed flights may differ from the stored ones, so my test adds them to the network and searches.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One-way, any pair, draw the groups |
| Lower bound | 4 min | Starts need arrivals, ends need departures, special case of one group |
| Construction | 10 min | Ring through the pairs, leftovers, properties (A) and (B) |
| Finding the pairs | 6 min | Fresh searches, then shared marks |
| Code | 12 min | Groups, starts and ends, walk, output |
| Test | 4 min | Two lines, more starts than ends, one group |
| Challenges | 5 min | Why depth first, why the count is enough |

**Where the time should go:** into the construction. The formula alone is half a solution, and many candidates stop there.

**If you get stuck:**

1. Say the lower bound and give the number k. That is a correct answer to the first question of the task.
2. If the pairing is unclear, use a hub: from every end to one city, and from that city to every start. It uses up to S + T flights, more than allowed, but everyone is connected. Then ask how one flight can serve an end and a start at once.
3. If you can't prove the shared marks, code the fresh searches and say what they cost.

## 9. Interviewer challenges

### About the construction

#### Why not pair the starts and the ends in any order and chain them in a ring?

**What they are testing:** whether you know why the pairs must be connected by routes.

**How to reason:** the ring is a round trip only if you can really travel from each start to the end of the same pair. Look for a small network in which an arbitrary pair has no route.

**What I say:** "Then the ring can have a gap. Take three cities and the one flight 3 to 1. The starts are 3 and 2, the ends are 2 and 1. If I pair 3 with 2, and 2 with 1, there is no route inside the pairs. I tried it: the program adds 2 to 2 and 1 to 3. City 2 still can't go anywhere. With real routes, the pairs are 3 with 1, and 2 with itself, and I get 1 to 2 and 2 to 3."

**Nuance:** connecting each end to the start of its *own* pair is wrong too, even with correct pairs. For the same input this adds 1 to 3 and 2 to 2, and there are two islands. The shift to the next pair is what makes one ring out of many.

#### Could a new flight go from a city to itself, or repeat an existing one?

**What they are testing:** whether you can use the structure to rule out useless flights.

**How to reason:** where do new flights begin and where do they land? What would a flight inside one group mean for the count?

**What I say:** "No. Each new flight goes from an end to a start. No old flight leaves an end for another group, so it can't be a repeated one, unless both are the same group. That would be a group without any connections, and such a group is always its own partner. In the ring, its flight goes to the start of the next pair, which is another group. The only problem would be a ring with this one pair. But then every other start would have to reach this group, which is impossible. So there would be no other groups, and that case is handled before."

**Nuance:** the lower bound shows it as well. If a flight were useless, I could leave it out and use fewer flights than the minimum.

### About the walk

#### Would a breadth-first search with shared marks work as well?

**What they are testing:** whether you know which property of the walk your proof uses.

**How to reason:** when a search stops early, look at the cities that are marked but not finished. Do they lead to the end that was found?

**What I say:** "No. In a depth-first walk, unfinished cities are on the path, so they lead to the end I found. In a queue, there can be marked cities that have nothing to do with it. Take the flights 2 to 3, 1 to 3 and 2 to 4. The search from 2 marks 4 and 3, takes 4 and stops. Then 1 finds 3 marked and gets nothing. Now 1 and 3 have no partner, and I'd add 3 to 1. But then 1 and 3 only reach each other. I tried it: the program prints 4 to 2 and 3 to 1, and the network has two islands."

**Nuance:** breadth-first search is fine with *fresh* marks, as in Approach 2. There, a start without a partner has seen everything that it can reach. A stack that marks all neighbours at once, instead of using one flight at a time, has the same weakness as the queue.

#### Your walk may miss a possible pair. Doesn't that cost a flight?

**What they are testing:** if you confuse this with a search for the largest number of pairs.

**How to reason:** count the new flights with p pairs. Does p appear in the result?

**What I say:** "No. The number of flights is the larger of S and T, whatever p is. A pair uses one flight for one end and one start. So does an end and a start that are both left over. I only need at least one pair, so that there is a ring, and the two properties for the rest."

**Nuance:** in Example 2, three pairs are possible: 1 or 2 with 4, then 7 with 5, and 6 with itself. The program finds two, and the answer is 4 in both cases.

## 10. Follow-up questions the interviewer might ask

**"I only need the number, not the flights."**
Find the groups, count starts and ends, and print the larger count, or 0 for a single group. No walks and no ring. O(n + m) time and space.

**"The connections work in both directions."**
Then groups are ordinary connected parts, and c parts need c − 1 new connections, one after the other. O(n + m), see [[cses-building-roads|Building Roads]]. A harder version asks that the network also survives the loss of any one connection. For a tree, that again leads to counting ends, namely the leaves: see [[cses-network-renovation|Network Renovation]].

**"It is enough if city 1 can reach everyone."**
Every start except the group of city 1 needs an arrival, and one flight from city 1 to each of them is enough. So the answer is the number of starts that don't contain city 1. O(n + m) time and space.

**"Each possible new flight has its own price. Find the cheapest set."**
Then counting starts and ends is not enough, and the problem changes completely. This version is known to be NP-hard: no method is known that is fast for every input. For small n, one can try sets. For large n, one would look for good solutions that are not guaranteed to be the best.

**"Old flights are added one by one. Tell me the needed number after each."**
Running the counting again after each of q additions costs O(q · (n + m)). If all additions are known in advance, there are methods that merge groups over time with less work, but they are much more complex. I would ask about q first.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Giving the larger count without a construction.** The lower bound does not show that this number is enough. The task asks for the flights as well.
- **Counting cities instead of groups.** In Example 2, only the three cities 1, 2 and 6 have no arrival at all. The fourth start is the pair 7 and 8, whose cities fly to each other.
- **Closing each pair on its own.** From the end of a pair back to its own start gives many small round trips, not one large one.
- **Searching for the largest number of pairs.** It is not needed. The number of flights does not depend on it.

### Implementation mistakes

> [!MISTAKE] Forgetting the case of a single group
> Without the test `count == 1`, a round trip through all cities gives a pair of the group with itself, and the program prints `1` new flight from a city to itself. For `2 2` / `2 1` / `1 2` it prints `1` and `1 1` instead of `0` (verified).

- **Using the smaller count, or only the ring and the double leftovers.** With `Math.min` instead of `Math.max`, Example 2 gives 3 flights, and city 1 still has no arrival (verified). Example 1 does not show it, since both counts are 1.
- **Letting flights inside a group count as arrivals.** Without the comparison of the two groups, Example 2 gives 3 flights instead of 4, because the pair 7 and 8 no longer looks like a start (verified).
- **Using the lists of the first pass again.** That pass has moved `head` to the end of every list. The walks need a new `head`.
- **Clearing the marks after each walk.** The result stays right, but it is Approach 2 again, with quadratic time.
- **Recursion in the walks or in the first pass.** On a line of 100,000 cities, it would be 100,000 calls deep.

## 12. Pattern recognition

**The pattern:** merge the strongly connected components, and work with the graph without circles that is left. In such a graph, everything depends on the places where it begins and where it ends.

**Signals in the problem statement:**

- "Every city can be reached from every other city" in a directed graph.
- "Add as few edges as possible."
- A lower bound from places that are missing something, where one new edge can repair two of them.
- Any valid list is accepted. This often means that there is a free choice, such as the order of the pairs.

**Related problems in this list:**

- [[cses-flight-routes-check|Flight Routes Check]]: tests whether the answer is 0.
- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: finds the groups, the first step here.
- [[cses-coin-collector|Coin Collector]]: another question on the graph of the groups.
- [[cses-strongly-connected-edges|Strongly Connected Edges]]: chooses directions, instead of adding edges, to connect everyone.
- [[cses-network-renovation|Network Renovation]]: the related question for two-way connections, solved by pairing the leaves of a tree.

**Takeaway:** a lower bound tells you what must be repaired. Then ask how one step can repair two things at once, and put everything into one ring.

## 13. 60-second revision card

**Key insight:** each start group needs an arrival and each end group a departure, so max(starts, ends) flights are necessary. A ring through pairs (start, end that it reaches), with the leftovers attached, shows that they are enough.

**Invariant:** after every walk, a seen city either has no unused flight, or it leads to an end that has a partner.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="New Flight Routes with groups, pairs and one ring"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] a, b;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        a = new int[m + 1];
        b = new int[m + 1];
        for (int f = 1; f <= m; f++) {
            a[f] = read(in);
            b[f] = read(in);
        }
        // 1. groups: finishing order, then backward searches
        int[] order = new int[n], path = new int[n], group = new int[n + 1], first = new int[n + 1];
        int[] head = new int[n + 1], next = lists(a, head), headIn = new int[n + 1], nextIn = lists(b, headIn);
        boolean[] seen = new boolean[n + 1];
        for (int s = 1, done = 0; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int c = path[size - 1], f = head[c];
                if (f == 0) {
                    order[done++] = c;
                    size--;
                } else {
                    head[c] = next[f];
                    if (!seen[b[f]]) path[size++] = b[f];
                    seen[b[f]] = true;
                }
            }
        }
        int count = 0;
        for (int k = n - 1; k >= 0; k--) {
            if (group[order[k]] != 0) continue;
            int size = 0;
            first[++count] = order[k];
            group[order[k]] = count;
            path[size++] = order[k];
            while (size > 0) {
                for (int f = headIn[path[--size]]; f != 0; f = nextIn[f]) {
                    if (group[a[f]] != 0) continue;
                    group[a[f]] = count;
                    path[size++] = a[f];
                }
            }
        }
        // 2. starts and ends
        boolean[] entered = new boolean[count + 1], left = new boolean[count + 1];
        for (int f = 1; f <= m; f++) {
            if (group[a[f]] != group[b[f]]) left[group[a[f]]] = entered[group[b[f]]] = true;
        }
        // 3. pairs: one walk from each start, marks are kept, stop at the first free end
        int[] starts = new int[count], ends = new int[count];
        int pairs = 0;
        next = lists(a, head = new int[n + 1]);
        seen = new boolean[n + 1];
        for (int g = 1; g <= count; g++) {
            if (entered[g]) continue;
            int size = 0;
            seen[first[g]] = true;
            path[size++] = first[g];
            while (size > 0) {
                int c = path[size - 1], f = head[c];
                if (!left[group[c]]) {                      // a free end: a pair
                    left[group[c]] = entered[g] = true;
                    starts[pairs] = first[g];
                    ends[pairs++] = c;
                    break;
                }
                if (f == 0) {
                    size--;
                } else {
                    head[c] = next[f];
                    if (!seen[b[f]]) path[size++] = b[f];
                    seen[b[f]] = true;
                }
            }
        }
        // 4. a ring through all pairs, then the rest
        int s = pairs, t = pairs;
        for (int g = 1; g <= count; g++) {
            if (!entered[g]) starts[s++] = first[g];
            if (!left[g]) ends[t++] = first[g];
        }
        int k = count == 1 ? 0 : Math.max(s, t);
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int i = 0; i < k; i++) {
            out.append(i < t ? ends[i] : ends[0]).append(' ');
            out.append(i < pairs ? starts[(i + 1) % pairs] : i < s ? starts[i] : starts[0]).append('\n');
        }
        System.out.print(out);
    }

    static int[] lists(int[] key, int[] head) {
        int[] next = new int[key.length];
        for (int f = 1; f < key.length; f++) {
            next[f] = head[key[f]];
            head[key[f]] = f;
        }
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- One group only: print 0.
- Pair a start only with an end that it can reach.
- Ring: from each end to the start of the *next* pair.
- Shared marks need a depth-first walk that uses one flight at a time.

**What to say in one breath:** "I merge cities that reach each other. Groups without an arrival are starts, groups without a departure are ends, and the larger count is the answer. Each start walks depth first to a free end, marks are shared, and the pairs form a ring. Leftover ends fly to leftover starts, and whatever remains is tied to the ring. All of it is linear."
