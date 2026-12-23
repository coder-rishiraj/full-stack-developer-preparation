---
problemId: cses-game-routes
title: Game Routes
source: cses
sourceUrl: https://cses.fi/problemset/task/1681
difficulty: easy
patterns: [graphs, dynamic-programming, topological-sort]
relatedLessons: [a8-topological-sorting, a11-memoization, a11-1d-dp, a8-graph-representation, a1-recursion, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A game has n levels, numbered 1 to n, and m teleporters. A teleporter leads from one level to another, in one direction only. You start in level 1 and want to get to level n. It is guaranteed that you can never come back to a level that you have left. Count the different ways to get from level 1 to level n, and print this number modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4 5`, then the teleporters `1 2`, `2 4`, `1 3`, `3 4`, `1 4`.
- Output: `3`
- Why: the ways are 1 → 2 → 4, 1 → 3 → 4, and 1 → 4.

**Example 2** (an extra example)

- Input: `6 7`, then the teleporters `1 3`, `1 4`, `5 3`, `3 2`, `4 2`, `2 6`, `3 6`.
- Output: `3`
- Why: the ways are 1 → 3 → 2 → 6, 1 → 3 → 6, and 1 → 4 → 2 → 6. Nothing leads to level 5, so it is on no way.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each teleporter.
- There are no directed cycles.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say that all teleporters are different. One of the official tests has two teleporters from 1 to 2, and the expected answer is 2. So they count as two ways.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is a very good first problem of its kind, since the slow solution already contains the fast one.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 2 and list all ways by hand.
3. Write next to each level in how many ways you can get there from level 1. In which order did you fill in these numbers?
4. Say a first solution, and find a small network that makes it very slow.
5. Write the code. Then test it with a teleporter that starts in a level you can never reach.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose there are teleporters into level x from the levels p and q only. You know in how many ways you can get to p and to q. In how many ways can you get to x?

> [!HINT] Hint 2: the kind of tool you need
> Every level needs one number, and this number is a sum of the numbers of other levels. So each number should be worked out once and stored. In which order must you go through the levels, so that all numbers you need are there already?

> [!HINT] Hint 3: almost the whole plan
> Store for each level how many teleporters lead into it. Set the number of ways of level 1 to 1, and all others to 0. Put every level with no incoming teleporter into a queue. Take a level out, add its number to each level it leads to, and lower the count of open teleporters there. A level whose count becomes 0 joins the queue. Use the modulus at every addition.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give 3
- [ ] Two equal teleporters from 1 to 2 give 2 ways
- [ ] A level that cannot be reached, but has a teleporter into a used level, does not break my program
- [ ] The result is 0 if there is no way
- [ ] My program survives a chain of 10^5 levels

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the ways from level 1 to level n over one-way teleporters. Two ways are different if they use different teleporters somewhere?

**Interviewer:** Yes. If there are two teleporters from 1 to 2, then these are two ways.

**Me:** Can I walk in circles? Then there could be infinitely many ways.

**Interviewer:** No, it's guaranteed that there are no directed cycles.

**Me:** That is the most important sentence, I think. Is every level reachable from level 1?

**Interviewer:** That's not guaranteed.

**Me:** And the answer can be very large, so I print it modulo 10^9 + 7. How large is the network?

**Interviewer:** 100,000 levels and 200,000 teleporters, in one second.

**Me:** Then I can't walk through all ways one by one. Let me draw the second example and count.

```mermaid title="Example 2: six levels, seven teleporters"
flowchart LR
    A((1)) --> C((3))
    A --> D((4))
    E((5)) --> C
    C --> B((2))
    D --> B
    B --> F((6))
    C --> F
```

**Me:** To get to 3, there is 1 way, from level 1. The teleporter from 5 doesn't help, because I can't get to 5. To 4: 1 way. To 2: over 3 or over 4, so 1 + 1 = 2 ways. To 6: over 2 or over 3, so 2 + 1 = 3 ways. I needed the numbers of 3 and 4 before the number of 2. So the order of the level numbers is not the order in which I can compute.

In the usual words: the levels are **vertices**, the teleporters are **edges**, and a directed graph without cycles is a **DAG**. The basics are in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | A way can pass 10^5 levels. A recursion can get that deep. |
| 1 ≤ m ≤ 2 · 10^5 | Work of n + m steps is tiny. The number of ways can still be huge. |
| No directed cycles | The number of ways is finite, and there is an order in which each level comes after all levels that lead to it. |
| Print the result modulo 10^9 + 7 | I reduce at every addition, so that nothing overflows. |
| Time limit 1 s | `BufferedReader` instead of `Scanner` for 400,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Two equal teleporters are two ways | I must not remove duplicates. |
| Some levels may be unreachable from level 1 | They have 0 ways, but their teleporters still arrive somewhere. |
| "No way at all" is possible | Then the answer is 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each teleporter is on a line of its own | I read line by line. |
| n is at least 2 in real inputs | m is at least 1, and one level alone would need a teleporter to itself, which is a cycle. |

### Edge cases I will keep in mind

- The smallest network: `2 1` / `1 2`.
- Only a teleporter in the wrong direction: `2 1` / `2 1`.
- Two equal teleporters: `2 2` / `1 2` / `1 2`.
- Level n cannot be reached: `3 1` / `1 2`.
- An unreachable level leads into the way: `4 3` / `1 2` / `3 2` / `2 4`.
- Level n is not the end of the network: `4 3` / `1 4` / `4 2` / `2 3`.
- The way does not follow the numbers: `4 3` / `1 3` / `3 2` / `2 4`.
- Something leads into level 1: `3 2` / `2 1` / `1 3`.

## 4. Think out loud: from first idea to best solution

> "Counting ways one by one is a short recursion. But each step can double the number of ways, so it explodes. The recursion asks the same question again and again: how many ways lead from this level to the end? I can store the answers. Then it's linear, but the recursion can be 100,000 calls deep. So I look for the order in which the recursion finishes its work, and go through this order with a loop."

### Approach 1: Walk through every way (too slow)

#### What I say out loud

> "I start at level 1. The number of ways from a level u to the end is the sum over all teleporters of u: the number of ways from the level where I arrive. At level n there is exactly one way: stay there. I write this as a recursion."

#### Intuition

`play(u)` promises to return the number of ways from u to n. The first step of any way from u is one of the teleporters of u. Ways with different first teleporters are different. So the numbers can be added.

```mermaid title="All calls of play for Example 2"
flowchart TD
    A["play(1) = 3"] --> B["play(3) = 2"]
    A --> C["play(4) = 1"]
    B --> D["play(2) = 1"]
    B --> E["play(6) = 1"]
    D --> F["play(6) = 1"]
    C --> G["play(2) = 1, again"]
    G --> H["play(6) = 1"]
```

Notice that each way ends in its own leaf `play(6)`. There are three leaves, one for each way. And `play(2)` is worked out twice, with the same result.

#### Algorithm

1. Build the list of teleporters for each level.
2. `play(u)`: if u is n, return 1.
3. Otherwise add up `play(v)` for each teleporter from u to v, modulo 10^9 + 7.
4. Print `play(1)`.

#### Why it is correct

- **Every way is counted once:** each way from u starts with exactly one teleporter of u and continues with a way from the next level. The sum counts it there, and nowhere else.
- **At level n:** no way can leave n and come back, because there are no cycles. So there is one way from n to n, the empty one, even if n has teleporters.
- **It ends:** each call goes one step further along the teleporters. Without cycles, no level can come up twice on a way.

#### Dry run

Example 2. The levels in the order of the calls.

| Call | Teleporters lead to | Returns |
|---|---|---|
| `play(1)` | 3, 4 | (waits) |
| `play(3)` | 2, 6 | (waits) |
| `play(2)` | 6 | 1, from `play(6)` |
| `play(6)`, from 3 | end | 1, so `play(3)` returns 1 + 1 = 2 |
| `play(4)` | 2 | (waits) |
| `play(2)`, second time | 6 | 1, so `play(4)` returns 1 |
| back in `play(1)` | | 2 + 1 = 3 |

There are 8 calls in total, with the three calls for level 6. It prints `3`.

#### Java code

```java title="Approach 1: walk through every way (only for small numbers of ways)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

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
        }
        System.out.println(play(1, n, next));
    }

    /** The number of ways from level u to level n, modulo MOD. */
    static int play(int u, int n, List<List<Integer>> next) {
        if (u == n) return 1;
        int ways = 0;
        for (int v : next.get(u)) ways = (ways + play(v, n, next)) % MOD;
        return ways;
    }
}
```

#### Time complexity

**Exponential in n in the worst case.** There is at least one call for each way, because each way ends in its own call.

Take levels where you can go one or two levels up. The number of ways is a Fibonacci number then. I counted 2,178,308 calls for n = 30, and 267,914,295 calls for n = 40, with 102,334,155 ways. For n = 100 it would be far more than 10^20 calls. The modulus does not help: it keeps the numbers small, but not the number of calls.

#### Space complexity

**O(n + m)** for the lists, plus one open call for each level on the current way, up to n.

#### The bridge to the next approach

> "Look at the picture: `play(2)` is called twice, and the second call repeats everything below it. The result doesn't depend on how I got to level 2. There are only n different questions, one per level. So I store each answer when I know it. A second call reads it from the table."

### Approach 2: Remember the number of each level (only for ways that are not too deep)

#### What I say out loud

> "The same recursion, with a table `memo`. When a level is worked out, I store its number. If the level is asked again, I return the stored number. I need a sign for 'not known yet', and I take −1. Zero would be wrong, because 0 is a real answer for a dead end."

#### Intuition

Storing the results of a recursion is called **[[a11-memoization|memoization]]**. The tree of calls from Approach 1 shrinks to the graph itself: one call that does the work for each level, and one question for each teleporter.

This is a form of **dynamic programming**: the answer for a big problem is put together from stored answers of smaller ones. "Smaller" means "closer to the end" here.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(u)`: if u is n, return 1. If `memo[u]` is not −1, return it.
3. Otherwise compute the sum as before, store it in `memo[u]`, and return it.
4. Print `remember(1)`.

