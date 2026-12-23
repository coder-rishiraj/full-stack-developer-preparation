---
problemId: cses-police-chase
title: Police Chase
source: cses
sourceUrl: https://cses.fi/problemset/task/1695
difficulty: medium
patterns: [graphs, min-cut, max-flow, bfs]
relatedLessons: [a8-max-flow, a8-bfs, a8-graph-representation, a8-bridges, a8-connected-components]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A city has n crossings and m two-way streets. The bank is at crossing 1, and the harbor is at crossing n. A robber wants to get from the bank to the harbor. The police can close streets.

Find the smallest number of streets that must be closed so that no route is left. Print this number k, and then the k streets, one per line. If several choices are equally small, any of them is accepted. The streets can be printed in any order.

**Example 1** (the CSES example)

- Input: `4 5`, then the streets `1 2`, `1 3`, `2 3`, `3 4`, `1 4`
- Output: `2`, then `3 4` and `1 4`
- Why: only two streets lead to the harbor. Closing one is not enough, because 1, 4 and 1, 3, 4 have no street in common.

**Example 2** (an extra example)

- Input: `6 8`, then the streets `1 2`, `1 3`, `1 4`, `2 3`, `3 6`, `4 5`, `4 6`, `5 6`
- Output: `2`, then `1 4` and `3 6`
- Why: three streets start at the bank, and three end at the harbor. But these two streets in between are enough.

**What the problem statement guarantees**

- 2 ≤ n ≤ 500 and 1 ≤ m ≤ 1000.
- 1 ≤ a, b ≤ n for each street.
- All streets are two-way, and there is at most one street between two crossings.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Finding the number k is one half of the task. Naming the streets is the other half, and it needs an idea of its own.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2. Find two streets whose closing cuts off the harbor, and give a reason why one street is not enough.
3. After closing them, colour all crossings that the robber can still reach. What do the closed streets have in common?
4. Write a slow solution that is certainly right, and estimate its time for m = 1000.
5. Look for a way to compute k, and then for a way to read off the streets.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If there are three routes that share no street, at least three streets must be closed. So look for as many such routes as possible. How many streets are enough, compared with this number?

> [!HINT] Hint 2: the kind of tool you need
> This is a maximum flow where every street can carry one route, in either direction. The largest number of routes without a common street equals the smallest number of streets to close.

> [!HINT] Hint 3: almost the whole plan
> Give each street an entry for both directions, each with room 1. Again and again, search the shortest way from 1 to n over entries with room. Take 1 from each entry on the way, and add 1 to its partner. When the search fails, mark the crossings that it has reached. Print every street with one end marked and the other end not marked.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 2, not 3
- [ ] The number of printed streets is always equal to the first number
- [ ] If there is no route at all, the output is a single `0`
- [ ] `3 2` / `2 1` / `3 2` gives 1, although the streets are written "backwards"
- [ ] I can explain why the printed streets cut off the harbor, and why fewer can't

## 3. Interview script: understand the problem (≈4 min)

**Me:** Do I close streets or crossings?

**Interviewer:** Streets. Crossings always stay open.

**Me:** Can the robber use a street in both directions, whatever order its ends have in the input?

**Interviewer:** Yes. `3 4` and `4 3` would mean the same street.

**Me:** My first thought is to close all streets at the bank, or all at the harbor, whichever is cheaper.

**Interviewer:** Is that always the best?

**Me:** Let me draw Example 2.

```mermaid title="Example 2: the two streets in the middle are enough"
flowchart LR
    subgraph S["still reachable from the bank"]
        C1["1 (bank)"]
        C2["2"]
        C3["3"]
    end
    subgraph T["cut off"]
        C4["4"]
        C5["5"]
        C6["6 (harbor)"]
    end
    C1 --- C2
    C1 --- C3
    C2 --- C3
    C1 ---|"close"| C4
    C3 ---|"close"| C6
    C4 --- C5
    C4 --- C6
    C5 --- C6
```

**Me:** The bank has three streets and the harbor has three. But closing 1–4 and 3–6 is enough, so my first thought was wrong. In the drawing, the city falls into two groups, and the closed streets are exactly the ones between the groups.

**Interviewer:** And why isn't one street enough here?

**Me:** The routes 1, 4, 6 and 1, 3, 6 have no street in common. One closed street can only block one of them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m ≤ 1000 | Trying all sets of streets is impossible, except for very small answers. |
| 2 ≤ n ≤ 500 | Bank and harbor are different crossings. The number of ways to divide the city into two groups is 2^498. |
| Streets are two-way | A route may use a street in either direction. |
| At most one street between two crossings | A printed pair `a b` names one street without doubt. |
| Any valid solution is accepted | I need one smallest set, not all of them. |
| Time limit 1 s | A search costs a few thousand steps, so I can afford many searches. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only streets can be closed | Limits belong to streets. A crossing may be used by many routes. |
| `3 4` and `4 3` are the same street | I print the ends as they stand in the input. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The harbor may be unreachable from the start | The statement doesn't exclude it. Then I print `0` and nothing else. |
| A street from a crossing to itself would do no harm | The statement doesn't forbid it explicitly. Both ends are always in the same group, so I'd never print it. |

### Edge cases I will keep in mind

