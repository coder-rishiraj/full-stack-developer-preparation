---
problemId: cses-download-speed
title: Download Speed
source: cses
sourceUrl: https://cses.fi/problemset/task/1694
difficulty: medium
patterns: [graphs, max-flow, min-cut, bfs]
relatedLessons: [a8-max-flow, a8-bfs, a8-graph-representation, a8-dijkstra, a6-dfs, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n computers and m connections. A connection `a b c` means that computer a can send data to computer b with speed at most c. It works in this one direction only.

Computer 1 is a server, and computer n belongs to Kotivalo. Data may take several ways at the same time. Print the largest total speed at which data can get from computer 1 to computer n.

**Example 1** (the CSES example)

- Input: `4 5`, then the connections `1 2 3`, `2 4 2`, `1 3 4`, `3 4 5`, `4 1 3`
- Output: `6`
- Why: speed 2 goes over computer 2, and speed 4 goes over computer 3. The connection from 4 to 1 doesn't help.

**Example 2** (an extra example)

- Input: `4 5`, then the connections `1 3 2`, `1 2 3`, `2 4 2`, `2 3 2`, `3 4 3`
- Output: `5`
- Why: speed 2 goes 1, 2, 4, speed 2 goes 1, 3, 4, and speed 1 goes 1, 2, 3, 4. More is impossible, because only 2 + 3 = 5 can leave the server.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500 and 1 ≤ m ≤ 1000.
- 1 ≤ a, b ≤ n and 1 ≤ c ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a good first problem of its kind, and the page explains everything from the beginning.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2. Send data along any route until one of its connections is full. Then look for another route. Do you always reach 5?
3. If you end with less than 5, look at your drawing. Which decision would you change, and what does the change do to each connection?
4. Look for a reason why 5 cannot be beaten in Example 2, and 6 not in Example 1.
5. Write a solution whose running time does not explode when the speeds are around 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Filling one route after the other is a good start, but an early route can stand in the way of better ones. You don't need to throw such a route away. It is enough to send a part of its data somewhere else.

> [!HINT] Hint 2: the kind of tool you need
> If speed 2 is used from a to b, you can take back up to 2 of it. For the search, that looks like an extra connection from b to a with speed 2. Add such a way back for each connection, and search routes in this changed network.

> [!HINT] Hint 3: almost the whole plan
> Store each connection as a pair: the connection with room c, and its way back with room 0. Again and again, find a route from 1 to n with the fewest steps, using only entries that have room. Take the smallest room on it. Subtract it from each entry of the route, add it to each partner, and add it to the total. Stop when no route is left.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 5, not 4, in whatever order the connections come
- [ ] `2 1` / `2 1 5` gives 0
- [ ] Two connections from 1 to 2 with speeds 3 and 2 give 5
- [ ] Three connections from 1 to 2 with speed 10^9 give 3000000000
- [ ] I can explain why no other method could find more than my program

## 3. Interview script: understand the problem (≈4 min)

**Me:** Is this one route with the best speed, or may the data be split?

**Interviewer:** What does the example tell you?

**Me:** The best single route in Example 1 is 1, 3, 4 with speed 4. The answer is 6, so data may be split over several routes at the same time.

**Interviewer:** Right.

**Me:** May a computer in the middle keep data, or send out more than it gets?

**Interviewer:** No. What comes in goes out.

**Me:** Then the data behaves like water in pipes. If a connection is used from both sides, for example 1 to 2 and 2 to 1?

**Interviewer:** Those are two separate connections, each with its own speed.

**Me:** Let me draw Example 2.

```mermaid title="Example 2: each arrow shows its largest speed"
flowchart LR
    C1["1 (server)"] -->|3| C2["2"]
    C1 -->|2| C3["3"]
    C2 -->|2| C3
    C2 -->|2| C4["4 (Kotivalo)"]
    C3 -->|3| C4
```

**Me:** The server can send out 3 + 2 = 5, and Kotivalo can receive 2 + 3 = 5. So 5 is a limit. I can reach it: 2 over computer 2, 2 over computer 3, and 1 along 1, 2, 3, 4.

**Interviewer:** What if you start with speed 2 along 1, 2, 3, 4?

**Me:** Then 1 → 2 has room for 1 more, and 3 → 4 has room for 1 more. I add 1 along 1, 2, 4 and 1 along 1, 3, 4. That makes 4, and I'm stuck. So the order matters if I never change my mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ c ≤ 10^9 | Sending in steps of 1 is too slow. The running time should not depend on the speeds. |
| 1 ≤ m ≤ 1000 | Up to 1000 connections may leave the server, so the answer can be 10^12. I need `long` for the total. |
| 1 ≤ n ≤ 500 | A search over the network takes a few thousand steps. Thousands of searches are fine. |
| 1 ≤ a, b ≤ n | Nothing forbids a = b, or connections into 1 or out of n. |
| Time limit 1 s | The input has only about 3,000 numbers. The search counts, not the reading. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Data may be split | I add up the speeds of several routes. |
| Computers in the middle store nothing | At each of them, the incoming speed equals the outgoing speed. |
| Opposite connections are independent | Each connection gets its own pair of entries. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Several connections between the same two computers add up | The statement does not exclude them, and an official test has them. |
| If n = 1, I print 0 | The server is Kotivalo's own computer. The statement doesn't say what the speed is then. My loop would never end without this case. |

### Edge cases I will keep in mind

- The only connection leads away from Kotivalo, `2 1` / `2 1 5`: 0.
- One direct connection, `2 1` / `1 2 3`: 3.
- Parallel connections, `2 2` / `1 2 3` / `1 2 2`: 5.
- Connections into 1, out of n, and from a computer to itself.
- A total that doesn't fit into `int`: three connections of 10^9.
- n = 1.

## 4. Think out loud: from first idea to best solution

> "A plan is a set of routes with an amount for each. I could try all amounts, that's exact but hopeless. Then I always take the largest amount. That's fast, but an early route can block better ones. So I need a way to change my mind. Trying again from the start is too slow. Instead, I let the search take back data that was sent before. Then the result is right, and I can prove it. What's left is the question which route to take first."

Three words for the rest of the page. The speed c is the **capacity** of a connection. The amounts that are sent at the same time form a **flow**. The question is called the **maximum flow** problem. The lesson [[a8-max-flow|Maximum flow]] has more background.

### Approach 1: Try every amount on every route (too slow)

#### What I say out loud

> "I list all routes from 1 to n that visit no computer twice. For the first route, I try each amount from 0 up to what fits. For each of them, I go on with the next route in the room that is left. The best sum is the answer."

#### Intuition

A plan for the whole network looks complicated. But it can always be taken apart into routes. Follow some of the arriving data back to the server: that is one route. Remove it, and do the same with the rest.

So it is enough to choose one number for each route. Example 2 has three routes:

```text
route A   1 -> 3 -> 4          can carry up to 2
route B   1 -> 2 -> 4          can carry up to 2
route C   1 -> 2 -> 3 -> 4     can carry up to 2

shared:   1 -> 2 is used by B and C,  3 -> 4 is used by A and C
```

Notice the shared connections. What I give to C is missing for A and for B.

#### Algorithm

1. `collect`: from computer 1, extend a route by every connection that leads to a computer not yet on it. At computer n, store the route.
2. `best(i)`: the most that the routes i, i + 1, … can carry together.
3. If no route is left, return 0.
4. Find the smallest room on route i. For each amount from 0 to this room: subtract it from the route, ask `best(i + 1)`, and add it back.
5. Return the largest amount plus rest. The answer is `best(0)`.

#### Why it is correct

**Only possible plans are counted,** because an amount never exceeds the room that is left.

**The best plan is among them.** Take a best plan, with whole numbers as amounts (Approach 3 shows that whole numbers are enough). As long as data arrives at n, follow it backwards. Every computer in the middle that sends data also receives some, so we can go on until we reach 1. If we come to a computer twice, we have found a circle. Data that runs in a circle brings nothing to n, so we remove it and try again. Otherwise we have a route without repeated computers. Subtract its smallest amount. One connection becomes empty each time, so this ends. The plan is now a list of amounts for routes, and the program tries that list.

#### Dry run

Example 2, the loop for route A in the first call. "Rest" is what `best(1)` finds for B and C.

| Amount on A | Room left on 3 → 4 | Best choice for B and C | Rest | Sum |
|---|---|---|---|---|
| 0 | 3 | B = 1, C = 2, or B = 2, C = 1 | 3 | 3 |
| 1 | 2 | B = 1, C = 2, or B = 2, C = 1 | 3 | 4 |
| 2 | 1 | B = 2, C = 1 | 3 | 5 |

There are 35 calls of `best`. The program prints `5`.

#### Java code

```java title="Approach 1: try every amount on every route (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Main {
    static int n, m;
    static int[] from, to, room;                            // connection s leads from from[s] to to[s]
    static boolean[] onRoute;
    static int[] path;
    static final List<int[]> ROUTES = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        m = read(in);
        from = new int[m + 1];
        to = new int[m + 1];
        room = new int[m + 1];
        for (int s = 1; s <= m; s++) {
            from[s] = read(in);
            to[s] = read(in);
            room[s] = read(in);
        }
        onRoute = new boolean[n + 1];
        path = new int[n];
        ROUTES.clear();
        if (n > 1) collect(1, 0);
        System.out.println(best(0));
    }

    /** Stores every route from v to computer n that visits no computer twice. path[0..length-1] leads to v. */
    static void collect(int v, int length) {
        if (v == n) {
            ROUTES.add(Arrays.copyOf(path, length));
            return;
        }
        onRoute[v] = true;
        for (int s = 1; s <= m; s++) {
            if (from[s] != v || onRoute[to[s]]) continue;
            path[length] = s;
            collect(to[s], length + 1);
        }
        onRoute[v] = false;
    }

    /** The most that the routes i, i + 1, ... can carry in the room that is left. */
    static long best(int i) {
        if (i == ROUTES.size()) return 0;
        int[] route = ROUTES.get(i);
        int free = Integer.MAX_VALUE;
        for (int s : route) free = Math.min(free, room[s]);
        long most = 0;
        for (int amount = 0; amount <= free; amount++) {
            for (int s : route) room[s] -= amount;          // send this amount along route i
            most = Math.max(most, amount + best(i + 1));
            for (int s : route) room[s] += amount;          // take it back
        }
        return most;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential.** With R routes and a largest speed of C, there can be up to (C + 1)^R lists of amounts. R itself can grow exponentially with n.

I counted the calls for Example 2, and then for the same network with larger speeds: 35 calls, 7,799 calls with all speeds times 10, and 6,469,454 calls with all speeds times 100. These are only three routes.

#### Space complexity

**O(R · n)** for the stored routes, and O(n + R) for the call stack. R can be exponential.

#### The bridge to the next approach

> "Most of the work goes into amounts that are smaller than necessary. Why should I send only 1 along a route when 2 fit? If I always send as much as possible, each route is decided at once. And I don't need a list of all routes: I look for any route that still has room."

### Approach 2: Fill one route after the other (fast, but can be too small)

#### What I say out loud

> "I look for a route from 1 to n where every connection has room. The narrowest connection decides how much I can send. I send that much, and repeat until there's no route with room. I'm not sure yet that this is the best plan. I'll test it on Example 2."

#### Intuition

This is a **greedy** method: take the best for now, and never look back. Each round fills at least one connection completely, so there are at most m rounds.

But an early route can take something that a later route needed more. This is what the code does with Example 2:

```text
                      1->2   1->3   2->3   2->4   3->4
room at the start       3      2      2      2      3
send 2 on 1 2 3 4       1      2      0      2      1
send 1 on 1 2 4         0      2      0      1      1
send 1 on 1 3 4         0      1      0      1      0
```

Notice the last line. 1 → 3 has room, and 2 → 4 has room. But data at 3 can't get out any more, and no data can get to 2. The result is 4 instead of 5.

What went wrong? The first route sent 2 from computer 2 to computer 3. One of these should have gone from 2 to 4.

#### Algorithm

1. Store for each computer the list of connections that leave it. `head[v]` is the first one, and `next[e]` is the one after e. The value 0 ends a list. New connections are put in front.
2. Search a route from 1 to n over connections with room. `via[v]` remembers the connection that led to v.
3. Walk back from n to 1 along `via` and find the smallest room on the route.
4. Subtract this amount from every connection on the route, and add it to the total.
5. Repeat until the search does not reach n.

The search goes deeper as long as it can, and one step back at a dead end. This is **depth-first search** ([[a6-dfs|DFS]]). It uses its own stack, `path`, instead of recursion. `at[v]` remembers which connection of v is tried next.

#### Why it is correct

It isn't. What it prints is always possible, because it never uses more than the room. So the result is never too large. And if any data can get to n, the first round finds a route, so the result isn't 0. But it can be too small, as Example 2 shows.

I keep this rung because the next one repairs it with a small change.

#### Dry run

Example 2.

| Round | Route found | Smallest room | Total |
|---|---|---|---|
| 1 | 1, 2, 3, 4 | min(3, 2, 3) = 2 | 2 |
| 2 | 1, 2, 4 | min(1, 2) = 1 | 3 |
| 3 | 1, 3, 4 | min(2, 1) = 1 | 4 |
| 4 | none: 3 is reached, but 3 → 4 is full | | stop |

It prints `4`. The right answer is 5.

#### Java code

```java title="Approach 2: fill routes and never take back (can be too small)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] head, next, from, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first connection that leaves v, 0 = none
        next = new int[m + 1];                              // next[e] = the connection after e in the same list
        from = new int[m + 1];
        to = new int[m + 1];
        room = new int[m + 1];                              // room[e] = how much can still be sent along e
        for (int e = 1; e <= m; e++) {
            from[e] = read(in);
            to[e] = read(in);
            room[e] = read(in);
            next[e] = head[from[e]];
            head[from[e]] = e;
        }
        System.out.println(n == 1 ? 0 : fillRoutes());
    }

    /** Fills one route after the other. Nothing is ever taken back, so the result can be too small. */
    static long fillRoutes() {
        long total = 0;
        int[] via = new int[n + 1];
        while (search(via)) {
            int amount = Integer.MAX_VALUE;
            for (int v = n; v != 1; v = from[via[v]]) amount = Math.min(amount, room[via[v]]);
            for (int v = n; v != 1; v = from[via[v]]) room[via[v]] -= amount;
            total += amount;
        }
        return total;
    }

    /** Looks for a route from 1 to n, always going deeper first. via[v] = the entry that led to v. */
    static boolean search(int[] via) {
        boolean[] seen = new boolean[n + 1];
        int[] at = head.clone();                            // at[v] = the entry that v tries next
        int[] path = new int[n];
        int size = 1;
        path[0] = 1;
        seen[1] = true;
        while (size > 0) {
            int v = path[size - 1], e = at[v];
            if (v == n) return true;
            if (e == 0) {                                   // dead end: one step back
                size--;
                continue;
            }
            at[v] = next[e];
            if (room[e] > 0 && !seen[to[e]]) {
                seen[to[e]] = true;
                via[to[e]] = e;
                path[size++] = to[e];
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

**O(m · (n + m)).** Each round makes at least one connection full, and full connections stay full. So there are at most m rounds with a route, and one without. A search looks at each computer and each connection at most once.

#### Space complexity

**O(n + m)** for the lists, plus O(n) for each search.

#### The bridge to the next approach

> "It's fast but wrong. I could try all orders of routes, but then I'm back at something exponential. Let me look at the stuck state instead. I'd like to add 1 along 1 → 3. At computer 3, this extra data can't go to 4. But 3 already receives 2 from computer 2. If 2 sends 1 less to 3, then 3 is balanced again. And 2 now has 1 left over, which it can send to 4. So the change is a chain: more on 1 → 3, less on 2 → 3, more on 2 → 4. If I read 'less on 2 → 3' as a step from 3 to 2, it's a normal route: 1, 3, 2, 4. My search can find it, if I give it this step."

### Approach 3: Let the search take data back

#### What I say out loud

> "For each connection from a to b, I store a second entry from b to a, the way back. Its room is the amount that is being sent at the moment, because that's what I can take back. At the start, it is 0. If I send an amount along an entry, its room goes down, and the room of its partner goes up. Everything else stays as in Approach 2."

#### Intuition

The room of all entries together is called the **residual network**: what can still be changed. A route in it is an **augmenting path**. Repeating "find such a route, send the smallest room along it" is the **Ford-Fulkerson method**.

Here is Example 2 at the point where Approach 2 was stuck. Entries without room are left out.

```mermaid title="Example 2 after 4 units: the entries that have room"
flowchart LR
    C1["1"] -->|"1 more"| C3["3"]
    C3 -->|"take back up to 2"| C2["2"]
    C2 -->|"1 more"| C4["4"]
    C2 -->|"take back up to 3"| C1
    C3 -->|"take back up to 1"| C1
    C4 -->|"take back up to 1"| C2
    C4 -->|"take back up to 3"| C3
```

Notice the route 1, 3, 2, 4. Its middle step is a way back. After sending 1 along it, 2 → 3 carries only 1, and 2 → 4 carries 2.

**How the network is stored.** Connection number s gets two entries: 2s for the connection, and 2s + 1 for its way back. The partner of entry e is `e ^ 1`. The sign `^` flips the last binary digit here, so 6 becomes 7, and 7 becomes 6. `to[e]` is where e leads. So `to[e ^ 1]` is where e comes from.

```text
Example 2, the list of computer 2 (new entries are put in front)

head[2] = 8 --next--> 6 --next--> 5 --next--> 0
leads to  3           4           1
room      2           2           0
          2 -> 3      2 -> 4      way back of 1 -> 2
```

Notice entry 5. It belongs to connection 2, `1 2 3`, whose first entry is 4. When data is sent along 4, entry 5 gets room.

The two rooms of a pair always add up to c. So both fit into `int`.

#### Algorithm

1. For each connection: add entry 2s with room c, and entry 2s + 1 with room 0.
2. Search a route from 1 to n over entries with room, by depth-first search.
3. Find the smallest room on the route.
4. For each entry on the route: subtract the amount from its room, and add it to the room of its partner.
5. Add the amount to the total. Repeat until there is no route.

#### Why it is correct

**The plan stays possible.** An entry never gets negative room. Each computer on the route gets the same change on both sides. Say the route enters v by a normal entry: v receives more. If it leaves by a normal entry, v sends more. If it leaves by a way back, v receives less from somewhere else. In both cases, incoming and outgoing speed stay equal.

**Whole numbers stay whole numbers,** because the smallest of several whole numbers is subtracted. So the total grows by at least 1 in each round, and the program ends.

**When it ends, the total is the maximum.** This is the main point. Split the computers into two sides: S with computer 1, and T with computer n. This is called a **cut**. Its size is the sum of the speeds of all connections that lead from S to T. Connections from T to S don't count.

```text
Example 2: all four cuts

S            connections from S to T         size
{1}          1->2 (3), 1->3 (2)                5
{1, 2}       1->3 (2), 2->3 (2), 2->4 (2)      6
{1, 3}       1->2 (3), 3->4 (3)                6
{1, 2, 3}    2->4 (2), 3->4 (3)                5
```

Notice the third line. 2 → 3 leads from T to S there, so it isn't counted.

1. *No plan can beat any cut.* All data starts in S and ends in T, so it must cross the cut. What crosses is limited by the size of the cut.
2. *Our plan reaches one cut exactly.* When the search fails, let S be all computers it has reached. Computer n is not among them. Take a connection from S to T: it must be full, or the search would have crossed it. Take a connection from T to S: it carries nothing, or its way back would have room, and the search would have crossed that. So everything that crosses from S to T is the full size of the cut, and nothing comes back. Our total equals the size of this cut.

So our total cannot be beaten. At the same time, no cut is smaller than this one, because of point 1. This is the **max-flow min-cut theorem**: the largest flow equals the smallest cut.

In Example 2, the last search reaches only computer 1. So S = {1}, with size 5.

#### Dry run

Example 2. The table shows the room of each connection, and after the slash the room of its way back.

| Round | Route | Amount | 1→2 | 1→3 | 2→3 | 2→4 | 3→4 | Total |
|---|---|---|---|---|---|---|---|---|
| start | | | 3/0 | 2/0 | 2/0 | 2/0 | 3/0 | 0 |
| 1 | 1, 2, 3, 4 | 2 | 1/2 | 2/0 | 0/2 | 2/0 | 1/2 | 2 |
| 2 | 1, 2, 4 | 1 | 0/3 | 2/0 | 0/2 | 1/1 | 1/2 | 3 |
| 3 | 1, 3, 4 | 1 | 0/3 | 1/1 | 0/2 | 1/1 | 0/3 | 4 |
| 4 | 1, 3, back to 2, 4 | 1 | 0/3 | 0/2 | 1/1 | 0/2 | 0/3 | 5 |
| 5 | none, 1 has no entry with room | | | | | | | stop |

The first three rounds are the same as in Approach 2. Round 4 uses the way back, and the room of 2 → 3 grows from 0 to 1. It prints `5`.

#### Java code

```java title="Approach 3: let the search take data back"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] head, next, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of computer v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the computer where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how much can still be sent along entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in), c = read(in);
            add(2 * s, a, b, c);                            // the connection
            add(2 * s + 1, b, a, 0);                        // its way back: nothing to take back yet
        }
        if (n == 1) {                                       // the server is Kotivalo's own computer
            System.out.println(0);
            return;
        }

        long total = 0;
        int[] via = new int[n + 1];                         // via[v] = the entry that led to v
        while (search(via)) {
            int amount = Integer.MAX_VALUE;                 // the narrowest place of the route
            for (int v = n; v != 1; v = to[via[v] ^ 1]) amount = Math.min(amount, room[via[v]]);
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]] -= amount;
                room[via[v] ^ 1] += amount;                 // this much can be taken back later
            }
            total += amount;
        }
        System.out.println(total);
    }

    /** Looks for a route from 1 to n, always going deeper first. via[v] = the entry that led to v. */
    static boolean search(int[] via) {
        boolean[] seen = new boolean[n + 1];
        int[] at = head.clone();                            // at[v] = the entry that v tries next
        int[] path = new int[n];
        int size = 1;
        path[0] = 1;
        seen[1] = true;
        while (size > 0) {
            int v = path[size - 1], e = at[v];
            if (v == n) return true;
            if (e == 0) {                                   // dead end: one step back
                size--;
                continue;
            }
            at[v] = next[e];
            if (room[e] > 0 && !seen[to[e]]) {
                seen[to[e]] = true;
                via[to[e]] = e;
                path[size++] = to[e];
            }
        }
        return false;
    }

    static void add(int e, int from, int end, int free) {
        to[e] = end;
        room[e] = free;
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

**O(m · F)**, where F is the answer (for a connected network, so that n is at most about m). Each round takes O(n + m) and adds at least 1 to the total. F can be 10^12, so this promise is worthless here.

Does it get that bad? It depends on which routes are found. Take this network, and suppose the search takes the routes over the middle in turns:

```text
speed 10^9:   1 -> 2,  1 -> 3,  2 -> 4,  3 -> 4
speed 1:      2 -> 3

round 1   1, 2, 3, 4            sends 1
round 2   1, 3, back to 2, 4    sends 1
round 3   1, 2, 3, 4            sends 1
...                             2,000,000,000 rounds
```

Notice that each round fills only the middle entry, and the next round empties it again. The code above is lucky here: it always tries the entries in the same order, and needs 2 rounds. But I can't rely on luck. A random network with n = 150, m = 1000 and speeds up to 10^9 took 5,161 rounds. And one of my test networks with only 16 computers and 48 connections took 2,226.

#### Space complexity

**O(n + m)**: 2m + 2 places in each of the entry arrays, and O(n) for a search.

#### The bridge to the next approach

> "The result is right now, whichever routes I take. Only the number of rounds depends on them. The bad example takes the long route with three steps, although there are routes with two steps. A long route has more places where it can be narrow, and more steps that another route takes back later. So let me always take a route with the fewest steps. A search that goes level by level finds it, and costs the same."

### Approach 4: Shortest routes first (recommended)

#### What I say out loud

> "I replace the depth-first search by a breadth-first search. The first time it reaches n, it has a route with the fewest steps. The rest of the program stays the same. This is the Edmonds-Karp algorithm, and its number of rounds doesn't depend on the speeds at all."

#### Intuition

**Breadth-first search** ([[a8-bfs|BFS]]) uses a queue. It first visits everything one step away from computer 1, then everything two steps away, and so on.

```text
Example 2

round 1:  distances  1:0   2:1   3:1   4:2      route 1, 2, 4      send 2
round 2:  distances  1:0   2:1   3:1   4:2      route 1, 3, 4      send 2
round 3:  distances  1:0   2:1   3:2   4:3      route 1, 2, 3, 4   send 1
round 4:  1 has no entry with room: stop                           total 5
```

Notice the distance of computer 4: 2, 2, 3. It never gets smaller. This is the key to the running time.

#### Algorithm

1. Store the entries in pairs as before.
2. Breadth-first search from 1 over entries with room. Stop as soon as n is found.
3. Walk back along `via`, find the smallest room, and change the rooms of the entries and their partners.
4. Repeat until n is not reached. Print the total.

#### Why it is correct

The proof in Approach 3 works for any order of routes. When the search fails, the computers it reached form a cut with the size of our total.

**Why there are few rounds.** Two facts are needed.

1. *No computer ever gets closer to 1.* A round sends data along a shortest route. New room appears only on the partners of its entries. Such a partner leads from a computer at distance d + 1 back to one at distance d. An arrow that leads backwards can't create a shortcut.
2. *An entry can be the narrowest one only every now and then.* Suppose entry e from u to v is filled completely in some round. Then v was one step further away than u. Before e can be used again, a later route must go from v to u and give the room back. In that round, u is one step further away than v. As v has not come closer, the distance of u has grown by at least 2.

A distance is smaller than n. So each entry is filled completely at most about n/2 times. There are 2m entries, and each round fills at least one. That gives at most about n · m rounds.

**The 20-second version to say to the interviewer:**

> "Each connection gets a way back, whose room is what I've already sent. So a later route can correct an earlier one. When no route is left, the computers I still reach form one side of a cut. All connections out of it are full, and nothing comes in. So the total equals the size of this cut, and no plan can send more than a cut allows. I use BFS so that the number of rounds doesn't depend on the speeds."

#### Dry run

Example 2, with the same notation as before.

| Round | Queue | Route | Amount | 1→2 | 1→3 | 2→3 | 2→4 | 3→4 | Total |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 1, 2, 3, 4 | 1, 2, 4 | 2 | 1/2 | 2/0 | 2/0 | 0/2 | 3/0 | 2 |
| 2 | 1, 2, 3, 4 | 1, 3, 4 | 2 | 1/2 | 0/2 | 2/0 | 0/2 | 1/2 | 4 |
| 3 | 1, 2, 3, 4 | 1, 2, 3, 4 | 1 | 0/3 | 0/2 | 1/1 | 0/2 | 0/3 | 5 |
| 4 | 1 | none | | | | | | | stop |

It prints `5`. No way back was needed this time. That is good luck of this example, not a rule.

#### Java code

```java title="Approach 4: shortest routes first (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] head, next, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of computer v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the computer where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how much can still be sent along entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in), c = read(in);
            add(2 * s, a, b, c);                            // the connection
            add(2 * s + 1, b, a, 0);                        // its way back: nothing to take back yet
        }
        if (n == 1) {                                       // the server is Kotivalo's own computer
            System.out.println(0);
            return;
        }

        long total = 0;
        int[] via = new int[n + 1];                         // via[v] = the entry that led to v
        while (shortest(via)) {
            int amount = Integer.MAX_VALUE;                 // the narrowest place of the route
            for (int v = n; v != 1; v = to[via[v] ^ 1]) amount = Math.min(amount, room[via[v]]);
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]] -= amount;
                room[via[v] ^ 1] += amount;                 // this much can be taken back later
            }
            total += amount;
        }
        System.out.println(total);
    }

    /** Looks for a route with the fewest steps from 1 to n. */
    static boolean shortest(int[] via) {
        boolean[] seen = new boolean[n + 1];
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

    static void add(int e, int from, int end, int free) {
        to[e] = end;
        room[e] = free;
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

**O(n · m²)** for a connected network: at most about n · m rounds, and O(n + m) for each search. With n = 500 and m = 1000, that is up to 500,000 rounds with up to 2,000 looks each: 10^9 steps. So the bound alone does not promise one second.

Real networks stay far below it. I counted the rounds and how many entries the searches look at:

| Network | Rounds, Approach 3 | Rounds, Approach 4 | Entries looked at, Approach 4 |
|---|---|---|---|
| random, n = 150, m = 1000 | 5,161 | 13 | 12,151 |
| 16 computers, 48 connections | 2,226 | 10 | 595 |
| built to need many rounds, n = 322, m = 995 | 1 | 626 | 892,124 |

The last one was the worst that I found. At a rough 10^8 simple steps per second, 892,124 looks are no problem.

#### Space complexity

**O(n + m)**: four entry arrays, and `seen`, `via` and `queue` with about n places.

#### The bridge to the next approach

> "This is good enough for the limits here. But look at the first two rounds of Example 2. The distances were the same, and I searched the whole network twice. Each search gives me one route and then forgets everything. I could keep the distances and take all routes of this length before I search again. And if some computer turns out to be a dead end, I should remember that too."

### Approach 5: Many routes per search (Dinic)

#### What I say out loud

> "One breadth-first search gives each computer a level, its distance from 1. Then I only take steps that go up exactly one level. I send along such routes until there are none left, and I never look twice at an entry that has turned out to be useless. Then I compute new levels. This is Dinic's algorithm."

#### Intuition

```mermaid title="Example 2: the levels in the first search"
flowchart LR
    subgraph L0["level 0"]
        C1["1"]
    end
    subgraph L1["level 1"]
        C2["2"]
        C3["3"]
    end
    subgraph L2["level 2"]
        C4["4"]
    end
    C1 -->|3| C2
    C1 -->|2| C3
    C2 -->|2| C4
    C3 -->|3| C4
    C2 -.->|"not used: same level"| C3
```

Notice the dotted arrow. 2 → 3 stays on level 1, so it can't be a part of a shortest route now. After this phase, 2 → 4 and 1 → 3 are full. In the next search, computer 3 is on level 2, and then the arrow counts.

One group of rounds with the same levels is called a **phase**. All routes of a phase have the same length. After a phase, no route of this length is left. So the distance of n grows with each phase, and there are fewer than n phases.

`at[v]` is the first entry of v that may still be useful in this phase. It only moves forward. An entry is skipped for good if it has no room, if it doesn't go up one level, or if it led to a dead end.

#### Algorithm

1. `measure`: breadth-first search from 1 over entries with room. It stores the levels. If n has no level, stop.
2. `sendAll`: stand at v = 1 with an empty path.
3. If v is n, send the smallest room along the path, and go back to 1.
4. Otherwise move `at[v]` forward to the next entry with room that goes up one level. If there is one, step along it.
5. If there is none, v is a dead end. Go one step back and skip the entry that led to v. If v is 1, the phase is over.
6. Repeat from step 1.

#### Why it is correct

Each route in `sendAll` is a route in the residual network, so the plan stays possible, as in Approach 3. The program ends only if `measure` doesn't reach n, and then the cut argument holds.

**Skipping for good is allowed.** Within a phase, new room appears only on partners, and those go one level down. So no entry that goes up a level gets new room, and a dead end stays a dead end until the next phase.

#### Dry run

Example 2.

| Phase | Levels of 1, 2, 3, 4 | What happens | Total |
|---|---|---|---|
| 1 | 0, 1, 1, 2 | 1, 2, 4: send 2 | 2 |
| 1 | | 1, 2: 2 → 4 is full, 2 → 3 stays on the level: dead end, back to 1 | 2 |
| 1 | | 1, 3, 4: send 2 | 4 |
| 1 | | 1 → 3 is full, 1 has no other entry: the phase ends | 4 |
| 2 | 0, 1, 2, 3 | 1, 2, 3, 4: send 1 | 5 |
| 2 | | 1 → 2 is full: the phase ends | 5 |
| 3 | n is not reached | stop | 5 |

Two phases replace three rounds. It prints `5`.

#### Java code

```java title="Approach 5: many routes per search (Dinic)"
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
        head = new int[n + 1];                              // head[v] = first entry in the list of computer v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the computer where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how much can still be sent along entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in), c = read(in);
            add(2 * s, a, b, c);                            // the connection
            add(2 * s + 1, b, a, 0);                        // its way back: nothing to take back yet
        }
        if (n == 1) {                                       // the server is Kotivalo's own computer
            System.out.println(0);
            return;
        }

        long total = 0;
        int[] level = new int[n + 1];
        while (measure(level)) total += sendAll(level);
        System.out.println(total);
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
    static long sendAll(int[] level) {
        long sent = 0;
        int[] at = head.clone();                            // at[v] = first entry of v that may still be useful
        int[] path = new int[n];                            // the entries from 1 to v
        int size = 0, v = 1;
        while (true) {
            if (v == n) {                                   // a complete route: fill it and start again at 1
                int amount = Integer.MAX_VALUE;
                for (int i = 0; i < size; i++) amount = Math.min(amount, room[path[i]]);
                for (int i = 0; i < size; i++) {
                    room[path[i]] -= amount;
                    room[path[i] ^ 1] += amount;
                }
                sent += amount;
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

    static void add(int e, int from, int end, int free) {
        to[e] = end;
        room[e] = free;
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

**O(n² · m).** There are fewer than n phases. In a phase, each route fills at least one entry that goes up a level, so there are at most m routes with O(n) steps each. (Of the two entries of a pair, at most one goes up a level.) Moving the pointers `at` costs O(m) more.

For the limits here, n² · m is 2.5 · 10^8, half as much as n · m². Both are rough upper bounds that leave out constant factors. The counted numbers show the difference better. For the network that needed 626 rounds and 892,124 looks in Approach 4, this program needs 2 phases and 4,598 looks.

#### Space complexity

**O(n + m)**, as before: `level`, `at` and `path` have about n places.

#### The bridge to the next approach

> "Both good solutions use the number of steps to choose a route. There is another natural choice: take wide routes first. It isn't an improvement of Dinic's algorithm, but it's a small change to Approach 4, and its bound is interesting for these limits."

### Alternative: Wide routes first (capacity scaling)

#### What I say out loud

> "I only allow entries with room for at least 2^29. When no such route is left, I halve the limit, and so on down to 1. So large amounts are sent first, and the narrow connections can't cause many tiny rounds."

#### Intuition

The unlucky network of Approach 3 had one narrow connection in the middle, with speed 1. With a limit of 2^29, the search doesn't even see it.

```text
limit 536,870,912    1, 3, 4  sends 10^9     1, 2, 4  sends 10^9
limit 268,435,456    no route
...
limit 1              no route                total 2,000,000,000
```

Notice that 2 → 3 is never used here. It becomes visible only at limit 1, when everything important is done.

#### Algorithm

1. Start with `least` = 2^29, the largest power of two that is not above 10^9.
2. While there is a route on which every entry has room for `least` or more, send the smallest room along it.
3. Halve `least`. Repeat until it was 1.

#### Why it is correct

In the last stage, `least` is 1, so every entry with room is allowed. This stage ends only when there is no route in the whole residual network. Then the cut argument of Approach 3 holds. The earlier stages only send possible amounts.

#### Dry run

Example 2. For all limits from 2^29 down to 4, there is no route, because the largest speed is 3.

| Limit | Route | Amount | Total |
|---|---|---|---|
| 2 | 1, 2, 4 | 2 | 2 |
| 2 | 1, 3, 4 | 2 | 4 |
| 1 | 1, 2, 3, 4 | 1 | 5 |

At limit 2, the route 1, 2, 3, 4 is not allowed after round 1, because 1 → 2 has only room for 1. It prints `5`.

#### Java code

```java title="Alternative: wide routes first (capacity scaling)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] head, next, to, room;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        head = new int[n + 1];                              // head[v] = first entry in the list of computer v, 0 = none
        next = new int[2 * m + 2];                          // next[e] = the entry after e in the same list
        to = new int[2 * m + 2];                            // to[e] = the computer where entry e leads
        room = new int[2 * m + 2];                          // room[e] = how much can still be sent along entry e
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in), c = read(in);
            add(2 * s, a, b, c);                            // the connection
            add(2 * s + 1, b, a, 0);                        // its way back: nothing to take back yet
        }
        if (n == 1) {                                       // the server is Kotivalo's own computer
            System.out.println(0);
            return;
        }

        long total = 0;
        int[] via = new int[n + 1];                         // via[v] = the entry that led to v
        for (int least = 1 << 29; least >= 1; least /= 2) { // only routes that can carry at least this much
            while (search(via, least)) {
                int amount = Integer.MAX_VALUE;             // the narrowest place of the route
                for (int v = n; v != 1; v = to[via[v] ^ 1]) amount = Math.min(amount, room[via[v]]);
                for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                    room[via[v]] -= amount;
                    room[via[v] ^ 1] += amount;             // this much can be taken back later
                }
                total += amount;
            }
        }
        System.out.println(total);
    }

    /** Looks for a route from 1 to n on which every entry has room for `least` or more. */
    static boolean search(int[] via, int least) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 1;
        queue[0] = 1;
        seen[1] = true;
        for (int i = 0; i < size && !seen[n]; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (room[e] < least || seen[to[e]]) continue;
                seen[to[e]] = true;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        return seen[n];
    }

    static void add(int e, int from, int end, int free) {
        to[e] = end;
        room[e] = free;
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

**O(m² · log C)**, where C is the largest speed. When the stage with limit L begins, there is no route left for the limit 2L. The computers that are still reached with 2L form a cut, and on each connection across it, less than 2L can still be sent. So less than m · 2L is missing. Each route of this stage sends at least L, so there are fewer than 2m routes. There are 30 stages.

That is at most 30 · 2,000 routes with about 2,000 looks each: 1.2 · 10^8 as an upper bound. For these limits, it is the best guarantee on this page. In the counted networks, the program looked at 114,920 entries or fewer, except for one with 121,919.

#### Space complexity

**O(n + m)**, the same arrays as in Approach 4.

## 5. Comparison table

n = number of computers, m = number of connections, C = largest speed, F = the answer, R = number of routes without a repeated computer. For the bounds, computers that no connection touches are ignored, so that n is at most 2m. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every amount on every route | exponential | O((C + 1)^R · n), and more to list the routes | O(R · n) |
| 2. Fill routes, never take back | up to O(m²) | O(m²), but the result can be too small | O(n + m) |
| 3. Take data back, any route | depends on the routes found | O(m · F) | O(n + m) |
| 4. Shortest routes first | far below the bound in my counts | O(n · m²) | O(n + m) |
| 5. Many routes per search | far below the bound in my counts | O(n² · m) | O(n + m) |
| Alternative: wide routes first | far below the bound in my counts | O(m² · log C) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every amount on every route | The definition as a program | Hopeless beyond toy inputs | To check another program on tiny networks |
| 2. Fill routes, never take back | Short and fast | Wrong for Example 2 | Never as an answer; as the step that leads to Approach 3 |
| 3. Take data back, any route | The whole idea in its simplest form | The number of rounds can depend on the speeds | If the answer is known to be small, as in matching problems |
| 4. Shortest routes first | One loop, one BFS, no dependence on the speeds | A full search for each route | The answer in an interview |
| 5. Many routes per search | Few searches, best for large networks | More code: levels, pointers, dead ends | If n and m are larger, or if the interviewer asks for more speed |
| Alternative: wide routes first | A small change to Approach 4 with a good guarantee | Needs whole numbers; no gain if all speeds are 1 | Huge speeds in a small network |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. First show with Example 2 why routes must be corrected, then add the ways back. The proof with the cut is worth more than a faster search.

**Is it optimal?** The result is, the running time isn't. Approach 5 needs fewer searches, and there are newer algorithms with better bounds. For 1000 connections, none of this matters: my worst network needed fewer than 10^6 looks. In the worst case, any correct program has to read essentially all connections, so Ω(m) is a lower bound.

**When another one is better in practice:** for ten thousand connections or more, I'd write Approach 5. For all speeds equal to 1, Approach 5 has an even better bound, see [[cses-distinct-routes|Distinct Routes]].

**Where to stop:** after Approach 4, with a sentence about Dinic's algorithm. Write it only if you are asked to.

## 7. Interview script: code it and test it

### What I say while coding

> "Entry 2s is the connection, and 2s + 1 is its way back. So I find the partner with `e ^ 1`. The first number is 2, because 0 marks the end of a list, and the pairs must start with an even number."

> "The way back starts with room 0. The connection works in one direction only."

> "If n is 1, I print 0 right away. Otherwise the search would find n at once, with an empty route, and the loop would never end."

> "BFS stores in `via` the entry that led to each computer. From n, I walk back with `to[e ^ 1]`. I walk twice: first to find the smallest room, then to change the rooms."

> "The total is a `long`. The room of one entry is at most c, so `int` is enough there."

### Testing out loud

**A normal case, Example 2:** routes 1, 2, 4 with 2, then 1, 3, 4 with 2, then 1, 2, 3, 4 with 1. The fourth search has nowhere to go from 1. It prints `5`. Correct.

**Example 1:** 1, 3, 4 with 4, then 1, 2, 4 with 2. Then 1 → 2 has room for 1, but 2 → 4 is full, and the search ends at 2. It prints `6`. Correct.

**A connection away from Kotivalo, `2 1` / `2 1 5`:** the only entry in the list of 1 is a way back with room 0. No route. It prints `0`. Correct.

**One direct connection, `2 1` / `1 2 3`:** one route with 3. It prints `3`. Correct.

**Parallel connections, `2 2` / `1 2 3` / `1 2 2`:** the second connection comes first in the list. It sends 2, then the other one sends 3. It prints `5`. Correct.

**Connections into 1, out of n, and to itself, `3 5` / `2 1 4` / `1 2 3` / `2 3 2` / `3 2 5` / `2 2 1`:** one route 1, 2, 3 with 2. The search never enters 1 or 2 a second time, so the other connections do nothing. It prints `2`. Correct.

**A large total, `2 3` and three times `1 2 1000000000`:** three routes with 10^9 each. It prints `3000000000`. Correct.

**n = 1, `1 1` / `1 1 5`:** it prints `0`, by my assumption.

**Official tests:** all six programs pass the 12 CSES tests stored with this site. That includes Approach 2, although it is wrong! These tests are the small ones of 70. My own tests compare with the cheapest cut on thousands of small random networks, and there Approach 2 does fail.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Splitting is allowed, one direction, `long` |
| Greedy routes | 6 min | Example 2, where it gets stuck at 4 |
| Taking back | 8 min | The step from 3 to 2, pairs of entries |
| The proof | 6 min | Cuts: a limit for all plans, and reached by ours |
| Code | 10 min | Lists, BFS, two walks back |
| Test | 4 min | Example 2, no route, parallel connections |
| Challenges and follow-ups | 7 min | Number of rounds, which connections limit the speed |

**Where the time should go:** into the way back. If you can explain on the drawing what a step from 3 to 2 means for each computer, the code and the proof follow.

**If you get stuck:**

1. If greedy fails and you don't know how to go on, draw the stuck state and the best plan next to each other. Mark the connections with a difference. They form a route.
2. If you forget how to prove the result, ask: what could stop me from sending more? Draw a line around the computers that you can still reach.
3. If the time is short, write Approach 3 with any search. It gives right results. Then say why the order of routes matters.

## 9. Interviewer challenges

### About the idea

#### What does a step along a way back mean in the real network? No data travels from 3 to 2.

**What they are testing:** whether you understand the central trick or have learned it by heart.

**How to reason:** look at one computer at a time, and check that incoming and outgoing speed stay equal.

**What I say:** "It means that 2 sends less to 3. In Example 2, computer 3 gets 1 more from the server and 1 less from computer 2, so nothing changes in what it sends out. Computer 2 has 1 more to give away, and sends it to 4. The final plan has only real connections with amounts between 0 and c."

**Nuance:** if both 2 → 3 and 3 → 2 exist as real connections, the search may use the real one instead. Then data runs in a circle between 2 and 3. That is useless but harmless for the total.

#### How do you know that nobody can find a better plan?

**What they are testing:** the proof of optimality.

**How to reason:** find an upper limit that holds for every plan, and show that yours reaches it.

**What I say:** "I take the computers that my last search reaches. All connections that leave this group are full, and nothing comes back in. Every plan has to bring its data out of this group, over the same connections. So no plan can carry more than mine does."

**Nuance:** this also gives the answer to "which connections are to blame". [[cses-police-chase|Police Chase]] asks exactly that.

### About the running time

#### Why does it matter whether you use a stack or a queue?

**What they are testing:** whether you can separate correctness from the running time.

**How to reason:** both find a route if there is one. What differs is the number of rounds.

**What I say:** "The result is the same. But with depth-first search, I can only prove that each round adds at least 1, and the total can be 10^12. With the shortest routes, the distances never shrink, and each entry gets full at most about n/2 times. That bounds the rounds by about n times m. In one random network, it was 13 rounds instead of 5,161."

**Nuance:** depth-first search is not always worse. In the network that I built against Approach 4, it needed one round, and BFS needed 626.

#### Your bound is around a billion steps. Is that fast enough?

**What they are testing:** honesty about bounds, and a sense for real behaviour.

**How to reason:** separate what is proved from what is observed, and have a plan B.

**What I say:** "The bound alone doesn't prove it. It assumes that every entry gets full as often as possible, and that every search sees the whole network. The worst I could build for these limits was 626 rounds. If I needed a guarantee, I'd take capacity scaling. Its bound is about 1.2 · 10^8 steps. Or Dinic's algorithm, which shares one search among many routes."

**Nuance:** "I haven't found a bad case" is not a proof. Say it as an observation.

## 10. Follow-up questions the interviewer might ask

**"Which connections should be upgraded to make the download faster?"**
Only a connection that is full can help. After the last search, let S be what 1 still reaches, and T the computers from which n can still be reached. An upgrade of a single connection helps exactly if it leads from S to T. Two extra searches, O(n + m) time and space.

**"The connections work in both directions, with speed c in total."**
Give both entries of the pair room c. Sending in one direction makes room in the other, as before. The time and space bounds stay the same. [[cses-police-chase|Police Chase]] does this with c = 1.

**"Each computer can also handle only a limited speed."**
Split every computer v into two, v-in and v-out, joined by a connection with v's limit. All connections into v end at v-in, and all out of v start at v-out. There are 2n computers and n + m connections, and the same program runs on them.

**"There are several servers and several downloads of the same file."**
Add one new computer that sends to all servers without a limit, and one that receives from all downloading computers. Then it's one server and one goal again. O(1) extra entries per server or goal. If each pair of server and goal needs its own data, it's a different and much harder problem (multi-commodity flow).

**"A connection gets faster. Update the answer."**
Add the difference to the room of its entry and search on from the current state. The old plan is still possible. That usually needs only a few more rounds, each in O(n + m). In the worst case, it is as slow as a new calculation.

**"Each connection also has a price per unit. Find the cheapest way to reach a certain speed."**
That's minimum-cost flow. Take the cheapest route instead of the shortest one, and a way back gives the price back. See [[cses-parcel-delivery|Parcel Delivery]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **No ways back.** Filling routes greedily gives 4 for Example 2 instead of 5 (verified, it is Approach 2). The CSES example does not show the mistake: there, it gives the right 6.
- **Looking for the one best route.** The route with the largest narrowest place is a different problem. In Example 1, it gives 4.
- **Taking the smaller of "what leaves 1" and "what enters n".** Both are cuts, but the smallest cut can be in the middle. For `4 3` / `1 2 5` / `2 3 3` / `3 4 6`, this gives 5 instead of 3.
- **Counting both directions of a cut.** Only connections from the server's side to the other side limit the speed.

### Implementation mistakes

> [!MISTAKE] Giving the way back room c at the start
> Then every connection works in both directions. For `2 1` / `2 1 5`, the program prints 5 instead of 0 (verified). For Example 2, it still prints 5, so the mistake is easy to miss.

- **An `int` for the total.** Three connections of 10^9 give -1294967296 (verified).
- **No case for n = 1.** The search finds n at once, the route is empty, and the loop never ends (verified, I stopped it after 4 seconds).
- **Pairs that start at an odd number.** With the entries 1 and 2 as a pair, `1 ^ 1` is 0 and not 2. Start with 2 and 3.
- **Overwriting parallel connections.** In a table `room[a][b]`, the speeds must be added. If `1 2 2` overwrites `1 2 3`, the result is 2 instead of 5.
- **Changing the rooms while looking for the smallest one.** The smallest room is known only at the end of the first walk. So walk twice.

## 12. Pattern recognition

**The pattern:** maximum flow. Something is sent from one place to another through limited connections, and it may be split. Search a route, send as much as fits, and allow taking back.

**Signals in the problem statement:**

- "Maximum speed / amount from A to B", with a limit on each connection.
- "How many routes / pairs / assignments at most", where each thing can be used once. Then all limits are 1.
- "The smallest number of connections to remove so that A and B are separated". That's the cut, the same number seen from the other side.
- A greedy choice nearly works, but early choices block later ones.
- Small limits, such as n = 500 and m = 1000, on a graph problem.

**Related problems in this list:**

- [[cses-police-chase|Police Chase]]: the smallest cut, with the streets that form it.
- [[cses-distinct-routes|Distinct Routes]]: all speeds are 1, and the routes themselves must be printed.
- [[cses-school-dance|School Dance]]: pairs between two groups, as a flow.
- [[cses-parcel-delivery|Parcel Delivery]]: each unit costs something, and the total cost should be small.
- [[cses-grid-puzzle-i|Grid Puzzle I]]: rows send to columns. The flow is hidden in a grid.

**Takeaway:** a route that can take back earlier decisions makes greedy filling exact. And a cut proves it.

## 13. 60-second revision card

**Key insight:** what has been sent from a to b can be taken back. Store that as room on an entry from b to a, and a normal route search can repair bad choices.

**Invariant:** for each pair of entries, the two rooms add up to c. At each computer between 1 and n, incoming and outgoing speed are equal.

**Complexity:** O(n · m²) time with BFS (Edmonds-Karp), O(n + m) space. Dinic: O(n² · m).

**Code skeleton:**

```java title="Download Speed with BFS"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1], next = new int[2 * m + 2], to = new int[2 * m + 2], room = new int[2 * m + 2];
        for (int e = 2; e < 2 * m + 2; e += 2) {
            to[e + 1] = read(in);
            to[e] = read(in);
            room[e] = read(in);
            for (int x = e; x <= e + 1; x++) {              // entry x leads from to[x ^ 1] to to[x]
                next[x] = head[to[x ^ 1]];
                head[to[x ^ 1]] = x;
            }
        }
        long total = 0;
        while (n > 1) {
            int[] via = new int[n + 1], queue = new int[n];
            int size = 1;
            queue[0] = 1;
            for (int i = 0; i < size; i++) {
                for (int e = head[queue[i]]; e != 0; e = next[e]) {
                    if (room[e] == 0 || to[e] == 1 || via[to[e]] != 0) continue;
                    via[to[e]] = e;
                    queue[size++] = to[e];
                }
            }
            if (via[n] == 0) break;                         // no route: the flow is maximal
            int amount = Integer.MAX_VALUE;
            for (int v = n; v != 1; v = to[via[v] ^ 1]) amount = Math.min(amount, room[via[v]]);
            for (int v = n; v != 1; v = to[via[v] ^ 1]) {
                room[via[v]] -= amount;
                room[via[v] ^ 1] += amount;
            }
            total += amount;
        }
        System.out.println(total);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The way back starts with room 0.
- `long` for the total.
- Pairs are 2 and 3, 4 and 5, and so on, so that `e ^ 1` works.
- n = 1 must not enter the loop.
- Only the connections from the server's side to the other side count for a cut.

**What to say in one breath:** "I search the shortest route with room, send the smallest room along it, and give the same amount to the ways back, so that later routes can correct earlier ones. When no route is left, the computers I still reach form a cut that is full, so the flow is maximal."