#### Why it is correct

The number of ways from u to n is a fixed number. So it does not matter whether it is computed or read. When `memo[u]` is written, all numbers in the sum are complete, because the calls for them have returned.

#### Dry run

Example 2.

| Call | What happens | `memo` after (levels 1 to 6) |
|---|---|---|
| `remember(1)` → `remember(3)` → `remember(2)` | go down | `? ? ? ? ? ?` |
| back in 2 | 6 is the end: 1 | `? 1 ? ? ? ?` |
| back in 3 | 1 over level 2, and 1 directly to 6: 2 | `? 1 2 ? ? ?` |
| `remember(4)` | asks level 2, which is stored: 1 | `? 1 2 1 ? ?` |
| back in 1 | 2 + 1 = 3 | `3 1 2 1 ? ?` |

It prints `3`, after 7 calls. Level 5 is never asked, because it is on no way from level 1. Level 6 is not stored, because the first line answers it.

#### Java code

```java title="Approach 2: remember the number of each level (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int UNKNOWN = -1;                          // 0 is a real answer: a dead end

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
        }
        int[] memo = new int[n + 1];
        Arrays.fill(memo, UNKNOWN);
        System.out.println(remember(1, n, next, memo));
    }

    /** The number of ways from level u to level n, modulo MOD. Works out each level once. */
    static int remember(int u, int n, List<List<Integer>> next, int[] memo) {
        if (u == n) return 1;
        if (memo[u] != UNKNOWN) return memo[u];
        int ways = 0;
        for (int v : next.get(u)) ways = (ways + remember(v, n, next, memo)) % MOD;
        memo[u] = ways;
        return ways;
    }
}
```