- The smallest city, one street from the bank to the harbor: it must be closed.
- Streets written in the "wrong" direction, `3 2` / `2 1` / `3 2`: 1.
- No route from the start: `0`.
- One narrow place in the middle, with several streets at both ends.
- A line of streets: every street alone is a right answer.
- A street directly from the bank to the harbor, next to other routes: it must always be closed.

## 4. Think out loud: from first idea to best solution

> "I can try sets of streets, from small to large. That explodes. The drawing tells me that a good set is the border between two groups of crossings, so I can try groups instead. That's still exponential, but it changes the question: find the smallest border. And the smallest border has the same size as the largest number of routes without a common street. I can compute that with a flow. Then I need the streets themselves. I can test each street, or read the border from the last search."

Some words first. I call the crossings that can still be reached from the bank the **side of the bank**, and all others the **side of the harbor**. The streets between the sides are the **border**. In graph theory, such a division is called a **cut**, and the task is to find a **minimum cut**. The lesson [[a8-max-flow|Maximum flow]] has more background.

### Approach 1: Try every set of streets (too slow)

#### What I say out loud

> "First I test whether the harbor is cut off without closing anything. Then I try each single street, then each pair, and so on. The first set that works is a smallest one."

#### Intuition

The sets are tried in order of their size. That is why the first hit is the best.

```text
Example 2

size 0:   { }                                      1 set,   a route exists
size 1:   {1-2}  {1-3}  ...  {5-6}                 8 sets,  none works
size 2:   {1-2, 1-3}  ...  {1-4, 2-3}  {1-4, 3-6}  the 15th pair works
```

Notice that I must refuse all smaller sets first, before I may say that 2 is the smallest number.

#### Algorithm

1. Start with k = 0.
2. `close(first, left)`: choose `left` more streets, with numbers from `first` on, and close them.
3. When all are chosen, spread out from the bank over open streets. If the harbor is not reached, this set is the answer.
4. If no set of size k works, increase k.

#### Why it is correct

All sets of size k are tried before any set of size k + 1. So the first set that works has the smallest possible size. The program ends, because closing all streets works.

#### Dry run

Example 2.

| k | Sets tried | Result |
|---|---|---|
| 0 | 1 | a route exists |
| 1 | 8 | after each single closing, a route exists |
| 2 | 15 of 28 | the set {1–4, 3–6} works |

That makes 24 sets. The program prints `2`, `1 4`, `3 6`.

#### Java code

```java title="Approach 1: try every set of streets (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n, m;
    static int[] a, b;
    static boolean[] closed;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        a = new int[m + 1];
        b = new int[m + 1];
        for (int s = 1; s <= m; s++) {                      // street s joins a[s] and b[s]
            a[s] = read(in);
            b[s] = read(in);
        }
        closed = new boolean[m + 1];
        int k = 0;
        while (!close(1, k)) k++;                           // first no street, then every single one, then pairs, ...
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int s = 1; s <= m; s++) if (closed[s]) out.append(a[s]).append(' ').append(b[s]).append('\n');
        System.out.print(out);
    }

    /** Closes `left` more streets with numbers from `first` on. True if the bank is cut off from the harbor then. */
    static boolean close(int first, int left) {
        if (left == 0) return !routeExists();
        for (int s = first; s + left - 1 <= m; s++) {
            closed[s] = true;
            if (close(s + 1, left - 1)) return true;
            closed[s] = false;
        }
        return false;
    }

    /** Marks everything that can be reached from the bank, until nothing changes. */
    static boolean routeExists() {
        boolean[] reached = new boolean[n + 1];
        reached[1] = true;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int s = 1; s <= m; s++) {
                if (closed[s] || reached[a[s]] == reached[b[s]]) continue;
                reached[a[s]] = reached[b[s]] = true;
                changed = true;
            }
        }
        return reached[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in k**: up to C(m, 0) + C(m, 1) + … + C(m, k) sets, and up to O(n · m) for each test. The method `routeExists` goes through all streets until nothing changes. That is up to n rounds.

For m = 1000 there are 499,500 pairs, 166 million triples, and about 2.6 · 10^23 sets of size 10.

#### Space complexity

**O(n + m)** for the streets and marks, and k + 1 nested calls.

#### The bridge to the next approach

> "Most sets are nonsense. Closing 1–2 and 5–6 in Example 2 separates nothing. What does a sensible set look like? After closing it, some crossings can still be reached from the bank: that's the side of the bank. Every street from this side to the other must be closed, or I could walk across. And closing any further street is a waste. So a sensible set is the complete border of a side. I should try sides, not sets of streets."

### Approach 2: Try every side (too slow)

#### What I say out loud

> "Every crossing except the bank and the harbor can be on either side. For each division, I count the streets on the border. The smallest border is the answer."

#### Intuition

Here are some of the 16 divisions of Example 2.

```text
side of the bank     border                       streets
{1}                  1-2  1-3  1-4                   3
{1, 2}               1-3  1-4  2-3                   3
{1, 2, 3}            1-4  3-6                        2   <- smallest
{1, 2, 3, 4}         3-6  4-5  4-6                   3
{1, 2, 3, 4, 5}      3-6  4-6  5-6                   3
```

Notice how the border moves through the city, from the bank to the harbor. It is narrow where few streets connect the two parts.

A division is stored as the bits of a number: bit v − 1 is 1 if crossing v is on the side of the bank. `side >> (v - 1) & 1` reads this bit.

#### Algorithm

1. Go through all numbers `side` from 1 to 2^(n−1) − 1 in steps of 2. So bit 0 (the bank) is always 1, and bit n − 1 (the harbor) is always 0.
2. Count the streets whose ends have different bits.
3. Remember the side with the smallest count, and print its border.

#### Why it is correct

**Each border works.** A route starts on one side and ends on the other. So somewhere it crosses from one side to the other, over a street of the border. If the border is closed, no route is left.

**No smaller set works.** Take any set of streets whose closing cuts off the harbor. Let S be all crossings that can still be reached from the bank. The harbor is not in S. Every street from S to the rest must be in the set, since otherwise its other end would be reachable too. So the set contains the whole border of S, and has at least as many streets as the smallest border.

#### Dry run

Example 2. These are the moments when a better side is found.

| `side` in binary (6 … 1) | Side of the bank | Border | Best so far |
|---|---|---|---|
| 000001 | {1} | 3 | 3 |
| 000011, 000101 | {1, 2}, {1, 3} | 3, 4 | 3 |
| 000111 | {1, 2, 3} | 2 | 2 |
| the other 12 | | 3 to 6 | 2 |

It prints `2`, `1 4`, `3 6`.

#### Java code

```java title="Approach 2: try every side (only for small cities)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n, m;
    static int[] a, b;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        a = new int[m + 1];
        b = new int[m + 1];
        for (int s = 1; s <= m; s++) {                      // street s joins a[s] and b[s]
            a[s] = read(in);
            b[s] = read(in);
        }
        int k = m + 1;
        long best = 0;
        for (long side = 1; side < 1L << (n - 1); side += 2) {      // bit v - 1 is 1 if crossing v is on the bank's side
            int border = 0;
            for (int s = 1; s <= m; s++) if (onBorder(side, s)) border++;
            if (border < k) {
                k = border;
                best = side;
            }
        }
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int s = 1; s <= m; s++) if (onBorder(best, s)) out.append(a[s]).append(' ').append(b[s]).append('\n');
        System.out.print(out);
    }

    /** Does street s lead from one side to the other? */
    static boolean onBorder(long side, int s) {
        return (side >> (a[s] - 1) & 1) != (side >> (b[s] - 1) & 1);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · m).** There are 2^(n−2) sides, and each needs a look at all m streets. With n = 30 and m = 50, that would be more than 10^10 looks. For n = 500, it is out of the question. For n above 64, the bits don't even fit into a `long`.

