---
problemId: cses-message-route
title: Message Route
source: cses
sourceUrl: https://cses.fi/problemset/task/1667
difficulty: easy
patterns: [graphs, bfs]
relatedLessons: [a8-bfs, a8-graph-representation, a5-queue, a8-bellman-ford, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A network has n computers, numbered 1 to n, and m connections. A connection joins two computers and works in both directions. A message starts at computer 1 and must get to computer n. It can only pass over connections. Print the smallest possible number of computers on such a route, both ends included, and then one route that has this size. If the message cannot get there, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `5 5`, then the connections `1 2`, `1 3`, `1 4`, `2 3`, `5 4`.
- Output: `3`, then `1 4 5`.
- Why: 1 and 5 are not connected directly, so two computers are not enough. Computer 4 is connected to both.

**Example 2** (an extra example)

- Input: `6 6`, then the connections `1 2`, `2 3`, `3 6`, `2 4`, `4 6`, `1 4`.
- Output: `3`, then `1 4 6`.
- Why: `1 2 3 6` and `1 2 4 6` also arrive, but they use four computers.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- Every connection is between two different computers, and there is at most one connection between any two computers.
- If several routes have the smallest size, you can print any of them.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. This is one of the most useful programs you can learn to write without help, because a large family of problems uses it as a building block.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw Example 2 on paper. Find the answer by eye, then describe how your eye did it.
3. Decide how the program looks up all connections of one computer without reading the whole list.
4. Write the part that finds the number first. Then ask what you must remember to print the route too.
5. Trace your code on Example 2, and on a network where computer n has no connection.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Which computers can a message reach over one connection? And which new ones over two? You can answer the second question if you only look at the computers from the first answer.

> [!HINT] Hint 2: the kind of tool you need
> Visit the computers in the order of their distance from computer 1. A line in which the first to arrive is the first to leave gives you this order for free. What must you mark, so that no computer joins the line twice?

> [!HINT] Hint 3: almost the whole plan
> Store the connections of each computer in a list. Put computer 1 into a queue. Take a computer u out, and for each connected computer v that has no number yet, set its number to the number of u plus 1, remember that v was found from u, and add v to the queue. At the end, start at n and follow the remembered computers back to 1.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3` for both examples, and a valid route
- [ ] It counts computers, not connections
- [ ] It prints `IMPOSSIBLE` if computer n has no connection at all
- [ ] I can explain why the first route that reaches a computer is never longer than a later one
- [ ] I can say how often my program looks at each connection

## 3. Interview script: understand the problem (≈3 min)

**Me:** I have n computers and two-way connections. I look for a route from 1 to n with as few computers as possible, and I print the number and the route. Do the two ends count?

**Interviewer:** Yes. In the first example the route is 1, 4, 5, and the number is 3.

**Me:** So the number is the count of connections used, plus one. If there are several routes of the same size, does it matter which one I print?

**Interviewer:** No, any of them is fine.

**Me:** Every step costs the same, right? No connection is slower than another?

**Interviewer:** Right. Only the number of computers counts.

**Me:** That's important, because it means I can work with counts of steps and don't need weights. How large does this get?

**Interviewer:** 100,000 computers and 200,000 connections, in one second.

**Me:** Then a table with one entry per pair of computers is out: that would be 10^10 entries. But 200,000 connections among 100,000 computers is only four per computer on average, so lists are fine. Let me draw the second example.

```mermaid title="Example 2: six computers, six connections"
flowchart LR
    1((1)) --- 2((2))
    2 --- 3((3))
    3 --- 6((6))
    2 --- 4((4))
    4 --- 6
    1 --- 4
    5((5))
```

**Me:** From 1 I get to 2 and 4 in one step. From 4 I get to 6. So 1, 4, 6 is a route with three computers. Two computers would need a direct connection between 1 and 6, and there is none. Computer 5 has no connection. That's allowed?

**Interviewer:** Yes. The network does not have to be connected.

A picture like this, points with lines between them, is called a **graph**. The points are its **vertices**, and the lines are its **edges**. This one is **undirected** (the edges work both ways) and **unweighted** (they all cost the same). More about these words is in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 10^5 | The start and the end are always different computers. A route can have up to 10^5 computers, so a method that calls itself once per computer can run out of stack. |
| 1 ≤ m ≤ 2 · 10^5 | Work proportional to n + m is tiny. Work proportional to n · m is up to 2 · 10^10, which is too much. |
| At most one connection between two computers, none from a computer to itself | No duplicates to clean up. The solution below would survive them anyway. |
| Any valid solution is accepted | I can take the first shortest route that I find. |
| Time limit 1 s | Reading 400,000 numbers with `Scanner` is slow. I use `BufferedReader`, and one `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both ends count | Computer 1 starts with the number 1, not 0. |
| All connections cost the same | Counting steps is enough. |
| The network can have several separate parts | "Not reached" is a normal result, and I need a value for it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each connection is on a line of its own | I read line by line. |
| A space after the last computer of the route is fine | The CSES checker compares tokens, not exact spaces. |

### Edge cases I will keep in mind

- The smallest network: `2 1` / `1 2`.
- Computer n has no connection: `3 1` / `1 2`.
- Computer 1 has no connection: `3 1` / `2 3`.
- A circle that does not contain n: `4 3` / `1 2` / `2 3` / `3 1`.
- A long way and a direct connection: `4 4` / `1 2` / `2 3` / `3 4` / `1 4`.
- Two shortest routes: `4 4` / `1 2` / `1 3` / `2 4` / `3 4`.

## 4. Think out loud: from first idea to best solution

> "First idea: try every route, keep the shortest. That explodes. Second idea: forget whole routes, and keep only one number per computer, the best count known so far. Go over all connections and improve the numbers until nothing changes. That's correct, but it looks at most connections far too often. Third idea: look at the computers in the order of their distance. Then each number is right the first time."

### Approach 1: Try every route (too slow)

The number of routes grows so fast that this rung is only for tiny networks. It gives a correct answer to compare with.

#### What I say out loud

> "I stand at computer 1 and go to one of its neighbours, then on from there. I never enter a computer that is already on my route. When I arrive at n, I compare the length with the best one so far. Then I take the last step back and try the next neighbour."

#### Intuition

This is how you would search a maze if you wanted to be sure that you have seen every way through. You walk until you arrive or cannot go on. Then you go one step back and take the next exit. Trying, going back and trying again is called **backtracking**. It is a form of **depth-first search**: always go deeper first.

The picture shows all calls for Example 2. Each path from the top to a leaf is one route.

```mermaid title="Every route of Example 2, as the calls of extend"
flowchart TD
    A["1"] --> B["2"]
    A --> C["4"]
    B --> D["3"]
    B --> E["4"]
    D --> F["6: route 1 2 3 6"]
    E --> G["6: route 1 2 4 6"]
    C --> H["2"]
    C --> K["6: route 1 4 6 (best)"]
    H --> I["3"]
    I --> J["6: route 1 4 2 3 6"]
```

Notice two things. The first route that arrives is not the shortest one. And the computers 2, 3 and 4 each appear in two places: the same part of the network is searched again for every way that leads into it.

#### Algorithm

1. Build a list of neighbours for every computer.
2. `extend(u)`: add u to the route. If u is n, keep a copy of the route if it is shorter than the best one. Otherwise call `extend(v)` for every neighbour v that is not on the route.
3. Before `extend(u)` returns, take u off the route again.
4. Print the best route, or `IMPOSSIBLE` if there is none.

#### Why it is correct

- **Only valid routes:** each step goes over a connection, and the route is only kept when its last computer is n.
- **Misses none that matters:** a shortest route never visits a computer twice, because the circle in between could be cut out. Every route without repeats is tried.

#### Dry run

Example 2. The neighbours are 1: `[2, 4]`, 2: `[1, 3, 4]`, 3: `[2, 6]`, 4: `[2, 6, 1]`, 6: `[3, 4]`. A row is one arrival, one dead end or one undo step.

| Step | Route | What happens | Best so far |
|---|---|---|---|
| 1 | 1 | first neighbour of 1 is 2 | none |
| 2 | 1 2 | 1 is on the route, go to 3 | none |
| 3 | 1 2 3 | 2 is on the route, go to 6 | none |
| 4 | 1 2 3 6 | arrived | 1 2 3 6 |
| 5 | 1 2 | undo 6 and 3, next neighbour of 2 is 4 | 1 2 3 6 |
| 6 | 1 2 4 6 | arrived, but not shorter | 1 2 3 6 |
| 7 | 1 | undo 6, 4 and 2, next neighbour of 1 is 4 | 1 2 3 6 |
| 8 | 1 4 2 3 6 | arrived, longer | 1 2 3 6 |
| 9 | 1 4 | undo 6, 3 and 2, next neighbour of 4 is 6 | 1 2 3 6 |
| 10 | 1 4 6 | arrived, shorter | 1 4 6 |

The method was called 11 times and found 4 routes. It prints `3` and `1 4 6`.

#### Java code

```java title="Approach 1: try every route (only for small networks)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static List<List<Integer>> next = new ArrayList<>();
    static List<Integer> route = new ArrayList<>();   // the route being tried
    static boolean[] onRoute;
    static List<Integer> best;                        // the shortest complete route so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        next.clear();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            next.get(b).add(a);
        }

        onRoute = new boolean[n + 1];
        best = null;
        extend(1, n);

        if (best == null) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder().append(best.size()).append('\n');
        for (int computer : best) out.append(computer).append(' ');
        System.out.println(out);
    }

    /** Puts u at the end of the route, tries everything that can follow, and takes u away again. */
    static void extend(int u, int n) {
        route.add(u);
        onRoute[u] = true;
        if (u == n) {
            if (best == null || route.size() < best.size()) best = new ArrayList<>(route);
        } else {
            for (int v : next.get(u)) {
                if (!onRoute[v]) extend(v, n);
            }
        }
        onRoute[u] = false;                           // undo: other routes may use u
        route.remove(route.size() - 1);
    }
}
```

#### Time complexity

**Exponential in n in the worst case.** If every computer is connected to every other one, there are (n − 2)! orders of the computers in between alone. I counted the calls on such networks: 3,914 for n = 8, 219,202 for n = 10 and 1,972,820 for n = 11. One more computer multiplies the work by about 9 there, and the factor keeps growing. For n = 10^5 this is hopeless.

#### Space complexity

**O(n + m)**: the neighbour lists have 2m entries. The route and the marks have at most n. The calls are nested as deep as the route is long, so up to n.

#### The bridge to the next approach

> "Why does it explode? I search the same part of the network again for every way that leads into it. In the picture, the piece from 3 to 6 is searched after 1, 2 and again after 1, 4, 2. For the rest of the trip, it doesn't matter how I got to 3. What matters is the smallest number of computers I needed. So one number per computer is enough.
>
> Could I keep the search and never enter a computer a second time? That is fast, but wrong. In Example 2 it goes 1, 2, 3, 6 and marks all of them. When it comes to 4, the end is already marked, and the answer would be 4 instead of 3. A depth-first search finds *a* route. It doesn't promise a short one. So I need numbers that can still be corrected."

### Approach 2: Improve the numbers until nothing changes (too slow)

#### What I say out loud

> "Every computer gets a number: how many computers are on the best route to it that I know. Computer 1 has 1, the others are unknown. Then I go over all connections. If u has the number 5 and v has 9, then going through u gives v a 6. I repeat the whole round until a round changes nothing."

#### Intuition

A connection between u and v is a promise: the numbers of its two ends differ by at most 1. If they differ by more, the larger one can be improved. This check-and-improve step is called **relaxing** an edge.

After one round, all computers next to 1 are right. After two rounds, at least those two steps away are right, and so on. The good news spreads by at least one step per round. The full version of this idea, with costs on the edges, is the [[a8-bellman-ford|Bellman-Ford]] algorithm.

To print the route, remember with each improvement who caused it: `from[v] = u`.

#### Algorithm

1. `count[1] = 1`, all others unknown.
2. For every connection a–b: if `count[a] + 1 < count[b]`, set `count[b] = count[a] + 1` and `from[b] = a`. Then the same from b to a.
3. If anything changed in this round, do another round.
4. If `count[n]` is unknown, print `IMPOSSIBLE`. Otherwise start at n, follow `from` back to 1, and print this in the opposite order.

#### Why it is correct

- **A number is never too small:** `count[v]` is only ever set to the length of a real route, the one to u plus one more computer.
- **In the end no number is too large:** take a shortest route 1 = c₁, c₂, …, c_k. The number of c₁ is 1. If the number of c_i is right, then c_{i+1} has at most this number plus 1. Otherwise the last round would have changed it. So all numbers on the route are right.
- **It stops:** numbers only go down, and never below 1.
- **The route is right:** when nothing changes any more, `count[v] = count[from[v]] + 1` for every reached v except 1. So each step back lowers the number by one, and after `count[n] − 1` steps we stand at 1.

#### Dry run

Example 2. `?` means unknown. The columns show `count` after the connection was used.

| Round | Connection | What happens | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|---|---|
| 1 | 1–2 | 2 gets 1 + 1 | 1 | 2 | ? | ? | ? | ? |
| 1 | 2–3 | 3 gets 2 + 1 | 1 | 2 | 3 | ? | ? | ? |
| 1 | 3–6 | 6 gets 3 + 1, from 3 | 1 | 2 | 3 | ? | ? | 4 |
| 1 | 2–4 | 4 gets 2 + 1 | 1 | 2 | 3 | 3 | ? | 4 |
| 1 | 4–6 | 3 + 1 is not better than 4 | 1 | 2 | 3 | 3 | ? | 4 |
| 1 | 1–4 | 4 improves to 2 | 1 | 2 | 3 | 2 | ? | 4 |
| 2 | 4–6 | 6 improves to 3, from 4 | 1 | 2 | 3 | 2 | ? | 3 |
| 3 | all | nothing changes, stop | 1 | 2 | 3 | 2 | ? | 3 |

In round 2 only the connection 4–6 changed something. The way back is 6, then `from[6] = 4`, then `from[4] = 1`. It prints `3` and `1 4 6`. Computer 6 first had the number 4 and was corrected later. That is what the search with fixed marks could not do.

#### Java code

```java title="Approach 2: improve the numbers round by round (O(n · m), too slow)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int UNKNOWN = Integer.MAX_VALUE;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
        }

        int[] count = new int[n + 1];            // computers on the best known route from 1
        int[] from = new int[n + 1];             // the computer before this one on that route
        Arrays.fill(count, UNKNOWN);
        count[1] = 1;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 0; i < m; i++) {
                if (improve(a[i], b[i], count, from)) changed = true;
                if (improve(b[i], a[i], count, from)) changed = true;
            }
        }

        if (count[n] == UNKNOWN) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] route = new int[count[n]];
        for (int i = route.length - 1, u = n; i >= 0; i--, u = from[u]) route[i] = u;
        StringBuilder out = new StringBuilder().append(route.length).append('\n');
        for (int computer : route) out.append(computer).append(' ');
        System.out.println(out);
    }

    /** Is the route to u, plus the connection u-v, shorter than what we know for v? Then take it. */
    static boolean improve(int u, int v, int[] count, int[] from) {
        if (count[u] == UNKNOWN || count[u] + 1 >= count[v]) return false;
        count[v] = count[u] + 1;
        from[v] = u;
        return true;
    }
}
```

#### Time complexity

**O(n · m) in the worst case.** A round looks at m connections, and there can be n rounds. That happens when the network is one long chain and the connections are listed from the far end: each round then helps only one more computer. I ran this with n = 1,000 and counted 1,000 rounds. For n = 10^5 that is 10^5 rounds with 10^5 connections, so 10^10 looks. If the connections come in a lucky order, two rounds are enough.

#### Space complexity

**O(n + m)**: two arrays for the connections and two for the computers. No neighbour lists are needed.

#### The bridge to the next approach

> "In a long chain, a round looks at 100,000 connections and one of them helps. Which one? The connection of the computer that got its number in the round before. All others have been used before, or lead away from computers without a number. So I shouldn't go over all connections. I should go on from the computers that are new.
>
> And in which order? If I take the nearest one first, then nothing that comes later can improve its number, because every later route is at least as long. Then I never need to correct anything. The nearest first means: those with 1, then those with 2, then those with 3. New computers always get the number of the current one plus 1, so they belong at the end of the line. A queue keeps this order by itself."

### Approach 3: Breadth-first search with a remembered way (recommended)

#### What I say out loud

> "I keep a queue of computers that have a number but have not passed the message on yet. I start with computer 1. I take the first one out and look at its neighbours. A neighbour without a number gets my number plus 1, remembers me, and joins the end of the queue. A neighbour that already has a number is skipped, because its number can't get better. Each computer enters the queue once, so it's O(n + m)."

#### Intuition

Think of a rumour. At first, only computer 1 knows it. One minute later all its neighbours know it. Another minute later their neighbours know it too. Every computer hears the rumour from somebody who heard it exactly one minute earlier. Nobody who hears it at minute 3 could have heard it at minute 2.

Searching in rings like this is called **[[a8-bfs|breadth-first search]]**, or BFS. The [[a5-queue|queue]] does all the ordering: first in, first out.

```text
Example 2, ring by ring

ring 1:   1            number 1
ring 2:   2  4         number 2, both found from 1
ring 3:   3  6         number 3, 3 found from 2, 6 found from 4
never:    5            no number
```

The computers that found each other form a tree. Every computer except 1 has exactly one arrow into it, the one from the computer that found it.

```mermaid title="Who found whom in Example 2 (the BFS tree)"
flowchart TD
    A["1 (number 1)"] --> B["2 (number 2)"]
    A --> C["4 (number 2)"]
    B --> D["3 (number 3)"]
    C --> E["6 (number 3)"]
```

Compare it with the search tree of Approach 1. There, 2, 3, 4 and 6 appeared several times. Here each computer appears once, at the highest place it can have. To get the route, start at 6 and go up: 6, 4, 1.

#### Algorithm

1. Build the list of neighbours for every computer. Enter each connection at both ends.
2. `count[1] = 1`, add 1 to the queue. All other counts are 0, which means "not found".
3. While the queue is not empty: remove the first computer u. For each neighbour v with `count[v] = 0`, set `count[v] = count[u] + 1`, set `from[v] = u`, and add v to the queue.
4. If `count[n]` is 0, print `IMPOSSIBLE`.
5. Otherwise fill an array of length `count[n]` from the back: n, `from[n]`, and so on. Print it.

#### Why it is correct

**Invariant:** the numbers of the computers in the queue never go down from front to back, and the last is at most 1 larger than the first.

- At the start there is only computer 1, so it holds. If the first computer in the queue has the number d, all others have d or d + 1. The new ones get d + 1 and go to the end. So the rule stays true.
- **The computers leave the queue in the order of their numbers.** This follows from the invariant.
- **The first number is the right one.** Suppose some computer had a shorter route than its number says. Take such a computer v for which the true smallest count is as small as possible, and let w be the computer before it on a shortest route. The number of w is right, because w has a smaller true count. So w left the queue before every computer with a larger number. At that moment v either got the number of w plus 1, which is right, or it already had a number. But that number came from a computer that left the queue even earlier, so it is not larger. So v has no wrong number after all.
- **`IMPOSSIBLE` is right.** If there is a route to n, then its first computer is found, so its second is found when the first leaves the queue, and so on up to n.
- **The route is right.** `from[v]` is connected to v and has a number that is smaller by 1. So going back from n takes `count[n] − 1` steps and ends at the only computer with the number 1.

**The 20-second version to say to the interviewer:**

> "The queue gives me the computers in the order of their distance from 1. When a computer is found for the first time, it's found from the nearest possible neighbour, so its number is final. I remember who found it. Every computer enters the queue once, and every connection is looked at from both ends, so it's O(n + m). The route is read backwards from n."

#### Dry run

Example 2.

| Taken out u | Its neighbours | New: number and `from` | Queue after |
|---|---|---|---|
| start | | 1: number 1 | 1 |
| 1 | 2, 4 | 2: number 2 from 1; 4: number 2 from 1 | 2, 4 |
| 2 | 1, 3, 4 | 3: number 3 from 2 (1 and 4 have numbers) | 4, 3 |
| 4 | 2, 6, 1 | 6: number 3 from 4 | 3, 6 |
| 3 | 2, 6 | none, 6 already has a number | 6 |
| 6 | 3, 4 | none | empty |

`count[6] = 3`. Going back: 6, 4, 1. It prints `3` and `1 4 6`. Each computer was taken out once, and no number was ever corrected.

#### Java code

```java title="Approach 3: breadth-first search (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            next.get(b).add(a);                  // a connection works in both directions
        }

        int[] count = new int[n + 1];            // computers on the route from 1; 0 = not found yet
        int[] from = new int[n + 1];             // the computer that found this one
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        count[1] = 1;
        queue.add(1);
        while (!queue.isEmpty()) {
            int u = queue.remove();
            for (int v : next.get(u)) {
                if (count[v] != 0) continue;     // found before, by a route that is not longer
                count[v] = count[u] + 1;
                from[v] = u;
                queue.add(v);
            }
        }

        if (count[n] == 0) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] route = new int[count[n]];
        for (int i = route.length - 1, u = n; i >= 0; i--, u = from[u]) route[i] = u;   // backwards
        StringBuilder out = new StringBuilder().append(route.length).append('\n');
        for (int computer : route) out.append(computer).append(' ');
        System.out.println(out);
    }
}
```

One array does two jobs: `count[v]` is the number, and `count[v] != 0` means that v has been found. A separate `boolean[]` would work as well.

#### Time complexity

**O(n + m).** Building the lists makes 2m insertions. Each computer is added to the queue at most once, because it gets its number at the same moment. When it is taken out, its neighbours are looked at once. All neighbour lists together have 2m entries. That is at most 10^5 + 4 · 10^5 simple steps, a few milliseconds of work at a rough 10^8 steps per second. Reading the input takes longer than the search.

#### Space complexity

**O(n + m)**: 2m entries in the lists, and up to n in each of the arrays and in the queue. The entries are `Integer` objects, so 4 · 10^5 of them take several MB. That is far below the limit.

## 5. Comparison table

n = computers, m = connections. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every route | exponential on dense networks | exponential, over (n − 2)! routes | O(n + m) |
| 2. Rounds over all connections | O(r · m) for r rounds | O(n · m), about 10^10 for a chain | O(n + m) |
| 3. Breadth-first search | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every route | Needs no theory; can list all routes | Hopeless from about 15 well-connected computers | As a reference for tests |
| 2. Rounds over all connections | No neighbour lists; also works with costs | Depends on the order of the input | When edges have costs, even negative ones |
| 3. Breadth-first search | Linear; each number is final at once | Only for steps of equal cost | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is short, linear, and gives the route almost for free.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every connection, because the one it skips could be the only link to n. That gives an Ω(n + m) lower bound.

**When another one is better in practice:** if connections have different costs, breadth-first search is wrong, and [[a8-dijkstra|Dijkstra's algorithm]] is the next step. If you need the shortest route between one pair in a huge network, search from both ends at the same time (see the follow-ups).

**Where to stop:** when the search and the way back are written. You could stop the search as soon as n is found. That does not change the worst case, so mention it and move on.

## 7. Interview script: code it and test it

### What I say while coding

> "I make n + 1 lists, so that I can use the numbers from 1 to n directly as indices."

> "Each connection goes into two lists. If I forget one, the message can only travel in one direction."

> "Computer 1 gets the number 1, because the ends count. Zero then means 'not found yet', which is what Java puts into a new array."

> "I set the number when I add a computer to the queue, not when I take it out. Otherwise two neighbours could add it twice."

> "For the route I know the length already, so I fill an array from the back. I don't need to reverse anything."

### Testing out loud

**Example 1 (normal case):** 1 finds 2, 3 and 4 with the number 2. Then 2 and 3 find nothing new. Then 4 finds 5 with the number 3. Back: 5, 4, 1. Prints `3` and `1 4 5`. Correct.

**The smallest network:** `2 1` / `1 2`. 1 finds 2 with the number 2. Prints `2` and `1 2`. Correct.

**n has no connection:** `3 1` / `1 2`. 1 finds 2, and 2 finds nothing. The queue is empty and `count[3]` is 0. Prints `IMPOSSIBLE`. Correct.

**1 has no connection:** `3 1` / `2 3`. The list of 1 is empty, so the queue is empty after one step. Prints `IMPOSSIBLE`. Correct.

**A circle without n:** `4 3` / `1 2` / `2 3` / `3 1`. 1 finds 2 and 3. Both see only computers with numbers. The search ends, although there is a circle, and it prints `IMPOSSIBLE`. Correct.

**A long way and a direct connection:** `4 4` / `1 2` / `2 3` / `3 4` / `1 4`. 1 finds 2 and 4 in its own turn, so 4 has the number 2. Prints `2` and `1 4`. Correct.

**Two shortest routes:** `4 4` / `1 2` / `1 3` / `2 4` / `3 4`. 2 is taken out before 3, so 2 finds 4. Prints `3` and `1 2 4`. The route `1 3 4` would be right as well.

**Official tests:** all three approaches print a valid answer for the 6 CSES tests stored with this site. These are the small ones. My own largest tests for Approach 3, with n = 10^5, include a chain, a star and a network with 199,997 connections.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Two-way connections, both ends count, equal costs, any route |
| Naive ideas | 4 min | All routes, and why depth-first marks give a wrong length |
| Breadth-first search | 6 min | Rings, the queue order, why the first number is final |
| Code | 10 min | Lists, search, way back |
| Trace | 5 min | Example 2, and a network without a route |
| Challenges and follow-ups | 15 min | Costs on the connections, all routes, both ends |
| Reserve | 2 min | |

**Where the time should go:** into the reason why the first number is final. The code is a standard pattern, and the interviewer will ask for the reason.

**If you get stuck:**

1. Draw the network and write the number next to each computer by hand. Watch in which order you do it.
2. Solve only the first half: print the number, or `IMPOSSIBLE`. The route needs one more array.
3. If the route comes out wrong, print `from` for a small example and follow it with your finger.

## 9. Interviewer challenges

### About the idea

#### Why not depth-first search? It also visits every computer once.

**What they are testing:** whether you know what each of the two searches promises.

**How to reason:** depth-first search with permanent marks finds every reachable computer. Ask in which order, and look for an example where a long way is taken first.

**What I say:** "It tells me whether a route exists, but the route it finds can be long. In my second example it goes 1, 2, 3, 6 and reports four computers. The right answer is three. Depth-first search follows the first neighbour as far as it goes. Breadth-first search finishes everything at distance 2 before it looks at distance 3."

**Nuance:** if the question were only "can the message arrive?", both would be fine, with the same O(n + m).

#### Why do you set the number when a computer enters the queue, and not when it leaves?

**What they are testing:** the most frequent mistake in this algorithm.

**How to reason:** between entering and leaving, other computers are taken out. They may be neighbours of the same computer.

**What I say:** "If I waited, every neighbour that is processed in between would add the computer again. With the number set at once, each computer enters the queue exactly once. That is what makes the search O(n + m) with a queue of at most n entries."

**Nuance:** with a check when a computer is taken out, late marking still gives right answers, but the queue can grow to about one entry per connection. The lesson on [[a8-bfs|breadth-first search]] counts this on dense graphs.

### About the details

#### Can you print the route without going backwards?

**What they are testing:** whether you can use the symmetry of the network.

**How to reason:** `from` always points towards the start of the search. If the search started at n, it would point towards n.

**What I say:** "Yes. The connections work in both directions, so I can start the search at n and look for 1. Then `from[1]` is the next computer on the way to n, and following it prints the route in the right order."

**Nuance:** in a network with one-way connections, that search would have to use the connections against their direction.

#### Your neighbour lists store Integer objects. Is that a problem?

**What they are testing:** whether you know what your data structure costs.

**How to reason:** count the entries: 2m = 4 · 10^5. Then compare with the limit.

**What I say:** "Not here. 400,000 small objects take a few megabytes. If m were ten million, I'd count the neighbours of each computer first, and store all lists one after the other in a single `int` array. The search stays the same."

**Nuance:** the improvement is in memory and in memory access, not in the O-notation.

## 10. Follow-up questions the interviewer might ask

**"What if connections have different delays?"**
Then few computers and little delay are different things. Use a priority queue instead of the queue, so that the computer with the smallest total delay is taken next. This is [[a8-dijkstra|Dijkstra's algorithm]]: O((n + m) log n) time, O(n + m) space. See [[cses-shortest-routes-i|Shortest Routes I]].

**"How many different shortest routes are there?"**
Keep a second array `ways`, with `ways[1] = 1`. When u is taken out and a neighbour v has `count[v] = count[u] + 1`, whether it is new or not, add `ways[u]` to `ways[v]`. O(n + m) time. The numbers can grow very large, so they are normally asked modulo a prime.

**"The network has a billion computers, and you need the route between two of them."**
Search from both ends in turns, always extending the smaller side, and stop when they meet. If every computer has about b neighbours and the route has d steps, one search visits on the order of b^d computers and two searches about 2 · b^(d/2). The worst case is still O(n + m).

**"Many questions: the distance from computer 1 to x, for different x."**
One search from 1 gives the number of every computer. After O(n + m), each question is O(1).

**"Connections are added over time, and after each one you must say whether 1 and n are connected."**
If only the yes or no matters, a union-find structure answers it in almost constant time per connection. See [[cses-road-construction|Road Construction]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the first route that a depth-first search finds.** With permanent marks, Example 2 gives `1 2 3 6` with 4 computers instead of 3 (verified).
- **Counting connections instead of computers.** The search gives distances in steps, and the answer is one more.
- **Stopping Approach 2 after one round.** The numbers can still be too large: Example 2 then prints `4` and `1 2 3 6` (verified).

### Implementation mistakes

> [!MISTAKE] Overwriting `from` for computers that already have a number
> If the line `from[v] = u` stands before the check, a later neighbour changes the way back. Example 2 then prints `3 6 3 6` instead of `3 1 4 6`, although the number 3 is still right (verified). A test that only looks at the number would not notice.

- **Entering each connection only once.** Example 1 then prints `IMPOSSIBLE`, because the connection to the last computer is given as `5 4`, and the way from 4 to 5 is missing (verified).
- **Recursion for the search or the way back.** A route can have 10^5 computers. Use loops.
- **Building the route with `insert(0, …)` on a `StringBuilder`.** Each insertion moves everything that is already there, so a route of 10^5 computers costs quadratic work. Fill an array from the back.
- **`Scanner` for 400,000 numbers.** The search is fast, but reading the input can use up the time limit.

## 12. Pattern recognition

**The pattern:** the fewest steps from one place to another, when all steps cost the same. That is breadth-first search. If the way itself is asked for, remember for each place who found it.

**Signals in the problem statement:**

- "Minimum number of …" steps, moves, stops or computers.
- All connections or moves count the same.
- "Print an example of such a route".
- n and m around 10^5, so the solution must be close to linear.

**Related problems in this list:**

- [[cses-labyrinth|Labyrinth]]: the same search on a map, where the neighbours come from the position.
- [[cses-building-roads|Building Roads]]: here only the separate parts of the network matter.
- [[nc-open-the-lock|Open The Lock]]: the places are codes, and nobody gives you the connections.
- [[cses-shortest-routes-i|Shortest Routes I]]: connections with different costs.
- [[nc-word-ladder|Word Ladder]]: the same question with words, where finding the neighbours is the hard part.

**Takeaway:** a queue visits places in the order of their distance, so the first way that reaches a place is a shortest one.

## 13. 60-second revision card

**Key insight:** take computers out in the order in which they were found. Then the first number a computer gets is the smallest possible.

**Invariant:** the numbers in the queue never go down from front to back, and they differ by at most 1.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Message Route with breadth-first search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            next.get(b).add(a);
        }
        int[] count = new int[n + 1], from = new int[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        count[1] = 1;
        queue.add(1);
        while (!queue.isEmpty()) {
            int u = queue.remove();
            for (int v : next.get(u)) {
                if (count[v] != 0) continue;
                count[v] = count[u] + 1;
                from[v] = u;
                queue.add(v);
            }
        }
        if (count[n] == 0) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] route = new int[count[n]];
        for (int i = route.length - 1, u = n; i >= 0; i--, u = from[u]) route[i] = u;
        StringBuilder out = new StringBuilder().append(route.length).append('\n');
        for (int computer : route) out.append(computer).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Two entries per connection.
- Number and `from` are set together, when the computer enters the queue, and never again.
- Computer 1 has the number 1.
- Go back in a loop, and fill the route from the end.

**What to say in one breath:** "All connections cost the same, so I use breadth-first search from computer 1. Every computer gets its number when it is found for the first time, and it remembers who found it. The queue keeps the order of distances, so the first number is final. Then I follow the memory back from n and print it. O(n + m)."