#### Time complexity

**O(n + m).** The loop over the teleporters of a level runs only when `memo[u]` is still −1, so once per level. So there are at most m calls from these loops, plus the first one. For the Fibonacci levels with n = 40 I counted 78 calls instead of 267,914,295.

#### Space complexity

**O(n + m)**: lists, table, and the call stack. The stack is the problem. In a chain 1 → 2 → … → n, all n calls are open at the same time. I tried it with JDK 17 and default settings on my computer: a chain of 10,000 levels worked, and with 20,000 levels the program ended with a `StackOverflowError`. The limit is a matter of the JVM and its settings, not of Java itself. But n = 10^5 is allowed here, so I can't rely on it.

#### The bridge to the next approach

> "The number of steps is fine, the depth isn't. Can I do the same sums without recursion? In which order are the numbers stored? In the example 2, 3, 4, 1. A level is stored after all levels that it leads to. That is a topological order, backwards.
>
> So I can produce such an order with a loop and fill the table along it. I can also turn the question round, which I find more natural: not 'how many ways lead from u to the end', but 'how many ways lead from the start to u'. Then I go forwards. A level is complete when all teleporters into it have been counted. And to know this moment, I need only a counter per level."

### Approach 3: Pass the numbers on in topological order (recommended)

#### What I say out loud