#### Space complexity

**O(m)** for the streets.

#### The bridge to the next approach

> "The question is now: which border is the smallest? In the interview dialogue, I argued from the other end: two routes without a common street need two closed streets. So the number of such routes is a lower limit for every border. If I find k separate routes and a border of size k, both must be the best possible. Finding many separate routes is a maximum flow, where each street can carry one route."

### Approach 3: Count separate routes, then test each street

#### What I say out loud

> "I compute the largest number k of routes that share no street. That is also the number of streets to close. To find them, I close the first street and count again. If the number goes down, this street was a good choice, and it stays closed. If not, I open it again. Then I go on with the next street."

#### Intuition

**Recap of the flow idea.** Search a route, use it, and allow later routes to take back a part of it. For this, each connection has a partner entry in the other direction. When no route is left, the number of routes is the largest possible, and it equals the smallest cut. [[cses-download-speed|Download Speed]] explains and proves this from the beginning.

New here is that **streets are two-way**. So both entries of a street start with room 1.

```text
street 1-4                    room of 1 -> 4     room of 4 -> 1
nobody uses it                      1                  1
a route goes from 1 to 4            0                  2
```

Notice the 2. Another route may go from 4 to 1 once to cancel the first use, and once more to use the street in this direction. If two routes use a street in opposite directions, the uses cancel each other, and the entries are 1 and 1 again. The two routes could swap their remaining parts there, and the street would not be needed at all.

Why does testing single streets work? Closing one street changes the smallest border by at most 1. It gets smaller exactly if the street belongs to some smallest border.

#### Algorithm

1. Store street s as the entries 2s (from a to b) and 2s + 1 (from b to a). The partner of entry e is `e ^ 1`.
2. `countRoutes(open)`: give room 1 to all entries of open streets. While a breadth-first search finds a way from 1 to n, take 1 from each entry on it, give 1 to its partner, and count the route.
3. Compute `left` = the number of routes with all streets open. Print it.
4. For each street, while `left` is above 0: close it and count again. If the number is smaller, print the street, keep it closed, and decrease `left`. Otherwise open it again.

#### Why it is correct

**The count is the smallest border.** This is the max-flow min-cut theorem from [[cses-download-speed|Download Speed]], with speed 1 for each direction of a street.

**Each printed street brings the count down by 1,** and `left` counts exactly that. The number of printed streets is k at most, since `left` starts at k.

**One pass is enough.** Suppose a street is tested while the smallest border has size f, and it is opened again. Then it belongs to no border of size f. Later I close another street that belongs to a border of size f. The new smallest borders have size f − 1. Adding the closed street to one of them gives an old border of size f, so our tested street isn't in it. It would fail the test again.