> "`ways[v]` is the number of ways from level 1 to v. Level 1 has 1. When the number of a level is final, I pass it on: for each teleporter from u to v, I add `ways[u]` to `ways[v]`. A number is final when all teleporters into the level have been used. So I count the open ones. I start with all levels that nothing leads into, not only with level 1."

#### Intuition

Think of water that flows through pipes. It enters at level 1. Each level waits until all pipes into it have delivered, and then it sends its total into every pipe that leaves it. (Unlike water, the full number goes into each pipe.) At level n, we read the total.

An order in which each level comes after all levels that lead to it is a **[[a8-topological-sorting|topological order]]**. The counter method that produces it is Kahn's algorithm. [[cses-course-schedule|Course Schedule (CSES)]] explains it and proves that it reaches every vertex if there is no cycle.

```text
Example 2          level:   1    2    3    4    5    6

open teleporters at start   0    2    2    1    0    2
ways at start               1    0    0    0    0    0

take 1  (ways 1)            .    0    1    1    0    0
take 5  (ways 0)            .    0    1    1    .    0    3 is final now
take 4  (ways 1)            .    1    1    .    .    0
take 3  (ways 1)            .    2    .    .    .    1    2 is final now
take 2  (ways 2)            .    .    .    .    .    3    6 is final now
```

Notice level 5. It passes on 0 ways, so it adds nothing to the number of level 3. But it must be taken, because level 3 waits for its teleporter. If the queue started with level 1 only, level 3 would never become final.

#### Algorithm

1. For each teleporter from a to b: add b to the list of a, and add 1 to `open[b]`.
2. `ways[1] = 1`, all others are 0.
3. Put every level with `open` = 0 into the queue.
4. Take a level u out. For each v in its list: add `ways[u]` to `ways[v]`, modulo 10^9 + 7, and subtract 1 from `open[v]`. If it is 0 now, add v to the queue.
5. Print `ways[n]`.

#### Why it is correct

**Invariant:** when a level is taken out of the queue, its number is the number of ways from level 1 to it, modulo 10^9 + 7.

- **Level 1:** the number starts with 1, for the empty way. Every level p with a teleporter into level 1 has 0 ways, since a way from 1 to p would close a cycle. So only zeros are added.
- **Any other level v:** each way to v has a last teleporter, from some level u. The number of ways with this last teleporter is the number of ways to u. If there are two teleporters from u to v, both appear in the list, and both are counted. v is taken only after all these u have been taken. By then each has added its final number exactly once.
- **Levels that cannot be reached** start with 0 and only get zeros.
- **All levels are taken**, because there is no cycle.
- **The modulus is safe:** adding first and reducing later gives the same rest as reducing at each step.

**The 20-second version to say to the interviewer:**

> "The last step to v comes from some level u, so the ways to v are the sum of the ways to all levels that lead to v. I need these numbers to be final first. Kahn's algorithm gives me an order in which they are. Each level passes its number on once over each teleporter, so it's O(n + m), without recursion."

#### Dry run

Example 2. At the start the queue is 1, 5.

| Taken out u | `ways[u]` | What changes | Queue after |
|---|---|---|---|
| 1 | 1 | level 3: ways 1, open 2 → 1; level 4: ways 1, open 1 → 0, add 4 | 5, 4 |
| 5 | 0 | level 3: ways stay 1, open 1 → 0, add 3 | 4, 3 |
| 4 | 1 | level 2: ways 1, open 2 → 1 | 3 |
| 3 | 1 | level 2: ways 2, open 1 → 0, add 2; level 6: ways 1, open 2 → 1 | 2 |
| 2 | 2 | level 6: ways 3, open 1 → 0, add 6 | 6 |
| 6 | 3 | no teleporters | empty |

It prints `ways[6]`, which is `3`.

#### Java code

```java title="Approach 3: pass the numbers on in topological order (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        int[] open = new int[n + 1];                        // teleporters into the level, not used yet
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            open[b]++;
        }

        int[] ways = new int[n + 1];                        // ways from level 1 to this level
        ways[1] = 1;
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int v = 1; v <= n; v++) {
            if (open[v] == 0) ready.add(v);                 // every such level, not only level 1
        }
        while (!ready.isEmpty()) {
            int u = ready.remove();                         // ways[u] is final now
            for (int v : next.get(u)) {
                ways[v] = (ways[v] + ways[u]) % MOD;
                if (--open[v] == 0) ready.add(v);
            }
        }
        System.out.println(ways[n]);
    }
}
```

#### Time complexity

**O(n + m).** Each level enters the queue once. Each teleporter is used once, with one addition and one subtraction. That is at most 10^5 + 2 · 10^5 steps, a few milliseconds at a rough 10^8 simple steps per second. Reading the input takes longer. The work does not depend on the number of ways. My largest test has 2^99,999 of them.

#### Space complexity

**O(n + m)**: m list entries, and the arrays `open` and `ways` and the queue with up to n entries each. There is no recursion.

## 5. Comparison table

n = levels, m = teleporters. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk through every way | at least one call per way | exponential in n | O(n + m) |
| 2. Remember the number of each level | O(n + m) | O(n + m) | O(n + m), calls up to n deep |
| 3. Pass the numbers on in topological order | O(n + m) | O(n + m) | O(n + m), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk through every way | Six lines; can also list the ways | Hopeless from about 40 levels | As a reference for tests |
| 2. Remember the number of each level | Two more lines; visits only what level 1 reaches | Call stack overflows on long chains | If the longest way is known to be short |
| 3. Pass the numbers on in topological order | Safe for any shape | Needs the counters, and all starting levels | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 2 first, because it follows directly from the recursion. Then name its depth as the reason for the loop.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every teleporter, because each of them can change the number. So Ω(n + m) is a lower bound.

**When another one is better in practice:** if the network has few levels in a row, Approach 2 is shorter. It also needs no thought about levels that cannot be reached.

**Where to stop:** when the numbers are passed on and reduced at every addition. Exact numbers without a modulus would need big integers, and they get longer with every doubling.

## 7. Interview script: code it and test it

### What I say while coding

> "`next.get(a)` holds the levels that a leads to. `open[b]` counts the teleporters into b that have not been used yet."

> "I set `ways[1] = 1`. That is the empty way. Without it, all numbers would stay 0."

> "All levels with nothing leading into them go into the queue, not only level 1. The others have 0 ways, but somebody may be waiting for them."

> "I reduce at every addition. Two numbers below 10^9 + 7 have a sum below 2^31, so `int` is enough here."

> "If a teleporter is listed twice, it's in the list twice and counted twice in `open`. So it adds its number twice, as it should."

### Testing out loud

**Example 1 (normal case):** level 1 passes 1 to 2, 3 and 4. Then 2 and 3 each pass 1 to 4. Level 4 has 1 + 1 + 1 = 3. Correct.

**The smallest network:** `2 1` / `1 2`. Prints `1`. Correct.

**Only the wrong direction:** `2 1` / `2 1`. The queue starts with 2, with 0 ways. It passes 0 to level 1. `ways[2]` is 0. Prints `0`. Correct.

**Two equal teleporters:** `2 2` / `1 2` / `1 2`. `open[2]` is 2. Level 2 gets 1 and once more 1. Prints `2`. This is the official test I mentioned. Correct.

**Level n cannot be reached:** `3 1` / `1 2`. Level 3 is in the queue from the start, with 0 ways. Prints `0`. Correct.

**An unreachable level leads into the way:** `4 3` / `1 2` / `3 2` / `2 4`. The queue starts with 1, 3. After 1, level 2 has 1 way and one open teleporter. Level 3 adds 0 and closes it. Then level 2 passes 1 to level 4. Prints `1`. Correct.

**Level n is not the end:** `4 3` / `1 4` / `4 2` / `2 3`. Level 4 gets 1 and passes it on. Its own number does not change. Prints `1`. Correct.

**Against the numbers:** `4 3` / `1 3` / `3 2` / `2 4`. The order is 1, 3, 2, 4. Prints `1`. Correct.

**Something leads into level 1:** `3 2` / `2 1` / `1 3`. Level 2 is taken first and adds 0 to level 1, which keeps its 1. Prints `1`. Correct.