**At the end the count is 0.** As long as f is above 0, some smallest border exists. None of its streets was refused before, and none is closed. So they are still to be tested, and the first of them passes.

#### Dry run

Example 2. The first count gives 2.

| Closed for the test | Routes left | Decision | `left` after |
|---|---|---|---|
| 1–2 | 2 | open again | 2 |
| 1–3 | 2 | open again | 2 |
| 1–4 | 1 | keep closed, print | 1 |
| 2–3 | 1 | open again | 1 |
| 3–6 | 0 | keep closed, print | 0 |

The other three streets are not tested any more. It prints `2`, `1 4`, `3 6`. In total, 14 searches were made.

#### Java code

```java title="Approach 3: count separate routes, then test each street"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n;
    static int[] head, next, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of crossing v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the crossing where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how many more routes may use entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // a two-way street: room 1 in both directions
            add(2 * s + 1, b, a);
        }
        boolean[] open = new boolean[m + 1];
        Arrays.fill(open, true);
        int left = countRoutes(open);                       // so many streets must still be closed
        StringBuilder out = new StringBuilder().append(left).append('\n');
        for (int s = 1; s <= m && left > 0; s++) {
            open[s] = false;                                // what if this street is closed?
            if (countRoutes(open) < left) {
                left--;                                     // it helps: leave it closed
                out.append(to[2 * s + 1]).append(' ').append(to[2 * s]).append('\n');
            } else {
                open[s] = true;
            }
        }
        System.out.print(out);
    }

    /** The largest number of routes from the bank to the harbor that share no street. */
    static int countRoutes(boolean[] open) {
        for (int e = 2; e < room.length; e++) room[e] = open[e / 2] ? 1 : 0;
        int routes = 0;
        int[] via = new int[n + 1];
        boolean[] seen = new boolean[n + 1];
        while (shortest(via, seen)) {
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]]--;
                room[via[v] ^ 1]++;
            }
            routes++;
        }
        return routes;
    }

    /** Looks for a route with the fewest streets. seen[v] tells afterwards whether v was reached. */
    static boolean shortest(int[] via, boolean[] seen) {
        Arrays.fill(seen, false);
        int[] queue = new int[n];
        int size = 1;
        queue[0] = 1;
        seen[1] = true;
        for (int i = 0; i < size && !seen[n]; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (room[e] == 0 || seen[to[e]]) continue;
                seen[to[e]] = true;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        return seen[n];
    }

    static void add(int e, int from, int end) {
        to[e] = end;
        room[e] = 1;
        next[e] = head[from];
        head[from] = e;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · k · (n + m))** for k ≥ 1. There are up to m + 1 counts. Each has at most k + 1 searches, and a search looks at up to 2m entries.

How large can k be? Two routes can't share a street. At most one route is the direct street, and all others need two streets or more. A city with 498 crossings between bank and harbor, each joined to both, plus the direct street, has 997 streets and k = 499. For this city, I counted 249,999 searches and 125,245,509 looks at entries. At a rough 10^8 simple steps per second, that is about the whole time limit.

#### Space complexity

**O(n + m)** for the lists, the marks and the queue.

#### The bridge to the next approach

> "I count again from the beginning for every street. But the first count already knows a lot. When it ended, its last search was stuck. Where was it stuck? At streets with no room left, in the direction away from the bank. The crossings it did reach form a side. And in the proof of the flow theorem, the border of exactly this side has size k. So the answer is lying there already, after the first count."

### Approach 4: Read the border from the last search (recommended)

#### What I say out loud

> "I compute the flow once. The last search fails, but it leaves its marks: the crossings that it reached. A street with one marked and one unmarked end is on the border. I print all of these. There are exactly k."

#### Intuition

This is Example 2 after two routes, 1, 4, 6 and 1, 3, 6. The search starts once more at the bank.

```mermaid title="Example 2: what the last search can still do"
flowchart LR
    C1["1: reached"] -->|"room 1"| C2["2: reached"]
    C2 -->|"room 1"| C3["3: reached"]
    C1 -.->|"no room"| C4["4: not reached"]
    C3 -.->|"no room"| C6["6: not reached"]
    C4 --- C5["5: not reached"]
    C5 --- C6