**Official tests:** all three approaches give the right results for the 8 CSES tests stored with this site, which are small ones. My own largest tests for Approach 3 have 10^5 levels: two teleporters between all neighbours, steps of one or two levels in both directions of the numbers, and 99,997 levels side by side.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | No cycles, equal teleporters, unreachable levels |
| Recursion | 5 min | The sum, the repeated level in the tree of calls |
| Memory | 4 min | One number per level, why −1, the depth |
| Topological order | 7 min | Ways from the start, when a number is final |
| Code | 9 min | Lists, counters, loop, modulus |
| Trace | 5 min | Example 2 with level 5 |
| Challenges and follow-ups | 10 min | Queue start, modulus, longest way |
| Reserve | 2 min | |

**Where the time should go:** into the question "when is the number of a level final?". The counters follow from the answer.

**If you get stuck:**

1. Write the recursion. It is right, and the two extra lines for the table make it fast.
2. If the result is 0 although there is a way, print `open` at the end. A level that still waits shows you the mistake.
3. If you are not sure about the order, draw the network with all arrows pointing to the right.

## 9. Interviewer challenges

### About the order

#### Why don't you start the queue with level 1 only? You only want ways from there.

**What they are testing:** the most frequent mistake in this problem.

**How to reason:** look at a level that is reached from level 1, and also from a level that nobody can reach.

**What I say:** "Because the counters contain all teleporters, also those from levels I can't reach. In my second example, level 5 leads to 3. If 5 is never taken, level 3 waits for ever. I ran this version, and it prints 0 instead of 3. Example 1 still gives 3, so the example in the statement doesn't show the mistake."

**Nuance:** there is another correct way. Search first which levels can be reached from level 1, and count only teleporters that start in these levels. Then level 1 alone is enough.

#### Could you go through the levels in the order 1, 2, 3, …, n?

**What they are testing:** whether you see an assumption that is not in the statement.

**How to reason:** does the statement promise that teleporters lead to larger numbers?

**What I say:** "Only if every teleporter led to a larger number. That's not guaranteed. In my second example 3 leads to 2. If I take the levels in the order of their numbers, level 2 passes on its number before it has received anything. That version prints 1 instead of 3."

**Nuance:** both levels, 1 and n, can be anywhere in the network. Something may lead into level 1, and level n may lead further on.

### About the numbers

#### Why −1 and not 0 as "not known yet" in the table?

**What they are testing:** whether you check if a special value can also be a real one.

**How to reason:** which levels have the answer 0? What happens if they are asked often?

**What I say:** "A level from which I can't get to n has the answer 0. With 0 as the sign, it would be worked out again each time. The result stays right, but the speed is lost. I tried 39 levels in Fibonacci steps, and a last level that nothing leads to. With 0 it takes 165,580,140 calls, with −1 only 76."

**Nuance:** even for levels with many ways, the number can be 0 modulo 10^9 + 7. So 0 never means "no way" for certain.

#### Is `int` safe, or do you need `long`?

**What they are testing:** whether you can bound a sum.

**How to reason:** both summands have been reduced. What is the largest sum?

**What I say:** "The largest sum is 2 · (10^9 + 6) = 2,000,000,012. The largest `int` is 2,147,483,647. So it fits, if I reduce after every single addition. If I added three numbers first, it wouldn't."

**Nuance:** for products `int` is not enough. As soon as numbers of ways are multiplied, I need `long`.

## 10. Follow-up questions the interviewer might ask

**"What is the longest way from 1 to n, counted in levels?"**
Replace the sum by a maximum: `best[v]` is the largest `best[u] + 1` over all u that can be reached. Keep a separate sign for "cannot be reached". O(n + m) time and space. This is [[cses-longest-flight-route|Longest Flight Route]].

**"How many ways lead through a given level x?"**
Count the ways from 1 to x, and from x to n. The second number comes from the same method on the network with all arrows turned round. Multiply them modulo 10^9 + 7, with `long`. O(n + m) once, then O(1) for each x.

**"What if there can be cycles?"**
Then the answer can be infinite. That happens exactly when some cycle can be reached from 1 and can reach n. Keep only the levels that can be reached from 1 and that can reach n, and run Kahn's algorithm on them. If all are taken, the count is finite and right. O(n + m) time and space.

**"Count only ways with exactly k teleporters."**
Use a table with one row per number of steps: `ways[step + 1][v]` is the sum of `ways[step][u]`. O(k · (n + m)) time and O(n + m) space with two rows. This works with cycles too. For small n and very large k, powers of the matrix are faster: [[cses-graph-paths-i|Graph Paths I]].

**"Print the ways themselves."**
Use Approach 1, but only enter levels that can reach n. The time is then proportional to the total length of the output, plus O(n + m) for the preparation and the dead teleporters that are looked at. The number of ways can be exponential, so ask for a limit.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting the queue with level 1 only.** Example 2 prints `0` instead of `3` (verified).
- **Giving 1 way to every starting level.** Then level 5 counts as a second start, and Example 2 prints `5` (verified). Only level 1 has the empty way.
- **Going through the levels by number.** Example 2 prints `1`, and `4 3` / `1 3` / `3 2` / `2 4` prints `0` instead of `1` (verified).
- **Marking levels as visited and skipping them.** If the second visit to a level returns 0, only the first way through it is counted: Example 2 gives `2` (verified). It is the number that must be stored, not only the visit.

### Implementation mistakes

> [!MISTAKE] Forgetting the modulus, or using it only at the end
> With two teleporters between all neighbours, 32 levels have 2^31 ways. Without the modulus, an `int` shows −2147483648. For 33 levels it shows 0, and the modulus at the end can't repair this: it prints 0 instead of 294967268 (verified). Small examples never show the mistake.

- **Reading a teleporter in the wrong direction.** Example 1 then prints `0` (verified), because nothing leads from 1 to 4 any more.
- **Removing duplicate teleporters.** For `2 2` / `1 2` / `1 2` the right answer is 2.
- **Forgetting `ways[1] = 1`.** Then every number is a sum of zeros.
- **Recursion for 10^5 levels.** See Approach 2: the call stack is not made for this.

## 12. Pattern recognition

**The pattern:** dynamic programming on a graph without cycles. Each vertex gets a value that is put together from the values of its neighbours, and a topological order makes sure that they are ready.

**Signals in the problem statement:**

- "In how many ways", together with "modulo 10^9 + 7".
- "There are no directed cycles", or moves that only go forwards.
- The value of a place depends only on the places from which you can come.

**Related problems in this list:**

- [[cses-longest-flight-route|Longest Flight Route]]: a maximum instead of a sum, and the way must be printed.
- [[cses-course-schedule|Course Schedule]]: the order itself is the answer.
- [[cses-investigation|Investigation]]: count the cheapest ways. The order comes from the distances.
- [[cses-grid-paths-i|Grid Paths I]]: the same sum on a grid, where row by row is already a right order.
- [[cses-dice-combinations|Dice Combinations]]: the same sum on a line of numbers.

**Takeaway:** when numbers are passed along arrows, a vertex may send only after everything has arrived. A counter of open arrows tells you when.

## 13. 60-second revision card

**Key insight:** the ways to a level are the sum of the ways to all levels that lead into it. In topological order, these are ready.

**Invariant:** when a level is taken out of the queue, its number of ways is final.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Game Routes with Kahn's algorithm"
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
        int[] open = new int[n + 1], ways = new int[n + 1];
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            open[b]++;
        }
        ways[1] = 1;
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int v = 1; v <= n; v++) if (open[v] == 0) ready.add(v);
        while (!ready.isEmpty()) {
            int u = ready.remove();
            for (int v : next.get(u)) {
                ways[v] = (ways[v] + ways[u]) % 1_000_000_007;
                if (--open[v] == 0) ready.add(v);
            }
        }
        System.out.println(ways[n]);
    }
}
```

**Main traps:**

- All levels without incoming teleporters go into the queue, not only level 1.
- Only level 1 starts with 1 way.
- Reduce at every addition.
- Equal teleporters count separately.
- No recursion for 10^5 levels.

**What to say in one breath:** "The ways to a level are the sum of the ways to the levels before it. There are no cycles, so Kahn's algorithm gives me an order in which these numbers are final. I start with all levels that nothing leads into, give 1 way to level 1, and pass the numbers on, modulo 10^9 + 7. Each teleporter is used once. O(n + m)."