```

Notice how 3 is reached. The street from 1 to 3 is used up, but the way over 2 is open. The dotted streets stop the search, and they are the answer.

Not every used-up street is on the border. 1–3 and 4–6 are used up as well, but each of them has both ends on the same side.

#### Algorithm

1. Store the streets as pairs of entries, each with room 1.
2. While breadth-first search finds a way from 1 to n: take 1 from each entry on it, give 1 to the partner, and increase k.
3. The last search fails. `seen` is the side of the bank.
4. Print k. Then print each street whose ends have different values in `seen`.

#### Why it is correct

**The printed streets cut off the harbor.** They are the complete border of a side that contains the bank and not the harbor. By the argument of Approach 2, every route crosses it.

**There are exactly k of them.** Take a street from a seen crossing u to an unseen crossing v.

- The entry from u to v has room 0, or the search would have gone on to v. So a route uses this street from u to v.
- No route comes back over the border. If a route used a border street from v to u, the entry from u to v would have room 2.

So each of the k routes crosses the border once, away from the bank, and never comes back. Each border street carries exactly one route. That makes k streets.

**Fewer are not enough,** because the k routes share no street, and each needs a closed street of its own.

**The 20-second version to say to the interviewer:**

> "I find as many routes as possible that share no street. That's a maximum flow with room 1 in both directions. If there are k, I need at least k closed streets. When the last search is stuck, the crossings it reached form one side. Every street that leaves this side is used by exactly one route, so there are k. Closing them cuts off the harbor. So k is enough and also necessary."

#### Dry run

Example 2. Each pair shows the room from the first end to the second, and back.

| Search | Way | 1–2 | 1–3 | 1–4 | 2–3 | 3–6 | 4–5 | 4–6 | 5–6 | k |
|---|---|---|---|---|---|---|---|---|---|---|
| start | | 1/1 | 1/1 | 1/1 | 1/1 | 1/1 | 1/1 | 1/1 | 1/1 | 0 |
| 1 | 1, 4, 6 | 1/1 | 1/1 | 0/2 | 1/1 | 1/1 | 1/1 | 0/2 | 1/1 | 1 |
| 2 | 1, 3, 6 | 1/1 | 0/2 | 0/2 | 1/1 | 0/2 | 1/1 | 0/2 | 1/1 | 2 |
| 3 | none, seen are 1, 2, 3 | | | | | | | | | 2 |

Now the streets are checked: 1–2, 1–3 and 2–3 have both ends seen. 4–5, 4–6 and 5–6 have no end seen. 1–4 and 3–6 have one seen end. It prints `2`, `1 4`, `3 6`, after 3 searches instead of 14.

#### Java code

```java title="Approach 4: read the border from the last search (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n;
    static int[] head, next, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of crossing v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the crossing where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how many more routes may use entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // a two-way street: room 1 in both directions
            add(2 * s + 1, b, a);
        }
        int k = 0;
        int[] via = new int[n + 1];                         // via[v] = the entry that led to v
        boolean[] seen = new boolean[n + 1];
        while (shortest(via, seen)) {
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]]--;
                room[via[v] ^ 1]++;
            }
            k++;
        }
        // the last search failed: seen[] is the side of the bank
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int e = 2; e < 2 * m + 2; e += 2) {            // streets with one end on each side of the border
            if (seen[to[e]] != seen[to[e + 1]]) {
                out.append(to[e + 1]).append(' ').append(to[e]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Looks for a route with the fewest streets. seen[v] tells afterwards whether v was reached. */
    static boolean shortest(int[] via, boolean[] seen) {
        Arrays.fill(seen, false);
        int[] queue = new int[n];
        int size = 1;
        queue[0] = 1;
        seen[1] = true;
        for (int i = 0; i < size && !seen[n]; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (room[e] == 0 || seen[to[e]]) continue;
                seen[to[e]] = true;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        return seen[n];
    }

    static void add(int e, int from, int end) {
        to[e] = end;
        room[e] = 1;
        next[e] = head[from];
        head[from] = e;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · (n + m))** for k ≥ 1, and one search if k = 0. There are k + 1 searches, and each looks at up to 2m entries. With k at most 499 here, that is about 500 · 2,000 = 10^6 looks. For the city with k = 499, I counted 500 searches and 250,496 looks, instead of 125,245,509.

#### Space complexity

**O(n + m)**: the entry arrays have 2m + 2 places, and `via`, `seen` and `queue` about n.

#### The bridge to the next approach

> "This is more than fast enough. If the city were a hundred times larger, the k separate searches would hurt. Then I'd use the version that takes many routes per search."

### Alternative: Many routes per search (Dinic)

#### What I say out loud

> "Dinic's algorithm measures the distance of all crossings from the bank, and then takes all shortest routes at once. When its last measuring doesn't reach the harbor, the crossings with a distance are the side of the bank. So I can print the border in the same way."

#### Intuition

[[cses-download-speed|Download Speed]] explains the levels and the pointers `at` in detail. In short: a route may only go from level d to level d + 1, and dead ends are skipped for good until the next measuring.

```text
Example 2                      crossing    1   2   3   4   5   6
levels, first measuring                    0   1   1   1   2   2
both routes are found:  1, 4, 6  and  1, 3, 6
levels, second measuring                   0   1   2   -   -   -
```

Notice the second row of levels. The crossings without a level are the side of the harbor.

#### Algorithm

1. `measure`: breadth-first search that gives each crossing its level. If the harbor has no level, stop.
2. `sendAll`: take routes that go up one level per step, until there is none left. Count them.
3. Repeat. At the end, print each street with one end that has a level and one that has none.

#### Why it is correct

The last measuring is a complete search over entries with room. So "has a level" means the same as `seen` in Approach 4, and the same proof holds.

#### Dry run

Example 2.

| Step | What happens | k |
|---|---|---|
| levels 0, 1, 1, 1, 2, 2 | routes 1, 4, 6 and 1, 3, 6 | 2 |
| still the same levels | 1, 2: no entry goes up a level, dead end, the phase is over | 2 |
| levels 0, 1, 2, −, −, − | the harbor has no level: stop | 2 |

The border is again 1–4 and 3–6. It prints `2`, `1 4`, `3 6`.

#### Java code

```java title="Alternative: many routes per search (Dinic)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int n;
    static int[] head, next, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of crossing v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the crossing where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how many more routes may use entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // a two-way street: room 1 in both directions
            add(2 * s + 1, b, a);
        }
        int k = 0;
        int[] level = new int[n + 1];
        while (measure(level)) k += sendAll(level);
        // the last measuring failed: everything with a level is on the side of the bank
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int e = 2; e < 2 * m + 2; e += 2) {            // streets with one end on each side of the border
            if ((level[to[e]] == -1) != (level[to[e + 1]] == -1)) {
                out.append(to[e + 1]).append(' ').append(to[e]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** level[v] = the number of steps from 1 to v along entries with room, or -1. False if n is out of reach. */
    static boolean measure(int[] level) {
        int[] queue = new int[n];
        int size = 1;
        Arrays.fill(level, -1);
        queue[0] = 1;
        level[1] = 0;
        for (int i = 0; i < size; i++) {
            int v = queue[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (room[e] == 0 || level[to[e]] != -1) continue;
                level[to[e]] = level[v] + 1;
                queue[size++] = to[e];
            }
        }
        return level[n] != -1;
    }

    /** Sends along routes that go up one level with each step, until no such route is left. */
    static int sendAll(int[] level) {
        int sent = 0;
        int[] at = head.clone();                            // at[v] = first entry of v that may still be useful
        int[] path = new int[n];                            // the entries from 1 to v
        int size = 0, v = 1;
        while (true) {
            if (v == n) {                                   // a complete route: use it and start again at 1
                for (int i = 0; i < size; i++) {
                    room[path[i]]--;
                    room[path[i] ^ 1]++;
                }
                sent++;
                size = 0;
                v = 1;
                continue;
            }
            while (at[v] != 0 && (room[at[v]] == 0 || level[to[at[v]]] != level[v] + 1)) at[v] = next[at[v]];
            if (at[v] != 0) {                               // one level up
                path[size++] = at[v];
                v = to[at[v]];
            } else if (size == 0) {
                return sent;
            } else {                                        // dead end: go back and drop the entry that led here
                v = to[path[--size] ^ 1];
                at[v] = next[at[v]];
            }
        }
    }

    static void add(int e, int from, int end) {
        to[e] = end;
        room[e] = 1;
        next[e] = head[from];
        head[from] = e;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · √m)** when n is at most about 2m. With room for one or two routes per entry, one phase costs only O(n + m), and there are O(√m) phases. [[cses-distinct-routes|Distinct Routes]] shows why.

For the city with k = 499, I counted 6,481 looks instead of 250,496. In small cities, there is no gain: 29 looks instead of 20 for Example 2.

#### Space complexity

**O(n + m)**, as before.

## 5. Comparison table

n = number of crossings, m = number of streets, k = the answer. For the last three bounds, crossings without any street are ignored. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every set of streets | exponential in k | O(m^k · n · m) for a fixed k ≥ 1 | O(n + m) |
| 2. Every side | O(2^n · m) | O(2^n · m) | O(m) |
| 3. Test each street | O(m² · k) | O(m² · k) | O(n + m) |
| 4. Border of the last search | O(k · m) | O(k · m) | O(n + m) |
| Alternative: Dinic | O(m · √m) | O(m · √m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every set of streets | The definition as a program | Hopeless for k above 2 or 3 | To check another program |
| 2. Every side | Shows that the answer is a border | Hopeless above 25 crossings or so | To check another program, also with a large k |
| 3. Test each street | Needs only the number k, not the proof of the theorem | Repeats the whole count for each street | If you can count routes but don't remember how to read the border |
| 4. Border of the last search | One flow, then one loop over the streets | You must know why the marks form the right side | The answer in an interview |
| Alternative: Dinic | Few searches for large k | Twice as much search code | For cities with 10^5 streets |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain first that an answer is always a border (Approach 2). Then the last search is no surprise.

**Is it optimal?** The number k is, by the proof. The time O(k · m) is not the best known, but with at most about 10^6 looks there is nothing to win here. In the worst case, any correct program must read essentially all streets, so Ω(m) is a lower bound.

**When another one is better in practice:** for very large cities, the version with levels. For the special question "is there a single street whose closing is enough?", the bridges of the graph can be found in linear time without a flow. See [[cses-necessary-roads|Necessary Roads]].

**Where to stop:** after Approach 4. Use the time for the proof that the border has exactly k streets.

## 7. Interview script: code it and test it

### What I say while coding

> "Street s has the entries 2s and 2s + 1. Both get room 1, because the street works in both directions. That's the only difference to a one-way connection."

> "Each way takes exactly 1, since no entry on a shortest way needs to carry more. So I don't have to look for the smallest room."

> "`seen` is created outside the search and cleared at its beginning. After the loop, it holds the marks of the last search, the one that failed. That's what I need."

> "The search stops early only when it reaches the harbor. The failing search never stops early, so its marks are complete."

> "For the output, I compare the marks of both ends. `to[e + 1]` is the first end in the input, and `to[e]` is the second."

### Testing out loud

**A normal case, Example 2:** routes 1, 4, 6 and 1, 3, 6. Then 1, 2, 3 are seen. It prints `2`, `1 4`, `3 6`. Correct.

**Example 1:** routes 1, 4 and 1, 3, 4. Then 1, 2, 3 are seen. It prints `2`, `3 4`, `1 4`. Correct.

**The smallest city, `2 1` / `1 2`:** one route. Then only 1 is seen. It prints `1`, `1 2`. Correct.

**Streets written backwards, `3 2` / `2 1` / `3 2`:** the route 1, 2, 3 uses the odd entries. It prints `1`, `2 1`. Correct.

**No route, `5 3` / `1 2` / `2 3` / `4 5`:** the first search sees 1, 2, 3 and fails. No street leads out of this group. It prints `0`. Correct.

**A narrow place, `6 7` / `1 2` / `1 3` / `2 3` / `3 4` / `4 5` / `4 6` / `5 6`:** one route 1, 3, 4, 6. Then 1, 2, 3 are seen. It prints `1`, `3 4`. Correct, although both ends have two streets.

**A line, `4 3` / `1 2` / `2 3` / `3 4`:** one route. Then only 1 is seen. It prints `1`, `1 2`. The streets `2 3` or `3 4` would be right too.

**A direct street and other routes, `5 6` / `1 2` / `2 5` / `1 3` / `3 5` / `5 1` / `4 3`:** routes 1, 5, then 1, 3, 5, then 1, 2, 5. Then only 1 is seen. It prints `3`, `1 2`, `1 3`, `5 1`. Correct, and the direct street is among them.

**Official tests:** Approaches 1, 3, 4 and the alternative pass all 12 CSES tests stored with this site. Approach 2 passes 10. The other two have 100 crossings, which is too much for it. Since other sets are right too, my test closes the printed streets and looks for a route.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Streets, two-way, the 0 case |
| Slow ideas | 5 min | Sets of streets, then sides |
| Lower limit | 5 min | Separate routes, each needs a closed street |
| Flow with two-way streets | 7 min | Room 1 in both directions |
| Reading the border | 6 min | Marks of the last search, why exactly k |
| Code | 8 min | Entries, search, output loop |
| Test | 4 min | Example 2, no route, a line |
| Challenges and follow-ups | 6 min | Which streets are safe to print, crossings instead of streets |

**Where the time should go:** into the step from the number to the streets. Many candidates can compute k, and then print the wrong streets.

**If you get stuck:**

1. If you only see sets of streets, close a good set in a drawing, and colour what is still reachable. The border appears.
2. If you can compute k but not the streets, offer Approach 3. It is correct and easy to explain. Then ask yourself what the last search has seen.
3. If you don't remember the flow algorithm, say what you need: the largest number of routes without a common street. Develop it with a small example where the first route is a bad choice.

## 9. Interviewer challenges

### About the idea

#### Why don't you print all streets that are used up?

**What they are testing:** whether you know which used-up streets matter.

**How to reason:** take an example with a used-up street that is not on the border.

**What I say:** "In Example 2, four streets are used up at the end: 1–3, 1–4, 3–6 and 4–6. Only two of them separate the seen crossings from the rest. The street 1–3 is used up, but crossing 3 can still be reached over 2. So closing it would be a waste."

**Nuance:** in a line of streets, all of them are used up, and each one alone would be an answer. Printing all of them would still be wrong, because the number wouldn't match.

#### Is the set of streets unique? Which one do you find?

**What they are testing:** whether you see what the algorithm chooses.

**How to reason:** think of a line, where every street is a smallest border. Which side does the search from the bank give?

**What I say:** "It isn't unique in general. My search starts at the bank and stops at the first used-up streets. So I get the border closest to the bank. If I searched from the harbor instead, against the direction of the entries, I'd get the one closest to the harbor. If both are the same, there is only one smallest border."

**Nuance:** the side found from the bank is contained in the bank's side of every smallest border. That's why "closest" is meant literally, and the result doesn't depend on the order of the routes.

### About the program

#### Both entries of a street have room 1. Can a street then be used by two routes at once?

**What they are testing:** whether you understand two-way streets in a flow.

**How to reason:** ask what the entries say after one route in each direction.

**What I say:** "Only in opposite directions, and then the two uses cancel. After a route from u to v, the rooms are 0 and 2. After another one from v to u, they are 1 and 1 again, as if nobody had used the street. The two routes exchange their remaining parts at this place. So in the end, each street carries at most one route."

**Nuance:** you could also store a two-way street as two separate one-way connections, each with its own way back. That's right as well, but it needs twice as many entries.

#### What if the input order of the ends is different?

**What they are testing:** care with the two directions.

**How to reason:** find the lines of code that depend on which end comes first.

**What I say:** "The search doesn't care, because both entries have room 1. In the output I print the ends in input order. And I compare the marks with 'not equal', so it doesn't matter which end is the seen one."

**Nuance:** for one-way streets, the condition would be stricter: the start must be seen and the end not.

## 10. Follow-up questions the interviewer might ask

**"Closing a street has a cost, and the costs differ."**
Use the cost of a street as the room of both its entries, and send the smallest room of each way. The border of the last search is the cheapest set. With breadth-first search, O(n · m²) time as in [[cses-download-speed|Download Speed]], and O(n + m) space.

**"Close crossings instead of streets."**
Split each crossing except 1 and n into an "in" and an "out" part, joined by an entry with room 1. Streets get unlimited room and lead from "out" to "in". The border then consists of split crossings. If a street joins the bank and the harbor directly, there is no solution. O(k · (n + m)) time.

**"The streets are one-way."**
The partner entry gets room 0 instead of 1. Print the streets from a seen to an unseen crossing only. The time stays the same.

**"Which streets are in every smallest set?"**
Mark what can be reached from the bank, and mark from which crossings the harbor can still be reached. A used-up street belongs to every smallest border exactly if it leads from the first group to the second. Two searches after the flow, O(n + m).

**"Separate the city into any two parts, wherever they are."**
Now there is no bank and no harbor. Fix crossing 1, and compute the smallest border for every other crossing as the harbor. That is n − 1 flows. The Stoer-Wagner algorithm does it without flows in O(n · m + n² · log n) with a good heap.

**"The robber can also be stopped by a guard at a crossing. Compare the two."**
The smallest number of crossings is never larger than the smallest number of streets, if no street joins bank and harbor directly: for each closed street, block one of its ends that isn't the bank or the harbor. Compute both with the methods above.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Closing everything around the bank or the harbor.** In Example 2, both need 3 streets, and 2 are enough.
- **Stopping at the number.** The largest number of routes gives k. The streets need the marks of the last search.
- **Printing one street from each route.** A freely chosen street of a route is not enough. In Example 2, closing 1–3 and 1–4 blocks both routes, but 1, 2, 3, 6 is still open.
- **Thinking that the answer is small.** It can be 499 with these limits.

### Implementation mistakes

> [!MISTAKE] Printing all used-up streets
> For Example 2, the program then prints `2` and after that four streets: `1 3`, `1 4`, `3 6`, `4 6` (verified). Compare the marks of the two ends, not the room.

- **Treating streets as one-way.** If the second entry starts with room 0, the input `3 2` / `2 1` / `3 2` gives `0` instead of `1` (verified). Both examples from section 1 still come out right, so test with a street that is written backwards.
- **Using marks of an earlier search.** If the marks of the last *successful* search are used, Example 2 prints `2` and then the three streets `1 4`, `4 6`, `5 6` (verified). That search stopped early at the harbor.
- **Printing entries instead of streets.** Each border street has two entries. Go through the even entries only.
- **Forgetting to clear `seen`.** Then the next search finds nothing new and stops too early.

## 12. Pattern recognition

**The pattern:** minimum cut. Find the largest number of separate routes. When the search gets stuck, the reached nodes show the cheapest place to cut.

**Signals in the problem statement:**

- "The smallest number of … to remove so that A and B are separated."
- "How many failures can the network survive?"
- Each thing belongs to one of two groups, and there is a price for each pair that is split.
- The answer asks for the elements themselves, not only for their number.

**Related problems in this list:**

- [[cses-download-speed|Download Speed]]: the flow itself, with different speeds, and the proof of the theorem.
- [[cses-distinct-routes|Distinct Routes]]: the same number, but the routes are wanted instead of the cut.
- [[cses-coin-grid|Coin Grid]]: a cut hidden in rows and columns.
- [[cses-necessary-roads|Necessary Roads]]: roads whose loss alone disconnects something. No flow is needed.
- [[cses-forbidden-cities|Forbidden Cities]]: does every route between two cities pass a third one?

**Takeaway:** a stuck search is not a failure. The border of what it has seen is the answer.

## 13. 60-second revision card

**Key insight:** k routes without a common street need k closed streets. When no further route can be found, the streets that leave the reached side are exactly k.

**Invariant:** the two rooms of a street always add up to 2. They are 1/1 if it is unused, and 0/2 or 2/0 if one route uses it.

**Complexity:** O(k · (n + m)) time for k ≥ 1, O(n + m) space.

**Code skeleton:**

```java title="Police Chase with one flow"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = 0;
        int[] head = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2], room = new int[2 * m + 2];
        for (int e = 2; e < 2 * m + 2; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            for (int x = e; x <= e + 1; x++) {              // entry x leads from to[x ^ 1] to to[x]
                room[x] = 1;
                next[x] = head[to[x ^ 1]];
                head[to[x ^ 1]] = x;
            }
        }
        while (true) {
            boolean[] seen = new boolean[n + 1];
            int[] via = new int[n + 1], queue = new int[n];
            int size = 1;
            queue[0] = 1;
            seen[1] = true;
            for (int i = 0; i < size; i++) {
                for (int e = head[queue[i]]; e != 0; e = next[e]) {
                    if (room[e] == 0 || seen[to[e]]) continue;
                    seen[to[e]] = true;
                    via[to[e]] = e;
                    queue[size++] = to[e];
                }
            }
            if (!seen[n]) {                                 // seen[] is the side of the bank: print its border
                StringBuilder out = new StringBuilder().append(k).append('\n');
                for (int e = 2; e < 2 * m + 2; e += 2) {
                    if (seen[to[e]] != seen[to[e + 1]]) out.append(to[e + 1]).append(' ').append(to[e]).append('\n');
                }
                System.out.print(out);
                return;
            }
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]]--;
                room[via[v] ^ 1]++;
            }
            k++;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Room 1 in both directions.
- The marks must come from the search that failed.
- Print streets with exactly one marked end, not all used-up ones.
- k = 0 prints a single line.

**What to say in one breath:** "Each street can carry one route in either direction. I find routes with BFS and allow taking back. When the search fails after k routes, I mark what it reached and print all streets with one marked end. There are exactly k, and k separate routes prove that fewer are not enough."
